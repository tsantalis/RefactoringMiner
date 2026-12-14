package org.refactoringminer.astDiff.graph;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.Visibility;
import org.refactoringminer.util.PathFileUtils;
import java.util.*;
import java.util.function.Function;
import java.util.function.IntPredicate;
import javax.annotation.Nullable;

// TODO RM gaps: the parts below stand in for what RM's model keeps only as text. Once RM represents it, the part is
//  removed and the code reads RM's element instead, the same for every language. The other parts are the languages'
//  typing and binding rules and their libraries, which RM does not model by design, and stay here. Cases exercising
//  each gap in parentheses.
//  - identifierPart, memberSeparators (nameSeparators, nameParts, qualifier, receiverOf, trailingIdentifier, leadingPart,
//    DataFlow#referredLocal): RM records the qualifiers of a name chain only in part (a.b.foo() keeps a.b but not a;
//    a.b.c keeps a.b and c; this.x has no node for x), so the chain is split from its text. Needed: a node for every
//    qualifier of the chain, with its location (gap1: bazelbuild_bazel_15426, elastic_elasticsearch_112626; Outer.this:
//    apache_rocketmq_6680; qualified by a type name: oracle_graal_10135)
//  - cast: a cast expression (AbstractCodeFragment#getCastExpressions) is its text only, so the type and the operand are
//    told apart by the language's cast syntax. Needed: the UMLType cast to and the operand (gap8: redisson_redisson_802,
//    bumptech_glide_30; intersection type: elastic_elasticsearch_116496)
//  - stepOperators, nonNullAssertions: a prefix or postfix expression (#getPrefixExpressions, #getPostfixExpressions) is
//    its text only, while infix expressions have their operators (#getInfixOperators). Needed: the operator and the
//    operand of each (field++: netty_netty_14480; non-null assertions are Kotlin and TypeScript, no case)
//  - classLiteral: a type literal (#getTypeLiterals) is its text only. Needed: the UMLType it names
//    (elastic_elasticsearch_119580)
//  - superKeyword: Constants has THIS and THIS_DOT but no SUPER, and RM classifies super only as a whole call
//    (SUPER_METHOD_INVOCATION, SUPER_CONSTRUCTOR_INVOCATION), not as a receiver or the head of a name. Needed:
//    Constants#SUPER, or super expressions as #getThisExpressions gives this (super.m(): redisson_redisson_802,
//    TeamNewPipe_NewPipe_3156, in an anonymous class: netty_netty_10490)
//  - inferredTypeName: Kotlin's declarations without a type come as InferredType, but Java's var and C++'s auto as a
//    type named var or auto, which RM core itself checks by name (UMLOperationBodyMapper#inferredType). Needed:
//    InferredType for every language (no case)
//  - bitwiseAnd, the operator sets of operators: #getInfixOperators gives each operator's text, paired with
//    #getInfixExpressions only by index (ReceiverTypeResolver.NodePool). Needed: the operator kind on each infix
//    expression; the result type each kind gives stays a typing rule here (string concatenation:
//    bazelbuild_bazel_12064; bitwise and: no case)
//  - docMemberSeparator (docReferenceNames): a member or method a doc comment refers to (UMLDocElement#isMemberRef,
//    #isMethodRef) is its text only, its class and the member told apart by the language's doc syntax. Needed: the
//    qualifier and the member name of each reference (ChangeParts reads them: elastic_elasticsearch_109386,
//    elastic_elasticsearch_116964)

/**
 * Knowledge of the languages RM parses that RM's model does not give and {@link ReceiverTypeResolver} and the
 * representation need: the layout of their code (which whitespace is code), the names,
 * literals and operators of the language as RM keeps them in text, the types its literals have, its primitive types,
 * the classes the language itself gives every class, the platform library its code uses, and which of its typing rules
 * the resolver applies. Each part is null (or false) for a language that does not have it or is not supported yet, and
 * the resolver then leaves unresolved what needs it. Java is supported in full; Kotlin gives the types of its literals.
 * Supporting a language is giving it its parts here, and checking that each rule a part names holds for it.
 */
