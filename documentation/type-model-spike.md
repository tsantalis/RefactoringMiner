# Spike: types built from the parser's nodes, for all languages

Date: 2026-12-22. Status: design approved with the recommended decisions T1 to T7; steps 0 to 2 done.

## TL;DR

- **Problem.** For Rust, C++, C# and Python, a `UMLType` is made by turning the parser's type node into text and parsing that text again with string rules. The rules lose parts of the type, two different types become equal, and a type change is not reported. The inner types get the location of the outer type.
- **It is not only these four languages.** Kotlin, which uses the parser's nodes, ignores nullability: `A?` → `A` is not reported. TypeScript ignores `readonly`, `keyof` and others. Only Java reports every change tried.
- **Design.** Every type is built recursively from its node, and has the location of that node. A type is a **core** (a named type, tuple, function, union, …) with a chain of **operators** around it (reference, pointer, array, nullable, qualifier). Matching compares the cores; reporting a type change compares everything.
- **Tested with throwaway prototypes.**
  - Rust: core and operators represent 100,891 types of a corpus, and all but 121 print exactly as in the source.
  - Kotlin: comparing nullability everywhere loses 15 correct refactorings of the dataset. Comparing it only for reporting loses none, and finds 42 new ones.
- **Cost.** The descriptions of about 207 of the 2,168 Kotlin dataset entries change (`X` → `X?`). The Python dataset does not change.
- **Once and for all.** The factory that parses text and takes a location is deleted at the end, so a new language cannot use it.

## 1. How types are built today

| Language | Built from | Structure | Location of the inner types |
|---|---|---|---|
| Java | JDT `Type` nodes | correct | none |
| Kotlin | PSI nodes | correct, without `?`, `suspend`, `in`/`out` | none |
| TypeScript, JavaScript | swc nodes | correct, without some operators | **their own** |
| C++, C | text of the specifier and the pointer operators | string rules | the outer type's |
| C# | `ctx.getText()` | string rules | the outer type's |
| Python | `getText()`; parameters through `TypeObjectEnum` | string rules; parameters are `Object` | the outer type's; none for these parameters |
| Rust | text of the node (`RustFlattener`) | string rules | the outer type's |

There are two string factories in `UMLType`:
- `extractTypeObject(String, Constants)` is meant for types without a node in the source, as its Javadoc says: the type of an enum constant, a name looked up in the model, a placeholder. These uses are correct.
- `extractTypeObject(String, String, String, LocationInfo, Constants)` was added for the languages above. It takes the text between the first opening bracket and the last closing one as the type arguments, drops what follows (except in C++, which keeps it as a `suffix`), and gives each argument the location it was called with.

Why each language uses text:
- **C++**: a declared type has no node of its own. It is split between the specifier (`const std::vector<int>`) and the declarator (`&`, `*`, `[3]`). This does not apply to template arguments: all 24,272 of them in 768 cached files have a node whose location matches the source, 22,016 (91%) an `IASTTypeId` and the others an expression, i.e., `3` in `array<A, 3>`. 13% of the types come from macro calls, whose text needs the existing special handling.
- **C#**: no reason found. The grammar has rules for all types (`type_`, `base_type`, `tuple_type`, `rank_specifier`, `type_argument_list`, `pointer_type`, `function_pointer_type`). The builders call `typeText(ctx)`, and the `Lang` AST keeps only the text and the position of the whole type.
- **Python**: no reason found. An annotation is an expression, with nodes for its parts. Parameters go through `TypeObjectEnum.fromType`, a list of basic types with their Java names. Any other type, even `str`, gives `null`, and the parameter keeps the type `Object`. For `int` and `float` the parameter gets its type, but its variable declaration stays `Object`, and the change is not reported.
- **Rust**: no reason; the typed nodes were there (`RustAst.Type`). It followed the text approach of the other languages.

## 2. What is lost

### 2.1 Type changes tried

Each change was made to the type of a parameter, a return type, a field and a local variable. The table counts the changes that are reported.

