package org.refactoringminer.astDiff.utils;

import org.refactoringminer.util.PathFileUtils;

public class Constants {
    private final String path;
    //the C# node types below are recognized only in C# files, as some are node types of other languages, i.e., the Kotlin property_declaration
    private final boolean csharp;

    public boolean isCSharp() {
        return csharp;
    }
    private static final java.util.Set<String> CSHARP_TYPES = java.util.Set.of("struct_declaration", "delegate_declaration", "union_declaration");
    private static final java.util.Set<String> CSHARP_NAMED_METHODS = java.util.Set.of("constructor_declaration", "destructor_declaration",
            "operator_declaration", "conversion_operator_declaration", "local_function_statement", "accessor_declaration",
            //the getter of an expression-bodied indexer is located at the indexer, i.e., public string this[int i] => a[i];
            "indexer_declaration");
    private static final java.util.Set<String> CSHARP_DECLARATIONS = java.util.Set.of("property_declaration", "indexer_declaration",
            "event_declaration", "event_field_declaration", "enum_member_declaration");
    //the Rust node types below are recognized only in Rust files
    private final boolean rust;
    private static final java.util.Set<String> RUST_TYPES = java.util.Set.of("union_item", "trait_item", "impl_item", "mod_item");
    private static final java.util.Set<String> RUST_DECLARATIONS = java.util.Set.of("enum_variant", "const_item", "static_item", "type_item", "associated_type", "macro_definition");

    public boolean isRust() {
        return rust;
    }

	public static boolean isCrossLanguage(Constants LANG1, Constants LANG2) {
		return !LANG1.TYPE_DECLARATION.equals(LANG2.TYPE_DECLARATION);
	}

	public boolean isRoot(String treeType) {
		return treeType.equals(COMPILATION_UNIT) || treeType.equals(PROGRAM) || treeType.equals(MODULE) || treeType.equals(SOURCE_FILE) || treeType.equals(TRANSLATION_UNIT) ||
				csharp && treeType.equals(CSHARP_COMPILATION_UNIT);
	}

	//the C, C++ and C# preprocessor directives and conditional groups, i.e., preproc_ifdef
	public boolean isPreprocessorDirective(String treeType) {
		return treeType.startsWith(PREPROC_PREFIX);
	}

	//the Kotlin modifiers of each kind, i.e., visibility_modifier
	public boolean isModifierOfKind(String treeType) {
		return treeType.endsWith(MODIFIER_SUFFIX);
	}

	//the C++ specifiers, i.e., storage_class_specifier
	public boolean isSpecifier(String treeType) {
		return treeType.endsWith(SPECIFIER_SUFFIX);
	}

	//the C++ declarators, i.e., function_declarator
	public boolean isDeclarator(String treeType) {
		return treeType.endsWith(DECLARATOR_SUFFIX);
	}

	public boolean isNamedBlock(String treeType) {
		return isType(treeType) || isNamedMethod(treeType);
	}

	public boolean isType(String treeType) {
		return treeType.equals(TYPE_DECLARATION) || treeType.equals(ENUM_DECLARATION) || treeType.equals(RECORD_DECLARATION) ||
				treeType.equals(ANNOTATION_TYPE_DECLARATION) || treeType.equals(INTERFACE_DECLARATION) || treeType.equals(CLASS_DECLARATION) ||
				treeType.equals(OBJECT_DECLARATION) || treeType.equals(STRUCT_SPECIFIER) || treeType.equals(TYPE_ALIAS_DECLARATION) || treeType.equals(NAMESPACE) ||
				csharp && CSHARP_TYPES.contains(treeType) || rust && RUST_TYPES.contains(treeType);
	}

    //the declarations, whose leading comments are matched by the JavaDocMatcher and CommentMatcher, i.e., /** doc */ val x = 1
    public boolean isDeclaration(String treeType) {
        return isType(treeType) || isMethod(treeType) || treeType.equals(FIELD_DECLARATION) || treeType.equals(INITIALIZER) || treeType.equals(ENUM_ENTRY) ||
                treeType.equals(CLASS_PARAMETER) || treeType.equals(PARAMETER) || treeType.equals(COMPANION_OBJECT) || treeType.equals(TYPE_ALIAS) ||
                csharp && CSHARP_DECLARATIONS.contains(treeType) || rust && RUST_DECLARATIONS.contains(treeType);
    }

    //a C# checked { ... }, unchecked { ... } or unsafe { ... }, which holds the braces and statements of its block
    public boolean isKeywordBlock(String treeType) {
        return csharp && (treeType.equals("checked_statement") || treeType.equals("unsafe_statement"));
    }

    //a C# property or event with accessors, which is the declaration of its attribute, i.e., public int Count { get; set; }
    public boolean isPropertyOrEventDeclaration(String treeType) {
        return csharp && (treeType.equals("property_declaration") || treeType.equals("event_declaration"));
    }

    public boolean isMethod(String treeType) {
        return isNamedMethod(treeType) || treeType.equals(SECONDARY_CONSTRUCTOR) || treeType.equals(LEXICAL_DECLARATION) ||
                isMethodSignature(treeType) || treeType.equals(FUNCTION_SIGNATURE) || treeType.equals(PAIR) ||
                isFunctionExpression(treeType) || treeType.equals(VARIABLE_DECLARATION) || treeType.equals(POINTER_DECLARATOR) ||
                treeType.equals(FRIEND_DECLARATION) || treeType.equals(INIT_DECLARATOR) || isFieldDefinition(treeType);
    }

    //the methods without a body of the classes and interfaces, i.e., public abstract read(query: ReadOptions): T | null;,
    //and the call and construct signatures of the interfaces, i.e., (error: ErrorResponse): void;,
    //and the C# delegate, which is also the Invoke method of its delegate type, i.e., public delegate void Handler(object sender);
    public boolean isMethodSignature(String treeType) {
        return treeType.equals(METHOD_SIGNATURE) || treeType.equals(ABSTRACT_METHOD_SIGNATURE) ||
                treeType.equals(CALL_SIGNATURE) || treeType.equals(CONSTRUCT_SIGNATURE) || treeType.equals(DELEGATE_DECLARATION);
    }

    //function () {...} and function* () {...}, i.e., the methods of the object literals
    public boolean isFunctionExpression(String treeType) {
        return treeType.equals(FUNCTION_EXPRESSION) || treeType.equals(GENERATOR_FUNCTION);
    }

    // TODO: FUNCTION_EXPRESSION may have a name, or it may be assigned to a variable which can act as a name (VARIABLE_DECLARATION)
    // TODO: METHOD_SIGNATURE && FUNCTION_SIGNATURE have the name, but not the block.
    public boolean isNamedMethod(String treeType) {
        return treeType.equals(METHOD_DECLARATION) || treeType.equals(DECORATED_METHOD) || treeType.equals(ANNOTATION_TYPE_MEMBER_DECLARATION) ||
                treeType.equals(GETTER) || treeType.equals(SETTER) || treeType.equals(METHOD_DEFINITION) || treeType.equals(GENERATOR_FUNCTION_DECLARATION) ||
                treeType.equals(FUNCTION_DECLARATOR) || treeType.equals(REFERENCE_DECLARATOR) ||
                csharp && CSHARP_NAMED_METHODS.contains(treeType) || rust && treeType.equals(RUST_FUNCTION_SIGNATURE);
    }

    private boolean isEmpty(String treeType) {
        return treeType.equals(EMPTY_STATEMENT);
    }

