# Refactoring Support History
Currently, it supports the detection of the following refactorings:

**<ins>supported by RefactoringMiner 1.0 and newer versions</ins>**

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
15. Rename Package ~~Change Package (Move, Rename, Split, Merge)~~

**<ins>supported by RefactoringMiner 2.0 and newer versions</ins>**

16. Move and Rename Class
17. Extract Class
18. Extract Subclass
19. Extract Variable
20. Inline Variable
21. Parameterize Variable
22. Rename Variable
23. Rename Parameter
24. Rename Attribute
25. Move and Rename Attribute
26. Replace Variable with Attribute
27. Replace Attribute (with Attribute)
28. Merge Variable
29. Merge Parameter
30. Merge Attribute
31. Split Variable
32. Split Parameter
33. Split Attribute
34. Change Variable Type
35. Change Parameter Type
36. Change Return Type
37. Change Attribute Type
38. Extract Attribute
39. Move and Rename Method
40. Move and Inline Method

**<ins>supported by RefactoringMiner 2.1 and newer versions</ins>**

41. Add Method Annotation
42. Remove Method Annotation
43. Modify Method Annotation
44. Add Attribute Annotation
45. Remove Attribute Annotation
46. Modify Attribute Annotation
47. Add Class Annotation
48. Remove Class Annotation
49. Modify Class Annotation
50. Add Parameter Annotation
51. Remove Parameter Annotation
52. Modify Parameter Annotation
53. Add Variable Annotation
54. Remove Variable Annotation
55. Modify Variable Annotation
56. Add Parameter
57. Remove Parameter
58. Reorder Parameter
59. Add Thrown Exception Type
60. Remove Thrown Exception Type
61. Change Thrown Exception Type
62. Change Method Access Modifier

**<ins>supported by RefactoringMiner 2.2 and newer versions</ins>**

63. Change Attribute Access Modifier
64. Encapsulate Attribute
65. Parameterize Attribute
66. Replace Attribute with Variable
67. Add Method Modifier (`final`, `static`, `abstract`, `synchronized`)
68. Remove Method Modifier (`final`, `static`, `abstract`, `synchronized`)
69. Add Attribute Modifier (`final`, `static`, `transient`, `volatile`)
70. Remove Attribute Modifier (`final`, `static`, `transient`, `volatile`)
71. Add Variable Modifier (`final`)
72. Add Parameter Modifier (`final`)
73. Remove Variable Modifier (`final`)
74. Remove Parameter Modifier (`final`)
75. Change Class Access Modifier
76. Add Class Modifier (`final`, `static`, `abstract`)
77. Remove Class Modifier (`final`, `static`, `abstract`)
78. Move Package
79. Split Package
80. Merge Package
81. Localize Parameter
82. Change Type Declaration Kind (`class`, `interface`, `enum`, `annotation`, `record`, `type alias`)
83. Collapse Hierarchy
84. Replace Loop with Pipeline
85. Replace Anonymous with Lambda

**<ins>supported by RefactoringMiner 2.3 and newer versions</ins>**

86. Merge Class
87. Inline Attribute
88. Replace Pipeline with Loop

**<ins>supported by RefactoringMiner 2.4 and newer versions</ins>**

89. Split Class
90. Split Conditional
91. Invert Condition
92. Merge Conditional
93. Merge Catch
94. Merge Method
95. Split Method

**<ins>supported by RefactoringMiner 3.0 and newer versions</ins>**

96. Move Code (between methods)
97. Replace Anonymous with Class
98. Parameterize Test (JUnit 5 @ParameterizedTest with @ValueSource, @CsvSource, @CsvFileSource, @EnumSource, @MethodSource, @ArgumentsSource, @NullSource, @EmptySource, @NullAndEmptySource, or a custom @...Source)
99. Assert Throws
100. Replace Generic With Diamond
101. Try With Resources
102. Replace Conditional With Ternary
103. Assert Timeout
104. Replace Conditional with Assumption
105. Extract Fixture
106. Replace Assertion with Assumption
107. Replace Ignore with Assumption

**<ins>supported by RefactoringMiner 3.1 and newer versions</ins>**

108. Move Annotation

**<ins>supported by RefactoringMiner 3.2 and newer versions</ins>**

109. Migrate Parameterized Test (JUnit 4 @RunWith(Parameterized.class) to JUnit 5 @ParameterizedTest)
110. Split Fixture
111. Extract Type Alias (an inline parameter, variable, return or attribute type replaced by a new type alias)
112. Move Type Alias
113. Rename Type Alias
114. Move and Rename Type Alias
115. Change Type Alias Access Modifier
116. Extract Partial Class (C#: a new part of a partial class receiving members moved from an existing part)
117. Inline Partial Class (C#: a part of a partial class removed with its members moved to an existing part)
118. Replace Method with Property (C#, Kotlin, and Java-to-Kotlin migrations: a method replaced by the getter or setter of a property)
119. Replace Property with Method (C# and Kotlin: the getter or setter of a property replaced by a method)
120. Replace Ternary With Conditional