public final class LanguageKnowledge {
  private LanguageKnowledge() {
  }

  /**
   * @param identifierPart the characters of an identifier, which names are read by where RM records them only as text
   *                       (the parts of a qualified name, a member name); an RM gap (the TODO above)
   * @param memberSeparators the separators between a qualifier and the member it qualifies, in a qualified name or a
   *                       field access, a longer one before any it ends with; an RM gap
   * @param inferredTypeName the type name a declaration is written with when it leaves its type to be inferred, as RM
   *                       core reads it (UMLOperationBodyMapper#inferredType); an RM gap
   * @param cast           the syntax of a cast, which RM records only as text; an RM gap
   * @param nonNullAssertions the postfix operators asserting that the operand is not null, keeping its type; an RM gap
   * @param bitwiseAnd     the infix operator of the bitwise and, as RM records the operator of an infix
   *                       expression; an RM gap
   * @param stepOperators  the prefix and postfix operators storing the variable one up or one down (Java ++ and --), which
   *                       RM records only as the text of the expression; an RM gap
   * @param testLayout     where the code of tests lies, by the layouts of the language's build tools and the names of
   *                       its test frameworks' tests
   * @param superKeyword   the keyword naming the superclass of the class using it, alone or qualified by an enclosing
   *                       class; an RM gap
   * @param classLiteral   the literal naming a class as a value, as Java "Foo.class"; an RM gap
   * @param literalTypes   the types of the literals
   * @param primitives     the primitive types, their boxes, widening and numeric promotion
   * @param operators      the infix operators whose result type the operands decide; which operator is which is an RM
   *                       gap, the result types are typing rules
   * @param rootClass      the class every class and interface has as a supertype, whose public methods are members of
   *                       every type; its qualified name
   * @param arraySupertypes the types every array is a subtype of, by qualified name
   * @param enumSuperclass the class an enum extends of itself when it declares none, by qualified name
   * @param iterable       the type whose element type an enhanced for loop iterates over, by qualified name
   * @param voidType       the return type of a method returning no value
   * @param library        the platform library of the language, the classes its code uses that the repository does not declare
   * @param memberAccess   the code that may use a member of each visibility RM records; a visibility not listed, as
   *                       public, leaves a member accessible everywhere
   * @param bindingRules   the rules by which the language binds calls and names (overload resolution, overriding,
   *                       dispatch, member types, ...), made for a resolver (see BindingRules)
   * @param docMemberSeparator the separator between the class and the member a doc comment refers to (Java's
   *                       {@code Foo#bar}); an RM gap
   * @param indentedBlocks whether the language tells its blocks by the indentation of their lines (Python), so the
   *                       whitespace a line starts with is code of it; elsewhere it is layout, as the whitespace ending a
   *                       line is in every language
   * @param annotationArguments the syntax of the values an annotation gives its members, in which a brief of the
   *                       annotation prints the values it keeps (see PrintedParts#briefs); a language without it prints
   *                       its annotations whole
   */
  record Language(@Nullable IntPredicate identifierPart, List<String> memberSeparators, @Nullable String inferredTypeName,
                  @Nullable Cast cast, Set<String> nonNullAssertions, @Nullable String bitwiseAnd, Set<String> stepOperators,
                  @Nullable TestLayout testLayout,
                  @Nullable String superKeyword, @Nullable ClassLiteral classLiteral, @Nullable LiteralTypes literalTypes,
                  @Nullable Primitives primitives, @Nullable Operators operators, @Nullable String rootClass,
                  Set<String> arraySupertypes, @Nullable String enumSuperclass, @Nullable String iterable,
                  @Nullable String voidType, @Nullable PlatformLibrary library, Map<Visibility, Access> memberAccess,
                  @Nullable Function<ReceiverTypeResolver, BindingRules> bindingRules, @Nullable String docMemberSeparator,
                  boolean indentedBlocks, @Nullable AnnotationArguments annotationArguments) {
  }