    private boolean isImportExport(String treeType) {
        return treeType.equals(IMPORT_DECLARATION) || treeType.equals(IMPORT_FROM_STATEMENT) || treeType.equals(FUTURE_IMPORT_STATEMENT) ||
                treeType.equals(RELATIVE_IMPORT) || treeType.equals(IMPORT_LIST) || treeType.equals(EXPORT_STATEMENT) ||
                treeType.equals(NAMESPACE_IMPORT) || treeType.equals(EXPORT_KEYWORD) || treeType.equals(IMPORT_KEYWORD) ||
                treeType.equals(FROM_KEYWORD) || treeType.equals(IMPORT_STAR) || treeType.equals(IMPORT_SPECIFIER) ||
                treeType.equals(EXPORT_SPECIFIER) || treeType.equals(EXPORT_CLAUSE) || treeType.equals(IMPORT_CLAUSE) || treeType.equals(NAMED_IMPORTS);
    }

    public boolean isSemanticallyInsignificant(String treeType) {
        return (treeType.equals(PACKAGE_DECLARATION) && !PathFileUtils.isCppFile(path)) ||
                isEmpty(treeType) || isImportExport(treeType);
    }

	public Constants(String filePath) {
        path = filePath;
        csharp = PathFileUtils.isCSharpFile(filePath);
        rust = PathFileUtils.isRustFile(filePath);
        VARIABLE_DECLARATION_STATEMENT = rust ? "let_declaration" : "VariableDeclarationStatement";

		if(PathFileUtils.isPythonFile(filePath)) {
			CLASS_BLOCK = "block";
			METHOD_DECLARATION = "function_definition";
			SIMPLE_NAME = "identifier";
			IMPORT_DECLARATION = "import_statement";
			TYPE_DECLARATION = "class_definition";
			TYPE_DECLARATION_KIND = "class";
			BLOCK_COMMENT = ""; // this is a text-block comment style, Python does not support Java-like multi-line comment
			LINE_COMMENT = "comment";
			EXPRESSION_STATEMENT = "expression_statement";
			TRY_STATEMENT = "try_statement";
			CATCH_CLAUSE = "except_clause";
			IF_STATEMENT = "if_statement";
			WHILE_STATEMENT = "while_statement";
			DO_STATEMENT = "do_statement";
			FOR_STATEMENT = "for_statement";
			RETURN_STATEMENT = "return_statement";
			ENHANCED_FOR_STATEMENT = "for_statement";
			PACKAGE_DECLARATION = "";
			NAMESPACE_DEFINITION = "";
			FIELD_DECLARATION = "";
			MODIFIER = "";
			INITIALIZER = "";
			CONSTRUCTOR_INVOCATION = "";
			ENUM_DECLARATION = "class_definition";
			ANNOTATION_TYPE_DECLARATION = "class_definition";
			RECORD_DECLARATION = "class_definition";
			PREFIX_EXPRESSION = "prefix_expression";
			METHOD_INVOCATION_ARGUMENTS = "argument_list";
			STRING_LITERAL = "string";
			CHARACTER_LITERAL = "character_literal";
			BOOLEAN_LITERAL = "boolean_literal"; // True, False labels //TODO introduce List of values
			NULL_LITERAL = "none";
			METHOD_INVOCATION = "call";
			SWITCH_STATEMENT = "";
			SWITCH_CASE = "";
			ASSIGNMENT = "assignment";
			THROW_STATEMENT = "raise_statement";
			EMPTY_STATEMENT = "empty_statement";
			PRIMITIVE_TYPE = "primitive_type";
			CONDITIONAL_EXPRESSION = "conditional_expression";
			NUMBER_LITERAL = "number_literal";
			LAMBDA_EXPRESSION = "lambda_expression";
			THIS_EXPRESSION = "this_expression";
			PARENTHESIZED_EXPRESSION = "parenthesized_expression";
		}
		else if(PathFileUtils.isKotlinFile(filePath)) {
			CLASS_BLOCK = "type_body";
			METHOD_DECLARATION = "function_declaration";
			SIMPLE_NAME = "simple_identifier";
			IMPORT_DECLARATION = "import_header";
			TYPE_DECLARATION = "class_declaration";
			TYPE_DECLARATION_KIND = "type_keyword";
			BLOCK_COMMENT = "multiline_comment";
			LINE_COMMENT = "line_comment";
			EXPRESSION_STATEMENT = "expression_statement"; // TODO update value
			TRY_STATEMENT = "try_expression";
			CATCH_CLAUSE = "catch_block";
			IF_STATEMENT = "if_expression";
			WHILE_STATEMENT = "while_statement";
			DO_STATEMENT = "do_statement";
			FOR_STATEMENT = "for_statement";
			RETURN_STATEMENT = "return_expression";
			ENHANCED_FOR_STATEMENT = "for_statement";
			PACKAGE_DECLARATION = "package_header";
			NAMESPACE_DEFINITION = "";
			FIELD_DECLARATION = "property_declaration";
			MODIFIER = "visibility_modifier";
			INITIALIZER = "anonymous_initializer";
			CONSTRUCTOR_INVOCATION = "constructor_invocation";
			ENUM_DECLARATION = "class_declaration";
			ANNOTATION_TYPE_DECLARATION = "class_declaration";
			RECORD_DECLARATION = "class_declaration";
			PREFIX_EXPRESSION = "prefix_expression";
			METHOD_INVOCATION_ARGUMENTS = "value_arguments";
			STRING_LITERAL = "string_literal";
			CHARACTER_LITERAL = "character_literal";
			BOOLEAN_LITERAL = "boolean_literal";
			NULL_LITERAL = "null";
			METHOD_INVOCATION = "call_expression";
			SWITCH_STATEMENT = "";
			SWITCH_CASE = "";
			ASSIGNMENT = "assignment";
			THROW_STATEMENT = "throw_expression";
			EMPTY_STATEMENT = "empty_statement";
			PRIMITIVE_TYPE = "primitive_type";
			CONDITIONAL_EXPRESSION = "conditional_expression";
			NUMBER_LITERAL = "number_literal";
			LAMBDA_EXPRESSION = "lambda_expression";
			THIS_EXPRESSION = "this_expression";
			PARENTHESIZED_EXPRESSION = "parenthesized_expression";
		}
		else if(PathFileUtils.isTypeScriptFile(filePath)) {
			CLASS_BLOCK = "block";
			METHOD_DECLARATION = "function_declaration";
			SIMPLE_NAME = "identifier";
			IMPORT_DECLARATION = "import_statement";
			TYPE_DECLARATION = "class_declaration";
			TYPE_DECLARATION_KIND = "class";
			BLOCK_COMMENT = "comment";
			LINE_COMMENT = "comment";
			EXPRESSION_STATEMENT = "expression_statement";
			TRY_STATEMENT = "try_statement";
			CATCH_CLAUSE = "catch_clause";
			IF_STATEMENT = "if_statement";
			WHILE_STATEMENT = "while_statement";
			DO_STATEMENT = "do_statement";
			FOR_STATEMENT = "for_statement";
			RETURN_STATEMENT = "return_statement";
			ENHANCED_FOR_STATEMENT = "for_statement";
			PACKAGE_DECLARATION = "";
			NAMESPACE_DEFINITION = "";
			FIELD_DECLARATION = "";
			MODIFIER = "";
			INITIALIZER = "class_static_block";
			CONSTRUCTOR_INVOCATION = "";
			ENUM_DECLARATION = "enum_declaration";
			ANNOTATION_TYPE_DECLARATION = "class_declaration";
			RECORD_DECLARATION = "class_declaration";
			PREFIX_EXPRESSION = "prefix_expression";
			METHOD_INVOCATION_ARGUMENTS = "arguments";
			STRING_LITERAL = "string";
			CHARACTER_LITERAL = "character_literal";
			BOOLEAN_LITERAL = "boolean_literal"; // True, False labels //TODO introduce List of values
			NULL_LITERAL = "null_literal";
			METHOD_INVOCATION = "call_expression";
			SWITCH_STATEMENT = "switch_statement";
			SWITCH_CASE = "switch_case";
			ASSIGNMENT = "assignment";
			THROW_STATEMENT = "throw_statement";
			EMPTY_STATEMENT = "empty_statement";
			PRIMITIVE_TYPE = "primitive_type";
			CONDITIONAL_EXPRESSION = "conditional_expression";
			NUMBER_LITERAL = "number_literal";
			LAMBDA_EXPRESSION = "lambda_expression";
			THIS_EXPRESSION = "this_expression";
			PARENTHESIZED_EXPRESSION = "parenthesized_expression";
		}
		else if(PathFileUtils.isCppFile(filePath) || PathFileUtils.isCFile(filePath)) {
			CLASS_BLOCK = "field_declaration_list";
			METHOD_DECLARATION = "function_definition";
			SIMPLE_NAME = "identifier";
			IMPORT_DECLARATION = "ImportDeclaration";
			TYPE_DECLARATION = "class_specifier";
			TYPE_DECLARATION_KIND = "class";
			BLOCK_COMMENT = "BlockComment";
			LINE_COMMENT = "comment";
			EXPRESSION_STATEMENT = "expression_statement";
			TRY_STATEMENT = "try_statement";
			CATCH_CLAUSE = "catch_clause";
			IF_STATEMENT = "if_statement";
			WHILE_STATEMENT = "while_statement";
			DO_STATEMENT = "do_statement";
			FOR_STATEMENT = "for_statement";
			RETURN_STATEMENT = "return_statement";
			ENHANCED_FOR_STATEMENT = "for_range_loop";
			PACKAGE_DECLARATION = "namespace_definition";
			NAMESPACE_DEFINITION = "namespace_definition";
			FIELD_DECLARATION = "field_declaration";
			MODIFIER = "Modifier";
			INITIALIZER = "Initializer";
			CONSTRUCTOR_INVOCATION = "ConstructorInvocation";
			ENUM_DECLARATION = "enum_specifier";
			ANNOTATION_TYPE_DECLARATION = "AnnotationTypeDeclaration";
			RECORD_DECLARATION = "RecordDeclaration";
			PREFIX_EXPRESSION = "PrefixExpression";
			METHOD_INVOCATION_ARGUMENTS = "METHOD_INVOCATION_ARGUMENTS";
			STRING_LITERAL = "string_literal";
			CHARACTER_LITERAL = "character_literal";
			BOOLEAN_LITERAL = "boolean_literal";
			NULL_LITERAL = "NullLiteral";
			METHOD_INVOCATION = "call_expression";
			SWITCH_STATEMENT = "switch_statement";
			SWITCH_CASE = "case_statement";
			ASSIGNMENT = "Assignment";
			THROW_STATEMENT = "throw_statement";
			EMPTY_STATEMENT = "EmptyStatement";
			PRIMITIVE_TYPE = "primitive_type";
			CONDITIONAL_EXPRESSION = "conditional_expression";
			NUMBER_LITERAL = "number_literal";
			LAMBDA_EXPRESSION = "lambda_expression";
			THIS_EXPRESSION = "this_expression";
			PARENTHESIZED_EXPRESSION = "parenthesized_expression";
		}
		else if(PathFileUtils.isCSharpFile(filePath)) {
			//the node types of tree-sitter-c-sharp, built by CSharpTreeGenerator, without flattening or aliasing
			CLASS_BLOCK = "declaration_list";
			METHOD_DECLARATION = "method_declaration";
			SIMPLE_NAME = "identifier";
			IMPORT_DECLARATION = "using_directive";
			TYPE_DECLARATION = "class_declaration";
			TYPE_DECLARATION_KIND = "class";
			BLOCK_COMMENT = "comment";
			LINE_COMMENT = "comment";
			EXPRESSION_STATEMENT = "expression_statement";
			TRY_STATEMENT = "try_statement";
			CATCH_CLAUSE = "catch_clause";
			IF_STATEMENT = "if_statement";
			WHILE_STATEMENT = "while_statement";
			DO_STATEMENT = "do_statement";
			FOR_STATEMENT = "for_statement";
			RETURN_STATEMENT = "return_statement";
			ENHANCED_FOR_STATEMENT = "foreach_statement";
			//namespace X; like a Java package; a namespace X { ... } holding the types is a NAMESPACE_DEFINITION, as in C++
			PACKAGE_DECLARATION = "file_scoped_namespace_declaration";
			NAMESPACE_DEFINITION = "namespace_declaration";
			FIELD_DECLARATION = "field_declaration";
			MODIFIER = "modifier";
			INITIALIZER = "";
			CONSTRUCTOR_INVOCATION = "constructor_initializer";
			ENUM_DECLARATION = "enum_declaration";
			ANNOTATION_TYPE_DECLARATION = "";
			RECORD_DECLARATION = "record_declaration";
			PREFIX_EXPRESSION = "prefix_unary_expression";
			METHOD_INVOCATION_ARGUMENTS = "argument_list";
			STRING_LITERAL = "string_literal";
			CHARACTER_LITERAL = "character_literal";
			BOOLEAN_LITERAL = "boolean_literal";
			NULL_LITERAL = "null_literal";
			METHOD_INVOCATION = "invocation_expression";
			SWITCH_STATEMENT = "switch_statement";
			SWITCH_CASE = "switch_section";
			ASSIGNMENT = "assignment_expression";
			THROW_STATEMENT = "throw_statement";
			EMPTY_STATEMENT = "empty_statement";
			PRIMITIVE_TYPE = "predefined_type";
			CONDITIONAL_EXPRESSION = "conditional_expression";
			NUMBER_LITERAL = "integer_literal";
			LAMBDA_EXPRESSION = "lambda_expression";
			THIS_EXPRESSION = "this";
			PARENTHESIZED_EXPRESSION = "parenthesized_expression";
		}
		else if(PathFileUtils.isRustFile(filePath)) {
			//the node types of tree-sitter-rust, built by RustTreeGenerator
			CLASS_BLOCK = "declaration_list";
			METHOD_DECLARATION = "function_item";
			SIMPLE_NAME = "identifier";
			IMPORT_DECLARATION = "use_declaration";
			TYPE_DECLARATION = "struct_item";
			TYPE_DECLARATION_KIND = "struct";
			BLOCK_COMMENT = "block_comment";
			LINE_COMMENT = "line_comment";
			EXPRESSION_STATEMENT = "expression_statement";
			TRY_STATEMENT = "try_block";
			CATCH_CLAUSE = "";
			IF_STATEMENT = "if_expression";
			WHILE_STATEMENT = "while_expression";
			DO_STATEMENT = "";
			FOR_STATEMENT = "for_expression";
			RETURN_STATEMENT = "return_expression";
			ENHANCED_FOR_STATEMENT = "for_expression";
			PACKAGE_DECLARATION = "";
			NAMESPACE_DEFINITION = "mod_item";
			FIELD_DECLARATION = "field_declaration";
			MODIFIER = "visibility_modifier";
			INITIALIZER = "";
			CONSTRUCTOR_INVOCATION = "";
			ENUM_DECLARATION = "enum_item";
			ANNOTATION_TYPE_DECLARATION = "";
			RECORD_DECLARATION = "";
			PREFIX_EXPRESSION = "unary_expression";
			METHOD_INVOCATION_ARGUMENTS = "arguments";
			STRING_LITERAL = "string_literal";
			CHARACTER_LITERAL = "char_literal";
			BOOLEAN_LITERAL = "boolean_literal";
			NULL_LITERAL = "";
			METHOD_INVOCATION = "call_expression";
			SWITCH_STATEMENT = "match_expression";
			SWITCH_CASE = "match_arm";
			ASSIGNMENT = "assignment_expression";
			THROW_STATEMENT = "";
			EMPTY_STATEMENT = "empty_statement";
			PRIMITIVE_TYPE = "primitive_type";
			CONDITIONAL_EXPRESSION = "";
			NUMBER_LITERAL = "integer_literal";
			LAMBDA_EXPRESSION = "closure_expression";
			THIS_EXPRESSION = "self";
			PARENTHESIZED_EXPRESSION = "parenthesized_expression";
		}
		else {
			// Java values as default
			CLASS_BLOCK = "";
			METHOD_DECLARATION = "MethodDeclaration";
			SIMPLE_NAME = "SimpleName";
			IMPORT_DECLARATION = "ImportDeclaration";
			TYPE_DECLARATION = "TypeDeclaration";
			TYPE_DECLARATION_KIND = "TYPE_DECLARATION_KIND";
			BLOCK_COMMENT = "BlockComment";
			LINE_COMMENT = "LineComment";
			EXPRESSION_STATEMENT = "ExpressionStatement";
			TRY_STATEMENT = "TryStatement";
			CATCH_CLAUSE = "CatchClause";
			IF_STATEMENT = "IfStatement";
			WHILE_STATEMENT = "WhileStatement";
			DO_STATEMENT = "DoStatement";
			FOR_STATEMENT = "ForStatement";
			RETURN_STATEMENT = "ReturnStatement";
			ENHANCED_FOR_STATEMENT = "EnhancedForStatement";
			PACKAGE_DECLARATION = "PackageDeclaration";
			NAMESPACE_DEFINITION = "";
			FIELD_DECLARATION = "FieldDeclaration";
			MODIFIER = "Modifier";
			INITIALIZER = "Initializer";
			CONSTRUCTOR_INVOCATION = "ConstructorInvocation";
			ENUM_DECLARATION = "EnumDeclaration";
			ANNOTATION_TYPE_DECLARATION = "AnnotationTypeDeclaration";
			RECORD_DECLARATION = "RecordDeclaration";
			PREFIX_EXPRESSION = "PrefixExpression";
			METHOD_INVOCATION_ARGUMENTS = "METHOD_INVOCATION_ARGUMENTS";
			STRING_LITERAL = "StringLiteral";
			CHARACTER_LITERAL = "CharacterLiteral";
			BOOLEAN_LITERAL = "BooleanLiteral";
			NULL_LITERAL = "NullLiteral";
			METHOD_INVOCATION = "MethodInvocation";
			SWITCH_STATEMENT = "SwitchStatement";
			SWITCH_CASE = "SwitchCase";
			ASSIGNMENT = "Assignment";
			THROW_STATEMENT = "ThrowStatement";
			EMPTY_STATEMENT = "EmptyStatement";
			PRIMITIVE_TYPE = "PrimitiveType";
			CONDITIONAL_EXPRESSION = "ConditionalExpression";
			NUMBER_LITERAL = "NumberLiteral";
			LAMBDA_EXPRESSION = "LambdaExpression";
			THIS_EXPRESSION = "ThisExpression";
			PARENTHESIZED_EXPRESSION = "ParenthesizedExpression";
		}
		//the block of statements, i.e., the { ... } of a method body or an if statement
		STATEMENT_BLOCK = csharp || rust ? "block" : "statement_block";
		STRUCT_DECLARATION = rust ? "struct_item" : "struct_declaration";
		UNION_SPECIFIER = rust ? "union_item" : "union_specifier";
		INTERFACE_DECLARATION = rust ? "trait_item" : "interface_declaration";
	}

