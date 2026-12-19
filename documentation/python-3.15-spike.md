# Spike: Python 3.15.3 grammar and faster Python parsing

Date: 2026-12-18. Status: done (steps 1-6).

## Progress

This section is the progress tracker of the spike. Each step is ticked here with its commit and date when it lands.

Decisions:
- 2026-12-18 (user): we migrate to the latest grammar (RobEin's Python 3.15.3), unless the investigation shows the migration is not necessary. The SLL-first parsing of the current grammar is investigated first, as its own step.
- 2026-12-18: the migration keeps the trees we build unchanged. The model (`PyASTBuilder`) and the AST diff trees (`PythonTreeGenerator`) must give the same output as with the 3.14.2 grammar, so the expected files of the Python tests do not change. Only `lazy import`, which the 3.14.2 grammar cannot parse, adds new behavior.

Steps:
- [x] 1. SLL-first parsing with the current 3.14.2 grammar: parse with SLL prediction and a bail-out error strategy, and reparse with full LL only when that fails, as `CSharpFileProcessor.parse` does (§3).
  - Done 2026-12-18 in [73d68e26bf](https://github.com/tsantalis/RefactoringMiner/commit/73d68e26bf): `extension.base.lang.python.PythonParsing.fileInput(parser, tokens)` parses with `PredictionMode.SLL` and `BailErrorStrategy`; on a `ParseCancellationException` it rewinds the tokens and reparses with LL, the default error strategy and the caller's error listeners, so a file with syntax errors gets the same parse and error reports as before. All five Python parse sites use it: `LangASTUtil.getCustomPythonAST`, `PythonFileProcessor` (the file parse and `parseOperations`) and `PythonTreeGenerator.generate` (the file parse and the reparse with Python 2 prints blanked). The dictionary/set comprehension check of `PythonLexerBase` parses short snippets and is left as is.
  - Tests: `PythonDiffTest` (21), `TestPythonDatasetRefactorings`, `TestPythonAttributeLambda`, `TestPythonDecoratorDictionary`, `TestObjectLiteralVariable`, `TestCommentedCodeLanguages`, `TestRenamedModuleFiles`, `Utf16OffsetsTest`, `TestStatementMappings` pass; no expected file changes.
  - Timing: refactoring detection of the 203 Python dataset commits, one JVM, sequential, 3 alternating pairs against HEAD on an idle machine: process CPU 60.3 s -> 47.1 s on average (-22%; runs 59.8/60.3/60.7 s against 46.2/47.0/48.2 s), wall time 12.9 s -> 9.6 s (-25%); identical refactorings in all 6 runs.
- [x] 2. Generate the 3.15.3 parser into `extension.base.lang.python` and merge `PythonLexerBase` (§4.1, §4.5).
  - 2026-12-18, working tree: the ten generated files come from `PythonLexer.g4` and `PythonParser.g4` of commit `8652959`, generated with ANTLR 4.13.2 (`-package extension.base.lang.python -visitor -listener`). `PythonLexerBase` is upstream's `port_Java/PythonLexerBase.java` of `8652959` with our three changes re-applied (§4.5).
  - Compile errors left for step 3: 90, all in `PyExpressionASTBuilder` (88) and `PyASTBuilder` (2): `visitExpression` (the `if` expression and `lambdef` alternatives), the iterative operator rules, `list`/`tuple`/`set` (the `*_sequence` rules), `listcomp`/`setcomp`, and the comprehension `if` clauses (`disjunction`). `PythonTreeGenerator` compiles, because it tests context classes with `instanceof`; its changed shapes are found in step 4 by the tests.
  - SLL-first parsing (step 1) is kept: with the 3.15.3 parser it still saves 29% of the parse time of the 2,119 files (544 ms against 767 ms with LL prediction, warm rounds), with 10 files reparsed with LL and identical trees.
- [x] 3. Port the model builders (`extension/ast/builder/python`) to the changed rules (§4.1-§4.4).
  - 2026-12-18, working tree. `PyExpressionASTBuilder`: `visitExpression` takes the labeled alternatives (`If_expressionContext`, `Lamb_defContext`), dispatched from `PyASTBuilder.visitIf_expression`/`visitLamb_def`; the six iterative operator rules fold their operands to the left in `visitInfixOperands`, each infix expression spanning from the first operand to its right operand, as the nested contexts of the left-recursive rules did; `list`, `tuple` and `set` read the `*_sequence` rules; `listcomp`/`setcomp` visit `star_named_expression`; `genexp` accepts a `starred_expression` and `dictcomp` a `**` element (new in 3.15); the `**` arguments of `kwargs` are visited through `double_starred_argument` (`visitDouble_starred_argument`), in calls and in decorators (`PyDeclarationASTBuilder`). `LangASTNodeFactory` gets `createInfixExpression` and `createPrefixExpression` overloads taking a `PositionInfo`.
  - Check: the full `LangAST` (every field of every node, by reflection) of the 2,119 cached `.py` files, HEAD against the working tree (HEAD compiled as an overlay of every class referring to `PythonParser`/`PythonLexer`, since token constants are inlined): identical for 2,118 files. The one difference is `texar-151bd0b3.../examples/tsf/tsf_trainer.py`, which has a syntax error (line 209, `tx.global_mode(): ...` inside a call; CPython rejects the file too): the two grammars recover from it differently, and 3.15.3 recovers better. With 3.14.2, the end of the file (`return best_dev`, `def main(...)`, the `if __name__ == "__main__":` block) became 31 `ERROR` tokens at module level; with 3.15.3, only the stray `:` is an `ERROR` and `main` is a function again (6 functions in the model instead of 5). The two oracle refactorings of the commit in this file (in `train()`) are detected with both grammars.
  - Tests: `TestPythonDatasetRefactorings`, `TestPythonAttributeLambda`, `TestPythonDecoratorDictionary`, `TestObjectLiteralVariable`, `TestCommentedCodeLanguages`, `TestRenamedModuleFiles`, `TestStatementMappings`, `Utf16OffsetsTest` pass; `PythonDiffTest` fails in 19 of its cases (step 4).
- [x] 4. Port `PythonTreeGenerator` to the changed rules (§4.1-§4.4).
  - 2026-12-18: the six iterative operator rules fold their operands to the left into nested `binary_operator` nodes, like `disjunction`; `collection` flattens `star_named_expressions_sequence` like `star_named_expressions`; the `**` arguments (`double_starred_argument`, directly in `kwargs` or in `kwarg_or_double_starred`) become `dictionary_splat` nodes; signed numbers in patterns keep a `+` sign; `NAME_OR_LAZY` is a name token in `error` and `startsPrintedExpression`. The `if` expression needed no change: its labeled alternative keeps `RULE_expression`.
  - Check: the AST diff trees (type, label, position and length of every node) of the 2,119 cached `.py` files, HEAD against the working tree: identical for 2,118 files; the difference is the syntax-error file of step 3.
  - Tests: `PythonDiffTest` (21) passes with no expected-file changes; full suite 3,849 tests, 0 failures, 188 skipped. The changed sources compile with `javac --release 17`.
  - Steps 2-4 are committed together in [98f35b8f8f](https://github.com/tsantalis/RefactoringMiner/commit/98f35b8f8f), since no step compiles or passes the tests alone.
- [x] 5. `lazy import` in the model and the AST diff, with tests.
  - 2026-12-18. Model: a lazy import is an import; the builders read the import rules through their accessors, so `lazy import x` and `lazy from x import y` give the same `UMLImport`s as without `lazy` (no lazy flag: nothing in refactoring detection would use it). AST diff: the `lazy` token is the first child of `import_statement` (added in `PythonTreeGenerator.importStatement`) and of `import_from_statement` (already added by the loop over the children), like `async` in `async def`. `lazy` outside an import stays an identifier (variable, parameter, receiver, keyword argument). `PythonFileProcessor.itemStart`/`itemEnd` (the missing-comma repair) accept `NAME_OR_LAZY` like `NAME`, since `lazy` was a `NAME` token with the 3.14.2 lexer.
  - Done in [e7676bdb7c](https://github.com/tsantalis/RefactoringMiner/commit/e7676bdb7c).
  - Test: `TestPythonLazyImport` (model imports, attributes, parameters and variables named `lazy`; AST diff tree shapes). Python tests pass with no expected-file changes.
  - Found on the way: `from . import x` (a relative import without a module name) gave the import name `null.x`, and `from . import *` no name, with or without `lazy`; `FilePathResolver.pythonModuleSpec` mapped them back to `.x` and `.`. Fixed in the commit after e7676bdb7c: such imports are named by one dot per level (`.x`, `..x`, `.` for the wildcard), the specifier format `FilePathResolver` reads, and its workaround is removed. The relative level of `from .... import x` (lexed as `...` and `.`) was 1; it is now the sum of both. Test: `TestPythonRelativeImports`.
  - Follow-up (user request): relative imports with a module name were named without their level (`from .m import x` gave `m.x` in any package), which equals the class name only for files at the root of their source folder. All relative imports are now resolved against the package of the importing file, as the classes are named: `from .m import X` in `pkg/sub/inner/a.py` (source folder `pkg/`) gives `sub.inner.m.X`, the name of class `X` of `pkg/sub/inner/m.py`; `from . import a` gives `sub.inner.a`, and `a` at the root. An import above the source folder keeps one dot per level (`..b` in `pkg/a.py`), and so does the wildcard import of the root package (`.`), since an empty name would match any name in `UMLImportListDiff`. A leading dot on all relative imports was tried first and rejected: `UMLImportListDiff.findMatchingImport` pairs the imports of renamed and moved classes by equality with the class names (15 lost import mappings in two dit commits of `PythonDiffTest`), and `resolveQualifiedTypeName` would put the dot into superclass names.
- [x] 6. Validation: no expected-file changes in the Python tests, timing before/after (§5).
  - 2026-12-18: no expected-file changes in any step (steps 2-5 above). Timing in §5.

## 1. Versions

- Ours: RobEin's Python 3.14.2 grammar, generated with ANTLR 4.13.2 into `extension.base.lang.python` (migrated in [91c9a2ffcf](https://github.com/tsantalis/RefactoringMiner/commit/91c9a2ffcf), 2026-03-03). The `.g4` files are not kept in the repo. Our `PythonLexerBase` has three local changes: no crash on an unterminated f/t-string ([8f8cc23e21](https://github.com/tsantalis/RefactoringMiner/commit/8f8cc23e21)), the CPython-style report of inconsistent tabs and spaces ([716aa3be01](https://github.com/tsantalis/RefactoringMiner/commit/716aa3be01)), and UTF-16 offsets through `Utf16CharStream`.
- antlr/grammars-v4 `python/python3_14` is at 3.14.6. It has no 3.15 grammar yet.
- Latest: [RobEin/ANTLR4-parser-for-Python-3.15.3](https://github.com/RobEin/ANTLR4-parser-for-Python-3.15.3), commit `8652959` (2026-12-17), which we pin. The grammar changed after the 3.15 update of 2026-11-25 (`313a956`): the `.g4` files and `port_Java/PythonLexerBase.java` changed on 2026-11-26, 12-04, 12-05, 12-07, 12-08 and 12-09; the later commits add ports to other languages. Its `changes.md` lists:
  - the `lazy` soft keyword (`lazy import`, Python 3.15);
  - the `if_expression` rule replaced by a labeled alternative of `expression`;
  - left recursion replaced by iterative forms in `bitwise_or`, `bitwise_xor`, `bitwise_and`, `shift_expr`, `sum` and `term`;
  - `kwargs` split at the first `**` argument, with a new `double_starred_argument` rule, to remove overlapping argument sequences;
  - the check of inconsistent tabs and spaces removed from `PythonLexerBase`;
  - a claimed parser speedup of 2-3x.
- Parser rules: 205 -> 208. None is removed; `double_starred_argument`, `star_named_expression_sequence` and `star_named_expressions_sequence` are added. Changed rules (from `74732c1`, the source of our 3.14.2 parser, to `8652959`): `simple_stmt` (`import_stmt` moved), `import_name` and `import_from` (`'lazy'?`), `try_stmt` (factored), `signed_number` and `signed_real_number` (`('+'|'-')?`), `expression` (labeled alternatives `# if_expression` and `# lamb_def`), `noteq_bitwise_or`, `bitwise_or`, `bitwise_xor`, `bitwise_and`, `shift_expr`, `sum` and `term` (iterative), `slices` (first `slice` alternative removed), `atom` (alternatives flattened and reordered), `strings`, `list`, `tuple` and `set` (the `*_sequence` rules), `listcomp` and `setcomp` (`star_named_expression`), `genexp` (`starred_expression`), `dictcomp` (`'**' expression`), `args`, `kwargs` and `kwarg_or_double_starred` (`double_starred_argument`), `star_target`, `name_except_underscore` (`NAME_OR_LAZY`).
- Lexer tokens: `INEQUAL` and `NAME_OR_LAZY` are added; the `ID_START`/`ID_CONTINUE` fragments changed.

## 2. Speed

Measured on 2026-12-18. The corpus is the 2,119 `.py` files of the commit caches in `src/test/resources/oracle/commits` (18.2 MB). The 3.15.3 parser was generated with ANTLR 4.13.2 into a scratch package. Both parsers read the same `Utf16CharStream`; 2 warm-up rounds, then 5 rounds alternating which parser runs first.

| Round | 3.14.2 | 3.15.3 | Ratio |
|:--|--:|--:|--:|
| 1 (cold) | 8,856 ms | 1,521 ms | 5.8x |
| 2-7 (warm) | 7,274-7,507 ms | 836-885 ms | 8.5-8.7x |

Both parsers report syntax errors in the same 10 files.

Share of parsing in Python refactoring detection: a JFR profile of the 203 commits of the Python dataset (one JVM, 63 s of process CPU) puts about 41% of the CPU in lexing and parsing (28% with `PythonParser` frames, 13% in ANTLR prediction stacks cut before the parser frames), 50% in the model diff and refactoring detection, and 6% in UML model building.

## 3. Why the 3.15.3 parser is faster

ANTLR predicts each decision with SLL first, which caches its results, and falls back to full-context LL prediction when SLL finds a conflict. ANTLR's profiler (`Parser.setProfile(true)`) on 300 of the files:

| | 3.14.2 | 3.15.3 |
|:--|--:|--:|
| prediction time | 1,074 ms | 238 ms |
| SLL -> LL fallbacks | 7,277 | 127 |
| LL lookahead (tokens) | 78,462 | 564 |
| ambiguities | 7,275 | 125 |
| context sensitivities | 0 | 0 |

The fallbacks of 3.14.2 come from three decisions: two in `kwargs` (3,903 fallbacks), the overlapping argument sequences that 3.15.3 removes, and one in `slices` (3,247). Every fallback ends in an ambiguity, which LL resolves to the same alternative as SLL; no decision is context-sensitive.

With SLL prediction only (`PredictionMode.SLL`), the 3.14.2 parser is as fast as the 3.15.3 parser (771-828 ms against 780-836 ms in the warm rounds), and it gives identical parse trees (`toStringTree`) and identical syntax-error counts for all 2,119 files. So the speedup of 3.15.3 comes from removing the conflicts that force the LL fallback; the other grammar changes, i.e., the iterative operator rules, make no measurable difference on these files.

Consequence: the speedup is available for the current grammar by parsing with SLL first (step 1). The migration is still needed for Python 3.15 code (`lazy import`) and to stay on the maintained grammar; it is then not a performance change.

## 4. Migration work

Consumers of the ANTLR tree: the model builders in `extension/ast/builder/python` (`PyASTBuilder` and its components), `astDiff/utils/PythonTreeGenerator`, `PythonFileProcessor`, `PositionUtils`, `LangASTNodeFactory`, `LangASTUtil`.

### 4.1 Operator rules

`PyExpressionASTBuilder.visitSum/visitTerm/visitShift_expr/visitBitwise_*` assume the left-recursive binary shape (`ctx.sum()` for the left operand, `getChild(1)` for the operator). The iterative rules give a flat list of operands and operators. The builders and `PythonTreeGenerator` fold the flat chains back into nested left-associative binary nodes, so that the model and the AST diff trees keep their current shape (tree-sitter `binary_operator` nesting in the AST diff).

### 4.2 `if` expression

`ExpressionContext` checks for the conditional expression become checks of the labeled alternative's context class, in the builders and in two places of `PythonTreeGenerator`.

### 4.3 `kwargs`

The split at the first `**` and the new `double_starred_argument` rule change the argument visits of `PyExpressionASTBuilder`, `PyDeclarationASTBuilder` and `PythonTreeGenerator`.

### 4.4 `lazy`

The new token is a soft keyword: it is accepted as a name, as `type` and `match` are. `lazy import` needs a model and AST diff representation (step 5).

### 4.5 `PythonLexerBase`

Merged, not replaced: upstream's file renames most fields and methods (`ffgToken` -> `laToken`, `checkCurToken` -> `normalizeCurToken`, `opened` -> `openParenBracketBraceCount`, ...), builds the f/t-string mode map statically, and adds `IllegalStateException` checks of the brace and mode stacks. A three-way `git merge-file` gave ten conflicts, so the merged file is upstream's `8652959` version with our changes re-applied by hand:
- the `package` line;
- the unterminated f/t-string handling of [8f8cc23e21](https://github.com/tsantalis/RefactoringMiner/commit/8f8cc23e21) (`Token.EOF` and `ERRORTOKEN` cases in `normalizeCurToken`);
- the CPython tabs-and-spaces check of [716aa3be01](https://github.com/tsantalis/RefactoringMiner/commit/716aa3be01) (`altIndentationLengthStack`, `getAltIndentationLength`, `isConsistentIndentation`), which upstream removed.

## 5. Validation

- No expected-file changes in `PythonDiffTest`, `TestPythonDatasetRefactorings` and the other Python test classes in any step; full suite after step 4: 3,849 tests, 0 failures.
- Models and AST diff trees of the 2,119 cached `.py` files: identical before and after the migration, except for one file with a syntax error (step 3).
- Timing, 2026-12-18: refactoring detection of the 203 Python dataset commits, one JVM per run, sequential, process CPU and wall time summed per commit, A/B/C alternated 3 times. A is 8a9f58a971 (3.14.2 grammar, LL parsing), B is 6b422acac2 (3.14.2, SLL-first parsing, step 1), C is HEAD (3.15.3, SLL-first); A and B run as compiled overlays of their Python classes. The 1,258 refactorings, and the warnings and syntax errors printed, are identical in all 9 runs.

| Build | Process CPU (3 runs) | Mean | Wall (mean) |
|:--|:--|--:|--:|
| A: 3.14.2, LL | 59.7 / 60.5 / 60.0 s | 60.1 s | 12.8 s |
| B: 3.14.2, SLL first | 48.2 / 47.9 / 47.9 s | 48.0 s | 9.8 s |
| C: 3.15.3, SLL first | 47.5 / 47.1 / 47.5 s | 47.4 s | 9.6 s |

From A to C: process CPU -21%, wall time -25%. The SLL-first parsing gives almost all of it (A to B, -20%); the 3.15.3 grammar itself adds about 1% (B to C, lower in each of the 3 pairs), as §3 predicts: both grammars parse equally fast with SLL prediction.
