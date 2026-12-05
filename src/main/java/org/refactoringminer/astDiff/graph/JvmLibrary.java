package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLType;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.util.*;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.ReceiverType;

/**
 * The platform library of a JVM language, read by reflection from the classes a class loader loads (for Java, the JDK
 * of the platform class loader). The rules of the JVM's reflection hold here: an unbounded wildcard has the upper bound
 * Object, a method returning nothing returns void, and the public methods of Object are no abstract methods of an
 * interface (JLS 9.8).
 */
final class JvmLibrary implements PlatformLibrary {
  private final ClassLoader loader;

  JvmLibrary(ClassLoader loader) {
    this.loader = loader;
  }

  @Override
  @Nullable
  public LibraryClass classNamed(String qualifiedName) {
    // nested classes are named with $ in their binary names
    for (String binaryName = qualifiedName; ; ) {
      try {
        return new JvmClass(Class.forName(binaryName, false, loader));
      } catch (ClassNotFoundException | LinkageError e) {
        // no class of the library
      }
      int dot = binaryName.lastIndexOf('.');
      if (dot < 0) {
        return null;
      }
      binaryName = binaryName.substring(0, dot) + "$" + binaryName.substring(dot + 1);
    }
  }

  private record JvmClass(Class<?> type) implements LibraryClass {

    @Override
    public String qualifiedName() {
      return typeName(type);
    }

    @Override
    public boolean isInterface() {
      return type.isInterface();
    }

    @Override
    public boolean isEnum() {
      return type.isEnum();
    }

    @Override
    public boolean isFinal() {
      return Modifier.isFinal(type.getModifiers());
    }

    @Override
    public boolean isSubtypeOf(LibraryClass other) {
      return other instanceof JvmClass supertype && supertype.type.isAssignableFrom(type);
    }

    @Override
    public int typeParameterCount() {
      return type.getTypeParameters().length;
    }

    @Override
    public boolean hasMethod(String name, int parameterCount) {
      return Arrays.stream(type.getMethods()).anyMatch(method -> method.getName().equals(name) && method.getParameterCount() == parameterCount);
    }

    @Override
    public List<LibraryMethod> methods(String name, ReceiverType owner) {
      Map<TypeVariable<?>, ReceiverType> bindings = typeBindings(type, owner);
      List<LibraryMethod> methods = new ArrayList<>();
      for (Method method : type.getMethods()) {
        if (!method.getName().equals(name) || method.isBridge()) {
          continue;
        }
        List<ReceiverType> parameters = new ArrayList<>();
        for (Type parameterType : method.getGenericParameterTypes()) {
          parameters.add(fromType(parameterType, bindings, owner.context(), owner.files()));
        }
        methods.add(new JvmMethod(method, owner, bindings, parameters));
      }
      return methods;
    }

    @Override
    @Nullable
    public ReceiverType fieldType(String name, ReceiverType owner) {
      try {
        return fromType(type.getField(name).getGenericType(), typeBindings(type, owner), owner.context(), owner.files());
      } catch (NoSuchFieldException e) {
        return null;
      }
    }

    @Override
    @Nullable
    public ReceiverType typeArgument(ReceiverType typed, LibraryClass supertype, int index) {
      if (!(supertype instanceof JvmClass superclass) || !superclass.type.isAssignableFrom(type)) {
        return null;
      }
      return typeBindings(type, typed).get(superclass.type.getTypeParameters()[index]);
    }

    @Override
    public int functionArity() {
      Method method = singleAbstractMethod(type);
      return method == null ? -1 : method.getParameterCount();
    }

    @Override
    @Nullable
    public ReceiverType functionParameterType(ReceiverType functionalType, int index) {
      Method method = singleAbstractMethod(type);
      if (method == null || index >= method.getParameterCount()) {
        return null;
      }
      return fromType(method.getGenericParameterTypes()[index], typeBindings(type, functionalType), functionalType.context(),
              functionalType.files());
    }

    @Override
    public int functionResultParameter() {
      Method method = singleAbstractMethod(type);
      if (method == null || !(method.getGenericReturnType() instanceof TypeVariable<?> returned) || returned.getGenericDeclaration() != type) {
        return -1;
      }
      return Arrays.asList(type.getTypeParameters()).indexOf(returned);
    }
  }

