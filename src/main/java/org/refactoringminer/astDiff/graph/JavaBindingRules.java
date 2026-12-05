package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.graph.PlatformLibrary.LibraryClass;
import org.refactoringminer.astDiff.graph.PlatformLibrary.LibraryMethod;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.Candidate;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.ClassRef;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.Found;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.Hierarchy;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.NodePool;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.PendingSupertype;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.ReceiverScope;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.ReceiverType;

/**
 * Java's binding rules (see BindingRules), as the Java Language Specification gives them: overload resolution in its
 * phases and by the most specific method (JLS 15.12.2), method and creation references by the functional interface they
 * are passed as (JLS 15.13), lambda parameters typed by that interface and type parameters inferred from the arguments
 * (JLS 15.27.3, 18), a call without a receiver looked up in the innermost enclosing class having a method of its name, then
 * the static imports (JLS 15.12.1), private fields not inherited (JLS 8.2), supertypes looked into through the
 * superclasses, then the interfaces, overriding (JLS 8.4.8) and the dispatch of a call to the method an instance runs
 * (JLS 15.12.4.4), a simple type name naming first a member type of the classes in scope (JLS 6.4.1, 8.5), and a name
 * alone in a case label naming a constant of the enum switched on (JLS 14.11.1). The types it reads are those the
 * resolver gives from RM's model.
 */
final class JavaBindingRules implements BindingRules {
  private final ReceiverTypeResolver resolver;
  // The simple names found to name no member type in the scope of a class, and the classes whose member types are being
  // looked up (see memberType)
  private final Map<UMLAbstractClass, Set<String>> nonMemberTypes = new IdentityHashMap<>();
  private final Set<UMLAbstractClass> memberTypeLookups = Collections.newSetFromMap(new IdentityHashMap<>());

  JavaBindingRules(ReceiverTypeResolver resolver) {
    this.resolver = resolver;
  }

  @Override
  public boolean inherits(UMLAttribute field) {
    return field.getVisibility() != Visibility.PRIVATE;
  }

  @Override
  public List<Candidate> unqualifiedCandidates(String name, ReceiverScope scope) {
    // the methods of the innermost class having a member method with the name, or else the statically imported ones
    for (ClassRef umlClass : resolver.enclosingClasses(scope)) {
      List<Candidate> members = resolver.methods(umlClass, name, scope.umlModel());
      if (!members.isEmpty()) {
        return members;
      }
    }
    UMLAbstractClass context = scope.context();
    Optional<String> staticOwner = resolver.singleStaticImportOwner(name, context);
    if (staticOwner.isPresent()) {
      ClassRef importedClass = resolver.getImportedClass(staticOwner.get(), scope);
      return importedClass == null ? List.of() : resolver.methods(importedClass, name, scope.umlModel());
    }
    List<Candidate> imported = new ArrayList<>();
    for (String onDemandOwner : resolver.onDemandStaticImportOwners(context)) {
      ClassRef importedClass = resolver.getImportedClass(onDemandOwner, scope);
      if (importedClass != null) {
        imported.addAll(resolver.methods(importedClass, name, scope.umlModel()));
      }
    }
    return imported;
  }

  @Override
  @Nullable
  public Candidate selectCandidate(AbstractCall call, List<Candidate> candidates, ReceiverScope scope) {
    if (candidates.isEmpty()) {
      return null;
    }
    if (call instanceof MethodReference || call instanceof CreationReference) {
      return candidates.size() == 1 ? candidates.get(0) : selectByTargetArity(call, candidates, scope);
    }
    List<Argument> arguments = argumentsOf(call, scope);
    Set<Candidate> possibleInAnyPhase = new LinkedHashSet<>();
    boolean undecidedEarlierPhase = false;
    for (Phase phase : Phase.values()) {
      List<Candidate> possible = new ArrayList<>();
      List<Candidate> applicable = new ArrayList<>();
      for (Candidate candidate : candidates) {
        Fit fit = applicability(candidate, arguments, phase, scope.umlModel());
        if (fit != Fit.NO) {
          possible.add(candidate);
        }
        if (fit == Fit.YES) {
          applicable.add(candidate);
        }
      }
      possibleInAnyPhase.addAll(possible);
      if (possible.isEmpty()) {
        continue;
      }
      if (applicable.isEmpty() || undecidedEarlierPhase) {
        // the call may be bound in this phase or in a later one
        undecidedEarlierPhase = true;
        continue;
      }
      for (Candidate candidate : applicable) {
        if (possible.stream().allMatch(other -> other == candidate
                || strictlyMoreSpecific(candidate, other, phase, arguments.size(), scope.umlModel()))) {
          return candidate;
        }
      }
      return null;
    }
    return possibleInAnyPhase.size() == 1 ? possibleInAnyPhase.iterator().next() : null;
  }

  /**
   * The method or constructor a reference passed as an argument refers to, among the candidates of its name: the one
   * taking as many parameters as the single abstract method of the functional interface of the parameter it is passed
   * to (JLS 15.13.1). A reference through a type to an instance method takes the receiver as the first of them. A
   * reference given as anything else than an argument (an initializer, a returned value) is not decided.
   */
  @Nullable
  private Candidate selectByTargetArity(AbstractCall reference, List<Candidate> candidates, ReceiverScope scope) {
    Map.Entry<AbstractCall, Integer> taking = scope.nodes().callTaking(reference.getLocationInfo(), reference.getString());
    if (taking == null) {
      return null;
    }
    AbstractCall call = taking.getKey();
    Candidate called = selectCandidate(call, resolver.invocationCandidates(call, scope), scope);
    if (called == null) {
      return null;
    }
    Integer arity;
    LibraryMethod calledMethod = called.libraryMethod();
    if (calledMethod != null) {
      if (taking.getValue() > calledMethod.parameters().size() - 1 && !called.varargs()) {
        return null;
      }
      LibraryClass functionalInterface = calledMethod.argumentClass(taking.getValue());
      if (functionalInterface == null) {
        // a parameter typed by a type variable of the library type takes the type the receiver's type gives it, as the T
        // of BiConsumer#accept on a BiConsumer<Function<Foo, Object>, ...>: the reference converts to that type
        ReceiverType bound = calledMethod.argumentType(taking.getValue());
        arity = bound == null ? null : functionalArity(bound, scope.umlModel());
      } else {
        arity = functionalInterface.functionArity();
      }
    } else {
      ReceiverType functionalType = calledParameterType(called, taking.getValue());
      arity = functionalType == null ? null : functionalArity(functionalType, scope.umlModel());
    }
    if (arity == null || arity < 0) {
      return null;
    }
    // Type::method may name a static method taking them all, or an instance method of the type taking all but the first
    boolean throughType = reference instanceof MethodReference && reference.getExpression() != null
            && resolver.isStaticName(reference.getExpression(), scope);
    List<Candidate> fitting = new ArrayList<>();
    for (Candidate candidate : candidates) {
      if (refersWithArity(candidate, arity, throughType)) {
        fitting.add(candidate);
      }
    }
    return fitting.size() == 1 ? fitting.get(0) : null;
  }

