# Spike: Python 3.15.3 grammar and faster Python parsing

Date: 2026-12-18. Status: step 1 done; step 2 in progress.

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
- [ ] 2. Generate the 3.15.3 parser into `extension.base.lang.python` and merge `PythonLexerBase` (§4.1, §4.5).
- [ ] 3. Port the model builders (`extension/ast/builder/python`) to the changed rules (§4.1-§4.4).
- [ ] 4. Port `PythonTreeGenerator` to the changed rules (§4.1-§4.4).
- [ ] 5. `lazy import` in the model and the AST diff, with tests.
- [ ] 6. Validation: no expected-file changes in the Python tests, timing before/after (§5).

## 1. Versions

- Ours: RobEin's Python 3.14.2 grammar, generated with ANTLR 4.13.2 into `extension.base.lang.python` (migrated in [91c9a2ffcf](https://github.com/tsantalis/RefactoringMiner/commit/91c9a2ffcf), 2026-03-03). The `.g4` files are not kept in the repo. Our `PythonLexerBase` has three local changes: no crash on an unterminated f/t-string ([8f8cc23e21](https://github.com/tsantalis/RefactoringMiner/commit/8f8cc23e21)), the CPython-style report of inconsistent tabs and spaces ([716aa3be01](https://github.com/tsantalis/RefactoringMiner/commit/716aa3be01)), and UTF-16 offsets through `Utf16CharStream`.
- antlr/grammars-v4 `python/python3_14` is at 3.14.6. It has no 3.15 grammar yet.
- Latest: [RobEin/ANTLR4-parser-for-Python-3.15.3](https://github.com/RobEin/ANTLR4-parser-for-Python-3.15.3), commit `8652959` (2026-12-17; the grammar dates from 2026-11-25, the later commits add ports to other languages). Its `changes.md` lists:
  - the `lazy` soft keyword (`lazy import`, Python 3.15);
  - the `if_expression` rule replaced by a labeled alternative of `expression`;
  - left recursion replaced by iterative forms in `bitwise_or`, `bitwise_xor`, `bitwise_and`, `shift_expr`, `sum` and `term`;
  - `kwargs` split at the first `**` argument, with a new `double_starred_argument` rule, to remove overlapping argument sequences;
  - the check of inconsistent tabs and spaces removed from `PythonLexerBase`;
  - a claimed parser speedup of 2-3x.
- Parser rules: 205 -> 208. None is removed; `double_starred_argument`, `star_named_expression_sequence` and `star_named_expressions_sequence` are added.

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

Merged, not replaced: our three changes of §1 stay, including the tabs-and-spaces check that upstream removed.

## 5. Validation

- No expected-file changes in `PythonDiffTest` and in the Python dataset test (`TestPythonDatasetRefactorings`), and the other Python test classes pass.
- Timing: the Python dataset commits, before and after each step, by process CPU per commit.
