package org.refactoringminer.astDiff.graph;

import java.util.List;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.ReceiverType;

/**
 * The platform library of a language (LanguageKnowledge.Language#library): the classes code uses that no file of the
 * repository declares, as the JDK of Java, which {@link ReceiverTypeResolver} types calls and names on as it does the
 * classes of the model. The types it gives are written as the language writes them, and the type variables in them
 * stand for what the type of the receiver gives them.
 */
interface PlatformLibrary {

  /** The class of the qualified name, a nested class named through its enclosing classes; null when none. */
  @Nullable
  LibraryClass classNamed(String qualifiedName);

  /** A class or interface of the library; equal to another for the same class. */
  interface LibraryClass {

    /** The qualified name, as the language writes it. */
    String qualifiedName();

    boolean isInterface();

    boolean isEnum();

    /** Whether the class can have no subclass. */
    boolean isFinal();

    /** Whether the class is the other class or a subtype of it. */
    boolean isSubtypeOf(LibraryClass other);

    int typeParameterCount();

    /** Whether the class has a public method of the name taking as many parameters. */
    boolean hasMethod(String name, int parameterCount);

    /**
     * The public methods of the name, declared or inherited, as members of the owner, a type whose class is this one: their
     * parameters and results have the types the owner gives the type variables in them.
     */
    List<LibraryMethod> methods(String name, ReceiverType owner);

    /** The type of the public field of the name, as a member of the owner; null when none. */
    @Nullable
    ReceiverType fieldType(String name, ReceiverType owner);

    /**
     * The type the type, whose class is this one, gives the type parameter at the index of the other class, a supertype
     * of this one; null when it gives none or the other class is no supertype.
     */
    @Nullable
    ReceiverType typeArgument(ReceiverType type, LibraryClass supertype, int index);

    /**
     * The number of parameters of the one abstract method of the class, a functional interface; -1 when the class is no
     * functional interface.
     */
    int functionArity();

    /**
     * The type of the parameter at the index of the function of the functional type, whose class is this functional
     * interface; null when it is not known or the function has no such parameter.
     */
    @Nullable
    ReceiverType functionParameterType(ReceiverType functionalType, int index);

    /**
     * The index of the type parameter of the class, a functional interface, its function returns (the R of a Function<T,
     * R>); -1 when the function returns none.
     */
    int functionResultParameter();
  }

  /** A public method of the library, as a member of a type: the type variables in it stand for what that type gives them. */
  interface LibraryMethod {

    /** The type the method is a member of, whose class is the declaring class or a subtype of it. */
    ReceiverType owner();

    LibraryClass declaringClass();

    boolean isStatic();

    /** Whether the method declares type parameters of its own. */
    boolean isGeneric();

    boolean isVarargs();

    /** The simple names of the erasures of the parameter types, which tell overloads apart. */
    List<String> signature();

    /** The types of the parameters, null where not known (a type variable the member's type gives no type). */
    List<ReceiverType> parameters();

    /** The type of what the method returns; null when it returns nothing or the type is not known. */
    @Nullable
    ReceiverType returnType();

    /**
     * The class of the parameter taking the argument at the index, the component class of a variable arity one; null
     * when the parameter is typed by no class (a type variable).
     */
    @Nullable
    LibraryClass argumentClass(int argument);

    /** The type of the parameter taking the argument at the index, the component type of a variable arity one. */
    @Nullable
    ReceiverType argumentType(int argument);

    /**
     * The type of the parameter at the index of the function the argument at the index is passed as, the parameter
     * taking it being of a functional interface: the type a lambda passed there gives that parameter of its own.
     */
    @Nullable
    ReceiverType argumentFunctionParameterType(int argument, int index);
  }
}