  // Whether the candidate can be called with as many arguments
  private boolean takesArity(Candidate candidate, int arity) {
    int parameters = candidate.parameters().size();
    return arity >= 0 && (candidate.required() <= arity && arity <= parameters || candidate.varargs() && arity >= parameters - 1);
  }

  /**
   * The number of parameters of the single abstract method of the type, a functional interface; -1 when the type is no
   * functional interface (a primitive, an array, a class, an interface with several abstract methods), null when it is
   * not known (a type outside the model and the platform library, a hierarchy reaching such types).
   */
  @Nullable
  private Integer functionalArity(ReceiverType type, UMLModel umlModel) {
    if (ReceiverTypeResolver.isPrimitive(type) || type.type().getArrayDimension() > 0) {
      return -1;
    }
    ClassRef modelClass = resolver.getModelClass(type, umlModel);
    if (modelClass != null) {
      if (!(modelClass.umlClass() instanceof UMLClass umlClass) || !umlClass.isInterface()) {
        return -1;
      }
      List<UMLOperation> abstractMethods = new ArrayList<>();
      Set<List<String>> signatures = new HashSet<>();
      boolean[] external = {false};
      walkHierarchy(modelClass, umlModel, current -> {
        for (UMLOperation operation : current.umlClass().getOperations()) {
          if (operation.isStatic() || operation.isConstructor() || !signatures.add(ReceiverTypeResolver.candidate(operation, current).signature())) {
            continue;
          }
          if (operation.getBody() == null && !operation.isDefault() && !isRootMethod(operation, current.umlClass())) {
            abstractMethods.add(operation);
          }
        }
        return false;
      }, supertype -> external[0] = true);
      if (abstractMethods.size() == 1) {
        return abstractMethods.get(0).getParametersWithoutReturnType().size();
      }
      if (abstractMethods.size() > 1 || !external[0]) {
        return -1;
      }
      return null;
    }
    LibraryClass libraryClass = resolver.libraryClassOf(type);
    return libraryClass == null ? null : libraryClass.functionArity();
  }

