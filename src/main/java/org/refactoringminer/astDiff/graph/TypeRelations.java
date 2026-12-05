package org.refactoringminer.astDiff.graph;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import java.util.*;
import java.util.Map.Entry;
import javax.annotation.Nullable;
import org.jgrapht.Graph;

/**
 * The relations of changes to the types they create, name, extend or implement, and to the types whose headers they rely
 * on (the exceptions a catch or a throws clause names, a supertype a changed clause names).
 */
final class TypeRelations {
  private final UMLModelDiff modelDiff;
  private final RMIndex rmIndex;
  private final RMLinks rmLinks;
  private final ReceiverTypeResolver receiverTypeResolver;
  private final Graph<Node, Edge> graph;
  private final NetworkGraph network;
  private final CodeTrees codeTrees;
  private final ChangeLocator locator;
  private final TypeHeaders typeHeaders;

  TypeRelations(NetworkContext shared) {
    this.modelDiff = shared.modelDiff();
    this.rmIndex = shared.rmIndex();
    this.rmLinks = shared.rmLinks();
    this.receiverTypeResolver = shared.receiverTypeResolver();
    this.graph = shared.graph();
    this.network = shared.network();
    this.codeTrees = shared.codeTrees();
    this.locator = shared.locator();
    this.typeHeaders = shared.typeHeaders();
  }

  void processClassLevelRelations() {
    // Class Instance Creation
    List<Node> nodes = graph.vertexSet().stream().filter(node -> !node.isContext() && !node.isExtension()).toList();
    for (Node node : nodes) {
      if (node.getUMLs() == null) {
        continue;
      }

      Set<AbstractCall> creations = new HashSet<>();

      for (UMLOperation umlOperation : node.getUMLs().umlOperations) {
        creations.addAll(umlOperation.getAllCreations());
      }
      for (UMLAttribute umlAttribute : node.getUMLs().umlAttributes) {
        creations.addAll(umlAttribute.getAllCreations());
      }

      Set<UMLAbstractClass> createdClasses = new HashSet<>();

      for (AbstractCall creation : creations) {
        UMLAbstractClass createdClass = createdClass(node.getSrcDst(), creation);
        if (createdClass == null) {
          continue;
        }

        createdClasses.add(createdClass);
      }

      // A class literal hands the class to the code using it, as a creation does.
      // RM gap: RM gives a type literal as its text only, with no type, so the class is read from the class literal
      // syntax of the language (LanguageKnowledge.Language#classLiteral: Java `Name.class`, Kotlin `Name::class`)
      for (UMLOperation umlOperation : node.getUMLs().umlOperations) {
        if (umlOperation.getBody() == null) {
          continue;
        }
        for (AbstractCodeFragment statement : umlOperation.getBody().getCompositeStatement().getAllStatements()) {
          for (LeafExpression typeLiteral : statement.getTypeLiterals()) {
            LanguageKnowledge.ClassLiteral classLiteral = LanguageKnowledge.of(typeLiteral.getLANG()).classLiteral();
            String literalClassName = classLiteral == null ? null : classLiteral.className(typeLiteral.getString());
            UMLAbstractClass literalClass = literalClassName == null ? null
                    : namedClass(node.getSrcDst(), literalClassName, null, typeLiteral.getLocationInfo());
            if (literalClass != null) {
              createdClasses.add(literalClass);
            }
          }
        }
      }

      // The code creating an instance of a class, or handing it on, relies on what the class is: its declaration, which
      // reads by its header where its change is not printed. A class whose node is a context (a class holding changes,
      // as one gaining a method) is no change of its own: relied on, the context would be presented as one, the class of
      // both revisions against each other, burying its changes among hundreds of lines of the same text (es_114990, six
      // query builders printed whole for one new method each, 82k of 104k tokens; rocketmq_9048 DefaultMQAdminExt).
      // Such code reads the class as it reads an unchanged one, by the constructor it calls (see
      // DependencyRelations#processExtensions) and the changes it uses, as processCreations does
      Map<Node, Set<Tree>> classNodes = new LinkedHashMap<>();

      for (UMLAbstractClass createdClass : createdClasses) {
        Node classNode = typeHeaders.getClassNode(createdClass, node.getSrcDst());
        if (classNode == null || classNode.isContext()) {
          continue;
        }
        Tree declaration = codeTrees.declarationTree(node.getSrcDst(), createdClass.getLocationInfo());
        Set<Tree> declarations = classNodes.computeIfAbsent(classNode, key -> new LinkedHashSet<>());
        if (declaration != null) {
          declarations.add(declaration);
        }
      }

      for (Entry<Node, Set<Tree>> classNode : classNodes.entrySet()) {
        if (!classNode.getKey().equals(node)) {
          graph.addEdge(classNode.getKey(), node, new Edge(EdgeType.DEF_USE, classNode.getValue().isEmpty() ? null : classNode.getValue()));
        }
      }
    }

    processCreations(SrcDst.SRC);
    processCreations(SrcDst.DST);

    // extends and implements
    processGeneralizations(SrcDst.SRC);
    processRealizations(SrcDst.SRC);
    processGeneralizations(SrcDst.DST);
    processRealizations(SrcDst.DST);
  }