| Language | Parameter | Return | Field | Variable | Not reported |
|---|---|---|---|---|---|
| Java | 10/11 | 10/11 | 10/11 | 10/11 | none: `@Nullable A` → `A` is reported as an annotation change |
| Kotlin | 11/19 | 11/19 | 11/19 | 11/19 | `A?`, `List<A?>`, `List<A>?`, `((A) -> B)?`, `suspend`, `out` and `in`, `@Composable` on a function type |
| TypeScript | 23/32 | 23/32 | 23/32 | 23/32 | `readonly A[]`, `[A, B?]`, `keyof A`, `unique symbol`, `{ a?: A }`, `{ readonly a: A }`, index and call signatures, the name in `import('x').A` |
| C++ | 18/18 | 18/18 | 18/18 | 15/18 | see below |
| C# | 19/23 | 19/23 | 19/23 | 19/23 | `List<A>?`, a tuple element after a generic one, `A<X>.B` → `A<X>.C` |
| Python | **0/20** | 19/20 | 19/20 | 19/20 | every parameter type, even `int` → `str`; `list[A] \| B` → `list[A] \| C` |
| Rust | 22/27 | 22/27 | 22/27 | 22/27 | anything after the type arguments: `&[Vec<A>]` → `&[Vec<A>; 4]`, `(Vec<A>, B)`, `fn(Vec<A>) -> B`, `impl A<X> + B`, `A<X>::B` |

The three C++ variables are not a type problem: with a template that the file does not declare, `array<A, 3> m = q();` is parsed as an expression, so there is no variable declaration. This design does not fix them.

### 2.2 In real commits

For the files changed by the cached commits, the written types of the fields, parameters, return types and variables with the same name were compared before and after. "Hidden" are changes whose two types are equal in the model.

| Language | File pairs | Changed types | Hidden |
|---|---|---|---|
| Kotlin | 700 | 163 | **28 (17%)**, almost all nullability |
| Python | 793 | 21 | **8, all of the parameters** |
| TypeScript | 882 | 1,089 | 18 |
| C# | 1,282 | 291 | 2, one of them `List<WordResult>` → `List<WordResult>?` |
| C++, C | 620 | 485 | 1, inside an anonymous `struct` |
| Java | 7,000 | 1,273 | 7: three are `<?>` ↔ `<? extends X>`, equal by an existing rule; the others are the same type written differently (an array, a qualified name) |

Most cached Python code has no annotations, so its count is low. In Rust, about 1,270 of the 100,891 types of the corpus lose text.

## 3. Design

### 3.1 The type model

A type is a **core** with a chain of unary **operators**, from the outside to the inside. Each core, operator and type argument has the location of its own node.

| Written type | Operators | Core |
|---|---|---|
| `&'a mut [Vec<u8>]` | reference `&'a mut`, slice `[]` | `Vec`, argument `u8` |
| `const std::vector<int>&` | reference `&`, qualifier `const` | `std.vector`, argument `int` |
| `List<A>?[]` | array `[]`, nullable `?` | `List`, argument `A` |
| `suspend (A) -> B` | qualifier `suspend` | function `(A) -> B` |
| `readonly A[]` | qualifier `readonly`, array `[]` | `A` |

A chain is enough, because each of these operators applies to exactly one type. The order keeps `A?[]` and `A[]?` apart. In the Rust corpus, 16% of the types have an operator, most of them one.

The cores are the existing classes:

| Core | Class |
|---|---|
| named type with type arguments | `LeafType`, `CompositeType` |
| tuple, with the names of its elements as keys | `ListCompositeType`, `TUPLE` |
| union (`A \| B`), bounds (`dyn A + B`, `A & B`) | `ListCompositeType`, `UNION`, `INTERSECTION` |
| function, function pointer, `Callable[[A], B]` | `FunctionType` |
| object type, with index and call signatures | `ListCompositeType`, `LITERAL` |
| a value as an argument (`3`, `Literal['a']`) | `LeafType` with the text of the expression |
| `<T as A>::B` | `LeafType` with the whole text; 129 in the corpus |

`arrayDimension` and `nullable` become operators, and `suffix` is replaced by operators and nested names. `getArrayDimension()` stays, and counts the array operators, so its 37 uses outside the type classes do not change.

### 3.2 Matching and reporting are separate comparisons

Today `equals` decides both whether two elements can match and whether their type changed. Making it stricter finds more changes, but separates elements that match today. With nullability on the Kotlin dataset:

| Comparison of nullability | New | Lost |
|---|---|---|
| in `equals` | 40 | **15**, i.e., Move And Rename Class in okhttp 1364ea44 and Rename Method in architecture-samples f01fcad4 |
| only for reporting | 42 | **0** |