  private List<Argument> argumentsOf(AbstractCall call, ReceiverScope scope) {
    List<LeafExpression> nodes = scope.nodes().argumentsOf(call);
    List<Argument> arguments = new ArrayList<>();
    for (int i = 0; i < call.arguments().size(); i++) {
      LeafExpression node = nodes.get(i);
      if (node != null && node.getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.NULL_LITERAL)) {
        arguments.add(new Argument(null, true, false, null));
      } else {
        boolean reference = node instanceof MethodReference || node instanceof CreationReference;
        arguments.add(new Argument(node != null ? resolver.getNodeType(node, scope) : resolver.getNameType(call.arguments().get(i), scope), false,
                reference, reference ? referentsOf((AbstractCall) node, scope) : null));
      }
    }
    return arguments;
  }

  private Fit applicability(Candidate candidate, List<Argument> arguments, Phase phase, UMLModel umlModel) {
    int count = arguments.size();
    int parameters = candidate.parameters().size();
    if (!phase.equals(Phase.VARIABLE_ARITY)) {
      if (count > parameters || count < candidate.required()) {
        return Fit.NO;
      }
      return fitAll(arguments, i -> candidate.parameters().get(i), phase.equals(Phase.LOOSE), umlModel);
    }
    if (!candidate.varargs() || count < parameters - 1) {
      return Fit.NO;
    }
    ReceiverType last = candidate.parameters().get(parameters - 1);
    ReceiverType component = last == null || last.type().getArrayDimension() == 0 ? null
            : new ReceiverType(ReceiverTypeResolver.arrayComponent(last.type(), last.context().getLANG()), last.context(), last.files(), last.bindings());
    return fitAll(arguments, i -> i < parameters - 1 ? candidate.parameters().get(i) : component, true, umlModel);
  }

  private Fit fitAll(List<Argument> arguments, IntFunction<ReceiverType> parameterAt, boolean loose, UMLModel umlModel) {
    Fit result = Fit.YES;
    for (int i = 0; i < arguments.size(); i++) {
      Fit fit = fit(arguments.get(i), parameterAt.apply(i), loose, umlModel);
      if (fit == Fit.NO) {
        return Fit.NO;
      }
      if (fit == Fit.UNKNOWN) {
        result = Fit.UNKNOWN;
      }
    }
    return result;
  }

  private Fit fit(Argument argument, @Nullable ReceiverType parameter, boolean loose, UMLModel umlModel) {
    if (argument.nullLiteral()) {
      return parameter != null && ReceiverTypeResolver.isPrimitive(parameter) ? Fit.NO : Fit.YES;
    }
    if (argument.reference() && parameter != null) {
      // a reference is potentially compatible with a functional interface only, and only when a method it may refer to
      // takes as many parameters as the function of the interface (JLS 15.12.2.1), as which method it refers to follows
      // from that interface: StEnvelope::new, whose one accessible constructor takes two, fits the two-parameter builders
      // of the overloaded def(...) of es_116964 only
      Integer arity = functionalArity(parameter, umlModel);
      if (arity != null && arity < 0) {
        return Fit.NO;
      }
      Referents referents = argument.referents();
      if (arity == null || referents == null) {
        return Fit.UNKNOWN;
      }
      if (referents.accessible().stream().noneMatch(referent -> refersWithArity(referent, arity, referents.throughType()))) {
        return Fit.NO;
      }
      return referents.exact() == null ? Fit.UNKNOWN : fitExactReference(referents, parameter, arity, umlModel);
    }
    if (parameter == null) {
      // a type variable takes any reference, and a primitive by boxing
      if (argument.type() == null) {
        return loose ? Fit.YES : Fit.UNKNOWN;
      }
      return loose || !ReceiverTypeResolver.isPrimitive(argument.type()) ? Fit.YES : Fit.NO;
    }
    return argument.type() == null ? Fit.UNKNOWN : fitType(argument.type(), parameter, loose, umlModel);
  }

  // The methods the reference may refer to (JLS 15.13.1); null when none is known, as the methods of a class outside the
  // model and the platform library
  @Nullable
  private Referents referentsOf(AbstractCall reference, ReceiverScope scope) {
    List<Candidate> accessible = resolver.invocationCandidates(reference, scope).stream().filter(candidate -> accessible(candidate, scope)).toList();
    if (accessible.isEmpty()) {
      return null;
    }
    boolean throughType = reference instanceof MethodReference && reference.getExpression() != null
            && resolver.isStaticName(reference.getExpression(), scope);
    // exact: one method to refer to, of fixed arity and not generic, named through a type that is not raw (only the
    // class created is checked for it, the type of Type::method being only the text of the reference)
    Candidate only = accessible.size() == 1 ? accessible.get(0) : null;
    boolean exact = only != null && !only.varargs()
            && (only.operation() != null ? only.operation().getTypeParameters().isEmpty() : !only.libraryMethod().isGeneric())
            && !(throughType && only.declaring() != null && only.declaring().umlClass() instanceof UMLClass generic && !generic.getTypeParameters().isEmpty())
            && !(reference instanceof CreationReference creation && only.declaring() != null
            && only.declaring().umlClass() instanceof UMLClass created && !created.getTypeParameters().isEmpty()
            && (creation.getType() == null || creation.getType().getTypeArguments().isEmpty()));
    return new Referents(accessible, throughType, exact ? only : null);
  }

  // Whether the reference may refer to the method as a function of the arity: Type::method to a static method taking
  // them all, or to an instance method of the type taking all but the first, the receiver (JLS 15.13.1)
  private boolean refersWithArity(Candidate referent, int arity, boolean throughType) {
    boolean isStatic = referent.operation() != null ? referent.operation().isStatic()
            : referent.libraryMethod() != null && referent.libraryMethod().isStatic();
    boolean constructor = referent.operation() != null && referent.operation().isConstructor();
    return takesArity(referent, arity) && (!throughType || isStatic || constructor)
            || throughType && !isStatic && !constructor && takesArity(referent, arity - 1);
  }

  // An exact reference is pertinent to applicability (JLS 15.12.2.2): it fits a functional interface only when the
  // parameters of the function can be passed to the method it refers to (JLS 15.13.2), as the (Source, Expression) of a
  // BiFunction to the constructor of StEnvelope, and not the (Source, Configuration) of a ConfigurationAwareBuilder
  private Fit fitExactReference(Referents referents, ReceiverType functionalType, int arity, UMLModel umlModel) {
    Candidate exact = referents.exact();
    if (!refersWithArity(exact, arity, referents.throughType())) {
      return Fit.NO;
    }
    // the first parameter of a function referring to an instance method through a type is its receiver
    int receivers = arity - exact.parameters().size();
    if (receivers < 0) {
      return Fit.UNKNOWN;
    }
    for (int i = 0; i < exact.parameters().size(); i++) {
      ReceiverType functionParameter = getFunctionalParameterType(functionalType, i + receivers, umlModel);
      ReceiverType methodParameter = exact.parameters().get(i);
      // a parameter of a type not known here, as a type variable of the called method (the P1 of a NodeCtor4<P1, ...>
      // NodeInfo.create infers), may be anything
      if (functionParameter != null && methodParameter != null && isKnownType(functionParameter, umlModel)
              && fitType(functionParameter, methodParameter, true, umlModel) == Fit.NO) {
        return Fit.NO;
      }
    }
    return Fit.UNKNOWN;
  }

  // A primitive, an array of known components, a class of the model or of the platform library
  private boolean isKnownType(ReceiverType type, UMLModel umlModel) {
    if (type.type().getArrayDimension() > 0) {
      return isKnownType(component(type), umlModel);
    }
    return ReceiverTypeResolver.isPrimitive(type) || resolver.getModelClass(type, umlModel) != null || resolver.libraryClassOf(type) != null;
  }

  // Whether code of the scope may refer to the method or constructor, by the access the language of its class gives its
  // visibility (LanguageKnowledge.Language#memberAccess): code within its top level class or its package, or for a method
  // that subclasses may use, code of a subclass (a constructor is reached from a subclass by its super call alone).
  // The candidates of the platform library are public members already. Members the language leaves accessible everywhere, and classes
  // whose top level class is not in the model, keep every candidate
  private boolean accessible(Candidate candidate, ReceiverScope scope) {
    if (candidate.operation() == null || candidate.declaring() == null) {
      return true;
    }
    UMLAbstractClass declaring = candidate.declaring().umlClass();
    Visibility visibility = candidate.operation().getVisibility();
    LanguageKnowledge.Access access = visibility == null ? null : LanguageKnowledge.of(declaring.getLANG()).memberAccess().get(visibility);
    if (access == null) {
      return true;
    }
    // RM gives a nested class the name of the class enclosing it as its package
    UMLClass declaringTop = topLevelOf(declaring, scope.umlModel());
    UMLClass contextTop = topLevelOf(scope.context(), scope.umlModel());
    if (declaringTop == null || contextTop == null) {
      return true;
    }
    boolean within = switch (access.scope()) {
      case TOP_LEVEL_CLASS -> declaringTop == contextTop;
      case PACKAGE -> Objects.equals(declaringTop.getPackageName(), contextTop.getPackageName());
    };
    return within || access.subclasses() && !candidate.operation().isConstructor() && resolver.enclosingClasses(scope).stream()
            .anyMatch(enclosing -> resolver.hierarchyOf(enclosing, scope.umlModel()).classes().contains(declaring));
  }

  // The top level class of the file declaring the class, holding it
  @Nullable
  private UMLClass topLevelOf(UMLAbstractClass umlClass, UMLModel umlModel) {
    if (umlClass instanceof UMLClass top && top.isTopLevel()) {
      return top;
    }
    LocationInfo location = umlClass.getLocationInfo();
    for (UMLClass candidate : umlModel.getClassList()) {
      if (candidate.isTopLevel() && candidate.getLocationInfo().getFilePath().equals(location.getFilePath())
              && candidate.getLocationInfo().subsumes(location)) {
        return candidate;
      }
    }
    return null;
  }

  private boolean strictlyMoreSpecific(Candidate candidate, Candidate other, Phase phase, int arguments, UMLModel umlModel) {
    return moreSpecific(candidate, other, phase, arguments, umlModel) && !moreSpecific(other, candidate, phase, arguments, umlModel);
  }

  private boolean moreSpecific(Candidate candidate, Candidate other, Phase phase, int arguments, UMLModel umlModel) {
    if (!phase.equals(Phase.VARIABLE_ARITY)) {
      if (candidate.parameters().size() != other.parameters().size()) {
        return false;
      }
      for (int i = 0; i < candidate.parameters().size(); i++) {
        if (!parameterMoreSpecific(candidate.parameters().get(i), other.parameters().get(i), umlModel)) {
          return false;
        }
      }
      return true;
    }
    for (int i = 0; i < arguments; i++) {
      if (!parameterMoreSpecific(variableArityParameter(candidate, i), variableArityParameter(other, i), umlModel)) {
        return false;
      }
    }
    return other.parameters().size() != arguments + 1
            || parameterMoreSpecific(variableArityParameter(candidate, arguments), variableArityParameter(other, arguments), umlModel);
  }

  @Nullable
  private ReceiverType variableArityParameter(Candidate candidate, int index) {
    int last = candidate.parameters().size() - 1;
    if (index < last) {
      return candidate.parameters().get(index);
    }
    ReceiverType varargs = candidate.parameters().get(last);
    return varargs == null || varargs.type().getArrayDimension() == 0 ? varargs
            : new ReceiverType(ReceiverTypeResolver.arrayComponent(varargs.type(), varargs.context().getLANG()), varargs.context(), varargs.files(), varargs.bindings());
  }

  private boolean parameterMoreSpecific(@Nullable ReceiverType parameter, @Nullable ReceiverType otherParameter, UMLModel umlModel) {
    if (otherParameter == null) {
      return parameter == null || !ReceiverTypeResolver.isPrimitive(parameter);
    }
    if (parameter == null) {
      LibraryClass otherClass = resolver.libraryClassOf(otherParameter);
      return otherClass != null && otherClass.equals(ReceiverTypeResolver.rootClass(otherParameter.context()));
    }
    return fitType(parameter, otherParameter, false, umlModel) == Fit.YES;
  }

  private Fit fitType(ReceiverType argument, ReceiverType parameter, boolean loose, UMLModel umlModel) {
    UMLType argumentType = argument.type();
    UMLType parameterType = parameter.type();
    String argumentName = ReceiverTypeResolver.mainTypeName(argumentType);
    String parameterName = ReceiverTypeResolver.mainTypeName(parameterType);
    if (argumentName == null || parameterName == null) {
      return Fit.UNKNOWN;
    }
    int argumentDimension = argumentType.getArrayDimension();
    int parameterDimension = parameterType.getArrayDimension();
    if (argumentDimension != parameterDimension) {
      // an array is a subtype of the array supertypes of the language (Java: Object, Cloneable and Serializable)
      if (argumentDimension < parameterDimension) {
        return Fit.NO;
      }
      LibraryClass parameterClass = resolver.libraryClassOf(parameter);
      return parameterClass != null && LanguageKnowledge.of(parameter.context().getLANG()).arraySupertypes().contains(parameterClass.qualifiedName())
              ? Fit.YES : parameterClass != null || resolver.getModelClass(parameter, umlModel) != null ? Fit.NO : Fit.UNKNOWN;
    }
    LanguageKnowledge.Primitives primitives = LanguageKnowledge.of(argument.context().getLANG()).primitives();
    boolean primitiveArgument = primitives != null && primitives.isPrimitive(argumentName);
    boolean primitiveParameter = primitives != null && primitives.isPrimitive(parameterName);
    if (argumentDimension > 0) {
      if (primitiveArgument || primitiveParameter) {
        return argumentName.equals(parameterName) ? Fit.YES : Fit.NO;
      }
      return fitReference(component(argument), component(parameter), umlModel);
    }
    if (primitiveArgument && primitiveParameter) {
      return argumentName.equals(parameterName) || primitives.widens(argumentName, parameterName) ? Fit.YES : Fit.NO;
    }
    if (primitiveArgument) {
      if (!loose) {
        return Fit.NO;
      }
      UMLType boxed = UMLType.extractTypeObject(primitives.boxes().get(argumentName), argument.context().getLANG());
      return fitReference(new ReceiverType(boxed, argument.context()), parameter, umlModel);
    }
    if (primitiveParameter) {
      if (!loose) {
        return Fit.NO;
      }
      LibraryClass argumentClass = resolver.libraryClassOf(argument);
      if (argumentClass == null) {
        return resolver.getModelClass(argument, umlModel) != null ? Fit.NO : Fit.UNKNOWN;
      }
      String unboxed = primitives.unboxed(argumentClass.qualifiedName());
      return unboxed != null && (unboxed.equals(parameterName) || primitives.widens(unboxed, parameterName)) ? Fit.YES : Fit.NO;
    }
    return fitReference(argument, parameter, umlModel);
  }

  private Fit fitReference(ReceiverType argument, ReceiverType parameter, UMLModel umlModel) {
    LibraryClass parameterClass = resolver.libraryClassOf(parameter);
    if (parameterClass != null && parameterClass.equals(ReceiverTypeResolver.rootClass(parameter.context()))) {
      return Fit.YES;
    }
    ClassRef parameterModelClass = resolver.getModelClass(parameter, umlModel);
    ClassRef argumentModelClass = resolver.getModelClass(argument, umlModel);
    if (parameterModelClass == null && parameterClass != null && parameterClass.isFinal()) {
      // a final class has no subtypes
      return argumentModelClass == null && parameterClass.equals(resolver.libraryClassOf(argument)) ? Fit.YES : Fit.NO;
    }
    if (argumentModelClass != null) {
      Hierarchy hierarchy = resolver.hierarchyOf(argumentModelClass, umlModel);
      if (parameterModelClass != null && hierarchy.classes().contains(parameterModelClass.umlClass())) {
        return Fit.YES;
      }
      if (parameterModelClass == null && parameterClass != null && hierarchy.libraryClasses().stream().anyMatch(libraryClass -> libraryClass.isSubtypeOf(parameterClass))) {
        return clashesTypeArguments(argument, parameterClass, parameter, umlModel) ? Fit.NO : Fit.YES;
      }
      return hierarchy.complete() ? Fit.NO : Fit.UNKNOWN;
    }
    LibraryClass argumentClass = resolver.libraryClassOf(argument);
    if (argumentClass == null) {
      // types outside the repository and the library are the same type when their names stand for the same imported type
      return parameterModelClass == null && parameterClass == null && sameImportedType(argument, parameter) ? Fit.YES : Fit.UNKNOWN;
    }
    // a class of the library has no supertype outside the library
    return parameterModelClass == null && parameterClass != null && argumentClass.isSubtypeOf(parameterClass)
            && !clashesTypeArguments(argument, parameterClass, parameter, umlModel) ? Fit.YES : Fit.NO;
  }

  // Whether the argument is no subtype of the parameterized library type of the parameter although its class is (JLS 4.10.2,
  // 4.5.1): the type the argument gives a type variable of that class is no subtype of the type argument, or of the upper
  // bound of the wildcard, the parameter gives it. AVLGroupTree, an AbstractCollection<Centroid>, is an Iterable<Centroid>,
  // no Iterable<? extends Releasable>, so Releasables.close(summary) binds to close(Releasable) and not, ambiguously, to
  // close(Iterable<? extends Releasable>) too (es_113613: the close of a digest releasing its tree). A type argument
  // the argument does not tell, a type variable, "?" or "? super" clashes with nothing
  private boolean clashesTypeArguments(ReceiverType argument, LibraryClass parameterClass, ReceiverType parameter, UMLModel umlModel) {
    List<UMLType> typeArguments = parameter.type().getTypeArguments();
    int variables = parameterClass.typeParameterCount();
    if (typeArguments == null || typeArguments.size() != variables) {
      return false;
    }
    for (int i = 0; i < variables; i++) {
      ReceiverType expected = ReceiverTypeResolver.typeArgument(parameter, typeArguments.get(i));
      ReceiverType given = expected == null ? null : libraryTypeArgumentOf(argument, parameterClass, i, umlModel);
      if (given != null && isKnownType(given, umlModel) && isKnownType(expected, umlModel)
              && fitType(given, expected, false, umlModel) == Fit.NO) {
        return true;
      }
    }
    return false;
  }

  // The type the type gives the type parameter at the index of the library class it is a subtype of, through its supertypes
  @Nullable
  private ReceiverType libraryTypeArgumentOf(ReceiverType type, LibraryClass libraryClass, int index, UMLModel umlModel) {
    ClassRef modelClass = resolver.getModelClass(type, umlModel);
    if (modelClass == null) {
      LibraryClass rawType = resolver.libraryClassOf(type);
      return rawType == null ? null : rawType.typeArgument(type, libraryClass, index);
    }
    Found<ReceiverType> found = resolver.findInHierarchy(modelClass, umlModel, umlClass -> {
      List<UMLType> supertypes = new ArrayList<>();
      if (umlClass.umlClass().getSuperclass() != null) {
        supertypes.add(umlClass.umlClass().getSuperclass());
      }
      supertypes.addAll(umlClass.umlClass().getImplementedInterfaces());
      for (UMLType supertype : supertypes) {
        ReceiverType supertypeType = ReceiverTypeResolver.supertypeOf(supertype, umlClass);
        LibraryClass rawType = resolver.getModelClass(supertypeType, umlModel) == null ? resolver.libraryClassOf(supertypeType) : null;
        if (rawType != null && rawType.isSubtypeOf(libraryClass)) {
          return rawType.typeArgument(supertypeType, libraryClass, index);
        }
      }
      return null;
    });
    return found == null ? null : found.value();
  }

  private boolean sameImportedType(ReceiverType type, ReceiverType other) {
    String name = ReceiverTypeResolver.mainTypeName(type.type());
    String otherName = ReceiverTypeResolver.mainTypeName(other.type());
    if (name == null || otherName == null) {
      return false;
    }
    List<String> qualified = qualifiedNames(name, type.context());
    return qualified.size() == 1 && qualified.equals(qualifiedNames(otherName, other.context()));
  }

  private List<String> qualifiedNames(String name, UMLAbstractClass context) {
    try {
      String first = ReceiverTypeResolver.firstSegment(name);
      String rest = name.substring(first.length());
      return resolver.filePathResolver(context).qualifiedNameCandidates(first, context).stream().map(candidate -> candidate + rest).toList();
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  // The type of the elements of the array type, after all its dimensions
  private ReceiverType component(ReceiverType arrayType) {
    UMLType component = arrayType.type();
    for (int dimension = component.getArrayDimension(); dimension > 0; dimension--) {
      component = ReceiverTypeResolver.arrayComponent(component, arrayType.context().getLANG());
    }
    return new ReceiverType(component, arrayType.context(), arrayType.files(), arrayType.bindings());
  }

  @Override
  public void walkHierarchy(ClassRef start, UMLModel umlModel, Predicate<ClassRef> visitor, Consumer<ReceiverType> externalVisitor) {
    Set<UMLAbstractClass> visited = new HashSet<>();
    Deque<PendingSupertype> interfaces = new ArrayDeque<>();
    for (ClassRef current = start; current != null && visited.add(current.umlClass()); ) {
      if (visitor.test(current)) {
        return;
      }
      for (UMLType implementedInterface : current.umlClass().getImplementedInterfaces()) {
        interfaces.add(new PendingSupertype(implementedInterface, current));
      }
      UMLType superclass = resolver.superclassOf(current.umlClass());
      ReceiverType superclassType = superclass == null ? null : ReceiverTypeResolver.supertypeOf(superclass, current);
      ClassRef next = superclassType == null ? null : resolver.getModelClass(superclassType, umlModel);
      if (superclassType != null && next == null) {
        externalVisitor.accept(superclassType);
      }
      current = next;
    }
    while (!interfaces.isEmpty()) {
      PendingSupertype pending = interfaces.poll();
      ReceiverType supertype = ReceiverTypeResolver.supertypeOf(pending.type(), pending.subtype());
      ClassRef current = resolver.getModelClass(supertype, umlModel);
      if (current == null) {
        externalVisitor.accept(supertype);
        continue;
      }
      if (!visited.add(current.umlClass())) {
        continue;
      }
      if (visitor.test(current)) {
        return;
      }
      if (current.umlClass().getSuperclass() != null) {
        interfaces.add(new PendingSupertype(current.umlClass().getSuperclass(), current));
      }
      for (UMLType implementedInterface : current.umlClass().getImplementedInterfaces()) {
        interfaces.add(new PendingSupertype(implementedInterface, current));
      }
    }
  }

  // TODO: a type variable is inferred from the arguments of the call alone, not from the target type of the invocation
  //  where they leave it open (JLS 18.5.2.1), so an implicitly typed lambda parameter of such a call has no type
  //  (es_106531)
  @Override
  @Nullable
  public ReceiverType inferTypeParameter(UMLOperation operation, @Nullable ClassRef declaring, String typeParameter, AbstractCall call,
                                          ReceiverScope scope) {
    if (operation.getTypeParameters().stream().noneMatch(parameter -> parameter.getName().equals(typeParameter))) {
      return null;
    }
    List<VariableDeclaration> parameters = operation.getParameterDeclarationList();
    List<LeafExpression> arguments = scope.nodes().argumentsOf(call);
    for (int i = 0; i < parameters.size() && i < call.arguments().size(); i++) {
      UMLType parameterType = parameters.get(i).getType();
      if (parameterType == null) {
        continue;
      }
      List<UMLType> parameterArguments = parameterType.getTypeArguments() == null ? List.of() : parameterType.getTypeArguments();
      int argumentIndex = -1;
      for (int j = 0; j < parameterArguments.size(); j++) {
        if (typeParameter.equals(ReceiverTypeResolver.typeVariableName(parameterArguments.get(j)))) {
          argumentIndex = j;
        }
      }
      if (!typeParameter.equals(ReceiverTypeResolver.typeVariableName(parameterType)) && argumentIndex < 0) {
        continue;
      }
      // A reference has no type of its own, but an exact one gives the type variable the function of its parameter
      // returns what its referent returns (JLS 18.2.1): TopValuesList::readFrom passed as the PlanReader<S> of
      // Entry.of(Class<T>, Class<C>, PlanWriter<S>, PlanReader<S>) makes S TopValuesList, so the writer lambda next to it
      // takes a TopValuesList, whose writeTo it calls
      if (arguments.get(i) instanceof MethodReference || arguments.get(i) instanceof CreationReference) {
        ReceiverType result = argumentIndex < 0 || declaring == null
                || functionResultParameter(ReceiverTypeResolver.declaredType(parameterType, operation, declaring), scope.umlModel()) != argumentIndex
                ? null : exactReferenceResult((AbstractCall) arguments.get(i), scope);
        if (result != null) {
          return result;
        }
        continue;
      }
      ReceiverType argumentType = arguments.get(i) != null ? resolver.getNodeType(arguments.get(i), scope)
              : resolver.getNameType(call.arguments().get(i), scope);
      if (argumentType == null) {
        continue;
      }
      if (argumentIndex < 0) {
        return argumentType;
      }
      List<UMLType> argumentArguments = argumentType.type().getTypeArguments();
      if (argumentArguments != null && argumentIndex < argumentArguments.size()) {
        ReceiverType inferred = ReceiverTypeResolver.typeArgument(argumentType, argumentArguments.get(argumentIndex));
        if (inferred != null) {
          return inferred;
        }
      }
    }
    return null;
  }

  @Override
  @Nullable
  public ReceiverType getLambdaParameterType(VariableDeclaration parameter, VariableDeclarationContainer container, ReceiverScope scope) {
    LambdaExpressionObject lambda = lambdaDeclaring(parameter, container);
    if (lambda == null || lambda.getOwner() == null) {
      return null;
    }
    int index = -1;
    for (int i = 0; i < lambda.getParameters().size(); i++) {
      if (lambda.getParameters().get(i) == parameter) {
        index = i;
      }
    }
    NodePool nodes = resolver.nodePool(lambda.getOwner());
    Map.Entry<AbstractCall, Integer> taking = nodes.callTaking(lambda);
    if (index < 0 || taking == null) {
      return null;
    }
    AbstractCall call = taking.getKey();
    ReceiverScope callScope = new ReceiverScope(nodes, lambda.getOwner(), call.getLocationInfo(), scope.context(), scope.umlModel(), scope.visiting());
    Candidate candidate = selectCandidate(call, resolver.invocationCandidates(call, callScope), callScope);
    if (candidate == null) {
      return null;
    }
    if (candidate.libraryMethod() != null) {
      return candidate.libraryMethod().argumentFunctionParameterType(taking.getValue(), index);
    }
    ReceiverType functionalType = calledParameterType(candidate, taking.getValue());
    if (functionalType == null) {
      return null;
    }
    // the type parameters of the called method stand for what the other arguments give them, as a Class<E> argument
    // Foo.class gives E the type Foo in the Consumer<? super E> the lambda is
    Map<String, ReceiverType> bindings = new HashMap<>(functionalType.bindings());
    for (UMLTypeParameter typeParameter : candidate.operation().getTypeParameters()) {
      ReceiverType inferred = bindings.containsKey(typeParameter.getName()) ? null
              : inferTypeParameter(candidate.operation(), candidate.declaring(), typeParameter.getName(), call, callScope);
      if (inferred != null) {
        bindings.put(typeParameter.getName(), inferred);
      }
    }
    functionalType = new ReceiverType(functionalType.type(), functionalType.context(), functionalType.files(), bindings);
    return getFunctionalParameterType(functionalType, index, scope.umlModel());
  }

  @Nullable
  private LambdaExpressionObject lambdaDeclaring(VariableDeclaration parameter, VariableDeclarationContainer container) {
    VariableDeclarationContainer outermost = container;
    while (outermost instanceof LambdaExpressionObject lambda && lambda.getOwner() != null) {
      outermost = lambda.getOwner();
    }
    for (VariableDeclarationContainer candidate : ReceiverTypeResolver.containerAndLambdas(outermost)) {
      if (candidate instanceof LambdaExpressionObject lambda && lambda.getParameters().stream().anyMatch(declared -> declared == parameter)) {
        return lambda;
      }
    }
    return null;
  }

  @Nullable
  private ReceiverType calledParameterType(Candidate candidate, int argument) {
    int parameters = candidate.parameters().size();
    if (candidate.varargs() && argument >= parameters - 1) {
      return variableArityParameter(candidate, argument);
    }
    return argument < parameters ? candidate.parameters().get(argument) : null;
  }

  @Nullable
  private ReceiverType getFunctionalParameterType(ReceiverType functionalType, int index, UMLModel umlModel) {
    ClassRef modelInterface = resolver.getModelClass(functionalType, umlModel);
    if (modelInterface != null) {
      if (!(modelInterface.umlClass() instanceof UMLClass umlClass) || !umlClass.isInterface()) {
        return null;
      }
      // the type arguments of a lambda's target bind the interface's type parameters, also through wildcards
      Map<String, ReceiverType> bindings = new HashMap<>();
      List<UMLType> arguments = functionalType.type().getTypeArguments();
      if (arguments != null && arguments.size() == umlClass.getTypeParameters().size()) {
        for (int i = 0; i < arguments.size(); i++) {
          ReceiverType bound = ReceiverTypeResolver.lambdaTypeArgument(functionalType, arguments.get(i));
          if (bound != null) {
            bindings.put(umlClass.getTypeParameters().get(i).getName(), bound);
          }
        }
      }
      Map.Entry<UMLOperation, ClassRef> function = functionalMethod(new ClassRef(umlClass, modelInterface.files(), bindings), umlModel);
      if (function == null) {
        return null;
      }
      UMLOperation method = function.getKey();
      List<UMLParameter> parameters = method.getParametersWithoutReturnType();
      if (index >= parameters.size() || parameters.get(index).getType() == null
              || ReceiverTypeResolver.isUnboundTypeVariable(parameters.get(index).getType(), method, function.getValue())) {
        return null;
      }
      return ReceiverTypeResolver.declaredType(parameters.get(index).getType(), method, function.getValue());
    }
    LibraryClass libraryInterface = resolver.libraryClassOf(functionalType);
    return libraryInterface == null ? null : libraryInterface.functionParameterType(functionalType, index);
  }

  // The one abstract method of a functional interface of the model, declared by it or inherited, with the type declaring
  // it as the interface binds it; null when the interface has none or several
  @Override
  @Nullable
  public Map.Entry<UMLOperation, ClassRef> functionalMethod(ClassRef functionalInterface, UMLModel umlModel) {
    List<Map.Entry<UMLOperation, ClassRef>> abstractMethods = new ArrayList<>();
    Set<List<String>> signatures = new HashSet<>();
    walkHierarchy(functionalInterface, umlModel, current -> {
      for (UMLOperation operation : current.umlClass().getOperations()) {
        if (operation.isStatic() || operation.isConstructor() || !signatures.add(ReceiverTypeResolver.candidate(operation, current).signature())) {
          continue;
        }
        if (operation.getBody() == null && !operation.isDefault() && !isRootMethod(operation, current.umlClass())) {
          abstractMethods.add(Map.entry(operation, current));
        }
      }
      return false;
    }, external -> {});
    return abstractMethods.size() == 1 ? abstractMethods.get(0) : null;
  }

  // The index of the type parameter of the functional interface its function returns, as the V of a PlanReader<V> whose
  // read returns V or the R of a Function<T, R>; -1 when the function returns no type parameter of the interface
  private int functionResultParameter(ReceiverType functionalType, UMLModel umlModel) {
    ClassRef modelInterface = resolver.getModelClass(functionalType, umlModel);
    if (modelInterface != null) {
      if (!(modelInterface.umlClass() instanceof UMLClass umlClass) || !umlClass.isInterface()) {
        return -1;
      }
      // each type parameter bound to itself, so that what an inherited function returns reads as the parameter of the
      // interface it stands for
      Map<String, ReceiverType> bindings = new HashMap<>();
      for (UMLTypeParameter typeParameter : umlClass.getTypeParameters()) {
        bindings.put(typeParameter.getName(), new ReceiverType(UMLType.extractTypeObject(typeParameter.getName(), umlClass.getLANG()),
                umlClass, modelInterface.files()));
      }
      Map.Entry<UMLOperation, ClassRef> function = functionalMethod(new ClassRef(umlClass, modelInterface.files(), bindings), umlModel);
      UMLParameter returned = function == null ? null : function.getKey().getReturnParameter();
      String returnedVariable = returned == null || returned.getType() == null ? null : ReceiverTypeResolver.typeVariableName(returned.getType());
      if (returnedVariable == null || function.getKey().getTypeParameters().stream().anyMatch(parameter -> parameter.getName().equals(returnedVariable))) {
        return -1;
      }
      ReceiverType bound = function.getValue().bindings().get(returnedVariable);
      String boundVariable = bound == null || bound.context() != umlClass ? null : ReceiverTypeResolver.typeVariableName(bound.type());
      for (int i = 0; boundVariable != null && i < umlClass.getTypeParameters().size(); i++) {
        if (umlClass.getTypeParameters().get(i).getName().equals(boundVariable)) {
          return i;
        }
      }
      return -1;
    }
    LibraryClass libraryInterface = resolver.libraryClassOf(functionalType);
    return libraryInterface == null ? -1 : libraryInterface.functionResultParameter();
  }

  // What the function an exact reference stands for returns (JLS 18.2.1): the class an exact constructor reference
  // creates, or the return type of the one method an exact method reference refers to; null for a reference that is not
  // exact, whose referent the target type decides, or a referent returning a type variable of its own
  @Nullable
  private ReceiverType exactReferenceResult(AbstractCall reference, ReceiverScope scope) {
    Referents referents = referentsOf(reference, scope);
    Candidate exact = referents == null ? null : referents.exact();
    if (exact == null) {
      return null;
    }
    if (exact.libraryMethod() != null) {
      return exact.libraryMethod().returnType();
    }
    UMLOperation operation = exact.operation();
    if (operation.isConstructor()) {
      UMLType created = reference instanceof CreationReference creation ? creation.getType() : null;
      return created == null ? null : new ReceiverType(created, scope.context(), exact.declaring().files());
    }
    UMLParameter returned = operation.getReturnParameter();
    if (returned == null || !ReceiverTypeResolver.isWrittenType(returned.getType(), exact.declaring().umlClass().getLANG())
            || returned.getType().getClassType().equals(LanguageKnowledge.of(exact.declaring().umlClass().getLANG()).voidType())
            || ReceiverTypeResolver.isUnboundTypeVariable(returned.getType(), operation, exact.declaring())) {
      return null;
    }
    return ReceiverTypeResolver.declaredType(returned.getType(), operation, exact.declaring());
  }

  // Whether the operation of the interface is a public method of the root class, which counts as no abstract method of
  // a functional interface
  private boolean isRootMethod(UMLOperation operation, UMLAbstractClass declaring) {
    LibraryClass root = ReceiverTypeResolver.rootClass(declaring);
    return root != null && root.hasMethod(operation.getName(), operation.getParametersWithoutReturnType().size());
  }

  // TODO: only the supertypes the model holds are walked, so a method overriding a library method (Object#equals and
  //  #hashCode) overrides nothing and the calls bound to the library method do not reach it (netty_13903)
  /**
   * The methods of the supertypes of its class that the operation overrides or implements, those of its name and
   * parameter types (a type variable of the supertype method standing for any type) that are not private nor static
   * (JLS 8.4.8).
   */
  @Override
  public List<UMLOperation> findOverridden(UMLOperation operation, UMLAbstractClass declaring, UMLModel umlModel) {
    if (operation.isConstructor() || operation.isStatic()
            || operation.getVisibility() == Visibility.PRIVATE) {
      return List.of();
    }

    ClassRef declaringRef = new ClassRef(declaring, Set.of());
    List<String> signature = ReceiverTypeResolver.candidate(operation, declaringRef).signature();
    List<UMLOperation> overridden = new ArrayList<>();
    resolver.walkHierarchy(declaringRef, umlModel, current -> {
      if (current.umlClass() == declaring) {
        return false;
      }
      for (UMLOperation superOperation : current.umlClass().getOperations()) {
        if (!superOperation.getName().equals(operation.getName()) || superOperation.isConstructor() || superOperation.isStatic()
                || superOperation.getVisibility() == Visibility.PRIVATE) {
          continue;
        }
        Candidate superCandidate = ReceiverTypeResolver.candidate(superOperation, current);
        if (superCandidate.signature().size() != signature.size()) {
          continue;
        }
        // The parameter types of the supertype method as the hierarchy binds its type variables (JLS 8.4.2: a method
        // overrides one whose signature, after the type arguments of the supertype are substituted, has the same
        // erasure), as recycle(AdaptiveByteBuf) of an anonymous Handle<AdaptiveByteBuf> overrides recycle(T)
        boolean overrides = true;
        for (int i = 0; i < signature.size() && overrides; i++) {
          ReceiverType parameter = superCandidate.parameters().get(i);
          overrides = parameter == null || superCandidate.signature().get(i).equals(signature.get(i))
                  || ReceiverTypeResolver.erasure(parameter.type()).equals(signature.get(i));
        }
        if (overrides) {
          overridden.add(superOperation);
        }
      }
      return false;
    }, external -> {});
    return overridden;
  }

  @Override
  @Nullable
  public UMLOperation dispatchTarget(String name, int arity, UMLAbstractClass runtime, UMLModel umlModel) {
    UMLOperation[] found = {null};
    Set<List<String>> signatures = new HashSet<>();
    resolver.walkHierarchy(new ClassRef(runtime, Set.of()), umlModel, current -> {
      for (UMLOperation operation : current.umlClass().getOperations()) {
        if (operation.getName().equals(name) && !operation.isStatic() && operation.getParametersWithoutReturnType().size() == arity) {
          signatures.add(ReceiverTypeResolver.candidate(operation, current).signature());
          if (found[0] == null && operation.getBody() != null) {
            found[0] = operation;
          }
        }
      }
      return false;
    }, external -> {});
    return signatures.size() == 1 ? found[0] : null;
  }

  @Override
  @Nullable
  public UMLOperation dispatchTarget(UMLOperation called, UMLAbstractClass runtime, UMLModel umlModel) {
    if (called.isStatic() || called.isConstructor()) {
      return null;
    }
    LocationInfo calledLocation = called.getLocationInfo();
    UMLOperation[] found = {null};
    resolver.walkHierarchy(new ClassRef(runtime, Set.of()), umlModel, current -> {
      for (UMLOperation operation : current.umlClass().getOperations()) {
        if (!operation.getName().equals(called.getName()) || operation.getBody() == null) {
          continue;
        }
        LocationInfo location = operation.getLocationInfo();
        boolean same = location.getFilePath().equals(calledLocation.getFilePath()) && location.getStartOffset() == calledLocation.getStartOffset();
        if (same || findOverridden(operation, current.umlClass(), umlModel).stream().anyMatch(overridden ->
                overridden.getLocationInfo().getFilePath().equals(calledLocation.getFilePath())
                        && overridden.getLocationInfo().getStartOffset() == calledLocation.getStartOffset())) {
          found[0] = operation;
          return true;
        }
      }
      return false;
    }, external -> {});
    return found[0];
  }

  // A simple type name names first a member type, declared or inherited, of the class using it or of a class enclosing
  // that class, which shadows the imports (JLS 6.4.1, 8.5); an inherited one is bound by no import nor by the package of
  // A name written alone in a case label of a switch on an enum names a constant of the enum (JLS 14.11.1), not what the
  // name names in its scope; one of an enum of the platform library is outside the model
  @Override
  @Nullable
  public SelectorConstant selectorConstant(LeafExpression label, ReceiverType selectorType, UMLModel umlModel) {
    ClassRef selectorClass = resolver.getModelClass(selectorType, umlModel);
    if (selectorClass != null && selectorClass.umlClass() instanceof UMLClass umlClass && umlClass.isEnum()) {
      ReceiverTypeResolver.DeclaredField constant = ReceiverTypeResolver.findOwnField(selectorClass, label.getString());
      return new SelectorConstant(constant == null ? null : constant.member());
    }
    LibraryClass selectorLibraryClass = selectorClass != null ? null : resolver.libraryClassOf(selectorType);
    return selectorLibraryClass != null && selectorLibraryClass.isEnum() ? new SelectorConstant(null) : null;
  }

  // the file, but by the supertypes of the class. A class whose supertypes are being looked up is skipped, as its own
  // members are not in the scope of its supertype names.
  @Override
  @Nullable
  public ClassRef memberType(ReceiverType receiverType, UMLModel umlModel) {
    String name = receiverType.type().getClassType();
    UMLAbstractClass context = receiverType.context();
    if (name.contains(".")) {
      return null;
    }

    // A name found is looked up again, as the class it names may be attached to the model since
    Set<String> contextNonMemberTypes = nonMemberTypes.computeIfAbsent(context, key -> new HashSet<>());
    if (contextNonMemberTypes.contains(name)) {
      return null;
    }

    for (ClassRef scopeClass : resolver.classAndEnclosingClasses(context, umlModel)) {
      if (!memberTypeLookups.add(scopeClass.umlClass())) {
        continue;
      }
      try {
        Found<ClassRef> found = resolver.findInHierarchy(scopeClass, umlModel, current -> nestedClass(current, name, umlModel));
        if (found != null) {
          return new ClassRef(found.value().umlClass(), ReceiverTypeResolver.union(receiverType.files(), found.value().files()));
        }
      } finally {
        memberTypeLookups.remove(scopeClass.umlClass());
      }
    }
    if (memberTypeLookups.isEmpty()) {
      contextNonMemberTypes.add(name);
    }
    return null;
  }

  @Nullable
  private ClassRef nestedClass(ClassRef owner, String name, UMLModel umlModel) {
    String path = owner.umlClass().getSourceFile();
    return resolver.classesOfFile(path, umlModel).stream().filter(umlClass -> owner.umlClass().isInnerClass(umlClass) && umlClass.getNonQualifiedName().equals(name))
            .findFirst().map(umlClass -> new ClassRef(umlClass, ReceiverTypeResolver.union(owner.files(), Set.of(path)))).orElse(null);
  }

  // A method or creation reference has no type of its own: it is a value of the functional interface it is passed as,
  // which the methods it may refer to decide on (see Referents)
  private record Argument(@Nullable ReceiverType type, boolean nullLiteral, boolean reference, @Nullable Referents referents) {
  }

  /**
   * The methods or constructors a reference may refer to, those accessible where it is written (JLS 15.13.1), and
   * whether it names them through a type (Type::method, which may refer to an instance method taking the receiver as
   * the first parameter of the function); exact is the one referent of an exact reference.
   */
  private record Referents(List<Candidate> accessible, boolean throughType, @Nullable Candidate exact) {
  }

  private enum Fit { YES, NO, UNKNOWN }

  // the phases of overload resolution (JLS 15.12.2): subtyping, then boxing (of the primitives the language has), then
  // variable arity
  private enum Phase { STRICT, LOOSE, VARIABLE_ARITY }
}
