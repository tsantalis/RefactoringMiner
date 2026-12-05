package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import org.refactoringminer.util.PathFileUtils;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.BiConsumer;
import org.refactoringminer.astDiff.graph.RMIndex.SimpleStatement;
import org.refactoringminer.astDiff.graph.RMIndex.Unit;
import static org.refactoringminer.astDiff.graph.RMGeometry.*;

/**
 * How the code of a tree prints, as RM gives it: the code in the body of a declaration (see bodyCode), the names the
 * code reads (see codeNames), the code a dependency prints in brief (see briefs), a type printed by its header (see
 * elidedTypeBody), the cases of a chain of ifs (see chainAt) and the bodies running apart from a statement (see
 * apartBodies).
 *
 * <h2>Not represented by RM</h2>
 * <ul>
 *   <li>The location of the name of an annotation: an annotation printed in brief keeps its code up to the first
 *   occurrence of the name RM gives of its type.</li>
 * </ul>
 */
class PrintedParts {
  private final RMIndex index;
  private final ContentsContexts contentsContexts;

  PrintedParts(RMIndex index, ContentsContexts contentsContexts) {
    this.index = index;
    this.contentsContexts = contentsContexts;
  }


  /**
   * The code RM gives in the body of what the tree declares, by its locations, in their order, the outermost alone: of a
   * class, its members (operations, initializers, field declarations, enum constants, nested classes) and the comments
   * among them after its header (see RMIndex#classHeader); of an operation, the statements of its body and the comments
   * among them. None for another tree and for an operation without a body.
   */
  List<LocationInfo> bodyCode(SrcDst srcDst, String path, Tree tree) {
    RMInfo rm = index.locate(srcDst, path, tree);
    List<LocationInfo> code = new ArrayList<>();
    LocationInfo body;
    int after;
    if (rm.declaredClass() != null) {
      UMLClass umlClass = rm.declaredClass();
      body = umlClass.getLocationInfo();
      after = rm.header().isEmpty() ? body.getStartOffset() : rm.header().get(rm.header().size() - 1).getEndPos();
      RMIndex.operationsOf(umlClass).forEach(operation -> code.add(operation.getLocationInfo()));
      umlClass.getInitializers().forEach(initializer -> code.add(initializer.getLocationInfo()));
      umlClass.getAttributes().stream().filter(attribute -> !(attribute instanceof UMLRecordComponent))
              .forEach(attribute -> code.add(RMCode.fieldDeclaration(attribute)));
      umlClass.getEnumConstants().forEach(enumConstant -> code.add(enumConstant.getLocationInfo()));
      index.classes(srcDst, path).stream()
              .filter(nested -> nested != umlClass && body.subsumes(nested.getLocationInfo()))
              .forEach(nested -> code.add(nested.getLocationInfo()));
    } else if (rm.declaredOperation() != null && rm.declaredOperation().getBody() != null) {
      CompositeStatementObject composite = rm.declaredOperation().getBody().getCompositeStatement();
      body = composite.getLocationInfo();
      after = body.getStartOffset();
      composite.getStatements().forEach(statement -> code.add(statement.getLocationInfo()));
    } else {
      return List.of();
    }
    index.commentLocations(srcDst, path).stream()
            .filter(comment -> body.subsumes(comment) && after <= comment.getStartOffset())
            .forEach(code::add);

    List<LocationInfo> outermost = new ArrayList<>();
    for (LocationInfo location : code) {
      if (location != null && outermost.stream().noneMatch(other -> sameRange(other, location))
              && code.stream().noneMatch(other -> other != null && !sameRange(other, location) && other.subsumes(location))) {
        outermost.add(location);
      }
    }
    outermost.sort(Comparator.comparingInt(LocationInfo::getStartOffset));
    return outermost;
  }