  private record JvmMethod(Method method, ReceiverType owner, Map<TypeVariable<?>, ReceiverType> bindings,
                           List<ReceiverType> parameters) implements LibraryMethod {

    @Override
    public LibraryClass declaringClass() {
      return new JvmClass(method.getDeclaringClass());
    }

    @Override
    public boolean isStatic() {
      return Modifier.isStatic(method.getModifiers());
    }

    @Override
    public boolean isGeneric() {
      return method.getTypeParameters().length > 0;
    }

    @Override
    public boolean isVarargs() {
      return method.isVarArgs();
    }

    @Override
    public List<String> signature() {
      return Arrays.stream(method.getParameterTypes()).map(Class::getSimpleName).toList();
    }

    @Override
    @Nullable
    public ReceiverType returnType() {
      return fromType(method.getGenericReturnType(), bindings, owner.context(), owner.files());
    }

    @Override
    @Nullable
    public LibraryClass argumentClass(int argument) {
      Type parameterType = parameterTaking(argument);
      Class<?> raw = parameterType instanceof Class<?> typeClass ? typeClass
              : parameterType instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> rawType ? rawType
              : null;
      return raw == null ? null : new JvmClass(raw);
    }

    @Override
    @Nullable
    public ReceiverType argumentType(int argument) {
      return fromType(parameterTaking(argument), bindings, owner.context(), owner.files());
    }

    @Override
    @Nullable
    public ReceiverType argumentFunctionParameterType(int argument, int index) {
      // the parameter stays a reflected type, with what the type variables in it stand for
      Type functionalType = parameterTaking(argument);
      Class<?> functionalInterface = functionalType instanceof Class<?> typeClass ? typeClass
              : functionalType instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> raw ? raw
              : null;
      Method function = singleAbstractMethod(functionalInterface);
      if (function == null || index >= function.getParameterCount()) {
        return null;
      }
      Map<TypeVariable<?>, ReceiverType> interfaceBindings = new HashMap<>();
      if (functionalType instanceof ParameterizedType parameterized) {
        TypeVariable<?>[] variables = functionalInterface.getTypeParameters();
        Type[] arguments = parameterized.getActualTypeArguments();
        for (int i = 0; i < variables.length && i < arguments.length; i++) {
          // "? super T" and "? extends T" give the lambda parameter the type T
          ReceiverType bound = fromType(arguments[i], bindings, owner.context(), owner.files());
          if (bound != null) {
            interfaceBindings.put(variables[i], bound);
          }
        }
      }
      bindSupertypes(functionalInterface, interfaceBindings, owner, new HashSet<>());
      return fromType(function.getGenericParameterTypes()[index], interfaceBindings, owner.context(), owner.files());
    }

    // The type of the parameter taking the argument at the index: the component of a variable arity parameter
    private Type parameterTaking(int argument) {
      Type[] parameterTypes = method.getGenericParameterTypes();
      int last = parameterTypes.length - 1;
      return !method.isVarArgs() || argument < last ? parameterTypes[argument]
              : parameterTypes[last] instanceof GenericArrayType array ? array.getGenericComponentType()
              : ((Class<?>) parameterTypes[last]).getComponentType();
    }
  }

  @Nullable
  private static Method singleAbstractMethod(@Nullable Class<?> type) {
    if (type == null || !type.isInterface()) {
      return null;
    }
    List<Method> abstractMethods = new ArrayList<>();
    for (Method method : type.getMethods()) {
      if (!Modifier.isAbstract(method.getModifiers())) {
        continue;
      }
      try {
        Object.class.getMethod(method.getName(), method.getParameterTypes());
        continue;
      } catch (NoSuchMethodException e) {
        // not a method of Object
      }
      if (abstractMethods.stream().noneMatch(other -> other.getName().equals(method.getName())
              && Arrays.equals(other.getParameterTypes(), method.getParameterTypes()))) {
        abstractMethods.add(method);
      }
    }
    return abstractMethods.size() == 1 ? abstractMethods.get(0) : null;
  }

  // What the type, whose class is the raw type, gives the type variables of the raw type and of its supertypes
  private static Map<TypeVariable<?>, ReceiverType> typeBindings(Class<?> rawType, ReceiverType type) {
    Map<TypeVariable<?>, ReceiverType> bindings = new HashMap<>();
    TypeVariable<?>[] variables = rawType.getTypeParameters();
    List<UMLType> arguments = type.type().getTypeArguments();
    if (arguments != null && arguments.size() == variables.length) {
      for (int i = 0; i < variables.length; i++) {
        ReceiverType bound = ReceiverTypeResolver.lambdaTypeArgument(type, arguments.get(i));
        if (bound != null) {
          bindings.put(variables[i], bound);
        }
      }
    }
    bindSupertypes(rawType, bindings, type, new HashSet<>());
    return bindings;
  }

