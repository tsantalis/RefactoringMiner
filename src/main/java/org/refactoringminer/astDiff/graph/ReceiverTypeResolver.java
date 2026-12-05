package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.diff.UMLModelDiff;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.IntPredicate;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.annotation.Nullable;

import org.refactoringminer.astDiff.graph.PlatformLibrary.LibraryClass;
import org.refactoringminer.astDiff.graph.PlatformLibrary.LibraryMethod;
import org.refactoringminer.util.PathFileUtils;

public class ReceiverTypeResolver {

  // The class type of RM's InferredType, which a type read again from its text has
  private static final String INFERRED_TYPE = new InferredType().getClassType();
  // How RM's WildcardType gives a wildcard bounding no type, as its text and its class type, and the text a wildcard with
  // a lower bound starts with: RM gives no accessor for the bound of a wildcard, so these are read from RM's own forms
  private static final WildcardType UNBOUNDED_WILDCARD = new WildcardType(null, false);
  private static final String LOWER_BOUNDED_WILDCARD = new WildcardType(new InferredType(), false).toQualifiedString()
          .replace(new InferredType().toQualifiedString(), "");
  private final UMLModelDiff modelDiff;
  private final RepositoryStateFiles repositoryStateFiles;
  private final FilePathResolver filePathResolver;
  // The files of the revision of the parent model, which has the files the change deletes and not the ones it adds
  private final FilePathResolver parentFilePathResolver;
  // The classes of the parent model that the child model does not have: the code of the changed files before the change
  private Set<UMLAbstractClass> parentOnlyClasses;
  @Nullable
  private final ContentsContexts contentsContexts;
  private final Map<Object, NodePool> nodePools = new IdentityHashMap<>();
  private final Map<UMLAnonymousClass, UMLType> anonymousSupertypes = new IdentityHashMap<>();
  // The classes of the models by file, looked up on every binding
  private final ModelFiles modelFiles = new ModelFiles();

  public ReceiverTypeResolver(UMLModelDiff modelDiff, RepositoryStateFiles repositoryStateFiles) {
    this(modelDiff, repositoryStateFiles, null);
  }

  public ReceiverTypeResolver(UMLModelDiff modelDiff, RepositoryStateFiles repositoryStateFiles,
                              @Nullable ContentsContexts contentsContexts) {
    this(modelDiff, repositoryStateFiles, null, Set.of(), contentsContexts);
  }

  /**
   * @param parentRepositoryStateFiles the files of the revision of the parent model, when the given files are of the
   *                                   child model's revision and the change adds, deletes or renames files; names in the
   *                                   code of the parent model are resolved among them
   * @param differingPaths             the paths whose files differ between the two revisions or exist in one only; the
   *                                   other files are parsed once for both
   */
  public ReceiverTypeResolver(UMLModelDiff modelDiff, RepositoryStateFiles repositoryStateFiles,
                              @Nullable RepositoryStateFiles parentRepositoryStateFiles, Set<String> differingPaths,
                              @Nullable ContentsContexts contentsContexts) {
    this.modelDiff = modelDiff;
    this.repositoryStateFiles = repositoryStateFiles;
    // The files the change alters are read from the models, which hold their classes, rather than parsed again
    this.filePathResolver = new FilePathResolver(repositoryStateFiles, differingPaths,
            path -> modelFiles.classesOf(modelDiff.getChildModel(), path));
    this.parentFilePathResolver = parentRepositoryStateFiles == null ? filePathResolver
            : new FilePathResolver(parentRepositoryStateFiles, filePathResolver, differingPaths,
            path -> modelFiles.classesOf(modelDiff.getParentModel(), path));
    this.contentsContexts = contentsContexts;
  }

  // The binding rules of each language, made for this resolver once (see BindingRules); none for a language without
  private final Map<Constants, Optional<BindingRules>> bindingRules = new EnumMap<>(Constants.class);

  @Nullable
  private BindingRules rules(Constants language) {
    return bindingRules.computeIfAbsent(language, key -> Optional.ofNullable(LanguageKnowledge.of(key).bindingRules())
            .map(factory -> factory.apply(this))).orElse(null);
  }

  // The candidate the call binds to, as the rules of the language of the code decide; none without rules
  @Nullable
  Candidate selectCandidate(AbstractCall call, List<Candidate> candidates, ReceiverScope scope) {
    BindingRules rules = rules(scope.context().getLANG());
    return rules == null ? null : rules.selectCandidate(call, candidates, scope);
  }

  private List<Candidate> unqualifiedCandidates(String name, ReceiverScope scope) {
    BindingRules rules = rules(scope.context().getLANG());
    return rules == null ? List.of() : rules.unqualifiedCandidates(name, scope);
  }

  // Whether a field of a supertype is a member of the subtypes, as the rules of the language of its class tell
  private boolean inherits(UMLAttribute field) {
    BindingRules rules = rules(PathFileUtils.getLang(field.getLocationInfo().getFilePath()));
    return rules != null && rules.inherits(field);
  }

  // The class and its supertypes, in the order of the rules of the language of the class; the class alone without rules
  void walkHierarchy(ClassRef start, UMLModel umlModel, Predicate<ClassRef> visitor, Consumer<ReceiverType> externalVisitor) {
    BindingRules rules = rules(start.umlClass().getLANG());
    if (rules == null) {
      visitor.test(start);
      return;
    }
    rules.walkHierarchy(start, umlModel, visitor, externalVisitor);
  }

  @Nullable
  private ReceiverType getLambdaParameterType(VariableDeclaration parameter, VariableDeclarationContainer container, ReceiverScope scope) {
    BindingRules rules = rules(scope.context().getLANG());
    return rules == null ? null : rules.getLambdaParameterType(parameter, container, scope);
  }

  @Nullable
  private ReceiverType inferTypeParameter(UMLOperation operation, @Nullable ClassRef declaring, String typeParameter, AbstractCall call,
                                          ReceiverScope scope) {
    BindingRules rules = rules(scope.context().getLANG());
    return rules == null ? null : rules.inferTypeParameter(operation, declaring, typeParameter, call, scope);
  }

  /**
   * The methods of the supertypes of its class that the operation overrides or implements, as the rules of the language
   * of the class tell (see BindingRules); none without rules.
   */
  public List<UMLOperation> findOverridden(UMLOperation operation, UMLAbstractClass declaring, UMLModel umlModel) {
    BindingRules rules = rules(declaring.getLANG());
    return rules == null ? List.of() : rules.findOverridden(operation, declaring, umlModel);
  }

  @Nullable
  private UMLOperation dispatchTarget(UMLOperation called, UMLAbstractClass runtime, UMLModel umlModel) {
    BindingRules rules = rules(runtime.getLANG());
    return rules == null ? null : rules.dispatchTarget(called, runtime, umlModel);
  }

  @Nullable
  private UMLOperation dispatchTarget(String name, int arity, UMLAbstractClass runtime, UMLModel umlModel) {
    BindingRules rules = rules(runtime.getLANG());
    return rules == null ? null : rules.dispatchTarget(name, arity, runtime, umlModel);
  }

  @Nullable
  private ClassRef memberType(ReceiverType receiverType, UMLModel umlModel) {
    BindingRules rules = rules(receiverType.context().getLANG());
    return rules == null ? null : rules.memberType(receiverType, umlModel);
  }

  @Nullable
  private Map.Entry<UMLOperation, ClassRef> functionalMethod(ClassRef functionalInterface, UMLModel umlModel) {
    BindingRules rules = rules(functionalInterface.umlClass().getLANG());
    return rules == null ? null : rules.functionalMethod(functionalInterface, umlModel);
  }

  // The files a name in the code of the class refers to are the ones of the revision of that code: a class of the
  // parent model only is code before the change, the other classes are in both revisions or after the change
  FilePathResolver filePathResolver(UMLAbstractClass context) {
    if (parentFilePathResolver == filePathResolver) {
      return filePathResolver;
    }
    if (parentOnlyClasses == null) {
      Set<UMLAbstractClass> childClasses = Collections.newSetFromMap(new IdentityHashMap<>());
      for (UMLClass umlClass : modelDiff.getChildModel().getClassList()) {
        childClasses.add(umlClass);
        childClasses.addAll(umlClass.getAnonymousClassList());
      }
      parentOnlyClasses = Collections.newSetFromMap(new IdentityHashMap<>());
      for (UMLClass umlClass : modelDiff.getParentModel().getClassList()) {
        List<UMLAbstractClass> classes = new ArrayList<>(List.of(umlClass));
        classes.addAll(umlClass.getAnonymousClassList());
        classes.stream().filter(parentClass -> !childClasses.contains(parentClass)).forEach(parentOnlyClasses::add);
      }
    }
    return parentOnlyClasses.contains(context) ? parentFilePathResolver : filePathResolver;
  }

  @Nullable
  public ReceiverType resolveInvocationReceiver(AbstractCall invocation, UMLAbstractClass context, UMLModel umlModel) {
    return getCallReceiverType(invocation, scopeOf(invocation.getContainer(), invocation.getLocationInfo(), context, umlModel));
  }

  @Nullable
  public ReceiverType resolveVariableReceiver(LeafExpression variable, UMLAbstractClass context, UMLModel umlModel) {
    return getQualifierType(variable, scopeOf(variable.getContainer(), variable.getLocationInfo(), context, umlModel));
  }

  @Nullable
  public UMLOperation resolveInvocationTarget(AbstractCall call, UMLAbstractClass context, UMLModel umlModel) {
    UMLOperation target = bindInvocation(call, context, umlModel);
    // bound again once attached, to the operation of the model rather than of the file parsed to bind it
    return target != null && attach(Set.of(target.getLocationInfo().getFilePath())) ? bindInvocation(call, context, umlModel) : target;
  }

  /**
   * The operation the call binds to, as {@link #resolveInvocationTarget} gives it, without attaching the file declaring
   * it: an operation of the model when the model holds that file, else one of the file parsed to bind it.
   */
  @Nullable
  public UMLOperation bindInvocationTarget(AbstractCall call, UMLAbstractClass context, UMLModel umlModel) {
    return bindInvocation(call, context, umlModel);
  }

  /**
   * The component of a record class a call binding to no operation runs the accessor of: a record class declares an
   * accessor for each of its components, named as it and taking no argument, unless it declares one itself (JLS
   * 8.10.3), which RM represents as the component alone (UMLRecordComponent). The call is bound by its receiver's type,
   * as a call of a method is; null when the receiver is no record class of the model or has no such component.
   */
  @Nullable
  public UMLAttribute recordAccessorOf(AbstractCall call, UMLAbstractClass context, UMLModel umlModel) {
    if (!call.arguments().isEmpty() || call instanceof MethodReference || call.getExpression() == null) {
      return null;
    }
    ReceiverType type = resolveInvocationReceiver(call, context, umlModel);
    UMLAbstractClass owner = type == null ? null : modelClassOf(type, umlModel);
    return implicitAccessorOf(owner, call);
  }

  // The component a call of no argument on an instance of the class reads through the accessor the record declares
  // implicitly for it, null when the class is no record or declares that accessor itself (JLS 8.10.3)
  @Nullable
  private static UMLAttribute implicitAccessorOf(@Nullable UMLAbstractClass owner, AbstractCall call) {
    if (!(owner instanceof UMLClass record) || !record.isRecord() || !call.arguments().isEmpty()
            || record.getOperations().stream().anyMatch(operation -> operation.getName().equals(call.getName())
            && operation.getParameterTypeList().isEmpty())) {
      return null;
    }
    return record.getAttributes().stream().filter(attribute -> attribute instanceof UMLRecordComponent
            && attribute.getName().equals(call.getName())).findFirst().orElse(null);
  }