  // The class a creation creates (see namedClass)
  @Nullable
  private UMLAbstractClass createdClass(SrcDst srcDst, AbstractCall creation) {
    return namedClass(srcDst, creation.getName(), creation instanceof ObjectCreation objectCreation ? objectCreation.getType() : null,
            creation.getLocationInfo());
  }

  // The class of the model a creation or a class literal names, as the language resolves the name from the code naming
  // it. In Java a simple name names first a member type of the class using it or of a class enclosing that class, before
  // the imports (JLS 6.4.1, 6.5.5.1): the GroupingState an aggregator creates is its own nested class. Looked up by its
  // name over the model, the first class whose name ends so, the GroupingState of another aggregator, made the new
  // aggregators of es_109386 read as building on the Int one, a chapter relying on another for two headers it never uses.
  // The class is looked up among the classes of the model, attaching no file: a class of a file the model does not hold
  // holds no change to relate to. Code outside any class looks the name up over the model
  @Nullable
  private UMLAbstractClass namedClass(SrcDst srcDst, String name, @Nullable UMLType type, LocationInfo location) {
    UMLModel umlModel = srcDst.model(modelDiff);
    UMLAbstractClass context = rmIndex.ownerOf(srcDst, location);
    if (context == null) {
      return srcDst.equals(SrcDst.SRC) ? modelDiff.findClassInParentModel(name) : modelDiff.findClassInChildModel(name);
    }
    UMLType named = type != null ? type : UMLType.extractTypeObject(name, context.getLANG());
    return receiverTypeResolver.modelClassOf(new ReceiverTypeResolver.ReceiverType(named, context), umlModel);
  }

  // A creation in changed code relies on the class it creates as a whole changed member creating it does, so a changed
  // class declaration is used by the changes holding a creation of it, such as removed code creating a removed record.
  // The creations of initializers count as those of operations and fields: a static block registering a new rule
  // (`new ResolveLookup()` in the batches of the Analyzer of es_107987) tells the reviewer of the rule when it runs, and
  // the reviewer of the block what it registers
  private void processCreations(SrcDst srcDst) {
    UMLModel umlModel = srcDst.model(modelDiff);
    for (UMLClass umlClass : umlModel.getClassList()) {
      List<AbstractCall> creations = new ArrayList<>();
      for (UMLOperation operation : umlClass.getOperations()) {
        creations.addAll(operation.getAllCreations());
      }
      for (UMLAttribute attribute : umlClass.getAttributes()) {
        creations.addAll(attribute.getAllCreations());
      }
      for (UMLInitializer initializer : umlClass.getInitializers()) {
        if (initializer.getBody() != null) {
          creations.addAll(initializer.getBody().getAllCreations());
        }
      }

      for (AbstractCall creation : creations) {
        // the changes first: most creations of the model reach none, and naming the class may parse files to look it up
        LocationInfo location = creation.getLocationInfo();
        List<Node> creatingChanges = locator.findReachedChanges(location.getFilePath(), srcDst, location.getStartOffset(), location.getEndOffset());
        if (creatingChanges.isEmpty()) {
          continue;
        }
        UMLAbstractClass createdClass = createdClass(srcDst, creation);
        Node classNode = createdClass == null ? null : typeHeaders.getClassNode(createdClass, srcDst);
        if (classNode == null || classNode.isContext()) {
          continue;
        }

        for (Node creatingChange : creatingChanges) {
          if (!creatingChange.isDescendantOf(classNode)) {
            network.addDefUse(classNode, creatingChange, codeTrees.declarationTree(srcDst, createdClass.getLocationInfo()));
          }
        }
      }
    }
  }