So there are two comparisons:
- **Matching** (`equals`, `equalClassType`, `compatibleTypes`) compares what it compares today. The operators that were ignored until now, i.e., nullability, do not count, while references, pointers and `const` still do.
- **Reporting** (`UMLParameterDiff`, `UMLAttributeDiff`, `UMLOperationDiff`, `VariableDeclaration`, `UMLTypeAliasDiff`) compares the core, the arguments and the operators exactly.

Between languages, an operator that one of them does not have is ignored, i.e., the Java `String` and the Kotlin `String?`. `UMLOperationDiff` also compares the return types by their text, which this replaces.

Most of the 42 new results are nullability changes. At least four need a closer look: Rename Attribute and Change Attribute Type `isDuplex` → `streamHandler` (okhttp 34bb1253), and two Move Attributes in leakcanary 50b3d175.

### 3.3 Printing

**The text of a type changes only where it was wrong.** The descriptions are the keys of the oracles, so the existing separators stay (`Map<K,V>` in Java and Kotlin, `std.map<K, V>` in C++). Each language prints its own operators.

### 3.4 Where the nodes come from

- **Java, Kotlin, TypeScript**: the existing recursive methods set the location of every type instead of only the outer one, and add the missing operators.
- **Rust**: `extractTypeObject(sourceFolder, filePath, fileContent, RustAst.Type)`, next to the ones of the other languages. All Rust callers have the node.
- **C++**: the specifier and the declarator give the outer core and its operators, and each template argument is a recursive call with its `IASTTypeId`, which has the same two parts. Types from macro calls keep the text of today, with the location of the macro call.
- **C#, Python**: the `Lang` AST gets a `LangType` node: name, arguments, operators and position. The builders make it from the parser's rules, and one factory makes the `UMLType` for both languages. `TypeObjectEnum` is no longer used for annotations.

### 3.5 Memory

Java has about 16 inner types per file. A `LocationInfo` takes about 56 bytes, so their locations add about 0.9 KB per file.

### 3.6 The AST diff

For the types checked (return and receiver types), the AST diff finds the tree of the whole type by its location and matches the leaves inside it, so correct inner locations do not change its results by themselves. They allow a later step to map the parts of a type by their role: the second type argument to the second one, the reference to the reference.

## 4. Decisions

- **T1, operators.** (a) A chain of operators on the type; (b) a wrapper type per operator. *Recommended: (a).* The matching rules compare the classes of two types and use `getClassType()`, so a wrapper would separate `&A` from `A` everywhere.
- **T2, two comparisons** for matching and reporting (§3.2). *Recommended: yes*, from the measurement.
- **T3, Kotlin nullability in the descriptions.** `name : String?` instead of `name : String`. It changes the text of about 207 of the 2,168 dataset entries, and the new results need to be validated. *Recommended: yes*; the text can be updated by a script that accepts only added `?`.
- **T4, which operators are reported.** *Recommended: all*, as a type change, as `const` and `&` in C++ today.
- **T5, `LangType`** for C# and Python, or the parser's context kept in the `Lang` nodes. *Recommended: `LangType`*, since nothing after the builders depends on the parser.
- **T6, the AST diff by role** (§3.6): in this work, or later. *Recommended: later*, as its own step with its own review of the changed cases.
- **T7, `<?>` ↔ `<? extends X>` in Java.** Equal today. *Recommended: keep it for matching, and report the change*; 3 cases in 7,000 file pairs.

## 5. Steps

Each step is one commit with its own tests. The steps are ordered so that the model is tested first where there are no expected results to update.

- [x] 0. The safety net: `TypeChangeTest`, with the changes of §2.1 for all languages, the known gaps, and the locations of the inner types. It fails when a gap is closed, so the list of gaps stays correct.
- [x] 1. The model: `TypeOperator`, the chain of operators on `UMLType` with the array dimensions in it, and the comparison for reporting (`unchanged`). No result changes in any language: 1.29 million types of the cached files are printed as before. Two fields remain for later steps: `nullable`, since moving it to the operators reports the Kotlin changes of step 6, and `suffix`, since it is not always an operator (`::iterator`) and step 5 replaces it.
- [x] 2. Rust. All changes of §2.1 are reported, and all inner types have their own location. Of the 100,891 types of the corpus, 62 are printed differently from the source: redundant parentheses, spacing, and code of parser tests that is not valid. Findings:
  - `NamedType` is new, for a type after a name, i.e., `Item = u8` in `Iterator<Item = u8>`. It also fits the tuple elements of C# (`(A x, B y)`).
  - `dyn A` and `impl A` are the type `A` with an operator, and only several bounds are an `INTERSECTION`. The unit type `()` stays a name.
  - `A<X>::B` is a `CompositeType`, and `Fn(A) -> B` is a `FunctionType` with a name.
  - References, pointers and qualifiers are part of equality, like today in Rust and C++, since they also separate overloads in C++. Only nullability is not.
