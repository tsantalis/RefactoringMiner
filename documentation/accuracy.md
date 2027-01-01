# Current precision and recall

## Java Benchmark 1
**Source**: Nikolaos Tsantalis, Ameya Ketkar, and Danny Dig, "[RefactoringMiner 2.0](https://doi.org/10.1109/TSE.2020.3007722)," IEEE Transactions on Software Engineering, vol. 48, no. 3, pp. 930-950, March 2022.

**Properties**: 548 commits from 188 open-source projects

**Commit dates**: between June 8th and August 7th, 2015

**File**: [data.json](https://github.com/tsantalis/RefactoringMiner/blob/master/src/test/resources/oracle/data.json)

The original benchmark has been extended by adding newly supported refactoring types by RefactoringMiner.
As of **December 30, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|12756  | 13  | 209  | 0.999  | 0.984|
|Extract Method|1021  |  1  | 20  | 0.999  | 0.981|
|Rename Class|56  |  0  |  2  | 1.000  | 0.966|
|Move Attribute|260  |  0  |  8  | 1.000  | 0.970|
|Move And Rename Attribute|12  |  0  |  0  | 1.000  | 1.000|
|Replace Attribute| 1  |  0  |  0  | 1.000  | 1.000|
|Rename Method|407  |  2  | 19  | 0.995  | 0.955|
|Inline Method|120  |  0  |  1  | 1.000  | 0.992|
|Move Method|393  |  3  |  4  | 0.992  | 0.990|
|Move And Rename Method|131  |  0  |  4  | 1.000  | 0.970|
|Pull Up Method|287  |  0  |  5  | 1.000  | 0.983|
|Move Class|1095  |  0  |  4  | 1.000  | 0.996|
|Move And Rename Class|38  |  0  |  1  | 1.000  | 0.974|
|Move Source Folder| 3  |  0  |  0  | 1.000  | 1.000|
|Pull Up Attribute|147  |  0  |  1  | 1.000  | 0.993|
|Push Down Attribute|35  |  0  |  0  | 1.000  | 1.000|
|Push Down Method|47  |  0  |  0  | 1.000  | 1.000|
|Extract Interface|22  |  0  |  0  | 1.000  | 1.000|
|Extract Superclass|76  |  0  |  0  | 1.000  | 1.000|
|Extract Subclass| 4  |  0  |  0  | 1.000  | 1.000|
|Extract Class|109  |  0  |  0  | 1.000  | 1.000|
|Extract And Move Method|138  |  0  | 59  | 1.000  | 0.701|
|Move And Inline Method|13  |  0  |  4  | 1.000  | 0.765|
|Replace Anonymous With Class| 8  |  0  |  0  | 1.000  | 1.000|
|Rename Package|16  |  0  |  0  | 1.000  | 1.000|
|Move Package|10  |  0  |  0  | 1.000  | 1.000|
|Extract Variable|327  |  0  |  0  | 1.000  | 1.000|
|Extract Attribute|32  |  0  |  0  | 1.000  | 1.000|
|Inline Variable|147  |  0  |  0  | 1.000  | 1.000|
|Inline Attribute| 9  |  0  |  0  | 1.000  | 1.000|
|Rename Variable|349  |  2  | 11  | 0.994  | 0.969|
|Rename Parameter|514  |  2  | 24  | 0.996  | 0.955|
|Rename Attribute|149  |  0  |  7  | 1.000  | 0.955|
|Merge Variable| 6  |  0  |  0  | 1.000  | 1.000|
|Merge Parameter|28  |  0  |  0  | 1.000  | 1.000|
|Merge Attribute| 6  |  0  |  0  | 1.000  | 1.000|
|Split Parameter| 7  |  0  |  0  | 1.000  | 1.000|
|Split Attribute| 2  |  0  |  0  | 1.000  | 1.000|
|Replace Variable With Attribute|127  |  0  |  0  | 1.000  | 1.000|
|Replace Attribute With Variable|32  |  0  |  1  | 1.000  | 0.970|
|Parameterize Variable|117  |  0  |  0  | 1.000  | 1.000|
|Localize Parameter|31  |  0  |  0  | 1.000  | 1.000|
|Parameterize Attribute|25  |  0  |  0  | 1.000  | 1.000|
|Change Return Type|445  |  0  | 12  | 1.000  | 0.974|
|Change Variable Type|841  |  1  |  7  | 0.999  | 0.992|
|Change Parameter Type|667  |  1  | 10  | 0.999  | 0.985|
|Change Attribute Type|246  |  0  |  3  | 1.000  | 0.988|
|Add Method Annotation|329  |  0  |  0  | 1.000  | 1.000|
|Remove Method Annotation|81  |  0  |  0  | 1.000  | 1.000|
|Modify Method Annotation|29  |  0  |  0  | 1.000  | 1.000|
|Add Attribute Annotation|62  |  0  |  1  | 1.000  | 0.984|
|Remove Attribute Annotation|18  |  0  |  0  | 1.000  | 1.000|
|Modify Attribute Annotation| 7  |  0  |  0  | 1.000  | 1.000|
|Add Class Annotation|49  |  0  |  0  | 1.000  | 1.000|
|Remove Class Annotation|19  |  0  |  0  | 1.000  | 1.000|
|Modify Class Annotation|35  |  0  |  0  | 1.000  | 1.000|
|Add Parameter Annotation|34  |  0  |  0  | 1.000  | 1.000|
|Remove Parameter Annotation| 4  |  0  |  0  | 1.000  | 1.000|
|Modify Parameter Annotation| 2  |  0  |  0  | 1.000  | 1.000|
|Add Parameter|860  |  1  |  1  | 0.999  | 0.999|
|Remove Parameter|329  |  0  |  0  | 1.000  | 1.000|
|Reorder Parameter|10  |  0  |  0  | 1.000  | 1.000|
|Add Variable Annotation| 2  |  0  |  0  | 1.000  | 1.000|
|Remove Variable Annotation| 4  |  0  |  0  | 1.000  | 1.000|
|Add Thrown Exception Type|40  |  0  |  0  | 1.000  | 1.000|
|Remove Thrown Exception Type|273  |  0  |  0  | 1.000  | 1.000|
|Change Thrown Exception Type| 9  |  0  |  0  | 1.000  | 1.000|
|Change Method Access Modifier|336  |  0  |  0  | 1.000  | 1.000|
|Change Attribute Access Modifier|234  |  0  |  0  | 1.000  | 1.000|
|Encapsulate Attribute|53  |  0  |  0  | 1.000  | 1.000|
|Add Method Modifier|93  |  0  |  0  | 1.000  | 1.000|
|Remove Method Modifier|112  |  0  |  0  | 1.000  | 1.000|
|Add Attribute Modifier|142  |  0  |  0  | 1.000  | 1.000|
|Remove Attribute Modifier|142  |  0  |  0  | 1.000  | 1.000|
|Add Variable Modifier|135  |  0  |  0  | 1.000  | 1.000|
|Add Parameter Modifier|134  |  0  |  0  | 1.000  | 1.000|
|Remove Variable Modifier|69  |  0  |  0  | 1.000  | 1.000|
|Remove Parameter Modifier|41  |  0  |  0  | 1.000  | 1.000|
|Change Class Access Modifier|78  |  0  |  0  | 1.000  | 1.000|
|Add Class Modifier|37  |  0  |  0  | 1.000  | 1.000|
|Remove Class Modifier|45  |  0  |  0  | 1.000  | 1.000|
|Split Package| 4  |  0  |  0  | 1.000  | 1.000|
|Merge Package| 2  |  0  |  0  | 1.000  | 1.000|
|Change Type Declaration Kind| 6  |  0  |  0  | 1.000  | 1.000|
|Collapse Hierarchy| 1  |  0  |  0  | 1.000  | 1.000|
|Replace Loop With Pipeline|36  |  0  |  0  | 1.000  | 1.000|
|Replace Pipeline With Loop| 2  |  0  |  0  | 1.000  | 1.000|
|Replace Anonymous With Lambda|45  |  0  |  0  | 1.000  | 1.000|
|Merge Class| 5  |  0  |  0  | 1.000  | 1.000|
|Split Class| 3  |  0  |  0  | 1.000  | 1.000|
|Split Conditional|17  |  0  |  0  | 1.000  | 1.000|
|Invert Condition|50  |  0  |  0  | 1.000  | 1.000|
|Merge Conditional|14  |  0  |  0  | 1.000  | 1.000|
|Merge Catch| 2  |  0  |  0  | 1.000  | 1.000|
|Merge Method| 3  |  0  |  0  | 1.000  | 1.000|
|Split Method| 6  |  0  |  0  | 1.000  | 1.000|
|Move Code|27  |  0  |  0  | 1.000  | 1.000|
|Assert Throws|14  |  0  |  0  | 1.000  | 1.000|
|Try With Resources| 4  |  0  |  0  | 1.000  | 1.000|
|Replace Generic With Diamond|77  |  0  |  0  | 1.000  | 1.000|
|Replace Conditional With Ternary| 8  |  0  |  0  | 1.000  | 1.000|
|Replace Ternary With Conditional| 2  |  0  |  0  | 1.000  | 1.000|
|Extract Fixture| 3  |  0  |  0  | 1.000  | 1.000|
|Move Annotation|22  |  0  |  0  | 1.000  | 1.000|

## Java Benchmark 2
**Source**: Bo Liu, Hui Liu, Nan Niu, Yuxia Zhang, Guangjie Li, He Jiang, and Yanjie Jiang, "[An Automated Approach to Discovering Software Refactorings by Comparing Successive Versions](https://doi.org/10.1109/TSE.2025.3534239)," IEEE Transactions on Software Engineering, 2025.

**Properties**: 400 commits from 20 open-source projects (20 commits per project)

**Commit dates**: March 28, 2024 or newer

**Files**: [tse-dataset](https://github.com/tsantalis/RefactoringMiner/tree/master/src/test/resources/oracle/tse-dataset)

The original benchmark has been re-validated and corrected by Nikolaos Tsantalis. The validation process is still in progress.
Moreover, the benchmark has been extended with valid instances for the following refactoring types:
* `Replace Variable With Attribute`
* `Replace Attribute With Variable`
* `Extract Attribute`
* `Change Type Declaration Kind`
* `Replace Pipeline With Loop`
* `Replace Loop With Pipeline`
* `Merge Method`
* `Split Method`
* `Replace Anonymous With Class`
* `Move Code`
* `Split Class`
* `Merge Variable`
* `Merge Parameter`
* `Invert Condition`

As of **December 31, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|3627  | 26  | 50  | 0.993  | 0.986|
|Extract Method|377  |  1  |  4  | 0.997  | 0.990|
|Rename Class|233  |  0  |  1  | 1.000  | 0.996|
|Move Attribute|80  |  0  |  2  | 1.000  | 0.976|
|Move And Rename Attribute| 7  |  0  |  1  | 1.000  | 0.875|
|Rename Method|301  |  4  |  2  | 0.987  | 0.993|
|Inline Method|74  |  1  |  2  | 0.987  | 0.974|
|Move Method|270  |  1  |  0  | 0.996  | 1.000|
|Move And Rename Method|29  |  2  |  0  | 0.935  | 1.000|
|Pull Up Method|47  |  0  |  0  | 1.000  | 1.000|
|Move Class|144  |  1  |  1  | 0.993  | 0.993|
|Move And Rename Class|27  |  0  |  0  | 1.000  | 1.000|
|Pull Up Attribute|11  |  0  |  0  | 1.000  | 1.000|
|Push Down Attribute| 6  |  0  |  0  | 1.000  | 1.000|
|Push Down Method|22  |  0  |  0  | 1.000  | 1.000|
|Extract Interface|17  |  0  |  0  | 1.000  | 1.000|
|Extract Superclass| 8  |  0  |  0  | 1.000  | 1.000|
|Extract Subclass| 8  |  0  |  0  | 1.000  | 1.000|
|Extract Class|47  |  1  |  1  | 0.979  | 0.979|
|Extract And Move Method|142  |  0  |  3  | 1.000  | 0.979|
|Move And Inline Method|29  |  1  |  6  | 0.967  | 0.829|
|Replace Anonymous With Class| 5  |  0  |  0  | 1.000  | 1.000|
|Extract Variable|295  |  0  |  3  | 1.000  | 0.990|
|Extract Attribute| 7  |  0  |  0  | 1.000  | 1.000|
|Inline Variable|126  |  0  |  8  | 1.000  | 0.940|
|Rename Variable|314  |  4  |  5  | 0.987  | 0.984|
|Rename Attribute|112  |  4  |  4  | 0.966  | 0.966|
|Merge Variable| 4  |  0  |  0  | 1.000  | 1.000|
|Merge Parameter|11  |  0  |  0  | 1.000  | 1.000|
|Replace Variable With Attribute|11  |  0  |  0  | 1.000  | 1.000|
|Replace Attribute With Variable|59  |  0  |  0  | 1.000  | 1.000|
|Change Return Type|171  |  0  |  2  | 1.000  | 0.988|
|Change Variable Type|403  |  4  |  2  | 0.990  | 0.995|
|Change Attribute Type|165  |  2  |  3  | 0.988  | 0.982|
|Change Type Declaration Kind| 5  |  0  |  0  | 1.000  | 1.000|
|Replace Loop With Pipeline| 4  |  0  |  0  | 1.000  | 1.000|
|Replace Pipeline With Loop| 3  |  0  |  0  | 1.000  | 1.000|
|Split Class| 1  |  0  |  0  | 1.000  | 1.000|
|Invert Condition|23  |  0  |  0  | 1.000  | 1.000|
|Merge Method| 1  |  0  |  0  | 1.000  | 1.000|
|Split Method|11  |  0  |  0  | 1.000  | 1.000|
|Move Code|13  |  0  |  0  | 1.000  | 1.000|
|Replace Ternary With Conditional| 1  |  0  |  0  | 1.000  | 1.000|
|Move Annotation| 3  |  0  |  0  | 1.000  | 1.000|

## Python Benchmark
**Source**: Hassan Atwi, Bin Lin, Nikolaos Tsantalis, Yutaro Kashiwa, Yasutaka Kamei, Naoyasu Ubayashi, Gabriele Bavota, and Michele Lanza, "[PyRef: Refactoring Detection in Python Projects](https://doi.org/10.1109/SCAM52516.2021.00025)," 21st IEEE International Working Conference on Source Code Analysis and Manipulation (SCAM'2021), Engineering Track, Luxembourg City, Luxembourg, September 27-28, 2021.

**Properties**: 231 commits from 3 open-source projects

**Commit dates**: January 2013 - October 2020

**File**: [python-dataset](https://github.com/tsantalis/RefactoringMiner/tree/master/src/test/resources/oracle/python-dataset/data.json)

The original benchmark has been re-validated by Nikolaos Tsantalis. The validation process is still in progress.
Moreover, the benchmark has been extended with valid instances for the following refactoring types:
* `Rename Class`
* `Move Class`
* `Move And Rename Class`
* `Rename Attribute`
* `Move Attribute`
* `Pull Up Attribute`
* `Push Down Attribute`
* `Move And Rename Method`
* `Extract Class`
* `Extract Superclass`
* `Extract Subclass`
* `Extract And Move Method`
* `Rename Variable`
* `Extract Variable`
* `Inline Variable`
* `Replace Variable With Attribute`
* `Replace Attribute With Variable`
* `Parameterize Variable`
* `Localize Parameter`
* `Parameterize Attribute`
* `Change Variable Type`
* `Add Method Annotation`
* `Remove Method Annotation`
* `Add Class Annotation`
* `Reorder Parameter`
* `Split Conditional`
* `Move Code`
* `Encapsulate Attribute`
* `Invert Condition`
* `Split Parameter`

As of **December 31, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|1336  | 19  | 10  | 0.986  | 0.993|
|Extract Method|38  |  0  |  0  | 1.000  | 1.000|
|Rename Class|16  |  0  |  1  | 1.000  | 0.941|
|Move Attribute| 7  |  0  |  0  | 1.000  | 1.000|
|Rename Method|161  |  3  |  0  | 0.982  | 1.000|
|Inline Method| 6  |  0  |  0  | 1.000  | 1.000|
|Move Method|27  |  0  |  0  | 1.000  | 1.000|
|Move And Rename Method| 9  |  0  |  0  | 1.000  | 1.000|
|Pull Up Method| 9  |  1  |  0  | 0.900  | 1.000|
|Move Class|25  |  0  |  0  | 1.000  | 1.000|
|Move And Rename Class|11  |  0  |  0  | 1.000  | 1.000|
|Pull Up Attribute| 4  |  0  |  0  | 1.000  | 1.000|
|Push Down Attribute| 1  |  0  |  0  | 1.000  | 1.000|
|Push Down Method| 4  |  0  |  0  | 1.000  | 1.000|
|Extract Superclass| 4  |  0  |  0  | 1.000  | 1.000|
|Extract Subclass| 2  |  0  |  0  | 1.000  | 1.000|
|Extract Class| 3  |  0  |  0  | 1.000  | 1.000|
|Extract And Move Method|19  |  0  |  0  | 1.000  | 1.000|
|Extract Variable|77  |  2  |  0  | 0.975  | 1.000|
|Inline Variable|21  |  2  |  0  | 0.913  | 1.000|
|Rename Variable|139  |  1  |  0  | 0.993  | 1.000|
|Rename Parameter|147  |  3  |  2  | 0.980  | 0.987|
|Rename Attribute|33  |  1  |  0  | 0.971  | 1.000|
|Split Parameter| 3  |  0  |  0  | 1.000  | 1.000|
|Replace Variable With Attribute| 3  |  0  |  0  | 1.000  | 1.000|
|Replace Attribute With Variable| 2  |  0  |  0  | 1.000  | 1.000|
|Parameterize Variable|19  |  0  |  0  | 1.000  | 1.000|
|Localize Parameter|15  |  0  |  3  | 1.000  | 0.833|
|Parameterize Attribute| 1  |  0  |  0  | 1.000  | 1.000|
|Change Variable Type|36  |  0  |  1  | 1.000  | 0.973|
|Add Method Annotation|26  |  1  |  0  | 0.963  | 1.000|
|Remove Method Annotation|23  |  0  |  0  | 1.000  | 1.000|
|Add Class Annotation| 1  |  0  |  0  | 1.000  | 1.000|
|Add Parameter|302  |  2  |  3  | 0.993  | 0.990|
|Remove Parameter|100  |  2  |  0  | 0.980  | 1.000|
|Reorder Parameter|24  |  0  |  0  | 1.000  | 1.000|
|Encapsulate Attribute| 3  |  1  |  0  | 0.750  | 1.000|
|Split Conditional| 3  |  0  |  0  | 1.000  | 1.000|
|Invert Condition| 3  |  0  |  0  | 1.000  | 1.000|
|Move Code| 9  |  0  |  0  | 1.000  | 1.000|

**Important notes**:
Commit [asyml/texar@36f4b18](https://github.com/asyml/texar/commit/36f4b18340e2974cfee80e5c347bf7ae7459ab88) has a parsing error,
i.e., a missing comma after parameter `w_ppl=1.` of function `append` in file `examples/tsf/stats.py`
```python
def append(self, loss, g, ppl, d, d0, d1,
             w_loss=1., w_g=1., w_ppl=1. w_d=1, w_d0=1., w_d1=1.):
```
RefactoringMiner repairs such missing commas between two items in brackets, as long as the repair reduces the parsing errors, and prints a message in the `System.error` logs for each repair.
The same commit has also parsing errors that cannot be repaired in file `txtgen/models/tsf/tsf.py` (a missing colon after the signature of `eval_step`, and a missing closing bracket), which affect only refactoring types that are not part of the benchmark.

Commit [asyml/texar@151bd0b](https://github.com/asyml/texar/commit/151bd0b30ac2a967607d9f9aa7d16a6ec7114929) has a parsing error in file `examples/tsf/tsf_trainer.py`,
i.e., a dictionary entry passed as an argument without its braces and the `feed_dict` keyword.
```python
batch = sess.run([input_tensors],
                 tx.global_mode(): tf.estimator.ModeKeys.EVAL)
```
When no missing comma explains a parsing error inside brackets, RefactoringMiner blanks the argument that holds the error, as long as the repair reduces the parsing errors, and prints a message in the `System.error` logs.
The statement is then parsed as `batch = sess.run([input_tensors])`, and `Rename Variable fetches_ to batch` and `Inline Variable fetches` (inlined with an overlapping edit) in method `train()` of `tsf.tsf_trainer.TSFTrainer` are detected.

Lambda parameters are not method parameters: renaming a lambda parameter is reported as `Rename Variable`, as in Java,
i.e., `Rename Variable e to o in method public prepare_string(...)` for `map(lambda e: ''.join(e), events)` -> `map(lambda o: ''.join(o), outcomes)` in commit [dit/dit@4b99425](https://github.com/dit/dit/commit/4b99425db6f200c677e5117a8b9dc162d81e6a60).
Python commits may not always be syntactically valid, leading to parsing errors. Make sure to consult the `System.error` logs printed by the tool for parsing errors, as commits with parsing errors may include incorrect refactoring information.

## Kotlin Benchmark
**Source**: Iman Hemati Moghadam, Mohammad Mehdi Afkhami, Parsa Kamalipour, and Vadim Zaytsev, "[Extending Refactoring Detection to Kotlin: A Dataset and Comparative Study](https://doi.org/10.1109/SANER60148.2024.00034)," 2024 IEEE International Conference on Software Analysis, Evolution and Reengineering (SANER), Rovaniemi, Finland, 2024, pp. 267-271, doi: 10.1109/SANER60148.2024.00034

**Properties**: 63 commits from 4 open-source projects

**Commit dates**: between November 8th, 2017 and August 7th, 2023

**File**: [kotlin-dataset](https://github.com/tsantalis/RefactoringMiner/tree/master/src/test/resources/oracle/kotlin-dataset/data.json)

As of **December 30, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|2210  |  2  |  0  | 0.999  | 1.000|
|Extract Method|11  |  0  |  0  | 1.000  | 1.000|
|Rename Class|43  |  0  |  0  | 1.000  | 1.000|
|Move Attribute|55  |  0  |  0  | 1.000  | 1.000|
|Move And Rename Attribute| 3  |  0  |  0  | 1.000  | 1.000|
|Rename Method|147  |  0  |  0  | 1.000  | 1.000|
|Inline Method|15  |  0  |  0  | 1.000  | 1.000|
|Move Method|78  |  0  |  0  | 1.000  | 1.000|
|Move And Rename Method| 9  |  0  |  0  | 1.000  | 1.000|
|Pull Up Method|46  |  0  |  0  | 1.000  | 1.000|
|Move Class|179  |  0  |  0  | 1.000  | 1.000|
|Move And Rename Class|18  |  0  |  0  | 1.000  | 1.000|
|Pull Up Attribute|17  |  0  |  0  | 1.000  | 1.000|
|Push Down Attribute| 4  |  0  |  0  | 1.000  | 1.000|
|Push Down Method|16  |  0  |  0  | 1.000  | 1.000|
|Extract Interface| 5  |  0  |  0  | 1.000  | 1.000|
|Extract Superclass| 9  |  0  |  0  | 1.000  | 1.000|
|Extract Subclass| 2  |  0  |  0  | 1.000  | 1.000|
|Extract Class|13  |  0  |  0  | 1.000  | 1.000|
|Extract And Move Method|25  |  0  |  0  | 1.000  | 1.000|
|Move And Inline Method|28  |  0  |  0  | 1.000  | 1.000|
|Rename Package| 3  |  0  |  0  | 1.000  | 1.000|
|Move Package| 5  |  0  |  0  | 1.000  | 1.000|
|Extract Variable|18  |  0  |  0  | 1.000  | 1.000|
|Extract Attribute| 2  |  0  |  0  | 1.000  | 1.000|
|Inline Variable|19  |  0  |  0  | 1.000  | 1.000|
|Inline Attribute| 3  |  0  |  0  | 1.000  | 1.000|
|Rename Variable|83  |  0  |  0  | 1.000  | 1.000|
|Rename Parameter|76  |  0  |  0  | 1.000  | 1.000|
|Rename Attribute|80  |  1  |  0  | 0.988  | 1.000|
|Merge Parameter| 1  |  0  |  0  | 1.000  | 1.000|
|Merge Attribute| 2  |  0  |  0  | 1.000  | 1.000|
|Split Parameter| 1  |  0  |  0  | 1.000  | 1.000|
|Replace Variable With Attribute| 4  |  0  |  0  | 1.000  | 1.000|
|Replace Attribute With Variable| 3  |  0  |  0  | 1.000  | 1.000|
|Parameterize Variable|10  |  0  |  0  | 1.000  | 1.000|
|Localize Parameter| 9  |  0  |  0  | 1.000  | 1.000|
|Parameterize Attribute| 1  |  0  |  0  | 1.000  | 1.000|
|Change Return Type|125  |  0  |  0  | 1.000  | 1.000|
|Change Variable Type|149  |  0  |  0  | 1.000  | 1.000|
|Change Parameter Type|173  |  0  |  0  | 1.000  | 1.000|
|Change Attribute Type|85  |  1  |  0  | 0.988  | 1.000|
|Add Method Annotation|24  |  0  |  0  | 1.000  | 1.000|
|Remove Method Annotation|16  |  0  |  0  | 1.000  | 1.000|
|Add Attribute Annotation|11  |  0  |  0  | 1.000  | 1.000|
|Remove Attribute Annotation| 5  |  0  |  0  | 1.000  | 1.000|
|Add Class Annotation|21  |  0  |  0  | 1.000  | 1.000|
|Remove Class Annotation| 7  |  0  |  0  | 1.000  | 1.000|
|Add Parameter Annotation| 1  |  0  |  0  | 1.000  | 1.000|
|Remove Parameter Annotation| 4  |  0  |  0  | 1.000  | 1.000|
|Add Parameter|147  |  0  |  0  | 1.000  | 1.000|
|Remove Parameter|121  |  0  |  0  | 1.000  | 1.000|
|Reorder Parameter| 2  |  0  |  0  | 1.000  | 1.000|
|Remove Variable Annotation| 2  |  0  |  0  | 1.000  | 1.000|
|Remove Thrown Exception Type|34  |  0  |  0  | 1.000  | 1.000|
|Change Method Access Modifier|51  |  0  |  0  | 1.000  | 1.000|
|Change Attribute Access Modifier|82  |  0  |  0  | 1.000  | 1.000|
|Encapsulate Attribute| 1  |  0  |  0  | 1.000  | 1.000|
|Remove Method Modifier| 3  |  0  |  0  | 1.000  | 1.000|
|Remove Variable Modifier|10  |  0  |  0  | 1.000  | 1.000|
|Change Class Access Modifier|34  |  0  |  0  | 1.000  | 1.000|
|Add Class Modifier| 7  |  0  |  0  | 1.000  | 1.000|
|Remove Class Modifier| 2  |  0  |  0  | 1.000  | 1.000|
|Change Type Declaration Kind|17  |  0  |  0  | 1.000  | 1.000|
|Replace Loop With Pipeline| 9  |  0  |  0  | 1.000  | 1.000|
|Merge Class| 1  |  0  |  0  | 1.000  | 1.000|
|Invert Condition| 2  |  0  |  0  | 1.000  | 1.000|
|Merge Conditional| 2  |  0  |  0  | 1.000  | 1.000|
|Move Code| 4  |  0  |  0  | 1.000  | 1.000|
|Extract Type Alias| 8  |  0  |  0  | 1.000  | 1.000|
|Replace Method With Property| 6  |  0  |  0  | 1.000  | 1.000|
|Replace Property With Method| 1  |  0  |  0  | 1.000  | 1.000|

## JavaScript Benchmark
**Source**: Mosabbir Khan Shiblu, "[JsDiffer: Refactoring Detection in JavaScript](https://spectrum.library.concordia.ca/id/eprint/991306/)," Master's thesis, Department of Computer Science and Software Engineering, Concordia University, November 2022. 

**Properties**: 49 commits from project Chart.js

**Commit dates**: between 2015-2018

**File**: [data.json](https://github.com/tsantalis/RefactoringMiner/blob/master/src/test/resources/oracle/javascript-dataset/data.json)

The original benchmark has been extended by adding newly supported refactoring types by RefactoringMiner.
As of **December 31, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|278  | 12  | 34  | 0.959  | 0.891|
|Extract Method|41  |  0  |  1  | 1.000  | 0.976|
|Rename Class| 1  |  0  |  1  | 1.000  | 0.500|
|Move Attribute| 2  |  0  |  0  | 1.000  | 1.000|
|Rename Method|14  |  1  |  2  | 0.933  | 0.875|
|Move Method|13  |  0  | 16  | 1.000  | 0.448|
|Move And Rename Method|14  |  0  |  6  | 1.000  | 0.700|
|Move Class| 9  |  1  |  2  | 0.900  | 0.818|
|Move And Rename Class| 1  |  1  |  0  | 0.500  | 1.000|
|Extract Class| 1  |  0  |  0  | 1.000  | 1.000|
|Extract And Move Method| 2  |  0  |  2  | 1.000  | 0.500|
|Extract Variable|29  |  4  |  1  | 0.879  | 0.967|
|Inline Variable|14  |  0  |  1  | 1.000  | 0.933|
|Rename Variable|37  |  2  |  0  | 0.949  | 1.000|
|Rename Parameter|16  |  1  |  0  | 0.941  | 1.000|
|Rename Attribute| 4  |  0  |  0  | 1.000  | 1.000|
|Replace Variable With Attribute| 6  |  1  |  0  | 0.857  | 1.000|
|Parameterize Variable| 4  |  0  |  0  | 1.000  | 1.000|
|Localize Parameter| 5  |  0  |  0  | 1.000  | 1.000|
|Add Parameter|19  |  0  |  1  | 1.000  | 0.950|
|Remove Parameter| 6  |  0  |  1  | 1.000  | 0.857|
|Change Method Access Modifier|27  |  1  |  0  | 0.964  | 1.000|
|Merge Conditional| 3  |  0  |  0  | 1.000  | 1.000|
|Move Code| 7  |  0  |  0  | 1.000  | 1.000|
|Replace Conditional With Ternary| 3  |  0  |  0  | 1.000  | 1.000|

## C/C++ Benchmark
**Source**: Nicholas Stafford, "[srcMove: Detecting and Describing Source-Code Moves](http://rave.ohiolink.edu/etdc/view?acc_num=kent1794257916409175)," Master's thesis, Kent State University, December 2026.

**Properties**: 45 commits from 4 open-source projects (Notepad++, OpenCV, SQLite, zlib), the commits named in the thesis as move-related (sqlite 46a692c0, which replaces a file with a newer implementation, is excluded); 31 commits have refactorings of the types below

**Commit dates**: between December 4th, 2016 and August 17th, 2026

**File**: [cpp-dataset](https://github.com/tsantalis/RefactoringMiner/tree/master/src/test/resources/oracle/cpp-dataset/data.json)

**Scope**: the commits are labelled for function-level moves only, i.e., `Move Method`, `Move And Rename Method`, `Pull Up Method`, `Extract Method`, `Extract And Move Method`, `Inline Method`, `Move And Inline Method` and `Move Code`.
The other 14 commits only reorder statements or struct fields, move or replace whole files, or have no move.

As of **December 30, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|363  |  1  |  4  | 0.997  | 0.989|
|Extract Method|20  |  1  |  0  | 0.952  | 1.000|
|Inline Method| 2  |  0  |  0  | 1.000  | 1.000|
|Move Method|298  |  0  |  2  | 1.000  | 0.993|
|Move And Rename Method| 3  |  0  |  1  | 1.000  | 0.750|
|Pull Up Method| 8  |  0  |  0  | 1.000  | 1.000|
|Extract And Move Method|30  |  0  |  0  | 1.000  | 1.000|
|Move And Inline Method| 1  |  0  |  0  | 1.000  | 1.000|
|Move Code| 1  |  0  |  1  | 1.000  | 0.500|

## C# Benchmark
**Source**: Faraz Gurramkonda, Neeraj RandhirSingh Saini, Michael Gharbieh, Bruce Maxim, M. Rasel Mahmud, and Foyzul Hassan, "[Mining Unity VR Repositories for Refactoring Patterns and Technical Debt](https://doi.org/10.48550/arXiv.2611.18948)," arXiv:2611.18948, November 2026

**Properties**: 244 commits from 90 open-source Unity VR projects, the 246 commits labelled with general refactorings in the VRRefMiner replication package, of which 2 (demonixis/C3DE) are excluded because their GitHub repository is empty; 231 commits have refactorings

**Commit dates**: between August 15th, 2014 and December 24th, 2024

**File**: [csharp-dataset](https://github.com/tsantalis/RefactoringMiner/tree/master/src/test/resources/oracle/csharp-dataset/data.json)

**Oracle**: VRRefMiner labels only the refactoring types of each commit, so the oracle is built at the instance level:
every refactoring reported by RefactoringMiner is validated against the source code as TP or FP,
and every missed one, searched for with the help of the VRRefMiner type labels and a review of the diff, is recorded as a TP with `detectionTools` set to `Manual` (an FN).
The oracle follows the conventions of the Java and Kotlin oracles, i.e., the members of merged classes are moved, and a public field replaced by a property with a private backing field is paired with the backing field.

As of **December 31, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|2606 | 151  | 185  | 0.945  | 0.934|
|Extract Method|96  |  2  |  6  | 0.980  | 0.941|
|Rename Class|31  |  5  |  2  | 0.861  | 0.939|
|Move Attribute|102  |  2  |  2  | 0.981  | 0.981|
|Move And Rename Attribute|17  |  3  |  8  | 0.850  | 0.680|
|Replace Attribute| 0  |  1  |  1  | 0.000  | 0.000|
|Rename Method|145 | 10  | 17  | 0.935  | 0.895|
|Inline Method|17  |  7  |  5  | 0.708  | 0.773|
|Move Method|65  | 12  |  3  | 0.844  | 0.956|
|Move And Rename Method|24  |  1  |  7  | 0.960  | 0.774|
|Pull Up Method|48  |  0  |  7  | 1.000  | 0.873|
|Move Class|81  |  0  |  2  | 1.000  | 0.976|
|Move And Rename Class|13  |  3  |  1  | 0.813  | 0.929|
|Move Source Folder| 6  |  0  |  0  | 1.000  | 1.000|
|Pull Up Attribute|47  |  0  |  0  | 1.000  | 1.000|
|Push Down Attribute|16  |  0  |  3  | 1.000  | 0.842|
|Push Down Method|31  |  0  |  0  | 1.000  | 1.000|
|Extract Interface| 1  |  0  |  1  | 1.000  | 0.500|
|Extract Superclass|20  |  2  |  1  | 0.909  | 0.952|
|Extract Subclass| 8  |  0  |  0  | 1.000  | 1.000|
|Extract Class|19  |  1  |  4  | 0.950  | 0.826|
|Extract And Move Method|78  |  4  | 11  | 0.951  | 0.876|
|Move And Inline Method| 4  |  0  |  2  | 1.000  | 0.667|
|Extract Variable|40  |  5  |  3  | 0.889  | 0.930|
|Extract Attribute|14  |  0  |  2  | 1.000  | 0.875|
|Inline Variable|16  |  8  |  0  | 0.667  | 1.000|
|Inline Attribute| 3  |  0  |  1  | 1.000  | 0.750|
|Rename Variable|104  |  7  |  1  | 0.937  | 0.990|
|Rename Parameter|51  |  4  | 10  | 0.927  | 0.836|
|Rename Attribute|149  |  9  | 28  | 0.943  | 0.842|
|Merge Variable| 0  |  2  |  0  | 0.000  | NaN|
|Merge Parameter| 2  |  1  |  3  | 0.667  | 0.400|
|Merge Attribute| 4  |  0  |  1  | 1.000  | 0.800|
|Replace Variable With Attribute|11  |  1  |  3  | 0.917  | 0.786|
|Replace Attribute With Variable|13  |  2  |  1  | 0.867  | 0.929|
|Parameterize Variable|18  |  0  |  1  | 1.000  | 0.947|
|Localize Parameter|16  |  0  |  0  | 1.000  | 1.000|
|Parameterize Attribute| 4  |  0  |  0  | 1.000  | 1.000|
|Change Return Type|74  |  1  |  3  | 0.987  | 0.961|
|Change Variable Type|181  |  3  |  2  | 0.984  | 0.989|
|Change Parameter Type|60  |  4  |  9  | 0.938  | 0.870|
|Change Attribute Type|132  |  6  |  8  | 0.957  | 0.943|
|Add Method Annotation|21  |  0  |  0  | 1.000  | 1.000|
|Remove Method Annotation| 7  |  0  |  0  | 1.000  | 1.000|
|Modify Method Annotation| 5  |  0  |  0  | 1.000  | 1.000|
|Add Attribute Annotation|97  |  0  |  2  | 1.000  | 0.980|
|Remove Attribute Annotation|10  |  0  |  1  | 1.000  | 0.909|
|Modify Attribute Annotation| 7  |  0  |  0  | 1.000  | 1.000|
|Add Class Annotation| 5  |  0  |  0  | 1.000  | 1.000|
|Remove Class Annotation| 6  |  0  |  0  | 1.000  | 1.000|
|Modify Class Annotation| 8  |  0  |  0  | 1.000  | 1.000|
|Add Parameter|91  |  3  |  3  | 0.968  | 0.968|
|Remove Parameter|52  |  8  |  3  | 0.867  | 0.945|
|Reorder Parameter| 1  |  0  |  0  | 1.000  | 1.000|
|Change Method Access Modifier|170  |  5  |  2  | 0.971  | 0.988|
|Change Attribute Access Modifier|124  |  1  |  4  | 0.992  | 0.969|
|Encapsulate Attribute|37  |  0  |  5  | 1.000  | 0.881|
|Add Method Modifier|16  |  3  |  0  | 0.842  | 1.000|
|Remove Method Modifier|11  |  2  |  0  | 0.846  | 1.000|
|Add Attribute Modifier|23  |  1  |  0  | 0.958  | 1.000|
|Remove Attribute Modifier|16  |  0  |  0  | 1.000  | 1.000|
|Change Class Access Modifier|22  |  2  |  0  | 0.917  | 1.000|
|Add Class Modifier|16  |  2  |  1  | 0.889  | 0.941|
|Remove Class Modifier| 1  |  0  |  0  | 1.000  | 1.000|
|Change Type Declaration Kind| 3  |  0  |  0  | 1.000  | 1.000|
|Replace Loop With Pipeline|50  |  0  |  0  | 1.000  | 1.000|
|Merge Class| 1  |  0  |  2  | 1.000  | 0.333|
|Split Class| 1  |  0  |  1  | 1.000  | 0.500|
|Split Conditional| 6  |  2  |  0  | 0.750  | 1.000|
|Invert Condition|16  |  3  |  0  | 0.842  | 1.000|
|Merge Conditional| 1  |  3  |  0  | 0.250  | 1.000|
|Move Code|10  |  7  |  2  | 0.588  | 0.833|
|Replace Conditional With Ternary| 3  |  3  |  0  | 0.500  | 1.000|
|Extract Partial Class| 2  |  0  |  0  | 1.000  | 1.000|
|Replace Method With Property| 6  |  0  |  0  | 1.000  | 1.000|

## Rust Benchmark
**Properties**: the 114 Rust commits of the [sem-jiff benchmark](#sem-jiff-benchmark) from 9 open-source projects (alacritty, helix, nushell, opencode, overseer, pydantic, ripgrep, tokio, uv), validated for all refactoring types

**File**: [rust-dataset](https://github.com/tsantalis/RefactoringMiner/tree/master/src/test/resources/oracle/rust-dataset/data.json)

**Oracle**: every refactoring reported by RefactoringMiner is validated against the source code as TP or FP by Claude, and the uncertain ones by an author of RefactoringMiner.
The false negatives are the extracted and inlined methods labelled by sem-jiff that RefactoringMiner does not report (`detectionTools` set to `sem-jiff`), and the refactorings found while validating a false positive (`detectionTools` set to `Manual`).
The missed refactorings of the other types were not searched for, so the recall is meaningful only for the extracted and inlined methods.

As of **December 31, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|1392  | 86  | 40  | 0.942  | 0.972|
|Extract Method|115  |  1  | 16  | 0.991  | 0.878|
|Rename Class| 7  |  5  |  3  | 0.583  | 0.700|
|Move Attribute|53  |  7  |  3  | 0.883  | 0.946|
|Move And Rename Attribute| 1  |  0  |  0  | 1.000  | 1.000|
|Rename Method|57  |  6  |  0  | 0.905  | 1.000|
|Inline Method|12  |  0  |  5  | 1.000  | 0.706|
|Move Method|21  |  3  |  0  | 0.875  | 1.000|
|Move And Rename Method| 7  |  3  |  0  | 0.700  | 1.000|
|Move Class| 1  |  1  |  0  | 0.500  | 1.000|
|Move Source Folder| 2  |  0  |  0  | 1.000  | 1.000|
|Extract Class| 6  |  2  |  2  | 0.750  | 0.750|
|Extract And Move Method|67  |  0  |  8  | 1.000  | 0.893|
|Move And Inline Method| 3  |  0  |  2  | 1.000  | 0.600|
|Extract Variable|53  |  0  |  0  | 1.000  | 1.000|
|Inline Variable|34  |  0  |  0  | 1.000  | 1.000|
|Rename Variable|59  | 11  |  0  | 0.843  | 1.000|
|Rename Parameter|45  |  5  |  0  | 0.900  | 1.000|
|Rename Attribute|11  |  1  |  0  | 0.917  | 1.000|
|Merge Parameter| 0  |  2  |  0  | 0.000  | NaN|
|Merge Attribute| 2  |  0  |  0  | 1.000  | 1.000|
|Split Variable| 2  |  0  |  0  | 1.000  | 1.000|
|Replace Variable With Attribute| 2  |  1  |  0  | 0.667  | 1.000|
|Parameterize Variable|36  |  2  |  0  | 0.947  | 1.000|
|Localize Parameter| 1  |  0  |  0  | 1.000  | 1.000|
|Parameterize Attribute| 2  |  0  |  0  | 1.000  | 1.000|
|Change Return Type|94  |  2  |  0  | 0.979  | 1.000|
|Change Variable Type|46  |  0  |  0  | 1.000  | 1.000|
|Change Parameter Type|92  |  4  |  0  | 0.958  | 1.000|
|Change Attribute Type|82  |  1  |  0  | 0.988  | 1.000|
|Add Method Annotation|60  |  0  |  0  | 1.000  | 1.000|
|Remove Method Annotation|15  |  0  |  0  | 1.000  | 1.000|
|Modify Method Annotation|48  |  0  |  0  | 1.000  | 1.000|
|Add Attribute Annotation| 2  |  0  |  0  | 1.000  | 1.000|
|Remove Attribute Annotation|10  |  0  |  0  | 1.000  | 1.000|
|Modify Attribute Annotation| 3  |  0  |  0  | 1.000  | 1.000|
|Add Class Annotation| 3  |  4  |  0  | 0.429  | 1.000|
|Remove Class Annotation| 1  |  1  |  0  | 0.500  | 1.000|
|Modify Class Annotation|16  |  0  |  0  | 1.000  | 1.000|
|Add Parameter Annotation| 1  |  0  |  0  | 1.000  | 1.000|
|Add Parameter|89  |  1  |  0  | 0.989  | 1.000|
|Remove Parameter|60  |  4  |  0  | 0.938  | 1.000|
|Change Method Access Modifier|39  |  1  |  0  | 0.975  | 1.000|
|Change Attribute Access Modifier|34  |  1  |  0  | 0.971  | 1.000|
|Encapsulate Attribute| 1  |  0  |  0  | 1.000  | 1.000|
|Add Method Modifier|13  |  0  |  0  | 1.000  | 1.000|
|Remove Method Modifier| 3  |  1  |  0  | 0.750  | 1.000|
|Add Variable Modifier|21  |  5  |  0  | 0.808  | 1.000|
|Add Parameter Modifier| 7  |  0  |  0  | 1.000  | 1.000|
|Remove Variable Modifier| 8  |  5  |  0  | 0.615  | 1.000|
|Remove Parameter Modifier| 2  |  0  |  0  | 1.000  | 1.000|
|Change Class Access Modifier|10  |  1  |  0  | 0.909  | 1.000|
|Change Type Declaration Kind| 4  |  0  |  0  | 1.000  | 1.000|
|Replace Loop With Pipeline| 4  |  0  |  0  | 1.000  | 1.000|
|Merge Class| 0  |  1  |  0  | 0.000  | NaN|
|Split Class| 2  |  0  |  1  | 1.000  | 0.667|
|Split Conditional| 3  |  0  |  0  | 1.000  | 1.000|
|Invert Condition| 5  |  0  |  0  | 1.000  | 1.000|
|Merge Conditional| 2  |  0  |  0  | 1.000  | 1.000|
|Split Method| 2  |  0  |  0  | 1.000  | 1.000|
|Move Code| 5  |  2  |  0  | 0.714  | 1.000|
|Parameterize Test| 4  |  0  |  0  | 1.000  | 1.000|
|Replace Conditional With Ternary| 0  |  2  |  0  | 0.000  | NaN|
|Change Type Alias Access Modifier| 2  |  0  |  0  | 1.000  | 1.000|

## sem-jiff Benchmark
**Source**: sem-jiff, a semantic diff tool, [labelled commits](https://github.com/plannotator/sem-jiff/tree/107360aed178c74651ebccf8f57981d197b8666c/harness) (`harness`), available under the MIT and Apache-2.0 licenses

**Properties**: 403 commits (99 Java, 88 Python, 103 C#, 114 Rust; one commit has both Python and Rust files) from 29 open-source projects (guava, jenkins, kafka, mockito, netty, spring-boot, allthingsweb, black, django, foldkit-dials, poetry, prometheus, pydantic, rich, scrapy, AutoMapper, Avalonia, efcore, jellyfin, MudBlazor, Polly, alacritty, helix, nushell, opencode, overseer, ripgrep, tokio, uv); 784 true refactoring instances

**File**: [semjiff-dataset](https://github.com/tsantalis/RefactoringMiner/tree/master/src/test/resources/oracle/semjiff-dataset/data.json)

**Scope**: sem-jiff labels extracted and inlined methods within a file, and its labels were made by AI agents.
The refactorings reported by RefactoringMiner in these commits, also between files, were validated by Claude against the source code, which corrected some of the labels.
The false negatives are the labelled methods that RefactoringMiner does not report, one instance per method, so the recall is relative to these labels.
The TypeScript commits of sem-jiff, and the commits without an extracted or inlined method, are not included.

As of **December 31, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|697  | 54  | 89  | 0.928  | 0.887|
|Extract Method|518  | 32  | 52  | 0.942  | 0.909|
|Inline Method|52  | 10  | 14  | 0.839  | 0.788|
|Extract And Move Method|114  |  9  | 17  | 0.927  | 0.870|
|Move And Inline Method|13  |  3  |  6  | 0.813  | 0.684|

**Java** (99 commits):

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|238  | 27  | 20  | 0.898  | 0.922|
|Extract Method|183  | 16  | 13  | 0.920  | 0.934|
|Extract And Move Method|27  |  5  |  1  | 0.844  | 0.964|
|Inline Method|22  |  6  |  4  | 0.786  | 0.846|
|Move And Inline Method| 6  |  0  |  2  | 1.000  | 0.750|

**Python** (88 commits):

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|102  |  7  | 13  | 0.936  | 0.887|
|Extract Method|83  |  5  |  7  | 0.943  | 0.922|
|Extract And Move Method|11  |  1  |  4  | 0.917  | 0.733|
|Inline Method| 8  |  0  |  1  | 1.000  | 0.889|
|Move And Inline Method| 0  |  1  |  1  | 0.000  | 0.000|

**C#** (103 commits):

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|161  | 19  | 25  | 0.894  | 0.866|
|Extract Method|138  | 10  | 16  | 0.932  | 0.896|
|Extract And Move Method| 9  |  3  |  4  | 0.750  | 0.692|
|Inline Method|10  |  4  |  4  | 0.714  | 0.714|
|Move And Inline Method| 4  |  2  |  1  | 0.667  | 0.800|

**Rust** (114 commits):

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|196  |  1  | 31  | 0.995  | 0.863|
|Extract Method|114  |  1  | 16  | 0.991  | 0.877|
|Extract And Move Method|67  |  0  |  8  | 1.000  | 0.893|
|Inline Method|12  |  0  |  5  | 1.000  | 0.706|
|Move And Inline Method| 3  |  0  |  2  | 1.000  | 0.600|

## SMART Diff Benchmark
**Source**: SMART Diff, an IntelliJ plugin for structure-aware diffs, [real-commit relationship labels](https://github.com/agadek/smart-diff/tree/main/src/test/testData) (`src/test/testData/<language>/relationships/commits`)

**Properties**: 90 commits (30 Java, 30 Kotlin, 30 Python) from 8 open-source projects (commons-lang, guava, spring-petclinic, moshi, okhttp, Exposed, flask, attrs); 110 labelled files (30 Java, 30 Kotlin, 50 Python), 25 labelled refactorings (22 Java, 3 Kotlin, 0 Python), 97 files labelled with no refactoring

**Commit dates**: between March 11th, 2013 and October 30th, 2026 (most commits from 2025-2026)

**Scope**: SMART Diff labels are per file, so only refactorings whose old and new code are both in the labelled file are counted.
The commits are recent commits of each project, not commits selected for containing refactorings.
SMART Diff labels a move of code into a new method as an extraction, so `Extract Method`, `Extract And Move Method` and `Move Code` reported by RefactoringMiner are all counted as `Extract Method`.

As of **December 6, 2026** the precision and recall of RefactoringMiner on this benchmark is:

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|22  |  0  |  3  | 1.000  | 0.880|
|Extract Method|18  |  0  |  2  | 1.000  | 0.900|
|Rename Method| 2  |  0  |  1  | 1.000  | 0.667|
|Rename Attribute| 2  |  0  |  0  | 1.000  | 1.000|

**Java** (30 commits, 30 files):

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**|20  |  0  |  2  | 1.000  | 0.909|
|Extract Method|17  |  0  |  2  | 1.000  | 0.895|
|Rename Method| 2  |  0  |  0  | 1.000  | 1.000|
|Rename Attribute| 1  |  0  |  0  | 1.000  | 1.000|

**Kotlin** (30 commits, 30 files):

| Refactoring Type | TP | FP | FN | Precision | Recall |
|:-----------------------|-----------:|--------:|--------:|--------:|--------:|
|**Total**| 2  |  0  |  1  | 1.000  | 0.667|
|Extract Method| 1  |  0  |  0  | 1.000  | 1.000|
|Rename Method| 0  |  0  |  1  | -  | 0.000|
|Rename Attribute| 1  |  0  |  0  | 1.000  | 1.000|

**Python** (30 commits, 50 files): no file has a labelled refactoring, and RefactoringMiner reports no refactoring of the labelled types in these files (0 FP).