  /**
   * The values an annotation gives its members: between the open and close tokens after its name, apart by the
   * separator, each the name of the member and the assignment before the value (Java "@A(x = 1, y = 2)").
   */
  record AnnotationArguments(String open, String separator, String assignment, String close) {
  }

  /**
   * A cast: the type between the open and close tokens before the operand (Java "(Foo) x"), or after the operand and one
   * of the keywords (Kotlin "x as Foo", "x as? Foo"), a keyword before any it starts with.
   */
  record Cast(@Nullable String open, @Nullable String close, List<String> keywords) {
    // The type text of the cast, its text before the operand
    @Nullable
    String typeBefore(String text) {
      String type = text.trim();
      return open == null || !type.startsWith(open) || !type.endsWith(close) ? null
              : type.substring(open.length(), type.length() - close.length()).trim();
    }

    // The type text of the cast, its text after the operand
    @Nullable
    String typeAfter(String text) {
      String rest = text.trim();
      for (String keyword : keywords) {
        if (rest.startsWith(keyword)) {
          return rest.substring(keyword.length()).trim();
        }
      }
      return null;
    }
  }

  /**
   * A literal naming a class as a value: the name of the class followed by the suffix, of the type that takes the class
   * as its one type argument.
   */
  record ClassLiteral(String suffix, String type) {
    // The name of the class the literal names, null when the text is no class literal
    @Nullable
    String className(String literal) {
      return literal.endsWith(suffix) ? literal.substring(0, literal.length() - suffix.length()) : null;
    }

    // The type of the literal, null when the text is no class literal
    @Nullable
    String typeOf(String literal) {
      String className = className(literal);
      return className == null ? null : type + "<" + className + ">";
    }
  }

  /**
   * The types of the string, boolean and character literals, and of the number literals: a long or float suffix, or else a
   * fraction, an exponent or a double suffix of a decimal literal give the type; other number literals are ints.
   */
  record LiteralTypes(String string, String bool, String character, String integer, String longInteger, String floating,
                      String doubleFloating) {
    String numberType(String literal) {
      String text = literal.replace("_", "").toLowerCase();
      boolean decimal = !text.startsWith("0x") && !text.startsWith("0b");
      if (text.endsWith("l")) {
        return longInteger;
      }
      if (decimal && text.endsWith("f")) {
        return floating;
      }
      if (decimal && (text.endsWith("d") || text.contains(".") || text.contains("e"))) {
        return doubleFloating;
      }
      return integer;
    }
  }

  /**
   * @param boxes       each primitive type with the qualified name of the class boxing it
   * @param widenings   the primitive types each widens to
   * @param promotions  binary numeric promotion: the widest of these the operands have, else the minimum
   * @param bool        the primitive boolean type, which no operand of a numeric operator has
   */
  record Primitives(Map<String, String> boxes, Map<String, List<String>> widenings, List<String> promotions, String minimum,
                    String bool) {
    boolean isPrimitive(String name) {
      return boxes.containsKey(name);
    }

    boolean widens(String from, String to) {
      return widenings.getOrDefault(from, List.of()).contains(to);
    }

    String promoted(String type, String other) {
      for (String wider : promotions) {
        if (type.equals(wider) || other.equals(wider)) {
          return wider;
        }
      }
      return minimum;
    }

    @Nullable
    String unboxed(String qualifiedName) {
      return boxes.entrySet().stream().filter(entry -> entry.getValue().equals(qualifiedName)).map(Map.Entry::getKey)
              .findFirst().orElse(null);
    }
  }

  /**
   * @param booleans      the operators giving a boolean
   * @param concatenation the operator concatenating strings when an operand is one
   * @param shifts        the shift operators, of the promoted type of the left operand
   * @param bitwise       the bitwise operators, which give a boolean of boolean operands
   */
  record Operators(Set<String> booleans, String concatenation, Set<String> shifts, Set<String> bitwise) {
  }