  /**
   * The names the code at the offsets reads, as RM gives them: the variables, the calls (by name and receiver) and the
   * types of the code fragments of the file, the types and annotations of the signatures of its classes, operations and
   * attributes, the initializers of its attributes, the arguments of its enum constants and the code its doc comments
   * refer to, each whole and by the identifiers of its name (see LanguageKnowledge#nameParts). The offsets read an
   * element overlapping them; unless they are a frame (the code of a statement around its bodies), not one holding them
   * all: a call taking a lambda with a block body is read by the code of its statement around the body, not by the
   * statements of the body. What RM gives with no location of its own (the types of a fragment, the arguments of an enum
   * constant) lies where its fragment or constant does.
   */
  Set<String> codeNames(SrcDst srcDst, String path, int start, int end, boolean frame) {
    index.ensureIndexed(srcDst, path);
    Constants language = PathFileUtils.getLang(path);
    Set<String> names = new HashSet<>();
    BiConsumer<LocationInfo, String> read = (location, name) -> {
      if (name == null || location == null || location.getStartOffset() >= end || start >= location.getEndOffset()) {
        return;
      }
      boolean holdsAll = !frame && location.getStartOffset() <= start && end <= location.getEndOffset()
              && (location.getStartOffset() < start || end < location.getEndOffset());
      if (!holdsAll) {
        names.add(name);
        names.addAll(LanguageKnowledge.nameParts(name, language));
      }
    };
    for (Unit unit : index.units(srcDst, path)) {
      if (unit.statement() != null) {
        RMCode.ownCode(unit.statement()).forEach(fragment -> fragmentNames(fragment, read));
      }
      // The variables a composite declares itself, as the exception of a catch clause and the element of a loop
      if (unit.statement() instanceof CompositeStatementObject composite) {
        composite.getVariableDeclarations().forEach(declaration -> typeNames(declaration.getType(), declaration.getLocationInfo(), read));
      }
    }
    for (UMLAbstractClass owner : index.owners(srcDst, path)) {
      owner.getAnnotations().forEach(annotation -> annotationNames(annotation, read));
      if (owner instanceof UMLClass umlClass) {
        docNames(umlClass.getJavadoc(), language, read);
      }
      typeNames(owner.getSuperclass(), read);
      owner.getImplementedInterfaces().forEach(type -> typeNames(type, read));
      if (owner instanceof UMLClass umlClass) {
        umlClass.getTypeParameters().forEach(parameter -> typeParameterNames(parameter, read));
      }
      // An attribute RM gives without a variable declaration has no annotations or initializer it gives
      List<UMLAttribute> attributes = new ArrayList<>(owner.getAttributes());
      attributes.addAll(owner.getEnumConstants());
      for (UMLAttribute attribute : attributes) {
        typeNames(attribute.getType(), read);
        docNames(attribute.getJavadoc(), language, read);
        VariableDeclaration variable = attribute.getVariableDeclaration();
        if (variable != null) {
          variable.getAnnotations().forEach(annotation -> annotationNames(annotation, read));
          if (variable.getInitializer() != null) {
            fragmentNames(variable.getInitializer(), read);
          }
        }
      }
      for (UMLEnumConstant enumConstant : owner.getEnumConstants()) {
        enumConstant.getArguments().forEach(argument -> read.accept(enumConstant.getLocationInfo(), argument));
      }
      owner.getInitializers().forEach(initializer -> docNames(initializer.getJavadoc(), language, read));
      for (UMLOperation operation : RMIndex.operationsOf(owner)) {
        docNames(operation.getJavadoc(), language, read);
        operation.getComments().forEach(comment -> comment.getJavaDoc().ifPresent(doc -> docNames(doc, language, read)));
        operation.getAnnotations().forEach(annotation -> annotationNames(annotation, read));
        operation.getTypeParameters().forEach(parameter -> typeParameterNames(parameter, read));
        operation.getThrownExceptionTypes().forEach(type -> typeNames(type, read));
        for (UMLParameter parameter : operation.getParameters()) {
          typeNames(parameter.getType(), read);
          // The return parameter has no variable declaration, nor annotations of its own
          if (parameter.getVariableDeclaration() != null) {
            parameter.getAnnotations().forEach(annotation -> annotationNames(annotation, read));
          }
        }
      }
    }
    return names;
  }

  // The names of the fragment, those of the expression bodies of its lambdas included (RM gives the statements of a
  // block body as statements of their own)
  private static void fragmentNames(AbstractCodeFragment fragment, BiConsumer<LocationInfo, String> read) {
    fragment.getVariables().forEach(variable -> read.accept(variable.getLocationInfo(), variable.getString()));
    for (AbstractCall call : fragment.getMethodInvocations()) {
      read.accept(call.getLocationInfo(), call.getName());
      read.accept(call.getLocationInfo(), call.getExpression());
    }
    for (AbstractCall creation : fragment.getCreations()) {
      if (creation instanceof ObjectCreation objectCreation) {
        typeNames(objectCreation.getType(), creation.getLocationInfo(), read);
      }
    }
    fragment.getVariableDeclarations().forEach(declaration -> typeNames(declaration.getType(), declaration.getLocationInfo(), read));
    fragment.getTypes().forEach(type -> read.accept(fragment.getLocationInfo(), type));
    for (LambdaExpressionObject lambda : fragment.getLambdas()) {
      lambda.getParameters().forEach(parameter -> typeNames(parameter.getType(), parameter.getLocationInfo(), read));
      if (lambda.getExpression() != null) {
        fragmentNames(lambda.getExpression(), read);
      }
    }
  }

