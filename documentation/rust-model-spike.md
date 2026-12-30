# Spike: a RefactoringMiner model for Rust

Date: 2026-12-19. Status: steps 1 (infrastructure), 2 (declarations), 3 (bodies) and 6 (macros and `cfg`) done; D1 to D10 decided.

This spike builds on the parser spike ([rust-parser-spike.md](rust-parser-spike.md)), which ported three things to Java (`extension.base.lang.rust`):
- rust-analyzer's lexer and parser (lossless syntax tree, `RustSyntaxNode`);
- the tree-sitter-shaped tree for the AST diff (`RustTreeGenerator`);
- the expansion of `macro_rules!` (`tt`, `syntaxbridge`, `mbe`).

This spike designs the RefactoringMiner model (`UMLModel` from the syntax tree) and its wiring into refactoring detection and the AST diff. Its sections follow the C# spike ([csharp-spike.md](csharp-spike.md)).

## Progress

This section is the progress tracker for Rust support. The steps are those of §10. Each step is ticked here with its commit and date when it lands.

Decisions (§3.1, §4.1):
- 2026-12-19 (user):
  - D10, architecture: direct, as for Kotlin, TypeScript and C++ (`RustFileProcessor`, `RustOperationBody`, `RustVisitor`, `RustFlattener` over `RustSyntaxNode`).
  - D1, `impl` blocks: folded into the type's `UMLClass` when the type is in the same file; in another file, a linked part per file, as for C# partial types.
  - D4, packages: the crate name and the module path (`RustModulePath`).
  - D3, enum variants: unit and tuple variants are `UMLEnumConstant`s; record variants are nested classes.
  - D2, methods: the `self` kind is a modifier; `new` is not a constructor; `pub(super)` and `pub(in path)` are `PACKAGE`.
  - D5, tail expressions: an expression statement, not a return. This was not the recommendation (a): implicit returns are not returns for Extract Method's return analysis, and `return e;` ↔ `e` is a statement change.
    - Refined 2026-12-19 (user), after step 3 showed that Extract Method missed extracted functions ending with a tail: the Kotlin model. A function whose body is only an expression has it as its expression (`FUNCTION_INITIALIZER_EXPRESSION`), as a Kotlin `fun f() = e`, which the Extract/Inline Method mapper already handles; a body that is only an `if`, `match`, block or loop is a body holding its composite, as a Kotlin `= when`. A tail after statements stays an expression statement.
    - Refined again 2026-12-19 (user), after a renamed variable that is the whole tail (`let doubled = x * 2; doubled`) was missed: the tail expression of a function body with statements is the function's default expression, which it has with its body (7,251 bodies in the corpus). The shared model no longer assumes an operation has one of the two: the accessors of `UMLOperation` and `VariableDeclarationContainer` combine them, the tail is the last leaf of the body for the mappers, and the expression-only branches of the mapper run only for operations without a body. Two tails left unmapped by the statement matching are mapped to each other whatever their texts (`mapTailExpressions`). Closures follow the same model (user, 2026-12-19): the tail of a closure body with statements is the closure's expression (`LAMBDA_EXPRESSION_BODY`), which it has with its body, a block that is only a tail is the closure's expression, and the lambda accessors and lambda mapper branches handle both. The tail of an inner block (`if` branch, `match` arm block, plain, labeled, `unsafe`, `const` or `try` block) is the `tailExpression` of its `BLOCK` composite (`BLOCK_TAIL_EXPRESSION`, user, 2026-12-19), a property separate from the composite's expressions, which are what the composite checks or iterates over: the block still prints `{`, its leaves, aggregations, statement counts and string representation include the tail, and the tails of two mapped blocks left unmapped are mapped to each other (7,988 inner-block tails in the corpus). At every level, a `return`, `break` or `continue` at the end of a block stays its statement, and so does an assignment of an `if`, `match`, block or loop, whose composite is placed before it. A closure body that is an `unsafe`, `const` or `try` block with no statements keeps its (empty) body with the tail as its expression, so that `|| unsafe { read(p) }` is not modelled as the closure `|| read(p)`; a closure body that is an `async` or `gen` block is the closure's expression, which holds the block's lambda (`|| async { fetch() }`).
    - Rejected: replacing a name that is the whole text of a statement or expression in `ReplacementUtil` (the line `doubled` ↔ `result`), a shared text rule.
  - D7, macros: calls in bodies are invocations; item-position calls to a `macro_rules!` of the same repository are expanded.
  - D8, `Constants`: the statement strings keep the Rust syntax, and `RUST.METHOD_REFERENCE` and `LAMBDA_ARROW` are values that never occur (`\u0000::\u0000`, `\u0000->\u0000`), so the Java heuristics on method references and lambda arrows stay off for Rust.
  - D6, `let` shadowing: the scope of a `let`'s bindings ends with the next `let` of the same name in the same block, which is in it (`let x = x + 1;`); a later reference binds only to the second `let`.
- D9 decided 2026-12-27 (`#[cfg]` variants, step 6): the variants of a declaration have a `preprocessorBranch`, the `#[cfg]` of statements become preprocessor statements, and the arms of `cfg_select!` are modelled as those of `select!`.