  /**
   * Where the code of tests lies: in a directory of the names, or ending with one of the suffixes (a Gradle source set
   * such as javaRestTest), before the production root (src/main, after which a test module keeps its code and production
   * code may have a package named test), or in a file whose name, without its extension, ends with one of the name
   * suffixes (JUnit's FooTest, failsafe's FooIT).
   */
  record TestLayout(Set<String> directories, Set<String> directorySuffixes, List<String> productionRoot, Set<String> nameSuffixes) {
    boolean isTest(String path) {
      String[] segments = path.split("/");
      for (int i = 0; i < segments.length - 1; i++) {
        String segment = segments[i];
        if (directories.contains(segment) || directorySuffixes.stream().anyMatch(segment::endsWith)) {
          return true;
        }
        if (i + 1 >= productionRoot.size() && productionRoot.equals(Arrays.asList(segments).subList(i + 1 - productionRoot.size(), i + 1))) {
          break;
        }
      }
      String fileName = segments[segments.length - 1];
      int extension = fileName.lastIndexOf('.');
      String name = extension < 0 ? fileName : fileName.substring(0, extension);
      return nameSuffixes.stream().anyMatch(name::endsWith);
    }
  }

  // The code that may use a member of a visibility: the code within the top level class declaring it or within its
  // package, and, with subclasses, the code of a subclass of its class too
  enum AccessScope { TOP_LEVEL_CLASS, PACKAGE }

  record Access(AccessScope scope, boolean subclasses) {
  }

  // A language without a part leaves it null, empty or false
  private static final class Builder {
    private IntPredicate identifierPart;
    private List<String> memberSeparators = List.of();
    private Cast cast;
    private Set<String> nonNullAssertions = Set.of();
    private String bitwiseAnd;
    private Set<String> stepOperators = Set.of();
    private TestLayout testLayout;
    private String inferredTypeName;
    private String superKeyword;
    private ClassLiteral classLiteral;
    private LiteralTypes literalTypes;
    private Primitives primitives;
    private Operators operators;
    private String rootClass;
    private Set<String> arraySupertypes = Set.of();
    private String enumSuperclass;
    private String iterable;
    private String voidType;
    private PlatformLibrary library;
    private Map<Visibility, Access> memberAccess = Map.of();
    private Function<ReceiverTypeResolver, BindingRules> bindingRules;
    private String docMemberSeparator;
    private boolean indentedBlocks;
    private AnnotationArguments annotationArguments;

    Builder identifierPart(IntPredicate part) {
      identifierPart = part;
      return this;
    }

    Builder cast(Cast syntax) {
      cast = syntax;
      return this;
    }

    Builder nonNullAssertions(String... operators) {
      nonNullAssertions = Set.of(operators);
      return this;
    }

    Builder bitwiseAnd(String operator) {
      bitwiseAnd = operator;
      return this;
    }

    Builder stepOperators(String... operators) {
      stepOperators = Set.of(operators);
      return this;
    }

    Builder testLayout(TestLayout layout) {
      testLayout = layout;
      return this;
    }

    Builder memberSeparators(String... separators) {
      memberSeparators = List.of(separators);
      return this;
    }

    Builder inferredTypeName(String name) {
      inferredTypeName = name;
      return this;
    }

    Builder superKeyword(String keyword) {
      superKeyword = keyword;
      return this;
    }

    Builder classLiteral(ClassLiteral literal) {
      classLiteral = literal;
      return this;
    }

    Builder literalTypes(LiteralTypes types) {
      literalTypes = types;
      return this;
    }

    Builder primitives(Primitives types) {
      primitives = types;
      return this;
    }

    Builder operators(Operators infix) {
      operators = infix;
      return this;
    }

    Builder rootClass(String qualifiedName) {
      rootClass = qualifiedName;
      return this;
    }

    Builder arraySupertypes(String... qualifiedNames) {
      arraySupertypes = Set.of(qualifiedNames);
      return this;
    }

    Builder enumSuperclass(String qualifiedName) {
      enumSuperclass = qualifiedName;
      return this;
    }

    Builder iterable(String qualifiedName) {
      iterable = qualifiedName;
      return this;
    }

    Builder voidType(String name) {
      voidType = name;
      return this;
    }

