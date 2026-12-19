# Eclipse CDT vs. srcML as the C/C++ parser for RefactoringMiner

This document compares Eclipse CDT, the parser RefactoringMiner currently uses for C and C++, with srcML, which has been suggested as an alternative. The question is narrow: **which parser better serves RefactoringMiner's goals, i.e., building a refactoring-aware program model and a fine-grained AST diff of two versions of C/C++ files that are analyzed without their headers or build configuration?**

Everything below was measured, not taken from documentation. Each claim comes either from a small scenario file run through both parsers, or from a corpus of 769 real C/C++ files. The scenarios are reproduced inline, and section 9 describes how to rerun the corpus experiments.

## Contents

1. [Summary](#1-summary)
2. [Setup and method](#2-setup-and-method)
3. [What RefactoringMiner needs from a C/C++ parser](#3-what-refactoringminer-needs-from-a-cc-parser)
4. [Architectural differences](#4-architectural-differences)
5. [Scenarios](#5-scenarios)
6. [Corpus-scale comparison](#6-corpus-scale-comparison)
7. [Performance](#7-performance)
8. [Integration, distribution and licensing](#8-integration-distribution-and-licensing)
9. [Reproducing the experiments](#9-reproducing-the-experiments)
10. [Threats to validity](#10-threats-to-validity)
11. [Conclusion](#11-conclusion)

## 1. Summary

Both tools are mature and actively maintained, and each is clearly better at some things.

**Where srcML is better:**

- **It never fails and its markup is lossless.** With `--src-encoding=UTF-8` on extraction, all 779 corpus files (the 10 non-UTF-8 files included) round-trip byte for byte. It has no notion of a parse error: it always produces markup. (Caveat: 1.2.0's *default* extraction rewrites non-ASCII characters; see section 6.)
- **It marks up every preprocessor branch.** Function variants in sibling `#if`/`#else` branches all get full markup with bodies. CDT parses one configuration. RefactoringMiner recovers the other branches with an extra re-parse (`CppConditionalBodies`, issue #1218). Since 2026-12-14 the fields and enum constants of sibling branches are variants too, and two CDT bugs that dropped the code of branches not taken are fixed (section 5, S5).
- **Its heuristics often guess right without headers.** It reads `std::make_unique<Foo>(x)`, `std::vector<Item> v = ...` and `ns::convert<int>(value);` correctly without any declarations. Raw CDT gets the first two wrong. RefactoringMiner's CDT pipeline fixes them, at a cost of about 5× the raw parse time, but `ns::convert<int>(value);` stays a declaration.
- **It handles several odd macro positions that CDT turns into problem nodes.** Examples are `if UNLIKELY (x)`, `"%09" PRId64`, `class EXPORT_MACRO Name {`, and `Q_OBJECT`. RefactoringMiner's pipeline now handles all four (`Q_OBJECT` through a Qt stub, 2026-11-24), as well as bitcoin's `EXCLUSIVE_LOCKS_REQUIRED(...)` and the declaration in `ASSIGN_OR_RETURN(auto x, e)` (✅ fixed on 2026-11-22; see sections 5, 6 and 11).
- **It covers more modern C++ syntax.** It handles `operator<=>`, designated initializers in declarations, and `using enum`, all of which are problem nodes in raw CDT. RefactoringMiner now handles the first two itself (section 5, S6), so `using enum` remains a gap. Both parsers have other C++20 gaps.

**Where CDT is better:**

- **It produces real expression trees.** srcML marks up expressions as flat sequences of names and operators: `a + b * c` has no node for `b * c`. In our corpus, 22.6% of srcML expressions that contain an operator have two or more operators at the same level. That leaves about 63,700 intermediate sub-expressions with no node, and those nodes are exactly what RefactoringMiner's statement mappings and GumTree's subtree matching map. srcML also uses the same `<operator>` tag for unary and binary operators (`-a - b`, `*p * q`), and represents C-style casts as plain tokens.
- **It does semantic analysis.** When declarations are visible, CDT uses them to resolve C++'s inherent ambiguities: it correctly reads `a * b;` with `int a, b` as a multiplication, and `T(y);` as an expression. srcML never uses declarations, so it reads `a * b;` as a pointer declaration whatever `a` is.
- **It reports what it couldn't parse.** Problem nodes are the signal RefactoringMiner uses to repair the parse: stubs, forced-include re-parses, and fragment re-parses. srcML misparses silently.
- **It expands real macro definitions.** Stub headers make `TEST(...) {}`, `MATCHER_P(...)` and protobuf's `DO_(...)` into the right constructs, and in-file `#define`s are expanded. srcML can only treat macros as opaque calls, plus coarse token categories.
- **It is more accurate on real code where it matters most for us.** srcML 1.2.0 (and 1.1.0) systematically misparses `auto &x = e;`, `auto *p = e;` and `auto &&x = e;` as expression statements. That pattern occurs on 2,440 lines of the corpus. srcML also fails to recognize about 1.6% of ordinary function definitions, and in some cases the misparse swallows the rest of a class or file.
- **It is faster.** Single-threaded on the corpus, srcML takes 16.2 s, against 1.05 s for raw CDT and 5.1 s for RefactoringMiner's full CDT pipeline. Consuming srcML would also add XML parsing (1.7 s) and process or native-library overhead.
- **It is easier to integrate.** CDT is pure Java on Maven Central under EPL-2.0. srcML is a native C++ executable or library under **GPL-3.0-only**, while RefactoringMiner is MIT-licensed.

**Bottom line.** For AST diff generation and refactoring detection, the decisive requirements are expression-level structure, operator and node types, and declaration-aware disambiguation. CDT provides these and srcML, by design, does not. srcML's strengths (robustness, preprocessor-branch coverage, heuristics without headers) are real, but RefactoringMiner already gets most of their effect on top of CDT: stubs and re-parses cut problem text from 7.0% to 1.6% of the corpus (0.6% of the larger corpus cached on 2026-12-07, and 0.33% of the 2,016 files cached on 2026-12-14, unchanged on 2026-12-15, section 6), and inactive branches are re-parsed. Switching to srcML would mean rebuilding the expression trees and semantic disambiguation that CDT already provides. It would also bring back exactly the ambiguity problems srcML leaves to its consumer, and introduce a GPL native dependency. Keeping CDT is the better choice for these goals. Section 11 lists ideas worth borrowing from srcML.

## 2. Setup and method

**Versions.**

| Component | Version |
|---|---|
| srcML | **1.2.0**, the latest release (2026-10-28): the official macOS arm64 binary, plus a source build of the `v1.2.0` tag (Release, `-O3`) that produces byte-identical output on the whole corpus. Key results were cross-checked with the official 1.1.0 binary. |
| Eclipse CDT | `io.joern:eclipse-cdt-core:9.3.200.202607131546+1`, the dependency RefactoringMiner uses (GNU C++ parser) |
| RefactoringMiner | master at `220530700` |
| Machine | Apple Silicon (arm64); all timings single-threaded unless stated |

**Three configurations are compared throughout:**

- **srcML:** `srcml -l C++` with default options (preprocessor markup on, `#else` branches marked up). `--position --tabs 1` was added where positions were needed.
- **Raw CDT:** CDT's GNU C++ parser with no include paths, no stubs and no re-parses, plus `OPTION_PARSE_INACTIVE_CODE`. This is the fair "parser against parser" comparison.
- **RM pipeline:** `CppFileProcessor.parse`, i.e., what RefactoringMiner actually uses. It is CDT plus forced-include stubs (`cpp-stubs/std.h`, `gtest.h`, `absl.h`, `protobuf.h`, `linux.h`), plus re-parses that declare unknown declaration macros, function templates and class templates found in the file. Since the comparison, the stubs `threadsafety.h`, `qt.h`, `catch2.h` and `windows.h` were added, each given only to the files that use its macros, and the re-parses also define C++ keywords used as names in C files, blank K&R declaration lists, and define the unknown macros of the branches not taken (sections 5 and 6). Since 2026-12-14, `CppLanguage` also overrides two methods of CDT's parser for the code of branches not taken (S5). For the AST diff, `CppTreeGenerator` additionally re-parses problem and inactive fragments.

**Corpus.** These are all C/C++ files cached for RefactoringMiner's C/C++ test commits, minus 10 files that are not valid UTF-8 and were excluded so offsets can be compared exactly. That leaves **769 files, 31.1 MB, 851,130 lines**: 115 `.c`, 202 headers, and the rest C++. They come from fallout2-ce (230), tensorflow/XLA (179), Hyprland (118), duckdb (108), llama.cpp (30), RefactoringMiner's own C++ test sources (28), linux (16), rm-action-test (14), flatbuffers (12), drill (12), bitcoin (8), googletest (6), Catch2 (6) and opencv (2). All files were parsed as C++ by both tools, which is what RefactoringMiner does today.

**Alignment.** srcML positions (1-based line:column, counting code points, inclusive end) were converted to UTF-16 offsets, CDT's native unit. Elements were then matched by **exact span**. This compares the same text region in both parsers without having to match names. Section 6 classifies the disagreements by cause.

## 3. What RefactoringMiner needs from a C/C++ parser

RefactoringMiner uses the parser in two places, and both shape the requirements:

1. **The program model** (`CppFileProcessor`, `CppVisitor`, `CppOperationBody`). It builds classes, functions (operations), attributes, and statement trees. Each statement carries its variable declarations, calls with receiver and arguments, object creations, infix expressions with operators, ternaries, casts, lambdas, literals, and so on. Statement mapping, replacement detection (e.g., `a + b` → `a + c`), and refactoring detection (Extract/Inline Variable, Extract Method, Rename, and so on) all work on these typed sub-expressions. The C++ model references `IASTBinaryExpression` more than any other CDT node type (42 references). It also uses name resolution (13 `resolveBinding` calls) to tell type names from other names.
2. **The AST diff** (`CppTreeGenerator` plus GumTree-style matching). This needs a fine-grained tree with exact offsets. Moved or extracted sub-expressions have to exist as nodes to be mapped as units. For example, the initializer of an extracted variable maps to the sub-expression it replaced (scenario S10).

Because RefactoringMiner analyzes commits file by file, **headers and build flags are never available**. Raw robustness without headers therefore matters, and so does the ability to repair a parse when it goes wrong.

## 4. Architectural differences

| Aspect | Eclipse CDT | srcML |
|---|---|---|
| Kind of parser | Full C/C++ front end (DOM AST), with preprocessor, macro expansion, ambiguity nodes resolved by semantic lookup, and bindings | "Island-style" markup parser (ANTLR 2) that wraps the original text in XML tags using heuristics; no preprocessing, no semantics |
| Expressions | Typed, nested trees: `BinaryExpression(op)`, `UnaryExpression(op)`, `FunctionCallExpression`, `FieldReference`, `ArraySubscriptExpression`, `CastExpression`, `NewExpression`, `SimpleTypeConstructorExpression`, `LambdaExpression`, `ConditionalExpression`, and so on | Flat `<expr>` containing `<name>`, `<operator>`, `<literal>`, `<call>`, `<ternary>`, `<lambda>`, `<cast>` (named casts only); no precedence nesting; unary and binary operators share the `<operator>` tag |
| Preprocessor | Expands macros it knows, evaluates `#if` (one configuration), keeps inactive declarations without bodies | Marks up directives and parses **all** branches as if they were one text (except `#if 0` by default) |
| Unknown macros | Usually problem nodes, unless defined, e.g., via forced-include stubs | Heuristics: `NAME(args)` at statement level becomes `<macro>` or `<call>`; some positions (class heads, specifiers) are recognized |
| Errors | Explicit `IASTProblem*` nodes | None; misparses are silent, and unparsable characters stay as untagged text |
| Semantic info | Bindings, scopes, types (complete when declarations are visible) | None |
| Fidelity | Offsets into the original text; tokens between nodes (punctuation, comments) need to be reconstructed by the consumer | Lossless markup: the XML text content *is* the source (extraction in 1.2.0 needs `--src-encoding=UTF-8`, see section 6) |
| Positions | UTF-16 offsets (the same unit as Java strings) | Optional line:column, counting code points and expanding tabs (default tab stop 8) |
| Runtime | Pure Java library | Native C++ executable and library (`libsrcml`); bindings exist for some languages, not for Java |
| License | EPL-2.0 | GPL-3.0-only |

## 5. Scenarios

Each scenario isolates one behavior. The outputs are abridged from the real tool output. "RM pipeline" is shown only where it differs from raw CDT.

### S1. Expressions and operator precedence

```cpp
int x = a + b * c;
bool y = a && b || !c;
return (a + b) * c;
```

srcML:

```
expr `a + b * c`        → name a, operator +, name b, operator *, name c
expr `a && b || !c`     → name a, operator &&, name b, operator ||, operator !, name c
```

CDT:

```
BinaryExpression `a + b * c`
  IdExpression a
  BinaryExpression `b * c`
BinaryExpression `a && b || !c`
  BinaryExpression `a && b`
  UnaryExpression `!c`
```

The same holds for operator kinds:

```
x = -a - b;       srcML: <operator>-</operator><name>a</name> <operator>-</operator> <name>b</name>
y = *p * q;       srcML: <operator>*</operator><name>p</name> <operator>*</operator> <name>q</name>
v = (int)d + e;   srcML: <operator>(</operator><name>int</name><operator>)</operator><name>d</name> ...
o = new Foo(1);   srcML: <operator>new</operator> <call>Foo(1)</call>
```

**Verdict: CDT.** srcML gives no node for `b * c`, no unary/binary distinction, no C-style cast node, and treats an object creation as a `new` token followed by a call. Turning this into what RefactoringMiner needs would mean writing a C++ expression parser over srcML's tokens. That parser would face the same ambiguities srcML avoided, e.g., whether `(T)-x` is a cast or a subtraction, which depends on whether `T` is a type.

### S2. Templates without headers

```cpp
auto p = std::make_unique<Foo>(x);
ns::convert<int>(value);
std::vector<Item> items = load();
absl::StatusOr<Model> model = Build(cfg);
bool lt = a < b && c > d;
bool cmp = a < b > c;
```

| Line | srcML | Raw CDT | RM pipeline |
|---|---|---|---|
| `std::make_unique<Foo>(x)` | ✅ call with template arguments | ❌ `(std::make_unique < Foo) > (x)` | ✅ call |
| `ns::convert<int>(value);` | ✅ call | ❌ declaration of variable `value` | ❌ declaration (see below) |
| `std::vector<Item> items = load();` | ✅ declaration | ❌ comparison chain | ✅ declaration |
| `absl::StatusOr<Model> model = …` | ✅ declaration | ❌ comparison chain | ✅ declaration |
| `a < b && c > d` | ❌ template `a<b && c>` followed by `d` | ✅ `(a<b) && (c>d)` | ✅ |
| `a < b > c` | ❌ template `a<b>` followed by `c` | ✅ `(a<b) > c` | ✅ |
| **Correct** | **4/6** | **2/6** | **5/6** |

**Verdict: srcML beats raw CDT; RM pipeline is best.** srcML's heuristic prefers templates, which is usually right in real code but wrong for genuine comparisons. Raw CDT, lacking declarations, follows the grammar literally. RefactoringMiner fixes this by detecting misparsed names and re-parsing with generated declarations (`template<class...> int f(...);`, class templates, namespaces). That costs about 5× the raw parse time (section 7). `ns::convert<int>(value);` is genuinely ambiguous in C++: if `convert` were a class template, it *would* declare a variable. CDT applies the standard's rule that anything that can be a declaration is one. srcML's guess (a call) is more often what the author meant.

### S3. Declaration/expression ambiguities, without and with declarations

Without declarations:

```cpp
a * b;   T(x);   Foo bar(baz);   Widget w();   x(y);
```

| Statement | srcML | Raw CDT | RM pipeline |
|---|---|---|---|
| `a * b;` | declaration | declaration | declaration |
| `T(x);` | expression | declaration | expression |
| `Foo bar(baz);` | declaration | declaration | declaration |
| `Widget w();` | declaration | declaration | declaration |
| `x(y);` | expression | expression | declaration |

Without declarations, these are undecidable, and both parsers guess. CDT's guess depends on what it knows. Raw CDT reads `T(x);` as declaring `x`, so `x(y);` is then a call. The RM pipeline declares `T` as a function (its misparsed-call repair), so `T(x);` is a call and `x(y);` becomes a declaration.

With the declarations in the same file:

```cpp
struct T { T(int); };  void x(int);  struct Foo { Foo(int); };
template <class U> U convert(int);
void f(int a, int b, int y, int baz) {
  a * b;  T(y);  x(y);  Foo bar(baz);  convert<int>(y);
}
```

| Statement | Correct reading | srcML | CDT (raw and RM) |
|---|---|---|---|
| `a * b;` | expression (`a` is an `int`) | ❌ declaration of pointer `b` | ✅ expression |
| `T(y);` | expression (redeclaring `y` would be ill-formed) | ✅ expression | ✅ expression |
| `x(y);` | call | ✅ | ✅ |
| `Foo bar(baz);` | declaration | ✅ | ✅ |
| `convert<int>(y);` | call | ✅ | ✅ |

**Verdict: CDT, whenever the declarations are visible** (same file, or provided by a stub). srcML's output never depends on declarations, so it can't improve when more context is available.

### S4. Macros

```cpp
class DUCKDB_API Catalog {
  Q_OBJECT
public:
  DUCKDB_API virtual void Drop(const std::string &name);
  int stats_ ABSL_GUARDED_BY(mu_);
};
absl::Status Run(Ctx &ctx) {
  TF_RET_CHECK(ctx.ok()) << "bad context";
  ASSIGN_OR_RETURN(auto plan, Plan(ctx));
  LOG(INFO) << "running " << plan.name();
  FOR_EACH_CHILD(child, plan) { Visit(child); }
  return absl::OkStatus();
}
TEST(CatalogTest, Drops) { EXPECT_EQ(Drop("a"), 1); }
```

| Construct | srcML | Raw CDT | RM pipeline |
|---|---|---|---|
| `class DUCKDB_API Catalog {` | ✅ `<macro>` in class head | ❌ whole class is a problem | ✅ class (macro before or after the class name defined as empty, **fixed in 796d59f41, 2026-11-22**; was ❌ problem*) |
| `Q_OBJECT` | ✅ `<macro>` | ❌ (same problem) | ✅ class (Qt stub for the files using Qt: `Q_OBJECT`, `Q_PROPERTY(...)` and the other class-body macros defined as empty, `signals` as `public`, `slots` and `emit` as empty, **fixed on 2026-11-24**; was ❌ problem*) |
| `DUCKDB_API virtual void Drop(...)` | ✅ (macro absorbed into the type) | ❌ | ✅ (unknown-declaration-macro re-parse) |
| `int stats_ ABSL_GUARDED_BY(mu_);` | ❌ function `ABSL_GUARDED_BY` with parameter `mu_` | ❌ | ✅ attribute (absl stub) |
| `TF_RET_CHECK(c) << "msg";` | ✅ call `<<` literal | ✅ | ✅ |
| `ASSIGN_OR_RETURN(auto plan, Plan(ctx));` | ✅ call with arguments `auto plan`, `Plan(ctx)` | ❌ problem | ✅ one call statement in the model with the declaration `plan` of its first argument, like the AST diff tree, which re-parses it as the macro name plus an argument list whose first argument is a declaration (**fixed in 4968cb41d, 2026-11-22**; was ❌ problem in the model, without the declaration) |
| `FOR_EACH_CHILD(child, plan) { ... }` | ✅ `<macro>` + block | ❌ call + problem `)` + block | ✅ call statement + block, the same as srcML (rechecked on 2026-11-24; was listed as ❌ same). The block, or the single statement of the form without braces, is not the body of the macro: it stays the next statement. In the corpus the shape occurs only in Linux code (`list_for_each_entry`, `for_each_vma`, `for_each_cpu`, …, 22 uses) |
| `TEST(Suite, Name) { ... }` | ❌ `<macro>` followed by a detached block (no function) | ❌ problem | ✅ function `Suite_Name_Test::TestBody` with `@Test` (gtest stub, when the file includes gtest) |
| `void f() EXCLUSIVE_LOCKS_REQUIRED(cs_main) {...}`, `[&]() EXCLUSIVE_LOCKS_REQUIRED(cs) {...}` | ✅ function / lambda | ❌ problem | ✅ thread safety stub (**fixed in 1d5ab0ca6, 2026-11-22**; was ❌ problem) |
| `snprintf(t, 11, "%09" PRId64, ns);` | ✅ call with a string concatenation | ❌ problem | ✅ call with one string literal (`<inttypes.h>` macros in the std stub, **fixed in 2726d05d2, 2026-11-22**; was ❌ problem) |
| `obsolete[1] = PARSE_A " and " PARSE_B " instead";` (string macros from headers CDT does not have) | not measured (the `PRId64` row above suggests a string concatenation) | ❌ split into statements and problems | ✅ assignment with one string literal (names next to string literals defined as `""` in a re-parse kept only when the problems decrease, **fixed in 847949197, 2026-11-22**; was ❌ problem, and the model's statement ended at the first macro, i.e., openpbs `parse.c`) |
| `if UNLIKELY (x) return; else f();` | ✅ `if` with `UNLIKELY` as `<macro>` | ❌ problem | ✅ `if` with condition `x` in the model and the AST diff tree (unknown macro defined as empty, **fixed in cbde48111, 2026-11-22**; was ❌ problem in the model, and the tree's fragment re-parse left `else` as an ERROR node after a comment like `if UNLIKELY /* c */ (x)`) |

The last three rows are corpus constructs (bitcoin, llama.cpp, Hyprland; see section 6), not lines of the snippet above.

\* No corpus file contains a class-head export macro before the class name or `Q_OBJECT`. The corpus does contain the same gap with the macro after the class name: flatbuffers' `class Builder FLATBUFFERS_FINAL_CLASS {` and `class Verifier FLATBUFFERS_FINAL_CLASS {` in `flexbuffers.h`, which hid 133 member functions per version. Both shapes are ✅ fixed in 796d59f41 (2026-11-22). `Q_OBJECT` is ✅ fixed by the Qt stub (2026-11-24), validated with a unit test since the corpus has no Qt code.

srcML's only configuration hook for macros is `srcml_archive_register_macro(token, type)`. It assigns one of six token categories (`src:macro`, `src:name`, `src:type`, `src:specifier`, `src:label`, `src:case`). In 1.2.0 it is not in the public header and not exposed on the command line. We called it through the exported symbol and saw **no change** in the markup; we did not root-cause whether that was our usage or a defect. Even when it works, it is a token category, not an expansion, so it can't make `TEST(...)` a function or `ASSIGN_OR_RETURN(auto x, e)` a declaration. CDT expands real definitions, which is what the stubs exploit.

**Verdict: mixed.** srcML's generic heuristics handle more unknown macros out of the box. CDT with stubs handles the frequent library macros *semantically* (tests become functions with test annotations, and `DO_` becomes the `if(!(x)) goto failure` it really is), which matters for refactoring detection. Section 6 quantifies this.

**Follow-up (2026-12-07): the macros of the srcMove thesis commits.** The 46 C/C++ commits of N. Stafford's srcMove thesis (Notepad++, OpenCV, SQLite and zlib, not part of this corpus) left 1.97% of their C/C++ text in problem nodes, mostly because of macro positions that the repair did not handle yet. Three rounds of generic rules, with no project-specific stub except the Windows SDK and Qt macros, took the unparsed text to 0.00% (2,256 problem nodes to 15), with no file worse:
- ✅ **206115765b**: unknown annotation macros in parameter lists (`CV_OUT int &idx`, `T* WEBP_RESTRICT const it`, `__inout POINT *p`), after a signature (`void f() const CV_OVERRIDE {`), in qualified function heads (`bool SCI_METHOD Document::f(`) and before a type keyword (`static SQLITE_NOINLINE int f(`). The names used as the types of initialized variables (`HRESULT hr = S_OK;`) are never defined as macros. The gtest stub is also given to the files that start a line with `TEST(`, and a Catch2 stub makes `TEST_CASE("Name", "[tag]")` a test function named after its test case.
- ✅ **a0a9eca1fa**: a Windows stub with the calling conventions and the COM method macros (`STDMETHODIMP` as `HRESULT STDMETHODCALLTYPE`); a macro whose argument is a name, followed by a body, as the head of that function (`WEBP_DSP_INIT_FUNC(VP8DspInit) {...}`); unknown macro calls alone on their lines without semicolons; unknown macros inside the definition of a known macro; `INSTANTIATE_TEST_CASE_P`; and misparsed calls of `::f(x);` and `Class::f(x);`, declared globally or in the unknown class.
- ✅ **f10a24df9a**: a Qt stub for `SIGNAL`/`SLOT`, `foreach` and `forever`; MSVC calling conventions, `FAR` and `NEAR`; `offsetof`; calling-convention macros in typedefs (`typedef IppStatus (CV_STDCALL *f)(...);`); macro names alone on their lines; macros that are part of a statement (`TESTONLY( rc = ) f(x);`, `VVA_ONLY( a = b; )`), but not status macros with several arguments such as `ASSIGN_OR_RETURN(auto x, f(y))`; statement macros called without a semicolon (SQLite's `IOTRACE((...))`); attribute macros between a type and a name (`float CV_DECL_ALIGNED(16) buf[n];`); and member function templates of unknown classes (`bits.at<uchar>(row, col)`).
- ✅ **19434a7a44**: unknown macros used only in branches not taken, i.e., `CV_OVERRIDE` in an `#ifdef HAVE_IPP_IW` class, are defined in a separate step, kept when they remove problems of these branches without adding problems to the taken code.

The 15 problem nodes left are code that is not valid without its headers or that is not C++: calls that CDT rejects as having invalid types, i.e., `ChooseCursor` in Notepad++'s `PlatWin.cxx`, GTK's `gtk_widget_*` and zlib's `bi_flush`, which would need a change in the model; a cast to a type with `z_const`; `CV_MAT_ELEM(...) = x;`; `ASSERT_NO_THROW({...});` with a block argument; `TEXT("a") TEXT(")")` concatenations; and the regular expression test data of `regex.cxx`. Section 6 measures the effect of these rules on this corpus.

### S5. Conditional compilation

```cpp
#ifdef CONFIG_VMAP_STACK
static int alloc_stack(struct task *tsk, int node) { void *stack = vmalloc(node); return stack ? 0 : -1; }
#else
static int alloc_stack(struct task *tsk, int node) { return kmalloc(node) ? 0 : -1; }
#endif

int g(int x) {
#if defined(_WIN32)
  if (x > 0) {
#else
  if (x >= 0) {
#endif
    return 1;
  }
  return 0;
}
```

- **srcML** marks up *both* `alloc_stack` variants completely. For `g`, it parses both branches as one text: the `#else` branch's `if (x >= 0) {` becomes an `if` **nested inside** the first `if`'s block, and the closing brace is attributed accordingly. That structure is wrong.
- **Raw CDT** gives the active `alloc_stack` (`#else`) with its body. The inactive variant is a declaration without a body. In `g`, the active branch is parsed correctly, and the inactive `if (x > 0) {` is not part of the AST.
- **RM pipeline / AST diff tree:**
  - Both `alloc_stack` variants have bodies, because `CppConditionalBodies` re-parses the inactive branch with the directives blanked.
  - In `g`, the active `if` is a proper `if_statement`, and the inactive `if (x > 0) {` is kept as a sequence of token leaves, so it can still be mapped.
  - The model gives each variant a `preprocessorBranch` identity (issue #1218). Since 0ec5d77d54 (2026-12-14), fields and enum constants declared in sibling branches are variants as well, e.g., `re_nsub` declared as `std::size_t re_nsub;` under `#ifdef __cplusplus` and as `size_t re_nsub;` under `#else` in notepad-plus-plus `cregex.hpp`. Before, the model kept only the field of the branch taken. Every element in a branch also records its enclosing branches, and an element is paired with the counterpart in its closest branches.

**Verdict: srcML for whole-declaration variants; CDT for directives that split a statement.** srcML gets function variants for free. RefactoringMiner had to build this on top of CDT. When a directive splits a statement, srcML's "concatenate all branches" model produces a wrong structure, while CDT's one configuration is correct and the inactive text stays available as tokens.

**Follow-up (2026-11-22): directives that split an `if`/`else` chain.** The openpbs C-to-C++ migration f2c5f686 has `#ifdef NAS` branches inside `if`/`else` chains, which the AST diff tree turned into `ERROR` nodes or loose tokens:

- A branch that continues the chain of the code before it, i.e., `if (a) x; else if (b) y;` followed by `#ifdef NAS else if (c) return z; #endif`: ✅ **fixed in e0de039a0 (2026-11-22)**. The branch is parsed after an `if(0);` that is not in the code, and its `else` and `if` statements are nodes of the branch. The model's statements in these branches now find their tree nodes (`sort.c`, `queue_info.c`).
- A branch between the condition of an `if` and its statement, i.e., `if (x)` followed by `#ifdef NAS return a; #else return b; #endif`: ✅ **fixed in 2d4952914 (2026-11-22)**. The condition clause ended at the last `)` before the active statement, which was inside the branch, so the code of the branch was in the condition. It now ends at the `)` after the condition. The branch is parsed after an `if(0)` that is not in the code, as a statement followed by its `else` clauses, i.e., `f(a); else if (y) g(a);` in `misc.c`.
- A branch that continues the chain right after it, where the model and the tree disagreed: the model parses the code of the branch with the code before it, so the chain continues into the branch, while the tree, built from the active code, ended the chain before the branch, and the `if` and `else` nodes of the chain were not found by location. The model is right, since an `else` belongs to the `if` before it and a branch without `#else` only adds code: ✅ **fixed in 4cc58ee0d (2026-11-22)**. The branch is in the last `if` of the chain, and the `if` statements and `else` clauses containing it end with the branch, with the locations of the model. The `#ifdef` of the branch is then inside the `if` and its `#endif` after it, so they are not grouped, and the ungrouped directive is matched like a token next to its mapped siblings.
- A branch between the statement of an `if` and its `else` clause, i.e., `if (a) x;` followed by `#ifdef NAS if (b) y; #endif else z;` in `parse.c`: the model parses the branch with the code around it, so the `else` belongs to the last `if` of the branch, while the tree, built from the active code, gave it to the first `if`: ✅ **fixed in 03a76d145 (2026-11-22)**. The first `if` ends with its statement, the branch is parsed as statements, and the `else` clause is in the last `if` of the branch, with the locations of the model. The directives are not grouped, like above.
- A call split across branches, i.e., `#ifdef NAS sprintf(buf, "%u", a, #else sprintf(buf, "%d", a, #endif b);` in `fifo.c`: the untaken half is not code on its own, so it stays an `ERROR` node, and the model has no statement for it, while parsing it with the shared rest would give two calls owning the same tokens. ⚠️ **Partly fixed in c1496888a (2026-11-22)**: an `ERROR` node identical to the one next to the same mapped sibling in the other version is matched as a whole, like the tokens. An untaken half that changes between the versions still has only its tokens matched.
- An inactive `#ifdef` with `else if` clauses before an active `else`, i.e., linux bba90e09 `signal.c` (`SEGV_PKUERR`), an inactive branch between a label and its statement (linux b235beea `fork.c`, `CONFIG_NUMA`), and a taken branch whose code is one problem (zlib e9d5486e `deflate.c`): ✅ **fixed in 866be7a6e2 (2026-12-04)**. The first continues the `if` chain in the AST diff tree, the second gives the label its statement, and the third is blanked like a branch not taken, which removes every "Tree not found" in the C files of the C++ AST diff cases.
- An inactive branch whose directive line ends in a comment continuing on the next lines, i.e., `#ifdef _USRDLL /* ... */` in openpbs `pbs_internal.h`, started inside the comment, whose text became an `ERROR` node swallowing the first declaration: ✅ **fixed in 19434a7a44 (2026-12-07)**. The branch starts after the comment.

**Follow-up (2026-12-14): two CDT bugs in the code of branches not taken.** Both are fixed in 0ec5d77d54 by overriding methods of CDT's parser in `CppLanguage`.
- **Braces counted in every branch.** CDT skips the body of a function in a branch not taken by counting its braces. It counted them in all the branches of the `#if` groups inside the body, so a condition split by a directive (`else if(… &&\n#ifndef HAVE_BORINGSSL_LIKE\n(a)) {\n#else\n(b)) {\n#endif`) opened two blocks and closed one. In curl `lib/vtls/openssl.c`, which is all inside `#ifdef USE_OPENSSL`, `ossl_connect_step2` became one problem declaration that ran to the end of the file and dropped 21 functions. In sqlite `os_win.c`, inside `#if SQLITE_OS_WIN`, 64 to 79 functions were dropped. The braces are now counted in the first branch of each group only. ✅ **Fixed**.
- **A linkage block opened in a group.** In `#ifdef __cplusplus\nextern "C" {\n#endif`, CDT gives the declarations of the block the nesting of the `#ifdef`. It then took the `#else` of a later group for a sibling of `#ifdef __cplusplus` and skipped that group's branches. In zlib `zlib.h`, the prototypes under `#ifndef Z_SOLO … #else` were missing from the model. The declarations of such a block now get the nesting outside the group. ✅ **Fixed**.
- Side effect: a function header split by a group, i.e., `TEST(A, DISABLED_B) {\n#else\nTEST(A, B) {` in googletest `gmock-matchers-comparisons_test.cc`, now gives a problem node that reaches into the `#else` header, 49 characters more per version. No function definition is lost.

### S6. Modern C++ (C++20/23)

| Construct | srcML | Raw CDT | RM pipeline |
|---|---|---|---|
| `import std;` | ❌ declaration | ❌ variable declaration | ❌ attribute `std` of type `import` |
| `concept C = requires(T a) {...};` | ⚠️ declaration of type `concept`, `requires(...)` as `<macro>` | ❌ problem | ✅ attribute of type `concept`, `concept_definition` with a `requires_expression` (only simple requirements; see below) |
| `template <Hashable T>` | ✅ | ✅ parsed (as a typed non-type parameter) | ✅ |
| `auto operator<=>(const P&) const = default;` | ✅ | ❌ problem | ✅ operation `operator <=>` |
| `co_await sleep(1);` | ❌ declaration of type `co_await` | ❌ declaration | ❌ declaration of type `co_await` |
| `co_return 42;` | ⚠️ expression starting with name `co_return` | ❌ split + problem | ❌ split into the statements `co_return` and `42;` |
| `auto [k, v] = *m.begin();` | ❌ expression with an index `[k, v]` | ✅ structured binding | ✅ `structured_binding_declarator` |
| `if constexpr (...)` | ✅ | ✅ | ✅ |
| `[](auto... xs) { return (xs + ...); }` | ❌ lambda parameters lost, body as argument list | ✅ | ⚠️ parsed, but the fold is a generic `FoldExpression` node |
| `[]<typename U>(U u) { return u; }` | ❌ flat tokens + empty statement | ❌ problem | ❌ `ERROR` node (the model keeps the statement text) |
| `P p{.x = 1, .y = 2};` | ✅ | ❌ problem | ✅ one declaration with an `initializer_list` |
| `m \| std::views::keys \| std::views::take(3)` | ✅ | ✅ | ✅ |
| `using enum Color;` | ✅ | ❌ problem | ❌ `ERROR` node (the model keeps the statement text) |
| **Correct** | **6/13** | **5/13** | **7/13** |

The RM pipeline column is from the full pipeline (model, refactoring detection and AST diff) on 2026-11-25, with a before/after pair per construct in which the enclosing function is renamed and a value changes. The rename was detected in all of them, so the column describes the model and the AST diff tree. The concept, `operator<=>` and `P p{...}` rows were fixed that day; the next subsection describes how.

**Verdict: RM pipeline now slightly ahead, all three incomplete.** Raw CDT fails loudly (problem nodes), and part of its C++20 support is switched off unless feature-test macros are defined, which RefactoringMiner now does. srcML fails silently with wrong shapes. RefactoringMiner's remaining gaps are modules, coroutines, template lambdas and `using enum`.

#### C++20 support in RefactoringMiner's full pipeline (issue #1131)

The table above is about the parsers. Issue #1131 asks whether RefactoringMiner as a whole supports C++20, so ten constructs were run through the full pipeline: the C++ model (`createModelForASTDiff`), refactoring detection, and the AST diff (`diffAtFileContents`). Each case is a before/after pair of one `.cpp` file in which the enclosing function (or field) is renamed and one value inside the construct changes. The check covers whether the model keeps the construct as one statement or member, whether the rename is detected, and whether the AST diff tree has the right shape with no `ERROR` nodes and no unmapped leaves.

The first run (HEAD 5053952e1) is the "before" column. The fixes described below were then made, and the "after" column is the same run with them.

| Construct | Before: model / AST diff tree | After: model / AST diff tree |
|---|---|---|
| `return {.keycode = std::stoi(key)};` (the issue's example) | ✅ one statement / ✅ `initializer_pair` / `field_designator` | ✅ / ✅ |
| `P p = {.x = 1, .y = 2};` | ✅ / ✅ | ✅ / ✅ |
| `auto p = P{.x = 1, .y = 2};` | ✅ / ✅ | ✅ / ✅ |
| `use({.x = 1, .y = 2});` | ✅ / ✅ | ✅ / ✅ |
| `p = {.x = 1, .y = 2};` (assignment) | ✅ / ✅ `assignment_expression` with an `initializer_list` | ✅ / ✅ |
| `P p = {.x = 1, .y = 2};` (member default) | ✅ attribute with initializer / ✅ | ✅ / ✅ |
| `P p{.x = 1, .y = 2};` | ❌ split into the statements `P` and `p{.x = 1, .y = 2};` / ❌ `expression_statement(P)` and a `compound_literal_expression` of type `p` | ✅ one statement / ✅ `declaration` with an `init_declarator` and an `initializer_list` |
| `concept HasX = requires(T t) { t.x; };` | ⚠️ the concept is missing / ❌ `ERROR` node covering the concept | ✅ attribute `HasX` of type `concept` with the constraint as initializer / ✅ `concept_definition` with a `requires_expression` |
| `auto operator<=>(const P&) const = default;` | ❌ the operator is missing from the class / ❌ `ERROR` node | ✅ operation `operator <=>` / ✅ `operator_name` and `default_method_clause` |
| `co_await g(1);` | ⚠️ the statement text is kept / ❌ a `declaration` of type `co_await` with declarator `g(1)` | unchanged |

The rename was detected in every case, both before and after. In these small functions the remaining statements were enough to match the bodies, so the broken constructs only showed up in the model and the tree. After the fixes, the only unmapped leaves in these cases are the values the after versions add.

**What was fixed (2026-11-25).**

- **CDT's own C++20 support is switched on.** The bundled CDT parses concepts, requires-expressions and requires clauses only when the macro `__cpp_concepts` is defined, and lexes `<=>` only when `__cpp_impl_three_way_comparison` is defined. A compiler in C++20 mode predefines these feature-test macros, but RefactoringMiner gave CDT no such macros. `CppLanguage` now adds both through its scanner configuration, which covers every C++ parse, including the fragments parsed again by `CppTreeGenerator`. CDT's third such macro, `__cpp_char8_t`, is left off: `const char8_t*` already parses as a named type without it, and it breaks `typedef unsigned char char8_t;` in older code.
- **CDT's concept support is completed where it was wrong.** CDT reads `template<typename T> requires C<T> int f();` as the expression `C < T > int(...)` and fails. It also allows only primary expressions in a concept, so it rejects `concept C = sizeof(T) > 1;`. `CppLanguage` parses a requires clause as the standard defines it, a conjunction or disjunction of primary expressions, and a concept's constraint as a full expression. CDT also drops a leading requires clause from its AST, so `CppTreeGenerator` parses it again as the trailing requires clause of a function.
- **Designators in braced initializers.** `P p{.x = 1};` now allows designators, like `return {...}` did since 2da462a0f. Designators are allowed only when the brace is directly followed by `.`. In C++20 the clauses of a list are either all designated or none, and only field designators exist, whereas CDT's designator mode also accepts GNU array designators, `[i] = v`. Without that restriction, CDT read the lambda in `Config c{0, [a](int x) { ... }};` (tensorflow's `gpu_compiler.cc`) as a designator and failed.
- **Model.** A concept is an attribute of type `concept` whose initializer is its constraint, located from its `concept` keyword, which CDT leaves out of the concept node. So renamed concepts and changed constraints are diffed like variables.
- **AST diff.** The tree has `concept_definition`, `requires_expression` with `requirement_seq` and `simple_requirement`, and `requires_clause` after the template parameters or after a function's parameters. A type parameter constrained by a concept with arguments, `template<std::convertible_to<int> T>`, is a `parameter_declaration` with the concept as its type, like the unqualified `template<C T>` already was. The method matcher maps paired requires clauses, and the field matcher maps a concept's template keyword and parameters.

The parsing cost is negligible: parsing all 765 C++ corpus files took 6.52 s per pass before and 6.59 s after, which is within noise. The corpus has no concepts, `<=>` or coroutines. The only parse change is two Hyprland `WindowRule.cpp` files, each with one problem node fewer, where `SBorderColorRule result{.…};` is now one declaration. That changed one expected file of `CppDiffTest`.

**Still open:**

- type, compound and nested requirements in a requires-expression, i.e., `typename T::type;`, `{ t.f() } -> std::same_as<int>;` and `requires sizeof(T) > 1;`. CDT parses the requirements as statements, so these remain `ERROR` nodes inside the `requirement_seq`, while the rest of the concept is parsed.
- abbreviated function templates with a constrained `auto`, `int k(C auto t)`
- coroutine keywords (`co_await`, and `co_return`, which is split into two statements), which this CDT has no tokens for
- modules (`import std;`), template lambdas (`[]<typename U>(U u) {...}`) and `using enum`, per the table above
- fold expressions, which parse but are generic `FoldExpression` nodes in the AST diff tree
- the initializer text of a member default keeps its `=`, so the attribute prints as `p = = {.x = 1, .y = 2}`
- `requires` and `concept` used as plain identifiers in pre-C++20 code are now problem nodes, which is what C++20 itself does; the corpus has none

### S7. C and GNU extensions (`.c` file)

```c
int old_style(a, b) int a; char *b; { return a; }
int g(int *p) {
  int new = 0;
  typeof(*p) v = ({ int t = *p; t + 1; });
  int arr[10] = { [0 ... 3] = 1, [5] = 2 };
  __attribute__((unused)) int u;
  asm volatile ("nop" ::: "memory");
  return v + new;
}
```

| Construct | CDT C parser (`GCCLanguage`) | RM today (parses `.c` as C++) | srcML (`-l C`) |
|---|---|---|---|
| K&R definition | ✅ `KnRFunctionDeclarator` | ✅ **fixed (2026-11-23)**: the C parser only locates the declaration lists, which the C++ parser parses on their own | ✅ |
| `new` as identifier | ✅ | ✅ **fixed in 555a97b0d (2026-11-22)**: re-parse with the keyword defined as a name | ✅ |
| `typeof(*p) v = ({...})` | ✅ | ✅ | ❌ split into `<macro>typeof(*p)</macro>` + expression `v = (...)` |
| range designators `[0 ... 3]` | ✅ | ✅ | ✅ |
| `__attribute__` | ✅ | ✅ | ⚠️ separate element before the declaration |
| `asm` | ✅ | ✅ | ✅ |

**Verdict: CDT's C parser.** RefactoringMiner currently sends `.c` files through the C++ parser. That is an integration choice, not a CDT limitation, and switching `.c` files to `GCCLanguage` would fix the two failures.

**Follow-up (2026-11-22): the switch was prototyped and not adopted.** The 123 `.c` files of the 795-file corpus held 36.8k problem characters (0.11% of the corpus), 35.4k of them in 18 Linux files. `GCCLanguage` with the Linux stub cut this to 16.3k, but mostly because it reads unknown kernel macros like `SYSCALL_DEFINE1(name, int __user *, x) {...}` as C89 implicit-`int` functions named `SYSCALL_DEFINE1`, which is not a meaningful model. The corpus has no K&R definitions; the only C-specific gain is `new` as an identifier (42 problem nodes in `mm/nommu.c`, `mm/mmap.c` and `kernel/fork.c`). The cost would have been porting about 410 references to C++-only AST classes in the model and the tree generator, and changing every `.c` expected file. The causes of the Linux problems were kernel macros, which the existing stub mechanism handles: ✅ **fixed in 941db409a (2026-11-22)**, with `SYSCALL_DEFINE0..6` defined like the kernel as functions `sys_<name>(t1 a1, ...)`, section attributes such as `__meminit`, `__init_or_module`, `__sched` and `noinstr` defined as empty, `offsetof`/`offsetofend` through `__builtin_offsetof`, and the `KERN_*` log levels as string literals. Linux problem text fell from 35.7k to 5.5k characters, and 46 function definitions were recovered. `DEFINE_PER_CPU` is deliberately not stubbed (its expansion in inactive branches disagrees with the AST diff tree). `new` as an identifier is ✅ **fixed in 555a97b0d (2026-11-22)** without the C parser: in `.c` and `.h` files, the C++-only keywords (`new`, `class`, `true`, `false`, `this`, ...) that occur only inside CDT problems are defined as names (`#define new new__rm_keyword_name`) in the included preamble, and the re-parse is kept only when the problems decrease. The names get back their spelling in the file, the AST diff tree does not treat these definitions as macro expansions, and the code of the branches that are not taken is parsed again with the same definitions (completed in 9ce7462e0, 2026-11-22: a file whose parsed code used the keyword as a name, i.e., `new->x = 0;` after the re-parse, counted it as a keyword in use, so `new->sh_type = 0;` in a `#ifdef NAS` branch of `node_info.c` stayed an `ERROR` node). A keyword that the parsed code of the file uses as a keyword, i.e., `new` in `p = new A();`, is never redefined, and C++ files are excluded. In the openpbs C-to-C++ migration f2c5f686 the `ERROR` nodes fell from 169 to 22 (the rest are unparseable `#ifdef NAS` fragments, identical in both versions), and RefactoringMiner now reports Rename Parameter `new` → `nattr`, `class` → `event_class` and Rename Variable `new` → `nnode`, `ngi`, `nse`, ... (31 refactorings).

**Follow-up (2026-11-23): K&R definitions without switching parsers.** ✅ **Done (2026-11-23).** The C parser is used only to locate the K&R declaration lists, and everything RefactoringMiner builds stays C++ AST, so none of the 410 references needed porting. For a `.c` or `.h` file with problems (including those in branches that are not taken), `GCCLanguage` parses the file with the preamble included and reports the declaration lists of its `ICASTKnRFunctionDeclarator`s. The C++ parser then parses the file again with these lists blanked, which keeps the offsets, so `int f(a, b) int a; char *b; { ... }` becomes a function definition whose body is parsed as C++; the re-parse is kept only when the problems decrease. A second C++ parse of only the lists gives their declarations. In the model, the parameters take the types of these declarations, or `int` when no declaration declares them (`f(c) { ... }`), and are located at their declarations. A definition is K&R only when its parameter list is written as names, so `zcfree(voidpf opaque)` with `voidpf` defined as empty stays as it was. The AST diff tree has the tree-sitter-c shape: the names in the `parameter_list` are `identifier`s, and the declarations are `declaration` children of the `function_definition` before its body, which map to the `parameter_declaration`s of the converted definition (`int a;` → `int a`). The code of the branches that are not taken is parsed again with the same lists blanked. As in tree-sitter-c, a macro call shaped like a K&R definition, i.e., `SYSCALL_DEFINE0(fork) { ... }`, now has an `identifier` instead of a `parameter_declaration` in the tree (three `kernel/fork.c` expected files changed; the model, which expands the stubbed macro, is unchanged). Results:

| Commit | Before | After |
|---|---|---|
| gwsw/less 8a6b818555 (splitting long functions, all K&R) | 0 refactorings; 972/1,049 unmapped nodes | 2 Extract Method + 1 Move Code; 34/134 unmapped nodes |
| madler/zlib e9d5486e66 (K&R → ANSI, 24 files) | 49.3k/54.1k unmapped nodes; e.g., 0/16 bodies in `deflate.c` | 31.5k/29.2k unmapped nodes; 16/16 bodies |
| torvalds/linux de0d3dc0e8 (`atari_pamsnet.c`, 11 K&R → ANSI) | 10/22 bodies; 1,371/1,783 unmapped nodes | 22/22 bodies; 101/53 unmapped nodes; Remove Parameter `fp` (an undeclared, implicit-`int` K&R parameter) |

The Linux commit is a `CppDiffTest` case. It was found by scanning v2.6.12, where only 11 files still had K&R definitions; the kernel commits titled "old-style function definition" change `f()` to `f(void)`. Two problems of the same commits that are not K&R are ✅ **fixed (2026-11-26)**:
- A macro between the return type and the name of a function, i.e., zlib's `int ZEXPORT deflate(...) {...}` or `const z_crc_t FAR * ZEXPORT get_crc_table(void) {...}`, made the definition a problem. For a problem declaration shaped like a function head, the re-parse with unknown declaration macros now defines as empty the macro names (written in capitals) between the return type and the name. The return type is the first word that is not a keyword, unless keywords are the return type, i.e., `ZEXPORT` in `unsigned long ZEXPORT crc32(...)`. In the AST diff tree the macro is an `identifier` child of the `function_definition`, as in tree-sitter-c.
- `public` defined as empty in `less.h`, i.e., `public int in_mca() {...}`, is a C++ keyword, so the re-parse with unknown declaration macros skipped it, and the keyword re-parse defined it as a name. In `.c` and `.h` files, an access keyword (`public`, `private`, `protected`) at the start of a line and followed by a name, which is in a problem, is now defined as empty instead of as a name. Like the other macros expanded to nothing before a declaration, it is an `identifier` child of the declaration in the AST diff tree.

| Commit | Before | After |
|---|---|---|
| madler/zlib e9d5486e66 | 104/106 bodies; 31.5k/29.2k unmapped nodes; e.g., 16/16 bodies in `deflate.c` | 170/172 bodies; 19.7k/17.4k unmapped nodes; 30/30 bodies in `deflate.c` |
| gwsw/less 8a6b818555 | 13/15 bodies; 34/134 of 6,527/6,632 nodes unmapped | 19/21 bodies; 34/134 of 7,840/7,945 nodes unmapped (all the recovered definitions are mapped); the same 3 refactorings |

**Follow-up (2026-11-28): the macros of old C code found by generic rules, without a zlib stub.** ✅ **Done in 8b11b1baae**, with zlib e9d5486e and less 8a6b8185 added to `CppDiffTest`. The macros of these projects come from their own headers (`zconf.h`, `less.h`), which a stub would have to copy, so the re-parse with unknown declaration macros now recognizes their shapes instead:
- **Prototype macros.** `#define OF(args) args` in the file, or a name followed by `((` in a problem declaration, i.e., `ZEXTERN int ZEXPORT deflate OF((z_streamp strm, int flush));`, is a prototype macro. Its calls are blanked in the parsed text (offsets kept) rather than expanded, because CDT locates the parameters of an expanded call at the whole call. In the AST diff tree, the macro name and its parentheses are leaves around the parameters, so a prototype written with `OF((...))` maps to the ANSI definition that replaced it.
- **Macros in declarations.** `FAR` in `unsigned char FAR *p` and `struct X FAR *p`, `z_const` at the start of a declaration statement, `local` before `uLong f(...)` (a single unknown name followed by a name that is not a macro), `ZEXTERN` (a capitalized word in the type position followed by a type and a name), and `constant` in less's `extern void constant *ml_search;` (any word after a type made only of keywords) are defined as empty. Names declared by `typedef` in the file are never treated as macros. The search repeats on each re-parse, because some macros, i.e., `FAR` inside bodies, only surface once the macro before a definition is defined; the K&R step runs it on its own re-parse too.
- **Taken branches that cannot be parsed.** A `#if` branch without nested directives whose problem runs past the end of the branch, i.e., the first half of an `if (` condition completed after `#endif`, is parsed as not taken, like srcML's single-text reading of all branches.
- **The AST diff tree.** Two plain names in a row start a declaration, not a call; prototypes map to the declarator of the function definition that replaces them; directives with several equal candidates are paired only within the same function and with their mutually most similar sibling; identical statements of branches that are not taken, between two mapped directives, are matched (`return Z_STREAM_ERROR;` in `if (x) #ifdef Z_SOLO ... #else ... #endif`).

Further fixes found while reviewing the zlib diff file by file: identical subtrees whose only mapped nodes are comments mapped to each other are matched (34d8a877ee; also 70 mappings in two tensorflow cases, such as `GetBuffer(copy, /*index=*/{})`); a block-shaped macro call ending an `if` or loop, i.e., `if (bflush) FLUSH_BLOCK(s, 0);`, is the call with its semicolon, which CDT otherwise parses as an empty statement after the `if` (e06d92bf16); and the declarators of a `typedef` that are not plain names, i.e., `*gzFile` in `typedef struct gzFile_s {...} *gzFile;`, are mapped (4d69ab500c).

| Commit | After the K&R fixes (2026-11-26) | After the macro rules (2026-11-28) |
|---|---|---|
| madler/zlib e9d5486e66 | 19.7k/17.4k unmapped nodes | 3,308/231 unmapped nodes; 209/209 function bodies; `inffast.c` 5/0 (was two-thirds of the file); `zlib.h` declares 100 functions in the model (was 0) |
| gwsw/less 8a6b818555 | 34/134 unmapped nodes | 34/134 unmapped nodes; `ml_search` is a `void *` attribute; the same 3 refactorings |

The unmapped nodes left in zlib are mostly code that the commit removed (the `OF` prototypes of `test/example.c`, `test/minigzip.c` and `trees.c`), the `OF` name and parentheses of the prototypes in `zlib.h`, which have no counterpart in the ANSI declarations, and a few nodes per K&R definition head, i.e., `send_all_trees(s, lcodes, dcodes, blcodes)`. A function pointer parameter or variable, i.e., `void (*init)(void)`, is typed in the model by its return type, its pointer and its parameter types, `void (*)(void)` (**fixed 2026-11-29**; it was typed `void`), which also reports changed function pointer types, i.e., `int (*handler)()` -> `int (*handler)(const char *)` in openpbs f2c5f686. A function pointer member or global variable is an attribute with the same type, i.e., `int (*)(int)` for `int (*open)(int);` (**fixed 2026-12-07**; it was an operation whose return type was the return type of the function it points to), while a declarator whose name is directly followed by its parameter list is a function, i.e., `int (*f(int))(int);`.

### S8. Error recovery

```cpp
int before(int a) { return a + 1; }
int broken(int a) {
  if (a > 0 {
    return a;
  }
  return @ a;
}
int after(int b) { return b * 2; }
```

- **srcML** keeps `broken` as a function and the `if` with its block (the condition `(a > 0` is marked up oddly). `@` is left as untagged text, with no error indication.
- **CDT** keeps `before` and `after` intact. `broken` ends early: its `if` is a `ProblemStatement`, `return @ a;` and the stray `}` become problem declarations, and the problems are reported.

**Verdict: srcML degrades more gracefully; CDT tells you where it failed.** RefactoringMiner depends on that signal: it drives the stub, forced-include and fragment re-parses that bring problem text down from 7.0% to 1.6% of the corpus (0.6% on 2026-12-07, and 0.33% of the 2,016 files cached on 2026-12-14, section 6).

### S9. Positions and text fidelity

On a line with a tab, `é` and an emoji (`\tint s = 0; // café 😀`):

- srcML reports `2:9`–`2:18` for the declaration with the default tab stop 8 (`2:2`–`2:11` with `--tabs 1`). The comment ends at column 28, which counts the emoji as **one** column (a code point).
- CDT reports UTF-16 offsets (`[11,21]`, comment `[22,32]`), the unit Java strings and RefactoringMiner use.

Converting srcML positions requires per-line code-point to UTF-16 translation and care with tabs. That is doable but adds a layer. srcML's lossless round-trip is genuinely valuable for tooling that rewrites code, but RefactoringMiner already reconstructs the gap tokens between CDT nodes, so it gains little here.

### S10. What the flat expressions cost the AST diff: Extract Variable

```cpp
// before
return compute(a, b) + offset * scale;
// after
double scaled = offset * scale;
return compute(a, b) + scaled;
```

RefactoringMiner (CDT) reports `Extract Variable scaled : double` and maps the extracted initializer to the sub-expression it replaced, as one node:

```
binary_expression 56-70 (offset * scale, in the old return)  →  binary_expression 49-63 (initializer of scaled)
```

srcML markup of the old return statement:

```xml
<return>return <expr><call>compute(a, b)</call> <operator>+</operator> <name>offset</name> <operator>*</operator> <name>scale</name></expr>;</return>
```

There is **no node** for `offset * scale` on the old side, so a tree diff over srcML can only map the three tokens one by one. A tree-based refactoring detector has no sub-expression to relate to the new initializer. This is the general consequence of the 63,700 missing intermediate nodes counted in section 6.

## 6. Corpus-scale comparison

All numbers are for the 769-file corpus, **RM pipeline against srcML**, aligned by exact UTF-16 span. Raw CDT numbers are given where they differ meaningfully.

### Round-trip (srcML)

- **The markup is lossless.** `srcml -l C++ FILE | srcml -S --src-encoding=UTF-8` reproduced **all 779 original files byte for byte**, the 10 non-UTF-8 files included.
- **srcML 1.2.0's default extraction is not lossless.** Without `--src-encoding=UTF-8`, `srcml -S` changed **42 of 779 files**, every file containing non-ASCII text. Characters in Latin-1 (`é`, `µ`) are written as single Latin-1 bytes, and characters outside it (`’`, emoji) as XML character references (`&#8217;`). The XML itself is correct UTF-8, and srcML 1.1.0 round-trips the same files correctly with default options, so this is a 1.2.0 regression in extraction. It doesn't affect parsing.
- **`--to-dir` can write outside the target folder.** Extracting an archive whose units carry absolute file names (`srcml archive.xml --to-dir DIR`) wrote the files back to their **original absolute paths**, not under `DIR`, with the default encoding above. During this investigation it overwrote 42 cached input files, which we detected through git and restored. All results in this document were recomputed on the restored originals. Tools that drive srcML should pass relative file names (`--filename`) or avoid `--to-dir`.

### Text covered by CDT problem nodes

| | Problem characters | Share of corpus |
|---|---|---|
| Raw CDT | 2,186,714 | **7.0%** |
| RM pipeline (model parse) | 498,130 | **1.6%** |
| RM pipeline after the fixes of 2026-11-22 (1d5ab0ca6, 2726d05d2, cbde48111) | ✅ 412,075 of 32,178,144 | **1.3%** |
| RM pipeline after the class-head macro fix (796d59f41, 2026-11-22) | ✅ 344,154 of 32,178,144 | **1.1%** |
| RM pipeline after the Linux kernel stubs (941db409a, 2026-11-22) | ✅ 313,886 of 32,178,144 | **1.0%** |
| RM pipeline on 2026-12-07 (94656d8bcb), the 799 files cached by 2026-11-21 | ✅ 282,467 of 32,524,142 | **0.87%** |
| RM pipeline on 2026-12-07 (94656d8bcb), all 977 C/C++ files cached on 2026-12-07 | ✅ 283,067 of 37,105,918 | **0.76%** |
| RM pipeline after the Abseil nullability qualifiers and the `DUCKDB_GUARDED_BY` fix (2026-12-07), the 799 files cached by 2026-11-21 | ✅ 237,137 of 32,524,142 | **0.73%** |
| RM pipeline after the Abseil nullability qualifiers and the `DUCKDB_GUARDED_BY` fix (2026-12-07), all 977 files | ✅ 237,737 of 37,105,918 | **0.64%** |
| RM pipeline on 2026-12-14 (0ec5d77d54), the same 977 files | 237,737 of 37,105,918 | **0.64%** (unchanged) |
| RM pipeline at 17ae18f6cb (2026-12-07), all 2,016 C/C++ files cached on 2026-12-14 | 238,531 of 71,950,485 | **0.33%** |
| RM pipeline on 2026-12-14 (0ec5d77d54), all 2,016 files | 246,263 of 71,950,485 | **0.34%** |
| RM pipeline after the fix of the #1249 regression (2026-12-14), all 2,016 files | ✅ 239,501 of 71,950,485 | **0.33%** |
| The same, also counting the code of branches not taken: 17ae18f6cb → after the fix of the #1249 regression | ✅ 661,224 → 308,344 of 71,950,485 | **0.92% → 0.43%** |
| RM pipeline on 2026-12-15 (after b08ce9efd9 and the file-scope macro call fix), all 2,016 files, active code / also counting branches not taken | 239,501 / 308,344 of 71,950,485 | **0.33% / 0.43%** (unchanged) |

The last row was measured on the 795 C/C++ files cached on 2026-11-22: the corpus files plus those of test commits added since, with no file excluded for its encoding. On those files, the pipeline just before the fixes (7e7670b11) left 502,140 problem characters (1.56%), and the fixes cut them to 412,075 (1.28%). No file got more problem text. On the 779 files that already existed at `220530700`, the fixes cut problem text from 487,422 to 397,357 characters. The reduction comes from the bitcoin thread safety annotations (−55.1k), `if UNLIKELY (x)` in Hyprland (−22.8k), and the `PRI*` macros in llama.cpp (−12.2k), counted over both cached commits of each file. The class-head macro fix then removed the problem text of the two flatbuffers `flexbuffers.h` versions (−67.9k), leaving 344,154 characters (1.07%). The fixes of 4968cb41d and 4fa252151 change no problem text: they model the declaration in `ASSIGN_OR_RETURN(<declaration>, …)` and turn misread calls from declarations into calls. The Linux kernel stubs (941db409a) then cut the Linux files from 35.7k to 5.5k problem characters, leaving 313,886 (0.98%).

**Remeasured on 2026-12-07.** The rows of that day were measured with the code of 941db409a, of 94656d8bcb and of the two fixes described below, on the same files. On the 799 C/C++ files cached by 2026-11-21, the code of 941db409a leaves 317,932 problem characters, close to the 313,886 of the 795 files above, and the current code 282,467 (0.87%). The cache has grown to 977 C/C++ files since: openpbs f2c5f686 (128 files, with its parent commit), zlib e9d5486e (46), less 8a6b8185 (2) and linux de0d3dc0 (2) were added. On all of them, the code of 941db409a leaves 793,129 problem characters (2.14%), most of them in the old C code of zlib and less, whose K&R definitions and macros it did not parse, and the current code 283,067 (0.76%). Function definitions rose from 38,725 to 39,036. 104 files have less problem text, 871 the same and 2 more (see the last item below). The two fixes below then leave 237,737 characters (0.64%) and 39,060 function definitions, with no file worse than in either earlier measurement.

| Project | Files | 941db409a (2026-11-22) | 94656d8bcb (2026-12-07) | After the two fixes below | Main causes of the change |
|---|---|---|---|---|---|
| zlib | 46 | 417,573 | 250 | 250 | K&R definitions and the macros of old C code (S7) |
| tensorflow | 179 | 283,207 | 257,488 | 212,570 | `logical_buffer_analysis_test.cc` in two versions (13.7k → 0.8k and 12.7k → 0.7k, with 10 and 8 more function definitions); then the Abseil nullability qualifiers (−44.9k, 24 more function definitions) |
| less | 2 | 45,617 | 0 | 0 | K&R definitions, `public` defined as empty (S7) |
| bitcoin | 8 | 15,957 | 12,634 | 12,634 | `validation_chainstate_tests.cpp` |
| linux | 38 | 13,582 | 6,362 | 6,362 | `atari_pamsnet.c` (K&R), `arch/tile/kernel/process.c`, `mm/nommu.c` |
| openpbs | 128 | 7,945 | 0 | 0 | C++ keywords used as names, `#ifdef NAS` branches (S5, S7) |
| Hyprland | 124 | 5,341 | 5,339 | 5,339 | |
| fallout2-ce | 230 | 2,946 | 212 | 212 | `win32.c`, `sound.c` |
| duckdb | 110 | 300 | 712 | 300 | `DUCKDB_GUARDED_BY` regression and its fix, see below |
| googletest, Catch2, opencv, flatbuffers | 26 | 661 | 70 | 70 | `gmock-matchers.h`, Catch2 matchers |
| drill, llama.cpp, rm-action-test, RefactoringMiner's own C++ test sources | 86 | 0 | 0 | 0 | |

What the 237,737 characters left are:
- **84%: status macros with a declaration as argument**, `ASSIGN_OR_RETURN(auto x, f(y));` and `TF_ASSERT_OK_AND_ASSIGN(...)` (190.2k characters, 1,275 statements), plus `PJRT_ASSIGN_OR_RETURN` and `ABSL_ASSIGN_OR_RETURN` (8.6k). They stay problems for CDT by design: the model makes each one call statement with the declaration of its first argument (4968cb41d), and the AST diff tree parses it again as the macro name with an argument list. They grew from 185.7k characters in 1,249 statements, because the functions recovered by the nullability fix contain 26 more of them.
- **The rest** is scattered: `template` declarations (8.8k), `BOOST_FIXTURE_TEST_CASE` (7.2k), `REGISTER_XLA_OP` (2.2k), Linux `__setup` and `DEFINE_PER_CPU`, which is deliberately not stubbed (S7), and others.

Two problems found by this measurement were fixed on the same day:
- **Abseil's nullability qualifiers** after a pointer, `se::StreamExecutor* absl_nullable stream_exec`, left 49.4k characters unparsed (17% of the text left before the fix, 46 problems in 22 tensorflow files), each one a whole function, i.e., `GpuCompiler::CompileToBackendResult` (6.1k characters). The absl stub never defined these recent qualifiers: ✅ **fixed (2026-12-07)**, it now defines `absl_nullable`, `absl_nonnull` and `absl_nullability_unknown` as empty. In `CppDiffTest`, the tensorflow b7886e52 expected files gain 129 mappings (`tuner.cc`, `tuner.h`, `config_assigner.cc`), and in 3cdc59a6 `gpu_executable.cc`, `absl::StatusOr<BufferAllocation* absl_nonnull>` is a type instead of a comparison. RefactoringMiner now also reports the Remove Parameter `orchestrator` of `Tuner::Create` in b7886e52, whose old declaration was unparsed.
- **A regression of 206115765b**: duckdb's `pipeline.hpp` (both versions) left its three `DUCKDB_GUARDED_BY(...)` members unparsed (206 characters per version), which 941db409a parsed. On `ExternalInputEventState external_input_event_state DUCKDB_GUARDED_BY(external_input_lock) = ...;`, CDT reads `DUCKDB_GUARDED_BY(external_input_lock) = ...` as a variable of type `DUCKDB_GUARDED_BY`, and since 206115765b the types of initialized variables are never defined as macros: ✅ **fixed (2026-12-07)**. Only the variables declared by a name without parentheses count, i.e., `HRESULT hr = S_OK;`, since CDT reads a macro call with an initializer as a declarator in parentheses.

**Remeasured on 2026-12-14.** The code of 17ae18f6cb (the last 2026-12-07 rows), of 0ec5d77d54 and of the fix of the #1249 regression below were run on the same files with a new probe: problem characters as the union of the problem ranges in the file, function definitions, and the operations and fields of the model. On the 977 files, 17ae18f6cb gives exactly the 237,737 characters and 39,060 function definitions of the 2026-12-07 rows, so the rows above count active code only. The new rows also count the code of branches not taken, which the 2026-12-14 fixes are about.

The cache has grown to 2,016 C/C++ files from 21 projects. On 2026-12-07 the 45 commits of the srcMove thesis dataset were added (4ed94c7a8b: opencv 512 files, notepad-plus-plus 457, curl, sqlite, redis, linux and zlib), and on 2026-12-14 the commits of the new `CppDiffTest` cases of curl, sqlite and redis.

| Files (17ae18f6cb → after the #1249 fix) | Problem characters, active code | Also counting branches not taken | Function definitions | Model operations | Model fields |
|---|---|---|---|---|---|
| The 977 files of 2026-12-07 | 237,737 → 237,737 | 261,088 → 261,185 | 39,060 → 39,060 | 58,293 → 58,299 | 19,081 → 19,097 |
| The 1,039 files cached since | 794 → 1,764 | 400,136 → 47,159 | 33,823 → 37,765 | 52,869 → 56,170 | 18,827 → 19,104 |
| All 2,016 files | 238,531 → 239,501 | 661,224 → 308,344 | 72,883 → 76,825 | 111,162 → 114,469 | 37,908 → 38,201 |

| Project | Files | Problem characters, active code | Also counting branches not taken | Function definitions | Cause |
|---|---|---|---|---|---|
| sqlite | 24 | 0 → 970 | 256,054 → 1,298 | 880 → 1,038 | `os_win.c` in two versions: the braces of branches not taken (S5); the 970 new characters are `SimulateIOError(return SQLITE_IOERR_READ);`-style macro calls with a statement as argument, inside the 158 recovered functions |
| curl | 30 | 4 → 4 | 92,188 → 5,268 | 190 → 190 (+42 in branches not taken) | `openssl.c` in two versions: `ossl_connect_step2` (S5) |
| opencv | 512 | 356 → 356 | 51,220 → 39,919 | 8,729 → 12,513 | `hal/riscv-rvv/include/types.hpp` (+2,911 function definitions) and other RISC-V files: the braces of branches not taken. At 0ec5d77d54 the active code had 7,118 characters, from the regression below |
| zlib | 50 | unchanged | unchanged | unchanged | `zlib.h`: 6 more operations, the `Z_SOLO` prototypes (S5) |
| googletest | 6 | unchanged | 180 → 278 | unchanged | the side effect of S5 |

Field variants: 153 fields in 45 files whose parse did not change are new in the model (opencv 53, notepad-plus-plus 50, sqlite 20, curl 12, zlib 10, tensorflow 4, duckdb 2, redis 2), i.e., `re_nsub` of `cregex.hpp` (S5). No file lost an operation, a field or a function definition, except in the regression below at 0ec5d77d54, and none does after its fix.

**A regression of 5081a8c826 (#1249, 2026-12-08)**, found by this measurement: opencv `aruco_dictionary.hpp` (both versions) went from no problem to a problem covering the whole class `Dictionary` (3,852 characters) and its three `CV_EXPORTS` functions, so the model lost 12 and 11 operations and the 3 fields of each version. #1249 defines the name after a lone unknown name as the macro when the lone name is the type of a declaration CDT parsed. CDT reads the constructor `CV_WRAP Dictionary();` as a function `Dictionary` of type `CV_WRAP`, so in `CV_WRAP Mat getMarkerBits(int markerId) const;` the name `Mat` is defined as an empty macro instead of `CV_WRAP`, and every `Mat` of the class is lost. Without the constructor, the class parses. ✅ **Fixed (2026-12-14)**: a constructor, i.e., a function declarator named as its class inside the class or qualified by it (`Dictionary::Dictionary()`), no longer makes the name before it a type. Over the 2,016 files, only the two `aruco_dictionary.hpp` versions change, and both are back to no problem text, with their 12 and 11 operations and 3 fields.

**Remeasured on 2026-12-15.** The CDT parse is unchanged since the fix of the #1249 regression: the same 239,501 problem characters in active code, 308,344 also counting branches not taken, and 76,825 function definitions. The model has one more field, in sqlite `os_win.c` of 90dae0d0: a field of a sibling `#if` branch that the uppercase-type macro skip used to drop (d572904bc4).

The fixes of that day are in the AST diff tree, which parses the code containing macro expansions again without the macros (S5). A macro call used as a statement or a declaration without a semicolon after it was parsed again as the text of a declaration, or became `ERROR` nodes:
- statements, i.e., `MUTEX_LOGIC( sqlite3_mutex *pMutex; )` followed by `MUTEX_LOGIC( pMutex = sqlite3MutexAlloc(...); )` in sqlite `winFullPathname`, a declaration whose type was the whole call and an `ERROR` node, and `UNITTEST_BEGIN(t1610_setup())` of curl, `BOOST_REGEX_NOEH_ASSERT(ptr)` of boost and `CV_IPP_RUN_FAST(ipp_matchTemplate(...))` of opencv, declarations: ✅ **fixed in b08ce9efd9 (2026-12-15)**, they are call statements, like the same calls in branches not taken;
- macros expanded to definitions at file or namespace scope, i.e., `CV_HAL_RVV_FLIP_C1(8UC1, uchar, RVV_U8M8)` of opencv, `TASK_PFA_TEST(NO_NEW_PRIVS, no_new_privs)` of linux `sched.h` and `ROW_FUNC(...)` of libwebp, a `function_definition` whose declarator, parameters and body all had the range of the call and were labelled with its text (in opencv `flip.hpp`, a `struct_specifier` built from the words of the first comment): ✅ **fixed (2026-12-15)**, they are call statements too.

| AST diff tree, all 2,016 files | `ERROR` characters of 71,950,485 | `ERROR` nodes |
|---|---|---|
| d572904bc4 | 140,030 (**0.195%**) | 1,206 |
| b08ce9efd9 (macro call statements) | 139,206 (**0.193%**) | 1,192 |
| After the file-scope macro call fix | 115,976 (**0.161%**) | 709 |

`ERROR` characters are the union of the `ERROR` node ranges. 17 files have fewer, all of them opencv (27,476 → 3,406 characters, i.e., `types.hpp` 209 `ERROR` nodes → 0, `norm.cpp` 20 → 13), and the two sqlite `os_win.c` versions have 8 more: the argument `sqlite3_mutex *pMutex;` of the first `MUTEX_LOGIC` call is an `ERROR` node in its argument list, as in the other `MUTEX_LOGIC` calls of the file, instead of the text of a declaration. Besides the `ERROR` nodes, the garbage leaves labelled with the text of a whole call (`identifier[CV_HAL_RVV_FLIP_C1(8UC1, uchar, RVV_U8M8)]`) are gone: 1,726 in the 33 files that changed. No real token was lost, and the 2 files without a tree are the same. In `CppDiffTest`, the expected files of sqlite c549e28c `os_win.c` (+18 mappings of the two `MUTEX_LOGIC` statements, −9 of the misparsed nodes) and of linux bba90e09 and b235beea `sched.h` (−189 and −90 mappings, all between nodes that no longer exist; the 279 nodes of the 31 `TASK_PFA_*` calls are mapped) changed.

**Eliminating the remaining `ERROR` nodes (started 2026-12-18).** The goal is a tree without `ERROR` nodes. The measurements above passed the absolute paths of the cached files to the parser, which then includes the headers next to a file on the disk (`#include "zlib.h"`), while RefactoringMiner parses the files of commits without their headers. With the paths in the repository, as in the analysis of a commit, the baseline is lower, and zlib is almost free of `ERROR` nodes. The CDT problem measurements of this section are not affected (239,151 characters in active code with the paths in the repository).

| AST diff tree, all 2,016 files, paths in the repository | `ERROR` characters of 71,528,659 | `ERROR` nodes | In branches not taken | In CDT problems of active code | Only in the code parsed again by the tree |
|---|---|---|---|---|---|
| 8da70d6efd | 74,661 (**0.104%**) | 636 | 37,517 (276) | 23,380 (139) | 13,764 (221) |
| a4b356806a: branches not taken parsed like active code | 50,456 (**0.071%**) | 504 | 13,312 (144) | 23,380 (139) | 13,764 (221) |
| b3702c2689: macros as types and C constructs in the code parsed again | 39,752 (**0.056%**) | 430 | 3,492 (74) | 22,624 (137) | 13,636 (219) |
| f82057d263: class names after macros and macro arguments | 27,153 (**0.038%**) | 240 | 3,147 (65) | 22,522 (135) | 1,484 (40) |
| 5f84ea96d0: macros after template parameters, `WITH_LOCK` and `return` in macro arguments | 10,841 (**0.015%**) | 142 | 3,109 (63) | 6,382 (45) | 1,350 (34) |
| 9be99dab85: statement parts in macro arguments, C++23 lambdas, member macro calls, keyword type arguments | 5,085 (**0.007%**) | 96 | 2,811 (55) | 1,674 (23) | 600 (18) |
| d0387c4570: branches not taken: unknown macros and statements split over branches | 2,522 (**0.004%**) | 41 | 548 (6) | 1,374 (17) | 600 (18) |
| c4e0e19588: loop macros, macro arguments, comma macros, empty macro calls after a name | 960 (**0.001%**) | 13 | 548 (6) | 412 (7) | 0 (0) |
| 33530ad97e: code after MSVC assembler blocks | 946 (**0.001%**) | 7 | 546 (4) | 400 (3) | 0 (0) |

The first step is the code of the branches that are not taken, which the tree parses again on its own and turned into `ERROR` nodes where the same code in active branches is converted. ✅ **Fixed in a4b356806a (2026-12-18)**:
- the statements of a branch are converted like the statements of a block of the file, so that a macro call used as a statement header, i.e., `CV_IPP_CHECK() { ... }` of opencv, is a call statement followed by its block, instead of an `ERROR` for its `)` (60 nodes);
- a branch whose block is closed in a nested branch that is not taken, i.e., `CV_IPP_CHECK() { ... #if IPP_VERSION_X100 >= 810 ... } #endif` in opencv `color_rgb.dispatch.cpp` (unbalanced in the source), was a single `ERROR` node of 1,628 characters, because CDT gives an empty problem for the missing brace. That problem is ignored, as elsewhere in the tree;
- a problem declaration of a branch is parsed again on its own, like a problem of the file, instead of becoming an `ERROR`. The calls of macros expanded to definitions, i.e., `MAP_COLOR_FUNCS(...)`, `GENERATE_PREDICTOR_2(...)` and `SSE4_UPSAMPLE_FUNC(...)` of libwebp, `TEST_CASE(...) {...}` of Catch2, `SYSCALL_DEFINE5(clone, ...)` split over `#ifdef` branches of linux `fork.c`, `DEFINE_STATIC_CALL(...)`, `__setup(...)` and `XLA_FFI_DEFINE_HANDLER(...)`, are call statements. Calls followed by declarations that CDT parsed as one problem with them are split from the declarations, which are parsed again on their own. The functions of sqlite `mutex_w32.c` in `#ifdef` branches (3,346 `ERROR` characters in each version) are now `function_definition` nodes.

This applies only to the branches not taken. In the code of the file parsed again because of macro expansions, an `ERROR` is what makes the tree fall back to the declaration of CDT, which is the better result there: applied to that code, `EXPORT_FUNCTION LexerFactoryFunction CALLING_CONVENTION GetLexerFactory(...) {...}` of lexilla and `static const char descriptor[] GOOGLE_PROTOBUF_ATTRIBUTE_SECTION_VARIABLE(protodesc_cold) = {...};` of drill lost their `function_definition` and `declaration`. Over the 2,016 files, 53 trees changed: no file has more `ERROR` characters, no token was lost outside `ERROR` nodes (`-` and `1` of `out[-1]` in libwebp became the `number_literal[-1]` of tree-sitter), and the leaves with the same range twice went down in 18 files (`)` of `AVGPOOL_DIVIDING_BY(9)` in tensorflow `optimized_ops.h`, which was both in the call and in an `ERROR`). The statements split across branches remain tokens without a statement, i.e., `while( !osReadFile(...) ){` of sqlite `os_win.c`, whose body is shared with the other branch, and the end of a condition `(reason == SSL_R_ECH_REJECTED)) {` of curl `openssl.c`. In `CppDiffTest`, 10 expected files of 7 cases changed (Catch2 3cdae5fa, tensorflow 52b48e57, linux bba90e09, b235beea and ef694e2d, sqlite c549e28c, curl 61635664). All changed mappings pair the same tokens as before, now in the parsed nodes instead of `ERROR` nodes, plus the new nodes: +252 and −46 mappings, besides 470 mappings of the same nodes whose parent changed from `ERROR` to a parsed node.

The second step is the constructs that the code parsed again, which has no macro definitions or headers, did not parse. ✅ **Fixed in b3702c2689 (2026-12-18)**:
- the calls of macros used as types, i.e., `STACK_OF(X509_EXTENSION)` in `const STACK_OF(X509_EXTENSION) *exts` of curl `openssl.c` and `GTEST_REMOVE_REFERENCE_AND_CONST_(Type)` in `using Address = const GTEST_REMOVE_REFERENCE_AND_CONST_(Type)*;` of gmock, are `macro_type_specifier` nodes, like in tree-sitter. The calls are masked as names declared as types, only when the code has problems without the masks and fewer with them, since `(LOWORD(wParam) & MK_RBUTTON)` of notepad-plus-plus has the same tokens and is not a declaration. `STACK_OF(X509) *sk;` was a multiplication and `STACK_OF(X509) *ca = NULL;` an assignment, which are now declarations;
- a calling convention in a declarator of a pointer to a function, i.e., `CV_STDCALL` in `typedef IppStatus (CV_STDCALL* ippiNormFuncHint)(const void *, int, ...);` of opencv `norm.cpp` (24 `ERROR` nodes in each version), and a macro between the storage class and the type, i.e., `__always_inline` in `static __always_inline void scheduler_ipi(void)` of linux `sched.h`, are macros like the other names that are not valid without their definitions;
- the variable of a class with an initializer list, i.e., `row_info` in `struct spng_row_info row_info{};` of opencv `grfmt_spng.cpp`, was taken for a macro after the name of a class (`class X FINAL {`), so that `&row_info` lost its operand in 28 statements. A class body holds a semicolon, an initializer list does not;
- the compound literals with designators of C, i.e., `*kargs = (struct kernel_clone_args){ .flags = args.flags, ... };` of linux `fork.c`, are parsed with a type inserted before the braces, like the designated initializers after `return` and `=`, and are `compound_literal_expression` nodes;
- the body of a function whose header is split over branches, i.e., `{ ... }` after `#ifdef CONFIG_CLONE_BACKWARDS SYSCALL_DEFINE5(clone, ...) #elif ... #endif` of linux `fork.c`, is a block.

A type of keywords as an argument of a macro, i.e., `int` in `max_t(int, L1_CACHE_BYTES, ARCH_MIN_TASKALIGN)` (59 characters), was not changed: masked as a name, it turned the parameter declarations of `SYSCALL_DEFINE1(unshare, unsigned long, unshare_flags)` into one leaf. Over the 2,016 files, 16 trees changed, all for the better, with no token lost and no token twice. In `CppDiffTest`, 6 expected files of 5 cases changed (curl 61635664, googletest fef8e5e2, linux bba90e09, b235beea and ef694e2d): the 13 mappings that are not mapped again over the same tokens are the multiplications and assignments of `STACK_OF(X509) *sk` in curl, and the other changed mappings are the same tokens in the parsed nodes.

The third step is the code that only the tree parses again, i.e., the classes and the calls of macros containing macro expansions. ✅ **Fixed in f82057d263 (2026-12-18)**:
- the name of a class after an empty macro of the file, i.e., `StrPair` in `class TINYXML2_LIB StrPair {` of notepad-plus-plus `tinyxml2.h`, was taken for a macro after the name of a class, so that its constructors, destructors and every member using the class were `ERROR` nodes (77 nodes, 8,032 characters, the largest file). Also the classes `CV_EXPORTS_W Dictionary` and `CV_EXPORTS_W_SIMPLE Animation` of opencv, and `struct ALIGN128 sqlite3_mutex` of sqlite;
- the arguments of macros that are parameter lists, i.e., `(const HloInstruction& instr)` and `()` in `MOCK_METHOD(absl::StatusOr<X>, GetDefaultConfig, (const HloInstruction& instr), (override));` of gmock, are `parameter_list` nodes, blocks with statements, i.e., `{ ivx::IVX_CHECK_STATUS(vxuAdd(...)); }` in `OVX_BINARY_OP(add, {...}, VX_KERNEL_ADD)` of opencv and `EXPECT_NO_THROW({ ... });`, are `compound_statement` nodes, and the alternative tokens used as names, i.e., `and` in `OVX_BINARY_OP(and, ...)`, are identifiers;
- the access specifiers of Qt, `signals:` and `public slots:`, are defined like in the Qt stub of the model.

Over the 2,016 files, 22 trees changed, all for the better, with no token lost and no token twice. A braced argument without statements, i.e., `{std::string("general:border_size") COMMA sc<Config::INTEGER>(0) COMMA std::nullopt}` of Hyprland with `#define COMMA ,`, is not a block, and stays an `ERROR` node. In `CppDiffTest`, 2 expected files of 2 cases changed (tensorflow b7886e52, googletest fef8e5e2), with the same tokens in the parsed nodes. What is left of the code that only the tree parses again (1,484 characters) is the specifiers of `MOCK_METHOD`, i.e., `(const, override)`, the statement fragments in macro arguments, i.e., `TESTONLY(i =)` and `VVA_ONLY( sNC.ncFlags = NC_UAggInfo; )` of sqlite, and `COMMA`.

The fourth step is the largest problems of CDT in active code. ✅ **Fixed in 5f84ea96d0 (2026-12-18)**:
- a macro between the template parameters and the return type, i.e., `TFLITE_NOINLINE` in `template <typename T> TFLITE_NOINLINE void TypedMemset(...)` of tensorflow `optimized_ops.h`, is defined as empty for the code parsed again, like a macro before the type of a declaration, which made 2 function templates of 4,387 characters `ERROR` nodes;
- `WITH_LOCK(cs, code)` of Bitcoin Core's `sync.h`, whose second argument is statements, i.e., `WITH_LOCK(::cs_main, return m_chain.Height())`, is a lambda called at once in the thread safety stub, which is also given to the files that use `WITH_LOCK` without an annotation, i.e., the tests. CDT reported problems at each use, and in `validation_chainstate_tests.cpp` and `blockstorage.cpp` the problems made the statements after them members of the file, in the model too;
- in the code parsed again, a `return` that starts the argument of a call, i.e., `WITH_LOCK(::cs_main, return index.GetUndoPos())`, `SimulateIOError(return SQLITE_IOERR_READ);` of sqlite and `GTEST_SUPPRESS_UNREACHABLE_CODE_WARNING_BELOW_(return internal::GetTypeName<T>());` of gmock, is blanked when the code then has fewer problems, and the argument becomes a `return_statement` of the `return` and the expression after it.

Over the 2,016 files, 12 trees changed, all for the better, with no token lost and no token twice (the `-` and `1` of the `ERROR` node of `WITH_LOCK(...) == -1` are the literal `-1`). In `CppDiffTest`, 3 expected files of 3 cases changed (googletest fef8e5e2, tensorflow 52b48e57, sqlite c549e28c), with the same tokens in the parsed nodes. No test parses the bitcoin commits, so the stub changes no test.

The fifth step finishes steps 4 and 5 of the plan: the macro arguments that are statements and the single misparses. ✅ **Fixed in 9be99dab85 (2026-12-19)**:
- the macros that the model defines as their arguments, `#define TESTONLY(...) __VA_ARGS__`, are expanded to their arguments in the code parsed again, like `#define OF(args) args`, so that `TESTONLY(i =) f(x);`, `TESTONLY( Index *pOld = ) f(x);` and `VVA_ONLY( sNC.ncFlags = NC_UAggInfo; )` of sqlite are the statement of their arguments, with the name and the parentheses of the call as tokens of the statement. The calls of these macros are not the macro call statements without a semicolon of the block anymore, so that all the `MUTEX_LOGIC( sqlite3_mutex *pMutex; )` of sqlite `os_win.c` have this shape, as the model has them;
- the statements in the arguments of other macros, i.e., `SimulateIOError( return SQLITE_IOERR_ACCESS; )`, are parsed as statements;
- a `return` in a macro argument parsed again at two levels was a `return_statement` in a `return_statement` (5f84ea96d0, sqlite `os_win.c` only);
- a lambda without parameters and with a return type, `[this] -> PHLWINDOW {...}` of Hyprland (C++23), is parsed by CDT as `[this]()->PHLWINDOW {...}`, written in place of the spaces around the arrow so that the offsets do not change, and its tree has the `abstract_function_declarator` of the return type without a parameter list;
- a call of an unknown macro on its own lines in a class, with calls in its arguments and without a semicolon, `FORMAT_PARSE(FORMAT_FLAG('x', formatAddressOnly) ... , PHLWINDOW)` of Hyprland `Window.hpp`, is defined as empty for the model, and in the tree it is a call statement followed by the member after it, which CDT had parsed with the call as one problem. Its argument of calls one after the other is the calls;
- the type arguments made of keywords, `int` in `max_t(int, L1_CACHE_BYTES, ARCH_MIN_TASKALIGN)` of linux, `float` in `CV_MAT_ELEM(*dstmat, float, y, x) = v` of opencv and `double` in `FLATBUFFERS_GET(double)`, are `type_descriptor` nodes, parsed as names when the code then has fewer problems. `min_t`, `max_t` and `clamp_t` are in the Linux stub and `ABSL_DEPRECATE_AND_INLINE()` in the Abseil stub. Also `bool` in `core_param(initcall_debug, initcall_debug, bool, 0644);`, `unsigned long` in `DECLARE_PER_CPU(unsigned long, process_counts);` and `int` in Qt `SIGNAL(valueChanged(int))`, which were `parameter_declaration` nodes, are `type_descriptor` nodes.

Over the 2,016 files, 32 trees changed, all for the better, with no token lost and no token twice. In `CppDiffTest`, 10 expected files of 8 cases changed (Hyprland e820db90 and 1a18ba41, flatbuffers 05cc7a2e, linux ef694e2d, bba90e09, b235beea and de0d3dc0, sqlite c549e28c). The mappings removed without a new mapping of the same nodes are the `ERROR` nodes and the argument lists of the `MUTEX_LOGIC` calls.

What is left in active code (2,274 characters) is not in the plan: the loop macros `do { ... } while_each_thread(p, t);` and `DEFINE_RATELIMIT_STATE` of linux, `DEFINE_PER_CPU` (S7), MSVC `__asm`, the lexilla test example `x = /\d+/`, the specifiers `(const, override)` of `MOCK_METHOD`, Hyprland `COMMA` and a notepad-plus-plus `case NPPM_GETCURRENTBUFFERID:` whose name is a macro expansion.

The sixth step is the code of the branches that are not taken that is C or C++: the macros that the code parsed again does not know, and the statements that the branches split. ✅ **Fixed in d0387c4570 (2026-12-19)**:
- the call of a macro between the type and the declarators, `float CV_DECL_ALIGNED(16) nA11[] = {...}, nA12[] = {...};` of opencv `lkpyramid.cpp`, the macros before the type, `SQLITE_API SQLITE_EXTERN void`, and a calling convention after a type keyword, `void (SQLITE_CDECL *sqlite3IoTrace)(...)` of sqlite `sqliteInt.h`, are defined as empty for the code parsed again;
- `static DEFINE_PER_CPU(struct vm_struct *, cached_stacks[NR_CACHED_STACKS]);` and `DEFINE_PER_CPU(unsigned long, process_counts) = 0;` of linux are call statements like `DECLARE_PER_CPU(unsigned long, process_counts);`, with the storage class before the call and the initializer as an assignment. The model still has no stub for `DEFINE_PER_CPU`;
- the keywords of C++ that the code of the file uses as keywords are found without the code of the branches that are not taken, so that `private` in `void *private;` of a union in a branch of linux `sched.h` is a name, and a branch that is not taken uses as names the keywords that it uses only as names, i.e., `false` and `true` in `typedef enum { false, true } bool;` of `#ifndef __cplusplus` in openpbs;
- the parameters of a template whose declaration follows the branch, `template <class charT, class traits = regex_traits<charT> >` in `#ifdef BOOST_REGEX_NO_FWD` of boost `basic_regex.hpp`, are a `template_declaration` of the parameters;
- a branch that closes the block of an if statement and continues the if statement, `} else if (numBase == BASH_BASE_OCTAL || ...) { ...` of lexilla `LexBash.cxx` and `} else if (static_lenb >= 0) {` of zlib `trees.c`, is parsed after an if statement with an empty block that is not in the code, and with its blocks closed at its end, and is the closing brace, the `else` and the if statement;
- a call whose arguments continue after the branch, `sprintf(buf, "%s@%s:%u", rjob->job->queue->name,` in `#ifdef NAS` of openpbs, is completed for the parser with an argument, the parentheses and a semicolon that the tree does not have;
- a branch of closing braces, `}` of `#ifdef HAVE_GDAL` in opencv `loadsave.cpp`, is the braces;
- a call of a macro followed by a block, Qt `foreach (QByteArray i, data) { all += i; }`, is a call statement followed by the block, also in active code, where it was a `for_range_loop` labelled with the text of the call; and an operator argument, `-` in `FILTER_LINE_BY_LINE(in, -);` of libwebp, is a leaf.

Over the 2,016 files, 45 trees changed, all for the better, with no token lost and no token twice except the leaves labelled with the text of a whole `foreach` call. In `CppDiffTest`, 7 expected files of 5 cases changed (linux b235beea, ef694e2d, bba90e09 and de0d3dc0, openpbs f2c5f686); the mappings removed without a new mapping of the same nodes are 2 `ERROR` nodes, one of them a `}` of a branch. What is left in the branches that are not taken (548 characters) is not C or C++: MSVC `__asm { ... }` of libwebp `cpu.c` and assembler `.macro` of linux `thread_info.h`.

The seventh step is the rest of the C and C++ code with `ERROR` nodes. ✅ **Fixed in c4e0e19588 (2026-12-19)**:
- a macro ending a do statement, `do { ... } while_each_thread(p, t);` of linux, is parsed as `while`, and is the call of the macro in place of `while` and the condition;
- `static DEFINE_RATELIMIT_STATE(ratelimit_state, 5 * HZ, 10);` in a block of linux is a call statement with the storage class, like at file scope;
- a call of a function-like macro expanded to nothing after a name, `void __user *addr ___ARCH_SI_IA64(int imm, unsigned int flags, unsigned long isr)` of linux and `AsmModuleHook user_asm_hook_ ABSL_GUARDED_BY(user_asm_hook_m_);` of tensorflow, is defined as empty for the code parsed again, and the name before it is the declarator, not a macro before a type. The linux stub defines `___ARCH_SI_IA64` as empty, like on the architectures other than ia64. The 31 fields with `ABSL_GUARDED_BY` or `DUCKDB_GUARDED_BY` over the files are now the type, the `field_identifier` and the call leaves; before, some were function declarators named after the macro, or had the type as a stray identifier. The ia64 parameters in the call are leaves, like the arguments of other macros expanded to nothing;
- an alternative token of an operator in C++ code before a string literal, `assert(false and "invalid buffer format message");` of notepad-plus-plus, is not a macro concatenated with the string;
- a macro defined as a comma, `#define COMMA ,` of Hyprland, is parsed as the comma and is the name of the macro in the tree, so that `{std::string("general:border_size") COMMA sc<Config::INTEGER>(0) COMMA std::nullopt}` is an `initializer_list`;
- a keyword as a macro argument, `static` in `COLOR_INDEX_INVERSE(ColorIndexInverseTransform_C, MapARGB_C, static, ...)` of libwebp, is the keyword, and names and keywords in parentheses, `(const, override)` of gmock `MOCK_METHOD`, are a `parenthesized_expression`, like `(override)`.

Over the 2,016 files, 29 trees changed, with no token lost and no token twice. In `CppDiffTest`, 11 expected files of 9 cases changed (Hyprland e820db90, tensorflow eec1a3e4, b7886e52, a2393f49, 187c6236, c4288de2, 3cdc59a6, duckdb 9784f27f, linux bba90e09); the mappings removed without a new mapping of the same nodes are the function declarators and parenthesized declarators of the misparsed `GUARDED_BY` fields and the parameter declarations of the misparsed `addr` of linux `signal.c`. What is left (960 characters, 13 nodes) is not C or C++: MSVC `__asm { ... }` of libwebp `cpu.c` and fallout2 `mmx.c` (with the `return` and the `}` after it), assembler `.macro` of linux `thread_info.h` and the JavaScript regular expressions of the lexilla test example; only the last-resort fallback of step 6 of the plan would cover them.

The eighth step is the code after the assembler blocks of MSVC. ✅ **Fixed in 33530ad97e (2026-12-19)**: CDT ended the function at the closing brace of `__asm { mov eax, 1 ... }`, so that the code after it, `return v1 != 0;` and the closing brace of the function in fallout2 `mmx.c`, and the closing brace of `xgetbv` in libwebp `cpu.c`, were `ERROR` nodes. The keyword and the instructions of an `__asm` or `_asm` block are spaces for CDT, for the file and for the code parsed again, keeping the lines and comments, so that CDT parses an empty block and the code after it, and the model has the statements after the block. The block itself stays an `ERROR` node of its tokens, now with its closing brace, like tree-sitter parses it: a node type for assembler would match no better, since the model has no statements for its lines. 4 trees changed, with no token lost; no expected file of `CppDiffTest` changed. What is left (946 characters, 7 nodes) is the assembler blocks, the assembler `.macro` of linux `thread_info.h` and the JavaScript of the lexilla test example `regex.cxx`.

What is left in the branches that are not taken is code that is not valid on its own: statements split over branches (`} else if (...)` of lexilla `LexBash.cxx`, a `sprintf` call split over `#ifdef NAS` in openpbs), MSVC `__asm { ... }` blocks and assembler `.macro` lines, `DEFINE_PER_CPU` (deliberately not stubbed, S7), and the members of boost `static_mutex.hpp` with the unknown `BOOST_REGEX_DECL`.

srcML has no equivalent measure, because it never reports failures.

### Function definitions (bodies matched by span)

| Category | Count |
|---|---|
| Found by both | 32,698 |
| Found only by CDT | 2,108 |
| Found only by srcML | 1,264 |

**CDT-only (2,108):**

| Count | Cause | Who is right |
|---|---|---|
| 1,074 | Test macros (`TEST`, `TEST_F`, `TEST_P`, `MATCHER_P`, ...). CDT expands them through the gtest stub into functions; srcML gives `<macro>` + a detached block | CDT (for refactoring detection a test is a function) |
| 368 | srcML read the definition as an **expression**, e.g., `ggml_tensor * llama_model_base::create_tensor(...) {`, `CLayerSurface::type() const {` after certain preceding code | CDT |
| 157 | srcML read the definition as a **declaration or call** whose `argument_list` is the body, e.g., `absl::Status SetInstructionLayout(...) { ... }` in a class, `absl::StatusOr<std::unique_ptr<PjRtBuffer>> CommonPjRtClient::BufferFromHostBuffer(...) {` | CDT |
| 47 | srcML didn't recognize the header: constructor initializer lists, array-reference parameters `bool (&mask)[N]`, `typename Container::value_type` return types | CDT |
| 125 | Functions generated by macros **defined in the same file** (`DEFINE_PROP(...)` in Hyprland, `TASK_PFA_TEST(...)` in linux), which CDT expands | Representation (CDT expands, srcML keeps the invocation) |
| 335 | Same function in both, with a different body span | Not a real disagreement |
| 2 | Function-`try` blocks | Not a real disagreement |

Some srcML misparses **cascade**. In `collective_pipeliner.cc`, the `argument_list` of a misparsed `CloneBackwardChain` "declaration" swallows the whole following `WhileLoopAnalysis` class. In `layout_assignment.h`, member functions of `LayoutAssignment` become declarations with initializers.

**srcML-only (1,264):**

| Count | Cause | Who is right |
|---|---|---|
| 590 | Bodies in inactive `#if` branches. CDT keeps only the declaration; the RM pipeline re-parses these bodies separately (`CppConditionalBodies`), so the model has them | srcML natively, RM via re-parse |
| 391 | Inside CDT problem nodes, e.g., bitcoin functions with `EXCLUSIVE_LOCKS_REQUIRED(...)` (no stub), flatbuffers `flexbuffers.h` members | srcML. ✅ The bitcoin part is **fixed in 1d5ab0ca6 (2026-11-22)**: the thread safety stub recovers 26 function definitions (12 in each `validation.cpp`, 1 in each `chainstate.cpp`), plus the lambdas annotated the same way. ✅ The flatbuffers part is **fixed in 796d59f41 (2026-11-22)**: its cause was the class-head macro in `class Builder FLATBUFFERS_FINAL_CLASS {`, and 266 function definitions are recovered (133 in each `flexbuffers.h`) |
| 272 | Same function, different span | Not a real disagreement |
| 9 | srcML errors: `/*index=*/{}` inside a call misread as a nested function | CDT |
| 2 | Other (ARM NEON function after a `#if` chain) | Unclear |

These counts are for the 769-file corpus and were not remeasured with srcML. Since then the RM pipeline has recovered the function definitions of more branches not taken (3,181 more on the 2,016 files on 2026-12-14, S5 and section 6).

Summary: srcML misses about **572 ordinary function definitions (1.6%)** plus every test-macro body. The RM pipeline misses about **391 (1.2%)** in active code where srcML succeeds: 26 fewer after 1d5ab0ca6 and 266 fewer after 796d59f41 (2026-11-22).

### Statement kinds (statements inside bodies found by both, matched by span)

345,135 statements matched by span. Their kinds agree for **340,647 (98.7%)**. The disagreements:

| Count | CDT says | srcML says | Analysis |
|---|---|---|---|
| 2,313 | declaration | expression | Mostly **srcML misparses**: in a 400-case sample, 380 are `auto &x = e;` / `auto *p = e;` / `auto &&x = e;` and 14 are structured bindings `auto [a, b] = ...` (srcML wrong). The other 6 are CDT errors: `Printer::Print(ToString());` (4) and `AssertLockHeld(cs_main);` (2), which CDT reads as declarations (✅ **fixed in 4fa252151, 2026-11-22**: the misparsed-call repair now declares qualified calls in their namespaces and the unknown classes of the enclosing member functions, so both are call statements) |
| 1,061 | expression | `throw` | Taxonomy only (srcML has a `throw` statement) |
| 541 | `goto` | expression | Taxonomy: the protobuf stub expands `DO_(x)` to `if (!(x)) goto failure` |
| 519 | problem | `if` / expression / declaration / `return` | **srcML right**: `if UNLIKELY (x)` (✅ **fixed in cbde48111, 2026-11-22**), `"%09" PRId64` string concatenation (✅ **fixed in 2726d05d2, 2026-11-22**), `ASSIGN_OR_RETURN(const T* x, ...)` (✅ **fixed in 4968cb41d, 2026-11-22**: still one call statement, like the AST diff tree, but with the declaration of `x`), `new` as an identifier in Linux `.c` files (✅ **fixed in 555a97b0d (2026-11-22)**, see S7) |
| 54 | various | `<macro>` / expression | Mixed |

With **raw CDT**, a further 2,057 statements are expressions in CDT but declarations in srcML. Those are the template-type misparses of S2 (`std::vector<T> x = e;`), where srcML is right. The RM pipeline reduces them to **16**.

The `auto &` misparse is long-standing (identical in srcML 1.1.0). Lines matching `auto[&*&&] name =|{|(` occur **2,440 times** in the corpus. Each such line would lose its variable declaration, which is the basis of Rename, Extract, Inline and Split Variable detection.

### Calls

| Category | Count |
|---|---|
| Matched by span | 214,741 |
| srcML-only | 40,190 |
| CDT-only | 19,886 |

Most one-sided calls are **representation, not error**. 17,433 srcML-only and 17,463 CDT-only calls are the same call with a different start offset, because the two parsers delimit chained and qualified calls differently. The rest:

| Count | Side | Cause |
|---|---|---|
| 3,174 | srcML-only | Constructor member initializers `x(y)` (CDT: `ConstructorChainInitializer`, deliberately not a call) |
| 1,932 | srcML-only | Brace constructions `T{...}` (CDT: typed constructor and initializer nodes) |
| 997 | srcML-only | Operands of `new` (CDT: `NewExpression`) |
| 5,975 | srcML-only | Calls inside CDT problem nodes |
| 2,834 | srcML-only | Calls inside inactive function bodies (RM re-parses these) |
| 497 | srcML-only | Calls inside directives (`#if defined(X)`, macro definitions) |
| about 3,470 | srcML-only | Not covered by any active CDT statement: mostly inactive regions *inside* active functions, e.g., TensorFlow's `#ifdef USE_NEON` intrinsics (classified from samples) |
| about 3,850 | srcML-only | Inside statements CDT parsed, but with a different node or a macro-expansion location, e.g., `MS<Bool>(...)` as type construction, destructor calls, arguments of the expanded `DO_(...)` (classified from samples) |
| 24 | srcML-only | C casts `(int (*)(Program*))` misread by srcML as calls |
| 1,136 | CDT-only | Same call, different end |
| 330 | CDT-only | Calls inside functions srcML misparsed |
| 957 | CDT-only | Mostly calls from in-file macro expansions (e.g., `GOOGLE_PROTOBUF_GENERATED_MESSAGE_FIELD_OFFSET`) and `a.Swap(&b)` in protobuf `friend` functions |

**Takeaway:** both parsers find essentially the same calls. CDT gives more specific node types (constructor initializer, brace construction, `new`), which RefactoringMiner's model uses (`ObjectCreation` vs `OperationInvocation`). srcML additionally covers code that CDT doesn't parse (inactive regions, problem regions).

### Flat expressions

| Measure | Count |
|---|---|
| srcML `<expr>` elements | 830,733 |
| …containing at least one binary or assignment operator | 177,792 |
| …with **two or more** such operators at the same level | **40,219 (22.6%)** |
| Operators inside those flat expressions | 103,927 |
| Missing intermediate sub-expression nodes | ≈ 63,700 |

## 7. Performance

769 files, 31.1 MB, single-threaded, same machine, load-gated, repeated:

| Configuration | Time | Notes |
|---|---|---|
| Raw CDT parse (warm) | **1.05 s** | 1.03–1.12 s over warm runs in two sessions; 2.3–2.4 s for the first, cold run |
| RM pipeline `CppFileProcessor.parse`, model mode (warm) | **5.1 s** | 5.04–5.43 s; stubs + up to three re-parses |
| srcML 1.2.0 (official binary), `-j 1`, no positions | **16.2 s** | 3 runs at low load: 16.06, 16.30, 16.36 s (16.5–18.0 s in a second session at higher load); source build: 17.2–17.4 s; official 1.1.0: 17.2 s |
| srcML 1.2.0 (official binary), `-j 1`, `--position --tabs 1` | **18.2–18.4 s** | |
| srcML 1.2.0, default `-j 12` | 3.0 s wall | 28.3 s CPU |
| Reading srcML XML in Java (StAX scan only, no tree building) | **+1.7 s** | 377 MB of XML for 31 MB of source (12×). The JDK's default limits (`jdk.xml.maxElementDepth` = 100, `maxGeneralEntitySizeLimit`) had to be lifted: srcML nests deeper than 100 levels |
| srcML as one process per file | about +10 ms per file | 100 files: 3.94 s per-file vs 2.99 s batched |

Single-threaded, srcML is about **15× slower than raw CDT** and **3.2× slower than RefactoringMiner's full CDT pipeline**. CDT can also be parallelized per file. srcML's 12-thread wall time was not compared against a parallel CDT run.

## 8. Integration, distribution and licensing

| | CDT | srcML |
|---|---|---|
| Delivery | Maven artifact (`io.joern:eclipse-cdt-core`, 5.9 MB jar), pure Java | Native executable and shared library per OS and architecture. 1.2.0 ships packages for macOS (arm64, x86_64), Windows (x86_64), Ubuntu, Fedora and openSUSE |
| Use from Java | In-process API | External process (spawn per file or batch, XML over pipes or files) or JNI to `libsrcml`, which has no Java binding |
| Output to consume | Typed AST objects | XML, which must then be parsed and turned into RefactoringMiner's model and GumTree trees |
| License | **EPL-2.0** (weak copyleft; distributing it unmodified alongside MIT code is routine) | **GPL-3.0-only** (`COPYING.txt`, SPDX headers). Linking `libsrcml` would put RefactoringMiner's distribution under GPL terms. Shipping the `srcml` executable next to an MIT tool is usually treated as "aggregation", but the binary's GPL obligations still apply |
| Project activity | Quarterly releases (CDT 12.2 to 12.6, Sep 2025 to Sep 2026); also used by Joern for C/C++ | Active (1.2.0 released 2026-10-28, commits in Nov 2026); releases are infrequent (1.0.0 in 2020, 1.1.0 in 2025, 1.2.0 in 2026) |
| Investment already in RefactoringMiner | about 9,350 lines on CDT (`CppFileProcessor`, `CppPreprocessor`, `CppConditionalBodies`, `CppVisitor`, `CppOperationBody`, `CppTreeGenerator`), 5 stub headers, all C++ test expectations. On 2026-12-07: about 12,100 lines in the same classes and 13,000 in all ten `Cpp*` classes, 9 stub headers | None |

The last row is a switching cost, not a technical merit, and it is listed separately for that reason. The conclusion in section 11 doesn't depend on it.

## 9. Reproducing the experiments

- **srcML:**
  - Install: official release packages (`srcml-1.2.0-macOS-arm64.tar.gz` and others).
  - Or build: `git clone --branch v1.2.0 https://github.com/srcML/srcML`, then `cmake -G Ninja -DCMAKE_BUILD_TYPE=Release -DBUILD_TESTING=OFF`, then `ninja`. cmake and ninja can come from `pip install cmake ninja`. On macOS, libxml2, libxslt, libarchive and curl come from the SDK.
  - Markup: `srcml -l C++ [--position --tabs 1] FILE`.
  - Corpus: `srcml --files-from LIST -l C++ -j 1 --position --tabs 1 -o corpus.xml`.
  - Round-trip check: `srcml -l C++ FILE | srcml -S --src-encoding=UTF-8 | cmp - FILE`. Don't use `--to-dir` on archives with absolute file names; it writes to the original paths.
- **Raw CDT:** `GPPLanguage.getDefault().getASTTranslationUnit(FileContent.create(path, chars), new ScannerInfo(new HashMap<>(), new String[0]), IncludeFileContentProvider.getEmptyFilesProvider(), EmptyCIndex.INSTANCE, OPTION_IS_SOURCE_UNIT | OPTION_PARSE_INACTIVE_CODE, new DefaultLogService())`.
- **RM pipeline:** `CppFileProcessor.parse(path, content, false)` for the model, or `true` together with `CppTreeGenerator.generate(content, tu)` for the AST diff tree. Filter declarations from the forced includes with `CppFileProcessor.isPartOfFile`, because CDT marks forced includes as part of the translation unit.
- **Alignment:**
  - Convert srcML `pos:start`/`pos:end` (line:column, code points, inclusive end, `--tabs 1`) to UTF-16 offsets.
  - Match function bodies (`function`/`constructor`/`destructor` > `block` against `IASTFunctionDefinition.getBody()`), statements directly under blocks, and calls (`<call>` against `IASTFunctionCallExpression`) by exact `[start, end)` span.
  - Count statements only inside bodies found by both parsers.
- **Extract Variable demo (S10):** `GitHistoryRefactoringMinerImpl.diffAtDirectories(before, after)` on the two one-file directories.

## 10. Threats to validity

- **Corpus:** 14 sources, dominated by fallout2-ce, TensorFlow/XLA, Hyprland and duckdb. Qt-style or Windows-heavy code (export macros in class heads, `Q_OBJECT`) is absent, and there srcML's macro heuristics would score better than shown. The problem-text measurements of section 6 since 2026-12-07 also cover opencv and notepad-plus-plus (Windows, with export macros such as `CV_EXPORTS_W`), but the srcML comparison was not rerun on them. The only class-head macros in the corpus are flatbuffers' `FLATBUFFERS_FINAL_CLASS`, which RefactoringMiner handles since 796d59f41.
- **C files** were parsed as C++ by both tools. This matches RefactoringMiner today, but it understates CDT's C parser (S7) and may slightly understate srcML's C mode. The follow-up prototype in S7 measured the C parser on the `.c` files: the gain was small in this corpus.
- **Span-based alignment** classifies boundary differences as one-sided items. We bucketed them explicitly ("same start or end") instead of counting them as errors, but some residual buckets ("other") were classified from samples rather than exhaustively.
- **Sampling:** the 400-case sample of declaration/expression disagreements comes from the order of the alignment output, not a random draw. The 2,440 count of the `auto &` pattern is an independent regex count over the files.
- **srcML macro registration** was tested only through the unexported library symbol. Correct usage might change the outcome for some macro categories, though not for the cases that need expansion.
- **CDT version:** this is the Joern-repackaged CDT 9.3.200 core RefactoringMiner already uses. Newer CDT releases may cover more C++20, and newer srcML may fix the `auto &` misparse. Part of this CDT's C++20 support is switched off unless feature-test macros are defined (section 5, S6), so the raw-CDT results depend on the macros a caller defines.
- **Performance** was measured on one machine (Apple Silicon). Relative results are what matter.

## 11. Conclusion

For a tool whose output is a **fine-grained AST diff and refactoring detection**, the parser's job is to give a *structurally and semantically correct tree*. Robustness matters too, but it is secondary, because RefactoringMiner can repair what it can detect. On that criterion:

1. **Expression structure is non-negotiable.** RefactoringMiner's statement mappings, replacements and refactorings work on typed sub-expressions. GumTree maps subtrees. srcML's flat expressions remove about 63,700 such nodes from our corpus, and rebuilding them would mean writing a C++ expression parser over srcML tokens. That parser would face the same cast-vs-expression and template-vs-comparison ambiguities that srcML sidesteps.
2. **Disambiguation needs declarations.** CDT uses them when they are visible: in the file, from stubs, or from the forced-include declarations RefactoringMiner generates. srcML's output can't improve with more context.
3. **Silent misparses are worse than reported ones for this use.** CDT's problem nodes let RefactoringMiner target repairs, which cut problem text from 7.0% to 1.6%, to 0.6% by 2026-12-07, and to 0.33% of the 2,016 files cached by 2026-12-14. srcML's misparses (e.g., `auto &x = e;` on 2,440 lines, and 572 unrecognized definitions with occasional cascades) would go unnoticed into refactoring results.
4. **Practicalities favor CDT:** it is 3.2–15× faster single-threaded, runs in-process in pure Java, and is EPL-2.0 rather than GPL-3.0-only.

srcML is excellent at what it was designed for: lightweight, robust, language-uniform markup that keeps the source text losslessly and supports querying and transforming source text at scale, including incomplete code and all preprocessor branches. Those strengths point to ideas RefactoringMiner can **borrow** without changing parsers:

- **Statement-level macro heuristics** for CDT problem shapes srcML handles: `if MACRO (cond)` (✅ **done in cbde48111, 2026-11-22**), string-literal macro concatenation (`"%" PRId64`, ✅ **done in 2726d05d2, 2026-11-22**; unknown string macros such as `PARSE_A " and " PARSE_B`, ✅ **done in 847949197, 2026-11-22**), class-head export macros (✅ **done in 796d59f41, 2026-11-22**), `Q_OBJECT`-style member macros (✅ **done with a Qt stub, 2026-11-24**), and `ASSIGN_OR_RETURN(<declaration>, expr)` in the model, not only in the tree (✅ **done in 4968cb41d, 2026-11-22**).
- **Misread calls** that CDT takes for declarations (`Printer::Print(ToString());`, `AssertLockHeld(cs_main);`), ✅ **done in 4fa252151, 2026-11-22**.
- **The C parser for `.c` files** (`GCCLanguage`) instead of the C++ parser (K&R definitions, `new` as an identifier). Prototyped on 2026-11-22 and not adopted (see S7): the corpus has no K&R definitions; K&R definitions are ✅ **supported since 2026-11-23** with the C parser locating only their declaration lists (see S7), and the Linux problems came from kernel macros, now stubbed (✅ **done in 941db409a, 2026-11-22**). `new` as an identifier: ✅ **fixed in 555a97b0d (2026-11-22)** with a keyword re-parse instead of the C parser.
- **Stubs for common attribute macros** that still cause CDT problems, e.g., bitcoin's `EXCLUSIVE_LOCKS_REQUIRED` (✅ **done in 1d5ab0ca6, 2026-11-22**).
- **Directives that split statements**, which srcML marks up as one text: the branches continuing an `if`/`else` chain (✅ **done in e0de039a0, 2026-11-22**), the branches before the statement of an `if` (✅ **done in 2d4952914, 2026-11-22**), and the branches before the `else` of an `if` (✅ **done in 03a76d145, 2026-11-22**). The chains continued into the branches after them (✅ **done in 4cc58ee0d, 2026-11-22**). The calls split across branches stay `ERROR` nodes, matched as a whole when identical (⚠️ **partly done in c1496888a, 2026-11-22**, see S5).
- **Lessons from srcML's misparses** about inputs that need care in any heuristic: templates in comparisons, `auto &`, and macros swallowing headers.

**Recommendation: keep Eclipse CDT** as RefactoringMiner's C/C++ parser, and keep investing in the repair layer (stubs, targeted re-parses, conditional bodies). That layer already brings in srcML's main strengths, robustness and preprocessor-branch coverage, while keeping CDT's structural and semantic precision.