- [x] 3. Python: `LangType`, parameters included. `PyTypeBuilder` makes the types of the annotations, base classes and type aliases from the parser nodes; `TypeObjectEnum` and `extractPythonTypeObject` are deleted.
  - All 20 changes are reported in the 4 positions (parameters: 0 before). In the 2,119 cached files, all written types have their location.
  - Printed types: the fields and variables printed `list<int>`, now `list[int]`; the text after the last type argument is no longer lost (`dict[str, Any] | None` was `dict[str, Any]`).
  - The annotation of a parameter does not decide whether a call refers to a function (`OperationInvocation.compatibleTypes`), since Python does not check it. Without this rule, 17 correct `Extract Method` of the cached commits were lost.
  - In the 244 cached commits with Python files, 22 changes of parameter types are new. The dataset results do not change.
- [x] 4. C#, with `LangType`. `CSharpTypeBuilder` makes the types of the declarations, base types, patterns and created objects from the parser nodes.
  - All changes of §2.1 are reported, and 5 more in the test: tuple element names, `(A, B)?`, `A<X>.B[]`, `A[]?` → `A?[]`, and `ref` in a function pointer.
  - Of the 266,202 types of the 2,830 cached files, 218 are printed differently, and all of them lost text before: `Func<bool>?` was `Func<bool>`, `List<T>.Enumerator` was `List<T>`, and `(int Min, int Max)` was `(intMin,intMax)`.
  - About 23,000 types, most of them inner types, had a location with another text. Now 10 have, which are arrays created with a size, i.e., `new double[n]`, located at their element type. An inferred `var` that is not written for the variable has no location, i.e., in `var (a, b)` and `is { } x`.
  - `string?` is `string` with an operator, so it matches `string`, and the change is reported. In the 251 commits, no refactoring is lost and 7 are new; two of them are true positives of the dataset that were not detected, and the other five were validated and added to it.
  - The operators are compared in their order for reporting (`equalOperators`), since `A[]?` is not `A?[]`.
- [x] 5. C++ and C, from the nodes of the parser. The name of the type gives the core, `const`, `struct`, `*` and `&` are operators, and each template argument is built from its own node.
  - `getClassType()` of `const A&` is `A`. The two places that removed the qualifiers with regular expressions use it directly.
  - A type nested in a template type is a `CompositeType`, i.e., `vector<A>::iterator`, and function pointers and function types are `FunctionType`s, i.e., `void (*)(int)` and `function<void(int)>`.
  - Of the 760,933 types of the 2,066 cached files, 1,475 have another text and 1,293 only other spaces. Almost all of the first had a wrong or incomplete text, i.e., `StatusOr<string>` for `StatusOr<std::string>` in a mock method, or `PropertyType (Class::*)()` without its `const`.
  - Outside macro calls, 46,614 inner types had a location with another text, and now 133 have.
  - The 45 commits of the C++ dataset and the 61 AST diff cases give the same refactorings and mappings. This needed three rules:
    - `equalClassType` compares the operators in C++, since `VP8Io*` was matched with `VP8Io`.
    - A module is not the type of a parameter, i.e., the module of `thread_info.h` and `struct thread_info*`.
    - A class with the same name whose members are all matched is not renamed to a larger class. More calls are resolved with the new types, which matched `magnitude.hpp` with `filter.cpp`.
  - The size of a declared array is still not part of its type, i.e., `char a[3]`.
- [x] 6. Kotlin: nullability, `suspend`, `in`/`out`, and the locations. Dataset update (T3).
  - `?` is `NULLABLE`, and `suspend`, `in` and `out` are the new kind `MODIFIER`. Neither is part of equality, so they are reported without changing what matches.
  - Of the 84,671 types of the 1,967 cached files, 4,725 have another text, and only `?`, `suspend`, `in`, `out` and the parentheses of `((A) -> B)?` are added.
  - The receiver in the name of an extension function has no `?`, so `String?.f` -> `String.f` is not a renamed function. From Java to Kotlin, `String` -> `String?` is not a change.
  - The 68 commits of the dataset and the AST diff cases lose no refactoring, and 38 are new: 36 changes of nullability and 2 moved attributes.
  - `@Composable (A) -> B` -> `(A) -> B` is still not reported, and a change of the nullability of a receiver has no refactoring type.