    // AST node type labels
    public final String ASSIGNMENT;
    public final String METHOD_INVOCATION;
    public final String METHOD_DECLARATION;
    public final String ANNOTATION_TYPE_MEMBER_DECLARATION = "AnnotationTypeMemberDeclaration";
    public final String TRY_STATEMENT;
    public final String CATCH_CLAUSE;
    public final String BLOCK = "Block";
    public final String VARIABLE_DECLARATION_FRAGMENT = "VariableDeclarationFragment";
    public final String VARIABLE_DECLARATION_EXPRESSION = "VariableDeclarationExpression";
    public final String FIELD_DECLARATION;
    public final String ACCESS_MODIFIER = "AccessModifier";
    public final String PACKAGE_DECLARATION;
    //a namespace holding its declarations, i.e., namespace a { ... } in C++ and C#
    public final String NAMESPACE_DEFINITION;
    public final String CSHARP_COMPILATION_UNIT = "compilation_unit";
    public final String MODULE_DECLARATION = "ModuleDeclaration";
    public final String ANONYMOUS_CLASS_DECLARATION = "AnonymousClassDeclaration";
    public final String LABELED_STATEMENT = "LabeledStatement";
    public final String SIMPLE_NAME;
    public final String VARIABLE_DECLARATION_STATEMENT;
    //the declarations of C and C++, which are statements in the bodies
    public final String DECLARATION_STATEMENT = "declaration";
    public final String EXPRESSION_STATEMENT;
    public final String MODIFIER;
    public final String IMPORT_DECLARATION;
    public final String PRIMITIVE_TYPE;
    public final String TYPE_DECLARATION;
    public final String ENUM_DECLARATION;
    public final String RECORD_DECLARATION;
    public final String ANNOTATION_TYPE_DECLARATION;
    public final String ENUM_CONSTANT_DECLARATION = "EnumConstantDeclaration";
    public final String TYPE_DECLARATION_STATEMENT = "TypeDeclarationStatement";
    public final String RECORD_COMPONENT = "SingleVariableDeclaration";
    public final String SINGLE_VARIABLE_DECLARATION = "SingleVariableDeclaration";

