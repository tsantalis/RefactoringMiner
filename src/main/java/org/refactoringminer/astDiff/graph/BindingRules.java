package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.VariableDeclarationContainer;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;
import gr.uom.java.xmi.UMLAbstractClass;
import javax.annotation.Nullable;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.Candidate;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.ClassRef;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.ReceiverScope;
import org.refactoringminer.astDiff.graph.ReceiverTypeResolver.ReceiverType;

/**
 * The rules by which a language binds calls and names among what RM's model gives (LanguageKnowledge.Language#bindingRules):
 * which method a call binds to among those of its name, which a call written without a receiver looks among, which
 * members a class inherits and in which order its supertypes are looked into, which methods a method overrides and which
 * one a call runs on an instance, which class a simple type name names among the member types in scope, which constant
 * a case label names by the type of the switch selector, and the types the language infers for lambda parameters and
 * type parameters. {@link ReceiverTypeResolver} finds the candidates and types the expressions
 * from RM's model, the same for every language, and asks the rules of the language of the code for the rest; a language
 * without rules leaves those bindings undecided. Java's are {@link JavaBindingRules}.
 */
interface BindingRules {

  /** The candidate the call binds to among the candidates of its name; null when not decided. */
  @Nullable
  Candidate selectCandidate(AbstractCall call, List<Candidate> candidates, ReceiverScope scope);

  /** The methods a call written without a receiver may bind to, among the classes enclosing it and its imports. */
  List<Candidate> unqualifiedCandidates(String name, ReceiverScope scope);

  /** Whether a field declared in a supertype is a member of its subtypes. */
  boolean inherits(UMLAttribute field);

  /**
   * Walks the class and its supertypes the model holds, in the order the language looks members up in, until the visitor
   * returns true; a supertype outside the model is given to the external visitor.
   */
  void walkHierarchy(ClassRef start, UMLModel umlModel, Predicate<ClassRef> visitor, Consumer<ReceiverType> externalVisitor);

  /** The type a lambda parameter written without a type has, by the function the lambda is passed as; null when not known. */
  @Nullable
  ReceiverType getLambdaParameterType(VariableDeclaration parameter, VariableDeclarationContainer container, ReceiverScope scope);

  /** The type the call gives the type parameter of the method it binds to; null when not known. */
  @Nullable
  ReceiverType inferTypeParameter(UMLOperation operation, @Nullable ClassRef declaring, String typeParameter, AbstractCall call,
                                  ReceiverScope scope);

  /** The methods of the supertypes of its class that the operation overrides or implements. */
  List<UMLOperation> findOverridden(UMLOperation operation, UMLAbstractClass declaring, UMLModel umlModel);

  /** The method a call of the operation runs on an instance of the runtime class; null when not found. */
  @Nullable
  UMLOperation dispatchTarget(UMLOperation called, UMLAbstractClass runtime, UMLModel umlModel);

  /**
   * The method a call of a method declared outside the repository, of the name and arity, runs on an instance of the
   * runtime class; null when not found or not told by the name and arity.
   */
  @Nullable
  UMLOperation dispatchTarget(String name, int arity, UMLAbstractClass runtime, UMLModel umlModel);

  /** The member type of a class in scope a simple type name names before the imports; null when none. */
  @Nullable
  ClassRef memberType(ReceiverType receiverType, UMLModel umlModel);

  /** The one abstract method of a functional interface of the model, with the type declaring it; null when none. */
  @Nullable
  Map.Entry<UMLOperation, ClassRef> functionalMethod(ClassRef functionalInterface, UMLModel umlModel);

  /**
   * The constant a name written alone in a case label names among those of the type of the switch selector, when the
   * language binds the label so; null when the language binds it as any other name, by its scope.
   */
  @Nullable
  SelectorConstant selectorConstant(LeafExpression label, ReceiverType selectorType, UMLModel umlModel);

  /** The constant a case label names by the type of the switch selector: null when it is one outside the model. */
  record SelectorConstant(@Nullable UMLAttribute constant) {
  }
}
