package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.TernaryOperatorExpression;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.UMLModelDiff;

import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Stream;
import static org.refactoringminer.astDiff.graph.RMGeometry.*;

/**
 * The statements, operations and classes RM gives of both revisions, by file, to tell where a tree lies in them (see
 * {@link RMInfo}). A module RM makes of a file is no class, as no tree but the file declares it. A file is indexed when
 * first asked about (see ensureIndexed); the classes reading the index for a node (StatementFlow, Slices, PrintedParts)
 * ask for the file where they start, and read it through the accessors below.
 *
 * <p>Every rule reads what RM gives of each language it parses alike: the kinds, the nesting and the locations of the
 * statements, operations, classes and lambdas, the code RM records in a statement, and the constants RM keeps of the
 * language (the reference to the object itself, the statement termination, the return keyword, the block delimiters).
 * Where code opens and closes is read from the locations RM gives (see RMGeometry).
 *
 * <h2>Not represented by RM</h2>
 * <ul>
 *   <li>The keyword of a record, an enum or an annotation type, which the AST diff gives no node (see typeCodeStart).</li>
 * </ul>
 */
class RMIndex {
  private final Map<SrcDst, Map<String, List<Unit>>> units = new EnumMap<>(SrcDst.class);
  // Unchanged files are in both revisions with the same code objects
  private final Map<SrcDst, Map<AbstractStatement, Unit>> statementUnits = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<UMLOperation>>> operations = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<UMLClass>>> classes = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<LocationInfo>>> comments = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, Set<Integer>>> blankCommentLines = new EnumMap<>(SrcDst.class);
  private final Map<CompositeStatementObject, List<Unit>> childUnits = new IdentityHashMap<>();
  private final Map<SrcDst, Map<String, List<LocationInfo>>> leadingParts = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<Body>>> bodies = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<SimpleStatement>>> simpleStatements = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<LocationInfo>>> fileParts = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<LocalDeclaration>>> localDeclarations = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<LocationInfo>>> docComments = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<UMLAbstractClass>>> owners = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<LocationInfo>>> initializers = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<LocationInfo>>> fieldDeclarations = new EnumMap<>(SrcDst.class);

  private final Map<SrcDst, Map<String, List<Declared>>> declared = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Map<String, List<RunScope>>> runScopes = new EnumMap<>(SrcDst.class);
  private final Map<SrcDst, Set<VariableDeclaration>> lambdaParameters = new EnumMap<>(SrcDst.class);
  private final UMLModelDiff modelDiff;
  private final ContentsContexts contentsContexts;
  private final Map<SrcDst, Set<String>> indexed = new EnumMap<>(SrcDst.class);

  RMIndex(UMLModelDiff modelDiff, ContentsContexts contentsContexts) {
    this.modelDiff = modelDiff;
    this.contentsContexts = contentsContexts;
  }

