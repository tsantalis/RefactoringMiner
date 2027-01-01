# Spike: C# support with the ANTLR C# 15 grammar

Date: 2026-12-14. Status: investigation done; implementation not started.

## Progress

This section is the progress tracker for C# support. The steps are those of §8. Each step is ticked here with its commit and date when it lands.

Decisions:
- 2026-12-14: our `CSharpTreeGenerator` fixes every tree-sitter error, as was done for the other languages. Where tree-sitter-c-sharp fails or misparses, the generator produces the tree-sitter-shaped tree that a correct parse would give (§5).
- 2026-12-14: shape rules. The AST diff uses the raw tree-sitter shape, with keywords and punctuation as leaves and no flattening or aliasing, as for TypeScript and C++, which also have no GumTree `rules.yml` section. This replaces the Java-like flattening proposed in §5.
- 2026-12-14: a `#if` group that does not hold whole nodes is kept as in the C++ trees: each directive is a `preproc_call` (`preproc_directive` + `preproc_arg`), and the text of each inactive branch is a `preproc_arg` leaf.
- 2026-12-14: commented-out and uncommented code, which RefactoringMiner supports for all its other languages, is its own step (6), before the dataset, so that the dataset can contain such cases.
- 2026-12-14, step 7 design (each decided by the user):
  - partial types are linked parts: one `UMLClass` per file, as today, linked to the other parts of the class, so that calls, fields and Extract/Inline resolve across parts. A member moved between parts is a Move Method/Attribute with the descriptions unchanged; the parts are told apart by the files of the code ranges. A new part is reported as the new type Extract Partial Class and a removed part as the new type Inline Partial Class, with the files as the subject (`Extract Partial Class Cart.Pricing.cs from class Shop.Core.Cart in Cart.cs`, full paths), plus the Move Method/Attribute of the moved members.
  - indexers get their own model element `UMLIndexer` (element type, index parameters, visibility, modifiers, attributes, doc comment, and `get`/`set`/`init` accessor operations owned by it, as property accessors are owned by their attribute), with a `UMLIndexerDiff` in the model diff and an indexer matcher in the AST diff. Their changes reuse the parameter, access modifier, modifier and annotation refactorings with "indexer" as the element type, plus one new type, Change Indexer Type, for the element type.
  - `#if` code is modelled as variants, as for C++ (#1218), instead of only the branches taken with no symbol defined.
  - order: `#if` variants, partial types, indexers, events, extension blocks. The design of events and extension blocks is asked for when they are reached.
- 2026-12-15, VRRefMiner benchmark (each decided by the user):
  - instance oracle: every reported refactoring is validated as TP or FP and every missed one is recorded as an FN with its RefactoringMiner description, instead of the per-commit refactoring types that VRRefMiner labels;
  - a public field that becomes a private backing field plus a property is paired with the backing field: Rename Attribute `foo` -> `_foo`, the access modifier change and Encapsulate Attribute; pairing the field with the property is an FP (ISSUE-6).
- 2026-12-16: lambda parameters are not method parameters in any language, as in Java: a renamed lambda parameter is a Rename Variable, and a foreach variable that becomes a lambda parameter is part of a Replace Loop With Pipeline.
- 2026-12-16: inexact Inline/Extract matches with overlapping edits (floss refactoring) are TPs, as for the other languages.

Steps:
- [x] 1. Vendor the v15 grammar (symbol API, package, `Utf16CharStream`). Done 2026-12-14 in [ca21a362e6](https://github.com/tsantalis/RefactoringMiner/commit/ca21a362e6).
  - Generated from grammars-v4 commit `772412161afeca660c7313eaaa373e82e7dfa31e` with ANTLR 4.13.2 (`-package extension.base.lang.csharp -visitor -listener`). The `.g4` files are not kept in the repo, as for Python. Since 2026-12-15 the grammar and `CSharpParserBase` include the fixes of [antlr/grammars-v4#5290](https://github.com/antlr/grammars-v4/pull/5290) (branch `csharp-v15-roslyn-shapes` of tsantalis/grammars-v4), see §5.
  - The old grammar's separate preprocessor parser (8 files) is removed.
  - Base classes: added the package and a provenance header. `CSharpLexerBase.addSymbol(String)` and `CSharpParserBase.setNoSemantics(boolean)` replace the `sun.java.command` reads.
  - `LangASTUtil.getCustomCSharpAST` uses `Utf16CharStream`.
  - The stub's `visitAssignment`/`visitAdditive_expression`/`visitMultiplicative_expression` are ported to `visitExpression`/`visitShift_expression`.
  - Test: `CSharpGrammarTest` (the grammar's 25 C# 1-15 examples in `src/test/resources/csharp-grammar`, `#if` symbols, UTF-16 offsets, no-semantics).
  - Smoke check: the stub builds a LangAST for all 2,293 jellyfin files without exceptions.
- [x] 2. Corpus harness in the repo + pinned corpus list. Done 2026-12-14 in [e518ed2895](https://github.com/tsantalis/RefactoringMiner/commit/e518ed2895).
  - `src/test/resources/csharp-corpus.txt` pins the 5 spike repositories (owner/repo, SHA, date).
  - `CSharpCorpusProbe` (test sources) makes shallow checkouts of the pinned commits into `tmp/csharp-corpus` (git-ignored), fetching only when a checkout is missing or at another commit. It parses with SLL first and falls back to LL only when SLL fails. Per repository it prints files, files with errors, LL fallbacks, tokens, speed, slowest file and inactive `#if` text; error details go to `<corpusDir>/report.txt`.
  - Run: `./gradlew csharpCorpusProbe [-PcorpusDir=...] [-Prepos=jellyfin,ShareX]`.
  - First run (2026-12-14): 15,086 files, 0 syntax errors; LL fallback 0/8/12/14/6 (Newtonsoft.Json/jellyfin/ShareX/server/nopCommerce); Newtonsoft.Json has 13.30% of its text in inactive `#if` branches. This matches the spike.
  - The BOM needs no stripping: the grammar treats `﻿` as whitespace, so offsets stay aligned.
  - Test: `CSharpGrammarTest.corpusProbeReportsSyntaxErrors`.
  - The tree-sitter differential comparison of step 5 is a separate program, `CSharpTreeSitterComparison`, which reads the same checkouts.
- [x] 3. LangAST declarations and types + `CSharpFileProcessor` + `CSharpModelAdapter` (milestone: class-level refactorings). Done 2026-12-14 in [163a79c2e2](https://github.com/tsantalis/RefactoringMiner/commit/163a79c2e2).
  - `.cs` is a supported file with its own `Constants.CSHARP` (Java-like strings, lambda ` => `). `UMLModelASTReader` dispatches `.cs` files to `CSharpFileProcessor` only when `astDiff` is false, as the AST diff has no C# trees until step 5. `FilePathResolver` resolves no paths for C# (namespaces are not tied to folders).
  - `CSharpFileProcessor`: parses with SLL, then LL on failure; comments come from `COMMENTS_CHANNEL`.
  - `CSharpDeclarationASTBuilder` is rewritten top-down for the v15 rules: usings (namespace, static, alias), block and file-scoped namespaces, classes, structs, interfaces, enums, records (positional parameters become properties), C# 15 unions, delegates (an interface with an `Invoke` method), nested types, fields, constants, properties, methods, constructors (including primary constructors), destructors (`~X`), operators and conversion operators, parameters (`ref`/`out`/`in`/`params`, defaults), type parameters, attributes and modifiers.
  - Shared LangAST additions: positioned modifiers on `LangDeclaration`, a written type on `LangSingleVariableDeclaration`, the C# members of `LangTypeDeclaration` (namespace, struct, delegate, type parameters, fields, properties, nested types), `LangPropertyDeclaration`, static imports. Python never sets them, so its model is unchanged.
  - `CSharpModelAdapter` follows the Java model:
    - the package is the namespace, and nested classes are `Outer.Inner`;
    - fields and enum members are attributes, with the attribute as the container of the initializer;
    - a property is an attribute whose accessors with bodies are its custom getter and setter, as for Kotlin;
    - the first base type of a class or record is the superclass unless it is named like an interface (`I[A-Z]…`); the other base types, and all base types of structs and interfaces, are realizations;
    - `ref`/`out` parameters are `inout`/`out` parameters.
  - Until step 4, bodies are empty blocks, and initializers, default values and attribute arguments are left out (`CSharpDeclarationASTBuilder.BUILD_CODE = false`). The stub statement and expression builders leave null holes, which crashed 1,266 of the 15,086 corpus files. Where they did not crash, they gave wrong statements, e.g. a `Rename Variable` for an assignment to a field in a setter, because `LangVisitor` reads `x = e` as a declaration (Python semantics).
  - Tests: `CSharpFileProcessorTest` covers the model of the classes, attributes, properties and operations, and the class-level refactorings (Move Class, Move And Rename Class, Change Attribute Type). Python regression: PythonDiffTest, TestPythonDatasetRefactorings, TestPythonAttributeLambda and TestPythonDecoratorDictionary pass.
  - Corpus check: models for all 15,086 corpus files with no exceptions (~24 s in total).
  - Real-commit check on jellyfin:
    - `8740f3d1`: 5 Move Class.
    - `4b64e3af`: Rename Class, 2 Rename Method, Rename Parameter. All are correct. Missed: Rename Attribute `_trickplayManager`, which needs bodies, and Modify Method Annotation on the `HttpGet` routes, which needs attribute arguments.
    - `12f718e7`: Rename Class, with Change Attribute/Parameter Type for `IStartupLogger<…>`.
    - `c3a7de54`: Rename Class.
- [x] 4. Statements, expressions, patterns + `LangVisitor` + `CSharpASTFlattener` (milestone: method-body refactorings). Done 2026-12-14 in [e40d93db25](https://github.com/tsantalis/RefactoringMiner/commit/e40d93db25).
  - `CSharpExpressionASTBuilder` and `CSharpStatementASTBuilder` are rewritten for the v15 rules, and `BUILD_CODE` is gone: bodies, initializers, default values and attribute arguments are built.
    - The grammar's flat postfix chains (`a.b(c)[d]?.e`) become nested field accesses, calls and index accesses, as in the Java AST. Calls keep their type arguments and their argument names and modes (`name:`, `ref`, `out`). `?.` and `?[` are marked null-conditional. `out var x` declares `x`.
    - New nodes: `LangVariableDeclarationStatement` (`int a = 1, b;`, `const`, `using var`), `LangDoStatement`, `LangLockStatement`, `LangLabeledStatement`, `LangGotoStatement`, `LangObjectCreation` (`new T(a)`, target-typed `new()`, arrays, object and collection initializers; anonymous objects became `LangDictionaryLiteral` on 2026-12-27, see "object creations" below), `LangCastExpression` (casts and `as`) and `LangIsExpression` (type and declaration patterns, `is null`, relational patterns).
    - `LangTokenExpression` holds what has no node of its own (LINQ queries, `switch` and `with` expressions, interpolated strings, `typeof`, `default`, `checked`, throw expressions, open ranges): it prints its tokens with a canonical spacing, and its inner expressions and declared variables are its children.
    - Shared nodes gain C# fields that Python never sets: the `enhanced` flag and initializer expressions of `for`, the section statements of `switch`, the filter of `catch`, the body of `with` as any node.
  - The statements follow the Java model: `foreach` is an enhanced for, `lock` is a synchronized statement, `using` and `fixed` are with statements, a `switch` holds its labels and statements in order (`case 1:`, `case int n when n > 0:`, `default:`), local functions are nested operations, and `checked`/`unchecked`/`unsafe` blocks are composites of their own kind (`CHECKED_STATEMENT` `checked {`, `UNCHECKED_STATEMENT` `unchecked {`, `UNSAFE_STATEMENT` `unsafe {`), whose statements are their children; their `checked_statement`/`unsafe_statement` tree nodes hold the keyword, the braces and the statements, without a `block` node.
  - `CSharpLangVisitor` (chosen by `LangVisitor.create` from the compilation unit's language) reads the nodes with Java semantics: an assignment declares nothing; a call is a call whatever the case of its name; `this` and `base` are this expressions; `a.b` is a field access; a lambda is a lambda object whose parameters and body are not the statement's; infix expressions have no synthetic parts; arguments are collected with Java's rules.
  - Declarations have Java's element types and scopes: a local of a statement (`VARIABLE_DECLARATION_STATEMENT`) lives to the end of its block, a `for` or `using` variable (`VARIABLE_DECLARATION_EXPRESSION`) to the end of its statement; `foreach`, `catch`, pattern and `out` variables are single variable declarations; lambda parameters are `LAMBDA_EXPRESSION_PARAMETER`.
  - `CSharpASTFlattener` is rewritten: leaf statements end with `;\n`, the expressions keep the C# syntax (`a?.b`, `x => y`, `new T(a)`, `(int)x`, `o is string s`), and the null tolerance is gone. Every C# node is now under its compilation unit, so none is printed by the `PyASTFlattener` fallback. Two fixes were needed: the expression of `yield return`, which `LangYieldStatement` does not hold as a child, and the synthetic `x + y` that `LangVisitor` makes for `x + y * 2`, which re-parents the real operands. C# no longer makes it.
  - `///` and `/** */` documentation comments before a class, operation or attribute are its `UMLJavadoc`, one from the first line to the last. The `///` lines are also among its comments (since 2026-12-28, as in Rust), so that the AST diff matches them line by line.
  - Tests: `CSharpFileProcessorTest` adds the body model (statements, element types, scopes, calls, creations, initializers), the class Javadoc and the method-level refactorings (Rename Attribute, Extract Method, Rename Variable, Modify Method Annotation). These are the same four that RefactoringMiner reports for the same change in Java. Python regression: PythonDiffTest (21), TestPythonDatasetRefactorings, TestPythonAttributeLambda, TestPythonDecoratorDictionary and CSharpGrammarTest pass, with no test resource changed.
  - Corpus check: models for all 15,086 corpus files with no exceptions (~32 s).
  - Real-commit check on jellyfin:
    - the step 3 commits: `4b64e3af` now also has the Rename Attribute `_trickplayManager` and the two Modify Method Annotation on the `HttpGet` routes; `12f718e7` has an Extract Method (`PerformAsync` body into `RefreshCleanNamesAsync`); `c3a7de54` has a Rename Variable (`query` to `maps`). All are correct.
    - the 329 non-merge commits of the last 400: no exceptions, 552 refactorings of 44 types in ~22 s. Spot checks were correct: `const` removed from locals (reported as `final`, as in Java), a statement wrapped in `await using` (Try With Resources), `var` to explicit types (Change Variable Type).
- [x] 5. `CSharpTreeGenerator` + differential harness; shape rules decided before expected files. Done 2026-12-15 in [a775558dde](https://github.com/tsantalis/RefactoringMiner/commit/a775558dde), [f44a5d5e09](https://github.com/tsantalis/RefactoringMiner/commit/f44a5d5e09), [01fc3c9703](https://github.com/tsantalis/RefactoringMiner/commit/01fc3c9703), [c1694b56e0](https://github.com/tsantalis/RefactoringMiner/commit/c1694b56e0), [ad1ff93c10](https://github.com/tsantalis/RefactoringMiner/commit/ad1ff93c10) and [6017a8c7c7](https://github.com/tsantalis/RefactoringMiner/commit/6017a8c7c7): generator and harness, shape rules (raw tree-sitter shape with the deliberate deviations below), generator wired into the AST diff, C# node names in `Constants`/`LanguageKnowledge`, keywords, punctuation and documentation comments matched, every model element aligned with its tree node.
  - `CSharpTreeGenerator` (astDiff/utils) builds the tree-sitter-c-sharp 0.24 tree from the ANTLR parse tree, with UTF-16 offsets and labels from the source text:
    - named nodes from the rules; keywords and punctuation are the unconsumed tokens, placed in the smallest node that covers them; comments and directives are placed like tree-sitter extras;
    - the grammar's flat postfix chains are folded into nested `member_access_expression`/`invocation_expression`/`element_access_expression`/`conditional_access_expression`/`postfix_unary_expression`;
    - `#if/#elif/#else/#endif` become `preproc_if`/`preproc_elif`/`preproc_else`. Inactive branches, which the grammar skips, are parsed again in a wrapper for their context: top level, members, statements, enum members, attribute lists (`preproc_if_in_attribute_list`), an `else` clause (the `preproc_if` goes into the `if_statement`) and object/collection initializers. `#region`, `#pragma`, `#nullable` and the others are kept.
    - no source text is lost: the format text of an interpolation (`N0` in `{x:N0}`), which tree-sitter drops, is a `string_content` leaf of the `interpolation_format_clause`;
    - tree-sitter quirks are copied where the parse is correct, e.g. one `switch_section` per case label, reserved contextual words as `identifier` with a keyword child, `ref_type` only for a first lambda parameter with a bare `ref`.
    - deliberate deviations, because the AST diff needs a node at each model element's range: (until 2026-12-28, consecutive `///` lines were one `comment` leaf, as they are one Javadoc in the model; now each line is a leaf, as in tree-sitter, and the lines are matched as comments) the `;` after a type body (`enum E { A };`) is the last leaf of the declaration, which tree-sitter hides (as JDT does in Java; in C++, TypeScript and Kotlin it is a leaf), so that every source character is in a leaf; a `switch_section` holds only its label, with the statements after it in the `switch_body` (as the model, and as the C++ `case_statement`); a `params` parameter is a `parameter` node. The comparison applies the same changes to the tree-sitter trees.
  - Differential comparison: `CSharpTreeSitterComparison` (test sources) compares with a tree-sitter dump of the corpus, skipping the subtrees of known tree-sitter misparses. The dumper is `src/test/resources/tree-sitter/csharp-dump.c`; its header has the build command. Run: `./gradlew csharpTreeSitterComparison -PtreeSitterDump=tree-sitter.txt [-Preport=report.txt]`.
  - Result (2026-12-15), 15,086 corpus files: 14,036 identical, 875 differing only in known tree-sitter misparses, 36 differing only in the placement of `#if` groups kept as `preproc_call` nodes (the deliberate deviation of step 7), 39 with tree-sitter `ERROR`/`MISSING` nodes, 100 other, no exceptions. The comparison skips the deliberate deviations: format text leaves, merged `///` comments, the `;` after a type body. (2026-12-14, with an older comparison: 14,253 / 666 / 39 / 128.)
  - The comparison also checks that the leaves cover all the text outside whitespace. No file fails it (29 on 2026-12-14):
    - Before the `preproc_call` decision, 27 files had a `#if` group that does not hold whole nodes, e.g. it splits a base list (`: A\n#if X\n, B\n#endif`), an expression or a statement (`var t =\n#endif`), and lost its directives and inactive branches; tree-sitter gives `ERROR` nodes for most of them. Now each directive is a `preproc_call` and each inactive branch a `preproc_arg` leaf, as is an inactive branch that does not parse on its own (`if (x) {` without its closing brace) in a placed group.
    - 2 files had a `;` after a type body (`enum E { A };`), which tree-sitter hides; it is now a leaf of the declaration.
    - The known misparses: a constant pattern takes the rest of an `&&`/`||` chain (`x is A || y`); `a * b` is a pointer declaration; postfix `?.`, invocation and member access bind over prefix, binary, cast and `await` expressions (`!a?.b()`, `a ?? b?.c()`, `(T)a?.b`, `await a?.b()`); `not A and B` is `not (A and B)`; positional patterns are tuple constants; `..a.b` is a range.
    - The 100 others are tree-sitter misparses too (all of them already differed on 2026-12-14), where the first difference is not one of the pairs above: generic type arguments read as comparisons (`new List<(int, string)>(…)`, `F<(A, B)>(…)`, `(object)new X<T>(a)`, `List<X>` in `foreach`), the same `?.` and pattern bindings seen at another node, `qualified_name` for `a.b` before a generic call; and the three grammar misparses below (34 files).
  - ANTLR grammar misparses found by the comparison (they affected the RefactoringMiner model too). Fixed on 2026-12-15 in the grammar, submitted upstream as [antlr/grammars-v4#5290](https://github.com/antlr/grammars-v4/pull/5290) and vendored without waiting for its merge:
    - (a) `new(a.B, c.D) { … }` was parsed as the creation of a tuple type; Roslyn parses it as a target-typed `new` with arguments (`IsImplicitObjectCreation`). 17 files.
    - (b) `nameof(X)` as a pattern (switch arm, `is`, `case`, `or`) was parsed as a recursive pattern of type `nameof` with a positional clause; it is a constant pattern with an invocation (`LooksLikeTypeOfPattern`). 6 files.
    - (c) a tuple element `(F(a, b), …)` was parsed as a declaration expression of type `F` with a parenthesized designation; only `var` and predefined types take a parenthesized designation (`IsPossibleDeclarationExpression`). 10 files.
    - (d) `var (a, b) = e;` was parsed as an assignment to a call of `var` (`IsPossibleDeconstructionLeft`); the model and the tree generator rebuilt the deconstruction from the call, and now read the grammar's `declarationExpression`.
    - (e) `F(out G(a, b))` was parsed as a declaration of `(a, b)` with the type `G`; it passes a call (`ParseArgumentExpression`). Not in the corpus.
    - Effect on the 15,086 corpus files: the parse tree changed in 496 files, in these shapes only. Model: 2,009 `var (a, b)` statements keep their declarations (only their text now follows the source), 63 `nameof` patterns are now calls, 23 target-typed `new` creations get their arguments, 8 tuples hold calls instead of declarations of the arguments. AST diff tree: 504 changed regions in 143 files, all in these shapes; the `var (a, b)` trees are unchanged. Tree-sitter comparison: 18 more files identical.
    - Note: before the comparison knew the merged `///` deviation, it reported 7,113 different files.
  - The 39 files with tree-sitter errors: most are `#if` groups that tree-sitter cannot parse (an `else` before `#endif`, base lists and expressions split by `#if`); our trees parse them, except the unplaced groups above.
  - Wiring into the AST diff: `CSharpFileProcessor` builds the tree when `astDiff` is set (`UMLModelASTReader` no longer skips C# then). `Constants` has a C# branch plus C#-only sets for types (`struct`, `delegate`), named methods (constructors, operators, accessors, local functions), declarations (properties, indexers, events, enum members) and the root. `PACKAGE_DECLARATION` was split in two: `PACKAGE_DECLARATION` is a header like Java's `package` (C# `namespace X;`), and the new per-language `NAMESPACE_DEFINITION` is a namespace that contains the types (C++ `namespace_definition`, C# `namespace X { … }`); the C++ value is unchanged. `LanguageKnowledge` has a C# entry.
  - Model/tree alignment, checked by looking up every model `LocationInfo` of the corpus in the tree (~3.9 M ranges): 91 without a node, down from ~18,800. Fixed in the model: `ARRAY_ACCESS` had no location (the position was set after construction, which does not update the offsets), and `var (a, b) = e` is now a deconstruction declaring `a` and `b` rather than a call of `var`. Left: 65 operations (delegate declarations, methods whose attributes are split by `#if`), 14 `if` statements (an `else` branch in `#if`), 8 classes and 4 attributes (attributes in `#if`).
    - 2026-12-15: every model element has its tree node, except `///` lines that no declaration takes as its Javadoc (1,387 lines). The `#if` cases were fixed in step 7; the rest:
      - the `Invoke` operation of a delegate was located without the modifiers; it is now located at the whole declaration, like the delegate type, and `delegate_declaration` is a method node without a body, so `MethodMatcher` matches the delegate's return type and parameters (before, the `,` and the unchanged parameters stayed unmapped after a renamed parameter);
      - a class took the comments of its range before its nested types did, so the docs of nested types and of their members stayed per-line comments of the outer class (5,510 lines); a field now also takes the doc before its attributes (`/// …` before `[FieldOffset(0)] public byte Blue;`), as a Java field takes the Javadoc before its annotations. Fields keep their location at the name, as in Java and C++, since `int a, b;` declares two fields;
      - left by design: docs separated from their member by a blank line (171 runs; the rule allows one line break, as for the other languages), docs before events, indexers and extension blocks (step 7), and docs with a directive before their member;
      - a module class (the file) is the root of the tree in the AST diff, not a node found by its location; the root starts at its first child, after a BOM or blank lines, as in the other tree-sitter-shaped trees (11,668 files of the corpus start with a BOM).
  - First AST diffs (jellyfin 8740f3d1, 4b64e3af, 12f718e7, c3a7de54, 12e93a00): no exceptions; statements and expressions were mapped, but the declaration-level leaves stayed unmapped even in unchanged code: modifier keywords, attribute brackets, the parentheses of parameter lists and statements, block braces, the base-list `:`, `///` comments and the tokens of block namespaces.
  - Matching of the C# keywords and punctuation: `CSharpTokenMatcher` (matchers/vanilla), run for C# diffs after the other matchers, maps only what follows from existing mappings, never identical neighbours. Removed in step 7 (a post-processing pass, which the AST diff must not have): its cases are now rules of the standard matchers, guided by the model (see step 7):
    - the tokens (anonymous leaves) of two mapped nodes of the same type, in the order of their longest common subsequence, i.e., the `( )` and `else` of mapped `if` statements, the `{ }` of mapped blocks;
    - a node without a model element (parameter, attribute and argument lists, blocks, base lists, modifiers, `=>` bodies, catch declarations, the `variable_declaration` holding a field's type and declarators, directives such as `#pragma`) through its parent: the only node of its type in both mapped parents (the bodies of mapped methods, even when their statements were extracted), else the one holding the partners of its mapped descendants, else the same one at the same position; an unchanged one is mapped whole;
    - an `argument` holding only an expression goes with that expression, even when the calls are not mapped.
    - An unmapped inner node whose leaves are all mapped is drawn by WebDiff as deleted or added around mapped code (the `_logger` field of 12f718e7, whose type argument changed); none remains in the five commits.
  - Other fixes found on the jellyfin commits:
    - `MethodMatcher` took the first identifier of a C# method as its name, which is the return type in `public Task RunAsync()`; the name is the identifier before the parameter list.
    - a moved class's block namespace was not mapped when the class had a `///` comment, which counted as a second child of the namespace; comments no longer count. A changed namespace name (`…Plugins.ComicVine` → `…Books.ComicVine`) is mapped part by part.
    - the doc comments of unchanged fields were not mapped (an identical field is mapped whole and returns before the Javadoc, which in Java is inside the field); and an unchanged doc comment that is a single leaf is mapped without a Javadoc diff.
    - model: the accessors of an expression-bodied property (`string Key => "x";`, on the line of the property) took the `///` lines of the property; accessors now take only the comments inside the property.
  - Result: the four smaller commits have no unmapped leaves except their real edits; in 12e93a00 the unmapped leaves are the API migration's edits and the docs of the methods of the false positives below.
  - Regression: all the AST diff tests (`org.refactoringminer.astDiff.tests`, Java, Kotlin, Python, TypeScript, C++ and Java to Kotlin) pass after the shared changes, with no expected file changed.
  - Tests: `CSharpDiffTest` diffs a class with every declaration form above (`src/test/resources/csharp-diffs/declarations`) and checks that only the edited `+ 1` is unmapped. `CSharpTreeGeneratorTest` compares the trees of 9 files in `src/test/resources/csharp-trees` with expected dumps, equal to tree-sitter's except for the deviations and the misparse noted in the test; it also checks the leaf labels and offsets.
- [x] 6. Commented-out and uncommented code, as for Java, Python, TypeScript, Kotlin and C/C++. Done 2026-12-14 in [9f62bbde9a](https://github.com/tsantalis/RefactoringMiner/commit/9f62bbde9a).
  - Statements: `UMLComment.getCodeStatement` parses a `//` or `/* */` comment as a single C# statement, in a wrapper `async` method of a wrapper class (the model has no methods outside classes, and `async` accepts a commented `await`), through the new `CSharpFileProcessor.parseOperations`, which returns null when the code has syntax errors. `UMLOperationBodyMapper.checkUnmatchedStatementsBeingCommented` then pairs `// this.status = 400;` with the unmatched `this.status = 400;` (commented and uncommented code).
  - Methods: `UMLComment.commentedOperations` parses commented-out members, retried inside a class as for TypeScript and Kotlin, so that `UMLAbstractClassDiff.isCommentedOut` recognizes a removed method commented out in the next version. Without it, a method `Close` commented out next to an added `Shutdown` with the same body was reported as Rename Method `Close` → `Shutdown`.
  - `///` and `/** */` documentation comments are never code. `////`, the StyleCop way of commenting out code (SA1005), is code: `//// socket.Close();`.
  - Tests: C# cases in `TestCommentedCodeLanguages`: the statement checks shared with the other languages (`// x = y;` is code, a sentence is not), `cSharpCodeStatement` (await, generics, several statements, unbalanced braces, `///` vs `////`), a commented method, a commented/uncommented statement pair, and the commented-out method that is not renamed.
  - Effect on jellyfin: the last 329 non-merge commits give the same 552 refactorings as before the step, in the same time (19 s).
  - AST diff: as for the other languages, the commented-code pairs are not mapped in the AST diff (the statement is drawn as deleted and the comment as added). In the commented-out method case, the two body statements of `Close` are mapped to the identical statements of `Shutdown` by `MissingIdenticalNonAmbiguousSubtrees`, as in C++; Java does not map them, because `TreeUtilFunctions.isStatement` knows only Java's `Block`, so an identical Java block stops the search, while C#'s `block` (and C++'s `compound_statement`, TypeScript's `statement_block`) lets it descend to the statements. This is shared behaviour of the tree-sitter languages, left as an open item below.
- [x] 7. Partial types, indexers, events, preprocessor variants (also C# 14 extension blocks, which step 3 skips). Done 2026-12-15, in the order decided above: `#if` variants, partial types, indexers, events, extension blocks.
  - partial types (done 2026-12-15 in [d572904bc4](https://github.com/tsantalis/RefactoringMiner/commit/d572904bc4)): each part stays a `UMLClass` of its file, and a part knows it is one by its `partial` modifier (`UMLAbstractClass.isPartial`).
    - a part added with members moved from an existing part is Extract Partial Class, and a part removed with its members moved to an existing part is Inline Partial Class (new `PartialClassRefactoring`, one for each existing part), reported with the moves of the members, i.e., `Extract Partial Class src/Cart.Pricing.cs from class Shop.Core.Cart in src/Cart.cs`. A member moved between existing parts is only a Move Method/Attribute, and a new part with only new members is no refactoring.
    - calls resolve across parts: a method extracted to or inlined from another part is Extract And Move Method or Move And Inline Method. The inline check uses the diff of the part that declared the removed method, so the result no longer depends on the order of the files.
    - tests: `CSharpFileProcessorTest.partialClassPartsAreExtractedAndInlined` and `methodsAreExtractedToAndInlinedFromOtherParts`, with the files in both orders.
  - `#if` variants (done 2026-12-14 in [2c834de58f](https://github.com/tsantalis/RefactoringMiner/commit/2c834de58f)):
    - the model has the code of every branch of the `#if` groups that the AST diff tree has as code. `CSharpTreeGenerator.codeGroups` gives the groups it places with every inactive branch parsed in its context; `CSharpConditionalCode` blanks the lines of their directives (offsets and lines unchanged) and parses the file again, in rounds, as the groups in inactive branches become visible once the directives around them are blanked. Branches that are code alone but not together, i.e., an array initializer whose first branch has no comma after its last item, keep only their active branch: the group whose lines hold a parse error is not blanked. This is the approach of the C/C++ inactive bodies (directives blanked, code at the same offsets).
    - the operations and types declared in sibling branches are variants, identified by their enclosing branches as for C/C++ (#1218), i.e., `Scale` of `#if NET20[0]` and of `#if NET20[1]`; the diff of the C/C++ variants is language-neutral and pairs them by branch.
    - tree: a group at the edge of a statement or declaration, an `else` clause or the attribute lists of a declaration, is not a `preproc_if` node, as in the C++ trees: the code of its branches is in the statement or declaration, and its directives are `preproc_call` nodes placed like comments, so that the statement or declaration has the range of its code, as in the model; an `else` after the `else if` of such a group is the `else` of that `if`, as when the branch is active. Before, the `if` statement ended at `#endif` and a declaration started at the `#if` of its attributes, and 14 `if` statements and 20 methods of the corpus had no tree node.
    - AST diff: at first `CSharpTokenMatcher` mapped `preproc_if`/`preproc_elif`/`preproc_else` and `preproc_call` through their parents; now the directives are preprocessor statements of the model, matched as the C/C++ ones (below).
    - corpus (the 565 files with `#if`): 564 blanked without errors in 1 to 3 rounds (2.9 s); the model gains 1,056 operations (6,330 to 7,386) and ~10 to 50% more statements; every model element has its tree node, except the delegate declarations (13, fixed in step 5) and the single `///` lines (by design); at HEAD 14 `if` statements, 8 classes, 2 fields and 20 methods had none.
    - Newtonsoft.Json, last 390 non-merge commits: 886 refactorings more (2,320 to 3,206), none lost, all in code inside `#if` (mostly the `T` to `T?` and trim/AOT annotations of three commits, reported as for the code outside `#if`); spot checks were correct: Invert Condition in `UnboxIfNeeded` and two Merge Conditional in `#if DEBUG` of a162f27661, Extract Variable of pattern variables in 3154a6de68. Files changed only inside `#if`, i.e., `DynamicValueProvider.cs` of a162f27661, now have an AST diff. Time 31 s to 45 s (more code, and a second parse of the files with `#if`). jellyfin has no `#if`.
    - fixed on the way: the attributes of types, methods and local functions were in the model twice (`[Theory] [TestCase(1)]` gave four annotations), which hid annotation changes: jellyfin a62c35315c now has its 7 Add Method Annotation `[InlineData(...)]` instead of 2.
    - tests: `CSharpFileProcessorTest` (variants, statements of every branch, the array initializer fallback, a rename in an inactive variant), `CSharpDiffTest` (`csharp-diffs/conditional`: edits inside inactive branches, everything else mapped), `CSharpTreeGeneratorTest` (the edge groups in `conditional-compilation*.cs`).
  - field variants, C/C++ and C# (done 2026-12-14 in [0ec5d77d54](https://github.com/tsantalis/RefactoringMiner/commit/0ec5d77d54)): the model guides the matching of the fields of inactive branches too, instead of the C/C++ rule that kept only the field of the active branch (`retainModelElement`), whose AST diff relied on mapping the conditional group by position.
    - fields and enum constants declared in sibling branches are variants tagged with their branches, like operations and types; the tag is not part of the identity of a field, since a variant whose sibling is renamed or removed is no longer a variant.
    - every operation, field and enum constant in a branch also records its enclosing branches (`enclosingPreprocessorBranch`), used only for pairing: an element is paired with the counterpart in its closest branches (`PreprocessorBranch`, shared by operations and fields). This fixes a C/C++ pairing error at HEAD: renaming one variant of `f` paired the other variant with the wrong branch (Rename Variable between unrelated bodies instead of Rename Method).
    - a rename found from references (names only, i.e., `s->size` to `s->length`) renames every variant pair, paired by branch; only for preprocessor variants, not the Python attributes assigned more than once.
    - results: C/C++ cached commits (45 cpp-dataset + CppDiffTest cases, 3,899 refactorings) and Newtonsoft.Json (390 commits) unchanged; no real commit of either changes a field variant; the cases are covered by `CppFileProcessorTest` (type change per variant, rename of both variants, rename of one variant, the function rename) and `CSharpFileProcessorTest`.
  - real-commit AST diff cases (done 2026-12-14 in [0ec5d77d54](https://github.com/tsantalis/RefactoringMiner/commit/0ec5d77d54); [b06c076be8](https://github.com/tsantalis/RefactoringMiner/commit/b06c076be8) diffs only the `src_files` pairs of these partial cases): six commits that change code in `#if` branches are partial cases of `CppDiffTest` (`cpp.json`: sqlite c549e28c67 `src/os_win.c`, curl ff18b2469c `lib/sha256.c`, redis cf83803880 `src/crcspeed.c`, curl 6163566461 `lib/vtls/openssl.c`) and of the new `CSharpDiffTest.testSubTreeMappings` (`csharp.json`: Newtonsoft.Json 44bc7ea246 `DynamicUtils.cs`, 77bce8f5de `DefaultContractResolver.cs`). Fixes found on them:
    - directives: an `#ifdef`/`#elif` whose condition changed (`USE_OPENSSL` → `USE_OPENSSL_SHA256` in sha256.c) is paired by the token similarity of its group or of its first branch, whichever is higher, so that reordered branches pair too; the condition is mapped whole, or by the operand whose macro the new one extends (`defined(USE_MBEDTLS) && …` → `defined(USE_MBEDTLS_SHA256)`). An equal directive is paired only within its scope (function body or file), also when it is the only candidate: the `#ifdef LIBRESSL_VERSION_NUMBER` of `Curl_ossl_version` no longer pairs with an added one around a `typedef`.
    - the children of paired conditional groups are mapped by position, except the changed declarations of model elements, which the model pairs (the reordered `typedef … ctx_option_t` of openssl.c); a common `#else`/`#elif` no longer maps its first code line as if it were a condition, which mapped `typedef unsigned long ctx_option_t;` to `typedef uint64_t ctx_option_t;` next to the identical one.
    - edit script: a node mapped to its counterpart, whose only change is an added or removed `#if` wrapper, is not a move (`SimplifiedExtendedChawatheScriptGenerator`), and the wrapper's inserted/deleted range no longer covers the unmoved code inside it (`ExtendedOnlyRootsClassifier`).
    - C/C++ parsing (`CppLanguage`, `CppTreeGenerator`): in a branch not taken, CDT skips a function body by counting braces in all the branches of its `#if` groups, so `else if(… && #ifndef X (a)) { #else (b)) { #endif` made `ossl_connect_step2` a problem declaration to the end of openssl.c and dropped 21 functions; the braces are now counted in the first branch only. CDT also skipped the branches not taken of the groups inside `#ifdef __cplusplus extern "C" { #endif`, taking them for siblings of `#ifdef __cplusplus`, so the prototypes in `#else /* Z_SOLO */` of zlib.h were missing; their nesting is now the one outside that group. Tree: a cast of a macro call (`(unsigned int)CURLMIN(len, UINT_MAX)`) and `sizeof(type)` of a typedef are no longer misparsed.
    - C#: the AST diff did not find the declaration nodes of structs, delegates and unions (it looked for the C/C++ `struct_specifier`), so `ResolverContractKey` was deleted and added with its members moved; the comments outside the types, i.e., the license header, belong to the top-level types as in Java and are mapped.
    - WebDiff: Monaco removes the byte order mark at the start of a file, which shifted every range of the Newtonsoft.Json files by one character; the content is now sent without it and the offsets of its file are reduced by one (`MonacoCore`).
    - the other C/C++ expected files that changed are improvements only: linux bba90e09 (`signal.c` `(void __user *)KSTK_EIP(current)`, `fork.c` a declaration no longer mapped to a comment), zlib e9d5486e (`deflate.c`, `infback.c`, `inflate.c` macros that broke fragments, `zlib.h` the `Z_SOLO` prototypes).
  - the AST diff through the standard process only (done 2026-12-15 in [d572904bc4](https://github.com/tsantalis/RefactoringMiner/commit/d572904bc4)): `CSharpTokenMatcher` is deleted, and the C# constructs are rules of the matchers of their model elements, as for the other languages:
    - `BodyMapperMatcher`: the parentheses and the `else` of mapped statements, the `foreach`, `using` and `lock` statements with their loop variable and its type, the `catch` declaration, the blocks of `try`/`catch`; `MethodMatcher`: the parameter list, type parameters, `=>` body, the `;` of a declaration without a block, the modifiers; `ClassDeclarationMatcher`: the base list with its `:` and commas, delegates, `sealed` (a final C# class); `FieldDeclarationMatcher`: the `variable_declaration` and `;` of a field, `readonly` and the other modifiers; the `attribute_list` and brackets of a mapped attribute (`Helpers.matchAttributeLists`, for classes and methods).
    - directives: the model has the C# directives as `UMLPreprocessorStatement`s (new kinds `#region`, `#endregion`, `#warning`, `#nullable`, `#line`), as for C/C++. Each file has a module class (named after the file, as for C/C++), which holds the directives outside the types; the directives in a type belong to the innermost type, with the method that contains them. They are located as the nodes of the AST diff tree, which places them: `CSharpFileProcessor` reads them from the generated tree (built for the model only when the file has a directive), i.e., a placed group as its `preproc_if` node from `#if` to `#endif`, its `#elif`/`#else` as their nodes, and the directives of a group that does not hold whole nodes as their `preproc_call` nodes. `UMLPreprocessorStatementListDiff` pairs them, and `ClassDeclarationMatcher` maps them, as for C/C++.
    - a group with changed code maps only its directives and condition; its code is mapped by the mappings of the model, not by position (C/C++ too). A changed condition whose shape changed is matched by its leaves, i.e., `NETFX_CORE` of `#if !NETFX_CORE` -> `#if !(NETFX_CORE || PORTABLE)`, instead of by position, which mapped `NETFX_CORE` to `(NETFX_CORE || PORTABLE)`.
    - the C/C++ AST diff lost 86 mappings when a changed group was no longer mapped by position; each loss had its own root cause in the model, now fixed, so the mappings come from the model: a rename at the same position whose body differs only by renamed parameters and attributes (linux `fork.c`); the uppercase-type macro skip that dropped the field of a sibling `#if` branch (sqlite `os_win.c`); statements expanded from a macro argument (`MUTEX_LOGIC(...)`) located at the argument instead of the call; out-of-line definitions `C::x` renamed with their declaration in `C` (drill `BitControl.pb.cc`; `CppDiffTest` now diffs the listed files of a case together, so that a source file sees its header); the type and the initializer of a declaration whose type changed (llama.cpp `bool use_mmap = true` -> `llama_load_mode load_mode = LLAMA_LOAD_MODE_MMAP`); a nameless directive (`#error`) in paired branches; and an empty macro in the place of a qualifier, which is now part of the type (sqlite `LONG SQLITE_WIN32_VOLATILE` -> `LONG volatile`).
    - results: the expected files of `CSharpDiffTest` only gain mappings: the changed `#if` conditions of `DynamicUtils.cs` (24) and `DefaultContractResolver.cs` (3), and the tokens of the moved `TransmitFile` of jellyfin `FileWriter.cs` (30); C/C++: openpbs `queue_info.c` gains `int` -> `sched_error_code`.
    - tests: `CSharpFileProcessorTest.directivesBelongToTheModuleClassOrTheirInnermostType`.
  - indexers (done 2026-12-15 in [0e458a6a60](https://github.com/tsantalis/RefactoringMiner/commit/0e458a6a60)): an indexer is its accessors, the methods the compiler generates: `get_Item(int i) : T` and `set_Item(int i, T value)` of `public T this[int i] { get; set; }`, as indexing is a method in C++ (`operator[]`), Kotlin (`operator fun get`) and Python (`__getitem__`). Decided against a new `UMLIndexer` (every member walk, the class diff and new refactoring types would need it, for 43 indexers in the 15,086 corpus files) and against a property named `this[]` (overloads such as `this[int]` and `this[string]` would be two attributes with one name, and attributes have no parameters).
    - model: each accessor is located at its `accessor_declaration`, the getter of an expression-bodied indexer (`this[int i] => a[i];`) at the whole `indexer_declaration`; the accessors take the index parameters, the setter also `value`; an accessor without a body (`get;` of an interface) is an abstract method; an explicit implementation keeps its interface (`IList<T>.get_Item`); the first accessor takes the comments before the indexer (`LangMethodDeclaration.memberPositionInfo`). No link between the accessors and their indexer: the existing accessor link needs a `UMLAttribute`, and nothing would read it.
    - refactorings come with the operations: Rename Parameter, Change Parameter Type, Change Return Type, Extract Method from an accessor.
    - AST diff: `MethodMatcher` maps the indexer around the first two mapped accessors (`public`, `this`, `[ ]`, the `{ }` of the accessor list, the `;` of each accessor); `indexer_declaration` is a method node for the expression-bodied getter, and an expression-bodied indexer and an indexer with accessors map indexer to indexer (the `get { }` around the accessor is added). The `explicit_interface_specifier` of two mapped methods or indexers is mapped too (`IDisposable.` of `void IDisposable.Dispose()`), which no matcher did before: 218 more mapped leaves in four Newtonsoft.Json files of 44bc7ea2.
    - corpus: 63 accessors more (73,918 operations), all with their tree node; 37 more `///` docs taken by a declaration.
    - directives in function bodies (done 2026-12-15 in [6f81eb90a6](https://github.com/tsantalis/RefactoringMiner/commit/6f81eb90a6)): a directive keeps its enclosing `UMLOperation`, and the property accessors count as enclosing functions (before, a directive in `get { }` of a property had none). Two directives are in the same scope when their functions are paired by the class diff (its body mappers and the accessors of its paired properties); only when neither function is paired do the names decide, as before. This applies to C/C++ too. In Newtonsoft.Json 44bc7ea2 `DictionaryWrapper.cs`, where all 28 `#if !(... SILVERLIGHT || WINDOWS_PHONE ...)` lose the same two symbols, 10 `#if`/`#endif` pairs crossed between near-identical property getters (`Keys`/`UnderlyingDictionary`, `Count`/`IDictionary.Keys`) and the overloads `Remove(TKey)`/`Remove(object)`, which left 40 multi-mappings in the AST diff; now each pairs with its own line. The file is in `CSharpDiffTest` (second file of the 44bc7ea2 case), as is jellyfin [be9cb7af2c](https://github.com/jellyfin/jellyfin/commit/be9cb7af2c38c41e466b565f39109489fdfb61aa) `IPHost.cs`, whose unchanged indexer `this[int index]` is fully mapped.
    - type parameter lists (done 2026-12-15 in [5bd046d4df](https://github.com/tsantalis/RefactoringMiner/commit/5bd046d4df)): the class and method matchers map the `<`, `>` and commas of a type parameter list only when it is a `type_parameters` node, and the C# list is a `type_parameter_list`; they now accept both, i.e., `<TKey, TValue>` of `class DictionaryWrapper<TKey, TValue>` and `<T, U>` of `void F<T, U>()` (8 more mappings in 44bc7ea2 `DictionaryWrapper.cs`).
    - test: jellyfin [a36658f6f0](https://github.com/jellyfin/jellyfin/commit/a36658f6f0ed342d8b55dbf7c9ff95fe3abfa818) `QueryParamCollection.cs` in `CSharpDiffTest`: the accessors of `public string this[string name]` become expression-bodied (`get => Get(name); set => Set(name, value);`) and the commented-out code of the setter is deleted; only these edits are unmapped.
  - events (done 2026-12-15 in [a8e53250b7](https://github.com/tsantalis/RefactoringMiner/commit/a8e53250b7)): a field-like event is a field with an `event` modifier, one per declarator and located at it, as fields are (`public event EventHandler A, B;`). An event with accessors is an attribute located at its declaration, as a property, and its accessors are the methods the compiler generates, `add_Changed(EventHandler value)` and `remove_Changed(EventHandler value)`, each located at its accessor, with an explicit implementation keeping its interface (`INotifyPropertyChanged.add_PropertyChanged`). The accessors are not linked to the attribute (they are neither a getter nor a setter), and they take only the comments in the event, so that its `///` doc goes to the attribute. An event that gains accessors keeps its attribute, so the two forms pair as one attribute.
    - AST diff: `FieldDeclarationMatcher` takes `event_field_declaration` as the declaration of a field-like event, with its `event` keyword and `;`, and a property or event with accessors as its own declaration, so that a field that becomes a property or an event that gains accessors maps its modifiers (`public static int Count;` -> `public static int Count { get; set; }`, before unmapped); in such a mixed pair the declaration is mapped to the field declaration, not to its declarator.
    - corpus: 300 field-like events and 10 events with accessors (20 accessors), all with their tree nodes; 162 more `///` docs taken by a declaration (1,188 left).
    - test: jellyfin 9fff4b060e gains the mappings of its unchanged events (`HasPendingRestartChanged`, `HasUpdateAvailableChanged`, the moved `WebSocketConnected`) and maps the properties that become fields declaration to declaration (`public ISessionManager SessionManager { get; private set; }` -> `private readonly ISessionManager _sessionManager;`). Left: in `FileWriter.cs` the model pairs two attributes with `_logger` (the moved field of `WebSocketSharpResponse` and the removed property `Logger`), which now also maps its declaration and `private` twice.
  - extension blocks (done 2026-12-15 in [1ea070e5a5](https://github.com/tsantalis/RefactoringMiner/commit/1ea070e5a5), decided by the user: option A, as unique ids follow from it): each member of `extension<T>(List<T> list) where T : class { ... }` is a static operation of the enclosing class, like a classic extension method. An instance member gets the receiver as its first parameter (none for `extension(Assert)`), every member gets the type parameters of the block, and a property is its accessors `get_P`/`set_P`, as an indexer. The getter of an expression-bodied property is located at the property, the first accessor at its accessor list.
    - AST diff (`MethodMatcher`): two mapped members map their blocks, with the `extension` keyword, type parameters, receiver, constraints and braces. The receiver of a block maps once to the receiver of another block, and to the `this` parameter of every classic extension method that became a member (a multi-mapping, decided by the user), as the type parameters do. A property of a block maps its name and accessor list around its accessors, as an indexer, and a method that became a property maps its name (`GetSettings` -> `Settings`). The `;` of two expression-bodied members maps.
    - corpus: 103 more operations, all with their tree nodes; 457 more `///` docs taken by a declaration (731 left).
    - test: bitwarden server 26057c620e (the whole commit), which splits `RecipeBuilderExtensions` into four classes with extension blocks (Extract Class, Move Method) and turns the getters of `SeederContextExtensions` into extension properties (Rename Method `GetSettings` -> `get_Settings`).
    - fixed along the way, found in the test:
      - a primary constructor, located at its parameters (`class Step(int count, int seed)`), maps its parameters and parentheses, and no longer takes the `///` doc of its type;
      - a record maps its `record` keyword and the `;` of a record without a body (`internal sealed record SeederSettings(...);`);
      - the deconstructed variables of a foreach map their parentheses and commas (`foreach (var (orgUserId, userIndex) in ids)`);
      - a getter covering a declaration or assignment is a replacement candidate when the other statement accesses its property, for all languages (`var progress = context.GetProgress();` -> `var progress = context.Progress;`, `ReplacementAlgorithm.getterReplacedWithAttribute`), and in C# the AST diff maps the getter to the property access in order, also when a statement has several (`BodyMapperMatcher.matchGettersReplacedWithAttributes`; not in Java, whose curated data keeps a field access and a getter call apart, spring-roo 0bb4cca1).
    - left: a block split into two blocks maps its receiver only to the receiver of the first block.
- [ ] 8. Dataset + `TestCSharpDatasetRefactorings` + `CSharpDiffTest`
  - VRRefMiner benchmark (`TestCSharpDatasetRefactorings`, oracle in `src/test/resources/oracle/csharp-dataset/data.json`): the 246 commits of its replication package, of which 2 are excluded because their repository is empty on GitHub. All 244 are validated as an instance oracle (decisions above). The detector issues found are numbered ISSUE-1 to ISSUE-78 in the benchmark notes.
  - accuracy on the 244 commits:

    | Date | Commit | TP | FP | FN | Precision | Recall |
    |:--|:--|--:|--:|--:|--:|--:|
    | 2026-12-16 | [44e9387a68](https://github.com/tsantalis/RefactoringMiner/commit/44e9387a68) | 2,241 | 397 | 411 | 0.850 | 0.845 |
    | 2026-12-16 | [d7a57dbc5c](https://github.com/tsantalis/RefactoringMiner/commit/d7a57dbc5c) | 2,305 | 329 | 409 | 0.875 | 0.849 |
    | 2026-12-16 | [8a603f4293](https://github.com/tsantalis/RefactoringMiner/commit/8a603f4293) | 2,336 | 331 | 393 | 0.876 | 0.856 |
    | 2026-12-17 | [1d59af76dd](https://github.com/tsantalis/RefactoringMiner/commit/1d59af76dd) | 2,453 | 319 | 276 | 0.885 | 0.899 |
    | 2026-12-17 | [0d707c1de2](https://github.com/tsantalis/RefactoringMiner/commit/0d707c1de2) | 2,468 | 301 | 276 | 0.891 | 0.899 |
    | 2026-12-17 | [44f2731856](https://github.com/tsantalis/RefactoringMiner/commit/44f2731856) | 2,487 | 281 | 277 | 0.898 | 0.900 |
    | 2026-12-17 | ISSUE-49 relabel | 2,493 | 275 | 271 | 0.901 | 0.902 |
    | 2026-12-17 | [5bc83e6afa](https://github.com/tsantalis/RefactoringMiner/commit/5bc83e6afa) | 2,497 | 275 | 267 | 0.901 | 0.903 |
    | 2026-12-17 | [db00f238e7](https://github.com/tsantalis/RefactoringMiner/commit/db00f238e7) + review relabels | 2,556 | 263 | 235 | 0.907 | 0.916 |
    | 2026-12-17 | [1994aa1208](https://github.com/tsantalis/RefactoringMiner/commit/1994aa1208) | 2,557 | 263 | 234 | 0.907 | 0.916 |
    | 2026-12-18 | [fe7b7f572f](https://github.com/tsantalis/RefactoringMiner/commit/fe7b7f572f) | 2,560 | 250 | 231 | 0.911 | 0.917 |
    | 2026-12-18 | [59659cac2e](https://github.com/tsantalis/RefactoringMiner/commit/59659cac2e) | 2,563 | 245 | 228 | 0.913 | 0.918 |
    | 2026-12-18 | [a1267ea85b](https://github.com/tsantalis/RefactoringMiner/commit/a1267ea85b) | 2,564 | 244 | 227 | 0.913 | 0.919 |
    | 2026-12-18 | [82f82b49c0](https://github.com/tsantalis/RefactoringMiner/commit/82f82b49c0) | 2,572 | 244 | 219 | 0.913 | 0.922 |
    | 2026-12-18 | ISSUE-7 relabels | 2,580 | 236 | 219 | 0.916 | 0.922 |
    | 2026-12-18 | [caf791ccb9](https://github.com/tsantalis/RefactoringMiner/commit/caf791ccb9) (descriptions only) | 2,580 | 236 | 219 | 0.916 | 0.922 |
    | 2026-12-18 | [bf65fcac97](https://github.com/tsantalis/RefactoringMiner/commit/bf65fcac97) | 2,581 | 235 | 218 | 0.917 | 0.922 |
    | 2026-12-18 | [7ba342a34d](https://github.com/tsantalis/RefactoringMiner/commit/7ba342a34d) | 2,588 | 224 | 211 | 0.920 | 0.925 |
    | 2026-12-18 | ISSUE-65 relabels (CTP counted as TP) | 2,590 | 222 | 209 | 0.921 | 0.925 |
    | 2026-12-18 | [67ed5ebe2d](https://github.com/tsantalis/RefactoringMiner/commit/67ed5ebe2d) (CTP counted as TP) | 2,594 | 222 | 205 | 0.921 | 0.927 |
    | 2026-12-18 | [76307652c3](https://github.com/tsantalis/RefactoringMiner/commit/76307652c3) (CTP counted as TP) | 2,594 | 216 | 205 | 0.923 | 0.927 |
    | 2026-12-18 | [b635b581e9](https://github.com/tsantalis/RefactoringMiner/commit/b635b581e9) (CTP counted as TP) | 2,594 | 205 | 205 | 0.927 | 0.927 |
    | 2026-12-18 | [3b0beff27e](https://github.com/tsantalis/RefactoringMiner/commit/3b0beff27e) (CTP counted as TP) | 2,597 | 197 | 202 | 0.929 | 0.928 |
    | 2026-12-18 | [f1bb518e22](https://github.com/tsantalis/RefactoringMiner/commit/f1bb518e22) (CTP counted as TP) | 2,603 | 188 | 202 | 0.933 | 0.928 |
    | 2026-12-18 | [6438472d90](https://github.com/tsantalis/RefactoringMiner/commit/6438472d90) (accessor type changes `get_Id`, `set_Id`, `get_Instance` labelled TP; CTP counted as TP) | 2,606 | 188 | 202 | 0.933 | 0.928 |
    | 2026-12-19 | ISSUE-87 relabel (commit 220: `SetRumble` is an Extract And Move, as in notepad-plus-plus `e85c3541` of the C/C++ dataset; CTP counted as TP) | 2,603 | 191 | 204 | 0.932 | 0.927 |
    | 2026-12-19 | [03850171c5](https://github.com/tsantalis/RefactoringMiner/commit/03850171c5) (CTP counted as TP) | 2,605 | 188 | 202 | 0.933 | 0.928 |
    | 2026-12-19 | [d9a24fc78a](https://github.com/tsantalis/RefactoringMiner/commit/d9a24fc78a) (CTP counted as TP) | 2,606 | 188 | 202 | 0.933 | 0.928 |
    | 2026-12-22 | [181cd28b12](https://github.com/tsantalis/RefactoringMiner/commit/181cd28b12) (from here on, the counts asserted by `TestCSharpDatasetRefactorings`) | 2,581 | 177 | 200 | 0.936 | 0.928 |
    | 2026-12-23 | [31b0b26fd5](https://github.com/tsantalis/RefactoringMiner/commit/31b0b26fd5) | 2,591 | 171 | 192 | 0.938 | 0.931 |
    | 2026-12-23 | [1e2509226b](https://github.com/tsantalis/RefactoringMiner/commit/1e2509226b) | 2,592 | 170 | 191 | 0.938 | 0.931 |
    | 2026-12-23 | statement matches of extracted and inlined code (commit 165: Extract Method `UpdateActionIcon` detected and labelled TP) | 2,593 | 170 | 191 | 0.938 | 0.931 |
    | 2026-12-26 | an assignment and the declaration of another variable calling the same function without any variable in common do not match (commit 206: 4 false Extract Method `TryGet...`) | 2,593 | 166 | 191 | 0.940 | 0.931 |
    | 2026-12-26 | a new method that only returns its parameter is not extracted (commit 213: false Extract And Move Method `GetNewSetValue`) | 2,593 | 165 | 191 | 0.940 | 0.931 |
    | 2026-12-27 | an expression moved to a new method and replaced with its call is matched with the returned expression (commit 56: Extract Method `CreateSkirtsClothingCategoryButton` and `CreateGlassesClothingCategoryButton`, commit 91: Rename Method and Change Return Type `OnTextWrite`, commit 150: Extract And Move Method `GetRelativeBeatTime`; the omitted `: void` of four labels is added) | 2,598 | 165 | 186 | 0.940 | 0.933 |
    | 2026-12-27 | [bcab8e9a7b](https://github.com/tsantalis/RefactoringMiner/commit/bcab8e9a7b): the members of an object initializer are arguments of the creation (EditorXR 29eff1b5: false Extract Variable `iVec`) | 2,598 | 164 | 186 | 0.941 | 0.933 |
    | 2026-12-27 | the list of arguments of an attribute is compared too: 4 new Modify Annotation, 3 of them correct (`[Range(0.01f, 1)]` -> `[Range(0f, 1)]`), and 1 following a false Rename Class (GTFO_VR_Plugin 232a1fe7) | 2,601 | 165 | 186 | 0.940 | 0.933 |
    | 2026-12-27 | a class whose methods are identical except for their names is preferred to one that shares only method names (GTFO_VR_Plugin 232a1fe7: `InjectRemoveCrosshair` -> `InjectRemoveCrosshairDot` with `Prefix` -> `Postfix`, and not -> `InjectAimSpreadInVR`) | 2,604 | 162 | 184 | 0.941 | 0.934 |
    | 2026-12-28 | a replaced call is not a rename when the called method still exists in both versions (EditorXR 32ebfdc9: `DropHeldObjects` -> `SuspendHoldingObjects`), and a method that only returns its parameter is not a renamed version of another method (Zinnia.Unity cea6537b: `IncrementGlobal` -> `GetNewSetValue`) | 2,604 | 155 | 184 | 0.944 | 0.934 |
    | 2026-12-30 | a variable that the old statement already declares with the same initializer in the body of a lambda is not extracted (VRCOSC 446b7275: false Extract Variable `instance`) | 2,604 | 154 | 184 | 0.944 | 0.934 |
    | 2026-12-30 | a variable whose declaration moved to the extracted method is not inlined in the statement calling that method (VR-Infinite-Gesture bb0bfdbf: Extract And Move Method `GetGesture`, and not Inline Variable `output`; the Move Code to `Gallery.Start` is missed, because the methods of `LineCapture` now move to two classes) | 2,603 | 154 | 185 | 0.944 | 0.934 |
    | 2026-12-30 | a variable that exists in both versions is not extracted when an unmatched old statement contains its new value (BeatSaberSongBrowser 66fbe371: false Extract Variable `hash`) | 2,603 | 153 | 185 | 0.944 | 0.934 |
    | 2026-12-31 | the branches of the same `if` statement are different positions (VRTK d4fb9fcd: missed Rename Variable `dir` -> `firstDirection` and `dir2` -> `secondDirection`, added to the dataset) | 2,605 | 153 | 185 | 0.945 | 0.934 |
    | 2026-12-31 | a commented-out statement does not match a different statement, and a condition does not merge with the opposite condition (EditorXR 32ebfdc9: false Merge Conditional, false Rename Variable `otherRayHasObject` -> `length` and `position` -> `scaleFactor`, missed Rename Attribute `dragObjects` -> `previewObjects`, added to the dataset) | 2,606 | 151 | 185 | 0.945 | 0.934 |
    | 2027-01-01 | code extracted from an inlined method is found also when the method is inlined within its class (SmartCodesignVR 348c0edf: Inline Method `AddIOArrow`, Extract Method `CreateIOArrow` and Rename Variable `newIOArrow` -> `newArrow`, added to the dataset) | 2,609 | 151 | 185 | 0.945 | 0.934 |
    | 2027-01-01 | the types of the arguments of a call are inferred from the calling method, and a call replaced with an unrelated call is no evidence of an extraction (cube-arena 302ac970: Extract And Move Method `MoveToServer`, elite-vr-cockpit 2ca2f323: Extract And Move Method `SetHatDirection` in place of a false Move Code, TournamentAssistant 4cd81f1d: Rename Method `ReadCallback` -> `ReceiveLoop`, added to the dataset) | 2,616 | 150 | 184 | 0.946 | 0.934 |
    | 2027-01-01 | a receiver declared with `var` is no longer a type conflicting with the class of the extracted method (EditorXR f72cd0bb: Extract And Move Method `StartScaling` and `TransferTo`, NotReaper 77378771: `GetHoldParticles`, VRCOSC 4eff3662: `InternalDeserialise`), two missed Extract And Move Method labels are added (VRCOSC 4eff3662) | 2,622 | 150 | 184 | 0.946 | 0.934 |
    | 2027-01-01 | a part of a statement moved to a new method of another class is an extraction (VRCOSC 4eff3662: Extract And Move Method `InternalSerialise` and `InternalIsDefault`) | 2,624 | 150 | 182 | 0.946 | 0.935 |
    | 2027-01-01 | a new method returning everything in the expression replaced with its call, and possibly more, is an extraction (vhvr-mod da379c3d: Extract Method `TemporaryDisableTwoHandedWield`) | 2,625 | 150 | 182 | 0.946 | 0.935 |
  - fixes from the benchmark:
    - [f9a7f0630d](https://github.com/tsantalis/RefactoringMiner/commit/f9a7f0630d): a file starting with a byte order mark loses its first `#if`/`using` line (C#, C/C++, Kotlin), and code starting with `??` threw an exception.
    - [44e9387a68](https://github.com/tsantalis/RefactoringMiner/commit/44e9387a68): the module class of a file was paired with a class named after the file (ISSUE-1).
    - [d7a57dbc5c](https://github.com/tsantalis/RefactoringMiner/commit/d7a57dbc5c): stream call names per language (C# `ForEach*` and LINQ), so a foreach replaced by a `ForEach*`/LINQ call is a Replace Loop With Pipeline instead of a Parameterize Variable of the foreach variable (ISSUE-26, 55 FPs); lambda parameters are not parameters, and an implicitly typed lambda parameter has no type.
    - [8a603f4293](https://github.com/tsantalis/RefactoringMiner/commit/8a603f4293): void methods have a void return parameter, so Change Return Type to or from void is reported, and descriptions print `: void` as in Java (ISSUE-3).
    - [1d59af76dd](https://github.com/tsantalis/RefactoringMiner/commit/1d59af76dd): a field replaced by a same-named property whose getter returns a new field is paired with that backing field (Rename Attribute, access change, annotations, Encapsulate Attribute through the property accessors); C# auto-properties and Kotlin properties are marked as properties (`UMLAttribute.isProperty`) and keep their pairing; the replacing property is no target of a move, pull up or merge (117 FNs recovered, 12 FPs removed, no TP lost).
    - [0d707c1de2](https://github.com/tsantalis/RefactoringMiner/commit/0d707c1de2): of the 18 rows with a repeated description, 15 are distinct instances where several elements merge into one (a pull up from two subclasses, merged duplicated code) and are relabelled TP; the 3 true duplicates are fixed: the Move Source Folder of the identical files joins the one of the changed files between the same folders, and a reference to a removed attribute is inlined from one attribute only, not also from a same-named attribute of another class.
    - [44f2731856](https://github.com/tsantalis/RefactoringMiner/commit/44f2731856): an operation of a merged class already moved to the merged class is not looked up again in the original class, so a constructor is not paired also with a new delegating constructor. ISSUE-48 itself is an oracle correction: members of merged classes are moves, as in the Java and Kotlin merge oracles (commit 100 re-validated).
    - [5bc83e6afa](https://github.com/tsantalis/RefactoringMiner/commit/5bc83e6afa): a renamed field moved into an extracted superclass is a Move And Rename Attribute, as in the Java oracles (spring-security `fcc9a34356`, geoserver `e78cda0fcf`, TSE hadoop `1336c362e5`), so commit 100 is relabelled (6 FPs to TP, 6 Pull Up FNs removed); the renamed fields of the second subclass are reported too: candidates from different subclasses of the target class are not alternatives when the rename is referenced in code moved from the same subclass, and an added or removed class of the global namespace is found by its name (`isSubclassOf` missed `BeatScanner : AudioScanner`), unlike a module class named after its file. `beatScanToken` stays an FN: it is referenced only in `BeatScanner.Start(List<double>)`, which was not pulled up.
    - [1994aa1208](https://github.com/tsantalis/RefactoringMiner/commit/1994aa1208): an Extract And Move reached through an existing method is detected: when a method no longer calls the moved code directly, the search follows the call that stands where the code was (a statement in a mapped block whose old counterpart keeps the unmapped statements) into the existing method it calls, and one more level through added operations; the candidate may map only statements the method left unmapped (`UMLModelDiff.invocationsReachedThroughReplacingCall`). Commit 132: the `try` body of `OnSongLoaderLoadedSongs` (L237-L238) moved to `SongBrowserModel.UpdateSongInfos()`, reached through `UpdateSongList()` -> `_model.UpdateSongLists(true)`. Only commit 132 changes on the benchmark; the other oracles and tests are unchanged.
    - [fe7b7f572f](https://github.com/tsantalis/RefactoringMiner/commit/fe7b7f572f): methods were paired greedily in declaration order, so an earlier method took a partner that a later method matches better. Now a better partner with a related name (one name contains the other) keeps it: within a class, `UMLAbstractClassDiff.betterMatchForAddedOperation` works in both directions (the old name and body contain the new ones, or are contained in them: `SetGlobal()` -> `SetGlobalTargetValue()` with a null guard added, not `IncrementGlobal()`, commit 213); across classes, `UMLModelDiff.betterMatchWithRelatedName` leaves the partner to the method with more exact statement matches (`LocalVectorToWorldVectorWithoutRotation()` -> `LocalVectorToWorldVector()`, not `CalculateLeftPaddingOfChildTextLabel()`, commit 207). The statement mappings were right; only the pairing order was wrong. Only commits 207 and 213 change (13 FPs gone, 3 FNs found); the other tests are unchanged.
    - [59659cac2e](https://github.com/tsantalis/RefactoringMiner/commit/59659cac2e) (ISSUE-67, statement mappings): two assignments of renamed targets were crossed, `locking.getLocked = m_LockModule.IsLocked;` -> `locking.setLocked = m_LockModule.SetLocked;` (one letter apart) instead of -> `locking.isLocked = m_LockModule.IsLocked;`, so the attribute renames of `ILocking` were crossed too (commit 165). An alternative mapping that assigns the identical value to a renamed target is now admitted when the best one assigns another value (`LeafMapping.identicalAssignedValue`, like the existing rule for declaration names), and the statement it leaves takes its remaining assignment candidate. Only commit 165 changes (6 FPs gone, 3 FNs found); the other tests are unchanged. Left: `SelectionTool` calls its delegate properties (`getLocked(x)` -> `isLocked(x)`), a method-call replacement that is not taken as rename evidence, so its renames are still reported as a Move And Rename to `LockUI`.
    - [a1267ea85b](https://github.com/tsantalis/RefactoringMiner/commit/a1267ea85b) (ISSUE-67, calls of function-typed attributes): a call whose only change is its name, without receiver and with the same arguments, is a reference to a renamed attribute when both names are attributes, not operations, of their classes (`VariableReplacementAnalysis.calledAttributeRenamed`), i.e., `getLocked(newHoverGameObject)` -> `isLocked(newHoverGameObject)` for the C# property `Func<GameObject, bool> getLocked` renamed to `isLocked` (commit 165: Rename Attribute in `SelectionTool` instead of a Move And Rename to `LockUI`). Only commit 165 changes. Left: `toggleLocked` -> `setLocked` of `SelectionTool`, which only the renamed interface member of `ILocking` supports.
    - [82f82b49c0](https://github.com/tsantalis/RefactoringMiner/commit/82f82b49c0) (ISSUE-67, attribute renames inferred from related classes): like the operations with matching signatures in `inferMethodSignatureRelatedRefactorings`, a removed and an added attribute of a class are renamed as a superclass, an implemented interface or a subclass renamed an attribute with the same name and type to the same name and type (`UMLModelDiff.inferAttributeRenames`), unless the attribute is declared by a constructor parameter (including Kotlin primary constructors, whose changes the constructor reports) or the class replaces an access to the removed attribute with something else in its own code. Commits 58, 130, 155, 165 and 208: 8 FNs found, i.e., `toggleLocked` -> `setLocked` of `SelectionTool` as in `ILocking`, the interface properties renamed as in their implementations; no FP. Without the inheritance condition, unrelated classes copied renames (jetty `HpackEncoder`, okhttp `MockResponse.Builder`); without the constructor condition, leakcanary 50b3d175 copied a split property; without the own-code condition, `PointerData` copied the wrong `Details -> EndPoint` of `IPointerResult`.
    - [58b1b1eca2](https://github.com/tsantalis/RefactoringMiner/commit/58b1b1eca2) (performance, comments before declarations): deciding whether a comment precedes a declaration copied all the text between them and searched it with a regular expression, for every comment and declaration of a file, so the files of commit 54 (`LSLSystemAPI.cs`, 17,681 lines) took 70 s to read. The text is now scanned backwards from the declaration and stops at the first code (`UMLModelAdapter.precedesDeclaration`, same rule for C# and Python). Commit 54: 71.8 s -> 6.8 s CPU, 65.6 s -> 1.7 s wall; all 244 commits in one JVM: 164 s -> 81 s CPU, 87 s -> 18 s wall; same refactorings.
    - [caf791ccb9](https://github.com/tsantalis/RefactoringMiner/commit/caf791ccb9) (ISSUE-2, ref and out parameters): they were in the model (parameter kinds `inout` and `out`), but `UMLOperation.toString`, `toQualifiedString` and `getKey` printed only the parameters of kind `in`, so `bool GetValue<T>(out T returnValue)` printed as `GetValue() : bool` and a last `out` parameter as `TryGetFocusDetails(pointer IMixedRealityPointer, )`. All parameters are printed now, the modifier staying in the kind, and `UMLOperation.equals`/`hashCode` compare the parameter kinds, so the overloads `Foo(int x)` and `Foo(ref int x)` are different operations. 42 descriptions in 16 commits changed, no detection; the 4 FNs of commit 97 (a generic `GetValue<TOut>()` replacing the overrides) are a separate detection gap (ISSUE-82).
    - [bf65fcac97](https://github.com/tsantalis/RefactoringMiner/commit/bf65fcac97) (ISSUE-23, generic superclass): a superclass that only gained type arguments, i.e., `AutoConfigureWindow` -> `AutoConfigureWindow<TSetting>` when the base class became generic, counted as a superclass change, so `UMLModelDiff.isSubclassOf` did not follow it and Pull Ups to it were reported as Moves (all languages). It is followed now when its class type is unchanged. Commit 49: `SettingToggle` is a Pull Up Method (1 FP and 1 FN fewer); its four Pull Up Attribute target the properties wrapping the backing fields (ISSUE-83).
    - [7ba342a34d](https://github.com/tsantalis/RefactoringMiner/commit/7ba342a34d) (ISSUE-83, moved fields and backing fields): a field moved to a class that adds a property and the field its getter returns, i.e., `values` and `Values { get { return values; } }`, was paired with the property, as the code of the source class now accesses the property (`settings[x]` -> `Values[x]`). It is paired with the backing field, like a field replaced by a property in its own class (ISSUE-6), in both paths that build attribute moves from rename evidence (`UMLModelDiff.processPairOfAttributes` and the rename candidates of other classes; `UMLClassBaseDiff.addedBackingField`). Commit 49: the four Pull Up Attribute target `values`, `names` and `descriptions`, with their attribute type changes, and the access changes and the duplicate Move And Rename are gone (8 FNs found, 11 FPs removed); no other commit or test changes.
    - [67ed5ebe2d](https://github.com/tsantalis/RefactoringMiner/commit/67ed5ebe2d) (ISSUE-65, superclass outside the commit): a class whose superclass is in a file the commit does not change has no known relation to the classes above it, so its attribute was not moved to an indirect superclass, i.e., `m_Setup` of `InspectorBoolItem : InspectorPropertyItem`, where the unchanged `InspectorPropertyItem` extends `InspectorListItem` (commit 226). Such an attribute is now moved to the class into which the same attribute (name and type) was pulled up from another class (`UMLModelDiff.checkForAttributeMoves`); it is a Move Attribute, as the relation stays unknown, which the benchmark labels CTP (conditional true positive: correct, but the commit lacks the files for the exact type), like the Move Method to an indirect superclass of commit 160. Commit 226: 4 FNs found; no other commit or test changes.
    - [76307652c3](https://github.com/tsantalis/RefactoringMiner/commit/76307652c3) (ISSUE-53, duplicate Extract Superclass): next to the Extract Superclass of all subclasses, i.e., `VirtualControlButtons` from `[VirtualJoystickButtons, VirtualThrottleButtons]`, each subclass was reported once more as `Extract Superclass VirtualControlButtons from class VirtualJoystickButtons`: the Extract Class built from the methods and attributes moved between a class and an added class becomes an Extract Superclass when the added class is its superclass. It is skipped when the added class is the superclass extracted from that class (`UMLModelDiff.extractedSuperclassOf`). Commits 123, 135 and 139: 6 FPs removed; no other commit or test changes.
    - [b635b581e9](https://github.com/tsantalis/RefactoringMiner/commit/b635b581e9) (ISSUE-70, enum members paired with fields): the C# model stored enum members as attributes, so a removed enum constant was paired with a same-named field of a new class, i.e., `ScrollSpeed` of the settings-key enum `ChatBoxTextSetting` with `public Bindable<int> ScrollSpeed` of the new `ChatBoxTextInstance`, giving a Move Attribute, its type and modifier changes and an Extract Class from the enum. Enum members are enum constants now, as in Java, and the rule that renames an attribute keeping a value no other attribute has also pairs enum constants, i.e., `REQUEST_NOT_ALLOW = 2` -> `REQUEST_NOT_ALLOWED = 2`, found before as attributes. VRRefMiner commit 191: 11 FPs gone; no other commit changes.
    - [3b0beff27e](https://github.com/tsantalis/RefactoringMiner/commit/3b0beff27e) (ISSUE-20, moved method that grew): `MakeLauncherScript` moved from `KinematicSubject` to `Logger`, keeping its `File.Exists`/`File.Delete` statements and its `StreamWriter` loop while it now reads its lines from a template file, so its 5 exact mappings were outnumbered by the 15 new statements and the pair was not a move candidate. Its new caller `OnPostprocessBuildFinish` was accepted instead, as the method the code was extracted from, giving a Move And Rename to it, an Extract Method back to `MakeLauncherScript` and 6 more FPs. A pair keeping a name that no other removed or added method has is now a candidate when its mappings outnumber the unmapped statements of the removed method, whatever the moved method gained (`UMLModelDiff.keepsUniqueName`); a name shared by several methods, i.e., `stop()` or `setup()`, gives no such evidence. VRRefMiner commit 43: 8 FPs gone, 3 FNs found; no other commit changes. Java oracle drill `00aa01fb`: the Move Method of `createExceptionOnBit` is found and its 3 parameter changes are added as TPs.
    - [f1bb518e22](https://github.com/tsantalis/RefactoringMiner/commit/f1bb518e22) (ISSUE-85, in-class rename winning over a move keeping the name): `HandleSrErrors` moved from `UnifiedLibManager` to `SRanipalTrackingInterface`, but `checkForOperationSignatureChanges` runs before the moves between common classes are known, so it was renamed to `FindAndInitRuntimes`, which was extracted from `UnifiedLibManager.Initialize`, and also reported as extracted from `SRanipalTrackingInterface.Initialize`. A removed method whose name no other method of the previous model has, and which an added method of another class keeps with more exact matches, is not renamed or inlined (`UMLAbstractClassDiff.movedKeepingUniqueName`, `InlineOperationDetection`). The false extraction rested on `return (eyeError, lipError);` -> `return (eyeEnabled, lipEnabled);`, a rename the parent mapper rejects as inconsistent, while the extraction mapper accepted it although the call passes `eyeError` to the parameter `eyeError`; a variable passed to an extracted method under its own name, whose declaration the parent mapper keeps, is now renamed only to its parameter (`ReplacementAlgorithm.passedToAnotherParameter`). With it, `MappingOptimizer` keeps a parent mapping that makes the same call with the same receiver as before and that the extracted method does not make, instead of taking it for the call site of the extracted code (closure-compiler `545a7d02`, not jgit `ec3d919a` whose call moved into the overload). Fixed with it: a field initializer of an extracted class no longer replaces the mapping of a statement whose assigned value it only contains (`UMLModelDiff.assignedValueOfStatement`), and the statements of a removed C++ destructor moved to an added function are Move Code, like a removed Java constructor moved to a Kotlin initializer (notepad++ `5c181318`, `~DIBSection` -> `GDIBitMap::Release`). VRRefMiner commit 196: 10 FPs gone, the Move Method of `HandleSrErrors` and the Extract Method of `FindAndInitRuntimes` found, 4 more TPs and 1 FP; commit 132: the 4 TPs of the rename reading of `ProcessSongList` are replaced by its Move Method to `SongBrowserModel`, with its return type and access changes, and the Extract Method of `UpdateSongList` from `CreateSortButton`; the extractions from its 2 other call sites are new FNs; no other commit changes. C++ dataset: the wrong Rename `BrushColour` -> `GDIBitMap::Release` is gone and the Move Method of `BrushColour` is added as TP.
    - [6438472d90](https://github.com/tsantalis/RefactoringMiner/commit/6438472d90) (property getter return type without a location): the getter of a property with a body or an expression body had no position for its return type, so the Change Return Type of an accessor whose property changed type, i.e., `get_Id() : int` -> `get_Id() : ulong` of `public ulong Id { get { return id; } set { id = value; } }`, threw a NullPointerException in `toJSON()`. The dump driver of the benchmark stopped at the exception, which hid these detections and the ones after them (`set_Id`) since the first run. The getter's return type is now located at the property's type, as for indexer getters. VRRefMiner commits 12 and 121: 3 accessor type changes labelled TP, as an accessor with a body is reported next to its property (ISSUE-7). `TestCSharpDatasetRefactorings` (2,573 TP, 179 FP, 202 FN by distinct description per commit) runs in the GitHub CI from this commit on.
    - [03850171c5](https://github.com/tsantalis/RefactoringMiner/commit/03850171c5) (ISSUE-87, a method kept as a delegate to its moved copy): `XRInput.SetRumble(XRControllerActionSide, ...)` of commit 220 became `SetRumble(XRControllerRumbleSide, ...) => singleton.api.SetRumble(...)`, and its body moved to the override `InputManager_Old.SetRumble`. The old and the new `XRInput.SetRumble` were not paired, so the old one was reported as moved to `InputManager_Old`, with its parameter type change and a removed `static`. The only method with a name before and after, with the same return type, is now paired with its old version when it delegates to a new method with the same name in another class (`UMLAbstractClassDiff.delegatesToAnotherAddedOperation`, the counterpart of `delegatesToAnotherRemovedOperation`), which makes the moved body an Extract And Move. Relabelled with the user's OK: the Move Method, the Change Parameter Type of `InputManager_Old.SetRumble` and the Remove Method Modifier `static` are FPs (no longer detected, so removed from the oracle), and the Extract And Move and the Change Parameter Type of `XRInput.SetRumble` are TPs. The same shape is labelled this way in the C/C++ dataset (notepad-plus-plus `e85c3541`, `ScintillaWin::SetCandidateWindowPos` -> `IMContext::SetCandidateWindowPos`), fixed together. A first version accepted a delegation to any added method and broke three Java oracle commits (jbpm `3815f293`, eucalyptus `5a38d0bc`, infinispan `8f446b6d`); the target must have the same name. Only commit 220 changes on the benchmark.
    - [d9a24fc78a](https://github.com/tsantalis/RefactoringMiner/commit/d9a24fc78a) (ISSUE-88, an empty method filled in): the empty `GestureRecognizer.Load()` of commit 240 became `Load(string filename)`, loading the neural network that `LineCapture.Start()` used to create. The two were not paired, so once object creations became call sites of the constructors code is extracted to (for the C/C++ dataset, opencv `37f3c753`), the new constructor `GestureRecognizer(filename)`, which calls `Load(filename)`, turned the network setup into an Extract And Move of `Load` and hid the curated Move Code of `renderPool` to `Gallery.Start()`. `UMLAbstractClassDiff` now pairs the only method with a name before and after whose old body is empty, with the same declared return type (R23 Add Parameter `filename` added as TP).
    - [31b0b26fd5](https://github.com/tsantalis/RefactoringMiner/commit/31b0b26fd5) (ISSUE-5, backing fields of renamed properties; ISSUE-9, struct modifiers):
      - a field replaced by a property with another name was paired with the property, i.e., `public bodyRepresentationFacade` with `BodyRepresentationFacade { get { return _bodyRepresentationFacade; } }` (commit 1), as the rule of ISSUE-6 needs the same name. When the rename evidence names the property, the field is now paired with the field the property returns (`UMLAbstractClassDiff.addedBackingField`).
      - when a property is renamed, its backing field is renamed with it, i.e., `m_HandleFlags` -> `m_SelectionFlags` of `handleFlags` -> `selectionFlags` (commit 7), also when its type changes (`UMLAbstractClassDiff.renamedBackingField`).
      - a struct is not implicitly `final`, so class <-> struct changes report no Add/Remove Class Modifier `final` (commits 23, 33, 151).
      - 8 FNs found and 6 FPs removed; `_head` -> `viewers` (commit 32, Rename Attribute and Change Attribute Type) added as TPs with the user's OK.
      - AST diff: the `///` lines at the start of a file are one Javadoc in the model (`CSharpModelAdapter.addFileDocumentation`), as they are one comment in the tree, so the license header of commit 32 is matched.
  - causes of the remaining errors, from a review of the FP and FN rows against the source (2026-12-23; rows of the validation sheet, before the fix above: 188 FPs, 202 FNs):

    | Cause | FP | FN |
    |:--|--:|--:|
    | methods paired wrongly or missed, with their parameter changes | 62 | 89 |
    | attribute rename missed or wrong | 19 | 38 |
    | class split, merged, renamed or moved wrongly | 22 | 26 |
    | variable extracted, inlined or renamed without evidence | 36 | 11 |
    | backing fields and properties (8 FNs, 3 FPs fixed above) | 5 | 26 |
    | same class, file moved to another folder | 9 | 5 |
    | partial classes, members "moved" to the same class | 8 | 0 |
    | struct modifiers (3 FPs fixed above), module class, local functions, `@name`, `.3f`/`0.3f` | 8 | 5 |
    | Move Code within a method or on trivial statements | 9 | 2 |
    | conditionals | 10 | 0 |

  - the `await` of `await foreach` and `await using` (done 2026-12-17 in [faef09d5b7](https://github.com/tsantalis/RefactoringMiner/commit/faef09d5b7)): `BodyMapperMatcher` maps it with the `foreach`/`using` keyword of the mapped statement; it was deleted and inserted while its loop was mapped (jelly-leon 12f718e7 `RefreshCleanNames.cs`, one mapping added to its expected file).
  - Replace Method With Property / Replace Property With Method (ISSUE-40, done 2026-12-17 in [db00f238e7](https://github.com/tsantalis/RefactoringMiner/commit/db00f238e7)): new refactoring types for C# and Kotlin (and Java-to-Kotlin migrations, which reported Move Code before), one per method, in both directions. A removed method is paired with the getter or setter a property gained (and a property accessor with an added method) when the signatures fit the accessor (getter: no parameters and the property type; setter: one parameter of the property type, void) and the bodies match, also when a helper was extracted from them: such an extract counts only if the expressions it turns into parameters are the arguments of its call. The refactoring extends `MoveCodeRefactoring`, so the AST diff maps the statements of the method and the accessor. `UMLClassBaseDiff.checkForMethodsReplacedWithProperties` runs before the method renames.
    - fixed with it: C# literals get the C# types `bool` and `string` (`OperationInvocation`), so `GetBooleanConfigValue(Keys.X, false)` matches `bool defaultValue`; and when another added method has as many call sites, one call site stands for all only if all call sites pass the same arguments, otherwise each call site is checked (`ExtractOperationDetection`, all languages; SmartCodesignVR 348c0edf extracted the loop instances of `SetIOStatementFieldColor(i, LIGHT_BEIGE)` only before the literal fix).
    - results: VRRefMiner commit 79 reports the 6 methods that became properties and the extracted `Get/SetBooleanConfigValue`; the literal fix recovers 17 FNs (commits 59, 109) and changes 100, 132, 135, 148, 154 and 200. The user reviewed the changed rows (ternary initializers holding the old argument are Extract Variable; commit 132 extracts TP; commit 135 Move Code `Update()` -> `ClearGrabbers` FP, an accidental match; two missed Extract Variable `destinationPosition` in commit 148; commit 132 is a Rename Method `ProcessSongList` -> `UpdateSongList` plus Extract And Move, as the call sites show, so ISSUE-55 is closed). Kotlin dataset: 7 new TPs (leakcanary 41c69a5d, 9e84be45, i.e., `fun classSequence()` -> `val classes`); TSE dataset: 6 new TPs (hadoop 87fb9777, ba7faf90, Change Variable Type at the other call sites of `assertRangeListSize`); J2K okhttp: `return http2Connection != null;` maps to the expression body of the `isMultiplexed` getter.
  - object creations (done 2026-12-27). A creation with a written or implied type is an `ObjectCreation`; an object without a type is an anonymous class:

    | C# | Model | Same as |
    |--|--|--|
    | `new T(a)`, target-typed `new(a)` | `ObjectCreation` with the argument `a`; the type of `new(a)` is not written, so it is an `InferredType` | Java |
    | `new T { A = 1, [k] = v }`, `new(a) { A = 1 }` | `ObjectCreation` whose arguments are those in the parentheses followed by the text of each member, i.e., `A = 1` and `[k] = v` | the fields of a Rust `T { a: 1 }` |
    | `new List<T> { x, y }` | `ObjectCreation`; the elements are expressions of the statement, but not arguments | |
    | `new { A = 1, b.C }` | `UMLAnonymousClass` with the attributes `A` and `C` (the name of `b.C` is implied by its value), linked to the statement through its `AnonymousClassDeclarationObject`; there is no `ObjectCreation` | Python dictionaries, TypeScript object literals |

    - [bcab8e9a7b](https://github.com/tsantalis/RefactoringMiner/commit/bcab8e9a7b): two creations can be compared by the members they set. EditorXR 29eff1b5 matches `IntVector3 iVec = new IntVector3 { … }` with `Vector4i iVec = new Vector4i { … }` in the moved method `SnapToGrid`, and no longer reports a false Extract Variable `iVec`.
    - [f7316155c9](https://github.com/tsantalis/RefactoringMiner/commit/f7316155c9): an anonymous object is built as a `LangDictionaryLiteral`, so it uses the code of the Python dictionaries (`LangVisitor.createAnonymousClass`). A member name is not a variable of the statement, while a Python key is an expression (`CSharpLangVisitor.visitDictionaryKey`). The text of a target-typed `new() { A = 1 }` keeps its parentheses; it was the same as the text of an anonymous object.
    - [383bbb148b](https://github.com/tsantalis/RefactoringMiner/commit/383bbb148b) (Python and C#): the body of an expression lambda is kept also when it is a literal, a collection or an anonymous object, i.e., `x => true`, `_ => 0`, `b => (b.Min, b.Max)`, `x => new { Name = x }`. Such lambdas had no expression, so their bodies were never matched.
    - results: the last two change no refactoring in the 246 dataset commits and the 140 C# commits of sem-jiff, and no expected AST diff; they add statement matches of lambda bodies. In jellyfin 2644163f, `new { g.Key.CleanValue, … }` matches `new { g.Key.Year, … }` in the extracted method `CountByProductionYear`.
    - tests: `CSharpFileProcessorTest.objectInitializerMembersAreArguments`, `TestPythonAttributeLambda.testLambdaReturningLiteral`.

Open items found along the way:
- the license header comments before a `#if` that wraps a whole file (Newtonsoft.Json, i.e., `ExpressionValueProvider.cs`) are unmapped in the AST diff, also at HEAD (step 7). The comments outside the types now belong to the top-level types, which maps the license headers of `DynamicUtils.cs` and `DefaultContractResolver.cs`; `ExpressionValueProvider.cs` is not rechecked.
- the attributes of properties are not in the model (`[JsonProperty] public int P { get; set; }` has no annotation), also at HEAD (step 7).
- `MissingIdenticalNonAmbiguousSubtrees` maps the identical statements of two blocks the model did not pair (a commented-out method's body to the added method's) in C#, C++ and TypeScript, but not in Java (step 6): `TreeUtilFunctions.isStatement` compares with Java's `Block` only.
- jellyfin `12e93a002c` (seen in step 4): the paging methods `Get{Movie,Series}RecommendationsPageAsync` became the async enumerables `Get{Movie,Series}RecommendationsAsync` of the same class, and the callers' page loop became a `MoveNextAsync` loop. RefactoringMiner reports 2 Extract And Move Method, 2 Move And Inline Method and 2 Rename Variable, which are false positives:
  - each Extract And Move maps only the caller's `foreach` header and its `yield return new SimilarItemReference { … }` to `yield return movie;`, i.e., the whole yielded expression is replaced;
  - each Move And Inline maps only `await EnsureClientConfigAsync()`, to a statement of the new method rather than of the reported target `GetSimilarItemsAsync`.
  They appeared when `yield return` expressions began to print correctly; before, they printed through the Python fallback and did not match. This is about matching rules, not the C# model.

## TL;DR

1. **Grammar.** `antlr/grammars-v4` `csharp/v15` (PR #5283, merged 2026-12-13) covers C# 1 to 15 and is checked against Roslyn.
   - On 15,086 files from 5 repositories it gave **0 syntax errors**. 14,135 of those files (4 repositories) are outside the grammar's own benchmark set.
   - Speed with the Java target, using RefactoringMiner's ANTLR runtime 4.13.2, was 0.8 to 2.1 M tokens/s.
   - It replaces the stub grammar in `extension/base/lang/csharp`, which is the old v6-era grammar.
2. **tree-sitter-c-sharp is not good enough to be the parser.**
   - 0.23.1 (the version GumTree pins) has errors in 7.3% of the files. Most come from collection expressions `[]`.
   - 0.24.0 has errors in 0.43% of the files, all near `#if`. It is also worse on code with many `#if` blocks, has an open regression where one `#if` error makes the whole file an `ERROR` (#501), and has no C# 15 support. It even misparses `union` silently.
   - It is still the right **shape reference** for the AST diff tree, as for Python, TypeScript and C++.
3. **The model is mostly sufficient.** Almost every C# construct has a precedent in an already supported language: Kotlin properties, accessors and extension receivers; C++ structs, operators and preprocessor; Java records and enums; Python and Kotlin patterns and `when`. The real gaps:
   - partial types split across files;
   - indexers;
   - events;
   - `ref`/`out`/`in` parameter kinds;
   - object and collection initializers, and `with` expressions;
   - exception filters;
   - conditional-compilation variants.
4. **LangAST needs to grow a lot.** Today it is shaped by Python:
   - types are an 11-value `TypeObjectEnum`;
   - fields are inferred from `self.x = ...`;
   - there are no generics, properties or declared fields.

   About 30 node kinds and the declaration-level type and modifier information have to be added. Following JDT's concepts (as the RM model already does for Java) keeps the refactoring detection heuristics working unchanged.
5. **Flattener.** `CSharpASTFlattener` (611 lines over LangAST) already exists. It prints statements from nodes, so formatting is normalized by construction. It must cover every new node and print Java-like canonical strings.
6. **Benchmarks.** There is no established C# refactoring oracle. The only labeled C# data found is VRRefMiner's (arXiv 2611.18948, Unity VR, 303 manually labeled commits). We will most likely need our own dataset, built the way the Kotlin and Python datasets were.

## 1. The C# 15 ANTLR grammar

Source: https://github.com/antlr/grammars-v4/tree/master/csharp/v15, PR https://github.com/antlr/grammars-v4/pull/5283.

- **Scope:** C# 8 to 15 on top of v7: nullable reference types, async streams, ranges, recursive/list/relational patterns, switch expressions, records, top-level statements, file-scoped namespaces, raw/UTF-8 strings, `required`/`file`/`scoped`, collection expressions, primary constructors, extension blocks, `field`, null-conditional assignment, partial events/constructors, `closed` classes, `union`, labeled `break`/`continue`, `#!`/`#:` lines.
- **Shape:** 240 parser rules. Binary operators use two left-recursive rules (`null_coalescing_expression`, `shift_expression`), so the parse trees for binary operators are already nested and left-associative. Assignment is `conditional_expression assignment_operator expression`. `nameof(x)` is an invocation.
- **Member-access and call chains are flat**: `primary_expression : primary_expression_start ('!' | bracket_expression | member_access | method_invocation | '++' | '--' | '->' id)*`. The builder and the tree generator must fold `a.b(c)?.d[e]!` into nested nodes, as `CSharpExpressionASTBuilder.visitAdditive_expression` already does for operators. This is the biggest shape task.
- **Predicates:** 28 semantic predicates in `CSharpParserBase` and `CSharpLexerBase` (Java ports included) reproduce Roslyn's scans (`ScanCast`, `ScanTypeArgumentList`, `ParsePattern`, `IsInAsync`, ...). Contextual keywords are tokens that are also accepted by `identifier`.
- **Preprocessor:** the lexer evaluates `#if/#elif/#else/#endif/#define/#undef` itself. A false branch becomes one `SKIPPED_SECTION` token on the hidden channel. Other directives (`#region`, `#pragma`, `#nullable`, ...) are on a `DIRECTIVE` channel; the `#` character itself is skipped. Comments are on `COMMENTS_CHANNEL`, so comment extraction can read the token stream, as `PythonFileProcessor.comments` does.
- **Things to patch when vendoring:**
  - Both Java base classes read options from `System.getProperty("sun.java.command")`, i.e. the JVM's command line, which inside RefactoringMiner is the Gradle worker's or the CLI's. Replace this with an explicit API (`addSymbol`, `noSemantics`).
  - Add a `package` declaration (the classes are in the default package).
  - Use `extension.base.Utf16CharStream` for UTF-16 offsets (as for Python).
  - Handle the BOM.
  - Generate with ANTLR 4.13.2 to match the runtime in `build.gradle`.

### Measured on our machine

Harness: `Corpus.java` (SLL with LL fallback, one warm-up pass), generated from the v15 `.g4` with `antlr4-4.13.2-complete.jar`. Corpus: shallow clones of 5 repositories.

| Repository | Files | Syntax errors | LL fallback | M tokens/s | Slowest file |
|---|---|---|---|---|---|
| Newtonsoft.Json (in the grammar's benchmark) | 951 | 0 | 0 | 0.77 | 120 ms |
| jellyfin | 2,293 | 0 | 8 | 1.01 | 53 ms |
| ShareX | 1,483 | 0 | 12 | 0.89 | 67 ms |
| bitwarden/server | 6,673 | 0 | 14 | 2.06 | 35 ms |
| nopCommerce | 3,686 | 0 | 6 | 0.78 | 210 ms |

The grammar's README says no file needs the LL fallback with the C# target. With the Java target, 40 files did; all of them parsed under LL.

**Inactive `#if` branches** (no symbols defined):

| Repository | Files with `#if` | Files with a skipped section | Characters skipped |
|---|---|---|---|
| Newtonsoft.Json | 534 | 448 | 13.30% |
| ShareX | 18 | 12 | 0.02% |
| jellyfin, server, nopCommerce | 13 | 8 | ~0% |

Application code barely uses `#if`, but multi-target libraries do heavily (`#if HAVE_ASYNC`, `#if NET5_0_OR_GREATER`). A method in a false branch is invisible to the model. See §3.4.

## 2. tree-sitter-c-sharp

Repository: https://github.com/tree-sitter/tree-sitter-c-sharp. Latest release 0.24.0 (2026-11-18), 233 named node types. GumTree's `gen.treesitter-ng` pins `io.github.bonede:tree-sitter-c-sharp:0.23.1`. GumTree's `rules.yml` has **no C# section** (only go, java, ocaml, python, rust, kotlin), so GumTree's C# trees are raw tree-sitter: no flattening, no aliasing, and every token is a leaf.

Same corpus. A file counts as an error if it has `ERROR` nodes, `MISSING` nodes, or zero-width phantom nodes:

| Version | Files with errors | Error bytes | Main causes |
|---|---|---|---|
| 0.23.1 | 1,102 / 15,086 (7.3%) | 0.01 to 0.53% | empty collection expression `[]` (1,431 sites; a zero-width phantom `identifier`), `#if/#else` splitting an `else`, a `case` or an initializer list, `async`/`with`/`partial` as names, pointer casts `*(uint*)p`, `{{{` in interpolated strings, BOM |
| 0.24.0 | 65 / 15,086 (0.43%) | Newtonsoft.Json **2.04%** (worse than 0.23.1's 0.53%), others ≤ 0.005% | all near `#if`; issue #501: one `#if` error now swallows the whole file |

C# 13 to 15 feature examples (the grammar's 25 example files) on 0.24.0:
- errors on `public closed class`, `continue outer;`/`break outer;`, and `allows ref struct` in an `extension<T>` header;
- `public union Pet(Cat, Dog);` is **silently misparsed** as a `local_function_statement`.

Practical notes:
- The PyPI wheels of 0.23.5 and 0.24.0 are broken on macOS (`_tree_sitter_c_sharp_external_scanner_create` is missing).
- 0.24.0 needs the ABI-15 runtime (tree-sitter ≥ 0.25). I built it from the tag with a C harness.

**Conclusion:** use tree-sitter only as the shape reference and as a differential oracle, not as a parser. All of the errors above are fixed in our own generator (see Progress and §5). This fits the tree-sitter elimination direction (own tree-sitter-shaped generators per language). One property of tree-sitter is worth copying: it keeps every `#if` branch inline as `preproc_if`/`preproc_else` nodes.

## 3. Is the RefactoringMiner model sufficient?

Mostly yes. The table maps C# constructs to the existing model and names the precedent.

| C# | Model element | Precedent |
|---|---|---|
| class / interface / struct / record / record struct / enum | `UMLClass` (`isInterface`, `isStruct`, `isRecord`, `isEnum`) | Java, C++ |
| `sealed`, `abstract`, `static` class | `isSealed`/`isFinal`, `isAbstract`, `isStatic` | Java, Kotlin |
| `closed` class, `union` (C# 15) | `isSealed`; `isUnion` | Java sealed, C++ union (semantics differ: C# union = closed set of case types) |
| delegate type | `UMLClass` with `isFunctionalInterface` + one abstract operation | Java functional interfaces |
| namespaces (block and file-scoped) | package name in the class's qualified name | Java packages, C++ namespaces |
| `using`, `using static`, `using A = B`, `global using` | `UMLImport` (static, alias) | Java static imports, TS aliases |
| fields, `const`, `readonly`, `volatile` | `UMLAttribute` (`isFinal`, `isStatic`, `isVolatile`) | Java |
| auto-property `{ get; set; }` | `UMLAttribute` | Kotlin property |
| property with bodies, `init`, expression-bodied `=> x` | `UMLAttribute` + custom getter/setter `UMLOperation` (`setProperyAccessor`) | Kotlin `KotlinFileProcessor.processPropertyAccessor` |
| `field` keyword (C# 14) | backing field inside accessors | Kotlin `field` |
| primary constructor (C# 12), positional record | constructor + parameters, record components | Kotlin primary constructor, Java records |
| methods, constructors, finalizers `~X()` | `UMLOperation` (`isConstructor`; finalizer as in C++ destructors) | Java, C++ |
| `virtual`/`override`/`new`/`abstract`/`extern`/`async`/`partial`/`required` | `UMLModifier` list + flags | Kotlin `override` as `UMLModifier` |
| operators, conversion operators (`implicit`/`explicit`) | operations named `operator +`; `isExplicit` | C++ |
| extension methods (`this T x`), extension blocks (C# 14) | `receiverTypeReference` on `UMLOperation` | Kotlin extension functions |
| generics + `where` constraints, variance `in`/`out` | `UMLTypeParameter` bounds | Java, Kotlin |
| attributes `[A]`, `[return: A]`, `[assembly: A]` | `UMLAnnotation` (target needs a field) | Java annotations |
| nullable reference types `T?`, tuples `(int a, string b)`, arrays `T[,]`, pointers | `UMLType` (nullable, tuple, array dims) | Kotlin nullable, Python/TS tuples, C++ pointers |
| `params` | varargs | Java |
| top-level statements | module class + module-level statements | Python modules |
| local functions | nested operations | Python, Kotlin, TS |
| lambdas, anonymous methods `delegate (...) {}` | `LambdaExpressionObject` | Java |
| anonymous types `new { A = 1 }` | `UMLAnonymousClass` with an attribute per member (done, see "object creations" in Progress) | TS object literals, Python dictionaries |
| LINQ query syntax | comprehension (`COMPREHENSION_*`) | Python |
| `switch` expression, patterns (`is T x`, recursive, list, relational, `and/or/not`) | `WHEN_*` code elements; pattern variables as `VariableDeclaration` | Kotlin `when`, Python `match`, Java 16 `instanceof` patterns |
| `using` statement / declaration, `await using` | `TRY_STATEMENT_RESOURCE` | Java try-with-resources |
| `lock` | `SYNCHRONIZED_STATEMENT` | Java |
| `foreach`, `await foreach`, deconstruction `foreach (var (a, b) in ...)` | `ENHANCED_FOR_STATEMENT` (+ destructuring declaration) | Java, Kotlin |
| `yield return` / `yield break`, `await` | `YIELD_STATEMENT`, await expressions | Python, TS |
| `goto`, `goto case`, labeled statements, labeled `break`/`continue` (C# 15) | `GOTO_STATEMENT`, `LABELED_STATEMENT` | C++, Java |
| interpolated / verbatim / raw / UTF-8 strings | template strings | TS, Python f-strings |
| `?.`, `?[]`, `!` (null-forgiving), `??`, `??=` | safe calls, `!!` | Kotlin |
| ranges and indices `a[1..^1]` | slices | Python |
| collection expressions `[a, ..b]` | list literal with spread | Python, TS |
| `#if`, `#region`, `#pragma` | `PREPROCESSOR_DIRECTIVE`, `preprocessorBranch` variants | C++ (#1218) |
| doc comments `///` | `UMLJavadoc`-like doc comments | Javadoc, KDoc |

### 3.1 Gaps without a precedent

1. **Partial types** (`partial class X` split across files, often `X.cs` + `X.Designer.cs` or `X.Feature.cs`). This is very common in C# (WinForms, source generators, large classes). Today a `UMLClass` belongs to one file, and two `UMLClass`es with the same qualified name in one model are ambiguous. Options:
   - (a) one `UMLClass` per part, keyed by file, with a link between the parts, as C++ modules link `includedModules`. Moving a method between parts is then a real *Move Method*.
   - (b) merge all parts into one `UMLClass`. This hides moves between files, which developers do perform on purpose.

   I recommend (a). Partial methods and properties (declaration in one part, implementation in another) are then like a C++ declaration/definition split.
2. **Indexers** `this[int i] { get; set; }`: an attribute-like member with parameters. Model it as a property named `this[]` whose accessors are operations with the index parameters. (Step 7 models only the accessors, `get_Item` and `set_Item`; see there.)
3. **Events**:
   - field-like `event EventHandler E;` maps to an attribute with an `event` modifier;
   - `add`/`remove` accessors map to accessor operations, like properties.
4. **Parameter kinds** `ref`/`out`/`in`/`ref readonly`/`scoped`. `UMLParameter.kind` is "in"/"return" today. A change of kind is a signature change, but RM has no refactoring type for it.
5. **Object and collection initializers** `new X { A = 1, B = { 2, 3 } }` and **`with` expressions** `r with { A = 1 }`. Model them as `CLASS_INSTANCE_CREATION` with initializer assignments as nested expressions; the TS object-literal handling is the closest precedent. Done for object initializers: their members are also arguments of the creation, like the fields of a Rust struct expression (see "object creations" in Progress).
6. **Exception filters** `catch (E e) when (cond)`: the catch clause needs a condition expression.
7. ~~**`checked`/`unchecked`/`unsafe`/`fixed` blocks**: composite statements like `synchronized` (new `CodeElementType`s, or reuse with a keyword string).~~ Done: `fixed` is a with statement; `checked`, `unchecked` and `unsafe` blocks are `CHECKED_STATEMENT`, `UNCHECKED_STATEMENT` and `UNSAFE_STATEMENT` composites. A block whose keyword changes (`checked` → `unchecked`) or is removed (`unsafe { … }` → `{ … }`) is mapped when its statements match, and `checked` → `unchecked` is an update of the keyword in the AST diff. Why one composite, and not a composite with a `BLOCK` in it, as for labels and `lock` (user, 2026-12-20, confirmed 2026-12-27):
   - the keyword only changes the kind of the block, while a label names any statement, including a loop, and `lock(x)` has an expression of its own;
   - an inner `BLOCK` would be identical to every plain `{ … }` with the same statements. A block of its own kind is paired with a plain block only among the blocks left unmatched, by its contents;
   - the matcher has to know that the kinds are related: `CodeElementType.isBlockWithBraces()` is the one definition. Until 2026-12-27 a block with only simple statements was not mapped to a block of another kind, nor was `checked` → `unchecked` when its statements changed, because only the body of a `BLOCK` ended with its closing brace, and only composites of the same type were compared by their mapped statements.
8. **Visibility combos** `protected internal` and `private protected`: `Visibility` has `INTERNAL` (from Kotlin) but no combined values. Mapping both to `PROTECTED` makes a *Change Visibility* between them invisible.
9. **Conditional compilation.** A false `#if` branch is a `SKIPPED_SECTION`. To see code in every branch, re-lex inactive sections the way `CppTreeGenerator` re-parses inactive branches. Model functions with alternative bodies as variants, reusing `preprocessorBranch` from #1218.

### 3.2 Modelling principle

Follow the Java model, which matches the user's intuition: C# is semantically closest to Java, and most of RM's string-based heuristics (`new X(`, `this.`, `;\n`, `null`) carry over unchanged. Concretely:
- add a `CSHARP` entry to `gr.uom.java.xmi.Constants` with Java-like strings: `";\n"`, `"return null;\n"`, `"return this;\n"`, `" = "`;
- give the flattener Java-like canonical strings;
- reuse Java `CodeElementType`s wherever the construct is the same.

Use Kotlin's choices for properties, accessors, primary constructors and extension receivers, because Kotlin already solved those shapes in this model.

## 4. LangAST: required extensions

Today LangAST (`extension/ast`) is built around Python: 84 node kinds; `LangOperationBody` (457 lines) handles Python statement kinds; `UMLModelAdapter` (702 lines) infers attributes from assignments. The existing C# stub (`CSharpASTBuilder` + 4 components, ~580 lines) handles only class/method declarations, `if`/`while`/`for`/`return`/expression statements, names, literals, `+ - * / %`, assignments and calls. It also derives modifiers from `getText().contains("static")`, which must go.

### 4.1 Declarations and types (largest item)

- **Real types**: replace `TypeObjectEnum` on parameters, returns and variables with a `LangType` node: name, qualified name, type arguments, array rank, nullable, tuple elements, pointer, plus its position. `UMLModelAdapter` would then build `UMLType` from the node instead of from `String`/`TypeObjectEnum`. Python can keep producing simple `LangType`s.
- `LangTypeDeclaration`:
  - a kind (class/interface/struct/record/record struct/enum/delegate/union);
  - modifiers (a list, not only booleans);
  - type parameters with constraints, base types (superclass vs interfaces is unknown syntactically in C#; use the Java heuristic: first base type is the superclass only if it is not `I[A-Z]`-named, or resolve within the model);
  - attributes;
  - the primary constructor parameters;
  - a namespace;
  - a partial flag;
  - nested types.
- New `LangFieldDeclaration` (several declarators), `LangPropertyDeclaration` (accessors, initializer, expression body, indexer parameters), `LangEventDeclaration`, `LangAccessorDeclaration`.
- `LangMethodDeclaration`:
  - type parameters with constraints;
  - modifiers list;
  - operator/conversion/finalizer kind;
  - expression body;
  - receiver type for extension methods and extension blocks;
  - parameters with kind (`ref/out/in/params/this`), default values (the TODO in the stub), and attributes.
- `LangEnumMember` with an initializer.
- `LangNamespaceDeclaration` (block and file-scoped), richer `LangImportStatement` (static/alias/global).
- `LangAnnotation`: an attribute target.

### 4.2 Statements

New:
- `LangLocalVariableDeclaration` (typed, `var`, `const`, `using` declaration, several declarators). Today Python declarations come from assignments.
- `LangDoStatement`.
- `LangForeachStatement` (variable with type or deconstruction; `await`).
- `LangUsingStatement`, `LangLockStatement`.
- `LangGotoStatement`, `LangLabeledStatement`; `break`/`continue` labels.
- `LangCheckedStatement`, `LangUncheckedStatement`, `LangUnsafeStatement`, `LangFixedStatement`.
- `LangLocalFunction`, which can reuse `LangMethodDeclaration`.

Extended:
- `LangYieldStatement` (return vs break);
- `LangTryStatement`/`LangCatchClause` (exception type, variable, filter);
- `LangSwitchStatement`/`LangCaseStatement` (several labels per section, patterns with `when` guards, `goto case`);
- `LangForStatement` (several initializers and updaters already exist as lists).

### 4.3 Expressions

New:
- `LangObjectCreation` (type, arguments, initializer; target-typed `new()`);
- `LangArrayCreation` (rank, sizes, initializer; implicit `new[]`);
- ~~`LangAnonymousObjectCreation`~~ (an anonymous object is a `LangDictionaryLiteral`);
- `LangCastExpression`;
- `LangIsExpression` (pattern), `LangAsExpression`;
- `LangSwitchExpression` + arms;
- `LangWithExpression`;
- `LangConditionalAccess` (`?.` / `?[]`, which could be flags on `FieldAccess`/`MethodInvocation`/`IndexAccess`), `LangNullForgiving`;
- `LangTypeofExpression`, `LangDefaultExpression`, `LangSizeofExpression`, `LangCheckedExpression`;
- `LangThisExpression`, `LangBaseExpression`;
- `LangTupleExpression` (can reuse `LangTupleLiteral`), `LangDeclarationExpression` (`out var x`, `var (a, b)`);
- `LangRangeExpression` (`a..b`), `LangIndexFromEnd` (`^1`);
- `LangCollectionExpression` with spread and `with(...)` elements;
- `LangQueryExpression` (LINQ: from/let/where/join/orderby/select/group/into, which can reuse the comprehension nodes);
- `LangStackalloc`;
- `LangRefExpression`;
- `LangAnonymousMethod`;
- typed lambda parameters, lambda return types and attributes;
- `LangPointerMemberAccess` (`->`), address-of, dereference.

Extended:
- `LangMethodInvocation` (type arguments, named arguments `name: x`, `ref/out/in` arguments);
- `LangFieldAccess` (generic member access);
- template strings for interpolation alignment/format (`{x,10:N2}`) and raw strings;
- literals: char, verbatim/raw/UTF-8 strings, `default`, number suffixes.

### 4.4 Patterns

Extend `extension/ast/node/pattern`:
- declaration/type patterns (`int x`, `T`);
- `var` pattern;
- discard `_`;
- constant pattern;
- relational patterns (`> 5`);
- `and`/`or`/`not`;
- parenthesized patterns;
- positional patterns (`(1, var y)`) and property patterns (`{ A.B: 1 }`);
- list patterns `[1, .., var z]` with slices.

Python's `match` patterns overlap partly.

### 4.5 Infrastructure

- `LangSupportedEnum.CSHARP` already exists.
- `PathFileUtils.isCSharpFile`, `isSupportedFile`, `getLang` → `Constants.CSHARP`.
- A `CSharpFileProcessor`: one parse for the model, the comments and the AST diff tree, as in `PythonFileProcessor`.
- `UMLModelASTReader` dispatch.
- `UMLModelAdapter` branches where Python behaviour differs:
  - attributes come from declarations, not from `self.x =`;
  - there is no module class unless top-level statements exist;
  - Python-only logic (type aliases, `__init__`) is gated.
- `LangVisitor` must collect the new expression kinds into the right `AbstractCodeFragment` lists: creations, casts, `this` and `super` calls, lambdas, and variable declarations from patterns/`out var`/deconstruction.

### 4.6 Alternative architecture (for the record)

Kotlin, TypeScript and C++ bypass LangAST: `XFileProcessor` + `XVisitor` + `XOperationBody` + `XFlattener` work directly on the native AST (each 0.6k to 2.4k lines). For C# the native AST would be the ANTLR parse tree, which is much noisier than PSI or swc4j: 240 rules with chained wrapper contexts and flat postfix chains. So an intermediate tree is valuable here, and extending LangAST is a reasonable choice. The cost: LangAST will roughly double in node kinds, and the Python builders must keep working (Python regression scope: PythonDiffTest + Python dataset test).

## 5. AST diff: tree-sitter-shaped trees

Plan: a `CSharpTreeGenerator` in `astDiff/utils`, built like `PythonTreeGenerator` (2,062 lines) from the ANTLR parse tree plus the token stream. It would emit tree-sitter-c-sharp 0.24 node types (233 named types, e.g. `class_declaration`, `property_declaration`, `accessor_declaration`, `invocation_expression`, `member_access_expression`, `conditional_access_expression`, `local_declaration_statement`, `switch_expression_arm`, `preproc_if`).

- **Differential harness.** Compare against tree-sitter-c-sharp 0.24 on the whole corpus, as was done for Python (1,561/1,573 identical) and TS (1,147/1,176).
  - **Every tree-sitter error is fixed (decision 2026-12-14).** In files where tree-sitter has `ERROR`/`MISSING` nodes or misparses, the generator emits the tree that tree-sitter would give for correct code. This covers the `#if` splits, issue #501, C# 15 `union`/`closed`/labeled `break`/`continue`, and `allows ref struct` in extension headers. Each difference from tree-sitter must be classified as a tree-sitter error or as our bug.
  - Other deliberate deviations: correct offsets and labels.
  - Building 0.24 needs the ABI-15 runtime; the C harness in this spike already does that.
- **Folding.** Fold flat `primary_expression` chains into nested `member_access_expression`/`invocation_expression`/`element_access_expression`/`conditional_access_expression`/`postfix_unary_expression` (`!`).
- **Preprocessor.**
  - Emit directives as extras.
  - Group `#if/#elif/#else/#endif` into `preproc_if` nodes, as `CppTreeGenerator` does.
  - Re-lex `SKIPPED_SECTION`s with the condition flipped, so that inactive code appears as statements/members rather than one opaque leaf. This needs the symbol API from §1.
  - `#region`/`#endregion` must be kept: they are common in C# and users see them in diffs.
- **Shape rules.** Decided 2026-12-14 (see Progress): the raw tree-sitter shape, as for TypeScript and C++; the proposal below was not taken. GumTree has no `rules.yml` section for C#, so we must decide flattening and aliasing ourselves before expected files lock it in. The proposal mirrors the Java section:
  - flatten `qualified_name`, `generic_name`, `array_type`, `nullable_type`, `predefined_type`, `pointer_type`, `tuple_type`;
  - alias operators to `affectation_operator`/`arithmetic_operator`/`comparison_operator`/`logical_operator`/`bitwise_operator`;
  - alias declarations to `type_declaration`;
  - alias `foreach_statement` to the for-iterated shape.

  Then add C# node names to `astDiff/utils/Constants` (`isType`, `isMethod`, `isDeclaration`, ...) and `LanguageKnowledge`.
- **UTF-16 offsets and labels.** Copy the Python fixes: labels from `content.substring`, no multi-line label bug, BOM.

## 6. Flattener (formatting-independent statement strings)

`extension/ast/stringifier/CSharpASTFlattener.java` (611 lines) already prints LangAST nodes; `LangVisitor` selects it for `CSHARP`. Because it prints from nodes, whitespace, newlines and comments disappear by construction; this is what the Kotlin flattener ([bb264049e7](https://github.com/tsantalis/RefactoringMiner/commit/bb264049e7)) had to retrofit. Work:

- cover every node in §4;
- canonical Java-like spacing (`a + b`, `f(a, b)`, `x = y;\n`);
- keep explicit parentheses (`LangParenthesizedExpression`);
- drop trailing commas in initializers and collection expressions;
- print `new()` and `new T()` distinctly, and keep the `()` of a target-typed `new() { A = 1 }`, as `new { A = 1 }` is an anonymous object;
- keep verbatim and raw string text as written;
- interpolated strings as source text;
- normalize `this.` exactly as Java does;
- named arguments as `name: value`.

## 7. C# refactoring benchmarks in the literature

- **VRRefMiner** (arXiv 2611.18948, Nov 2026, "Mining Unity VR Repositories for Refactoring Patterns and Technical Debt"), https://arxiv.org/abs/2611.18948.
  - **Method:** C# Roslyn trees are converted to JDT ASTs, printed as Java-like text, and run through RefactoringMiner unchanged. Properties become fields plus accessors; structs become classes. Reported locations refer to the generated Java text.
  - **Corpus:** 1,755 candidate commits from 176 Unity VR repositories.
  - **Labels:** 303 commits sampled and labeled manually by two co-authors (Cohen's kappa 0.923), containing 648 refactoring instances (606 general, 42 VR-specific).
  - **Reported accuracy:** precision 83.71%, recall 75.20%. I saw these only in a summary of the second half of the paper, not verbatim.
  - **Availability:** replication package on figshare, https://figshare.com/s/b2ea81651e9fc505b9a7. No tool repository was found. Checked 2026-12-15: it lists 246 commits with refactoring-type labels per commit (no instances), which step 8 turns into an instance oracle.
  - **Use for us:** the most direct external oracle. Caveats: it covers Unity game code only, comes from a single labeling team, and its labels follow RM's Java refactoring types.
- **RefactoringMiner++** (arXiv 2502.17716): C++ evaluation on LLM-generated, seeded Java/C++ equivalents. The same technique could seed C# twins of Java oracle cases cheaply, as a smoke test only.
- **No C#-specific LLM refactoring benchmark:** SWE-Refactor (arXiv 2602.03712) is Java; RefactorBench is Python; arXiv 2511.21788 has a single C# sample.
- RefDiff and RefDetect do not support C#. SemanticDiff (commercial) has "limited C# refactoring detection".
- Related: D. Kalaitzidis, MSc thesis, University of Macedonia 2025, "RefactoringMinerExtension". It is the origin of LangAST and the C# stub.

**Recommendation for the oracle:** build our own dataset the way the Kotlin and Python datasets were built:
1. mine commits from diverse C# repositories (Roslyn, dotnet/runtime libraries, Newtonsoft.Json, jellyfin, bitwarden, ShareX, nopCommerce, Avalonia);
2. pick commits with refactoring keywords plus random ones;
3. run the detector;
4. validate TP/FP manually, and look for FNs with diff-driven review.

Add the VRRefMiner package as a second, external set once its contents are verified.

Optional: Java→C# ports (e.g. Lucene.NET from Java Lucene) could seed a cross-language diff test like JavaToKotlinDiffTest.

## 8. Suggested plan

1. Vendor the v15 grammar into `extension/base/lang/csharp`: regenerate with 4.13.2, patch the base classes (symbol API, no `sun.java.command`, package), use `Utf16CharStream`. Keep the stub compiling, since its rule names change. **~0.5 day.**
2. Build the corpus harness into the repo as a test utility, and save a pinned corpus list.
3. Extend LangAST for declarations and types (§4.1), then `CSharpFileProcessor` + `UMLModelAdapter`. First milestone: classes, fields, properties and method signatures, so that the class-level refactorings (rename/move/extract class, pull up/push down, change signature) work.
4. Statements, expressions and patterns (§4.2 to §4.4) + `LangVisitor` + `CSharpASTFlattener`. Second milestone: method-body refactorings (extract/inline method, rename/extract/inline variable).
5. `CSharpTreeGenerator` with the tree-sitter differential harness; decide the `rules.yml`-style shape rules (§5) before writing expected files.
6. Commented-out and uncommented code (statements and methods), as for the other languages.
7. Partial types, indexers, events, preprocessor variants (§3.1).
8. Dataset (§7) and `TestCSharpDatasetRefactorings` + `CSharpDiffTest`.

## Reproduction

The scratch artifacts are not committed. To reproduce:
- `antlr4-4.13.2-complete.jar` (Maven Central);
- generate the v15 `.g4` (`-Dlanguage=Java -visitor`) and compile it with the Java base classes;
- a corpus harness parsing each `.cs` file with SLL and then LL (`BailErrorStrategy`);
- tree-sitter: build `tree-sitter-c-sharp` v0.24.0 `src/parser.c` + `src/scanner.c` against the tree-sitter v0.25.10 `lib/src/lib.c` with a small C driver. Count `ERROR`, `MISSING` and zero-width nodes whose parent has `has_error` but no erroneous child.
- Corpus: shallow clones (2026-12-14) of JamesNK/Newtonsoft.Json, jellyfin/jellyfin, ShareX/ShareX, bitwarden/server and nopSolutions/nopCommerce.