  /**
   * The record class a creation runs the canonical constructor of, which the record declares implicitly when it
   * declares no constructor taking its components (JLS 8.10.4): RM gives no operation for it, so the creation binds to
   * none, while the header of the record, naming each component in the order of the arguments, is what the creation
   * passes its arguments to. The file declaring the record is attached to the model, as for a call binding to a
   * declared constructor; null for a creation of any other class, or of a record declaring a constructor of that arity.
   */
  @Nullable
  public UMLClass canonicalRecordOf(AbstractCall call, UMLAbstractClass context, UMLModel umlModel) {
    if (!(call instanceof ObjectCreation creation) || creation.isArray() || creation.getAnonymousClassDeclaration() != null) {
      return null;
    }
    // looked up as binding the creation does, attached only once it is such a record
    ClassRef created = getModelClass(new ReceiverType(creation.getType(), context), umlModel);
    if (created == null || !runsImplicitCanonical(created.umlClass(), call.arguments().size())) {
      return null;
    }
    UMLAbstractClass attached = resolveAttachedClass(creation.getType(), context, umlModel);
    return attached instanceof UMLClass record && runsImplicitCanonical(record, call.arguments().size()) ? record : null;
  }

  private static boolean runsImplicitCanonical(UMLAbstractClass created, int arity) {
    if (!(created instanceof UMLClass record) || !record.isRecord()) {
      return false;
    }
    long components = record.getAttributes().stream().filter(attribute -> attribute instanceof UMLRecordComponent).count();
    return components == arity && record.getOperations().stream().noneMatch(operation -> operation.isConstructor()
            && operation.getParameterDeclarationList().size() == arity);
  }

  /**
   * The attribute the name binds to, as {@link #resolveAccessTarget} gives it, without attaching the file declaring it.
   */
  @Nullable
  public UMLAttribute bindAccessTarget(LeafExpression variable, UMLAbstractClass context, UMLModel umlModel) {
    return bindAccess(variable, context, umlModel);
  }

  /**
   * The one abstract method of the functional interface a parameter of the operation is declared as, a method a call
   * of the function runs (as apply of the NodeCtor5 NodeInfo.create takes); null when the type is no interface of the
   * model or no functional one. The interfaces of the platform library are not looked into.
   */
  @Nullable
  public UMLOperation functionOf(VariableDeclaration parameter, UMLOperation operation, UMLAbstractClass declaring, UMLModel umlModel) {
    if (!isWrittenType(parameter.getType(), declaring.getLANG())) {
      return null;
    }
    ClassRef functionalInterface = getModelClass(declaredType(parameter.getType(), operation, new ClassRef(declaring, Set.of())), umlModel);
    if (functionalInterface == null || !(functionalInterface.umlClass() instanceof UMLClass umlClass) || !umlClass.isInterface()) {
      return null;
    }
    Map.Entry<UMLOperation, ClassRef> function = functionalMethod(functionalInterface, umlModel);
    return function == null ? null : function.getKey();
  }

  @Nullable
  public UMLAttribute resolveAccessTarget(LeafExpression variable, UMLAbstractClass context, UMLModel umlModel) {
    UMLAttribute target = bindAccess(variable, context, umlModel);
    return target != null && attach(Set.of(target.getLocationInfo().getFilePath())) ? bindAccess(variable, context, umlModel) : target;
  }

  /**
   * The class the type written in the context names, as a class of the model: the file declaring it is attached to the
   * model, as the files of the members a call or a name binds to are. None for a type no file of the repository
   * declares, as a class of the platform library (the JDK).
   */
  @Nullable
  public UMLAbstractClass resolveAttachedClass(UMLType type, UMLAbstractClass context, UMLModel umlModel) {
    ClassRef found = getModelClass(new ReceiverType(type, context), umlModel);
    if (found != null && attach(Set.of(found.umlClass().getLocationInfo().getFilePath()))) {
      found = getModelClass(new ReceiverType(type, context), umlModel);
    }
    return found == null ? null : found.umlClass();
  }

  /**
   * The methods {@link #findOverridden} gives, as operations of the model: the files declaring them are attached to it,
   * as the files of the members a call or a name binds to are.
   */
  public List<UMLOperation> findAttachedOverridden(UMLOperation operation, UMLAbstractClass declaring, UMLModel umlModel) {
    List<UMLOperation> overridden = findOverridden(operation, declaring, umlModel);
    Set<String> paths = new LinkedHashSet<>();
    overridden.forEach(superOperation -> paths.add(superOperation.getLocationInfo().getFilePath()));
    return attach(paths) ? findOverridden(operation, declaring, umlModel) : overridden;
  }


  /**
   * The method a call of the operation runs on an instance of the class, as the rules of its language tell (see
   * BindingRules; Java: the first method with a body that is the operation or overrides it, looked up from the class
   * through its superclasses, then the default methods of its interfaces, as the final release of a derived buffer its
   * read-only subclasses inherit). The file declaring it is attached to the model. None when no such
   * method is found.
   */
  @Nullable
  public UMLOperation findAttachedDispatchTarget(UMLOperation called, UMLAbstractClass runtime, UMLModel umlModel) {
    UMLOperation target = dispatchTarget(called, runtime, umlModel);
    return target != null && attach(Set.of(target.getLocationInfo().getFilePath())) ? dispatchTarget(called, runtime, umlModel) : target;
  }

  /**
   * The class of the model the type names, as a receiver of that type is looked up in; null for a type outside the
   * model (the platform library, another library) or none known.
   */
  @Nullable
  public UMLAbstractClass modelClassOf(ReceiverType type, UMLModel umlModel) {
    ClassRef found = getModelClass(type, umlModel);
    return found == null ? null : found.umlClass();
  }

  /**
   * Whether the class is the supertype or extends or implements it, through the supertypes the model declares.
   */
  public boolean isSubtypeOf(UMLAbstractClass subtype, UMLAbstractClass supertype, UMLModel umlModel) {
    boolean[] found = {false};
    walkHierarchy(new ClassRef(subtype, Set.of()), umlModel, current -> found[0] = current.umlClass() == supertype, external -> {});
    return found[0];
  }

  /**
   * The method a call of a method declared outside the repository (a library interface) runs on an instance of the class:
   * the method with a body of its name and arity, looked up as {@link #findAttachedDispatchTarget} does, when the name and
   * the arity tell one signature; the model holds no declaration to compare the parameter types with, so overloads of
   * one arity leave it unknown.
   */
  @Nullable
  public UMLOperation findAttachedDispatchTarget(String name, int arity, UMLAbstractClass runtime, UMLModel umlModel) {
    UMLOperation target = dispatchTarget(name, arity, runtime, umlModel);
    return target != null && attach(Set.of(target.getLocationInfo().getFilePath())) ? dispatchTarget(name, arity, runtime, umlModel) : target;
  }



  /** The local variable or parameter a simple name refers to, looked up through the anonymous classes enclosing it. */
  @Nullable
  public VariableDeclaration resolveLocal(LeafExpression name, UMLAbstractClass context, UMLModel umlModel) {
    return lookupName(name.getString(), scopeOf(name.getContainer(), name.getLocationInfo(), context, umlModel)).local();
  }

  /**
   * The operation the call binds to, as {@link #bindInvocationTarget} gives it, when one of the methods (constructors) it
   * may bind to is one of the wanted operations. When none is, the call binds to none of them whichever it binds to, so
   * no choice among them is made (the types of its arguments are not read): the binding tells only that.
   */
  public WantedBinding bindInvocationTargetAmong(AbstractCall call, UMLAbstractClass context, UMLModel umlModel,
                                                 Set<UMLOperation> wanted) {
    ReceiverScope scope = scopeOf(call.getContainer(), call.getLocationInfo(), context, umlModel);
    List<Candidate> candidates = invocationCandidates(call, scope);
    if (candidates.stream().noneMatch(candidate -> candidate.operation() != null && wanted.contains(candidate.operation()))) {
      return new WantedBinding(false, null);
    }
    return new WantedBinding(true, select(call, candidates, scope));
  }

  /**
   * A binding by {@link #bindInvocationTargetAmong}: whether a wanted operation is among the candidates, and if so the
   * operation the call binds to, as {@link #bindInvocationTarget} gives it.
   */
  public record WantedBinding(boolean wantedCandidate, @Nullable UMLOperation target) {
  }

  /**
   * Whether the call passes as many arguments as the operation may take (JLS 15.12.2.2-4: its parameters, those having
   * no default value, or for a variable arity method one less at least), which a call binding to it does. A method or
   * creation reference passes none of its own, so it may refer to any.
   */
  public static boolean mayTake(AbstractCall call, UMLOperation operation) {
    if (call instanceof MethodReference || call instanceof CreationReference) {
      return true;
    }
    int count = call.arguments().size();
    List<UMLParameter> parameters = operation.getParametersWithoutReturnType();
    int required = 0;
    for (UMLParameter parameter : parameters) {
      // parameters with a default value may be left out (see candidate)
      if (parameter.getVariableDeclaration() == null || parameter.getVariableDeclaration().getInitializer() == null) {
        required++;
      }
    }
    return count <= parameters.size() && count >= required || operation.hasVarargsParameter() && count >= parameters.size() - 1;
  }

  /** The constant a case label binds to, as {@link #resolveCaseLabelTarget} gives it, without attaching its file. */
  @Nullable
  public UMLAttribute bindCaseLabelTarget(LeafExpression label, AbstractCodeFragment selector, UMLAbstractClass context, UMLModel umlModel) {
    return bindCaseLabel(label, selector, context, umlModel);
  }

  @Nullable
  public UMLAttribute resolveCaseLabelTarget(LeafExpression label, AbstractCodeFragment selector, UMLAbstractClass context, UMLModel umlModel) {
    UMLAttribute target = bindCaseLabel(label, selector, context, umlModel);
    return target != null && attach(Set.of(target.getLocationInfo().getFilePath())) ? bindCaseLabel(label, selector, context, umlModel) : target;
  }

  // The constant a name written alone in a case label names by the type of the switch selector, as the rules of the
  // language of the code tell (see BindingRules#selectorConstant); else what the name names in its scope
  @Nullable
  private UMLAttribute bindCaseLabel(LeafExpression label, AbstractCodeFragment selector, UMLAbstractClass context, UMLModel umlModel) {
    BindingRules rules = rules(context.getLANG());
    if (rules != null) {
      ReceiverScope scope = scopeOf(label.getContainer(), selector.getLocationInfo(), context, umlModel);
      ReceiverType selectorType = getFragmentType(selector, scope);
      BindingRules.SelectorConstant constant = selectorType == null ? null : rules.selectorConstant(label, selectorType, umlModel);
      if (constant != null) {
        return constant.constant();
      }
    }
    return bindAccess(label, context, umlModel);
  }

  @Nullable
  private UMLOperation bindInvocation(AbstractCall call, UMLAbstractClass context, UMLModel umlModel) {
    ReceiverScope scope = scopeOf(call.getContainer(), call.getLocationInfo(), context, umlModel);
    return select(call, invocationCandidates(call, scope), scope);
  }

  @Nullable
  private UMLAttribute bindAccess(LeafExpression variable, UMLAbstractClass context, UMLModel umlModel) {
    ReceiverScope scope = scopeOf(variable.getContainer(), variable.getLocationInfo(), context, umlModel);
    LocationInfo.CodeElementType kind = variable.getLocationInfo().getCodeElementType();
    Found<DeclaredField> field;
    if (kind.equals(LocationInfo.CodeElementType.SIMPLE_NAME)) {
      NameLookup lookup = lookupName(variable.getString(), scope);
      field = lookup.local() != null || lookup.field() == null ? null : lookup.field().field();
    } else if (kind.equals(LocationInfo.CodeElementType.QUALIFIED_NAME) || kind.equals(LocationInfo.CodeElementType.FIELD_ACCESS)) {
      String member = trailingIdentifier(variable.getString(), context.getLANG());
      ReceiverType qualifierType = memberAccessQualifierType(variable, scope);
      ClassRef owner = qualifierType == null ? null : getModelClass(qualifierType, umlModel);
      field = owner == null ? null : findField(owner, member, umlModel);
    } else {
      return null;
    }
    return field == null ? null : field.value().member();
  }