- [x] 7. TypeScript: the missing operators.
  - `keyof`, `readonly`, `unique` and the `...` of a tuple element are `MODIFIER`, and the `?` of a tuple element or a parameter is `NULLABLE`. Neither is part of equality.
  - A type literal and a tuple keep the names of their members with their modifiers, i.e., `{readonly a?: A;[k: string]: B}` instead of `{A}`. The names are not part of equality, but their changes are reported. The index, call and construct signatures are members, and a method signature has its parameters.
  - `import('x').A<B>` keeps the name and the type arguments, `1` is not `'1'`, and `(A|B)[]` keeps its `[]` and its parentheses.
  - Of the 128,505 types of the 2,574 cached files, 10,498 have another text. Every type written in the source has a location, except for some class names in `new A()`.
  - The methods of a type alias with a changed number of parameters are matched like the ones of an interface, i.e., `withMockServices(mocks)` -> `withMockServices(mocks, options?)`.
- [x] 8. Java: the locations, and T7.
  - Every type of the 41,380 cached files has a location; about 730,000 inner types had none. The time to build the models does not change.
  - The type arguments of a qualified type belong to its right type, as in Kotlin, i.e., `A<X>.B<Y>` instead of `A<X>.B`. This is the only change in the text of the types, in 13 of the 4.3 million.
  - T7 needed no change: `<?>` -> `<? extends X>` was already reported, because the reported types are also compared by their text.
  - The 948 cached commits of the two datasets have the same 22,096 refactorings.
- [x] 9. Delete the string factory with a location, `closingTagBeforeOpeningTag` and `equalOpeningClosingTags`. Rename the remaining one, so that its name says it is for types without a node.
  - The remaining one is `syntheticType(String, Constants)`. It has the same result for the 95,677 type texts of the Java files.
  - The class of a creation in Python, Kotlin and TypeScript and a caught exception in Python and C# are written as names, and not as types. They are created with `namedType(String, LocationInfo, Constants)`, and located at the name instead of the whole creation.
- [x] 10. (T6) The AST diff of types by role: **closed without a change**, after measuring 2,219 changed types in the commits of the AST diff tests.
  - `Map<K, List<A>>` → `Map<K, List<B>>` already highlights only `A` → `B` in Java, TypeScript, C#, Kotlin, Python and C++.
  - In 20 types a part is mapped to another position, and all 20 mappings are correct, i.e., `Embedded<ArmorPF2e>` → `ArmorPF2e<this>` maps `ArmorPF2e` to itself, and by position it would be paired with `this`.
  - In 98 types a replaced part is shown as removed and added, nearly always because the two nodes have different kinds, i.e., `any` → `IPreviewUrlResponse`.
  - In 11 types the same text is on both sides without a mapping. The shape of the type changes in most of them, so matching by position would not map them.

**Checks of every step:**
1. All changes of §2.1 are reported for the language.
2. The source text at the location of every type is that type.
3. No printed type changes, except those that lost text; each kind of change is listed.
4. The dataset and AST diff tests of the language pass; for step 1 and step 9, those of all languages. New results are validated in the source before they are added to an oracle.
5. The AST diffs of all cached commits are compared before and after.

## 6. Risks

- **C++ core names.** Today `getClassType()` of `const A&` is `const A&`, and it becomes `A`. A parameter then resolves to its class, which should improve matching, but it can change results that depend on the old name. This was not measured; it is the main risk of step 5. Step 1 keeps the names of today.
- **C++ macros.** 13% of the types come from macro calls. Their inner locations stay those of the call.
- **Rust names.** Also there, `&A` gets the name `A`. There is no oracle yet.
- **Python annotations as strings.** `'A'` is a forward reference. It stays a literal, as today.
- **New results in the datasets.** They are expected in Kotlin (about 40), and possible in C#, C++ and TypeScript.

## 7. How this was measured

- Type changes (§2.1): one small file per language and position, with the model of the last commit (`eca1f85f7b`).
- Real commits (§2.2): the files present before and after each cached commit in `src/test/resources/oracle/commits`; the first 7,000 pairs for Java. Elements whose name is not unique in their file are skipped. Whitespace and comments are ignored.
- Rust corpus: 3,008 files.
- C++ template arguments: 768 cached files, half of those under 300 KB.
- The prototypes are not in the repository.