    Builder library(PlatformLibrary platformLibrary) {
      library = platformLibrary;
      return this;
    }

    Builder memberAccess(Map<Visibility, Access> access) {
      memberAccess = access;
      return this;
    }

    Builder bindingRules(Function<ReceiverTypeResolver, BindingRules> rules) {
      bindingRules = rules;
      return this;
    }

    Builder indentedBlocks() {
      indentedBlocks = true;
      return this;
    }

    Builder docMemberSeparator(String separator) {
      docMemberSeparator = separator;
      return this;
    }

    Builder annotationArguments(AnnotationArguments syntax) {
      annotationArguments = syntax;
      return this;
    }

    Language build() {
      return new Language(identifierPart, memberSeparators, inferredTypeName, cast, nonNullAssertions, bitwiseAnd, stepOperators,
              testLayout, superKeyword, classLiteral, literalTypes, primitives, operators,
              rootClass, arraySupertypes, enumSuperclass, iterable, voidType, library, memberAccess, bindingRules,
              docMemberSeparator, indentedBlocks, annotationArguments);
    }
  }

  private static final Language NONE = new Builder().build();

  // The layout of the JVM build tools (Maven, Gradle) and the names of JUnit's and failsafe's tests
  private static final TestLayout JVM_TEST_LAYOUT = new TestLayout(Set.of("test", "tests", "testsuite", "testFixtures"),
          Set.of("Test"), List.of("src", "main"), Set.of("Test", "Tests", "IT", "TestCase"));

  private static final Map<Constants, Language> LANGUAGES = Map.of(
          Constants.JAVA, new Builder()
                  .identifierPart(Character::isJavaIdentifierPart)
                  .memberSeparators(".")
                  .cast(new Cast("(", ")", List.of()))
                  .bitwiseAnd("&")
                  .stepOperators("++", "--")
                  .testLayout(JVM_TEST_LAYOUT)
                  .inferredTypeName("var")
                  .superKeyword("super")
                  .classLiteral(new ClassLiteral(".class", "Class"))
                  .literalTypes(new LiteralTypes("String", "boolean", "char", "int", "long", "float", "double"))
                  .primitives(new Primitives(Map.of("boolean", "java.lang.Boolean", "byte", "java.lang.Byte",
                          "char", "java.lang.Character", "short", "java.lang.Short", "int", "java.lang.Integer",
                          "long", "java.lang.Long", "float", "java.lang.Float", "double", "java.lang.Double"),
                          // JLS 5.1.2
                          Map.of("byte", List.of("short", "int", "long", "float", "double"),
                                  "short", List.of("int", "long", "float", "double"),
                                  "char", List.of("int", "long", "float", "double"),
                                  "int", List.of("long", "float", "double"),
                                  "long", List.of("float", "double"),
                                  "float", List.of("double")),
                          // JLS 5.6
                          List.of("double", "float", "long"), "int", "boolean"))
                  // JLS 15.15-15.24
                  .operators(new Operators(Set.of("==", "!=", "<", ">", "<=", ">=", "&&", "||"), "+", Set.of("<<", ">>", ">>>"),
                          Set.of("&", "|", "^")))
                  // JLS 4.3.2 and 9.2, 4.10.3, 8.9, 14.14.2
                  .rootClass("java.lang.Object")
                  .arraySupertypes("java.lang.Object", "java.lang.Cloneable", "java.io.Serializable")
                  .enumSuperclass("java.lang.Enum")
                  .iterable("java.lang.Iterable")
                  .voidType("void")
                  .library(new JvmLibrary(ClassLoader.getPlatformClassLoader()))
                  // JLS 6.6
                  .memberAccess(Map.of(Visibility.PRIVATE, new Access(AccessScope.TOP_LEVEL_CLASS, false),
                          Visibility.PACKAGE, new Access(AccessScope.PACKAGE, false),
                          Visibility.PROTECTED, new Access(AccessScope.PACKAGE, true)))
                  .bindingRules(JavaBindingRules::new)
                  .docMemberSeparator("#")
                  .annotationArguments(new AnnotationArguments("(", ", ", " = ", ")"))
                  .build(),
          Constants.KOTLIN, new Builder()
                  .identifierPart(Character::isJavaIdentifierPart)
                  .memberSeparators("?.", ".")
                  .cast(new Cast(null, null, List.of("as?", "as")))
                  .nonNullAssertions("!!")
                  .stepOperators("++", "--")
                  .testLayout(JVM_TEST_LAYOUT)
                  .classLiteral(new ClassLiteral("::class", "KClass"))
                  .superKeyword("super")
                  .literalTypes(new LiteralTypes("String", "Boolean", "Char", "Int", "Long", "Float", "Double"))
                  .build(),
          Constants.TYPESCRIPT, new Builder()
                  .identifierPart(character -> Character.isLetterOrDigit(character) || character == '_' || character == '$')
                  .memberSeparators("?.", ".")
                  .cast(new Cast(null, null, List.of("as")))
                  .nonNullAssertions("!")
                  .bitwiseAnd("&")
                  .stepOperators("++", "--")
                  .superKeyword("super")
                  .build(),
          Constants.PYTHON, new Builder()
                  .identifierPart(character -> Character.isLetterOrDigit(character) || character == '_')
                  .memberSeparators(".")
                  .bitwiseAnd("&")
                  .indentedBlocks()
                  .build(),
          Constants.CPP, new Builder()
                  .identifierPart(character -> Character.isLetterOrDigit(character) || character == '_')
                  .memberSeparators("->", "::", ".")
                  .cast(new Cast("(", ")", List.of()))
                  .bitwiseAnd("&")
                  .stepOperators("++", "--")
                  .inferredTypeName("auto")
                  .build(),
          //C# casts are (T) x and x as T, ! after an expression is the null-forgiving operator, and base names the superclass
          Constants.CSHARP, new Builder()
                  .identifierPart(character -> Character.isLetterOrDigit(character) || character == '_')
                  .memberSeparators("?.", "->", "::", ".")
                  .cast(new Cast("(", ")", List.of("as")))
                  .nonNullAssertions("!")
                  .bitwiseAnd("&")
                  .stepOperators("++", "--")
                  .superKeyword("base")
                  .inferredTypeName("var")
                  .build());