  // The index of a file as the classes reading it see it, without indexing the file (see ensureIndexed)
  List<Unit> units(SrcDst srcDst, String path) {
    return units.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<UMLOperation> operations(SrcDst srcDst, String path) {
    return operations.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<UMLClass> classes(SrcDst srcDst, String path) {
    return classes.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<LocationInfo> commentLocations(SrcDst srcDst, String path) {
    return comments.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<LocationInfo> leadingParts(SrcDst srcDst, String path) {
    return leadingParts.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<Body> bodies(SrcDst srcDst, String path) {
    return bodies.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<SimpleStatement> simpleStatements(SrcDst srcDst, String path) {
    return simpleStatements.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<LocationInfo> docComments(SrcDst srcDst, String path) {
    return docComments.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<UMLAbstractClass> owners(SrcDst srcDst, String path) {
    return owners.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<LocationInfo> initializers(SrcDst srcDst, String path) {
    return initializers.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  List<LocationInfo> fieldDeclarations(SrcDst srcDst, String path) {
    return fieldDeclarations.getOrDefault(srcDst, Map.of()).getOrDefault(path, List.of());
  }

  Set<VariableDeclaration> lambdaParameters(SrcDst srcDst) {
    return lambdaParameters.getOrDefault(srcDst, Set.of());
  }

  // A file is indexed when first asked about, as RM takes in unchanged files only once their code is needed
  void ensureIndexed(SrcDst srcDst, String path) {
    UMLModel umlModel = srcDst.model(modelDiff);
    if (indexed.computeIfAbsent(srcDst, side -> new HashSet<>()).contains(path)) {
      return;
    }
    // A file asked about before RM took it in tells nothing yet: it is indexed once the model holds its classes, looked
    // for again only when the model has grown since
    Map<String, Integer> sideMissed = missed.computeIfAbsent(srcDst, side -> new HashMap<>());
    int classCount = umlModel.getClassList().size();
    Integer missedAt = sideMissed.get(path);
    if (missedAt != null && missedAt == classCount) {
      return;
    }
    if (umlModel.getClassList().stream().noneMatch(umlClass -> umlClass.getLocationInfo().getFilePath().equals(path))) {
      sideMissed.put(path, classCount);
      if (missedAt != null) {
        return;
      }
    } else {
      sideMissed.remove(path);
      indexed.get(srcDst).add(path);
      // What the file told before the model held its classes (its comments) is told again with them
      if (missedAt != null) {
        for (Map<SrcDst, ? extends Map<String, ?>> fileIndex : List.of(units, operations, classes, comments, blankCommentLines,
                leadingParts, bodies, simpleStatements, fileParts, localDeclarations, docComments, owners, initializers,
                fieldDeclarations, declared, runScopes)) {
          Map<String, ?> sideIndex = fileIndex.get(srcDst);
          if (sideIndex != null) {
            sideIndex.remove(path);
          }
        }
      }
    }
    index(srcDst, umlModel, path);
  }

  // The files asked about while the model held none of their classes, with the classes the model held then
  private final Map<SrcDst, Map<String, Integer>> missed = new EnumMap<>(SrcDst.class);

  private void index(SrcDst srcDst, UMLModel umlModel, String path) {
    Map<String, List<Unit>> fileUnits = units.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<AbstractStatement, Unit> sideUnits = statementUnits.computeIfAbsent(srcDst, side -> new IdentityHashMap<>());
    Map<String, List<UMLOperation>> fileOperations = operations.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<UMLClass>> fileClasses = classes.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<LocationInfo>> fileComments = comments.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, Set<Integer>> fileBlankCommentLines = blankCommentLines.computeIfAbsent(srcDst, side -> new HashMap<>());

    Map<String, List<LocationInfo>> fileLeadingParts = leadingParts.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<Body>> fileBodies = bodies.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<SimpleStatement>> fileSimpleStatements = simpleStatements.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<LocationInfo>> filePackageImports = fileParts.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<LocationInfo>> fileDocComments = docComments.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<UMLAbstractClass>> fileOwners = owners.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<LocationInfo>> fileInitializers = initializers.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<LocationInfo>> fileFieldDeclarations = fieldDeclarations.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<VariableDeclaration, LocationInfo> declaringFragments = new IdentityHashMap<>();

    Set<Span> seenComments = new HashSet<>();
    Set<UMLComment> bodyComments = Collections.newSetFromMap(new IdentityHashMap<>());
    umlModel.getCommentMap().getOrDefault(path, List.of()).forEach(comment -> pushComment(fileComments, fileBlankCommentLines, seenComments, comment));
    Set<Span> seenFileParts = new HashSet<>();
    Map<String, List<Declared>> fileDeclared = declared.computeIfAbsent(srcDst, side -> new HashMap<>());
    Map<String, List<RunScope>> fileRunScopes = runScopes.computeIfAbsent(srcDst, side -> new HashMap<>());
    Set<VariableDeclaration> sideLambdaParameters = lambdaParameters.computeIfAbsent(srcDst,
            side -> Collections.newSetFromMap(new IdentityHashMap<>()));
    Set<Span> locatedScopes = new HashSet<>();
    String content = contentsContexts.getContent(srcDst, path);
    for (UMLAbstractClass context : contextsOf(umlModel, path)) {
      if (context instanceof UMLAnonymousClass) {
        pushRunScope(fileRunScopes, locatedScopes, context.getLocationInfo(), List.of(), true);
      }
      if (context instanceof UMLClass umlClass) {
      fileDeclared.computeIfAbsent(path, file -> new ArrayList<>())
              .add(new Declared(ranges(List.of(umlClass.getLocationInfo()), content), umlClass, null));
      if (!umlClass.isModule()) {
        fileClasses.computeIfAbsent(umlClass.getLocationInfo().getFilePath(), file -> new ArrayList<>()).add(umlClass);
      }
      if (umlClass.getPackageDeclaration() != null && umlClass.getPackageDeclaration().isPresent()) {
        pushLocation(filePackageImports, seenFileParts, umlClass.getPackageDeclaration().get().getLocationInfo());
      }
      umlClass.getImportedTypes().forEach(umlImport -> pushLocation(filePackageImports, seenFileParts, umlImport.getLocationInfo()));
      // The comments before the package declaration, as a license header, which RM takes out of the comments of the file
      umlClass.getPackageDeclarationComments().forEach(comment -> pushComment(fileComments, fileBlankCommentLines, seenComments, comment));
      pushLeadingParts(fileLeadingParts, umlClass.getJavadoc(), umlClass.getAnnotations());
      pushDocComment(fileDocComments, umlClass.getJavadoc());
      }

        fileOwners.computeIfAbsent(context.getLocationInfo().getFilePath(), file -> new ArrayList<>()).add(context);
        context.getComments().forEach(comment -> pushComment(fileComments, fileBlankCommentLines, seenComments, comment));
        context.getAttributes().forEach(attribute -> attribute.getComments().forEach(comment -> pushComment(fileComments, fileBlankCommentLines, seenComments, comment)));
        for (UMLAttribute attribute : context.getAttributes()) {
          List<LocationInfo> attributeLocations = new ArrayList<>(List.of(attribute.getLocationInfo(),
                  attribute.getVariableDeclaration().getLocationInfo()));
          if (attribute.getFieldDeclarationLocationInfo() != null) {
            attributeLocations.add(attribute.getFieldDeclarationLocationInfo());
          }
          fileDeclared.computeIfAbsent(path, file -> new ArrayList<>()).add(new Declared(ranges(attributeLocations, content), attribute, null));
          pushLeadingParts(fileLeadingParts, attribute.getJavadoc(), attribute.getAnnotations());
          pushDocComment(fileDocComments, attribute.getJavadoc());
          fileFieldDeclarations.computeIfAbsent(path, file -> new ArrayList<>())
                  .add(RMCode.fieldDeclaration(attribute));
          if (attribute.getFieldDeclarationLocationInfo() != null) {
            List<LocationInfo> later = new ArrayList<>();
            attribute.getAllLambdas().stream().filter(lambda -> lambda.getBody() != null).forEach(lambda -> later.add(lambda.getLocationInfo()));
            attribute.getAnonymousClassList().forEach(anonymous -> later.add(anonymous.getLocationInfo()));
            push(fileSimpleStatements, new SimpleStatement(attribute.getFieldDeclarationLocationInfo(), null, later));
          }
        }
        for (UMLEnumConstant enumConstant : context.getEnumConstants()) {
          fileFieldDeclarations.computeIfAbsent(path, file -> new ArrayList<>()).add(enumConstant.getLocationInfo());
          pushLeadingParts(fileLeadingParts, enumConstant.getJavadoc(), enumConstant.getAnnotations());
          pushDocComment(fileDocComments, enumConstant.getJavadoc());
        }
        for (UMLInitializer initializer : context.getInitializers()) {
          fileInitializers.computeIfAbsent(path, file -> new ArrayList<>()).add(initializer.getLocationInfo());
          pushDocComment(fileDocComments, initializer.getJavadoc());
          if (initializer.getBody() != null) {
            CompositeStatementObject body = initializer.getBody().getCompositeStatement();
            push(fileBodies, body(body, initializer.getLocationInfo(), false, true, List.of(), body.getAllStatements()));
          }
        }
        for (UMLOperation operation : operationsOf(context)) {
          fileDeclared.computeIfAbsent(path, file -> new ArrayList<>())
                  .add(new Declared(ranges(List.of(operation.getLocationInfo()), content), operation, null));
          for (VariableDeclaration variable : operation.getAllVariableDeclarations()) {
            fileDeclared.computeIfAbsent(path, file -> new ArrayList<>())
                    .add(new Declared(ranges(List.of(variable.getLocationInfo()), content), variable, null));
          }
          for (VariableDeclaration parameter : operation.getParameterDeclarationList()) {
            fileDeclared.computeIfAbsent(path, file -> new ArrayList<>())
                    .add(new Declared(ranges(List.of(parameter.getLocationInfo()), content), parameter, operation));
          }
          fileOperations.computeIfAbsent(operation.getLocationInfo().getFilePath(), file -> new ArrayList<>()).add(operation);
          pushLeadingParts(fileLeadingParts, operation.getJavadoc(), operation.getAnnotations());
          pushDocComment(fileDocComments, operation.getJavadoc());
          operation.getComments().forEach(comment -> comment.getJavaDoc().ifPresent(doc -> pushDocComment(fileDocComments, doc)));
          operation.getAllVariableDeclarations().forEach(variable -> pushLeadingParts(fileLeadingParts, null, variable.getAnnotations()));
          operation.getParameterDeclarationList().forEach(parameter -> pushLeadingParts(fileLeadingParts, null, parameter.getAnnotations()));
          if (operation.getBody() != null) {
            CompositeStatementObject body = operation.getBody().getCompositeStatement();
            push(fileBodies, body(body, operation.getLocationInfo(), true, true, heading(operation), body.getAllStatements()));
          }
          operation.getComments().forEach(comment -> pushComment(fileComments, fileBlankCommentLines, seenComments, comment));
          operation.getComments().stream().filter(comment -> comment.getParent() != null).forEach(bodyComments::add);
        }

        List<VariableDeclarationContainer> members = new ArrayList<>();
        members.addAll(operationsOf(context));
        members.addAll(context.getInitializers());
        members.addAll(context.getAttributes());
        members.addAll(context.getEnumConstants());
        for (VariableDeclarationContainer member : members) {
          for (VariableDeclarationContainer container : ReceiverTypeResolver.containerAndLambdas(member)) {
            pushRunScopes(fileRunScopes, locatedScopes, container);
            if (container instanceof LambdaExpressionObject lambda) {
              sideLambdaParameters.addAll(lambda.getParameters());
            }
            if (container.getBody() == null) {
              continue;
            }
            if (container instanceof LambdaExpressionObject lambda) {
              CompositeStatementObject body = lambda.getBody().getCompositeStatement();
              push(fileBodies, body(body, lambda.getLocationInfo(), false, false,
                      lambda.getParameters().stream().map(VariableDeclaration::getLocationInfo).toList(), body.getAllStatements()));
            }
            for (AbstractStatement statement : container.getBody().getCompositeStatement().getAllStatements()) {
              if (sideUnits.containsKey(statement)) {
                continue;
              }
              Unit unit = new Unit(statement.getLocationInfo(), statement.getParent(), statement);
              sideUnits.put(statement, unit);
              fileUnits.computeIfAbsent(unit.location().getFilePath(), file -> new ArrayList<>()).add(unit);
              if (statement.getParent() != null) {
                childUnits.computeIfAbsent(statement.getParent(), parent -> new ArrayList<>()).add(unit);
              }
              pushBody(fileBodies, statement);
              List<AbstractCodeFragment> fragments = statement instanceof CompositeStatementObject composite
                      ? new ArrayList<>(composite.getExpressions()) : List.of(statement);
              for (AbstractCodeFragment fragment : fragments) {
                for (VariableDeclaration declaration : fragment.getVariableDeclarations()) {
                  LocationInfo declaring = declaringFragments.get(declaration);
                  if (declaring == null || declaring.subsumes(fragment.getLocationInfo())) {
                    declaringFragments.put(declaration, fragment.getLocationInfo());
                  }
                }
              }
              if (!(statement instanceof CompositeStatementObject)) {
                // The body of a block lambda holds statements of its own; an expression lambda is a part of the
                // expression of the statement, as a step of a chain mapping each element
                List<LocationInfo> later = new ArrayList<>();
                statement.getLambdas().stream().filter(lambda -> lambda.getBody() != null).forEach(lambda -> later.add(lambda.getLocationInfo()));
                statement.getAnonymousClassDeclarations().forEach(anonymous -> later.add(anonymous.getLocationInfo()));
                // An anonymous class of an expression lambda runs apart too; RM gives it to the expression of the lambda
                statement.getLambdas().stream().filter(lambda -> lambda.getBody() == null && lambda.getExpression() != null)
                        .flatMap(lambda -> lambda.getExpression().getAnonymousClassDeclarations().stream())
                        .filter(anonymous -> later.stream().noneMatch(known -> known.equals(anonymous.getLocationInfo())))
                        .forEach(anonymous -> later.add(anonymous.getLocationInfo()));
                push(fileSimpleStatements, new SimpleStatement(statement.getLocationInfo(), statement.getLocationInfo().getCodeElementType(), later));
              }
            }
          }
        }
    }

    // A local not holding its type, as a variable of a declaration statement, is declared by the code declaring it
    Map<String, List<LocalDeclaration>> fileLocalDeclarations = localDeclarations.computeIfAbsent(srcDst, side -> new HashMap<>());
    declaringFragments.forEach((declaration, fragment) -> {
      UMLType type = declaration.getType();
      if (type == null || type.getLocationInfo() == null || !declaration.getLocationInfo().subsumes(type.getLocationInfo())) {
        push(fileLocalDeclarations, new LocalDeclaration(declaration.getLocationInfo(), fragment));
      }
    });

    // A comment of a body is a unit of it, as a statement is
    for (UMLComment comment : bodyComments) {
      Unit unit = new Unit(comment.getLocationInfo(), comment.getParent(), null);
      fileUnits.computeIfAbsent(comment.getLocationInfo().getFilePath(), file -> new ArrayList<>()).add(unit);
      childUnits.computeIfAbsent(comment.getParent(), parent -> new ArrayList<>()).add(unit);
    }
  }

  // The code of a file at a location RM gives, by its offsets (start included, end excluded)
  private record Span(String path, int start, int end) {
    static Span of(LocationInfo location) {
      return new Span(location.getFilePath(), location.getStartOffset(), location.getEndOffset());
    }
  }

  private static <T extends Located> void push(Map<String, List<T>> byFile, T element) {
    byFile.computeIfAbsent(element.location().getFilePath(), file -> new ArrayList<>()).add(element);
  }

  private static void pushLocation(Map<String, List<LocationInfo>> byFile, Set<Span> seen, LocationInfo location) {
    if (location != null && seen.add(Span.of(location))) {
      byFile.computeIfAbsent(location.getFilePath(), file -> new ArrayList<>()).add(location);
    }
  }

  private static void pushLeadingParts(Map<String, List<LocationInfo>> byFile, @Nullable UMLJavadoc javadoc,
                                       List<UMLAnnotation> annotations) {
    if (javadoc != null && javadoc.getLocationInfo() != null) {
      byFile.computeIfAbsent(javadoc.getLocationInfo().getFilePath(), file -> new ArrayList<>()).add(javadoc.getLocationInfo());
    }
    for (UMLAnnotation annotation : annotations) {
      byFile.computeIfAbsent(annotation.getLocationInfo().getFilePath(), file -> new ArrayList<>()).add(annotation.getLocationInfo());
    }
  }

  // A block a composite runs is printed from the composite; one of a block or of a switch (a statement among the others
  // of its cases), or following another block of its composite (an else), and a finally block, are printed as they are
  private static void pushBody(Map<String, List<Body>> fileBodies, AbstractStatement statement) {
    LocationInfo.CodeElementType type = statement.getLocationInfo().getCodeElementType();
    if (!(statement instanceof CompositeStatementObject block)) {
      return;
    }
    if (type.equals(LocationInfo.CodeElementType.FINALLY_BLOCK)) {
      push(fileBodies, body(block, null, false, false, List.of(), block.getAllStatements()));
      return;
    }
    if (!type.equals(LocationInfo.CodeElementType.BLOCK)) {
      return;
    }

    CompositeStatementObject parent = statement.getParent();
    boolean followsBlock = parent != null && parent.getStatements().stream()
            .takeWhile(sibling -> sibling != statement)
            .anyMatch(sibling -> sibling.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK));
    boolean asIs = parent == null || parent.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)
            || parent.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.SWITCH_STATEMENT) || followsBlock;
    push(fileBodies, asIs ? body(block, null, false, false, List.of(), block.getAllStatements())
            : body(block, parent.getLocationInfo(), false, false, heading(parent), statementsWithin(parent)));
  }

  private static void pushDocComment(Map<String, List<LocationInfo>> byFile, @Nullable UMLAbstractDocumentation doc) {
    if (doc != null && doc.getLocationInfo() != null) {
      byFile.computeIfAbsent(doc.getLocationInfo().getFilePath(), file -> new ArrayList<>()).add(doc.getLocationInfo());
    }
  }

  // The parts of a statement running as the statement itself does: the condition of a conditional, the selector of a
  // switch, the iterable of a loop over it and the declaration of a catch clause. The conditions of the other loops run
  // in the loop
  private static final Set<LocationInfo.CodeElementType> RUNNING_ON_CONDITION = EnumSet.of(LocationInfo.CodeElementType.IF_STATEMENT,
          LocationInfo.CodeElementType.SWITCH_STATEMENT, LocationInfo.CodeElementType.WHEN_STATEMENT,
          LocationInfo.CodeElementType.CATCH_CLAUSE, LocationInfo.CodeElementType.ENHANCED_FOR_STATEMENT);
  private static final Set<LocationInfo.CodeElementType> RUNNING_IN_LOOP = EnumSet.of(LocationInfo.CodeElementType.FOR_STATEMENT,
          LocationInfo.CodeElementType.WHILE_STATEMENT, LocationInfo.CodeElementType.DO_STATEMENT);

  // The code of a container running a part of itself on a condition, in a loop or later: conditional and loop
  // statements, conditional expressions and the container itself when it is a lambda
  private static void pushRunScopes(Map<String, List<RunScope>> scopes, Set<Span> located, VariableDeclarationContainer container) {
    if (container instanceof LambdaExpressionObject) {
      pushRunScope(scopes, located, container.getLocationInfo(), List.of(), true);
    }

    List<AbstractCodeFragment> fragments = new ArrayList<>();
    if (container instanceof UMLAttribute attribute) {
      // The code of an attribute is its initializer (its body is the one of a lambda initializing it)
      if (attribute.getVariableDeclaration().getInitializer() != null) {
        fragments.add(attribute.getVariableDeclaration().getInitializer());
      }
    } else if (container.getBody() != null) {
      for (AbstractStatement statement : container.getBody().getCompositeStatement().getAllStatements()) {
        if (statement instanceof CompositeStatementObject composite) {
          LocationInfo.CodeElementType type = composite.getLocationInfo().getCodeElementType();
          if (RUNNING_ON_CONDITION.contains(type)) {
            List<LocationInfo> sameRunParts = new ArrayList<>(composite.getExpressions().stream()
                    .map(AbstractCodeFragment::getLocationInfo).toList());
            // The else-if branch of an if is the next branch of one chain, which runs on its own condition: an if added
            // to or removed from a chain guards the branches after it as an if returning early guards the code after it
            if (type == LocationInfo.CodeElementType.IF_STATEMENT && composite.getStatements().size() == 2
                    && composite.getStatements().get(1).getLocationInfo().getCodeElementType() == LocationInfo.CodeElementType.IF_STATEMENT) {
              sameRunParts.add(composite.getStatements().get(1).getLocationInfo());
            }
            pushRunScope(scopes, located, composite.getLocationInfo(), sameRunParts, false);
          } else if (RUNNING_IN_LOOP.contains(type)) {
            pushRunScope(scopes, located, composite.getLocationInfo(), List.of(), false);
          }
          fragments.addAll(composite.getExpressions());
        } else {
          fragments.add(statement);
        }
      }
    }
    if (container.getDefaultExpression() != null) {
      fragments.add(container.getDefaultExpression());
    }

    for (AbstractCodeFragment fragment : fragments) {
      for (TernaryOperatorExpression ternary : fragment.getTernaryOperatorExpressions()) {
        pushRunScope(scopes, located, ternary.getLocationInfo(), List.of(ternary.getCondition().getLocationInfo()), false);
      }
    }
  }

  private static void pushRunScope(Map<String, List<RunScope>> scopes, Set<Span> located, LocationInfo location,
                                   List<LocationInfo> sameRunParts, boolean later) {
    if (located.add(Span.of(location))) {
      scopes.computeIfAbsent(location.getFilePath(), file -> new ArrayList<>()).add(new RunScope(location.getStartOffset(),
              location.getEndOffset(), sameRunParts, later));
    }
  }

  // Code running a part of itself on a condition, in a loop or later (a lambda or an anonymous class, which runs its
  // whole body later), but the parts running as the code itself does, or as the code after it (an else-if branch)
  record RunScope(int start, int end, List<LocationInfo> sameRunParts, boolean later) {
    // Whether the code runs the code at the range differently, below itself
    boolean holdsBelow(int pos, int endPos) {
      return start <= pos && endPos <= end && (start != pos || end != endPos) && sameRunParts.stream()
              .noneMatch(part -> part.getStartOffset() <= pos && endPos <= part.getEndOffset());
    }
  }

  // The code of the file running a part of itself on a condition, in a loop or later
  List<RunScope> runScopes(SrcDst srcDst, String path) {
    ensureIndexed(srcDst, path);
    return runScopes.get(srcDst).getOrDefault(path, List.of());
  }

  // Whether the variable is a parameter of a lambda of the file
  boolean isLambdaParameter(SrcDst srcDst, String path, VariableDeclaration variable) {
    ensureIndexed(srcDst, path);
    return lambdaParameters.get(srcDst).contains(variable);
  }

  // The code declaring the local the tree is, when the tree does not hold its type, or the tree itself
  Tree declaringTree(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    Tree declaration = declarationOf(srcDst, path, tree);
    return declaration == null ? tree : declaration;
  }

  @Nullable
  private Tree declarationOf(SrcDst srcDst, String path, Tree tree) {
    Tree declaration = null;
    for (LocalDeclaration local : localDeclarations.get(srcDst).getOrDefault(path, List.of())) {
      if (local.location().getStartOffset() == tree.getPos() && local.location().getEndOffset() == tree.getEndPos()) {
        declaration = outermostWithin(tree, local.declaring());
      }
    }
    return declaration;
  }

  private interface Located {
    LocationInfo location();
  }

  // A body, with the code it is the body of; declaration when that code is an operation it is printed from the signature
  // of, member when it is the body of a member (an operation or an initializer) rather than of a lambda or a statement;
  // headEnd the last offset of the header of that code (see RMGeometry#headEnd), closed whether that code ends with
  // code of its own after its statements (see RMGeometry#closes)
  record Body(LocationInfo location, @Nullable LocationInfo owner, boolean declaration, boolean member, int headEnd,
              boolean closed) implements Located {
  }

  // The body, with the code it is the body of (none when it is printed as it is), the code RM gives of the header of that
  // code (see RMGeometry#headEnd) and the statements RM gives within that code (see RMGeometry#closes)
  private static Body body(CompositeStatementObject body, @Nullable LocationInfo owner, boolean declaration, boolean member,
                           List<LocationInfo> heading, List<AbstractStatement> within) {
    LocationInfo code = owner == null ? body.getLocationInfo() : owner;
    return new Body(body.getLocationInfo(), owner, declaration, member, headEnd(body, code.getStartOffset(), heading),
            closes(code, within));
  }

  /**
   * Where the code of a type declaration starts, after its doc comment and annotations: the first character of the
   * code following them, the start of its tree when it has neither. A type header reads from there, so that it says what
   * the type is: the tree holds a node of the keyword of a class or an interface, but none of the keyword of a record or
   * an enum, so the first child of the tree after those parts (RMInfo#signatureStart) is the name of a record without
   * modifiers, and its header would read `FilteredGroupingAggregatorFunction(GroupingAggregatorFunction next, ...)`, not
   * as the record it is (es_115312).
   * <p>
   * Not represented by RM: the keyword of a record, an enum or an annotation type. JdtVisitor adds a TYPE_DECLARATION_KIND
   * node for a class or an interface alone (RM master cd3e3eb3e6 of 2026-11-20 likewise), so `record R(int a) {}`, `enum
   * E { A }` and `@interface N {}` hold no node before their names. The start is told by skipping the whitespace after
   * the doc comment and the annotations in the text of the file, a workaround kept as dropping it takes `record` out of
   * the headers of es_115312, es_109236 and es_107987; once RM gives the keyword a node, the first child after those
   * parts (RMInfo#signatureStart) is the start.
   */
  int typeCodeStart(SrcDst srcDst, String path, Tree declaration) {
    ensureIndexed(srcDst, path);
    int start = declaration.getPos();
    for (LocationInfo part : leadingParts.get(srcDst).getOrDefault(path, List.of())) {
      if (holds(part, declaration) || part.getStartOffset() < declaration.getPos() || declaration.getEndPos() < part.getEndOffset()) {
        continue;
      }
      if (declaration.getChildren().stream().anyMatch(child -> holds(part, child) && child.getPos() == part.getStartOffset())) {
        start = Math.max(start, part.getEndOffset());
      }
    }
    String content = contentsContexts.getContent(srcDst, path);
    while (content != null && start < declaration.getEndPos() && Character.isWhitespace(content.charAt(start))) {
      start++;
    }
    return start;
  }

  /** Whether the tree lies in the doc comment or the annotations of a declaration. */
  boolean isInLeadingPart(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    return leadingParts.get(srcDst).getOrDefault(path, List.of()).stream().anyMatch(part -> holds(part, tree));
  }

  /** Whether RM gives the tree as a composite statement, as an if, a loop or a try. */
  boolean isCompositeStatement(SrcDst srcDst, String path, Tree tree) {
    return statementAt(srcDst, path, tree) instanceof CompositeStatementObject;
  }

  /** The comments of the file as RM gives them, by their offsets (both ends included). */
  List<int[]> comments(SrcDst srcDst, String path) {
    ensureIndexed(srcDst, path);
    return comments.get(srcDst).getOrDefault(path, List.of()).stream()
            .map(comment -> new int[]{comment.getStartOffset(), comment.getEndOffset() - 1}).toList();
  }

  /** The catch clauses of the file, those of its lambdas and anonymous classes included. */
  List<CompositeStatementObject> catchClauses(SrcDst srcDst, String path) {
    ensureIndexed(srcDst, path);
    List<CompositeStatementObject> clauses = new ArrayList<>();
    for (Unit unit : units.get(srcDst).getOrDefault(path, List.of())) {
      if (unit.statement() instanceof CompositeStatementObject clause
              && unit.location().getCodeElementType() == LocationInfo.CodeElementType.CATCH_CLAUSE) {
        clauses.add(clause);
      }
    }
    return clauses;
  }

  /** Whether the tree is the body of a member of its class: an operation or an initializer. */
  boolean isMemberBody(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    return bodies.get(srcDst).getOrDefault(path, List.of()).stream().anyMatch(body -> body.member()
            && body.location().getStartOffset() == tree.getPos() && body.location().getEndOffset() == tree.getEndPos());
  }

  private record LocalDeclaration(LocationInfo location, LocationInfo declaring) implements Located {
  }

  // A leaf statement or a field declaration, with the lambdas and the anonymous classes within it
  record SimpleStatement(LocationInfo location, @Nullable LocationInfo.CodeElementType type, List<LocationInfo> later)
  implements Located {
  }

  // The classes of the file and the anonymous classes and the classes their operations hold, as the operations
  // nested in operations
  private static List<UMLAbstractClass> contextsOf(UMLModel umlModel, String path) {
    List<UMLAbstractClass> contexts = new ArrayList<>();
    Set<UMLAbstractClass> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    Deque<UMLAbstractClass> pending = new ArrayDeque<>();
    umlModel.getClassList().stream().filter(umlClass -> umlClass.getLocationInfo().getFilePath().equals(path)).forEach(pending::add);
    while (!pending.isEmpty()) {
      UMLAbstractClass context = pending.poll();
      if (!context.getLocationInfo().getFilePath().equals(path) || !seen.add(context)) {
        continue;
      }
      contexts.add(context);
      pending.addAll(context.getAnonymousClassList());
      context.getAttributes().forEach(attribute -> pending.addAll(attribute.getAnonymousClassList()));
      for (UMLOperation operation : operationsOf(context)) {
        pending.addAll(operation.getNestedClasses());
        pending.addAll(operation.getAnonymousClassList());
      }
    }
    return contexts;
  }

  static List<UMLOperation> operationsOf(UMLAbstractClass context) {
    List<UMLOperation> operations = new ArrayList<>();
    Deque<UMLOperation> pending = new ArrayDeque<>(context.getOperations());
    while (!pending.isEmpty()) {
      UMLOperation operation = pending.poll();
      operations.add(operation);
      pending.addAll(operation.getNestedOperations());
    }
    return operations;
  }

  // A class, an operation, an attribute, a variable or a parameter (of its operation), with the ranges of its code:
  // its location and the location trimmed of the whitespace around it, which the tree of the code may span instead (the
  // ASTDiff layer, see the TODO atop HunkNetwork)
  private record Declared(Set<Range> ranges, Object element, @Nullable UMLOperation operation) {
  }

  private static Set<Range> ranges(List<LocationInfo> locations, @Nullable String content) {
    Set<Range> ranges = new HashSet<>();
    for (LocationInfo location : locations) {
      ranges.add(new Range(location.getStartOffset(), location.getEndOffset()));
      if (content != null) {
        String trimmed = content.substring(location.getStartOffset(), location.getEndOffset()).trim();
        int start = content.indexOf(trimmed, location.getStartOffset());
        ranges.add(new Range(start, start + trimmed.length()));
      }
    }
    return ranges;
  }

  // A range of offsets of a file, start included, end excluded
  private record Range(int start, int end) {
  }

  // The classes, operations, attributes, variables and parameters the code declares: the ones the tree is the code of,
  // or any tree within it is when the tree is a change
  UMLs umls(SrcDst srcDst, String path, Tree tree, boolean context) {
    ensureIndexed(srcDst, path);
    Set<Range> trees = new HashSet<>();
    trees.add(new Range(tree.getPos(), tree.getEndPos()));
    if (!context) {
      tree.getDescendants().forEach(descendant -> trees.add(new Range(descendant.getPos(), descendant.getEndPos())));
    }

    UMLs umls = new UMLs();
    for (Declared declaration : declared.get(srcDst).getOrDefault(path, List.of())) {
      if (declaration.ranges().stream().noneMatch(trees::contains)) {
        continue;
      }
      if (declaration.element() instanceof UMLClass umlClass) {
        umls.umlClasses.add(umlClass);
      } else if (declaration.element() instanceof UMLOperation operation) {
        umls.umlOperations.add(operation);
      } else if (declaration.element() instanceof UMLAttribute attribute) {
        umls.umlAttributes.add(attribute);
      } else if (declaration.operation() != null) {
        umls.operationParameters.computeIfAbsent(declaration.operation(), operation -> new HashSet<>())
                .add((VariableDeclaration) declaration.element());
      } else {
        umls.variableDeclarations.add((VariableDeclaration) declaration.element());
      }
    }
    return umls;
  }

  // A statement or a comment RM gives in a body, with the composite holding it
  record Unit(LocationInfo location, @Nullable CompositeStatementObject parent, @Nullable AbstractStatement statement) {
  }

  private static final Set<LocationInfo.CodeElementType> BODIES = EnumSet.of(LocationInfo.CodeElementType.BLOCK,
          LocationInfo.CodeElementType.TRY_STATEMENT, LocationInfo.CodeElementType.CATCH_CLAUSE,
          LocationInfo.CodeElementType.FINALLY_BLOCK);

  // The statement of a body holding the tree: the innermost statement or comment holding it (a block is a body, not a
  // statement), or the statement holding that one when its composite does not hold it as a body, as the statement a
  // conditional runs without a block. A catch clause or a finally block is a part of its try, and a statement RM gives
  // within another statement of the body is a part of that one, as the switch expression a return returns
  @Nullable
  private Unit statementOf(SrcDst srcDst, String path, Tree tree) {
    Map<AbstractStatement, Unit> sideUnits = statementUnits.getOrDefault(srcDst, Map.of());
    Unit unit = null;
    for (Unit candidate : units.get(srcDst).getOrDefault(path, List.of())) {
      if (holds(candidate.location(), tree) && !candidate.location().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)
              && (unit == null || unit.location().subsumes(candidate.location()))) {
        unit = candidate;
      }
    }
    if (unit == null) {
      return null;
    }

    while (unit.parent() != null && !BODIES.contains(unit.parent().getLocationInfo().getCodeElementType())
            && sideUnits.containsKey(unit.parent())) {
      unit = sideUnits.get(unit.parent());
    }
    // RM leaves the try of any other composite unset
    if (unit.statement() instanceof CompositeStatementObject composite && composite.getTryContainer() != null
            && composite.getTryContainer().isPresent()
            && sideUnits.containsKey(composite.getTryContainer().get())) {
      unit = sideUnits.get(composite.getTryContainer().get());
    }
    if (unit.parent() != null) {
      for (AbstractStatement sibling : unit.parent().getStatements()) {
        LocationInfo siblingLocation = sibling.getLocationInfo();
        if (sibling != unit.statement() && siblingLocation.subsumes(unit.location()) && !unit.location().subsumes(siblingLocation)
                && sideUnits.containsKey(sibling)) {
          unit = sideUnits.get(sibling);
        }
      }
    }
    return unit;
  }

  private static void pushComment(Map<String, List<LocationInfo>> fileComments, Map<String, Set<Integer>> fileBlankLines,
                                  Set<Span> seen, UMLComment comment) {
    LocationInfo location = comment.getLocationInfo();
    if (seen.add(Span.of(location))) {
      fileComments.computeIfAbsent(location.getFilePath(), file -> new ArrayList<>()).add(location);
      // RM gives the text of a comment without its markers, a line of text for each line of the comment
      String[] text = comment.getText().split("\n", -1);
      Set<Integer> blank = fileBlankLines.computeIfAbsent(location.getFilePath(), file -> new HashSet<>());
      for (int line = location.getStartLine(); line <= location.getEndLine() && line - location.getStartLine() < text.length; line++) {
        if (text[line - location.getStartLine()].isBlank()) {
          blank.add(line);
        }
      }
    }
  }

  /** The lines of the comments of the file holding nothing but the markers of a comment, as RM gives their text. */
  Set<Integer> blankCommentLines(SrcDst srcDst, String path) {
    ensureIndexed(srcDst, path);
    return blankCommentLines.get(srcDst).getOrDefault(path, Set.of());
  }

  /** The package declaration and the imports of the file, as RM gives them with the classes of the file. */
  List<LocationInfo> fileParts(SrcDst srcDst, String path) {
    ensureIndexed(srcDst, path);
    return fileParts.get(srcDst).getOrDefault(path, List.of());
  }

  /** Whether the tree declares a class RM gives: a class, an interface, an enum, a record or an annotation type. */
  boolean declaresClass(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    UMLClass umlClass = innermost(classes.get(srcDst).getOrDefault(path, List.of()), tree, UMLClass::getLocationInfo, false);
    return umlClass != null && isDeclaredBy(tree, umlClass.getLocationInfo());
  }

  RMInfo locate(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    Unit statement = statementOf(srcDst, path, tree);
    UMLOperation operation = innermost(operations.get(srcDst).getOrDefault(path, List.of()), tree,
            UMLOperation::getLocationInfo, false);
    UMLClass umlClass = innermost(classes.get(srcDst).getOrDefault(path, List.of()), tree, UMLClass::getLocationInfo, false);
    UMLOperation declaredOperation = operation != null && isDeclaredBy(tree, operation.getLocationInfo()) ? operation : null;
    UMLClass declaredClass = umlClass != null && isDeclaredBy(tree, umlClass.getLocationInfo()) ? umlClass : null;

    // What a tree declares does not hold it
    UMLOperation holdingOperation = declaredOperation == null ? operation
            : innermost(operations.get(srcDst).getOrDefault(path, List.of()), tree, UMLOperation::getLocationInfo, true);
    UMLClass holdingClass = declaredClass == null ? umlClass
            : innermost(classes.get(srcDst).getOrDefault(path, List.of()), tree, UMLClass::getLocationInfo, true);

    List<Tree> header = declaredOperation != null ? operationHeader(declaredOperation, tree)
            : declaredClass != null ? classHeader(srcDst, declaredClass, tree) : List.of();
    List<Tree> typeHeader = holdingClass == null ? List.of()
            : classHeader(srcDst, holdingClass, outermostWithin(tree, holdingClass.getLocationInfo()));
    List<LocationInfo> leading = leadingParts.get(srcDst).getOrDefault(path, List.of());
    Tree declarationTree = declarationOf(srcDst, path, tree);
    BodyStart bodyStart = bodyStart(srcDst, path, tree, leading);
    return new RMInfo(statement == null ? null : statement.statement(), statement == null ? null : outermostWithin(tree, statement.location()),
            holdingOperation, holdingClass, typeHeader, declaredOperation, declaredClass, header, signatureStart(tree, leading),
            bodyStart != null, bodyStart == null ? null : bodyStart.from(), simpleStatement(srcDst, path, tree),
            declarationTree, fileParts.get(srcDst).getOrDefault(path, List.of()));
  }

  // The innermost statement RM holds the tree in, the composite statement itself for a tree of its condition; none for
  // a tree of no body, as an initializer of a field
  @Nullable
  Tree innermostStatement(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    Unit innermost = null;
    for (Unit unit : units.get(srcDst).getOrDefault(path, List.of())) {
      if (unit.statement() != null && holds(unit.location(), tree)
              && !unit.location().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)
              && (innermost == null || innermost.location().subsumes(unit.location()))) {
        innermost = unit;
      }
    }
    return innermost == null ? null : outermostWithin(tree, innermost.location());
  }

  // The statement RM gives at the tree, if any
  @Nullable
  AbstractStatement statementAt(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    for (Unit unit : units.get(srcDst).getOrDefault(path, List.of())) {
      if (unit.statement() != null && isDeclaredBy(tree, unit.location())) {
        return unit.statement();
      }
    }
    return null;
  }

  /** The innermost statement of the revision holding the code at the location (see {@link #statementHolding}). */
  @Nullable
  AbstractStatement statementHolding(SrcDst srcDst, LocationInfo location) {
    return statementHolding(srcDst, location.getFilePath(), location);
  }

  // The innermost statement RM holds the tree in, a composite statement for a tree of its header; none for a tree of no
  // body, as an initializer of a field
  @Nullable
  AbstractStatement statementHolding(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    Unit innermost = null;
    for (Unit unit : units.get(srcDst).getOrDefault(path, List.of())) {
      if (unit.statement() != null && holds(unit.location(), tree)
              && !unit.location().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)
              && (innermost == null || innermost.location().subsumes(unit.location()))) {
        innermost = unit;
      }
    }
    return innermost == null ? null : innermost.statement();
  }

  // The innermost statement of the file RM holds the code at the location in, a composite statement for code of its
  // header; none for code of no body
  @Nullable
  AbstractStatement statementHolding(SrcDst srcDst, String path, LocationInfo location) {
    ensureIndexed(srcDst, path);
    Unit innermost = null;
    for (Unit unit : units.get(srcDst).getOrDefault(path, List.of())) {
      if (unit.statement() != null && unit.location().subsumes(location)
              && !unit.location().getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)
              && (innermost == null || innermost.location().subsumes(unit.location()))) {
        innermost = unit;
      }
    }
    return innermost == null ? null : innermost.statement();
  }

  // Whether the tree lies in a doc comment
  boolean isInDocComment(SrcDst srcDst, String path, Tree tree) {
    ensureIndexed(srcDst, path);
    return docComments.get(srcDst).getOrDefault(path, List.of()).stream().anyMatch(doc -> holds(doc, tree));
  }

  // The class (or the anonymous class) holding the code at the location most closely
  @Nullable
  UMLAbstractClass ownerOf(SrcDst srcDst, LocationInfo location) {
    String path = location.getFilePath();
    ensureIndexed(srcDst, path);
    UMLAbstractClass owner = null;
    for (UMLAbstractClass candidate : owners.get(srcDst).getOrDefault(path, List.of())) {
      if (candidate.getLocationInfo().subsumes(location) && (owner == null || owner.getLocationInfo().subsumes(candidate.getLocationInfo()))) {
        owner = candidate;
      }
    }
    return owner;
  }

  // The operations named so of the class (or the anonymous class) holding the tree most closely
  long operationsNamed(SrcDst srcDst, String path, Tree tree, String name) {
    ensureIndexed(srcDst, path);
    UMLAbstractClass owner = innermost(owners.get(srcDst).getOrDefault(path, List.of()), tree, UMLAbstractClass::getLocationInfo, false);
    return owner == null ? 0 : owner.getOperations().stream().filter(operation -> operation.getName().equals(name)).count();
  }

  private record BodyStart(@Nullable Tree from) {
  }

  // Where the body the tree is, if it is one, is printed from: the start of the code it is the body of, or itself
  @Nullable
  private BodyStart bodyStart(SrcDst srcDst, String path, Tree tree, List<LocationInfo> leading) {
    for (Body body : bodies.get(srcDst).getOrDefault(path, List.of())) {
      if (body.location().getStartOffset() == tree.getPos() && body.location().getEndOffset() == tree.getEndPos()) {
        if (body.owner() == null) {
          return new BodyStart(null);
        }
        Tree owner = outermostWithin(tree, body.owner());
        return new BodyStart(body.declaration() ? signatureStart(owner, leading) : owner);
      }
    }

    // RM gives the statements of the body of a try or a catch clause to the try or the catch clause itself
    for (Unit unit : units.get(srcDst).getOrDefault(path, List.of())) {
      if (!(unit.statement() instanceof CompositeStatementObject composite) || !holds(unit.location(), tree)
              || tree.getParent() == null || tree.getParent() != outermostWithin(tree, unit.location())) {
        continue;
      }
      List<Unit> children = childUnits.getOrDefault(composite, List.of());
      if (!children.isEmpty() && children.stream().allMatch(child -> holds(tree, child.location()))) {
        return new BodyStart(tree.getParent());
      }
    }
    return null;
  }

  // The declaration, expression, return or throw statement, or the field declaration, an expression is printed with,
  // unless the expression is it or lies in one of its block lambdas or anonymous classes
  @Nullable
  private Tree simpleStatement(SrcDst srcDst, String path, Tree tree) {
    SimpleStatement statement = null;
    for (SimpleStatement candidate : simpleStatements.get(srcDst).getOrDefault(path, List.of())) {
      if (holds(candidate.location(), tree) && (statement == null || statement.location().subsumes(candidate.location()))) {
        statement = candidate;
      }
    }
    if (statement == null || isDeclaredBy(tree, statement.location())
            || statement.later().stream().anyMatch(later -> holds(later, tree))) {
      return null;
    }
    if (statement.type() != null && !SIMPLE.contains(statement.type())) {
      return null;
    }
    return outermostWithin(tree, statement.location());
  }

  private static final Set<LocationInfo.CodeElementType> SIMPLE = EnumSet.of(LocationInfo.CodeElementType.VARIABLE_DECLARATION_STATEMENT,
          LocationInfo.CodeElementType.EXPRESSION_STATEMENT, LocationInfo.CodeElementType.RETURN_STATEMENT,
          LocationInfo.CodeElementType.THROW_STATEMENT);

  // All of an operation but its body
  private static List<Tree> operationHeader(UMLOperation operation, Tree declaration) {
    if (operation.getBody() == null) {
      return declaration.getChildren();
    }
    LocationInfo body = operation.getBody().getCompositeStatement().getLocationInfo();
    return declaration.getChildren().stream().filter(child -> !holds(body, child)).toList();
  }

  // The parts of a class before its body, which opens at its first member, or at the first comment after the parts RM
  // gives of the header (its doc comment, annotations, modifiers, type parameters, record components and supertypes)
  private List<Tree> classHeader(SrcDst srcDst, UMLClass umlClass, Tree declaration) {
    LocationInfo location = umlClass.getLocationInfo();
    String path = location.getFilePath();

    List<LocationInfo> headerParts = new ArrayList<>();
    if (umlClass.getJavadoc() != null) {
      headerParts.add(umlClass.getJavadoc().getLocationInfo());
    }
    umlClass.getAnnotations().forEach(annotation -> headerParts.add(annotation.getLocationInfo()));
    umlClass.getModifiers().forEach(modifier -> headerParts.add(modifier.getLocationInfo()));
    umlClass.getTypeParameters().forEach(typeParameter -> headerParts.add(typeParameter.getLocationInfo()));
    if (umlClass.getSuperclass() != null) {
      headerParts.add(umlClass.getSuperclass().getLocationInfo());
    }
    umlClass.getImplementedInterfaces().forEach(supertype -> headerParts.add(supertype.getLocationInfo()));
    umlClass.getAttributes().stream().filter(attribute -> attribute instanceof UMLRecordComponent)
            .forEach(component -> headerParts.add(component.getLocationInfo()));
    int headerEnd = headerParts.stream().filter(Objects::nonNull).mapToInt(LocationInfo::getEndOffset).max()
            .orElse(location.getStartOffset());

    List<LocationInfo> members = new ArrayList<>();
    umlClass.getOperations().forEach(operation -> members.add(operation.getLocationInfo()));
    umlClass.getInitializers().forEach(initializer -> members.add(initializer.getLocationInfo()));
    umlClass.getAttributes().stream().filter(attribute -> !(attribute instanceof UMLRecordComponent))
            .forEach(attribute -> members.add(RMCode.fieldDeclaration(attribute)));
    umlClass.getEnumConstants().forEach(enumConstant -> members.add(enumConstant.getLocationInfo()));
    classes.get(srcDst).getOrDefault(path, List.of()).stream()
            .filter(nested -> nested != umlClass && location.subsumes(nested.getLocationInfo()))
            .forEach(nested -> members.add(nested.getLocationInfo()));
    comments.get(srcDst).getOrDefault(path, List.of()).stream()
            .filter(comment -> location.subsumes(comment) && headerEnd < comment.getStartOffset())
            .forEach(members::add);

    int bodyStart = Stream.concat(members.stream().filter(member -> location.subsumes(member)).map(LocationInfo::getStartOffset),
            Stream.of(location.getEndOffset())).min(Integer::compare).orElseThrow();
    return declaration.getChildren().stream().filter(child -> child.getPos() < bodyStart).toList();
  }
}