Steps:
- [x] 1. Infrastructure: `.rs` files, `Constants.RUST`, module paths from file paths, typed accessors over the syntax tree, `LocationInfo` from `RustSyntaxNode` (§4.1, §4.6). Done 2026-12-19.
  - Typed accessors: `scripts/rust/generate_ast_nodes.py` generates `extension.base.lang.rust.ast.RustAst` from rust-analyzer's `ast/generated/nodes.rs`:
    - a class per node kind (172), with the accessors of rust-analyzer (`child`, `children`, `token`);
    - an interface per `ast` enum (`Expr`, `Item`, `Pat`, `Type`, …; `Item` extends `Stmt`) and per `ast` trait (`HasName`, `HasAttrs`, `HasVisibility`, …);
    - `RustAst.cast(node)`.
    - The accessors that rust-analyzer writes by hand and that pick a child by position are ported in the script: `Impl.trait_`/`selfTy`, `IfExpr.condition`/`thenBranch`/`elseBranch`, `BinExpr.lhs`/`rhs`/`opToken`, `PrefixExpr.opToken`, `IndexExpr.base`/`index`, `RangeExpr.start`/`end`/`opToken`, `Literal.token`.
    - Corpus: all 5,069,551 nodes of the 2,436 files have a class; the positional accessors are never missing or out of order. Viewing every node takes 1.3 s on top of parsing.
  - `Constants.RUST` (D8): Java-like statement strings (`;\n`, `return None;\n`, `self.`), Rust's iterator names for the collection pipelines (`iter`, `filter`, `map`, `flat_map`, `collect`), and closures as lambdas without an arrow, as for Python and C++. `PathFileUtils.isRustFile` and `getLang`; `.rs` is not yet a supported file, which waits for `RustFileProcessor` (step 2). `FilePathResolver` resolves no Rust paths yet.
  - `RustModulePath` (D4): the crate folder is the parent of the leftmost `src` folder, or else of the leftmost `tests`, `benches` or `examples` folder. The crate name is that folder's name with `-` as `_`. The module path is the path below `src` (below the crate folder for the other targets) without the extension:
    - `lib.rs` is the crate root, and `mod.rs` the module of its folder;
    - `src/bin/x.rs` and `src/bin/x/main.rs` are `bin.x`;
    - `src/main.rs` is the module `main`, so that a package with a library and a binary (rust-analyzer's `proc-macro-srv-cli`) gives two packages, which a single path cannot otherwise tell apart.

    Corpus: 2,434 packages for 2,436 files; the one shared package is two `xtask` crates in different folders of rust-analyzer, which keep their own module classes (one per file).
  - `LocationInfo(sourceFolder, filePath, RustSyntaxNode, type, fileContent)`: the node's range without the comments, doc comments (`DOC_COMMENT` nodes), attributes and whitespace that rust-analyzer puts at its start, as in the tree-sitter-shaped tree, where they are nodes before the item.
    - Corpus check against `RustTreeGenerator`'s ranges: every `fn` (40,541), `impl`, struct, enum, union, trait, variant, record field, parameter, `self` parameter, `use`, `mod`, `const`, `static`, type alias, `macro_rules!` and `let` has a tree node with its range.
    - ~~Not yet: 78 tuple fields with a visibility (`pub T`), which have no node of their own in tree-sitter (step 2);~~ Done (2026-12-28, step 4); 578 of 70,626 expression statements, whose attribute is on the inner expression (`#[cfg(x)] { … }`) or which are block-like (`match …`, `unsafe { … };`) (steps 3 and 4).
  - Tests: `RustAstTest` (every node of the `rust-trees` files has a class; declaration and expression accessors; locations) and `RustModulePathTest`.
- [x] 2. Declarations and types + `RustFileProcessor` (milestone: class-level refactorings). Done 2026-12-19.
  - `RustFileProcessor`, called by `UMLModelASTReader` for `.rs` files. It parses once and reuses the parse for the `RustTreeGenerator` tree when `astDiff` is set. `.rs` is still not in `PathFileUtils.isSupportedFile`, so the miners skip Rust files: they would get declarations without bodies until step 3.
  - Module classes: one per file and per inline module, named `__module__` in the module's package, as Python's and TypeScript's (`geo.shapes.__module__`). A module class named after the module (`geo.shapes`) would be the outer class of the module's types (`geo.shapes.Point`), so a file rename reported the module's Rename Class and left out the Move Class of its types. The module class holds the free functions, consts, statics and type aliases, the inner attributes and doc comments of the module (`#![…]`, `//!`), and the outer ones of an inline module (`#[cfg(test)] mod tests`).
  - Types: structs (`isStruct`; the fields of a tuple struct are named `0`, `1`, …; `isRecord` is not set, unlike the §3 table, since it is Java record semantics), unions, enums (D3), traits (`isInterface`, supertraits as implemented interfaces, bodiless methods abstract, methods with a body default).
  - Impl blocks (D1): folded into the type when the type is declared in the file. Otherwise they go to a part of the type, a `UMLClass` with the type's qualified name in the impl's file, which is partial (`UMLAbstractClass.isPartial` holds for every Rust type). The type's qualified name is resolved from the path of the impl's self type: `crate`, `self` and `super`, then the uses of the module (aliases included), then the module itself. A trait impl adds the trait to the type's implemented interfaces, and its methods are named after the trait's last segment, `Display::fmt`, `From<u8>::from` (the existing `A::f` ~ `f` matching of C++ applies). An impl for a type parameter or for a type that is not a path (`impl<T: Debug> Area for T`, `impl X for &T`) goes to the module class, with its members named as Rust qualifies them: `<T as Area>::area`, `<T as Area>::SIDES`.
  - Functions (D2): the `self` parameter as a modifier (`&self`, `&mut self`, `self: Box<Self>`), static without one; `async`, `const`, `unsafe`, `default`, `extern "C"` as modifiers; parameters named by their pattern (`(a, b)` for a tuple pattern), final unless `mut`; no return parameter without `->`, as for Kotlin. Free functions are static operations of the module class.
  - Members: record fields, tuple fields, consts and statics (static, final unless `static mut`) as attributes; type aliases and associated types as `UMLTypeAlias`es of the module class or the type. Visibility as decided (D2).
  - Generics: type, lifetime and const parameters, with the bounds of the `where` clause merged into the parameter's bounds.
  - Uses: one import per leaf, by absolute dotted path (`crate`, `self`, `super` resolved), `as` as the alias, `*` on demand, `self` in a group as the group's path; `extern crate` too.
  - Attributes as annotations named by their path (`derive`, `cfg`, `tokio::test`); their arguments are not modelled yet (`#[derive(Debug)]` → `#[derive(Debug, Clone)]` is not a change). `#[test]` and any `…::test` make test methods (`UMLOperation.isTest`, `hasTestAnnotation`), and a module with tests is a test class. Doc comments as the `UMLJavadoc`.
  - Types as `UMLType`s from their canonical text (`UMLType.extractRustTypeObject`): `::` as `.`, spaces only between words, after `,`, `;`, `:` and around `+`, `=`, `->`; type arguments between `<` and `>`; a qualified path type (`<T as Iterator>::Item`) as one name.
  - `RustAst`: the hand-written accessors of rust-analyzer that step 2 and 3 need (`Fn.body`, `Const.body`, `Static.body`, `ClosureExpr.body`, `MacroDef.args`/`body`, `ArgList.args`, `FormatArgsExpr.args`, `ForExpr.iterable`, `WhileExpr.condition`, `MatchGuard.condition`, `BlockExpr.statements`/`tailExpr`, `TypeAnchor.selfTy`/`trait_`, `RangePat.start`/`end`/`opToken`) are ported in the generator.
  - Corpus: the 2,436 files give no exception in 1.4 s: 3,245 module classes, 3,191 structs, 1,225 enums (523 record variants), 325 traits, 4 unions, 911 parts, 39,749 operations (7,711 named after a trait, 12,930 tests), 9,857 attributes, 4,218 enum constants, 1,587 type aliases, 5,769 realizations. These are exactly the items outside bodies and macro calls; the 792 functions, 543 structs, 166 enums and 5 traits inside function bodies or macro token trees are nested declarations of step 3 and expansions of step 6.
  - Refactorings without bodies (`RustFileProcessorTest`): Rename Class, Move Class (a file renamed moves its module class and its types), Move Method (equal signatures), Change Attribute Type, Change Return Type, and Extract Partial Class with the Move Methods for an impl block moved to another file. Rename Method, Rename Attribute, Add Parameter and renamed variants need the bodies (step 3).
  - Attribute arguments (done 2026-12-27): the arguments of an attribute are the value of its `UMLAnnotation` when it has one (`#[doc = "a"]`, `#[cfg(unix)]`, `#[derive(Debug)]`), its member-value pairs when all have a name (`#[serde(rename = "a", default = "b")]`), and otherwise its list of arguments (`#[derive(Debug, Clone)]`, `#[arg(long, env = "A")]`, `#[case(1, "a")]`). `#[cfg_attr(unix, derive(A))]` has the condition and the attributes as arguments, `#[unsafe(no_mangle)]` is the attribute inside, and arguments that are not expressions are one text (`#[serde(type = "a")]`). `UMLAnnotationDiff` compares the list of arguments too, so that `#[derive(Debug)]` -> `#[derive(Debug, Clone)]` is a Modify Annotation, also in the other languages, and `UMLAnnotationListDiff` pairs all equal annotations before those that only have the same name, so that a removed `#[case(…)]` is not paired with the next one.
  - Comments: each comment belongs to the smallest declaration whose syntax node has it, or that ends on its line (`size: usize, // bytes`). `///` lines are part of the item by the grammar, and `//` lines directly above it by rust-analyzer's attachment of trivia. The `///` lines are the `UMLJavadoc` and also comments of the declaration, so that the AST diff matches them line by line.
- [x] 3. Statements, expressions, patterns + `RustOperationBody` + `RustVisitor` + `RustFlattener` (milestone: method-body refactorings). Done 2026-12-27.
  - `RustFlattener`: one-line text from the tokens, with canonical spacing (binary operators, `=`, `=>`, `->`, `, `, `: `, closure bars, keywords after brackets) and without trailing commas, attributes or doc comments, so that rustfmt and line breaks do not change statements. A macro call whose arguments parse prints them as expressions (`assert_eq!(a + 1, b)` for `assert_eq!(a+1,b)`).
  - `RustMacroArguments` (D7): the token tree of a body macro call is parsed as `g(…)`, or `[…]` for brackets (`vec![0; n]`), padded to the call's offsets, so that the argument nodes have the file's offsets for their locations and text. In the corpus, 32,510 of 35,534 body macro calls have arguments or none; the other 3,024 (8.5%) are DSLs (`T![…]`, `quote!`, clap's `arg!`, `select!`), `matches!` (a pattern argument) and tracing macros with `?x`/`%x` fields, which stay calls without arguments.
  - `RustVisitor` implements `ExpressionElements`, as `CppVisitor` does:
    - `a.f(x)` is a call with the receiver `a`; the sub-expressions of a chain are the calls after its first variable (`[iter()]` for `v.iter().map(f)`);
    - `T::f(x)`, `Self::f(x)` and `f(x)` are calls with the qualifier as the receiver; a call of an upper-case name (`Meters(1.0)`, `Some(x)`) and a struct expression (`Point { x, y: 0 }`) are creations;
    - `name!(…)` is a call named with the `!`;
    - names are variables, `a.b.c` and `self.x` are field accesses, `self` is the this-expression and `None` the null literal;
    - operators, casts, `?` (postfix), `&`/`*`/`!`/`-` (prefix), indexing, tuples, literals and closures (`LambdaExpressionObject`) are collected as for Java;
    - patterns declare variables and are not variables themselves; items declared in a body are not visited.
  - `RustOperationBody`:
    - blocks are `BLOCK`s;
    - `let` is a `VARIABLE_DECLARATION_STATEMENT` declaring the bindings of its pattern; a single binding has the `let`'s type, or `Inferred`, and the initializer;
    - `if`, `if let` and let chains are `IF_STATEMENT`s, and an `else if` is nested; the bindings of the let expressions are declared for the then branch;
    - `match` is a `WHEN_STATEMENT` with a `WHEN_ENTRY` per arm, whose conditions are the pattern and the guard, and whose expression is a non-block body; the arm's bindings are declared by the entry;
    - `while`, `while let` and `loop` are `WHILE_STATEMENT`s, and `for` is an `ENHANCED_FOR_STATEMENT` declaring its pattern's bindings; labels are `LABELED_STATEMENT`s;
    - `return`, `break` and `continue` are their statements; the tail expression is an `EXPRESSION_STATEMENT` (D5), and a body that is only an expression other than an `if`, `match`, block or loop is the function's `FUNCTION_INITIALIZER_EXPRESSION` instead of a body, as for Kotlin; the tail of a function body with statements is the function's default expression with its body. The tail of an inner block is the `tailExpression` of its composite (`BLOCK_TAIL_EXPRESSION`), and since 2026-12-27 Kotlin's branch blocks used as values have the same representation. The tails of two mapped blocks are mapped to each other only when they have a word, a literal or a renamed variable in common;
    - an `if`, `match`, loop or block that initializes a `let`, is returned or assigned is a composite before its statement, as for Kotlin, and so is a block with statements given as an argument of a call (`register({ let jobs = state.jobs.clone(); Box::new(…) })`), except in a function or closure whose body is only that call. The same holds when a `?` follows (`let output = match call { … }?;`): the composite is that of the expression without the `?`, and the `?` stays in the text of the statement or tail;
    - D6: the scope of a `let` binding ends with the next `let` of the same name in the block, and that `let` removes it from the active declarations;
    - `let … else { … }`: the declaration, then the else block.
  - New language-neutral constructors: `StatementObject` from a location, text and `ExpressionElements`; `CompositeStatementObject` from a location; `LeafExpression`, `ObjectCreation` and `OperationInvocation` from parser-located parts; `LambdaExpressionObject` for Rust closures.
  - `OperationInvocation.matchesOperation`: `Self::f(…)` calls the associated function `f` of the caller's type (Rust only).
  - Function bodies and `const`/`static` initializers are in the model; an operation holds the comments inside it.
  - Corpus (2,436 files): no failures; 6 s for the whole model, against 1.4 s for declarations only. 39,243 functions with a block: 13,865 expression functions and 25,378 bodies. In the bodies: 41,380 `let` statements, 63,915 expression statements, 4,077 returns, 10,867 `if`s, 5,785 `match`es (19,490 arms), 3,341 loops, 215,330 calls, 34,043 macro calls, 32,616 creations, 12,358 closures.
  - Detected in tests (`RustFileProcessorTest.methodBodyRefactorings`): Rename Method, Rename Variable, Rename Attribute, Add Parameter, Extract Variable, Inline Variable, Extract Method (called as `self.f(…)` or `Self::f(…)`, with a `return` or an expression function), Inline Method, Extract And Move Method (to a free function).
  - Rejected: ending the text of a tail statement with `;`, which also detected the extraction of an expression function, but gave the tail `x` and the statement `x;` the same text.
  - Items in bodies (user, 2026-12-19), with the infrastructure of Python and TypeScript (`addNestedOperation`, `addNestedClass`): a `fn` is a nested operation of the function or closure declaring it, of the class named after that function as for Python (`geo.shapes.__module__.summarize`); a `struct`, `union`, `enum` or `trait` is a nested class, named as a type of the module and not in the model's class list; an `impl` of such a type in the same block is folded into it. `RustOperationBody` hands the items of each block to `RustFileProcessor` (`RustItems`) before its statements. Corpus: 381 nested functions (10 more nested in them), 783 nested classes with 364 methods; the other 37 of the 792 nested `fn`s are in macro calls (step 6). Kotlin does not model local functions and classes: they are one expression statement.
  - Detected in tests (`nestedItems`): Rename Method of a nested function and of a method of a nested struct, Rename Variable in a nested function, Rename Attribute and Rename Class of a nested struct, Move Method of a nested function to the module.
  - Open:
    - ~~the impls of other types in a body, and `type` items in bodies.~~ Done (2026-12-27): an impl of a type declared outside the body is an impl of the module, folded into its type as one outside a body, and a type alias is an alias of its function, as for TypeScript. In the 916 Rust files of the cached commits all 42 impls in bodies are of a type declared in the same block, and there are 4 type aliases. Not modelled: `macro_rules!`, `mod` and `extern` blocks in bodies. ~~`use` items in bodies.~~ Done (2026-12-27): they are the nested imports of the function, or of the function owning the closure, as for Python and C++, and the items declared in the same block are resolved with them before the imports of the module; ~~`const` and `static` items in bodies.~~ Done (2026-12-27): they are local variables (`VARIABLE_DECLARATION_STATEMENT`), final unless `static mut`, and `const _` declares none. As for a `let`, the scope starts at the declaration, so a use before it is not in its scope;
    - ~~`matches!` patterns as arguments.~~ Done (2026-12-27): an expression and a pattern that is not an expression too are parsed as a `match`, i.e., `matches!(x, Some(n) if n > 1)` has the arguments `x`, `Some(n)` and `n > 1`. In the 916 Rust files of the cached commits, all 64 `matches!` and 194 `assert_matches!` without arguments have them now.
    - ~~the inline snapshots `@"…"` of insta's macros.~~ Done (2026-12-27): the `@` before a string is skipped when the arguments are parsed, so that `uv_snapshot!(filters, command, @"…")` has three arguments, and stays in the text of the call. Of the 37,703 macro calls in bodies of the cached commits, 1,307 (3.5%) are still without arguments, against 6,958 before: 561 `with_settings!` (blocks of statements), about 580 with key and value pairs or rows (`record!`, `json!`, `test_value!`, `test_table!`), and tracing fields, `select!`, `quote!` and others;
    - ~~the blocks given to macros.~~ Done (user, 2026-12-27): a block in braces that holds statements is a lambda without parameters, as an `async` block and as the trailing lambda of Kotlin's `withLock(lock) { … }`, since the macro decides when and how often it runs. It can be an argument, as in `with_settings!({ filters => f }, { check(a); })`, whose other arguments are expressions or stay token trees, or the whole content of the braces, as in `allow_duplicates! { check(a); }`. It was preferred to a composite like `unsafe {`, because it also covers a macro used as a value or an argument, and the call keeps its name and arguments; the drawback is that a `return` or `?` in the block looks like one of a lambda, as in Kotlin's inline functions. No macro names are used: `json!({"a": 1})` and `record!{ "a" => 1 }` do not parse as statements. In the cached commits, 722 of the 37,703 macro calls in bodies (1.9%) are still without arguments, against 1,307;
    - ~~the arms of `select!`.~~ Done (2026-12-27): `tokio::select! { Some(event) = queue.next(), if ready => { … } }` and `crossbeam_channel::select! { recv(queue) -> event => … }` are a `WHEN_STATEMENT` with the name of the macro as its subject and a `WHEN_ENTRY` per arm, in the same positions as a `match`. The conditions of an entry are its pattern, operation and precondition in their order, and the bindings of the pattern are declared by the entry; `else` has no conditions. The arms are recognized by their shape, a pattern and an operation before the `=>`, so the key and value pairs of `record!{ "a" => 1 }` and the configurations of `cfg_select!` are not arms. All 44 calls of the cached commits have arms. Not modelled: `biased;`. `cfg_select!` (22 calls) is done with the `#[cfg]` variants (D9, step 6);
    - Known limits: `macro_rules!`, `mod` and `extern` blocks in bodies are not modelled, and about 580 macro calls with key and value pairs or rows (`record!`, `json!`, `test_table!`) are matched as whole statements;
    - ~~a body with statements that becomes only its tail expression (`let doubled = x * 2; doubled` → `x * 2`) maps nothing, as for Kotlin's block body → `= x * 2`, in the shared mapper branch of an expression function and a body.~~ Done (2026-12-27): when the value of a body or a block is a variable, it is mapped to the initializer of the variable, if the variable is not changed after its declaration, and Inline Variable or Extract Variable is reported. The rule is shared by all languages (`valueReplacedWithInitializer`), i.e., also for a Java lambda body `{ int r = y * 2; return r; }` → `y * 2`;
    - ~~the `unsafe`, `const` and `try` modifiers of inner blocks are not in the model (`BLOCK` prints `{`).~~ Done (user, 2026-12-20): an `unsafe` block is an `UNSAFE_STATEMENT` (`unsafe {`), as C#'s, a `const` block a `CONST_STATEMENT` (`const {`), and a `try` block a `TRY_STATEMENT` (`try`, a `TryStatementObject` without catch clauses); their statements are their children and their tails their own tail expressions, as for a `BLOCK`. Corpus: 733 of the 50,596 `BLOCK` composites of function bodies are of these kinds; the statements are the same. A closure whose body is such a block keeps it as its `BLOCK` body. ~~Left: an `unsafe {` that becomes a plain `{` (or the reverse) is mapped when it holds a composite, but not when it holds only statements, which all map; C#'s `unsafe {` has the same gap.~~ Fixed for both languages (2026-12-27): the body of every block with braces ends with its closing brace, and blocks of different kinds are mapped when all their statements are (`CodeElementType.isBlockWithBraces()`);
    - ~~`async` and `gen` blocks are `BLOCK`s, and their bodies are not in the model in call arguments (`spawn(async move { … })`).~~ Done (user, 2026-12-20): an `async` or `gen` block is a lambda without parameters in every position, since its body runs only when the future or iterator it makes is polled, as a closure's runs when it is called; its block is the lambda's body, and a block that is only a tail is the lambda's expression, as for closures. In statement, `let`, return and match-arm position it is in the lambdas of its statement, as a closure is, instead of a `BLOCK` composite. Corpus: 15,421 lambdas against 14,190, 4,028 with a body against 3,111, and 12,646 statements in lambda bodies against 10,702; 75 `BLOCK`s and their 129 statements of function bodies are now in the lambdas. A Rename Variable inside `spawn(async move { … })` was missed and is detected;
    - ~~a labeled block initializing a `let` has no `LABELED_STATEMENT` composite, unlike one in statement position.~~ Fixed: a labeled block or loop that initializes a `let`, is returned, broken with or assigned, or is the block of a match arm, is in a `LABELED_STATEMENT` as in statement position. Corpus: 40 of the 44 labels in function bodies (outside closures and macro calls) have one, against 30 before; the other 4 are in blocks inside call arguments (`Ok(match r { … => 'b: { … } })`), where no block is a composite;
    - ~~`RustFlattener` prints `break 'search *v` as `break 'search*v`.~~ Fixed with the other spacing gaps that a corpus probe found: it flattens every expression, statement, pattern and type of the corpus, and compares the result with the source, whose whitespace is collapsed. 2,101 of 1,045,597 single-line nodes differed and 16 differ now; each of the 16 is source that is not rustfmt'ed (`["a","b"]`, `index* size`). The fixes:
      - a space after a lifetime or label (`&'a [u8]`, `&'a &'b T`) and between a keyword and a bracket (`&mut [u8]`, `let [a, b]`);
      - a space around the `|` of or-patterns and the `@` of bindings, and before a keyword after `>` or `?` (`f()? as u64`, `f()? else`);
      - no space in `for<'b>`, `use<'a>`, `impl<T>`, `macro_rules!`, `pub(crate)`, `use a::{b, c}` and `&{ … }`;
      - after `}`, a `(` or `[` that starts a match arm pattern;
      - a trailing comma before `>`;
      - the tokens of an unparsed token tree (`quote! { … }`, `info_span!("p", ?self)`) keep the source spacing, since rustfmt does not format them, except at line breaks inside brackets and before the `.` of a chain.

      `RustFlattenerTest` checks these cases. Left: clap's `arg!(-c --config <FILE> "help")` parses as expressions (`-c - -config < FILE > "help"`), since the parser accepts a comparison chain, which rustc rejects; this is a question of which macro arguments are modelled (D7), not of spacing.
    - ~~a closure without braces whose body is a composite, `|x| match x { … }`, has it only as its expression, without statements.~~ Fixed (user, 2026-12-22): a closure body without braces is modelled as the same body with braces, so an `if`, `match`, loop, labeled block or `return` is a statement of the closure's body. Kotlin's lambdas always have a block, so `{ x -> when(x) { … } }` has its composite too. Corpus (3,008 files): 697 closures have a body instead of an expression (656 with a `match`), and no statement is lost. A Rename Variable or Extract Method inside such a match was missed, and adding braces around it gave a false Extract Variable;
    - ~~a loop that is the value of a match arm, `A => loop { … }`, has no composite.~~ Fixed (user, 2026-12-22), as for an `if` or `match`;
    - ~~two same-named locals in sibling blocks both renamed give a third, spurious Rename Variable between them (no references); Java gives the same for the equivalent code, so it is in the shared rename analysis.~~ Fixed in the shared rename analysis: each old declaration is paired with the new declaration in the mappings that use it.
- [x] 4. AST diff wiring of `RustTreeGenerator`; model/tree alignment check (§5). Done 2026-12-28.
  - Done: the Rust node types in `Constants`, `.rs` as a supported file, WebDiff highlighting; the statement expressions (`if`, `match` without `;`), visibilities, attributes and comments are matched (ripgrep 6e527e92).
  - Done (2026-12-28): structs, enums, traits, `impl` blocks, `match`, macros and imports, and `RustDiffTest` with ripgrep 6e527e92 as its first case. The gaps were fixed in the model where the model lacked the element (user), so that the matchers pair what the model pairs:
    - `UMLImplBlock`: the `impl` blocks of a type, whose members stay folded into the type (D1); they are paired by self type and trait, and the `impl_item` nodes are mapped by these pairs. The `impl` blocks in function bodies have them too;
    - directives (`UMLPreprocessorStatement`), as in C++: `mod x;` is an INCLUDE, `macro_rules!` a DEFINE, `#[cfg]` of a `use`, `mod x;`, macro call or statement a CFG, and any other attribute there a PRAGMA (`#[allow(…)]`, `#[path = …]`). `cfg_rt! { … }` around items is also a CFG;
    - each name of a `use` tree is an import with its own location, instead of the location of the whole `use`; the lists around two names are paired from the outermost one, since `ast::Block` can become `ast::{self, Block}`;
    - macro calls at module level without items (`thread_local!`, `criterion_group!`) are statements of the module, in a `ModuleContainer`, as the module statements of Python;
    - a test macro with a closure (`rgtest!(name, |dir: Dir| { … })`) is mapped with its comments and attributes as the function it defines;
    - the attribute of a match arm is part of the arm.
  - The directives with equal conditions that are left after the pairing in the same scope are paired one to one, first those controlling the same code. Before, all of them could get the same directive of the new version (nushell 701dc77c: six `#[cfg(feature = "mcp")]` match arms moved to an extracted function). The rule is shared with C, C++ and C#.
  - A variable replaced with the variables destructured from its initializer, which were used as its members, is a Split Variable, and the reverse a Merge Variable, also when only the name of the call changes: `let envelope = read_frame(s)?;` → `let (token, request) = read_envelope(s)?;` (opencode 9b860751). The rule is in `ReplacementAlgorithm` and shared by all languages.
  - Deviations from tree-sitter-rust: see step 4 of the [parser spike](rust-parser-spike.md).
  - Check: for the 114 Rust commits of the sem-jiff dataset, the leaves on the lines that a line diff leaves unchanged should be mapped. 229,495 were not before these changes, 3,083 are not now; most of the rest are inside added, removed or moved code. The refactorings of these commits did not change, except for two new Split Variable in opencode 9b860751.
  - Model/tree alignment, checked by looking up every model `LocationInfo` of the 1,628 cached Rust files in the tree (3.6 M locations), and by logging the lookups that fail while the AST diffs of the 114 Rust commits are generated. Three kinds of elements had no node, and are fixed (2026-12-28):
    - a single variable of a `let`, `const` or `static` is located at the entire statement, as a Kotlin property, since `x = 1` of `let x = 1;` has no node. Its scope still starts from its name. The references of a renamed `let` were not matched before (`line` → `words` in nushell ac000bbb). `let_declaration` is also the `VARIABLE_DECLARATION_STATEMENT` of the AST diff;
    - the parameter of a closure is located with its type (`digits: &str`), as the parameter of a function;
    - a tuple field has a `field_declaration` node (`pub u8` of `struct A(pub u8)`).

    Left without a node, 32,118 locations: 20,088 inside attributes and 249 parts of `let` chains, which the matchers never look up; 11,706 doc comments of more than one line, which are matched line by line; and 75 others (modules starting with comments, bounds like `Copy + GetSpan`, types of a call like `io::Result::<()>::Err`).
  - Fixed (2026-12-28): two equal `signature: Signature {` lines of helix e42c1e7d `typed.rs` were swapped (L2922, L3073), because ties between identical candidates were decided by their position in the whole file. When both sides have the same number of identical subtrees, they are now matched in their order. `RustDiffTest` has this case and one each of uv, opencode and tokio.
- [x] 5. Commented-out and uncommented code (§7). Done 2026-12-29.
  - `RustFileProcessor.parseOperations` returns null when the parse has errors. A method with `self` parses without an `impl` around it, so commented-out methods need no retry in a wrapper type, unlike TypeScript, Kotlin and C#.
  - Tests: Rust cases in `TestCommentedCodeLanguages`: statements, documentation comments, a commented and uncommented statement, and a commented-out method that is not renamed to an added method with the same body.
  - Check: the 114 Rust commits of the sem-jiff dataset have no commented-out or uncommented statement, and their refactorings, statement mappings and AST diffs did not change. In helix [cec0cfda](https://github.com/helix-editor/helix/commit/cec0cfdaecdb9b3e7fdf3ae3bb3252ba3f2f2752), which uncomments a loop, its four statements are found (`document.rs` L663-L666 → R662-R665).
  - Left out: an expression without `;` at the end of a block (`// self.close()`) is not a statement in the model, so it is not paired with its comment; a statement commented out over more than one `//` line is not found, as in the other languages.
- [x] 6. Macros in the model, and `#[cfg]` variants (§8).
- [x] 7. Dataset + `TestRustDatasetRefactorings` + `RustDiffTest` (§9). Done 2026-12-29.
  - Dataset: the 114 Rust commits of the sem-jiff dataset, labelled for all refactoring types ([accuracy.md](accuracy.md#rust-benchmark)): 1,384 TP, 116 FP, 41 FN, precision 0.923. The missed refactorings other than extracted and inlined methods were not searched for.
  - `RustDiffTest`: 9 commits. The last two are tokio [5946c3f0](https://github.com/tokio-rs/tokio/commit/5946c3f03bb8552192c964884a66f85034c0e0f0) and [2598543b](https://github.com/tokio-rs/tokio/commit/2598543b8a68ecf687be896406f5fb506923de96), with `impl` blocks whose functions moved to another type.

## TL;DR

- **Parser and AST diff trees: done.** The parser spike's port parses the 2,436-file corpus with no errors in about 0.5 s. `RustTreeGenerator` matches tree-sitter-rust on 2,387 files; the other 49 are tree-sitter errors or misparses.
- **The model mostly fits.** Every Rust declaration has a model element with a precedent in another language:
  - struct → `isStruct`, trait → `isInterface`, union → `isUnion`, type alias → `UMLTypeAlias`, enum → `isEnum`;
  - free functions → module class (C++, Python), `pub(crate)` → `INTERNAL` (Kotlin), `#[cfg]` → `preprocessorBranch` (C++, C#);
  - `match` → `WHEN_*` (Kotlin), closures → lambdas, `let` patterns → destructuring declarations (Kotlin).
- **New modelling is needed in nine places.** The main ones:
  - D1: `impl` blocks, which hold all methods. They live apart from the type and can be in other files.
  - D3: enum variants that carry data.
  - D5: tail expressions as implicit returns. 25,728 of 40,032 function bodies end with one.
  - D6: `let` shadowing. 2,586 `let`s redeclare a name of the same block.
  - D7: macro calls. There are 35,722; `assert_eq!` alone has 6,544.
  - D8: `::` paths, which collide with the Java method-reference string of `Constants`.
- **Architecture (D10, decided):** a direct visitor over the syntax tree, as for Kotlin, TypeScript and C++. LangAST (as for Python and C#) would have shared the body processing, at the cost of a second tree and its builders.
- **Formatting:** `rustfmt` is applied almost everywhere, so a formatting change is usually a `rustfmt` version or config change. The flattener prints from tokens with a canonical spacing; whitespace, comments and trailing commas then vanish by construction.
- **Commented-out code:** the C# mechanism carries over:
  - a wrapper `fn` for statements;
  - the file level, then a wrapper `impl`, for items;
  - `///`, `//!`, `/** */` and `/*! */` are documentation, never code.
- **Benchmarks:** no Rust refactoring oracle or detector is known (§9). rust-analyzer's `ide-assists` tests give about 2,500 before/after pairs, among them Extract Function (144), Extract Variable (102), Inline Call (40) and Inline Local Variable (39). They test the detector on known refactorings; a real-commit dataset is still needed for precision.

## 1. Parser (done in the parser spike)

Measured in the parser spike (warm JVM, best of 6 runs):

| | Corpus (2,436 files: ripgrep, serde, tokio, clap, rust-analyzer) |
|---|---|
| Parse (lexing included) | about 490 ms, no errors, every tree gives back its file |
| `RustTreeGenerator` on top | about 800 ms |
| tree-sitter-rust (for comparison) | 1.7 s, 23 files with errors, 26 more misparsed |
| `macro_rules!` | 479 definitions, 1,078 rules, no errors; 3,004 same-file calls expand without `mbe` errors |

The syntax tree is lossless: whitespace, comments and doc comments are tokens of the tree, and offsets are UTF-16. The model therefore needs no separate comment channel: comments are tokens (§6, §7).

## 2. Trees for the AST diff (done in the parser spike)

`RustTreeGenerator` (in `org.refactoringminer.astDiff.utils`) gives the tree that GumTree's tree-sitter generator would give for tree-sitter-rust v0.24.2, with the `rust` rules of `rules.yml`:
- keywords and punctuation are leaves;
- `string_literal`, `scoped_identifier` and `visibility_modifier` are flattened.

It is wired into the AST diff in step 4 (§5), which made some deviations from the tree-sitter shape.

## 3. Is the RefactoringMiner model sufficient?

Mostly yes. The counts in the table are from the corpus (`scripts/rust/RustModelCorpusStats.java`, see Reproduction).

| Rust | Count | Model element | Precedent |
|---|---|---|---|
| `struct S { a: T }` | 2,939 | `UMLClass` `isStruct`, fields as `UMLAttribute` | C++, C# structs |
| tuple struct `struct M(f64);` | 460 | `UMLClass` `isStruct` + `isRecord`, components named `0`, `1`, … | Java records, C# positional records |
| unit struct `struct U;` | 335 | `UMLClass` `isStruct`, no members | C++ empty struct |
| `enum` | 1,391 | `UMLClass` `isEnum`, variants as `UMLEnumConstant` | Java enums; data-carrying variants are D3 |
| `union` | 4 | `UMLClass` `isUnion` | C++ |
| `trait` | 330 | `UMLClass` `isInterface`; supertraits `T: A + B` as realizations | Java interfaces |
| trait method with a body | (most of 774 trait fns) | `UMLOperation` `isDefault` | Java default methods |
| trait method without a body | 488 | abstract `UMLOperation` | Java interface methods |
| `impl T { … }` (inherent) | 2,503 | operations of `T`'s class (D1) | C++ out-of-class definitions, C# partial types |
| `impl Trait for T` | 6,016 | `T` realizes `Trait` (D1) | Java `implements` |
| method with `self`, `&self`, `&mut self` | 16,660 + 679 | non-static `UMLOperation`; the `self` kind as a modifier (D2) | Python `self`, C++ `const` methods |
| associated function (no `self`) | 3,871 + 95 | static `UMLOperation` | Java static methods |
| `fn new() -> Self` | (convention) | static method, not a constructor (D2) | — |
| free function | 18,819 | operation of the module class | C++, Python, Kotlin top-level functions |
| nested `fn` inside a body | 399 | nested operation | Python, Kotlin, C# local functions |
| `extern { fn f(); }` | 18 | operation without a body | C++ declarations |
| `const` | 1,192 | `UMLAttribute` `isStatic` + `isFinal` (in a module, impl or trait); in a body, a local | Java `static final` |
| `static`, `static mut` | 271 | `UMLAttribute` `isStatic`, `isFinal` unless `mut` | Java static fields |
| `type A = B;` | 339 module + 8 block | `UMLTypeAlias` | TS, C++, Kotlin (B-075 decision) |
| associated type `type Item;` / `type Item = X;` | 126 trait + 1,196 impl | `UMLTypeAlias` in the class's `typeAliasList` | C++ member `using` |
| `mod m;` (file module) / `mod m { … }` (inline) | 1,471 / 814 | package segment `m` (D4) | Python modules, C# namespaces |
| `use a::b::{c, d as e, f::*};` | 12,378 uses, 30,229 leaves, 6,728 groups | one `UMLImport` per leaf; `as` is the alias, `*` is `isOnDemand` | Python, TS aliases, Java `.*` |
| `pub use` (re-export) | 634 | `UMLImport` + export | TS `NAMED_EXPORT` |
| `extern crate x;` | 67 | `UMLImport` | — |
| `pub` | 12,917 | `PUBLIC` | all |
| no visibility | — | `PRIVATE` (visible in the module and its children) | — |
| `pub(crate)` | 5,377 | `INTERNAL` | Kotlin `internal`, C# `internal` |
| `pub(super)`, `pub(in path)`, `pub(self)` | 903, 45, 4 | `PACKAGE`, `PACKAGE`, `PRIVATE` (D2) | Java package-private |
| generics, lifetimes, `where` clauses | — | `UMLTypeParameter` with bounds; `where` bounds merged into the parameter's bounds | Java, Kotlin, C# |
| `#[attr]`, `#[derive(A, B)]` | 3,591 derives | `UMLAnnotation` | Java annotations, Python decorators |
| `#[test]`, `#[tokio::test]`, `#[cfg(test)] mod tests` | 12,943 test fns | test methods; the module as a test class | JUnit `@Test` |
| `#[cfg(…)]` items | 1,388 fns, 56 same-name groups | `preprocessorBranch` variants (D9) | C++ `#if` (#1218), C# step 7 |
| `///`, `//!`, `/** */`, `/*! */` | — | `UMLJavadoc` of the item; `//!` of the module | C# `///`, KDoc |
| `let x = e;` / `let (a, b) = e;` | 48,555 / 4,891 destructuring | `VARIABLE_DECLARATION_STATEMENT` / destructuring declaration | Java / Kotlin `val (a, b)` |
| `let … else { … }` | 1,017 | declaration with a composite else block (§4.3) | Kotlin `?: return` |
| `if`, `if let`, `while let`, let chains | 13,160 if, 4,921 `let` conditions | `IF_STATEMENT`/`WHILE_STATEMENT`; pattern variables as declarations scoped to the branch | C# `is` patterns, Java 16 patterns |
| `match` | 7,514 | `WHEN_STATEMENT` / `WHEN_ENTRY` with guards | Kotlin `when`, Python `match` |
| `loop`, `while`, `for x in it` | 376, 598, 3,055 | `WHILE_STATEMENT` (no condition), `WHILE_STATEMENT`, `ENHANCED_FOR_STATEMENT` | Java |
| `'a: loop`, `break 'a v`, `continue 'a` | — | `LABELED_STATEMENT`, `BREAK_STATEMENT` with a label and a value | Java labels |
| closures `\|x\| x + 1`, `move \|\| { … }` | 12,541 | `LambdaExpressionObject` | Java lambdas |
| `return e` | 5,533 | `RETURN_STATEMENT` | all |
| tail expression | 25,728 bodies | `EXPRESSION_STATEMENT` (D5, decided) | — |
| `e?` | 8,469 | postfix operator in the expression text; no element (D5) | Kotlin `!!` |
| `async fn`, `.await`, `async { }` | — | `async` modifier; await expressions | TS, C# |
| `unsafe { }`, `const { }`, labeled blocks | — | `BLOCK` | C# `unsafe` blocks |
| `S { a, b: 1, ..base }` | 9,125 | `CLASS_INSTANCE_CREATION` with initializer members | C# object initializers |
| `a.b(c)`, `T::f(x)`, `f(x)` | 139,190 / 79,560 | `METHOD_INVOCATION` (receiver `a`, `T`, none) | Java |
| `x as T`, `&x`, `&mut x`, `*x`, ranges `a..b` | — | cast, prefix operators, infix range | C#, C++ |
| tuples, arrays `[0; n]`, slices `&a[1..]` | — | `TUPLE_LITERAL`, array creation, index access | Python, TS |
| `macro_rules!` definitions | 479 + 22 (macro 2.0) | not modelled at first (D7) | C++ `#define` (not modelled) |
| macro calls | 35,722 (32,569 in bodies, 2,499 item position) | D7 | C++ status macros (`CppStatusMacros`) |

### 3.1 Gaps without a precedent (decisions)

**D1. `impl` blocks.** A Rust type is declared in one place (`struct`, `enum`, `trait`), and its methods live in any number of `impl` blocks. These can be anywhere in the crate, in other files too (the orphan rule only ties a trait impl to the crate of the type or the trait).

In the corpus:
- 2,179 of 2,503 inherent impls (87%) are in the file of their type;
- 4,928 of 6,016 trait impls (82%) are in the file of their type.

The name of a method is not unique within its type: in 805 cases, a method name repeats across the impl blocks of one self type in one file. The usual example is `fmt` in both `impl Display` and `impl Debug`.

Options:
- (a) Fold the impl into the type's `UMLClass` when the type is in the same file. Otherwise, use a linked part: one `UMLClass` per file, named after the type and linked to it, as decided for C# partial types (C# step 7). A method moved between files is then a Move Method, as for C# parts.
- (b) C++ style: operations of the module class named `T::f`, resolved to the type for Pull Up/Push Down by `UMLModelDiff.declaringClassName` (45a94d312e).
- (c) A `UMLClass` per impl block, named `impl Display for S`. Moving a method between two impls of one type would then be a Move Method, which is wrong: it is the same type.

Decided 2026-12-19 (user): (a). For trait methods, the trait has to enter the identity of the operation: the signature `fmt(…)` is printed as `Display::fmt(…)`, much as C++ prints a qualified name. Otherwise the two `fmt` methods are ambiguous. A blanket impl (`impl<T: X> Y for T`) has no class; its methods go to the module class with the impl's header as their qualifier.

**D2. Methods and visibility.** Decided 2026-12-19 (user): as below.
- The `self` kind (`self`, `&self`, `&mut self`, `self: Box<Self>`) is a modifier. Changing it is not a refactoring type today; Change Parameter Type would be wrong.
- `new` is not a constructor: Rust has no constructors, and treating `new` as one would turn a rename `new` → `with_capacity` into something other than a Rename Method.
- `pub(super)` and `pub(in path)` map to `PACKAGE`. A change between them stays invisible, as `protected internal` vs `private protected` does in C#.

**D3. Enum variants with data.** In the corpus, 2,676 variants are unit variants, 1,784 are tuple variants `A(T, U)` and 604 are record variants `B { x: T }`. Options:
- (a) Every variant is a `UMLEnumConstant`; the fields of a variant are its arguments as types (`A(T, U)`), so a field change is a change of the constant.
- (b) A data-carrying variant is a nested class `E.B` with attributes, as Kotlin sealed subclasses are. Then Extract Class (rust-analyzer's `extract_struct_from_enum_variant`) and field renames are detectable.

Decided 2026-12-19 (user): (b) for record variants and (a) for unit and tuple variants.

**D4. Modules and packages.** A file is a module, and its path follows the file path:
- `src/lib.rs` is the crate root, and `src/main.rs` the root of the default binary;
- `src/a/b.rs` and `src/a/b/mod.rs` are `crate::a::b`.

Proposal:
- The package of a file is its module path with `.` separators, prefixed by the crate name (the folder of `Cargo.toml`). `FilePathResolver` resolves these paths, as it does for Java packages. Decided 2026-12-19; implemented by `RustModulePath` (step 1), where `src/main.rs` is the module `main`.
- An inline `mod m { … }` adds the segment `m`.
- Free items go to a module class per (file, module), so `#[cfg(test)] mod tests { … }` is its own module class, marked as a test class.
- A `#[path = "…"]` attribute overrides the path; it is rare and can be ignored at first.
- `move_module_to_file` (`mod m { … }` → `m.rs`) then keeps the package, so its items are not reported as moved. A Move Class between files would be noise.

**D5. Tail expressions and `?`.** 25,728 of the 40,032 bodies with a block end with a tail expression: 21,378 plain ones and 4,350 `if`/`match`/block/`loop` ones. Only 8 end with `return …;`.

Options:
- (a) The tail expression is a `RETURN_STATEMENT` whose text has no `return` keyword. Extract Method's return analysis and `return e;` ↔ `e` (clippy's `needless_return`) then work without new rules.
- (b) A new element.

Recommendation: (a). A composite tail (`if`/`match`) is the composite itself, as Kotlin's `return if (…)` is processed as the `if`; its branch tails are returns in turn.

Decided 2026-12-19 (user): the tail expression is an `EXPRESSION_STATEMENT`, not a return. Refined the same day (user): a body that is only an expression is the function's expression, as for a Kotlin `fun f() = e` (13,865 of the 39,243 functions with a body in the corpus).

`?` stays in the expression text. Extract Method has to treat an extracted `?` like a thrown exception: the extracted function returns `Result`.

**D6. `let` shadowing.** 2,586 `let`s redeclare a name of an earlier `let` in the same block (`let x = x.trim();`). The model has never needed this: Java and C# forbid it, and Kotlin warns. The scope of a variable declaration ends at the next declaration of the same name. Decided 2026-12-19 (user): the scope ends with the next `let` of the same name in the same block. Without this, a reference after the second `let` binds to both declarations, which upsets Rename Variable and Extract/Inline Variable.

**D7. Macros.** Decided 2026-12-19 (user): as proposed below.
- In bodies (32,569 calls), a macro call is a `METHOD_INVOCATION` named with the `!` (`assert_eq!`, `vec!`, `format!`, `println!`). If its token tree parses as a comma-separated expression list, the arguments are expressions. That holds for the top macros: `assert_eq`, `assert`, `vec`, `format`, `matches`, `write`, `panic`. Otherwise the call is one token expression, as `LangTokenExpression` is for C#. Not expanding keeps statements as the developer wrote them, as `CppStatusMacros` does for `TF_RET_CHECK`.
  - `assert!`, `assert_eq!`, `assert_ne!`, `debug_assert*!` and `#[should_panic]` are the assertions for test detection.
- In item position (2,499 calls), a macro can generate items (impls, functions, types). In the corpus:
  - 1,459 call a `macro_rules!` of the same file and 840 one of the same repository, which is 92% resolvable by name;
  - 200 call an external macro, such as `pin_project!` or `criterion_group!`.

  Proposal: expand the resolvable ones with `mbe` and add the generated items to the model. They are located at the macro call and marked as generated, so that an edit of the macro body is not reported as a change of every generated item.

  Changed 2026-12-27 (user): the calls are not expanded; the code written in the call is read instead. RefactoringMiner sees only the files a commit changes: in 943 changed files of the cached commits, 515 of the 922 item-position calls have their macro in the same file, none in another changed file, and 407 have no definition available. Of the 19 calls that were added or changed, 13 have the real code in the call (9 `rgtest!(name, |dir, cmd| { … })` tests of ripgrep and 4 tokio wrappers such as `cfg_net_unix! { mod async_fd; … }`), and the only 3 that could be expanded are `assert_value!` compile-time checks. Unlike in C++, where macros are replaced before parsing and an unknown one can break the code around it, a Rust macro call is part of the grammar. The functions that a macro generates stay out of the model; the expansion of the macros of the same file could be added later with the ported `mbe`.
- `macro_rules!` definitions are not modelled at first; Rename Macro or Move Macro could be added later (a macro as an operation whose rules are its body).

**D8. `Constants` collisions.** `Constants.METHOD_REFERENCE` is `::`, which in Rust is a path separator (`Vec::new`, `std::mem::take`). RM's string heuristics would read every path as a method reference. `RUST` needs a `METHOD_REFERENCE` that never occurs (or the checks guarded by language), as Python has `::` with no meaning.

Decided 2026-12-19 (user): the statement strings keep the Rust syntax, and `METHOD_REFERENCE` and `LAMBDA_ARROW` are values that never occur.

The other values:
- `LAMBDA_ARROW` has no Rust equivalent; closures start with `|`.
- `NULL` is `None`; `THIS` is `self`; `THIS_DOT` is `self.`.
- `if` is an expression, so there is no ternary operator. An `if` given as an argument, whose branches are only values, is modeled as a ternary (`f(if c { a } else { b })` as `f(c ? a : b)`), and an `if` in statement position or initializing a `let` stays a composite (2026-12-29).

**D9. `#[cfg]` variants.** 1,388 functions have a `#[cfg(…)]`; in 56 groups, functions of the same name coexist in one item list (`#[cfg(unix)] fn f` / `#[cfg(windows)] fn f`). These are the C++ `#if` variants of #1218. The `preprocessorBranch` of an item is its `cfg` predicate, so the variants are told apart and pair by predicate. `#[cfg_attr(…)]` (492) is an attribute.

Unlike C++ and C#, no code is inactive: rust-analyzer parses every `cfg` branch, so the model sees all variants without re-parsing.

### 3.2 Modelling principle

Follow the Java model where Rust has the same construct. Use Kotlin's choices for expression-oriented code (`when`, expression bodies, destructuring, extension-like receivers), because Rust, like Kotlin, makes `if`, `match` and blocks expressions.

Concretely:
- statements end with `;\n` in the flattened text, as in Java, C# and C++, since Rust statements end with `;`;
- tail expressions are expression statements (D5);
- Java `CodeElementType`s are reused wherever the construct is the same;
- no new element type is added where an existing one carries the same meaning.

## 4. Model building

### 4.1 Architecture (decision D10)

There are two options. Both read `RustSyntaxNode`, and both need the typed accessors and the `LocationInfo` constructor below.

- **(a) Direct, as for Kotlin, TypeScript and C++:**
  - `RustFileProcessor` (declarations, in `gr.uom.java.xmi`);
  - `RustOperationBody` (statements, in `gr.uom.java.xmi.decomposition`);
  - `RustVisitor` (expressions: calls, variables, creations, lambdas, literals);
  - `RustFlattener` (statement strings).

  Each language carries its own OperationBody and visitor: Kotlin, TypeScript and C++ have 580 to 750 lines of OperationBody and 630 to 700 lines of visitor each.
- **(b) LangAST, as for Python and C#:** builders from `RustSyntaxNode` to Lang nodes, a `RustModelAdapter`, a `RustLangVisitor` and a flattener for Lang nodes.
  - The statement processing (`LangOperationBody`) is shared.
  - Since the `LangVisitor` redesign, the base visitor reads nodes with Java semantics, and a language overrides only where it differs. `CSharpLangVisitor` is one rule: `this` and `base` are this-references. A `RustLangVisitor` would add `self`, `let` shadowing (D6) and the tail returns (D5).
  - The costs:
    - LangAST is a second tree, built by per-language builders; C# has three builders, for declarations, statements and expressions.
    - Rust needs Lang nodes for `impl`, `match` arms with patterns, `let … else`, tail expressions and macro calls. Following the redesign, nodes only one language builds should be classes of their own, not fields on shared nodes.

Decided 2026-12-19 (user): (a). It keeps the typed rust-analyzer tree as the only tree; (b) would have shared the body processing with Python and C#.

§4.2 to §4.5 use the class names of (a). With (b), the same content goes into the builders and `RustLangVisitor`.

Typed accessors: rust-analyzer's `syntax/src/ast/generated/nodes.rs` (generated from `rust.ungram`) defines typed wrappers, e.g. `Fn::name()`, `Fn::param_list()`, `Impl::self_ty()`, `Impl::trait_()`. Generate a Java subset of them with a script next to `scripts/rust/generate_syntax_kind.py`, rather than hand-writing child lookups. The grammar spells out which children are fields, e.g. `Impl::trait_` vs `Impl::self_ty`, which are both `Type` children told apart by the `for` keyword.

`LocationInfo` needs a constructor from a `RustSyntaxNode`: UTF-16 offset and length, line and column. The ranges must equal those of `RustTreeGenerator`'s nodes for the element (§5).

### 4.2 Declarations

`RustFileProcessor`:
- the module class per (file, inline module) (D4);
- structs, enums, unions, traits as `UMLClass` (§3);
- impl blocks folded into their type (D1), with trait impls adding realizations;
- fields, tuple fields, consts, statics as attributes; associated types and type aliases as `UMLTypeAlias`;
- functions and methods with parameters (patterns as names: `(a, b): (u8, u8)` is a destructured parameter, `_` keeps the name `_`), return types, generics and bounds, `where` clauses, `async`/`const`/`unsafe`/`extern "C"` modifiers, `self` kind (D2);
- `use` trees flattened to one import per leaf, with `self` in a group (`use a::{self, b}`) as `a`;
- attributes and derives as annotations; doc comments as the `UMLJavadoc`;
- test detection: `#[test]`, any attribute path ending in `::test` (`tokio::test`), and `#[cfg(test)]` modules;
- `#[cfg]` predicates as `preprocessorBranch` (D9);
- the items written in item-position macro calls (D7, step 6).

### 4.3 Statements

`RustOperationBody` maps statements to the Java elements:
- `let` with a simple pattern → `VARIABLE_DECLARATION_STATEMENT`; with a tuple, struct or slice pattern → a destructuring declaration (Kotlin); `let … else { … }` → a composite holding the declaration and the else block, where the declared variables are in scope after the statement and not in the else block;
- expression statements → `EXPRESSION_STATEMENT`; a block-like expression used as a statement (`if`, `match`, `loop`, `while`, `for`, `unsafe { }`, a block) → its composite;
- `if`/`else if`/`else`, `if let`, let chains (`if let Some(x) = a && x > 0`) → `IF_STATEMENT`, with the pattern variables declared for the then-branch;
- `match` → `WHEN_STATEMENT`, arms → `WHEN_ENTRY` with the pattern (and guard) as the condition, and the arm body as statements; an arm `p => e,` holds `e` as one statement;
- `while`, `while let` → `WHILE_STATEMENT`; `loop` → `WHILE_STATEMENT` with no condition; `for p in e` → `ENHANCED_FOR_STATEMENT` (with destructuring);
- labels → `LABELED_STATEMENT`; `break 'a v` → `BREAK_STATEMENT` with its value; `continue` → `CONTINUE_STATEMENT`;
- `return` → `RETURN_STATEMENT`; tail expressions → `EXPRESSION_STATEMENT` (D5);
- nested `fn`, `struct`, `use` and `const` in a body → nested operations, classes, imports and locals;
- macro calls as statements → `EXPRESSION_STATEMENT` of the call (D7).

Variable scopes: a `let` lives until the end of its block or until the next `let` of the same name (D6). A closure's parameters belong to the closure.

### 4.4 Expressions

`RustVisitor` collects, as the Java visitor does:
- calls: `a.f(x)` (receiver `a`), `T::f(x)` and `Self::f(x)` (receiver `T`, i.e., static calls), `f(x)`, `a.b.c()`. Method chains become nested invocations. A turbofish `f::<T>(x)` keeps its type arguments.
- macro calls (D7).
- creations: `S { … }`, `S(…)` for tuple structs and tuple variants (syntactically a call; told apart by the name being a known struct or variant of the model, or else left a call), `vec![…]` and `[…]` as array creations.
- variables (`self.x` as a field access of `self`, as `this.x` in Java), literals, `as` casts, `&`/`&mut`/`*` prefixes, `?` postfixes, ranges, index accesses, tuple and field accesses `t.0`, closures (with their bodies as lambda bodies), `async` blocks and `.await`.

### 4.5 Patterns

Patterns declare variables:
- in `let`, `if let`, `while let`, `match` arms, `for` loops, closure and function parameters;
- forms: `Some(x)`, `S { a, b: c, .. }`, `(a, b)`, `[first, rest @ ..]`, `x @ 1..=5`, `ref x`, `ref mut x`, `mut x`, or-patterns.

Each binding is a `VariableDeclaration` scoped to the arm or branch. Kotlin's destructuring and C#'s pattern variables are the precedents. The pattern text is the condition of a `WHEN_ENTRY`.

### 4.6 Infrastructure

- `PathFileUtils`: `.rs` as a supported extension; `getLang` returns `Constants.RUST`.
- `UMLModelASTReader`: dispatch `.rs` files to `RustFileProcessor`; build the `RustTreeGenerator` tree when `astDiff` is set.
- `Constants.RUST`: `";\n"`, `"return "`, `"return;\n"`, `"return true;\n"`, `"return false;\n"`, `"return None;\n"`, `"return self;\n"`, `" = "`, `"break;\n"`, `"continue;\n"`, the lambda arrow and method reference strings of D8, `"self"`, `"self."`, `" && "`, `" || "`, `"!"`, `"None"`, `"true"`, `"false"`.
- `FilePathResolver`: module paths (D4).
- Edition: the parser needs an edition. It comes from the nearest `Cargo.toml` (`edition = "2021"`); the default is 2021. The edition decides keywords (`async`, `dyn`, `gen`, `try`), which are rarely ambiguous in practice.
- Memory: rust-analyzer's tree keeps every token. The model must not hold the tree after building, like the other file processors (#1220).

## 5. AST diff

`RustTreeGenerator` exists (§2). Step 4 wires it as C# step 5 did:
- `RustFileProcessor` builds the tree when `astDiff` is set.
- `Constants` gets Rust branches for the tree types of:
  - types (`struct_item`, `enum_item`, `union_item`, `trait_item`, `impl_item`, `mod_item`);
  - methods (`function_item`, `function_signature_item`, closures);
  - declarations (`field_declaration`, `const_item`, `static_item`, `type_item`, `enum_variant`, `let_declaration`);
  - statements (`expression_statement`, `let_declaration`, `empty_statement`, `block`).
- Model/tree alignment: every model `LocationInfo` of the corpus is looked up in the tree, and every element must have its node, as checked for C# (~3.9 M ranges there).
- Folded impl blocks (D1) are the first Rust-specific matcher topic. A method's tree node is inside an `impl_item`, not inside the `struct_item` of its class, so the class-level matching must map `impl_item`s by their (self type, trait) pair. This is a rule of the standard matchers guided by the model, never a post-processing pass.
- Macro expansions (D7) are not in the tree. Generated items have no nodes of their own; their matching is that of the macro call's tokens.
- Shape decision: keep the tree-sitter shape with keywords and punctuation as leaves, as for TypeScript, C++ and C#. `rules.yml` already flattens `string_literal`, `scoped_identifier` and `visibility_modifier`.

## 6. Flattener and code formatting

`RustFlattener` prints the statement strings that the matching compares. Rust code is almost always formatted by `rustfmt` (CI checks with `cargo fmt --check` are common), so formatting-only changes come mostly from `rustfmt` version or configuration changes, and from code that was not formatted before. They are:
- line breaking of long calls, chains, and argument and parameter lists;
- trailing commas in multi-line lists, struct literals, match arms and generics;
- brace placement, blank lines, comment alignment;
- `use` sorting and regrouping (`imports_granularity`, `group_imports`): one `use a::{b, c};` becoming `use a::b; use a::c;`;
- `match` arm bodies: `p => e,` vs `p => { e }` (`match_arm_blocks`);
- parentheses that `rustfmt` never changes, and the redundant ones that clippy removes.

Because the syntax tree is lossless, the flattener prints from tokens. It has the same goals as the Kotlin flattener (bb264049e7):
- whitespace, newlines and comments are dropped by construction; tokens are joined with a canonical spacing (`a + b`, `f(a, b)`, `x = y;\n`, `a.b()`, `&mut x`, `T::f`, `|x| x + 1`);
- trailing commas are dropped;
- explicit parentheses are kept;
- a single-expression arm block `{ e }` prints as `e`, if the dataset shows that `rustfmt`'s `match_arm_blocks` changes are noise;
- string literals, raw strings and byte strings are kept as written;
- `self.` stays as written; unlike Java's `this.`, it is never implicit;
- the tail of a body prints as an expression statement (D5);
- a macro call prints its token tree with the same canonical spacing, so a reformatted `vec![…]` or `assert_eq!(…)` is unchanged;
- imports are one `UMLImport` per leaf (§4.2), so `use` regrouping changes no import.

## 7. Commented-out and uncommented code

As for Java, Python, TypeScript, Kotlin, C/C++ and C# (C# step 6, 9f62bbde9a):
- **Statements:** `UMLComment.getCodeStatement` parses a `//` or `/* */` comment as one Rust statement, in a wrapper `fn __commented_code__() { … }`. This goes through `RustFileProcessor.parseOperations`, which returns null when the parse has errors; rust-analyzer's parser reports errors without throwing, so null on any error. `UMLOperationBodyMapper.checkUnmatchedStatementsBeingCommented` then pairs `// self.flush()?;` with the unmatched `self.flush()?;`.
- **Functions:** `UMLComment.commentedOperations` parses commented-out functions at the file level, also methods with `self`, which the parser accepts there. Then `UMLAbstractClassDiff.isCommentedOut` recognizes a removed function that was commented out, and does not report it as renamed to an added function with the same body.
- **Documentation is never code.** Rust has outer (`///`, `/** */`) and inner (`//!`, `/*! */`) doc comments. Their code examples (```` ``` ```` blocks, run as doc tests) are documentation. `////` and `/*** */` are ordinary comments, as in rustdoc, so `//// x.close();` is code, as in C#.
- **Nested block comments:** Rust block comments nest (`/* a /* b */ c */`). The lexer already handles this, and the comment text is the outer comment.
- **Corpus probe:**
  - 32,914 `//` comments, 73 `/* */` comments;
  - 44 comment runs parse as statements or items, on a rough filter (runs ending with `;`, `}` or `,`): 24 as statements, 21 as items. These are the cases that step 5 should check by hand.
- **AST diff:** as for the other languages, the commented-code pairs are not mapped in the AST diff. The statement is drawn as deleted and the comment as added.

## 8. Macros and `cfg` in the model

The order of work in step 6:
1. Macro calls in bodies as invocations (D7), part of step 3. This covers the 32,569 body calls without expansion.
2. Items written in item-position calls (D7, changed 2026-12-27), without expansion:
   - ~~a call whose content parses as items.~~ Done (2026-12-27): the items of `cfg_net_unix! { mod async_fd; … }`, `thread_local! { static … }` and `pin_project! { struct … }` are items of the module, and those of a call in an `impl` or `trait` its members, also when the calls are nested. In the cached commits about 70 calls hold items, most of them the `cfg_*!` wrappers of tokio. A function in both `cfg_x!` and `cfg_not_x!` is there twice, as with `#[cfg]` (point 3). In tokio 6b3c90cc the new parameters gave a wrong Rename Class `Shared` → `Inject` from functions moved between the impls of two existing types, so a part of a type that is in the other model too is no longer the subject of an inferred class rename;
   - ~~a call with a name and a closure is a function with that name.~~ Done (2026-12-27): `rgtest!(r16, |dir: Dir, mut cmd: TestCommand| { … })` is the function `r16(dir, cmd)`, by its shape and not by the name of the macro, with the attributes of the call. In the cached commits only the tests of ripgrep have this shape. The parameters need a type, as those of a function.
3. `#[cfg]` variants (D9):
   - ~~declarations.~~ Done (2026-12-27): the functions, types, inline modules, constants and fields with the same identity under different conditions have them as their `preprocessorBranch`, i.e., `#[cfg(unix)]`, and are paired by it instead of by their order. The conditions of the enclosing `impl`, module and macro call count too, i.e., `#[cfg_rt!]` for `cfg_rt! { … }`, and an `impl` is folded into the type variant with the closest conditions. When the conditions do not decide, the variant with an identical body is preferred, i.e., nushell 701dc77c, where `parse_cli_args_from_env` is split into a `windows` and a `not(windows)` variant. The 177 cached commits keep the same refactorings and mappings. The functions nested in a body are paired by their conditions too (2026-12-28), i.e., ripgrep 6e527e92, where `imp` of `unix` was paired with `imp` of `windows`. It is now paired with `imp` of `not(windows)`, which has only an expression, and its body is extracted to `imp` of `unix` in `is_hidden_path_only`. Among the 177 cached commits only the reports of that commit change, and no mapping is lost. Known limits: type aliases have no `preprocessorBranch`, and two different conditions count as exclusive, although `unix` and `feature = "x"` can hold together;
   - ~~the `#[cfg]` of statements.~~ Done (2026-12-27): those of the lets, blocks, match arms, arguments and other statements in a function body are `UMLPreprocessorStatement`s of its class, of the kind `CFG`, with the code they apply to as their block, since Rust has no `#endif`. They are paired as the C/C++ and C# conditionals, so `unix` → `windows` is a changed directive, and they are not in the text of the statements. The other attributes at the start of a statement are not in its text or location either, i.e., `#[expect(deprecated)] f();`. The 177 cached commits keep the same refactorings and pairs of statements. Not covered: the `#[cfg]` of `use` and `mod x;` items outside bodies;
   - ~~the arms of `cfg_select!`.~~ Done (2026-12-27): they are the entries of a `WHEN_STATEMENT`, as those of `select!`, with their configuration as the condition, i.e., `(unix)` and `(_)`. The macro is recognized by its name, unlike the others, since its arms look like keys with their values and it belongs to the standard library. Of the 22 calls, the 14 that are a statement or a value have arms, and the 8 that are an argument stay in the text of their statement, as a `match` does. A call that holds items, i.e., `cfg_select! { unix => { mod a; } … }`, is not modelled; the cached commits have none.

Out of scope:
- procedural macros, including `#[derive]` expansion: they need compiled code, so derives stay annotations;
- the compiler's built-in macros (`format_args!`, `concat!`), which stay invocations;
- macro definitions as model elements.

## 9. Benchmarks

No Rust refactoring oracle, and no refactoring detector for Rust, were found. Searches (2026-12-19) for Rust refactoring detection tools, datasets and empirical studies of refactoring in Rust found only Java, JavaScript and C tools (RefDiff 2.0 supports Java, JavaScript and C) and Java datasets.

Two sources for a dataset:
- **rust-analyzer's `ide-assists` tests** (134 handlers, 2,177 `check_assist` + 316 `check_assist_by_label` cases): before/after pairs of known refactorings. Each pair is a small commit with one known refactoring:
  - `extract_function` (144), `extract_variable` (102), `generate_function` (75), `inline_call` (40), `inline_local_variable` (39), `extract_struct_from_enum_variant` (33), `inline_type_alias` (30), `convert_tuple_struct_to_named_struct` (29), `extract_module` (23), `extract_type_alias` (15), `move_module_to_file` (14);
  - there are also renames, visibility changes and import changes.

  These test recall on isolated refactorings, but not precision on real commits. They are rust-analyzer test data, so they stay outside the repository, as the parser tests do (`RUST_ANALYZER`).
- **Real commits:** the five corpus repositories (ripgrep, serde, tokio, clap, rust-analyzer) and a few more (e.g. alacritty, nushell, deno, servo components). The C# dataset is the model: label RM's output by hand, verified against the source, with commit messages mentioning refactoring as a starting set.

## 10. Suggested plan

The steps of the Progress section. Each step ends with a corpus check (models for all 2,436 files with no exceptions, with timing) and a real-commit check on ripgrep or tokio, as in the C# spike.

1. Infrastructure (§4.1, §4.6) and the decisions D1 to D10 with the user.
2. Declarations (§4.2). Milestone: Rename/Move Class, Rename Method, Change Attribute Type, Move Method between impl blocks.
3. Bodies (§4.3 to §4.5) + flattener (§6). Milestone: Extract/Inline Method, Rename/Extract/Inline Variable, on `ide-assists` pairs and real commits.
4. AST diff wiring (§5) + `RustDiffTest`.
5. Commented-out and uncommented code (§7) + Rust cases in `TestCommentedCodeLanguages`.
6. Macros and `cfg` (§8).
7. Dataset + `TestRustDatasetRefactorings` (§9).

## Reproduction

The corpus file list is the parser spike's (§4.2 there): one path per line, the `.rs` files of shallow clones of ripgrep, serde, tokio, clap and rust-analyzer (without rust-analyzer's `test_data` folders); counts can drift slightly with newer clones. With the main classes built (`./gradlew compileJava`):

```
java -Xss16m -cp build/classes/java/main scripts/rust/RustModelCorpusStats.java all.txt
java -Xss16m -cp build/classes/java/main scripts/rust/RustItemMacroCalls.java all.txt
```

`RustModelCorpusStats` prints the counts of §3 and §7, i.e., items, impls, visibilities, `let` forms, body endings, macro calls and the commented-out code probe. `RustItemMacroCalls` prints the counts of D7. The `ide-assists` counts are `grep -c` over `crates/ide-assists/src/handlers` of the rust-analyzer clone at the parser spike's pinned commit.