    // AST node property labels
    public final String ASSIGNMENT_OPERATOR = "ASSIGNMENT_OPERATOR";
    public final String TYPE_DECLARATION_KIND;

    // Keyword labels
    //the labels of the keywords, whose node types differ from their text
    public final String RETURN_KEYWORD_LABEL = "return";
    public final String THROWS_KEYWORD_LABEL = "throws";
    public final String PERMITS_KEYWORD_LABEL = "permits";
    public final String TRANSIENT = "transient";
    public final String VOLATILE = "volatile";
    public final String SYNCHRONIZED = "synchronized";
    public final String ABSTRACT = "abstract";
    public final String NATIVE = "native";
    public final String FINAL = "final";
    public final String STATIC = "static";
    public final String SEALED = "sealed";
    public final String DEFAULT = "default";
    public final String STRICTFP = "strictfp";
    public final String INLINE = "inline";
    public final String OVERRIDE = "override";
    public final String OVERRIDE_MODIFIER = "override_modifier";
    public final String SUSPEND = "suspend";
    public final String EQUAL_OPERATOR = "=";
    public final String ANNOTATION = "annotation";
    public final String ENUM = "enum";
    public final String OPEN = "open";
    public final String OPERATOR = "operator";
    public final String DATA = "data";
    public final String INTERNAL = "internal";
    public final String PRIVATE = "private";
    public final String COMPANION = "companion";
    public final String INFIX = "infix";
    public final String INNER = "inner";
    public final String VALUE = "value";
    public final String FUN = "fun";

    public final String METHOD_INVOCATION_ARGUMENTS;
    public final String METHOD_INVOCATION_RECEIVER = "METHOD_INVOCATION_RECEIVER";

    public final String ASSERT_STATEMENT = "AssertStatement";
    public final String BREAK_STATEMENT = "BreakStatement";
    public final String CONSTRUCTOR_INVOCATION;
    public final String CONTINUE_STATEMENT = "ContinueStatement";
    public final String DO_STATEMENT;
    public final String EMPTY_STATEMENT;
    public final String ENHANCED_FOR_STATEMENT;
    public final String FOR_STATEMENT;
    public final String IF_STATEMENT;
    public final String RETURN_STATEMENT;
    public final String SUPER_CONSTRUCTOR_INVOCATION = "SuperConstructorInvocation";
    public final String SWITCH_CASE;
    public final String SWITCH_STATEMENT;
    public final String SYNCHRONIZED_STATEMENT = "SynchronizedStatement";
    public final String THROW_STATEMENT;
    public final String WHILE_STATEMENT;
    public final String CONDITIONAL_EXPRESSION;
    public final String CAST_EXPRESSION = "CastExpression";
    public final String THIS_EXPRESSION;