  private static void typeNames(@Nullable UMLType type, BiConsumer<LocationInfo, String> read) {
    typeNames(type, null, read);
  }

  // The class names of the type and of its type arguments; a type RM gives no location of its own (a type argument) lies
  // where the code holding it does
  private static void typeNames(@Nullable UMLType type, @Nullable LocationInfo holder, BiConsumer<LocationInfo, String> read) {
    if (type == null) {
      return;
    }
    LocationInfo location = type.getLocationInfo() != null ? type.getLocationInfo() : holder;
    read.accept(location, type.getClassType());
    type.getTypeArguments().forEach(argument -> typeNames(argument, location, read));
    type.getAnnotations().forEach(annotation -> annotationNames(annotation, read));
  }

  private static void typeParameterNames(UMLTypeParameter parameter, BiConsumer<LocationInfo, String> read) {
    parameter.getTypeBounds().forEach(bound -> typeNames(bound, read));
    parameter.getAnnotations().forEach(annotation -> annotationNames(annotation, read));
  }

  // The names the references of the doc comment name (see LanguageKnowledge#docReferenceNames)
  private static void docNames(@Nullable UMLJavadoc doc, Constants language, BiConsumer<LocationInfo, String> read) {
    if (doc != null) {
      doc.getTags().forEach(tag -> tagNames(tag, language, read));
    }
  }

  private static void tagNames(UMLTagElement tag, Constants language, BiConsumer<LocationInfo, String> read) {
    for (UMLDocElement fragment : tag.getFragments()) {
      if (fragment.isName() || fragment.isMemberRef() || fragment.isMethodRef()) {
        LanguageKnowledge.docReferenceNames(fragment.getText(), language).forEach(name -> read.accept(fragment.getLocationInfo(), name));
      }
    }
    tag.getNestedTags().forEach(nested -> tagNames(nested, language, read));
  }

  // The type of the annotation and the members its values are given to, with the code of the values
  private static void annotationNames(UMLAnnotation annotation, BiConsumer<LocationInfo, String> read) {
    read.accept(annotation.getLocationInfo(), annotation.getTypeName());
    annotation.getMemberValuePairs().keySet().forEach(member -> read.accept(annotation.getLocationInfo(), member));
    List<AbstractExpression> values = new ArrayList<>(annotation.getArguments());
    if (annotation.getValue() != null) {
      values.add(annotation.getValue());
    }
    values.addAll(annotation.getMemberValuePairs().values());
    values.forEach(value -> fragmentNames(value, read));
  }

  /**
   * The end offset of the code the if at the tree runs instead of its branch, when the branch leaves on every path and
   * no else follows (see ControlFlow#implicitElse); -1 for other code.
   */
  int implicitElseEnd(SrcDst srcDst, String path, Tree tree) {
    AbstractStatement statement = index.statementAt(srcDst, path, tree);
    if (statement == null) {
      return -1;
    }
    List<AbstractStatement> implicitElse = ControlFlow.implicitElse(statement);
    return implicitElse.isEmpty() ? -1 : implicitElse.get(implicitElse.size() - 1).getLocationInfo().getEndOffset();
  }