  static Language of(Constants language) {
    return LANGUAGES.getOrDefault(language, NONE);
  }

  /**
   * Whether two lines of files of a language hold the same code: the same text but the whitespace that is layout in the
   * language (see Language#indentedBlocks). A file of no language RM parses is read as layout around its lines too.
   */
  public static boolean sameLineCode(String path, String line, String other) {
    boolean indented = PathFileUtils.isSupportedFile(path) && of(PathFileUtils.getLang(path)).indentedBlocks();
    return indented ? line.stripTrailing().equals(other.stripTrailing()) : line.strip().equals(other.strip());
  }

  /**
   * Whether two pieces of code of files of a language hold the same code line by line (see sameLineCode): code moved
   * into another block keeps its lines but takes the indentation of the block where that is layout.
   */
  public static boolean sameCode(String path, String code, String other) {
    String[] lines = code.split("\n", -1);
    String[] otherLines = other.split("\n", -1);
    if (lines.length != otherLines.length) {
      return false;
    }
    for (int i = 0; i < lines.length; i++) {
      if (!sameLineCode(path, lines[i], otherLines[i])) {
        return false;
      }
    }
    return true;
  }

  /**
   * Whether the file is code of tests, by the test layout of its language; a file of no language RM parses is none.
   */
  public static boolean isTest(String path) {
    if (!PathFileUtils.isSupportedFile(path)) {
      return false;
    }
    TestLayout layout = of(PathFileUtils.getLang(path)).testLayout();
    return layout != null && layout.isTest(path);
  }