    public final String INFIX_EXPRESSION = "InfixExpression";
    public final String LAMBDA_EXPRESSION;
    public final String INFIX_EXPRESSION_OPERATOR = "INFIX_EXPRESSION_OPERATOR";
    public final String PREFIX_EXPRESSION_OPERATOR = "PREFIX_EXPRESSION_OPERATOR";
    public final String POSTFIX_EXPRESSION = "PostfixExpression";
    public final String POSTFIX_EXPRESSION_OPERATOR = "POSTFIX_EXPRESSION_OPERATOR";

    public final String STRING_LITERAL;
    public final String CHARACTER_LITERAL;
    public final String NUMBER_LITERAL;
    public final String BOOLEAN_LITERAL;
    public final String NULL_LITERAL;

    public final String SINGLE_MEMBER_ANNOTATION = "SingleMemberAnnotation"; //@type(Expression), for instance
    public final String MARKER_ANNOTATION = "MarkerAnnotation"; //@Deprecated for instance
    public final String NORMAL_ANNOTATION = "NormalAnnotation"; //@Author("John Doe", "") for instance

    public final String COMPILATION_UNIT = "CompilationUnit";

    public final String JAVA_DOC = "Javadoc";
    public final String TEXT_ELEMENT = "TextElement";
    public final String TAG_ELEMENT = "TagElement";
    public final String TAG_NAME = "TAG_NAME";
    public final String METHOD_REF = "MethodRef";
    public final String METHOD_REF_PARAMETER = "MethodRefParameter";
    public final String MEMBER_REF = "MemberRef";

    public final String SIMPLE_TYPE = "SimpleType";
    public final String TYPE_LITERAL = "TypeLiteral";
    public final String ARRAY_TYPE = "ArrayType";
    public final String PARAMETERIZED_TYPE = "ParameterizedType";
    public final String EXPRESSION_METHOD_REFERENCE = "ExpressionMethodReference";
    public final String PREFIX_EXPRESSION;
    public final String INITIALIZER;
    public final String QUALIFIED_NAME = "QualifiedName";
    public final String CLASS_INSTANCE_CREATION = "ClassInstanceCreation";

    public final String LINE_COMMENT;
    public final String BLOCK_COMMENT;

    public final String TYPE_INHERITANCE_KEYWORD = "TYPE_INHERITANCE_KEYWORD";
    public final String PERMITS_KEYWORD = "PERMITS_KEYWORD";
    public final String THROWS_KEYWORD = "THROWS_KEYWORD";


    //Python Specific
    public final String ARGUMENT_LIST = "argument_list";
    public final String CLASS_BLOCK;// = "block"; // Pouria: Might be merged with Block, I have no clue about python
    public final String CLASS_KEYWORD = "class";
    public final String TRY_KEYWORD = "try";
    public final String EXCEPT_KEYWORD = "except";
    public final String ATTRIBUTE_EXCEPTION = "attribute";
    public final String FINALLY_CLAUSE = "finally_clause";
    public final String FINALLY_KEYWORD = "finally";
    public final String MODULE = "module"; // This is the root of all trees in Python
    public final String DECORATED_METHOD = "decorated_definition";
    public final String IMPORT_FROM_STATEMENT = "import_from_statement";
    public final String FUTURE_IMPORT_STATEMENT = "future_import_statement";
    public final String RELATIVE_IMPORT = "relative_import";
    public final String FROM_KEYWORD = "from";
    public final String LINE_CONTINUATION = "line_continuation";
    //adjacent string literals, i.e., 'a' 'b' in Python and "a" "b" in C++, are a single string literal in the model
    public final String CONCATENATED_STRING = "concatenated_string";
    public final String FUTURE = "__future__";
    public final String RELATIVE_IMPORT_DOTTED_NAME = "dotted_name";
    public final String ELSE_IF = "elif_clause";
    public final String ELSE = "else_clause";
    public final String ELIF_KEYWORD = "elif";
    public final String ELSE_KEYWORD = "else";
    public final String WHILE_KEYWORD = "while";
    public final String DO_KEYWORD = "do";
    public final String IMPORT_KEYWORD = "import";
    public final String DECORATOR = "decorator";
    public final String PARAMETERS = "parameters";
    public final String DEFAULT_PARAMETER = "default_parameter";
    public final String PATTERN_LIST = "pattern_list";
    public final String DICTIONARY = "dictionary";
    public final String DICTIONARY_SPLAT_PATTERN = "dictionary_splat_pattern";
    public final String LIST_SPLAT_PATTERN = "list_splat_pattern";
    public final String AS_PATTERN = "as_pattern";
    public final String CALL = "call";
    public final String SUBSCRIPT = "subscript";
    public final String ARROW_PYTHON = "->";
    public final String TYPE = "type";
    public final String WITH_STATEMENT = "with_statement";
    public final String WITH_CLAUSE = "with_clause";
    public final String KEYWORD_SEPARATOR = "keyword_separator";
    public final String POSITIONAL_SEPARATOR = "positional_separator";
    public final String TYPED_DEFAULT_PARAMETER = "typed_default_parameter";
    public final String TYPED_PARAMETER = "typed_parameter";
    //the names of the receiver parameters of the Python methods
    public final String SELF = "self";
    public final String CLS = "cls";
    public final String KEYWORD_ARGUMENT = "keyword_argument";
    public final String KEYWORD_IDENTIFIER = "keyword_identifier";
    public final String TUPLE_PATTERN = "tuple_pattern";
    public final String TUPLE = "tuple";
    public final String TYPE_PARAMETER = "type_parameter";