  private void processGeneralizations(SrcDst srcDst) {
    UMLModel umlModel =
            srcDst.model(modelDiff);
    for (UMLGeneralization generalization : umlModel.getGeneralizationList()) {
      UMLClass child = generalization.getChild();

      Node childClassNode = typeHeaders.getClassNode(child, srcDst);
      if (childClassNode == null) {
        continue;
      }

      UMLAbstractClass parentClass = srcDst.equals(SrcDst.SRC) ? modelDiff.findClassInParentModel(generalization.getParent())
              : modelDiff.findClassInChildModel(generalization.getParent());
      if (parentClass == null) {
        continue;
      }

      Node parentClassNode = typeHeaders.getClassNode(parentClass, srcDst);
      if (parentClassNode == null) {
        continue;
      }

      addSupertypeUse(parentClassNode, childClassNode, parentClass, srcDst);
    }
  }

  // A class relies on the type it extends or implements by its declaration: what the type is (its header), and with the
  // relations of overrides and calls (see OverrideRelations#processOverrides, DeclarationUses#processDefUse), the
  // members it implements and calls. A chapter not holding the change of the type then prints those, the contract the
  // class fulfills, rather than the whole change: each of three tests of es_109386 read the 366 lines of the new
  // BucketedSortTestCase they extend, 4.3k of their 5.7k tokens, of which they implement and call a few members
  private void addSupertypeUse(Node supertypeNode, Node subtypeNode, UMLAbstractClass supertype, SrcDst srcDst) {
    network.addDefUse(supertypeNode, subtypeNode, codeTrees.declarationTree(srcDst, supertype.getLocationInfo()));
  }

  private void processRealizations(SrcDst srcDst) {
    UMLModel umlModel =
            srcDst.model(modelDiff);
    for (UMLRealization realization : umlModel.getRealizationList()) {
      UMLClass child = realization.getClient();

      Node childClassNode = typeHeaders.getClassNode(child, srcDst);
      if (childClassNode == null) {
        continue;
      }

      UMLAbstractClass parentClass = srcDst.equals(SrcDst.SRC) ? modelDiff.findClassInParentModel(realization.getSupplier())
              : modelDiff.findClassInChildModel(realization.getSupplier());
      if (parentClass == null) {
        continue;
      }

      Node parentClassNode = typeHeaders.getClassNode(parentClass, srcDst);
      if (parentClassNode == null) {
        continue;
      }

      addSupertypeUse(parentClassNode, childClassNode, parentClass, srcDst);
    }
  }

  // Types the changes rely on by what their headers say, read by their headers (see TypeHeaders#typeHeaderNodes):
  // - the type a catch clause the changes edit catches, and a type the throws clause of a method declares where the
  //   changes edit it, with the superclasses of that type the repository declares: they tell whether the exception is
  //   checked, and which exceptions the catch takes, as the reviewer asking whether a TaskCancelledException is a
  //   runtime exception (es_123438), down to the class of the platform the last of them extends. A member the changes
  //   write whole declares its exceptions anew, which no existing code throws or catches differently for: the compiler
  //   holds a new method to its checked exceptions, and their headers would only repeat `extends Exception` for every
  //   type of a throws clause copied from an overload; nor does a type the method declared before, as a throws clause
  //   only rewrapped (rocketmq_9153)
  // - a supertype a changed extends or implements clause names, when the changes add that type whole: the new class
  //   serves the classes now extending it, which read after it (es_107947 AbstractConfigurationFunctionTestCase). The
  //   header of an unchanged supertype tells nothing the clause does not, but its own supertypes
  // A method a class newly declares or no longer declares relies on its header too (see
  // OverrideRelations#processRemovedOverrides)
  void processTypeHeaders() {
    SrcDst srcDst = SrcDst.DST;
    UMLModel umlModel = modelDiff.getChildModel();
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      List<UMLType> supertypes = new ArrayList<>();
      if (umlClass.getSuperclass() != null) {
        supertypes.add(umlClass.getSuperclass());
      }
      supertypes.addAll(umlClass.getImplementedInterfaces());
      for (UMLType supertype : supertypes) {
        LocationInfo reference = supertype.getLocationInfo();
        if (reference == null) {
          continue;
        }
        List<Node> referencing = locator.findReachedChanges(reference.getFilePath(), srcDst, reference.getStartOffset(), reference.getEndOffset());
        if (referencing.isEmpty()) {
          continue;
        }
        UMLAbstractClass superClass = receiverTypeResolver.resolveAttachedClass(supertype, umlClass, umlModel);
        Node superClassNode = superClass == null ? null : typeHeaders.getClassNode(superClass, srcDst);
        if (superClassNode == null || superClassNode.isContext()) {
          continue;
        }
        for (Node change : referencing) {
          if (change != superClassNode && !change.isDescendantOf(superClassNode)) {
            addSupertypeUse(superClassNode, change, superClass, srcDst);
          }
        }
      }
    }

