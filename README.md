![Alt](https://repobeats.axiom.co/api/embed/aaedbff1e1adfcefc54fff9dbdac2f5384cbcf87.svg "Repobeats analytics image")

[![Maven Central Version](https://img.shields.io/maven-central/v/com.github.tsantalis/refactoring-miner)](https://mvnrepository.com/artifact/com.github.tsantalis/refactoring-miner)
[![Docker Pulls](https://img.shields.io/docker/pulls/tsantalis/refactoringminer)](https://hub.docker.com/r/tsantalis/refactoringminer)
[![Chrome Web Store Version](https://img.shields.io/chrome-web-store/v/lnloiaibmonmmpnfibfjjlfcddoppmgd)](https://chrome.google.com/webstore/detail/refactoring-aware-commit/lnloiaibmonmmpnfibfjjlfcddoppmgd)
[![Tests](https://github.com/tsantalis/RefactoringMiner/actions/workflows/gradle.yml/badge.svg?branch=master)](https://github.com/tsantalis/RefactoringMiner/actions/workflows/gradle.yml)
[![Test Results](https://img.shields.io/endpoint?url=https%3A%2F%2Fgist.githubusercontent.com%2Ftsantalis%2F19fb416d06d1b4d40820e0209540f6c0%2Fraw%2FRefactoringMiner-junit-tests.json)](https://github.com/tsantalis/RefactoringMiner/actions/workflows/gradle.yml)

### Programming languages supported by RefactoringMiner:
| Language | Refactoring detection | AST diff generation | Language version |
|:-----------------------|:-----------|:--------|:--------|
|<picture><source media="(prefers-color-scheme: dark)" srcset="https://skillicons.dev/icons?i=java&amp;theme=dark"><img src="https://skillicons.dev/icons?i=java&amp;theme=light" alt="Java" width="24" height="24" align="middle"></picture>&nbsp;Java | ✅ | ✅ | Java 26 |
|<picture><source media="(prefers-color-scheme: dark)" srcset="https://skillicons.dev/icons?i=python&amp;theme=dark"><img src="https://skillicons.dev/icons?i=python&amp;theme=light" alt="Python" width="24" height="24" align="middle"></picture>&nbsp;Python | ✅ | ✅ | Python 3.15 |
|<picture><source media="(prefers-color-scheme: dark)" srcset="https://skillicons.dev/icons?i=kotlin&amp;theme=dark"><img src="https://skillicons.dev/icons?i=kotlin&amp;theme=light" alt="Kotlin" width="24" height="24" align="middle"></picture>&nbsp;Kotlin | ✅ | ✅ | Kotlin 2.5 |
|<img src="https://skillicons.dev/icons?i=ts" alt="TypeScript" width="24" height="24" align="middle">&nbsp;TypeScript | ✅ | ✅ | TypeScript 7 |
|<img src="https://skillicons.dev/icons?i=js" alt="JavaScript" width="24" height="24" align="middle">&nbsp;JavaScript | ✅ | ✅ | ES2026 (+ ESNext proposals) |
|<img src="https://skillicons.dev/icons?i=c" alt="C" width="24" height="24" align="middle">&nbsp;C / <img src="https://skillicons.dev/icons?i=cpp" alt="C++" width="24" height="24" align="middle">&nbsp;C++ | ✅ | ✅ | C99 / C++17 (C++20 partially) |
|<img src="https://skillicons.dev/icons?i=cs" alt="C#" width="24" height="24" align="middle">&nbsp;C# | ✅ | ✅ | C# 15 |
|<picture><source media="(prefers-color-scheme: dark)" srcset="https://skillicons.dev/icons?i=rust&amp;theme=dark"><img src="https://skillicons.dev/icons?i=rust&amp;theme=light" alt="Rust" width="24" height="24" align="middle"></picture>&nbsp;Rust | 🚧 In progress | 🚧 In progress | Rust 1.100 (edition 2024) |

### Cross-language diff scenarios supported by RefactoringMiner:
<table>
  <tr><th>Languages</th><th>Scenario</th><th>Case study</th><th>Migration focus</th></tr>
  <tr><td rowspan="3"><picture><source media="(prefers-color-scheme: dark)" srcset="https://skillicons.dev/icons?i=java&amp;theme=dark"><img src="https://skillicons.dev/icons?i=java&amp;theme=light" alt="Java" width="24" height="24" align="middle"></picture>&nbsp;<sub>→</sub>&nbsp;<picture><source media="(prefers-color-scheme: dark)" srcset="https://skillicons.dev/icons?i=kotlin&amp;theme=dark"><img src="https://skillicons.dev/icons?i=kotlin&amp;theme=light" alt="Kotlin" width="24" height="24" align="middle"></picture></td><td rowspan="2">File conversion</td><td><a href="https://github.com/carlphilipp/chicago-commutes/commit/3638be60c8bd144b968f044c0ded218e19697d69">carlphilipp/chicago-commutes@3638be6</a></td><td>Java class → idiomatic Kotlin (primary constructor, static constants → companion object, getter → property, <code>Optional</code> → nullable type)</td></tr>
  <tr><td><a href="https://github.com/square/okhttp/commit/34bb12533b56eacd7b03c13b87dede4204d48629">square/okhttp@34bb125</a></td><td>JUnit test classes migrated to Kotlin (anonymous classes → object expressions), along with a Kotlin API redesign</td></tr>
  <tr><td>Cross-language code move</td><td><a href="https://github.com/JetBrains/intellij-community/commit/2f6c8c057c950b8eaaea5a48c478c593aa977720">JetBrains/intellij-community@2f6c8c0</a></td><td>Java code moved into new Kotlin classes in a mixed-language codebase (static helpers → companion object)</td></tr>
  <tr><td rowspan="10"><img src="https://skillicons.dev/icons?i=js" alt="JavaScript" width="24" height="24" align="middle">&nbsp;<sub>→</sub>&nbsp;<img src="https://skillicons.dev/icons?i=ts" alt="TypeScript" width="24" height="24" align="middle"></td><td rowspan="3">Module system</td><td><a href="https://github.com/iCrawl/yuudachi/commit/e00f37b65545ca82999413f5f38175bfd5dde52e">iCrawl/yuudachi@e00f37b</a></td><td>Node.js CommonJS classes → ES module TypeScript classes with access modifiers and typed parameters</td></tr>
  <tr><td><a href="https://github.com/algorand/js-algorand-sdk/commit/65ef211b186ed06110f75ee1afee6ed8cfc16ff6">algorand/js-algorand-sdk@65ef211</a></td><td>CommonJS classes → ES module TypeScript classes, with the common request logic extracted into a superclass</td></tr>
  <tr><td><a href="https://github.com/vuejs/eslint-plugin-vue/commit/7dc4d851ef21d5388967ead035e609b5534f1523">vuejs/eslint-plugin-vue@7dc4d85</a></td><td>CommonJS functions (<code>require</code>/<code>module.exports</code>) → ES modules, JSDoc type comments → TypeScript types and interfaces</td></tr>
  <tr><td rowspan="2">Type annotations</td><td><a href="https://github.com/Musish/Musish/commit/8194e5276709cbbce798262861baf16068520119">Musish/Musish@8194e52</a></td><td>Untyped service and utility functions → type-annotated TypeScript functions</td></tr>
  <tr><td><a href="https://github.com/naver/egjs-view360/commit/9faaf8f2b71de1fdba2172eb765b40a1fa2c12db">naver/egjs-view360@9faaf8f</a></td><td>ES6 classes → TypeScript classes with typed fields, access modifiers and generic event types</td></tr>
  <tr><td rowspan="2">Typed React components</td><td><a href="https://github.com/Musish/Musish/commit/eadddbcd766ad77b944c9b294cc067ca320c1229">Musish/Musish@eadddbc</a></td><td>React JSX → TSX, <code>PropTypes</code> → TypeScript props interfaces for class and function components</td></tr>
  <tr><td><a href="https://github.com/zendeskgarden/react-containers/commit/ae86a2d419f09e97914e13c6adb77ed77b74dd54">zendeskgarden/react-containers@ae86a2d</a></td><td>React function components → typed <code>React.FunctionComponent</code> arrow functions with generic props interfaces, typed custom hooks</td></tr>
  <tr><td>React class → function component</td><td><a href="https://github.com/sqlectron/sqlectron/commit/6d20036cf0569b26d0a51a4237b9b23a6ccb5dfd">sqlectron/sqlectron@6d20036</a></td><td>React class component (lifecycle methods, <code>this.state</code>) → function component with hooks</td></tr>
  <tr><td rowspan="2">ES5 → ES6 classes</td><td><a href="https://github.com/matrix-org/matrix-js-sdk/commit/17dc1bda19d20d1a242ee9da440553cbaf75e00a">matrix-org/matrix-js-sdk@17dc1bd</a></td><td>ES5 constructor functions with prototype methods → ES6 classes</td></tr>
  <tr><td><a href="https://github.com/sequelize/sequelize/commit/d25456441a1fdd92216c37b06a802f9d34b44e56">sequelize/sequelize@d254564</a></td><td>ES5 <code>Model</code> and <code>Instance</code> constructor functions merged into one ES6 <code>Model</code> class, module-private helper functions → <code>_</code>-prefixed static methods</td></tr>
  <tr><td rowspan="2"><img src="https://skillicons.dev/icons?i=c" alt="C" width="24" height="24" align="middle">&nbsp;<sub>→</sub>&nbsp;<img src="https://skillicons.dev/icons?i=cpp" alt="C++" width="24" height="24" align="middle"></td><td rowspan="2">Compile C as C++</td><td><a href="https://github.com/alexbatalov/fallout2-ce/commit/98c6acbf11c434dea899876d8d195acbc0e9b634">alexbatalov/fallout2-ce@98c6acb</a></td><td>C sources compiled as C++ (<code>.c</code> → <code>.cc</code>), with explicit C-style casts of <code>void*</code> allocations</td></tr>
  <tr><td><a href="https://github.com/openpbs/openpbs/commit/f2c5f6864cf264ce58d7d97ee948882e0058f4b3">openpbs/openpbs@f2c5f68</a></td><td>C sources compiled as C++ (<code>.c</code> → <code>.cpp</code>), with <code>static_cast</code>/<code>const_cast</code>, <code>const</code> strings and <code>extern "C"</code> linkage</td></tr>
</table>


### Open source projects using RefactoringMiner diff tool for code reviews:
[<img src="https://www.jabref.org/assets/jabref.svg" alt="JabRef" width="30"/>](https://github.com/JabRef/jabref)

Table of Contents
=================

   * [General info](#general-info)
      * [AST diff features](#ast-diff-features)
         * [Cross-language diff](#cross-language-diff)
         * [Refactoring-aware tooltips](#refactoring-aware-tooltips)
         * [Connectors for moved code](#connectors-for-moved-code)
         * [Refactoring listing with links to diffs](#refactoring-listing-with-links-to-diffs)
         * [Single Page View](#single-page-view)
         * [Embedded GitHub Code Review Comments](#embedded-github-code-review-comments)
         * [Diff for code moved between different files](#diff-for-code-moved-between-different-files)
         * [Tolerance for overlapping refactorings](#tolerance-for-overlapping-refactorings)
         * [On-demand diff generation](#on-demand-diff-generation)
         * [Javadoc and comment reformatting](#javadoc-and-comment-reformatting)
      * [MCP server](#mcp-server)
      * [GitHub action and Chrome extension demo](#github-action-and-chrome-extension-demo)
   * [Refactoring Support History](documentation/history.md#refactoring-support-history) 
   * [Supported Refactoring Types](#supported-refactoring-types)
   * [Contributors](#contributors)
   * [Current precision and recall](documentation/accuracy.md#current-precision-and-recall)
      * [Java Benchmark 1](documentation/accuracy.md#java-benchmark-1)
      * [Java Benchmark 2](documentation/accuracy.md#java-benchmark-2)
      * [Python Benchmark](documentation/accuracy.md#python-benchmark)
	  * [Kotlin Benchmark](documentation/accuracy.md#kotlin-benchmark)
      * [JavaScript Benchmark](documentation/accuracy.md#javascript-benchmark)
      * [C/C++ Benchmark](documentation/accuracy.md#cc-benchmark)
      * [C# Benchmark](documentation/accuracy.md#c-benchmark)
      * [sem-jiff Benchmark](documentation/accuracy.md#sem-jiff-benchmark)
      * [SMART Diff Benchmark](documentation/accuracy.md#smart-diff-benchmark)
   * [How to build RefactoringMiner](documentation/how-to.md#how-to-build-refactoringminer)
   * [How to test RefactoringMiner](documentation/how-to.md#how-to-test-refactoringminer)
   * [How to use RefactoringMiner as a maven dependency](documentation/how-to.md#how-to-use-refactoringminer-as-a-maven-dependency)
   * [How to use RefactoringMiner as a docker image](documentation/how-to.md#how-to-use-refactoringminer-as-a-docker-image)
   * [How to use RefactoringMiner as a GitHub action](documentation/how-to.md#how-to-use-refactoringminer-as-a-github-action)
   * [How to use RefactoringMiner as a Chrome extension](documentation/how-to.md#how-to-use-refactoringminer-as-a-chrome-extension)
   * [How to run RefactoringMiner from the command line](documentation/how-to.md#how-to-run-refactoringminer-from-the-command-line)
      * [Refactoring detection command line options](documentation/how-to.md#refactoring-detection-command-line-options)
      * [AST diff command line options](documentation/how-to.md#ast-diff-command-line-options)
   * [How to run RefactoringMiner as a local MCP server](documentation/mcp.md#refactoringminer-mcp-server)
      * [Agent skill for review workflows](documentation/mcp.md#agent-skill-for-review-workflows)
   * [Research](documentation/research.md#research)
      * [How to cite RefactoringMiner](documentation/research.md#how-to-cite-refactoringminer)
      * [Talks about RefactoringMiner](documentation/research.md#talks-about-refactoringminer)
      * [Papers using RefactoringMiner](documentation/research.md#papers-using-refactoringminer)
   * [Refactoring detection API usage guidelines](documentation/api.md#refactoring-detection-api-usage-guidelines)
      * [With a locally cloned git repository](documentation/api.md#with-a-locally-cloned-git-repository)
      * [With two directories containing source code](documentation/api.md#with-two-directories-containing-source-code)
      * [With file contents as strings](documentation/api.md#with-file-contents-as-strings)
      * [With a worktree](documentation/api.md#with-a-worktree)
      * [With all information fetched directly from GitHub](documentation/api.md#with-all-information-fetched-directly-from-github)
      * [With each commit in a GitHub Pull request](documentation/api.md#with-each-commit-in-a-github-pull-request)
      * [With a commit range](documentation/api.md#with-a-commit-range)
   * [AST Diff API usage guidelines](documentation/api.md#ast-diff-api-usage-guidelines)
      * [With commit of a locally cloned git repository](documentation/api.md#with-commit-of-a-locally-cloned-git-repository)
      * [With commit fetched directly from GitHub](documentation/api.md#with-commit-fetched-directly-from-github)
      * [With the files changed in a GitHub Pull Request](documentation/api.md#with-the-files-changed-in-a-github-pull-request)
      * [With two directories](documentation/api.md#with-two-directories)
      * [With commit range](documentation/api.md#with-commit-range)
      * [With GitHub Compare](documentation/api.md#with-github-compare)
      * [With worktree changes](documentation/api.md#with-worktree-changes)
   * [Purity Checker](documentation/purity.md#purity-checker)
   * [Location information for the detected refactorings](documentation/api.md#location-information-for-the-detected-refactorings)
   * [Statement matching information for the detected refactorings](documentation/api.md#statement-matching-information-for-the-detected-refactorings)

# General info
RefactoringMiner is a library/API written in Java that can detect refactorings applied in the history of a project.
Since version 3.0, RefactoringMiner can also generate Abstract Syntax Tree (AST) diff at **commit**, **pull request** and **commit range** levels.
You can also use our tool to visualize the diffs in your browser.

## AST diff features

### Cross-language diff
OkHttp migration from Java to Kotlin

https://github.com/user-attachments/assets/c2697984-f649-466d-9db8-8bec6dbf04fd

JavaScript migrations to TypeScript

https://github.com/user-attachments/assets/0163f2ee-3ab5-475e-b42d-1b3c947abf20

### Refactoring-aware tooltips
<img width="1920" height="1080" alt="RefactoringAwareTooltips" src="https://github.com/user-attachments/assets/e4e14c4c-a966-46e3-b4c7-6808a0506a9c" />
<img width="1920" height="1080" alt="RefactoringAwareTooltips2" src="https://github.com/user-attachments/assets/51731aaa-fcbc-4704-ae39-8365b93bcdf3" />

### Connectors for moved code
Code that is extracted, inlined or reordered within a file is connected between the two sides of the diff.
Clicking on a connector brings the connected code side-by-side, and clicking on moved code highlights all its connectors.

Extract Method and Extract Variable refactorings in [JetBrains/intellij-community@7ed3f27](https://github.com/JetBrains/intellij-community/commit/7ed3f273ab0caf0337c22f0b721d51829bb0c877)
<img alt="Connectors" src="https://github.com/user-attachments/assets/79897d4c-d562-47e1-8b4b-ffcf72191b0e" />

Duplicated code extracted into a single method, with nested extractions, in [jodavimehran/code-tracker@6969d61](https://github.com/jodavimehran/code-tracker/commit/6969d61a53c83a14a8e529efc4f45bcae0ec66c0)
<img alt="ConnectorsDuplicatedCode" src="https://github.com/user-attachments/assets/09736433-7710-44f4-a22a-6e565a07b52c" />

### Refactoring listing with links to diffs
<img width="1920" height="1080" alt="RefactoringAnalysis" src="https://github.com/user-attachments/assets/351d059a-1767-4032-a541-b9f6589ec35b" />

### Single Page View
All AST diffs loaded in a single page similar to GitHub
<img width="1920" height="1080" alt="SinglePageView" src="https://github.com/user-attachments/assets/09f3007b-db87-46e0-b61a-ab3076d3f1ce" />

### Embedded GitHub Code Review Comments
<img width="1920" height="1080" alt="GitHubCodeReviewComments" src="https://github.com/user-attachments/assets/03afa1de-7e68-4951-a466-eac74cfe5385" />

### Diff for code moved between different files
The diffs show also overlapping refactorings within the moved code
<img width="1920" height="1080" alt="MoveDiff" src="https://github.com/user-attachments/assets/5a6de2ed-9535-4a89-b025-b9f4f41e8a69" />
<img width="1920" height="1080" alt="MoveDiff2" src="https://github.com/user-attachments/assets/2a1bd916-7fd7-4bf9-ad3e-e319b7452fb5" />
<img width="1920" height="1080" alt="MoveDiff3" src="https://github.com/user-attachments/assets/170779c2-68f7-4ef6-aebd-67fcc0fb7e70" />

### Tolerance for overlapping refactorings
The diff matches the statements of a method even when several refactorings overlap in them.
In method pair #10998 of the [FEMP dataset](https://github.com/YoshikiHigo/FEMPDataset), 8 refactorings took place in a single method, while an if-break guard was merged into the loop condition:
1. Rename Method `indexOfSubArray` to `find`
2. Rename Parameter `array` to `buffer`
3. Rename Parameter `subarray` to `searchbuffer`
4. Rename Parameter `startIndex` to `startpos`
5. Rename Variable `j` to `l`
6. Inline Variable `a`, with **two overlapping renames** in its initializer: `array[i + j]` is inlined as `buffer[i + l]` (Rename Parameter `array` to `buffer` and Rename Variable `j` to `l`)
7. Inline Variable `b`, with **two overlapping renames** in its initializer: `subarray[j]` is inlined as `searchbuffer[l]` (Rename Parameter `subarray` to `searchbuffer` and Rename Variable `j` to `l`)
8. Extract Variable `retval`

<img alt="OverlappingRefactorings" src="https://github.com/user-attachments/assets/188cdde7-efbb-4e0f-9dec-5a7ae390e07a" />

### On-demand diff generation
The user can select any pair of files (between modified, added and deleted files) and generate a diff
<img width="1920" height="1080" alt="OnDemandDiffGeneration" src="https://github.com/user-attachments/assets/7525366e-2377-4a05-9819-9cefaf5de86b" />

### Javadoc and comment reformatting
Our tool can match Javadoc and inline comments with formatting changes. You can also exclude diffs including only comment formatting changes by adding `--ignore-formatting` in the command-line arguments.
<img width="1920" height="1080" alt="CommentFormatting" src="https://github.com/user-attachments/assets/f69aabbd-fcce-49e2-a18b-d1a80b1676a8" />

## MCP Server
<img width="2025" height="1226" alt="claude_cli" src="https://github.com/user-attachments/assets/c7c24ab1-ffea-4249-ac38-ac85fd3509f6" />
<img width="2350" height="1225" alt="copilot_cli" src="https://github.com/user-attachments/assets/03a93833-b2be-48ce-9982-892825e37272" />

## GitHub action and Chrome extension demo
[![Refactoring Aware Commit Review Chrome Extension](https://img.youtube.com/vi/eLCOk-38T2g/hqdefault.jpg)](http://www.youtube.com/watch?v=eLCOk-38T2g)

# Supported Refactoring Types

<details>
<summary>From Fowler's book (40)</summary>

	1. Extract Method
	2. Inline Method
	3. Rename Method
	4. Move Method
	5. Move Attribute
	6. Pull Up Method
	7. Pull Up Attribute
	8. Push Down Method
	9. Push Down Attribute
	10. Extract Superclass
	11. Extract Interface
	12. Move Class
	13. Rename Class
	14. Extract and Move Method
	15. Rename Package
	16. Move and Rename Class
	17. Extract Class
	18. Extract Subclass
	19. Extract Variable
	20. Inline Variable
	21. Parameterize Variable
	22. Extract Attribute
	23. Move and Rename Method
	24. Move and Inline Method
	25. Encapsulate Attribute
	26. Parameterize Attribute
	27. Move Package
	28. Split Package
	29. Merge Package
	30. Localize Parameter
	31. Collapse Hierarchy
	32. Merge Class
	33. Inline Attribute
	34. Split Class
	35. Split Conditional
	36. Invert Condition
	37. Merge Conditional
	38. Merge Method
	39. Split Method
	40. Move Code (between methods)
</details>

<details>
<summary>API changes (62)</summary>

	1. Rename Variable
	2. Rename Parameter
	3. Rename Attribute
	4. Move and Rename Attribute
	5. Replace Variable with Attribute
	6. Replace Attribute (with Attribute)
	7. Merge Variable
	8. Merge Parameter
	9. Merge Attribute
	10. Split Variable
	11. Split Parameter
	12. Split Attribute
	13. Change Variable Type
	14. Change Parameter Type
	15. Change Return Type
	16. Change Attribute Type
	17. Add Method Annotation
	18. Remove Method Annotation
	19. Modify Method Annotation
	20. Add Attribute Annotation
	21. Remove Attribute Annotation
	22. Modify Attribute Annotation
	23. Add Class Annotation
	24. Remove Class Annotation
	25. Modify Class Annotation
	26. Add Parameter Annotation
	27. Remove Parameter Annotation
	28. Modify Parameter Annotation
	29. Add Variable Annotation
	30. Remove Variable Annotation
	31. Modify Variable Annotation
	32. Add Parameter
	33. Remove Parameter
	34. Reorder Parameter
	35. Add Thrown Exception Type
	36. Remove Thrown Exception Type
	37. Change Thrown Exception Type
	38. Change Method Access Modifier
	39. Change Attribute Access Modifier
	40. Replace Attribute with Variable
	41. Add Method Modifier (final, static, abstract, synchronized)
	42. Remove Method Modifier (final, static, abstract, synchronized)
	43. Add Attribute Modifier (final, static, transient, volatile)
	44. Remove Attribute Modifier (final, static, transient, volatile)
	45. Add Variable Modifier (final)
	46. Add Parameter Modifier (final)
	47. Remove Variable Modifier (final)
	48. Remove Parameter Modifier (final)
	49. Change Class Access Modifier
	50. Add Class Modifier (final, static, abstract)
	51. Remove Class Modifier (final, static, abstract)
	52. Change Type Declaration Kind (class, interface, enum, annotation, record, type alias)
	53. Move Annotation
	54. Extract Type Alias (an inline parameter, variable, return or attribute type replaced by a new type alias)
	55. Move Type Alias
	56. Rename Type Alias
	57. Move and Rename Type Alias
	58. Change Type Alias Access Modifier
	59. Extract Partial Class (C#: a new part of a partial class receiving members moved from an existing part)
	60. Inline Partial Class (C#: a part of a partial class removed with its members moved to an existing part)
	61. Replace Method with Property (C#, Kotlin, and Java-to-Kotlin migrations: a method replaced by the getter or setter of a property)
	62. Replace Property with Method (C# and Kotlin: the getter or setter of a property replaced by a method)
</details>

<details>
<summary>Migrations (9)</summary>

	1. Replace Loop with Pipeline
	2. Replace Anonymous with Lambda
	3. Replace Pipeline with Loop
	4. Merge Catch
	5. Replace Anonymous with Class
	6. Replace Generic With Diamond
	7. Try With Resources
	8. Replace Conditional With Ternary
	9. Replace Ternary With Conditional
</details>

<details>
<summary>Test-specific (9)</summary>

	1. Parameterize Test (JUnit 5 @ParameterizedTest with @ValueSource, @CsvSource, @CsvFileSource, @EnumSource, @MethodSource, @ArgumentsSource, @NullSource, @EmptySource, @NullAndEmptySource, or a custom @...Source)
	2. Assert Throws
	3. Assert Timeout
	4. Replace Conditional with Assumption
	5. Extract Fixture
	6. Replace Assertion with Assumption
	7. Replace Ignore with Assumption
	8. Migrate Parameterized Test (JUnit 4 @RunWith(Parameterized.class) to JUnit 5 @ParameterizedTest)
	9. Split Fixture
</details>

# Contributors
* [Nikolaos Tsantalis](https://github.com/tsantalis): Core + APIs
* [Tanzim Hossain Romel](https://github.com/thromel):
   * MCP Server
   * AST diff top-down matcher performance improvement
   * C++ support: Processing of inactive C++ preprocessor declarations, C++ macro expansion source locations
   * UI improvements: Merge commit parent selection, `Viewed` toggle in PR diff
* [Moein Nasr](https://github.com/maorethians): Diff hunk dependency graph + [LLM-assisted code reviewing](https://github.com/maorethians/RefactoringMiner)
* [Antonino Guarraci](https://github.com/antoguarr): C++ support with Eclipse CDT Parser
* [Parsa Hejazi](https://github.com/Pogut): [RefactoringMiner Chrome MV3 extension](https://github.com/Pogut/refactoringminer-action-extension) + [RefactoringMiner PR GitHub Action](https://github.com/Pogut/RefactoringMiner-action)
* [Dimitris Kalaitzidis](https://github.com/dkalaitz): Lang AST infrastructure for multi-language extension
* [Danilo Ferreira e Silva](https://github.com/danilofes): Git repository mining infrastructure + APIs
* [Pouria Alikhani Fard](https://github.com/pouryafard75): [AST diff](https://github.com/pouryafard75/RM-ASTDiff) + [AST diff benchmark](https://github.com/pouryafard75/DiffBenchmark)
* [Victor Veloso](https://github.com/victorgveloso/): [Test-specific refactoring detection](https://github.com/victorgveloso/RefactoringMiner)
* [Pedram Nouri](https://github.com/pedramnoori): [Refactoring purity checker](https://github.com/pedramnoori/RefactoringMiner)
* [Tayeeb Hasan](https://github.com/flozender): [CodeTracker - block tracking](https://github.com/jodavimehran/code-tracker) + [CodeTracker Chrome extension](https://github.com/flozender/CodeTracker-Extension)
* [Mehran Jodavi](https://github.com/jodavimehran): [CodeTracker - method & variable tracking](https://github.com/jodavimehran/code-tracker)
* [Sadegh Aalizadeh](https://github.com/mosaliza): [Refactoring motivation detection](https://github.com/mosaliza/RefactoringMiner)
* [Hassan Mansour](https://github.com/hassanmansour90): [Refactoring Aware Commit Review Chrome extension](https://chrome.google.com/webstore/detail/refactoring-aware-commit/lnloiaibmonmmpnfibfjjlfcddoppmgd)
* [Ameya Ketkar](https://github.com/ameyaKetkar): [Refactoring oracle 2.0 validation](https://github.com/ameyaKetkar/RMinerEvaluationTools)
* [Davood Mazinanian](https://github.com/dmazinanian): [Refactoring oracle web application](http://refactoring.encs.concordia.ca/oracle/) + Refactoring oracle 1.0 validation
* Matin Mansouri: Rename Variable detection + Refactoring oracle 1.0 validation
* Laleh M. Eshkevari: Refactoring oracle 1.0 validation