    //Kotlin Specific
    public final String FUNCTION_BODY = "function_body";
    public final String SOURCE_FILE = "source_file"; // This is the root of all trees in Kotlin
    public final String TYPE_IDENTIFIER = "type_identifier";
    public final String FUNCTION_KEYWORD = "function_keyword";
    public final String CONSTRUCTOR_KEYWORD = "constructor_keyword";
    public final String FUNCTION_PARAMETERS = "function_value_parameters";
    public final String STATEMENTS = "statements"; // This is a node that wraps each leaf statement in Kotlin
    public final String FINALLY_BLOCK = "finally_block";
    public final String IMPORT_LIST = "import_list";
    public final String MODIFIERS = "modifiers"; // This is a node that wraps all modifiers
    private static final String MODIFIER_SUFFIX = "_modifier";
    public final String TYPE_PARAMETERS = "type_parameters";
    public final String INIT_KEYWORD = "initializer_keyword";
    public final String SECONDARY_CONSTRUCTOR = "secondary_constructor";
    public final String PRIMARY_CONSTRUCTOR = "primary_constructor";
    public final String DELEGATION_SPECIFIER = "delegation_specifier";
    public final String DELEGATE_KEYWORD = "delegate_keyword";
    public final String EXPLICIT_DELEGATION = "explicit_delegation";
    public final String AFFECTATION_OPERATOR = "affectation_operator";
    public final String COMPANION_OBJECT = "companion_object";
    public final String OBJECT_DECLARATION = "object_declaration";
    public final String ABSTRACT_CLASS_DECLARATION = "abstract_class_declaration";
    public final String OBJECT_LITERAL = "object_literal";
    public final String WHEN_ENTRY = "when_entry";
    public final String WHEN_CONDITION = "when_condition";
    public final String ARROW = "arrow";
    public final String WHEN_EXPRESSION = "when_expression";
    public final String WHEN_SUBJECT = "when_subject";
    public final String COLLECTION_ITERATED = "collection_iterated"; // in keyword in for loop
    public final String PARAMETER_MODIFIERS = "parameter_modifiers";
    public final String PARAMETER = "parameter";
    public final String GETTER = "getter";
    public final String SETTER = "setter";
    public final String PROPERTY_DECLARATION_KEYWORD = "property_declaration_keyword";
    public final String IMPORT_IDENTIFIER = "identifier";
    public final String CONTROL_STRUCTURE_BODY = "control_structure_body";
    public final String CLASS_PARAMETER = "class_parameter";
    public final String USER_TYPE = "user_type";
    public final String NULLABLE_TYPE = "nullable_type";
    public final String KOTLIN_POSTFIX_EXPRESSION = "postfix_expression";
    public final String NON_NULL_ASSERTION_OPERATOR = "non-null_assertion_operator";
    public final String ERROR = "ERROR";
    public final String ENUM_ENTRY = "enum_entry";
    public final String JUMP_EXPRESSION = "jump_expression";
    public final String JUMP_KEYWORD = "jump_keyword";
    public final String CALL_SUFFIX = "call_suffix";
    public final String NAVIGATION_EXPRESSION = "navigation_expression";
    public final String NAVIGATION_SUFFIX = "navigation_suffix";
    public final String CALLABLE_REFERENCE = "callable_reference";
    public final String INDEXING_EXPRESSION = "indexing_expression";
    public final String INDEXING_SUFFIX = "indexing_suffix";
    public final String INTEGER_LITERAL = "integer_literal";
    public final String FLOAT_LITERAL = "real_literal";
    public final String HEX_LITERAL = "hex_literal";
    //the Kotlin infix function call, i.e., b and 0x80
    public final String INFIX_FUNCTION_EXPRESSION = "infix_expression";
    public final String VARIABLE_DECLARATION = "variable_declaration";
    public final String CLASS_MODIFIER = "class_modifier";
    public final String AS_EXPRESSION = "as_expression";
    public final String ANNOTATED_LAMBDA = "annotated_lambda";
    public final String LAMBDA_LITERAL = "lambda_literal";
    public final String ARITHMETIC_OPERATOR = "arithmetic_operator";
    public final String LONG_LITERAL = "long_literal";
    public final String MULT_EXPRESSION = "multiplicative_expression";
    public final String DIRECTLY_ASSIGNABLE_EXPRESSION = "directly_assignable_expression";
    public final String LOGICAL_OPERATOR = "logical_operator";
    public final String COMPARISON_OPERATOR = "comparison_operator";
    public final String NOT_PREFIX_OPERATOR = "!";
    public final String DISJUNCTION_EXPRESSION = "disjunction_expression";
    public final String CONJUNCTION_EXPRESSION = "conjunction_expression";
    public final String EQUALITY_EXPRESSION = "equality_expression";
    public final String ADDITIVE_EXPRESSION = "additive_expression";
    public final String MULTIPLICATIVE_EXPRESSION = "multiplicative_expression";
    public final String COMPARISON_EXPRESSION = "comparison_expression";
    public final String CHECK_EXPRESSION = "check_expression";
    public final String COLLECTION_CONTAINS = "collection_contains";
    public final String COLLECTION_NOT_CONTAINS = "collection_not_contains";
    public final String INTERPOLATED_IDENTIFIER = "interpolated_identifier";
    public final String INTERPOLATED_EXPRESSION = "interpolated_expression";
    public final String AT = "at";
    public final String PACKAGE = "package";
    public final String TYPE_ARGUMENTS = "type_arguments";
    public final String TYPE_PROJECTION = "type_projection";
    public final String STRING_CONTENT = "string_content";
    public final String LAMBDA_PARAMETERS = "lambda_parameters";
    public final String VALUE_ARGUMENT = "value_argument";
    public final String BINDING_PATTERN_KIND = "binding_pattern_kind";

    //TypeScript specific
    public final String FOR_IN_STATEMENT = "for_in_statement";
    public final String STATEMENT_BLOCK;
    public final String OPENING_CURLY_BRACE = "{";
    public final String CLOSING_CURLY_BRACE = "}";
    public final String OPENING_SQUARE_BRACKET = "[";
    public final String CLOSING_SQUARE_BRACKET = "]";
    public final String OPENING_PARENTHESIS = "(";
    public final String CLOSING_PARENTHESIS = ")";
    public final String OF_KEYWORD = "of";
    public final String IN_KEYWORD = "in";
    public final String FOR_KEYWORD = "for";
    public final String IF_KEYWORD = "if";
    public final String TYPE_KEYWORD = "type";
    public final String INTERFACE_KEYWORD = "interface";
    public final String PARENTHESIZED_EXPRESSION;
    public final String LEXICAL_DECLARATION = "lexical_declaration";
    public final String SEMICOLON = ";";
    public final String COLON = ":";
    public final String CONST_KEYWORD = "const";
    public final String VAR_KEYWORD = "var";
    public final String ASYNC_KEYWORD = "async";
    public final String THROW_KEYWORD = "throw";
    public final String LET_KEYWORD = "let";
    public final String ARRAY_PATTERN = "array_pattern";
    public final String EXPORT_STATEMENT = "export_statement";
    public final String FUNCTION = "function";
    public final String FORMAL_PARAMETERS = "formal_parameters";
    public final String COMMA = ",";
    public final String DOT = ".";
    public final String TYPE_ANNOTATION = "type_annotation";
    public final String TYPE_PREDICATE_ANNOTATION = "type_predicate_annotation";
    public final String ASSERTS_ANNOTATION = "asserts_annotation";
    public final String CATCH_KEYWORD = "catch";
    public final String VARIABLE_DECLARATOR = "variable_declarator";
    public final String EXPORT_KEYWORD = "export";
    public final String ARROW_FUNCTION = "arrow_function";
    public final String ARROW_TOKEN = "=>";
    public final String SWITCH_KEYWORD = "switch";
    public final String CASE_KEYWORD = "case";
    public final String SWITCH_DEFAULT = "switch_default";
    public final String DEFAULT_KEYWORD = "default";
    public final String SWITCH_BODY = "switch_body";
    public final String TYPE_ALIAS_DECLARATION = "type_alias_declaration";
    public final String TYPE_ALIAS = "type_alias";
    public final String TYPE_ALIAS_STATEMENT = "type_alias_statement";
    public final String OBJECT_TYPE = "object_type";
    public final String PROPERTY_SIGNATURE = "property_signature";
    public final String PROPERTY_IDENTIFIER = "property_identifier";
    public final String COMPUTED_PROPERTY_NAME = "computed_property_name";
    public final String PRIVATE_PROPERTY_IDENTIFIER = "private_property_identifier";
    public final String INTERSECTION_TYPE = "intersection_type";
    public final String UNION_TYPE = "union_type";
    public final String GENERIC_TYPE = "generic_type";
    public final String REQUIRED_PARAMETER = "required_parameter";
    public final String OPTIONAL_PARAMETER = "optional_parameter";
    public final String ASSIGNMENT_PATTERN = "assignment_pattern";
    public final String OPENING_TAG = "<";
    public final String CLOSING_TAG = ">";
    public final String INTERFACE_DECLARATION;
    public final String INTERFACE_BODY = "interface_body";
    public final String CLASS_DECLARATION = "class_declaration";
    public final String CLASS_BODY = "class_body";
    public final String METHOD_DEFINITION = "method_definition";
    public final String ACCESSIBILITY_MODIFIER = "accessibility_modifier";
    public final String PUBLIC_FIELD_DEFINITION = "public_field_definition";
    public final String FIELD_DEFINITION = "field_definition";