    Map<LocationInfo, UMLAbstractClass> exceptionTypes = new LinkedHashMap<>();
    Map<LocationInfo, UMLType> writtenTypes = new HashMap<>();
    Map<LocationInfo, LocationInfo> members = new HashMap<>();
    // The methods of the revision before RM matches the methods of this one to, whose throws clauses tell what is new
    Map<VariableDeclarationContainer, VariableDeclarationContainer> before = new IdentityHashMap<>();
    List<UMLAbstractClassDiff> classDiffs = rmLinks.classDiffs();
    classDiffs.forEach(classDiff -> classDiff.getOperationBodyMapperList()
            .forEach(mapper -> before.put(mapper.getContainer2(), mapper.getContainer1())));
    for (UMLClass umlClass : new ArrayList<>(umlModel.getClassList())) {
      for (UMLOperation operation : umlClass.getOperations()) {
        Set<String> declaredBefore = new HashSet<>();
        if (before.get(operation) instanceof UMLOperation previous) {
          previous.getThrownExceptionTypes().forEach(thrown -> declaredBefore.add(thrown.getClassType()));
        }
        for (UMLType thrown : operation.getThrownExceptionTypes()) {
          if (declaredBefore.contains(thrown.getClassType())) {
            continue;
          }
          exceptionTypes.put(thrown.getLocationInfo(), umlClass);
          writtenTypes.put(thrown.getLocationInfo(), thrown);
          members.put(thrown.getLocationInfo(), operation.getLocationInfo());
        }
      }
      String path = umlClass.getLocationInfo().getFilePath();
      for (CompositeStatementObject clause : rmIndex.catchClauses(srcDst, path)) {
        for (VariableDeclaration caught : clause.getVariableDeclarations()) {
          UMLType type = caught.getType();
          if (type == null || !umlClass.getLocationInfo().subsumes(clause.getLocationInfo())) {
            continue;
          }
          UMLAbstractClass context = rmIndex.ownerOf(srcDst, clause.getLocationInfo());
          LocationInfo member = umlClass.getOperations().stream().map(UMLOperation::getLocationInfo)
                  .filter(location -> location.subsumes(clause.getLocationInfo())).findFirst().orElse(umlClass.getLocationInfo());
          for (UMLType alternative : type instanceof ListCompositeType union ? union.getTypes() : List.of(type)) {
            exceptionTypes.put(alternative.getLocationInfo(), context == null ? umlClass : context);
            writtenTypes.put(alternative.getLocationInfo(), alternative);
            members.merge(alternative.getLocationInfo(), member, (known, other) -> known.subsumes(other) ? other : known);
          }
        }
      }
    }
    for (Entry<LocationInfo, UMLAbstractClass> exceptionType : exceptionTypes.entrySet()) {
      LocationInfo written = exceptionType.getKey();
      if (written == null) {
        continue;
      }
      LocationInfo member = members.get(written);
      List<Node> relying = locator.findReachedChanges(written.getFilePath(), srcDst, written.getStartOffset(), written.getEndOffset()).stream()
              .filter(change -> member == null || member.getStartOffset() < change.getTree().getPos()
                      || change.getTree().getEndPos() < member.getEndOffset()).toList();
      if (relying.isEmpty()) {
        continue;
      }
      UMLType type = writtenTypes.get(written);
      UMLAbstractClass context = exceptionType.getValue();
      Set<UMLAbstractClass> visited = Collections.newSetFromMap(new IdentityHashMap<>());
      for (UMLAbstractClass exceptionClass = receiverTypeResolver.resolveAttachedClass(type, context, umlModel);
           exceptionClass != null && visited.add(exceptionClass); ) {
        for (Node header : typeHeaders.typeHeaderNodes(exceptionClass, srcDst)) {
          for (Node change : relying) {
            if (header != change && !change.isDescendantOf(header)) {
              network.addDefUse(header, change);
            }
          }
        }
        UMLType superclass = exceptionClass.getSuperclass();
        exceptionClass = superclass == null ? null : receiverTypeResolver.resolveAttachedClass(superclass, exceptionClass, umlModel);
      }
    }
  }
}