  /**
   * The cases of the chain of ifs the statement at the tree opens (see ControlFlow#chainCases), each as the offsets of its
   * own code, from its if to the else holding the next case (its condition and its branch), and the offsets of the first
   * statement of the code the values no case takes run (see ControlFlow#chainFallthrough), or null when there is no chain.
   */
  @Nullable
  Node.Chain chainAt(SrcDst srcDst, String path, Tree tree) {
    AbstractStatement statement = index.statementAt(srcDst, path, tree);
    if (statement == null || statement.getLocationInfo().getStartOffset() != tree.getPos()) {
      return null;
    }
    List<CompositeStatementObject> cases = ControlFlow.chainCases(statement);
    if (cases.isEmpty()) {
      return null;
    }
    List<int[]> ranges = new ArrayList<>();
    for (int i = 0; i < cases.size(); i++) {
      int end = i + 1 < cases.size() ? cases.get(i + 1).getLocationInfo().getStartOffset() : cases.get(i).getLocationInfo().getEndOffset();
      ranges.add(new int[]{cases.get(i).getLocationInfo().getStartOffset(), end});
    }
    List<int[]> conditions = cases.stream().map(chainCase -> chainCase.getExpressions().isEmpty() ? new int[]{chainCase.getLocationInfo().getStartOffset(),
            chainCase.getLocationInfo().getStartOffset()} : new int[]{chainCase.getLocationInfo().getStartOffset(),
            chainCase.getExpressions().get(chainCase.getExpressions().size() - 1).getLocationInfo().getEndOffset()}).toList();
    // The code the values no case takes run reads by where it starts, its first statement (that of the else ending the
    // chain, or the one after the chain): the throw of an unknown plan node all other types reach (es_117133); the rest of
    // a constructor after a chain of checks (es_123926, 97 lines) tells nothing of the case it follows
    List<AbstractStatement> fallthrough = ControlFlow.chainFallthrough(cases);
    AbstractStatement entry = fallthrough.isEmpty() ? null : fallthrough.get(0);
    // The else ending the chain holds its first statement, and the lines opening and closing it tell that the statement is
    // the else, not the branch of the case before it
    int[] holder = null;
    if (entry instanceof CompositeStatementObject block && block.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)) {
      holder = new int[]{block.getLocationInfo().getStartOffset(), block.getLocationInfo().getEndOffset()};
      entry = block.getStatements().isEmpty() ? null : block.getStatements().get(0);
    }
    int[] rest = entry == null ? null : new int[]{entry.getLocationInfo().getStartOffset(), entry.getLocationInfo().getEndOffset()};
    return new Node.Chain(ranges, conditions, rest, rest == null ? null : holder);
  }

  // The conditions of the composite statement at the tree, if it is one
  List<LocationInfo> conditionsAt(SrcDst srcDst, String path, Tree tree) {
    AbstractStatement statement = index.statementAt(srcDst, path, tree);
    return statement instanceof CompositeStatementObject composite
            ? composite.getExpressions().stream().map(AbstractCodeFragment::getLocationInfo).toList() : List.of();
  }

  /**
   * The code of the declaration at the tree a dependency prints in brief, as RM gives it, each as a range of offsets
   * (start included, end excluded) and the text it prints instead: the class body of an enum constant, as a constant used
   * as a value tells its name and arguments, and the body of an accessor whose only statement returns a field of its
   * class or the instance itself, which prints on the line of its signature. Such an accessor stays a dependency rather
   * than being left out (rocketmq_9153): its one line tells which field a call returns and its type, which its name does
   * not guarantee (a getter may compute its value), so no agent has to infer the state a call chain reads.
   */
  List<Brief> briefs(SrcDst srcDst, String path, Tree tree) {
    index.ensureIndexed(srcDst, path);
    String content = contentsContexts.getContent(srcDst, path);
    for (UMLAbstractClass owner : index.owners(srcDst, path)) {
      for (UMLEnumConstant constant : owner instanceof UMLClass umlClass ? umlClass.getEnumConstants() : List.<UMLEnumConstant>of()) {
        if (!isDeclaredBy(tree, constant.getLocationInfo())) {
          continue;
        }
        LocationInfo location = constant.getLocationInfo();
        for (UMLAbstractClass body : index.owners(srcDst, path)) {
          LocationInfo bodyLocation = body.getLocationInfo();
          if (body instanceof UMLAnonymousClass && location.subsumes(bodyLocation) && bodyLocation.getEndOffset() == location.getEndOffset()) {
            return List.of(new Brief(bodyLocation.getStartOffset(), bodyLocation.getEndOffset(),
                    body.getLANG().OPEN_BLOCK + " ... " + body.getLANG().CLOSE_BLOCK));
          }
        }
        return List.of();
      }
      for (UMLOperation operation : owner.getOperations()) {
        if (!isDeclaredBy(tree, operation.getLocationInfo())) {
          continue;
        }
        // The members of the annotations of a method and of its parameters whose values are text (descriptions, examples,
        // documented types) say how tools and documentation see it, not what a caller relies on; an annotation of a single
        // value, as the warnings it suppresses, is that value, which its name tells the meaning of
        List<Brief> briefs = new ArrayList<>();
        List<UMLAnnotation> annotations = new ArrayList<>(operation.getAnnotations());
        operation.getParameterDeclarationList().forEach(parameter -> annotations.addAll(parameter.getAnnotations()));
        for (UMLAnnotation annotation : annotations) {
          // The annotation by its code up to its name, as written, and the values it keeps in the syntax of the language
          LocationInfo location = annotation.getLocationInfo();
          LanguageKnowledge.AnnotationArguments syntax = LanguageKnowledge.of(owner.getLANG()).annotationArguments();
          int name = annotation.isNormalAnnotation() && syntax != null
                  ? content.substring(location.getStartOffset(), location.getEndOffset()).indexOf(annotation.getTypeName()) : -1;
          if (name < 0) {
            continue;
          }
          // A member set to a flag, a number, a constant or a class keeps its value, as `optional = true` of the format
          // parameter of DateFormat (es_107947), which tells why the constructor takes the date in its place when given one
          // argument; briefed with the others it was hidden
          List<String> kept = new ArrayList<>();
          for (Map.Entry<String, AbstractExpression> member : annotation.getMemberValuePairs().entrySet()) {
            if (isScalarValue(member.getValue())) {
              kept.add(member.getKey() + syntax.assignment() + member.getValue().getString());
            }
          }
          if (kept.size() == annotation.getMemberValuePairs().size()) {
            continue;
          }
          kept.add("...");
          briefs.add(new Brief(location.getStartOffset(), location.getEndOffset(),
                  content.substring(location.getStartOffset(), location.getStartOffset() + name + annotation.getTypeName().length())
                          + syntax.open() + String.join(syntax.separator(), kept) + syntax.close()));
        }
        if (operation.getBody() == null) {
          return briefs;
        }
        CompositeStatementObject body = operation.getBody().getCompositeStatement();
        if (body.getStatements().size() != 1 || !returnsState(body.getStatements().get(0), operation, owner)) {
          return briefs;
        }
        LocationInfo statement = body.getStatements().get(0).getLocationInfo();
        LocationInfo bodyLocation = body.getLocationInfo();
        // A body opened and closed by code of its own (braces) prints on one line; one indented under the signature
        // (Python) is its statement already
        if (bodyLocation.getStartOffset() < statement.getStartOffset() && statement.getEndOffset() < bodyLocation.getEndOffset()) {
          briefs.add(new Brief(bodyLocation.getStartOffset(), bodyLocation.getEndOffset(), owner.getLANG().OPEN_BLOCK + " "
                  + content.substring(statement.getStartOffset(), statement.getEndOffset()) + " " + owner.getLANG().CLOSE_BLOCK));
        }
        return briefs;
      }
    }
    return List.of();
  }

  // Whether the statement returns a field of the class, by its name, or the instance itself
  private static boolean returnsState(AbstractStatement statement, UMLOperation operation, UMLAbstractClass owner) {
    if (!statement.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.RETURN_STATEMENT)) {
      return false;
    }
    Constants lang = statement.getLANG();
    for (LeafExpression thisExpression : statement.getThisExpressions()) {
      if (statement.getString().equals(lang.RETURN_SPACE + thisExpression.getString() + lang.STATEMENT_TERMINATION)) {
        return true;
      }
    }
    for (LeafExpression variable : statement.getVariables()) {
      String name = variable.getString();
      String field = name.startsWith(lang.THIS_DOT) ? name.substring(lang.THIS_DOT.length()) : name;
      if (statement.getString().equals(lang.RETURN_SPACE + name + lang.STATEMENT_TERMINATION)
              && owner.getAttributes().stream().anyMatch(attribute -> attribute.getName().equals(field))
              && (!field.equals(name) || operation.getParameterDeclarationList().stream()
                      .noneMatch(parameter -> parameter.getVariableName().equals(field)))) {
        return true;
      }
    }
    return false;
  }

  // Code from one offset to another printed as the text; a gap stands for lines left out, on a line of its own
  record Brief(int start, int end, String text, boolean gap) {
    Brief(int start, int end, String text) {
      this(start, end, text, false);
    }
  }

  /**
   * The code a type printed by its header alone (from its signature to the end of its header) prints after the header,
   * with its members left out, as the file has it around them: the code between the header and the first member RM gives
   * in the type (the brace opening its body, the colon of a Python class), a line {@code ...} at the indentation of that
   * member, and the line closing the type after its last member (its closing brace; none for a body indented under its
   * header, which ends with its last member). A member is any code RM gives in the body: an operation, a field, an enum
   * constant, an initializer, a nested type, a comment, a doc comment or an annotation. A type with no member prints its
   * body as it is.
   */
  PrintedCode elidedTypeBody(SrcDst srcDst, String path, int headerStart, int headerEnd) {
    index.ensureIndexed(srcDst, path);
    String content = contentsContexts.getContent(srcDst, path);
    UMLClass type = null;
    for (UMLClass candidate : index.classes(srcDst, path)) {
      LocationInfo location = candidate.getLocationInfo();
      if (location.getStartOffset() <= headerStart && headerEnd <= location.getEndOffset()
              && (type == null || type.getLocationInfo().subsumes(location))) {
        type = candidate;
      }
    }
    if (type == null) {
      return new PrintedCode("", Set.of());
    }
    int typeEnd = type.getLocationInfo().getEndOffset();
    List<LocationInfo> members = new ArrayList<>();
    type.getOperations().forEach(operation -> members.add(operation.getLocationInfo()));
    type.getAttributes().forEach(attribute -> members.add(RMCode.fieldDeclaration(attribute)));
    type.getEnumConstants().forEach(constant -> members.add(constant.getLocationInfo()));
    type.getInitializers().forEach(initializer -> members.add(initializer.getLocationInfo()));
    index.classes(srcDst, path).forEach(nested -> members.add(nested.getLocationInfo()));
    members.addAll(index.commentLocations(srcDst, path));
    members.addAll(index.docComments(srcDst, path));
    members.addAll(index.leadingParts(srcDst, path));
    int first = Integer.MAX_VALUE;
    int last = -1;
    for (LocationInfo member : members) {
      if (member != null && headerEnd <= member.getStartOffset() && member.getEndOffset() <= typeEnd
              && !sameRange(member, type.getLocationInfo())) {
        first = Math.min(first, member.getStartOffset());
        last = Math.max(last, member.getEndOffset());
      }
    }
    if (last < 0) {
      return new PrintedCode(content.substring(headerEnd, typeEnd), Set.of());
    }
    StringBuilder body = new StringBuilder(content.substring(headerEnd, first).stripTrailing());
    body.append("\n");
    int gap = (int) body.chars().filter(character -> character == '\n').count();
    body.append(indentBefore(content, first)).append("...");
    String after = content.substring(last, typeEnd);
    if (!after.isBlank()) {
      int closer = last + (after.length() - after.stripLeading().length());
      int lineStart = content.lastIndexOf('\n', typeEnd - 1) + 1;
      int from = lineStart >= closer ? lineStart : closer;
      body.append("\n").append(content, from, typeEnd);
    }
    return new PrintedCode(body.toString(), Set.of(gap));
  }

  // The whitespace before the offset on its line, none when code precedes it there
  private static String indentBefore(String content, int offset) {
    int lineStart = content.lastIndexOf('\n', offset - 1) + 1;
    String before = content.substring(lineStart, offset);
    return before.isBlank() ? before : "";
  }

  // The bodies of the block lambdas and the anonymous classes of the simple statement at the tree (see
  // RMIndex#simpleStatement), which run apart from it, as ranges of offsets (end included)
  List<int[]> apartBodies(SrcDst srcDst, String path, Tree statementTree) {
    index.ensureIndexed(srcDst, path);
    for (SimpleStatement statement : index.simpleStatements(srcDst, path)) {
      if (isDeclaredBy(statementTree, statement.location())) {
        return statement.later().stream().map(later -> new int[]{later.getStartOffset(), later.getEndOffset() - 1}).toList();
      }
    }
    return List.of();
  }

  // Whether the value is a single literal other than text (a boolean, a number, a character, null), a name (a constant,
  // an enum constant) or a class literal, as RM gives the leaves of the expression: a leaf where the value is
  private static boolean isScalarValue(AbstractExpression value) {
    LocationInfo location = value.getLocationInfo();
    List<LeafExpression> leaves = new ArrayList<>();
    leaves.addAll(value.getBooleanLiterals());
    leaves.addAll(value.getNumberLiterals());
    leaves.addAll(value.getCharLiterals());
    leaves.addAll(value.getNullLiterals());
    leaves.addAll(value.getTypeLiterals());
    leaves.addAll(value.getVariables());
    return value.getStringLiterals().isEmpty() && leaves.stream().anyMatch(leaf -> leaf.getLocationInfo().getStartOffset() == location.getStartOffset()
            && leaf.getLocationInfo().getEndOffset() == location.getEndOffset());
  }
}