  @Nullable
  private ReceiverType getQualifierType(LeafExpression variable, ReceiverScope scope) {
    LocationInfo location = variable.getLocationInfo();
    LocationInfo.CodeElementType kind = location.getCodeElementType();
    if (kind.equals(LocationInfo.CodeElementType.SIMPLE_NAME)) {
      // a field used by its simple name has the implicit receiver declaring it; local variables have none
      NameLookup lookup = lookupName(variable.getString(), scope);
      if (lookup.local() != null || lookup.field() == null || lookup.field().field() == null) {
        return null;
      }
      Found<DeclaredField> found = lookup.field().field();
      return getImplicitReceiverType(new Found<>(found.value().declaringClass(), found.files()));
    }
    if (!kind.equals(LocationInfo.CodeElementType.QUALIFIED_NAME) && !kind.equals(LocationInfo.CodeElementType.FIELD_ACCESS)) {
      return null;
    }
    return memberAccessQualifierType(variable, scope);
  }

  // The type of the code a qualified name or a field access accesses its member on
  @Nullable
  private ReceiverType memberAccessQualifierType(LeafExpression memberAccess, ReceiverScope scope) {
    LocationInfo location = memberAccess.getLocationInfo();
    String qualifier = LanguageKnowledge.receiverOf(memberAccess.getString(), scope.context().getLANG());
    if (qualifier == null) {
      return null;
    }
    LeafExpression qualifierNode = scope.nodes().longestStartingAt(location.getStartOffset(), location.getEndOffset(), memberAccess);
    boolean wholeQualifier = qualifierNode != null && qualifierNode.getString().equals(qualifier);
    return wholeQualifier ? getNodeType(qualifierNode, scope) : getNameType(qualifier, scope);
  }