  private static void bindSupertypes(Class<?> rawType, Map<TypeVariable<?>, ReceiverType> bindings, ReceiverType type, Set<Class<?>> visited) {
    if (!visited.add(rawType)) {
      return;
    }
    List<Type> supertypes = new ArrayList<>(Arrays.asList(rawType.getGenericInterfaces()));
    if (rawType.getGenericSuperclass() != null) {
      supertypes.add(rawType.getGenericSuperclass());
    }
    for (Type supertype : supertypes) {
      if (supertype instanceof ParameterizedType parameterized && parameterized.getRawType() instanceof Class<?> superclass) {
        TypeVariable<?>[] variables = superclass.getTypeParameters();
        Type[] arguments = parameterized.getActualTypeArguments();
        for (int i = 0; i < variables.length && i < arguments.length; i++) {
          ReceiverType bound = fromType(arguments[i], bindings, type.context(), type.files());
          if (bound != null) {
            bindings.put(variables[i], bound);
          }
        }
        bindSupertypes(superclass, bindings, type, visited);
      } else if (supertype instanceof Class<?> superclass) {
        bindSupertypes(superclass, bindings, type, visited);
      }
    }
  }

  @Nullable
  private static ReceiverType fromType(Type type, Map<TypeVariable<?>, ReceiverType> bindings, UMLAbstractClass context, Set<String> files) {
    if (type instanceof TypeVariable<?> variable) {
      return bindings.get(variable);
    }
    if (type instanceof WildcardType wildcard) {
      // the type a lambda parameter gets from "? super T" or "? extends T" is T
      if (wildcard.getLowerBounds().length > 0) {
        return fromType(wildcard.getLowerBounds()[0], bindings, context, files);
      }
      return wildcard.getUpperBounds().length > 0 && wildcard.getUpperBounds()[0] != Object.class
              ? fromType(wildcard.getUpperBounds()[0], bindings, context, files) : null;
    }
    if (type instanceof GenericArrayType array) {
      ReceiverType component = fromType(array.getGenericComponentType(), bindings, context, files);
      return component == null ? null : new ReceiverType(UMLType.extractTypeObject(component.type().toQualifiedString() + "[]",
              component.context().getLANG()), component.context(), component.files(), component.bindings());
    }
    String name = typeName(type);
    if (name.equals("void")) {
      return null;
    }
    Map<String, ReceiverType> typeBindings = new HashMap<>();
    for (TypeVariable<?> variable : typeVariablesOf(type, new LinkedHashSet<>())) {
      ReceiverType bound = bindings.get(variable);
      if (bound != null) {
        typeBindings.put(variable.getName(), bound);
      }
    }
    return new ReceiverType(UMLType.extractTypeObject(name, context.getLANG()), context, files, typeBindings);
  }

  private static Set<TypeVariable<?>> typeVariablesOf(Type type, Set<TypeVariable<?>> variables) {
    if (type instanceof TypeVariable<?> variable) {
      variables.add(variable);
    } else if (type instanceof ParameterizedType parameterized) {
      for (Type argument : parameterized.getActualTypeArguments()) {
        typeVariablesOf(argument, variables);
      }
    } else if (type instanceof WildcardType wildcard) {
      Arrays.stream(wildcard.getLowerBounds()).forEach(bound -> typeVariablesOf(bound, variables));
      Arrays.stream(wildcard.getUpperBounds()).forEach(bound -> typeVariablesOf(bound, variables));
    } else if (type instanceof GenericArrayType array) {
      typeVariablesOf(array.getGenericComponentType(), variables);
    }
    return variables;
  }

  private static String typeName(Type type) {
    if (type instanceof Class<?> typeClass) {
      return typeClass.isArray() ? typeName(typeClass.getComponentType()) + "[]"
              : typeClass.getCanonicalName() != null ? typeClass.getCanonicalName() : typeClass.getName();
    }
    if (type instanceof ParameterizedType parameterized) {
      StringBuilder name = new StringBuilder(typeName(parameterized.getRawType())).append('<');
      Type[] arguments = parameterized.getActualTypeArguments();
      for (int i = 0; i < arguments.length; i++) {
        name.append(i > 0 ? "," : "").append(typeName(arguments[i]));
      }
      return name.append('>').toString();
    }
    if (type instanceof GenericArrayType array) {
      return typeName(array.getGenericComponentType()) + "[]";
    }
    if (type instanceof WildcardType wildcard) {
      if (wildcard.getLowerBounds().length > 0) {
        return "? super " + typeName(wildcard.getLowerBounds()[0]);
      }
      return wildcard.getUpperBounds().length > 0 && wildcard.getUpperBounds()[0] != Object.class
              ? "? extends " + typeName(wildcard.getUpperBounds()[0]) : "?";
    }
    return type.getTypeName();
  }
}