    //the class fields of TypeScript (public_field_definition) and JavaScript (field_definition), i.e., static getA = () => this;
    public boolean isFieldDefinition(String treeType) {
        return treeType.equals(PUBLIC_FIELD_DEFINITION) || treeType.equals(FIELD_DEFINITION);
    }
    public final String OBJECT_PATTERN = "object_pattern";
    public final String REST_PATTERN = "rest_pattern";
    public final String JSX_ELEMENT = "jsx_element";
    public final String JSX_SELF_CLOSING_ELEMENT = "jsx_self_closing_element";
    public final String JSX_OPENING_ELEMENT = "jsx_opening_element";
    public final String JSX_CLOSING_ELEMENT = "jsx_closing_element";
    public final String JSX_ATTRIBUTE = "jsx_attribute";
    public final String JSX_EXPRESSION = "jsx_expression";
    public final String IMPLEMENTS_CLAUSE = "implements_clause";
    public final String IMPLEMENTS_KEYWORD = "implements";
    public final String CLASS_HERITAGE = "class_heritage";
    public final String NAMED_IMPORTS = "named_imports";
    public final String IMPORT_CLAUSE = "import_clause";
    public final String STRING = "string";
    public final String NAMESPACE_IMPORT = "namespace_import";
    public final String AS_KEYWORD = "as";
    public final String IMPORT_STAR = "*";
    public final String IMPORT_SPECIFIER = "import_specifier";
    public final String EXTENDS_TYPE_CLAUSE = "extends_type_clause";
    public final String EXTENDS_CLAUSE = "extends_clause";
    public final String EXTENDS_KEYWORD = "extends";
    public final String MEMBER_EXPRESSION = "member_expression";
    public final String METHOD_SIGNATURE = "method_signature";
    public final String ABSTRACT_METHOD_SIGNATURE = "abstract_method_signature";
    public final String CALL_SIGNATURE = "call_signature";
    public final String CONSTRUCT_SIGNATURE = "construct_signature";
    public final String FUNCTION_SIGNATURE = "function_signature";
    public final String OPTIONAL_KEYWORD = "?";
    public final String READONLY_KEYWORD = "readonly";
    public final String UNION = "|";
    public final String INTERSECTION = "&";
    public final String GET_KEYWORD = "get";
    public final String SET_KEYWORD = "set";
    public final String EXPORT_SPECIFIER = "export_specifier";
    public final String EXPORT_CLAUSE = "export_clause";
    public final String LABELED = "labeled_statement";
    public final String STATEMENT_IDENTIFIER = "statement_identifier";
    public final String LABEL = "label";
    public final String PROGRAM = "program"; // This is the root of all trees in TypeScript
    public final String ENUM_KEYWORD = "enum";
    public final String ENUM_BODY = "enum_body";
    public final String ENUM_ASSIGNMENT = "enum_assignment";
    public final String AMBIENT_DECLARATION = "ambient_declaration";
    public final String DECLARE_KEYWORD = "declare";
    public final String GLOBAL_KEYWORD = "global";
    public final String GENERATOR_FUNCTION_DECLARATION = "generator_function_declaration";
    public final String OBJECT = "object";
    public final String SHORTHAND_PROPERTY_IDENTIFIER = "shorthand_property_identifier";
    public final String PAIR = "pair";
    public final String FUNCTION_EXPRESSION = "function_expression";
    public final String GENERATOR_FUNCTION = "generator_function";
    public final String ASSIGNMENT_EXPRESSION = "assignment_expression";
    public final String UPDATE_EXPRESSION = "update_expression";
    public final String SPREAD_ELEMENT = "spread_element";
    public final String INTERNAL_MODULE = "internal_module";
    public final String INDEX_SIGNATURE = "index_signature";
    public final String IMPORT_ATTRIBUTE = "import_attribute";
    public final String ARRAY = "array";

    //C++ specific
    private static final String SPECIFIER_SUFFIX = "_specifier";
    private static final String DECLARATOR_SUFFIX = "_declarator";
    public final String VOID_LABEL = "void"; // the parameter of f(void)
    public final String TRANSLATION_UNIT = "translation_unit"; // This is the root of all trees in C++
    public final String COMPOUND_STATEMENT = "compound_statement";
    public final String NAMESPACE = "namespace";
    public final String NAMESPACE_IDENTIFIER = "namespace_identifier";
    public final String NESTED_NAMESPACE_SPECIFIER = "nested_namespace_specifier";
    public final String FUNCTION_DECLARATOR = "function_declarator";
    public final String POINTER_DECLARATOR = "pointer_declarator";
    public final String PARAMETER_LIST = "parameter_list";
    public final String PARAMETER_DECLARATION = "parameter_declaration";
    public final String FIELD_IDENTIFIER = "field_identifier";
    public final String QUALIFIED_IDENTIFIER = "qualified_identifier";
    public final String TYPE_QUALIFIER = "type_qualifier";
    public final String DECLARATION = "declaration";
    public final String DECLARATION_LIST = "declaration_list"; //when parent is a namespace
    public final String INIT_DECLARATOR = "init_declarator";
    public final String ARRAY_DECLARATOR = "array_declarator";
    public final String CONDITION_CLAUSE = "condition_clause";
    public final String PLACEHOLDER_TYPE_SPECIFIER = "placeholder_type_specifier";
    public final String STRUCTURED_BINDING_DECLARATOR = "structured_binding_declarator";
    public final String FOR_RANGE_LOOP = "for_range_loop";
    public final String STRUCT_SPECIFIER = "struct_specifier";
    public final String UNION_SPECIFIER;
    public final String STRUCT_KEYWORD = "struct";
    public final String UNION_KEYWORD = "union";
    public final String POINTER = "*";
    public final String ACCESS_SPECIFIER = "access_specifier";
    public final String TEMPLATE_DECLARATION = "template_declaration";
    public final String FIELD_INITIALIZER_LIST = "field_initializer_list";
    public final String INITIALIZER_LIST = "initializer_list";
    public final String FIELD_INITIALIZER = "field_initializer";
    public final String REFERENCE_DECLARATOR = "reference_declarator";
    public final String ABSTRACT_REFERENCE_DECLARATOR = "abstract_reference_declarator";
    public final String REFERENCE = "&";
    public final String TEMPLATE_KEYWORD = "template";
    public final String TEMPLATE_PARAMETER_LIST = "template_parameter_list";
    public final String REQUIRES_CLAUSE = "requires_clause";
    public final String CONCEPT_DEFINITION = "concept_definition";
    public final String EXPLICIT_FUNCTION_SPECIFIER = "explicit_function_specifier";
    public final String BASE_CLASS_CLAUSE = "base_class_clause";
    public final String DESTRUCTOR_NAME = "destructor_name";
    public final String BINARY_EXPRESSION = "binary_expression";
    public final String FIELD_EXPRESSION = "field_expression";
    public final String SUBSCRIPT_EXPRESSION = "subscript_expression";
    public final String ENUMERATOR = "enumerator";
    public final String ENUMERATOR_LIST = "enumerator_list";
    public final String ELLIPSIS = "...";
    public final String STORAGE_CLASS_SPECIFIER = "storage_class_specifier";
    public final String DEFAULT_METHOD_CLAUSE = "default_method_clause";
    public final String DELETE_METHOD_CLAUSE = "delete_method_clause";
    public final String PURE_VIRTUAL_CLAUSE = "pure_virtual_clause";
    public final String OPERATOR_NAME = "operator_name";
    public final String FRIEND_DECLARATION = "friend_declaration";
    public final String TRAILING_RETURN_TYPE = "trailing_return_type";
    public final String TEMPLATE_TYPE = "template_type";
    public final String TEMPLATE_FUNCTION = "template_function";
    public final String VIRTUAL_KEYWORD = "virtual";
    public final String VIRTUAL_SPECIFIER = "virtual_specifier";
    public final String NOEXCEPT = "noexcept";
    public final String OPERATOR_CAST = "operator_cast";
    public final String TEMPLATE_INSTANTIATION = "template_instantiation";
    public final String POINTER_EXPRESSION = "pointer_expression";
    public final String CONSTEXPR = "constexpr";
    public final String TYPE_DEFINITION = "type_definition";
    public final String TYPEDEF = "typedef";
    public final String DEPENDENT_TYPE = "dependent_type";
    public final String PARENTHESIZED_DECLARATOR = "parenthesized_declarator";
    public final String OPTIONAL_PARAMETER_DECLARATION = "optional_parameter_declaration";
    public final String AUTO = "auto";
    public final String REF_QUALIFIER = "ref_qualifier";
    public final String LAMBDA_CAPTURE_SPECIFIER = "lambda_capture_specifier";
    public final String ABSTRACT_FUNCTION_DECLARATOR = "abstract_function_declarator";
    public final String PREPROC_IFDEF = "preproc_ifdef";
    public final String PREPROC_ELIF = "preproc_elif";
    public final String PREPROC_ELSE = "preproc_else";
    public final String PREPROC_DEFINED = "preproc_defined";
    public final String PREPROC_CALL = "preproc_call";
    public final String PREPROC_DEF = "preproc_def";
    public final String PREPROC_FUNCTION_DEF = "preproc_function_def";
    public final String PREPROC_PARAMS = "preproc_params";
    public final String PREPROC_ARG = "preproc_arg";
    private static final String PREPROC_PREFIX = "preproc_";
    public final String CHAR_LITERAL = "char_literal";
    public final String RAW_STRING_LITERAL = "raw_string_literal";
    public final String ENDIF = "#endif";
    public final String ATTRIBUTE_DECLARATION = "attribute_declaration";
    public final String LINKAGE_SPECIFICATION = "linkage_specification";
    public final String EXTERN = "extern";
    public final String COMPOUND_LITERAL_EXPRESSION = "compound_literal_expression";