  private boolean attach(Set<String> paths) {
    Map<String, String> unchangedContents = new LinkedHashMap<>();
    for (String path : paths) {
      if (!PathFileUtils.isSupportedFile(path) || isInModelDiff(path)) {
        continue;
      }
      try {
        unchangedContents.put(path, repositoryStateFiles.content(path));
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    }
    if (unchangedContents.isEmpty()) {
      return false;
    }
    // the files as the resolver parsed them to bind to them, else parsed here
    UMLModel parsed;
    try {
      parsed = filePathResolver.unchangedModelOf(unchangedContents.keySet());
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
    if (parsed != null) {
      modelDiff.addUnchangedModel(parsed, true);
    } else {
      modelDiff.addUnchangedFiles(unchangedContents, true);
    }
    if (contentsContexts != null) {
      unchangedContents.forEach(contentsContexts::addUnchangedContent);
    }
    return true;
  }

  public boolean isInModelDiff(String path) {
    return isInModel(modelDiff.getParentModel(), path) || isInModel(modelDiff.getChildModel(), path);
  }

  private boolean isInModel(UMLModel umlModel, String path) {
    return modelFiles.holds(umlModel, path)
            || umlModel.getModuleList().stream().anyMatch(umlModule -> umlModule.getLocationInfo().getFilePath().equals(path));
  }

  private ReceiverScope scopeOf(@Nullable VariableDeclarationContainer container, LocationInfo location,
                                UMLAbstractClass context, UMLModel umlModel) {
    return new ReceiverScope(nodePool(container), container, location, context, umlModel, new HashSet<>());
  }

  NodePool nodePool(@Nullable VariableDeclarationContainer container) {
    return nodePools.computeIfAbsent(container, key -> NodePool.of(container));
  }

  public Set<String> resolvePaths(ReceiverType receiverType) {
    String name = mainTypeName(receiverType.type());
    return name == null ? Set.of() : resolveName(name, receiverType.context());
  }

  private Set<String> resolveName(String name, UMLAbstractClass context) {
    try {
      return filePathResolver(context).resolveName(name, context);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  @Nullable
  static String mainTypeName(UMLType type) {
    return FilePathResolver.mainTypeName(type);
  }

  @Nullable
  ReceiverType getNodeType(LeafExpression node, ReceiverScope scope) {
    UMLAbstractClass context = scope.context();
    if (node instanceof ObjectCreation creation) {
      return new ReceiverType(creation.getType(), context);
    }
    if (node instanceof AbstractCall call) {
      return getReturnType(call, scope);
    }
    LocationInfo location = node.getLocationInfo();
    TernaryOperatorExpression conditional = scope.nodes().conditional(node);
    if (conditional != null) {
      return getConditionalType(conditional, scope);
    }
    switch (location.getCodeElementType()) {
      case SIMPLE_NAME:
      case QUALIFIED_NAME:
      case THIS_EXPRESSION:
        return getNameType(node.getString(), scope);
      case FIELD_ACCESS: {
        // the qualifier is the node the field access starts with (e.g., a call), or else a name or this
        String member = trailingIdentifier(node.getString(), context.getLANG());
        ReceiverType qualifierType = memberAccessQualifierType(node, scope);
        return qualifierType == null ? null : getMemberType(qualifierType, member, scope);
      }
      case TYPE_LITERAL: {
        // a class literal (Java "Foo.class") has the type of the language taking the class (Class<Foo>)
        LanguageKnowledge.ClassLiteral classLiteral = LanguageKnowledge.of(context.getLANG()).classLiteral();
        String typeName = classLiteral == null ? null : classLiteral.typeOf(node.getString());
        return typeName == null ? null : new ReceiverType(UMLType.extractTypeObject(typeName, context.getLANG()), context);
      }
      case STRING_LITERAL:
      case TEXT_BLOCK:
        return literalType(LanguageKnowledge.LiteralTypes::string, context);
      case NUMBER_LITERAL:
        return literalType(literalTypes -> literalTypes.numberType(node.getString()), context);
      case BOOLEAN_LITERAL:
        return literalType(LanguageKnowledge.LiteralTypes::bool, context);
      case CHAR_LITERAL:
        return literalType(LanguageKnowledge.LiteralTypes::character, context);
      case INFIX_EXPRESSION:
        return getInfixType(node, scope);
      case PARENTHESIZED_EXPRESSION: {
        LeafExpression inner = scope.nodes().outermostInside(location.getStartOffset(), location.getEndOffset());
        return inner == null ? null : getNodeType(inner, scope);
      }
      case CAST_EXPRESSION:
        return getCastType(node, scope);
      case ARRAY_ACCESS: {
        LeafExpression array = scope.nodes().longestStartingAt(location.getStartOffset(), location.getEndOffset(), node);
        ReceiverType arrayType = array == null ? null : getNodeType(array, scope);
        return arrayType == null ? null : getIndexedElementType(arrayType);
      }
      case POSTFIX_EXPRESSION: {
        // a non-null assertion of the language (Kotlin "x!!", TypeScript "x!") keeps the type of its operand; RM records
        // no operator for postfix expressions, so it is the text after the operand node
        LeafExpression operand = scope.nodes().longestStartingAt(location.getStartOffset(), location.getEndOffset(), node);
        boolean nonNullAssertion = operand != null && node.getString().startsWith(operand.getString())
                && LanguageKnowledge.of(context.getLANG()).nonNullAssertions().contains(node.getString().substring(operand.getString().length()).trim());
        return nonNullAssertion ? getNodeType(operand, scope) : null;
      }
      default:
        return null;
    }
  }

  @Nullable
  ReceiverType getNameType(String name, ReceiverScope scope) {
    UMLAbstractClass context = scope.context();
    if (name.equals(context.getLANG().THIS)) {
      return new ReceiverType(typeOf(context), context);
    }
    String superKeyword = LanguageKnowledge.of(context.getLANG()).superKeyword();
    if (name.equals(superKeyword)) {
      return superType(null, scope);
    }
    List<int[]> separators = nameSeparators(name, context.getLANG());
    if (separators == null) {
      return null;
    }
    if (separators.isEmpty()) {
      SimpleName simpleName = resolveSimpleName(name, scope);
      // a type variable of the scope names the type of its bound
      return simpleName.typeName() ? new ReceiverType(boundOf(UMLType.extractTypeObject(name, context.getLANG()), scope.container(), context), context)
              : simpleName.type();
    }
    int[] last = separators.get(separators.size() - 1);
    String qualifier = name.substring(0, last[0]);
    String member = name.substring(last[1]);
    if (member.equals(context.getLANG().THIS)) {
      // the enclosing class named by the qualifier
      ClassRef enclosing = enclosingClass(nonQualifiedName(qualifier), scope);
      return enclosing == null ? null : new ReceiverType(typeOf(enclosing.umlClass()), enclosing.umlClass());
    }
    if (member.equals(superKeyword)) {
      return superType(qualifier, scope);
    }
    ReceiverType qualifierType = getNameType(qualifier, scope);
    ReceiverType memberType = qualifierType == null ? null : getMemberType(qualifierType, member, scope);
    if (memberType != null) {
      return memberType;
    }
    if (isStaticName(name, scope)) {
      return new ReceiverType(UMLType.extractTypeObject(name, context.getLANG()), context);
    }
    return null;
  }

  // The type super names, alone or qualified: the superclass of the class (the type an anonymous class extends is the
  // type of its creation), or with a qualifier the superclass of the enclosing class it names, or else the
  // superinterface of the class it names
  @Nullable
  private ReceiverType superType(@Nullable String qualifier, ReceiverScope scope) {
    UMLAbstractClass context = scope.context();
    if (qualifier == null) {
      UMLType superclass = superclassOf(context);
      return superclass == null ? null : new ReceiverType(superclass, context);
    }
    ClassRef enclosing = enclosingClass(nonQualifiedName(qualifier), scope);
    if (enclosing != null) {
      UMLType superclass = superclassOf(enclosing.umlClass());
      return superclass == null ? null : new ReceiverType(superclass, enclosing.umlClass());
    }
    return new ReceiverType(UMLType.extractTypeObject(qualifier, context.getLANG()), context);
  }

  // The type of the literal the language gives the part of the literal types, none when it gives no literal types
  @Nullable
  private static ReceiverType literalType(Function<LanguageKnowledge.LiteralTypes, String> part, UMLAbstractClass context) {
    LanguageKnowledge.LiteralTypes literalTypes = LanguageKnowledge.of(context.getLANG()).literalTypes();
    return literalTypes == null ? null : new ReceiverType(UMLType.extractTypeObject(part.apply(literalTypes), context.getLANG()), context);
  }

  @Nullable
  private ReceiverType getMemberType(ReceiverType qualifierType, String member, ReceiverScope scope) {
    ClassRef owner = getModelClass(qualifierType, scope.umlModel());
    if (owner == null) {
      return getLibraryFieldType(qualifierType, member);
    }
    ReceiverType fieldType = getFieldType(findField(owner, member, scope.umlModel()), scope);
    if (fieldType != null) {
      return fieldType;
    }
    if (hasNestedClass(owner.umlClass(), member, scope.umlModel())) {
      String nestedName = mainTypeName(qualifierType.type()) + "." + member;
      return new ReceiverType(UMLType.extractTypeObject(nestedName, qualifierType.context().getLANG()), qualifierType.context(), owner.files());
    }
    return null;
  }

  @Nullable
  private ReceiverType getConditionalType(TernaryOperatorExpression conditional, ReceiverScope scope) {
    AbstractCodeFragment thenBranch = conditional.getThenExpression();
    AbstractCodeFragment elseBranch = conditional.getElseExpression();
    boolean thenNull = isNullLiteral(thenBranch);
    boolean elseNull = isNullLiteral(elseBranch);
    ReceiverType thenType = thenNull ? null : getFragmentType(thenBranch, scope);
    ReceiverType elseType = elseNull ? null : getFragmentType(elseBranch, scope);
    if (thenNull || elseNull) {
      return thenNull ? elseType : thenType;
    }
    if (thenType == null || elseType == null) {
      return null;
    }
    if (thenType.type().toQualifiedString().equals(elseType.type().toQualifiedString())) {
      return thenType.withFiles(elseType.files());
    }
    ClassRef thenClass = getModelClass(thenType, scope.umlModel());
    ClassRef elseClass = getModelClass(elseType, scope.umlModel());
    if (thenClass == null || elseClass == null) {
      return null;
    }
    Map<UMLAbstractClass, ClassRef> elseSupertypes = new LinkedHashMap<>();
    walkHierarchy(elseClass, scope.umlModel(), umlClass -> {
      elseSupertypes.put(umlClass.umlClass(), umlClass);
      return false;
    }, external -> {});
    List<ClassRef> common = new ArrayList<>();
    walkHierarchy(thenClass, scope.umlModel(), umlClass -> {
      if (elseSupertypes.containsKey(umlClass.umlClass())) {
        common.add(umlClass);
      }
      return false;
    }, external -> {});
    // the common supertypes no other common supertype is a subtype of
    List<ClassRef> minimal = common.stream().filter(candidate -> common.stream().noneMatch(other -> other != candidate
            && hierarchyOf(other, scope.umlModel()).classes().contains(candidate.umlClass()))).toList();
    if (minimal.size() != 1) {
      return null;
    }
    ClassRef supertype = minimal.get(0);
    Set<String> files = new LinkedHashSet<>(thenType.files());
    files.addAll(elseType.files());
    files.addAll(thenClass.files());
    files.addAll(elseClass.files());
    files.addAll(supertype.files());
    files.addAll(elseSupertypes.get(supertype.umlClass()).files());
    return new ReceiverType(typeOf(supertype.umlClass()), supertype.umlClass(), files);
  }

  @Nullable
  private ReceiverType getInfixType(LeafExpression infixExpression, ReceiverScope scope) {
    UMLAbstractClass context = scope.context();
    String operator = scope.nodes().operator(infixExpression);
    LanguageKnowledge.Language language = LanguageKnowledge.of(context.getLANG());
    LanguageKnowledge.Operators operators = language.operators();
    LanguageKnowledge.Primitives primitives = language.primitives();
    if (operator == null || operators == null || primitives == null || language.literalTypes() == null) {
      return null;
    }
    if (operators.booleans().contains(operator)) {
      return new ReceiverType(UMLType.extractTypeObject(primitives.bool(), context.getLANG()), context);
    }
    LocationInfo location = infixExpression.getLocationInfo();
    LeafExpression first = scope.nodes().longestStartingAt(location.getStartOffset(), location.getEndOffset(), infixExpression);
    LeafExpression last = scope.nodes().earliestEndingAt(location.getStartOffset(), location.getEndOffset());
    ReceiverType firstType = first == null ? null : getNodeType(first, scope);
    ReceiverType lastType = last == null ? null : getNodeType(last, scope);
    if (operator.equals(operators.concatenation()) && (isString(firstType) || isString(lastType))) {
      return literalType(LanguageKnowledge.LiteralTypes::string, context);
    }
    String firstNumeric = numericType(firstType);
    String lastNumeric = numericType(lastType);
    if (firstNumeric == null || lastNumeric == null) {
      return null;
    }
    if (operators.shifts().contains(operator)) {
      return new ReceiverType(UMLType.extractTypeObject(primitives.promoted(firstNumeric, primitives.minimum()), context.getLANG()), context);
    }
    if (operators.bitwise().contains(operator) && firstNumeric.equals(primitives.bool()) && lastNumeric.equals(primitives.bool())) {
      return new ReceiverType(UMLType.extractTypeObject(primitives.bool(), context.getLANG()), context);
    }
    if (firstNumeric.equals(primitives.bool()) || lastNumeric.equals(primitives.bool())) {
      return null;
    }
    return new ReceiverType(UMLType.extractTypeObject(primitives.promoted(firstNumeric, lastNumeric), context.getLANG()), context);
  }

  // Whether the type is the class string literals have
  private boolean isString(@Nullable ReceiverType type) {
    if (type == null || type.type().getArrayDimension() > 0) {
      return false;
    }
    LanguageKnowledge.LiteralTypes literalTypes = LanguageKnowledge.of(type.context().getLANG()).literalTypes();
    LibraryClass typeClass = libraryClassOf(type);
    return literalTypes != null && typeClass != null && typeClass.equals(libraryClass(literalTypes.string(), type.context()));
  }

  // The primitive type of the type, or the one it boxes
  @Nullable
  private String numericType(@Nullable ReceiverType type) {
    LanguageKnowledge.Primitives primitives = type == null ? null : LanguageKnowledge.of(type.context().getLANG()).primitives();
    if (primitives == null || type.type().getArrayDimension() > 0) {
      return null;
    }
    if (isPrimitive(type)) {
      return type.type().getClassType();
    }
    LibraryClass boxed = libraryClassOf(type);
    return boxed == null ? null : primitives.unboxed(boxed.qualifiedName());
  }

  // Whether the fragment is a null literal alone: its one null literal is where the fragment is
  private static boolean isNullLiteral(AbstractCodeFragment fragment) {
    if (fragment.getNullLiterals().size() != 1) {
      return false;
    }
    LocationInfo literal = fragment.getNullLiterals().get(0).getLocationInfo();
    LocationInfo location = fragment.getLocationInfo();
    return literal.getStartOffset() == location.getStartOffset() && literal.getEndOffset() == location.getEndOffset();
  }

  private static ReceiverType getIndexedElementType(ReceiverType indexedType) {
    if (indexedType.type().getArrayDimension() == 0) {
      return indexedType;
    }
    return new ReceiverType(arrayComponent(indexedType.type(), indexedType.context().getLANG()), indexedType.context(),
            indexedType.files(), indexedType.bindings());
  }

  static UMLType arrayComponent(UMLType arrayType, Constants language) {
    String qualified = arrayType.toQualifiedString();
    return UMLType.extractTypeObject(qualified.substring(0, qualified.lastIndexOf("[]")), language);
  }

  @Nullable
  private ReceiverType getCastType(LeafExpression cast, ReceiverScope scope) {
    // RM records a cast only as an expression with its text (no UMLType), so the type is the text around its operand node
    LocationInfo location = cast.getLocationInfo();
    // the type is written before the operand (Java "(Foo) x") or after it (Kotlin "x as Foo"), as the cast syntax of the
    // language tells
    LanguageKnowledge.Cast syntax = LanguageKnowledge.of(scope.context().getLANG()).cast();
    if (syntax == null) {
      return null;
    }
    LeafExpression operand = scope.nodes().earliestEndingAt(location.getStartOffset(), location.getEndOffset());
    if (operand == null) {
      operand = scope.nodes().longestStartingAt(location.getStartOffset(), location.getEndOffset(), cast);
    }
    String text = cast.getString();
    String typeText = null;
    if (operand != null && text.endsWith(operand.getString())) {
      typeText = syntax.typeBefore(text.substring(0, text.length() - operand.getString().length()));
    } else if (operand != null && text.startsWith(operand.getString())) {
      typeText = syntax.typeAfter(text.substring(operand.getString().length()));
    }
    if (typeText == null || typeText.isEmpty()) {
      return null;
    }
    return new ReceiverType(UMLType.extractTypeObject(typeText, scope.context().getLANG()), scope.context());
  }

  @Nullable
  private ReceiverType getCallReceiverType(AbstractCall call, ReceiverScope scope) {
    if (call.getExpression() == null) {
      // an unqualified call has the implicit receiver declaring the method (this, an enclosing instance, or a class
      // imported statically); constructor invocations have none
      LocationInfo.CodeElementType kind = call.getLocationInfo().getCodeElementType();
      if (kind.equals(LocationInfo.CodeElementType.CONSTRUCTOR_INVOCATION)
              || kind.equals(LocationInfo.CodeElementType.SUPER_CONSTRUCTOR_INVOCATION)) {
        return null;
      }
      if (call instanceof MethodReference) {
        // a method reference without a recorded receiver (e.g., Kotlin Foo::bar) cannot be told from ::bar
        return null;
      }
      List<Candidate> candidates = unqualifiedCandidates(call.getName(), scope);
      Candidate bound = selectCandidate(call, candidates, scope);
      if (bound == null && !candidates.isEmpty() && candidates.stream().map(ReceiverTypeResolver::declarer).distinct().count() == 1) {
        // the overload is not decided, but all candidates are declared in the same class
        bound = candidates.get(0);
      }
      return bound == null ? null : declaringType(bound);
    }
    LocationInfo location = call.getLocationInfo();
    LeafExpression receiver = scope.nodes().longestStartingAt(location.getStartOffset(), location.getEndOffset(), call);
    if (location.getCodeElementType().equals(LocationInfo.CodeElementType.SUPER_METHOD_INVOCATION)) {
      return superType(receiver == null ? null : receiver.getString(), scope);
    }
    // a node starting the call may be only a part of a receiver not recorded as a node (e.g., the package of a.b.C)
    boolean wholeReceiver = receiver != null && receiver.getString().equals(call.getExpression());
    return wholeReceiver ? getNodeType(receiver, scope) : getNameType(call.getExpression(), scope);
  }

  List<Candidate> invocationCandidates(AbstractCall call, ReceiverScope scope) {
    UMLModel umlModel = scope.umlModel();
    UMLAbstractClass context = scope.context();
    if (call instanceof ObjectCreation || call instanceof CreationReference) {
      UMLType type = call instanceof ObjectCreation creation ? (creation.isArray() ? null : creation.getType())
              : ((CreationReference) call).getType();
      ClassRef created = type == null ? null : getModelClass(new ReceiverType(type, context), umlModel);
      return created == null ? List.of() : constructors(created);
    }
    LocationInfo.CodeElementType kind = call.getLocationInfo().getCodeElementType();
    if (kind.equals(LocationInfo.CodeElementType.CONSTRUCTOR_INVOCATION)) {
      return constructors(new ClassRef(context, Set.of()));
    }
    if (kind.equals(LocationInfo.CodeElementType.SUPER_CONSTRUCTOR_INVOCATION)) {
      UMLType superclass = superclassOf(context);
      ClassRef superClass = superclass == null ? null : getModelClass(new ReceiverType(superclass, context), umlModel);
      return superClass == null ? List.of() : constructors(superClass);
    }
    if (call.getExpression() == null) {
      // a method reference without a recorded receiver (e.g., Kotlin Foo::bar) cannot be told from one naming a member of
      // the enclosing classes (::bar)
      return call instanceof MethodReference ? List.of() : unqualifiedCandidates(call.getName(), scope);
    }
    ReceiverType receiverType = getCallReceiverType(call, scope);
    if (receiverType == null) {
      return List.of();
    }
    ClassRef owner = getModelClass(receiverType, umlModel);
    return owner != null ? methods(owner, call.getName(), umlModel) : libraryMethods(receiverType, call.getName());
  }


  private List<Candidate> constructors(ClassRef owner) {
    List<Candidate> candidates = new ArrayList<>();
    for (UMLOperation operation : owner.umlClass().getOperations()) {
      if (operation.isConstructor()) {
        candidates.add(candidate(operation, owner));
      }
    }
    return candidates;
  }

  List<Candidate> methods(ClassRef owner, String name, UMLModel umlModel) {
    List<Candidate> candidates = new ArrayList<>();
    Set<List<String>> signatures = new HashSet<>();
    List<ReceiverType> externals = new ArrayList<>();
    walkHierarchy(owner, umlModel, umlClass -> {
      for (UMLOperation operation : umlClass.umlClass().getOperations()) {
        if (operation.getName().equals(name) && !operation.isConstructor()) {
          Candidate candidate = candidate(operation, umlClass);
          if (signatures.add(candidate.signature())) {
            candidates.add(candidate);
          }
        }
      }
      return false;
    }, externals::add);
    for (ReceiverType external : externals) {
      LibraryClass libraryClass = libraryClassOf(external);
      if (libraryClass != null) {
        candidates.addAll(libraryCandidates(libraryClass, external, name, signatures));
      }
    }
    LibraryClass root = rootClass(owner.umlClass());
    if (root != null) {
      candidates.addAll(libraryCandidates(root, rootType(owner.umlClass(), owner.files()), name, signatures));
    }
    return candidates;
  }

  private List<Candidate> libraryMethods(ReceiverType type, String name) {
    LibraryClass libraryClass = type.type().getArrayDimension() > 0 ? null : libraryClassOf(type);
    if (libraryClass != null) {
      return libraryCandidates(libraryClass, type, name, new HashSet<>());
    }
    LibraryClass root = rootClass(type.context());
    return root != null ? libraryCandidates(root, rootType(type.context(), type.files()), name, new HashSet<>()) : List.of();
  }

  private List<Candidate> libraryCandidates(LibraryClass libraryClass, ReceiverType owner, String name, Set<List<String>> signatures) {
    List<LibraryMethod> methods = new ArrayList<>(libraryClass.methods(name, owner));
    LibraryClass root = libraryClass.isInterface() ? rootClass(owner.context()) : null;
    if (root != null) {
      // the public methods of the root class are members of interfaces too
      methods.addAll(root.methods(name, owner));
    }
    List<Candidate> candidates = new ArrayList<>();
    for (LibraryMethod method : methods) {
      if (signatures.add(method.signature())) {
        candidates.add(new Candidate(null, null, method, method.parameters(), method.parameters().size(), method.isVarargs(),
                method.signature()));
      }
    }
    return candidates;
  }

  private static ReceiverType rootType(UMLAbstractClass context, Set<String> files) {
    return new ReceiverType(UMLType.extractTypeObject(LanguageKnowledge.of(context.getLANG()).rootClass(), context.getLANG()), context, files);
  }

  // The class of the platform library of the language that every class and interface has as a supertype
  @Nullable
  static LibraryClass rootClass(UMLAbstractClass context) {
    return libraryClassNamed(context.getLANG(), LanguageKnowledge.of(context.getLANG()).rootClass());
  }

  // The class of the platform library of the language by its qualified name
  @Nullable
  private static LibraryClass libraryClassNamed(Constants language, @Nullable String qualifiedName) {
    PlatformLibrary library = LanguageKnowledge.of(language).library();
    return library == null || qualifiedName == null ? null : library.classNamed(qualifiedName);
  }

  static Candidate candidate(UMLOperation operation, ClassRef declaring) {
    List<ReceiverType> parameters = new ArrayList<>();
    List<String> signature = new ArrayList<>();
    int required = 0;
    for (UMLParameter parameter : operation.getParametersWithoutReturnType()) {
      UMLType type = parameter.getType();
      signature.add(type == null ? "" : erasure(type));
      parameters.add(type == null || isUnboundTypeVariable(type, operation, declaring) ? null : declaredType(type, operation, declaring));
      // parameters with a default value may be left out
      if (parameter.getVariableDeclaration() == null || parameter.getVariableDeclaration().getInitializer() == null) {
        required++;
      }
    }
    return new Candidate(operation, declaring, null, parameters, required, operation.hasVarargsParameter(), signature);
  }

  static boolean isUnboundTypeVariable(UMLType type, UMLOperation operation, ClassRef declaring) {
    String name = typeVariableName(type);
    if (name == null || declaring.bindings().containsKey(name)) {
      return false;
    }
    boolean declared = operation.getTypeParameters().stream().anyMatch(parameter -> parameter.getName().equals(name))
            || (declaring.umlClass() instanceof UMLClass umlClass
            && umlClass.getTypeParameters().stream().anyMatch(parameter -> parameter.getName().equals(name)));
    // a bounded type variable stands for its bound
    return declared && boundOf(type, operation, declaring.umlClass()) == type;
  }

  static String erasure(UMLType type) {
    String name = mainTypeName(type);
    return (name == null ? type.toString() : nonQualifiedName(name)) + "[]".repeat(type.getArrayDimension());
  }

  @Nullable
  private UMLOperation select(AbstractCall call, List<Candidate> candidates, ReceiverScope scope) {
    Candidate candidate = selectCandidate(call, candidates, scope);
    return candidate == null ? null : candidate.operation();
  }

  @Nullable
  LibraryClass libraryClassOf(ReceiverType receiverType) {
    String name = mainTypeName(receiverType.type());
    return name == null ? null : libraryClass(name, receiverType.context());
  }

  // Whether the type is a primitive type of the language of its context
  static boolean isPrimitive(ReceiverType type) {
    LanguageKnowledge.Primitives primitives = LanguageKnowledge.of(type.context().getLANG()).primitives();
    return primitives != null && type.type().getArrayDimension() == 0 && primitives.isPrimitive(type.type().getClassType());
  }

  @Nullable
  private ReceiverType getFragmentType(AbstractCodeFragment fragment, ReceiverScope scope) {
    LocationInfo location = fragment.getLocationInfo();
    LeafExpression node = scope.nodes().exactly(location.getStartOffset(), location.getEndOffset());
    return node != null ? getNodeType(node, scope) : getNameType(fragment.getString(), scope);
  }

  /**
   * The name the expression refers to a member by, the one the member is looked up by: a simple name itself, or the
   * member name ending a qualified name or a field access.
   */
  static String memberName(LeafExpression name) {
    return name.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.SIMPLE_NAME)
            ? name.getString() : trailingIdentifier(name.getString(), PathFileUtils.getLang(name.getLocationInfo().getFilePath()));
  }

  private static String trailingIdentifier(String text, Constants language) {
    return LanguageKnowledge.trailingIdentifier(text, language);
  }

  @Nullable
  private static List<int[]> nameSeparators(String name, Constants language) {
    return LanguageKnowledge.nameSeparators(name, language);
  }

  /**
   * The first segment of a qualified type name, before the first '.', which joins the segments of qualified names in
   * RM's model of every language (see nonQualifiedName).
   */
  static String firstSegment(String name) {
    int dot = name.indexOf('.');
    return dot < 0 ? name : name.substring(0, dot);
  }

  private SimpleName resolveSimpleName(String name, ReceiverScope scope) {
    NameLookup lookup = lookupName(name, scope);
    if (lookup.local() != null) {
      ReceiverScope declaring = lookup.scope();
      return SimpleName.variable(getDeclarationType(lookup.local(), declaring.container(), new ClassRef(declaring.context(), Set.of()), declaring));
    }
    return lookup.field() != null ? SimpleName.variable(getFieldType(lookup.field().field(), scope)) : SimpleName.TYPE_NAME;
  }

  private NameLookup lookupName(String name, ReceiverScope scope) {
    // the locals of the use, then the members of its class; the body of an anonymous class is in turn enclosed by the
    // locals and the class of the code creating it
    ReceiverScope current = scope;
    while (true) {
      VariableDeclaration local = findLocal(name, current);
      if (local != null) {
        return new NameLookup(local, null, current);
      }
      if (!(current.context() instanceof UMLAnonymousClass anonymous)) {
        break;
      }
      Found<DeclaredField> field = findField(new ClassRef(anonymous, Set.of()), name, current.umlModel());
      if (field != null) {
        return new NameLookup(null, new UnqualifiedField(field), current);
      }
      ReceiverScope enclosing = enclosingScope(anonymous, current);
      if (enclosing == null) {
        break;
      }
      current = enclosing;
    }
    return new NameLookup(null, findUnqualifiedField(name, current), current);
  }

  @Nullable
  private ReceiverScope enclosingScope(UMLAnonymousClass anonymous, ReceiverScope scope) {
    LocationInfo location = anonymous.getLocationInfo();
    VariableDeclarationContainer parent = null;
    for (VariableDeclarationContainer candidate : anonymous.getParentContainers()) {
      if (candidate.getLocationInfo().subsumes(location)
              && (parent == null || parent.getLocationInfo().subsumes(candidate.getLocationInfo()))) {
        parent = candidate;
      }
    }
    UMLAbstractClass owner = parent == null ? null : declaringClass(parent, scope.umlModel());
    if (owner == null) {
      return null;
    }
    VariableDeclarationContainer container = parent;
    for (VariableDeclarationContainer lambda : containerAndLambdas(parent)) {
      if (lambda.getLocationInfo().subsumes(location) && container.getLocationInfo().subsumes(lambda.getLocationInfo())) {
        container = lambda;
      }
    }
    return new ReceiverScope(nodePool(container), container, location, owner, scope.umlModel(), scope.visiting());
  }

  // The class declaring the member, from the model or from the file read to bind a call when the model does not hold it
  // (a method a call binds to in a file read only to resolve names, as IOUtils for the close Releasables passes its
  // arguments on to)
  @Nullable
  public UMLAbstractClass declaringClassOf(VariableDeclarationContainer member, UMLModel umlModel) {
    return declaringClass(member, umlModel);
  }

  @Nullable
  private UMLAbstractClass declaringClass(VariableDeclarationContainer member, UMLModel umlModel) {
    for (UMLClass umlClass : classesOfFile(member.getLocationInfo().getFilePath(), umlModel)) {
      List<UMLAbstractClass> classes = new ArrayList<>(List.of(umlClass));
      classes.addAll(umlClass.getAnonymousClassList());
      for (UMLAbstractClass candidate : classes) {
        if (Stream.of(candidate.getOperations(), candidate.getInitializers(), candidate.getAttributes(), candidate.getEnumConstants())
                .flatMap(List::stream).anyMatch(declared -> declared == member)) {
          return candidate;
        }
      }
    }
    return null;
  }

  List<ClassRef> enclosingClasses(ReceiverScope scope) {
    List<ClassRef> classes = new ArrayList<>();
    ReceiverScope current = scope;
    while (current.context() instanceof UMLAnonymousClass anonymous) {
      classes.add(new ClassRef(anonymous, Set.of()));
      ReceiverScope enclosing = enclosingScope(anonymous, current);
      if (enclosing == null) {
        return classes;
      }
      current = enclosing;
    }
    classes.addAll(classAndEnclosingClasses(current.context(), current.umlModel()));
    return classes;
  }

  @Nullable
  private static VariableDeclaration findLocal(String name, ReceiverScope scope) {
    if (scope.container() == null) {
      return null;
    }
    VariableDeclaration declaration = null;
    // the variables of the container, of the lambdas enclosing the use, and of the containers enclosing a lambda; the
    // innermost declaration shadows the others
    List<VariableDeclarationContainer> containers = new ArrayList<>(containerAndLambdas(scope.container()));
    for (VariableDeclarationContainer current = scope.container(); current instanceof LambdaExpressionObject lambda
            && lambda.getOwner() != null; current = lambda.getOwner()) {
      containers.add(lambda.getOwner());
    }
    for (VariableDeclarationContainer container : containers) {
      if (container != scope.container() && !container.getLocationInfo().subsumes(scope.location())) {
        continue;
      }
      for (VariableDeclaration inScope : container.getVariableDeclarationsInScope(scope.location())) {
        if (inScope.getVariableName().equals(name) && (declaration == null
                || inScope.getLocationInfo().getStartOffset() > declaration.getLocationInfo().getStartOffset())) {
          declaration = inScope;
        }
      }
    }
    return declaration;
  }

  @Nullable
  private UnqualifiedField findUnqualifiedField(String name, ReceiverScope scope) {
    UMLAbstractClass context = scope.context();
    for (ClassRef umlClass : classAndEnclosingClasses(context, scope.umlModel())) {
      Found<DeclaredField> field = findField(umlClass, name, scope.umlModel());
      if (field != null) {
        return new UnqualifiedField(field);
      }
    }
    Optional<String> staticOwner = singleStaticImportOwner(name, context);
    if (staticOwner.isPresent()) {
      ClassRef owner = getImportedClass(staticOwner.get(), scope);
      return new UnqualifiedField(owner == null ? null : findField(owner, name, scope.umlModel()));
    }
    for (String onDemandOwner : onDemandStaticImportOwners(context)) {
      ClassRef owner = getImportedClass(onDemandOwner, scope);
      Found<DeclaredField> field = owner == null ? null : findField(owner, name, scope.umlModel());
      if (field != null) {
        return new UnqualifiedField(field);
      }
    }
    return null;
  }

  private static ReceiverType declaringType(Candidate candidate) {
    if (candidate.declaring() != null) {
      UMLAbstractClass declaringClass = candidate.declaring().umlClass();
      return new ReceiverType(typeOf(declaringClass), declaringClass, candidate.declaring().files());
    }
    ReceiverType owner = candidate.libraryMethod().owner();
    return new ReceiverType(UMLType.extractTypeObject(candidate.libraryMethod().declaringClass().qualifiedName(), owner.context().getLANG()),
            owner.context(), owner.files());
  }

  private static Object declarer(Candidate candidate) {
    return candidate.declaring() != null ? candidate.declaring().umlClass() : candidate.libraryMethod().declaringClass();
  }

  @Nullable
  private static ReceiverType getImplicitReceiverType(Found<ClassRef> declaring) {
    UMLAbstractClass declaringClass = declaring.value().umlClass();
    return new ReceiverType(typeOf(declaringClass), declaringClass, declaring.files());
  }

  // The class and the classes of its file enclosing it, innermost first, as RM tells an inner class (isInnerClass)
  List<ClassRef> classAndEnclosingClasses(UMLAbstractClass umlClass, UMLModel umlModel) {
    List<ClassRef> classes = new ArrayList<>();
    classes.add(new ClassRef(umlClass, Set.of()));
    List<UMLClass> fileClasses = classesOfFile(umlClass.getSourceFile(), umlModel);
    Set<UMLAbstractClass> visited = Collections.newSetFromMap(new IdentityHashMap<>());
    for (UMLAbstractClass inner = umlClass; inner != null && visited.add(inner); ) {
      UMLAbstractClass current = inner;
      inner = fileClasses.stream().filter(fileClass -> fileClass != current && fileClass.isInnerClass(current)).findFirst().orElse(null);
      if (inner != null) {
        classes.add(new ClassRef(inner, Set.of()));
      }
    }
    return classes;
  }

  @Nullable
  private ClassRef enclosingClass(String simpleName, ReceiverScope scope) {
    return classAndEnclosingClasses(scope.context(), scope.umlModel()).stream()
            .filter(umlClass -> nonQualifiedName(umlClass.umlClass().getNonQualifiedName()).equals(simpleName)).findFirst().orElse(null);
  }

  @Nullable
  ClassRef getImportedClass(String qualifiedName, ReceiverScope scope) {
    try {
      // the qualified name of an import is resolved as the import itself
      Set<String> paths = filePathResolver(scope.context()).resolvePaths(scope.context().getSourceFile(), qualifiedName);
      return findClass(paths, nonQualifiedName(qualifiedName), Set.of(), scope.umlModel());
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  Optional<String> singleStaticImportOwner(String name, UMLAbstractClass context) {
    try {
      return filePathResolver(context).singleStaticImportOwner(name, context);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  List<String> onDemandStaticImportOwners(UMLAbstractClass context) {
    try {
      return filePathResolver(context).onDemandStaticImportOwners(context);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  private boolean hasNestedClass(UMLAbstractClass owner, String name, UMLModel umlModel) {
    return classesOfFile(owner.getSourceFile(), umlModel).stream()
            .anyMatch(umlClass -> owner.isInnerClass(umlClass) && umlClass.getNonQualifiedName().equals(name));
  }

  @Nullable
  private ReceiverType getFieldType(@Nullable Found<DeclaredField> found, ReceiverScope scope) {
    if (found == null) {
      return null;
    }
    DeclaredField declared = found.value();
    UMLAttribute attribute = declared.attribute();
    if (attribute == null) {
      // an enum constant has the type of its enum
      UMLAbstractClass enumClass = declared.declaringClass().umlClass();
      return new ReceiverType(typeOf(enumClass), enumClass, found.files());
    }
    return getDeclarationType(attribute.getVariableDeclaration(), null, new ClassRef(declared.declaringClass().umlClass(),
            found.files(), declared.declaringClass().bindings()), scope);
  }

  @Nullable
  private Found<DeclaredField> findField(ClassRef owner, String name, UMLModel umlModel) {
    // a private field is no member of the subclasses of its class, so a name there is looked up further (in the
    // enclosing scope of an anonymous subclass, as a local the anonymous class captures)
    return findInHierarchy(owner, umlModel, umlClass -> {
      DeclaredField field = findOwnField(umlClass, name);
      return field != null && umlClass.umlClass() != owner.umlClass() && field.member() != null
              && !inherits(field.member()) ? null : field;
    });
  }

  @Nullable
  static DeclaredField findOwnField(ClassRef umlClass, String name) {
    for (UMLEnumConstant enumConstant : umlClass.umlClass().getEnumConstants()) {
      if (enumConstant.getName().equals(name)) {
        return new DeclaredField(null, umlClass, enumConstant);
      }
    }
    for (UMLAttribute attribute : umlClass.umlClass().getAttributes()) {
      if (attribute.getName().equals(name)) {
        return new DeclaredField(attribute, umlClass, null);
      }
    }
    return null;
  }

  @Nullable
  <T> Found<T> findInHierarchy(ClassRef start, UMLModel umlModel, Function<ClassRef, T> finder) {
    List<Found<T>> found = new ArrayList<>();
    walkHierarchy(start, umlModel, current -> {
      T value = finder.apply(current);
      if (value != null) {
        found.add(new Found<>(value, current.files()));
      }
      return value != null;
    }, external -> {});
    return found.isEmpty() ? null : found.get(0);
  }


  Hierarchy hierarchyOf(ClassRef start, UMLModel umlModel) {
    Set<UMLAbstractClass> classes = new HashSet<>();
    Set<LibraryClass> libraryClasses = new LinkedHashSet<>();
    boolean[] complete = {true};
    walkHierarchy(start, umlModel, current -> {
      classes.add(current.umlClass());
      return false;
    }, external -> {
      LibraryClass libraryClass = libraryClassOf(external);
      if (libraryClass != null) {
        libraryClasses.add(libraryClass);
      } else {
        complete[0] = false;
      }
    });
    LibraryClass root = rootClass(start.umlClass());
    if (root != null) {
      libraryClasses.add(root);
    }
    return new Hierarchy(classes, libraryClasses, complete[0]);
  }

  // The superclass the class declares, or the one the language gives it: an enum extends the enum superclass of the
  // language of itself (Java: java.lang.Enum, JLS 8.9), whose methods (name(), ordinal(), compareTo) are members of
  // every enum
  @Nullable
  UMLType superclassOf(UMLAbstractClass umlClass) {
    if (umlClass instanceof UMLAnonymousClass anonymous) {
      return anonymousSupertype(anonymous);
    }
    String enumSuperclass = LanguageKnowledge.of(umlClass.getLANG()).enumSuperclass();
    if (umlClass.getSuperclass() == null && umlClass instanceof UMLClass declared && declared.isEnum() && enumSuperclass != null) {
      return UMLType.extractTypeObject(enumSuperclass + "<" + declared.getNonQualifiedName() + ">", declared.getLANG());
    }
    return umlClass.getSuperclass();
  }

  @Nullable
  private UMLType anonymousSupertype(UMLAnonymousClass anonymous) {
    return anonymousSupertypes.computeIfAbsent(anonymous, key -> {
      ObjectCreation innermost = null;
      for (VariableDeclarationContainer parent : anonymous.getParentContainers()) {
        if (parent instanceof UMLEnumConstant enumConstant) {
          return UMLType.extractTypeObject(enumConstant.getNonQualifiedClassName(), anonymous.getLANG());
        }
        for (VariableDeclarationContainer container : containerAndLambdas(parent)) {
          for (AbstractCall creation : container.getAllCreations()) {
            if (creation instanceof ObjectCreation objectCreation && objectCreation.getAnonymousClassDeclaration() != null
                    && creation.getLocationInfo().subsumes(anonymous.getLocationInfo())
                    && (innermost == null || innermost.getLocationInfo().subsumes(creation.getLocationInfo()))) {
              innermost = objectCreation;
            }
          }
        }
      }
      return innermost == null ? null : innermost.getType();
    });
  }

  static ReceiverType supertypeOf(UMLType supertype, ClassRef subtype) {
    return new ReceiverType(supertype, subtype.umlClass(), subtype.files(), subtype.bindings());
  }

  private static UMLType typeOf(UMLAbstractClass umlClass) {
    // the simple name, as the class is referred to in its own scope
    return UMLType.extractTypeObject(nonQualifiedName(umlClass.getNonQualifiedName()), umlClass.getLANG());
  }

  // A call binding to no operation may run the accessor a record declares implicitly for a component (see
  // recordAccessorOf), which returns the component, so it has the type the header declares for it: without it the calls
  // on its result bind to nothing, as `context.configuration().tables()` on the configuration an AnalyzerContext holds
  // (es_107987), and the code reading what such a call returns relates to nothing it reads
  @Nullable
  private ReceiverType getReturnType(AbstractCall call, ReceiverScope scope) {
    if (call instanceof MethodReference || call instanceof CreationReference) {
      // a reference is a value of the functional type it is converted to, not of what the referenced method returns
      return null;
    }
    Candidate bound = selectCandidate(call, invocationCandidates(call, scope), scope);
    if (bound == null) {
      return implicitAccessorType(call, scope);
    }
    if (bound.libraryMethod() != null) {
      return bound.libraryMethod().returnType();
    }
    UMLOperation operation = bound.operation();
    if (operation.getReturnParameter() == null || !isWrittenType(operation.getReturnParameter().getType(), bound.declaring().umlClass().getLANG())) {
      return null;
    }
    UMLType returnType = operation.getReturnParameter().getType();
    String returnTypeVariable = typeVariableName(returnType);
    ReceiverType inferred = returnTypeVariable == null ? null : inferTypeParameter(operation, bound.declaring(), returnTypeVariable, call, scope);
    return (inferred != null ? inferred : declaredType(returnType, operation, bound.declaring())).withFiles(bound.declaring().files());
  }

  // The type of the component a call on a record reads through its implicit accessor, as the record declares it, a type
  // variable of the record standing for what the receiver's type binds it to
  @Nullable
  private ReceiverType implicitAccessorType(AbstractCall call, ReceiverScope scope) {
    if (call instanceof ObjectCreation || call.getExpression() == null || !call.arguments().isEmpty()) {
      return null;
    }
    ReceiverType receiverType = getCallReceiverType(call, scope);
    ClassRef owner = receiverType == null ? null : getModelClass(receiverType, scope.umlModel());
    UMLAttribute component = owner == null ? null : implicitAccessorOf(owner.umlClass(), call);
    if (component == null || !isWrittenType(component.getType(), owner.umlClass().getLANG())) {
      return null;
    }
    return declaredType(component.getType(), null, owner).withFiles(owner.files());
  }


  private static UMLType boundOf(UMLType type, @Nullable VariableDeclarationContainer declaration, UMLAbstractClass umlClass) {
    List<UMLTypeParameter> typeParameters = new ArrayList<>();
    if (declaration != null) {
      typeParameters.addAll(declaration.getTypeParameters());
    }
    if (umlClass instanceof UMLClass classWithTypeParameters) {
      typeParameters.addAll(classWithTypeParameters.getTypeParameters());
    }
    Set<String> replaced = new HashSet<>();
    UMLType bound = type;
    // a bound may itself be a type parameter (e.g., <T extends U, U extends Foo>)
    for (String name = typeVariableName(bound); name != null && replaced.add(name); name = typeVariableName(bound)) {
      String typeVariable = name;
      Optional<UMLTypeParameter> typeParameter = typeParameters.stream()
              .filter(parameter -> parameter.getName().equals(typeVariable) && !parameter.getTypeBounds().isEmpty()).findFirst();
      if (typeParameter.isEmpty()) {
        break;
      }
      bound = typeParameter.get().getTypeBounds().get(0);
    }
    return bound;
  }

  @Nullable
  private ReceiverType getDeclarationType(@Nullable VariableDeclaration declaration, @Nullable VariableDeclarationContainer container,
                                          ClassRef declaring, ReceiverScope scope) {
    if (declaration == null) {
      return null;
    }
    if (isWrittenType(declaration.getType(), declaring.umlClass().getLANG())) {
      return declaredType(declaration.getType(), container, declaring);
    }
    if (!scope.visiting().add(declaration)) {
      return null;
    }
    UMLAbstractClass context = declaring.umlClass();
    if (declaration.getInitializer() == null) {
      // an inferred enhanced-for variable has the element type of the iterated expression
      AbstractExpression iterated = container == null ? null : enhancedForExpression(declaration, container);
      if (iterated == null) {
        // an implicitly typed lambda parameter has the type the functional interface of the lambda gives it
        ReceiverType lambdaParameterType = container == null ? null : getLambdaParameterType(declaration, container, scope);
        return lambdaParameterType == null ? null : lambdaParameterType.withFiles(declaring.files());
      }
      ReceiverType iteratedType = getFragmentType(iterated, new ReceiverScope(scope.nodes(), container,
              iterated.getLocationInfo(), context, scope.umlModel(), scope.visiting()));
      ReceiverType elementType = iteratedType == null ? null : getElementType(iteratedType, scope.umlModel());
      return elementType == null ? null : elementType.withFiles(declaring.files());
    }
    // inferred or untyped declarations take the type of their initializer
    AbstractExpression initializer = declaration.getInitializer();
    NodePool initializerNodes = nodePools.computeIfAbsent(initializer, key -> NodePool.of(initializer));
    ReceiverType initializerType = getFragmentType(initializer,
            new ReceiverScope(initializerNodes, container, declaration.getLocationInfo(), context, scope.umlModel(), scope.visiting()));
    return initializerType == null ? null : initializerType.withFiles(declaring.files());
  }









  // The type a type argument of the type gives a lambda parameter: none for a wildcard bounding no type, else its bound or
  // itself, as the type binds the type variables in it
  @Nullable
  static ReceiverType lambdaTypeArgument(ReceiverType type, UMLType argument) {
    if (argument instanceof WildcardType wildcard) {
      if (boundsNoType(wildcard)) {
        return null;
      }
      argument = UMLType.extractTypeObject(wildcard.getClassType(), type.context().getLANG());
    }
    return typeArgument(type, argument);
  }

  // Whether the wildcard bounds no type, as RM gives one without a bound
  private static boolean boundsNoType(WildcardType wildcard) {
    return wildcard.getClassType().equals(UNBOUNDED_WILDCARD.getClassType()) || wildcard.getClassType().equals(UNBOUNDED_WILDCARD.toQualifiedString());
  }

  static ReceiverType declaredType(UMLType type, @Nullable VariableDeclarationContainer declaration, ClassRef declaring) {
    String typeParameter = type instanceof LeafType leaf && (type.getTypeArguments() == null || type.getTypeArguments().isEmpty())
            ? leaf.getClassType() : null;
    boolean declarationTypeParameter = declaration != null && typeParameter != null
            && declaration.getTypeParameters().stream().anyMatch(parameter -> parameter.getName().equals(typeParameter));
    ReceiverType bound = typeParameter == null || declarationTypeParameter ? null : declaring.bindings().get(typeParameter);
    if (bound != null) {
      if (type.getArrayDimension() == 0) {
        return bound.withFiles(declaring.files());
      }
      UMLType arrayType = UMLType.extractTypeObject(bound.type().toQualifiedString() + "[]".repeat(type.getArrayDimension()),
              bound.context().getLANG());
      return new ReceiverType(arrayType, bound.context(), bound.files(), bound.bindings()).withFiles(declaring.files());
    }
    return new ReceiverType(boundOf(type, declaration, declaring.umlClass()), declaring.umlClass(), declaring.files(),
            declaring.bindings());
  }

  @Nullable
  static ReceiverType typeArgument(ReceiverType receiverType, UMLType argument) {
    if (argument instanceof WildcardType wildcard) {
      // "? extends Foo" stands for its upper bound, while "?" and "? super Foo" bound no type to read from (an unbounded
      // wildcard reads as Object, as a lambda's does, see lambdaTypeArgument)
      if (boundsNoType(wildcard) || wildcard.toQualifiedString().startsWith(LOWER_BOUNDED_WILDCARD)) {
        return null;
      }
      argument = UMLType.extractTypeObject(wildcard.getClassType(), receiverType.context().getLANG());
    }
    String typeVariable = typeVariableName(argument);
    ReceiverType bound = typeVariable == null ? null : receiverType.bindings().get(typeVariable);
    if (bound != null) {
      return bound.withFiles(receiverType.files());
    }
    return new ReceiverType(argument, receiverType.context(), receiverType.files(), receiverType.bindings());
  }

  @Nullable
  static String typeVariableName(UMLType type) {
    if (!(type instanceof LeafType leaf) || type.getArrayDimension() > 0
            || (type.getTypeArguments() != null && !type.getTypeArguments().isEmpty())) {
      return null;
    }
    return leaf.getClassType();
  }

  @Nullable
  private static AbstractExpression enhancedForExpression(VariableDeclaration declaration, VariableDeclarationContainer container) {
    for (VariableDeclarationContainer bodyContainer : containerAndLambdas(container)) {
      if (bodyContainer.getBody() == null) {
        continue;
      }
      for (CompositeStatementObject node : bodyContainer.getBody().getCompositeStatement().getInnerNodes()) {
        if (!node.getVariableDeclarations().contains(declaration)) {
          continue;
        }
        for (AbstractExpression expression : node.getExpressions()) {
          if (expression.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.ENHANCED_FOR_STATEMENT_EXPRESSION)) {
            return expression;
          }
        }
      }
    }
    return null;
  }

  static List<VariableDeclarationContainer> containerAndLambdas(VariableDeclarationContainer container) {
    List<VariableDeclarationContainer> containers = new ArrayList<>();
    Set<VariableDeclarationContainer> visited = Collections.newSetFromMap(new IdentityHashMap<>());
    Deque<VariableDeclarationContainer> pending = new ArrayDeque<>(List.of(container));
    while (!pending.isEmpty()) {
      VariableDeclarationContainer current = pending.poll();
      if (visited.add(current)) {
        containers.add(current);
        pending.addAll(current.getAllLambdas());
      }
    }
    return containers;
  }

  @Nullable
  private ReceiverType getElementType(ReceiverType iterableType, UMLModel umlModel) {
    if (iterableType.type().getArrayDimension() > 0) {
      return getIndexedElementType(iterableType);
    }
    ClassRef iterableClass = getModelClass(iterableType, umlModel);
    if (iterableClass == null) {
      return getLibraryElementType(iterableType);
    }
    Found<ReceiverType> found = findInHierarchy(iterableClass, umlModel, umlClass -> {
      List<UMLType> supertypes = new ArrayList<>();
      if (umlClass.umlClass().getSuperclass() != null) {
        supertypes.add(umlClass.umlClass().getSuperclass());
      }
      supertypes.addAll(umlClass.umlClass().getImplementedInterfaces());
      for (UMLType supertype : supertypes) {
        ReceiverType supertypeType = supertypeOf(supertype, umlClass);
        if (getModelClass(supertypeType, umlModel) == null) {
          ReceiverType elementType = getLibraryElementType(supertypeType);
          if (elementType != null) {
            return elementType;
          }
        }
      }
      return null;
    });
    return found == null ? null : found.value().withFiles(found.files());
  }

  // The element type of a type of the library its enhanced for loop iterates over: the type argument it gives the
  // iterable type of the language
  @Nullable
  private ReceiverType getLibraryElementType(ReceiverType iterableType) {
    LibraryClass rawType = libraryClassOf(iterableType);
    UMLAbstractClass context = iterableType.context();
    LibraryClass iterable = libraryClassNamed(context.getLANG(), LanguageKnowledge.of(context.getLANG()).iterable());
    return rawType == null || iterable == null ? null : rawType.typeArgument(iterableType, iterable, 0);
  }

  // The class of the platform library of the language of the context the name names there: the name as the imports of the
  // context qualify its first segment, or else as written
  @Nullable
  private LibraryClass libraryClass(String name, UMLAbstractClass context) {
    PlatformLibrary library = LanguageKnowledge.of(context.getLANG()).library();
    if (library == null) {
      return null;
    }
    try {
      String first = firstSegment(name);
      String rest = name.substring(first.length());
      List<String> candidates = new ArrayList<>();
      for (String candidate : filePathResolver(context).qualifiedNameCandidates(first, context)) {
        candidates.add(candidate + rest);
      }
      candidates.add(name);
      for (String candidate : candidates) {
        LibraryClass found = library.classNamed(candidate);
        if (found != null) {
          return found;
        }
      }
      return null;
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  /**
   * The qualified name of the class of the platform library the name names in the code of the context (a class the
   * language gives every file, an imported one); null when it names no class of the library.
   */
  @Nullable
  public String libraryClassName(String name, UMLAbstractClass context) {
    LibraryClass libraryClass = libraryClass(name, context);
    return libraryClass == null ? null : libraryClass.qualifiedName();
  }

  @Nullable
  private ReceiverType getLibraryFieldType(ReceiverType ownerType, String name) {
    LibraryClass rawType = libraryClassOf(ownerType);
    return rawType == null ? null : rawType.fieldType(name, ownerType);
  }

  @Nullable
  ClassRef getModelClass(ReceiverType receiverType, UMLModel umlModel) {
    if (!isWrittenType(receiverType.type(), receiverType.context().getLANG())) {
      return null;
    }
    if (receiverType.context() instanceof UMLAnonymousClass anonymous && receiverType.type().getArrayDimension() == 0
            && receiverType.type().getClassType().equals(typeOf(anonymous).getClassType())) {
      // the type of this in an anonymous class (its name is a number, which no named class has)
      return new ClassRef(anonymous, receiverType.files());
    }
    ClassRef found = memberType(receiverType, umlModel);
    if (found == null) {
      // the class may be declared in the file of the scope, which the resolver does not report
      Set<String> paths = new HashSet<>(resolvePaths(receiverType));
      paths.add(receiverType.context().getSourceFile());
      found = findClass(paths, nonQualifiedName(receiverType.type().getClassType()), receiverType.files(), umlModel);
      // A qualified name names the class it qualifies (JLS 6.5.5.2), not every class of its last segment: the
      // java.nio.file.Path that File#toPath returns, read in the file of Bazel's own vfs Path, is not that class
      // (bazel_24714: the creation new UnifiedCpu(...toPath()) bound to no constructor, so the test calling getCpus()
      // on it through the Cpu interface read no changed override)
      String written = receiverType.type().getClassType();
      if (found != null && written.contains(".") && !(found.umlClass().getName().equals(written)
              || found.umlClass().getName().endsWith("." + written))) {
        found = null;
      }
    }
    if (found == null || !(found.umlClass() instanceof UMLClass umlClass)) {
      return found;
    }
    List<UMLTypeParameter> typeParameters = umlClass.getTypeParameters();
    List<UMLType> typeArguments = receiverType.type().getTypeArguments();
    if (typeParameters.isEmpty() || typeArguments == null || typeArguments.size() != typeParameters.size()) {
      return found;
    }
    Map<String, ReceiverType> bindings = new HashMap<>();
    for (int i = 0; i < typeParameters.size(); i++) {
      ReceiverType bound = typeArgument(receiverType, typeArguments.get(i));
      if (bound != null) {
        bindings.put(typeParameters.get(i).getName(), bound);
      }
    }
    return new ClassRef(found.umlClass(), found.files(), bindings);
  }



  static Set<String> union(Set<String> files, Set<String> moreFiles) {
    Set<String> union = new LinkedHashSet<>(files);
    union.addAll(moreFiles);
    return union;
  }

  @Nullable
  private ClassRef findClass(Set<String> paths, String simpleName, Set<String> files, UMLModel umlModel) {
    for (String path : paths) {
      for (UMLClass umlClass : classesOfFile(path, umlModel)) {
        if (nonQualifiedName(umlClass.getNonQualifiedName()).equals(simpleName)) {
          Set<String> classFiles = new LinkedHashSet<>(files);
          classFiles.add(path);
          return new ClassRef(umlClass, classFiles);
        }
      }
    }
    return null;
  }

  /**
   * The class declaring the operation, of the model or of the file parsed to bind it, without attaching that file.
   */
  @Nullable
  public UMLClass declaringClass(UMLOperation operation, UMLModel umlModel) {
    for (UMLClass umlClass : classesOfFile(operation.getLocationInfo().getFilePath(), umlModel)) {
      if (umlClass.getOperations().contains(operation)) {
        return umlClass;
      }
    }
    return null;
  }

  List<UMLClass> classesOfFile(String path, UMLModel umlModel) {
    List<UMLClass> modelClasses = modelFiles.classesOf(umlModel, path);
    if (!modelClasses.isEmpty() || !PathFileUtils.isSupportedFile(path)) {
      return modelClasses;
    }
    try {
      return (umlModel == modelDiff.getParentModel() ? parentFilePathResolver : filePathResolver).classesOf(path);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  boolean isStaticName(String expression, ReceiverScope scope) {
    List<int[]> separators = nameSeparators(expression, scope.context().getLANG());
    if (separators == null) {
      return false;
    }
    String first = separators.isEmpty() ? expression : expression.substring(0, separators.get(0)[0]);
    if (first.equals(scope.context().getLANG().THIS) || first.equals(LanguageKnowledge.of(scope.context().getLANG()).superKeyword())) {
      return false;
    }
    return resolveSimpleName(first, scope).typeName();
  }

  // Whether the type is written, not left to be inferred, in code of the language
  static boolean isWrittenType(@Nullable UMLType type, Constants language) {
    return type != null && !(type instanceof InferredType) && !type.getClassType().equals(INFERRED_TYPE)
            && !type.getClassType().equals(LanguageKnowledge.of(language).inferredTypeName());
  }

  /**
   * The simple name of a class or type name, taken as RM takes it (UMLOperation#getNonQualifiedClassName,
   * UMLModel#matchGeneralization): after the last '.', which joins qualified names in RM's model of every
   * language (UMLType#extractTypeObject and the C++ import names turn '::' into '.').
   */
  static String nonQualifiedName(String name) {
    return name.contains(".") ? name.substring(name.lastIndexOf(".") + 1) : name;
  }

  public record ReceiverType(UMLType type, UMLAbstractClass context, Set<String> files, Map<String, ReceiverType> bindings) {
    public ReceiverType(UMLType type, UMLAbstractClass context) {
      this(type, context, Set.of(), Map.of());
    }

    public ReceiverType(UMLType type, UMLAbstractClass context, Set<String> files) {
      this(type, context, files, Map.of());
    }

    ReceiverType withFiles(Set<String> moreFiles) {
      if (moreFiles.isEmpty()) {
        return this;
      }
      Set<String> allFiles = new LinkedHashSet<>(moreFiles);
      allFiles.addAll(files);
      return new ReceiverType(type, context, allFiles, bindings);
    }
  }

  record ClassRef(UMLAbstractClass umlClass, Set<String> files, Map<String, ReceiverType> bindings) {
    ClassRef(UMLAbstractClass umlClass, Set<String> files) {
      this(umlClass, files, Map.of());
    }
  }

  record Found<T>(T value, Set<String> files) {
  }

  private record UnqualifiedField(@Nullable Found<DeclaredField> field) {
  }

  record PendingSupertype(UMLType type, ClassRef subtype) {
  }

  record DeclaredField(@Nullable UMLAttribute attribute, ClassRef declaringClass, @Nullable UMLEnumConstant enumConstant) {
    UMLAttribute member() {
      return attribute != null ? attribute : enumConstant;
    }
  }

  private record NameLookup(@Nullable VariableDeclaration local, @Nullable UnqualifiedField field, ReceiverScope scope) {
  }

  record Hierarchy(Set<UMLAbstractClass> classes, Set<LibraryClass> libraryClasses, boolean complete) {
  }

  // A method or constructor a call may bind to: an operation of the model, or a method of the platform library
  record Candidate(@Nullable UMLOperation operation, @Nullable ClassRef declaring, @Nullable LibraryMethod libraryMethod,
                           List<ReceiverType> parameters, int required, boolean varargs, List<String> signature) {
  }

  static final class NodePool {
    private final List<LeafExpression> nodes = new ArrayList<>();
    private final Map<LeafExpression, TernaryOperatorExpression> conditionals = new IdentityHashMap<>();
    private final Map<LeafExpression, String> operators = new IdentityHashMap<>();

    @Nullable
    String operator(LeafExpression infixExpression) {
      return operators.get(infixExpression);
    }

    @Nullable
    Map.Entry<AbstractCall, Integer> callTaking(LambdaExpressionObject lambda) {
      return callTaking(lambda.getLocationInfo(), lambda.getString());
    }

    // The innermost call taking the code at the location as an argument, with the index of that argument: the argument
    // RM records as the code's text, as RM core matches a lambda to an argument (AbstractCodeFragment)
    @Nullable
    Map.Entry<AbstractCall, Integer> callTaking(LocationInfo location, String code) {
      Map.Entry<AbstractCall, Integer> innermost = null;
      for (LeafExpression node : nodes) {
        if (!(node instanceof AbstractCall call) || !call.getLocationInfo().subsumes(location)) {
          continue;
        }
        for (int i = 0; i < call.arguments().size(); i++) {
          if (call.arguments().get(i).equals(code)
                  && (innermost == null || innermost.getKey().getLocationInfo().subsumes(call.getLocationInfo()))) {
            innermost = Map.entry(call, i);
          }
        }
      }
      return innermost;
    }

    @Nullable
    TernaryOperatorExpression conditional(LeafExpression node) {
      return conditionals.get(node);
    }

    static NodePool of(@Nullable VariableDeclarationContainer container) {
      NodePool pool = new NodePool();
      if (container != null) {
        pool.addContainer(container);
      }
      return pool;
    }

    static NodePool of(AbstractExpression expression) {
      NodePool pool = new NodePool();
      pool.add(expression);
      for (LambdaExpressionObject lambda : expression.getLambdas()) {
        pool.addContainer(lambda);
      }
      return pool;
    }

    private void addContainer(VariableDeclarationContainer container) {
      Deque<VariableDeclarationContainer> pending = new ArrayDeque<>(List.of(container));
      Set<VariableDeclarationContainer> visited = new HashSet<>();
      while (!pending.isEmpty()) {
        VariableDeclarationContainer current = pending.poll();
        if (!visited.add(current)) {
          continue;
        }
        if (current instanceof UMLAttribute attribute) {
          // the code of an attribute is its initializer (its body is the one of a lambda initializing it)
          AbstractExpression initializer = attribute.getVariableDeclaration().getInitializer();
          if (initializer != null) {
            add(initializer);
          }
        } else if (current.getBody() != null) {
          for (AbstractStatement statement : current.getBody().getCompositeStatement().getAllStatements()) {
            add(statement);
            if (statement instanceof CompositeStatementObject composite) {
              composite.getExpressions().forEach(this::add);
            }
          }
        }
        if (current.getDefaultExpression() != null) {
          add(current.getDefaultExpression());
        }
        pending.addAll(current.getAllLambdas());
        for (UMLAnonymousClass anonymousClass : current.getAnonymousClassList()) {
          pending.addAll(anonymousClass.getOperations());
        }
      }
    }

    private void add(AbstractCodeFragment fragment) {
      for (List<? extends LeafExpression> kind : List.of(fragment.getVariables(), fragment.getMethodInvocations(),
              fragment.getCreations(), fragment.getTextBlocks(), fragment.getStringLiterals(), fragment.getCharLiterals(),
              fragment.getNumberLiterals(), fragment.getNullLiterals(), fragment.getBooleanLiterals(), fragment.getTypeLiterals(),
              fragment.getInfixExpressions(), fragment.getAssignments(), fragment.getArrayAccesses(), fragment.getPrefixExpressions(),
              fragment.getPostfixExpressions(), fragment.getThisExpressions(), fragment.getParenthesizedExpressions(),
              fragment.getCastExpressions(), fragment.getInstanceofExpressions(), fragment.getPatternInstanceofExpressions())) {
        nodes.addAll(kind);
      }
      // RM adds each infix expression and its operator in the same step, so they share their index
      List<LeafExpression> infixExpressions = fragment.getInfixExpressions();
      List<String> infixOperators = fragment.getInfixOperators();
      if (infixExpressions.size() == infixOperators.size()) {
        for (int i = 0; i < infixExpressions.size(); i++) {
          operators.put(infixExpressions.get(i), infixOperators.get(i));
        }
      }
      for (TernaryOperatorExpression ternary : fragment.getTernaryOperatorExpressions()) {
        LeafExpression node = ternary.asLeafExpression();
        nodes.add(node);
        conditionals.put(node, ternary);
      }
    }

    @Nullable
    LeafExpression longestStartingAt(int start, int end, @Nullable LeafExpression excluded) {
      LeafExpression longest = null;
      for (LeafExpression node : nodes) {
        LocationInfo location = node.getLocationInfo();
        if (node == excluded || location.getStartOffset() != start || location.getEndOffset() >= end) {
          continue;
        }
        if (longest == null || location.getEndOffset() > longest.getLocationInfo().getEndOffset()
                || (location.getEndOffset() == longest.getLocationInfo().getEndOffset() && node instanceof AbstractCall)) {
          longest = node;
        }
      }
      return longest;
    }

    @Nullable
    LeafExpression exactly(int start, int end) {
      LeafExpression found = null;
      for (LeafExpression node : nodes) {
        LocationInfo location = node.getLocationInfo();
        if (location.getStartOffset() == start && location.getEndOffset() == end && (found == null || node instanceof AbstractCall)) {
          found = node;
        }
      }
      return found;
    }

    @Nullable
    LeafExpression outermostInside(int start, int end) {
      LeafExpression outermost = null;
      for (LeafExpression node : nodes) {
        LocationInfo location = node.getLocationInfo();
        if (location.getStartOffset() <= start || location.getEndOffset() >= end) {
          continue;
        }
        LocationInfo current = outermost == null ? null : outermost.getLocationInfo();
        if (current == null || location.getStartOffset() < current.getStartOffset()
                || (location.getStartOffset() == current.getStartOffset() && location.getEndOffset() > current.getEndOffset())) {
          outermost = node;
        }
      }
      return outermost;
    }

    @Nullable
    LeafExpression earliestEndingAt(int start, int end) {
      LeafExpression earliest = null;
      for (LeafExpression node : nodes) {
        LocationInfo location = node.getLocationInfo();
        if (location.getStartOffset() <= start || location.getEndOffset() != end) {
          continue;
        }
        if (earliest == null || location.getStartOffset() < earliest.getLocationInfo().getStartOffset()) {
          earliest = node;
        }
      }
      return earliest;
    }

    List<LeafExpression> argumentsOf(AbstractCall call) {
      LocationInfo callLocation = call.getLocationInfo();
      List<LeafExpression> callArguments = new ArrayList<>();
      int after = callLocation.getStartOffset();
      for (String argument : call.arguments()) {
        LeafExpression found = null;
        for (LeafExpression node : nodes) {
          LocationInfo location = node.getLocationInfo();
          if (location.getStartOffset() <= after || location.getEndOffset() >= callLocation.getEndOffset()
                  || !node.getString().equals(argument)) {
            continue;
          }
          boolean nested = nodes.stream().anyMatch(other -> other instanceof AbstractCall otherCall && otherCall != call
                  && strictlyInside(otherCall.getLocationInfo(), callLocation) && strictlyInside(location, otherCall.getLocationInfo()));
          if (!nested && (found == null || location.getStartOffset() < found.getLocationInfo().getStartOffset())) {
            found = node;
          }
        }
        callArguments.add(found);
        if (found != null) {
          after = found.getLocationInfo().getEndOffset() - 1;
        }
      }
      return callArguments;
    }

    private static boolean strictlyInside(LocationInfo inner, LocationInfo outer) {
      return outer.subsumes(inner) && (inner.getStartOffset() > outer.getStartOffset() || inner.getEndOffset() < outer.getEndOffset());
    }
  }

  private record SimpleName(boolean typeName, @Nullable ReceiverType type) {
    static final SimpleName TYPE_NAME = new SimpleName(true, null);

    static SimpleName variable(@Nullable ReceiverType type) {
      return new SimpleName(false, type);
    }
  }

  record ReceiverScope(NodePool nodes, @Nullable VariableDeclarationContainer container, LocationInfo location,
                               UMLAbstractClass context, UMLModel umlModel, Set<VariableDeclaration> visiting) {
  }
}
