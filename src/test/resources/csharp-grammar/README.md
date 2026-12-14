The `.cs` files in this folder are the examples of the C# 15 ANTLR grammar, copied unchanged from
antlr/grammars-v4 `csharp/v15/examples` (commit 772412161afeca660c7313eaaa373e82e7dfa31e, MIT License).
Each one covers a group of C# 1 to 15 features and has no syntax errors in Roslyn (C# 15).
`CSharpGrammarTest` checks that the vendored grammar in `extension.base.lang.csharp` parses them without errors.