    //C# specific
    //the statements and their parts, i.e., foreach (var item in items), using (...), lock (...), catch (IOException ex)
    public final String FOREACH_STATEMENT = "foreach_statement";
    public final String FOREACH_KEYWORD = "foreach";
    //the await of await foreach (var item in items) and await using (var stream = Open())
    public final String AWAIT_KEYWORD = "await";
    public final String USING_STATEMENT = "using_statement";
    public final String USING_KEYWORD = "using";
    public final String LOCK_STATEMENT = "lock_statement";
    public final String LOCK_KEYWORD = "lock";
    public final String IMPLICIT_TYPE = "implicit_type";
    public final String CATCH_DECLARATION = "catch_declaration";
    public final String ARROW_EXPRESSION_CLAUSE = "arrow_expression_clause";
    public final String ATTRIBUTE_LIST = "attribute_list";
    public final String BASE_LIST = "base_list";
    //the declarations and their parts, i.e., partial in public partial class Cart, <T> in void F<T>(T x)
    public final String PARTIAL_KEYWORD = "partial";
    public final String TYPE_PARAMETER_LIST = "type_parameter_list";
    public final String DELEGATE = "delegate";
    //a struct, i.e., internal struct ResolverContractKey : IEquatable<ResolverContractKey> {...} of Newtonsoft.Json
    public final String STRUCT_DECLARATION;
    //a delegate, which the model has as an interface, i.e., public delegate void SerializationCallback(object o, StreamingContext context); of Newtonsoft.Json
    public final String DELEGATE_DECLARATION = "delegate_declaration";
    //a union, which the model has as a class, i.e., public union Shape(Circle, Square);
    public final String UNION_DECLARATION = "union_declaration";
    //the keyword of a record, i.e., record of internal sealed record SeederSettings(string? Password = null);
    public final String RECORD_KEYWORD = "record";
    //an indexer, which the model has as its accessors get_Item and set_Item, i.e., public string this[string name] { get => Get(name); set => Set(name, value); }
    public final String INDEXER_DECLARATION = "indexer_declaration";
    public final String ACCESSOR_LIST = "accessor_list";
    //the body of an enum and its members, i.e., { RGB, RGBA } of private enum IMAGETYPE { RGB, RGBA }
    public final String ENUM_MEMBER_DECLARATION_LIST = "enum_member_declaration_list";
    public final String ENUM_MEMBER_DECLARATION = "enum_member_declaration";
    public final String ACCESSOR_DECLARATION = "accessor_declaration";
    public final String BRACKETED_PARAMETER_LIST = "bracketed_parameter_list";
    public final String THIS_KEYWORD = "this";
    //a field-like event, i.e., public event EventHandler Changed;
    public final String EVENT_FIELD_DECLARATION = "event_field_declaration";
    public final String EVENT_KEYWORD = "event";
    //a C# 14 extension block, whose members are methods of the enclosing class, i.e., extension<T>(List<T> list) where T : class { public int Twice(int x) => x * list.Count; }
    public final String EXTENSION_DECLARATION = "extension_declaration";
    public final String EXTENSION_BODY = "extension_body";
    public final String EXTENSION_KEYWORD = "extension";
    public final String RECEIVER_PARAMETER = "receiver_parameter";
    public final String TYPE_PARAMETER_CONSTRAINTS_CLAUSE = "type_parameter_constraints_clause";
    public final String CSHARP_PROPERTY_DECLARATION = "property_declaration";
    public final String CSHARP_PARAMETER_LIST = "parameter_list";
    //the interface of an explicit interface implementation, i.e., IDisposable. of void IDisposable.Dispose() and IDictionary. of object IDictionary.this[object key]
    public final String EXPLICIT_INTERFACE_SPECIFIER = "explicit_interface_specifier";

    //Rust specific
    //the declarations, i.e., impl Display for Path { ... }, the variant Rect { w: f64 } of an enum, fn area(&self) -> f64; of a trait, and macro_rules! ready { ... }
    public final String IMPL_ITEM = "impl_item";
    public final String ENUM_VARIANT = "enum_variant";
    public final String RUST_FUNCTION_SIGNATURE = "function_signature_item";
    public final String MACRO_DEFINITION = "macro_definition";
    public final String MACRO_INVOCATION = "macro_invocation";
    //the bodies of the declarations, i.e., { ... } of an impl block, a trait, a struct and an enum, and ( ... ) of a tuple struct
    public final java.util.List<String> RUST_DECLARATION_BODIES = java.util.List.of("declaration_list", "field_declaration_list", "ordered_field_declaration_list", "enum_variant_list");
    //the names of a use, i.e., { Path, PathBuf } and path::{ Path, PathBuf } of use std::{ io, path::{ Path, PathBuf } };
    public final String USE_LIST = "use_list";
    public final String SCOPED_USE_LIST = "scoped_use_list";
    //the parts of a function, i.e., async unsafe, &mut self and where T: Debug
    public final String FUNCTION_MODIFIERS = "function_modifiers";
    public final String SELF_PARAMETER = "self_parameter";
    public final String WHERE_CLAUSE = "where_clause";
    public final String TRAIT_BOUNDS = "trait_bounds";
    //the attributes, i.e., #[cfg(unix)], with cfg(unix) as the attribute and (unix) as its token tree, which is also the arguments of a macro call
    public final String ATTRIBUTE_ITEM = "attribute_item";
    public final String RUST_ATTRIBUTE = "attribute";
    public final String TOKEN_TREE = "token_tree";
    //the arms of a match, and the pattern of an arm with its guard, i.e., Some(x) if x > 0
    public final String MATCH_BLOCK = "match_block";
    public final String MATCH_PATTERN = "match_pattern";
    //an expression followed by ?, i.e., match x { ... }?
    public final String TRY_EXPRESSION = "try_expression";
    //the block of unsafe { free(p) }
    public final String UNSAFE_BLOCK = "unsafe_block";
    //the closure |x| x + 1 and its parameters |x|
    public final String CLOSURE_EXPRESSION = "closure_expression";
    public final String CLOSURE_PARAMETERS = "closure_parameters";
}