  /**
   * Where the separators of the language join the identifiers of the name (a.b.c), each as its start and end in the
   * name; empty for a simple name, null when the text is no such name. RM records the parts of a qualified name as nodes
   * only in part (the a.b of a.b.foo(), not its a; not the x of this.x), so a name is read from its text.
   */
  @Nullable
  static List<int[]> nameSeparators(String name, Constants language) {
    Language knowledge = of(language);
    if (knowledge.identifierPart() == null) {
      return null;
    }
    List<int[]> separators = new ArrayList<>();
    int segmentStart = 0;
    for (int i = 0; i < name.length(); ) {
      String separator = null;
      for (String candidate : knowledge.memberSeparators()) {
        if (name.startsWith(candidate, i)) {
          separator = candidate;
          break;
        }
      }
      if (separator != null) {
        if (i == segmentStart) {
          return null;
        }
        separators.add(new int[]{i, i + separator.length()});
        i += separator.length();
        segmentStart = i;
      } else if (knowledge.identifierPart().test(name.charAt(i))) {
        i++;
      } else {
        return null;
      }
    }
    return segmentStart == name.length() ? null : separators;
  }

  /** The identifiers of the name (see nameSeparators); empty when the text is no name. */
  static List<String> nameParts(String name, Constants language) {
    List<int[]> separators = nameSeparators(name, language);
    if (separators == null) {
      return List.of();
    }
    List<String> parts = new ArrayList<>();
    int start = 0;
    for (int[] separator : separators) {
      parts.add(name.substring(start, separator[0]));
      start = separator[1];
    }
    parts.add(name.substring(start));
    return parts;
  }

  /**
   * The names a reference of a doc comment names (see UMLDocElement#isCodeReference): the class or name it refers to and
   * the member of that class, the identifier after the language's doc member separator (bar of Java's Foo#bar(int)).
   */
  static List<String> docReferenceNames(String reference, Constants language) {
    Language knowledge = of(language);
    String separator = knowledge.docMemberSeparator();
    int at = separator == null ? -1 : reference.indexOf(separator);
    List<String> names = new ArrayList<>();
    String qualifier = at < 0 ? reference : reference.substring(0, at);
    if (!qualifier.isEmpty()) {
      names.add(qualifier);
    }
    if (at >= 0 && knowledge.identifierPart() != null) {
      int start = at + separator.length();
      int end = start;
      while (end < reference.length() && knowledge.identifierPart().test(reference.charAt(end))) {
        end++;
      }
      if (end > start) {
        names.add(reference.substring(start, end));
      }
    }
    return names;
  }

  /** The name qualifying the last identifier of the name (the a.b of a.b.c); null for a simple name or no name. */
  @Nullable
  static String qualifier(String name, Constants language) {
    List<int[]> separators = nameSeparators(name, language);
    return separators == null || separators.isEmpty() ? null : name.substring(0, separators.get(separators.size() - 1)[0]);
  }

  /**
   * The code a member access (a.b, foo().b) accesses the member on, before the separator of the language preceding the
   * identifier ending it; null when no separator precedes it.
   */
  @Nullable
  static String receiverOf(String text, Constants language) {
    String member = trailingIdentifier(text, language);
    String before = text.substring(0, text.length() - member.length()).trim();
    for (String separator : of(language).memberSeparators()) {
      if (before.endsWith(separator)) {
        return before.substring(0, before.length() - separator.length()).trim();
      }
    }
    return null;
  }

  /**
   * The code a name chain or a member access starts with, before the first member separator of the language (the a of
   * a.b.c, of a.b() and of a->b); the whole text when no separator of the language occurs in it.
   */
  static String leadingPart(String text, Constants language) {
    int first = -1;
    for (String separator : of(language).memberSeparators()) {
      int at = text.indexOf(separator);
      if (at >= 0 && (first < 0 || at < first)) {
        first = at;
      }
    }
    return first < 0 ? text : text.substring(0, first);
  }

  /** The identifier ending the text, as the language writes identifiers (see nameSeparators). */
  static String trailingIdentifier(String text, Constants language) {
    IntPredicate identifierPart = of(language).identifierPart();
    int start = text.length();
    while (identifierPart != null && start > 0 && identifierPart.test(text.charAt(start - 1))) {
      start--;
    }
    return text.substring(start);
  }
}
