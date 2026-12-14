// Generated from CSharpParser.g4 by ANTLR 4.13.2
package extension.base.lang.csharp;
import org.antlr.v4.runtime.atn.*;
import org.antlr.v4.runtime.dfa.DFA;
import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.misc.*;
import org.antlr.v4.runtime.tree.*;
import java.util.List;
import java.util.Iterator;
import java.util.ArrayList;

@SuppressWarnings({"all", "warnings", "unchecked", "unused", "cast", "CheckReturnValue", "this-escape"})
public class CSharpParser extends CSharpParserBase {
	static { RuntimeMetaData.checkVersion("4.13.2", RuntimeMetaData.VERSION); }

	protected static final DFA[] _decisionToDFA;
	protected static final PredictionContextCache _sharedContextCache =
		new PredictionContextCache();
	public static final int
		INTERPOLATED_TEXT=1, INTERPOLATION_OPEN=2, INTERPOLATION_CLOSE=3, INTERPOLATION_FORMAT=4, 
		INTERPOLATED_STRING_END=5, BYTE_ORDER_MARK=6, SINGLE_LINE_DOC_COMMENT=7, 
		EMPTY_DELIMITED_DOC_COMMENT=8, DELIMITED_DOC_COMMENT=9, SINGLE_LINE_COMMENT=10, 
		DELIMITED_COMMENT=11, WHITESPACES=12, FILE_DIRECTIVE=13, SHARP=14, ABSTRACT=15, 
		ADD=16, ALIAS=17, ARGLIST=18, AS=19, ASCENDING=20, ASYNC=21, AWAIT=22, 
		BASE=23, BOOL=24, BREAK=25, BY=26, BYTE=27, CASE=28, CATCH=29, CHAR=30, 
		CHECKED=31, CLASS=32, CONST=33, CONTINUE=34, DECIMAL=35, DEFAULT=36, DELEGATE=37, 
		DESCENDING=38, DO=39, DOUBLE=40, DYNAMIC=41, ELSE=42, ENUM=43, EQUALS=44, 
		EVENT=45, EXPLICIT=46, EXTERN=47, FALSE=48, FINALLY=49, FIXED=50, FLOAT=51, 
		FOR=52, FOREACH=53, FROM=54, GET=55, GOTO=56, GROUP=57, IF=58, IMPLICIT=59, 
		IN=60, INT=61, INTERFACE=62, INTERNAL=63, INTO=64, IS=65, JOIN=66, LET=67, 
		LOCK=68, LONG=69, NAMEOF=70, NAMESPACE=71, NEW=72, NULL_=73, OBJECT=74, 
		ON=75, OPERATOR=76, ORDERBY=77, OUT=78, OVERRIDE=79, PARAMS=80, PARTIAL=81, 
		PRIVATE=82, PROTECTED=83, PUBLIC=84, READONLY=85, REF=86, REMOVE=87, RETURN=88, 
		SBYTE=89, SEALED=90, SELECT=91, SET=92, SHORT=93, SIZEOF=94, STACKALLOC=95, 
		STATIC=96, STRING=97, STRUCT=98, SWITCH=99, THIS=100, THROW=101, TRUE=102, 
		TRY=103, TYPEOF=104, UINT=105, ULONG=106, UNCHECKED=107, UNMANAGED=108, 
		UNSAFE=109, USHORT=110, USING=111, VAR=112, VIRTUAL=113, VOID=114, VOLATILE=115, 
		WHEN=116, WHERE=117, WHILE=118, YIELD=119, ALLOWS=120, AND=121, CLOSED=122, 
		EXTENSION=123, FIELD=124, FILE=125, GLOBAL=126, INIT=127, MANAGED=128, 
		NOT=129, NOTNULL=130, OR=131, RECORD=132, REQUIRED=133, SCOPED=134, UNION=135, 
		WITH=136, IDENTIFIER=137, LITERAL_ACCESS=138, INTEGER_LITERAL=139, HEX_INTEGER_LITERAL=140, 
		BIN_INTEGER_LITERAL=141, REAL_LITERAL=142, CHARACTER_LITERAL=143, REGULAR_STRING=144, 
		VERBATIUM_STRING=145, RAW_STRING=146, INTERPOLATED_STRING_START=147, OPEN_BRACE=148, 
		CLOSE_BRACE=149, OPEN_BRACKET=150, CLOSE_BRACKET=151, OPEN_PARENS=152, 
		CLOSE_PARENS=153, DOT=154, COMMA=155, COLON=156, SEMICOLON=157, PLUS=158, 
		MINUS=159, STAR=160, DIV=161, PERCENT=162, AMP=163, BITWISE_OR=164, CARET=165, 
		BANG=166, TILDE=167, ASSIGNMENT=168, LT=169, GT=170, INTERR=171, DOUBLE_COLON=172, 
		OP_COALESCING=173, OP_INC=174, OP_DEC=175, OP_AND=176, OP_OR=177, OP_PTR=178, 
		OP_EQ=179, OP_NE=180, OP_LE=181, OP_GE=182, OP_ADD_ASSIGNMENT=183, OP_SUB_ASSIGNMENT=184, 
		OP_MULT_ASSIGNMENT=185, OP_DIV_ASSIGNMENT=186, OP_MOD_ASSIGNMENT=187, 
		OP_AND_ASSIGNMENT=188, OP_OR_ASSIGNMENT=189, OP_XOR_ASSIGNMENT=190, OP_LEFT_SHIFT=191, 
		OP_LEFT_SHIFT_ASSIGNMENT=192, OP_COALESCING_ASSIGNMENT=193, OP_RANGE=194, 
		SKIPPED_SECTION=195, DIRECTIVE_WHITESPACES=196, DIGITS=197, DEFINE=198, 
		UNDEF=199, ELIF=200, ENDIF=201, LINE=202, ERROR=203, WARNING=204, REGION=205, 
		ENDREGION=206, PRAGMA=207, NULLABLE=208, DIRECTIVE_HIDDEN=209, CONDITIONAL_SYMBOL=210, 
		DIRECTIVE_NEW_LINE=211, TEXT=212;
	public static final int
		RULE_compilation_unit = 0, RULE_global_statement = 1, RULE_namespace_or_type_name = 2, 
		RULE_type_ = 3, RULE_base_type = 4, RULE_function_pointer_type = 5, RULE_function_pointer_parameter = 6, 
		RULE_tuple_type = 7, RULE_tuple_element = 8, RULE_simple_type = 9, RULE_numeric_type = 10, 
		RULE_integral_type = 11, RULE_floating_point_type = 12, RULE_class_type = 13, 
		RULE_type_argument_list = 14, RULE_argument_list = 15, RULE_argument = 16, 
		RULE_tuple_element_expression = 17, RULE_expression = 18, RULE_non_assignment_expression = 19, 
		RULE_assignment_operator = 20, RULE_conditional_expression = 21, RULE_null_coalescing_expression = 22, 
		RULE_as_type = 23, RULE_shift_expression = 24, RULE_switch_expression_arm = 25, 
		RULE_switch_expression_arm_guard = 26, RULE_unary_expression = 27, RULE_cast_expression = 28, 
		RULE_primary_expression = 29, RULE_primary_expression_start = 30, RULE_collection_element = 31, 
		RULE_throwable_expression = 32, RULE_throw_expression = 33, RULE_member_access = 34, 
		RULE_bracket_expression = 35, RULE_indexer_argument = 36, RULE_predefined_type = 37, 
		RULE_expression_list = 38, RULE_object_or_collection_initializer = 39, 
		RULE_object_initializer = 40, RULE_member_initializer_list = 41, RULE_member_initializer = 42, 
		RULE_initializer_value = 43, RULE_collection_initializer = 44, RULE_element_initializer = 45, 
		RULE_anonymous_object_initializer = 46, RULE_member_declarator_list = 47, 
		RULE_member_declarator = 48, RULE_unbound_type_name = 49, RULE_generic_dimension_specifier = 50, 
		RULE_lambda_expression = 51, RULE_anonymous_function_signature = 52, RULE_lambda_return_type = 53, 
		RULE_explicit_anonymous_function_parameter_list = 54, RULE_explicit_anonymous_function_parameter = 55, 
		RULE_implicit_anonymous_function_parameter_list = 56, RULE_implicit_anonymous_function_parameter = 57, 
		RULE_anonymous_function_body = 58, RULE_query_expression = 59, RULE_from_clause = 60, 
		RULE_query_body = 61, RULE_query_body_clause = 62, RULE_let_clause = 63, 
		RULE_where_clause = 64, RULE_combined_join_clause = 65, RULE_orderby_clause = 66, 
		RULE_ordering = 67, RULE_select_or_group_clause = 68, RULE_query_continuation = 69, 
		RULE_statement = 70, RULE_declarationStatement = 71, RULE_local_function_declaration = 72, 
		RULE_local_function_header = 73, RULE_local_function_modifiers = 74, RULE_local_function_body = 75, 
		RULE_labeled_Statement = 76, RULE_embedded_statement = 77, RULE_simple_embedded_statement = 78, 
		RULE_switch_governing_expression = 79, RULE_foreach_variable = 80, RULE_foreach_deconstruction = 81, 
		RULE_block = 82, RULE_local_variable_declaration = 83, RULE_local_variable_type = 84, 
		RULE_local_variable_declarator = 85, RULE_local_variable_initializer = 86, 
		RULE_local_constant_declaration = 87, RULE_if_body = 88, RULE_switch_section = 89, 
		RULE_switch_label = 90, RULE_case_guard = 91, RULE_pattern = 92, RULE_pattern_and = 93, 
		RULE_pattern_not = 94, RULE_switch_pattern = 95, RULE_switch_pattern_and = 96, 
		RULE_switch_pattern_not = 97, RULE_primary_pattern = 98, RULE_recursive_pattern_clauses = 99, 
		RULE_positional_pattern_clause = 100, RULE_property_pattern_clause = 101, 
		RULE_subpattern = 102, RULE_list_pattern_element = 103, RULE_pattern_designation = 104, 
		RULE_variable_designation = 105, RULE_parenthesized_variable_designation = 106, 
		RULE_simple_designation = 107, RULE_statement_list = 108, RULE_for_initializer = 109, 
		RULE_for_iterator = 110, RULE_catch_clauses = 111, RULE_specific_catch_clause = 112, 
		RULE_general_catch_clause = 113, RULE_exception_filter = 114, RULE_finally_clause = 115, 
		RULE_resource_acquisition = 116, RULE_namespace_declaration = 117, RULE_file_scoped_namespace_declaration = 118, 
		RULE_qualified_identifier = 119, RULE_namespace_body = 120, RULE_extern_alias_directives = 121, 
		RULE_extern_alias_directive = 122, RULE_using_directives = 123, RULE_using_directive = 124, 
		RULE_namespace_member_declarations = 125, RULE_namespace_member_declaration = 126, 
		RULE_type_declaration = 127, RULE_qualified_alias_member = 128, RULE_type_parameter_list = 129, 
		RULE_type_parameter = 130, RULE_class_base = 131, RULE_argument_list_parens = 132, 
		RULE_interface_type_list = 133, RULE_type_parameter_constraints_clauses = 134, 
		RULE_type_parameter_constraints_clause = 135, RULE_type_parameter_constraints = 136, 
		RULE_type_parameter_constraint = 137, RULE_primary_constraint = 138, RULE_secondary_constraints = 139, 
		RULE_constructor_constraint = 140, RULE_class_body = 141, RULE_class_member_declarations = 142, 
		RULE_class_member_declaration = 143, RULE_all_member_modifiers = 144, 
		RULE_all_member_modifier = 145, RULE_common_member_declaration = 146, 
		RULE_typed_member_declaration = 147, RULE_constant_declarators = 148, 
		RULE_constant_declarator = 149, RULE_variable_declarators = 150, RULE_variable_declarator = 151, 
		RULE_variable_initializer = 152, RULE_return_type = 153, RULE_member_name = 154, 
		RULE_method_body = 155, RULE_formal_parameter_list = 156, RULE_fixed_parameters = 157, 
		RULE_fixed_parameter = 158, RULE_parameter_modifier = 159, RULE_parameter_array = 160, 
		RULE_accessor_declarations = 161, RULE_get_accessor_declaration = 162, 
		RULE_set_accessor_declaration = 163, RULE_accessor_modifier = 164, RULE_accessor_body = 165, 
		RULE_event_accessor_declarations = 166, RULE_event_accessor_body = 167, 
		RULE_add_accessor_declaration = 168, RULE_remove_accessor_declaration = 169, 
		RULE_overloadable_operator = 170, RULE_conversion_operator_declarator = 171, 
		RULE_constructor_initializer = 172, RULE_body = 173, RULE_struct_interfaces = 174, 
		RULE_struct_body = 175, RULE_struct_member_declaration = 176, RULE_array_type = 177, 
		RULE_rank_specifier = 178, RULE_array_initializer = 179, RULE_variant_type_parameter_list = 180, 
		RULE_variant_type_parameter = 181, RULE_variance_annotation = 182, RULE_interface_base = 183, 
		RULE_interface_body = 184, RULE_interface_member_declaration = 185, RULE_interface_accessors = 186, 
		RULE_enum_base = 187, RULE_enum_body = 188, RULE_enum_member_declaration = 189, 
		RULE_global_attribute_section = 190, RULE_global_attribute_target = 191, 
		RULE_attributes = 192, RULE_attribute_section = 193, RULE_attribute_target = 194, 
		RULE_attribute_list = 195, RULE_attribute = 196, RULE_attribute_argument = 197, 
		RULE_pointer_type = 198, RULE_fixed_pointer_declarators = 199, RULE_fixed_pointer_declarator = 200, 
		RULE_fixed_pointer_initializer = 201, RULE_fixed_size_buffer_declarator = 202, 
		RULE_stackalloc_initializer = 203, RULE_right_arrow = 204, RULE_right_shift = 205, 
		RULE_right_shift_assignment = 206, RULE_unsigned_right_shift = 207, RULE_unsigned_right_shift_assignment = 208, 
		RULE_literal = 209, RULE_boolean_literal = 210, RULE_string_literal = 211, 
		RULE_interpolated_string = 212, RULE_interpolation = 213, RULE_keyword = 214, 
		RULE_class_definition = 215, RULE_union_definition = 216, RULE_record_definition = 217, 
		RULE_parameter_list = 218, RULE_extension_definition = 219, RULE_struct_definition = 220, 
		RULE_interface_definition = 221, RULE_enum_definition = 222, RULE_delegate_definition = 223, 
		RULE_event_declaration = 224, RULE_field_declaration = 225, RULE_property_declaration = 226, 
		RULE_constant_declaration = 227, RULE_indexer_declaration = 228, RULE_destructor_definition = 229, 
		RULE_constructor_declaration = 230, RULE_method_declaration = 231, RULE_method_member_name = 232, 
		RULE_operator_declaration = 233, RULE_arg_declaration = 234, RULE_method_invocation = 235, 
		RULE_object_creation_expression = 236, RULE_identifier = 237;
	private static String[] makeRuleNames() {
		return new String[] {
			"compilation_unit", "global_statement", "namespace_or_type_name", "type_", 
			"base_type", "function_pointer_type", "function_pointer_parameter", "tuple_type", 
			"tuple_element", "simple_type", "numeric_type", "integral_type", "floating_point_type", 
			"class_type", "type_argument_list", "argument_list", "argument", "tuple_element_expression", 
			"expression", "non_assignment_expression", "assignment_operator", "conditional_expression", 
			"null_coalescing_expression", "as_type", "shift_expression", "switch_expression_arm", 
			"switch_expression_arm_guard", "unary_expression", "cast_expression", 
			"primary_expression", "primary_expression_start", "collection_element", 
			"throwable_expression", "throw_expression", "member_access", "bracket_expression", 
			"indexer_argument", "predefined_type", "expression_list", "object_or_collection_initializer", 
			"object_initializer", "member_initializer_list", "member_initializer", 
			"initializer_value", "collection_initializer", "element_initializer", 
			"anonymous_object_initializer", "member_declarator_list", "member_declarator", 
			"unbound_type_name", "generic_dimension_specifier", "lambda_expression", 
			"anonymous_function_signature", "lambda_return_type", "explicit_anonymous_function_parameter_list", 
			"explicit_anonymous_function_parameter", "implicit_anonymous_function_parameter_list", 
			"implicit_anonymous_function_parameter", "anonymous_function_body", "query_expression", 
			"from_clause", "query_body", "query_body_clause", "let_clause", "where_clause", 
			"combined_join_clause", "orderby_clause", "ordering", "select_or_group_clause", 
			"query_continuation", "statement", "declarationStatement", "local_function_declaration", 
			"local_function_header", "local_function_modifiers", "local_function_body", 
			"labeled_Statement", "embedded_statement", "simple_embedded_statement", 
			"switch_governing_expression", "foreach_variable", "foreach_deconstruction", 
			"block", "local_variable_declaration", "local_variable_type", "local_variable_declarator", 
			"local_variable_initializer", "local_constant_declaration", "if_body", 
			"switch_section", "switch_label", "case_guard", "pattern", "pattern_and", 
			"pattern_not", "switch_pattern", "switch_pattern_and", "switch_pattern_not", 
			"primary_pattern", "recursive_pattern_clauses", "positional_pattern_clause", 
			"property_pattern_clause", "subpattern", "list_pattern_element", "pattern_designation", 
			"variable_designation", "parenthesized_variable_designation", "simple_designation", 
			"statement_list", "for_initializer", "for_iterator", "catch_clauses", 
			"specific_catch_clause", "general_catch_clause", "exception_filter", 
			"finally_clause", "resource_acquisition", "namespace_declaration", "file_scoped_namespace_declaration", 
			"qualified_identifier", "namespace_body", "extern_alias_directives", 
			"extern_alias_directive", "using_directives", "using_directive", "namespace_member_declarations", 
			"namespace_member_declaration", "type_declaration", "qualified_alias_member", 
			"type_parameter_list", "type_parameter", "class_base", "argument_list_parens", 
			"interface_type_list", "type_parameter_constraints_clauses", "type_parameter_constraints_clause", 
			"type_parameter_constraints", "type_parameter_constraint", "primary_constraint", 
			"secondary_constraints", "constructor_constraint", "class_body", "class_member_declarations", 
			"class_member_declaration", "all_member_modifiers", "all_member_modifier", 
			"common_member_declaration", "typed_member_declaration", "constant_declarators", 
			"constant_declarator", "variable_declarators", "variable_declarator", 
			"variable_initializer", "return_type", "member_name", "method_body", 
			"formal_parameter_list", "fixed_parameters", "fixed_parameter", "parameter_modifier", 
			"parameter_array", "accessor_declarations", "get_accessor_declaration", 
			"set_accessor_declaration", "accessor_modifier", "accessor_body", "event_accessor_declarations", 
			"event_accessor_body", "add_accessor_declaration", "remove_accessor_declaration", 
			"overloadable_operator", "conversion_operator_declarator", "constructor_initializer", 
			"body", "struct_interfaces", "struct_body", "struct_member_declaration", 
			"array_type", "rank_specifier", "array_initializer", "variant_type_parameter_list", 
			"variant_type_parameter", "variance_annotation", "interface_base", "interface_body", 
			"interface_member_declaration", "interface_accessors", "enum_base", "enum_body", 
			"enum_member_declaration", "global_attribute_section", "global_attribute_target", 
			"attributes", "attribute_section", "attribute_target", "attribute_list", 
			"attribute", "attribute_argument", "pointer_type", "fixed_pointer_declarators", 
			"fixed_pointer_declarator", "fixed_pointer_initializer", "fixed_size_buffer_declarator", 
			"stackalloc_initializer", "right_arrow", "right_shift", "right_shift_assignment", 
			"unsigned_right_shift", "unsigned_right_shift_assignment", "literal", 
			"boolean_literal", "string_literal", "interpolated_string", "interpolation", 
			"keyword", "class_definition", "union_definition", "record_definition", 
			"parameter_list", "extension_definition", "struct_definition", "interface_definition", 
			"enum_definition", "delegate_definition", "event_declaration", "field_declaration", 
			"property_declaration", "constant_declaration", "indexer_declaration", 
			"destructor_definition", "constructor_declaration", "method_declaration", 
			"method_member_name", "operator_declaration", "arg_declaration", "method_invocation", 
			"object_creation_expression", "identifier"
		};
	}
	public static final String[] ruleNames = makeRuleNames();

	private static String[] makeLiteralNames() {
		return new String[] {
			null, null, null, null, null, null, "'\\u00EF\\u00BB\\u00BF'", null, 
			"'/***/'", null, null, null, null, null, "'#'", "'abstract'", "'add'", 
			"'alias'", "'__arglist'", "'as'", "'ascending'", "'async'", "'await'", 
			"'base'", "'bool'", "'break'", "'by'", "'byte'", "'case'", "'catch'", 
			"'char'", "'checked'", "'class'", "'const'", "'continue'", "'decimal'", 
			"'default'", "'delegate'", "'descending'", "'do'", "'double'", "'dynamic'", 
			"'else'", "'enum'", "'equals'", "'event'", "'explicit'", "'extern'", 
			"'false'", "'finally'", "'fixed'", "'float'", "'for'", "'foreach'", "'from'", 
			"'get'", "'goto'", "'group'", "'if'", "'implicit'", "'in'", "'int'", 
			"'interface'", "'internal'", "'into'", "'is'", "'join'", "'let'", "'lock'", 
			"'long'", "'nameof'", "'namespace'", "'new'", "'null'", "'object'", "'on'", 
			"'operator'", "'orderby'", "'out'", "'override'", "'params'", "'partial'", 
			"'private'", "'protected'", "'public'", "'readonly'", "'ref'", "'remove'", 
			"'return'", "'sbyte'", "'sealed'", "'select'", "'set'", "'short'", "'sizeof'", 
			"'stackalloc'", "'static'", "'string'", "'struct'", "'switch'", "'this'", 
			"'throw'", "'true'", "'try'", "'typeof'", "'uint'", "'ulong'", "'unchecked'", 
			"'unmanaged'", "'unsafe'", "'ushort'", "'using'", "'var'", "'virtual'", 
			"'void'", "'volatile'", "'when'", "'where'", "'while'", "'yield'", "'allows'", 
			"'and'", "'closed'", "'extension'", "'field'", "'file'", "'global'", 
			"'init'", "'managed'", "'not'", "'notnull'", "'or'", "'record'", "'required'", 
			"'scoped'", "'union'", "'with'", null, null, null, null, null, null, 
			null, null, null, null, null, "'{'", "'}'", "'['", "']'", "'('", "')'", 
			"'.'", "','", "':'", "';'", "'+'", "'-'", "'*'", "'/'", "'%'", "'&'", 
			"'|'", "'^'", "'!'", "'~'", "'='", "'<'", "'>'", "'?'", "'::'", "'??'", 
			"'++'", "'--'", "'&&'", "'||'", "'->'", "'=='", "'!='", "'<='", "'>='", 
			"'+='", "'-='", "'*='", "'/='", "'%='", "'&='", "'|='", "'^='", "'<<'", 
			"'<<='", "'??='", "'..'", "'\\u0000'", null, null, "'define'", "'undef'", 
			"'elif'", "'endif'", "'line'", null, null, null, null, null, null, "'hidden'"
		};
	}
	private static final String[] _LITERAL_NAMES = makeLiteralNames();
	private static String[] makeSymbolicNames() {
		return new String[] {
			null, "INTERPOLATED_TEXT", "INTERPOLATION_OPEN", "INTERPOLATION_CLOSE", 
			"INTERPOLATION_FORMAT", "INTERPOLATED_STRING_END", "BYTE_ORDER_MARK", 
			"SINGLE_LINE_DOC_COMMENT", "EMPTY_DELIMITED_DOC_COMMENT", "DELIMITED_DOC_COMMENT", 
			"SINGLE_LINE_COMMENT", "DELIMITED_COMMENT", "WHITESPACES", "FILE_DIRECTIVE", 
			"SHARP", "ABSTRACT", "ADD", "ALIAS", "ARGLIST", "AS", "ASCENDING", "ASYNC", 
			"AWAIT", "BASE", "BOOL", "BREAK", "BY", "BYTE", "CASE", "CATCH", "CHAR", 
			"CHECKED", "CLASS", "CONST", "CONTINUE", "DECIMAL", "DEFAULT", "DELEGATE", 
			"DESCENDING", "DO", "DOUBLE", "DYNAMIC", "ELSE", "ENUM", "EQUALS", "EVENT", 
			"EXPLICIT", "EXTERN", "FALSE", "FINALLY", "FIXED", "FLOAT", "FOR", "FOREACH", 
			"FROM", "GET", "GOTO", "GROUP", "IF", "IMPLICIT", "IN", "INT", "INTERFACE", 
			"INTERNAL", "INTO", "IS", "JOIN", "LET", "LOCK", "LONG", "NAMEOF", "NAMESPACE", 
			"NEW", "NULL_", "OBJECT", "ON", "OPERATOR", "ORDERBY", "OUT", "OVERRIDE", 
			"PARAMS", "PARTIAL", "PRIVATE", "PROTECTED", "PUBLIC", "READONLY", "REF", 
			"REMOVE", "RETURN", "SBYTE", "SEALED", "SELECT", "SET", "SHORT", "SIZEOF", 
			"STACKALLOC", "STATIC", "STRING", "STRUCT", "SWITCH", "THIS", "THROW", 
			"TRUE", "TRY", "TYPEOF", "UINT", "ULONG", "UNCHECKED", "UNMANAGED", "UNSAFE", 
			"USHORT", "USING", "VAR", "VIRTUAL", "VOID", "VOLATILE", "WHEN", "WHERE", 
			"WHILE", "YIELD", "ALLOWS", "AND", "CLOSED", "EXTENSION", "FIELD", "FILE", 
			"GLOBAL", "INIT", "MANAGED", "NOT", "NOTNULL", "OR", "RECORD", "REQUIRED", 
			"SCOPED", "UNION", "WITH", "IDENTIFIER", "LITERAL_ACCESS", "INTEGER_LITERAL", 
			"HEX_INTEGER_LITERAL", "BIN_INTEGER_LITERAL", "REAL_LITERAL", "CHARACTER_LITERAL", 
			"REGULAR_STRING", "VERBATIUM_STRING", "RAW_STRING", "INTERPOLATED_STRING_START", 
			"OPEN_BRACE", "CLOSE_BRACE", "OPEN_BRACKET", "CLOSE_BRACKET", "OPEN_PARENS", 
			"CLOSE_PARENS", "DOT", "COMMA", "COLON", "SEMICOLON", "PLUS", "MINUS", 
			"STAR", "DIV", "PERCENT", "AMP", "BITWISE_OR", "CARET", "BANG", "TILDE", 
			"ASSIGNMENT", "LT", "GT", "INTERR", "DOUBLE_COLON", "OP_COALESCING", 
			"OP_INC", "OP_DEC", "OP_AND", "OP_OR", "OP_PTR", "OP_EQ", "OP_NE", "OP_LE", 
			"OP_GE", "OP_ADD_ASSIGNMENT", "OP_SUB_ASSIGNMENT", "OP_MULT_ASSIGNMENT", 
			"OP_DIV_ASSIGNMENT", "OP_MOD_ASSIGNMENT", "OP_AND_ASSIGNMENT", "OP_OR_ASSIGNMENT", 
			"OP_XOR_ASSIGNMENT", "OP_LEFT_SHIFT", "OP_LEFT_SHIFT_ASSIGNMENT", "OP_COALESCING_ASSIGNMENT", 
			"OP_RANGE", "SKIPPED_SECTION", "DIRECTIVE_WHITESPACES", "DIGITS", "DEFINE", 
			"UNDEF", "ELIF", "ENDIF", "LINE", "ERROR", "WARNING", "REGION", "ENDREGION", 
			"PRAGMA", "NULLABLE", "DIRECTIVE_HIDDEN", "CONDITIONAL_SYMBOL", "DIRECTIVE_NEW_LINE", 
			"TEXT"
		};
	}
	private static final String[] _SYMBOLIC_NAMES = makeSymbolicNames();
	public static final Vocabulary VOCABULARY = new VocabularyImpl(_LITERAL_NAMES, _SYMBOLIC_NAMES);

	/**
	 * @deprecated Use {@link #VOCABULARY} instead.
	 */
	@Deprecated
	public static final String[] tokenNames;
	static {
		tokenNames = new String[_SYMBOLIC_NAMES.length];
		for (int i = 0; i < tokenNames.length; i++) {
			tokenNames[i] = VOCABULARY.getLiteralName(i);
			if (tokenNames[i] == null) {
				tokenNames[i] = VOCABULARY.getSymbolicName(i);
			}

			if (tokenNames[i] == null) {
				tokenNames[i] = "<INVALID>";
			}
		}
	}

	@Override
	@Deprecated
	public String[] getTokenNames() {
		return tokenNames;
	}

	@Override

	public Vocabulary getVocabulary() {
		return VOCABULARY;
	}

	@Override
	public String getGrammarFileName() { return "CSharpParser.g4"; }

	@Override
	public String[] getRuleNames() { return ruleNames; }

	@Override
	public String getSerializedATN() { return _serializedATN; }

	@Override
	public ATN getATN() { return _ATN; }

	public CSharpParser(TokenStream input) {
		super(input);
		_interp = new ParserATNSimulator(this,_ATN,_decisionToDFA,_sharedContextCache);
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Compilation_unitContext extends ParserRuleContext {
		public TerminalNode EOF() { return getToken(CSharpParser.EOF, 0); }
		public TerminalNode BYTE_ORDER_MARK() { return getToken(CSharpParser.BYTE_ORDER_MARK, 0); }
		public Extern_alias_directivesContext extern_alias_directives() {
			return getRuleContext(Extern_alias_directivesContext.class,0);
		}
		public Using_directivesContext using_directives() {
			return getRuleContext(Using_directivesContext.class,0);
		}
		public List<Global_attribute_sectionContext> global_attribute_section() {
			return getRuleContexts(Global_attribute_sectionContext.class);
		}
		public Global_attribute_sectionContext global_attribute_section(int i) {
			return getRuleContext(Global_attribute_sectionContext.class,i);
		}
		public List<Global_statementContext> global_statement() {
			return getRuleContexts(Global_statementContext.class);
		}
		public Global_statementContext global_statement(int i) {
			return getRuleContext(Global_statementContext.class,i);
		}
		public File_scoped_namespace_declarationContext file_scoped_namespace_declaration() {
			return getRuleContext(File_scoped_namespace_declarationContext.class,0);
		}
		public Namespace_member_declarationsContext namespace_member_declarations() {
			return getRuleContext(Namespace_member_declarationsContext.class,0);
		}
		public Compilation_unitContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_compilation_unit; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCompilation_unit(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCompilation_unit(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCompilation_unit(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Compilation_unitContext compilation_unit() throws RecognitionException {
		Compilation_unitContext _localctx = new Compilation_unitContext(_ctx, getState());
		enterRule(_localctx, 0, RULE_compilation_unit);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(477);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,0,_ctx) ) {
			case 1:
				{
				setState(476);
				match(BYTE_ORDER_MARK);
				}
				break;
			}
			setState(480);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,1,_ctx) ) {
			case 1:
				{
				setState(479);
				extern_alias_directives();
				}
				break;
			}
			setState(483);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,2,_ctx) ) {
			case 1:
				{
				setState(482);
				using_directives();
				}
				break;
			}
			setState(488);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,3,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(485);
					global_attribute_section();
					}
					} 
				}
				setState(490);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,3,_ctx);
			}
			setState(494);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,4,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(491);
					global_statement();
					}
					} 
				}
				setState(496);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,4,_ctx);
			}
			setState(502);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,6,_ctx) ) {
			case 1:
				{
				setState(497);
				file_scoped_namespace_declaration();
				}
				break;
			case 2:
				{
				setState(498);
				namespace_member_declarations();
				setState(500);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==NAMESPACE) {
					{
					setState(499);
					file_scoped_namespace_declaration();
					}
				}

				}
				break;
			}
			setState(504);
			match(EOF);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Global_statementContext extends ParserRuleContext {
		public StatementContext statement() {
			return getRuleContext(StatementContext.class,0);
		}
		public Global_statementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_global_statement; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterGlobal_statement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitGlobal_statement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitGlobal_statement(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Global_statementContext global_statement() throws RecognitionException {
		Global_statementContext _localctx = new Global_statementContext(_ctx, getState());
		enterRule(_localctx, 2, RULE_global_statement);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(506);
			if (!(!this.IsTypeDeclarationStart())) throw new FailedPredicateException(this, "!this.IsTypeDeclarationStart()");
			setState(507);
			statement();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Namespace_or_type_nameContext extends ParserRuleContext {
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public Qualified_alias_memberContext qualified_alias_member() {
			return getRuleContext(Qualified_alias_memberContext.class,0);
		}
		public List<TerminalNode> DOT() { return getTokens(CSharpParser.DOT); }
		public TerminalNode DOT(int i) {
			return getToken(CSharpParser.DOT, i);
		}
		public List<Type_argument_listContext> type_argument_list() {
			return getRuleContexts(Type_argument_listContext.class);
		}
		public Type_argument_listContext type_argument_list(int i) {
			return getRuleContext(Type_argument_listContext.class,i);
		}
		public Namespace_or_type_nameContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_namespace_or_type_name; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterNamespace_or_type_name(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitNamespace_or_type_name(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitNamespace_or_type_name(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Namespace_or_type_nameContext namespace_or_type_name() throws RecognitionException {
		Namespace_or_type_nameContext _localctx = new Namespace_or_type_nameContext(_ctx, getState());
		enterRule(_localctx, 4, RULE_namespace_or_type_name);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(514);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,8,_ctx) ) {
			case 1:
				{
				setState(509);
				identifier();
				setState(511);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,7,_ctx) ) {
				case 1:
					{
					setState(510);
					type_argument_list();
					}
					break;
				}
				}
				break;
			case 2:
				{
				setState(513);
				qualified_alias_member();
				}
				break;
			}
			setState(523);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,10,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(516);
					match(DOT);
					setState(517);
					identifier();
					setState(519);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,9,_ctx) ) {
					case 1:
						{
						setState(518);
						type_argument_list();
						}
						break;
					}
					}
					} 
				}
				setState(525);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,10,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_Context extends ParserRuleContext {
		public Base_typeContext base_type() {
			return getRuleContext(Base_typeContext.class,0);
		}
		public List<TerminalNode> INTERR() { return getTokens(CSharpParser.INTERR); }
		public TerminalNode INTERR(int i) {
			return getToken(CSharpParser.INTERR, i);
		}
		public List<Rank_specifierContext> rank_specifier() {
			return getRuleContexts(Rank_specifierContext.class);
		}
		public Rank_specifierContext rank_specifier(int i) {
			return getRuleContext(Rank_specifierContext.class,i);
		}
		public List<TerminalNode> STAR() { return getTokens(CSharpParser.STAR); }
		public TerminalNode STAR(int i) {
			return getToken(CSharpParser.STAR, i);
		}
		public Type_Context(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_Context type_() throws RecognitionException {
		Type_Context _localctx = new Type_Context(_ctx, getState());
		enterRule(_localctx, 6, RULE_type_);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(526);
			base_type();
			setState(533);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,12,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					setState(531);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,11,_ctx) ) {
					case 1:
						{
						setState(527);
						match(INTERR);
						}
						break;
					case 2:
						{
						setState(528);
						if (!(this.IsNotArrayCreationRank())) throw new FailedPredicateException(this, "this.IsNotArrayCreationRank()");
						setState(529);
						rank_specifier();
						}
						break;
					case 3:
						{
						setState(530);
						match(STAR);
						}
						break;
					}
					} 
				}
				setState(535);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,12,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Base_typeContext extends ParserRuleContext {
		public Simple_typeContext simple_type() {
			return getRuleContext(Simple_typeContext.class,0);
		}
		public Class_typeContext class_type() {
			return getRuleContext(Class_typeContext.class,0);
		}
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public TerminalNode STAR() { return getToken(CSharpParser.STAR, 0); }
		public Tuple_typeContext tuple_type() {
			return getRuleContext(Tuple_typeContext.class,0);
		}
		public Function_pointer_typeContext function_pointer_type() {
			return getRuleContext(Function_pointer_typeContext.class,0);
		}
		public Base_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_base_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterBase_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitBase_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitBase_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Base_typeContext base_type() throws RecognitionException {
		Base_typeContext _localctx = new Base_typeContext(_ctx, getState());
		enterRule(_localctx, 8, RULE_base_type);
		try {
			setState(542);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,13,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(536);
				simple_type();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(537);
				class_type();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(538);
				match(VOID);
				setState(539);
				match(STAR);
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(540);
				tuple_type();
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(541);
				function_pointer_type();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Function_pointer_typeContext extends ParserRuleContext {
		public TerminalNode DELEGATE() { return getToken(CSharpParser.DELEGATE, 0); }
		public TerminalNode STAR() { return getToken(CSharpParser.STAR, 0); }
		public TerminalNode LT() { return getToken(CSharpParser.LT, 0); }
		public List<Function_pointer_parameterContext> function_pointer_parameter() {
			return getRuleContexts(Function_pointer_parameterContext.class);
		}
		public Function_pointer_parameterContext function_pointer_parameter(int i) {
			return getRuleContext(Function_pointer_parameterContext.class,i);
		}
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public TerminalNode MANAGED() { return getToken(CSharpParser.MANAGED, 0); }
		public TerminalNode UNMANAGED() { return getToken(CSharpParser.UNMANAGED, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public Function_pointer_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_function_pointer_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFunction_pointer_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFunction_pointer_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFunction_pointer_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Function_pointer_typeContext function_pointer_type() throws RecognitionException {
		Function_pointer_typeContext _localctx = new Function_pointer_typeContext(_ctx, getState());
		enterRule(_localctx, 10, RULE_function_pointer_type);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(544);
			match(DELEGATE);
			setState(545);
			match(STAR);
			setState(561);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case MANAGED:
				{
				setState(546);
				match(MANAGED);
				}
				break;
			case UNMANAGED:
				{
				setState(547);
				match(UNMANAGED);
				setState(559);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==OPEN_BRACKET) {
					{
					setState(548);
					match(OPEN_BRACKET);
					setState(549);
					identifier();
					setState(554);
					_errHandler.sync(this);
					_la = _input.LA(1);
					while (_la==COMMA) {
						{
						{
						setState(550);
						match(COMMA);
						setState(551);
						identifier();
						}
						}
						setState(556);
						_errHandler.sync(this);
						_la = _input.LA(1);
					}
					setState(557);
					match(CLOSE_BRACKET);
					}
				}

				}
				break;
			case LT:
				break;
			default:
				break;
			}
			setState(563);
			match(LT);
			setState(564);
			function_pointer_parameter();
			setState(569);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(565);
				match(COMMA);
				setState(566);
				function_pointer_parameter();
				}
				}
				setState(571);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(572);
			match(GT);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Function_pointer_parameterContext extends ParserRuleContext {
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public TerminalNode IN() { return getToken(CSharpParser.IN, 0); }
		public TerminalNode OUT() { return getToken(CSharpParser.OUT, 0); }
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public Function_pointer_parameterContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_function_pointer_parameter; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFunction_pointer_parameter(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFunction_pointer_parameter(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFunction_pointer_parameter(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Function_pointer_parameterContext function_pointer_parameter() throws RecognitionException {
		Function_pointer_parameterContext _localctx = new Function_pointer_parameterContext(_ctx, getState());
		enterRule(_localctx, 12, RULE_function_pointer_parameter);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(575);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,18,_ctx) ) {
			case 1:
				{
				setState(574);
				attributes();
				}
				break;
			}
			setState(583);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,20,_ctx) ) {
			case 1:
				{
				setState(577);
				match(REF);
				setState(579);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,19,_ctx) ) {
				case 1:
					{
					setState(578);
					match(READONLY);
					}
					break;
				}
				}
				break;
			case 2:
				{
				setState(581);
				match(IN);
				}
				break;
			case 3:
				{
				setState(582);
				match(OUT);
				}
				break;
			}
			setState(587);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,21,_ctx) ) {
			case 1:
				{
				setState(585);
				type_();
				}
				break;
			case 2:
				{
				setState(586);
				match(VOID);
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Tuple_typeContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public List<Tuple_elementContext> tuple_element() {
			return getRuleContexts(Tuple_elementContext.class);
		}
		public Tuple_elementContext tuple_element(int i) {
			return getRuleContext(Tuple_elementContext.class,i);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Tuple_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_tuple_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterTuple_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitTuple_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitTuple_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Tuple_typeContext tuple_type() throws RecognitionException {
		Tuple_typeContext _localctx = new Tuple_typeContext(_ctx, getState());
		enterRule(_localctx, 14, RULE_tuple_type);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(589);
			match(OPEN_PARENS);
			setState(590);
			tuple_element();
			setState(593); 
			_errHandler.sync(this);
			_la = _input.LA(1);
			do {
				{
				{
				setState(591);
				match(COMMA);
				setState(592);
				tuple_element();
				}
				}
				setState(595); 
				_errHandler.sync(this);
				_la = _input.LA(1);
			} while ( _la==COMMA );
			setState(597);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Tuple_elementContext extends ParserRuleContext {
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Tuple_elementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_tuple_element; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterTuple_element(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitTuple_element(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitTuple_element(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Tuple_elementContext tuple_element() throws RecognitionException {
		Tuple_elementContext _localctx = new Tuple_elementContext(_ctx, getState());
		enterRule(_localctx, 16, RULE_tuple_element);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(599);
			type_();
			setState(601);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,23,_ctx) ) {
			case 1:
				{
				setState(600);
				identifier();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Simple_typeContext extends ParserRuleContext {
		public Numeric_typeContext numeric_type() {
			return getRuleContext(Numeric_typeContext.class,0);
		}
		public TerminalNode BOOL() { return getToken(CSharpParser.BOOL, 0); }
		public Simple_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_simple_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSimple_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSimple_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSimple_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Simple_typeContext simple_type() throws RecognitionException {
		Simple_typeContext _localctx = new Simple_typeContext(_ctx, getState());
		enterRule(_localctx, 18, RULE_simple_type);
		try {
			setState(605);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case BYTE:
			case CHAR:
			case DECIMAL:
			case DOUBLE:
			case FLOAT:
			case INT:
			case LONG:
			case SBYTE:
			case SHORT:
			case UINT:
			case ULONG:
			case USHORT:
				enterOuterAlt(_localctx, 1);
				{
				setState(603);
				numeric_type();
				}
				break;
			case BOOL:
				enterOuterAlt(_localctx, 2);
				{
				setState(604);
				match(BOOL);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Numeric_typeContext extends ParserRuleContext {
		public Integral_typeContext integral_type() {
			return getRuleContext(Integral_typeContext.class,0);
		}
		public Floating_point_typeContext floating_point_type() {
			return getRuleContext(Floating_point_typeContext.class,0);
		}
		public TerminalNode DECIMAL() { return getToken(CSharpParser.DECIMAL, 0); }
		public Numeric_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_numeric_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterNumeric_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitNumeric_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitNumeric_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Numeric_typeContext numeric_type() throws RecognitionException {
		Numeric_typeContext _localctx = new Numeric_typeContext(_ctx, getState());
		enterRule(_localctx, 20, RULE_numeric_type);
		try {
			setState(610);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case BYTE:
			case CHAR:
			case INT:
			case LONG:
			case SBYTE:
			case SHORT:
			case UINT:
			case ULONG:
			case USHORT:
				enterOuterAlt(_localctx, 1);
				{
				setState(607);
				integral_type();
				}
				break;
			case DOUBLE:
			case FLOAT:
				enterOuterAlt(_localctx, 2);
				{
				setState(608);
				floating_point_type();
				}
				break;
			case DECIMAL:
				enterOuterAlt(_localctx, 3);
				{
				setState(609);
				match(DECIMAL);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Integral_typeContext extends ParserRuleContext {
		public TerminalNode SBYTE() { return getToken(CSharpParser.SBYTE, 0); }
		public TerminalNode BYTE() { return getToken(CSharpParser.BYTE, 0); }
		public TerminalNode SHORT() { return getToken(CSharpParser.SHORT, 0); }
		public TerminalNode USHORT() { return getToken(CSharpParser.USHORT, 0); }
		public TerminalNode INT() { return getToken(CSharpParser.INT, 0); }
		public TerminalNode UINT() { return getToken(CSharpParser.UINT, 0); }
		public TerminalNode LONG() { return getToken(CSharpParser.LONG, 0); }
		public TerminalNode ULONG() { return getToken(CSharpParser.ULONG, 0); }
		public TerminalNode CHAR() { return getToken(CSharpParser.CHAR, 0); }
		public Integral_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_integral_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterIntegral_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitIntegral_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitIntegral_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Integral_typeContext integral_type() throws RecognitionException {
		Integral_typeContext _localctx = new Integral_typeContext(_ctx, getState());
		enterRule(_localctx, 22, RULE_integral_type);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(612);
			_la = _input.LA(1);
			if ( !((((_la) & ~0x3f) == 0 && ((1L << _la) & 2305843010421653504L) != 0) || ((((_la - 69)) & ~0x3f) == 0 && ((1L << (_la - 69)) & 2405199511553L) != 0)) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Floating_point_typeContext extends ParserRuleContext {
		public TerminalNode FLOAT() { return getToken(CSharpParser.FLOAT, 0); }
		public TerminalNode DOUBLE() { return getToken(CSharpParser.DOUBLE, 0); }
		public Floating_point_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_floating_point_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFloating_point_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFloating_point_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFloating_point_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Floating_point_typeContext floating_point_type() throws RecognitionException {
		Floating_point_typeContext _localctx = new Floating_point_typeContext(_ctx, getState());
		enterRule(_localctx, 24, RULE_floating_point_type);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(614);
			_la = _input.LA(1);
			if ( !(_la==DOUBLE || _la==FLOAT) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Class_typeContext extends ParserRuleContext {
		public Namespace_or_type_nameContext namespace_or_type_name() {
			return getRuleContext(Namespace_or_type_nameContext.class,0);
		}
		public TerminalNode OBJECT() { return getToken(CSharpParser.OBJECT, 0); }
		public TerminalNode STRING() { return getToken(CSharpParser.STRING, 0); }
		public Class_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_class_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterClass_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitClass_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitClass_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Class_typeContext class_type() throws RecognitionException {
		Class_typeContext _localctx = new Class_typeContext(_ctx, getState());
		enterRule(_localctx, 26, RULE_class_type);
		try {
			setState(619);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,26,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(616);
				namespace_or_type_name();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(617);
				match(OBJECT);
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(618);
				match(STRING);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_argument_listContext extends ParserRuleContext {
		public TerminalNode LT() { return getToken(CSharpParser.LT, 0); }
		public List<Type_Context> type_() {
			return getRuleContexts(Type_Context.class);
		}
		public Type_Context type_(int i) {
			return getRuleContext(Type_Context.class,i);
		}
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Type_argument_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_argument_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_argument_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_argument_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_argument_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_argument_listContext type_argument_list() throws RecognitionException {
		Type_argument_listContext _localctx = new Type_argument_listContext(_ctx, getState());
		enterRule(_localctx, 28, RULE_type_argument_list);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(621);
			match(LT);
			setState(622);
			type_();
			setState(627);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(623);
				match(COMMA);
				setState(624);
				type_();
				}
				}
				setState(629);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(630);
			match(GT);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Argument_listContext extends ParserRuleContext {
		public List<ArgumentContext> argument() {
			return getRuleContexts(ArgumentContext.class);
		}
		public ArgumentContext argument(int i) {
			return getRuleContext(ArgumentContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Argument_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_argument_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterArgument_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitArgument_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitArgument_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Argument_listContext argument_list() throws RecognitionException {
		Argument_listContext _localctx = new Argument_listContext(_ctx, getState());
		enterRule(_localctx, 30, RULE_argument_list);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(632);
			argument();
			setState(637);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(633);
				match(COMMA);
				setState(634);
				argument();
				}
				}
				setState(639);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class ArgumentContext extends ParserRuleContext {
		public Token refout;
		public Variable_designationContext variable_designation() {
			return getRuleContext(Variable_designationContext.class,0);
		}
		public TerminalNode OUT() { return getToken(CSharpParser.OUT, 0); }
		public TerminalNode VAR() { return getToken(CSharpParser.VAR, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public TerminalNode IN() { return getToken(CSharpParser.IN, 0); }
		public ArgumentContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_argument; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterArgument(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitArgument(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitArgument(this);
			else return visitor.visitChildren(this);
		}
	}

	public final ArgumentContext argument() throws RecognitionException {
		ArgumentContext _localctx = new ArgumentContext(_ctx, getState());
		enterRule(_localctx, 32, RULE_argument);
		int _la;
		try {
			setState(661);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,33,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(643);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,29,_ctx) ) {
				case 1:
					{
					setState(640);
					identifier();
					setState(641);
					match(COLON);
					}
					break;
				}
				setState(645);
				((ArgumentContext)_localctx).refout = match(OUT);
				setState(649);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,30,_ctx) ) {
				case 1:
					{
					setState(646);
					match(VAR);
					}
					break;
				case 2:
					{
					setState(647);
					if (!(this.IsNotVar())) throw new FailedPredicateException(this, "this.IsNotVar()");
					setState(648);
					type_();
					}
					break;
				}
				setState(651);
				variable_designation();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(655);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,31,_ctx) ) {
				case 1:
					{
					setState(652);
					identifier();
					setState(653);
					match(COLON);
					}
					break;
				}
				setState(658);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,32,_ctx) ) {
				case 1:
					{
					setState(657);
					((ArgumentContext)_localctx).refout = _input.LT(1);
					_la = _input.LA(1);
					if ( !(((((_la - 60)) & ~0x3f) == 0 && ((1L << (_la - 60)) & 67371009L) != 0)) ) {
						((ArgumentContext)_localctx).refout = (Token)_errHandler.recoverInline(this);
					}
					else {
						if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
						_errHandler.reportMatch(this);
						consume();
					}
					}
					break;
				}
				setState(660);
				expression();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Tuple_element_expressionContext extends ParserRuleContext {
		public Variable_designationContext variable_designation() {
			return getRuleContext(Variable_designationContext.class,0);
		}
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public TerminalNode VAR() { return getToken(CSharpParser.VAR, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Tuple_element_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_tuple_element_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterTuple_element_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitTuple_element_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitTuple_element_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Tuple_element_expressionContext tuple_element_expression() throws RecognitionException {
		Tuple_element_expressionContext _localctx = new Tuple_element_expressionContext(_ctx, getState());
		enterRule(_localctx, 34, RULE_tuple_element_expression);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(666);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,34,_ctx) ) {
			case 1:
				{
				setState(663);
				identifier();
				setState(664);
				match(COLON);
				}
				break;
			}
			setState(676);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,36,_ctx) ) {
			case 1:
				{
				setState(671);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,35,_ctx) ) {
				case 1:
					{
					setState(668);
					match(VAR);
					}
					break;
				case 2:
					{
					setState(669);
					if (!(this.IsNotVar())) throw new FailedPredicateException(this, "this.IsNotVar()");
					setState(670);
					type_();
					}
					break;
				}
				setState(673);
				variable_designation();
				}
				break;
			case 2:
				{
				setState(674);
				if (!(this.IsNotLocalDeclaration())) throw new FailedPredicateException(this, "this.IsNotLocalDeclaration()");
				setState(675);
				expression();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class ExpressionContext extends ParserRuleContext {
		public Lambda_expressionContext lambda_expression() {
			return getRuleContext(Lambda_expressionContext.class,0);
		}
		public Query_expressionContext query_expression() {
			return getRuleContext(Query_expressionContext.class,0);
		}
		public Conditional_expressionContext conditional_expression() {
			return getRuleContext(Conditional_expressionContext.class,0);
		}
		public Assignment_operatorContext assignment_operator() {
			return getRuleContext(Assignment_operatorContext.class,0);
		}
		public TerminalNode OP_COALESCING_ASSIGNMENT() { return getToken(CSharpParser.OP_COALESCING_ASSIGNMENT, 0); }
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public Non_assignment_expressionContext non_assignment_expression() {
			return getRuleContext(Non_assignment_expressionContext.class,0);
		}
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public ExpressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitExpression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final ExpressionContext expression() throws RecognitionException {
		ExpressionContext _localctx = new ExpressionContext(_ctx, getState());
		enterRule(_localctx, 36, RULE_expression);
		try {
			setState(691);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,39,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(678);
				lambda_expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(679);
				query_expression();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(680);
				conditional_expression();
				setState(689);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,38,_ctx) ) {
				case 1:
					{
					setState(681);
					assignment_operator();
					setState(685);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,37,_ctx) ) {
					case 1:
						{
						setState(682);
						match(REF);
						setState(683);
						non_assignment_expression();
						}
						break;
					case 2:
						{
						setState(684);
						expression();
						}
						break;
					}
					}
					break;
				case 2:
					{
					setState(687);
					match(OP_COALESCING_ASSIGNMENT);
					setState(688);
					throwable_expression();
					}
					break;
				}
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Non_assignment_expressionContext extends ParserRuleContext {
		public Lambda_expressionContext lambda_expression() {
			return getRuleContext(Lambda_expressionContext.class,0);
		}
		public Query_expressionContext query_expression() {
			return getRuleContext(Query_expressionContext.class,0);
		}
		public Conditional_expressionContext conditional_expression() {
			return getRuleContext(Conditional_expressionContext.class,0);
		}
		public Non_assignment_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_non_assignment_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterNon_assignment_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitNon_assignment_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitNon_assignment_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Non_assignment_expressionContext non_assignment_expression() throws RecognitionException {
		Non_assignment_expressionContext _localctx = new Non_assignment_expressionContext(_ctx, getState());
		enterRule(_localctx, 38, RULE_non_assignment_expression);
		try {
			setState(696);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,40,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(693);
				lambda_expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(694);
				query_expression();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(695);
				conditional_expression();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Assignment_operatorContext extends ParserRuleContext {
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public TerminalNode OP_ADD_ASSIGNMENT() { return getToken(CSharpParser.OP_ADD_ASSIGNMENT, 0); }
		public TerminalNode OP_SUB_ASSIGNMENT() { return getToken(CSharpParser.OP_SUB_ASSIGNMENT, 0); }
		public TerminalNode OP_MULT_ASSIGNMENT() { return getToken(CSharpParser.OP_MULT_ASSIGNMENT, 0); }
		public TerminalNode OP_DIV_ASSIGNMENT() { return getToken(CSharpParser.OP_DIV_ASSIGNMENT, 0); }
		public TerminalNode OP_MOD_ASSIGNMENT() { return getToken(CSharpParser.OP_MOD_ASSIGNMENT, 0); }
		public TerminalNode OP_AND_ASSIGNMENT() { return getToken(CSharpParser.OP_AND_ASSIGNMENT, 0); }
		public TerminalNode OP_OR_ASSIGNMENT() { return getToken(CSharpParser.OP_OR_ASSIGNMENT, 0); }
		public TerminalNode OP_XOR_ASSIGNMENT() { return getToken(CSharpParser.OP_XOR_ASSIGNMENT, 0); }
		public TerminalNode OP_LEFT_SHIFT_ASSIGNMENT() { return getToken(CSharpParser.OP_LEFT_SHIFT_ASSIGNMENT, 0); }
		public Right_shift_assignmentContext right_shift_assignment() {
			return getRuleContext(Right_shift_assignmentContext.class,0);
		}
		public Unsigned_right_shift_assignmentContext unsigned_right_shift_assignment() {
			return getRuleContext(Unsigned_right_shift_assignmentContext.class,0);
		}
		public Assignment_operatorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_assignment_operator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAssignment_operator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAssignment_operator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAssignment_operator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Assignment_operatorContext assignment_operator() throws RecognitionException {
		Assignment_operatorContext _localctx = new Assignment_operatorContext(_ctx, getState());
		enterRule(_localctx, 40, RULE_assignment_operator);
		try {
			setState(710);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,41,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(698);
				match(ASSIGNMENT);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(699);
				match(OP_ADD_ASSIGNMENT);
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(700);
				match(OP_SUB_ASSIGNMENT);
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(701);
				match(OP_MULT_ASSIGNMENT);
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(702);
				match(OP_DIV_ASSIGNMENT);
				}
				break;
			case 6:
				enterOuterAlt(_localctx, 6);
				{
				setState(703);
				match(OP_MOD_ASSIGNMENT);
				}
				break;
			case 7:
				enterOuterAlt(_localctx, 7);
				{
				setState(704);
				match(OP_AND_ASSIGNMENT);
				}
				break;
			case 8:
				enterOuterAlt(_localctx, 8);
				{
				setState(705);
				match(OP_OR_ASSIGNMENT);
				}
				break;
			case 9:
				enterOuterAlt(_localctx, 9);
				{
				setState(706);
				match(OP_XOR_ASSIGNMENT);
				}
				break;
			case 10:
				enterOuterAlt(_localctx, 10);
				{
				setState(707);
				match(OP_LEFT_SHIFT_ASSIGNMENT);
				}
				break;
			case 11:
				enterOuterAlt(_localctx, 11);
				{
				setState(708);
				right_shift_assignment();
				}
				break;
			case 12:
				enterOuterAlt(_localctx, 12);
				{
				setState(709);
				unsigned_right_shift_assignment();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Conditional_expressionContext extends ParserRuleContext {
		public Null_coalescing_expressionContext null_coalescing_expression() {
			return getRuleContext(Null_coalescing_expressionContext.class,0);
		}
		public TerminalNode INTERR() { return getToken(CSharpParser.INTERR, 0); }
		public List<Throwable_expressionContext> throwable_expression() {
			return getRuleContexts(Throwable_expressionContext.class);
		}
		public Throwable_expressionContext throwable_expression(int i) {
			return getRuleContext(Throwable_expressionContext.class,i);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Conditional_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_conditional_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterConditional_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitConditional_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitConditional_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Conditional_expressionContext conditional_expression() throws RecognitionException {
		Conditional_expressionContext _localctx = new Conditional_expressionContext(_ctx, getState());
		enterRule(_localctx, 42, RULE_conditional_expression);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(712);
			null_coalescing_expression(0);
			setState(718);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,42,_ctx) ) {
			case 1:
				{
				setState(713);
				match(INTERR);
				setState(714);
				throwable_expression();
				setState(715);
				match(COLON);
				setState(716);
				throwable_expression();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Null_coalescing_expressionContext extends ParserRuleContext {
		public Shift_expressionContext shift_expression() {
			return getRuleContext(Shift_expressionContext.class,0);
		}
		public TerminalNode THROW() { return getToken(CSharpParser.THROW, 0); }
		public List<Null_coalescing_expressionContext> null_coalescing_expression() {
			return getRuleContexts(Null_coalescing_expressionContext.class);
		}
		public Null_coalescing_expressionContext null_coalescing_expression(int i) {
			return getRuleContext(Null_coalescing_expressionContext.class,i);
		}
		public TerminalNode LT() { return getToken(CSharpParser.LT, 0); }
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public TerminalNode OP_LE() { return getToken(CSharpParser.OP_LE, 0); }
		public TerminalNode OP_GE() { return getToken(CSharpParser.OP_GE, 0); }
		public TerminalNode OP_EQ() { return getToken(CSharpParser.OP_EQ, 0); }
		public TerminalNode OP_NE() { return getToken(CSharpParser.OP_NE, 0); }
		public TerminalNode AMP() { return getToken(CSharpParser.AMP, 0); }
		public TerminalNode CARET() { return getToken(CSharpParser.CARET, 0); }
		public TerminalNode BITWISE_OR() { return getToken(CSharpParser.BITWISE_OR, 0); }
		public TerminalNode OP_AND() { return getToken(CSharpParser.OP_AND, 0); }
		public TerminalNode OP_OR() { return getToken(CSharpParser.OP_OR, 0); }
		public TerminalNode OP_COALESCING() { return getToken(CSharpParser.OP_COALESCING, 0); }
		public TerminalNode IS() { return getToken(CSharpParser.IS, 0); }
		public PatternContext pattern() {
			return getRuleContext(PatternContext.class,0);
		}
		public TerminalNode AS() { return getToken(CSharpParser.AS, 0); }
		public As_typeContext as_type() {
			return getRuleContext(As_typeContext.class,0);
		}
		public Null_coalescing_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_null_coalescing_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterNull_coalescing_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitNull_coalescing_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitNull_coalescing_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Null_coalescing_expressionContext null_coalescing_expression() throws RecognitionException {
		return null_coalescing_expression(0);
	}

	private Null_coalescing_expressionContext null_coalescing_expression(int _p) throws RecognitionException {
		ParserRuleContext _parentctx = _ctx;
		int _parentState = getState();
		Null_coalescing_expressionContext _localctx = new Null_coalescing_expressionContext(_ctx, _parentState);
		Null_coalescing_expressionContext _prevctx = _localctx;
		int _startState = 44;
		enterRecursionRule(_localctx, 44, RULE_null_coalescing_expression, _p);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(725);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,43,_ctx) ) {
			case 1:
				{
				setState(721);
				shift_expression(0);
				}
				break;
			case 2:
				{
				setState(722);
				if (!(this.IsAfterCoalescing())) throw new FailedPredicateException(this, "this.IsAfterCoalescing()");
				setState(723);
				match(THROW);
				setState(724);
				null_coalescing_expression(1);
				}
				break;
			}
			_ctx.stop = _input.LT(-1);
			setState(759);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,45,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					if ( _parseListeners!=null ) triggerExitRuleEvent();
					_prevctx = _localctx;
					{
					setState(757);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,44,_ctx) ) {
					case 1:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(727);
						if (!(precpred(_ctx, 11))) throw new FailedPredicateException(this, "precpred(_ctx, 11)");
						setState(728);
						_la = _input.LA(1);
						if ( !(((((_la - 169)) & ~0x3f) == 0 && ((1L << (_la - 169)) & 12291L) != 0)) ) {
						_errHandler.recoverInline(this);
						}
						else {
							if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
							_errHandler.reportMatch(this);
							consume();
						}
						setState(729);
						null_coalescing_expression(12);
						}
						break;
					case 2:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(730);
						if (!(precpred(_ctx, 8))) throw new FailedPredicateException(this, "precpred(_ctx, 8)");
						setState(731);
						_la = _input.LA(1);
						if ( !(_la==OP_EQ || _la==OP_NE) ) {
						_errHandler.recoverInline(this);
						}
						else {
							if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
							_errHandler.reportMatch(this);
							consume();
						}
						setState(732);
						null_coalescing_expression(9);
						}
						break;
					case 3:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(733);
						if (!(precpred(_ctx, 7))) throw new FailedPredicateException(this, "precpred(_ctx, 7)");
						setState(734);
						match(AMP);
						setState(735);
						null_coalescing_expression(8);
						}
						break;
					case 4:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(736);
						if (!(precpred(_ctx, 6))) throw new FailedPredicateException(this, "precpred(_ctx, 6)");
						setState(737);
						match(CARET);
						setState(738);
						null_coalescing_expression(7);
						}
						break;
					case 5:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(739);
						if (!(precpred(_ctx, 5))) throw new FailedPredicateException(this, "precpred(_ctx, 5)");
						setState(740);
						match(BITWISE_OR);
						setState(741);
						null_coalescing_expression(6);
						}
						break;
					case 6:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(742);
						if (!(precpred(_ctx, 4))) throw new FailedPredicateException(this, "precpred(_ctx, 4)");
						setState(743);
						match(OP_AND);
						setState(744);
						null_coalescing_expression(5);
						}
						break;
					case 7:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(745);
						if (!(precpred(_ctx, 3))) throw new FailedPredicateException(this, "precpred(_ctx, 3)");
						setState(746);
						match(OP_OR);
						setState(747);
						null_coalescing_expression(4);
						}
						break;
					case 8:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(748);
						if (!(precpred(_ctx, 2))) throw new FailedPredicateException(this, "precpred(_ctx, 2)");
						setState(749);
						match(OP_COALESCING);
						setState(750);
						null_coalescing_expression(2);
						}
						break;
					case 9:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(751);
						if (!(precpred(_ctx, 10))) throw new FailedPredicateException(this, "precpred(_ctx, 10)");
						setState(752);
						match(IS);
						setState(753);
						pattern();
						}
						break;
					case 10:
						{
						_localctx = new Null_coalescing_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_null_coalescing_expression);
						setState(754);
						if (!(precpred(_ctx, 9))) throw new FailedPredicateException(this, "precpred(_ctx, 9)");
						setState(755);
						match(AS);
						setState(756);
						as_type();
						}
						break;
					}
					} 
				}
				setState(761);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,45,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			unrollRecursionContexts(_parentctx);
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class As_typeContext extends ParserRuleContext {
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public As_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_as_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAs_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAs_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAs_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final As_typeContext as_type() throws RecognitionException {
		As_typeContext _localctx = new As_typeContext(_ctx, getState());
		enterRule(_localctx, 46, RULE_as_type);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(762);
			type_();
			setState(763);
			if (!(this.IsNotLessThan())) throw new FailedPredicateException(this, "this.IsNotLessThan()", "after as T, < is a type argument list, not a comparison");
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Shift_expressionContext extends ParserRuleContext {
		public List<Unary_expressionContext> unary_expression() {
			return getRuleContexts(Unary_expressionContext.class);
		}
		public Unary_expressionContext unary_expression(int i) {
			return getRuleContext(Unary_expressionContext.class,i);
		}
		public TerminalNode OP_RANGE() { return getToken(CSharpParser.OP_RANGE, 0); }
		public List<Shift_expressionContext> shift_expression() {
			return getRuleContexts(Shift_expressionContext.class);
		}
		public Shift_expressionContext shift_expression(int i) {
			return getRuleContext(Shift_expressionContext.class,i);
		}
		public TerminalNode STAR() { return getToken(CSharpParser.STAR, 0); }
		public TerminalNode DIV() { return getToken(CSharpParser.DIV, 0); }
		public TerminalNode PERCENT() { return getToken(CSharpParser.PERCENT, 0); }
		public TerminalNode PLUS() { return getToken(CSharpParser.PLUS, 0); }
		public TerminalNode MINUS() { return getToken(CSharpParser.MINUS, 0); }
		public TerminalNode OP_LEFT_SHIFT() { return getToken(CSharpParser.OP_LEFT_SHIFT, 0); }
		public Right_shiftContext right_shift() {
			return getRuleContext(Right_shiftContext.class,0);
		}
		public Unsigned_right_shiftContext unsigned_right_shift() {
			return getRuleContext(Unsigned_right_shiftContext.class,0);
		}
		public TerminalNode SWITCH() { return getToken(CSharpParser.SWITCH, 0); }
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<Switch_expression_armContext> switch_expression_arm() {
			return getRuleContexts(Switch_expression_armContext.class);
		}
		public Switch_expression_armContext switch_expression_arm(int i) {
			return getRuleContext(Switch_expression_armContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public TerminalNode WITH() { return getToken(CSharpParser.WITH, 0); }
		public Member_initializer_listContext member_initializer_list() {
			return getRuleContext(Member_initializer_listContext.class,0);
		}
		public Shift_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_shift_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterShift_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitShift_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitShift_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Shift_expressionContext shift_expression() throws RecognitionException {
		return shift_expression(0);
	}

	private Shift_expressionContext shift_expression(int _p) throws RecognitionException {
		ParserRuleContext _parentctx = _ctx;
		int _parentState = getState();
		Shift_expressionContext _localctx = new Shift_expressionContext(_ctx, _parentState);
		Shift_expressionContext _prevctx = _localctx;
		int _startState = 48;
		enterRecursionRule(_localctx, 48, RULE_shift_expression, _p);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(779);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,49,_ctx) ) {
			case 1:
				{
				setState(766);
				unary_expression();
				setState(772);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,47,_ctx) ) {
				case 1:
					{
					setState(767);
					match(OP_RANGE);
					setState(770);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,46,_ctx) ) {
					case 1:
						{
						setState(768);
						unary_expression();
						}
						break;
					case 2:
						{
						setState(769);
						if (!(this.IsNotRangeOperand())) throw new FailedPredicateException(this, "this.IsNotRangeOperand()");
						}
						break;
					}
					}
					break;
				}
				}
				break;
			case 2:
				{
				setState(774);
				match(OP_RANGE);
				setState(777);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,48,_ctx) ) {
				case 1:
					{
					setState(775);
					unary_expression();
					}
					break;
				case 2:
					{
					setState(776);
					if (!(this.IsNotRangeOperand())) throw new FailedPredicateException(this, "this.IsNotRangeOperand()");
					}
					break;
				}
				}
				break;
			}
			_ctx.stop = _input.LT(-1);
			setState(823);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,57,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					if ( _parseListeners!=null ) triggerExitRuleEvent();
					_prevctx = _localctx;
					{
					setState(821);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,56,_ctx) ) {
					case 1:
						{
						_localctx = new Shift_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_shift_expression);
						setState(781);
						if (!(precpred(_ctx, 3))) throw new FailedPredicateException(this, "precpred(_ctx, 3)");
						setState(782);
						_la = _input.LA(1);
						if ( !(((((_la - 160)) & ~0x3f) == 0 && ((1L << (_la - 160)) & 7L) != 0)) ) {
						_errHandler.recoverInline(this);
						}
						else {
							if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
							_errHandler.reportMatch(this);
							consume();
						}
						setState(783);
						shift_expression(4);
						}
						break;
					case 2:
						{
						_localctx = new Shift_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_shift_expression);
						setState(784);
						if (!(precpred(_ctx, 2))) throw new FailedPredicateException(this, "precpred(_ctx, 2)");
						setState(785);
						_la = _input.LA(1);
						if ( !(_la==PLUS || _la==MINUS) ) {
						_errHandler.recoverInline(this);
						}
						else {
							if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
							_errHandler.reportMatch(this);
							consume();
						}
						setState(786);
						shift_expression(3);
						}
						break;
					case 3:
						{
						_localctx = new Shift_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_shift_expression);
						setState(787);
						if (!(precpred(_ctx, 1))) throw new FailedPredicateException(this, "precpred(_ctx, 1)");
						setState(791);
						_errHandler.sync(this);
						switch ( getInterpreter().adaptivePredict(_input,50,_ctx) ) {
						case 1:
							{
							setState(788);
							match(OP_LEFT_SHIFT);
							}
							break;
						case 2:
							{
							setState(789);
							right_shift();
							}
							break;
						case 3:
							{
							setState(790);
							unsigned_right_shift();
							}
							break;
						}
						setState(793);
						shift_expression(2);
						}
						break;
					case 4:
						{
						_localctx = new Shift_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_shift_expression);
						setState(794);
						if (!(precpred(_ctx, 5))) throw new FailedPredicateException(this, "precpred(_ctx, 5)");
						setState(795);
						match(SWITCH);
						setState(796);
						match(OPEN_BRACE);
						setState(808);
						_errHandler.sync(this);
						switch ( getInterpreter().adaptivePredict(_input,53,_ctx) ) {
						case 1:
							{
							setState(797);
							switch_expression_arm();
							setState(802);
							_errHandler.sync(this);
							_alt = getInterpreter().adaptivePredict(_input,51,_ctx);
							while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
								if ( _alt==1 ) {
									{
									{
									setState(798);
									match(COMMA);
									setState(799);
									switch_expression_arm();
									}
									} 
								}
								setState(804);
								_errHandler.sync(this);
								_alt = getInterpreter().adaptivePredict(_input,51,_ctx);
							}
							setState(806);
							_errHandler.sync(this);
							_la = _input.LA(1);
							if (_la==COMMA) {
								{
								setState(805);
								match(COMMA);
								}
							}

							}
							break;
						}
						setState(810);
						match(CLOSE_BRACE);
						}
						break;
					case 5:
						{
						_localctx = new Shift_expressionContext(_parentctx, _parentState);
						pushNewRecursionContext(_localctx, _startState, RULE_shift_expression);
						setState(811);
						if (!(precpred(_ctx, 4))) throw new FailedPredicateException(this, "precpred(_ctx, 4)");
						setState(812);
						match(WITH);
						setState(813);
						match(OPEN_BRACE);
						setState(818);
						_errHandler.sync(this);
						switch ( getInterpreter().adaptivePredict(_input,55,_ctx) ) {
						case 1:
							{
							setState(814);
							member_initializer_list();
							setState(816);
							_errHandler.sync(this);
							_la = _input.LA(1);
							if (_la==COMMA) {
								{
								setState(815);
								match(COMMA);
								}
							}

							}
							break;
						}
						setState(820);
						match(CLOSE_BRACE);
						}
						break;
					}
					} 
				}
				setState(825);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,57,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			unrollRecursionContexts(_parentctx);
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Switch_expression_armContext extends ParserRuleContext {
		public Switch_patternContext switch_pattern() {
			return getRuleContext(Switch_patternContext.class,0);
		}
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public Switch_expression_arm_guardContext switch_expression_arm_guard() {
			return getRuleContext(Switch_expression_arm_guardContext.class,0);
		}
		public Switch_expression_armContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_switch_expression_arm; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitch_expression_arm(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitch_expression_arm(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitch_expression_arm(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Switch_expression_armContext switch_expression_arm() throws RecognitionException {
		Switch_expression_armContext _localctx = new Switch_expression_armContext(_ctx, getState());
		enterRule(_localctx, 50, RULE_switch_expression_arm);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(826);
			switch_pattern();
			setState(828);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHEN) {
				{
				setState(827);
				switch_expression_arm_guard();
				}
			}

			setState(830);
			right_arrow();
			setState(831);
			throwable_expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Switch_expression_arm_guardContext extends ParserRuleContext {
		public TerminalNode WHEN() { return getToken(CSharpParser.WHEN, 0); }
		public Null_coalescing_expressionContext null_coalescing_expression() {
			return getRuleContext(Null_coalescing_expressionContext.class,0);
		}
		public Switch_expression_arm_guardContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_switch_expression_arm_guard; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitch_expression_arm_guard(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitch_expression_arm_guard(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitch_expression_arm_guard(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Switch_expression_arm_guardContext switch_expression_arm_guard() throws RecognitionException {
		Switch_expression_arm_guardContext _localctx = new Switch_expression_arm_guardContext(_ctx, getState());
		enterRule(_localctx, 52, RULE_switch_expression_arm_guard);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(833);
			match(WHEN);
			setState(834);
			null_coalescing_expression(0);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Unary_expressionContext extends ParserRuleContext {
		public Cast_expressionContext cast_expression() {
			return getRuleContext(Cast_expressionContext.class,0);
		}
		public Primary_expressionContext primary_expression() {
			return getRuleContext(Primary_expressionContext.class,0);
		}
		public TerminalNode PLUS() { return getToken(CSharpParser.PLUS, 0); }
		public Unary_expressionContext unary_expression() {
			return getRuleContext(Unary_expressionContext.class,0);
		}
		public TerminalNode MINUS() { return getToken(CSharpParser.MINUS, 0); }
		public TerminalNode BANG() { return getToken(CSharpParser.BANG, 0); }
		public TerminalNode TILDE() { return getToken(CSharpParser.TILDE, 0); }
		public TerminalNode OP_INC() { return getToken(CSharpParser.OP_INC, 0); }
		public TerminalNode OP_DEC() { return getToken(CSharpParser.OP_DEC, 0); }
		public TerminalNode AWAIT() { return getToken(CSharpParser.AWAIT, 0); }
		public TerminalNode AMP() { return getToken(CSharpParser.AMP, 0); }
		public TerminalNode STAR() { return getToken(CSharpParser.STAR, 0); }
		public TerminalNode CARET() { return getToken(CSharpParser.CARET, 0); }
		public Unary_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_unary_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUnary_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUnary_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUnary_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Unary_expressionContext unary_expression() throws RecognitionException {
		Unary_expressionContext _localctx = new Unary_expressionContext(_ctx, getState());
		enterRule(_localctx, 54, RULE_unary_expression);
		try {
			setState(860);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,59,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(836);
				if (!(this.IsCastExpression())) throw new FailedPredicateException(this, "this.IsCastExpression()");
				setState(837);
				cast_expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(838);
				if (!(this.IsNotCastExpression())) throw new FailedPredicateException(this, "this.IsNotCastExpression()");
				setState(839);
				primary_expression();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(840);
				match(PLUS);
				setState(841);
				unary_expression();
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(842);
				match(MINUS);
				setState(843);
				unary_expression();
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(844);
				match(BANG);
				setState(845);
				unary_expression();
				}
				break;
			case 6:
				enterOuterAlt(_localctx, 6);
				{
				setState(846);
				match(TILDE);
				setState(847);
				unary_expression();
				}
				break;
			case 7:
				enterOuterAlt(_localctx, 7);
				{
				setState(848);
				match(OP_INC);
				setState(849);
				unary_expression();
				}
				break;
			case 8:
				enterOuterAlt(_localctx, 8);
				{
				setState(850);
				match(OP_DEC);
				setState(851);
				unary_expression();
				}
				break;
			case 9:
				enterOuterAlt(_localctx, 9);
				{
				setState(852);
				match(AWAIT);
				setState(853);
				unary_expression();
				}
				break;
			case 10:
				enterOuterAlt(_localctx, 10);
				{
				setState(854);
				match(AMP);
				setState(855);
				unary_expression();
				}
				break;
			case 11:
				enterOuterAlt(_localctx, 11);
				{
				setState(856);
				match(STAR);
				setState(857);
				unary_expression();
				}
				break;
			case 12:
				enterOuterAlt(_localctx, 12);
				{
				setState(858);
				match(CARET);
				setState(859);
				unary_expression();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Cast_expressionContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Unary_expressionContext unary_expression() {
			return getRuleContext(Unary_expressionContext.class,0);
		}
		public Cast_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_cast_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCast_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCast_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCast_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Cast_expressionContext cast_expression() throws RecognitionException {
		Cast_expressionContext _localctx = new Cast_expressionContext(_ctx, getState());
		enterRule(_localctx, 56, RULE_cast_expression);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(862);
			match(OPEN_PARENS);
			setState(863);
			type_();
			setState(864);
			match(CLOSE_PARENS);
			setState(865);
			unary_expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Primary_expressionContext extends ParserRuleContext {
		public Primary_expression_startContext pe;
		public Primary_expression_startContext primary_expression_start() {
			return getRuleContext(Primary_expression_startContext.class,0);
		}
		public List<TerminalNode> BANG() { return getTokens(CSharpParser.BANG); }
		public TerminalNode BANG(int i) {
			return getToken(CSharpParser.BANG, i);
		}
		public List<Bracket_expressionContext> bracket_expression() {
			return getRuleContexts(Bracket_expressionContext.class);
		}
		public Bracket_expressionContext bracket_expression(int i) {
			return getRuleContext(Bracket_expressionContext.class,i);
		}
		public List<Member_accessContext> member_access() {
			return getRuleContexts(Member_accessContext.class);
		}
		public Member_accessContext member_access(int i) {
			return getRuleContext(Member_accessContext.class,i);
		}
		public List<Method_invocationContext> method_invocation() {
			return getRuleContexts(Method_invocationContext.class);
		}
		public Method_invocationContext method_invocation(int i) {
			return getRuleContext(Method_invocationContext.class,i);
		}
		public List<TerminalNode> OP_INC() { return getTokens(CSharpParser.OP_INC); }
		public TerminalNode OP_INC(int i) {
			return getToken(CSharpParser.OP_INC, i);
		}
		public List<TerminalNode> OP_DEC() { return getTokens(CSharpParser.OP_DEC); }
		public TerminalNode OP_DEC(int i) {
			return getToken(CSharpParser.OP_DEC, i);
		}
		public List<TerminalNode> OP_PTR() { return getTokens(CSharpParser.OP_PTR); }
		public TerminalNode OP_PTR(int i) {
			return getToken(CSharpParser.OP_PTR, i);
		}
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public Primary_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_primary_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPrimary_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPrimary_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPrimary_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Primary_expressionContext primary_expression() throws RecognitionException {
		Primary_expressionContext _localctx = new Primary_expressionContext(_ctx, getState());
		enterRule(_localctx, 58, RULE_primary_expression);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(867);
			((Primary_expressionContext)_localctx).pe = primary_expression_start();
			setState(878);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,61,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					setState(876);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,60,_ctx) ) {
					case 1:
						{
						setState(868);
						match(BANG);
						}
						break;
					case 2:
						{
						setState(869);
						bracket_expression();
						}
						break;
					case 3:
						{
						setState(870);
						member_access();
						}
						break;
					case 4:
						{
						setState(871);
						method_invocation();
						}
						break;
					case 5:
						{
						setState(872);
						match(OP_INC);
						}
						break;
					case 6:
						{
						setState(873);
						match(OP_DEC);
						}
						break;
					case 7:
						{
						setState(874);
						match(OP_PTR);
						setState(875);
						identifier();
						}
						break;
					}
					} 
				}
				setState(880);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,61,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Primary_expression_startContext extends ParserRuleContext {
		public Primary_expression_startContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_primary_expression_start; }
	 
		public Primary_expression_startContext() { }
		public void copyFrom(Primary_expression_startContext ctx) {
			super.copyFrom(ctx);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class LiteralAccessExpressionContext extends Primary_expression_startContext {
		public TerminalNode LITERAL_ACCESS() { return getToken(CSharpParser.LITERAL_ACCESS, 0); }
		public LiteralAccessExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLiteralAccessExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLiteralAccessExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLiteralAccessExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class DefaultValueExpressionContext extends Primary_expression_startContext {
		public TerminalNode DEFAULT() { return getToken(CSharpParser.DEFAULT, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public DefaultValueExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterDefaultValueExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitDefaultValueExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitDefaultValueExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class BaseAccessExpressionContext extends Primary_expression_startContext {
		public TerminalNode BASE() { return getToken(CSharpParser.BASE, 0); }
		public TerminalNode DOT() { return getToken(CSharpParser.DOT, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public Expression_listContext expression_list() {
			return getRuleContext(Expression_listContext.class,0);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public Type_argument_listContext type_argument_list() {
			return getRuleContext(Type_argument_listContext.class,0);
		}
		public BaseAccessExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterBaseAccessExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitBaseAccessExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitBaseAccessExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class SizeofExpressionContext extends Primary_expression_startContext {
		public TerminalNode SIZEOF() { return getToken(CSharpParser.SIZEOF, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public SizeofExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSizeofExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSizeofExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSizeofExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ParenthesisExpressionsContext extends Primary_expression_startContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public ParenthesisExpressionsContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterParenthesisExpressions(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitParenthesisExpressions(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitParenthesisExpressions(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class CollectionExpressionContext extends Primary_expression_startContext {
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public List<Collection_elementContext> collection_element() {
			return getRuleContexts(Collection_elementContext.class);
		}
		public Collection_elementContext collection_element(int i) {
			return getRuleContext(Collection_elementContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public CollectionExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCollectionExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCollectionExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCollectionExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ThisReferenceExpressionContext extends Primary_expression_startContext {
		public TerminalNode THIS() { return getToken(CSharpParser.THIS, 0); }
		public ThisReferenceExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterThisReferenceExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitThisReferenceExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitThisReferenceExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ObjectCreationExpressionContext extends Primary_expression_startContext {
		public TerminalNode NEW() { return getToken(CSharpParser.NEW, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Anonymous_object_initializerContext anonymous_object_initializer() {
			return getRuleContext(Anonymous_object_initializerContext.class,0);
		}
		public List<Rank_specifierContext> rank_specifier() {
			return getRuleContexts(Rank_specifierContext.class);
		}
		public Rank_specifierContext rank_specifier(int i) {
			return getRuleContext(Rank_specifierContext.class,i);
		}
		public Array_initializerContext array_initializer() {
			return getRuleContext(Array_initializerContext.class,0);
		}
		public Object_creation_expressionContext object_creation_expression() {
			return getRuleContext(Object_creation_expressionContext.class,0);
		}
		public Object_or_collection_initializerContext object_or_collection_initializer() {
			return getRuleContext(Object_or_collection_initializerContext.class,0);
		}
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public Expression_listContext expression_list() {
			return getRuleContext(Expression_listContext.class,0);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public ObjectCreationExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterObjectCreationExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitObjectCreationExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitObjectCreationExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class AnonymousMethodExpressionContext extends Primary_expression_startContext {
		public TerminalNode DELEGATE() { return getToken(CSharpParser.DELEGATE, 0); }
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public TerminalNode ASYNC() { return getToken(CSharpParser.ASYNC, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Explicit_anonymous_function_parameter_listContext explicit_anonymous_function_parameter_list() {
			return getRuleContext(Explicit_anonymous_function_parameter_listContext.class,0);
		}
		public AnonymousMethodExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAnonymousMethodExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAnonymousMethodExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAnonymousMethodExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class StackallocExpressionContext extends Primary_expression_startContext {
		public Stackalloc_initializerContext stackalloc_initializer() {
			return getRuleContext(Stackalloc_initializerContext.class,0);
		}
		public StackallocExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterStackallocExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitStackallocExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitStackallocExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class TypeofExpressionContext extends Primary_expression_startContext {
		public TerminalNode TYPEOF() { return getToken(CSharpParser.TYPEOF, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Unbound_type_nameContext unbound_type_name() {
			return getRuleContext(Unbound_type_nameContext.class,0);
		}
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public TypeofExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterTypeofExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitTypeofExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitTypeofExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class TupleExpressionContext extends Primary_expression_startContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public List<Tuple_element_expressionContext> tuple_element_expression() {
			return getRuleContexts(Tuple_element_expressionContext.class);
		}
		public Tuple_element_expressionContext tuple_element_expression(int i) {
			return getRuleContext(Tuple_element_expressionContext.class,i);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public TupleExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterTupleExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitTupleExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitTupleExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class UncheckedExpressionContext extends Primary_expression_startContext {
		public TerminalNode UNCHECKED() { return getToken(CSharpParser.UNCHECKED, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public UncheckedExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUncheckedExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUncheckedExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUncheckedExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class SimpleNameExpressionContext extends Primary_expression_startContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Type_argument_listContext type_argument_list() {
			return getRuleContext(Type_argument_listContext.class,0);
		}
		public Generic_dimension_specifierContext generic_dimension_specifier() {
			return getRuleContext(Generic_dimension_specifierContext.class,0);
		}
		public SimpleNameExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSimpleNameExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSimpleNameExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSimpleNameExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class MemberAccessExpressionContext extends Primary_expression_startContext {
		public Predefined_typeContext predefined_type() {
			return getRuleContext(Predefined_typeContext.class,0);
		}
		public Qualified_alias_memberContext qualified_alias_member() {
			return getRuleContext(Qualified_alias_memberContext.class,0);
		}
		public MemberAccessExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMemberAccessExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMemberAccessExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMemberAccessExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class CheckedExpressionContext extends Primary_expression_startContext {
		public TerminalNode CHECKED() { return getToken(CSharpParser.CHECKED, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public CheckedExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCheckedExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCheckedExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCheckedExpression(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class LiteralExpressionContext extends Primary_expression_startContext {
		public LiteralContext literal() {
			return getRuleContext(LiteralContext.class,0);
		}
		public LiteralExpressionContext(Primary_expression_startContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLiteralExpression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLiteralExpression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLiteralExpression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Primary_expression_startContext primary_expression_start() throws RecognitionException {
		Primary_expression_startContext _localctx = new Primary_expression_startContext(_ctx, getState());
		enterRule(_localctx, 60, RULE_primary_expression_start);
		int _la;
		try {
			int _alt;
			setState(1014);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,79,_ctx) ) {
			case 1:
				_localctx = new LiteralExpressionContext(_localctx);
				enterOuterAlt(_localctx, 1);
				{
				setState(881);
				literal();
				}
				break;
			case 2:
				_localctx = new SimpleNameExpressionContext(_localctx);
				enterOuterAlt(_localctx, 2);
				{
				setState(882);
				identifier();
				setState(889);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,63,_ctx) ) {
				case 1:
					{
					setState(883);
					if (!(this.IsTypeArgumentList())) throw new FailedPredicateException(this, "this.IsTypeArgumentList()");
					setState(886);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,62,_ctx) ) {
					case 1:
						{
						setState(884);
						type_argument_list();
						}
						break;
					case 2:
						{
						setState(885);
						generic_dimension_specifier();
						}
						break;
					}
					}
					break;
				case 2:
					{
					setState(888);
					if (!(!this.IsTypeArgumentList())) throw new FailedPredicateException(this, "!this.IsTypeArgumentList()");
					}
					break;
				}
				}
				break;
			case 3:
				_localctx = new ParenthesisExpressionsContext(_localctx);
				enterOuterAlt(_localctx, 3);
				{
				setState(891);
				match(OPEN_PARENS);
				setState(892);
				if (!(this.IsNotCast())) throw new FailedPredicateException(this, "this.IsNotCast()");
				setState(893);
				expression();
				setState(894);
				match(CLOSE_PARENS);
				}
				break;
			case 4:
				_localctx = new MemberAccessExpressionContext(_localctx);
				enterOuterAlt(_localctx, 4);
				{
				setState(896);
				if (!(this.IsPredefinedTypeAccess())) throw new FailedPredicateException(this, "this.IsPredefinedTypeAccess()");
				setState(897);
				predefined_type();
				}
				break;
			case 5:
				_localctx = new MemberAccessExpressionContext(_localctx);
				enterOuterAlt(_localctx, 5);
				{
				setState(898);
				qualified_alias_member();
				}
				break;
			case 6:
				_localctx = new LiteralAccessExpressionContext(_localctx);
				enterOuterAlt(_localctx, 6);
				{
				setState(899);
				match(LITERAL_ACCESS);
				}
				break;
			case 7:
				_localctx = new ThisReferenceExpressionContext(_localctx);
				enterOuterAlt(_localctx, 7);
				{
				setState(900);
				match(THIS);
				}
				break;
			case 8:
				_localctx = new BaseAccessExpressionContext(_localctx);
				enterOuterAlt(_localctx, 8);
				{
				setState(901);
				match(BASE);
				setState(912);
				_errHandler.sync(this);
				switch (_input.LA(1)) {
				case DOT:
					{
					setState(902);
					match(DOT);
					setState(903);
					identifier();
					setState(906);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,64,_ctx) ) {
					case 1:
						{
						setState(904);
						if (!(this.IsTypeArgumentList())) throw new FailedPredicateException(this, "this.IsTypeArgumentList()");
						setState(905);
						type_argument_list();
						}
						break;
					}
					}
					break;
				case OPEN_BRACKET:
					{
					setState(908);
					match(OPEN_BRACKET);
					setState(909);
					expression_list();
					setState(910);
					match(CLOSE_BRACKET);
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				}
				break;
			case 9:
				_localctx = new ObjectCreationExpressionContext(_localctx);
				enterOuterAlt(_localctx, 9);
				{
				setState(914);
				match(NEW);
				setState(944);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,70,_ctx) ) {
				case 1:
					{
					setState(915);
					type_();
					setState(937);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,69,_ctx) ) {
					case 1:
						{
						setState(916);
						object_creation_expression();
						}
						break;
					case 2:
						{
						setState(917);
						object_or_collection_initializer();
						}
						break;
					case 3:
						{
						setState(918);
						match(OPEN_BRACKET);
						setState(919);
						expression_list();
						setState(920);
						match(CLOSE_BRACKET);
						setState(924);
						_errHandler.sync(this);
						_alt = getInterpreter().adaptivePredict(_input,66,_ctx);
						while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
							if ( _alt==1 ) {
								{
								{
								setState(921);
								rank_specifier();
								}
								} 
							}
							setState(926);
							_errHandler.sync(this);
							_alt = getInterpreter().adaptivePredict(_input,66,_ctx);
						}
						setState(928);
						_errHandler.sync(this);
						switch ( getInterpreter().adaptivePredict(_input,67,_ctx) ) {
						case 1:
							{
							setState(927);
							array_initializer();
							}
							break;
						}
						}
						break;
					case 4:
						{
						setState(931); 
						_errHandler.sync(this);
						_la = _input.LA(1);
						do {
							{
							{
							setState(930);
							rank_specifier();
							}
							}
							setState(933); 
							_errHandler.sync(this);
							_la = _input.LA(1);
						} while ( _la==OPEN_BRACKET );
						setState(935);
						array_initializer();
						}
						break;
					}
					}
					break;
				case 2:
					{
					setState(939);
					anonymous_object_initializer();
					}
					break;
				case 3:
					{
					setState(940);
					rank_specifier();
					setState(941);
					array_initializer();
					}
					break;
				case 4:
					{
					setState(943);
					object_creation_expression();
					}
					break;
				}
				}
				break;
			case 10:
				_localctx = new TupleExpressionContext(_localctx);
				enterOuterAlt(_localctx, 10);
				{
				setState(946);
				match(OPEN_PARENS);
				setState(947);
				tuple_element_expression();
				setState(950); 
				_errHandler.sync(this);
				_la = _input.LA(1);
				do {
					{
					{
					setState(948);
					match(COMMA);
					setState(949);
					tuple_element_expression();
					}
					}
					setState(952); 
					_errHandler.sync(this);
					_la = _input.LA(1);
				} while ( _la==COMMA );
				setState(954);
				match(CLOSE_PARENS);
				}
				break;
			case 11:
				_localctx = new TypeofExpressionContext(_localctx);
				enterOuterAlt(_localctx, 11);
				{
				setState(956);
				match(TYPEOF);
				setState(957);
				match(OPEN_PARENS);
				setState(961);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,72,_ctx) ) {
				case 1:
					{
					setState(958);
					unbound_type_name();
					}
					break;
				case 2:
					{
					setState(959);
					type_();
					}
					break;
				case 3:
					{
					setState(960);
					match(VOID);
					}
					break;
				}
				setState(963);
				match(CLOSE_PARENS);
				}
				break;
			case 12:
				_localctx = new CheckedExpressionContext(_localctx);
				enterOuterAlt(_localctx, 12);
				{
				setState(964);
				match(CHECKED);
				setState(965);
				match(OPEN_PARENS);
				setState(966);
				expression();
				setState(967);
				match(CLOSE_PARENS);
				}
				break;
			case 13:
				_localctx = new UncheckedExpressionContext(_localctx);
				enterOuterAlt(_localctx, 13);
				{
				setState(969);
				match(UNCHECKED);
				setState(970);
				match(OPEN_PARENS);
				setState(971);
				expression();
				setState(972);
				match(CLOSE_PARENS);
				}
				break;
			case 14:
				_localctx = new DefaultValueExpressionContext(_localctx);
				enterOuterAlt(_localctx, 14);
				{
				setState(974);
				match(DEFAULT);
				setState(975);
				match(OPEN_PARENS);
				setState(976);
				type_();
				setState(977);
				match(CLOSE_PARENS);
				}
				break;
			case 15:
				_localctx = new DefaultValueExpressionContext(_localctx);
				enterOuterAlt(_localctx, 15);
				{
				setState(979);
				if (!(this.IsDefaultLiteral())) throw new FailedPredicateException(this, "this.IsDefaultLiteral()");
				setState(980);
				match(DEFAULT);
				}
				break;
			case 16:
				_localctx = new AnonymousMethodExpressionContext(_localctx);
				enterOuterAlt(_localctx, 16);
				{
				setState(982);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==ASYNC) {
					{
					setState(981);
					match(ASYNC);
					}
				}

				setState(984);
				match(DELEGATE);
				setState(990);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==OPEN_PARENS) {
					{
					setState(985);
					match(OPEN_PARENS);
					setState(987);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,74,_ctx) ) {
					case 1:
						{
						setState(986);
						explicit_anonymous_function_parameter_list();
						}
						break;
					}
					setState(989);
					match(CLOSE_PARENS);
					}
				}

				setState(992);
				block();
				}
				break;
			case 17:
				_localctx = new SizeofExpressionContext(_localctx);
				enterOuterAlt(_localctx, 17);
				{
				setState(993);
				match(SIZEOF);
				setState(994);
				match(OPEN_PARENS);
				setState(995);
				type_();
				setState(996);
				match(CLOSE_PARENS);
				}
				break;
			case 18:
				_localctx = new StackallocExpressionContext(_localctx);
				enterOuterAlt(_localctx, 18);
				{
				setState(998);
				stackalloc_initializer();
				}
				break;
			case 19:
				_localctx = new CollectionExpressionContext(_localctx);
				enterOuterAlt(_localctx, 19);
				{
				setState(999);
				match(OPEN_BRACKET);
				setState(1011);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,78,_ctx) ) {
				case 1:
					{
					setState(1000);
					collection_element();
					setState(1005);
					_errHandler.sync(this);
					_alt = getInterpreter().adaptivePredict(_input,76,_ctx);
					while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
						if ( _alt==1 ) {
							{
							{
							setState(1001);
							match(COMMA);
							setState(1002);
							collection_element();
							}
							} 
						}
						setState(1007);
						_errHandler.sync(this);
						_alt = getInterpreter().adaptivePredict(_input,76,_ctx);
					}
					setState(1009);
					_errHandler.sync(this);
					_la = _input.LA(1);
					if (_la==COMMA) {
						{
						setState(1008);
						match(COMMA);
						}
					}

					}
					break;
				}
				setState(1013);
				match(CLOSE_BRACKET);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Collection_elementContext extends ParserRuleContext {
		public TerminalNode WITH() { return getToken(CSharpParser.WITH, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Argument_listContext argument_list() {
			return getRuleContext(Argument_listContext.class,0);
		}
		public TerminalNode OP_RANGE() { return getToken(CSharpParser.OP_RANGE, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Collection_elementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_collection_element; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCollection_element(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCollection_element(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCollection_element(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Collection_elementContext collection_element() throws RecognitionException {
		Collection_elementContext _localctx = new Collection_elementContext(_ctx, getState());
		enterRule(_localctx, 62, RULE_collection_element);
		try {
			setState(1026);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,81,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1016);
				match(WITH);
				setState(1017);
				match(OPEN_PARENS);
				setState(1019);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,80,_ctx) ) {
				case 1:
					{
					setState(1018);
					argument_list();
					}
					break;
				}
				setState(1021);
				match(CLOSE_PARENS);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1022);
				match(OP_RANGE);
				setState(1023);
				expression();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1024);
				if (!(this.IsNotSpreadOrWith())) throw new FailedPredicateException(this, "this.IsNotSpreadOrWith()");
				setState(1025);
				expression();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Throwable_expressionContext extends ParserRuleContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Throw_expressionContext throw_expression() {
			return getRuleContext(Throw_expressionContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public Non_assignment_expressionContext non_assignment_expression() {
			return getRuleContext(Non_assignment_expressionContext.class,0);
		}
		public Throwable_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_throwable_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterThrowable_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitThrowable_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitThrowable_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Throwable_expressionContext throwable_expression() throws RecognitionException {
		Throwable_expressionContext _localctx = new Throwable_expressionContext(_ctx, getState());
		enterRule(_localctx, 64, RULE_throwable_expression);
		try {
			setState(1032);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,82,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1028);
				expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1029);
				throw_expression();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1030);
				match(REF);
				setState(1031);
				non_assignment_expression();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Throw_expressionContext extends ParserRuleContext {
		public TerminalNode THROW() { return getToken(CSharpParser.THROW, 0); }
		public Null_coalescing_expressionContext null_coalescing_expression() {
			return getRuleContext(Null_coalescing_expressionContext.class,0);
		}
		public Throw_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_throw_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterThrow_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitThrow_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitThrow_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Throw_expressionContext throw_expression() throws RecognitionException {
		Throw_expressionContext _localctx = new Throw_expressionContext(_ctx, getState());
		enterRule(_localctx, 66, RULE_throw_expression);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1034);
			match(THROW);
			setState(1035);
			null_coalescing_expression(0);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Member_accessContext extends ParserRuleContext {
		public TerminalNode DOT() { return getToken(CSharpParser.DOT, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode INTERR() { return getToken(CSharpParser.INTERR, 0); }
		public Type_argument_listContext type_argument_list() {
			return getRuleContext(Type_argument_listContext.class,0);
		}
		public Generic_dimension_specifierContext generic_dimension_specifier() {
			return getRuleContext(Generic_dimension_specifierContext.class,0);
		}
		public Member_accessContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_member_access; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMember_access(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMember_access(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMember_access(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Member_accessContext member_access() throws RecognitionException {
		Member_accessContext _localctx = new Member_accessContext(_ctx, getState());
		enterRule(_localctx, 68, RULE_member_access);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1038);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==INTERR) {
				{
				setState(1037);
				match(INTERR);
				}
			}

			setState(1040);
			match(DOT);
			setState(1041);
			identifier();
			setState(1048);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,85,_ctx) ) {
			case 1:
				{
				setState(1042);
				if (!(this.IsTypeArgumentList())) throw new FailedPredicateException(this, "this.IsTypeArgumentList()");
				setState(1045);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,84,_ctx) ) {
				case 1:
					{
					setState(1043);
					type_argument_list();
					}
					break;
				case 2:
					{
					setState(1044);
					generic_dimension_specifier();
					}
					break;
				}
				}
				break;
			case 2:
				{
				setState(1047);
				if (!(!this.IsTypeArgumentList())) throw new FailedPredicateException(this, "!this.IsTypeArgumentList()");
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Bracket_expressionContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public List<Indexer_argumentContext> indexer_argument() {
			return getRuleContexts(Indexer_argumentContext.class);
		}
		public Indexer_argumentContext indexer_argument(int i) {
			return getRuleContext(Indexer_argumentContext.class,i);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public TerminalNode INTERR() { return getToken(CSharpParser.INTERR, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Bracket_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_bracket_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterBracket_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitBracket_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitBracket_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Bracket_expressionContext bracket_expression() throws RecognitionException {
		Bracket_expressionContext _localctx = new Bracket_expressionContext(_ctx, getState());
		enterRule(_localctx, 70, RULE_bracket_expression);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1051);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==INTERR) {
				{
				setState(1050);
				match(INTERR);
				}
			}

			setState(1053);
			match(OPEN_BRACKET);
			setState(1054);
			indexer_argument();
			setState(1059);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(1055);
				match(COMMA);
				setState(1056);
				indexer_argument();
				}
				}
				setState(1061);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(1062);
			match(CLOSE_BRACKET);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Indexer_argumentContext extends ParserRuleContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Indexer_argumentContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_indexer_argument; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterIndexer_argument(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitIndexer_argument(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitIndexer_argument(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Indexer_argumentContext indexer_argument() throws RecognitionException {
		Indexer_argumentContext _localctx = new Indexer_argumentContext(_ctx, getState());
		enterRule(_localctx, 72, RULE_indexer_argument);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1067);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,88,_ctx) ) {
			case 1:
				{
				setState(1064);
				identifier();
				setState(1065);
				match(COLON);
				}
				break;
			}
			setState(1069);
			expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Predefined_typeContext extends ParserRuleContext {
		public TerminalNode BOOL() { return getToken(CSharpParser.BOOL, 0); }
		public TerminalNode BYTE() { return getToken(CSharpParser.BYTE, 0); }
		public TerminalNode CHAR() { return getToken(CSharpParser.CHAR, 0); }
		public TerminalNode DECIMAL() { return getToken(CSharpParser.DECIMAL, 0); }
		public TerminalNode DOUBLE() { return getToken(CSharpParser.DOUBLE, 0); }
		public TerminalNode FLOAT() { return getToken(CSharpParser.FLOAT, 0); }
		public TerminalNode INT() { return getToken(CSharpParser.INT, 0); }
		public TerminalNode LONG() { return getToken(CSharpParser.LONG, 0); }
		public TerminalNode OBJECT() { return getToken(CSharpParser.OBJECT, 0); }
		public TerminalNode SBYTE() { return getToken(CSharpParser.SBYTE, 0); }
		public TerminalNode SHORT() { return getToken(CSharpParser.SHORT, 0); }
		public TerminalNode STRING() { return getToken(CSharpParser.STRING, 0); }
		public TerminalNode UINT() { return getToken(CSharpParser.UINT, 0); }
		public TerminalNode ULONG() { return getToken(CSharpParser.ULONG, 0); }
		public TerminalNode USHORT() { return getToken(CSharpParser.USHORT, 0); }
		public Predefined_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_predefined_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPredefined_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPredefined_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPredefined_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Predefined_typeContext predefined_type() throws RecognitionException {
		Predefined_typeContext _localctx = new Predefined_typeContext(_ctx, getState());
		enterRule(_localctx, 74, RULE_predefined_type);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1071);
			_la = _input.LA(1);
			if ( !((((_la) & ~0x3f) == 0 && ((1L << _la) & 2308095944123482112L) != 0) || ((((_la - 69)) & ~0x3f) == 0 && ((1L << (_la - 69)) & 2405467947041L) != 0)) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Expression_listContext extends ParserRuleContext {
		public List<ExpressionContext> expression() {
			return getRuleContexts(ExpressionContext.class);
		}
		public ExpressionContext expression(int i) {
			return getRuleContext(ExpressionContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Expression_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_expression_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterExpression_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitExpression_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitExpression_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Expression_listContext expression_list() throws RecognitionException {
		Expression_listContext _localctx = new Expression_listContext(_ctx, getState());
		enterRule(_localctx, 76, RULE_expression_list);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1073);
			expression();
			setState(1078);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(1074);
				match(COMMA);
				setState(1075);
				expression();
				}
				}
				setState(1080);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Object_or_collection_initializerContext extends ParserRuleContext {
		public Object_initializerContext object_initializer() {
			return getRuleContext(Object_initializerContext.class,0);
		}
		public Collection_initializerContext collection_initializer() {
			return getRuleContext(Collection_initializerContext.class,0);
		}
		public Object_or_collection_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_object_or_collection_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterObject_or_collection_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitObject_or_collection_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitObject_or_collection_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Object_or_collection_initializerContext object_or_collection_initializer() throws RecognitionException {
		Object_or_collection_initializerContext _localctx = new Object_or_collection_initializerContext(_ctx, getState());
		enterRule(_localctx, 78, RULE_object_or_collection_initializer);
		try {
			setState(1083);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,90,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1081);
				object_initializer();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1082);
				collection_initializer();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Object_initializerContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Member_initializer_listContext member_initializer_list() {
			return getRuleContext(Member_initializer_listContext.class,0);
		}
		public TerminalNode COMMA() { return getToken(CSharpParser.COMMA, 0); }
		public Object_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_object_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterObject_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitObject_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitObject_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Object_initializerContext object_initializer() throws RecognitionException {
		Object_initializerContext _localctx = new Object_initializerContext(_ctx, getState());
		enterRule(_localctx, 80, RULE_object_initializer);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1085);
			match(OPEN_BRACE);
			setState(1090);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,92,_ctx) ) {
			case 1:
				{
				setState(1086);
				member_initializer_list();
				setState(1088);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==COMMA) {
					{
					setState(1087);
					match(COMMA);
					}
				}

				}
				break;
			}
			setState(1092);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Member_initializer_listContext extends ParserRuleContext {
		public List<Member_initializerContext> member_initializer() {
			return getRuleContexts(Member_initializerContext.class);
		}
		public Member_initializerContext member_initializer(int i) {
			return getRuleContext(Member_initializerContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Member_initializer_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_member_initializer_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMember_initializer_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMember_initializer_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMember_initializer_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Member_initializer_listContext member_initializer_list() throws RecognitionException {
		Member_initializer_listContext _localctx = new Member_initializer_listContext(_ctx, getState());
		enterRule(_localctx, 82, RULE_member_initializer_list);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1094);
			member_initializer();
			setState(1099);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,93,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(1095);
					match(COMMA);
					setState(1096);
					member_initializer();
					}
					} 
				}
				setState(1101);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,93,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Member_initializerContext extends ParserRuleContext {
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public Initializer_valueContext initializer_value() {
			return getRuleContext(Initializer_valueContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public Member_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_member_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMember_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMember_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMember_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Member_initializerContext member_initializer() throws RecognitionException {
		Member_initializerContext _localctx = new Member_initializerContext(_ctx, getState());
		enterRule(_localctx, 84, RULE_member_initializer);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1107);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,94,_ctx) ) {
			case 1:
				{
				setState(1102);
				identifier();
				}
				break;
			case 2:
				{
				setState(1103);
				match(OPEN_BRACKET);
				setState(1104);
				expression();
				setState(1105);
				match(CLOSE_BRACKET);
				}
				break;
			}
			setState(1109);
			match(ASSIGNMENT);
			setState(1110);
			initializer_value();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Initializer_valueContext extends ParserRuleContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Object_or_collection_initializerContext object_or_collection_initializer() {
			return getRuleContext(Object_or_collection_initializerContext.class,0);
		}
		public Initializer_valueContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_initializer_value; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInitializer_value(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInitializer_value(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInitializer_value(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Initializer_valueContext initializer_value() throws RecognitionException {
		Initializer_valueContext _localctx = new Initializer_valueContext(_ctx, getState());
		enterRule(_localctx, 86, RULE_initializer_value);
		try {
			setState(1114);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,95,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1112);
				expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1113);
				object_or_collection_initializer();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Collection_initializerContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public List<Element_initializerContext> element_initializer() {
			return getRuleContexts(Element_initializerContext.class);
		}
		public Element_initializerContext element_initializer(int i) {
			return getRuleContext(Element_initializerContext.class,i);
		}
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Collection_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_collection_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCollection_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCollection_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCollection_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Collection_initializerContext collection_initializer() throws RecognitionException {
		Collection_initializerContext _localctx = new Collection_initializerContext(_ctx, getState());
		enterRule(_localctx, 88, RULE_collection_initializer);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1116);
			match(OPEN_BRACE);
			setState(1117);
			element_initializer();
			setState(1122);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,96,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(1118);
					match(COMMA);
					setState(1119);
					element_initializer();
					}
					} 
				}
				setState(1124);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,96,_ctx);
			}
			setState(1126);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COMMA) {
				{
				setState(1125);
				match(COMMA);
				}
			}

			setState(1128);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Element_initializerContext extends ParserRuleContext {
		public Non_assignment_expressionContext non_assignment_expression() {
			return getRuleContext(Non_assignment_expressionContext.class,0);
		}
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public Expression_listContext expression_list() {
			return getRuleContext(Expression_listContext.class,0);
		}
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Element_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_element_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterElement_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitElement_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitElement_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Element_initializerContext element_initializer() throws RecognitionException {
		Element_initializerContext _localctx = new Element_initializerContext(_ctx, getState());
		enterRule(_localctx, 90, RULE_element_initializer);
		try {
			setState(1135);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,98,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1130);
				non_assignment_expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1131);
				match(OPEN_BRACE);
				setState(1132);
				expression_list();
				setState(1133);
				match(CLOSE_BRACE);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Anonymous_object_initializerContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Member_declarator_listContext member_declarator_list() {
			return getRuleContext(Member_declarator_listContext.class,0);
		}
		public TerminalNode COMMA() { return getToken(CSharpParser.COMMA, 0); }
		public Anonymous_object_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_anonymous_object_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAnonymous_object_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAnonymous_object_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAnonymous_object_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Anonymous_object_initializerContext anonymous_object_initializer() throws RecognitionException {
		Anonymous_object_initializerContext _localctx = new Anonymous_object_initializerContext(_ctx, getState());
		enterRule(_localctx, 92, RULE_anonymous_object_initializer);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1137);
			match(OPEN_BRACE);
			setState(1142);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,100,_ctx) ) {
			case 1:
				{
				setState(1138);
				member_declarator_list();
				setState(1140);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==COMMA) {
					{
					setState(1139);
					match(COMMA);
					}
				}

				}
				break;
			}
			setState(1144);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Member_declarator_listContext extends ParserRuleContext {
		public List<Member_declaratorContext> member_declarator() {
			return getRuleContexts(Member_declaratorContext.class);
		}
		public Member_declaratorContext member_declarator(int i) {
			return getRuleContext(Member_declaratorContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Member_declarator_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_member_declarator_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMember_declarator_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMember_declarator_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMember_declarator_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Member_declarator_listContext member_declarator_list() throws RecognitionException {
		Member_declarator_listContext _localctx = new Member_declarator_listContext(_ctx, getState());
		enterRule(_localctx, 94, RULE_member_declarator_list);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1146);
			member_declarator();
			setState(1151);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,101,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(1147);
					match(COMMA);
					setState(1148);
					member_declarator();
					}
					} 
				}
				setState(1153);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,101,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Member_declaratorContext extends ParserRuleContext {
		public Primary_expressionContext primary_expression() {
			return getRuleContext(Primary_expressionContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Member_declaratorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_member_declarator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMember_declarator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMember_declarator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMember_declarator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Member_declaratorContext member_declarator() throws RecognitionException {
		Member_declaratorContext _localctx = new Member_declaratorContext(_ctx, getState());
		enterRule(_localctx, 96, RULE_member_declarator);
		try {
			setState(1159);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,102,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1154);
				primary_expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1155);
				identifier();
				setState(1156);
				match(ASSIGNMENT);
				setState(1157);
				expression();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Unbound_type_nameContext extends ParserRuleContext {
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public List<Generic_dimension_specifierContext> generic_dimension_specifier() {
			return getRuleContexts(Generic_dimension_specifierContext.class);
		}
		public Generic_dimension_specifierContext generic_dimension_specifier(int i) {
			return getRuleContext(Generic_dimension_specifierContext.class,i);
		}
		public TerminalNode DOUBLE_COLON() { return getToken(CSharpParser.DOUBLE_COLON, 0); }
		public List<TerminalNode> DOT() { return getTokens(CSharpParser.DOT); }
		public TerminalNode DOT(int i) {
			return getToken(CSharpParser.DOT, i);
		}
		public Unbound_type_nameContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_unbound_type_name; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUnbound_type_name(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUnbound_type_name(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUnbound_type_name(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Unbound_type_nameContext unbound_type_name() throws RecognitionException {
		Unbound_type_nameContext _localctx = new Unbound_type_nameContext(_ctx, getState());
		enterRule(_localctx, 98, RULE_unbound_type_name);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1164);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,103,_ctx) ) {
			case 1:
				{
				setState(1161);
				identifier();
				setState(1162);
				match(DOUBLE_COLON);
				}
				break;
			}
			setState(1171);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,104,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(1166);
					identifier();
					setState(1167);
					match(DOT);
					}
					} 
				}
				setState(1173);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,104,_ctx);
			}
			setState(1174);
			identifier();
			setState(1175);
			generic_dimension_specifier();
			setState(1183);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==DOT) {
				{
				{
				setState(1176);
				match(DOT);
				setState(1177);
				identifier();
				setState(1179);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==LT) {
					{
					setState(1178);
					generic_dimension_specifier();
					}
				}

				}
				}
				setState(1185);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Generic_dimension_specifierContext extends ParserRuleContext {
		public TerminalNode LT() { return getToken(CSharpParser.LT, 0); }
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Generic_dimension_specifierContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_generic_dimension_specifier; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterGeneric_dimension_specifier(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitGeneric_dimension_specifier(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitGeneric_dimension_specifier(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Generic_dimension_specifierContext generic_dimension_specifier() throws RecognitionException {
		Generic_dimension_specifierContext _localctx = new Generic_dimension_specifierContext(_ctx, getState());
		enterRule(_localctx, 100, RULE_generic_dimension_specifier);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1186);
			match(LT);
			setState(1190);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(1187);
				match(COMMA);
				}
				}
				setState(1192);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(1193);
			match(GT);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Lambda_expressionContext extends ParserRuleContext {
		public Anonymous_function_signatureContext anonymous_function_signature() {
			return getRuleContext(Anonymous_function_signatureContext.class,0);
		}
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Anonymous_function_bodyContext anonymous_function_body() {
			return getRuleContext(Anonymous_function_bodyContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public List<TerminalNode> ASYNC() { return getTokens(CSharpParser.ASYNC); }
		public TerminalNode ASYNC(int i) {
			return getToken(CSharpParser.ASYNC, i);
		}
		public List<TerminalNode> STATIC() { return getTokens(CSharpParser.STATIC); }
		public TerminalNode STATIC(int i) {
			return getToken(CSharpParser.STATIC, i);
		}
		public Lambda_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_lambda_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLambda_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLambda_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLambda_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Lambda_expressionContext lambda_expression() throws RecognitionException {
		Lambda_expressionContext _localctx = new Lambda_expressionContext(_ctx, getState());
		enterRule(_localctx, 102, RULE_lambda_expression);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1196);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,108,_ctx) ) {
			case 1:
				{
				setState(1195);
				attributes();
				}
				break;
			}
			setState(1201);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,109,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(1198);
					_la = _input.LA(1);
					if ( !(_la==ASYNC || _la==STATIC) ) {
					_errHandler.recoverInline(this);
					}
					else {
						if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
						_errHandler.reportMatch(this);
						consume();
					}
					}
					} 
				}
				setState(1203);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,109,_ctx);
			}
			setState(1204);
			anonymous_function_signature();
			setState(1205);
			right_arrow();
			setState(1206);
			anonymous_function_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Anonymous_function_signatureContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Lambda_return_typeContext lambda_return_type() {
			return getRuleContext(Lambda_return_typeContext.class,0);
		}
		public Explicit_anonymous_function_parameter_listContext explicit_anonymous_function_parameter_list() {
			return getRuleContext(Explicit_anonymous_function_parameter_listContext.class,0);
		}
		public Implicit_anonymous_function_parameter_listContext implicit_anonymous_function_parameter_list() {
			return getRuleContext(Implicit_anonymous_function_parameter_listContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Anonymous_function_signatureContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_anonymous_function_signature; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAnonymous_function_signature(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAnonymous_function_signature(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAnonymous_function_signature(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Anonymous_function_signatureContext anonymous_function_signature() throws RecognitionException {
		Anonymous_function_signatureContext _localctx = new Anonymous_function_signatureContext(_ctx, getState());
		enterRule(_localctx, 104, RULE_anonymous_function_signature);
		try {
			setState(1228);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,113,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1209);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,110,_ctx) ) {
				case 1:
					{
					setState(1208);
					lambda_return_type();
					}
					break;
				}
				setState(1211);
				match(OPEN_PARENS);
				setState(1212);
				match(CLOSE_PARENS);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1214);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,111,_ctx) ) {
				case 1:
					{
					setState(1213);
					lambda_return_type();
					}
					break;
				}
				setState(1216);
				match(OPEN_PARENS);
				setState(1217);
				explicit_anonymous_function_parameter_list();
				setState(1218);
				match(CLOSE_PARENS);
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1221);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,112,_ctx) ) {
				case 1:
					{
					setState(1220);
					lambda_return_type();
					}
					break;
				}
				setState(1223);
				match(OPEN_PARENS);
				setState(1224);
				implicit_anonymous_function_parameter_list();
				setState(1225);
				match(CLOSE_PARENS);
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(1227);
				identifier();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Lambda_return_typeContext extends ParserRuleContext {
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public Lambda_return_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_lambda_return_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLambda_return_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLambda_return_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLambda_return_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Lambda_return_typeContext lambda_return_type() throws RecognitionException {
		Lambda_return_typeContext _localctx = new Lambda_return_typeContext(_ctx, getState());
		enterRule(_localctx, 106, RULE_lambda_return_type);
		try {
			setState(1238);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,115,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1230);
				match(REF);
				setState(1232);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,114,_ctx) ) {
				case 1:
					{
					setState(1231);
					match(READONLY);
					}
					break;
				}
				setState(1234);
				type_();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1235);
				if (!(this.IsNotContextualModifier())) throw new FailedPredicateException(this, "this.IsNotContextualModifier()");
				setState(1236);
				type_();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1237);
				match(VOID);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Explicit_anonymous_function_parameter_listContext extends ParserRuleContext {
		public List<Explicit_anonymous_function_parameterContext> explicit_anonymous_function_parameter() {
			return getRuleContexts(Explicit_anonymous_function_parameterContext.class);
		}
		public Explicit_anonymous_function_parameterContext explicit_anonymous_function_parameter(int i) {
			return getRuleContext(Explicit_anonymous_function_parameterContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Explicit_anonymous_function_parameter_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_explicit_anonymous_function_parameter_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterExplicit_anonymous_function_parameter_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitExplicit_anonymous_function_parameter_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitExplicit_anonymous_function_parameter_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Explicit_anonymous_function_parameter_listContext explicit_anonymous_function_parameter_list() throws RecognitionException {
		Explicit_anonymous_function_parameter_listContext _localctx = new Explicit_anonymous_function_parameter_listContext(_ctx, getState());
		enterRule(_localctx, 108, RULE_explicit_anonymous_function_parameter_list);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1240);
			explicit_anonymous_function_parameter();
			setState(1245);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(1241);
				match(COMMA);
				setState(1242);
				explicit_anonymous_function_parameter();
				}
				}
				setState(1247);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Explicit_anonymous_function_parameterContext extends ParserRuleContext {
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Parameter_modifierContext parameter_modifier() {
			return getRuleContext(Parameter_modifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode PARAMS() { return getToken(CSharpParser.PARAMS, 0); }
		public Explicit_anonymous_function_parameterContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_explicit_anonymous_function_parameter; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterExplicit_anonymous_function_parameter(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitExplicit_anonymous_function_parameter(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitExplicit_anonymous_function_parameter(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Explicit_anonymous_function_parameterContext explicit_anonymous_function_parameter() throws RecognitionException {
		Explicit_anonymous_function_parameterContext _localctx = new Explicit_anonymous_function_parameterContext(_ctx, getState());
		enterRule(_localctx, 110, RULE_explicit_anonymous_function_parameter);
		int _la;
		try {
			setState(1267);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,121,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1249);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,117,_ctx) ) {
				case 1:
					{
					setState(1248);
					attributes();
					}
					break;
				}
				setState(1252);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,118,_ctx) ) {
				case 1:
					{
					setState(1251);
					parameter_modifier();
					}
					break;
				}
				setState(1254);
				type_();
				setState(1255);
				identifier();
				setState(1258);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==ASSIGNMENT) {
					{
					setState(1256);
					match(ASSIGNMENT);
					setState(1257);
					expression();
					}
				}

				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1261);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,120,_ctx) ) {
				case 1:
					{
					setState(1260);
					attributes();
					}
					break;
				}
				setState(1263);
				match(PARAMS);
				setState(1264);
				type_();
				setState(1265);
				identifier();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Implicit_anonymous_function_parameter_listContext extends ParserRuleContext {
		public List<Implicit_anonymous_function_parameterContext> implicit_anonymous_function_parameter() {
			return getRuleContexts(Implicit_anonymous_function_parameterContext.class);
		}
		public Implicit_anonymous_function_parameterContext implicit_anonymous_function_parameter(int i) {
			return getRuleContext(Implicit_anonymous_function_parameterContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Implicit_anonymous_function_parameter_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_implicit_anonymous_function_parameter_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterImplicit_anonymous_function_parameter_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitImplicit_anonymous_function_parameter_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitImplicit_anonymous_function_parameter_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Implicit_anonymous_function_parameter_listContext implicit_anonymous_function_parameter_list() throws RecognitionException {
		Implicit_anonymous_function_parameter_listContext _localctx = new Implicit_anonymous_function_parameter_listContext(_ctx, getState());
		enterRule(_localctx, 112, RULE_implicit_anonymous_function_parameter_list);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1269);
			implicit_anonymous_function_parameter();
			setState(1274);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(1270);
				match(COMMA);
				setState(1271);
				implicit_anonymous_function_parameter();
				}
				}
				setState(1276);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Implicit_anonymous_function_parameterContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Parameter_modifierContext parameter_modifier() {
			return getRuleContext(Parameter_modifierContext.class,0);
		}
		public Implicit_anonymous_function_parameterContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_implicit_anonymous_function_parameter; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterImplicit_anonymous_function_parameter(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitImplicit_anonymous_function_parameter(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitImplicit_anonymous_function_parameter(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Implicit_anonymous_function_parameterContext implicit_anonymous_function_parameter() throws RecognitionException {
		Implicit_anonymous_function_parameterContext _localctx = new Implicit_anonymous_function_parameterContext(_ctx, getState());
		enterRule(_localctx, 114, RULE_implicit_anonymous_function_parameter);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1278);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,123,_ctx) ) {
			case 1:
				{
				setState(1277);
				attributes();
				}
				break;
			}
			setState(1281);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,124,_ctx) ) {
			case 1:
				{
				setState(1280);
				parameter_modifier();
				}
				break;
			}
			setState(1283);
			identifier();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Anonymous_function_bodyContext extends ParserRuleContext {
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public Non_assignment_expressionContext non_assignment_expression() {
			return getRuleContext(Non_assignment_expressionContext.class,0);
		}
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Anonymous_function_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_anonymous_function_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAnonymous_function_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAnonymous_function_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAnonymous_function_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Anonymous_function_bodyContext anonymous_function_body() throws RecognitionException {
		Anonymous_function_bodyContext _localctx = new Anonymous_function_bodyContext(_ctx, getState());
		enterRule(_localctx, 116, RULE_anonymous_function_body);
		try {
			setState(1289);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,125,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1285);
				throwable_expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1286);
				match(REF);
				setState(1287);
				non_assignment_expression();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1288);
				block();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Query_expressionContext extends ParserRuleContext {
		public From_clauseContext from_clause() {
			return getRuleContext(From_clauseContext.class,0);
		}
		public Query_bodyContext query_body() {
			return getRuleContext(Query_bodyContext.class,0);
		}
		public Query_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_query_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterQuery_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitQuery_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitQuery_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Query_expressionContext query_expression() throws RecognitionException {
		Query_expressionContext _localctx = new Query_expressionContext(_ctx, getState());
		enterRule(_localctx, 118, RULE_query_expression);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1291);
			from_clause();
			setState(1292);
			query_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class From_clauseContext extends ParserRuleContext {
		public TerminalNode FROM() { return getToken(CSharpParser.FROM, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode IN() { return getToken(CSharpParser.IN, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public From_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_from_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFrom_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFrom_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFrom_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final From_clauseContext from_clause() throws RecognitionException {
		From_clauseContext _localctx = new From_clauseContext(_ctx, getState());
		enterRule(_localctx, 120, RULE_from_clause);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1294);
			match(FROM);
			setState(1296);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,126,_ctx) ) {
			case 1:
				{
				setState(1295);
				type_();
				}
				break;
			}
			setState(1298);
			identifier();
			setState(1299);
			match(IN);
			setState(1300);
			expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Query_bodyContext extends ParserRuleContext {
		public Select_or_group_clauseContext select_or_group_clause() {
			return getRuleContext(Select_or_group_clauseContext.class,0);
		}
		public List<Query_body_clauseContext> query_body_clause() {
			return getRuleContexts(Query_body_clauseContext.class);
		}
		public Query_body_clauseContext query_body_clause(int i) {
			return getRuleContext(Query_body_clauseContext.class,i);
		}
		public Query_continuationContext query_continuation() {
			return getRuleContext(Query_continuationContext.class,0);
		}
		public Query_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_query_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterQuery_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitQuery_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitQuery_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Query_bodyContext query_body() throws RecognitionException {
		Query_bodyContext _localctx = new Query_bodyContext(_ctx, getState());
		enterRule(_localctx, 122, RULE_query_body);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1305);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (((((_la - 54)) & ~0x3f) == 0 && ((1L << (_la - 54)) & -9223372036846374911L) != 0)) {
				{
				{
				setState(1302);
				query_body_clause();
				}
				}
				setState(1307);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(1308);
			select_or_group_clause();
			setState(1310);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,128,_ctx) ) {
			case 1:
				{
				setState(1309);
				query_continuation();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Query_body_clauseContext extends ParserRuleContext {
		public From_clauseContext from_clause() {
			return getRuleContext(From_clauseContext.class,0);
		}
		public Let_clauseContext let_clause() {
			return getRuleContext(Let_clauseContext.class,0);
		}
		public Where_clauseContext where_clause() {
			return getRuleContext(Where_clauseContext.class,0);
		}
		public Combined_join_clauseContext combined_join_clause() {
			return getRuleContext(Combined_join_clauseContext.class,0);
		}
		public Orderby_clauseContext orderby_clause() {
			return getRuleContext(Orderby_clauseContext.class,0);
		}
		public Query_body_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_query_body_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterQuery_body_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitQuery_body_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitQuery_body_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Query_body_clauseContext query_body_clause() throws RecognitionException {
		Query_body_clauseContext _localctx = new Query_body_clauseContext(_ctx, getState());
		enterRule(_localctx, 124, RULE_query_body_clause);
		try {
			setState(1317);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case FROM:
				enterOuterAlt(_localctx, 1);
				{
				setState(1312);
				from_clause();
				}
				break;
			case LET:
				enterOuterAlt(_localctx, 2);
				{
				setState(1313);
				let_clause();
				}
				break;
			case WHERE:
				enterOuterAlt(_localctx, 3);
				{
				setState(1314);
				where_clause();
				}
				break;
			case JOIN:
				enterOuterAlt(_localctx, 4);
				{
				setState(1315);
				combined_join_clause();
				}
				break;
			case ORDERBY:
				enterOuterAlt(_localctx, 5);
				{
				setState(1316);
				orderby_clause();
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Let_clauseContext extends ParserRuleContext {
		public TerminalNode LET() { return getToken(CSharpParser.LET, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Let_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_let_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLet_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLet_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLet_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Let_clauseContext let_clause() throws RecognitionException {
		Let_clauseContext _localctx = new Let_clauseContext(_ctx, getState());
		enterRule(_localctx, 126, RULE_let_clause);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1319);
			match(LET);
			setState(1320);
			identifier();
			setState(1321);
			match(ASSIGNMENT);
			setState(1322);
			expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Where_clauseContext extends ParserRuleContext {
		public TerminalNode WHERE() { return getToken(CSharpParser.WHERE, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Where_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_where_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterWhere_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitWhere_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitWhere_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Where_clauseContext where_clause() throws RecognitionException {
		Where_clauseContext _localctx = new Where_clauseContext(_ctx, getState());
		enterRule(_localctx, 128, RULE_where_clause);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1324);
			match(WHERE);
			setState(1325);
			expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Combined_join_clauseContext extends ParserRuleContext {
		public TerminalNode JOIN() { return getToken(CSharpParser.JOIN, 0); }
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public TerminalNode IN() { return getToken(CSharpParser.IN, 0); }
		public List<ExpressionContext> expression() {
			return getRuleContexts(ExpressionContext.class);
		}
		public ExpressionContext expression(int i) {
			return getRuleContext(ExpressionContext.class,i);
		}
		public TerminalNode ON() { return getToken(CSharpParser.ON, 0); }
		public TerminalNode EQUALS() { return getToken(CSharpParser.EQUALS, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode INTO() { return getToken(CSharpParser.INTO, 0); }
		public Combined_join_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_combined_join_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCombined_join_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCombined_join_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCombined_join_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Combined_join_clauseContext combined_join_clause() throws RecognitionException {
		Combined_join_clauseContext _localctx = new Combined_join_clauseContext(_ctx, getState());
		enterRule(_localctx, 130, RULE_combined_join_clause);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1327);
			match(JOIN);
			setState(1329);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,130,_ctx) ) {
			case 1:
				{
				setState(1328);
				type_();
				}
				break;
			}
			setState(1331);
			identifier();
			setState(1332);
			match(IN);
			setState(1333);
			expression();
			setState(1334);
			match(ON);
			setState(1335);
			expression();
			setState(1336);
			match(EQUALS);
			setState(1337);
			expression();
			setState(1340);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==INTO) {
				{
				setState(1338);
				match(INTO);
				setState(1339);
				identifier();
				}
			}

			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Orderby_clauseContext extends ParserRuleContext {
		public TerminalNode ORDERBY() { return getToken(CSharpParser.ORDERBY, 0); }
		public List<OrderingContext> ordering() {
			return getRuleContexts(OrderingContext.class);
		}
		public OrderingContext ordering(int i) {
			return getRuleContext(OrderingContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Orderby_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_orderby_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterOrderby_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitOrderby_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitOrderby_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Orderby_clauseContext orderby_clause() throws RecognitionException {
		Orderby_clauseContext _localctx = new Orderby_clauseContext(_ctx, getState());
		enterRule(_localctx, 132, RULE_orderby_clause);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1342);
			match(ORDERBY);
			setState(1343);
			ordering();
			setState(1348);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(1344);
				match(COMMA);
				setState(1345);
				ordering();
				}
				}
				setState(1350);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class OrderingContext extends ParserRuleContext {
		public Token dir;
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode ASCENDING() { return getToken(CSharpParser.ASCENDING, 0); }
		public TerminalNode DESCENDING() { return getToken(CSharpParser.DESCENDING, 0); }
		public OrderingContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_ordering; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterOrdering(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitOrdering(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitOrdering(this);
			else return visitor.visitChildren(this);
		}
	}

	public final OrderingContext ordering() throws RecognitionException {
		OrderingContext _localctx = new OrderingContext(_ctx, getState());
		enterRule(_localctx, 134, RULE_ordering);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1351);
			expression();
			setState(1353);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==ASCENDING || _la==DESCENDING) {
				{
				setState(1352);
				((OrderingContext)_localctx).dir = _input.LT(1);
				_la = _input.LA(1);
				if ( !(_la==ASCENDING || _la==DESCENDING) ) {
					((OrderingContext)_localctx).dir = (Token)_errHandler.recoverInline(this);
				}
				else {
					if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
					_errHandler.reportMatch(this);
					consume();
				}
				}
			}

			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Select_or_group_clauseContext extends ParserRuleContext {
		public TerminalNode SELECT() { return getToken(CSharpParser.SELECT, 0); }
		public List<ExpressionContext> expression() {
			return getRuleContexts(ExpressionContext.class);
		}
		public ExpressionContext expression(int i) {
			return getRuleContext(ExpressionContext.class,i);
		}
		public TerminalNode GROUP() { return getToken(CSharpParser.GROUP, 0); }
		public TerminalNode BY() { return getToken(CSharpParser.BY, 0); }
		public Select_or_group_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_select_or_group_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSelect_or_group_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSelect_or_group_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSelect_or_group_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Select_or_group_clauseContext select_or_group_clause() throws RecognitionException {
		Select_or_group_clauseContext _localctx = new Select_or_group_clauseContext(_ctx, getState());
		enterRule(_localctx, 136, RULE_select_or_group_clause);
		try {
			setState(1362);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case SELECT:
				enterOuterAlt(_localctx, 1);
				{
				setState(1355);
				match(SELECT);
				setState(1356);
				expression();
				}
				break;
			case GROUP:
				enterOuterAlt(_localctx, 2);
				{
				setState(1357);
				match(GROUP);
				setState(1358);
				expression();
				setState(1359);
				match(BY);
				setState(1360);
				expression();
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Query_continuationContext extends ParserRuleContext {
		public TerminalNode INTO() { return getToken(CSharpParser.INTO, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Query_bodyContext query_body() {
			return getRuleContext(Query_bodyContext.class,0);
		}
		public Query_continuationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_query_continuation; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterQuery_continuation(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitQuery_continuation(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitQuery_continuation(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Query_continuationContext query_continuation() throws RecognitionException {
		Query_continuationContext _localctx = new Query_continuationContext(_ctx, getState());
		enterRule(_localctx, 138, RULE_query_continuation);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1364);
			match(INTO);
			setState(1365);
			identifier();
			setState(1366);
			query_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class StatementContext extends ParserRuleContext {
		public Labeled_StatementContext labeled_Statement() {
			return getRuleContext(Labeled_StatementContext.class,0);
		}
		public DeclarationStatementContext declarationStatement() {
			return getRuleContext(DeclarationStatementContext.class,0);
		}
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public StatementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_statement; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitStatement(this);
			else return visitor.visitChildren(this);
		}
	}

	public final StatementContext statement() throws RecognitionException {
		StatementContext _localctx = new StatementContext(_ctx, getState());
		enterRule(_localctx, 140, RULE_statement);
		try {
			setState(1372);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,135,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1368);
				labeled_Statement();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1369);
				declarationStatement();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1370);
				if (!(this.IsNotLocalDeclaration())) throw new FailedPredicateException(this, "this.IsNotLocalDeclaration()");
				setState(1371);
				embedded_statement();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class DeclarationStatementContext extends ParserRuleContext {
		public Local_variable_declarationContext local_variable_declaration() {
			return getRuleContext(Local_variable_declarationContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Local_constant_declarationContext local_constant_declaration() {
			return getRuleContext(Local_constant_declarationContext.class,0);
		}
		public Local_function_declarationContext local_function_declaration() {
			return getRuleContext(Local_function_declarationContext.class,0);
		}
		public DeclarationStatementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_declarationStatement; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterDeclarationStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitDeclarationStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitDeclarationStatement(this);
			else return visitor.visitChildren(this);
		}
	}

	public final DeclarationStatementContext declarationStatement() throws RecognitionException {
		DeclarationStatementContext _localctx = new DeclarationStatementContext(_ctx, getState());
		enterRule(_localctx, 142, RULE_declarationStatement);
		try {
			setState(1381);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,136,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1374);
				local_variable_declaration();
				setState(1375);
				match(SEMICOLON);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1377);
				local_constant_declaration();
				setState(1378);
				match(SEMICOLON);
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1380);
				local_function_declaration();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_function_declarationContext extends ParserRuleContext {
		public Local_function_headerContext local_function_header() {
			return getRuleContext(Local_function_headerContext.class,0);
		}
		public Local_function_bodyContext local_function_body() {
			return getRuleContext(Local_function_bodyContext.class,0);
		}
		public Local_function_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_function_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_function_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_function_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_function_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_function_declarationContext local_function_declaration() throws RecognitionException {
		Local_function_declarationContext _localctx = new Local_function_declarationContext(_ctx, getState());
		enterRule(_localctx, 144, RULE_local_function_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1383);
			local_function_header();
			setState(1384);
			local_function_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_function_headerContext extends ParserRuleContext {
		public Return_typeContext return_type() {
			return getRuleContext(Return_typeContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Local_function_modifiersContext local_function_modifiers() {
			return getRuleContext(Local_function_modifiersContext.class,0);
		}
		public Type_parameter_listContext type_parameter_list() {
			return getRuleContext(Type_parameter_listContext.class,0);
		}
		public Formal_parameter_listContext formal_parameter_list() {
			return getRuleContext(Formal_parameter_listContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public Local_function_headerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_function_header; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_function_header(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_function_header(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_function_header(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_function_headerContext local_function_header() throws RecognitionException {
		Local_function_headerContext _localctx = new Local_function_headerContext(_ctx, getState());
		enterRule(_localctx, 146, RULE_local_function_header);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1387);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,137,_ctx) ) {
			case 1:
				{
				setState(1386);
				attributes();
				}
				break;
			}
			setState(1390);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,138,_ctx) ) {
			case 1:
				{
				setState(1389);
				local_function_modifiers();
				}
				break;
			}
			setState(1392);
			return_type();
			setState(1393);
			identifier();
			setState(1395);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(1394);
				type_parameter_list();
				}
			}

			setState(1397);
			match(OPEN_PARENS);
			setState(1399);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,140,_ctx) ) {
			case 1:
				{
				setState(1398);
				formal_parameter_list();
				}
				break;
			}
			setState(1401);
			match(CLOSE_PARENS);
			setState(1403);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(1402);
				type_parameter_constraints_clauses();
				}
			}

			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_function_modifiersContext extends ParserRuleContext {
		public List<TerminalNode> ASYNC() { return getTokens(CSharpParser.ASYNC); }
		public TerminalNode ASYNC(int i) {
			return getToken(CSharpParser.ASYNC, i);
		}
		public List<TerminalNode> UNSAFE() { return getTokens(CSharpParser.UNSAFE); }
		public TerminalNode UNSAFE(int i) {
			return getToken(CSharpParser.UNSAFE, i);
		}
		public List<TerminalNode> STATIC() { return getTokens(CSharpParser.STATIC); }
		public TerminalNode STATIC(int i) {
			return getToken(CSharpParser.STATIC, i);
		}
		public List<TerminalNode> EXTERN() { return getTokens(CSharpParser.EXTERN); }
		public TerminalNode EXTERN(int i) {
			return getToken(CSharpParser.EXTERN, i);
		}
		public Local_function_modifiersContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_function_modifiers; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_function_modifiers(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_function_modifiers(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_function_modifiers(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_function_modifiersContext local_function_modifiers() throws RecognitionException {
		Local_function_modifiersContext _localctx = new Local_function_modifiersContext(_ctx, getState());
		enterRule(_localctx, 148, RULE_local_function_modifiers);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1406); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(1405);
					_la = _input.LA(1);
					if ( !(_la==ASYNC || _la==EXTERN || _la==STATIC || _la==UNSAFE) ) {
					_errHandler.recoverInline(this);
					}
					else {
						if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
						_errHandler.reportMatch(this);
						consume();
					}
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(1408); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,142,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_function_bodyContext extends ParserRuleContext {
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Local_function_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_function_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_function_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_function_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_function_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_function_bodyContext local_function_body() throws RecognitionException {
		Local_function_bodyContext _localctx = new Local_function_bodyContext(_ctx, getState());
		enterRule(_localctx, 150, RULE_local_function_body);
		try {
			setState(1416);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				enterOuterAlt(_localctx, 1);
				{
				setState(1410);
				block();
				}
				break;
			case ASSIGNMENT:
				enterOuterAlt(_localctx, 2);
				{
				setState(1411);
				right_arrow();
				setState(1412);
				throwable_expression();
				setState(1413);
				match(SEMICOLON);
				}
				break;
			case SEMICOLON:
				enterOuterAlt(_localctx, 3);
				{
				setState(1415);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Labeled_StatementContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public StatementContext statement() {
			return getRuleContext(StatementContext.class,0);
		}
		public Labeled_StatementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_labeled_Statement; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLabeled_Statement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLabeled_Statement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLabeled_Statement(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Labeled_StatementContext labeled_Statement() throws RecognitionException {
		Labeled_StatementContext _localctx = new Labeled_StatementContext(_ctx, getState());
		enterRule(_localctx, 152, RULE_labeled_Statement);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1418);
			identifier();
			setState(1419);
			match(COLON);
			setState(1420);
			statement();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Embedded_statementContext extends ParserRuleContext {
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Simple_embedded_statementContext simple_embedded_statement() {
			return getRuleContext(Simple_embedded_statementContext.class,0);
		}
		public Embedded_statementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_embedded_statement; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterEmbedded_statement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitEmbedded_statement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitEmbedded_statement(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Embedded_statementContext embedded_statement() throws RecognitionException {
		Embedded_statementContext _localctx = new Embedded_statementContext(_ctx, getState());
		enterRule(_localctx, 154, RULE_embedded_statement);
		try {
			setState(1424);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,144,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1422);
				block();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1423);
				simple_embedded_statement();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Simple_embedded_statementContext extends ParserRuleContext {
		public Simple_embedded_statementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_simple_embedded_statement; }
	 
		public Simple_embedded_statementContext() { }
		public void copyFrom(Simple_embedded_statementContext ctx) {
			super.copyFrom(ctx);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class TryStatementContext extends Simple_embedded_statementContext {
		public TerminalNode TRY() { return getToken(CSharpParser.TRY, 0); }
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Catch_clausesContext catch_clauses() {
			return getRuleContext(Catch_clausesContext.class,0);
		}
		public Finally_clauseContext finally_clause() {
			return getRuleContext(Finally_clauseContext.class,0);
		}
		public TryStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterTryStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitTryStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitTryStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class CheckedStatementContext extends Simple_embedded_statementContext {
		public TerminalNode CHECKED() { return getToken(CSharpParser.CHECKED, 0); }
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public CheckedStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCheckedStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCheckedStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCheckedStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ThrowStatementContext extends Simple_embedded_statementContext {
		public TerminalNode THROW() { return getToken(CSharpParser.THROW, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public ThrowStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterThrowStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitThrowStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitThrowStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class TheEmptyStatementContext extends Simple_embedded_statementContext {
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public TheEmptyStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterTheEmptyStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitTheEmptyStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitTheEmptyStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class UnsafeStatementContext extends Simple_embedded_statementContext {
		public TerminalNode UNSAFE() { return getToken(CSharpParser.UNSAFE, 0); }
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public UnsafeStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUnsafeStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUnsafeStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUnsafeStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ForStatementContext extends Simple_embedded_statementContext {
		public TerminalNode FOR() { return getToken(CSharpParser.FOR, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public List<TerminalNode> SEMICOLON() { return getTokens(CSharpParser.SEMICOLON); }
		public TerminalNode SEMICOLON(int i) {
			return getToken(CSharpParser.SEMICOLON, i);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public For_initializerContext for_initializer() {
			return getRuleContext(For_initializerContext.class,0);
		}
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public For_iteratorContext for_iterator() {
			return getRuleContext(For_iteratorContext.class,0);
		}
		public ForStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterForStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitForStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitForStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class BreakStatementContext extends Simple_embedded_statementContext {
		public TerminalNode BREAK() { return getToken(CSharpParser.BREAK, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public BreakStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterBreakStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitBreakStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitBreakStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class IfStatementContext extends Simple_embedded_statementContext {
		public TerminalNode IF() { return getToken(CSharpParser.IF, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public List<If_bodyContext> if_body() {
			return getRuleContexts(If_bodyContext.class);
		}
		public If_bodyContext if_body(int i) {
			return getRuleContext(If_bodyContext.class,i);
		}
		public TerminalNode ELSE() { return getToken(CSharpParser.ELSE, 0); }
		public IfStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterIfStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitIfStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitIfStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ReturnStatementContext extends Simple_embedded_statementContext {
		public TerminalNode RETURN() { return getToken(CSharpParser.RETURN, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public ReturnStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterReturnStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitReturnStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitReturnStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class GotoStatementContext extends Simple_embedded_statementContext {
		public TerminalNode GOTO() { return getToken(CSharpParser.GOTO, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode CASE() { return getToken(CSharpParser.CASE, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode DEFAULT() { return getToken(CSharpParser.DEFAULT, 0); }
		public GotoStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterGotoStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitGotoStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitGotoStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class SwitchStatementContext extends Simple_embedded_statementContext {
		public TerminalNode SWITCH() { return getToken(CSharpParser.SWITCH, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Switch_governing_expressionContext switch_governing_expression() {
			return getRuleContext(Switch_governing_expressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<Switch_sectionContext> switch_section() {
			return getRuleContexts(Switch_sectionContext.class);
		}
		public Switch_sectionContext switch_section(int i) {
			return getRuleContext(Switch_sectionContext.class,i);
		}
		public SwitchStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitchStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitchStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitchStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class FixedStatementContext extends Simple_embedded_statementContext {
		public TerminalNode FIXED() { return getToken(CSharpParser.FIXED, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Pointer_typeContext pointer_type() {
			return getRuleContext(Pointer_typeContext.class,0);
		}
		public Fixed_pointer_declaratorsContext fixed_pointer_declarators() {
			return getRuleContext(Fixed_pointer_declaratorsContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public FixedStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFixedStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFixedStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFixedStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class WhileStatementContext extends Simple_embedded_statementContext {
		public TerminalNode WHILE() { return getToken(CSharpParser.WHILE, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public WhileStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterWhileStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitWhileStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitWhileStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class DoStatementContext extends Simple_embedded_statementContext {
		public TerminalNode DO() { return getToken(CSharpParser.DO, 0); }
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public TerminalNode WHILE() { return getToken(CSharpParser.WHILE, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public DoStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterDoStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitDoStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitDoStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ForeachStatementContext extends Simple_embedded_statementContext {
		public TerminalNode FOREACH() { return getToken(CSharpParser.FOREACH, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Foreach_variableContext foreach_variable() {
			return getRuleContext(Foreach_variableContext.class,0);
		}
		public TerminalNode IN() { return getToken(CSharpParser.IN, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public TerminalNode AWAIT() { return getToken(CSharpParser.AWAIT, 0); }
		public ForeachStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterForeachStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitForeachStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitForeachStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class UncheckedStatementContext extends Simple_embedded_statementContext {
		public TerminalNode UNCHECKED() { return getToken(CSharpParser.UNCHECKED, 0); }
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public UncheckedStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUncheckedStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUncheckedStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUncheckedStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ExpressionStatementContext extends Simple_embedded_statementContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public ExpressionStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterExpressionStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitExpressionStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitExpressionStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ContinueStatementContext extends Simple_embedded_statementContext {
		public TerminalNode CONTINUE() { return getToken(CSharpParser.CONTINUE, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public ContinueStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterContinueStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitContinueStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitContinueStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class UsingStatementContext extends Simple_embedded_statementContext {
		public TerminalNode USING() { return getToken(CSharpParser.USING, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Resource_acquisitionContext resource_acquisition() {
			return getRuleContext(Resource_acquisitionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public TerminalNode AWAIT() { return getToken(CSharpParser.AWAIT, 0); }
		public UsingStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUsingStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUsingStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUsingStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class ForeachDeconstructStatementContext extends Simple_embedded_statementContext {
		public TerminalNode FOREACH() { return getToken(CSharpParser.FOREACH, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Foreach_deconstructionContext foreach_deconstruction() {
			return getRuleContext(Foreach_deconstructionContext.class,0);
		}
		public TerminalNode IN() { return getToken(CSharpParser.IN, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public TerminalNode AWAIT() { return getToken(CSharpParser.AWAIT, 0); }
		public ForeachDeconstructStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterForeachDeconstructStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitForeachDeconstructStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitForeachDeconstructStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class LockStatementContext extends Simple_embedded_statementContext {
		public TerminalNode LOCK() { return getToken(CSharpParser.LOCK, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Embedded_statementContext embedded_statement() {
			return getRuleContext(Embedded_statementContext.class,0);
		}
		public LockStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLockStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLockStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLockStatement(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class YieldStatementContext extends Simple_embedded_statementContext {
		public TerminalNode YIELD() { return getToken(CSharpParser.YIELD, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public TerminalNode RETURN() { return getToken(CSharpParser.RETURN, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode BREAK() { return getToken(CSharpParser.BREAK, 0); }
		public YieldStatementContext(Simple_embedded_statementContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterYieldStatement(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitYieldStatement(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitYieldStatement(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Simple_embedded_statementContext simple_embedded_statement() throws RecognitionException {
		Simple_embedded_statementContext _localctx = new Simple_embedded_statementContext(_ctx, getState());
		enterRule(_localctx, 156, RULE_simple_embedded_statement);
		int _la;
		try {
			setState(1579);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,162,_ctx) ) {
			case 1:
				_localctx = new TheEmptyStatementContext(_localctx);
				enterOuterAlt(_localctx, 1);
				{
				setState(1426);
				match(SEMICOLON);
				}
				break;
			case 2:
				_localctx = new ExpressionStatementContext(_localctx);
				enterOuterAlt(_localctx, 2);
				{
				setState(1427);
				expression();
				setState(1428);
				match(SEMICOLON);
				}
				break;
			case 3:
				_localctx = new IfStatementContext(_localctx);
				enterOuterAlt(_localctx, 3);
				{
				setState(1430);
				match(IF);
				setState(1431);
				match(OPEN_PARENS);
				setState(1432);
				expression();
				setState(1433);
				match(CLOSE_PARENS);
				setState(1434);
				if_body();
				setState(1438);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,145,_ctx) ) {
				case 1:
					{
					setState(1435);
					match(ELSE);
					setState(1436);
					if_body();
					}
					break;
				case 2:
					{
					setState(1437);
					if (!(this.IsNotElse())) throw new FailedPredicateException(this, "this.IsNotElse()");
					}
					break;
				}
				}
				break;
			case 4:
				_localctx = new SwitchStatementContext(_localctx);
				enterOuterAlt(_localctx, 4);
				{
				setState(1440);
				match(SWITCH);
				setState(1441);
				match(OPEN_PARENS);
				setState(1442);
				switch_governing_expression();
				setState(1443);
				match(CLOSE_PARENS);
				setState(1444);
				match(OPEN_BRACE);
				setState(1448);
				_errHandler.sync(this);
				_la = _input.LA(1);
				while (_la==CASE || _la==DEFAULT) {
					{
					{
					setState(1445);
					switch_section();
					}
					}
					setState(1450);
					_errHandler.sync(this);
					_la = _input.LA(1);
				}
				setState(1451);
				match(CLOSE_BRACE);
				}
				break;
			case 5:
				_localctx = new WhileStatementContext(_localctx);
				enterOuterAlt(_localctx, 5);
				{
				setState(1453);
				match(WHILE);
				setState(1454);
				match(OPEN_PARENS);
				setState(1455);
				expression();
				setState(1456);
				match(CLOSE_PARENS);
				setState(1457);
				embedded_statement();
				}
				break;
			case 6:
				_localctx = new DoStatementContext(_localctx);
				enterOuterAlt(_localctx, 6);
				{
				setState(1459);
				match(DO);
				setState(1460);
				embedded_statement();
				setState(1461);
				match(WHILE);
				setState(1462);
				match(OPEN_PARENS);
				setState(1463);
				expression();
				setState(1464);
				match(CLOSE_PARENS);
				setState(1465);
				match(SEMICOLON);
				}
				break;
			case 7:
				_localctx = new ForStatementContext(_localctx);
				enterOuterAlt(_localctx, 7);
				{
				setState(1467);
				match(FOR);
				setState(1468);
				match(OPEN_PARENS);
				setState(1470);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,147,_ctx) ) {
				case 1:
					{
					setState(1469);
					for_initializer();
					}
					break;
				}
				setState(1472);
				match(SEMICOLON);
				setState(1474);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,148,_ctx) ) {
				case 1:
					{
					setState(1473);
					expression();
					}
					break;
				}
				setState(1476);
				match(SEMICOLON);
				setState(1478);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,149,_ctx) ) {
				case 1:
					{
					setState(1477);
					for_iterator();
					}
					break;
				}
				setState(1480);
				match(CLOSE_PARENS);
				setState(1481);
				embedded_statement();
				}
				break;
			case 8:
				_localctx = new ForeachStatementContext(_localctx);
				enterOuterAlt(_localctx, 8);
				{
				setState(1483);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==AWAIT) {
					{
					setState(1482);
					match(AWAIT);
					}
				}

				setState(1485);
				match(FOREACH);
				setState(1486);
				match(OPEN_PARENS);
				setState(1487);
				foreach_variable();
				setState(1488);
				match(IN);
				setState(1489);
				expression();
				setState(1490);
				match(CLOSE_PARENS);
				setState(1491);
				embedded_statement();
				}
				break;
			case 9:
				_localctx = new ForeachDeconstructStatementContext(_localctx);
				enterOuterAlt(_localctx, 9);
				{
				setState(1494);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==AWAIT) {
					{
					setState(1493);
					match(AWAIT);
					}
				}

				setState(1496);
				match(FOREACH);
				setState(1497);
				match(OPEN_PARENS);
				setState(1498);
				foreach_deconstruction();
				setState(1499);
				match(IN);
				setState(1500);
				expression();
				setState(1501);
				match(CLOSE_PARENS);
				setState(1502);
				embedded_statement();
				}
				break;
			case 10:
				_localctx = new BreakStatementContext(_localctx);
				enterOuterAlt(_localctx, 10);
				{
				setState(1504);
				match(BREAK);
				setState(1506);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,152,_ctx) ) {
				case 1:
					{
					setState(1505);
					identifier();
					}
					break;
				}
				setState(1508);
				match(SEMICOLON);
				}
				break;
			case 11:
				_localctx = new ContinueStatementContext(_localctx);
				enterOuterAlt(_localctx, 11);
				{
				setState(1509);
				match(CONTINUE);
				setState(1511);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,153,_ctx) ) {
				case 1:
					{
					setState(1510);
					identifier();
					}
					break;
				}
				setState(1513);
				match(SEMICOLON);
				}
				break;
			case 12:
				_localctx = new GotoStatementContext(_localctx);
				enterOuterAlt(_localctx, 12);
				{
				setState(1514);
				match(GOTO);
				setState(1519);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,154,_ctx) ) {
				case 1:
					{
					setState(1515);
					identifier();
					}
					break;
				case 2:
					{
					setState(1516);
					match(CASE);
					setState(1517);
					expression();
					}
					break;
				case 3:
					{
					setState(1518);
					match(DEFAULT);
					}
					break;
				}
				setState(1521);
				match(SEMICOLON);
				}
				break;
			case 13:
				_localctx = new ReturnStatementContext(_localctx);
				enterOuterAlt(_localctx, 13);
				{
				setState(1522);
				match(RETURN);
				setState(1527);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,156,_ctx) ) {
				case 1:
					{
					setState(1524);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,155,_ctx) ) {
					case 1:
						{
						setState(1523);
						match(REF);
						}
						break;
					}
					setState(1526);
					expression();
					}
					break;
				}
				setState(1529);
				match(SEMICOLON);
				}
				break;
			case 14:
				_localctx = new ThrowStatementContext(_localctx);
				enterOuterAlt(_localctx, 14);
				{
				setState(1530);
				match(THROW);
				setState(1532);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,157,_ctx) ) {
				case 1:
					{
					setState(1531);
					expression();
					}
					break;
				}
				setState(1534);
				match(SEMICOLON);
				}
				break;
			case 15:
				_localctx = new TryStatementContext(_localctx);
				enterOuterAlt(_localctx, 15);
				{
				setState(1535);
				match(TRY);
				setState(1536);
				block();
				setState(1542);
				_errHandler.sync(this);
				switch (_input.LA(1)) {
				case CATCH:
					{
					setState(1537);
					catch_clauses();
					setState(1539);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,158,_ctx) ) {
					case 1:
						{
						setState(1538);
						finally_clause();
						}
						break;
					}
					}
					break;
				case FINALLY:
					{
					setState(1541);
					finally_clause();
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				}
				break;
			case 16:
				_localctx = new CheckedStatementContext(_localctx);
				enterOuterAlt(_localctx, 16);
				{
				setState(1544);
				match(CHECKED);
				setState(1545);
				block();
				}
				break;
			case 17:
				_localctx = new UncheckedStatementContext(_localctx);
				enterOuterAlt(_localctx, 17);
				{
				setState(1546);
				match(UNCHECKED);
				setState(1547);
				block();
				}
				break;
			case 18:
				_localctx = new LockStatementContext(_localctx);
				enterOuterAlt(_localctx, 18);
				{
				setState(1548);
				match(LOCK);
				setState(1549);
				match(OPEN_PARENS);
				setState(1550);
				expression();
				setState(1551);
				match(CLOSE_PARENS);
				setState(1552);
				embedded_statement();
				}
				break;
			case 19:
				_localctx = new UsingStatementContext(_localctx);
				enterOuterAlt(_localctx, 19);
				{
				setState(1555);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==AWAIT) {
					{
					setState(1554);
					match(AWAIT);
					}
				}

				setState(1557);
				match(USING);
				setState(1558);
				match(OPEN_PARENS);
				setState(1559);
				resource_acquisition();
				setState(1560);
				match(CLOSE_PARENS);
				setState(1561);
				embedded_statement();
				}
				break;
			case 20:
				_localctx = new YieldStatementContext(_localctx);
				enterOuterAlt(_localctx, 20);
				{
				setState(1563);
				match(YIELD);
				setState(1567);
				_errHandler.sync(this);
				switch (_input.LA(1)) {
				case RETURN:
					{
					setState(1564);
					match(RETURN);
					setState(1565);
					expression();
					}
					break;
				case BREAK:
					{
					setState(1566);
					match(BREAK);
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(1569);
				match(SEMICOLON);
				}
				break;
			case 21:
				_localctx = new UnsafeStatementContext(_localctx);
				enterOuterAlt(_localctx, 21);
				{
				setState(1570);
				match(UNSAFE);
				setState(1571);
				block();
				}
				break;
			case 22:
				_localctx = new FixedStatementContext(_localctx);
				enterOuterAlt(_localctx, 22);
				{
				setState(1572);
				match(FIXED);
				setState(1573);
				match(OPEN_PARENS);
				setState(1574);
				pointer_type();
				setState(1575);
				fixed_pointer_declarators();
				setState(1576);
				match(CLOSE_PARENS);
				setState(1577);
				embedded_statement();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Switch_governing_expressionContext extends ParserRuleContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public List<Tuple_element_expressionContext> tuple_element_expression() {
			return getRuleContexts(Tuple_element_expressionContext.class);
		}
		public Tuple_element_expressionContext tuple_element_expression(int i) {
			return getRuleContext(Tuple_element_expressionContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Switch_governing_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_switch_governing_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitch_governing_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitch_governing_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitch_governing_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Switch_governing_expressionContext switch_governing_expression() throws RecognitionException {
		Switch_governing_expressionContext _localctx = new Switch_governing_expressionContext(_ctx, getState());
		enterRule(_localctx, 158, RULE_switch_governing_expression);
		int _la;
		try {
			setState(1589);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,164,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1581);
				expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1582);
				tuple_element_expression();
				setState(1585); 
				_errHandler.sync(this);
				_la = _input.LA(1);
				do {
					{
					{
					setState(1583);
					match(COMMA);
					setState(1584);
					tuple_element_expression();
					}
					}
					setState(1587); 
					_errHandler.sync(this);
					_la = _input.LA(1);
				} while ( _la==COMMA );
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Foreach_variableContext extends ParserRuleContext {
		public Local_variable_typeContext local_variable_type() {
			return getRuleContext(Local_variable_typeContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public Foreach_variableContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_foreach_variable; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterForeach_variable(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitForeach_variable(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitForeach_variable(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Foreach_variableContext foreach_variable() throws RecognitionException {
		Foreach_variableContext _localctx = new Foreach_variableContext(_ctx, getState());
		enterRule(_localctx, 160, RULE_foreach_variable);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1597);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,166,_ctx) ) {
			case 1:
				{
				setState(1591);
				match(REF);
				setState(1593);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,165,_ctx) ) {
				case 1:
					{
					setState(1592);
					match(READONLY);
					}
					break;
				}
				}
				break;
			case 2:
				{
				setState(1595);
				match(READONLY);
				setState(1596);
				match(REF);
				}
				break;
			}
			setState(1599);
			local_variable_type();
			setState(1600);
			identifier();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Foreach_deconstructionContext extends ParserRuleContext {
		public TerminalNode VAR() { return getToken(CSharpParser.VAR, 0); }
		public Parenthesized_variable_designationContext parenthesized_variable_designation() {
			return getRuleContext(Parenthesized_variable_designationContext.class,0);
		}
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Foreach_deconstructionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_foreach_deconstruction; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterForeach_deconstruction(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitForeach_deconstruction(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitForeach_deconstruction(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Foreach_deconstructionContext foreach_deconstruction() throws RecognitionException {
		Foreach_deconstructionContext _localctx = new Foreach_deconstructionContext(_ctx, getState());
		enterRule(_localctx, 162, RULE_foreach_deconstruction);
		try {
			setState(1606);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,167,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1602);
				match(VAR);
				setState(1603);
				parenthesized_variable_designation();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1604);
				if (!(this.IsNotVar())) throw new FailedPredicateException(this, "this.IsNotVar()");
				setState(1605);
				expression();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class BlockContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Statement_listContext statement_list() {
			return getRuleContext(Statement_listContext.class,0);
		}
		public BlockContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_block; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterBlock(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitBlock(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitBlock(this);
			else return visitor.visitChildren(this);
		}
	}

	public final BlockContext block() throws RecognitionException {
		BlockContext _localctx = new BlockContext(_ctx, getState());
		enterRule(_localctx, 164, RULE_block);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1608);
			match(OPEN_BRACE);
			setState(1610);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,168,_ctx) ) {
			case 1:
				{
				setState(1609);
				statement_list();
				}
				break;
			}
			setState(1612);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_variable_declarationContext extends ParserRuleContext {
		public Local_variable_typeContext local_variable_type() {
			return getRuleContext(Local_variable_typeContext.class,0);
		}
		public List<Local_variable_declaratorContext> local_variable_declarator() {
			return getRuleContexts(Local_variable_declaratorContext.class);
		}
		public Local_variable_declaratorContext local_variable_declarator(int i) {
			return getRuleContext(Local_variable_declaratorContext.class,i);
		}
		public TerminalNode USING() { return getToken(CSharpParser.USING, 0); }
		public TerminalNode SCOPED() { return getToken(CSharpParser.SCOPED, 0); }
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public TerminalNode AWAIT() { return getToken(CSharpParser.AWAIT, 0); }
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public TerminalNode FIXED() { return getToken(CSharpParser.FIXED, 0); }
		public Pointer_typeContext pointer_type() {
			return getRuleContext(Pointer_typeContext.class,0);
		}
		public Fixed_pointer_declaratorsContext fixed_pointer_declarators() {
			return getRuleContext(Fixed_pointer_declaratorsContext.class,0);
		}
		public Local_variable_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_variable_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_variable_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_variable_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_variable_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_variable_declarationContext local_variable_declaration() throws RecognitionException {
		Local_variable_declarationContext _localctx = new Local_variable_declarationContext(_ctx, getState());
		enterRule(_localctx, 166, RULE_local_variable_declaration);
		int _la;
		try {
			setState(1644);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,175,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1618);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,170,_ctx) ) {
				case 1:
					{
					setState(1615);
					_errHandler.sync(this);
					_la = _input.LA(1);
					if (_la==AWAIT) {
						{
						setState(1614);
						match(AWAIT);
						}
					}

					setState(1617);
					match(USING);
					}
					break;
				}
				setState(1621);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,171,_ctx) ) {
				case 1:
					{
					setState(1620);
					match(SCOPED);
					}
					break;
				}
				setState(1627);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,173,_ctx) ) {
				case 1:
					{
					setState(1623);
					match(REF);
					setState(1625);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,172,_ctx) ) {
					case 1:
						{
						setState(1624);
						match(READONLY);
						}
						break;
					}
					}
					break;
				}
				setState(1629);
				local_variable_type();
				setState(1630);
				local_variable_declarator();
				setState(1637);
				_errHandler.sync(this);
				_la = _input.LA(1);
				while (_la==COMMA) {
					{
					{
					setState(1631);
					match(COMMA);
					setState(1632);
					local_variable_declarator();
					setState(1633);
					if (!(this.IsLocalVariableDeclaration())) throw new FailedPredicateException(this, "this.IsLocalVariableDeclaration()");
					}
					}
					setState(1639);
					_errHandler.sync(this);
					_la = _input.LA(1);
				}
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1640);
				match(FIXED);
				setState(1641);
				pointer_type();
				setState(1642);
				fixed_pointer_declarators();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_variable_typeContext extends ParserRuleContext {
		public TerminalNode VAR() { return getToken(CSharpParser.VAR, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Local_variable_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_variable_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_variable_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_variable_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_variable_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_variable_typeContext local_variable_type() throws RecognitionException {
		Local_variable_typeContext _localctx = new Local_variable_typeContext(_ctx, getState());
		enterRule(_localctx, 168, RULE_local_variable_type);
		try {
			setState(1649);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,176,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1646);
				match(VAR);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1647);
				if (!(this.IsNotVar())) throw new FailedPredicateException(this, "this.IsNotVar()");
				setState(1648);
				type_();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_variable_declaratorContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public Local_variable_initializerContext local_variable_initializer() {
			return getRuleContext(Local_variable_initializerContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public Local_variable_declaratorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_variable_declarator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_variable_declarator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_variable_declarator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_variable_declarator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_variable_declaratorContext local_variable_declarator() throws RecognitionException {
		Local_variable_declaratorContext _localctx = new Local_variable_declaratorContext(_ctx, getState());
		enterRule(_localctx, 170, RULE_local_variable_declarator);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1651);
			identifier();
			setState(1657);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,178,_ctx) ) {
			case 1:
				{
				setState(1652);
				match(ASSIGNMENT);
				setState(1654);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,177,_ctx) ) {
				case 1:
					{
					setState(1653);
					match(REF);
					}
					break;
				}
				setState(1656);
				local_variable_initializer();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_variable_initializerContext extends ParserRuleContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Array_initializerContext array_initializer() {
			return getRuleContext(Array_initializerContext.class,0);
		}
		public Local_variable_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_variable_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_variable_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_variable_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_variable_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_variable_initializerContext local_variable_initializer() throws RecognitionException {
		Local_variable_initializerContext _localctx = new Local_variable_initializerContext(_ctx, getState());
		enterRule(_localctx, 172, RULE_local_variable_initializer);
		try {
			setState(1661);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,179,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1659);
				expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1660);
				array_initializer();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Local_constant_declarationContext extends ParserRuleContext {
		public TerminalNode CONST() { return getToken(CSharpParser.CONST, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Constant_declaratorsContext constant_declarators() {
			return getRuleContext(Constant_declaratorsContext.class,0);
		}
		public Local_constant_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_local_constant_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLocal_constant_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLocal_constant_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLocal_constant_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Local_constant_declarationContext local_constant_declaration() throws RecognitionException {
		Local_constant_declarationContext _localctx = new Local_constant_declarationContext(_ctx, getState());
		enterRule(_localctx, 174, RULE_local_constant_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1663);
			match(CONST);
			setState(1664);
			type_();
			setState(1665);
			constant_declarators();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class If_bodyContext extends ParserRuleContext {
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Simple_embedded_statementContext simple_embedded_statement() {
			return getRuleContext(Simple_embedded_statementContext.class,0);
		}
		public If_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_if_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterIf_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitIf_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitIf_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final If_bodyContext if_body() throws RecognitionException {
		If_bodyContext _localctx = new If_bodyContext(_ctx, getState());
		enterRule(_localctx, 176, RULE_if_body);
		try {
			setState(1669);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,180,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1667);
				block();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1668);
				simple_embedded_statement();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Switch_sectionContext extends ParserRuleContext {
		public Statement_listContext statement_list() {
			return getRuleContext(Statement_listContext.class,0);
		}
		public List<Switch_labelContext> switch_label() {
			return getRuleContexts(Switch_labelContext.class);
		}
		public Switch_labelContext switch_label(int i) {
			return getRuleContext(Switch_labelContext.class,i);
		}
		public Switch_sectionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_switch_section; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitch_section(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitch_section(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitch_section(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Switch_sectionContext switch_section() throws RecognitionException {
		Switch_sectionContext _localctx = new Switch_sectionContext(_ctx, getState());
		enterRule(_localctx, 178, RULE_switch_section);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1672); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(1671);
					switch_label();
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(1674); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,181,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			setState(1676);
			statement_list();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Switch_labelContext extends ParserRuleContext {
		public TerminalNode CASE() { return getToken(CSharpParser.CASE, 0); }
		public Switch_patternContext switch_pattern() {
			return getRuleContext(Switch_patternContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Case_guardContext case_guard() {
			return getRuleContext(Case_guardContext.class,0);
		}
		public TerminalNode DEFAULT() { return getToken(CSharpParser.DEFAULT, 0); }
		public Switch_labelContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_switch_label; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitch_label(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitch_label(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitch_label(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Switch_labelContext switch_label() throws RecognitionException {
		Switch_labelContext _localctx = new Switch_labelContext(_ctx, getState());
		enterRule(_localctx, 180, RULE_switch_label);
		int _la;
		try {
			setState(1687);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case CASE:
				enterOuterAlt(_localctx, 1);
				{
				setState(1678);
				match(CASE);
				setState(1679);
				switch_pattern();
				setState(1681);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==WHEN) {
					{
					setState(1680);
					case_guard();
					}
				}

				setState(1683);
				match(COLON);
				}
				break;
			case DEFAULT:
				enterOuterAlt(_localctx, 2);
				{
				setState(1685);
				match(DEFAULT);
				setState(1686);
				match(COLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Case_guardContext extends ParserRuleContext {
		public TerminalNode WHEN() { return getToken(CSharpParser.WHEN, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Case_guardContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_case_guard; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCase_guard(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCase_guard(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCase_guard(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Case_guardContext case_guard() throws RecognitionException {
		Case_guardContext _localctx = new Case_guardContext(_ctx, getState());
		enterRule(_localctx, 182, RULE_case_guard);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1689);
			match(WHEN);
			setState(1690);
			expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class PatternContext extends ParserRuleContext {
		public List<Pattern_andContext> pattern_and() {
			return getRuleContexts(Pattern_andContext.class);
		}
		public Pattern_andContext pattern_and(int i) {
			return getRuleContext(Pattern_andContext.class,i);
		}
		public List<TerminalNode> OR() { return getTokens(CSharpParser.OR); }
		public TerminalNode OR(int i) {
			return getToken(CSharpParser.OR, i);
		}
		public PatternContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_pattern; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPattern(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPattern(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPattern(this);
			else return visitor.visitChildren(this);
		}
	}

	public final PatternContext pattern() throws RecognitionException {
		PatternContext _localctx = new PatternContext(_ctx, getState());
		enterRule(_localctx, 184, RULE_pattern);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1692);
			pattern_and();
			setState(1697);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,184,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(1693);
					match(OR);
					setState(1694);
					pattern_and();
					}
					} 
				}
				setState(1699);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,184,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Pattern_andContext extends ParserRuleContext {
		public List<Pattern_notContext> pattern_not() {
			return getRuleContexts(Pattern_notContext.class);
		}
		public Pattern_notContext pattern_not(int i) {
			return getRuleContext(Pattern_notContext.class,i);
		}
		public List<TerminalNode> AND() { return getTokens(CSharpParser.AND); }
		public TerminalNode AND(int i) {
			return getToken(CSharpParser.AND, i);
		}
		public Pattern_andContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_pattern_and; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPattern_and(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPattern_and(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPattern_and(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Pattern_andContext pattern_and() throws RecognitionException {
		Pattern_andContext _localctx = new Pattern_andContext(_ctx, getState());
		enterRule(_localctx, 186, RULE_pattern_and);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1700);
			pattern_not();
			setState(1705);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,185,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(1701);
					match(AND);
					setState(1702);
					pattern_not();
					}
					} 
				}
				setState(1707);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,185,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Pattern_notContext extends ParserRuleContext {
		public TerminalNode NOT() { return getToken(CSharpParser.NOT, 0); }
		public Pattern_notContext pattern_not() {
			return getRuleContext(Pattern_notContext.class,0);
		}
		public Primary_patternContext primary_pattern() {
			return getRuleContext(Primary_patternContext.class,0);
		}
		public Shift_expressionContext shift_expression() {
			return getRuleContext(Shift_expressionContext.class,0);
		}
		public Pattern_notContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_pattern_not; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPattern_not(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPattern_not(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPattern_not(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Pattern_notContext pattern_not() throws RecognitionException {
		Pattern_notContext _localctx = new Pattern_notContext(_ctx, getState());
		enterRule(_localctx, 188, RULE_pattern_not);
		try {
			setState(1714);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,186,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1708);
				match(NOT);
				setState(1709);
				pattern_not();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1710);
				primary_pattern();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1711);
				if (!(this.IsNotNegatedPattern())) throw new FailedPredicateException(this, "this.IsNotNegatedPattern()");
				setState(1712);
				if (!(this.IsConstantPattern())) throw new FailedPredicateException(this, "this.IsConstantPattern()");
				setState(1713);
				shift_expression(0);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Switch_patternContext extends ParserRuleContext {
		public List<Switch_pattern_andContext> switch_pattern_and() {
			return getRuleContexts(Switch_pattern_andContext.class);
		}
		public Switch_pattern_andContext switch_pattern_and(int i) {
			return getRuleContext(Switch_pattern_andContext.class,i);
		}
		public List<TerminalNode> OR() { return getTokens(CSharpParser.OR); }
		public TerminalNode OR(int i) {
			return getToken(CSharpParser.OR, i);
		}
		public Switch_patternContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_switch_pattern; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitch_pattern(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitch_pattern(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitch_pattern(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Switch_patternContext switch_pattern() throws RecognitionException {
		Switch_patternContext _localctx = new Switch_patternContext(_ctx, getState());
		enterRule(_localctx, 190, RULE_switch_pattern);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1716);
			switch_pattern_and();
			setState(1721);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==OR) {
				{
				{
				setState(1717);
				match(OR);
				setState(1718);
				switch_pattern_and();
				}
				}
				setState(1723);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Switch_pattern_andContext extends ParserRuleContext {
		public List<Switch_pattern_notContext> switch_pattern_not() {
			return getRuleContexts(Switch_pattern_notContext.class);
		}
		public Switch_pattern_notContext switch_pattern_not(int i) {
			return getRuleContext(Switch_pattern_notContext.class,i);
		}
		public List<TerminalNode> AND() { return getTokens(CSharpParser.AND); }
		public TerminalNode AND(int i) {
			return getToken(CSharpParser.AND, i);
		}
		public Switch_pattern_andContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_switch_pattern_and; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitch_pattern_and(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitch_pattern_and(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitch_pattern_and(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Switch_pattern_andContext switch_pattern_and() throws RecognitionException {
		Switch_pattern_andContext _localctx = new Switch_pattern_andContext(_ctx, getState());
		enterRule(_localctx, 192, RULE_switch_pattern_and);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1724);
			switch_pattern_not();
			setState(1729);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==AND) {
				{
				{
				setState(1725);
				match(AND);
				setState(1726);
				switch_pattern_not();
				}
				}
				setState(1731);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Switch_pattern_notContext extends ParserRuleContext {
		public TerminalNode NOT() { return getToken(CSharpParser.NOT, 0); }
		public Switch_pattern_notContext switch_pattern_not() {
			return getRuleContext(Switch_pattern_notContext.class,0);
		}
		public Primary_patternContext primary_pattern() {
			return getRuleContext(Primary_patternContext.class,0);
		}
		public Null_coalescing_expressionContext null_coalescing_expression() {
			return getRuleContext(Null_coalescing_expressionContext.class,0);
		}
		public Switch_pattern_notContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_switch_pattern_not; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSwitch_pattern_not(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSwitch_pattern_not(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSwitch_pattern_not(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Switch_pattern_notContext switch_pattern_not() throws RecognitionException {
		Switch_pattern_notContext _localctx = new Switch_pattern_notContext(_ctx, getState());
		enterRule(_localctx, 194, RULE_switch_pattern_not);
		try {
			setState(1738);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,189,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1732);
				match(NOT);
				setState(1733);
				switch_pattern_not();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1734);
				primary_pattern();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1735);
				if (!(this.IsNotNegatedPattern())) throw new FailedPredicateException(this, "this.IsNotNegatedPattern()");
				setState(1736);
				if (!(this.IsConstantPattern())) throw new FailedPredicateException(this, "this.IsConstantPattern()");
				setState(1737);
				null_coalescing_expression(0);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Primary_patternContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public PatternContext pattern() {
			return getRuleContext(PatternContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public TerminalNode VAR() { return getToken(CSharpParser.VAR, 0); }
		public Variable_designationContext variable_designation() {
			return getRuleContext(Variable_designationContext.class,0);
		}
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Recursive_pattern_clausesContext recursive_pattern_clauses() {
			return getRuleContext(Recursive_pattern_clausesContext.class,0);
		}
		public Pattern_designationContext pattern_designation() {
			return getRuleContext(Pattern_designationContext.class,0);
		}
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public List<List_pattern_elementContext> list_pattern_element() {
			return getRuleContexts(List_pattern_elementContext.class);
		}
		public List_pattern_elementContext list_pattern_element(int i) {
			return getRuleContext(List_pattern_elementContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Shift_expressionContext shift_expression() {
			return getRuleContext(Shift_expressionContext.class,0);
		}
		public TerminalNode LT() { return getToken(CSharpParser.LT, 0); }
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public TerminalNode OP_LE() { return getToken(CSharpParser.OP_LE, 0); }
		public TerminalNode OP_GE() { return getToken(CSharpParser.OP_GE, 0); }
		public Primary_patternContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_primary_pattern; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPrimary_pattern(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPrimary_pattern(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPrimary_pattern(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Primary_patternContext primary_pattern() throws RecognitionException {
		Primary_patternContext _localctx = new Primary_patternContext(_ctx, getState());
		enterRule(_localctx, 196, RULE_primary_pattern);
		int _la;
		try {
			int _alt;
			setState(1779);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,197,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1740);
				match(OPEN_PARENS);
				setState(1741);
				pattern();
				setState(1742);
				match(CLOSE_PARENS);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1744);
				match(VAR);
				setState(1745);
				variable_designation();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(1746);
				if (!(this.IsTypeInPattern())) throw new FailedPredicateException(this, "this.IsTypeInPattern()");
				setState(1747);
				type_();
				setState(1749);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,190,_ctx) ) {
				case 1:
					{
					setState(1748);
					recursive_pattern_clauses();
					}
					break;
				}
				setState(1752);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,191,_ctx) ) {
				case 1:
					{
					setState(1751);
					pattern_designation();
					}
					break;
				}
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(1754);
				if (!(this.IsNotParenthesizedPattern())) throw new FailedPredicateException(this, "this.IsNotParenthesizedPattern()");
				setState(1755);
				recursive_pattern_clauses();
				setState(1757);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,192,_ctx) ) {
				case 1:
					{
					setState(1756);
					pattern_designation();
					}
					break;
				}
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(1759);
				match(OPEN_BRACKET);
				setState(1771);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,195,_ctx) ) {
				case 1:
					{
					setState(1760);
					list_pattern_element();
					setState(1765);
					_errHandler.sync(this);
					_alt = getInterpreter().adaptivePredict(_input,193,_ctx);
					while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
						if ( _alt==1 ) {
							{
							{
							setState(1761);
							match(COMMA);
							setState(1762);
							list_pattern_element();
							}
							} 
						}
						setState(1767);
						_errHandler.sync(this);
						_alt = getInterpreter().adaptivePredict(_input,193,_ctx);
					}
					setState(1769);
					_errHandler.sync(this);
					_la = _input.LA(1);
					if (_la==COMMA) {
						{
						setState(1768);
						match(COMMA);
						}
					}

					}
					break;
				}
				setState(1773);
				match(CLOSE_BRACKET);
				setState(1775);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,196,_ctx) ) {
				case 1:
					{
					setState(1774);
					pattern_designation();
					}
					break;
				}
				}
				break;
			case 6:
				enterOuterAlt(_localctx, 6);
				{
				setState(1777);
				_la = _input.LA(1);
				if ( !(((((_la - 169)) & ~0x3f) == 0 && ((1L << (_la - 169)) & 12291L) != 0)) ) {
				_errHandler.recoverInline(this);
				}
				else {
					if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
					_errHandler.reportMatch(this);
					consume();
				}
				setState(1778);
				shift_expression(0);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Recursive_pattern_clausesContext extends ParserRuleContext {
		public Positional_pattern_clauseContext positional_pattern_clause() {
			return getRuleContext(Positional_pattern_clauseContext.class,0);
		}
		public Property_pattern_clauseContext property_pattern_clause() {
			return getRuleContext(Property_pattern_clauseContext.class,0);
		}
		public Recursive_pattern_clausesContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_recursive_pattern_clauses; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterRecursive_pattern_clauses(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitRecursive_pattern_clauses(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitRecursive_pattern_clauses(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Recursive_pattern_clausesContext recursive_pattern_clauses() throws RecognitionException {
		Recursive_pattern_clausesContext _localctx = new Recursive_pattern_clausesContext(_ctx, getState());
		enterRule(_localctx, 198, RULE_recursive_pattern_clauses);
		try {
			setState(1786);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_PARENS:
				enterOuterAlt(_localctx, 1);
				{
				setState(1781);
				positional_pattern_clause();
				setState(1783);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,198,_ctx) ) {
				case 1:
					{
					setState(1782);
					property_pattern_clause();
					}
					break;
				}
				}
				break;
			case OPEN_BRACE:
				enterOuterAlt(_localctx, 2);
				{
				setState(1785);
				property_pattern_clause();
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Positional_pattern_clauseContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public List<SubpatternContext> subpattern() {
			return getRuleContexts(SubpatternContext.class);
		}
		public SubpatternContext subpattern(int i) {
			return getRuleContext(SubpatternContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Positional_pattern_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_positional_pattern_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPositional_pattern_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPositional_pattern_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPositional_pattern_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Positional_pattern_clauseContext positional_pattern_clause() throws RecognitionException {
		Positional_pattern_clauseContext _localctx = new Positional_pattern_clauseContext(_ctx, getState());
		enterRule(_localctx, 200, RULE_positional_pattern_clause);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1788);
			match(OPEN_PARENS);
			setState(1797);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,201,_ctx) ) {
			case 1:
				{
				setState(1789);
				subpattern();
				setState(1794);
				_errHandler.sync(this);
				_la = _input.LA(1);
				while (_la==COMMA) {
					{
					{
					setState(1790);
					match(COMMA);
					setState(1791);
					subpattern();
					}
					}
					setState(1796);
					_errHandler.sync(this);
					_la = _input.LA(1);
				}
				}
				break;
			}
			setState(1799);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Property_pattern_clauseContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<SubpatternContext> subpattern() {
			return getRuleContexts(SubpatternContext.class);
		}
		public SubpatternContext subpattern(int i) {
			return getRuleContext(SubpatternContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Property_pattern_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_property_pattern_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterProperty_pattern_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitProperty_pattern_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitProperty_pattern_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Property_pattern_clauseContext property_pattern_clause() throws RecognitionException {
		Property_pattern_clauseContext _localctx = new Property_pattern_clauseContext(_ctx, getState());
		enterRule(_localctx, 202, RULE_property_pattern_clause);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1801);
			match(OPEN_BRACE);
			setState(1813);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,204,_ctx) ) {
			case 1:
				{
				setState(1802);
				subpattern();
				setState(1807);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,202,_ctx);
				while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
					if ( _alt==1 ) {
						{
						{
						setState(1803);
						match(COMMA);
						setState(1804);
						subpattern();
						}
						} 
					}
					setState(1809);
					_errHandler.sync(this);
					_alt = getInterpreter().adaptivePredict(_input,202,_ctx);
				}
				setState(1811);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==COMMA) {
					{
					setState(1810);
					match(COMMA);
					}
				}

				}
				break;
			}
			setState(1815);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class SubpatternContext extends ParserRuleContext {
		public PatternContext pattern() {
			return getRuleContext(PatternContext.class,0);
		}
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public List<TerminalNode> DOT() { return getTokens(CSharpParser.DOT); }
		public TerminalNode DOT(int i) {
			return getToken(CSharpParser.DOT, i);
		}
		public SubpatternContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_subpattern; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSubpattern(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSubpattern(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSubpattern(this);
			else return visitor.visitChildren(this);
		}
	}

	public final SubpatternContext subpattern() throws RecognitionException {
		SubpatternContext _localctx = new SubpatternContext(_ctx, getState());
		enterRule(_localctx, 204, RULE_subpattern);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1827);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,206,_ctx) ) {
			case 1:
				{
				setState(1817);
				identifier();
				setState(1822);
				_errHandler.sync(this);
				_la = _input.LA(1);
				while (_la==DOT) {
					{
					{
					setState(1818);
					match(DOT);
					setState(1819);
					identifier();
					}
					}
					setState(1824);
					_errHandler.sync(this);
					_la = _input.LA(1);
				}
				setState(1825);
				match(COLON);
				}
				break;
			}
			setState(1829);
			pattern();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class List_pattern_elementContext extends ParserRuleContext {
		public TerminalNode OP_RANGE() { return getToken(CSharpParser.OP_RANGE, 0); }
		public PatternContext pattern() {
			return getRuleContext(PatternContext.class,0);
		}
		public List_pattern_elementContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_list_pattern_element; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterList_pattern_element(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitList_pattern_element(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitList_pattern_element(this);
			else return visitor.visitChildren(this);
		}
	}

	public final List_pattern_elementContext list_pattern_element() throws RecognitionException {
		List_pattern_elementContext _localctx = new List_pattern_elementContext(_ctx, getState());
		enterRule(_localctx, 206, RULE_list_pattern_element);
		try {
			setState(1836);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,208,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1831);
				match(OP_RANGE);
				setState(1833);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,207,_ctx) ) {
				case 1:
					{
					setState(1832);
					pattern();
					}
					break;
				}
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1835);
				pattern();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Pattern_designationContext extends ParserRuleContext {
		public Simple_designationContext simple_designation() {
			return getRuleContext(Simple_designationContext.class,0);
		}
		public Parenthesized_variable_designationContext parenthesized_variable_designation() {
			return getRuleContext(Parenthesized_variable_designationContext.class,0);
		}
		public Pattern_designationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_pattern_designation; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPattern_designation(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPattern_designation(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPattern_designation(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Pattern_designationContext pattern_designation() throws RecognitionException {
		Pattern_designationContext _localctx = new Pattern_designationContext(_ctx, getState());
		enterRule(_localctx, 208, RULE_pattern_designation);
		try {
			setState(1842);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,209,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1838);
				if (!(this.IsPatternDesignation())) throw new FailedPredicateException(this, "this.IsPatternDesignation()");
				setState(1839);
				simple_designation();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1840);
				if (!(this.IsPatternDesignation())) throw new FailedPredicateException(this, "this.IsPatternDesignation()");
				setState(1841);
				parenthesized_variable_designation();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Variable_designationContext extends ParserRuleContext {
		public Simple_designationContext simple_designation() {
			return getRuleContext(Simple_designationContext.class,0);
		}
		public Parenthesized_variable_designationContext parenthesized_variable_designation() {
			return getRuleContext(Parenthesized_variable_designationContext.class,0);
		}
		public Variable_designationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_variable_designation; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterVariable_designation(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitVariable_designation(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitVariable_designation(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Variable_designationContext variable_designation() throws RecognitionException {
		Variable_designationContext _localctx = new Variable_designationContext(_ctx, getState());
		enterRule(_localctx, 210, RULE_variable_designation);
		try {
			setState(1846);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,210,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1844);
				simple_designation();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1845);
				parenthesized_variable_designation();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Parenthesized_variable_designationContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public List<Variable_designationContext> variable_designation() {
			return getRuleContexts(Variable_designationContext.class);
		}
		public Variable_designationContext variable_designation(int i) {
			return getRuleContext(Variable_designationContext.class,i);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Parenthesized_variable_designationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_parenthesized_variable_designation; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterParenthesized_variable_designation(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitParenthesized_variable_designation(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitParenthesized_variable_designation(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Parenthesized_variable_designationContext parenthesized_variable_designation() throws RecognitionException {
		Parenthesized_variable_designationContext _localctx = new Parenthesized_variable_designationContext(_ctx, getState());
		enterRule(_localctx, 212, RULE_parenthesized_variable_designation);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1848);
			match(OPEN_PARENS);
			setState(1849);
			variable_designation();
			setState(1852); 
			_errHandler.sync(this);
			_la = _input.LA(1);
			do {
				{
				{
				setState(1850);
				match(COMMA);
				setState(1851);
				variable_designation();
				}
				}
				setState(1854); 
				_errHandler.sync(this);
				_la = _input.LA(1);
			} while ( _la==COMMA );
			setState(1856);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Simple_designationContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Simple_designationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_simple_designation; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSimple_designation(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSimple_designation(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSimple_designation(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Simple_designationContext simple_designation() throws RecognitionException {
		Simple_designationContext _localctx = new Simple_designationContext(_ctx, getState());
		enterRule(_localctx, 214, RULE_simple_designation);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1858);
			identifier();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Statement_listContext extends ParserRuleContext {
		public List<StatementContext> statement() {
			return getRuleContexts(StatementContext.class);
		}
		public StatementContext statement(int i) {
			return getRuleContext(StatementContext.class,i);
		}
		public Statement_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_statement_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterStatement_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitStatement_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitStatement_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Statement_listContext statement_list() throws RecognitionException {
		Statement_listContext _localctx = new Statement_listContext(_ctx, getState());
		enterRule(_localctx, 216, RULE_statement_list);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1861); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(1860);
					statement();
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(1863); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,212,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class For_initializerContext extends ParserRuleContext {
		public Local_variable_declarationContext local_variable_declaration() {
			return getRuleContext(Local_variable_declarationContext.class,0);
		}
		public List<ExpressionContext> expression() {
			return getRuleContexts(ExpressionContext.class);
		}
		public ExpressionContext expression(int i) {
			return getRuleContext(ExpressionContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public For_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_for_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFor_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFor_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFor_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final For_initializerContext for_initializer() throws RecognitionException {
		For_initializerContext _localctx = new For_initializerContext(_ctx, getState());
		enterRule(_localctx, 218, RULE_for_initializer);
		int _la;
		try {
			setState(1874);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,214,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1865);
				local_variable_declaration();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1866);
				expression();
				setState(1871);
				_errHandler.sync(this);
				_la = _input.LA(1);
				while (_la==COMMA) {
					{
					{
					setState(1867);
					match(COMMA);
					setState(1868);
					expression();
					}
					}
					setState(1873);
					_errHandler.sync(this);
					_la = _input.LA(1);
				}
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class For_iteratorContext extends ParserRuleContext {
		public List<ExpressionContext> expression() {
			return getRuleContexts(ExpressionContext.class);
		}
		public ExpressionContext expression(int i) {
			return getRuleContext(ExpressionContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public For_iteratorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_for_iterator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFor_iterator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFor_iterator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFor_iterator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final For_iteratorContext for_iterator() throws RecognitionException {
		For_iteratorContext _localctx = new For_iteratorContext(_ctx, getState());
		enterRule(_localctx, 220, RULE_for_iterator);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1876);
			expression();
			setState(1881);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(1877);
				match(COMMA);
				setState(1878);
				expression();
				}
				}
				setState(1883);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Catch_clausesContext extends ParserRuleContext {
		public List<Specific_catch_clauseContext> specific_catch_clause() {
			return getRuleContexts(Specific_catch_clauseContext.class);
		}
		public Specific_catch_clauseContext specific_catch_clause(int i) {
			return getRuleContext(Specific_catch_clauseContext.class,i);
		}
		public General_catch_clauseContext general_catch_clause() {
			return getRuleContext(General_catch_clauseContext.class,0);
		}
		public Catch_clausesContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_catch_clauses; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCatch_clauses(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCatch_clauses(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCatch_clauses(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Catch_clausesContext catch_clauses() throws RecognitionException {
		Catch_clausesContext _localctx = new Catch_clausesContext(_ctx, getState());
		enterRule(_localctx, 222, RULE_catch_clauses);
		try {
			int _alt;
			setState(1895);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,218,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1884);
				specific_catch_clause();
				setState(1888);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,216,_ctx);
				while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
					if ( _alt==1 ) {
						{
						{
						setState(1885);
						specific_catch_clause();
						}
						} 
					}
					setState(1890);
					_errHandler.sync(this);
					_alt = getInterpreter().adaptivePredict(_input,216,_ctx);
				}
				setState(1892);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,217,_ctx) ) {
				case 1:
					{
					setState(1891);
					general_catch_clause();
					}
					break;
				}
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1894);
				general_catch_clause();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Specific_catch_clauseContext extends ParserRuleContext {
		public TerminalNode CATCH() { return getToken(CSharpParser.CATCH, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Class_typeContext class_type() {
			return getRuleContext(Class_typeContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Exception_filterContext exception_filter() {
			return getRuleContext(Exception_filterContext.class,0);
		}
		public Specific_catch_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_specific_catch_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSpecific_catch_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSpecific_catch_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSpecific_catch_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Specific_catch_clauseContext specific_catch_clause() throws RecognitionException {
		Specific_catch_clauseContext _localctx = new Specific_catch_clauseContext(_ctx, getState());
		enterRule(_localctx, 224, RULE_specific_catch_clause);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1897);
			match(CATCH);
			setState(1898);
			match(OPEN_PARENS);
			setState(1899);
			class_type();
			setState(1901);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,219,_ctx) ) {
			case 1:
				{
				setState(1900);
				identifier();
				}
				break;
			}
			setState(1903);
			match(CLOSE_PARENS);
			setState(1905);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHEN) {
				{
				setState(1904);
				exception_filter();
				}
			}

			setState(1907);
			block();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class General_catch_clauseContext extends ParserRuleContext {
		public TerminalNode CATCH() { return getToken(CSharpParser.CATCH, 0); }
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Exception_filterContext exception_filter() {
			return getRuleContext(Exception_filterContext.class,0);
		}
		public General_catch_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_general_catch_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterGeneral_catch_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitGeneral_catch_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitGeneral_catch_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final General_catch_clauseContext general_catch_clause() throws RecognitionException {
		General_catch_clauseContext _localctx = new General_catch_clauseContext(_ctx, getState());
		enterRule(_localctx, 226, RULE_general_catch_clause);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1909);
			match(CATCH);
			setState(1911);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHEN) {
				{
				setState(1910);
				exception_filter();
				}
			}

			setState(1913);
			block();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Exception_filterContext extends ParserRuleContext {
		public TerminalNode WHEN() { return getToken(CSharpParser.WHEN, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Exception_filterContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_exception_filter; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterException_filter(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitException_filter(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitException_filter(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Exception_filterContext exception_filter() throws RecognitionException {
		Exception_filterContext _localctx = new Exception_filterContext(_ctx, getState());
		enterRule(_localctx, 228, RULE_exception_filter);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1915);
			match(WHEN);
			setState(1916);
			match(OPEN_PARENS);
			setState(1917);
			expression();
			setState(1918);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Finally_clauseContext extends ParserRuleContext {
		public TerminalNode FINALLY() { return getToken(CSharpParser.FINALLY, 0); }
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Finally_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_finally_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFinally_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFinally_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFinally_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Finally_clauseContext finally_clause() throws RecognitionException {
		Finally_clauseContext _localctx = new Finally_clauseContext(_ctx, getState());
		enterRule(_localctx, 230, RULE_finally_clause);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1920);
			match(FINALLY);
			setState(1921);
			block();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Resource_acquisitionContext extends ParserRuleContext {
		public Local_variable_declarationContext local_variable_declaration() {
			return getRuleContext(Local_variable_declarationContext.class,0);
		}
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Resource_acquisitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_resource_acquisition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterResource_acquisition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitResource_acquisition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitResource_acquisition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Resource_acquisitionContext resource_acquisition() throws RecognitionException {
		Resource_acquisitionContext _localctx = new Resource_acquisitionContext(_ctx, getState());
		enterRule(_localctx, 232, RULE_resource_acquisition);
		try {
			setState(1925);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,222,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(1923);
				local_variable_declaration();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(1924);
				expression();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Namespace_declarationContext extends ParserRuleContext {
		public Qualified_identifierContext qi;
		public TerminalNode NAMESPACE() { return getToken(CSharpParser.NAMESPACE, 0); }
		public Namespace_bodyContext namespace_body() {
			return getRuleContext(Namespace_bodyContext.class,0);
		}
		public Qualified_identifierContext qualified_identifier() {
			return getRuleContext(Qualified_identifierContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Namespace_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_namespace_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterNamespace_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitNamespace_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitNamespace_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Namespace_declarationContext namespace_declaration() throws RecognitionException {
		Namespace_declarationContext _localctx = new Namespace_declarationContext(_ctx, getState());
		enterRule(_localctx, 234, RULE_namespace_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1927);
			match(NAMESPACE);
			setState(1928);
			((Namespace_declarationContext)_localctx).qi = qualified_identifier();
			setState(1929);
			namespace_body();
			setState(1931);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,223,_ctx) ) {
			case 1:
				{
				setState(1930);
				match(SEMICOLON);
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class File_scoped_namespace_declarationContext extends ParserRuleContext {
		public Qualified_identifierContext qi;
		public TerminalNode NAMESPACE() { return getToken(CSharpParser.NAMESPACE, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Qualified_identifierContext qualified_identifier() {
			return getRuleContext(Qualified_identifierContext.class,0);
		}
		public Extern_alias_directivesContext extern_alias_directives() {
			return getRuleContext(Extern_alias_directivesContext.class,0);
		}
		public Using_directivesContext using_directives() {
			return getRuleContext(Using_directivesContext.class,0);
		}
		public Namespace_member_declarationsContext namespace_member_declarations() {
			return getRuleContext(Namespace_member_declarationsContext.class,0);
		}
		public File_scoped_namespace_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_file_scoped_namespace_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFile_scoped_namespace_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFile_scoped_namespace_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFile_scoped_namespace_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final File_scoped_namespace_declarationContext file_scoped_namespace_declaration() throws RecognitionException {
		File_scoped_namespace_declarationContext _localctx = new File_scoped_namespace_declarationContext(_ctx, getState());
		enterRule(_localctx, 236, RULE_file_scoped_namespace_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1933);
			match(NAMESPACE);
			setState(1934);
			((File_scoped_namespace_declarationContext)_localctx).qi = qualified_identifier();
			setState(1935);
			match(SEMICOLON);
			setState(1937);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,224,_ctx) ) {
			case 1:
				{
				setState(1936);
				extern_alias_directives();
				}
				break;
			}
			setState(1940);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,225,_ctx) ) {
			case 1:
				{
				setState(1939);
				using_directives();
				}
				break;
			}
			setState(1943);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,226,_ctx) ) {
			case 1:
				{
				setState(1942);
				namespace_member_declarations();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Qualified_identifierContext extends ParserRuleContext {
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public List<TerminalNode> DOT() { return getTokens(CSharpParser.DOT); }
		public TerminalNode DOT(int i) {
			return getToken(CSharpParser.DOT, i);
		}
		public Qualified_identifierContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_qualified_identifier; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterQualified_identifier(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitQualified_identifier(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitQualified_identifier(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Qualified_identifierContext qualified_identifier() throws RecognitionException {
		Qualified_identifierContext _localctx = new Qualified_identifierContext(_ctx, getState());
		enterRule(_localctx, 238, RULE_qualified_identifier);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1945);
			identifier();
			setState(1950);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==DOT) {
				{
				{
				setState(1946);
				match(DOT);
				setState(1947);
				identifier();
				}
				}
				setState(1952);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Namespace_bodyContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Extern_alias_directivesContext extern_alias_directives() {
			return getRuleContext(Extern_alias_directivesContext.class,0);
		}
		public Using_directivesContext using_directives() {
			return getRuleContext(Using_directivesContext.class,0);
		}
		public Namespace_member_declarationsContext namespace_member_declarations() {
			return getRuleContext(Namespace_member_declarationsContext.class,0);
		}
		public Namespace_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_namespace_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterNamespace_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitNamespace_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitNamespace_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Namespace_bodyContext namespace_body() throws RecognitionException {
		Namespace_bodyContext _localctx = new Namespace_bodyContext(_ctx, getState());
		enterRule(_localctx, 240, RULE_namespace_body);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1953);
			match(OPEN_BRACE);
			setState(1955);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,228,_ctx) ) {
			case 1:
				{
				setState(1954);
				extern_alias_directives();
				}
				break;
			}
			setState(1958);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,229,_ctx) ) {
			case 1:
				{
				setState(1957);
				using_directives();
				}
				break;
			}
			setState(1961);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,230,_ctx) ) {
			case 1:
				{
				setState(1960);
				namespace_member_declarations();
				}
				break;
			}
			setState(1963);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Extern_alias_directivesContext extends ParserRuleContext {
		public List<Extern_alias_directiveContext> extern_alias_directive() {
			return getRuleContexts(Extern_alias_directiveContext.class);
		}
		public Extern_alias_directiveContext extern_alias_directive(int i) {
			return getRuleContext(Extern_alias_directiveContext.class,i);
		}
		public Extern_alias_directivesContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_extern_alias_directives; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterExtern_alias_directives(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitExtern_alias_directives(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitExtern_alias_directives(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Extern_alias_directivesContext extern_alias_directives() throws RecognitionException {
		Extern_alias_directivesContext _localctx = new Extern_alias_directivesContext(_ctx, getState());
		enterRule(_localctx, 242, RULE_extern_alias_directives);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1966); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(1965);
					extern_alias_directive();
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(1968); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,231,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Extern_alias_directiveContext extends ParserRuleContext {
		public TerminalNode EXTERN() { return getToken(CSharpParser.EXTERN, 0); }
		public TerminalNode ALIAS() { return getToken(CSharpParser.ALIAS, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Extern_alias_directiveContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_extern_alias_directive; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterExtern_alias_directive(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitExtern_alias_directive(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitExtern_alias_directive(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Extern_alias_directiveContext extern_alias_directive() throws RecognitionException {
		Extern_alias_directiveContext _localctx = new Extern_alias_directiveContext(_ctx, getState());
		enterRule(_localctx, 244, RULE_extern_alias_directive);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(1970);
			match(EXTERN);
			setState(1971);
			match(ALIAS);
			setState(1972);
			identifier();
			setState(1973);
			match(SEMICOLON);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Using_directivesContext extends ParserRuleContext {
		public List<Using_directiveContext> using_directive() {
			return getRuleContexts(Using_directiveContext.class);
		}
		public Using_directiveContext using_directive(int i) {
			return getRuleContext(Using_directiveContext.class,i);
		}
		public Using_directivesContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_using_directives; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUsing_directives(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUsing_directives(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUsing_directives(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Using_directivesContext using_directives() throws RecognitionException {
		Using_directivesContext _localctx = new Using_directivesContext(_ctx, getState());
		enterRule(_localctx, 246, RULE_using_directives);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(1976); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(1975);
					using_directive();
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(1978); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,232,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Using_directiveContext extends ParserRuleContext {
		public Using_directiveContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_using_directive; }
	 
		public Using_directiveContext() { }
		public void copyFrom(Using_directiveContext ctx) {
			super.copyFrom(ctx);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class UsingAliasDirectiveContext extends Using_directiveContext {
		public TerminalNode USING() { return getToken(CSharpParser.USING, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public TerminalNode GLOBAL() { return getToken(CSharpParser.GLOBAL, 0); }
		public TerminalNode UNSAFE() { return getToken(CSharpParser.UNSAFE, 0); }
		public UsingAliasDirectiveContext(Using_directiveContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUsingAliasDirective(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUsingAliasDirective(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUsingAliasDirective(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class UsingNamespaceDirectiveContext extends Using_directiveContext {
		public TerminalNode USING() { return getToken(CSharpParser.USING, 0); }
		public Namespace_or_type_nameContext namespace_or_type_name() {
			return getRuleContext(Namespace_or_type_nameContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public TerminalNode GLOBAL() { return getToken(CSharpParser.GLOBAL, 0); }
		public UsingNamespaceDirectiveContext(Using_directiveContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUsingNamespaceDirective(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUsingNamespaceDirective(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUsingNamespaceDirective(this);
			else return visitor.visitChildren(this);
		}
	}
	@SuppressWarnings("CheckReturnValue")
	public static class UsingStaticDirectiveContext extends Using_directiveContext {
		public TerminalNode USING() { return getToken(CSharpParser.USING, 0); }
		public TerminalNode STATIC() { return getToken(CSharpParser.STATIC, 0); }
		public Namespace_or_type_nameContext namespace_or_type_name() {
			return getRuleContext(Namespace_or_type_nameContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public TerminalNode GLOBAL() { return getToken(CSharpParser.GLOBAL, 0); }
		public TerminalNode UNSAFE() { return getToken(CSharpParser.UNSAFE, 0); }
		public UsingStaticDirectiveContext(Using_directiveContext ctx) { copyFrom(ctx); }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUsingStaticDirective(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUsingStaticDirective(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUsingStaticDirective(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Using_directiveContext using_directive() throws RecognitionException {
		Using_directiveContext _localctx = new Using_directiveContext(_ctx, getState());
		enterRule(_localctx, 248, RULE_using_directive);
		int _la;
		try {
			setState(2010);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,238,_ctx) ) {
			case 1:
				_localctx = new UsingAliasDirectiveContext(_localctx);
				enterOuterAlt(_localctx, 1);
				{
				setState(1981);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==GLOBAL) {
					{
					setState(1980);
					match(GLOBAL);
					}
				}

				setState(1983);
				match(USING);
				setState(1985);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,234,_ctx) ) {
				case 1:
					{
					setState(1984);
					match(UNSAFE);
					}
					break;
				}
				setState(1987);
				identifier();
				setState(1988);
				match(ASSIGNMENT);
				setState(1989);
				type_();
				setState(1990);
				match(SEMICOLON);
				}
				break;
			case 2:
				_localctx = new UsingNamespaceDirectiveContext(_localctx);
				enterOuterAlt(_localctx, 2);
				{
				setState(1993);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==GLOBAL) {
					{
					setState(1992);
					match(GLOBAL);
					}
				}

				setState(1995);
				match(USING);
				setState(1996);
				namespace_or_type_name();
				setState(1997);
				match(SEMICOLON);
				}
				break;
			case 3:
				_localctx = new UsingStaticDirectiveContext(_localctx);
				enterOuterAlt(_localctx, 3);
				{
				setState(2000);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==GLOBAL) {
					{
					setState(1999);
					match(GLOBAL);
					}
				}

				setState(2002);
				match(USING);
				setState(2003);
				match(STATIC);
				setState(2005);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,237,_ctx) ) {
				case 1:
					{
					setState(2004);
					match(UNSAFE);
					}
					break;
				}
				setState(2007);
				namespace_or_type_name();
				setState(2008);
				match(SEMICOLON);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Namespace_member_declarationsContext extends ParserRuleContext {
		public List<Namespace_member_declarationContext> namespace_member_declaration() {
			return getRuleContexts(Namespace_member_declarationContext.class);
		}
		public Namespace_member_declarationContext namespace_member_declaration(int i) {
			return getRuleContext(Namespace_member_declarationContext.class,i);
		}
		public Namespace_member_declarationsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_namespace_member_declarations; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterNamespace_member_declarations(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitNamespace_member_declarations(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitNamespace_member_declarations(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Namespace_member_declarationsContext namespace_member_declarations() throws RecognitionException {
		Namespace_member_declarationsContext _localctx = new Namespace_member_declarationsContext(_ctx, getState());
		enterRule(_localctx, 250, RULE_namespace_member_declarations);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2013); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(2012);
					namespace_member_declaration();
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(2015); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,239,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Namespace_member_declarationContext extends ParserRuleContext {
		public Namespace_declarationContext namespace_declaration() {
			return getRuleContext(Namespace_declarationContext.class,0);
		}
		public Type_declarationContext type_declaration() {
			return getRuleContext(Type_declarationContext.class,0);
		}
		public Namespace_member_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_namespace_member_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterNamespace_member_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitNamespace_member_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitNamespace_member_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Namespace_member_declarationContext namespace_member_declaration() throws RecognitionException {
		Namespace_member_declarationContext _localctx = new Namespace_member_declarationContext(_ctx, getState());
		enterRule(_localctx, 252, RULE_namespace_member_declaration);
		try {
			setState(2019);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,240,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2017);
				namespace_declaration();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2018);
				type_declaration();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_declarationContext extends ParserRuleContext {
		public Class_definitionContext class_definition() {
			return getRuleContext(Class_definitionContext.class,0);
		}
		public Record_definitionContext record_definition() {
			return getRuleContext(Record_definitionContext.class,0);
		}
		public Union_definitionContext union_definition() {
			return getRuleContext(Union_definitionContext.class,0);
		}
		public Struct_definitionContext struct_definition() {
			return getRuleContext(Struct_definitionContext.class,0);
		}
		public Interface_definitionContext interface_definition() {
			return getRuleContext(Interface_definitionContext.class,0);
		}
		public Enum_definitionContext enum_definition() {
			return getRuleContext(Enum_definitionContext.class,0);
		}
		public Delegate_definitionContext delegate_definition() {
			return getRuleContext(Delegate_definitionContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public All_member_modifiersContext all_member_modifiers() {
			return getRuleContext(All_member_modifiersContext.class,0);
		}
		public Type_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_declarationContext type_declaration() throws RecognitionException {
		Type_declarationContext _localctx = new Type_declarationContext(_ctx, getState());
		enterRule(_localctx, 254, RULE_type_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2022);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,241,_ctx) ) {
			case 1:
				{
				setState(2021);
				attributes();
				}
				break;
			}
			setState(2025);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if ((((_la) & ~0x3f) == 0 && ((1L << _la) & -9223231299364290560L) != 0) || ((((_la - 72)) & ~0x3f) == 0 && ((1L << (_la - 72)) & 2315987240947564161L) != 0)) {
				{
				setState(2024);
				all_member_modifiers();
				}
			}

			setState(2034);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case CLASS:
				{
				setState(2027);
				class_definition();
				}
				break;
			case RECORD:
				{
				setState(2028);
				record_definition();
				}
				break;
			case UNION:
				{
				setState(2029);
				union_definition();
				}
				break;
			case REF:
			case STRUCT:
				{
				setState(2030);
				struct_definition();
				}
				break;
			case INTERFACE:
				{
				setState(2031);
				interface_definition();
				}
				break;
			case ENUM:
				{
				setState(2032);
				enum_definition();
				}
				break;
			case DELEGATE:
				{
				setState(2033);
				delegate_definition();
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Qualified_alias_memberContext extends ParserRuleContext {
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public TerminalNode DOUBLE_COLON() { return getToken(CSharpParser.DOUBLE_COLON, 0); }
		public Type_argument_listContext type_argument_list() {
			return getRuleContext(Type_argument_listContext.class,0);
		}
		public Qualified_alias_memberContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_qualified_alias_member; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterQualified_alias_member(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitQualified_alias_member(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitQualified_alias_member(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Qualified_alias_memberContext qualified_alias_member() throws RecognitionException {
		Qualified_alias_memberContext _localctx = new Qualified_alias_memberContext(_ctx, getState());
		enterRule(_localctx, 256, RULE_qualified_alias_member);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2036);
			identifier();
			setState(2037);
			match(DOUBLE_COLON);
			setState(2038);
			identifier();
			setState(2040);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,244,_ctx) ) {
			case 1:
				{
				setState(2039);
				type_argument_list();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_parameter_listContext extends ParserRuleContext {
		public TerminalNode LT() { return getToken(CSharpParser.LT, 0); }
		public List<Type_parameterContext> type_parameter() {
			return getRuleContexts(Type_parameterContext.class);
		}
		public Type_parameterContext type_parameter(int i) {
			return getRuleContext(Type_parameterContext.class,i);
		}
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Type_parameter_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_parameter_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_parameter_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_parameter_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_parameter_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_parameter_listContext type_parameter_list() throws RecognitionException {
		Type_parameter_listContext _localctx = new Type_parameter_listContext(_ctx, getState());
		enterRule(_localctx, 258, RULE_type_parameter_list);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2042);
			match(LT);
			setState(2043);
			type_parameter();
			setState(2048);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2044);
				match(COMMA);
				setState(2045);
				type_parameter();
				}
				}
				setState(2050);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(2051);
			match(GT);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_parameterContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Type_parameterContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_parameter; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_parameter(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_parameter(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_parameter(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_parameterContext type_parameter() throws RecognitionException {
		Type_parameterContext _localctx = new Type_parameterContext(_ctx, getState());
		enterRule(_localctx, 260, RULE_type_parameter);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2054);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,246,_ctx) ) {
			case 1:
				{
				setState(2053);
				attributes();
				}
				break;
			}
			setState(2056);
			identifier();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Class_baseContext extends ParserRuleContext {
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Class_typeContext class_type() {
			return getRuleContext(Class_typeContext.class,0);
		}
		public Argument_list_parensContext argument_list_parens() {
			return getRuleContext(Argument_list_parensContext.class,0);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public List<Namespace_or_type_nameContext> namespace_or_type_name() {
			return getRuleContexts(Namespace_or_type_nameContext.class);
		}
		public Namespace_or_type_nameContext namespace_or_type_name(int i) {
			return getRuleContext(Namespace_or_type_nameContext.class,i);
		}
		public Class_baseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_class_base; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterClass_base(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitClass_base(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitClass_base(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Class_baseContext class_base() throws RecognitionException {
		Class_baseContext _localctx = new Class_baseContext(_ctx, getState());
		enterRule(_localctx, 262, RULE_class_base);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2058);
			match(COLON);
			setState(2059);
			class_type();
			setState(2061);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==OPEN_PARENS) {
				{
				setState(2060);
				argument_list_parens();
				}
			}

			setState(2067);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2063);
				match(COMMA);
				setState(2064);
				namespace_or_type_name();
				}
				}
				setState(2069);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Argument_list_parensContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Argument_listContext argument_list() {
			return getRuleContext(Argument_listContext.class,0);
		}
		public Argument_list_parensContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_argument_list_parens; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterArgument_list_parens(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitArgument_list_parens(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitArgument_list_parens(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Argument_list_parensContext argument_list_parens() throws RecognitionException {
		Argument_list_parensContext _localctx = new Argument_list_parensContext(_ctx, getState());
		enterRule(_localctx, 264, RULE_argument_list_parens);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2070);
			match(OPEN_PARENS);
			setState(2072);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,249,_ctx) ) {
			case 1:
				{
				setState(2071);
				argument_list();
				}
				break;
			}
			setState(2074);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Interface_type_listContext extends ParserRuleContext {
		public List<Namespace_or_type_nameContext> namespace_or_type_name() {
			return getRuleContexts(Namespace_or_type_nameContext.class);
		}
		public Namespace_or_type_nameContext namespace_or_type_name(int i) {
			return getRuleContext(Namespace_or_type_nameContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Interface_type_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_interface_type_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInterface_type_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInterface_type_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInterface_type_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Interface_type_listContext interface_type_list() throws RecognitionException {
		Interface_type_listContext _localctx = new Interface_type_listContext(_ctx, getState());
		enterRule(_localctx, 266, RULE_interface_type_list);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2076);
			namespace_or_type_name();
			setState(2081);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2077);
				match(COMMA);
				setState(2078);
				namespace_or_type_name();
				}
				}
				setState(2083);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_parameter_constraints_clausesContext extends ParserRuleContext {
		public List<Type_parameter_constraints_clauseContext> type_parameter_constraints_clause() {
			return getRuleContexts(Type_parameter_constraints_clauseContext.class);
		}
		public Type_parameter_constraints_clauseContext type_parameter_constraints_clause(int i) {
			return getRuleContext(Type_parameter_constraints_clauseContext.class,i);
		}
		public Type_parameter_constraints_clausesContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_parameter_constraints_clauses; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_parameter_constraints_clauses(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_parameter_constraints_clauses(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_parameter_constraints_clauses(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() throws RecognitionException {
		Type_parameter_constraints_clausesContext _localctx = new Type_parameter_constraints_clausesContext(_ctx, getState());
		enterRule(_localctx, 268, RULE_type_parameter_constraints_clauses);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2085); 
			_errHandler.sync(this);
			_la = _input.LA(1);
			do {
				{
				{
				setState(2084);
				type_parameter_constraints_clause();
				}
				}
				setState(2087); 
				_errHandler.sync(this);
				_la = _input.LA(1);
			} while ( _la==WHERE );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_parameter_constraints_clauseContext extends ParserRuleContext {
		public TerminalNode WHERE() { return getToken(CSharpParser.WHERE, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Type_parameter_constraintsContext type_parameter_constraints() {
			return getRuleContext(Type_parameter_constraintsContext.class,0);
		}
		public Type_parameter_constraints_clauseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_parameter_constraints_clause; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_parameter_constraints_clause(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_parameter_constraints_clause(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_parameter_constraints_clause(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_parameter_constraints_clauseContext type_parameter_constraints_clause() throws RecognitionException {
		Type_parameter_constraints_clauseContext _localctx = new Type_parameter_constraints_clauseContext(_ctx, getState());
		enterRule(_localctx, 270, RULE_type_parameter_constraints_clause);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2089);
			match(WHERE);
			setState(2090);
			identifier();
			setState(2091);
			match(COLON);
			setState(2092);
			type_parameter_constraints();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_parameter_constraintsContext extends ParserRuleContext {
		public List<Type_parameter_constraintContext> type_parameter_constraint() {
			return getRuleContexts(Type_parameter_constraintContext.class);
		}
		public Type_parameter_constraintContext type_parameter_constraint(int i) {
			return getRuleContext(Type_parameter_constraintContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Type_parameter_constraintsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_parameter_constraints; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_parameter_constraints(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_parameter_constraints(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_parameter_constraints(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_parameter_constraintsContext type_parameter_constraints() throws RecognitionException {
		Type_parameter_constraintsContext _localctx = new Type_parameter_constraintsContext(_ctx, getState());
		enterRule(_localctx, 272, RULE_type_parameter_constraints);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2094);
			type_parameter_constraint();
			setState(2099);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2095);
				match(COMMA);
				setState(2096);
				type_parameter_constraint();
				}
				}
				setState(2101);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Type_parameter_constraintContext extends ParserRuleContext {
		public TerminalNode CLASS() { return getToken(CSharpParser.CLASS, 0); }
		public TerminalNode INTERR() { return getToken(CSharpParser.INTERR, 0); }
		public TerminalNode STRUCT() { return getToken(CSharpParser.STRUCT, 0); }
		public TerminalNode DEFAULT() { return getToken(CSharpParser.DEFAULT, 0); }
		public Constructor_constraintContext constructor_constraint() {
			return getRuleContext(Constructor_constraintContext.class,0);
		}
		public TerminalNode ALLOWS() { return getToken(CSharpParser.ALLOWS, 0); }
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Type_parameter_constraintContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_type_parameter_constraint; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterType_parameter_constraint(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitType_parameter_constraint(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitType_parameter_constraint(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Type_parameter_constraintContext type_parameter_constraint() throws RecognitionException {
		Type_parameter_constraintContext _localctx = new Type_parameter_constraintContext(_ctx, getState());
		enterRule(_localctx, 274, RULE_type_parameter_constraint);
		int _la;
		try {
			setState(2113);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,254,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2102);
				match(CLASS);
				setState(2104);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==INTERR) {
					{
					setState(2103);
					match(INTERR);
					}
				}

				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2106);
				match(STRUCT);
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(2107);
				match(DEFAULT);
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(2108);
				constructor_constraint();
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(2109);
				match(ALLOWS);
				setState(2110);
				match(REF);
				setState(2111);
				match(STRUCT);
				}
				break;
			case 6:
				enterOuterAlt(_localctx, 6);
				{
				setState(2112);
				type_();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Primary_constraintContext extends ParserRuleContext {
		public Class_typeContext class_type() {
			return getRuleContext(Class_typeContext.class,0);
		}
		public TerminalNode CLASS() { return getToken(CSharpParser.CLASS, 0); }
		public TerminalNode INTERR() { return getToken(CSharpParser.INTERR, 0); }
		public TerminalNode STRUCT() { return getToken(CSharpParser.STRUCT, 0); }
		public TerminalNode UNMANAGED() { return getToken(CSharpParser.UNMANAGED, 0); }
		public Primary_constraintContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_primary_constraint; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPrimary_constraint(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPrimary_constraint(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPrimary_constraint(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Primary_constraintContext primary_constraint() throws RecognitionException {
		Primary_constraintContext _localctx = new Primary_constraintContext(_ctx, getState());
		enterRule(_localctx, 276, RULE_primary_constraint);
		int _la;
		try {
			setState(2122);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,256,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2115);
				class_type();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2116);
				match(CLASS);
				setState(2118);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==INTERR) {
					{
					setState(2117);
					match(INTERR);
					}
				}

				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(2120);
				match(STRUCT);
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(2121);
				match(UNMANAGED);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Secondary_constraintsContext extends ParserRuleContext {
		public List<Namespace_or_type_nameContext> namespace_or_type_name() {
			return getRuleContexts(Namespace_or_type_nameContext.class);
		}
		public Namespace_or_type_nameContext namespace_or_type_name(int i) {
			return getRuleContext(Namespace_or_type_nameContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Secondary_constraintsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_secondary_constraints; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSecondary_constraints(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSecondary_constraints(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSecondary_constraints(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Secondary_constraintsContext secondary_constraints() throws RecognitionException {
		Secondary_constraintsContext _localctx = new Secondary_constraintsContext(_ctx, getState());
		enterRule(_localctx, 278, RULE_secondary_constraints);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2124);
			namespace_or_type_name();
			setState(2129);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2125);
				match(COMMA);
				setState(2126);
				namespace_or_type_name();
				}
				}
				setState(2131);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Constructor_constraintContext extends ParserRuleContext {
		public TerminalNode NEW() { return getToken(CSharpParser.NEW, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Constructor_constraintContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_constructor_constraint; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterConstructor_constraint(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitConstructor_constraint(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitConstructor_constraint(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Constructor_constraintContext constructor_constraint() throws RecognitionException {
		Constructor_constraintContext _localctx = new Constructor_constraintContext(_ctx, getState());
		enterRule(_localctx, 280, RULE_constructor_constraint);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2132);
			match(NEW);
			setState(2133);
			match(OPEN_PARENS);
			setState(2134);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Class_bodyContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Class_member_declarationsContext class_member_declarations() {
			return getRuleContext(Class_member_declarationsContext.class,0);
		}
		public Class_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_class_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterClass_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitClass_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitClass_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Class_bodyContext class_body() throws RecognitionException {
		Class_bodyContext _localctx = new Class_bodyContext(_ctx, getState());
		enterRule(_localctx, 282, RULE_class_body);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2136);
			match(OPEN_BRACE);
			setState(2138);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,258,_ctx) ) {
			case 1:
				{
				setState(2137);
				class_member_declarations();
				}
				break;
			}
			setState(2140);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Class_member_declarationsContext extends ParserRuleContext {
		public List<Class_member_declarationContext> class_member_declaration() {
			return getRuleContexts(Class_member_declarationContext.class);
		}
		public Class_member_declarationContext class_member_declaration(int i) {
			return getRuleContext(Class_member_declarationContext.class,i);
		}
		public Class_member_declarationsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_class_member_declarations; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterClass_member_declarations(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitClass_member_declarations(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitClass_member_declarations(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Class_member_declarationsContext class_member_declarations() throws RecognitionException {
		Class_member_declarationsContext _localctx = new Class_member_declarationsContext(_ctx, getState());
		enterRule(_localctx, 284, RULE_class_member_declarations);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2143); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(2142);
					class_member_declaration();
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(2145); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,259,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Class_member_declarationContext extends ParserRuleContext {
		public Common_member_declarationContext common_member_declaration() {
			return getRuleContext(Common_member_declarationContext.class,0);
		}
		public Destructor_definitionContext destructor_definition() {
			return getRuleContext(Destructor_definitionContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public All_member_modifiersContext all_member_modifiers() {
			return getRuleContext(All_member_modifiersContext.class,0);
		}
		public Class_member_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_class_member_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterClass_member_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitClass_member_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitClass_member_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Class_member_declarationContext class_member_declaration() throws RecognitionException {
		Class_member_declarationContext _localctx = new Class_member_declarationContext(_ctx, getState());
		enterRule(_localctx, 286, RULE_class_member_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2148);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,260,_ctx) ) {
			case 1:
				{
				setState(2147);
				attributes();
				}
				break;
			}
			setState(2151);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,261,_ctx) ) {
			case 1:
				{
				setState(2150);
				all_member_modifiers();
				}
				break;
			}
			setState(2155);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,262,_ctx) ) {
			case 1:
				{
				setState(2153);
				common_member_declaration();
				}
				break;
			case 2:
				{
				setState(2154);
				destructor_definition();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class All_member_modifiersContext extends ParserRuleContext {
		public List<All_member_modifierContext> all_member_modifier() {
			return getRuleContexts(All_member_modifierContext.class);
		}
		public All_member_modifierContext all_member_modifier(int i) {
			return getRuleContext(All_member_modifierContext.class,i);
		}
		public All_member_modifiersContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_all_member_modifiers; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAll_member_modifiers(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAll_member_modifiers(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAll_member_modifiers(this);
			else return visitor.visitChildren(this);
		}
	}

	public final All_member_modifiersContext all_member_modifiers() throws RecognitionException {
		All_member_modifiersContext _localctx = new All_member_modifiersContext(_ctx, getState());
		enterRule(_localctx, 288, RULE_all_member_modifiers);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2158); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(2157);
					all_member_modifier();
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(2160); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,263,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class All_member_modifierContext extends ParserRuleContext {
		public TerminalNode NEW() { return getToken(CSharpParser.NEW, 0); }
		public TerminalNode PUBLIC() { return getToken(CSharpParser.PUBLIC, 0); }
		public TerminalNode PROTECTED() { return getToken(CSharpParser.PROTECTED, 0); }
		public TerminalNode INTERNAL() { return getToken(CSharpParser.INTERNAL, 0); }
		public TerminalNode PRIVATE() { return getToken(CSharpParser.PRIVATE, 0); }
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public TerminalNode VOLATILE() { return getToken(CSharpParser.VOLATILE, 0); }
		public TerminalNode VIRTUAL() { return getToken(CSharpParser.VIRTUAL, 0); }
		public TerminalNode SEALED() { return getToken(CSharpParser.SEALED, 0); }
		public TerminalNode OVERRIDE() { return getToken(CSharpParser.OVERRIDE, 0); }
		public TerminalNode ABSTRACT() { return getToken(CSharpParser.ABSTRACT, 0); }
		public TerminalNode STATIC() { return getToken(CSharpParser.STATIC, 0); }
		public TerminalNode UNSAFE() { return getToken(CSharpParser.UNSAFE, 0); }
		public TerminalNode EXTERN() { return getToken(CSharpParser.EXTERN, 0); }
		public TerminalNode PARTIAL() { return getToken(CSharpParser.PARTIAL, 0); }
		public TerminalNode ASYNC() { return getToken(CSharpParser.ASYNC, 0); }
		public TerminalNode REQUIRED() { return getToken(CSharpParser.REQUIRED, 0); }
		public TerminalNode FILE() { return getToken(CSharpParser.FILE, 0); }
		public TerminalNode CLOSED() { return getToken(CSharpParser.CLOSED, 0); }
		public All_member_modifierContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_all_member_modifier; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAll_member_modifier(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAll_member_modifier(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAll_member_modifier(this);
			else return visitor.visitChildren(this);
		}
	}

	public final All_member_modifierContext all_member_modifier() throws RecognitionException {
		All_member_modifierContext _localctx = new All_member_modifierContext(_ctx, getState());
		enterRule(_localctx, 290, RULE_all_member_modifier);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2162);
			_la = _input.LA(1);
			if ( !((((_la) & ~0x3f) == 0 && ((1L << _la) & -9223231299364290560L) != 0) || ((((_la - 72)) & ~0x3f) == 0 && ((1L << (_la - 72)) & 2315987240947564161L) != 0)) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Common_member_declarationContext extends ParserRuleContext {
		public Extension_definitionContext extension_definition() {
			return getRuleContext(Extension_definitionContext.class,0);
		}
		public Union_definitionContext union_definition() {
			return getRuleContext(Union_definitionContext.class,0);
		}
		public Record_definitionContext record_definition() {
			return getRuleContext(Record_definitionContext.class,0);
		}
		public Constant_declarationContext constant_declaration() {
			return getRuleContext(Constant_declarationContext.class,0);
		}
		public Typed_member_declarationContext typed_member_declaration() {
			return getRuleContext(Typed_member_declarationContext.class,0);
		}
		public Event_declarationContext event_declaration() {
			return getRuleContext(Event_declarationContext.class,0);
		}
		public Conversion_operator_declaratorContext conversion_operator_declarator() {
			return getRuleContext(Conversion_operator_declaratorContext.class,0);
		}
		public BodyContext body() {
			return getRuleContext(BodyContext.class,0);
		}
		public Constructor_declarationContext constructor_declaration() {
			return getRuleContext(Constructor_declarationContext.class,0);
		}
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public Method_declarationContext method_declaration() {
			return getRuleContext(Method_declarationContext.class,0);
		}
		public Operator_declarationContext operator_declaration() {
			return getRuleContext(Operator_declarationContext.class,0);
		}
		public Namespace_or_type_nameContext namespace_or_type_name() {
			return getRuleContext(Namespace_or_type_nameContext.class,0);
		}
		public TerminalNode DOT() { return getToken(CSharpParser.DOT, 0); }
		public Class_definitionContext class_definition() {
			return getRuleContext(Class_definitionContext.class,0);
		}
		public Struct_definitionContext struct_definition() {
			return getRuleContext(Struct_definitionContext.class,0);
		}
		public Interface_definitionContext interface_definition() {
			return getRuleContext(Interface_definitionContext.class,0);
		}
		public Enum_definitionContext enum_definition() {
			return getRuleContext(Enum_definitionContext.class,0);
		}
		public Delegate_definitionContext delegate_definition() {
			return getRuleContext(Delegate_definitionContext.class,0);
		}
		public Common_member_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_common_member_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterCommon_member_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitCommon_member_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitCommon_member_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Common_member_declarationContext common_member_declaration() throws RecognitionException {
		Common_member_declarationContext _localctx = new Common_member_declarationContext(_ctx, getState());
		enterRule(_localctx, 292, RULE_common_member_declaration);
		try {
			setState(2190);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,265,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2164);
				extension_definition();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2165);
				union_definition();
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(2166);
				record_definition();
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(2167);
				constant_declaration();
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(2168);
				if (!(!this.IsTypeDeclarationStart())) throw new FailedPredicateException(this, "!this.IsTypeDeclarationStart()");
				setState(2169);
				if (!(this.IsNotContextualModifier())) throw new FailedPredicateException(this, "this.IsNotContextualModifier()");
				setState(2170);
				typed_member_declaration();
				}
				break;
			case 6:
				enterOuterAlt(_localctx, 6);
				{
				setState(2171);
				event_declaration();
				}
				break;
			case 7:
				enterOuterAlt(_localctx, 7);
				{
				setState(2172);
				conversion_operator_declarator();
				setState(2173);
				body();
				}
				break;
			case 8:
				enterOuterAlt(_localctx, 8);
				{
				setState(2175);
				constructor_declaration();
				}
				break;
			case 9:
				enterOuterAlt(_localctx, 9);
				{
				setState(2176);
				match(VOID);
				setState(2177);
				method_declaration();
				}
				break;
			case 10:
				enterOuterAlt(_localctx, 10);
				{
				setState(2178);
				match(VOID);
				setState(2182);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,264,_ctx) ) {
				case 1:
					{
					setState(2179);
					namespace_or_type_name();
					setState(2180);
					match(DOT);
					}
					break;
				}
				setState(2184);
				operator_declaration();
				}
				break;
			case 11:
				enterOuterAlt(_localctx, 11);
				{
				setState(2185);
				class_definition();
				}
				break;
			case 12:
				enterOuterAlt(_localctx, 12);
				{
				setState(2186);
				struct_definition();
				}
				break;
			case 13:
				enterOuterAlt(_localctx, 13);
				{
				setState(2187);
				interface_definition();
				}
				break;
			case 14:
				enterOuterAlt(_localctx, 14);
				{
				setState(2188);
				enum_definition();
				}
				break;
			case 15:
				enterOuterAlt(_localctx, 15);
				{
				setState(2189);
				delegate_definition();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Typed_member_declarationContext extends ParserRuleContext {
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Namespace_or_type_nameContext namespace_or_type_name() {
			return getRuleContext(Namespace_or_type_nameContext.class,0);
		}
		public TerminalNode DOT() { return getToken(CSharpParser.DOT, 0); }
		public Indexer_declarationContext indexer_declaration() {
			return getRuleContext(Indexer_declarationContext.class,0);
		}
		public Method_declarationContext method_declaration() {
			return getRuleContext(Method_declarationContext.class,0);
		}
		public Property_declarationContext property_declaration() {
			return getRuleContext(Property_declarationContext.class,0);
		}
		public Operator_declarationContext operator_declaration() {
			return getRuleContext(Operator_declarationContext.class,0);
		}
		public Field_declarationContext field_declaration() {
			return getRuleContext(Field_declarationContext.class,0);
		}
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public Typed_member_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_typed_member_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterTyped_member_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitTyped_member_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitTyped_member_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Typed_member_declarationContext typed_member_declaration() throws RecognitionException {
		Typed_member_declarationContext _localctx = new Typed_member_declarationContext(_ctx, getState());
		enterRule(_localctx, 294, RULE_typed_member_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2196);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,267,_ctx) ) {
			case 1:
				{
				setState(2192);
				match(REF);
				setState(2194);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,266,_ctx) ) {
				case 1:
					{
					setState(2193);
					match(READONLY);
					}
					break;
				}
				}
				break;
			}
			setState(2198);
			type_();
			setState(2213);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,269,_ctx) ) {
			case 1:
				{
				setState(2199);
				namespace_or_type_name();
				setState(2200);
				match(DOT);
				setState(2201);
				indexer_declaration();
				}
				break;
			case 2:
				{
				setState(2203);
				method_declaration();
				}
				break;
			case 3:
				{
				setState(2204);
				property_declaration();
				}
				break;
			case 4:
				{
				setState(2205);
				indexer_declaration();
				}
				break;
			case 5:
				{
				setState(2209);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,268,_ctx) ) {
				case 1:
					{
					setState(2206);
					namespace_or_type_name();
					setState(2207);
					match(DOT);
					}
					break;
				}
				setState(2211);
				operator_declaration();
				}
				break;
			case 6:
				{
				setState(2212);
				field_declaration();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Constant_declaratorsContext extends ParserRuleContext {
		public List<Constant_declaratorContext> constant_declarator() {
			return getRuleContexts(Constant_declaratorContext.class);
		}
		public Constant_declaratorContext constant_declarator(int i) {
			return getRuleContext(Constant_declaratorContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Constant_declaratorsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_constant_declarators; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterConstant_declarators(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitConstant_declarators(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitConstant_declarators(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Constant_declaratorsContext constant_declarators() throws RecognitionException {
		Constant_declaratorsContext _localctx = new Constant_declaratorsContext(_ctx, getState());
		enterRule(_localctx, 296, RULE_constant_declarators);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2215);
			constant_declarator();
			setState(2220);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2216);
				match(COMMA);
				setState(2217);
				constant_declarator();
				}
				}
				setState(2222);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Constant_declaratorContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Constant_declaratorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_constant_declarator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterConstant_declarator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitConstant_declarator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitConstant_declarator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Constant_declaratorContext constant_declarator() throws RecognitionException {
		Constant_declaratorContext _localctx = new Constant_declaratorContext(_ctx, getState());
		enterRule(_localctx, 298, RULE_constant_declarator);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2223);
			identifier();
			setState(2224);
			match(ASSIGNMENT);
			setState(2225);
			expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Variable_declaratorsContext extends ParserRuleContext {
		public List<Variable_declaratorContext> variable_declarator() {
			return getRuleContexts(Variable_declaratorContext.class);
		}
		public Variable_declaratorContext variable_declarator(int i) {
			return getRuleContext(Variable_declaratorContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Variable_declaratorsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_variable_declarators; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterVariable_declarators(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitVariable_declarators(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitVariable_declarators(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Variable_declaratorsContext variable_declarators() throws RecognitionException {
		Variable_declaratorsContext _localctx = new Variable_declaratorsContext(_ctx, getState());
		enterRule(_localctx, 300, RULE_variable_declarators);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2227);
			variable_declarator();
			setState(2232);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2228);
				match(COMMA);
				setState(2229);
				variable_declarator();
				}
				}
				setState(2234);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Variable_declaratorContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public Variable_initializerContext variable_initializer() {
			return getRuleContext(Variable_initializerContext.class,0);
		}
		public Variable_declaratorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_variable_declarator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterVariable_declarator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitVariable_declarator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitVariable_declarator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Variable_declaratorContext variable_declarator() throws RecognitionException {
		Variable_declaratorContext _localctx = new Variable_declaratorContext(_ctx, getState());
		enterRule(_localctx, 302, RULE_variable_declarator);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2235);
			identifier();
			setState(2238);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==ASSIGNMENT) {
				{
				setState(2236);
				match(ASSIGNMENT);
				setState(2237);
				variable_initializer();
				}
			}

			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Variable_initializerContext extends ParserRuleContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Array_initializerContext array_initializer() {
			return getRuleContext(Array_initializerContext.class,0);
		}
		public Variable_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_variable_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterVariable_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitVariable_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitVariable_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Variable_initializerContext variable_initializer() throws RecognitionException {
		Variable_initializerContext _localctx = new Variable_initializerContext(_ctx, getState());
		enterRule(_localctx, 304, RULE_variable_initializer);
		try {
			setState(2242);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,273,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2240);
				expression();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2241);
				array_initializer();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Return_typeContext extends ParserRuleContext {
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public Return_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_return_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterReturn_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitReturn_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitReturn_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Return_typeContext return_type() throws RecognitionException {
		Return_typeContext _localctx = new Return_typeContext(_ctx, getState());
		enterRule(_localctx, 306, RULE_return_type);
		try {
			setState(2246);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,274,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2244);
				type_();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2245);
				match(VOID);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Member_nameContext extends ParserRuleContext {
		public Namespace_or_type_nameContext namespace_or_type_name() {
			return getRuleContext(Namespace_or_type_nameContext.class,0);
		}
		public Member_nameContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_member_name; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMember_name(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMember_name(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMember_name(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Member_nameContext member_name() throws RecognitionException {
		Member_nameContext _localctx = new Member_nameContext(_ctx, getState());
		enterRule(_localctx, 308, RULE_member_name);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2248);
			namespace_or_type_name();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Method_bodyContext extends ParserRuleContext {
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Method_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_method_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMethod_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMethod_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMethod_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Method_bodyContext method_body() throws RecognitionException {
		Method_bodyContext _localctx = new Method_bodyContext(_ctx, getState());
		enterRule(_localctx, 310, RULE_method_body);
		try {
			setState(2252);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				enterOuterAlt(_localctx, 1);
				{
				setState(2250);
				block();
				}
				break;
			case SEMICOLON:
				enterOuterAlt(_localctx, 2);
				{
				setState(2251);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Formal_parameter_listContext extends ParserRuleContext {
		public Parameter_arrayContext parameter_array() {
			return getRuleContext(Parameter_arrayContext.class,0);
		}
		public Fixed_parametersContext fixed_parameters() {
			return getRuleContext(Fixed_parametersContext.class,0);
		}
		public TerminalNode COMMA() { return getToken(CSharpParser.COMMA, 0); }
		public Formal_parameter_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_formal_parameter_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFormal_parameter_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFormal_parameter_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFormal_parameter_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Formal_parameter_listContext formal_parameter_list() throws RecognitionException {
		Formal_parameter_listContext _localctx = new Formal_parameter_listContext(_ctx, getState());
		enterRule(_localctx, 312, RULE_formal_parameter_list);
		int _la;
		try {
			setState(2260);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,277,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2254);
				parameter_array();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2255);
				fixed_parameters();
				setState(2258);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==COMMA) {
					{
					setState(2256);
					match(COMMA);
					setState(2257);
					parameter_array();
					}
				}

				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Fixed_parametersContext extends ParserRuleContext {
		public List<Fixed_parameterContext> fixed_parameter() {
			return getRuleContexts(Fixed_parameterContext.class);
		}
		public Fixed_parameterContext fixed_parameter(int i) {
			return getRuleContext(Fixed_parameterContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Fixed_parametersContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_fixed_parameters; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFixed_parameters(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFixed_parameters(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFixed_parameters(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Fixed_parametersContext fixed_parameters() throws RecognitionException {
		Fixed_parametersContext _localctx = new Fixed_parametersContext(_ctx, getState());
		enterRule(_localctx, 314, RULE_fixed_parameters);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2262);
			fixed_parameter();
			setState(2267);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,278,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(2263);
					match(COMMA);
					setState(2264);
					fixed_parameter();
					}
					} 
				}
				setState(2269);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,278,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Fixed_parameterContext extends ParserRuleContext {
		public Arg_declarationContext arg_declaration() {
			return getRuleContext(Arg_declarationContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Parameter_modifierContext parameter_modifier() {
			return getRuleContext(Parameter_modifierContext.class,0);
		}
		public TerminalNode ARGLIST() { return getToken(CSharpParser.ARGLIST, 0); }
		public Fixed_parameterContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_fixed_parameter; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFixed_parameter(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFixed_parameter(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFixed_parameter(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Fixed_parameterContext fixed_parameter() throws RecognitionException {
		Fixed_parameterContext _localctx = new Fixed_parameterContext(_ctx, getState());
		enterRule(_localctx, 316, RULE_fixed_parameter);
		try {
			setState(2278);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,281,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2271);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,279,_ctx) ) {
				case 1:
					{
					setState(2270);
					attributes();
					}
					break;
				}
				setState(2274);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,280,_ctx) ) {
				case 1:
					{
					setState(2273);
					parameter_modifier();
					}
					break;
				}
				setState(2276);
				arg_declaration();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2277);
				match(ARGLIST);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Parameter_modifierContext extends ParserRuleContext {
		public List<TerminalNode> REF() { return getTokens(CSharpParser.REF); }
		public TerminalNode REF(int i) {
			return getToken(CSharpParser.REF, i);
		}
		public List<TerminalNode> OUT() { return getTokens(CSharpParser.OUT); }
		public TerminalNode OUT(int i) {
			return getToken(CSharpParser.OUT, i);
		}
		public List<TerminalNode> IN() { return getTokens(CSharpParser.IN); }
		public TerminalNode IN(int i) {
			return getToken(CSharpParser.IN, i);
		}
		public List<TerminalNode> THIS() { return getTokens(CSharpParser.THIS); }
		public TerminalNode THIS(int i) {
			return getToken(CSharpParser.THIS, i);
		}
		public List<TerminalNode> SCOPED() { return getTokens(CSharpParser.SCOPED); }
		public TerminalNode SCOPED(int i) {
			return getToken(CSharpParser.SCOPED, i);
		}
		public List<TerminalNode> READONLY() { return getTokens(CSharpParser.READONLY); }
		public TerminalNode READONLY(int i) {
			return getToken(CSharpParser.READONLY, i);
		}
		public Parameter_modifierContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_parameter_modifier; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterParameter_modifier(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitParameter_modifier(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitParameter_modifier(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Parameter_modifierContext parameter_modifier() throws RecognitionException {
		Parameter_modifierContext _localctx = new Parameter_modifierContext(_ctx, getState());
		enterRule(_localctx, 318, RULE_parameter_modifier);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2281); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(2280);
					_la = _input.LA(1);
					if ( !(_la==IN || ((((_la - 78)) & ~0x3f) == 0 && ((1L << (_la - 78)) & 72057594042122625L) != 0)) ) {
					_errHandler.recoverInline(this);
					}
					else {
						if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
						_errHandler.reportMatch(this);
						consume();
					}
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(2283); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,282,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Parameter_arrayContext extends ParserRuleContext {
		public TerminalNode PARAMS() { return getToken(CSharpParser.PARAMS, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public TerminalNode SCOPED() { return getToken(CSharpParser.SCOPED, 0); }
		public Parameter_arrayContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_parameter_array; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterParameter_array(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitParameter_array(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitParameter_array(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Parameter_arrayContext parameter_array() throws RecognitionException {
		Parameter_arrayContext _localctx = new Parameter_arrayContext(_ctx, getState());
		enterRule(_localctx, 320, RULE_parameter_array);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2286);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,283,_ctx) ) {
			case 1:
				{
				setState(2285);
				attributes();
				}
				break;
			}
			setState(2289);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==SCOPED) {
				{
				setState(2288);
				match(SCOPED);
				}
			}

			setState(2291);
			match(PARAMS);
			setState(2292);
			type_();
			setState(2293);
			identifier();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Accessor_declarationsContext extends ParserRuleContext {
		public AttributesContext attrs;
		public Accessor_modifierContext mods;
		public TerminalNode GET() { return getToken(CSharpParser.GET, 0); }
		public Accessor_bodyContext accessor_body() {
			return getRuleContext(Accessor_bodyContext.class,0);
		}
		public TerminalNode SET() { return getToken(CSharpParser.SET, 0); }
		public TerminalNode INIT() { return getToken(CSharpParser.INIT, 0); }
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Accessor_modifierContext accessor_modifier() {
			return getRuleContext(Accessor_modifierContext.class,0);
		}
		public Set_accessor_declarationContext set_accessor_declaration() {
			return getRuleContext(Set_accessor_declarationContext.class,0);
		}
		public Get_accessor_declarationContext get_accessor_declaration() {
			return getRuleContext(Get_accessor_declarationContext.class,0);
		}
		public Accessor_declarationsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_accessor_declarations; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAccessor_declarations(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAccessor_declarations(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAccessor_declarations(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Accessor_declarationsContext accessor_declarations() throws RecognitionException {
		Accessor_declarationsContext _localctx = new Accessor_declarationsContext(_ctx, getState());
		enterRule(_localctx, 322, RULE_accessor_declarations);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2296);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,285,_ctx) ) {
			case 1:
				{
				setState(2295);
				((Accessor_declarationsContext)_localctx).attrs = attributes();
				}
				break;
			}
			setState(2299);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (((((_la - 63)) & ~0x3f) == 0 && ((1L << (_la - 63)) & 5767169L) != 0)) {
				{
				setState(2298);
				((Accessor_declarationsContext)_localctx).mods = accessor_modifier();
				}
			}

			setState(2311);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case GET:
				{
				setState(2301);
				match(GET);
				setState(2302);
				accessor_body();
				setState(2304);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,287,_ctx) ) {
				case 1:
					{
					setState(2303);
					set_accessor_declaration();
					}
					break;
				}
				}
				break;
			case SET:
			case INIT:
				{
				setState(2306);
				_la = _input.LA(1);
				if ( !(_la==SET || _la==INIT) ) {
				_errHandler.recoverInline(this);
				}
				else {
					if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
					_errHandler.reportMatch(this);
					consume();
				}
				setState(2307);
				accessor_body();
				setState(2309);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,288,_ctx) ) {
				case 1:
					{
					setState(2308);
					get_accessor_declaration();
					}
					break;
				}
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Get_accessor_declarationContext extends ParserRuleContext {
		public TerminalNode GET() { return getToken(CSharpParser.GET, 0); }
		public Accessor_bodyContext accessor_body() {
			return getRuleContext(Accessor_bodyContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Accessor_modifierContext accessor_modifier() {
			return getRuleContext(Accessor_modifierContext.class,0);
		}
		public Get_accessor_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_get_accessor_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterGet_accessor_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitGet_accessor_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitGet_accessor_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Get_accessor_declarationContext get_accessor_declaration() throws RecognitionException {
		Get_accessor_declarationContext _localctx = new Get_accessor_declarationContext(_ctx, getState());
		enterRule(_localctx, 324, RULE_get_accessor_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2314);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,290,_ctx) ) {
			case 1:
				{
				setState(2313);
				attributes();
				}
				break;
			}
			setState(2317);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (((((_la - 63)) & ~0x3f) == 0 && ((1L << (_la - 63)) & 5767169L) != 0)) {
				{
				setState(2316);
				accessor_modifier();
				}
			}

			setState(2319);
			match(GET);
			setState(2320);
			accessor_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Set_accessor_declarationContext extends ParserRuleContext {
		public Accessor_bodyContext accessor_body() {
			return getRuleContext(Accessor_bodyContext.class,0);
		}
		public TerminalNode SET() { return getToken(CSharpParser.SET, 0); }
		public TerminalNode INIT() { return getToken(CSharpParser.INIT, 0); }
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Accessor_modifierContext accessor_modifier() {
			return getRuleContext(Accessor_modifierContext.class,0);
		}
		public Set_accessor_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_set_accessor_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterSet_accessor_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitSet_accessor_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitSet_accessor_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Set_accessor_declarationContext set_accessor_declaration() throws RecognitionException {
		Set_accessor_declarationContext _localctx = new Set_accessor_declarationContext(_ctx, getState());
		enterRule(_localctx, 326, RULE_set_accessor_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2323);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,292,_ctx) ) {
			case 1:
				{
				setState(2322);
				attributes();
				}
				break;
			}
			setState(2326);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (((((_la - 63)) & ~0x3f) == 0 && ((1L << (_la - 63)) & 5767169L) != 0)) {
				{
				setState(2325);
				accessor_modifier();
				}
			}

			setState(2328);
			_la = _input.LA(1);
			if ( !(_la==SET || _la==INIT) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			setState(2329);
			accessor_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Accessor_modifierContext extends ParserRuleContext {
		public TerminalNode PROTECTED() { return getToken(CSharpParser.PROTECTED, 0); }
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public TerminalNode INTERNAL() { return getToken(CSharpParser.INTERNAL, 0); }
		public TerminalNode PRIVATE() { return getToken(CSharpParser.PRIVATE, 0); }
		public Accessor_modifierContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_accessor_modifier; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAccessor_modifier(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAccessor_modifier(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAccessor_modifier(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Accessor_modifierContext accessor_modifier() throws RecognitionException {
		Accessor_modifierContext _localctx = new Accessor_modifierContext(_ctx, getState());
		enterRule(_localctx, 328, RULE_accessor_modifier);
		try {
			setState(2343);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,294,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2331);
				match(PROTECTED);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2332);
				match(READONLY);
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(2333);
				match(INTERNAL);
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(2334);
				match(PRIVATE);
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(2335);
				match(PROTECTED);
				setState(2336);
				match(INTERNAL);
				}
				break;
			case 6:
				enterOuterAlt(_localctx, 6);
				{
				setState(2337);
				match(INTERNAL);
				setState(2338);
				match(PROTECTED);
				}
				break;
			case 7:
				enterOuterAlt(_localctx, 7);
				{
				setState(2339);
				match(PRIVATE);
				setState(2340);
				match(PROTECTED);
				}
				break;
			case 8:
				enterOuterAlt(_localctx, 8);
				{
				setState(2341);
				match(PROTECTED);
				setState(2342);
				match(PRIVATE);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Accessor_bodyContext extends ParserRuleContext {
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Accessor_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_accessor_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAccessor_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAccessor_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAccessor_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Accessor_bodyContext accessor_body() throws RecognitionException {
		Accessor_bodyContext _localctx = new Accessor_bodyContext(_ctx, getState());
		enterRule(_localctx, 330, RULE_accessor_body);
		try {
			setState(2351);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				enterOuterAlt(_localctx, 1);
				{
				setState(2345);
				block();
				}
				break;
			case ASSIGNMENT:
				enterOuterAlt(_localctx, 2);
				{
				setState(2346);
				right_arrow();
				setState(2347);
				throwable_expression();
				setState(2348);
				match(SEMICOLON);
				}
				break;
			case SEMICOLON:
				enterOuterAlt(_localctx, 3);
				{
				setState(2350);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Event_accessor_declarationsContext extends ParserRuleContext {
		public TerminalNode ADD() { return getToken(CSharpParser.ADD, 0); }
		public Event_accessor_bodyContext event_accessor_body() {
			return getRuleContext(Event_accessor_bodyContext.class,0);
		}
		public Remove_accessor_declarationContext remove_accessor_declaration() {
			return getRuleContext(Remove_accessor_declarationContext.class,0);
		}
		public TerminalNode REMOVE() { return getToken(CSharpParser.REMOVE, 0); }
		public Add_accessor_declarationContext add_accessor_declaration() {
			return getRuleContext(Add_accessor_declarationContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Event_accessor_declarationsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_event_accessor_declarations; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterEvent_accessor_declarations(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitEvent_accessor_declarations(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitEvent_accessor_declarations(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Event_accessor_declarationsContext event_accessor_declarations() throws RecognitionException {
		Event_accessor_declarationsContext _localctx = new Event_accessor_declarationsContext(_ctx, getState());
		enterRule(_localctx, 332, RULE_event_accessor_declarations);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2354);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,296,_ctx) ) {
			case 1:
				{
				setState(2353);
				attributes();
				}
				break;
			}
			setState(2364);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case ADD:
				{
				setState(2356);
				match(ADD);
				setState(2357);
				event_accessor_body();
				setState(2358);
				remove_accessor_declaration();
				}
				break;
			case REMOVE:
				{
				setState(2360);
				match(REMOVE);
				setState(2361);
				event_accessor_body();
				setState(2362);
				add_accessor_declaration();
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Event_accessor_bodyContext extends ParserRuleContext {
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Event_accessor_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_event_accessor_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterEvent_accessor_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitEvent_accessor_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitEvent_accessor_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Event_accessor_bodyContext event_accessor_body() throws RecognitionException {
		Event_accessor_bodyContext _localctx = new Event_accessor_bodyContext(_ctx, getState());
		enterRule(_localctx, 334, RULE_event_accessor_body);
		try {
			setState(2371);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				enterOuterAlt(_localctx, 1);
				{
				setState(2366);
				block();
				}
				break;
			case ASSIGNMENT:
				enterOuterAlt(_localctx, 2);
				{
				setState(2367);
				right_arrow();
				setState(2368);
				throwable_expression();
				setState(2369);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Add_accessor_declarationContext extends ParserRuleContext {
		public TerminalNode ADD() { return getToken(CSharpParser.ADD, 0); }
		public Event_accessor_bodyContext event_accessor_body() {
			return getRuleContext(Event_accessor_bodyContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Add_accessor_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_add_accessor_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAdd_accessor_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAdd_accessor_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAdd_accessor_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Add_accessor_declarationContext add_accessor_declaration() throws RecognitionException {
		Add_accessor_declarationContext _localctx = new Add_accessor_declarationContext(_ctx, getState());
		enterRule(_localctx, 336, RULE_add_accessor_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2374);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,299,_ctx) ) {
			case 1:
				{
				setState(2373);
				attributes();
				}
				break;
			}
			setState(2376);
			match(ADD);
			setState(2377);
			event_accessor_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Remove_accessor_declarationContext extends ParserRuleContext {
		public TerminalNode REMOVE() { return getToken(CSharpParser.REMOVE, 0); }
		public Event_accessor_bodyContext event_accessor_body() {
			return getRuleContext(Event_accessor_bodyContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Remove_accessor_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_remove_accessor_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterRemove_accessor_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitRemove_accessor_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitRemove_accessor_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Remove_accessor_declarationContext remove_accessor_declaration() throws RecognitionException {
		Remove_accessor_declarationContext _localctx = new Remove_accessor_declarationContext(_ctx, getState());
		enterRule(_localctx, 338, RULE_remove_accessor_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2380);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,300,_ctx) ) {
			case 1:
				{
				setState(2379);
				attributes();
				}
				break;
			}
			setState(2382);
			match(REMOVE);
			setState(2383);
			event_accessor_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Overloadable_operatorContext extends ParserRuleContext {
		public TerminalNode PLUS() { return getToken(CSharpParser.PLUS, 0); }
		public TerminalNode MINUS() { return getToken(CSharpParser.MINUS, 0); }
		public TerminalNode BANG() { return getToken(CSharpParser.BANG, 0); }
		public TerminalNode TILDE() { return getToken(CSharpParser.TILDE, 0); }
		public TerminalNode OP_INC() { return getToken(CSharpParser.OP_INC, 0); }
		public TerminalNode OP_DEC() { return getToken(CSharpParser.OP_DEC, 0); }
		public TerminalNode TRUE() { return getToken(CSharpParser.TRUE, 0); }
		public TerminalNode FALSE() { return getToken(CSharpParser.FALSE, 0); }
		public TerminalNode STAR() { return getToken(CSharpParser.STAR, 0); }
		public TerminalNode DIV() { return getToken(CSharpParser.DIV, 0); }
		public TerminalNode PERCENT() { return getToken(CSharpParser.PERCENT, 0); }
		public TerminalNode AMP() { return getToken(CSharpParser.AMP, 0); }
		public TerminalNode BITWISE_OR() { return getToken(CSharpParser.BITWISE_OR, 0); }
		public TerminalNode CARET() { return getToken(CSharpParser.CARET, 0); }
		public TerminalNode OP_LEFT_SHIFT() { return getToken(CSharpParser.OP_LEFT_SHIFT, 0); }
		public Right_shiftContext right_shift() {
			return getRuleContext(Right_shiftContext.class,0);
		}
		public Unsigned_right_shiftContext unsigned_right_shift() {
			return getRuleContext(Unsigned_right_shiftContext.class,0);
		}
		public TerminalNode OP_ADD_ASSIGNMENT() { return getToken(CSharpParser.OP_ADD_ASSIGNMENT, 0); }
		public TerminalNode OP_SUB_ASSIGNMENT() { return getToken(CSharpParser.OP_SUB_ASSIGNMENT, 0); }
		public TerminalNode OP_MULT_ASSIGNMENT() { return getToken(CSharpParser.OP_MULT_ASSIGNMENT, 0); }
		public TerminalNode OP_DIV_ASSIGNMENT() { return getToken(CSharpParser.OP_DIV_ASSIGNMENT, 0); }
		public TerminalNode OP_MOD_ASSIGNMENT() { return getToken(CSharpParser.OP_MOD_ASSIGNMENT, 0); }
		public TerminalNode OP_AND_ASSIGNMENT() { return getToken(CSharpParser.OP_AND_ASSIGNMENT, 0); }
		public TerminalNode OP_OR_ASSIGNMENT() { return getToken(CSharpParser.OP_OR_ASSIGNMENT, 0); }
		public TerminalNode OP_XOR_ASSIGNMENT() { return getToken(CSharpParser.OP_XOR_ASSIGNMENT, 0); }
		public TerminalNode OP_LEFT_SHIFT_ASSIGNMENT() { return getToken(CSharpParser.OP_LEFT_SHIFT_ASSIGNMENT, 0); }
		public Right_shift_assignmentContext right_shift_assignment() {
			return getRuleContext(Right_shift_assignmentContext.class,0);
		}
		public Unsigned_right_shift_assignmentContext unsigned_right_shift_assignment() {
			return getRuleContext(Unsigned_right_shift_assignmentContext.class,0);
		}
		public TerminalNode OP_EQ() { return getToken(CSharpParser.OP_EQ, 0); }
		public TerminalNode OP_NE() { return getToken(CSharpParser.OP_NE, 0); }
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public TerminalNode LT() { return getToken(CSharpParser.LT, 0); }
		public TerminalNode OP_GE() { return getToken(CSharpParser.OP_GE, 0); }
		public TerminalNode OP_LE() { return getToken(CSharpParser.OP_LE, 0); }
		public Overloadable_operatorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_overloadable_operator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterOverloadable_operator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitOverloadable_operator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitOverloadable_operator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Overloadable_operatorContext overloadable_operator() throws RecognitionException {
		Overloadable_operatorContext _localctx = new Overloadable_operatorContext(_ctx, getState());
		enterRule(_localctx, 340, RULE_overloadable_operator);
		try {
			setState(2419);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,301,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2385);
				match(PLUS);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2386);
				match(MINUS);
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(2387);
				match(BANG);
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(2388);
				match(TILDE);
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(2389);
				match(OP_INC);
				}
				break;
			case 6:
				enterOuterAlt(_localctx, 6);
				{
				setState(2390);
				match(OP_DEC);
				}
				break;
			case 7:
				enterOuterAlt(_localctx, 7);
				{
				setState(2391);
				match(TRUE);
				}
				break;
			case 8:
				enterOuterAlt(_localctx, 8);
				{
				setState(2392);
				match(FALSE);
				}
				break;
			case 9:
				enterOuterAlt(_localctx, 9);
				{
				setState(2393);
				match(STAR);
				}
				break;
			case 10:
				enterOuterAlt(_localctx, 10);
				{
				setState(2394);
				match(DIV);
				}
				break;
			case 11:
				enterOuterAlt(_localctx, 11);
				{
				setState(2395);
				match(PERCENT);
				}
				break;
			case 12:
				enterOuterAlt(_localctx, 12);
				{
				setState(2396);
				match(AMP);
				}
				break;
			case 13:
				enterOuterAlt(_localctx, 13);
				{
				setState(2397);
				match(BITWISE_OR);
				}
				break;
			case 14:
				enterOuterAlt(_localctx, 14);
				{
				setState(2398);
				match(CARET);
				}
				break;
			case 15:
				enterOuterAlt(_localctx, 15);
				{
				setState(2399);
				match(OP_LEFT_SHIFT);
				}
				break;
			case 16:
				enterOuterAlt(_localctx, 16);
				{
				setState(2400);
				right_shift();
				}
				break;
			case 17:
				enterOuterAlt(_localctx, 17);
				{
				setState(2401);
				unsigned_right_shift();
				}
				break;
			case 18:
				enterOuterAlt(_localctx, 18);
				{
				setState(2402);
				match(OP_ADD_ASSIGNMENT);
				}
				break;
			case 19:
				enterOuterAlt(_localctx, 19);
				{
				setState(2403);
				match(OP_SUB_ASSIGNMENT);
				}
				break;
			case 20:
				enterOuterAlt(_localctx, 20);
				{
				setState(2404);
				match(OP_MULT_ASSIGNMENT);
				}
				break;
			case 21:
				enterOuterAlt(_localctx, 21);
				{
				setState(2405);
				match(OP_DIV_ASSIGNMENT);
				}
				break;
			case 22:
				enterOuterAlt(_localctx, 22);
				{
				setState(2406);
				match(OP_MOD_ASSIGNMENT);
				}
				break;
			case 23:
				enterOuterAlt(_localctx, 23);
				{
				setState(2407);
				match(OP_AND_ASSIGNMENT);
				}
				break;
			case 24:
				enterOuterAlt(_localctx, 24);
				{
				setState(2408);
				match(OP_OR_ASSIGNMENT);
				}
				break;
			case 25:
				enterOuterAlt(_localctx, 25);
				{
				setState(2409);
				match(OP_XOR_ASSIGNMENT);
				}
				break;
			case 26:
				enterOuterAlt(_localctx, 26);
				{
				setState(2410);
				match(OP_LEFT_SHIFT_ASSIGNMENT);
				}
				break;
			case 27:
				enterOuterAlt(_localctx, 27);
				{
				setState(2411);
				right_shift_assignment();
				}
				break;
			case 28:
				enterOuterAlt(_localctx, 28);
				{
				setState(2412);
				unsigned_right_shift_assignment();
				}
				break;
			case 29:
				enterOuterAlt(_localctx, 29);
				{
				setState(2413);
				match(OP_EQ);
				}
				break;
			case 30:
				enterOuterAlt(_localctx, 30);
				{
				setState(2414);
				match(OP_NE);
				}
				break;
			case 31:
				enterOuterAlt(_localctx, 31);
				{
				setState(2415);
				match(GT);
				}
				break;
			case 32:
				enterOuterAlt(_localctx, 32);
				{
				setState(2416);
				match(LT);
				}
				break;
			case 33:
				enterOuterAlt(_localctx, 33);
				{
				setState(2417);
				match(OP_GE);
				}
				break;
			case 34:
				enterOuterAlt(_localctx, 34);
				{
				setState(2418);
				match(OP_LE);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Conversion_operator_declaratorContext extends ParserRuleContext {
		public TerminalNode OPERATOR() { return getToken(CSharpParser.OPERATOR, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Fixed_parameterContext fixed_parameter() {
			return getRuleContext(Fixed_parameterContext.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public TerminalNode IMPLICIT() { return getToken(CSharpParser.IMPLICIT, 0); }
		public TerminalNode EXPLICIT() { return getToken(CSharpParser.EXPLICIT, 0); }
		public Namespace_or_type_nameContext namespace_or_type_name() {
			return getRuleContext(Namespace_or_type_nameContext.class,0);
		}
		public TerminalNode DOT() { return getToken(CSharpParser.DOT, 0); }
		public TerminalNode CHECKED() { return getToken(CSharpParser.CHECKED, 0); }
		public Conversion_operator_declaratorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_conversion_operator_declarator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterConversion_operator_declarator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitConversion_operator_declarator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitConversion_operator_declarator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Conversion_operator_declaratorContext conversion_operator_declarator() throws RecognitionException {
		Conversion_operator_declaratorContext _localctx = new Conversion_operator_declaratorContext(_ctx, getState());
		enterRule(_localctx, 342, RULE_conversion_operator_declarator);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2421);
			_la = _input.LA(1);
			if ( !(_la==EXPLICIT || _la==IMPLICIT) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			setState(2425);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,302,_ctx) ) {
			case 1:
				{
				setState(2422);
				namespace_or_type_name();
				setState(2423);
				match(DOT);
				}
				break;
			}
			setState(2427);
			match(OPERATOR);
			setState(2429);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,303,_ctx) ) {
			case 1:
				{
				setState(2428);
				match(CHECKED);
				}
				break;
			}
			setState(2431);
			type_();
			setState(2432);
			match(OPEN_PARENS);
			setState(2433);
			fixed_parameter();
			setState(2434);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Constructor_initializerContext extends ParserRuleContext {
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public TerminalNode BASE() { return getToken(CSharpParser.BASE, 0); }
		public TerminalNode THIS() { return getToken(CSharpParser.THIS, 0); }
		public Argument_listContext argument_list() {
			return getRuleContext(Argument_listContext.class,0);
		}
		public Constructor_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_constructor_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterConstructor_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitConstructor_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitConstructor_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Constructor_initializerContext constructor_initializer() throws RecognitionException {
		Constructor_initializerContext _localctx = new Constructor_initializerContext(_ctx, getState());
		enterRule(_localctx, 344, RULE_constructor_initializer);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2436);
			match(COLON);
			setState(2437);
			_la = _input.LA(1);
			if ( !(_la==BASE || _la==THIS) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			setState(2438);
			match(OPEN_PARENS);
			setState(2440);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,304,_ctx) ) {
			case 1:
				{
				setState(2439);
				argument_list();
				}
				break;
			}
			setState(2442);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class BodyContext extends ParserRuleContext {
		public BlockContext block() {
			return getRuleContext(BlockContext.class,0);
		}
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public BodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterBody(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitBody(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitBody(this);
			else return visitor.visitChildren(this);
		}
	}

	public final BodyContext body() throws RecognitionException {
		BodyContext _localctx = new BodyContext(_ctx, getState());
		enterRule(_localctx, 346, RULE_body);
		try {
			setState(2450);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				enterOuterAlt(_localctx, 1);
				{
				setState(2444);
				block();
				}
				break;
			case ASSIGNMENT:
				enterOuterAlt(_localctx, 2);
				{
				setState(2445);
				right_arrow();
				setState(2446);
				throwable_expression();
				setState(2447);
				match(SEMICOLON);
				}
				break;
			case SEMICOLON:
				enterOuterAlt(_localctx, 3);
				{
				setState(2449);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Struct_interfacesContext extends ParserRuleContext {
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Interface_type_listContext interface_type_list() {
			return getRuleContext(Interface_type_listContext.class,0);
		}
		public Struct_interfacesContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_struct_interfaces; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterStruct_interfaces(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitStruct_interfaces(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitStruct_interfaces(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Struct_interfacesContext struct_interfaces() throws RecognitionException {
		Struct_interfacesContext _localctx = new Struct_interfacesContext(_ctx, getState());
		enterRule(_localctx, 348, RULE_struct_interfaces);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2452);
			match(COLON);
			setState(2453);
			interface_type_list();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Struct_bodyContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<Struct_member_declarationContext> struct_member_declaration() {
			return getRuleContexts(Struct_member_declarationContext.class);
		}
		public Struct_member_declarationContext struct_member_declaration(int i) {
			return getRuleContext(Struct_member_declarationContext.class,i);
		}
		public Struct_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_struct_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterStruct_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitStruct_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitStruct_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Struct_bodyContext struct_body() throws RecognitionException {
		Struct_bodyContext _localctx = new Struct_bodyContext(_ctx, getState());
		enterRule(_localctx, 350, RULE_struct_body);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2455);
			match(OPEN_BRACE);
			setState(2459);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,306,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(2456);
					struct_member_declaration();
					}
					} 
				}
				setState(2461);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,306,_ctx);
			}
			setState(2462);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Struct_member_declarationContext extends ParserRuleContext {
		public Common_member_declarationContext common_member_declaration() {
			return getRuleContext(Common_member_declarationContext.class,0);
		}
		public TerminalNode FIXED() { return getToken(CSharpParser.FIXED, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public All_member_modifiersContext all_member_modifiers() {
			return getRuleContext(All_member_modifiersContext.class,0);
		}
		public List<Fixed_size_buffer_declaratorContext> fixed_size_buffer_declarator() {
			return getRuleContexts(Fixed_size_buffer_declaratorContext.class);
		}
		public Fixed_size_buffer_declaratorContext fixed_size_buffer_declarator(int i) {
			return getRuleContext(Fixed_size_buffer_declaratorContext.class,i);
		}
		public Struct_member_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_struct_member_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterStruct_member_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitStruct_member_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitStruct_member_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Struct_member_declarationContext struct_member_declaration() throws RecognitionException {
		Struct_member_declarationContext _localctx = new Struct_member_declarationContext(_ctx, getState());
		enterRule(_localctx, 352, RULE_struct_member_declaration);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2465);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,307,_ctx) ) {
			case 1:
				{
				setState(2464);
				attributes();
				}
				break;
			}
			setState(2468);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,308,_ctx) ) {
			case 1:
				{
				setState(2467);
				all_member_modifiers();
				}
				break;
			}
			setState(2480);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,310,_ctx) ) {
			case 1:
				{
				setState(2470);
				common_member_declaration();
				}
				break;
			case 2:
				{
				setState(2471);
				match(FIXED);
				setState(2472);
				type_();
				setState(2474); 
				_errHandler.sync(this);
				_alt = 1;
				do {
					switch (_alt) {
					case 1:
						{
						{
						setState(2473);
						fixed_size_buffer_declarator();
						}
						}
						break;
					default:
						throw new NoViableAltException(this);
					}
					setState(2476); 
					_errHandler.sync(this);
					_alt = getInterpreter().adaptivePredict(_input,309,_ctx);
				} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
				setState(2478);
				match(SEMICOLON);
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Array_typeContext extends ParserRuleContext {
		public Base_typeContext base_type() {
			return getRuleContext(Base_typeContext.class,0);
		}
		public List<Rank_specifierContext> rank_specifier() {
			return getRuleContexts(Rank_specifierContext.class);
		}
		public Rank_specifierContext rank_specifier(int i) {
			return getRuleContext(Rank_specifierContext.class,i);
		}
		public List<TerminalNode> STAR() { return getTokens(CSharpParser.STAR); }
		public TerminalNode STAR(int i) {
			return getToken(CSharpParser.STAR, i);
		}
		public List<TerminalNode> INTERR() { return getTokens(CSharpParser.INTERR); }
		public TerminalNode INTERR(int i) {
			return getToken(CSharpParser.INTERR, i);
		}
		public Array_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_array_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterArray_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitArray_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitArray_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Array_typeContext array_type() throws RecognitionException {
		Array_typeContext _localctx = new Array_typeContext(_ctx, getState());
		enterRule(_localctx, 354, RULE_array_type);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2482);
			base_type();
			setState(2490); 
			_errHandler.sync(this);
			_la = _input.LA(1);
			do {
				{
				{
				setState(2486);
				_errHandler.sync(this);
				_la = _input.LA(1);
				while (_la==STAR || _la==INTERR) {
					{
					{
					setState(2483);
					_la = _input.LA(1);
					if ( !(_la==STAR || _la==INTERR) ) {
					_errHandler.recoverInline(this);
					}
					else {
						if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
						_errHandler.reportMatch(this);
						consume();
					}
					}
					}
					setState(2488);
					_errHandler.sync(this);
					_la = _input.LA(1);
				}
				setState(2489);
				rank_specifier();
				}
				}
				setState(2492); 
				_errHandler.sync(this);
				_la = _input.LA(1);
			} while ( ((((_la - 150)) & ~0x3f) == 0 && ((1L << (_la - 150)) & 2098177L) != 0) );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Rank_specifierContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Rank_specifierContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_rank_specifier; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterRank_specifier(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitRank_specifier(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitRank_specifier(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Rank_specifierContext rank_specifier() throws RecognitionException {
		Rank_specifierContext _localctx = new Rank_specifierContext(_ctx, getState());
		enterRule(_localctx, 356, RULE_rank_specifier);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2494);
			match(OPEN_BRACKET);
			setState(2498);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2495);
				match(COMMA);
				}
				}
				setState(2500);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(2501);
			match(CLOSE_BRACKET);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Array_initializerContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<Variable_initializerContext> variable_initializer() {
			return getRuleContexts(Variable_initializerContext.class);
		}
		public Variable_initializerContext variable_initializer(int i) {
			return getRuleContext(Variable_initializerContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Array_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_array_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterArray_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitArray_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitArray_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Array_initializerContext array_initializer() throws RecognitionException {
		Array_initializerContext _localctx = new Array_initializerContext(_ctx, getState());
		enterRule(_localctx, 358, RULE_array_initializer);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2503);
			match(OPEN_BRACE);
			setState(2515);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,316,_ctx) ) {
			case 1:
				{
				setState(2504);
				variable_initializer();
				setState(2509);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,314,_ctx);
				while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
					if ( _alt==1 ) {
						{
						{
						setState(2505);
						match(COMMA);
						setState(2506);
						variable_initializer();
						}
						} 
					}
					setState(2511);
					_errHandler.sync(this);
					_alt = getInterpreter().adaptivePredict(_input,314,_ctx);
				}
				setState(2513);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==COMMA) {
					{
					setState(2512);
					match(COMMA);
					}
				}

				}
				break;
			}
			setState(2517);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Variant_type_parameter_listContext extends ParserRuleContext {
		public TerminalNode LT() { return getToken(CSharpParser.LT, 0); }
		public List<Variant_type_parameterContext> variant_type_parameter() {
			return getRuleContexts(Variant_type_parameterContext.class);
		}
		public Variant_type_parameterContext variant_type_parameter(int i) {
			return getRuleContext(Variant_type_parameterContext.class,i);
		}
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Variant_type_parameter_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_variant_type_parameter_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterVariant_type_parameter_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitVariant_type_parameter_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitVariant_type_parameter_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Variant_type_parameter_listContext variant_type_parameter_list() throws RecognitionException {
		Variant_type_parameter_listContext _localctx = new Variant_type_parameter_listContext(_ctx, getState());
		enterRule(_localctx, 360, RULE_variant_type_parameter_list);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2519);
			match(LT);
			setState(2520);
			variant_type_parameter();
			setState(2525);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2521);
				match(COMMA);
				setState(2522);
				variant_type_parameter();
				}
				}
				setState(2527);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(2528);
			match(GT);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Variant_type_parameterContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Variance_annotationContext variance_annotation() {
			return getRuleContext(Variance_annotationContext.class,0);
		}
		public Variant_type_parameterContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_variant_type_parameter; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterVariant_type_parameter(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitVariant_type_parameter(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitVariant_type_parameter(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Variant_type_parameterContext variant_type_parameter() throws RecognitionException {
		Variant_type_parameterContext _localctx = new Variant_type_parameterContext(_ctx, getState());
		enterRule(_localctx, 362, RULE_variant_type_parameter);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2531);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,318,_ctx) ) {
			case 1:
				{
				setState(2530);
				attributes();
				}
				break;
			}
			setState(2534);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,319,_ctx) ) {
			case 1:
				{
				setState(2533);
				variance_annotation();
				}
				break;
			}
			setState(2536);
			identifier();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Variance_annotationContext extends ParserRuleContext {
		public TerminalNode IN() { return getToken(CSharpParser.IN, 0); }
		public TerminalNode OUT() { return getToken(CSharpParser.OUT, 0); }
		public Variance_annotationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_variance_annotation; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterVariance_annotation(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitVariance_annotation(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitVariance_annotation(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Variance_annotationContext variance_annotation() throws RecognitionException {
		Variance_annotationContext _localctx = new Variance_annotationContext(_ctx, getState());
		enterRule(_localctx, 364, RULE_variance_annotation);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2538);
			_la = _input.LA(1);
			if ( !(_la==IN || _la==OUT) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Interface_baseContext extends ParserRuleContext {
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Interface_type_listContext interface_type_list() {
			return getRuleContext(Interface_type_listContext.class,0);
		}
		public Interface_baseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_interface_base; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInterface_base(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInterface_base(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInterface_base(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Interface_baseContext interface_base() throws RecognitionException {
		Interface_baseContext _localctx = new Interface_baseContext(_ctx, getState());
		enterRule(_localctx, 366, RULE_interface_base);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2540);
			match(COLON);
			setState(2541);
			interface_type_list();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Interface_bodyContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<Interface_member_declarationContext> interface_member_declaration() {
			return getRuleContexts(Interface_member_declarationContext.class);
		}
		public Interface_member_declarationContext interface_member_declaration(int i) {
			return getRuleContext(Interface_member_declarationContext.class,i);
		}
		public Interface_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_interface_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInterface_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInterface_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInterface_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Interface_bodyContext interface_body() throws RecognitionException {
		Interface_bodyContext _localctx = new Interface_bodyContext(_ctx, getState());
		enterRule(_localctx, 368, RULE_interface_body);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2543);
			match(OPEN_BRACE);
			setState(2547);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,320,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(2544);
					interface_member_declaration();
					}
					} 
				}
				setState(2549);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,320,_ctx);
			}
			setState(2550);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Interface_member_declarationContext extends ParserRuleContext {
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public TerminalNode EVENT() { return getToken(CSharpParser.EVENT, 0); }
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public TerminalNode NEW() { return getToken(CSharpParser.NEW, 0); }
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public Interface_accessorsContext interface_accessors() {
			return getRuleContext(Interface_accessorsContext.class,0);
		}
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public TerminalNode THIS() { return getToken(CSharpParser.THIS, 0); }
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public Formal_parameter_listContext formal_parameter_list() {
			return getRuleContext(Formal_parameter_listContext.class,0);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public TerminalNode UNSAFE() { return getToken(CSharpParser.UNSAFE, 0); }
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public Type_parameter_listContext type_parameter_list() {
			return getRuleContext(Type_parameter_listContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public Interface_member_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_interface_member_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInterface_member_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInterface_member_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInterface_member_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Interface_member_declarationContext interface_member_declaration() throws RecognitionException {
		Interface_member_declarationContext _localctx = new Interface_member_declarationContext(_ctx, getState());
		enterRule(_localctx, 370, RULE_interface_member_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2553);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,321,_ctx) ) {
			case 1:
				{
				setState(2552);
				attributes();
				}
				break;
			}
			setState(2556);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,322,_ctx) ) {
			case 1:
				{
				setState(2555);
				match(NEW);
				}
				break;
			}
			setState(2621);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,333,_ctx) ) {
			case 1:
				{
				setState(2559);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,323,_ctx) ) {
				case 1:
					{
					setState(2558);
					match(UNSAFE);
					}
					break;
				}
				setState(2566);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,324,_ctx) ) {
				case 1:
					{
					setState(2561);
					match(REF);
					}
					break;
				case 2:
					{
					setState(2562);
					match(REF);
					setState(2563);
					match(READONLY);
					}
					break;
				case 3:
					{
					setState(2564);
					match(READONLY);
					setState(2565);
					match(REF);
					}
					break;
				}
				setState(2568);
				type_();
				setState(2596);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,328,_ctx) ) {
				case 1:
					{
					setState(2569);
					identifier();
					setState(2571);
					_errHandler.sync(this);
					_la = _input.LA(1);
					if (_la==LT) {
						{
						setState(2570);
						type_parameter_list();
						}
					}

					setState(2573);
					match(OPEN_PARENS);
					setState(2575);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,326,_ctx) ) {
					case 1:
						{
						setState(2574);
						formal_parameter_list();
						}
						break;
					}
					setState(2577);
					match(CLOSE_PARENS);
					setState(2579);
					_errHandler.sync(this);
					_la = _input.LA(1);
					if (_la==WHERE) {
						{
						setState(2578);
						type_parameter_constraints_clauses();
						}
					}

					setState(2581);
					match(SEMICOLON);
					}
					break;
				case 2:
					{
					setState(2583);
					identifier();
					setState(2584);
					match(OPEN_BRACE);
					setState(2585);
					interface_accessors();
					setState(2586);
					match(CLOSE_BRACE);
					}
					break;
				case 3:
					{
					setState(2588);
					match(THIS);
					setState(2589);
					match(OPEN_BRACKET);
					setState(2590);
					formal_parameter_list();
					setState(2591);
					match(CLOSE_BRACKET);
					setState(2592);
					match(OPEN_BRACE);
					setState(2593);
					interface_accessors();
					setState(2594);
					match(CLOSE_BRACE);
					}
					break;
				}
				}
				break;
			case 2:
				{
				setState(2599);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==UNSAFE) {
					{
					setState(2598);
					match(UNSAFE);
					}
				}

				setState(2601);
				match(VOID);
				setState(2602);
				identifier();
				setState(2604);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==LT) {
					{
					setState(2603);
					type_parameter_list();
					}
				}

				setState(2606);
				match(OPEN_PARENS);
				setState(2608);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,331,_ctx) ) {
				case 1:
					{
					setState(2607);
					formal_parameter_list();
					}
					break;
				}
				setState(2610);
				match(CLOSE_PARENS);
				setState(2612);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==WHERE) {
					{
					setState(2611);
					type_parameter_constraints_clauses();
					}
				}

				setState(2614);
				match(SEMICOLON);
				}
				break;
			case 3:
				{
				setState(2616);
				match(EVENT);
				setState(2617);
				type_();
				setState(2618);
				identifier();
				setState(2619);
				match(SEMICOLON);
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Interface_accessorsContext extends ParserRuleContext {
		public TerminalNode GET() { return getToken(CSharpParser.GET, 0); }
		public List<TerminalNode> SEMICOLON() { return getTokens(CSharpParser.SEMICOLON); }
		public TerminalNode SEMICOLON(int i) {
			return getToken(CSharpParser.SEMICOLON, i);
		}
		public List<AttributesContext> attributes() {
			return getRuleContexts(AttributesContext.class);
		}
		public AttributesContext attributes(int i) {
			return getRuleContext(AttributesContext.class,i);
		}
		public TerminalNode SET() { return getToken(CSharpParser.SET, 0); }
		public TerminalNode INIT() { return getToken(CSharpParser.INIT, 0); }
		public Interface_accessorsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_interface_accessors; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInterface_accessors(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInterface_accessors(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInterface_accessors(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Interface_accessorsContext interface_accessors() throws RecognitionException {
		Interface_accessorsContext _localctx = new Interface_accessorsContext(_ctx, getState());
		enterRule(_localctx, 372, RULE_interface_accessors);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2624);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,334,_ctx) ) {
			case 1:
				{
				setState(2623);
				attributes();
				}
				break;
			}
			setState(2644);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case GET:
				{
				setState(2626);
				match(GET);
				setState(2627);
				match(SEMICOLON);
				setState(2633);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,336,_ctx) ) {
				case 1:
					{
					setState(2629);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,335,_ctx) ) {
					case 1:
						{
						setState(2628);
						attributes();
						}
						break;
					}
					setState(2631);
					_la = _input.LA(1);
					if ( !(_la==SET || _la==INIT) ) {
					_errHandler.recoverInline(this);
					}
					else {
						if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
						_errHandler.reportMatch(this);
						consume();
					}
					setState(2632);
					match(SEMICOLON);
					}
					break;
				}
				}
				break;
			case SET:
			case INIT:
				{
				setState(2635);
				_la = _input.LA(1);
				if ( !(_la==SET || _la==INIT) ) {
				_errHandler.recoverInline(this);
				}
				else {
					if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
					_errHandler.reportMatch(this);
					consume();
				}
				setState(2636);
				match(SEMICOLON);
				setState(2642);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,338,_ctx) ) {
				case 1:
					{
					setState(2638);
					_errHandler.sync(this);
					switch ( getInterpreter().adaptivePredict(_input,337,_ctx) ) {
					case 1:
						{
						setState(2637);
						attributes();
						}
						break;
					}
					setState(2640);
					match(GET);
					setState(2641);
					match(SEMICOLON);
					}
					break;
				}
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Enum_baseContext extends ParserRuleContext {
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Enum_baseContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_enum_base; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterEnum_base(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitEnum_base(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitEnum_base(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Enum_baseContext enum_base() throws RecognitionException {
		Enum_baseContext _localctx = new Enum_baseContext(_ctx, getState());
		enterRule(_localctx, 374, RULE_enum_base);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2646);
			match(COLON);
			setState(2647);
			type_();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Enum_bodyContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<Enum_member_declarationContext> enum_member_declaration() {
			return getRuleContexts(Enum_member_declarationContext.class);
		}
		public Enum_member_declarationContext enum_member_declaration(int i) {
			return getRuleContext(Enum_member_declarationContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Enum_bodyContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_enum_body; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterEnum_body(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitEnum_body(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitEnum_body(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Enum_bodyContext enum_body() throws RecognitionException {
		Enum_bodyContext _localctx = new Enum_bodyContext(_ctx, getState());
		enterRule(_localctx, 376, RULE_enum_body);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2649);
			match(OPEN_BRACE);
			setState(2661);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,342,_ctx) ) {
			case 1:
				{
				setState(2650);
				enum_member_declaration();
				setState(2655);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,340,_ctx);
				while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
					if ( _alt==1 ) {
						{
						{
						setState(2651);
						match(COMMA);
						setState(2652);
						enum_member_declaration();
						}
						} 
					}
					setState(2657);
					_errHandler.sync(this);
					_alt = getInterpreter().adaptivePredict(_input,340,_ctx);
				}
				setState(2659);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==COMMA) {
					{
					setState(2658);
					match(COMMA);
					}
				}

				}
				break;
			}
			setState(2663);
			match(CLOSE_BRACE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Enum_member_declarationContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Enum_member_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_enum_member_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterEnum_member_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitEnum_member_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitEnum_member_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Enum_member_declarationContext enum_member_declaration() throws RecognitionException {
		Enum_member_declarationContext _localctx = new Enum_member_declarationContext(_ctx, getState());
		enterRule(_localctx, 378, RULE_enum_member_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2666);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,343,_ctx) ) {
			case 1:
				{
				setState(2665);
				attributes();
				}
				break;
			}
			setState(2668);
			identifier();
			setState(2671);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==ASSIGNMENT) {
				{
				setState(2669);
				match(ASSIGNMENT);
				setState(2670);
				expression();
				}
			}

			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Global_attribute_sectionContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public Global_attribute_targetContext global_attribute_target() {
			return getRuleContext(Global_attribute_targetContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Attribute_listContext attribute_list() {
			return getRuleContext(Attribute_listContext.class,0);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public TerminalNode COMMA() { return getToken(CSharpParser.COMMA, 0); }
		public Global_attribute_sectionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_global_attribute_section; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterGlobal_attribute_section(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitGlobal_attribute_section(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitGlobal_attribute_section(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Global_attribute_sectionContext global_attribute_section() throws RecognitionException {
		Global_attribute_sectionContext _localctx = new Global_attribute_sectionContext(_ctx, getState());
		enterRule(_localctx, 380, RULE_global_attribute_section);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2673);
			match(OPEN_BRACKET);
			setState(2674);
			global_attribute_target();
			setState(2675);
			match(COLON);
			setState(2676);
			attribute_list();
			setState(2678);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COMMA) {
				{
				setState(2677);
				match(COMMA);
				}
			}

			setState(2680);
			match(CLOSE_BRACKET);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Global_attribute_targetContext extends ParserRuleContext {
		public KeywordContext keyword() {
			return getRuleContext(KeywordContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Global_attribute_targetContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_global_attribute_target; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterGlobal_attribute_target(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitGlobal_attribute_target(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitGlobal_attribute_target(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Global_attribute_targetContext global_attribute_target() throws RecognitionException {
		Global_attribute_targetContext _localctx = new Global_attribute_targetContext(_ctx, getState());
		enterRule(_localctx, 382, RULE_global_attribute_target);
		try {
			setState(2684);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,346,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2682);
				keyword();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2683);
				identifier();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class AttributesContext extends ParserRuleContext {
		public List<Attribute_sectionContext> attribute_section() {
			return getRuleContexts(Attribute_sectionContext.class);
		}
		public Attribute_sectionContext attribute_section(int i) {
			return getRuleContext(Attribute_sectionContext.class,i);
		}
		public AttributesContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_attributes; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAttributes(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAttributes(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAttributes(this);
			else return visitor.visitChildren(this);
		}
	}

	public final AttributesContext attributes() throws RecognitionException {
		AttributesContext _localctx = new AttributesContext(_ctx, getState());
		enterRule(_localctx, 384, RULE_attributes);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2687); 
			_errHandler.sync(this);
			_alt = 1;
			do {
				switch (_alt) {
				case 1:
					{
					{
					setState(2686);
					attribute_section();
					}
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				setState(2689); 
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,347,_ctx);
			} while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER );
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Attribute_sectionContext extends ParserRuleContext {
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public Attribute_listContext attribute_list() {
			return getRuleContext(Attribute_listContext.class,0);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public Attribute_targetContext attribute_target() {
			return getRuleContext(Attribute_targetContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public TerminalNode COMMA() { return getToken(CSharpParser.COMMA, 0); }
		public Attribute_sectionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_attribute_section; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAttribute_section(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAttribute_section(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAttribute_section(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Attribute_sectionContext attribute_section() throws RecognitionException {
		Attribute_sectionContext _localctx = new Attribute_sectionContext(_ctx, getState());
		enterRule(_localctx, 386, RULE_attribute_section);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2691);
			if (!(this.IsNotGlobalAttribute())) throw new FailedPredicateException(this, "this.IsNotGlobalAttribute()");
			setState(2692);
			match(OPEN_BRACKET);
			setState(2696);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,348,_ctx) ) {
			case 1:
				{
				setState(2693);
				attribute_target();
				setState(2694);
				match(COLON);
				}
				break;
			}
			setState(2698);
			attribute_list();
			setState(2700);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COMMA) {
				{
				setState(2699);
				match(COMMA);
				}
			}

			setState(2702);
			match(CLOSE_BRACKET);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Attribute_targetContext extends ParserRuleContext {
		public KeywordContext keyword() {
			return getRuleContext(KeywordContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Attribute_targetContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_attribute_target; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAttribute_target(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAttribute_target(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAttribute_target(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Attribute_targetContext attribute_target() throws RecognitionException {
		Attribute_targetContext _localctx = new Attribute_targetContext(_ctx, getState());
		enterRule(_localctx, 388, RULE_attribute_target);
		try {
			setState(2706);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,350,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2704);
				keyword();
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2705);
				identifier();
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Attribute_listContext extends ParserRuleContext {
		public List<AttributeContext> attribute() {
			return getRuleContexts(AttributeContext.class);
		}
		public AttributeContext attribute(int i) {
			return getRuleContext(AttributeContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Attribute_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_attribute_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAttribute_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAttribute_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAttribute_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Attribute_listContext attribute_list() throws RecognitionException {
		Attribute_listContext _localctx = new Attribute_listContext(_ctx, getState());
		enterRule(_localctx, 390, RULE_attribute_list);
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(2708);
			attribute();
			setState(2713);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,351,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(2709);
					match(COMMA);
					setState(2710);
					attribute();
					}
					} 
				}
				setState(2715);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,351,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class AttributeContext extends ParserRuleContext {
		public Namespace_or_type_nameContext namespace_or_type_name() {
			return getRuleContext(Namespace_or_type_nameContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public List<Attribute_argumentContext> attribute_argument() {
			return getRuleContexts(Attribute_argumentContext.class);
		}
		public Attribute_argumentContext attribute_argument(int i) {
			return getRuleContext(Attribute_argumentContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public AttributeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_attribute; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAttribute(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAttribute(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAttribute(this);
			else return visitor.visitChildren(this);
		}
	}

	public final AttributeContext attribute() throws RecognitionException {
		AttributeContext _localctx = new AttributeContext(_ctx, getState());
		enterRule(_localctx, 392, RULE_attribute);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2716);
			namespace_or_type_name();
			setState(2729);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==OPEN_PARENS) {
				{
				setState(2717);
				match(OPEN_PARENS);
				setState(2726);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,353,_ctx) ) {
				case 1:
					{
					setState(2718);
					attribute_argument();
					setState(2723);
					_errHandler.sync(this);
					_la = _input.LA(1);
					while (_la==COMMA) {
						{
						{
						setState(2719);
						match(COMMA);
						setState(2720);
						attribute_argument();
						}
						}
						setState(2725);
						_errHandler.sync(this);
						_la = _input.LA(1);
					}
					}
					break;
				}
				setState(2728);
				match(CLOSE_PARENS);
				}
			}

			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Attribute_argumentContext extends ParserRuleContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public Attribute_argumentContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_attribute_argument; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterAttribute_argument(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitAttribute_argument(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitAttribute_argument(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Attribute_argumentContext attribute_argument() throws RecognitionException {
		Attribute_argumentContext _localctx = new Attribute_argumentContext(_ctx, getState());
		enterRule(_localctx, 394, RULE_attribute_argument);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2734);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,355,_ctx) ) {
			case 1:
				{
				setState(2731);
				identifier();
				setState(2732);
				match(COLON);
				}
				break;
			}
			setState(2736);
			expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Pointer_typeContext extends ParserRuleContext {
		public TerminalNode STAR() { return getToken(CSharpParser.STAR, 0); }
		public Simple_typeContext simple_type() {
			return getRuleContext(Simple_typeContext.class,0);
		}
		public Class_typeContext class_type() {
			return getRuleContext(Class_typeContext.class,0);
		}
		public List<Rank_specifierContext> rank_specifier() {
			return getRuleContexts(Rank_specifierContext.class);
		}
		public Rank_specifierContext rank_specifier(int i) {
			return getRuleContext(Rank_specifierContext.class,i);
		}
		public List<TerminalNode> INTERR() { return getTokens(CSharpParser.INTERR); }
		public TerminalNode INTERR(int i) {
			return getToken(CSharpParser.INTERR, i);
		}
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public Pointer_typeContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_pointer_type; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterPointer_type(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitPointer_type(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitPointer_type(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Pointer_typeContext pointer_type() throws RecognitionException {
		Pointer_typeContext _localctx = new Pointer_typeContext(_ctx, getState());
		enterRule(_localctx, 396, RULE_pointer_type);
		int _la;
		try {
			setState(2753);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,359,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2740);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,356,_ctx) ) {
				case 1:
					{
					setState(2738);
					simple_type();
					}
					break;
				case 2:
					{
					setState(2739);
					class_type();
					}
					break;
				}
				setState(2746);
				_errHandler.sync(this);
				_la = _input.LA(1);
				while (_la==OPEN_BRACKET || _la==INTERR) {
					{
					setState(2744);
					_errHandler.sync(this);
					switch (_input.LA(1)) {
					case OPEN_BRACKET:
						{
						setState(2742);
						rank_specifier();
						}
						break;
					case INTERR:
						{
						setState(2743);
						match(INTERR);
						}
						break;
					default:
						throw new NoViableAltException(this);
					}
					}
					setState(2748);
					_errHandler.sync(this);
					_la = _input.LA(1);
				}
				setState(2749);
				match(STAR);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2751);
				match(VOID);
				setState(2752);
				match(STAR);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Fixed_pointer_declaratorsContext extends ParserRuleContext {
		public List<Fixed_pointer_declaratorContext> fixed_pointer_declarator() {
			return getRuleContexts(Fixed_pointer_declaratorContext.class);
		}
		public Fixed_pointer_declaratorContext fixed_pointer_declarator(int i) {
			return getRuleContext(Fixed_pointer_declaratorContext.class,i);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Fixed_pointer_declaratorsContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_fixed_pointer_declarators; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFixed_pointer_declarators(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFixed_pointer_declarators(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFixed_pointer_declarators(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Fixed_pointer_declaratorsContext fixed_pointer_declarators() throws RecognitionException {
		Fixed_pointer_declaratorsContext _localctx = new Fixed_pointer_declaratorsContext(_ctx, getState());
		enterRule(_localctx, 398, RULE_fixed_pointer_declarators);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2755);
			fixed_pointer_declarator();
			setState(2760);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2756);
				match(COMMA);
				setState(2757);
				fixed_pointer_declarator();
				}
				}
				setState(2762);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Fixed_pointer_declaratorContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public Fixed_pointer_initializerContext fixed_pointer_initializer() {
			return getRuleContext(Fixed_pointer_initializerContext.class,0);
		}
		public Fixed_pointer_declaratorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_fixed_pointer_declarator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFixed_pointer_declarator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFixed_pointer_declarator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFixed_pointer_declarator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Fixed_pointer_declaratorContext fixed_pointer_declarator() throws RecognitionException {
		Fixed_pointer_declaratorContext _localctx = new Fixed_pointer_declaratorContext(_ctx, getState());
		enterRule(_localctx, 400, RULE_fixed_pointer_declarator);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2763);
			identifier();
			setState(2764);
			match(ASSIGNMENT);
			setState(2765);
			fixed_pointer_initializer();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Fixed_pointer_initializerContext extends ParserRuleContext {
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Fixed_pointer_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_fixed_pointer_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFixed_pointer_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFixed_pointer_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFixed_pointer_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Fixed_pointer_initializerContext fixed_pointer_initializer() throws RecognitionException {
		Fixed_pointer_initializerContext _localctx = new Fixed_pointer_initializerContext(_ctx, getState());
		enterRule(_localctx, 402, RULE_fixed_pointer_initializer);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2767);
			expression();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Fixed_size_buffer_declaratorContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public Fixed_size_buffer_declaratorContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_fixed_size_buffer_declarator; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterFixed_size_buffer_declarator(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitFixed_size_buffer_declarator(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitFixed_size_buffer_declarator(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Fixed_size_buffer_declaratorContext fixed_size_buffer_declarator() throws RecognitionException {
		Fixed_size_buffer_declaratorContext _localctx = new Fixed_size_buffer_declaratorContext(_ctx, getState());
		enterRule(_localctx, 404, RULE_fixed_size_buffer_declarator);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2769);
			identifier();
			setState(2770);
			match(OPEN_BRACKET);
			setState(2771);
			expression();
			setState(2772);
			match(CLOSE_BRACKET);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Stackalloc_initializerContext extends ParserRuleContext {
		public TerminalNode STACKALLOC() { return getToken(CSharpParser.STACKALLOC, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public List<ExpressionContext> expression() {
			return getRuleContexts(ExpressionContext.class);
		}
		public ExpressionContext expression(int i) {
			return getRuleContext(ExpressionContext.class,i);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Stackalloc_initializerContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_stackalloc_initializer; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterStackalloc_initializer(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitStackalloc_initializer(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitStackalloc_initializer(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Stackalloc_initializerContext stackalloc_initializer() throws RecognitionException {
		Stackalloc_initializerContext _localctx = new Stackalloc_initializerContext(_ctx, getState());
		enterRule(_localctx, 406, RULE_stackalloc_initializer);
		int _la;
		try {
			int _alt;
			setState(2804);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,366,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(2774);
				match(STACKALLOC);
				setState(2775);
				type_();
				setState(2776);
				match(OPEN_BRACKET);
				setState(2777);
				expression();
				setState(2778);
				match(CLOSE_BRACKET);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(2780);
				match(STACKALLOC);
				setState(2782);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,361,_ctx) ) {
				case 1:
					{
					setState(2781);
					type_();
					}
					break;
				}
				setState(2784);
				match(OPEN_BRACKET);
				setState(2786);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,362,_ctx) ) {
				case 1:
					{
					setState(2785);
					expression();
					}
					break;
				}
				setState(2788);
				match(CLOSE_BRACKET);
				setState(2789);
				match(OPEN_BRACE);
				setState(2801);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,365,_ctx) ) {
				case 1:
					{
					setState(2790);
					expression();
					setState(2795);
					_errHandler.sync(this);
					_alt = getInterpreter().adaptivePredict(_input,363,_ctx);
					while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
						if ( _alt==1 ) {
							{
							{
							setState(2791);
							match(COMMA);
							setState(2792);
							expression();
							}
							} 
						}
						setState(2797);
						_errHandler.sync(this);
						_alt = getInterpreter().adaptivePredict(_input,363,_ctx);
					}
					setState(2799);
					_errHandler.sync(this);
					_la = _input.LA(1);
					if (_la==COMMA) {
						{
						setState(2798);
						match(COMMA);
						}
					}

					}
					break;
				}
				setState(2803);
				match(CLOSE_BRACE);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Right_arrowContext extends ParserRuleContext {
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public Right_arrowContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_right_arrow; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterRight_arrow(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitRight_arrow(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitRight_arrow(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Right_arrowContext right_arrow() throws RecognitionException {
		Right_arrowContext _localctx = new Right_arrowContext(_ctx, getState());
		enterRule(_localctx, 408, RULE_right_arrow);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2806);
			match(ASSIGNMENT);
			setState(2807);
			match(GT);
			setState(2808);
			if (!(this.IsRightArrow())) throw new FailedPredicateException(this, "this.IsRightArrow()");
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Right_shiftContext extends ParserRuleContext {
		public List<TerminalNode> GT() { return getTokens(CSharpParser.GT); }
		public TerminalNode GT(int i) {
			return getToken(CSharpParser.GT, i);
		}
		public Right_shiftContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_right_shift; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterRight_shift(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitRight_shift(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitRight_shift(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Right_shiftContext right_shift() throws RecognitionException {
		Right_shiftContext _localctx = new Right_shiftContext(_ctx, getState());
		enterRule(_localctx, 410, RULE_right_shift);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2810);
			match(GT);
			setState(2811);
			match(GT);
			setState(2812);
			if (!(this.IsRightShift())) throw new FailedPredicateException(this, "this.IsRightShift()");
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Right_shift_assignmentContext extends ParserRuleContext {
		public TerminalNode GT() { return getToken(CSharpParser.GT, 0); }
		public TerminalNode OP_GE() { return getToken(CSharpParser.OP_GE, 0); }
		public Right_shift_assignmentContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_right_shift_assignment; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterRight_shift_assignment(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitRight_shift_assignment(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitRight_shift_assignment(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Right_shift_assignmentContext right_shift_assignment() throws RecognitionException {
		Right_shift_assignmentContext _localctx = new Right_shift_assignmentContext(_ctx, getState());
		enterRule(_localctx, 412, RULE_right_shift_assignment);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2814);
			match(GT);
			setState(2815);
			match(OP_GE);
			setState(2816);
			if (!(this.IsRightShiftAssignment())) throw new FailedPredicateException(this, "this.IsRightShiftAssignment()");
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Unsigned_right_shiftContext extends ParserRuleContext {
		public List<TerminalNode> GT() { return getTokens(CSharpParser.GT); }
		public TerminalNode GT(int i) {
			return getToken(CSharpParser.GT, i);
		}
		public Unsigned_right_shiftContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_unsigned_right_shift; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUnsigned_right_shift(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUnsigned_right_shift(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUnsigned_right_shift(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Unsigned_right_shiftContext unsigned_right_shift() throws RecognitionException {
		Unsigned_right_shiftContext _localctx = new Unsigned_right_shiftContext(_ctx, getState());
		enterRule(_localctx, 414, RULE_unsigned_right_shift);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2818);
			match(GT);
			setState(2819);
			match(GT);
			setState(2820);
			match(GT);
			setState(2821);
			if (!(this.AreAdjacent3())) throw new FailedPredicateException(this, "this.AreAdjacent3()");
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Unsigned_right_shift_assignmentContext extends ParserRuleContext {
		public List<TerminalNode> GT() { return getTokens(CSharpParser.GT); }
		public TerminalNode GT(int i) {
			return getToken(CSharpParser.GT, i);
		}
		public TerminalNode OP_GE() { return getToken(CSharpParser.OP_GE, 0); }
		public Unsigned_right_shift_assignmentContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_unsigned_right_shift_assignment; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUnsigned_right_shift_assignment(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUnsigned_right_shift_assignment(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUnsigned_right_shift_assignment(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Unsigned_right_shift_assignmentContext unsigned_right_shift_assignment() throws RecognitionException {
		Unsigned_right_shift_assignmentContext _localctx = new Unsigned_right_shift_assignmentContext(_ctx, getState());
		enterRule(_localctx, 416, RULE_unsigned_right_shift_assignment);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2823);
			match(GT);
			setState(2824);
			match(GT);
			setState(2825);
			match(OP_GE);
			setState(2826);
			if (!(this.AreAdjacent3())) throw new FailedPredicateException(this, "this.AreAdjacent3()");
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class LiteralContext extends ParserRuleContext {
		public Boolean_literalContext boolean_literal() {
			return getRuleContext(Boolean_literalContext.class,0);
		}
		public String_literalContext string_literal() {
			return getRuleContext(String_literalContext.class,0);
		}
		public TerminalNode INTEGER_LITERAL() { return getToken(CSharpParser.INTEGER_LITERAL, 0); }
		public TerminalNode HEX_INTEGER_LITERAL() { return getToken(CSharpParser.HEX_INTEGER_LITERAL, 0); }
		public TerminalNode BIN_INTEGER_LITERAL() { return getToken(CSharpParser.BIN_INTEGER_LITERAL, 0); }
		public TerminalNode REAL_LITERAL() { return getToken(CSharpParser.REAL_LITERAL, 0); }
		public TerminalNode CHARACTER_LITERAL() { return getToken(CSharpParser.CHARACTER_LITERAL, 0); }
		public TerminalNode NULL_() { return getToken(CSharpParser.NULL_, 0); }
		public LiteralContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_literal; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterLiteral(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitLiteral(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitLiteral(this);
			else return visitor.visitChildren(this);
		}
	}

	public final LiteralContext literal() throws RecognitionException {
		LiteralContext _localctx = new LiteralContext(_ctx, getState());
		enterRule(_localctx, 418, RULE_literal);
		try {
			setState(2836);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case FALSE:
			case TRUE:
				enterOuterAlt(_localctx, 1);
				{
				setState(2828);
				boolean_literal();
				}
				break;
			case REGULAR_STRING:
			case VERBATIUM_STRING:
			case RAW_STRING:
			case INTERPOLATED_STRING_START:
				enterOuterAlt(_localctx, 2);
				{
				setState(2829);
				string_literal();
				}
				break;
			case INTEGER_LITERAL:
				enterOuterAlt(_localctx, 3);
				{
				setState(2830);
				match(INTEGER_LITERAL);
				}
				break;
			case HEX_INTEGER_LITERAL:
				enterOuterAlt(_localctx, 4);
				{
				setState(2831);
				match(HEX_INTEGER_LITERAL);
				}
				break;
			case BIN_INTEGER_LITERAL:
				enterOuterAlt(_localctx, 5);
				{
				setState(2832);
				match(BIN_INTEGER_LITERAL);
				}
				break;
			case REAL_LITERAL:
				enterOuterAlt(_localctx, 6);
				{
				setState(2833);
				match(REAL_LITERAL);
				}
				break;
			case CHARACTER_LITERAL:
				enterOuterAlt(_localctx, 7);
				{
				setState(2834);
				match(CHARACTER_LITERAL);
				}
				break;
			case NULL_:
				enterOuterAlt(_localctx, 8);
				{
				setState(2835);
				match(NULL_);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Boolean_literalContext extends ParserRuleContext {
		public TerminalNode TRUE() { return getToken(CSharpParser.TRUE, 0); }
		public TerminalNode FALSE() { return getToken(CSharpParser.FALSE, 0); }
		public Boolean_literalContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_boolean_literal; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterBoolean_literal(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitBoolean_literal(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitBoolean_literal(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Boolean_literalContext boolean_literal() throws RecognitionException {
		Boolean_literalContext _localctx = new Boolean_literalContext(_ctx, getState());
		enterRule(_localctx, 420, RULE_boolean_literal);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2838);
			_la = _input.LA(1);
			if ( !(_la==FALSE || _la==TRUE) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class String_literalContext extends ParserRuleContext {
		public Interpolated_stringContext interpolated_string() {
			return getRuleContext(Interpolated_stringContext.class,0);
		}
		public TerminalNode REGULAR_STRING() { return getToken(CSharpParser.REGULAR_STRING, 0); }
		public TerminalNode VERBATIUM_STRING() { return getToken(CSharpParser.VERBATIUM_STRING, 0); }
		public TerminalNode RAW_STRING() { return getToken(CSharpParser.RAW_STRING, 0); }
		public String_literalContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_string_literal; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterString_literal(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitString_literal(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitString_literal(this);
			else return visitor.visitChildren(this);
		}
	}

	public final String_literalContext string_literal() throws RecognitionException {
		String_literalContext _localctx = new String_literalContext(_ctx, getState());
		enterRule(_localctx, 422, RULE_string_literal);
		try {
			setState(2844);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case INTERPOLATED_STRING_START:
				enterOuterAlt(_localctx, 1);
				{
				setState(2840);
				interpolated_string();
				}
				break;
			case REGULAR_STRING:
				enterOuterAlt(_localctx, 2);
				{
				setState(2841);
				match(REGULAR_STRING);
				}
				break;
			case VERBATIUM_STRING:
				enterOuterAlt(_localctx, 3);
				{
				setState(2842);
				match(VERBATIUM_STRING);
				}
				break;
			case RAW_STRING:
				enterOuterAlt(_localctx, 4);
				{
				setState(2843);
				match(RAW_STRING);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Interpolated_stringContext extends ParserRuleContext {
		public TerminalNode INTERPOLATED_STRING_START() { return getToken(CSharpParser.INTERPOLATED_STRING_START, 0); }
		public TerminalNode INTERPOLATED_STRING_END() { return getToken(CSharpParser.INTERPOLATED_STRING_END, 0); }
		public List<TerminalNode> INTERPOLATED_TEXT() { return getTokens(CSharpParser.INTERPOLATED_TEXT); }
		public TerminalNode INTERPOLATED_TEXT(int i) {
			return getToken(CSharpParser.INTERPOLATED_TEXT, i);
		}
		public List<InterpolationContext> interpolation() {
			return getRuleContexts(InterpolationContext.class);
		}
		public InterpolationContext interpolation(int i) {
			return getRuleContext(InterpolationContext.class,i);
		}
		public Interpolated_stringContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_interpolated_string; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInterpolated_string(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInterpolated_string(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInterpolated_string(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Interpolated_stringContext interpolated_string() throws RecognitionException {
		Interpolated_stringContext _localctx = new Interpolated_stringContext(_ctx, getState());
		enterRule(_localctx, 424, RULE_interpolated_string);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2846);
			match(INTERPOLATED_STRING_START);
			setState(2851);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==INTERPOLATED_TEXT || _la==INTERPOLATION_OPEN) {
				{
				setState(2849);
				_errHandler.sync(this);
				switch (_input.LA(1)) {
				case INTERPOLATED_TEXT:
					{
					setState(2847);
					match(INTERPOLATED_TEXT);
					}
					break;
				case INTERPOLATION_OPEN:
					{
					setState(2848);
					interpolation();
					}
					break;
				default:
					throw new NoViableAltException(this);
				}
				}
				setState(2853);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(2854);
			match(INTERPOLATED_STRING_END);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class InterpolationContext extends ParserRuleContext {
		public TerminalNode INTERPOLATION_OPEN() { return getToken(CSharpParser.INTERPOLATION_OPEN, 0); }
		public List<ExpressionContext> expression() {
			return getRuleContexts(ExpressionContext.class);
		}
		public ExpressionContext expression(int i) {
			return getRuleContext(ExpressionContext.class,i);
		}
		public TerminalNode INTERPOLATION_CLOSE() { return getToken(CSharpParser.INTERPOLATION_CLOSE, 0); }
		public TerminalNode COMMA() { return getToken(CSharpParser.COMMA, 0); }
		public TerminalNode COLON() { return getToken(CSharpParser.COLON, 0); }
		public TerminalNode INTERPOLATION_FORMAT() { return getToken(CSharpParser.INTERPOLATION_FORMAT, 0); }
		public InterpolationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_interpolation; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInterpolation(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInterpolation(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInterpolation(this);
			else return visitor.visitChildren(this);
		}
	}

	public final InterpolationContext interpolation() throws RecognitionException {
		InterpolationContext _localctx = new InterpolationContext(_ctx, getState());
		enterRule(_localctx, 426, RULE_interpolation);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2856);
			match(INTERPOLATION_OPEN);
			setState(2857);
			expression();
			setState(2860);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COMMA) {
				{
				setState(2858);
				match(COMMA);
				setState(2859);
				expression();
				}
			}

			setState(2866);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COLON) {
				{
				setState(2862);
				match(COLON);
				setState(2864);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==INTERPOLATION_FORMAT) {
					{
					setState(2863);
					match(INTERPOLATION_FORMAT);
					}
				}

				}
			}

			setState(2868);
			match(INTERPOLATION_CLOSE);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class KeywordContext extends ParserRuleContext {
		public TerminalNode ABSTRACT() { return getToken(CSharpParser.ABSTRACT, 0); }
		public TerminalNode AS() { return getToken(CSharpParser.AS, 0); }
		public TerminalNode BASE() { return getToken(CSharpParser.BASE, 0); }
		public TerminalNode BOOL() { return getToken(CSharpParser.BOOL, 0); }
		public TerminalNode BREAK() { return getToken(CSharpParser.BREAK, 0); }
		public TerminalNode BYTE() { return getToken(CSharpParser.BYTE, 0); }
		public TerminalNode CASE() { return getToken(CSharpParser.CASE, 0); }
		public TerminalNode CATCH() { return getToken(CSharpParser.CATCH, 0); }
		public TerminalNode CHAR() { return getToken(CSharpParser.CHAR, 0); }
		public TerminalNode CHECKED() { return getToken(CSharpParser.CHECKED, 0); }
		public TerminalNode CLASS() { return getToken(CSharpParser.CLASS, 0); }
		public TerminalNode CONST() { return getToken(CSharpParser.CONST, 0); }
		public TerminalNode CONTINUE() { return getToken(CSharpParser.CONTINUE, 0); }
		public TerminalNode DECIMAL() { return getToken(CSharpParser.DECIMAL, 0); }
		public TerminalNode DEFAULT() { return getToken(CSharpParser.DEFAULT, 0); }
		public TerminalNode DELEGATE() { return getToken(CSharpParser.DELEGATE, 0); }
		public TerminalNode DO() { return getToken(CSharpParser.DO, 0); }
		public TerminalNode DOUBLE() { return getToken(CSharpParser.DOUBLE, 0); }
		public TerminalNode ELSE() { return getToken(CSharpParser.ELSE, 0); }
		public TerminalNode ENUM() { return getToken(CSharpParser.ENUM, 0); }
		public TerminalNode EVENT() { return getToken(CSharpParser.EVENT, 0); }
		public TerminalNode EXPLICIT() { return getToken(CSharpParser.EXPLICIT, 0); }
		public TerminalNode EXTERN() { return getToken(CSharpParser.EXTERN, 0); }
		public TerminalNode FALSE() { return getToken(CSharpParser.FALSE, 0); }
		public TerminalNode FINALLY() { return getToken(CSharpParser.FINALLY, 0); }
		public TerminalNode FIXED() { return getToken(CSharpParser.FIXED, 0); }
		public TerminalNode FLOAT() { return getToken(CSharpParser.FLOAT, 0); }
		public TerminalNode FOR() { return getToken(CSharpParser.FOR, 0); }
		public TerminalNode FOREACH() { return getToken(CSharpParser.FOREACH, 0); }
		public TerminalNode GOTO() { return getToken(CSharpParser.GOTO, 0); }
		public TerminalNode IF() { return getToken(CSharpParser.IF, 0); }
		public TerminalNode IMPLICIT() { return getToken(CSharpParser.IMPLICIT, 0); }
		public TerminalNode IN() { return getToken(CSharpParser.IN, 0); }
		public TerminalNode INT() { return getToken(CSharpParser.INT, 0); }
		public TerminalNode INTERFACE() { return getToken(CSharpParser.INTERFACE, 0); }
		public TerminalNode INTERNAL() { return getToken(CSharpParser.INTERNAL, 0); }
		public TerminalNode IS() { return getToken(CSharpParser.IS, 0); }
		public TerminalNode LOCK() { return getToken(CSharpParser.LOCK, 0); }
		public TerminalNode LONG() { return getToken(CSharpParser.LONG, 0); }
		public TerminalNode NAMESPACE() { return getToken(CSharpParser.NAMESPACE, 0); }
		public TerminalNode NEW() { return getToken(CSharpParser.NEW, 0); }
		public TerminalNode NULL_() { return getToken(CSharpParser.NULL_, 0); }
		public TerminalNode OBJECT() { return getToken(CSharpParser.OBJECT, 0); }
		public TerminalNode OPERATOR() { return getToken(CSharpParser.OPERATOR, 0); }
		public TerminalNode OUT() { return getToken(CSharpParser.OUT, 0); }
		public TerminalNode OVERRIDE() { return getToken(CSharpParser.OVERRIDE, 0); }
		public TerminalNode PARAMS() { return getToken(CSharpParser.PARAMS, 0); }
		public TerminalNode PRIVATE() { return getToken(CSharpParser.PRIVATE, 0); }
		public TerminalNode PROTECTED() { return getToken(CSharpParser.PROTECTED, 0); }
		public TerminalNode PUBLIC() { return getToken(CSharpParser.PUBLIC, 0); }
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public TerminalNode RETURN() { return getToken(CSharpParser.RETURN, 0); }
		public TerminalNode SBYTE() { return getToken(CSharpParser.SBYTE, 0); }
		public TerminalNode SEALED() { return getToken(CSharpParser.SEALED, 0); }
		public TerminalNode SHORT() { return getToken(CSharpParser.SHORT, 0); }
		public TerminalNode SIZEOF() { return getToken(CSharpParser.SIZEOF, 0); }
		public TerminalNode STACKALLOC() { return getToken(CSharpParser.STACKALLOC, 0); }
		public TerminalNode STATIC() { return getToken(CSharpParser.STATIC, 0); }
		public TerminalNode STRING() { return getToken(CSharpParser.STRING, 0); }
		public TerminalNode STRUCT() { return getToken(CSharpParser.STRUCT, 0); }
		public TerminalNode SWITCH() { return getToken(CSharpParser.SWITCH, 0); }
		public TerminalNode THIS() { return getToken(CSharpParser.THIS, 0); }
		public TerminalNode THROW() { return getToken(CSharpParser.THROW, 0); }
		public TerminalNode TRUE() { return getToken(CSharpParser.TRUE, 0); }
		public TerminalNode TRY() { return getToken(CSharpParser.TRY, 0); }
		public TerminalNode TYPEOF() { return getToken(CSharpParser.TYPEOF, 0); }
		public TerminalNode UINT() { return getToken(CSharpParser.UINT, 0); }
		public TerminalNode ULONG() { return getToken(CSharpParser.ULONG, 0); }
		public TerminalNode UNCHECKED() { return getToken(CSharpParser.UNCHECKED, 0); }
		public TerminalNode UNMANAGED() { return getToken(CSharpParser.UNMANAGED, 0); }
		public TerminalNode UNSAFE() { return getToken(CSharpParser.UNSAFE, 0); }
		public TerminalNode USHORT() { return getToken(CSharpParser.USHORT, 0); }
		public TerminalNode USING() { return getToken(CSharpParser.USING, 0); }
		public TerminalNode VIRTUAL() { return getToken(CSharpParser.VIRTUAL, 0); }
		public TerminalNode VOID() { return getToken(CSharpParser.VOID, 0); }
		public TerminalNode VOLATILE() { return getToken(CSharpParser.VOLATILE, 0); }
		public TerminalNode WHILE() { return getToken(CSharpParser.WHILE, 0); }
		public KeywordContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_keyword; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterKeyword(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitKeyword(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitKeyword(this);
			else return visitor.visitChildren(this);
		}
	}

	public final KeywordContext keyword() throws RecognitionException {
		KeywordContext _localctx = new KeywordContext(_ctx, getState());
		enterRule(_localctx, 428, RULE_keyword);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2870);
			_la = _input.LA(1);
			if ( !((((_la) & ~0x3f) == 0 && ((1L << _la) & -198178449766449152L) != 0) || ((((_la - 65)) & ~0x3f) == 0 && ((1L << (_la - 65)) & 11118261374479321L) != 0)) ) {
			_errHandler.recoverInline(this);
			}
			else {
				if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
				_errHandler.reportMatch(this);
				consume();
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Class_definitionContext extends ParserRuleContext {
		public TerminalNode CLASS() { return getToken(CSharpParser.CLASS, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Class_bodyContext class_body() {
			return getRuleContext(Class_bodyContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Type_parameter_listContext type_parameter_list() {
			return getRuleContext(Type_parameter_listContext.class,0);
		}
		public Parameter_listContext parameter_list() {
			return getRuleContext(Parameter_listContext.class,0);
		}
		public Class_baseContext class_base() {
			return getRuleContext(Class_baseContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public Class_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_class_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterClass_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitClass_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitClass_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Class_definitionContext class_definition() throws RecognitionException {
		Class_definitionContext _localctx = new Class_definitionContext(_ctx, getState());
		enterRule(_localctx, 430, RULE_class_definition);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2872);
			match(CLASS);
			setState(2873);
			identifier();
			setState(2875);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(2874);
				type_parameter_list();
				}
			}

			setState(2878);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==OPEN_PARENS) {
				{
				setState(2877);
				parameter_list();
				}
			}

			setState(2881);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COLON) {
				{
				setState(2880);
				class_base();
				}
			}

			setState(2884);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(2883);
				type_parameter_constraints_clauses();
				}
			}

			setState(2891);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				{
				setState(2886);
				class_body();
				setState(2888);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,378,_ctx) ) {
				case 1:
					{
					setState(2887);
					match(SEMICOLON);
					}
					break;
				}
				}
				break;
			case SEMICOLON:
				{
				setState(2890);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Union_definitionContext extends ParserRuleContext {
		public TerminalNode UNION() { return getToken(CSharpParser.UNION, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public List<Type_Context> type_() {
			return getRuleContexts(Type_Context.class);
		}
		public Type_Context type_(int i) {
			return getRuleContext(Type_Context.class,i);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Class_bodyContext class_body() {
			return getRuleContext(Class_bodyContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Type_parameter_listContext type_parameter_list() {
			return getRuleContext(Type_parameter_listContext.class,0);
		}
		public List<TerminalNode> COMMA() { return getTokens(CSharpParser.COMMA); }
		public TerminalNode COMMA(int i) {
			return getToken(CSharpParser.COMMA, i);
		}
		public Class_baseContext class_base() {
			return getRuleContext(Class_baseContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public Union_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_union_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterUnion_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitUnion_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitUnion_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Union_definitionContext union_definition() throws RecognitionException {
		Union_definitionContext _localctx = new Union_definitionContext(_ctx, getState());
		enterRule(_localctx, 432, RULE_union_definition);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2893);
			match(UNION);
			setState(2894);
			identifier();
			setState(2896);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(2895);
				type_parameter_list();
				}
			}

			setState(2898);
			match(OPEN_PARENS);
			setState(2899);
			type_();
			setState(2904);
			_errHandler.sync(this);
			_la = _input.LA(1);
			while (_la==COMMA) {
				{
				{
				setState(2900);
				match(COMMA);
				setState(2901);
				type_();
				}
				}
				setState(2906);
				_errHandler.sync(this);
				_la = _input.LA(1);
			}
			setState(2907);
			match(CLOSE_PARENS);
			setState(2909);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COLON) {
				{
				setState(2908);
				class_base();
				}
			}

			setState(2912);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(2911);
				type_parameter_constraints_clauses();
				}
			}

			setState(2919);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				{
				setState(2914);
				class_body();
				setState(2916);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,384,_ctx) ) {
				case 1:
					{
					setState(2915);
					match(SEMICOLON);
					}
					break;
				}
				}
				break;
			case SEMICOLON:
				{
				setState(2918);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Record_definitionContext extends ParserRuleContext {
		public TerminalNode RECORD() { return getToken(CSharpParser.RECORD, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Class_bodyContext class_body() {
			return getRuleContext(Class_bodyContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Type_parameter_listContext type_parameter_list() {
			return getRuleContext(Type_parameter_listContext.class,0);
		}
		public Parameter_listContext parameter_list() {
			return getRuleContext(Parameter_listContext.class,0);
		}
		public Class_baseContext class_base() {
			return getRuleContext(Class_baseContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public TerminalNode CLASS() { return getToken(CSharpParser.CLASS, 0); }
		public TerminalNode STRUCT() { return getToken(CSharpParser.STRUCT, 0); }
		public Record_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_record_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterRecord_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitRecord_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitRecord_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Record_definitionContext record_definition() throws RecognitionException {
		Record_definitionContext _localctx = new Record_definitionContext(_ctx, getState());
		enterRule(_localctx, 434, RULE_record_definition);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2921);
			match(RECORD);
			setState(2923);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,386,_ctx) ) {
			case 1:
				{
				setState(2922);
				_la = _input.LA(1);
				if ( !(_la==CLASS || _la==STRUCT) ) {
				_errHandler.recoverInline(this);
				}
				else {
					if ( _input.LA(1)==Token.EOF ) matchedEOF = true;
					_errHandler.reportMatch(this);
					consume();
				}
				}
				break;
			}
			setState(2925);
			identifier();
			setState(2927);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(2926);
				type_parameter_list();
				}
			}

			setState(2930);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==OPEN_PARENS) {
				{
				setState(2929);
				parameter_list();
				}
			}

			setState(2933);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COLON) {
				{
				setState(2932);
				class_base();
				}
			}

			setState(2936);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(2935);
				type_parameter_constraints_clauses();
				}
			}

			setState(2943);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				{
				setState(2938);
				class_body();
				setState(2940);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,391,_ctx) ) {
				case 1:
					{
					setState(2939);
					match(SEMICOLON);
					}
					break;
				}
				}
				break;
			case SEMICOLON:
				{
				setState(2942);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Parameter_listContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Formal_parameter_listContext formal_parameter_list() {
			return getRuleContext(Formal_parameter_listContext.class,0);
		}
		public Parameter_listContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_parameter_list; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterParameter_list(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitParameter_list(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitParameter_list(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Parameter_listContext parameter_list() throws RecognitionException {
		Parameter_listContext _localctx = new Parameter_listContext(_ctx, getState());
		enterRule(_localctx, 436, RULE_parameter_list);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2945);
			match(OPEN_PARENS);
			setState(2947);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,393,_ctx) ) {
			case 1:
				{
				setState(2946);
				formal_parameter_list();
				}
				break;
			}
			setState(2949);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Extension_definitionContext extends ParserRuleContext {
		public TerminalNode EXTENSION() { return getToken(CSharpParser.EXTENSION, 0); }
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Class_bodyContext class_body() {
			return getRuleContext(Class_bodyContext.class,0);
		}
		public Type_parameter_listContext type_parameter_list() {
			return getRuleContext(Type_parameter_listContext.class,0);
		}
		public AttributesContext attributes() {
			return getRuleContext(AttributesContext.class,0);
		}
		public Parameter_modifierContext parameter_modifier() {
			return getRuleContext(Parameter_modifierContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public Extension_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_extension_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterExtension_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitExtension_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitExtension_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Extension_definitionContext extension_definition() throws RecognitionException {
		Extension_definitionContext _localctx = new Extension_definitionContext(_ctx, getState());
		enterRule(_localctx, 438, RULE_extension_definition);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2951);
			match(EXTENSION);
			setState(2953);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(2952);
				type_parameter_list();
				}
			}

			setState(2955);
			match(OPEN_PARENS);
			setState(2957);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,395,_ctx) ) {
			case 1:
				{
				setState(2956);
				attributes();
				}
				break;
			}
			setState(2960);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,396,_ctx) ) {
			case 1:
				{
				setState(2959);
				parameter_modifier();
				}
				break;
			}
			setState(2962);
			type_();
			setState(2964);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,397,_ctx) ) {
			case 1:
				{
				setState(2963);
				identifier();
				}
				break;
			}
			setState(2966);
			match(CLOSE_PARENS);
			setState(2968);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(2967);
				type_parameter_constraints_clauses();
				}
			}

			setState(2970);
			class_body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Struct_definitionContext extends ParserRuleContext {
		public TerminalNode STRUCT() { return getToken(CSharpParser.STRUCT, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Struct_bodyContext struct_body() {
			return getRuleContext(Struct_bodyContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public TerminalNode REF() { return getToken(CSharpParser.REF, 0); }
		public Type_parameter_listContext type_parameter_list() {
			return getRuleContext(Type_parameter_listContext.class,0);
		}
		public Parameter_listContext parameter_list() {
			return getRuleContext(Parameter_listContext.class,0);
		}
		public Struct_interfacesContext struct_interfaces() {
			return getRuleContext(Struct_interfacesContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public TerminalNode READONLY() { return getToken(CSharpParser.READONLY, 0); }
		public TerminalNode PARTIAL() { return getToken(CSharpParser.PARTIAL, 0); }
		public Struct_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_struct_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterStruct_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitStruct_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitStruct_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Struct_definitionContext struct_definition() throws RecognitionException {
		Struct_definitionContext _localctx = new Struct_definitionContext(_ctx, getState());
		enterRule(_localctx, 440, RULE_struct_definition);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(2979);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==REF) {
				{
				setState(2972);
				match(REF);
				setState(2974);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==READONLY) {
					{
					setState(2973);
					match(READONLY);
					}
				}

				setState(2977);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==PARTIAL) {
					{
					setState(2976);
					match(PARTIAL);
					}
				}

				}
			}

			setState(2981);
			match(STRUCT);
			setState(2982);
			identifier();
			setState(2984);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(2983);
				type_parameter_list();
				}
			}

			setState(2987);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==OPEN_PARENS) {
				{
				setState(2986);
				parameter_list();
				}
			}

			setState(2990);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COLON) {
				{
				setState(2989);
				struct_interfaces();
				}
			}

			setState(2993);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(2992);
				type_parameter_constraints_clauses();
				}
			}

			setState(3000);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				{
				setState(2995);
				struct_body();
				setState(2997);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,406,_ctx) ) {
				case 1:
					{
					setState(2996);
					match(SEMICOLON);
					}
					break;
				}
				}
				break;
			case SEMICOLON:
				{
				setState(2999);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Interface_definitionContext extends ParserRuleContext {
		public TerminalNode INTERFACE() { return getToken(CSharpParser.INTERFACE, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Class_bodyContext class_body() {
			return getRuleContext(Class_bodyContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Variant_type_parameter_listContext variant_type_parameter_list() {
			return getRuleContext(Variant_type_parameter_listContext.class,0);
		}
		public Interface_baseContext interface_base() {
			return getRuleContext(Interface_baseContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public Interface_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_interface_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterInterface_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitInterface_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitInterface_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Interface_definitionContext interface_definition() throws RecognitionException {
		Interface_definitionContext _localctx = new Interface_definitionContext(_ctx, getState());
		enterRule(_localctx, 442, RULE_interface_definition);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3002);
			match(INTERFACE);
			setState(3003);
			identifier();
			setState(3005);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(3004);
				variant_type_parameter_list();
				}
			}

			setState(3008);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COLON) {
				{
				setState(3007);
				interface_base();
				}
			}

			setState(3011);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(3010);
				type_parameter_constraints_clauses();
				}
			}

			setState(3018);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				{
				setState(3013);
				class_body();
				setState(3015);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,411,_ctx) ) {
				case 1:
					{
					setState(3014);
					match(SEMICOLON);
					}
					break;
				}
				}
				break;
			case SEMICOLON:
				{
				setState(3017);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Enum_definitionContext extends ParserRuleContext {
		public TerminalNode ENUM() { return getToken(CSharpParser.ENUM, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public Enum_bodyContext enum_body() {
			return getRuleContext(Enum_bodyContext.class,0);
		}
		public Enum_baseContext enum_base() {
			return getRuleContext(Enum_baseContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Enum_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_enum_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterEnum_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitEnum_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitEnum_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Enum_definitionContext enum_definition() throws RecognitionException {
		Enum_definitionContext _localctx = new Enum_definitionContext(_ctx, getState());
		enterRule(_localctx, 444, RULE_enum_definition);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3020);
			match(ENUM);
			setState(3021);
			identifier();
			setState(3023);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COLON) {
				{
				setState(3022);
				enum_base();
				}
			}

			setState(3025);
			enum_body();
			setState(3027);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,414,_ctx) ) {
			case 1:
				{
				setState(3026);
				match(SEMICOLON);
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Delegate_definitionContext extends ParserRuleContext {
		public TerminalNode DELEGATE() { return getToken(CSharpParser.DELEGATE, 0); }
		public Return_typeContext return_type() {
			return getRuleContext(Return_typeContext.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Variant_type_parameter_listContext variant_type_parameter_list() {
			return getRuleContext(Variant_type_parameter_listContext.class,0);
		}
		public Formal_parameter_listContext formal_parameter_list() {
			return getRuleContext(Formal_parameter_listContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public Delegate_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_delegate_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterDelegate_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitDelegate_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitDelegate_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Delegate_definitionContext delegate_definition() throws RecognitionException {
		Delegate_definitionContext _localctx = new Delegate_definitionContext(_ctx, getState());
		enterRule(_localctx, 446, RULE_delegate_definition);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3029);
			match(DELEGATE);
			setState(3030);
			return_type();
			setState(3031);
			identifier();
			setState(3033);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(3032);
				variant_type_parameter_list();
				}
			}

			setState(3035);
			match(OPEN_PARENS);
			setState(3037);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,416,_ctx) ) {
			case 1:
				{
				setState(3036);
				formal_parameter_list();
				}
				break;
			}
			setState(3039);
			match(CLOSE_PARENS);
			setState(3041);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(3040);
				type_parameter_constraints_clauses();
				}
			}

			setState(3043);
			match(SEMICOLON);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Event_declarationContext extends ParserRuleContext {
		public TerminalNode EVENT() { return getToken(CSharpParser.EVENT, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Variable_declaratorsContext variable_declarators() {
			return getRuleContext(Variable_declaratorsContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Member_nameContext member_name() {
			return getRuleContext(Member_nameContext.class,0);
		}
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public Event_accessor_declarationsContext event_accessor_declarations() {
			return getRuleContext(Event_accessor_declarationsContext.class,0);
		}
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Event_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_event_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterEvent_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitEvent_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitEvent_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Event_declarationContext event_declaration() throws RecognitionException {
		Event_declarationContext _localctx = new Event_declarationContext(_ctx, getState());
		enterRule(_localctx, 448, RULE_event_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3045);
			match(EVENT);
			setState(3046);
			type_();
			setState(3055);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,418,_ctx) ) {
			case 1:
				{
				setState(3047);
				variable_declarators();
				setState(3048);
				match(SEMICOLON);
				}
				break;
			case 2:
				{
				setState(3050);
				member_name();
				setState(3051);
				match(OPEN_BRACE);
				setState(3052);
				event_accessor_declarations();
				setState(3053);
				match(CLOSE_BRACE);
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Field_declarationContext extends ParserRuleContext {
		public Variable_declaratorsContext variable_declarators() {
			return getRuleContext(Variable_declaratorsContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Field_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_field_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterField_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitField_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitField_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Field_declarationContext field_declaration() throws RecognitionException {
		Field_declarationContext _localctx = new Field_declarationContext(_ctx, getState());
		enterRule(_localctx, 450, RULE_field_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3057);
			variable_declarators();
			setState(3058);
			match(SEMICOLON);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Property_declarationContext extends ParserRuleContext {
		public Member_nameContext member_name() {
			return getRuleContext(Member_nameContext.class,0);
		}
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public Accessor_declarationsContext accessor_declarations() {
			return getRuleContext(Accessor_declarationsContext.class,0);
		}
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public Variable_initializerContext variable_initializer() {
			return getRuleContext(Variable_initializerContext.class,0);
		}
		public Property_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_property_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterProperty_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitProperty_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitProperty_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Property_declarationContext property_declaration() throws RecognitionException {
		Property_declarationContext _localctx = new Property_declarationContext(_ctx, getState());
		enterRule(_localctx, 452, RULE_property_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3060);
			member_name();
			setState(3074);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				{
				setState(3061);
				match(OPEN_BRACE);
				setState(3062);
				accessor_declarations();
				setState(3063);
				match(CLOSE_BRACE);
				setState(3068);
				_errHandler.sync(this);
				switch ( getInterpreter().adaptivePredict(_input,419,_ctx) ) {
				case 1:
					{
					setState(3064);
					match(ASSIGNMENT);
					setState(3065);
					variable_initializer();
					setState(3066);
					match(SEMICOLON);
					}
					break;
				}
				}
				break;
			case ASSIGNMENT:
				{
				setState(3070);
				right_arrow();
				setState(3071);
				throwable_expression();
				setState(3072);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Constant_declarationContext extends ParserRuleContext {
		public TerminalNode CONST() { return getToken(CSharpParser.CONST, 0); }
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public Constant_declaratorsContext constant_declarators() {
			return getRuleContext(Constant_declaratorsContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Constant_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_constant_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterConstant_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitConstant_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitConstant_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Constant_declarationContext constant_declaration() throws RecognitionException {
		Constant_declarationContext _localctx = new Constant_declarationContext(_ctx, getState());
		enterRule(_localctx, 454, RULE_constant_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3076);
			match(CONST);
			setState(3077);
			type_();
			setState(3078);
			constant_declarators();
			setState(3079);
			match(SEMICOLON);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Indexer_declarationContext extends ParserRuleContext {
		public TerminalNode THIS() { return getToken(CSharpParser.THIS, 0); }
		public TerminalNode OPEN_BRACKET() { return getToken(CSharpParser.OPEN_BRACKET, 0); }
		public Formal_parameter_listContext formal_parameter_list() {
			return getRuleContext(Formal_parameter_listContext.class,0);
		}
		public TerminalNode CLOSE_BRACKET() { return getToken(CSharpParser.CLOSE_BRACKET, 0); }
		public TerminalNode OPEN_BRACE() { return getToken(CSharpParser.OPEN_BRACE, 0); }
		public Accessor_declarationsContext accessor_declarations() {
			return getRuleContext(Accessor_declarationsContext.class,0);
		}
		public TerminalNode CLOSE_BRACE() { return getToken(CSharpParser.CLOSE_BRACE, 0); }
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Indexer_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_indexer_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterIndexer_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitIndexer_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitIndexer_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Indexer_declarationContext indexer_declaration() throws RecognitionException {
		Indexer_declarationContext _localctx = new Indexer_declarationContext(_ctx, getState());
		enterRule(_localctx, 456, RULE_indexer_declaration);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3081);
			match(THIS);
			setState(3082);
			match(OPEN_BRACKET);
			setState(3083);
			formal_parameter_list();
			setState(3084);
			match(CLOSE_BRACKET);
			setState(3093);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
				{
				setState(3085);
				match(OPEN_BRACE);
				setState(3086);
				accessor_declarations();
				setState(3087);
				match(CLOSE_BRACE);
				}
				break;
			case ASSIGNMENT:
				{
				setState(3089);
				right_arrow();
				setState(3090);
				throwable_expression();
				setState(3091);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Destructor_definitionContext extends ParserRuleContext {
		public TerminalNode TILDE() { return getToken(CSharpParser.TILDE, 0); }
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public BodyContext body() {
			return getRuleContext(BodyContext.class,0);
		}
		public Destructor_definitionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_destructor_definition; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterDestructor_definition(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitDestructor_definition(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitDestructor_definition(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Destructor_definitionContext destructor_definition() throws RecognitionException {
		Destructor_definitionContext _localctx = new Destructor_definitionContext(_ctx, getState());
		enterRule(_localctx, 458, RULE_destructor_definition);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3095);
			match(TILDE);
			setState(3096);
			identifier();
			setState(3097);
			match(OPEN_PARENS);
			setState(3098);
			match(CLOSE_PARENS);
			setState(3099);
			body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Constructor_declarationContext extends ParserRuleContext {
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public BodyContext body() {
			return getRuleContext(BodyContext.class,0);
		}
		public Formal_parameter_listContext formal_parameter_list() {
			return getRuleContext(Formal_parameter_listContext.class,0);
		}
		public Constructor_initializerContext constructor_initializer() {
			return getRuleContext(Constructor_initializerContext.class,0);
		}
		public Constructor_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_constructor_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterConstructor_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitConstructor_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitConstructor_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Constructor_declarationContext constructor_declaration() throws RecognitionException {
		Constructor_declarationContext _localctx = new Constructor_declarationContext(_ctx, getState());
		enterRule(_localctx, 460, RULE_constructor_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3101);
			identifier();
			setState(3102);
			match(OPEN_PARENS);
			setState(3104);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,422,_ctx) ) {
			case 1:
				{
				setState(3103);
				formal_parameter_list();
				}
				break;
			}
			setState(3106);
			match(CLOSE_PARENS);
			setState(3108);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==COLON) {
				{
				setState(3107);
				constructor_initializer();
				}
			}

			setState(3110);
			body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Method_declarationContext extends ParserRuleContext {
		public Method_member_nameContext method_member_name() {
			return getRuleContext(Method_member_nameContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Method_bodyContext method_body() {
			return getRuleContext(Method_bodyContext.class,0);
		}
		public Right_arrowContext right_arrow() {
			return getRuleContext(Right_arrowContext.class,0);
		}
		public Throwable_expressionContext throwable_expression() {
			return getRuleContext(Throwable_expressionContext.class,0);
		}
		public TerminalNode SEMICOLON() { return getToken(CSharpParser.SEMICOLON, 0); }
		public Type_parameter_listContext type_parameter_list() {
			return getRuleContext(Type_parameter_listContext.class,0);
		}
		public Formal_parameter_listContext formal_parameter_list() {
			return getRuleContext(Formal_parameter_listContext.class,0);
		}
		public Type_parameter_constraints_clausesContext type_parameter_constraints_clauses() {
			return getRuleContext(Type_parameter_constraints_clausesContext.class,0);
		}
		public Method_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_method_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMethod_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMethod_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMethod_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Method_declarationContext method_declaration() throws RecognitionException {
		Method_declarationContext _localctx = new Method_declarationContext(_ctx, getState());
		enterRule(_localctx, 462, RULE_method_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3112);
			method_member_name();
			setState(3114);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==LT) {
				{
				setState(3113);
				type_parameter_list();
				}
			}

			setState(3116);
			match(OPEN_PARENS);
			setState(3118);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,425,_ctx) ) {
			case 1:
				{
				setState(3117);
				formal_parameter_list();
				}
				break;
			}
			setState(3120);
			match(CLOSE_PARENS);
			setState(3122);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==WHERE) {
				{
				setState(3121);
				type_parameter_constraints_clauses();
				}
			}

			setState(3129);
			_errHandler.sync(this);
			switch (_input.LA(1)) {
			case OPEN_BRACE:
			case SEMICOLON:
				{
				setState(3124);
				method_body();
				}
				break;
			case ASSIGNMENT:
				{
				setState(3125);
				right_arrow();
				setState(3126);
				throwable_expression();
				setState(3127);
				match(SEMICOLON);
				}
				break;
			default:
				throw new NoViableAltException(this);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Method_member_nameContext extends ParserRuleContext {
		public List<IdentifierContext> identifier() {
			return getRuleContexts(IdentifierContext.class);
		}
		public IdentifierContext identifier(int i) {
			return getRuleContext(IdentifierContext.class,i);
		}
		public TerminalNode DOUBLE_COLON() { return getToken(CSharpParser.DOUBLE_COLON, 0); }
		public List<TerminalNode> DOT() { return getTokens(CSharpParser.DOT); }
		public TerminalNode DOT(int i) {
			return getToken(CSharpParser.DOT, i);
		}
		public List<Type_argument_listContext> type_argument_list() {
			return getRuleContexts(Type_argument_listContext.class);
		}
		public Type_argument_listContext type_argument_list(int i) {
			return getRuleContext(Type_argument_listContext.class,i);
		}
		public Method_member_nameContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_method_member_name; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMethod_member_name(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMethod_member_name(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMethod_member_name(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Method_member_nameContext method_member_name() throws RecognitionException {
		Method_member_nameContext _localctx = new Method_member_nameContext(_ctx, getState());
		enterRule(_localctx, 464, RULE_method_member_name);
		int _la;
		try {
			int _alt;
			enterOuterAlt(_localctx, 1);
			{
			setState(3136);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,428,_ctx) ) {
			case 1:
				{
				setState(3131);
				identifier();
				}
				break;
			case 2:
				{
				setState(3132);
				identifier();
				setState(3133);
				match(DOUBLE_COLON);
				setState(3134);
				identifier();
				}
				break;
			}
			setState(3145);
			_errHandler.sync(this);
			_alt = getInterpreter().adaptivePredict(_input,430,_ctx);
			while ( _alt!=2 && _alt!=org.antlr.v4.runtime.atn.ATN.INVALID_ALT_NUMBER ) {
				if ( _alt==1 ) {
					{
					{
					setState(3139);
					_errHandler.sync(this);
					_la = _input.LA(1);
					if (_la==LT) {
						{
						setState(3138);
						type_argument_list();
						}
					}

					setState(3141);
					match(DOT);
					setState(3142);
					identifier();
					}
					} 
				}
				setState(3147);
				_errHandler.sync(this);
				_alt = getInterpreter().adaptivePredict(_input,430,_ctx);
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Operator_declarationContext extends ParserRuleContext {
		public TerminalNode OPERATOR() { return getToken(CSharpParser.OPERATOR, 0); }
		public Overloadable_operatorContext overloadable_operator() {
			return getRuleContext(Overloadable_operatorContext.class,0);
		}
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public BodyContext body() {
			return getRuleContext(BodyContext.class,0);
		}
		public TerminalNode CHECKED() { return getToken(CSharpParser.CHECKED, 0); }
		public List<Fixed_parameterContext> fixed_parameter() {
			return getRuleContexts(Fixed_parameterContext.class);
		}
		public Fixed_parameterContext fixed_parameter(int i) {
			return getRuleContext(Fixed_parameterContext.class,i);
		}
		public TerminalNode COMMA() { return getToken(CSharpParser.COMMA, 0); }
		public Operator_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_operator_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterOperator_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitOperator_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitOperator_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Operator_declarationContext operator_declaration() throws RecognitionException {
		Operator_declarationContext _localctx = new Operator_declarationContext(_ctx, getState());
		enterRule(_localctx, 466, RULE_operator_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3148);
			match(OPERATOR);
			setState(3150);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==CHECKED) {
				{
				setState(3149);
				match(CHECKED);
				}
			}

			setState(3152);
			overloadable_operator();
			setState(3153);
			match(OPEN_PARENS);
			setState(3159);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,433,_ctx) ) {
			case 1:
				{
				setState(3154);
				fixed_parameter();
				setState(3157);
				_errHandler.sync(this);
				_la = _input.LA(1);
				if (_la==COMMA) {
					{
					setState(3155);
					match(COMMA);
					setState(3156);
					fixed_parameter();
					}
				}

				}
				break;
			}
			setState(3161);
			match(CLOSE_PARENS);
			setState(3162);
			body();
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Arg_declarationContext extends ParserRuleContext {
		public Type_Context type_() {
			return getRuleContext(Type_Context.class,0);
		}
		public IdentifierContext identifier() {
			return getRuleContext(IdentifierContext.class,0);
		}
		public TerminalNode ASSIGNMENT() { return getToken(CSharpParser.ASSIGNMENT, 0); }
		public ExpressionContext expression() {
			return getRuleContext(ExpressionContext.class,0);
		}
		public Arg_declarationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_arg_declaration; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterArg_declaration(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitArg_declaration(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitArg_declaration(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Arg_declarationContext arg_declaration() throws RecognitionException {
		Arg_declarationContext _localctx = new Arg_declarationContext(_ctx, getState());
		enterRule(_localctx, 468, RULE_arg_declaration);
		int _la;
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3164);
			type_();
			setState(3165);
			identifier();
			setState(3168);
			_errHandler.sync(this);
			_la = _input.LA(1);
			if (_la==ASSIGNMENT) {
				{
				setState(3166);
				match(ASSIGNMENT);
				setState(3167);
				expression();
				}
			}

			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Method_invocationContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Argument_listContext argument_list() {
			return getRuleContext(Argument_listContext.class,0);
		}
		public Method_invocationContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_method_invocation; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterMethod_invocation(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitMethod_invocation(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitMethod_invocation(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Method_invocationContext method_invocation() throws RecognitionException {
		Method_invocationContext _localctx = new Method_invocationContext(_ctx, getState());
		enterRule(_localctx, 470, RULE_method_invocation);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3170);
			match(OPEN_PARENS);
			setState(3172);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,435,_ctx) ) {
			case 1:
				{
				setState(3171);
				argument_list();
				}
				break;
			}
			setState(3174);
			match(CLOSE_PARENS);
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class Object_creation_expressionContext extends ParserRuleContext {
		public TerminalNode OPEN_PARENS() { return getToken(CSharpParser.OPEN_PARENS, 0); }
		public TerminalNode CLOSE_PARENS() { return getToken(CSharpParser.CLOSE_PARENS, 0); }
		public Argument_listContext argument_list() {
			return getRuleContext(Argument_listContext.class,0);
		}
		public Object_or_collection_initializerContext object_or_collection_initializer() {
			return getRuleContext(Object_or_collection_initializerContext.class,0);
		}
		public Object_creation_expressionContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_object_creation_expression; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterObject_creation_expression(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitObject_creation_expression(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitObject_creation_expression(this);
			else return visitor.visitChildren(this);
		}
	}

	public final Object_creation_expressionContext object_creation_expression() throws RecognitionException {
		Object_creation_expressionContext _localctx = new Object_creation_expressionContext(_ctx, getState());
		enterRule(_localctx, 472, RULE_object_creation_expression);
		try {
			enterOuterAlt(_localctx, 1);
			{
			setState(3176);
			match(OPEN_PARENS);
			setState(3178);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,436,_ctx) ) {
			case 1:
				{
				setState(3177);
				argument_list();
				}
				break;
			}
			setState(3180);
			match(CLOSE_PARENS);
			setState(3182);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,437,_ctx) ) {
			case 1:
				{
				setState(3181);
				object_or_collection_initializer();
				}
				break;
			}
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	@SuppressWarnings("CheckReturnValue")
	public static class IdentifierContext extends ParserRuleContext {
		public TerminalNode IDENTIFIER() { return getToken(CSharpParser.IDENTIFIER, 0); }
		public TerminalNode ADD() { return getToken(CSharpParser.ADD, 0); }
		public TerminalNode ALIAS() { return getToken(CSharpParser.ALIAS, 0); }
		public TerminalNode ARGLIST() { return getToken(CSharpParser.ARGLIST, 0); }
		public TerminalNode ASCENDING() { return getToken(CSharpParser.ASCENDING, 0); }
		public TerminalNode ASYNC() { return getToken(CSharpParser.ASYNC, 0); }
		public TerminalNode AWAIT() { return getToken(CSharpParser.AWAIT, 0); }
		public TerminalNode BY() { return getToken(CSharpParser.BY, 0); }
		public TerminalNode DESCENDING() { return getToken(CSharpParser.DESCENDING, 0); }
		public TerminalNode DYNAMIC() { return getToken(CSharpParser.DYNAMIC, 0); }
		public TerminalNode EQUALS() { return getToken(CSharpParser.EQUALS, 0); }
		public TerminalNode FROM() { return getToken(CSharpParser.FROM, 0); }
		public TerminalNode GET() { return getToken(CSharpParser.GET, 0); }
		public TerminalNode GROUP() { return getToken(CSharpParser.GROUP, 0); }
		public TerminalNode INTO() { return getToken(CSharpParser.INTO, 0); }
		public TerminalNode JOIN() { return getToken(CSharpParser.JOIN, 0); }
		public TerminalNode LET() { return getToken(CSharpParser.LET, 0); }
		public TerminalNode NAMEOF() { return getToken(CSharpParser.NAMEOF, 0); }
		public TerminalNode ON() { return getToken(CSharpParser.ON, 0); }
		public TerminalNode ORDERBY() { return getToken(CSharpParser.ORDERBY, 0); }
		public TerminalNode PARTIAL() { return getToken(CSharpParser.PARTIAL, 0); }
		public TerminalNode REMOVE() { return getToken(CSharpParser.REMOVE, 0); }
		public TerminalNode SELECT() { return getToken(CSharpParser.SELECT, 0); }
		public TerminalNode SET() { return getToken(CSharpParser.SET, 0); }
		public TerminalNode UNMANAGED() { return getToken(CSharpParser.UNMANAGED, 0); }
		public TerminalNode VAR() { return getToken(CSharpParser.VAR, 0); }
		public TerminalNode WHEN() { return getToken(CSharpParser.WHEN, 0); }
		public TerminalNode WHERE() { return getToken(CSharpParser.WHERE, 0); }
		public TerminalNode YIELD() { return getToken(CSharpParser.YIELD, 0); }
		public TerminalNode ALLOWS() { return getToken(CSharpParser.ALLOWS, 0); }
		public TerminalNode AND() { return getToken(CSharpParser.AND, 0); }
		public TerminalNode CLOSED() { return getToken(CSharpParser.CLOSED, 0); }
		public TerminalNode EXTENSION() { return getToken(CSharpParser.EXTENSION, 0); }
		public TerminalNode FIELD() { return getToken(CSharpParser.FIELD, 0); }
		public TerminalNode FILE() { return getToken(CSharpParser.FILE, 0); }
		public TerminalNode GLOBAL() { return getToken(CSharpParser.GLOBAL, 0); }
		public TerminalNode INIT() { return getToken(CSharpParser.INIT, 0); }
		public TerminalNode MANAGED() { return getToken(CSharpParser.MANAGED, 0); }
		public TerminalNode NOT() { return getToken(CSharpParser.NOT, 0); }
		public TerminalNode NOTNULL() { return getToken(CSharpParser.NOTNULL, 0); }
		public TerminalNode OR() { return getToken(CSharpParser.OR, 0); }
		public TerminalNode RECORD() { return getToken(CSharpParser.RECORD, 0); }
		public TerminalNode REQUIRED() { return getToken(CSharpParser.REQUIRED, 0); }
		public TerminalNode SCOPED() { return getToken(CSharpParser.SCOPED, 0); }
		public TerminalNode UNION() { return getToken(CSharpParser.UNION, 0); }
		public TerminalNode WITH() { return getToken(CSharpParser.WITH, 0); }
		public IdentifierContext(ParserRuleContext parent, int invokingState) {
			super(parent, invokingState);
		}
		@Override public int getRuleIndex() { return RULE_identifier; }
		@Override
		public void enterRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).enterIdentifier(this);
		}
		@Override
		public void exitRule(ParseTreeListener listener) {
			if ( listener instanceof CSharpParserListener ) ((CSharpParserListener)listener).exitIdentifier(this);
		}
		@Override
		public <T> T accept(ParseTreeVisitor<? extends T> visitor) {
			if ( visitor instanceof CSharpParserVisitor ) return ((CSharpParserVisitor<? extends T>)visitor).visitIdentifier(this);
			else return visitor.visitChildren(this);
		}
	}

	public final IdentifierContext identifier() throws RecognitionException {
		IdentifierContext _localctx = new IdentifierContext(_ctx, getState());
		enterRule(_localctx, 474, RULE_identifier);
		try {
			setState(3231);
			_errHandler.sync(this);
			switch ( getInterpreter().adaptivePredict(_input,438,_ctx) ) {
			case 1:
				enterOuterAlt(_localctx, 1);
				{
				setState(3184);
				match(IDENTIFIER);
				}
				break;
			case 2:
				enterOuterAlt(_localctx, 2);
				{
				setState(3185);
				match(ADD);
				}
				break;
			case 3:
				enterOuterAlt(_localctx, 3);
				{
				setState(3186);
				match(ALIAS);
				}
				break;
			case 4:
				enterOuterAlt(_localctx, 4);
				{
				setState(3187);
				match(ARGLIST);
				}
				break;
			case 5:
				enterOuterAlt(_localctx, 5);
				{
				setState(3188);
				match(ASCENDING);
				}
				break;
			case 6:
				enterOuterAlt(_localctx, 6);
				{
				setState(3189);
				match(ASYNC);
				}
				break;
			case 7:
				enterOuterAlt(_localctx, 7);
				{
				setState(3190);
				if (!(this.IsAwaitIdentifier())) throw new FailedPredicateException(this, "this.IsAwaitIdentifier()");
				setState(3191);
				match(AWAIT);
				}
				break;
			case 8:
				enterOuterAlt(_localctx, 8);
				{
				setState(3192);
				match(BY);
				}
				break;
			case 9:
				enterOuterAlt(_localctx, 9);
				{
				setState(3193);
				match(DESCENDING);
				}
				break;
			case 10:
				enterOuterAlt(_localctx, 10);
				{
				setState(3194);
				match(DYNAMIC);
				}
				break;
			case 11:
				enterOuterAlt(_localctx, 11);
				{
				setState(3195);
				match(EQUALS);
				}
				break;
			case 12:
				enterOuterAlt(_localctx, 12);
				{
				setState(3196);
				match(FROM);
				}
				break;
			case 13:
				enterOuterAlt(_localctx, 13);
				{
				setState(3197);
				match(GET);
				}
				break;
			case 14:
				enterOuterAlt(_localctx, 14);
				{
				setState(3198);
				match(GROUP);
				}
				break;
			case 15:
				enterOuterAlt(_localctx, 15);
				{
				setState(3199);
				match(INTO);
				}
				break;
			case 16:
				enterOuterAlt(_localctx, 16);
				{
				setState(3200);
				match(JOIN);
				}
				break;
			case 17:
				enterOuterAlt(_localctx, 17);
				{
				setState(3201);
				match(LET);
				}
				break;
			case 18:
				enterOuterAlt(_localctx, 18);
				{
				setState(3202);
				match(NAMEOF);
				}
				break;
			case 19:
				enterOuterAlt(_localctx, 19);
				{
				setState(3203);
				match(ON);
				}
				break;
			case 20:
				enterOuterAlt(_localctx, 20);
				{
				setState(3204);
				match(ORDERBY);
				}
				break;
			case 21:
				enterOuterAlt(_localctx, 21);
				{
				setState(3205);
				match(PARTIAL);
				}
				break;
			case 22:
				enterOuterAlt(_localctx, 22);
				{
				setState(3206);
				match(REMOVE);
				}
				break;
			case 23:
				enterOuterAlt(_localctx, 23);
				{
				setState(3207);
				match(SELECT);
				}
				break;
			case 24:
				enterOuterAlt(_localctx, 24);
				{
				setState(3208);
				match(SET);
				}
				break;
			case 25:
				enterOuterAlt(_localctx, 25);
				{
				setState(3209);
				match(UNMANAGED);
				}
				break;
			case 26:
				enterOuterAlt(_localctx, 26);
				{
				setState(3210);
				match(VAR);
				}
				break;
			case 27:
				enterOuterAlt(_localctx, 27);
				{
				setState(3211);
				match(WHEN);
				}
				break;
			case 28:
				enterOuterAlt(_localctx, 28);
				{
				setState(3212);
				match(WHERE);
				}
				break;
			case 29:
				enterOuterAlt(_localctx, 29);
				{
				setState(3213);
				match(YIELD);
				}
				break;
			case 30:
				enterOuterAlt(_localctx, 30);
				{
				setState(3214);
				match(ALLOWS);
				}
				break;
			case 31:
				enterOuterAlt(_localctx, 31);
				{
				setState(3215);
				match(AND);
				}
				break;
			case 32:
				enterOuterAlt(_localctx, 32);
				{
				setState(3216);
				match(CLOSED);
				}
				break;
			case 33:
				enterOuterAlt(_localctx, 33);
				{
				setState(3217);
				match(EXTENSION);
				}
				break;
			case 34:
				enterOuterAlt(_localctx, 34);
				{
				setState(3218);
				match(FIELD);
				}
				break;
			case 35:
				enterOuterAlt(_localctx, 35);
				{
				setState(3219);
				match(FILE);
				}
				break;
			case 36:
				enterOuterAlt(_localctx, 36);
				{
				setState(3220);
				match(GLOBAL);
				}
				break;
			case 37:
				enterOuterAlt(_localctx, 37);
				{
				setState(3221);
				match(INIT);
				}
				break;
			case 38:
				enterOuterAlt(_localctx, 38);
				{
				setState(3222);
				match(MANAGED);
				}
				break;
			case 39:
				enterOuterAlt(_localctx, 39);
				{
				setState(3223);
				match(NOT);
				}
				break;
			case 40:
				enterOuterAlt(_localctx, 40);
				{
				setState(3224);
				match(NOTNULL);
				}
				break;
			case 41:
				enterOuterAlt(_localctx, 41);
				{
				setState(3225);
				match(OR);
				}
				break;
			case 42:
				enterOuterAlt(_localctx, 42);
				{
				setState(3226);
				match(RECORD);
				}
				break;
			case 43:
				enterOuterAlt(_localctx, 43);
				{
				setState(3227);
				match(REQUIRED);
				}
				break;
			case 44:
				enterOuterAlt(_localctx, 44);
				{
				setState(3228);
				match(SCOPED);
				}
				break;
			case 45:
				enterOuterAlt(_localctx, 45);
				{
				setState(3229);
				match(UNION);
				}
				break;
			case 46:
				enterOuterAlt(_localctx, 46);
				{
				setState(3230);
				match(WITH);
				}
				break;
			}
		}
		catch (RecognitionException re) {
			_localctx.exception = re;
			_errHandler.reportError(this, re);
			_errHandler.recover(this, re);
		}
		finally {
			exitRule();
		}
		return _localctx;
	}

	public boolean sempred(RuleContext _localctx, int ruleIndex, int predIndex) {
		switch (ruleIndex) {
		case 1:
			return global_statement_sempred((Global_statementContext)_localctx, predIndex);
		case 3:
			return type__sempred((Type_Context)_localctx, predIndex);
		case 16:
			return argument_sempred((ArgumentContext)_localctx, predIndex);
		case 17:
			return tuple_element_expression_sempred((Tuple_element_expressionContext)_localctx, predIndex);
		case 22:
			return null_coalescing_expression_sempred((Null_coalescing_expressionContext)_localctx, predIndex);
		case 23:
			return as_type_sempred((As_typeContext)_localctx, predIndex);
		case 24:
			return shift_expression_sempred((Shift_expressionContext)_localctx, predIndex);
		case 27:
			return unary_expression_sempred((Unary_expressionContext)_localctx, predIndex);
		case 30:
			return primary_expression_start_sempred((Primary_expression_startContext)_localctx, predIndex);
		case 31:
			return collection_element_sempred((Collection_elementContext)_localctx, predIndex);
		case 34:
			return member_access_sempred((Member_accessContext)_localctx, predIndex);
		case 53:
			return lambda_return_type_sempred((Lambda_return_typeContext)_localctx, predIndex);
		case 70:
			return statement_sempred((StatementContext)_localctx, predIndex);
		case 78:
			return simple_embedded_statement_sempred((Simple_embedded_statementContext)_localctx, predIndex);
		case 81:
			return foreach_deconstruction_sempred((Foreach_deconstructionContext)_localctx, predIndex);
		case 83:
			return local_variable_declaration_sempred((Local_variable_declarationContext)_localctx, predIndex);
		case 84:
			return local_variable_type_sempred((Local_variable_typeContext)_localctx, predIndex);
		case 94:
			return pattern_not_sempred((Pattern_notContext)_localctx, predIndex);
		case 97:
			return switch_pattern_not_sempred((Switch_pattern_notContext)_localctx, predIndex);
		case 98:
			return primary_pattern_sempred((Primary_patternContext)_localctx, predIndex);
		case 104:
			return pattern_designation_sempred((Pattern_designationContext)_localctx, predIndex);
		case 146:
			return common_member_declaration_sempred((Common_member_declarationContext)_localctx, predIndex);
		case 193:
			return attribute_section_sempred((Attribute_sectionContext)_localctx, predIndex);
		case 204:
			return right_arrow_sempred((Right_arrowContext)_localctx, predIndex);
		case 205:
			return right_shift_sempred((Right_shiftContext)_localctx, predIndex);
		case 206:
			return right_shift_assignment_sempred((Right_shift_assignmentContext)_localctx, predIndex);
		case 207:
			return unsigned_right_shift_sempred((Unsigned_right_shiftContext)_localctx, predIndex);
		case 208:
			return unsigned_right_shift_assignment_sempred((Unsigned_right_shift_assignmentContext)_localctx, predIndex);
		case 237:
			return identifier_sempred((IdentifierContext)_localctx, predIndex);
		}
		return true;
	}
	private boolean global_statement_sempred(Global_statementContext _localctx, int predIndex) {
		switch (predIndex) {
		case 0:
			return !this.IsTypeDeclarationStart();
		}
		return true;
	}
	private boolean type__sempred(Type_Context _localctx, int predIndex) {
		switch (predIndex) {
		case 1:
			return this.IsNotArrayCreationRank();
		}
		return true;
	}
	private boolean argument_sempred(ArgumentContext _localctx, int predIndex) {
		switch (predIndex) {
		case 2:
			return this.IsNotVar();
		}
		return true;
	}
	private boolean tuple_element_expression_sempred(Tuple_element_expressionContext _localctx, int predIndex) {
		switch (predIndex) {
		case 3:
			return this.IsNotVar();
		case 4:
			return this.IsNotLocalDeclaration();
		}
		return true;
	}
	private boolean null_coalescing_expression_sempred(Null_coalescing_expressionContext _localctx, int predIndex) {
		switch (predIndex) {
		case 5:
			return this.IsAfterCoalescing();
		case 6:
			return precpred(_ctx, 11);
		case 7:
			return precpred(_ctx, 8);
		case 8:
			return precpred(_ctx, 7);
		case 9:
			return precpred(_ctx, 6);
		case 10:
			return precpred(_ctx, 5);
		case 11:
			return precpred(_ctx, 4);
		case 12:
			return precpred(_ctx, 3);
		case 13:
			return precpred(_ctx, 2);
		case 14:
			return precpred(_ctx, 10);
		case 15:
			return precpred(_ctx, 9);
		}
		return true;
	}
	private boolean as_type_sempred(As_typeContext _localctx, int predIndex) {
		switch (predIndex) {
		case 16:
			return this.IsNotLessThan();
		}
		return true;
	}
	private boolean shift_expression_sempred(Shift_expressionContext _localctx, int predIndex) {
		switch (predIndex) {
		case 17:
			return this.IsNotRangeOperand();
		case 18:
			return this.IsNotRangeOperand();
		case 19:
			return precpred(_ctx, 3);
		case 20:
			return precpred(_ctx, 2);
		case 21:
			return precpred(_ctx, 1);
		case 22:
			return precpred(_ctx, 5);
		case 23:
			return precpred(_ctx, 4);
		}
		return true;
	}
	private boolean unary_expression_sempred(Unary_expressionContext _localctx, int predIndex) {
		switch (predIndex) {
		case 24:
			return this.IsCastExpression();
		case 25:
			return this.IsNotCastExpression();
		}
		return true;
	}
	private boolean primary_expression_start_sempred(Primary_expression_startContext _localctx, int predIndex) {
		switch (predIndex) {
		case 26:
			return this.IsTypeArgumentList();
		case 27:
			return !this.IsTypeArgumentList();
		case 28:
			return this.IsNotCast();
		case 29:
			return this.IsPredefinedTypeAccess();
		case 30:
			return this.IsTypeArgumentList();
		case 31:
			return this.IsDefaultLiteral();
		}
		return true;
	}
	private boolean collection_element_sempred(Collection_elementContext _localctx, int predIndex) {
		switch (predIndex) {
		case 32:
			return this.IsNotSpreadOrWith();
		}
		return true;
	}
	private boolean member_access_sempred(Member_accessContext _localctx, int predIndex) {
		switch (predIndex) {
		case 33:
			return this.IsTypeArgumentList();
		case 34:
			return !this.IsTypeArgumentList();
		}
		return true;
	}
	private boolean lambda_return_type_sempred(Lambda_return_typeContext _localctx, int predIndex) {
		switch (predIndex) {
		case 35:
			return this.IsNotContextualModifier();
		}
		return true;
	}
	private boolean statement_sempred(StatementContext _localctx, int predIndex) {
		switch (predIndex) {
		case 36:
			return this.IsNotLocalDeclaration();
		}
		return true;
	}
	private boolean simple_embedded_statement_sempred(Simple_embedded_statementContext _localctx, int predIndex) {
		switch (predIndex) {
		case 37:
			return this.IsNotElse();
		}
		return true;
	}
	private boolean foreach_deconstruction_sempred(Foreach_deconstructionContext _localctx, int predIndex) {
		switch (predIndex) {
		case 38:
			return this.IsNotVar();
		}
		return true;
	}
	private boolean local_variable_declaration_sempred(Local_variable_declarationContext _localctx, int predIndex) {
		switch (predIndex) {
		case 39:
			return this.IsLocalVariableDeclaration();
		}
		return true;
	}
	private boolean local_variable_type_sempred(Local_variable_typeContext _localctx, int predIndex) {
		switch (predIndex) {
		case 40:
			return this.IsNotVar();
		}
		return true;
	}
	private boolean pattern_not_sempred(Pattern_notContext _localctx, int predIndex) {
		switch (predIndex) {
		case 41:
			return this.IsNotNegatedPattern();
		case 42:
			return this.IsConstantPattern();
		}
		return true;
	}
	private boolean switch_pattern_not_sempred(Switch_pattern_notContext _localctx, int predIndex) {
		switch (predIndex) {
		case 43:
			return this.IsNotNegatedPattern();
		case 44:
			return this.IsConstantPattern();
		}
		return true;
	}
	private boolean primary_pattern_sempred(Primary_patternContext _localctx, int predIndex) {
		switch (predIndex) {
		case 45:
			return this.IsTypeInPattern();
		case 46:
			return this.IsNotParenthesizedPattern();
		}
		return true;
	}
	private boolean pattern_designation_sempred(Pattern_designationContext _localctx, int predIndex) {
		switch (predIndex) {
		case 47:
			return this.IsPatternDesignation();
		case 48:
			return this.IsPatternDesignation();
		}
		return true;
	}
	private boolean common_member_declaration_sempred(Common_member_declarationContext _localctx, int predIndex) {
		switch (predIndex) {
		case 49:
			return !this.IsTypeDeclarationStart();
		case 50:
			return this.IsNotContextualModifier();
		}
		return true;
	}
	private boolean attribute_section_sempred(Attribute_sectionContext _localctx, int predIndex) {
		switch (predIndex) {
		case 51:
			return this.IsNotGlobalAttribute();
		}
		return true;
	}
	private boolean right_arrow_sempred(Right_arrowContext _localctx, int predIndex) {
		switch (predIndex) {
		case 52:
			return this.IsRightArrow();
		}
		return true;
	}
	private boolean right_shift_sempred(Right_shiftContext _localctx, int predIndex) {
		switch (predIndex) {
		case 53:
			return this.IsRightShift();
		}
		return true;
	}
	private boolean right_shift_assignment_sempred(Right_shift_assignmentContext _localctx, int predIndex) {
		switch (predIndex) {
		case 54:
			return this.IsRightShiftAssignment();
		}
		return true;
	}
	private boolean unsigned_right_shift_sempred(Unsigned_right_shiftContext _localctx, int predIndex) {
		switch (predIndex) {
		case 55:
			return this.AreAdjacent3();
		}
		return true;
	}
	private boolean unsigned_right_shift_assignment_sempred(Unsigned_right_shift_assignmentContext _localctx, int predIndex) {
		switch (predIndex) {
		case 56:
			return this.AreAdjacent3();
		}
		return true;
	}
	private boolean identifier_sempred(IdentifierContext _localctx, int predIndex) {
		switch (predIndex) {
		case 57:
			return this.IsAwaitIdentifier();
		}
		return true;
	}

	private static final String _serializedATNSegment0 =
		"\u0004\u0001\u00d4\u0ca2\u0002\u0000\u0007\u0000\u0002\u0001\u0007\u0001"+
		"\u0002\u0002\u0007\u0002\u0002\u0003\u0007\u0003\u0002\u0004\u0007\u0004"+
		"\u0002\u0005\u0007\u0005\u0002\u0006\u0007\u0006\u0002\u0007\u0007\u0007"+
		"\u0002\b\u0007\b\u0002\t\u0007\t\u0002\n\u0007\n\u0002\u000b\u0007\u000b"+
		"\u0002\f\u0007\f\u0002\r\u0007\r\u0002\u000e\u0007\u000e\u0002\u000f\u0007"+
		"\u000f\u0002\u0010\u0007\u0010\u0002\u0011\u0007\u0011\u0002\u0012\u0007"+
		"\u0012\u0002\u0013\u0007\u0013\u0002\u0014\u0007\u0014\u0002\u0015\u0007"+
		"\u0015\u0002\u0016\u0007\u0016\u0002\u0017\u0007\u0017\u0002\u0018\u0007"+
		"\u0018\u0002\u0019\u0007\u0019\u0002\u001a\u0007\u001a\u0002\u001b\u0007"+
		"\u001b\u0002\u001c\u0007\u001c\u0002\u001d\u0007\u001d\u0002\u001e\u0007"+
		"\u001e\u0002\u001f\u0007\u001f\u0002 \u0007 \u0002!\u0007!\u0002\"\u0007"+
		"\"\u0002#\u0007#\u0002$\u0007$\u0002%\u0007%\u0002&\u0007&\u0002\'\u0007"+
		"\'\u0002(\u0007(\u0002)\u0007)\u0002*\u0007*\u0002+\u0007+\u0002,\u0007"+
		",\u0002-\u0007-\u0002.\u0007.\u0002/\u0007/\u00020\u00070\u00021\u0007"+
		"1\u00022\u00072\u00023\u00073\u00024\u00074\u00025\u00075\u00026\u0007"+
		"6\u00027\u00077\u00028\u00078\u00029\u00079\u0002:\u0007:\u0002;\u0007"+
		";\u0002<\u0007<\u0002=\u0007=\u0002>\u0007>\u0002?\u0007?\u0002@\u0007"+
		"@\u0002A\u0007A\u0002B\u0007B\u0002C\u0007C\u0002D\u0007D\u0002E\u0007"+
		"E\u0002F\u0007F\u0002G\u0007G\u0002H\u0007H\u0002I\u0007I\u0002J\u0007"+
		"J\u0002K\u0007K\u0002L\u0007L\u0002M\u0007M\u0002N\u0007N\u0002O\u0007"+
		"O\u0002P\u0007P\u0002Q\u0007Q\u0002R\u0007R\u0002S\u0007S\u0002T\u0007"+
		"T\u0002U\u0007U\u0002V\u0007V\u0002W\u0007W\u0002X\u0007X\u0002Y\u0007"+
		"Y\u0002Z\u0007Z\u0002[\u0007[\u0002\\\u0007\\\u0002]\u0007]\u0002^\u0007"+
		"^\u0002_\u0007_\u0002`\u0007`\u0002a\u0007a\u0002b\u0007b\u0002c\u0007"+
		"c\u0002d\u0007d\u0002e\u0007e\u0002f\u0007f\u0002g\u0007g\u0002h\u0007"+
		"h\u0002i\u0007i\u0002j\u0007j\u0002k\u0007k\u0002l\u0007l\u0002m\u0007"+
		"m\u0002n\u0007n\u0002o\u0007o\u0002p\u0007p\u0002q\u0007q\u0002r\u0007"+
		"r\u0002s\u0007s\u0002t\u0007t\u0002u\u0007u\u0002v\u0007v\u0002w\u0007"+
		"w\u0002x\u0007x\u0002y\u0007y\u0002z\u0007z\u0002{\u0007{\u0002|\u0007"+
		"|\u0002}\u0007}\u0002~\u0007~\u0002\u007f\u0007\u007f\u0002\u0080\u0007"+
		"\u0080\u0002\u0081\u0007\u0081\u0002\u0082\u0007\u0082\u0002\u0083\u0007"+
		"\u0083\u0002\u0084\u0007\u0084\u0002\u0085\u0007\u0085\u0002\u0086\u0007"+
		"\u0086\u0002\u0087\u0007\u0087\u0002\u0088\u0007\u0088\u0002\u0089\u0007"+
		"\u0089\u0002\u008a\u0007\u008a\u0002\u008b\u0007\u008b\u0002\u008c\u0007"+
		"\u008c\u0002\u008d\u0007\u008d\u0002\u008e\u0007\u008e\u0002\u008f\u0007"+
		"\u008f\u0002\u0090\u0007\u0090\u0002\u0091\u0007\u0091\u0002\u0092\u0007"+
		"\u0092\u0002\u0093\u0007\u0093\u0002\u0094\u0007\u0094\u0002\u0095\u0007"+
		"\u0095\u0002\u0096\u0007\u0096\u0002\u0097\u0007\u0097\u0002\u0098\u0007"+
		"\u0098\u0002\u0099\u0007\u0099\u0002\u009a\u0007\u009a\u0002\u009b\u0007"+
		"\u009b\u0002\u009c\u0007\u009c\u0002\u009d\u0007\u009d\u0002\u009e\u0007"+
		"\u009e\u0002\u009f\u0007\u009f\u0002\u00a0\u0007\u00a0\u0002\u00a1\u0007"+
		"\u00a1\u0002\u00a2\u0007\u00a2\u0002\u00a3\u0007\u00a3\u0002\u00a4\u0007"+
		"\u00a4\u0002\u00a5\u0007\u00a5\u0002\u00a6\u0007\u00a6\u0002\u00a7\u0007"+
		"\u00a7\u0002\u00a8\u0007\u00a8\u0002\u00a9\u0007\u00a9\u0002\u00aa\u0007"+
		"\u00aa\u0002\u00ab\u0007\u00ab\u0002\u00ac\u0007\u00ac\u0002\u00ad\u0007"+
		"\u00ad\u0002\u00ae\u0007\u00ae\u0002\u00af\u0007\u00af\u0002\u00b0\u0007"+
		"\u00b0\u0002\u00b1\u0007\u00b1\u0002\u00b2\u0007\u00b2\u0002\u00b3\u0007"+
		"\u00b3\u0002\u00b4\u0007\u00b4\u0002\u00b5\u0007\u00b5\u0002\u00b6\u0007"+
		"\u00b6\u0002\u00b7\u0007\u00b7\u0002\u00b8\u0007\u00b8\u0002\u00b9\u0007"+
		"\u00b9\u0002\u00ba\u0007\u00ba\u0002\u00bb\u0007\u00bb\u0002\u00bc\u0007"+
		"\u00bc\u0002\u00bd\u0007\u00bd\u0002\u00be\u0007\u00be\u0002\u00bf\u0007"+
		"\u00bf\u0002\u00c0\u0007\u00c0\u0002\u00c1\u0007\u00c1\u0002\u00c2\u0007"+
		"\u00c2\u0002\u00c3\u0007\u00c3\u0002\u00c4\u0007\u00c4\u0002\u00c5\u0007"+
		"\u00c5\u0002\u00c6\u0007\u00c6\u0002\u00c7\u0007\u00c7\u0002\u00c8\u0007"+
		"\u00c8\u0002\u00c9\u0007\u00c9\u0002\u00ca\u0007\u00ca\u0002\u00cb\u0007"+
		"\u00cb\u0002\u00cc\u0007\u00cc\u0002\u00cd\u0007\u00cd\u0002\u00ce\u0007"+
		"\u00ce\u0002\u00cf\u0007\u00cf\u0002\u00d0\u0007\u00d0\u0002\u00d1\u0007"+
		"\u00d1\u0002\u00d2\u0007\u00d2\u0002\u00d3\u0007\u00d3\u0002\u00d4\u0007"+
		"\u00d4\u0002\u00d5\u0007\u00d5\u0002\u00d6\u0007\u00d6\u0002\u00d7\u0007"+
		"\u00d7\u0002\u00d8\u0007\u00d8\u0002\u00d9\u0007\u00d9\u0002\u00da\u0007"+
		"\u00da\u0002\u00db\u0007\u00db\u0002\u00dc\u0007\u00dc\u0002\u00dd\u0007"+
		"\u00dd\u0002\u00de\u0007\u00de\u0002\u00df\u0007\u00df\u0002\u00e0\u0007"+
		"\u00e0\u0002\u00e1\u0007\u00e1\u0002\u00e2\u0007\u00e2\u0002\u00e3\u0007"+
		"\u00e3\u0002\u00e4\u0007\u00e4\u0002\u00e5\u0007\u00e5\u0002\u00e6\u0007"+
		"\u00e6\u0002\u00e7\u0007\u00e7\u0002\u00e8\u0007\u00e8\u0002\u00e9\u0007"+
		"\u00e9\u0002\u00ea\u0007\u00ea\u0002\u00eb\u0007\u00eb\u0002\u00ec\u0007"+
		"\u00ec\u0002\u00ed\u0007\u00ed\u0001\u0000\u0003\u0000\u01de\b\u0000\u0001"+
		"\u0000\u0003\u0000\u01e1\b\u0000\u0001\u0000\u0003\u0000\u01e4\b\u0000"+
		"\u0001\u0000\u0005\u0000\u01e7\b\u0000\n\u0000\f\u0000\u01ea\t\u0000\u0001"+
		"\u0000\u0005\u0000\u01ed\b\u0000\n\u0000\f\u0000\u01f0\t\u0000\u0001\u0000"+
		"\u0001\u0000\u0001\u0000\u0003\u0000\u01f5\b\u0000\u0003\u0000\u01f7\b"+
		"\u0000\u0001\u0000\u0001\u0000\u0001\u0001\u0001\u0001\u0001\u0001\u0001"+
		"\u0002\u0001\u0002\u0003\u0002\u0200\b\u0002\u0001\u0002\u0003\u0002\u0203"+
		"\b\u0002\u0001\u0002\u0001\u0002\u0001\u0002\u0003\u0002\u0208\b\u0002"+
		"\u0005\u0002\u020a\b\u0002\n\u0002\f\u0002\u020d\t\u0002\u0001\u0003\u0001"+
		"\u0003\u0001\u0003\u0001\u0003\u0001\u0003\u0005\u0003\u0214\b\u0003\n"+
		"\u0003\f\u0003\u0217\t\u0003\u0001\u0004\u0001\u0004\u0001\u0004\u0001"+
		"\u0004\u0001\u0004\u0001\u0004\u0003\u0004\u021f\b\u0004\u0001\u0005\u0001"+
		"\u0005\u0001\u0005\u0001\u0005\u0001\u0005\u0001\u0005\u0001\u0005\u0001"+
		"\u0005\u0005\u0005\u0229\b\u0005\n\u0005\f\u0005\u022c\t\u0005\u0001\u0005"+
		"\u0001\u0005\u0003\u0005\u0230\b\u0005\u0003\u0005\u0232\b\u0005\u0001"+
		"\u0005\u0001\u0005\u0001\u0005\u0001\u0005\u0005\u0005\u0238\b\u0005\n"+
		"\u0005\f\u0005\u023b\t\u0005\u0001\u0005\u0001\u0005\u0001\u0006\u0003"+
		"\u0006\u0240\b\u0006\u0001\u0006\u0001\u0006\u0003\u0006\u0244\b\u0006"+
		"\u0001\u0006\u0001\u0006\u0003\u0006\u0248\b\u0006\u0001\u0006\u0001\u0006"+
		"\u0003\u0006\u024c\b\u0006\u0001\u0007\u0001\u0007\u0001\u0007\u0001\u0007"+
		"\u0004\u0007\u0252\b\u0007\u000b\u0007\f\u0007\u0253\u0001\u0007\u0001"+
		"\u0007\u0001\b\u0001\b\u0003\b\u025a\b\b\u0001\t\u0001\t\u0003\t\u025e"+
		"\b\t\u0001\n\u0001\n\u0001\n\u0003\n\u0263\b\n\u0001\u000b\u0001\u000b"+
		"\u0001\f\u0001\f\u0001\r\u0001\r\u0001\r\u0003\r\u026c\b\r\u0001\u000e"+
		"\u0001\u000e\u0001\u000e\u0001\u000e\u0005\u000e\u0272\b\u000e\n\u000e"+
		"\f\u000e\u0275\t\u000e\u0001\u000e\u0001\u000e\u0001\u000f\u0001\u000f"+
		"\u0001\u000f\u0005\u000f\u027c\b\u000f\n\u000f\f\u000f\u027f\t\u000f\u0001"+
		"\u0010\u0001\u0010\u0001\u0010\u0003\u0010\u0284\b\u0010\u0001\u0010\u0001"+
		"\u0010\u0001\u0010\u0001\u0010\u0003\u0010\u028a\b\u0010\u0001\u0010\u0001"+
		"\u0010\u0001\u0010\u0001\u0010\u0003\u0010\u0290\b\u0010\u0001\u0010\u0003"+
		"\u0010\u0293\b\u0010\u0001\u0010\u0003\u0010\u0296\b\u0010\u0001\u0011"+
		"\u0001\u0011\u0001\u0011\u0003\u0011\u029b\b\u0011\u0001\u0011\u0001\u0011"+
		"\u0001\u0011\u0003\u0011\u02a0\b\u0011\u0001\u0011\u0001\u0011\u0001\u0011"+
		"\u0003\u0011\u02a5\b\u0011\u0001\u0012\u0001\u0012\u0001\u0012\u0001\u0012"+
		"\u0001\u0012\u0001\u0012\u0001\u0012\u0003\u0012\u02ae\b\u0012\u0001\u0012"+
		"\u0001\u0012\u0003\u0012\u02b2\b\u0012\u0003\u0012\u02b4\b\u0012\u0001"+
		"\u0013\u0001\u0013\u0001\u0013\u0003\u0013\u02b9\b\u0013\u0001\u0014\u0001"+
		"\u0014\u0001\u0014\u0001\u0014\u0001\u0014\u0001\u0014\u0001\u0014\u0001"+
		"\u0014\u0001\u0014\u0001\u0014\u0001\u0014\u0001\u0014\u0003\u0014\u02c7"+
		"\b\u0014\u0001\u0015\u0001\u0015\u0001\u0015\u0001\u0015\u0001\u0015\u0001"+
		"\u0015\u0003\u0015\u02cf\b\u0015\u0001\u0016\u0001\u0016\u0001\u0016\u0001"+
		"\u0016\u0001\u0016\u0003\u0016\u02d6\b\u0016\u0001\u0016\u0001\u0016\u0001"+
		"\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001"+
		"\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001"+
		"\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001"+
		"\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0001"+
		"\u0016\u0001\u0016\u0001\u0016\u0001\u0016\u0005\u0016\u02f6\b\u0016\n"+
		"\u0016\f\u0016\u02f9\t\u0016\u0001\u0017\u0001\u0017\u0001\u0017\u0001"+
		"\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0003\u0018\u0303"+
		"\b\u0018\u0003\u0018\u0305\b\u0018\u0001\u0018\u0001\u0018\u0001\u0018"+
		"\u0003\u0018\u030a\b\u0018\u0003\u0018\u030c\b\u0018\u0001\u0018\u0001"+
		"\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0001"+
		"\u0018\u0001\u0018\u0001\u0018\u0003\u0018\u0318\b\u0018\u0001\u0018\u0001"+
		"\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0005"+
		"\u0018\u0321\b\u0018\n\u0018\f\u0018\u0324\t\u0018\u0001\u0018\u0003\u0018"+
		"\u0327\b\u0018\u0003\u0018\u0329\b\u0018\u0001\u0018\u0001\u0018\u0001"+
		"\u0018\u0001\u0018\u0001\u0018\u0001\u0018\u0003\u0018\u0331\b\u0018\u0003"+
		"\u0018\u0333\b\u0018\u0001\u0018\u0005\u0018\u0336\b\u0018\n\u0018\f\u0018"+
		"\u0339\t\u0018\u0001\u0019\u0001\u0019\u0003\u0019\u033d\b\u0019\u0001"+
		"\u0019\u0001\u0019\u0001\u0019\u0001\u001a\u0001\u001a\u0001\u001a\u0001"+
		"\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001"+
		"\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001"+
		"\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001"+
		"\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0001\u001b\u0003"+
		"\u001b\u035d\b\u001b\u0001\u001c\u0001\u001c\u0001\u001c\u0001\u001c\u0001"+
		"\u001c\u0001\u001d\u0001\u001d\u0001\u001d\u0001\u001d\u0001\u001d\u0001"+
		"\u001d\u0001\u001d\u0001\u001d\u0001\u001d\u0005\u001d\u036d\b\u001d\n"+
		"\u001d\f\u001d\u0370\t\u001d\u0001\u001e\u0001\u001e\u0001\u001e\u0001"+
		"\u001e\u0001\u001e\u0003\u001e\u0377\b\u001e\u0001\u001e\u0003\u001e\u037a"+
		"\b\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001"+
		"\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001"+
		"\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0003\u001e\u038b\b\u001e\u0001"+
		"\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0003\u001e\u0391\b\u001e\u0001"+
		"\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001"+
		"\u001e\u0001\u001e\u0005\u001e\u039b\b\u001e\n\u001e\f\u001e\u039e\t\u001e"+
		"\u0001\u001e\u0003\u001e\u03a1\b\u001e\u0001\u001e\u0004\u001e\u03a4\b"+
		"\u001e\u000b\u001e\f\u001e\u03a5\u0001\u001e\u0001\u001e\u0003\u001e\u03aa"+
		"\b\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0003"+
		"\u001e\u03b1\b\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0004"+
		"\u001e\u03b7\b\u001e\u000b\u001e\f\u001e\u03b8\u0001\u001e\u0001\u001e"+
		"\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0003\u001e"+
		"\u03c2\b\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e"+
		"\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e"+
		"\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e"+
		"\u0001\u001e\u0001\u001e\u0003\u001e\u03d7\b\u001e\u0001\u001e\u0001\u001e"+
		"\u0001\u001e\u0003\u001e\u03dc\b\u001e\u0001\u001e\u0003\u001e\u03df\b"+
		"\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001"+
		"\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0001\u001e\u0005"+
		"\u001e\u03ec\b\u001e\n\u001e\f\u001e\u03ef\t\u001e\u0001\u001e\u0003\u001e"+
		"\u03f2\b\u001e\u0003\u001e\u03f4\b\u001e\u0001\u001e\u0003\u001e\u03f7"+
		"\b\u001e\u0001\u001f\u0001\u001f\u0001\u001f\u0003\u001f\u03fc\b\u001f"+
		"\u0001\u001f\u0001\u001f\u0001\u001f\u0001\u001f\u0001\u001f\u0003\u001f"+
		"\u0403\b\u001f\u0001 \u0001 \u0001 \u0001 \u0003 \u0409\b \u0001!\u0001"+
		"!\u0001!\u0001\"\u0003\"\u040f\b\"\u0001\"\u0001\"\u0001\"\u0001\"\u0001"+
		"\"\u0003\"\u0416\b\"\u0001\"\u0003\"\u0419\b\"\u0001#\u0003#\u041c\b#"+
		"\u0001#\u0001#\u0001#\u0001#\u0005#\u0422\b#\n#\f#\u0425\t#\u0001#\u0001"+
		"#\u0001$\u0001$\u0001$\u0003$\u042c\b$\u0001$\u0001$\u0001%\u0001%\u0001"+
		"&\u0001&\u0001&\u0005&\u0435\b&\n&\f&\u0438\t&\u0001\'\u0001\'\u0003\'"+
		"\u043c\b\'\u0001(\u0001(\u0001(\u0003(\u0441\b(\u0003(\u0443\b(\u0001"+
		"(\u0001(\u0001)\u0001)\u0001)\u0005)\u044a\b)\n)\f)\u044d\t)\u0001*\u0001"+
		"*\u0001*\u0001*\u0001*\u0003*\u0454\b*\u0001*\u0001*\u0001*\u0001+\u0001"+
		"+\u0003+\u045b\b+\u0001,\u0001,\u0001,\u0001,\u0005,\u0461\b,\n,\f,\u0464"+
		"\t,\u0001,\u0003,\u0467\b,\u0001,\u0001,\u0001-\u0001-\u0001-\u0001-\u0001"+
		"-\u0003-\u0470\b-\u0001.\u0001.\u0001.\u0003.\u0475\b.\u0003.\u0477\b"+
		".\u0001.\u0001.\u0001/\u0001/\u0001/\u0005/\u047e\b/\n/\f/\u0481\t/\u0001"+
		"0\u00010\u00010\u00010\u00010\u00030\u0488\b0\u00011\u00011\u00011\u0003"+
		"1\u048d\b1\u00011\u00011\u00011\u00051\u0492\b1\n1\f1\u0495\t1\u00011"+
		"\u00011\u00011\u00011\u00011\u00031\u049c\b1\u00051\u049e\b1\n1\f1\u04a1"+
		"\t1\u00012\u00012\u00052\u04a5\b2\n2\f2\u04a8\t2\u00012\u00012\u00013"+
		"\u00033\u04ad\b3\u00013\u00053\u04b0\b3\n3\f3\u04b3\t3\u00013\u00013\u0001"+
		"3\u00013\u00014\u00034\u04ba\b4\u00014\u00014\u00014\u00034\u04bf\b4\u0001"+
		"4\u00014\u00014\u00014\u00014\u00034\u04c6\b4\u00014\u00014\u00014\u0001"+
		"4\u00014\u00034\u04cd\b4\u00015\u00015\u00035\u04d1\b5\u00015\u00015\u0001"+
		"5\u00015\u00035\u04d7\b5\u00016\u00016\u00016\u00056\u04dc\b6\n6\f6\u04df"+
		"\t6\u00017\u00037\u04e2\b7\u00017\u00037\u04e5\b7\u00017\u00017\u0001"+
		"7\u00017\u00037\u04eb\b7\u00017\u00037\u04ee\b7\u00017\u00017\u00017\u0001"+
		"7\u00037\u04f4\b7\u00018\u00018\u00018\u00058\u04f9\b8\n8\f8\u04fc\t8"+
		"\u00019\u00039\u04ff\b9\u00019\u00039\u0502\b9\u00019\u00019\u0001:\u0001"+
		":\u0001:\u0001:\u0003:\u050a\b:\u0001;\u0001;\u0001;\u0001<\u0001<\u0003"+
		"<\u0511\b<\u0001<\u0001<\u0001<\u0001<\u0001=\u0005=\u0518\b=\n=\f=\u051b"+
		"\t=\u0001=\u0001=\u0003=\u051f\b=\u0001>\u0001>\u0001>\u0001>\u0001>\u0003"+
		">\u0526\b>\u0001?\u0001?\u0001?\u0001?\u0001?\u0001@\u0001@\u0001@\u0001"+
		"A\u0001A\u0003A\u0532\bA\u0001A\u0001A\u0001A\u0001A\u0001A\u0001A\u0001"+
		"A\u0001A\u0001A\u0003A\u053d\bA\u0001B\u0001B\u0001B\u0001B\u0005B\u0543"+
		"\bB\nB\fB\u0546\tB\u0001C\u0001C\u0003C\u054a\bC\u0001D\u0001D\u0001D"+
		"\u0001D\u0001D\u0001D\u0001D\u0003D\u0553\bD\u0001E\u0001E\u0001E\u0001"+
		"E\u0001F\u0001F\u0001F\u0001F\u0003F\u055d\bF\u0001G\u0001G\u0001G\u0001"+
		"G\u0001G\u0001G\u0001G\u0003G\u0566\bG\u0001H\u0001H\u0001H\u0001I\u0003"+
		"I\u056c\bI\u0001I\u0003I\u056f\bI\u0001I\u0001I\u0001I\u0003I\u0574\b"+
		"I\u0001I\u0001I\u0003I\u0578\bI\u0001I\u0001I\u0003I\u057c\bI\u0001J\u0004"+
		"J\u057f\bJ\u000bJ\fJ\u0580\u0001K\u0001K\u0001K\u0001K\u0001K\u0001K\u0003"+
		"K\u0589\bK\u0001L\u0001L\u0001L\u0001L\u0001M\u0001M\u0003M\u0591\bM\u0001"+
		"N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001"+
		"N\u0001N\u0003N\u059f\bN\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0005"+
		"N\u05a7\bN\nN\fN\u05aa\tN\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001"+
		"N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001"+
		"N\u0001N\u0001N\u0003N\u05bf\bN\u0001N\u0001N\u0003N\u05c3\bN\u0001N\u0001"+
		"N\u0003N\u05c7\bN\u0001N\u0001N\u0001N\u0003N\u05cc\bN\u0001N\u0001N\u0001"+
		"N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0003N\u05d7\bN\u0001N\u0001"+
		"N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0003N\u05e3"+
		"\bN\u0001N\u0001N\u0001N\u0003N\u05e8\bN\u0001N\u0001N\u0001N\u0001N\u0001"+
		"N\u0001N\u0003N\u05f0\bN\u0001N\u0001N\u0001N\u0003N\u05f5\bN\u0001N\u0003"+
		"N\u05f8\bN\u0001N\u0001N\u0001N\u0003N\u05fd\bN\u0001N\u0001N\u0001N\u0001"+
		"N\u0001N\u0003N\u0604\bN\u0001N\u0003N\u0607\bN\u0001N\u0001N\u0001N\u0001"+
		"N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0003N\u0614\bN\u0001"+
		"N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0003"+
		"N\u0620\bN\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001N\u0001"+
		"N\u0001N\u0003N\u062c\bN\u0001O\u0001O\u0001O\u0001O\u0004O\u0632\bO\u000b"+
		"O\fO\u0633\u0003O\u0636\bO\u0001P\u0001P\u0003P\u063a\bP\u0001P\u0001"+
		"P\u0003P\u063e\bP\u0001P\u0001P\u0001P\u0001Q\u0001Q\u0001Q\u0001Q\u0003"+
		"Q\u0647\bQ\u0001R\u0001R\u0003R\u064b\bR\u0001R\u0001R\u0001S\u0003S\u0650"+
		"\bS\u0001S\u0003S\u0653\bS\u0001S\u0003S\u0656\bS\u0001S\u0001S\u0003"+
		"S\u065a\bS\u0003S\u065c\bS\u0001S\u0001S\u0001S\u0001S\u0001S\u0001S\u0005"+
		"S\u0664\bS\nS\fS\u0667\tS\u0001S\u0001S\u0001S\u0001S\u0003S\u066d\bS"+
		"\u0001T\u0001T\u0001T\u0003T\u0672\bT\u0001U\u0001U\u0001U\u0003U\u0677"+
		"\bU\u0001U\u0003U\u067a\bU\u0001V\u0001V\u0003V\u067e\bV\u0001W\u0001"+
		"W\u0001W\u0001W\u0001X\u0001X\u0003X\u0686\bX\u0001Y\u0004Y\u0689\bY\u000b"+
		"Y\fY\u068a\u0001Y\u0001Y\u0001Z\u0001Z\u0001Z\u0003Z\u0692\bZ\u0001Z\u0001"+
		"Z\u0001Z\u0001Z\u0003Z\u0698\bZ\u0001[\u0001[\u0001[\u0001\\\u0001\\\u0001"+
		"\\\u0005\\\u06a0\b\\\n\\\f\\\u06a3\t\\\u0001]\u0001]\u0001]\u0005]\u06a8"+
		"\b]\n]\f]\u06ab\t]\u0001^\u0001^\u0001^\u0001^\u0001^\u0001^\u0003^\u06b3"+
		"\b^\u0001_\u0001_\u0001_\u0005_\u06b8\b_\n_\f_\u06bb\t_\u0001`\u0001`"+
		"\u0001`\u0005`\u06c0\b`\n`\f`\u06c3\t`\u0001a\u0001a\u0001a\u0001a\u0001"+
		"a\u0001a\u0003a\u06cb\ba\u0001b\u0001b\u0001b\u0001b\u0001b\u0001b\u0001"+
		"b\u0001b\u0001b\u0003b\u06d6\bb\u0001b\u0003b\u06d9\bb\u0001b\u0001b\u0001"+
		"b\u0003b\u06de\bb\u0001b\u0001b\u0001b\u0001b\u0005b\u06e4\bb\nb\fb\u06e7"+
		"\tb\u0001b\u0003b\u06ea\bb\u0003b\u06ec\bb\u0001b\u0001b\u0003b\u06f0"+
		"\bb\u0001b\u0001b\u0003b\u06f4\bb\u0001c\u0001c\u0003c\u06f8\bc\u0001"+
		"c\u0003c\u06fb\bc\u0001d\u0001d\u0001d\u0001d\u0005d\u0701\bd\nd\fd\u0704"+
		"\td\u0003d\u0706\bd\u0001d\u0001d\u0001e\u0001e\u0001e\u0001e\u0005e\u070e"+
		"\be\ne\fe\u0711\te\u0001e\u0003e\u0714\be\u0003e\u0716\be\u0001e\u0001"+
		"e\u0001f\u0001f\u0001f\u0005f\u071d\bf\nf\ff\u0720\tf\u0001f\u0001f\u0003"+
		"f\u0724\bf\u0001f\u0001f\u0001g\u0001g\u0003g\u072a\bg\u0001g\u0003g\u072d"+
		"\bg\u0001h\u0001h\u0001h\u0001h\u0003h\u0733\bh\u0001i\u0001i\u0003i\u0737"+
		"\bi\u0001j\u0001j\u0001j\u0001j\u0004j\u073d\bj\u000bj\fj\u073e\u0001"+
		"j\u0001j\u0001k\u0001k\u0001l\u0004l\u0746\bl\u000bl\fl\u0747\u0001m\u0001"+
		"m\u0001m\u0001m\u0005m\u074e\bm\nm\fm\u0751\tm\u0003m\u0753\bm\u0001n"+
		"\u0001n\u0001n\u0005n\u0758\bn\nn\fn\u075b\tn\u0001o\u0001o\u0005o\u075f"+
		"\bo\no\fo\u0762\to\u0001o\u0003o\u0765\bo\u0001o\u0003o\u0768\bo\u0001"+
		"p\u0001p\u0001p\u0001p\u0003p\u076e\bp\u0001p\u0001p\u0003p\u0772\bp\u0001"+
		"p\u0001p\u0001q\u0001q\u0003q\u0778\bq\u0001q\u0001q\u0001r\u0001r\u0001"+
		"r\u0001r\u0001r\u0001s\u0001s\u0001s\u0001t\u0001t\u0003t\u0786\bt\u0001"+
		"u\u0001u\u0001u\u0001u\u0003u\u078c\bu\u0001v\u0001v\u0001v\u0001v\u0003"+
		"v\u0792\bv\u0001v\u0003v\u0795\bv\u0001v\u0003v\u0798\bv\u0001w\u0001"+
		"w\u0001w\u0005w\u079d\bw\nw\fw\u07a0\tw\u0001x\u0001x\u0003x\u07a4\bx"+
		"\u0001x\u0003x\u07a7\bx\u0001x\u0003x\u07aa\bx\u0001x\u0001x\u0001y\u0004"+
		"y\u07af\by\u000by\fy\u07b0\u0001z\u0001z\u0001z\u0001z\u0001z\u0001{\u0004"+
		"{\u07b9\b{\u000b{\f{\u07ba\u0001|\u0003|\u07be\b|\u0001|\u0001|\u0003"+
		"|\u07c2\b|\u0001|\u0001|\u0001|\u0001|\u0001|\u0001|\u0003|\u07ca\b|\u0001"+
		"|\u0001|\u0001|\u0001|\u0001|\u0003|\u07d1\b|\u0001|\u0001|\u0001|\u0003"+
		"|\u07d6\b|\u0001|\u0001|\u0001|\u0003|\u07db\b|\u0001}\u0004}\u07de\b"+
		"}\u000b}\f}\u07df\u0001~\u0001~\u0003~\u07e4\b~\u0001\u007f\u0003\u007f"+
		"\u07e7\b\u007f\u0001\u007f\u0003\u007f\u07ea\b\u007f\u0001\u007f\u0001"+
		"\u007f\u0001\u007f\u0001\u007f\u0001\u007f\u0001\u007f\u0001\u007f\u0003"+
		"\u007f\u07f3\b\u007f\u0001\u0080\u0001\u0080\u0001\u0080\u0001\u0080\u0003"+
		"\u0080\u07f9\b\u0080\u0001\u0081\u0001\u0081\u0001\u0081\u0001\u0081\u0005"+
		"\u0081\u07ff\b\u0081\n\u0081\f\u0081\u0802\t\u0081\u0001\u0081\u0001\u0081"+
		"\u0001\u0082\u0003\u0082\u0807\b\u0082\u0001\u0082\u0001\u0082\u0001\u0083"+
		"\u0001\u0083\u0001\u0083\u0003\u0083\u080e\b\u0083\u0001\u0083\u0001\u0083"+
		"\u0005\u0083\u0812\b\u0083\n\u0083\f\u0083\u0815\t\u0083\u0001\u0084\u0001"+
		"\u0084\u0003\u0084\u0819\b\u0084\u0001\u0084\u0001\u0084\u0001\u0085\u0001"+
		"\u0085\u0001\u0085\u0005\u0085\u0820\b\u0085\n\u0085\f\u0085\u0823\t\u0085"+
		"\u0001\u0086\u0004\u0086\u0826\b\u0086\u000b\u0086\f\u0086\u0827\u0001"+
		"\u0087\u0001\u0087\u0001\u0087\u0001\u0087\u0001\u0087\u0001\u0088\u0001"+
		"\u0088\u0001\u0088\u0005\u0088\u0832\b\u0088\n\u0088\f\u0088\u0835\t\u0088"+
		"\u0001\u0089\u0001\u0089\u0003\u0089\u0839\b\u0089\u0001\u0089\u0001\u0089"+
		"\u0001\u0089\u0001\u0089\u0001\u0089\u0001\u0089\u0001\u0089\u0003\u0089"+
		"\u0842\b\u0089\u0001\u008a\u0001\u008a\u0001\u008a\u0003\u008a\u0847\b"+
		"\u008a\u0001\u008a\u0001\u008a\u0003\u008a\u084b\b\u008a\u0001\u008b\u0001"+
		"\u008b\u0001\u008b\u0005\u008b\u0850\b\u008b\n\u008b\f\u008b\u0853\t\u008b"+
		"\u0001\u008c\u0001\u008c\u0001\u008c\u0001\u008c\u0001\u008d\u0001\u008d"+
		"\u0003\u008d\u085b\b\u008d\u0001\u008d\u0001\u008d\u0001\u008e\u0004\u008e"+
		"\u0860\b\u008e\u000b\u008e\f\u008e\u0861\u0001\u008f\u0003\u008f\u0865"+
		"\b\u008f\u0001\u008f\u0003\u008f\u0868\b\u008f\u0001\u008f\u0001\u008f"+
		"\u0003\u008f\u086c\b\u008f\u0001\u0090\u0004\u0090\u086f\b\u0090\u000b"+
		"\u0090\f\u0090\u0870\u0001\u0091\u0001\u0091\u0001\u0092\u0001\u0092\u0001"+
		"\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0001"+
		"\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0001"+
		"\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0003\u0092\u0887\b\u0092\u0001"+
		"\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0001\u0092\u0003"+
		"\u0092\u088f\b\u0092\u0001\u0093\u0001\u0093\u0003\u0093\u0893\b\u0093"+
		"\u0003\u0093\u0895\b\u0093\u0001\u0093\u0001\u0093\u0001\u0093\u0001\u0093"+
		"\u0001\u0093\u0001\u0093\u0001\u0093\u0001\u0093\u0001\u0093\u0001\u0093"+
		"\u0001\u0093\u0003\u0093\u08a2\b\u0093\u0001\u0093\u0001\u0093\u0003\u0093"+
		"\u08a6\b\u0093\u0001\u0094\u0001\u0094\u0001\u0094\u0005\u0094\u08ab\b"+
		"\u0094\n\u0094\f\u0094\u08ae\t\u0094\u0001\u0095\u0001\u0095\u0001\u0095"+
		"\u0001\u0095\u0001\u0096\u0001\u0096\u0001\u0096\u0005\u0096\u08b7\b\u0096"+
		"\n\u0096\f\u0096\u08ba\t\u0096\u0001\u0097\u0001\u0097\u0001\u0097\u0003"+
		"\u0097\u08bf\b\u0097\u0001\u0098\u0001\u0098\u0003\u0098\u08c3\b\u0098"+
		"\u0001\u0099\u0001\u0099\u0003\u0099\u08c7\b\u0099\u0001\u009a\u0001\u009a"+
		"\u0001\u009b\u0001\u009b\u0003\u009b\u08cd\b\u009b\u0001\u009c\u0001\u009c"+
		"\u0001\u009c\u0001\u009c\u0003\u009c\u08d3\b\u009c\u0003\u009c\u08d5\b"+
		"\u009c\u0001\u009d\u0001\u009d\u0001\u009d\u0005\u009d\u08da\b\u009d\n"+
		"\u009d\f\u009d\u08dd\t\u009d\u0001\u009e\u0003\u009e\u08e0\b\u009e\u0001"+
		"\u009e\u0003\u009e\u08e3\b\u009e\u0001\u009e\u0001\u009e\u0003\u009e\u08e7"+
		"\b\u009e\u0001\u009f\u0004\u009f\u08ea\b\u009f\u000b\u009f\f\u009f\u08eb"+
		"\u0001\u00a0\u0003\u00a0\u08ef\b\u00a0\u0001\u00a0\u0003\u00a0\u08f2\b"+
		"\u00a0\u0001\u00a0\u0001\u00a0\u0001\u00a0\u0001\u00a0\u0001\u00a1\u0003"+
		"\u00a1\u08f9\b\u00a1\u0001\u00a1\u0003\u00a1\u08fc\b\u00a1\u0001\u00a1"+
		"\u0001\u00a1\u0001\u00a1\u0003\u00a1\u0901\b\u00a1\u0001\u00a1\u0001\u00a1"+
		"\u0001\u00a1\u0003\u00a1\u0906\b\u00a1\u0003\u00a1\u0908\b\u00a1\u0001"+
		"\u00a2\u0003\u00a2\u090b\b\u00a2\u0001\u00a2\u0003\u00a2\u090e\b\u00a2"+
		"\u0001\u00a2\u0001\u00a2\u0001\u00a2\u0001\u00a3\u0003\u00a3\u0914\b\u00a3"+
		"\u0001\u00a3\u0003\u00a3\u0917\b\u00a3\u0001\u00a3\u0001\u00a3\u0001\u00a3"+
		"\u0001\u00a4\u0001\u00a4\u0001\u00a4\u0001\u00a4\u0001\u00a4\u0001\u00a4"+
		"\u0001\u00a4\u0001\u00a4\u0001\u00a4\u0001\u00a4\u0001\u00a4\u0001\u00a4"+
		"\u0003\u00a4\u0928\b\u00a4\u0001\u00a5\u0001\u00a5\u0001\u00a5\u0001\u00a5"+
		"\u0001\u00a5\u0001\u00a5\u0003\u00a5\u0930\b\u00a5\u0001\u00a6\u0003\u00a6"+
		"\u0933\b\u00a6\u0001\u00a6\u0001\u00a6\u0001\u00a6\u0001\u00a6\u0001\u00a6"+
		"\u0001\u00a6\u0001\u00a6\u0001\u00a6\u0003\u00a6\u093d\b\u00a6\u0001\u00a7"+
		"\u0001\u00a7\u0001\u00a7\u0001\u00a7\u0001\u00a7\u0003\u00a7\u0944\b\u00a7"+
		"\u0001\u00a8\u0003\u00a8\u0947\b\u00a8\u0001\u00a8\u0001\u00a8\u0001\u00a8"+
		"\u0001\u00a9\u0003\u00a9\u094d\b\u00a9\u0001\u00a9\u0001\u00a9\u0001\u00a9"+
		"\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa"+
		"\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa"+
		"\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa"+
		"\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa"+
		"\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa"+
		"\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0001\u00aa\u0003\u00aa\u0974\b\u00aa"+
		"\u0001\u00ab\u0001\u00ab\u0001\u00ab\u0001\u00ab\u0003\u00ab\u097a\b\u00ab"+
		"\u0001\u00ab\u0001\u00ab\u0003\u00ab\u097e\b\u00ab\u0001\u00ab\u0001\u00ab"+
		"\u0001\u00ab\u0001\u00ab\u0001\u00ab\u0001\u00ac\u0001\u00ac\u0001\u00ac"+
		"\u0001\u00ac\u0003\u00ac\u0989\b\u00ac\u0001\u00ac\u0001\u00ac\u0001\u00ad"+
		"\u0001\u00ad\u0001\u00ad\u0001\u00ad\u0001\u00ad\u0001\u00ad\u0003\u00ad"+
		"\u0993\b\u00ad\u0001\u00ae\u0001\u00ae\u0001\u00ae\u0001\u00af\u0001\u00af"+
		"\u0005\u00af\u099a\b\u00af\n\u00af\f\u00af\u099d\t\u00af\u0001\u00af\u0001"+
		"\u00af\u0001\u00b0\u0003\u00b0\u09a2\b\u00b0\u0001\u00b0\u0003\u00b0\u09a5"+
		"\b\u00b0\u0001\u00b0\u0001\u00b0\u0001\u00b0\u0001\u00b0\u0004\u00b0\u09ab"+
		"\b\u00b0\u000b\u00b0\f\u00b0\u09ac\u0001\u00b0\u0001\u00b0\u0003\u00b0"+
		"\u09b1\b\u00b0\u0001\u00b1\u0001\u00b1\u0005\u00b1\u09b5\b\u00b1\n\u00b1"+
		"\f\u00b1\u09b8\t\u00b1\u0001\u00b1\u0004\u00b1\u09bb\b\u00b1\u000b\u00b1"+
		"\f\u00b1\u09bc\u0001\u00b2\u0001\u00b2\u0005\u00b2\u09c1\b\u00b2\n\u00b2"+
		"\f\u00b2\u09c4\t\u00b2\u0001\u00b2\u0001\u00b2\u0001\u00b3\u0001\u00b3"+
		"\u0001\u00b3\u0001\u00b3\u0005\u00b3\u09cc\b\u00b3\n\u00b3\f\u00b3\u09cf"+
		"\t\u00b3\u0001\u00b3\u0003\u00b3\u09d2\b\u00b3\u0003\u00b3\u09d4\b\u00b3"+
		"\u0001\u00b3\u0001\u00b3\u0001\u00b4\u0001\u00b4\u0001\u00b4\u0001\u00b4"+
		"\u0005\u00b4\u09dc\b\u00b4\n\u00b4\f\u00b4\u09df\t\u00b4\u0001\u00b4\u0001"+
		"\u00b4\u0001\u00b5\u0003\u00b5\u09e4\b\u00b5\u0001\u00b5\u0003\u00b5\u09e7"+
		"\b\u00b5\u0001\u00b5\u0001\u00b5\u0001\u00b6\u0001\u00b6\u0001\u00b7\u0001"+
		"\u00b7\u0001\u00b7\u0001\u00b8\u0001\u00b8\u0005\u00b8\u09f2\b\u00b8\n"+
		"\u00b8\f\u00b8\u09f5\t\u00b8\u0001\u00b8\u0001\u00b8\u0001\u00b9\u0003"+
		"\u00b9\u09fa\b\u00b9\u0001\u00b9\u0003\u00b9\u09fd\b\u00b9\u0001\u00b9"+
		"\u0003\u00b9\u0a00\b\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9"+
		"\u0001\u00b9\u0003\u00b9\u0a07\b\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9"+
		"\u0003\u00b9\u0a0c\b\u00b9\u0001\u00b9\u0001\u00b9\u0003\u00b9\u0a10\b"+
		"\u00b9\u0001\u00b9\u0001\u00b9\u0003\u00b9\u0a14\b\u00b9\u0001\u00b9\u0001"+
		"\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0001"+
		"\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0001"+
		"\u00b9\u0001\u00b9\u0003\u00b9\u0a25\b\u00b9\u0001\u00b9\u0003\u00b9\u0a28"+
		"\b\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0003\u00b9\u0a2d\b\u00b9"+
		"\u0001\u00b9\u0001\u00b9\u0003\u00b9\u0a31\b\u00b9\u0001\u00b9\u0001\u00b9"+
		"\u0003\u00b9\u0a35\b\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0001\u00b9"+
		"\u0001\u00b9\u0001\u00b9\u0001\u00b9\u0003\u00b9\u0a3e\b\u00b9\u0001\u00ba"+
		"\u0003\u00ba\u0a41\b\u00ba\u0001\u00ba\u0001\u00ba\u0001\u00ba\u0003\u00ba"+
		"\u0a46\b\u00ba\u0001\u00ba\u0001\u00ba\u0003\u00ba\u0a4a\b\u00ba\u0001"+
		"\u00ba\u0001\u00ba\u0001\u00ba\u0003\u00ba\u0a4f\b\u00ba\u0001\u00ba\u0001"+
		"\u00ba\u0003\u00ba\u0a53\b\u00ba\u0003\u00ba\u0a55\b\u00ba\u0001\u00bb"+
		"\u0001\u00bb\u0001\u00bb\u0001\u00bc\u0001\u00bc\u0001\u00bc\u0001\u00bc"+
		"\u0005\u00bc\u0a5e\b\u00bc\n\u00bc\f\u00bc\u0a61\t\u00bc\u0001\u00bc\u0003"+
		"\u00bc\u0a64\b\u00bc\u0003\u00bc\u0a66\b\u00bc\u0001\u00bc\u0001\u00bc"+
		"\u0001\u00bd\u0003\u00bd\u0a6b\b\u00bd\u0001\u00bd\u0001\u00bd\u0001\u00bd"+
		"\u0003\u00bd\u0a70\b\u00bd\u0001\u00be\u0001\u00be\u0001\u00be\u0001\u00be"+
		"\u0001\u00be\u0003\u00be\u0a77\b\u00be\u0001\u00be\u0001\u00be\u0001\u00bf"+
		"\u0001\u00bf\u0003\u00bf\u0a7d\b\u00bf\u0001\u00c0\u0004\u00c0\u0a80\b"+
		"\u00c0\u000b\u00c0\f\u00c0\u0a81\u0001\u00c1\u0001\u00c1\u0001\u00c1\u0001"+
		"\u00c1\u0001\u00c1\u0003\u00c1\u0a89\b\u00c1\u0001\u00c1\u0001\u00c1\u0003"+
		"\u00c1\u0a8d\b\u00c1\u0001\u00c1\u0001\u00c1\u0001\u00c2\u0001\u00c2\u0003"+
		"\u00c2\u0a93\b\u00c2\u0001\u00c3\u0001\u00c3\u0001\u00c3\u0005\u00c3\u0a98"+
		"\b\u00c3\n\u00c3\f\u00c3\u0a9b\t\u00c3\u0001\u00c4\u0001\u00c4\u0001\u00c4"+
		"\u0001\u00c4\u0001\u00c4\u0005\u00c4\u0aa2\b\u00c4\n\u00c4\f\u00c4\u0aa5"+
		"\t\u00c4\u0003\u00c4\u0aa7\b\u00c4\u0001\u00c4\u0003\u00c4\u0aaa\b\u00c4"+
		"\u0001\u00c5\u0001\u00c5\u0001\u00c5\u0003\u00c5\u0aaf\b\u00c5\u0001\u00c5"+
		"\u0001\u00c5\u0001\u00c6\u0001\u00c6\u0003\u00c6\u0ab5\b\u00c6\u0001\u00c6"+
		"\u0001\u00c6\u0005\u00c6\u0ab9\b\u00c6\n\u00c6\f\u00c6\u0abc\t\u00c6\u0001"+
		"\u00c6\u0001\u00c6\u0001\u00c6\u0001\u00c6\u0003\u00c6\u0ac2\b\u00c6\u0001"+
		"\u00c7\u0001\u00c7\u0001\u00c7\u0005\u00c7\u0ac7\b\u00c7\n\u00c7\f\u00c7"+
		"\u0aca\t\u00c7\u0001\u00c8\u0001\u00c8\u0001\u00c8\u0001\u00c8\u0001\u00c9"+
		"\u0001\u00c9\u0001\u00ca\u0001\u00ca\u0001\u00ca\u0001\u00ca\u0001\u00ca"+
		"\u0001\u00cb\u0001\u00cb\u0001\u00cb\u0001\u00cb\u0001\u00cb\u0001\u00cb"+
		"\u0001\u00cb\u0001\u00cb\u0003\u00cb\u0adf\b\u00cb\u0001\u00cb\u0001\u00cb"+
		"\u0003\u00cb\u0ae3\b\u00cb\u0001\u00cb\u0001\u00cb\u0001\u00cb\u0001\u00cb"+
		"\u0001\u00cb\u0005\u00cb\u0aea\b\u00cb\n\u00cb\f\u00cb\u0aed\t\u00cb\u0001"+
		"\u00cb\u0003\u00cb\u0af0\b\u00cb\u0003\u00cb\u0af2\b\u00cb\u0001\u00cb"+
		"\u0003\u00cb\u0af5\b\u00cb\u0001\u00cc\u0001\u00cc\u0001\u00cc\u0001\u00cc"+
		"\u0001\u00cd\u0001\u00cd\u0001\u00cd\u0001\u00cd\u0001\u00ce\u0001\u00ce"+
		"\u0001\u00ce\u0001\u00ce\u0001\u00cf\u0001\u00cf\u0001\u00cf\u0001\u00cf"+
		"\u0001\u00cf\u0001\u00d0\u0001\u00d0\u0001\u00d0\u0001\u00d0\u0001\u00d0"+
		"\u0001\u00d1\u0001\u00d1\u0001\u00d1\u0001\u00d1\u0001\u00d1\u0001\u00d1"+
		"\u0001\u00d1\u0001\u00d1\u0003\u00d1\u0b15\b\u00d1\u0001\u00d2\u0001\u00d2"+
		"\u0001\u00d3\u0001\u00d3\u0001\u00d3\u0001\u00d3\u0003\u00d3\u0b1d\b\u00d3"+
		"\u0001\u00d4\u0001\u00d4\u0001\u00d4\u0005\u00d4\u0b22\b\u00d4\n\u00d4"+
		"\f\u00d4\u0b25\t\u00d4\u0001\u00d4\u0001\u00d4\u0001\u00d5\u0001\u00d5"+
		"\u0001\u00d5\u0001\u00d5\u0003\u00d5\u0b2d\b\u00d5\u0001\u00d5\u0001\u00d5"+
		"\u0003\u00d5\u0b31\b\u00d5\u0003\u00d5\u0b33\b\u00d5\u0001\u00d5\u0001"+
		"\u00d5\u0001\u00d6\u0001\u00d6\u0001\u00d7\u0001\u00d7\u0001\u00d7\u0003"+
		"\u00d7\u0b3c\b\u00d7\u0001\u00d7\u0003\u00d7\u0b3f\b\u00d7\u0001\u00d7"+
		"\u0003\u00d7\u0b42\b\u00d7\u0001\u00d7\u0003\u00d7\u0b45\b\u00d7\u0001"+
		"\u00d7\u0001\u00d7\u0003\u00d7\u0b49\b\u00d7\u0001\u00d7\u0003\u00d7\u0b4c"+
		"\b\u00d7\u0001\u00d8\u0001\u00d8\u0001\u00d8\u0003\u00d8\u0b51\b\u00d8"+
		"\u0001\u00d8\u0001\u00d8\u0001\u00d8\u0001\u00d8\u0005\u00d8\u0b57\b\u00d8"+
		"\n\u00d8\f\u00d8\u0b5a\t\u00d8\u0001\u00d8\u0001\u00d8\u0003\u00d8\u0b5e"+
		"\b\u00d8\u0001\u00d8\u0003\u00d8\u0b61\b\u00d8\u0001\u00d8\u0001\u00d8"+
		"\u0003\u00d8\u0b65\b\u00d8\u0001\u00d8\u0003\u00d8\u0b68\b\u00d8\u0001"+
		"\u00d9\u0001\u00d9\u0003\u00d9\u0b6c\b\u00d9\u0001\u00d9\u0001\u00d9\u0003"+
		"\u00d9\u0b70\b\u00d9\u0001\u00d9\u0003\u00d9\u0b73\b\u00d9\u0001\u00d9"+
		"\u0003\u00d9\u0b76\b\u00d9\u0001\u00d9\u0003\u00d9\u0b79\b\u00d9\u0001"+
		"\u00d9\u0001\u00d9\u0003\u00d9\u0b7d\b\u00d9\u0001\u00d9\u0003\u00d9\u0b80"+
		"\b\u00d9\u0001\u00da\u0001\u00da\u0003\u00da\u0b84\b\u00da\u0001\u00da"+
		"\u0001\u00da\u0001\u00db\u0001\u00db\u0003\u00db\u0b8a\b\u00db\u0001\u00db"+
		"\u0001\u00db\u0003\u00db\u0b8e\b\u00db\u0001\u00db\u0003\u00db\u0b91\b"+
		"\u00db\u0001\u00db\u0001\u00db\u0003\u00db\u0b95\b\u00db\u0001\u00db\u0001"+
		"\u00db\u0003\u00db\u0b99\b\u00db\u0001\u00db\u0001\u00db\u0001\u00dc\u0001"+
		"\u00dc\u0003\u00dc\u0b9f\b\u00dc\u0001\u00dc\u0003\u00dc\u0ba2\b\u00dc"+
		"\u0003\u00dc\u0ba4\b\u00dc\u0001\u00dc\u0001\u00dc\u0001\u00dc\u0003\u00dc"+
		"\u0ba9\b\u00dc\u0001\u00dc\u0003\u00dc\u0bac\b\u00dc\u0001\u00dc\u0003"+
		"\u00dc\u0baf\b\u00dc\u0001\u00dc\u0003\u00dc\u0bb2\b\u00dc\u0001\u00dc"+
		"\u0001\u00dc\u0003\u00dc\u0bb6\b\u00dc\u0001\u00dc\u0003\u00dc\u0bb9\b"+
		"\u00dc\u0001\u00dd\u0001\u00dd\u0001\u00dd\u0003\u00dd\u0bbe\b\u00dd\u0001"+
		"\u00dd\u0003\u00dd\u0bc1\b\u00dd\u0001\u00dd\u0003\u00dd\u0bc4\b\u00dd"+
		"\u0001\u00dd\u0001\u00dd\u0003\u00dd\u0bc8\b\u00dd\u0001\u00dd\u0003\u00dd"+
		"\u0bcb\b\u00dd\u0001\u00de\u0001\u00de\u0001\u00de\u0003\u00de\u0bd0\b"+
		"\u00de\u0001\u00de\u0001\u00de\u0003\u00de\u0bd4\b\u00de\u0001\u00df\u0001"+
		"\u00df\u0001\u00df\u0001\u00df\u0003\u00df\u0bda\b\u00df\u0001\u00df\u0001"+
		"\u00df\u0003\u00df\u0bde\b\u00df\u0001\u00df\u0001\u00df\u0003\u00df\u0be2"+
		"\b\u00df\u0001\u00df\u0001\u00df\u0001\u00e0\u0001\u00e0\u0001\u00e0\u0001"+
		"\u00e0\u0001\u00e0\u0001\u00e0\u0001\u00e0\u0001\u00e0\u0001\u00e0\u0001"+
		"\u00e0\u0003\u00e0\u0bf0\b\u00e0\u0001\u00e1\u0001\u00e1\u0001\u00e1\u0001"+
		"\u00e2\u0001\u00e2\u0001\u00e2\u0001\u00e2\u0001\u00e2\u0001\u00e2\u0001"+
		"\u00e2\u0001\u00e2\u0003\u00e2\u0bfd\b\u00e2\u0001\u00e2\u0001\u00e2\u0001"+
		"\u00e2\u0001\u00e2\u0003\u00e2\u0c03\b\u00e2\u0001\u00e3\u0001\u00e3\u0001"+
		"\u00e3\u0001\u00e3\u0001\u00e3\u0001\u00e4\u0001\u00e4\u0001\u00e4\u0001"+
		"\u00e4\u0001\u00e4\u0001\u00e4\u0001\u00e4\u0001\u00e4\u0001\u00e4\u0001"+
		"\u00e4\u0001\u00e4\u0001\u00e4\u0003\u00e4\u0c16\b\u00e4\u0001\u00e5\u0001"+
		"\u00e5\u0001\u00e5\u0001\u00e5\u0001\u00e5\u0001\u00e5\u0001\u00e6\u0001"+
		"\u00e6\u0001\u00e6\u0003\u00e6\u0c21\b\u00e6\u0001\u00e6\u0001\u00e6\u0003"+
		"\u00e6\u0c25\b\u00e6\u0001\u00e6\u0001\u00e6\u0001\u00e7\u0001\u00e7\u0003"+
		"\u00e7\u0c2b\b\u00e7\u0001\u00e7\u0001\u00e7\u0003\u00e7\u0c2f\b\u00e7"+
		"\u0001\u00e7\u0001\u00e7\u0003\u00e7\u0c33\b\u00e7\u0001\u00e7\u0001\u00e7"+
		"\u0001\u00e7\u0001\u00e7\u0001\u00e7\u0003\u00e7\u0c3a\b\u00e7\u0001\u00e8"+
		"\u0001\u00e8\u0001\u00e8\u0001\u00e8\u0001\u00e8\u0003\u00e8\u0c41\b\u00e8"+
		"\u0001\u00e8\u0003\u00e8\u0c44\b\u00e8\u0001\u00e8\u0001\u00e8\u0005\u00e8"+
		"\u0c48\b\u00e8\n\u00e8\f\u00e8\u0c4b\t\u00e8\u0001\u00e9\u0001\u00e9\u0003"+
		"\u00e9\u0c4f\b\u00e9\u0001\u00e9\u0001\u00e9\u0001\u00e9\u0001\u00e9\u0001"+
		"\u00e9\u0003\u00e9\u0c56\b\u00e9\u0003\u00e9\u0c58\b\u00e9\u0001\u00e9"+
		"\u0001\u00e9\u0001\u00e9\u0001\u00ea\u0001\u00ea\u0001\u00ea\u0001\u00ea"+
		"\u0003\u00ea\u0c61\b\u00ea\u0001\u00eb\u0001\u00eb\u0003\u00eb\u0c65\b"+
		"\u00eb\u0001\u00eb\u0001\u00eb\u0001\u00ec\u0001\u00ec\u0003\u00ec\u0c6b"+
		"\b\u00ec\u0001\u00ec\u0001\u00ec\u0003\u00ec\u0c6f\b\u00ec\u0001\u00ed"+
		"\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed"+
		"\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed"+
		"\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed"+
		"\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed"+
		"\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed"+
		"\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed"+
		"\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed"+
		"\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0001\u00ed\u0003\u00ed\u0ca0\b\u00ed"+
		"\u0001\u00ed\u0000\u0002,0\u00ee\u0000\u0002\u0004\u0006\b\n\f\u000e\u0010"+
		"\u0012\u0014\u0016\u0018\u001a\u001c\u001e \"$&(*,.02468:<>@BDFHJLNPR"+
		"TVXZ\\^`bdfhjlnprtvxz|~\u0080\u0082\u0084\u0086\u0088\u008a\u008c\u008e"+
		"\u0090\u0092\u0094\u0096\u0098\u009a\u009c\u009e\u00a0\u00a2\u00a4\u00a6"+
		"\u00a8\u00aa\u00ac\u00ae\u00b0\u00b2\u00b4\u00b6\u00b8\u00ba\u00bc\u00be"+
		"\u00c0\u00c2\u00c4\u00c6\u00c8\u00ca\u00cc\u00ce\u00d0\u00d2\u00d4\u00d6"+
		"\u00d8\u00da\u00dc\u00de\u00e0\u00e2\u00e4\u00e6\u00e8\u00ea\u00ec\u00ee"+
		"\u00f0\u00f2\u00f4\u00f6\u00f8\u00fa\u00fc\u00fe\u0100\u0102\u0104\u0106"+
		"\u0108\u010a\u010c\u010e\u0110\u0112\u0114\u0116\u0118\u011a\u011c\u011e"+
		"\u0120\u0122\u0124\u0126\u0128\u012a\u012c\u012e\u0130\u0132\u0134\u0136"+
		"\u0138\u013a\u013c\u013e\u0140\u0142\u0144\u0146\u0148\u014a\u014c\u014e"+
		"\u0150\u0152\u0154\u0156\u0158\u015a\u015c\u015e\u0160\u0162\u0164\u0166"+
		"\u0168\u016a\u016c\u016e\u0170\u0172\u0174\u0176\u0178\u017a\u017c\u017e"+
		"\u0180\u0182\u0184\u0186\u0188\u018a\u018c\u018e\u0190\u0192\u0194\u0196"+
		"\u0198\u019a\u019c\u019e\u01a0\u01a2\u01a4\u01a6\u01a8\u01aa\u01ac\u01ae"+
		"\u01b0\u01b2\u01b4\u01b6\u01b8\u01ba\u01bc\u01be\u01c0\u01c2\u01c4\u01c6"+
		"\u01c8\u01ca\u01cc\u01ce\u01d0\u01d2\u01d4\u01d6\u01d8\u01da\u0000\u0015"+
		"\b\u0000\u001b\u001b\u001e\u001e==EEYY]]ijnn\u0002\u0000((33\u0003\u0000"+
		"<<NNVV\u0002\u0000\u00a9\u00aa\u00b5\u00b6\u0001\u0000\u00b3\u00b4\u0001"+
		"\u0000\u00a0\u00a2\u0001\u0000\u009e\u009f\u000e\u0000\u0018\u0018\u001b"+
		"\u001b\u001e\u001e##((33==EEJJYY]]aaijnn\u0002\u0000\u0015\u0015``\u0002"+
		"\u0000\u0014\u0014&&\u0004\u0000\u0015\u0015//``mm\u000f\u0000\u000f\u000f"+
		"\u0015\u0015//??HHOOQUZZ``mmqqsszz}}\u0085\u0085\u0005\u0000<<NNUVdd\u0086"+
		"\u0086\u0002\u0000\\\\\u007f\u007f\u0002\u0000..;;\u0002\u0000\u0017\u0017"+
		"dd\u0002\u0000\u00a0\u00a0\u00ab\u00ab\u0002\u0000<<NN\u0002\u000000f"+
		"f\u0013\u0000\u000f\u000f\u0013\u0013\u0017\u0019\u001b%\'(*+-588:?AA"+
		"DEGJLLNPRVXZ]oqsvv\u0002\u0000  bb\u0e57\u0000\u01dd\u0001\u0000\u0000"+
		"\u0000\u0002\u01fa\u0001\u0000\u0000\u0000\u0004\u0202\u0001\u0000\u0000"+
		"\u0000\u0006\u020e\u0001\u0000\u0000\u0000\b\u021e\u0001\u0000\u0000\u0000"+
		"\n\u0220\u0001\u0000\u0000\u0000\f\u023f\u0001\u0000\u0000\u0000\u000e"+
		"\u024d\u0001\u0000\u0000\u0000\u0010\u0257\u0001\u0000\u0000\u0000\u0012"+
		"\u025d\u0001\u0000\u0000\u0000\u0014\u0262\u0001\u0000\u0000\u0000\u0016"+
		"\u0264\u0001\u0000\u0000\u0000\u0018\u0266\u0001\u0000\u0000\u0000\u001a"+
		"\u026b\u0001\u0000\u0000\u0000\u001c\u026d\u0001\u0000\u0000\u0000\u001e"+
		"\u0278\u0001\u0000\u0000\u0000 \u0295\u0001\u0000\u0000\u0000\"\u029a"+
		"\u0001\u0000\u0000\u0000$\u02b3\u0001\u0000\u0000\u0000&\u02b8\u0001\u0000"+
		"\u0000\u0000(\u02c6\u0001\u0000\u0000\u0000*\u02c8\u0001\u0000\u0000\u0000"+
		",\u02d5\u0001\u0000\u0000\u0000.\u02fa\u0001\u0000\u0000\u00000\u030b"+
		"\u0001\u0000\u0000\u00002\u033a\u0001\u0000\u0000\u00004\u0341\u0001\u0000"+
		"\u0000\u00006\u035c\u0001\u0000\u0000\u00008\u035e\u0001\u0000\u0000\u0000"+
		":\u0363\u0001\u0000\u0000\u0000<\u03f6\u0001\u0000\u0000\u0000>\u0402"+
		"\u0001\u0000\u0000\u0000@\u0408\u0001\u0000\u0000\u0000B\u040a\u0001\u0000"+
		"\u0000\u0000D\u040e\u0001\u0000\u0000\u0000F\u041b\u0001\u0000\u0000\u0000"+
		"H\u042b\u0001\u0000\u0000\u0000J\u042f\u0001\u0000\u0000\u0000L\u0431"+
		"\u0001\u0000\u0000\u0000N\u043b\u0001\u0000\u0000\u0000P\u043d\u0001\u0000"+
		"\u0000\u0000R\u0446\u0001\u0000\u0000\u0000T\u0453\u0001\u0000\u0000\u0000"+
		"V\u045a\u0001\u0000\u0000\u0000X\u045c\u0001\u0000\u0000\u0000Z\u046f"+
		"\u0001\u0000\u0000\u0000\\\u0471\u0001\u0000\u0000\u0000^\u047a\u0001"+
		"\u0000\u0000\u0000`\u0487\u0001\u0000\u0000\u0000b\u048c\u0001\u0000\u0000"+
		"\u0000d\u04a2\u0001\u0000\u0000\u0000f\u04ac\u0001\u0000\u0000\u0000h"+
		"\u04cc\u0001\u0000\u0000\u0000j\u04d6\u0001\u0000\u0000\u0000l\u04d8\u0001"+
		"\u0000\u0000\u0000n\u04f3\u0001\u0000\u0000\u0000p\u04f5\u0001\u0000\u0000"+
		"\u0000r\u04fe\u0001\u0000\u0000\u0000t\u0509\u0001\u0000\u0000\u0000v"+
		"\u050b\u0001\u0000\u0000\u0000x\u050e\u0001\u0000\u0000\u0000z\u0519\u0001"+
		"\u0000\u0000\u0000|\u0525\u0001\u0000\u0000\u0000~\u0527\u0001\u0000\u0000"+
		"\u0000\u0080\u052c\u0001\u0000\u0000\u0000\u0082\u052f\u0001\u0000\u0000"+
		"\u0000\u0084\u053e\u0001\u0000\u0000\u0000\u0086\u0547\u0001\u0000\u0000"+
		"\u0000\u0088\u0552\u0001\u0000\u0000\u0000\u008a\u0554\u0001\u0000\u0000"+
		"\u0000\u008c\u055c\u0001\u0000\u0000\u0000\u008e\u0565\u0001\u0000\u0000"+
		"\u0000\u0090\u0567\u0001\u0000\u0000\u0000\u0092\u056b\u0001\u0000\u0000"+
		"\u0000\u0094\u057e\u0001\u0000\u0000\u0000\u0096\u0588\u0001\u0000\u0000"+
		"\u0000\u0098\u058a\u0001\u0000\u0000\u0000\u009a\u0590\u0001\u0000\u0000"+
		"\u0000\u009c\u062b\u0001\u0000\u0000\u0000\u009e\u0635\u0001\u0000\u0000"+
		"\u0000\u00a0\u063d\u0001\u0000\u0000\u0000\u00a2\u0646\u0001\u0000\u0000"+
		"\u0000\u00a4\u0648\u0001\u0000\u0000\u0000\u00a6\u066c\u0001\u0000\u0000"+
		"\u0000\u00a8\u0671\u0001\u0000\u0000\u0000\u00aa\u0673\u0001\u0000\u0000"+
		"\u0000\u00ac\u067d\u0001\u0000\u0000\u0000\u00ae\u067f\u0001\u0000\u0000"+
		"\u0000\u00b0\u0685\u0001\u0000\u0000\u0000\u00b2\u0688\u0001\u0000\u0000"+
		"\u0000\u00b4\u0697\u0001\u0000\u0000\u0000\u00b6\u0699\u0001\u0000\u0000"+
		"\u0000\u00b8\u069c\u0001\u0000\u0000\u0000\u00ba\u06a4\u0001\u0000\u0000"+
		"\u0000\u00bc\u06b2\u0001\u0000\u0000\u0000\u00be\u06b4\u0001\u0000\u0000"+
		"\u0000\u00c0\u06bc\u0001\u0000\u0000\u0000\u00c2\u06ca\u0001\u0000\u0000"+
		"\u0000\u00c4\u06f3\u0001\u0000\u0000\u0000\u00c6\u06fa\u0001\u0000\u0000"+
		"\u0000\u00c8\u06fc\u0001\u0000\u0000\u0000\u00ca\u0709\u0001\u0000\u0000"+
		"\u0000\u00cc\u0723\u0001\u0000\u0000\u0000\u00ce\u072c\u0001\u0000\u0000"+
		"\u0000\u00d0\u0732\u0001\u0000\u0000\u0000\u00d2\u0736\u0001\u0000\u0000"+
		"\u0000\u00d4\u0738\u0001\u0000\u0000\u0000\u00d6\u0742\u0001\u0000\u0000"+
		"\u0000\u00d8\u0745\u0001\u0000\u0000\u0000\u00da\u0752\u0001\u0000\u0000"+
		"\u0000\u00dc\u0754\u0001\u0000\u0000\u0000\u00de\u0767\u0001\u0000\u0000"+
		"\u0000\u00e0\u0769\u0001\u0000\u0000\u0000\u00e2\u0775\u0001\u0000\u0000"+
		"\u0000\u00e4\u077b\u0001\u0000\u0000\u0000\u00e6\u0780\u0001\u0000\u0000"+
		"\u0000\u00e8\u0785\u0001\u0000\u0000\u0000\u00ea\u0787\u0001\u0000\u0000"+
		"\u0000\u00ec\u078d\u0001\u0000\u0000\u0000\u00ee\u0799\u0001\u0000\u0000"+
		"\u0000\u00f0\u07a1\u0001\u0000\u0000\u0000\u00f2\u07ae\u0001\u0000\u0000"+
		"\u0000\u00f4\u07b2\u0001\u0000\u0000\u0000\u00f6\u07b8\u0001\u0000\u0000"+
		"\u0000\u00f8\u07da\u0001\u0000\u0000\u0000\u00fa\u07dd\u0001\u0000\u0000"+
		"\u0000\u00fc\u07e3\u0001\u0000\u0000\u0000\u00fe\u07e6\u0001\u0000\u0000"+
		"\u0000\u0100\u07f4\u0001\u0000\u0000\u0000\u0102\u07fa\u0001\u0000\u0000"+
		"\u0000\u0104\u0806\u0001\u0000\u0000\u0000\u0106\u080a\u0001\u0000\u0000"+
		"\u0000\u0108\u0816\u0001\u0000\u0000\u0000\u010a\u081c\u0001\u0000\u0000"+
		"\u0000\u010c\u0825\u0001\u0000\u0000\u0000\u010e\u0829\u0001\u0000\u0000"+
		"\u0000\u0110\u082e\u0001\u0000\u0000\u0000\u0112\u0841\u0001\u0000\u0000"+
		"\u0000\u0114\u084a\u0001\u0000\u0000\u0000\u0116\u084c\u0001\u0000\u0000"+
		"\u0000\u0118\u0854\u0001\u0000\u0000\u0000\u011a\u0858\u0001\u0000\u0000"+
		"\u0000\u011c\u085f\u0001\u0000\u0000\u0000\u011e\u0864\u0001\u0000\u0000"+
		"\u0000\u0120\u086e\u0001\u0000\u0000\u0000\u0122\u0872\u0001\u0000\u0000"+
		"\u0000\u0124\u088e\u0001\u0000\u0000\u0000\u0126\u0894\u0001\u0000\u0000"+
		"\u0000\u0128\u08a7\u0001\u0000\u0000\u0000\u012a\u08af\u0001\u0000\u0000"+
		"\u0000\u012c\u08b3\u0001\u0000\u0000\u0000\u012e\u08bb\u0001\u0000\u0000"+
		"\u0000\u0130\u08c2\u0001\u0000\u0000\u0000\u0132\u08c6\u0001\u0000\u0000"+
		"\u0000\u0134\u08c8\u0001\u0000\u0000\u0000\u0136\u08cc\u0001\u0000\u0000"+
		"\u0000\u0138\u08d4\u0001\u0000\u0000\u0000\u013a\u08d6\u0001\u0000\u0000"+
		"\u0000\u013c\u08e6\u0001\u0000\u0000\u0000\u013e\u08e9\u0001\u0000\u0000"+
		"\u0000\u0140\u08ee\u0001\u0000\u0000\u0000\u0142\u08f8\u0001\u0000\u0000"+
		"\u0000\u0144\u090a\u0001\u0000\u0000\u0000\u0146\u0913\u0001\u0000\u0000"+
		"\u0000\u0148\u0927\u0001\u0000\u0000\u0000\u014a\u092f\u0001\u0000\u0000"+
		"\u0000\u014c\u0932\u0001\u0000\u0000\u0000\u014e\u0943\u0001\u0000\u0000"+
		"\u0000\u0150\u0946\u0001\u0000\u0000\u0000\u0152\u094c\u0001\u0000\u0000"+
		"\u0000\u0154\u0973\u0001\u0000\u0000\u0000\u0156\u0975\u0001\u0000\u0000"+
		"\u0000\u0158\u0984\u0001\u0000\u0000\u0000\u015a\u0992\u0001\u0000\u0000"+
		"\u0000\u015c\u0994\u0001\u0000\u0000\u0000\u015e\u0997\u0001\u0000\u0000"+
		"\u0000\u0160\u09a1\u0001\u0000\u0000\u0000\u0162\u09b2\u0001\u0000\u0000"+
		"\u0000\u0164\u09be\u0001\u0000\u0000\u0000\u0166\u09c7\u0001\u0000\u0000"+
		"\u0000\u0168\u09d7\u0001\u0000\u0000\u0000\u016a\u09e3\u0001\u0000\u0000"+
		"\u0000\u016c\u09ea\u0001\u0000\u0000\u0000\u016e\u09ec\u0001\u0000\u0000"+
		"\u0000\u0170\u09ef\u0001\u0000\u0000\u0000\u0172\u09f9\u0001\u0000\u0000"+
		"\u0000\u0174\u0a40\u0001\u0000\u0000\u0000\u0176\u0a56\u0001\u0000\u0000"+
		"\u0000\u0178\u0a59\u0001\u0000\u0000\u0000\u017a\u0a6a\u0001\u0000\u0000"+
		"\u0000\u017c\u0a71\u0001\u0000\u0000\u0000\u017e\u0a7c\u0001\u0000\u0000"+
		"\u0000\u0180\u0a7f\u0001\u0000\u0000\u0000\u0182\u0a83\u0001\u0000\u0000"+
		"\u0000\u0184\u0a92\u0001\u0000\u0000\u0000\u0186\u0a94\u0001\u0000\u0000"+
		"\u0000\u0188\u0a9c\u0001\u0000\u0000\u0000\u018a\u0aae\u0001\u0000\u0000"+
		"\u0000\u018c\u0ac1\u0001\u0000\u0000\u0000\u018e\u0ac3\u0001\u0000\u0000"+
		"\u0000\u0190\u0acb\u0001\u0000\u0000\u0000\u0192\u0acf\u0001\u0000\u0000"+
		"\u0000\u0194\u0ad1\u0001\u0000\u0000\u0000\u0196\u0af4\u0001\u0000\u0000"+
		"\u0000\u0198\u0af6\u0001\u0000\u0000\u0000\u019a\u0afa\u0001\u0000\u0000"+
		"\u0000\u019c\u0afe\u0001\u0000\u0000\u0000\u019e\u0b02\u0001\u0000\u0000"+
		"\u0000\u01a0\u0b07\u0001\u0000\u0000\u0000\u01a2\u0b14\u0001\u0000\u0000"+
		"\u0000\u01a4\u0b16\u0001\u0000\u0000\u0000\u01a6\u0b1c\u0001\u0000\u0000"+
		"\u0000\u01a8\u0b1e\u0001\u0000\u0000\u0000\u01aa\u0b28\u0001\u0000\u0000"+
		"\u0000\u01ac\u0b36\u0001\u0000\u0000\u0000\u01ae\u0b38\u0001\u0000\u0000"+
		"\u0000\u01b0\u0b4d\u0001\u0000\u0000\u0000\u01b2\u0b69\u0001\u0000\u0000"+
		"\u0000\u01b4\u0b81\u0001\u0000\u0000\u0000\u01b6\u0b87\u0001\u0000\u0000"+
		"\u0000\u01b8\u0ba3\u0001\u0000\u0000\u0000\u01ba\u0bba\u0001\u0000\u0000"+
		"\u0000\u01bc\u0bcc\u0001\u0000\u0000\u0000\u01be\u0bd5\u0001\u0000\u0000"+
		"\u0000\u01c0\u0be5\u0001\u0000\u0000\u0000\u01c2\u0bf1\u0001\u0000\u0000"+
		"\u0000\u01c4\u0bf4\u0001\u0000\u0000\u0000\u01c6\u0c04\u0001\u0000\u0000"+
		"\u0000\u01c8\u0c09\u0001\u0000\u0000\u0000\u01ca\u0c17\u0001\u0000\u0000"+
		"\u0000\u01cc\u0c1d\u0001\u0000\u0000\u0000\u01ce\u0c28\u0001\u0000\u0000"+
		"\u0000\u01d0\u0c40\u0001\u0000\u0000\u0000\u01d2\u0c4c\u0001\u0000\u0000"+
		"\u0000\u01d4\u0c5c\u0001\u0000\u0000\u0000\u01d6\u0c62\u0001\u0000\u0000"+
		"\u0000\u01d8\u0c68\u0001\u0000\u0000\u0000\u01da\u0c9f\u0001\u0000\u0000"+
		"\u0000\u01dc\u01de\u0005\u0006\u0000\u0000\u01dd\u01dc\u0001\u0000\u0000"+
		"\u0000\u01dd\u01de\u0001\u0000\u0000\u0000\u01de\u01e0\u0001\u0000\u0000"+
		"\u0000\u01df\u01e1\u0003\u00f2y\u0000\u01e0\u01df\u0001\u0000\u0000\u0000"+
		"\u01e0\u01e1\u0001\u0000\u0000\u0000\u01e1\u01e3\u0001\u0000\u0000\u0000"+
		"\u01e2\u01e4\u0003\u00f6{\u0000\u01e3\u01e2\u0001\u0000\u0000\u0000\u01e3"+
		"\u01e4\u0001\u0000\u0000\u0000\u01e4\u01e8\u0001\u0000\u0000\u0000\u01e5"+
		"\u01e7\u0003\u017c\u00be\u0000\u01e6\u01e5\u0001\u0000\u0000\u0000\u01e7"+
		"\u01ea\u0001\u0000\u0000\u0000\u01e8\u01e6\u0001\u0000\u0000\u0000\u01e8"+
		"\u01e9\u0001\u0000\u0000\u0000\u01e9\u01ee\u0001\u0000\u0000\u0000\u01ea"+
		"\u01e8\u0001\u0000\u0000\u0000\u01eb\u01ed\u0003\u0002\u0001\u0000\u01ec"+
		"\u01eb\u0001\u0000\u0000\u0000\u01ed\u01f0\u0001\u0000\u0000\u0000\u01ee"+
		"\u01ec\u0001\u0000\u0000\u0000\u01ee\u01ef\u0001\u0000\u0000\u0000\u01ef"+
		"\u01f6\u0001\u0000\u0000\u0000\u01f0\u01ee\u0001\u0000\u0000\u0000\u01f1"+
		"\u01f7\u0003\u00ecv\u0000\u01f2\u01f4\u0003\u00fa}\u0000\u01f3\u01f5\u0003"+
		"\u00ecv\u0000\u01f4\u01f3\u0001\u0000\u0000\u0000\u01f4\u01f5\u0001\u0000"+
		"\u0000\u0000\u01f5\u01f7\u0001\u0000\u0000\u0000\u01f6\u01f1\u0001\u0000"+
		"\u0000\u0000\u01f6\u01f2\u0001\u0000\u0000\u0000\u01f6\u01f7\u0001\u0000"+
		"\u0000\u0000\u01f7\u01f8\u0001\u0000\u0000\u0000\u01f8\u01f9\u0005\u0000"+
		"\u0000\u0001\u01f9\u0001\u0001\u0000\u0000\u0000\u01fa\u01fb\u0004\u0001"+
		"\u0000\u0000\u01fb\u01fc\u0003\u008cF\u0000\u01fc\u0003\u0001\u0000\u0000"+
		"\u0000\u01fd\u01ff\u0003\u01da\u00ed\u0000\u01fe\u0200\u0003\u001c\u000e"+
		"\u0000\u01ff\u01fe\u0001\u0000\u0000\u0000\u01ff\u0200\u0001\u0000\u0000"+
		"\u0000\u0200\u0203\u0001\u0000\u0000\u0000\u0201\u0203\u0003\u0100\u0080"+
		"\u0000\u0202\u01fd\u0001\u0000\u0000\u0000\u0202\u0201\u0001\u0000\u0000"+
		"\u0000\u0203\u020b\u0001\u0000\u0000\u0000\u0204\u0205\u0005\u009a\u0000"+
		"\u0000\u0205\u0207\u0003\u01da\u00ed\u0000\u0206\u0208\u0003\u001c\u000e"+
		"\u0000\u0207\u0206\u0001\u0000\u0000\u0000\u0207\u0208\u0001\u0000\u0000"+
		"\u0000\u0208\u020a\u0001\u0000\u0000\u0000\u0209\u0204\u0001\u0000\u0000"+
		"\u0000\u020a\u020d\u0001\u0000\u0000\u0000\u020b\u0209\u0001\u0000\u0000"+
		"\u0000\u020b\u020c\u0001\u0000\u0000\u0000\u020c\u0005\u0001\u0000\u0000"+
		"\u0000\u020d\u020b\u0001\u0000\u0000\u0000\u020e\u0215\u0003\b\u0004\u0000"+
		"\u020f\u0214\u0005\u00ab\u0000\u0000\u0210\u0211\u0004\u0003\u0001\u0000"+
		"\u0211\u0214\u0003\u0164\u00b2\u0000\u0212\u0214\u0005\u00a0\u0000\u0000"+
		"\u0213\u020f\u0001\u0000\u0000\u0000\u0213\u0210\u0001\u0000\u0000\u0000"+
		"\u0213\u0212\u0001\u0000\u0000\u0000\u0214\u0217\u0001\u0000\u0000\u0000"+
		"\u0215\u0213\u0001\u0000\u0000\u0000\u0215\u0216\u0001\u0000\u0000\u0000"+
		"\u0216\u0007\u0001\u0000\u0000\u0000\u0217\u0215\u0001\u0000\u0000\u0000"+
		"\u0218\u021f\u0003\u0012\t\u0000\u0219\u021f\u0003\u001a\r\u0000\u021a"+
		"\u021b\u0005r\u0000\u0000\u021b\u021f\u0005\u00a0\u0000\u0000\u021c\u021f"+
		"\u0003\u000e\u0007\u0000\u021d\u021f\u0003\n\u0005\u0000\u021e\u0218\u0001"+
		"\u0000\u0000\u0000\u021e\u0219\u0001\u0000\u0000\u0000\u021e\u021a\u0001"+
		"\u0000\u0000\u0000\u021e\u021c\u0001\u0000\u0000\u0000\u021e\u021d\u0001"+
		"\u0000\u0000\u0000\u021f\t\u0001\u0000\u0000\u0000\u0220\u0221\u0005%"+
		"\u0000\u0000\u0221\u0231\u0005\u00a0\u0000\u0000\u0222\u0232\u0005\u0080"+
		"\u0000\u0000\u0223\u022f\u0005l\u0000\u0000\u0224\u0225\u0005\u0096\u0000"+
		"\u0000\u0225\u022a\u0003\u01da\u00ed\u0000\u0226\u0227\u0005\u009b\u0000"+
		"\u0000\u0227\u0229\u0003\u01da\u00ed\u0000\u0228\u0226\u0001\u0000\u0000"+
		"\u0000\u0229\u022c\u0001\u0000\u0000\u0000\u022a\u0228\u0001\u0000\u0000"+
		"\u0000\u022a\u022b\u0001\u0000\u0000\u0000\u022b\u022d\u0001\u0000\u0000"+
		"\u0000\u022c\u022a\u0001\u0000\u0000\u0000\u022d\u022e\u0005\u0097\u0000"+
		"\u0000\u022e\u0230\u0001\u0000\u0000\u0000\u022f\u0224\u0001\u0000\u0000"+
		"\u0000\u022f\u0230\u0001\u0000\u0000\u0000\u0230\u0232\u0001\u0000\u0000"+
		"\u0000\u0231\u0222\u0001\u0000\u0000\u0000\u0231\u0223\u0001\u0000\u0000"+
		"\u0000\u0231\u0232\u0001\u0000\u0000\u0000\u0232\u0233\u0001\u0000\u0000"+
		"\u0000\u0233\u0234\u0005\u00a9\u0000\u0000\u0234\u0239\u0003\f\u0006\u0000"+
		"\u0235\u0236\u0005\u009b\u0000\u0000\u0236\u0238\u0003\f\u0006\u0000\u0237"+
		"\u0235\u0001\u0000\u0000\u0000\u0238\u023b\u0001\u0000\u0000\u0000\u0239"+
		"\u0237\u0001\u0000\u0000\u0000\u0239\u023a\u0001\u0000\u0000\u0000\u023a"+
		"\u023c\u0001\u0000\u0000\u0000\u023b\u0239\u0001\u0000\u0000\u0000\u023c"+
		"\u023d\u0005\u00aa\u0000\u0000\u023d\u000b\u0001\u0000\u0000\u0000\u023e"+
		"\u0240\u0003\u0180\u00c0\u0000\u023f\u023e\u0001\u0000\u0000\u0000\u023f"+
		"\u0240\u0001\u0000\u0000\u0000\u0240\u0247\u0001\u0000\u0000\u0000\u0241"+
		"\u0243\u0005V\u0000\u0000\u0242\u0244\u0005U\u0000\u0000\u0243\u0242\u0001"+
		"\u0000\u0000\u0000\u0243\u0244\u0001\u0000\u0000\u0000\u0244\u0248\u0001"+
		"\u0000\u0000\u0000\u0245\u0248\u0005<\u0000\u0000\u0246\u0248\u0005N\u0000"+
		"\u0000\u0247\u0241\u0001\u0000\u0000\u0000\u0247\u0245\u0001\u0000\u0000"+
		"\u0000\u0247\u0246\u0001\u0000\u0000\u0000\u0247\u0248\u0001\u0000\u0000"+
		"\u0000\u0248\u024b\u0001\u0000\u0000\u0000\u0249\u024c\u0003\u0006\u0003"+
		"\u0000\u024a\u024c\u0005r\u0000\u0000\u024b\u0249\u0001\u0000\u0000\u0000"+
		"\u024b\u024a\u0001\u0000\u0000\u0000\u024c\r\u0001\u0000\u0000\u0000\u024d"+
		"\u024e\u0005\u0098\u0000\u0000\u024e\u0251\u0003\u0010\b\u0000\u024f\u0250"+
		"\u0005\u009b\u0000\u0000\u0250\u0252\u0003\u0010\b\u0000\u0251\u024f\u0001"+
		"\u0000\u0000\u0000\u0252\u0253\u0001\u0000\u0000\u0000\u0253\u0251\u0001"+
		"\u0000\u0000\u0000\u0253\u0254\u0001\u0000\u0000\u0000\u0254\u0255\u0001"+
		"\u0000\u0000\u0000\u0255\u0256\u0005\u0099\u0000\u0000\u0256\u000f\u0001"+
		"\u0000\u0000\u0000\u0257\u0259\u0003\u0006\u0003\u0000\u0258\u025a\u0003"+
		"\u01da\u00ed\u0000\u0259\u0258\u0001\u0000\u0000\u0000\u0259\u025a\u0001"+
		"\u0000\u0000\u0000\u025a\u0011\u0001\u0000\u0000\u0000\u025b\u025e\u0003"+
		"\u0014\n\u0000\u025c\u025e\u0005\u0018\u0000\u0000\u025d\u025b\u0001\u0000"+
		"\u0000\u0000\u025d\u025c\u0001\u0000\u0000\u0000\u025e\u0013\u0001\u0000"+
		"\u0000\u0000\u025f\u0263\u0003\u0016\u000b\u0000\u0260\u0263\u0003\u0018"+
		"\f\u0000\u0261\u0263\u0005#\u0000\u0000\u0262\u025f\u0001\u0000\u0000"+
		"\u0000\u0262\u0260\u0001\u0000\u0000\u0000\u0262\u0261\u0001\u0000\u0000"+
		"\u0000\u0263\u0015\u0001\u0000\u0000\u0000\u0264\u0265\u0007\u0000\u0000"+
		"\u0000\u0265\u0017\u0001\u0000\u0000\u0000\u0266\u0267\u0007\u0001\u0000"+
		"\u0000\u0267\u0019\u0001\u0000\u0000\u0000\u0268\u026c\u0003\u0004\u0002"+
		"\u0000\u0269\u026c\u0005J\u0000\u0000\u026a\u026c\u0005a\u0000\u0000\u026b"+
		"\u0268\u0001\u0000\u0000\u0000\u026b\u0269\u0001\u0000\u0000\u0000\u026b"+
		"\u026a\u0001\u0000\u0000\u0000\u026c\u001b\u0001\u0000\u0000\u0000\u026d"+
		"\u026e\u0005\u00a9\u0000\u0000\u026e\u0273\u0003\u0006\u0003\u0000\u026f"+
		"\u0270\u0005\u009b\u0000\u0000\u0270\u0272\u0003\u0006\u0003\u0000\u0271"+
		"\u026f\u0001\u0000\u0000\u0000\u0272\u0275\u0001\u0000\u0000\u0000\u0273"+
		"\u0271\u0001\u0000\u0000\u0000\u0273\u0274\u0001\u0000\u0000\u0000\u0274"+
		"\u0276\u0001\u0000\u0000\u0000\u0275\u0273\u0001\u0000\u0000\u0000\u0276"+
		"\u0277\u0005\u00aa\u0000\u0000\u0277\u001d\u0001\u0000\u0000\u0000\u0278"+
		"\u027d\u0003 \u0010\u0000\u0279\u027a\u0005\u009b\u0000\u0000\u027a\u027c"+
		"\u0003 \u0010\u0000\u027b\u0279\u0001\u0000\u0000\u0000\u027c\u027f\u0001"+
		"\u0000\u0000\u0000\u027d\u027b\u0001\u0000\u0000\u0000\u027d\u027e\u0001"+
		"\u0000\u0000\u0000\u027e\u001f\u0001\u0000\u0000\u0000\u027f\u027d\u0001"+
		"\u0000\u0000\u0000\u0280\u0281\u0003\u01da\u00ed\u0000\u0281\u0282\u0005"+
		"\u009c\u0000\u0000\u0282\u0284\u0001\u0000\u0000\u0000\u0283\u0280\u0001"+
		"\u0000\u0000\u0000\u0283\u0284\u0001\u0000\u0000\u0000\u0284\u0285\u0001"+
		"\u0000\u0000\u0000\u0285\u0289\u0005N\u0000\u0000\u0286\u028a\u0005p\u0000"+
		"\u0000\u0287\u0288\u0004\u0010\u0002\u0000\u0288\u028a\u0003\u0006\u0003"+
		"\u0000\u0289\u0286\u0001\u0000\u0000\u0000\u0289\u0287\u0001\u0000\u0000"+
		"\u0000\u028a\u028b\u0001\u0000\u0000\u0000\u028b\u0296\u0003\u00d2i\u0000"+
		"\u028c\u028d\u0003\u01da\u00ed\u0000\u028d\u028e\u0005\u009c\u0000\u0000"+
		"\u028e\u0290\u0001\u0000\u0000\u0000\u028f\u028c\u0001\u0000\u0000\u0000"+
		"\u028f\u0290\u0001\u0000\u0000\u0000\u0290\u0292\u0001\u0000\u0000\u0000"+
		"\u0291\u0293\u0007\u0002\u0000\u0000\u0292\u0291\u0001\u0000\u0000\u0000"+
		"\u0292\u0293\u0001\u0000\u0000\u0000\u0293\u0294\u0001\u0000\u0000\u0000"+
		"\u0294\u0296\u0003$\u0012\u0000\u0295\u0283\u0001\u0000\u0000\u0000\u0295"+
		"\u028f\u0001\u0000\u0000\u0000\u0296!\u0001\u0000\u0000\u0000\u0297\u0298"+
		"\u0003\u01da\u00ed\u0000\u0298\u0299\u0005\u009c\u0000\u0000\u0299\u029b"+
		"\u0001\u0000\u0000\u0000\u029a\u0297\u0001\u0000\u0000\u0000\u029a\u029b"+
		"\u0001\u0000\u0000\u0000\u029b\u02a4\u0001\u0000\u0000\u0000\u029c\u02a0"+
		"\u0005p\u0000\u0000\u029d\u029e\u0004\u0011\u0003\u0000\u029e\u02a0\u0003"+
		"\u0006\u0003\u0000\u029f\u029c\u0001\u0000\u0000\u0000\u029f\u029d\u0001"+
		"\u0000\u0000\u0000\u02a0\u02a1\u0001\u0000\u0000\u0000\u02a1\u02a5\u0003"+
		"\u00d2i\u0000\u02a2\u02a3\u0004\u0011\u0004\u0000\u02a3\u02a5\u0003$\u0012"+
		"\u0000\u02a4\u029f\u0001\u0000\u0000\u0000\u02a4\u02a2\u0001\u0000\u0000"+
		"\u0000\u02a5#\u0001\u0000\u0000\u0000\u02a6\u02b4\u0003f3\u0000\u02a7"+
		"\u02b4\u0003v;\u0000\u02a8\u02b1\u0003*\u0015\u0000\u02a9\u02ad\u0003"+
		"(\u0014\u0000\u02aa\u02ab\u0005V\u0000\u0000\u02ab\u02ae\u0003&\u0013"+
		"\u0000\u02ac\u02ae\u0003$\u0012\u0000\u02ad\u02aa\u0001\u0000\u0000\u0000"+
		"\u02ad\u02ac\u0001\u0000\u0000\u0000\u02ae\u02b2\u0001\u0000\u0000\u0000"+
		"\u02af\u02b0\u0005\u00c1\u0000\u0000\u02b0\u02b2\u0003@ \u0000\u02b1\u02a9"+
		"\u0001\u0000\u0000\u0000\u02b1\u02af\u0001\u0000\u0000\u0000\u02b1\u02b2"+
		"\u0001\u0000\u0000\u0000\u02b2\u02b4\u0001\u0000\u0000\u0000\u02b3\u02a6"+
		"\u0001\u0000\u0000\u0000\u02b3\u02a7\u0001\u0000\u0000\u0000\u02b3\u02a8"+
		"\u0001\u0000\u0000\u0000\u02b4%\u0001\u0000\u0000\u0000\u02b5\u02b9\u0003"+
		"f3\u0000\u02b6\u02b9\u0003v;\u0000\u02b7\u02b9\u0003*\u0015\u0000\u02b8"+
		"\u02b5\u0001\u0000\u0000\u0000\u02b8\u02b6\u0001\u0000\u0000\u0000\u02b8"+
		"\u02b7\u0001\u0000\u0000\u0000\u02b9\'\u0001\u0000\u0000\u0000\u02ba\u02c7"+
		"\u0005\u00a8\u0000\u0000\u02bb\u02c7\u0005\u00b7\u0000\u0000\u02bc\u02c7"+
		"\u0005\u00b8\u0000\u0000\u02bd\u02c7\u0005\u00b9\u0000\u0000\u02be\u02c7"+
		"\u0005\u00ba\u0000\u0000\u02bf\u02c7\u0005\u00bb\u0000\u0000\u02c0\u02c7"+
		"\u0005\u00bc\u0000\u0000\u02c1\u02c7\u0005\u00bd\u0000\u0000\u02c2\u02c7"+
		"\u0005\u00be\u0000\u0000\u02c3\u02c7\u0005\u00c0\u0000\u0000\u02c4\u02c7"+
		"\u0003\u019c\u00ce\u0000\u02c5\u02c7\u0003\u01a0\u00d0\u0000\u02c6\u02ba"+
		"\u0001\u0000\u0000\u0000\u02c6\u02bb\u0001\u0000\u0000\u0000\u02c6\u02bc"+
		"\u0001\u0000\u0000\u0000\u02c6\u02bd\u0001\u0000\u0000\u0000\u02c6\u02be"+
		"\u0001\u0000\u0000\u0000\u02c6\u02bf\u0001\u0000\u0000\u0000\u02c6\u02c0"+
		"\u0001\u0000\u0000\u0000\u02c6\u02c1\u0001\u0000\u0000\u0000\u02c6\u02c2"+
		"\u0001\u0000\u0000\u0000\u02c6\u02c3\u0001\u0000\u0000\u0000\u02c6\u02c4"+
		"\u0001\u0000\u0000\u0000\u02c6\u02c5\u0001\u0000\u0000\u0000\u02c7)\u0001"+
		"\u0000\u0000\u0000\u02c8\u02ce\u0003,\u0016\u0000\u02c9\u02ca\u0005\u00ab"+
		"\u0000\u0000\u02ca\u02cb\u0003@ \u0000\u02cb\u02cc\u0005\u009c\u0000\u0000"+
		"\u02cc\u02cd\u0003@ \u0000\u02cd\u02cf\u0001\u0000\u0000\u0000\u02ce\u02c9"+
		"\u0001\u0000\u0000\u0000\u02ce\u02cf\u0001\u0000\u0000\u0000\u02cf+\u0001"+
		"\u0000\u0000\u0000\u02d0\u02d1\u0006\u0016\uffff\uffff\u0000\u02d1\u02d6"+
		"\u00030\u0018\u0000\u02d2\u02d3\u0004\u0016\u0005\u0000\u02d3\u02d4\u0005"+
		"e\u0000\u0000\u02d4\u02d6\u0003,\u0016\u0001\u02d5\u02d0\u0001\u0000\u0000"+
		"\u0000\u02d5\u02d2\u0001\u0000\u0000\u0000\u02d6\u02f7\u0001\u0000\u0000"+
		"\u0000\u02d7\u02d8\n\u000b\u0000\u0000\u02d8\u02d9\u0007\u0003\u0000\u0000"+
		"\u02d9\u02f6\u0003,\u0016\f\u02da\u02db\n\b\u0000\u0000\u02db\u02dc\u0007"+
		"\u0004\u0000\u0000\u02dc\u02f6\u0003,\u0016\t\u02dd\u02de\n\u0007\u0000"+
		"\u0000\u02de\u02df\u0005\u00a3\u0000\u0000\u02df\u02f6\u0003,\u0016\b"+
		"\u02e0\u02e1\n\u0006\u0000\u0000\u02e1\u02e2\u0005\u00a5\u0000\u0000\u02e2"+
		"\u02f6\u0003,\u0016\u0007\u02e3\u02e4\n\u0005\u0000\u0000\u02e4\u02e5"+
		"\u0005\u00a4\u0000\u0000\u02e5\u02f6\u0003,\u0016\u0006\u02e6\u02e7\n"+
		"\u0004\u0000\u0000\u02e7\u02e8\u0005\u00b0\u0000\u0000\u02e8\u02f6\u0003"+
		",\u0016\u0005\u02e9\u02ea\n\u0003\u0000\u0000\u02ea\u02eb\u0005\u00b1"+
		"\u0000\u0000\u02eb\u02f6\u0003,\u0016\u0004\u02ec\u02ed\n\u0002\u0000"+
		"\u0000\u02ed\u02ee\u0005\u00ad\u0000\u0000\u02ee\u02f6\u0003,\u0016\u0002"+
		"\u02ef\u02f0\n\n\u0000\u0000\u02f0\u02f1\u0005A\u0000\u0000\u02f1\u02f6"+
		"\u0003\u00b8\\\u0000\u02f2\u02f3\n\t\u0000\u0000\u02f3\u02f4\u0005\u0013"+
		"\u0000\u0000\u02f4\u02f6\u0003.\u0017\u0000\u02f5\u02d7\u0001\u0000\u0000"+
		"\u0000\u02f5\u02da\u0001\u0000\u0000\u0000\u02f5\u02dd\u0001\u0000\u0000"+
		"\u0000\u02f5\u02e0\u0001\u0000\u0000\u0000\u02f5\u02e3\u0001\u0000\u0000"+
		"\u0000\u02f5\u02e6\u0001\u0000\u0000\u0000\u02f5\u02e9\u0001\u0000\u0000"+
		"\u0000\u02f5\u02ec\u0001\u0000\u0000\u0000\u02f5\u02ef\u0001\u0000\u0000"+
		"\u0000\u02f5\u02f2\u0001\u0000\u0000\u0000\u02f6\u02f9\u0001\u0000\u0000"+
		"\u0000\u02f7\u02f5\u0001\u0000\u0000\u0000\u02f7\u02f8\u0001\u0000\u0000"+
		"\u0000\u02f8-\u0001\u0000\u0000\u0000\u02f9\u02f7\u0001\u0000\u0000\u0000"+
		"\u02fa\u02fb\u0003\u0006\u0003\u0000\u02fb\u02fc\u0004\u0017\u0010\u0000"+
		"\u02fc/\u0001\u0000\u0000\u0000\u02fd\u02fe\u0006\u0018\uffff\uffff\u0000"+
		"\u02fe\u0304\u00036\u001b\u0000\u02ff\u0302\u0005\u00c2\u0000\u0000\u0300"+
		"\u0303\u00036\u001b\u0000\u0301\u0303\u0004\u0018\u0011\u0000\u0302\u0300"+
		"\u0001\u0000\u0000\u0000\u0302\u0301\u0001\u0000\u0000\u0000\u0303\u0305"+
		"\u0001\u0000\u0000\u0000\u0304\u02ff\u0001\u0000\u0000\u0000\u0304\u0305"+
		"\u0001\u0000\u0000\u0000\u0305\u030c\u0001\u0000\u0000\u0000\u0306\u0309"+
		"\u0005\u00c2\u0000\u0000\u0307\u030a\u00036\u001b\u0000\u0308\u030a\u0004"+
		"\u0018\u0012\u0000\u0309\u0307\u0001\u0000\u0000\u0000\u0309\u0308\u0001"+
		"\u0000\u0000\u0000\u030a\u030c\u0001\u0000\u0000\u0000\u030b\u02fd\u0001"+
		"\u0000\u0000\u0000\u030b\u0306\u0001\u0000\u0000\u0000\u030c\u0337\u0001"+
		"\u0000\u0000\u0000\u030d\u030e\n\u0003\u0000\u0000\u030e\u030f\u0007\u0005"+
		"\u0000\u0000\u030f\u0336\u00030\u0018\u0004\u0310\u0311\n\u0002\u0000"+
		"\u0000\u0311\u0312\u0007\u0006\u0000\u0000\u0312\u0336\u00030\u0018\u0003"+
		"\u0313\u0317\n\u0001\u0000\u0000\u0314\u0318\u0005\u00bf\u0000\u0000\u0315"+
		"\u0318\u0003\u019a\u00cd\u0000\u0316\u0318\u0003\u019e\u00cf\u0000\u0317"+
		"\u0314\u0001\u0000\u0000\u0000\u0317\u0315\u0001\u0000\u0000\u0000\u0317"+
		"\u0316\u0001\u0000\u0000\u0000\u0318\u0319\u0001\u0000\u0000\u0000\u0319"+
		"\u0336\u00030\u0018\u0002\u031a\u031b\n\u0005\u0000\u0000\u031b\u031c"+
		"\u0005c\u0000\u0000\u031c\u0328\u0005\u0094\u0000\u0000\u031d\u0322\u0003"+
		"2\u0019\u0000\u031e\u031f\u0005\u009b\u0000\u0000\u031f\u0321\u00032\u0019"+
		"\u0000\u0320\u031e\u0001\u0000\u0000\u0000\u0321\u0324\u0001\u0000\u0000"+
		"\u0000\u0322\u0320\u0001\u0000\u0000\u0000\u0322\u0323\u0001\u0000\u0000"+
		"\u0000\u0323\u0326\u0001\u0000\u0000\u0000\u0324\u0322\u0001\u0000\u0000"+
		"\u0000\u0325\u0327\u0005\u009b\u0000\u0000\u0326\u0325\u0001\u0000\u0000"+
		"\u0000\u0326\u0327\u0001\u0000\u0000\u0000\u0327\u0329\u0001\u0000\u0000"+
		"\u0000\u0328\u031d\u0001\u0000\u0000\u0000\u0328\u0329\u0001\u0000\u0000"+
		"\u0000\u0329\u032a\u0001\u0000\u0000\u0000\u032a\u0336\u0005\u0095\u0000"+
		"\u0000\u032b\u032c\n\u0004\u0000\u0000\u032c\u032d\u0005\u0088\u0000\u0000"+
		"\u032d\u0332\u0005\u0094\u0000\u0000\u032e\u0330\u0003R)\u0000\u032f\u0331"+
		"\u0005\u009b\u0000\u0000\u0330\u032f\u0001\u0000\u0000\u0000\u0330\u0331"+
		"\u0001\u0000\u0000\u0000\u0331\u0333\u0001\u0000\u0000\u0000\u0332\u032e"+
		"\u0001\u0000\u0000\u0000\u0332\u0333\u0001\u0000\u0000\u0000\u0333\u0334"+
		"\u0001\u0000\u0000\u0000\u0334\u0336\u0005\u0095\u0000\u0000\u0335\u030d"+
		"\u0001\u0000\u0000\u0000\u0335\u0310\u0001\u0000\u0000\u0000\u0335\u0313"+
		"\u0001\u0000\u0000\u0000\u0335\u031a\u0001\u0000\u0000\u0000\u0335\u032b"+
		"\u0001\u0000\u0000\u0000\u0336\u0339\u0001\u0000\u0000\u0000\u0337\u0335"+
		"\u0001\u0000\u0000\u0000\u0337\u0338\u0001\u0000\u0000\u0000\u03381\u0001"+
		"\u0000\u0000\u0000\u0339\u0337\u0001\u0000\u0000\u0000\u033a\u033c\u0003"+
		"\u00be_\u0000\u033b\u033d\u00034\u001a\u0000\u033c\u033b\u0001\u0000\u0000"+
		"\u0000\u033c\u033d\u0001\u0000\u0000\u0000\u033d\u033e\u0001\u0000\u0000"+
		"\u0000\u033e\u033f\u0003\u0198\u00cc\u0000\u033f\u0340\u0003@ \u0000\u0340"+
		"3\u0001\u0000\u0000\u0000\u0341\u0342\u0005t\u0000\u0000\u0342\u0343\u0003"+
		",\u0016\u0000\u03435\u0001\u0000\u0000\u0000\u0344\u0345\u0004\u001b\u0018"+
		"\u0000\u0345\u035d\u00038\u001c\u0000\u0346\u0347\u0004\u001b\u0019\u0000"+
		"\u0347\u035d\u0003:\u001d\u0000\u0348\u0349\u0005\u009e\u0000\u0000\u0349"+
		"\u035d\u00036\u001b\u0000\u034a\u034b\u0005\u009f\u0000\u0000\u034b\u035d"+
		"\u00036\u001b\u0000\u034c\u034d\u0005\u00a6\u0000\u0000\u034d\u035d\u0003"+
		"6\u001b\u0000\u034e\u034f\u0005\u00a7\u0000\u0000\u034f\u035d\u00036\u001b"+
		"\u0000\u0350\u0351\u0005\u00ae\u0000\u0000\u0351\u035d\u00036\u001b\u0000"+
		"\u0352\u0353\u0005\u00af\u0000\u0000\u0353\u035d\u00036\u001b\u0000\u0354"+
		"\u0355\u0005\u0016\u0000\u0000\u0355\u035d\u00036\u001b\u0000\u0356\u0357"+
		"\u0005\u00a3\u0000\u0000\u0357\u035d\u00036\u001b\u0000\u0358\u0359\u0005"+
		"\u00a0\u0000\u0000\u0359\u035d\u00036\u001b\u0000\u035a\u035b\u0005\u00a5"+
		"\u0000\u0000\u035b\u035d\u00036\u001b\u0000\u035c\u0344\u0001\u0000\u0000"+
		"\u0000\u035c\u0346\u0001\u0000\u0000\u0000\u035c\u0348\u0001\u0000\u0000"+
		"\u0000\u035c\u034a\u0001\u0000\u0000\u0000\u035c\u034c\u0001\u0000\u0000"+
		"\u0000\u035c\u034e\u0001\u0000\u0000\u0000\u035c\u0350\u0001\u0000\u0000"+
		"\u0000\u035c\u0352\u0001\u0000\u0000\u0000\u035c\u0354\u0001\u0000\u0000"+
		"\u0000\u035c\u0356\u0001\u0000\u0000\u0000\u035c\u0358\u0001\u0000\u0000"+
		"\u0000\u035c\u035a\u0001\u0000\u0000\u0000\u035d7\u0001\u0000\u0000\u0000"+
		"\u035e\u035f\u0005\u0098\u0000\u0000\u035f\u0360\u0003\u0006\u0003\u0000"+
		"\u0360\u0361\u0005\u0099\u0000\u0000\u0361\u0362\u00036\u001b\u0000\u0362"+
		"9\u0001\u0000\u0000\u0000\u0363\u036e\u0003<\u001e\u0000\u0364\u036d\u0005"+
		"\u00a6\u0000\u0000\u0365\u036d\u0003F#\u0000\u0366\u036d\u0003D\"\u0000"+
		"\u0367\u036d\u0003\u01d6\u00eb\u0000\u0368\u036d\u0005\u00ae\u0000\u0000"+
		"\u0369\u036d\u0005\u00af\u0000\u0000\u036a\u036b\u0005\u00b2\u0000\u0000"+
		"\u036b\u036d\u0003\u01da\u00ed\u0000\u036c\u0364\u0001\u0000\u0000\u0000"+
		"\u036c\u0365\u0001\u0000\u0000\u0000\u036c\u0366\u0001\u0000\u0000\u0000"+
		"\u036c\u0367\u0001\u0000\u0000\u0000\u036c\u0368\u0001\u0000\u0000\u0000"+
		"\u036c\u0369\u0001\u0000\u0000\u0000\u036c\u036a\u0001\u0000\u0000\u0000"+
		"\u036d\u0370\u0001\u0000\u0000\u0000\u036e\u036c\u0001\u0000\u0000\u0000"+
		"\u036e\u036f\u0001\u0000\u0000\u0000\u036f;\u0001\u0000\u0000\u0000\u0370"+
		"\u036e\u0001\u0000\u0000\u0000\u0371\u03f7\u0003\u01a2\u00d1\u0000\u0372"+
		"\u0379\u0003\u01da\u00ed\u0000\u0373\u0376\u0004\u001e\u001a\u0000\u0374"+
		"\u0377\u0003\u001c\u000e\u0000\u0375\u0377\u0003d2\u0000\u0376\u0374\u0001"+
		"\u0000\u0000\u0000\u0376\u0375\u0001\u0000\u0000\u0000\u0377\u037a\u0001"+
		"\u0000\u0000\u0000\u0378\u037a\u0004\u001e\u001b\u0000\u0379\u0373\u0001"+
		"\u0000\u0000\u0000\u0379\u0378\u0001\u0000\u0000\u0000\u037a\u03f7\u0001"+
		"\u0000\u0000\u0000\u037b\u037c\u0005\u0098\u0000\u0000\u037c\u037d\u0004"+
		"\u001e\u001c\u0000\u037d\u037e\u0003$\u0012\u0000\u037e\u037f\u0005\u0099"+
		"\u0000\u0000\u037f\u03f7\u0001\u0000\u0000\u0000\u0380\u0381\u0004\u001e"+
		"\u001d\u0000\u0381\u03f7\u0003J%\u0000\u0382\u03f7\u0003\u0100\u0080\u0000"+
		"\u0383\u03f7\u0005\u008a\u0000\u0000\u0384\u03f7\u0005d\u0000\u0000\u0385"+
		"\u0390\u0005\u0017\u0000\u0000\u0386\u0387\u0005\u009a\u0000\u0000\u0387"+
		"\u038a\u0003\u01da\u00ed\u0000\u0388\u0389\u0004\u001e\u001e\u0000\u0389"+
		"\u038b\u0003\u001c\u000e\u0000\u038a\u0388\u0001\u0000\u0000\u0000\u038a"+
		"\u038b\u0001\u0000\u0000\u0000\u038b\u0391\u0001\u0000\u0000\u0000\u038c"+
		"\u038d\u0005\u0096\u0000\u0000\u038d\u038e\u0003L&\u0000\u038e\u038f\u0005"+
		"\u0097\u0000\u0000\u038f\u0391\u0001\u0000\u0000\u0000\u0390\u0386\u0001"+
		"\u0000\u0000\u0000\u0390\u038c\u0001\u0000\u0000\u0000\u0391\u03f7\u0001"+
		"\u0000\u0000\u0000\u0392\u03b0\u0005H\u0000\u0000\u0393\u03a9\u0003\u0006"+
		"\u0003\u0000\u0394\u03aa\u0003\u01d8\u00ec\u0000\u0395\u03aa\u0003N\'"+
		"\u0000\u0396\u0397\u0005\u0096\u0000\u0000\u0397\u0398\u0003L&\u0000\u0398"+
		"\u039c\u0005\u0097\u0000\u0000\u0399\u039b\u0003\u0164\u00b2\u0000\u039a"+
		"\u0399\u0001\u0000\u0000\u0000\u039b\u039e\u0001\u0000\u0000\u0000\u039c"+
		"\u039a\u0001\u0000\u0000\u0000\u039c\u039d\u0001\u0000\u0000\u0000\u039d"+
		"\u03a0\u0001\u0000\u0000\u0000\u039e\u039c\u0001\u0000\u0000\u0000\u039f"+
		"\u03a1\u0003\u0166\u00b3\u0000\u03a0\u039f\u0001\u0000\u0000\u0000\u03a0"+
		"\u03a1\u0001\u0000\u0000\u0000\u03a1\u03aa\u0001\u0000\u0000\u0000\u03a2"+
		"\u03a4\u0003\u0164\u00b2\u0000\u03a3\u03a2\u0001\u0000\u0000\u0000\u03a4"+
		"\u03a5\u0001\u0000\u0000\u0000\u03a5\u03a3\u0001\u0000\u0000\u0000\u03a5"+
		"\u03a6\u0001\u0000\u0000\u0000\u03a6\u03a7\u0001\u0000\u0000\u0000\u03a7"+
		"\u03a8\u0003\u0166\u00b3\u0000\u03a8\u03aa\u0001\u0000\u0000\u0000\u03a9"+
		"\u0394\u0001\u0000\u0000\u0000\u03a9\u0395\u0001\u0000\u0000\u0000\u03a9"+
		"\u0396\u0001\u0000\u0000\u0000\u03a9\u03a3\u0001\u0000\u0000\u0000\u03aa"+
		"\u03b1\u0001\u0000\u0000\u0000\u03ab\u03b1\u0003\\.\u0000\u03ac\u03ad"+
		"\u0003\u0164\u00b2\u0000\u03ad\u03ae\u0003\u0166\u00b3\u0000\u03ae\u03b1"+
		"\u0001\u0000\u0000\u0000\u03af\u03b1\u0003\u01d8\u00ec\u0000\u03b0\u0393"+
		"\u0001\u0000\u0000\u0000\u03b0\u03ab\u0001\u0000\u0000\u0000\u03b0\u03ac"+
		"\u0001\u0000\u0000\u0000\u03b0\u03af\u0001\u0000\u0000\u0000\u03b1\u03f7"+
		"\u0001\u0000\u0000\u0000\u03b2\u03b3\u0005\u0098\u0000\u0000\u03b3\u03b6"+
		"\u0003\"\u0011\u0000\u03b4\u03b5\u0005\u009b\u0000\u0000\u03b5\u03b7\u0003"+
		"\"\u0011\u0000\u03b6\u03b4\u0001\u0000\u0000\u0000\u03b7\u03b8\u0001\u0000"+
		"\u0000\u0000\u03b8\u03b6\u0001\u0000\u0000\u0000\u03b8\u03b9\u0001\u0000"+
		"\u0000\u0000\u03b9\u03ba\u0001\u0000\u0000\u0000\u03ba\u03bb\u0005\u0099"+
		"\u0000\u0000\u03bb\u03f7\u0001\u0000\u0000\u0000\u03bc\u03bd\u0005h\u0000"+
		"\u0000\u03bd\u03c1\u0005\u0098\u0000\u0000\u03be\u03c2\u0003b1\u0000\u03bf"+
		"\u03c2\u0003\u0006\u0003\u0000\u03c0\u03c2\u0005r\u0000\u0000\u03c1\u03be"+
		"\u0001\u0000\u0000\u0000\u03c1\u03bf\u0001\u0000\u0000\u0000\u03c1\u03c0"+
		"\u0001\u0000\u0000\u0000\u03c2\u03c3\u0001\u0000\u0000\u0000\u03c3\u03f7"+
		"\u0005\u0099\u0000\u0000\u03c4\u03c5\u0005\u001f\u0000\u0000\u03c5\u03c6"+
		"\u0005\u0098\u0000\u0000\u03c6\u03c7\u0003$\u0012\u0000\u03c7\u03c8\u0005"+
		"\u0099\u0000\u0000\u03c8\u03f7\u0001\u0000\u0000\u0000\u03c9\u03ca\u0005"+
		"k\u0000\u0000\u03ca\u03cb\u0005\u0098\u0000\u0000\u03cb\u03cc\u0003$\u0012"+
		"\u0000\u03cc\u03cd\u0005\u0099\u0000\u0000\u03cd\u03f7\u0001\u0000\u0000"+
		"\u0000\u03ce\u03cf\u0005$\u0000\u0000\u03cf\u03d0\u0005\u0098\u0000\u0000"+
		"\u03d0\u03d1\u0003\u0006\u0003\u0000\u03d1\u03d2\u0005\u0099\u0000\u0000"+
		"\u03d2\u03f7\u0001\u0000\u0000\u0000\u03d3\u03d4\u0004\u001e\u001f\u0000"+
		"\u03d4\u03f7\u0005$\u0000\u0000\u03d5\u03d7\u0005\u0015\u0000\u0000\u03d6"+
		"\u03d5\u0001\u0000\u0000\u0000\u03d6\u03d7\u0001\u0000\u0000\u0000\u03d7"+
		"\u03d8\u0001\u0000\u0000\u0000\u03d8\u03de\u0005%\u0000\u0000\u03d9\u03db"+
		"\u0005\u0098\u0000\u0000\u03da\u03dc\u0003l6\u0000\u03db\u03da\u0001\u0000"+
		"\u0000\u0000\u03db\u03dc\u0001\u0000\u0000\u0000\u03dc\u03dd\u0001\u0000"+
		"\u0000\u0000\u03dd\u03df\u0005\u0099\u0000\u0000\u03de\u03d9\u0001\u0000"+
		"\u0000\u0000\u03de\u03df\u0001\u0000\u0000\u0000\u03df\u03e0\u0001\u0000"+
		"\u0000\u0000\u03e0\u03f7\u0003\u00a4R\u0000\u03e1\u03e2\u0005^\u0000\u0000"+
		"\u03e2\u03e3\u0005\u0098\u0000\u0000\u03e3\u03e4\u0003\u0006\u0003\u0000"+
		"\u03e4\u03e5\u0005\u0099\u0000\u0000\u03e5\u03f7\u0001\u0000\u0000\u0000"+
		"\u03e6\u03f7\u0003\u0196\u00cb\u0000\u03e7\u03f3\u0005\u0096\u0000\u0000"+
		"\u03e8\u03ed\u0003>\u001f\u0000\u03e9\u03ea\u0005\u009b\u0000\u0000\u03ea"+
		"\u03ec\u0003>\u001f\u0000\u03eb\u03e9\u0001\u0000\u0000\u0000\u03ec\u03ef"+
		"\u0001\u0000\u0000\u0000\u03ed\u03eb\u0001\u0000\u0000\u0000\u03ed\u03ee"+
		"\u0001\u0000\u0000\u0000\u03ee\u03f1\u0001\u0000\u0000\u0000\u03ef\u03ed"+
		"\u0001\u0000\u0000\u0000\u03f0\u03f2\u0005\u009b\u0000\u0000\u03f1\u03f0"+
		"\u0001\u0000\u0000\u0000\u03f1\u03f2\u0001\u0000\u0000\u0000\u03f2\u03f4"+
		"\u0001\u0000\u0000\u0000\u03f3\u03e8\u0001\u0000\u0000\u0000\u03f3\u03f4"+
		"\u0001\u0000\u0000\u0000\u03f4\u03f5\u0001\u0000\u0000\u0000\u03f5\u03f7"+
		"\u0005\u0097\u0000\u0000\u03f6\u0371\u0001\u0000\u0000\u0000\u03f6\u0372"+
		"\u0001\u0000\u0000\u0000\u03f6\u037b\u0001\u0000\u0000\u0000\u03f6\u0380"+
		"\u0001\u0000\u0000\u0000\u03f6\u0382\u0001\u0000\u0000\u0000\u03f6\u0383"+
		"\u0001\u0000\u0000\u0000\u03f6\u0384\u0001\u0000\u0000\u0000\u03f6\u0385"+
		"\u0001\u0000\u0000\u0000\u03f6\u0392\u0001\u0000\u0000\u0000\u03f6\u03b2"+
		"\u0001\u0000\u0000\u0000\u03f6\u03bc\u0001\u0000\u0000\u0000\u03f6\u03c4"+
		"\u0001\u0000\u0000\u0000\u03f6\u03c9\u0001\u0000\u0000\u0000\u03f6\u03ce"+
		"\u0001\u0000\u0000\u0000\u03f6\u03d3\u0001\u0000\u0000\u0000\u03f6\u03d6"+
		"\u0001\u0000\u0000\u0000\u03f6\u03e1\u0001\u0000\u0000\u0000\u03f6\u03e6"+
		"\u0001\u0000\u0000\u0000\u03f6\u03e7\u0001\u0000\u0000\u0000\u03f7=\u0001"+
		"\u0000\u0000\u0000\u03f8\u03f9\u0005\u0088\u0000\u0000\u03f9\u03fb\u0005"+
		"\u0098\u0000\u0000\u03fa\u03fc\u0003\u001e\u000f\u0000\u03fb\u03fa\u0001"+
		"\u0000\u0000\u0000\u03fb\u03fc\u0001\u0000\u0000\u0000\u03fc\u03fd\u0001"+
		"\u0000\u0000\u0000\u03fd\u0403\u0005\u0099\u0000\u0000\u03fe\u03ff\u0005"+
		"\u00c2\u0000\u0000\u03ff\u0403\u0003$\u0012\u0000\u0400\u0401\u0004\u001f"+
		" \u0000\u0401\u0403\u0003$\u0012\u0000\u0402\u03f8\u0001\u0000\u0000\u0000"+
		"\u0402\u03fe\u0001\u0000\u0000\u0000\u0402\u0400\u0001\u0000\u0000\u0000"+
		"\u0403?\u0001\u0000\u0000\u0000\u0404\u0409\u0003$\u0012\u0000\u0405\u0409"+
		"\u0003B!\u0000\u0406\u0407\u0005V\u0000\u0000\u0407\u0409\u0003&\u0013"+
		"\u0000\u0408\u0404\u0001\u0000\u0000\u0000\u0408\u0405\u0001\u0000\u0000"+
		"\u0000\u0408\u0406\u0001\u0000\u0000\u0000\u0409A\u0001\u0000\u0000\u0000"+
		"\u040a\u040b\u0005e\u0000\u0000\u040b\u040c\u0003,\u0016\u0000\u040cC"+
		"\u0001\u0000\u0000\u0000\u040d\u040f\u0005\u00ab\u0000\u0000\u040e\u040d"+
		"\u0001\u0000\u0000\u0000\u040e\u040f\u0001\u0000\u0000\u0000\u040f\u0410"+
		"\u0001\u0000\u0000\u0000\u0410\u0411\u0005\u009a\u0000\u0000\u0411\u0418"+
		"\u0003\u01da\u00ed\u0000\u0412\u0415\u0004\"!\u0000\u0413\u0416\u0003"+
		"\u001c\u000e\u0000\u0414\u0416\u0003d2\u0000\u0415\u0413\u0001\u0000\u0000"+
		"\u0000\u0415\u0414\u0001\u0000\u0000\u0000\u0416\u0419\u0001\u0000\u0000"+
		"\u0000\u0417\u0419\u0004\"\"\u0000\u0418\u0412\u0001\u0000\u0000\u0000"+
		"\u0418\u0417\u0001\u0000\u0000\u0000\u0419E\u0001\u0000\u0000\u0000\u041a"+
		"\u041c\u0005\u00ab\u0000\u0000\u041b\u041a\u0001\u0000\u0000\u0000\u041b"+
		"\u041c\u0001\u0000\u0000\u0000\u041c\u041d\u0001\u0000\u0000\u0000\u041d"+
		"\u041e\u0005\u0096\u0000\u0000\u041e\u0423\u0003H$\u0000\u041f\u0420\u0005"+
		"\u009b\u0000\u0000\u0420\u0422\u0003H$\u0000\u0421\u041f\u0001\u0000\u0000"+
		"\u0000\u0422\u0425\u0001\u0000\u0000\u0000\u0423\u0421\u0001\u0000\u0000"+
		"\u0000\u0423\u0424\u0001\u0000\u0000\u0000\u0424\u0426\u0001\u0000\u0000"+
		"\u0000\u0425\u0423\u0001\u0000\u0000\u0000\u0426\u0427\u0005\u0097\u0000"+
		"\u0000\u0427G\u0001\u0000\u0000\u0000\u0428\u0429\u0003\u01da\u00ed\u0000"+
		"\u0429\u042a\u0005\u009c\u0000\u0000\u042a\u042c\u0001\u0000\u0000\u0000"+
		"\u042b\u0428\u0001\u0000\u0000\u0000\u042b\u042c\u0001\u0000\u0000\u0000"+
		"\u042c\u042d\u0001\u0000\u0000\u0000\u042d\u042e\u0003$\u0012\u0000\u042e"+
		"I\u0001\u0000\u0000\u0000\u042f\u0430\u0007\u0007\u0000\u0000\u0430K\u0001"+
		"\u0000\u0000\u0000\u0431\u0436\u0003$\u0012\u0000\u0432\u0433\u0005\u009b"+
		"\u0000\u0000\u0433\u0435\u0003$\u0012\u0000\u0434\u0432\u0001\u0000\u0000"+
		"\u0000\u0435\u0438\u0001\u0000\u0000\u0000\u0436\u0434\u0001\u0000\u0000"+
		"\u0000\u0436\u0437\u0001\u0000\u0000\u0000\u0437M\u0001\u0000\u0000\u0000"+
		"\u0438\u0436\u0001\u0000\u0000\u0000\u0439\u043c\u0003P(\u0000\u043a\u043c"+
		"\u0003X,\u0000\u043b\u0439\u0001\u0000\u0000\u0000\u043b\u043a\u0001\u0000"+
		"\u0000\u0000\u043cO\u0001\u0000\u0000\u0000\u043d\u0442\u0005\u0094\u0000"+
		"\u0000\u043e\u0440\u0003R)\u0000\u043f\u0441\u0005\u009b\u0000\u0000\u0440"+
		"\u043f\u0001\u0000\u0000\u0000\u0440\u0441\u0001\u0000\u0000\u0000\u0441"+
		"\u0443\u0001\u0000\u0000\u0000\u0442\u043e\u0001\u0000\u0000\u0000\u0442"+
		"\u0443\u0001\u0000\u0000\u0000\u0443\u0444\u0001\u0000\u0000\u0000\u0444"+
		"\u0445\u0005\u0095\u0000\u0000\u0445Q\u0001\u0000\u0000\u0000\u0446\u044b"+
		"\u0003T*\u0000\u0447\u0448\u0005\u009b\u0000\u0000\u0448\u044a\u0003T"+
		"*\u0000\u0449\u0447\u0001\u0000\u0000\u0000\u044a\u044d\u0001\u0000\u0000"+
		"\u0000\u044b\u0449\u0001\u0000\u0000\u0000\u044b\u044c\u0001\u0000\u0000"+
		"\u0000\u044cS\u0001\u0000\u0000\u0000\u044d\u044b\u0001\u0000\u0000\u0000"+
		"\u044e\u0454\u0003\u01da\u00ed\u0000\u044f\u0450\u0005\u0096\u0000\u0000"+
		"\u0450\u0451\u0003$\u0012\u0000\u0451\u0452\u0005\u0097\u0000\u0000\u0452"+
		"\u0454\u0001\u0000\u0000\u0000\u0453\u044e\u0001\u0000\u0000\u0000\u0453"+
		"\u044f\u0001\u0000\u0000\u0000\u0454\u0455\u0001\u0000\u0000\u0000\u0455"+
		"\u0456\u0005\u00a8\u0000\u0000\u0456\u0457\u0003V+\u0000\u0457U\u0001"+
		"\u0000\u0000\u0000\u0458\u045b\u0003$\u0012\u0000\u0459\u045b\u0003N\'"+
		"\u0000\u045a\u0458\u0001\u0000\u0000\u0000\u045a\u0459\u0001\u0000\u0000"+
		"\u0000\u045bW\u0001\u0000\u0000\u0000\u045c\u045d\u0005\u0094\u0000\u0000"+
		"\u045d\u0462\u0003Z-\u0000\u045e\u045f\u0005\u009b\u0000\u0000\u045f\u0461"+
		"\u0003Z-\u0000\u0460\u045e\u0001\u0000\u0000\u0000\u0461\u0464\u0001\u0000"+
		"\u0000\u0000\u0462\u0460\u0001\u0000\u0000\u0000\u0462\u0463\u0001\u0000"+
		"\u0000\u0000\u0463\u0466\u0001\u0000\u0000\u0000\u0464\u0462\u0001\u0000"+
		"\u0000\u0000\u0465\u0467\u0005\u009b\u0000\u0000\u0466\u0465\u0001\u0000"+
		"\u0000\u0000\u0466\u0467\u0001\u0000\u0000\u0000\u0467\u0468\u0001\u0000"+
		"\u0000\u0000\u0468\u0469\u0005\u0095\u0000\u0000\u0469Y\u0001\u0000\u0000"+
		"\u0000\u046a\u0470\u0003&\u0013\u0000\u046b\u046c\u0005\u0094\u0000\u0000"+
		"\u046c\u046d\u0003L&\u0000\u046d\u046e\u0005\u0095\u0000\u0000\u046e\u0470"+
		"\u0001\u0000\u0000\u0000\u046f\u046a\u0001\u0000\u0000\u0000\u046f\u046b"+
		"\u0001\u0000\u0000\u0000\u0470[\u0001\u0000\u0000\u0000\u0471\u0476\u0005"+
		"\u0094\u0000\u0000\u0472\u0474\u0003^/\u0000\u0473\u0475\u0005\u009b\u0000"+
		"\u0000\u0474\u0473\u0001\u0000\u0000\u0000\u0474\u0475\u0001\u0000\u0000"+
		"\u0000\u0475\u0477\u0001\u0000\u0000\u0000\u0476\u0472\u0001\u0000\u0000"+
		"\u0000\u0476\u0477\u0001\u0000\u0000\u0000\u0477\u0478\u0001\u0000\u0000"+
		"\u0000\u0478\u0479\u0005\u0095\u0000\u0000\u0479]\u0001\u0000\u0000\u0000"+
		"\u047a\u047f\u0003`0\u0000\u047b\u047c\u0005\u009b\u0000\u0000\u047c\u047e"+
		"\u0003`0\u0000\u047d\u047b\u0001\u0000\u0000\u0000\u047e\u0481\u0001\u0000"+
		"\u0000\u0000\u047f\u047d\u0001\u0000\u0000\u0000\u047f\u0480\u0001\u0000"+
		"\u0000\u0000\u0480_\u0001\u0000\u0000\u0000\u0481\u047f\u0001\u0000\u0000"+
		"\u0000\u0482\u0488\u0003:\u001d\u0000\u0483\u0484\u0003\u01da\u00ed\u0000"+
		"\u0484\u0485\u0005\u00a8\u0000\u0000\u0485\u0486\u0003$\u0012\u0000\u0486"+
		"\u0488\u0001\u0000\u0000\u0000\u0487\u0482\u0001\u0000\u0000\u0000\u0487"+
		"\u0483\u0001\u0000\u0000\u0000\u0488a\u0001\u0000\u0000\u0000\u0489\u048a"+
		"\u0003\u01da\u00ed\u0000\u048a\u048b\u0005\u00ac\u0000\u0000\u048b\u048d"+
		"\u0001\u0000\u0000\u0000\u048c\u0489\u0001\u0000\u0000\u0000\u048c\u048d"+
		"\u0001\u0000\u0000\u0000\u048d\u0493\u0001\u0000\u0000\u0000\u048e\u048f"+
		"\u0003\u01da\u00ed\u0000\u048f\u0490\u0005\u009a\u0000\u0000\u0490\u0492"+
		"\u0001\u0000\u0000\u0000\u0491\u048e\u0001\u0000\u0000\u0000\u0492\u0495"+
		"\u0001\u0000\u0000\u0000\u0493\u0491\u0001\u0000\u0000\u0000\u0493\u0494"+
		"\u0001\u0000\u0000\u0000\u0494\u0496\u0001\u0000\u0000\u0000\u0495\u0493"+
		"\u0001\u0000\u0000\u0000\u0496\u0497\u0003\u01da\u00ed\u0000\u0497\u049f"+
		"\u0003d2\u0000\u0498\u0499\u0005\u009a\u0000\u0000\u0499\u049b\u0003\u01da"+
		"\u00ed\u0000\u049a\u049c\u0003d2\u0000\u049b\u049a\u0001\u0000\u0000\u0000"+
		"\u049b\u049c\u0001\u0000\u0000\u0000\u049c\u049e\u0001\u0000\u0000\u0000"+
		"\u049d\u0498\u0001\u0000\u0000\u0000\u049e\u04a1\u0001\u0000\u0000\u0000"+
		"\u049f\u049d\u0001\u0000\u0000\u0000\u049f\u04a0\u0001\u0000\u0000\u0000"+
		"\u04a0c\u0001\u0000\u0000\u0000\u04a1\u049f\u0001\u0000\u0000\u0000\u04a2"+
		"\u04a6\u0005\u00a9\u0000\u0000\u04a3\u04a5\u0005\u009b\u0000\u0000\u04a4"+
		"\u04a3\u0001\u0000\u0000\u0000\u04a5\u04a8\u0001\u0000\u0000\u0000\u04a6"+
		"\u04a4\u0001\u0000\u0000\u0000\u04a6\u04a7\u0001\u0000\u0000\u0000\u04a7"+
		"\u04a9\u0001\u0000\u0000\u0000\u04a8\u04a6\u0001\u0000\u0000\u0000\u04a9"+
		"\u04aa\u0005\u00aa\u0000\u0000\u04aae\u0001\u0000\u0000\u0000\u04ab\u04ad"+
		"\u0003\u0180\u00c0\u0000\u04ac\u04ab\u0001\u0000\u0000\u0000\u04ac\u04ad"+
		"\u0001\u0000\u0000\u0000\u04ad\u04b1\u0001\u0000\u0000\u0000\u04ae\u04b0"+
		"\u0007\b\u0000\u0000\u04af\u04ae\u0001\u0000\u0000\u0000\u04b0\u04b3\u0001"+
		"\u0000\u0000\u0000\u04b1\u04af\u0001\u0000\u0000\u0000\u04b1\u04b2\u0001"+
		"\u0000\u0000\u0000\u04b2\u04b4\u0001\u0000\u0000\u0000\u04b3\u04b1\u0001"+
		"\u0000\u0000\u0000\u04b4\u04b5\u0003h4\u0000\u04b5\u04b6\u0003\u0198\u00cc"+
		"\u0000\u04b6\u04b7\u0003t:\u0000\u04b7g\u0001\u0000\u0000\u0000\u04b8"+
		"\u04ba\u0003j5\u0000\u04b9\u04b8\u0001\u0000\u0000\u0000\u04b9\u04ba\u0001"+
		"\u0000\u0000\u0000\u04ba\u04bb\u0001\u0000\u0000\u0000\u04bb\u04bc\u0005"+
		"\u0098\u0000\u0000\u04bc\u04cd\u0005\u0099\u0000\u0000\u04bd\u04bf\u0003"+
		"j5\u0000\u04be\u04bd\u0001\u0000\u0000\u0000\u04be\u04bf\u0001\u0000\u0000"+
		"\u0000\u04bf\u04c0\u0001\u0000\u0000\u0000\u04c0\u04c1\u0005\u0098\u0000"+
		"\u0000\u04c1\u04c2\u0003l6\u0000\u04c2\u04c3\u0005\u0099\u0000\u0000\u04c3"+
		"\u04cd\u0001\u0000\u0000\u0000\u04c4\u04c6\u0003j5\u0000\u04c5\u04c4\u0001"+
		"\u0000\u0000\u0000\u04c5\u04c6\u0001\u0000\u0000\u0000\u04c6\u04c7\u0001"+
		"\u0000\u0000\u0000\u04c7\u04c8\u0005\u0098\u0000\u0000\u04c8\u04c9\u0003"+
		"p8\u0000\u04c9\u04ca\u0005\u0099\u0000\u0000\u04ca\u04cd\u0001\u0000\u0000"+
		"\u0000\u04cb\u04cd\u0003\u01da\u00ed\u0000\u04cc\u04b9\u0001\u0000\u0000"+
		"\u0000\u04cc\u04be\u0001\u0000\u0000\u0000\u04cc\u04c5\u0001\u0000\u0000"+
		"\u0000\u04cc\u04cb\u0001\u0000\u0000\u0000\u04cdi\u0001\u0000\u0000\u0000"+
		"\u04ce\u04d0\u0005V\u0000\u0000\u04cf\u04d1\u0005U\u0000\u0000\u04d0\u04cf"+
		"\u0001\u0000\u0000\u0000\u04d0\u04d1\u0001\u0000\u0000\u0000\u04d1\u04d2"+
		"\u0001\u0000\u0000\u0000\u04d2\u04d7\u0003\u0006\u0003\u0000\u04d3\u04d4"+
		"\u00045#\u0000\u04d4\u04d7\u0003\u0006\u0003\u0000\u04d5\u04d7\u0005r"+
		"\u0000\u0000\u04d6\u04ce\u0001\u0000\u0000\u0000\u04d6\u04d3\u0001\u0000"+
		"\u0000\u0000\u04d6\u04d5\u0001\u0000\u0000\u0000\u04d7k\u0001\u0000\u0000"+
		"\u0000\u04d8\u04dd\u0003n7\u0000\u04d9\u04da\u0005\u009b\u0000\u0000\u04da"+
		"\u04dc\u0003n7\u0000\u04db\u04d9\u0001\u0000\u0000\u0000\u04dc\u04df\u0001"+
		"\u0000\u0000\u0000\u04dd\u04db\u0001\u0000\u0000\u0000\u04dd\u04de\u0001"+
		"\u0000\u0000\u0000\u04dem\u0001\u0000\u0000\u0000\u04df\u04dd\u0001\u0000"+
		"\u0000\u0000\u04e0\u04e2\u0003\u0180\u00c0\u0000\u04e1\u04e0\u0001\u0000"+
		"\u0000\u0000\u04e1\u04e2\u0001\u0000\u0000\u0000\u04e2\u04e4\u0001\u0000"+
		"\u0000\u0000\u04e3\u04e5\u0003\u013e\u009f\u0000\u04e4\u04e3\u0001\u0000"+
		"\u0000\u0000\u04e4\u04e5\u0001\u0000\u0000\u0000\u04e5\u04e6\u0001\u0000"+
		"\u0000\u0000\u04e6\u04e7\u0003\u0006\u0003\u0000\u04e7\u04ea\u0003\u01da"+
		"\u00ed\u0000\u04e8\u04e9\u0005\u00a8\u0000\u0000\u04e9\u04eb\u0003$\u0012"+
		"\u0000\u04ea\u04e8\u0001\u0000\u0000\u0000\u04ea\u04eb\u0001\u0000\u0000"+
		"\u0000\u04eb\u04f4\u0001\u0000\u0000\u0000\u04ec\u04ee\u0003\u0180\u00c0"+
		"\u0000\u04ed\u04ec\u0001\u0000\u0000\u0000\u04ed\u04ee\u0001\u0000\u0000"+
		"\u0000\u04ee\u04ef\u0001\u0000\u0000\u0000\u04ef\u04f0\u0005P\u0000\u0000"+
		"\u04f0\u04f1\u0003\u0006\u0003\u0000\u04f1\u04f2\u0003\u01da\u00ed\u0000"+
		"\u04f2\u04f4\u0001\u0000\u0000\u0000\u04f3\u04e1\u0001\u0000\u0000\u0000"+
		"\u04f3\u04ed\u0001\u0000\u0000\u0000\u04f4o\u0001\u0000\u0000\u0000\u04f5"+
		"\u04fa\u0003r9\u0000\u04f6\u04f7\u0005\u009b\u0000\u0000\u04f7\u04f9\u0003"+
		"r9\u0000\u04f8\u04f6\u0001\u0000\u0000\u0000\u04f9\u04fc\u0001\u0000\u0000"+
		"\u0000\u04fa\u04f8\u0001\u0000\u0000\u0000\u04fa\u04fb\u0001\u0000\u0000"+
		"\u0000\u04fbq\u0001\u0000\u0000\u0000\u04fc\u04fa\u0001\u0000\u0000\u0000"+
		"\u04fd\u04ff\u0003\u0180\u00c0\u0000\u04fe\u04fd\u0001\u0000\u0000\u0000"+
		"\u04fe\u04ff\u0001\u0000\u0000\u0000\u04ff\u0501\u0001\u0000\u0000\u0000"+
		"\u0500\u0502\u0003\u013e\u009f\u0000\u0501\u0500\u0001\u0000\u0000\u0000"+
		"\u0501\u0502\u0001\u0000\u0000\u0000\u0502\u0503\u0001\u0000\u0000\u0000"+
		"\u0503\u0504\u0003\u01da\u00ed\u0000\u0504s\u0001\u0000\u0000\u0000\u0505"+
		"\u050a\u0003@ \u0000\u0506\u0507\u0005V\u0000\u0000\u0507\u050a\u0003"+
		"&\u0013\u0000\u0508\u050a\u0003\u00a4R\u0000\u0509\u0505\u0001\u0000\u0000"+
		"\u0000\u0509\u0506\u0001\u0000\u0000\u0000\u0509\u0508\u0001\u0000\u0000"+
		"\u0000\u050au\u0001\u0000\u0000\u0000\u050b\u050c\u0003x<\u0000\u050c"+
		"\u050d\u0003z=\u0000\u050dw\u0001\u0000\u0000\u0000\u050e\u0510\u0005"+
		"6\u0000\u0000\u050f\u0511\u0003\u0006\u0003\u0000\u0510\u050f\u0001\u0000"+
		"\u0000\u0000\u0510\u0511\u0001\u0000\u0000\u0000\u0511\u0512\u0001\u0000"+
		"\u0000\u0000\u0512\u0513\u0003\u01da\u00ed\u0000\u0513\u0514\u0005<\u0000"+
		"\u0000\u0514\u0515\u0003$\u0012\u0000\u0515y\u0001\u0000\u0000\u0000\u0516"+
		"\u0518\u0003|>\u0000\u0517\u0516\u0001\u0000\u0000\u0000\u0518\u051b\u0001"+
		"\u0000\u0000\u0000\u0519\u0517\u0001\u0000\u0000\u0000\u0519\u051a\u0001"+
		"\u0000\u0000\u0000\u051a\u051c\u0001\u0000\u0000\u0000\u051b\u0519\u0001"+
		"\u0000\u0000\u0000\u051c\u051e\u0003\u0088D\u0000\u051d\u051f\u0003\u008a"+
		"E\u0000\u051e\u051d\u0001\u0000\u0000\u0000\u051e\u051f\u0001\u0000\u0000"+
		"\u0000\u051f{\u0001\u0000\u0000\u0000\u0520\u0526\u0003x<\u0000\u0521"+
		"\u0526\u0003~?\u0000\u0522\u0526\u0003\u0080@\u0000\u0523\u0526\u0003"+
		"\u0082A\u0000\u0524\u0526\u0003\u0084B\u0000\u0525\u0520\u0001\u0000\u0000"+
		"\u0000\u0525\u0521\u0001\u0000\u0000\u0000\u0525\u0522\u0001\u0000\u0000"+
		"\u0000\u0525\u0523\u0001\u0000\u0000\u0000\u0525\u0524\u0001\u0000\u0000"+
		"\u0000\u0526}\u0001\u0000\u0000\u0000\u0527\u0528\u0005C\u0000\u0000\u0528"+
		"\u0529\u0003\u01da\u00ed\u0000\u0529\u052a\u0005\u00a8\u0000\u0000\u052a"+
		"\u052b\u0003$\u0012\u0000\u052b\u007f\u0001\u0000\u0000\u0000\u052c\u052d"+
		"\u0005u\u0000\u0000\u052d\u052e\u0003$\u0012\u0000\u052e\u0081\u0001\u0000"+
		"\u0000\u0000\u052f\u0531\u0005B\u0000\u0000\u0530\u0532\u0003\u0006\u0003"+
		"\u0000\u0531\u0530\u0001\u0000\u0000\u0000\u0531\u0532\u0001\u0000\u0000"+
		"\u0000\u0532\u0533\u0001\u0000\u0000\u0000\u0533\u0534\u0003\u01da\u00ed"+
		"\u0000\u0534\u0535\u0005<\u0000\u0000\u0535\u0536\u0003$\u0012\u0000\u0536"+
		"\u0537\u0005K\u0000\u0000\u0537\u0538\u0003$\u0012\u0000\u0538\u0539\u0005"+
		",\u0000\u0000\u0539\u053c\u0003$\u0012\u0000\u053a\u053b\u0005@\u0000"+
		"\u0000\u053b\u053d\u0003\u01da\u00ed\u0000\u053c\u053a\u0001\u0000\u0000"+
		"\u0000\u053c\u053d\u0001\u0000\u0000\u0000\u053d\u0083\u0001\u0000\u0000"+
		"\u0000\u053e\u053f\u0005M\u0000\u0000\u053f\u0544\u0003\u0086C\u0000\u0540"+
		"\u0541\u0005\u009b\u0000\u0000\u0541\u0543\u0003\u0086C\u0000\u0542\u0540"+
		"\u0001\u0000\u0000\u0000\u0543\u0546\u0001\u0000\u0000\u0000\u0544\u0542"+
		"\u0001\u0000\u0000\u0000\u0544\u0545\u0001\u0000\u0000\u0000\u0545\u0085"+
		"\u0001\u0000\u0000\u0000\u0546\u0544\u0001\u0000\u0000\u0000\u0547\u0549"+
		"\u0003$\u0012\u0000\u0548\u054a\u0007\t\u0000\u0000\u0549\u0548\u0001"+
		"\u0000\u0000\u0000\u0549\u054a\u0001\u0000\u0000\u0000\u054a\u0087\u0001"+
		"\u0000\u0000\u0000\u054b\u054c\u0005[\u0000\u0000\u054c\u0553\u0003$\u0012"+
		"\u0000\u054d\u054e\u00059\u0000\u0000\u054e\u054f\u0003$\u0012\u0000\u054f"+
		"\u0550\u0005\u001a\u0000\u0000\u0550\u0551\u0003$\u0012\u0000\u0551\u0553"+
		"\u0001\u0000\u0000\u0000\u0552\u054b\u0001\u0000\u0000\u0000\u0552\u054d"+
		"\u0001\u0000\u0000\u0000\u0553\u0089\u0001\u0000\u0000\u0000\u0554\u0555"+
		"\u0005@\u0000\u0000\u0555\u0556\u0003\u01da\u00ed\u0000\u0556\u0557\u0003"+
		"z=\u0000\u0557\u008b\u0001\u0000\u0000\u0000\u0558\u055d\u0003\u0098L"+
		"\u0000\u0559\u055d\u0003\u008eG\u0000\u055a\u055b\u0004F$\u0000\u055b"+
		"\u055d\u0003\u009aM\u0000\u055c\u0558\u0001\u0000\u0000\u0000\u055c\u0559"+
		"\u0001\u0000\u0000\u0000\u055c\u055a\u0001\u0000\u0000\u0000\u055d\u008d"+
		"\u0001\u0000\u0000\u0000\u055e\u055f\u0003\u00a6S\u0000\u055f\u0560\u0005"+
		"\u009d\u0000\u0000\u0560\u0566\u0001\u0000\u0000\u0000\u0561\u0562\u0003"+
		"\u00aeW\u0000\u0562\u0563\u0005\u009d\u0000\u0000\u0563\u0566\u0001\u0000"+
		"\u0000\u0000\u0564\u0566\u0003\u0090H\u0000\u0565\u055e\u0001\u0000\u0000"+
		"\u0000\u0565\u0561\u0001\u0000\u0000\u0000\u0565\u0564\u0001\u0000\u0000"+
		"\u0000\u0566\u008f\u0001\u0000\u0000\u0000\u0567\u0568\u0003\u0092I\u0000"+
		"\u0568\u0569\u0003\u0096K\u0000\u0569\u0091\u0001\u0000\u0000\u0000\u056a"+
		"\u056c\u0003\u0180\u00c0\u0000\u056b\u056a\u0001\u0000\u0000\u0000\u056b"+
		"\u056c\u0001\u0000\u0000\u0000\u056c\u056e\u0001\u0000\u0000\u0000\u056d"+
		"\u056f\u0003\u0094J\u0000\u056e\u056d\u0001\u0000\u0000\u0000\u056e\u056f"+
		"\u0001\u0000\u0000\u0000\u056f\u0570\u0001\u0000\u0000\u0000\u0570\u0571"+
		"\u0003\u0132\u0099\u0000\u0571\u0573\u0003\u01da\u00ed\u0000\u0572\u0574"+
		"\u0003\u0102\u0081\u0000\u0573\u0572\u0001\u0000\u0000\u0000\u0573\u0574"+
		"\u0001\u0000\u0000\u0000\u0574\u0575\u0001\u0000\u0000\u0000\u0575\u0577"+
		"\u0005\u0098\u0000\u0000\u0576\u0578\u0003\u0138\u009c\u0000\u0577\u0576"+
		"\u0001\u0000\u0000\u0000\u0577\u0578\u0001\u0000\u0000\u0000\u0578\u0579"+
		"\u0001\u0000\u0000\u0000\u0579\u057b\u0005\u0099\u0000\u0000\u057a\u057c"+
		"\u0003\u010c\u0086\u0000\u057b\u057a\u0001\u0000\u0000\u0000\u057b\u057c"+
		"\u0001\u0000\u0000\u0000\u057c\u0093\u0001\u0000\u0000\u0000\u057d\u057f"+
		"\u0007\n\u0000\u0000\u057e\u057d\u0001\u0000\u0000\u0000\u057f\u0580\u0001"+
		"\u0000\u0000\u0000\u0580\u057e\u0001\u0000\u0000\u0000\u0580\u0581\u0001"+
		"\u0000\u0000\u0000\u0581\u0095\u0001\u0000\u0000\u0000\u0582\u0589\u0003"+
		"\u00a4R\u0000\u0583\u0584\u0003\u0198\u00cc\u0000\u0584\u0585\u0003@ "+
		"\u0000\u0585\u0586\u0005\u009d\u0000\u0000\u0586\u0589\u0001\u0000\u0000"+
		"\u0000\u0587\u0589\u0005\u009d\u0000\u0000\u0588\u0582\u0001\u0000\u0000"+
		"\u0000\u0588\u0583\u0001\u0000\u0000\u0000\u0588\u0587\u0001\u0000\u0000"+
		"\u0000\u0589\u0097\u0001\u0000\u0000\u0000\u058a\u058b\u0003\u01da\u00ed"+
		"\u0000\u058b\u058c\u0005\u009c\u0000\u0000\u058c\u058d\u0003\u008cF\u0000"+
		"\u058d\u0099\u0001\u0000\u0000\u0000\u058e\u0591\u0003\u00a4R\u0000\u058f"+
		"\u0591\u0003\u009cN\u0000\u0590\u058e\u0001\u0000\u0000\u0000\u0590\u058f"+
		"\u0001\u0000\u0000\u0000\u0591\u009b\u0001\u0000\u0000\u0000\u0592\u062c"+
		"\u0005\u009d\u0000\u0000\u0593\u0594\u0003$\u0012\u0000\u0594\u0595\u0005"+
		"\u009d\u0000\u0000\u0595\u062c\u0001\u0000\u0000\u0000\u0596\u0597\u0005"+
		":\u0000\u0000\u0597\u0598\u0005\u0098\u0000\u0000\u0598\u0599\u0003$\u0012"+
		"\u0000\u0599\u059a\u0005\u0099\u0000\u0000\u059a\u059e\u0003\u00b0X\u0000"+
		"\u059b\u059c\u0005*\u0000\u0000\u059c\u059f\u0003\u00b0X\u0000\u059d\u059f"+
		"\u0004N%\u0000\u059e\u059b\u0001\u0000\u0000\u0000\u059e\u059d\u0001\u0000"+
		"\u0000\u0000\u059f\u062c\u0001\u0000\u0000\u0000\u05a0\u05a1\u0005c\u0000"+
		"\u0000\u05a1\u05a2\u0005\u0098\u0000\u0000\u05a2\u05a3\u0003\u009eO\u0000"+
		"\u05a3\u05a4\u0005\u0099\u0000\u0000\u05a4\u05a8\u0005\u0094\u0000\u0000"+
		"\u05a5\u05a7\u0003\u00b2Y\u0000\u05a6\u05a5\u0001\u0000\u0000\u0000\u05a7"+
		"\u05aa\u0001\u0000\u0000\u0000\u05a8\u05a6\u0001\u0000\u0000\u0000\u05a8"+
		"\u05a9\u0001\u0000\u0000\u0000\u05a9\u05ab\u0001\u0000\u0000\u0000\u05aa"+
		"\u05a8\u0001\u0000\u0000\u0000\u05ab\u05ac\u0005\u0095\u0000\u0000\u05ac"+
		"\u062c\u0001\u0000\u0000\u0000\u05ad\u05ae\u0005v\u0000\u0000\u05ae\u05af"+
		"\u0005\u0098\u0000\u0000\u05af\u05b0\u0003$\u0012\u0000\u05b0\u05b1\u0005"+
		"\u0099\u0000\u0000\u05b1\u05b2\u0003\u009aM\u0000\u05b2\u062c\u0001\u0000"+
		"\u0000\u0000\u05b3\u05b4\u0005\'\u0000\u0000\u05b4\u05b5\u0003\u009aM"+
		"\u0000\u05b5\u05b6\u0005v\u0000\u0000\u05b6\u05b7\u0005\u0098\u0000\u0000"+
		"\u05b7\u05b8\u0003$\u0012\u0000\u05b8\u05b9\u0005\u0099\u0000\u0000\u05b9"+
		"\u05ba\u0005\u009d\u0000\u0000\u05ba\u062c\u0001\u0000\u0000\u0000\u05bb"+
		"\u05bc\u00054\u0000\u0000\u05bc\u05be\u0005\u0098\u0000\u0000\u05bd\u05bf"+
		"\u0003\u00dam\u0000\u05be\u05bd\u0001\u0000\u0000\u0000\u05be\u05bf\u0001"+
		"\u0000\u0000\u0000\u05bf\u05c0\u0001\u0000\u0000\u0000\u05c0\u05c2\u0005"+
		"\u009d\u0000\u0000\u05c1\u05c3\u0003$\u0012\u0000\u05c2\u05c1\u0001\u0000"+
		"\u0000\u0000\u05c2\u05c3\u0001\u0000\u0000\u0000\u05c3\u05c4\u0001\u0000"+
		"\u0000\u0000\u05c4\u05c6\u0005\u009d\u0000\u0000\u05c5\u05c7\u0003\u00dc"+
		"n\u0000\u05c6\u05c5\u0001\u0000\u0000\u0000\u05c6\u05c7\u0001\u0000\u0000"+
		"\u0000\u05c7\u05c8\u0001\u0000\u0000\u0000\u05c8\u05c9\u0005\u0099\u0000"+
		"\u0000\u05c9\u062c\u0003\u009aM\u0000\u05ca\u05cc\u0005\u0016\u0000\u0000"+
		"\u05cb\u05ca\u0001\u0000\u0000\u0000\u05cb\u05cc\u0001\u0000\u0000\u0000"+
		"\u05cc\u05cd\u0001\u0000\u0000\u0000\u05cd\u05ce\u00055\u0000\u0000\u05ce"+
		"\u05cf\u0005\u0098\u0000\u0000\u05cf\u05d0\u0003\u00a0P\u0000\u05d0\u05d1"+
		"\u0005<\u0000\u0000\u05d1\u05d2\u0003$\u0012\u0000\u05d2\u05d3\u0005\u0099"+
		"\u0000\u0000\u05d3\u05d4\u0003\u009aM\u0000\u05d4\u062c\u0001\u0000\u0000"+
		"\u0000\u05d5\u05d7\u0005\u0016\u0000\u0000\u05d6\u05d5\u0001\u0000\u0000"+
		"\u0000\u05d6\u05d7\u0001\u0000\u0000\u0000\u05d7\u05d8\u0001\u0000\u0000"+
		"\u0000\u05d8\u05d9\u00055\u0000\u0000\u05d9\u05da\u0005\u0098\u0000\u0000"+
		"\u05da\u05db\u0003\u00a2Q\u0000\u05db\u05dc\u0005<\u0000\u0000\u05dc\u05dd"+
		"\u0003$\u0012\u0000\u05dd\u05de\u0005\u0099\u0000\u0000\u05de\u05df\u0003"+
		"\u009aM\u0000\u05df\u062c\u0001\u0000\u0000\u0000\u05e0\u05e2\u0005\u0019"+
		"\u0000\u0000\u05e1\u05e3\u0003\u01da\u00ed\u0000\u05e2\u05e1\u0001\u0000"+
		"\u0000\u0000\u05e2\u05e3\u0001\u0000\u0000\u0000\u05e3\u05e4\u0001\u0000"+
		"\u0000\u0000\u05e4\u062c\u0005\u009d\u0000\u0000\u05e5\u05e7\u0005\"\u0000"+
		"\u0000\u05e6\u05e8\u0003\u01da\u00ed\u0000\u05e7\u05e6\u0001\u0000\u0000"+
		"\u0000\u05e7\u05e8\u0001\u0000\u0000\u0000\u05e8\u05e9\u0001\u0000\u0000"+
		"\u0000\u05e9\u062c\u0005\u009d\u0000\u0000\u05ea\u05ef\u00058\u0000\u0000"+
		"\u05eb\u05f0\u0003\u01da\u00ed\u0000\u05ec\u05ed\u0005\u001c\u0000\u0000"+
		"\u05ed\u05f0\u0003$\u0012\u0000\u05ee\u05f0\u0005$\u0000\u0000\u05ef\u05eb"+
		"\u0001\u0000\u0000\u0000\u05ef\u05ec\u0001\u0000\u0000\u0000\u05ef\u05ee"+
		"\u0001\u0000\u0000\u0000\u05f0\u05f1\u0001\u0000\u0000\u0000\u05f1\u062c"+
		"\u0005\u009d\u0000\u0000\u05f2\u05f7\u0005X\u0000\u0000\u05f3\u05f5\u0005"+
		"V\u0000\u0000\u05f4\u05f3\u0001\u0000\u0000\u0000\u05f4\u05f5\u0001\u0000"+
		"\u0000\u0000\u05f5\u05f6\u0001\u0000\u0000\u0000\u05f6\u05f8\u0003$\u0012"+
		"\u0000\u05f7\u05f4\u0001\u0000\u0000\u0000\u05f7\u05f8\u0001\u0000\u0000"+
		"\u0000\u05f8\u05f9\u0001\u0000\u0000\u0000\u05f9\u062c\u0005\u009d\u0000"+
		"\u0000\u05fa\u05fc\u0005e\u0000\u0000\u05fb\u05fd\u0003$\u0012\u0000\u05fc"+
		"\u05fb\u0001\u0000\u0000\u0000\u05fc\u05fd\u0001\u0000\u0000\u0000\u05fd"+
		"\u05fe\u0001\u0000\u0000\u0000\u05fe\u062c\u0005\u009d\u0000\u0000\u05ff"+
		"\u0600\u0005g\u0000\u0000\u0600\u0606\u0003\u00a4R\u0000\u0601\u0603\u0003"+
		"\u00deo\u0000\u0602\u0604\u0003\u00e6s\u0000\u0603\u0602\u0001\u0000\u0000"+
		"\u0000\u0603\u0604\u0001\u0000\u0000\u0000\u0604\u0607\u0001\u0000\u0000"+
		"\u0000\u0605\u0607\u0003\u00e6s\u0000\u0606\u0601\u0001\u0000\u0000\u0000"+
		"\u0606\u0605\u0001\u0000\u0000\u0000\u0607\u062c\u0001\u0000\u0000\u0000"+
		"\u0608\u0609\u0005\u001f\u0000\u0000\u0609\u062c\u0003\u00a4R\u0000\u060a"+
		"\u060b\u0005k\u0000\u0000\u060b\u062c\u0003\u00a4R\u0000\u060c\u060d\u0005"+
		"D\u0000\u0000\u060d\u060e\u0005\u0098\u0000\u0000\u060e\u060f\u0003$\u0012"+
		"\u0000\u060f\u0610\u0005\u0099\u0000\u0000\u0610\u0611\u0003\u009aM\u0000"+
		"\u0611\u062c\u0001\u0000\u0000\u0000\u0612\u0614\u0005\u0016\u0000\u0000"+
		"\u0613\u0612\u0001\u0000\u0000\u0000\u0613\u0614\u0001\u0000\u0000\u0000"+
		"\u0614\u0615\u0001\u0000\u0000\u0000\u0615\u0616\u0005o\u0000\u0000\u0616"+
		"\u0617\u0005\u0098\u0000\u0000\u0617\u0618\u0003\u00e8t\u0000\u0618\u0619"+
		"\u0005\u0099\u0000\u0000\u0619\u061a\u0003\u009aM\u0000\u061a\u062c\u0001"+
		"\u0000\u0000\u0000\u061b\u061f\u0005w\u0000\u0000\u061c\u061d\u0005X\u0000"+
		"\u0000\u061d\u0620\u0003$\u0012\u0000\u061e\u0620\u0005\u0019\u0000\u0000"+
		"\u061f\u061c\u0001\u0000\u0000\u0000\u061f\u061e\u0001\u0000\u0000\u0000"+
		"\u0620\u0621\u0001\u0000\u0000\u0000\u0621\u062c\u0005\u009d\u0000\u0000"+
		"\u0622\u0623\u0005m\u0000\u0000\u0623\u062c\u0003\u00a4R\u0000\u0624\u0625"+
		"\u00052\u0000\u0000\u0625\u0626\u0005\u0098\u0000\u0000\u0626\u0627\u0003"+
		"\u018c\u00c6\u0000\u0627\u0628\u0003\u018e\u00c7\u0000\u0628\u0629\u0005"+
		"\u0099\u0000\u0000\u0629\u062a\u0003\u009aM\u0000\u062a\u062c\u0001\u0000"+
		"\u0000\u0000\u062b\u0592\u0001\u0000\u0000\u0000\u062b\u0593\u0001\u0000"+
		"\u0000\u0000\u062b\u0596\u0001\u0000\u0000\u0000\u062b\u05a0\u0001\u0000"+
		"\u0000\u0000\u062b\u05ad\u0001\u0000\u0000\u0000\u062b\u05b3\u0001\u0000"+
		"\u0000\u0000\u062b\u05bb\u0001\u0000\u0000\u0000\u062b\u05cb\u0001\u0000"+
		"\u0000\u0000\u062b\u05d6\u0001\u0000\u0000\u0000\u062b\u05e0\u0001\u0000"+
		"\u0000\u0000\u062b\u05e5\u0001\u0000\u0000\u0000\u062b\u05ea\u0001\u0000"+
		"\u0000\u0000\u062b\u05f2\u0001\u0000\u0000\u0000\u062b\u05fa\u0001\u0000"+
		"\u0000\u0000\u062b\u05ff\u0001\u0000\u0000\u0000\u062b\u0608\u0001\u0000"+
		"\u0000\u0000\u062b\u060a\u0001\u0000\u0000\u0000\u062b\u060c\u0001\u0000"+
		"\u0000\u0000\u062b\u0613\u0001\u0000\u0000\u0000\u062b\u061b\u0001\u0000"+
		"\u0000\u0000\u062b\u0622\u0001\u0000\u0000\u0000\u062b\u0624\u0001\u0000"+
		"\u0000\u0000\u062c\u009d\u0001\u0000\u0000\u0000\u062d\u0636\u0003$\u0012"+
		"\u0000\u062e\u0631\u0003\"\u0011\u0000\u062f\u0630\u0005\u009b\u0000\u0000"+
		"\u0630\u0632\u0003\"\u0011\u0000\u0631\u062f\u0001\u0000\u0000\u0000\u0632"+
		"\u0633\u0001\u0000\u0000\u0000\u0633\u0631\u0001\u0000\u0000\u0000\u0633"+
		"\u0634\u0001\u0000\u0000\u0000\u0634\u0636\u0001\u0000\u0000\u0000\u0635"+
		"\u062d\u0001\u0000\u0000\u0000\u0635\u062e\u0001\u0000\u0000\u0000\u0636"+
		"\u009f\u0001\u0000\u0000\u0000\u0637\u0639\u0005V\u0000\u0000\u0638\u063a"+
		"\u0005U\u0000\u0000\u0639\u0638\u0001\u0000\u0000\u0000\u0639\u063a\u0001"+
		"\u0000\u0000\u0000\u063a\u063e\u0001\u0000\u0000\u0000\u063b\u063c\u0005"+
		"U\u0000\u0000\u063c\u063e\u0005V\u0000\u0000\u063d\u0637\u0001\u0000\u0000"+
		"\u0000\u063d\u063b\u0001\u0000\u0000\u0000\u063d\u063e\u0001\u0000\u0000"+
		"\u0000\u063e\u063f\u0001\u0000\u0000\u0000\u063f\u0640\u0003\u00a8T\u0000"+
		"\u0640\u0641\u0003\u01da\u00ed\u0000\u0641\u00a1\u0001\u0000\u0000\u0000"+
		"\u0642\u0643\u0005p\u0000\u0000\u0643\u0647\u0003\u00d4j\u0000\u0644\u0645"+
		"\u0004Q&\u0000\u0645\u0647\u0003$\u0012\u0000\u0646\u0642\u0001\u0000"+
		"\u0000\u0000\u0646\u0644\u0001\u0000\u0000\u0000\u0647\u00a3\u0001\u0000"+
		"\u0000\u0000\u0648\u064a\u0005\u0094\u0000\u0000\u0649\u064b\u0003\u00d8"+
		"l\u0000\u064a\u0649\u0001\u0000\u0000\u0000\u064a\u064b\u0001\u0000\u0000"+
		"\u0000\u064b\u064c\u0001\u0000\u0000\u0000\u064c\u064d\u0005\u0095\u0000"+
		"\u0000\u064d\u00a5\u0001\u0000\u0000\u0000\u064e\u0650\u0005\u0016\u0000"+
		"\u0000\u064f\u064e\u0001\u0000\u0000\u0000\u064f\u0650\u0001\u0000\u0000"+
		"\u0000\u0650\u0651\u0001\u0000\u0000\u0000\u0651\u0653\u0005o\u0000\u0000"+
		"\u0652\u064f\u0001\u0000\u0000\u0000\u0652\u0653\u0001\u0000\u0000\u0000"+
		"\u0653\u0655\u0001\u0000\u0000\u0000\u0654\u0656\u0005\u0086\u0000\u0000"+
		"\u0655\u0654\u0001\u0000\u0000\u0000\u0655\u0656\u0001\u0000\u0000\u0000"+
		"\u0656\u065b\u0001\u0000\u0000\u0000\u0657\u0659\u0005V\u0000\u0000\u0658"+
		"\u065a\u0005U\u0000\u0000\u0659\u0658\u0001\u0000\u0000\u0000\u0659\u065a"+
		"\u0001\u0000\u0000\u0000\u065a\u065c\u0001\u0000\u0000\u0000\u065b\u0657"+
		"\u0001\u0000\u0000\u0000\u065b\u065c\u0001\u0000\u0000\u0000\u065c\u065d"+
		"\u0001\u0000\u0000\u0000\u065d\u065e\u0003\u00a8T\u0000\u065e\u0665\u0003"+
		"\u00aaU\u0000\u065f\u0660\u0005\u009b\u0000\u0000\u0660\u0661\u0003\u00aa"+
		"U\u0000\u0661\u0662\u0004S\'\u0000\u0662\u0664\u0001\u0000\u0000\u0000"+
		"\u0663\u065f\u0001\u0000\u0000\u0000\u0664\u0667\u0001\u0000\u0000\u0000"+
		"\u0665\u0663\u0001\u0000\u0000\u0000\u0665\u0666\u0001\u0000\u0000\u0000"+
		"\u0666\u066d\u0001\u0000\u0000\u0000\u0667\u0665\u0001\u0000\u0000\u0000"+
		"\u0668\u0669\u00052\u0000\u0000\u0669\u066a\u0003\u018c\u00c6\u0000\u066a"+
		"\u066b\u0003\u018e\u00c7\u0000\u066b\u066d\u0001\u0000\u0000\u0000\u066c"+
		"\u0652\u0001\u0000\u0000\u0000\u066c\u0668\u0001\u0000\u0000\u0000\u066d"+
		"\u00a7\u0001\u0000\u0000\u0000\u066e\u0672\u0005p\u0000\u0000\u066f\u0670"+
		"\u0004T(\u0000\u0670\u0672\u0003\u0006\u0003\u0000\u0671\u066e\u0001\u0000"+
		"\u0000\u0000\u0671\u066f\u0001\u0000\u0000\u0000\u0672\u00a9\u0001\u0000"+
		"\u0000\u0000\u0673\u0679\u0003\u01da\u00ed\u0000\u0674\u0676\u0005\u00a8"+
		"\u0000\u0000\u0675\u0677\u0005V\u0000\u0000\u0676\u0675\u0001\u0000\u0000"+
		"\u0000\u0676\u0677\u0001\u0000\u0000\u0000\u0677\u0678\u0001\u0000\u0000"+
		"\u0000\u0678\u067a\u0003\u00acV\u0000\u0679\u0674\u0001\u0000\u0000\u0000"+
		"\u0679\u067a\u0001\u0000\u0000\u0000\u067a\u00ab\u0001\u0000\u0000\u0000"+
		"\u067b\u067e\u0003$\u0012\u0000\u067c\u067e\u0003\u0166\u00b3\u0000\u067d"+
		"\u067b\u0001\u0000\u0000\u0000\u067d\u067c\u0001\u0000\u0000\u0000\u067e"+
		"\u00ad\u0001\u0000\u0000\u0000\u067f\u0680\u0005!\u0000\u0000\u0680\u0681"+
		"\u0003\u0006\u0003\u0000\u0681\u0682\u0003\u0128\u0094\u0000\u0682\u00af"+
		"\u0001\u0000\u0000\u0000\u0683\u0686\u0003\u00a4R\u0000\u0684\u0686\u0003"+
		"\u009cN\u0000\u0685\u0683\u0001\u0000\u0000\u0000\u0685\u0684\u0001\u0000"+
		"\u0000\u0000\u0686\u00b1\u0001\u0000\u0000\u0000\u0687\u0689\u0003\u00b4"+
		"Z\u0000\u0688\u0687\u0001\u0000\u0000\u0000\u0689\u068a\u0001\u0000\u0000"+
		"\u0000\u068a\u0688\u0001\u0000\u0000\u0000\u068a\u068b\u0001\u0000\u0000"+
		"\u0000\u068b\u068c\u0001\u0000\u0000\u0000\u068c\u068d\u0003\u00d8l\u0000"+
		"\u068d\u00b3\u0001\u0000\u0000\u0000\u068e\u068f\u0005\u001c\u0000\u0000"+
		"\u068f\u0691\u0003\u00be_\u0000\u0690\u0692\u0003\u00b6[\u0000\u0691\u0690"+
		"\u0001\u0000\u0000\u0000\u0691\u0692\u0001\u0000\u0000\u0000\u0692\u0693"+
		"\u0001\u0000\u0000\u0000\u0693\u0694\u0005\u009c\u0000\u0000\u0694\u0698"+
		"\u0001\u0000\u0000\u0000\u0695\u0696\u0005$\u0000\u0000\u0696\u0698\u0005"+
		"\u009c\u0000\u0000\u0697\u068e\u0001\u0000\u0000\u0000\u0697\u0695\u0001"+
		"\u0000\u0000\u0000\u0698\u00b5\u0001\u0000\u0000\u0000\u0699\u069a\u0005"+
		"t\u0000\u0000\u069a\u069b\u0003$\u0012\u0000\u069b\u00b7\u0001\u0000\u0000"+
		"\u0000\u069c\u06a1\u0003\u00ba]\u0000\u069d\u069e\u0005\u0083\u0000\u0000"+
		"\u069e\u06a0\u0003\u00ba]\u0000\u069f\u069d\u0001\u0000\u0000\u0000\u06a0"+
		"\u06a3\u0001\u0000\u0000\u0000\u06a1\u069f\u0001\u0000\u0000\u0000\u06a1"+
		"\u06a2\u0001\u0000\u0000\u0000\u06a2\u00b9\u0001\u0000\u0000\u0000\u06a3"+
		"\u06a1\u0001\u0000\u0000\u0000\u06a4\u06a9\u0003\u00bc^\u0000\u06a5\u06a6"+
		"\u0005y\u0000\u0000\u06a6\u06a8\u0003\u00bc^\u0000\u06a7\u06a5\u0001\u0000"+
		"\u0000\u0000\u06a8\u06ab\u0001\u0000\u0000\u0000\u06a9\u06a7\u0001\u0000"+
		"\u0000\u0000\u06a9\u06aa\u0001\u0000\u0000\u0000\u06aa\u00bb\u0001\u0000"+
		"\u0000\u0000\u06ab\u06a9\u0001\u0000\u0000\u0000\u06ac\u06ad\u0005\u0081"+
		"\u0000\u0000\u06ad\u06b3\u0003\u00bc^\u0000\u06ae\u06b3\u0003\u00c4b\u0000"+
		"\u06af\u06b0\u0004^)\u0000\u06b0\u06b1\u0004^*\u0000\u06b1\u06b3\u0003"+
		"0\u0018\u0000\u06b2\u06ac\u0001\u0000\u0000\u0000\u06b2\u06ae\u0001\u0000"+
		"\u0000\u0000\u06b2\u06af\u0001\u0000\u0000\u0000\u06b3\u00bd\u0001\u0000"+
		"\u0000\u0000\u06b4\u06b9\u0003\u00c0`\u0000\u06b5\u06b6\u0005\u0083\u0000"+
		"\u0000\u06b6\u06b8\u0003\u00c0`\u0000\u06b7\u06b5\u0001\u0000\u0000\u0000"+
		"\u06b8\u06bb\u0001\u0000\u0000\u0000\u06b9\u06b7\u0001\u0000\u0000\u0000"+
		"\u06b9\u06ba\u0001\u0000\u0000\u0000\u06ba\u00bf\u0001\u0000\u0000\u0000"+
		"\u06bb\u06b9\u0001\u0000\u0000\u0000\u06bc\u06c1\u0003\u00c2a\u0000\u06bd"+
		"\u06be\u0005y\u0000\u0000\u06be\u06c0\u0003\u00c2a\u0000\u06bf\u06bd\u0001"+
		"\u0000\u0000\u0000\u06c0\u06c3\u0001\u0000\u0000\u0000\u06c1\u06bf\u0001"+
		"\u0000\u0000\u0000\u06c1\u06c2\u0001\u0000\u0000\u0000\u06c2\u00c1\u0001"+
		"\u0000\u0000\u0000\u06c3\u06c1\u0001\u0000\u0000\u0000\u06c4\u06c5\u0005"+
		"\u0081\u0000\u0000\u06c5\u06cb\u0003\u00c2a\u0000\u06c6\u06cb\u0003\u00c4"+
		"b\u0000\u06c7\u06c8\u0004a+\u0000\u06c8\u06c9\u0004a,\u0000\u06c9\u06cb"+
		"\u0003,\u0016\u0000\u06ca\u06c4\u0001\u0000\u0000\u0000\u06ca\u06c6\u0001"+
		"\u0000\u0000\u0000\u06ca\u06c7\u0001\u0000\u0000\u0000\u06cb\u00c3\u0001"+
		"\u0000\u0000\u0000\u06cc\u06cd\u0005\u0098\u0000\u0000\u06cd\u06ce\u0003"+
		"\u00b8\\\u0000\u06ce\u06cf\u0005\u0099\u0000\u0000\u06cf\u06f4\u0001\u0000"+
		"\u0000\u0000\u06d0\u06d1\u0005p\u0000\u0000\u06d1\u06f4\u0003\u00d2i\u0000"+
		"\u06d2\u06d3\u0004b-\u0000\u06d3\u06d5\u0003\u0006\u0003\u0000\u06d4\u06d6"+
		"\u0003\u00c6c\u0000\u06d5\u06d4\u0001\u0000\u0000\u0000\u06d5\u06d6\u0001"+
		"\u0000\u0000\u0000\u06d6\u06d8\u0001\u0000\u0000\u0000\u06d7\u06d9\u0003"+
		"\u00d0h\u0000\u06d8\u06d7\u0001\u0000\u0000\u0000\u06d8\u06d9\u0001\u0000"+
		"\u0000\u0000\u06d9\u06f4\u0001\u0000\u0000\u0000\u06da\u06db\u0004b.\u0000"+
		"\u06db\u06dd\u0003\u00c6c\u0000\u06dc\u06de\u0003\u00d0h\u0000\u06dd\u06dc"+
		"\u0001\u0000\u0000\u0000\u06dd\u06de\u0001\u0000\u0000\u0000\u06de\u06f4"+
		"\u0001\u0000\u0000\u0000\u06df\u06eb\u0005\u0096\u0000\u0000\u06e0\u06e5"+
		"\u0003\u00ceg\u0000\u06e1\u06e2\u0005\u009b\u0000\u0000\u06e2\u06e4\u0003"+
		"\u00ceg\u0000\u06e3\u06e1\u0001\u0000\u0000\u0000\u06e4\u06e7\u0001\u0000"+
		"\u0000\u0000\u06e5\u06e3\u0001\u0000\u0000\u0000\u06e5\u06e6\u0001\u0000"+
		"\u0000\u0000\u06e6\u06e9\u0001\u0000\u0000\u0000\u06e7\u06e5\u0001\u0000"+
		"\u0000\u0000\u06e8\u06ea\u0005\u009b\u0000\u0000\u06e9\u06e8\u0001\u0000"+
		"\u0000\u0000\u06e9\u06ea\u0001\u0000\u0000\u0000\u06ea\u06ec\u0001\u0000"+
		"\u0000\u0000\u06eb\u06e0\u0001\u0000\u0000\u0000\u06eb\u06ec\u0001\u0000"+
		"\u0000\u0000\u06ec\u06ed\u0001\u0000\u0000\u0000\u06ed\u06ef\u0005\u0097"+
		"\u0000\u0000\u06ee\u06f0\u0003\u00d0h\u0000\u06ef\u06ee\u0001\u0000\u0000"+
		"\u0000\u06ef\u06f0\u0001\u0000\u0000\u0000\u06f0\u06f4\u0001\u0000\u0000"+
		"\u0000\u06f1\u06f2\u0007\u0003\u0000\u0000\u06f2\u06f4\u00030\u0018\u0000"+
		"\u06f3\u06cc\u0001\u0000\u0000\u0000\u06f3\u06d0\u0001\u0000\u0000\u0000"+
		"\u06f3\u06d2\u0001\u0000\u0000\u0000\u06f3\u06da\u0001\u0000\u0000\u0000"+
		"\u06f3\u06df\u0001\u0000\u0000\u0000\u06f3\u06f1\u0001\u0000\u0000\u0000"+
		"\u06f4\u00c5\u0001\u0000\u0000\u0000\u06f5\u06f7\u0003\u00c8d\u0000\u06f6"+
		"\u06f8\u0003\u00cae\u0000\u06f7\u06f6\u0001\u0000\u0000\u0000\u06f7\u06f8"+
		"\u0001\u0000\u0000\u0000\u06f8\u06fb\u0001\u0000\u0000\u0000\u06f9\u06fb"+
		"\u0003\u00cae\u0000\u06fa\u06f5\u0001\u0000\u0000\u0000\u06fa\u06f9\u0001"+
		"\u0000\u0000\u0000\u06fb\u00c7\u0001\u0000\u0000\u0000\u06fc\u0705\u0005"+
		"\u0098\u0000\u0000\u06fd\u0702\u0003\u00ccf\u0000\u06fe\u06ff\u0005\u009b"+
		"\u0000\u0000\u06ff\u0701\u0003\u00ccf\u0000\u0700\u06fe\u0001\u0000\u0000"+
		"\u0000\u0701\u0704\u0001\u0000\u0000\u0000\u0702\u0700\u0001\u0000\u0000"+
		"\u0000\u0702\u0703\u0001\u0000\u0000\u0000\u0703\u0706\u0001\u0000\u0000"+
		"\u0000\u0704\u0702\u0001\u0000\u0000\u0000\u0705\u06fd\u0001\u0000\u0000"+
		"\u0000\u0705\u0706\u0001\u0000\u0000\u0000\u0706\u0707\u0001\u0000\u0000"+
		"\u0000\u0707\u0708\u0005\u0099\u0000\u0000\u0708\u00c9\u0001\u0000\u0000"+
		"\u0000\u0709\u0715\u0005\u0094\u0000\u0000\u070a\u070f\u0003\u00ccf\u0000"+
		"\u070b\u070c\u0005\u009b\u0000\u0000\u070c\u070e\u0003\u00ccf\u0000\u070d"+
		"\u070b\u0001\u0000\u0000\u0000\u070e\u0711\u0001\u0000\u0000\u0000\u070f"+
		"\u070d\u0001\u0000\u0000\u0000\u070f\u0710\u0001\u0000\u0000\u0000\u0710"+
		"\u0713\u0001\u0000\u0000\u0000\u0711\u070f\u0001\u0000\u0000\u0000\u0712"+
		"\u0714\u0005\u009b\u0000\u0000\u0713\u0712\u0001\u0000\u0000\u0000\u0713"+
		"\u0714\u0001\u0000\u0000\u0000\u0714\u0716\u0001\u0000\u0000\u0000\u0715"+
		"\u070a\u0001\u0000\u0000\u0000\u0715\u0716\u0001\u0000\u0000\u0000\u0716"+
		"\u0717\u0001\u0000\u0000\u0000\u0717\u0718\u0005\u0095\u0000\u0000\u0718"+
		"\u00cb\u0001\u0000\u0000\u0000\u0719\u071e\u0003\u01da\u00ed\u0000\u071a"+
		"\u071b\u0005\u009a\u0000\u0000\u071b\u071d\u0003\u01da\u00ed\u0000\u071c"+
		"\u071a\u0001\u0000\u0000\u0000\u071d\u0720\u0001\u0000\u0000\u0000\u071e"+
		"\u071c\u0001\u0000\u0000\u0000\u071e\u071f\u0001\u0000\u0000\u0000\u071f"+
		"\u0721\u0001\u0000\u0000\u0000\u0720\u071e\u0001\u0000\u0000\u0000\u0721"+
		"\u0722\u0005\u009c\u0000\u0000\u0722\u0724\u0001\u0000\u0000\u0000\u0723"+
		"\u0719\u0001\u0000\u0000\u0000\u0723\u0724\u0001\u0000\u0000\u0000\u0724"+
		"\u0725\u0001\u0000\u0000\u0000\u0725\u0726\u0003\u00b8\\\u0000\u0726\u00cd"+
		"\u0001\u0000\u0000\u0000\u0727\u0729\u0005\u00c2\u0000\u0000\u0728\u072a"+
		"\u0003\u00b8\\\u0000\u0729\u0728\u0001\u0000\u0000\u0000\u0729\u072a\u0001"+
		"\u0000\u0000\u0000\u072a\u072d\u0001\u0000\u0000\u0000\u072b\u072d\u0003"+
		"\u00b8\\\u0000\u072c\u0727\u0001\u0000\u0000\u0000\u072c\u072b\u0001\u0000"+
		"\u0000\u0000\u072d\u00cf\u0001\u0000\u0000\u0000\u072e\u072f\u0004h/\u0000"+
		"\u072f\u0733\u0003\u00d6k\u0000\u0730\u0731\u0004h0\u0000\u0731\u0733"+
		"\u0003\u00d4j\u0000\u0732\u072e\u0001\u0000\u0000\u0000\u0732\u0730\u0001"+
		"\u0000\u0000\u0000\u0733\u00d1\u0001\u0000\u0000\u0000\u0734\u0737\u0003"+
		"\u00d6k\u0000\u0735\u0737\u0003\u00d4j\u0000\u0736\u0734\u0001\u0000\u0000"+
		"\u0000\u0736\u0735\u0001\u0000\u0000\u0000\u0737\u00d3\u0001\u0000\u0000"+
		"\u0000\u0738\u0739\u0005\u0098\u0000\u0000\u0739\u073c\u0003\u00d2i\u0000"+
		"\u073a\u073b\u0005\u009b\u0000\u0000\u073b\u073d\u0003\u00d2i\u0000\u073c"+
		"\u073a\u0001\u0000\u0000\u0000\u073d\u073e\u0001\u0000\u0000\u0000\u073e"+
		"\u073c\u0001\u0000\u0000\u0000\u073e\u073f\u0001\u0000\u0000\u0000\u073f"+
		"\u0740\u0001\u0000\u0000\u0000\u0740\u0741\u0005\u0099\u0000\u0000\u0741"+
		"\u00d5\u0001\u0000\u0000\u0000\u0742\u0743\u0003\u01da\u00ed\u0000\u0743"+
		"\u00d7\u0001\u0000\u0000\u0000\u0744\u0746\u0003\u008cF\u0000\u0745\u0744"+
		"\u0001\u0000\u0000\u0000\u0746\u0747\u0001\u0000\u0000\u0000\u0747\u0745"+
		"\u0001\u0000\u0000\u0000\u0747\u0748\u0001\u0000\u0000\u0000\u0748\u00d9"+
		"\u0001\u0000\u0000\u0000\u0749\u0753\u0003\u00a6S\u0000\u074a\u074f\u0003"+
		"$\u0012\u0000\u074b\u074c\u0005\u009b\u0000\u0000\u074c\u074e\u0003$\u0012"+
		"\u0000\u074d\u074b\u0001\u0000\u0000\u0000\u074e\u0751\u0001\u0000\u0000"+
		"\u0000\u074f\u074d\u0001\u0000\u0000\u0000\u074f\u0750\u0001\u0000\u0000"+
		"\u0000\u0750\u0753\u0001\u0000\u0000\u0000\u0751\u074f\u0001\u0000\u0000"+
		"\u0000\u0752\u0749\u0001\u0000\u0000\u0000\u0752\u074a\u0001\u0000\u0000"+
		"\u0000\u0753\u00db\u0001\u0000\u0000\u0000\u0754\u0759\u0003$\u0012\u0000"+
		"\u0755\u0756\u0005\u009b\u0000\u0000\u0756\u0758\u0003$\u0012\u0000\u0757"+
		"\u0755\u0001\u0000\u0000\u0000\u0758\u075b\u0001\u0000\u0000\u0000\u0759"+
		"\u0757\u0001\u0000\u0000\u0000\u0759\u075a\u0001\u0000\u0000\u0000\u075a"+
		"\u00dd\u0001\u0000\u0000\u0000\u075b\u0759\u0001\u0000\u0000\u0000\u075c"+
		"\u0760\u0003\u00e0p\u0000\u075d\u075f\u0003\u00e0p\u0000\u075e\u075d\u0001"+
		"\u0000\u0000\u0000\u075f\u0762\u0001\u0000\u0000\u0000\u0760\u075e\u0001"+
		"\u0000\u0000\u0000\u0760\u0761\u0001\u0000\u0000\u0000\u0761\u0764\u0001"+
		"\u0000\u0000\u0000\u0762\u0760\u0001\u0000\u0000\u0000\u0763\u0765\u0003"+
		"\u00e2q\u0000\u0764\u0763\u0001\u0000\u0000\u0000\u0764\u0765\u0001\u0000"+
		"\u0000\u0000\u0765\u0768\u0001\u0000\u0000\u0000\u0766\u0768\u0003\u00e2"+
		"q\u0000\u0767\u075c\u0001\u0000\u0000\u0000\u0767\u0766\u0001\u0000\u0000"+
		"\u0000\u0768\u00df\u0001\u0000\u0000\u0000\u0769\u076a\u0005\u001d\u0000"+
		"\u0000\u076a\u076b\u0005\u0098\u0000\u0000\u076b\u076d\u0003\u001a\r\u0000"+
		"\u076c\u076e\u0003\u01da\u00ed\u0000\u076d\u076c\u0001\u0000\u0000\u0000"+
		"\u076d\u076e\u0001\u0000\u0000\u0000\u076e\u076f\u0001\u0000\u0000\u0000"+
		"\u076f\u0771\u0005\u0099\u0000\u0000\u0770\u0772\u0003\u00e4r\u0000\u0771"+
		"\u0770\u0001\u0000\u0000\u0000\u0771\u0772\u0001\u0000\u0000\u0000\u0772"+
		"\u0773\u0001\u0000\u0000\u0000\u0773\u0774\u0003\u00a4R\u0000\u0774\u00e1"+
		"\u0001\u0000\u0000\u0000\u0775\u0777\u0005\u001d\u0000\u0000\u0776\u0778"+
		"\u0003\u00e4r\u0000\u0777\u0776\u0001\u0000\u0000\u0000\u0777\u0778\u0001"+
		"\u0000\u0000\u0000\u0778\u0779\u0001\u0000\u0000\u0000\u0779\u077a\u0003"+
		"\u00a4R\u0000\u077a\u00e3\u0001\u0000\u0000\u0000\u077b\u077c\u0005t\u0000"+
		"\u0000\u077c\u077d\u0005\u0098\u0000\u0000\u077d\u077e\u0003$\u0012\u0000"+
		"\u077e\u077f\u0005\u0099\u0000\u0000\u077f\u00e5\u0001\u0000\u0000\u0000"+
		"\u0780\u0781\u00051\u0000\u0000\u0781\u0782\u0003\u00a4R\u0000\u0782\u00e7"+
		"\u0001\u0000\u0000\u0000\u0783\u0786\u0003\u00a6S\u0000\u0784\u0786\u0003"+
		"$\u0012\u0000\u0785\u0783\u0001\u0000\u0000\u0000\u0785\u0784\u0001\u0000"+
		"\u0000\u0000\u0786\u00e9\u0001\u0000\u0000\u0000\u0787\u0788\u0005G\u0000"+
		"\u0000\u0788\u0789\u0003\u00eew\u0000\u0789\u078b\u0003\u00f0x\u0000\u078a"+
		"\u078c\u0005\u009d\u0000\u0000\u078b\u078a\u0001\u0000\u0000\u0000\u078b"+
		"\u078c\u0001\u0000\u0000\u0000\u078c\u00eb\u0001\u0000\u0000\u0000\u078d"+
		"\u078e\u0005G\u0000\u0000\u078e\u078f\u0003\u00eew\u0000\u078f\u0791\u0005"+
		"\u009d\u0000\u0000\u0790\u0792\u0003\u00f2y\u0000\u0791\u0790\u0001\u0000"+
		"\u0000\u0000\u0791\u0792\u0001\u0000\u0000\u0000\u0792\u0794\u0001\u0000"+
		"\u0000\u0000\u0793\u0795\u0003\u00f6{\u0000\u0794\u0793\u0001\u0000\u0000"+
		"\u0000\u0794\u0795\u0001\u0000\u0000\u0000\u0795\u0797\u0001\u0000\u0000"+
		"\u0000\u0796\u0798\u0003\u00fa}\u0000\u0797\u0796\u0001\u0000\u0000\u0000"+
		"\u0797\u0798\u0001\u0000\u0000\u0000\u0798\u00ed\u0001\u0000\u0000\u0000"+
		"\u0799\u079e\u0003\u01da\u00ed\u0000\u079a\u079b\u0005\u009a\u0000\u0000"+
		"\u079b\u079d\u0003\u01da\u00ed\u0000\u079c\u079a\u0001\u0000\u0000\u0000"+
		"\u079d\u07a0\u0001\u0000\u0000\u0000\u079e\u079c\u0001\u0000\u0000\u0000"+
		"\u079e\u079f\u0001\u0000\u0000\u0000\u079f\u00ef\u0001\u0000\u0000\u0000"+
		"\u07a0\u079e\u0001\u0000\u0000\u0000\u07a1\u07a3\u0005\u0094\u0000\u0000"+
		"\u07a2\u07a4\u0003\u00f2y\u0000\u07a3\u07a2\u0001\u0000\u0000\u0000\u07a3"+
		"\u07a4\u0001\u0000\u0000\u0000\u07a4\u07a6\u0001\u0000\u0000\u0000\u07a5"+
		"\u07a7\u0003\u00f6{\u0000\u07a6\u07a5\u0001\u0000\u0000\u0000\u07a6\u07a7"+
		"\u0001\u0000\u0000\u0000\u07a7\u07a9\u0001\u0000\u0000\u0000\u07a8\u07aa"+
		"\u0003\u00fa}\u0000\u07a9\u07a8\u0001\u0000\u0000\u0000\u07a9\u07aa\u0001"+
		"\u0000\u0000\u0000\u07aa\u07ab\u0001\u0000\u0000\u0000\u07ab\u07ac\u0005"+
		"\u0095\u0000\u0000\u07ac\u00f1\u0001\u0000\u0000\u0000\u07ad\u07af\u0003"+
		"\u00f4z\u0000\u07ae\u07ad\u0001\u0000\u0000\u0000\u07af\u07b0\u0001\u0000"+
		"\u0000\u0000\u07b0\u07ae\u0001\u0000\u0000\u0000\u07b0\u07b1\u0001\u0000"+
		"\u0000\u0000\u07b1\u00f3\u0001\u0000\u0000\u0000\u07b2\u07b3\u0005/\u0000"+
		"\u0000\u07b3\u07b4\u0005\u0011\u0000\u0000\u07b4\u07b5\u0003\u01da\u00ed"+
		"\u0000\u07b5\u07b6\u0005\u009d\u0000\u0000\u07b6\u00f5\u0001\u0000\u0000"+
		"\u0000\u07b7\u07b9\u0003\u00f8|\u0000\u07b8\u07b7\u0001\u0000\u0000\u0000"+
		"\u07b9\u07ba\u0001\u0000\u0000\u0000\u07ba\u07b8\u0001\u0000\u0000\u0000"+
		"\u07ba\u07bb\u0001\u0000\u0000\u0000\u07bb\u00f7\u0001\u0000\u0000\u0000"+
		"\u07bc\u07be\u0005~\u0000\u0000\u07bd\u07bc\u0001\u0000\u0000\u0000\u07bd"+
		"\u07be\u0001\u0000\u0000\u0000\u07be\u07bf\u0001\u0000\u0000\u0000\u07bf"+
		"\u07c1\u0005o\u0000\u0000\u07c0\u07c2\u0005m\u0000\u0000\u07c1\u07c0\u0001"+
		"\u0000\u0000\u0000\u07c1\u07c2\u0001\u0000\u0000\u0000\u07c2\u07c3\u0001"+
		"\u0000\u0000\u0000\u07c3\u07c4\u0003\u01da\u00ed\u0000\u07c4\u07c5\u0005"+
		"\u00a8\u0000\u0000\u07c5\u07c6\u0003\u0006\u0003\u0000\u07c6\u07c7\u0005"+
		"\u009d\u0000\u0000\u07c7\u07db\u0001\u0000\u0000\u0000\u07c8\u07ca\u0005"+
		"~\u0000\u0000\u07c9\u07c8\u0001\u0000\u0000\u0000\u07c9\u07ca\u0001\u0000"+
		"\u0000\u0000\u07ca\u07cb\u0001\u0000\u0000\u0000\u07cb\u07cc\u0005o\u0000"+
		"\u0000\u07cc\u07cd\u0003\u0004\u0002\u0000\u07cd\u07ce\u0005\u009d\u0000"+
		"\u0000\u07ce\u07db\u0001\u0000\u0000\u0000\u07cf\u07d1\u0005~\u0000\u0000"+
		"\u07d0\u07cf\u0001\u0000\u0000\u0000\u07d0\u07d1\u0001\u0000\u0000\u0000"+
		"\u07d1\u07d2\u0001\u0000\u0000\u0000\u07d2\u07d3\u0005o\u0000\u0000\u07d3"+
		"\u07d5\u0005`\u0000\u0000\u07d4\u07d6\u0005m\u0000\u0000\u07d5\u07d4\u0001"+
		"\u0000\u0000\u0000\u07d5\u07d6\u0001\u0000\u0000\u0000\u07d6\u07d7\u0001"+
		"\u0000\u0000\u0000\u07d7\u07d8\u0003\u0004\u0002\u0000\u07d8\u07d9\u0005"+
		"\u009d\u0000\u0000\u07d9\u07db\u0001\u0000\u0000\u0000\u07da\u07bd\u0001"+
		"\u0000\u0000\u0000\u07da\u07c9\u0001\u0000\u0000\u0000\u07da\u07d0\u0001"+
		"\u0000\u0000\u0000\u07db\u00f9\u0001\u0000\u0000\u0000\u07dc\u07de\u0003"+
		"\u00fc~\u0000\u07dd\u07dc\u0001\u0000\u0000\u0000\u07de\u07df\u0001\u0000"+
		"\u0000\u0000\u07df\u07dd\u0001\u0000\u0000\u0000\u07df\u07e0\u0001\u0000"+
		"\u0000\u0000\u07e0\u00fb\u0001\u0000\u0000\u0000\u07e1\u07e4\u0003\u00ea"+
		"u\u0000\u07e2\u07e4\u0003\u00fe\u007f\u0000\u07e3\u07e1\u0001\u0000\u0000"+
		"\u0000\u07e3\u07e2\u0001\u0000\u0000\u0000\u07e4\u00fd\u0001\u0000\u0000"+
		"\u0000\u07e5\u07e7\u0003\u0180\u00c0\u0000\u07e6\u07e5\u0001\u0000\u0000"+
		"\u0000\u07e6\u07e7\u0001\u0000\u0000\u0000\u07e7\u07e9\u0001\u0000\u0000"+
		"\u0000\u07e8\u07ea\u0003\u0120\u0090\u0000\u07e9\u07e8\u0001\u0000\u0000"+
		"\u0000\u07e9\u07ea\u0001\u0000\u0000\u0000\u07ea\u07f2\u0001\u0000\u0000"+
		"\u0000\u07eb\u07f3\u0003\u01ae\u00d7\u0000\u07ec\u07f3\u0003\u01b2\u00d9"+
		"\u0000\u07ed\u07f3\u0003\u01b0\u00d8\u0000\u07ee\u07f3\u0003\u01b8\u00dc"+
		"\u0000\u07ef\u07f3\u0003\u01ba\u00dd\u0000\u07f0\u07f3\u0003\u01bc\u00de"+
		"\u0000\u07f1\u07f3\u0003\u01be\u00df\u0000\u07f2\u07eb\u0001\u0000\u0000"+
		"\u0000\u07f2\u07ec\u0001\u0000\u0000\u0000\u07f2\u07ed\u0001\u0000\u0000"+
		"\u0000\u07f2\u07ee\u0001\u0000\u0000\u0000\u07f2\u07ef\u0001\u0000\u0000"+
		"\u0000\u07f2\u07f0\u0001\u0000\u0000\u0000\u07f2\u07f1\u0001\u0000\u0000"+
		"\u0000\u07f3\u00ff\u0001\u0000\u0000\u0000\u07f4\u07f5\u0003\u01da\u00ed"+
		"\u0000\u07f5\u07f6\u0005\u00ac\u0000\u0000\u07f6\u07f8\u0003\u01da\u00ed"+
		"\u0000\u07f7\u07f9\u0003\u001c\u000e\u0000\u07f8\u07f7\u0001\u0000\u0000"+
		"\u0000\u07f8\u07f9\u0001\u0000\u0000\u0000\u07f9\u0101\u0001\u0000\u0000"+
		"\u0000\u07fa\u07fb\u0005\u00a9\u0000\u0000\u07fb\u0800\u0003\u0104\u0082"+
		"\u0000\u07fc\u07fd\u0005\u009b\u0000\u0000\u07fd\u07ff\u0003\u0104\u0082"+
		"\u0000\u07fe\u07fc\u0001\u0000\u0000\u0000\u07ff\u0802\u0001\u0000\u0000"+
		"\u0000\u0800\u07fe\u0001\u0000\u0000\u0000\u0800\u0801\u0001\u0000\u0000"+
		"\u0000\u0801\u0803\u0001\u0000\u0000\u0000\u0802\u0800\u0001\u0000\u0000"+
		"\u0000\u0803\u0804\u0005\u00aa\u0000\u0000\u0804\u0103\u0001\u0000\u0000"+
		"\u0000\u0805\u0807\u0003\u0180\u00c0\u0000\u0806\u0805\u0001\u0000\u0000"+
		"\u0000\u0806\u0807\u0001\u0000\u0000\u0000\u0807\u0808\u0001\u0000\u0000"+
		"\u0000\u0808\u0809\u0003\u01da\u00ed\u0000\u0809\u0105\u0001\u0000\u0000"+
		"\u0000\u080a\u080b\u0005\u009c\u0000\u0000\u080b\u080d\u0003\u001a\r\u0000"+
		"\u080c\u080e\u0003\u0108\u0084\u0000\u080d\u080c\u0001\u0000\u0000\u0000"+
		"\u080d\u080e\u0001\u0000\u0000\u0000\u080e\u0813\u0001\u0000\u0000\u0000"+
		"\u080f\u0810\u0005\u009b\u0000\u0000\u0810\u0812\u0003\u0004\u0002\u0000"+
		"\u0811\u080f\u0001\u0000\u0000\u0000\u0812\u0815\u0001\u0000\u0000\u0000"+
		"\u0813\u0811\u0001\u0000\u0000\u0000\u0813\u0814\u0001\u0000\u0000\u0000"+
		"\u0814\u0107\u0001\u0000\u0000\u0000\u0815\u0813\u0001\u0000\u0000\u0000"+
		"\u0816\u0818\u0005\u0098\u0000\u0000\u0817\u0819\u0003\u001e\u000f\u0000"+
		"\u0818\u0817\u0001\u0000\u0000\u0000\u0818\u0819\u0001\u0000\u0000\u0000"+
		"\u0819\u081a\u0001\u0000\u0000\u0000\u081a\u081b\u0005\u0099\u0000\u0000"+
		"\u081b\u0109\u0001\u0000\u0000\u0000\u081c\u0821\u0003\u0004\u0002\u0000"+
		"\u081d\u081e\u0005\u009b\u0000\u0000\u081e\u0820\u0003\u0004\u0002\u0000"+
		"\u081f\u081d\u0001\u0000\u0000\u0000\u0820\u0823\u0001\u0000\u0000\u0000"+
		"\u0821\u081f\u0001\u0000\u0000\u0000\u0821\u0822\u0001\u0000\u0000\u0000"+
		"\u0822\u010b\u0001\u0000\u0000\u0000\u0823\u0821\u0001\u0000\u0000\u0000"+
		"\u0824\u0826\u0003\u010e\u0087\u0000\u0825\u0824\u0001\u0000\u0000\u0000"+
		"\u0826\u0827\u0001\u0000\u0000\u0000\u0827\u0825\u0001\u0000\u0000\u0000"+
		"\u0827\u0828\u0001\u0000\u0000\u0000\u0828\u010d\u0001\u0000\u0000\u0000"+
		"\u0829\u082a\u0005u\u0000\u0000\u082a\u082b\u0003\u01da\u00ed\u0000\u082b"+
		"\u082c\u0005\u009c\u0000\u0000\u082c\u082d\u0003\u0110\u0088\u0000\u082d"+
		"\u010f\u0001\u0000\u0000\u0000\u082e\u0833\u0003\u0112\u0089\u0000\u082f"+
		"\u0830\u0005\u009b\u0000\u0000\u0830\u0832\u0003\u0112\u0089\u0000\u0831"+
		"\u082f\u0001\u0000\u0000\u0000\u0832\u0835\u0001\u0000\u0000\u0000\u0833"+
		"\u0831\u0001\u0000\u0000\u0000\u0833\u0834\u0001\u0000\u0000\u0000\u0834"+
		"\u0111\u0001\u0000\u0000\u0000\u0835\u0833\u0001\u0000\u0000\u0000\u0836"+
		"\u0838\u0005 \u0000\u0000\u0837\u0839\u0005\u00ab\u0000\u0000\u0838\u0837"+
		"\u0001\u0000\u0000\u0000\u0838\u0839\u0001\u0000\u0000\u0000\u0839\u0842"+
		"\u0001\u0000\u0000\u0000\u083a\u0842\u0005b\u0000\u0000\u083b\u0842\u0005"+
		"$\u0000\u0000\u083c\u0842\u0003\u0118\u008c\u0000\u083d\u083e\u0005x\u0000"+
		"\u0000\u083e\u083f\u0005V\u0000\u0000\u083f\u0842\u0005b\u0000\u0000\u0840"+
		"\u0842\u0003\u0006\u0003\u0000\u0841\u0836\u0001\u0000\u0000\u0000\u0841"+
		"\u083a\u0001\u0000\u0000\u0000\u0841\u083b\u0001\u0000\u0000\u0000\u0841"+
		"\u083c\u0001\u0000\u0000\u0000\u0841\u083d\u0001\u0000\u0000\u0000\u0841"+
		"\u0840\u0001\u0000\u0000\u0000\u0842\u0113\u0001\u0000\u0000\u0000\u0843"+
		"\u084b\u0003\u001a\r\u0000\u0844\u0846\u0005 \u0000\u0000\u0845\u0847"+
		"\u0005\u00ab\u0000\u0000\u0846\u0845\u0001\u0000\u0000\u0000\u0846\u0847"+
		"\u0001\u0000\u0000\u0000\u0847\u084b\u0001\u0000\u0000\u0000\u0848\u084b"+
		"\u0005b\u0000\u0000\u0849\u084b\u0005l\u0000\u0000\u084a\u0843\u0001\u0000"+
		"\u0000\u0000\u084a\u0844\u0001\u0000\u0000\u0000\u084a\u0848\u0001\u0000"+
		"\u0000\u0000\u084a\u0849\u0001\u0000\u0000\u0000\u084b\u0115\u0001\u0000"+
		"\u0000\u0000\u084c\u0851\u0003\u0004\u0002\u0000\u084d\u084e\u0005\u009b"+
		"\u0000\u0000\u084e\u0850\u0003\u0004\u0002\u0000\u084f\u084d\u0001\u0000"+
		"\u0000\u0000\u0850\u0853\u0001\u0000\u0000\u0000\u0851\u084f\u0001\u0000"+
		"\u0000\u0000\u0851\u0852\u0001\u0000\u0000\u0000\u0852\u0117\u0001\u0000"+
		"\u0000\u0000\u0853\u0851\u0001\u0000\u0000\u0000\u0854\u0855\u0005H\u0000"+
		"\u0000\u0855\u0856\u0005\u0098\u0000\u0000\u0856\u0857\u0005\u0099\u0000"+
		"\u0000\u0857\u0119\u0001\u0000\u0000\u0000\u0858\u085a\u0005\u0094\u0000"+
		"\u0000\u0859\u085b\u0003\u011c\u008e\u0000\u085a\u0859\u0001\u0000\u0000"+
		"\u0000\u085a\u085b\u0001\u0000\u0000\u0000\u085b\u085c\u0001\u0000\u0000"+
		"\u0000\u085c\u085d\u0005\u0095\u0000\u0000\u085d\u011b\u0001\u0000\u0000"+
		"\u0000\u085e\u0860\u0003\u011e\u008f\u0000\u085f\u085e\u0001\u0000\u0000"+
		"\u0000\u0860\u0861\u0001\u0000\u0000\u0000\u0861\u085f\u0001\u0000\u0000"+
		"\u0000\u0861\u0862\u0001\u0000\u0000\u0000\u0862\u011d\u0001\u0000\u0000"+
		"\u0000\u0863\u0865\u0003\u0180\u00c0\u0000\u0864\u0863\u0001\u0000\u0000"+
		"\u0000\u0864\u0865\u0001\u0000\u0000\u0000\u0865\u0867\u0001\u0000\u0000"+
		"\u0000\u0866\u0868\u0003\u0120\u0090\u0000\u0867\u0866\u0001\u0000\u0000"+
		"\u0000\u0867\u0868\u0001\u0000\u0000\u0000\u0868\u086b\u0001\u0000\u0000"+
		"\u0000\u0869\u086c\u0003\u0124\u0092\u0000\u086a\u086c\u0003\u01ca\u00e5"+
		"\u0000\u086b\u0869\u0001\u0000\u0000\u0000\u086b\u086a\u0001\u0000\u0000"+
		"\u0000\u086c\u011f\u0001\u0000\u0000\u0000\u086d\u086f\u0003\u0122\u0091"+
		"\u0000\u086e\u086d\u0001\u0000\u0000\u0000\u086f\u0870\u0001\u0000\u0000"+
		"\u0000\u0870\u086e\u0001\u0000\u0000\u0000\u0870\u0871\u0001\u0000\u0000"+
		"\u0000\u0871\u0121\u0001\u0000\u0000\u0000\u0872\u0873\u0007\u000b\u0000"+
		"\u0000\u0873\u0123\u0001\u0000\u0000\u0000\u0874\u088f\u0003\u01b6\u00db"+
		"\u0000\u0875\u088f\u0003\u01b0\u00d8\u0000\u0876\u088f\u0003\u01b2\u00d9"+
		"\u0000\u0877\u088f\u0003\u01c6\u00e3\u0000\u0878\u0879\u0004\u00921\u0000"+
		"\u0879\u087a\u0004\u00922\u0000\u087a\u088f\u0003\u0126\u0093\u0000\u087b"+
		"\u088f\u0003\u01c0\u00e0\u0000\u087c\u087d\u0003\u0156\u00ab\u0000\u087d"+
		"\u087e\u0003\u015a\u00ad\u0000\u087e\u088f\u0001\u0000\u0000\u0000\u087f"+
		"\u088f\u0003\u01cc\u00e6\u0000\u0880\u0881\u0005r\u0000\u0000\u0881\u088f"+
		"\u0003\u01ce\u00e7\u0000\u0882\u0886\u0005r\u0000\u0000\u0883\u0884\u0003"+
		"\u0004\u0002\u0000\u0884\u0885\u0005\u009a\u0000\u0000\u0885\u0887\u0001"+
		"\u0000\u0000\u0000\u0886\u0883\u0001\u0000\u0000\u0000\u0886\u0887\u0001"+
		"\u0000\u0000\u0000\u0887\u0888\u0001\u0000\u0000\u0000\u0888\u088f\u0003"+
		"\u01d2\u00e9\u0000\u0889\u088f\u0003\u01ae\u00d7\u0000\u088a\u088f\u0003"+
		"\u01b8\u00dc\u0000\u088b\u088f\u0003\u01ba\u00dd\u0000\u088c\u088f\u0003"+
		"\u01bc\u00de\u0000\u088d\u088f\u0003\u01be\u00df\u0000\u088e\u0874\u0001"+
		"\u0000\u0000\u0000\u088e\u0875\u0001\u0000\u0000\u0000\u088e\u0876\u0001"+
		"\u0000\u0000\u0000\u088e\u0877\u0001\u0000\u0000\u0000\u088e\u0878\u0001"+
		"\u0000\u0000\u0000\u088e\u087b\u0001\u0000\u0000\u0000\u088e\u087c\u0001"+
		"\u0000\u0000\u0000\u088e\u087f\u0001\u0000\u0000\u0000\u088e\u0880\u0001"+
		"\u0000\u0000\u0000\u088e\u0882\u0001\u0000\u0000\u0000\u088e\u0889\u0001"+
		"\u0000\u0000\u0000\u088e\u088a\u0001\u0000\u0000\u0000\u088e\u088b\u0001"+
		"\u0000\u0000\u0000\u088e\u088c\u0001\u0000\u0000\u0000\u088e\u088d\u0001"+
		"\u0000\u0000\u0000\u088f\u0125\u0001\u0000\u0000\u0000\u0890\u0892\u0005"+
		"V\u0000\u0000\u0891\u0893\u0005U\u0000\u0000\u0892\u0891\u0001\u0000\u0000"+
		"\u0000\u0892\u0893\u0001\u0000\u0000\u0000\u0893\u0895\u0001\u0000\u0000"+
		"\u0000\u0894\u0890\u0001\u0000\u0000\u0000\u0894\u0895\u0001\u0000\u0000"+
		"\u0000\u0895\u0896\u0001\u0000\u0000\u0000\u0896\u08a5\u0003\u0006\u0003"+
		"\u0000\u0897\u0898\u0003\u0004\u0002\u0000\u0898\u0899\u0005\u009a\u0000"+
		"\u0000\u0899\u089a\u0003\u01c8\u00e4\u0000\u089a\u08a6\u0001\u0000\u0000"+
		"\u0000\u089b\u08a6\u0003\u01ce\u00e7\u0000\u089c\u08a6\u0003\u01c4\u00e2"+
		"\u0000\u089d\u08a6\u0003\u01c8\u00e4\u0000\u089e\u089f\u0003\u0004\u0002"+
		"\u0000\u089f\u08a0\u0005\u009a\u0000\u0000\u08a0\u08a2\u0001\u0000\u0000"+
		"\u0000\u08a1\u089e\u0001\u0000\u0000\u0000\u08a1\u08a2\u0001\u0000\u0000"+
		"\u0000\u08a2\u08a3\u0001\u0000\u0000\u0000\u08a3\u08a6\u0003\u01d2\u00e9"+
		"\u0000\u08a4\u08a6\u0003\u01c2\u00e1\u0000\u08a5\u0897\u0001\u0000\u0000"+
		"\u0000\u08a5\u089b\u0001\u0000\u0000\u0000\u08a5\u089c\u0001\u0000\u0000"+
		"\u0000\u08a5\u089d\u0001\u0000\u0000\u0000\u08a5\u08a1\u0001\u0000\u0000"+
		"\u0000\u08a5\u08a4\u0001\u0000\u0000\u0000\u08a6\u0127\u0001\u0000\u0000"+
		"\u0000\u08a7\u08ac\u0003\u012a\u0095\u0000\u08a8\u08a9\u0005\u009b\u0000"+
		"\u0000\u08a9\u08ab\u0003\u012a\u0095\u0000\u08aa\u08a8\u0001\u0000\u0000"+
		"\u0000\u08ab\u08ae\u0001\u0000\u0000\u0000\u08ac\u08aa\u0001\u0000\u0000"+
		"\u0000\u08ac\u08ad\u0001\u0000\u0000\u0000\u08ad\u0129\u0001\u0000\u0000"+
		"\u0000\u08ae\u08ac\u0001\u0000\u0000\u0000";
	private static final String _serializedATNSegment1 =
		"\u08af\u08b0\u0003\u01da\u00ed\u0000\u08b0\u08b1\u0005\u00a8\u0000\u0000"+
		"\u08b1\u08b2\u0003$\u0012\u0000\u08b2\u012b\u0001\u0000\u0000\u0000\u08b3"+
		"\u08b8\u0003\u012e\u0097\u0000\u08b4\u08b5\u0005\u009b\u0000\u0000\u08b5"+
		"\u08b7\u0003\u012e\u0097\u0000\u08b6\u08b4\u0001\u0000\u0000\u0000\u08b7"+
		"\u08ba\u0001\u0000\u0000\u0000\u08b8\u08b6\u0001\u0000\u0000\u0000\u08b8"+
		"\u08b9\u0001\u0000\u0000\u0000\u08b9\u012d\u0001\u0000\u0000\u0000\u08ba"+
		"\u08b8\u0001\u0000\u0000\u0000\u08bb\u08be\u0003\u01da\u00ed\u0000\u08bc"+
		"\u08bd\u0005\u00a8\u0000\u0000\u08bd\u08bf\u0003\u0130\u0098\u0000\u08be"+
		"\u08bc\u0001\u0000\u0000\u0000\u08be\u08bf\u0001\u0000\u0000\u0000\u08bf"+
		"\u012f\u0001\u0000\u0000\u0000\u08c0\u08c3\u0003$\u0012\u0000\u08c1\u08c3"+
		"\u0003\u0166\u00b3\u0000\u08c2\u08c0\u0001\u0000\u0000\u0000\u08c2\u08c1"+
		"\u0001\u0000\u0000\u0000\u08c3\u0131\u0001\u0000\u0000\u0000\u08c4\u08c7"+
		"\u0003\u0006\u0003\u0000\u08c5\u08c7\u0005r\u0000\u0000\u08c6\u08c4\u0001"+
		"\u0000\u0000\u0000\u08c6\u08c5\u0001\u0000\u0000\u0000\u08c7\u0133\u0001"+
		"\u0000\u0000\u0000\u08c8\u08c9\u0003\u0004\u0002\u0000\u08c9\u0135\u0001"+
		"\u0000\u0000\u0000\u08ca\u08cd\u0003\u00a4R\u0000\u08cb\u08cd\u0005\u009d"+
		"\u0000\u0000\u08cc\u08ca\u0001\u0000\u0000\u0000\u08cc\u08cb\u0001\u0000"+
		"\u0000\u0000\u08cd\u0137\u0001\u0000\u0000\u0000\u08ce\u08d5\u0003\u0140"+
		"\u00a0\u0000\u08cf\u08d2\u0003\u013a\u009d\u0000\u08d0\u08d1\u0005\u009b"+
		"\u0000\u0000\u08d1\u08d3\u0003\u0140\u00a0\u0000\u08d2\u08d0\u0001\u0000"+
		"\u0000\u0000\u08d2\u08d3\u0001\u0000\u0000\u0000\u08d3\u08d5\u0001\u0000"+
		"\u0000\u0000\u08d4\u08ce\u0001\u0000\u0000\u0000\u08d4\u08cf\u0001\u0000"+
		"\u0000\u0000\u08d5\u0139\u0001\u0000\u0000\u0000\u08d6\u08db\u0003\u013c"+
		"\u009e\u0000\u08d7\u08d8\u0005\u009b\u0000\u0000\u08d8\u08da\u0003\u013c"+
		"\u009e\u0000\u08d9\u08d7\u0001\u0000\u0000\u0000\u08da\u08dd\u0001\u0000"+
		"\u0000\u0000\u08db\u08d9\u0001\u0000\u0000\u0000\u08db\u08dc\u0001\u0000"+
		"\u0000\u0000\u08dc\u013b\u0001\u0000\u0000\u0000\u08dd\u08db\u0001\u0000"+
		"\u0000\u0000\u08de\u08e0\u0003\u0180\u00c0\u0000\u08df\u08de\u0001\u0000"+
		"\u0000\u0000\u08df\u08e0\u0001\u0000\u0000\u0000\u08e0\u08e2\u0001\u0000"+
		"\u0000\u0000\u08e1\u08e3\u0003\u013e\u009f\u0000\u08e2\u08e1\u0001\u0000"+
		"\u0000\u0000\u08e2\u08e3\u0001\u0000\u0000\u0000\u08e3\u08e4\u0001\u0000"+
		"\u0000\u0000\u08e4\u08e7\u0003\u01d4\u00ea\u0000\u08e5\u08e7\u0005\u0012"+
		"\u0000\u0000\u08e6\u08df\u0001\u0000\u0000\u0000\u08e6\u08e5\u0001\u0000"+
		"\u0000\u0000\u08e7\u013d\u0001\u0000\u0000\u0000\u08e8\u08ea\u0007\f\u0000"+
		"\u0000\u08e9\u08e8\u0001\u0000\u0000\u0000\u08ea\u08eb\u0001\u0000\u0000"+
		"\u0000\u08eb\u08e9\u0001\u0000\u0000\u0000\u08eb\u08ec\u0001\u0000\u0000"+
		"\u0000\u08ec\u013f\u0001\u0000\u0000\u0000\u08ed\u08ef\u0003\u0180\u00c0"+
		"\u0000\u08ee\u08ed\u0001\u0000\u0000\u0000\u08ee\u08ef\u0001\u0000\u0000"+
		"\u0000\u08ef\u08f1\u0001\u0000\u0000\u0000\u08f0\u08f2\u0005\u0086\u0000"+
		"\u0000\u08f1\u08f0\u0001\u0000\u0000\u0000\u08f1\u08f2\u0001\u0000\u0000"+
		"\u0000\u08f2\u08f3\u0001\u0000\u0000\u0000\u08f3\u08f4\u0005P\u0000\u0000"+
		"\u08f4\u08f5\u0003\u0006\u0003\u0000\u08f5\u08f6\u0003\u01da\u00ed\u0000"+
		"\u08f6\u0141\u0001\u0000\u0000\u0000\u08f7\u08f9\u0003\u0180\u00c0\u0000"+
		"\u08f8\u08f7\u0001\u0000\u0000\u0000\u08f8\u08f9\u0001\u0000\u0000\u0000"+
		"\u08f9\u08fb\u0001\u0000\u0000\u0000\u08fa\u08fc\u0003\u0148\u00a4\u0000"+
		"\u08fb\u08fa\u0001\u0000\u0000\u0000\u08fb\u08fc\u0001\u0000\u0000\u0000"+
		"\u08fc\u0907\u0001\u0000\u0000\u0000\u08fd\u08fe\u00057\u0000\u0000\u08fe"+
		"\u0900\u0003\u014a\u00a5\u0000\u08ff\u0901\u0003\u0146\u00a3\u0000\u0900"+
		"\u08ff\u0001\u0000\u0000\u0000\u0900\u0901\u0001\u0000\u0000\u0000\u0901"+
		"\u0908\u0001\u0000\u0000\u0000\u0902\u0903\u0007\r\u0000\u0000\u0903\u0905"+
		"\u0003\u014a\u00a5\u0000\u0904\u0906\u0003\u0144\u00a2\u0000\u0905\u0904"+
		"\u0001\u0000\u0000\u0000\u0905\u0906\u0001\u0000\u0000\u0000\u0906\u0908"+
		"\u0001\u0000\u0000\u0000\u0907\u08fd\u0001\u0000\u0000\u0000\u0907\u0902"+
		"\u0001\u0000\u0000\u0000\u0908\u0143\u0001\u0000\u0000\u0000\u0909\u090b"+
		"\u0003\u0180\u00c0\u0000\u090a\u0909\u0001\u0000\u0000\u0000\u090a\u090b"+
		"\u0001\u0000\u0000\u0000\u090b\u090d\u0001\u0000\u0000\u0000\u090c\u090e"+
		"\u0003\u0148\u00a4\u0000\u090d\u090c\u0001\u0000\u0000\u0000\u090d\u090e"+
		"\u0001\u0000\u0000\u0000\u090e\u090f\u0001\u0000\u0000\u0000\u090f\u0910"+
		"\u00057\u0000\u0000\u0910\u0911\u0003\u014a\u00a5\u0000\u0911\u0145\u0001"+
		"\u0000\u0000\u0000\u0912\u0914\u0003\u0180\u00c0\u0000\u0913\u0912\u0001"+
		"\u0000\u0000\u0000\u0913\u0914\u0001\u0000\u0000\u0000\u0914\u0916\u0001"+
		"\u0000\u0000\u0000\u0915\u0917\u0003\u0148\u00a4\u0000\u0916\u0915\u0001"+
		"\u0000\u0000\u0000\u0916\u0917\u0001\u0000\u0000\u0000\u0917\u0918\u0001"+
		"\u0000\u0000\u0000\u0918\u0919\u0007\r\u0000\u0000\u0919\u091a\u0003\u014a"+
		"\u00a5\u0000\u091a\u0147\u0001\u0000\u0000\u0000\u091b\u0928\u0005S\u0000"+
		"\u0000\u091c\u0928\u0005U\u0000\u0000\u091d\u0928\u0005?\u0000\u0000\u091e"+
		"\u0928\u0005R\u0000\u0000\u091f\u0920\u0005S\u0000\u0000\u0920\u0928\u0005"+
		"?\u0000\u0000\u0921\u0922\u0005?\u0000\u0000\u0922\u0928\u0005S\u0000"+
		"\u0000\u0923\u0924\u0005R\u0000\u0000\u0924\u0928\u0005S\u0000\u0000\u0925"+
		"\u0926\u0005S\u0000\u0000\u0926\u0928\u0005R\u0000\u0000\u0927\u091b\u0001"+
		"\u0000\u0000\u0000\u0927\u091c\u0001\u0000\u0000\u0000\u0927\u091d\u0001"+
		"\u0000\u0000\u0000\u0927\u091e\u0001\u0000\u0000\u0000\u0927\u091f\u0001"+
		"\u0000\u0000\u0000\u0927\u0921\u0001\u0000\u0000\u0000\u0927\u0923\u0001"+
		"\u0000\u0000\u0000\u0927\u0925\u0001\u0000\u0000\u0000\u0928\u0149\u0001"+
		"\u0000\u0000\u0000\u0929\u0930\u0003\u00a4R\u0000\u092a\u092b\u0003\u0198"+
		"\u00cc\u0000\u092b\u092c\u0003@ \u0000\u092c\u092d\u0005\u009d\u0000\u0000"+
		"\u092d\u0930\u0001\u0000\u0000\u0000\u092e\u0930\u0005\u009d\u0000\u0000"+
		"\u092f\u0929\u0001\u0000\u0000\u0000\u092f\u092a\u0001\u0000\u0000\u0000"+
		"\u092f\u092e\u0001\u0000\u0000\u0000\u0930\u014b\u0001\u0000\u0000\u0000"+
		"\u0931\u0933\u0003\u0180\u00c0\u0000\u0932\u0931\u0001\u0000\u0000\u0000"+
		"\u0932\u0933\u0001\u0000\u0000\u0000\u0933\u093c\u0001\u0000\u0000\u0000"+
		"\u0934\u0935\u0005\u0010\u0000\u0000\u0935\u0936\u0003\u014e\u00a7\u0000"+
		"\u0936\u0937\u0003\u0152\u00a9\u0000\u0937\u093d\u0001\u0000\u0000\u0000"+
		"\u0938\u0939\u0005W\u0000\u0000\u0939\u093a\u0003\u014e\u00a7\u0000\u093a"+
		"\u093b\u0003\u0150\u00a8\u0000\u093b\u093d\u0001\u0000\u0000\u0000\u093c"+
		"\u0934\u0001\u0000\u0000\u0000\u093c\u0938\u0001\u0000\u0000\u0000\u093d"+
		"\u014d\u0001\u0000\u0000\u0000\u093e\u0944\u0003\u00a4R\u0000\u093f\u0940"+
		"\u0003\u0198\u00cc\u0000\u0940\u0941\u0003@ \u0000\u0941\u0942\u0005\u009d"+
		"\u0000\u0000\u0942\u0944\u0001\u0000\u0000\u0000\u0943\u093e\u0001\u0000"+
		"\u0000\u0000\u0943\u093f\u0001\u0000\u0000\u0000\u0944\u014f\u0001\u0000"+
		"\u0000\u0000\u0945\u0947\u0003\u0180\u00c0\u0000\u0946\u0945\u0001\u0000"+
		"\u0000\u0000\u0946\u0947\u0001\u0000\u0000\u0000\u0947\u0948\u0001\u0000"+
		"\u0000\u0000\u0948\u0949\u0005\u0010\u0000\u0000\u0949\u094a\u0003\u014e"+
		"\u00a7\u0000\u094a\u0151\u0001\u0000\u0000\u0000\u094b\u094d\u0003\u0180"+
		"\u00c0\u0000\u094c\u094b\u0001\u0000\u0000\u0000\u094c\u094d\u0001\u0000"+
		"\u0000\u0000\u094d\u094e\u0001\u0000\u0000\u0000\u094e\u094f\u0005W\u0000"+
		"\u0000\u094f\u0950\u0003\u014e\u00a7\u0000\u0950\u0153\u0001\u0000\u0000"+
		"\u0000\u0951\u0974\u0005\u009e\u0000\u0000\u0952\u0974\u0005\u009f\u0000"+
		"\u0000\u0953\u0974\u0005\u00a6\u0000\u0000\u0954\u0974\u0005\u00a7\u0000"+
		"\u0000\u0955\u0974\u0005\u00ae\u0000\u0000\u0956\u0974\u0005\u00af\u0000"+
		"\u0000\u0957\u0974\u0005f\u0000\u0000\u0958\u0974\u00050\u0000\u0000\u0959"+
		"\u0974\u0005\u00a0\u0000\u0000\u095a\u0974\u0005\u00a1\u0000\u0000\u095b"+
		"\u0974\u0005\u00a2\u0000\u0000\u095c\u0974\u0005\u00a3\u0000\u0000\u095d"+
		"\u0974\u0005\u00a4\u0000\u0000\u095e\u0974\u0005\u00a5\u0000\u0000\u095f"+
		"\u0974\u0005\u00bf\u0000\u0000\u0960\u0974\u0003\u019a\u00cd\u0000\u0961"+
		"\u0974\u0003\u019e\u00cf\u0000\u0962\u0974\u0005\u00b7\u0000\u0000\u0963"+
		"\u0974\u0005\u00b8\u0000\u0000\u0964\u0974\u0005\u00b9\u0000\u0000\u0965"+
		"\u0974\u0005\u00ba\u0000\u0000\u0966\u0974\u0005\u00bb\u0000\u0000\u0967"+
		"\u0974\u0005\u00bc\u0000\u0000\u0968\u0974\u0005\u00bd\u0000\u0000\u0969"+
		"\u0974\u0005\u00be\u0000\u0000\u096a\u0974\u0005\u00c0\u0000\u0000\u096b"+
		"\u0974\u0003\u019c\u00ce\u0000\u096c\u0974\u0003\u01a0\u00d0\u0000\u096d"+
		"\u0974\u0005\u00b3\u0000\u0000\u096e\u0974\u0005\u00b4\u0000\u0000\u096f"+
		"\u0974\u0005\u00aa\u0000\u0000\u0970\u0974\u0005\u00a9\u0000\u0000\u0971"+
		"\u0974\u0005\u00b6\u0000\u0000\u0972\u0974\u0005\u00b5\u0000\u0000\u0973"+
		"\u0951\u0001\u0000\u0000\u0000\u0973\u0952\u0001\u0000\u0000\u0000\u0973"+
		"\u0953\u0001\u0000\u0000\u0000\u0973\u0954\u0001\u0000\u0000\u0000\u0973"+
		"\u0955\u0001\u0000\u0000\u0000\u0973\u0956\u0001\u0000\u0000\u0000\u0973"+
		"\u0957\u0001\u0000\u0000\u0000\u0973\u0958\u0001\u0000\u0000\u0000\u0973"+
		"\u0959\u0001\u0000\u0000\u0000\u0973\u095a\u0001\u0000\u0000\u0000\u0973"+
		"\u095b\u0001\u0000\u0000\u0000\u0973\u095c\u0001\u0000\u0000\u0000\u0973"+
		"\u095d\u0001\u0000\u0000\u0000\u0973\u095e\u0001\u0000\u0000\u0000\u0973"+
		"\u095f\u0001\u0000\u0000\u0000\u0973\u0960\u0001\u0000\u0000\u0000\u0973"+
		"\u0961\u0001\u0000\u0000\u0000\u0973\u0962\u0001\u0000\u0000\u0000\u0973"+
		"\u0963\u0001\u0000\u0000\u0000\u0973\u0964\u0001\u0000\u0000\u0000\u0973"+
		"\u0965\u0001\u0000\u0000\u0000\u0973\u0966\u0001\u0000\u0000\u0000\u0973"+
		"\u0967\u0001\u0000\u0000\u0000\u0973\u0968\u0001\u0000\u0000\u0000\u0973"+
		"\u0969\u0001\u0000\u0000\u0000\u0973\u096a\u0001\u0000\u0000\u0000\u0973"+
		"\u096b\u0001\u0000\u0000\u0000\u0973\u096c\u0001\u0000\u0000\u0000\u0973"+
		"\u096d\u0001\u0000\u0000\u0000\u0973\u096e\u0001\u0000\u0000\u0000\u0973"+
		"\u096f\u0001\u0000\u0000\u0000\u0973\u0970\u0001\u0000\u0000\u0000\u0973"+
		"\u0971\u0001\u0000\u0000\u0000\u0973\u0972\u0001\u0000\u0000\u0000\u0974"+
		"\u0155\u0001\u0000\u0000\u0000\u0975\u0979\u0007\u000e\u0000\u0000\u0976"+
		"\u0977\u0003\u0004\u0002\u0000\u0977\u0978\u0005\u009a\u0000\u0000\u0978"+
		"\u097a\u0001\u0000\u0000\u0000\u0979\u0976\u0001\u0000\u0000\u0000\u0979"+
		"\u097a\u0001\u0000\u0000\u0000\u097a\u097b\u0001\u0000\u0000\u0000\u097b"+
		"\u097d\u0005L\u0000\u0000\u097c\u097e\u0005\u001f\u0000\u0000\u097d\u097c"+
		"\u0001\u0000\u0000\u0000\u097d\u097e\u0001\u0000\u0000\u0000\u097e\u097f"+
		"\u0001\u0000\u0000\u0000\u097f\u0980\u0003\u0006\u0003\u0000\u0980\u0981"+
		"\u0005\u0098\u0000\u0000\u0981\u0982\u0003\u013c\u009e\u0000\u0982\u0983"+
		"\u0005\u0099\u0000\u0000\u0983\u0157\u0001\u0000\u0000\u0000\u0984\u0985"+
		"\u0005\u009c\u0000\u0000\u0985\u0986\u0007\u000f\u0000\u0000\u0986\u0988"+
		"\u0005\u0098\u0000\u0000\u0987\u0989\u0003\u001e\u000f\u0000\u0988\u0987"+
		"\u0001\u0000\u0000\u0000\u0988\u0989\u0001\u0000\u0000\u0000\u0989\u098a"+
		"\u0001\u0000\u0000\u0000\u098a\u098b\u0005\u0099\u0000\u0000\u098b\u0159"+
		"\u0001\u0000\u0000\u0000\u098c\u0993\u0003\u00a4R\u0000\u098d\u098e\u0003"+
		"\u0198\u00cc\u0000\u098e\u098f\u0003@ \u0000\u098f\u0990\u0005\u009d\u0000"+
		"\u0000\u0990\u0993\u0001\u0000\u0000\u0000\u0991\u0993\u0005\u009d\u0000"+
		"\u0000\u0992\u098c\u0001\u0000\u0000\u0000\u0992\u098d\u0001\u0000\u0000"+
		"\u0000\u0992\u0991\u0001\u0000\u0000\u0000\u0993\u015b\u0001\u0000\u0000"+
		"\u0000\u0994\u0995\u0005\u009c\u0000\u0000\u0995\u0996\u0003\u010a\u0085"+
		"\u0000\u0996\u015d\u0001\u0000\u0000\u0000\u0997\u099b\u0005\u0094\u0000"+
		"\u0000\u0998\u099a\u0003\u0160\u00b0\u0000\u0999\u0998\u0001\u0000\u0000"+
		"\u0000\u099a\u099d\u0001\u0000\u0000\u0000\u099b\u0999\u0001\u0000\u0000"+
		"\u0000\u099b\u099c\u0001\u0000\u0000\u0000\u099c\u099e\u0001\u0000\u0000"+
		"\u0000\u099d\u099b\u0001\u0000\u0000\u0000\u099e\u099f\u0005\u0095\u0000"+
		"\u0000\u099f\u015f\u0001\u0000\u0000\u0000\u09a0\u09a2\u0003\u0180\u00c0"+
		"\u0000\u09a1\u09a0\u0001\u0000\u0000\u0000\u09a1\u09a2\u0001\u0000\u0000"+
		"\u0000\u09a2\u09a4\u0001\u0000\u0000\u0000\u09a3\u09a5\u0003\u0120\u0090"+
		"\u0000\u09a4\u09a3\u0001\u0000\u0000\u0000\u09a4\u09a5\u0001\u0000\u0000"+
		"\u0000\u09a5\u09b0\u0001\u0000\u0000\u0000\u09a6\u09b1\u0003\u0124\u0092"+
		"\u0000\u09a7\u09a8\u00052\u0000\u0000\u09a8\u09aa\u0003\u0006\u0003\u0000"+
		"\u09a9\u09ab\u0003\u0194\u00ca\u0000\u09aa\u09a9\u0001\u0000\u0000\u0000"+
		"\u09ab\u09ac\u0001\u0000\u0000\u0000\u09ac\u09aa\u0001\u0000\u0000\u0000"+
		"\u09ac\u09ad\u0001\u0000\u0000\u0000\u09ad\u09ae\u0001\u0000\u0000\u0000"+
		"\u09ae\u09af\u0005\u009d\u0000\u0000\u09af\u09b1\u0001\u0000\u0000\u0000"+
		"\u09b0\u09a6\u0001\u0000\u0000\u0000\u09b0\u09a7\u0001\u0000\u0000\u0000"+
		"\u09b1\u0161\u0001\u0000\u0000\u0000\u09b2\u09ba\u0003\b\u0004\u0000\u09b3"+
		"\u09b5\u0007\u0010\u0000\u0000\u09b4\u09b3\u0001\u0000\u0000\u0000\u09b5"+
		"\u09b8\u0001\u0000\u0000\u0000\u09b6\u09b4\u0001\u0000\u0000\u0000\u09b6"+
		"\u09b7\u0001\u0000\u0000\u0000\u09b7\u09b9\u0001\u0000\u0000\u0000\u09b8"+
		"\u09b6\u0001\u0000\u0000\u0000\u09b9\u09bb\u0003\u0164\u00b2\u0000\u09ba"+
		"\u09b6\u0001\u0000\u0000\u0000\u09bb\u09bc\u0001\u0000\u0000\u0000\u09bc"+
		"\u09ba\u0001\u0000\u0000\u0000\u09bc\u09bd\u0001\u0000\u0000\u0000\u09bd"+
		"\u0163\u0001\u0000\u0000\u0000\u09be\u09c2\u0005\u0096\u0000\u0000\u09bf"+
		"\u09c1\u0005\u009b\u0000\u0000\u09c0\u09bf\u0001\u0000\u0000\u0000\u09c1"+
		"\u09c4\u0001\u0000\u0000\u0000\u09c2\u09c0\u0001\u0000\u0000\u0000\u09c2"+
		"\u09c3\u0001\u0000\u0000\u0000\u09c3\u09c5\u0001\u0000\u0000\u0000\u09c4"+
		"\u09c2\u0001\u0000\u0000\u0000\u09c5\u09c6\u0005\u0097\u0000\u0000\u09c6"+
		"\u0165\u0001\u0000\u0000\u0000\u09c7\u09d3\u0005\u0094\u0000\u0000\u09c8"+
		"\u09cd\u0003\u0130\u0098\u0000\u09c9\u09ca\u0005\u009b\u0000\u0000\u09ca"+
		"\u09cc\u0003\u0130\u0098\u0000\u09cb\u09c9\u0001\u0000\u0000\u0000\u09cc"+
		"\u09cf\u0001\u0000\u0000\u0000\u09cd\u09cb\u0001\u0000\u0000\u0000\u09cd"+
		"\u09ce\u0001\u0000\u0000\u0000\u09ce\u09d1\u0001\u0000\u0000\u0000\u09cf"+
		"\u09cd\u0001\u0000\u0000\u0000\u09d0\u09d2\u0005\u009b\u0000\u0000\u09d1"+
		"\u09d0\u0001\u0000\u0000\u0000\u09d1\u09d2\u0001\u0000\u0000\u0000\u09d2"+
		"\u09d4\u0001\u0000\u0000\u0000\u09d3\u09c8\u0001\u0000\u0000\u0000\u09d3"+
		"\u09d4\u0001\u0000\u0000\u0000\u09d4\u09d5\u0001\u0000\u0000\u0000\u09d5"+
		"\u09d6\u0005\u0095\u0000\u0000\u09d6\u0167\u0001\u0000\u0000\u0000\u09d7"+
		"\u09d8\u0005\u00a9\u0000\u0000\u09d8\u09dd\u0003\u016a\u00b5\u0000\u09d9"+
		"\u09da\u0005\u009b\u0000\u0000\u09da\u09dc\u0003\u016a\u00b5\u0000\u09db"+
		"\u09d9\u0001\u0000\u0000\u0000\u09dc\u09df\u0001\u0000\u0000\u0000\u09dd"+
		"\u09db\u0001\u0000\u0000\u0000\u09dd\u09de\u0001\u0000\u0000\u0000\u09de"+
		"\u09e0\u0001\u0000\u0000\u0000\u09df\u09dd\u0001\u0000\u0000\u0000\u09e0"+
		"\u09e1\u0005\u00aa\u0000\u0000\u09e1\u0169\u0001\u0000\u0000\u0000\u09e2"+
		"\u09e4\u0003\u0180\u00c0\u0000\u09e3\u09e2\u0001\u0000\u0000\u0000\u09e3"+
		"\u09e4\u0001\u0000\u0000\u0000\u09e4\u09e6\u0001\u0000\u0000\u0000\u09e5"+
		"\u09e7\u0003\u016c\u00b6\u0000\u09e6\u09e5\u0001\u0000\u0000\u0000\u09e6"+
		"\u09e7\u0001\u0000\u0000\u0000\u09e7\u09e8\u0001\u0000\u0000\u0000\u09e8"+
		"\u09e9\u0003\u01da\u00ed\u0000\u09e9\u016b\u0001\u0000\u0000\u0000\u09ea"+
		"\u09eb\u0007\u0011\u0000\u0000\u09eb\u016d\u0001\u0000\u0000\u0000\u09ec"+
		"\u09ed\u0005\u009c\u0000\u0000\u09ed\u09ee\u0003\u010a\u0085\u0000\u09ee"+
		"\u016f\u0001\u0000\u0000\u0000\u09ef\u09f3\u0005\u0094\u0000\u0000\u09f0"+
		"\u09f2\u0003\u0172\u00b9\u0000\u09f1\u09f0\u0001\u0000\u0000\u0000\u09f2"+
		"\u09f5\u0001\u0000\u0000\u0000\u09f3\u09f1\u0001\u0000\u0000\u0000\u09f3"+
		"\u09f4\u0001\u0000\u0000\u0000\u09f4\u09f6\u0001\u0000\u0000\u0000\u09f5"+
		"\u09f3\u0001\u0000\u0000\u0000\u09f6\u09f7\u0005\u0095\u0000\u0000\u09f7"+
		"\u0171\u0001\u0000\u0000\u0000\u09f8\u09fa\u0003\u0180\u00c0\u0000\u09f9"+
		"\u09f8\u0001\u0000\u0000\u0000\u09f9\u09fa\u0001\u0000\u0000\u0000\u09fa"+
		"\u09fc\u0001\u0000\u0000\u0000\u09fb\u09fd\u0005H\u0000\u0000\u09fc\u09fb"+
		"\u0001\u0000\u0000\u0000\u09fc\u09fd\u0001\u0000\u0000\u0000\u09fd\u0a3d"+
		"\u0001\u0000\u0000\u0000\u09fe\u0a00\u0005m\u0000\u0000\u09ff\u09fe\u0001"+
		"\u0000\u0000\u0000\u09ff\u0a00\u0001\u0000\u0000\u0000\u0a00\u0a06\u0001"+
		"\u0000\u0000\u0000\u0a01\u0a07\u0005V\u0000\u0000\u0a02\u0a03\u0005V\u0000"+
		"\u0000\u0a03\u0a07\u0005U\u0000\u0000\u0a04\u0a05\u0005U\u0000\u0000\u0a05"+
		"\u0a07\u0005V\u0000\u0000\u0a06\u0a01\u0001\u0000\u0000\u0000\u0a06\u0a02"+
		"\u0001\u0000\u0000\u0000\u0a06\u0a04\u0001\u0000\u0000\u0000\u0a06\u0a07"+
		"\u0001\u0000\u0000\u0000\u0a07\u0a08\u0001\u0000\u0000\u0000\u0a08\u0a24"+
		"\u0003\u0006\u0003\u0000\u0a09\u0a0b\u0003\u01da\u00ed\u0000\u0a0a\u0a0c"+
		"\u0003\u0102\u0081\u0000\u0a0b\u0a0a\u0001\u0000\u0000\u0000\u0a0b\u0a0c"+
		"\u0001\u0000\u0000\u0000\u0a0c\u0a0d\u0001\u0000\u0000\u0000\u0a0d\u0a0f"+
		"\u0005\u0098\u0000\u0000\u0a0e\u0a10\u0003\u0138\u009c\u0000\u0a0f\u0a0e"+
		"\u0001\u0000\u0000\u0000\u0a0f\u0a10\u0001\u0000\u0000\u0000\u0a10\u0a11"+
		"\u0001\u0000\u0000\u0000\u0a11\u0a13\u0005\u0099\u0000\u0000\u0a12\u0a14"+
		"\u0003\u010c\u0086\u0000\u0a13\u0a12\u0001\u0000\u0000\u0000\u0a13\u0a14"+
		"\u0001\u0000\u0000\u0000\u0a14\u0a15\u0001\u0000\u0000\u0000\u0a15\u0a16"+
		"\u0005\u009d\u0000\u0000\u0a16\u0a25\u0001\u0000\u0000\u0000\u0a17\u0a18"+
		"\u0003\u01da\u00ed\u0000\u0a18\u0a19\u0005\u0094\u0000\u0000\u0a19\u0a1a"+
		"\u0003\u0174\u00ba\u0000\u0a1a\u0a1b\u0005\u0095\u0000\u0000\u0a1b\u0a25"+
		"\u0001\u0000\u0000\u0000\u0a1c\u0a1d\u0005d\u0000\u0000\u0a1d\u0a1e\u0005"+
		"\u0096\u0000\u0000\u0a1e\u0a1f\u0003\u0138\u009c\u0000\u0a1f\u0a20\u0005"+
		"\u0097\u0000\u0000\u0a20\u0a21\u0005\u0094\u0000\u0000\u0a21\u0a22\u0003"+
		"\u0174\u00ba\u0000\u0a22\u0a23\u0005\u0095\u0000\u0000\u0a23\u0a25\u0001"+
		"\u0000\u0000\u0000\u0a24\u0a09\u0001\u0000\u0000\u0000\u0a24\u0a17\u0001"+
		"\u0000\u0000\u0000\u0a24\u0a1c\u0001\u0000\u0000\u0000\u0a25\u0a3e\u0001"+
		"\u0000\u0000\u0000\u0a26\u0a28\u0005m\u0000\u0000\u0a27\u0a26\u0001\u0000"+
		"\u0000\u0000\u0a27\u0a28\u0001\u0000\u0000\u0000\u0a28\u0a29\u0001\u0000"+
		"\u0000\u0000\u0a29\u0a2a\u0005r\u0000\u0000\u0a2a\u0a2c\u0003\u01da\u00ed"+
		"\u0000\u0a2b\u0a2d\u0003\u0102\u0081\u0000\u0a2c\u0a2b\u0001\u0000\u0000"+
		"\u0000\u0a2c\u0a2d\u0001\u0000\u0000\u0000\u0a2d\u0a2e\u0001\u0000\u0000"+
		"\u0000\u0a2e\u0a30\u0005\u0098\u0000\u0000\u0a2f\u0a31\u0003\u0138\u009c"+
		"\u0000\u0a30\u0a2f\u0001\u0000\u0000\u0000\u0a30\u0a31\u0001\u0000\u0000"+
		"\u0000\u0a31\u0a32\u0001\u0000\u0000\u0000\u0a32\u0a34\u0005\u0099\u0000"+
		"\u0000\u0a33\u0a35\u0003\u010c\u0086\u0000\u0a34\u0a33\u0001\u0000\u0000"+
		"\u0000\u0a34\u0a35\u0001\u0000\u0000\u0000\u0a35\u0a36\u0001\u0000\u0000"+
		"\u0000\u0a36\u0a37\u0005\u009d\u0000\u0000\u0a37\u0a3e\u0001\u0000\u0000"+
		"\u0000\u0a38\u0a39\u0005-\u0000\u0000\u0a39\u0a3a\u0003\u0006\u0003\u0000"+
		"\u0a3a\u0a3b\u0003\u01da\u00ed\u0000\u0a3b\u0a3c\u0005\u009d\u0000\u0000"+
		"\u0a3c\u0a3e\u0001\u0000\u0000\u0000\u0a3d\u09ff\u0001\u0000\u0000\u0000"+
		"\u0a3d\u0a27\u0001\u0000\u0000\u0000\u0a3d\u0a38\u0001\u0000\u0000\u0000"+
		"\u0a3e\u0173\u0001\u0000\u0000\u0000\u0a3f\u0a41\u0003\u0180\u00c0\u0000"+
		"\u0a40\u0a3f\u0001\u0000\u0000\u0000\u0a40\u0a41\u0001\u0000\u0000\u0000"+
		"\u0a41\u0a54\u0001\u0000\u0000\u0000\u0a42\u0a43\u00057\u0000\u0000\u0a43"+
		"\u0a49\u0005\u009d\u0000\u0000\u0a44\u0a46\u0003\u0180\u00c0\u0000\u0a45"+
		"\u0a44\u0001\u0000\u0000\u0000\u0a45\u0a46\u0001\u0000\u0000\u0000\u0a46"+
		"\u0a47\u0001\u0000\u0000\u0000\u0a47\u0a48\u0007\r\u0000\u0000\u0a48\u0a4a"+
		"\u0005\u009d\u0000\u0000\u0a49\u0a45\u0001\u0000\u0000\u0000\u0a49\u0a4a"+
		"\u0001\u0000\u0000\u0000\u0a4a\u0a55\u0001\u0000\u0000\u0000\u0a4b\u0a4c"+
		"\u0007\r\u0000\u0000\u0a4c\u0a52\u0005\u009d\u0000\u0000\u0a4d\u0a4f\u0003"+
		"\u0180\u00c0\u0000\u0a4e\u0a4d\u0001\u0000\u0000\u0000\u0a4e\u0a4f\u0001"+
		"\u0000\u0000\u0000\u0a4f\u0a50\u0001\u0000\u0000\u0000\u0a50\u0a51\u0005"+
		"7\u0000\u0000\u0a51\u0a53\u0005\u009d\u0000\u0000\u0a52\u0a4e\u0001\u0000"+
		"\u0000\u0000\u0a52\u0a53\u0001\u0000\u0000\u0000\u0a53\u0a55\u0001\u0000"+
		"\u0000\u0000\u0a54\u0a42\u0001\u0000\u0000\u0000\u0a54\u0a4b\u0001\u0000"+
		"\u0000\u0000\u0a55\u0175\u0001\u0000\u0000\u0000\u0a56\u0a57\u0005\u009c"+
		"\u0000\u0000\u0a57\u0a58\u0003\u0006\u0003\u0000\u0a58\u0177\u0001\u0000"+
		"\u0000\u0000\u0a59\u0a65\u0005\u0094\u0000\u0000\u0a5a\u0a5f\u0003\u017a"+
		"\u00bd\u0000\u0a5b\u0a5c\u0005\u009b\u0000\u0000\u0a5c\u0a5e\u0003\u017a"+
		"\u00bd\u0000\u0a5d\u0a5b\u0001\u0000\u0000\u0000\u0a5e\u0a61\u0001\u0000"+
		"\u0000\u0000\u0a5f\u0a5d\u0001\u0000\u0000\u0000\u0a5f\u0a60\u0001\u0000"+
		"\u0000\u0000\u0a60\u0a63\u0001\u0000\u0000\u0000\u0a61\u0a5f\u0001\u0000"+
		"\u0000\u0000\u0a62\u0a64\u0005\u009b\u0000\u0000\u0a63\u0a62\u0001\u0000"+
		"\u0000\u0000\u0a63\u0a64\u0001\u0000\u0000\u0000\u0a64\u0a66\u0001\u0000"+
		"\u0000\u0000\u0a65\u0a5a\u0001\u0000\u0000\u0000\u0a65\u0a66\u0001\u0000"+
		"\u0000\u0000\u0a66\u0a67\u0001\u0000\u0000\u0000\u0a67\u0a68\u0005\u0095"+
		"\u0000\u0000\u0a68\u0179\u0001\u0000\u0000\u0000\u0a69\u0a6b\u0003\u0180"+
		"\u00c0\u0000\u0a6a\u0a69\u0001\u0000\u0000\u0000\u0a6a\u0a6b\u0001\u0000"+
		"\u0000\u0000\u0a6b\u0a6c\u0001\u0000\u0000\u0000\u0a6c\u0a6f\u0003\u01da"+
		"\u00ed\u0000\u0a6d\u0a6e\u0005\u00a8\u0000\u0000\u0a6e\u0a70\u0003$\u0012"+
		"\u0000\u0a6f\u0a6d\u0001\u0000\u0000\u0000\u0a6f\u0a70\u0001\u0000\u0000"+
		"\u0000\u0a70\u017b\u0001\u0000\u0000\u0000\u0a71\u0a72\u0005\u0096\u0000"+
		"\u0000\u0a72\u0a73\u0003\u017e\u00bf\u0000\u0a73\u0a74\u0005\u009c\u0000"+
		"\u0000\u0a74\u0a76\u0003\u0186\u00c3\u0000\u0a75\u0a77\u0005\u009b\u0000"+
		"\u0000\u0a76\u0a75\u0001\u0000\u0000\u0000\u0a76\u0a77\u0001\u0000\u0000"+
		"\u0000\u0a77\u0a78\u0001\u0000\u0000\u0000\u0a78\u0a79\u0005\u0097\u0000"+
		"\u0000\u0a79\u017d\u0001\u0000\u0000\u0000\u0a7a\u0a7d\u0003\u01ac\u00d6"+
		"\u0000\u0a7b\u0a7d\u0003\u01da\u00ed\u0000\u0a7c\u0a7a\u0001\u0000\u0000"+
		"\u0000\u0a7c\u0a7b\u0001\u0000\u0000\u0000\u0a7d\u017f\u0001\u0000\u0000"+
		"\u0000\u0a7e\u0a80\u0003\u0182\u00c1\u0000\u0a7f\u0a7e\u0001\u0000\u0000"+
		"\u0000\u0a80\u0a81\u0001\u0000\u0000\u0000\u0a81\u0a7f\u0001\u0000\u0000"+
		"\u0000\u0a81\u0a82\u0001\u0000\u0000\u0000\u0a82\u0181\u0001\u0000\u0000"+
		"\u0000\u0a83\u0a84\u0004\u00c13\u0000\u0a84\u0a88\u0005\u0096\u0000\u0000"+
		"\u0a85\u0a86\u0003\u0184\u00c2\u0000\u0a86\u0a87\u0005\u009c\u0000\u0000"+
		"\u0a87\u0a89\u0001\u0000\u0000\u0000\u0a88\u0a85\u0001\u0000\u0000\u0000"+
		"\u0a88\u0a89\u0001\u0000\u0000\u0000\u0a89\u0a8a\u0001\u0000\u0000\u0000"+
		"\u0a8a\u0a8c\u0003\u0186\u00c3\u0000\u0a8b\u0a8d\u0005\u009b\u0000\u0000"+
		"\u0a8c\u0a8b\u0001\u0000\u0000\u0000\u0a8c\u0a8d\u0001\u0000\u0000\u0000"+
		"\u0a8d\u0a8e\u0001\u0000\u0000\u0000\u0a8e\u0a8f\u0005\u0097\u0000\u0000"+
		"\u0a8f\u0183\u0001\u0000\u0000\u0000\u0a90\u0a93\u0003\u01ac\u00d6\u0000"+
		"\u0a91\u0a93\u0003\u01da\u00ed\u0000\u0a92\u0a90\u0001\u0000\u0000\u0000"+
		"\u0a92\u0a91\u0001\u0000\u0000\u0000\u0a93\u0185\u0001\u0000\u0000\u0000"+
		"\u0a94\u0a99\u0003\u0188\u00c4\u0000\u0a95\u0a96\u0005\u009b\u0000\u0000"+
		"\u0a96\u0a98\u0003\u0188\u00c4\u0000\u0a97\u0a95\u0001\u0000\u0000\u0000"+
		"\u0a98\u0a9b\u0001\u0000\u0000\u0000\u0a99\u0a97\u0001\u0000\u0000\u0000"+
		"\u0a99\u0a9a\u0001\u0000\u0000\u0000\u0a9a\u0187\u0001\u0000\u0000\u0000"+
		"\u0a9b\u0a99\u0001\u0000\u0000\u0000\u0a9c\u0aa9\u0003\u0004\u0002\u0000"+
		"\u0a9d\u0aa6\u0005\u0098\u0000\u0000\u0a9e\u0aa3\u0003\u018a\u00c5\u0000"+
		"\u0a9f\u0aa0\u0005\u009b\u0000\u0000\u0aa0\u0aa2\u0003\u018a\u00c5\u0000"+
		"\u0aa1\u0a9f\u0001\u0000\u0000\u0000\u0aa2\u0aa5\u0001\u0000\u0000\u0000"+
		"\u0aa3\u0aa1\u0001\u0000\u0000\u0000\u0aa3\u0aa4\u0001\u0000\u0000\u0000"+
		"\u0aa4\u0aa7\u0001\u0000\u0000\u0000\u0aa5\u0aa3\u0001\u0000\u0000\u0000"+
		"\u0aa6\u0a9e\u0001\u0000\u0000\u0000\u0aa6\u0aa7\u0001\u0000\u0000\u0000"+
		"\u0aa7\u0aa8\u0001\u0000\u0000\u0000\u0aa8\u0aaa\u0005\u0099\u0000\u0000"+
		"\u0aa9\u0a9d\u0001\u0000\u0000\u0000\u0aa9\u0aaa\u0001\u0000\u0000\u0000"+
		"\u0aaa\u0189\u0001\u0000\u0000\u0000\u0aab\u0aac\u0003\u01da\u00ed\u0000"+
		"\u0aac\u0aad\u0005\u009c\u0000\u0000\u0aad\u0aaf\u0001\u0000\u0000\u0000"+
		"\u0aae\u0aab\u0001\u0000\u0000\u0000\u0aae\u0aaf\u0001\u0000\u0000\u0000"+
		"\u0aaf\u0ab0\u0001\u0000\u0000\u0000\u0ab0\u0ab1\u0003$\u0012\u0000\u0ab1"+
		"\u018b\u0001\u0000\u0000\u0000\u0ab2\u0ab5\u0003\u0012\t\u0000\u0ab3\u0ab5"+
		"\u0003\u001a\r\u0000\u0ab4\u0ab2\u0001\u0000\u0000\u0000\u0ab4\u0ab3\u0001"+
		"\u0000\u0000\u0000\u0ab5\u0aba\u0001\u0000\u0000\u0000\u0ab6\u0ab9\u0003"+
		"\u0164\u00b2\u0000\u0ab7\u0ab9\u0005\u00ab\u0000\u0000\u0ab8\u0ab6\u0001"+
		"\u0000\u0000\u0000\u0ab8\u0ab7\u0001\u0000\u0000\u0000\u0ab9\u0abc\u0001"+
		"\u0000\u0000\u0000\u0aba\u0ab8\u0001\u0000\u0000\u0000\u0aba\u0abb\u0001"+
		"\u0000\u0000\u0000\u0abb\u0abd\u0001\u0000\u0000\u0000\u0abc\u0aba\u0001"+
		"\u0000\u0000\u0000\u0abd\u0abe\u0005\u00a0\u0000\u0000\u0abe\u0ac2\u0001"+
		"\u0000\u0000\u0000\u0abf\u0ac0\u0005r\u0000\u0000\u0ac0\u0ac2\u0005\u00a0"+
		"\u0000\u0000\u0ac1\u0ab4\u0001\u0000\u0000\u0000\u0ac1\u0abf\u0001\u0000"+
		"\u0000\u0000\u0ac2\u018d\u0001\u0000\u0000\u0000\u0ac3\u0ac8\u0003\u0190"+
		"\u00c8\u0000\u0ac4\u0ac5\u0005\u009b\u0000\u0000\u0ac5\u0ac7\u0003\u0190"+
		"\u00c8\u0000\u0ac6\u0ac4\u0001\u0000\u0000\u0000\u0ac7\u0aca\u0001\u0000"+
		"\u0000\u0000\u0ac8\u0ac6\u0001\u0000\u0000\u0000\u0ac8\u0ac9\u0001\u0000"+
		"\u0000\u0000\u0ac9\u018f\u0001\u0000\u0000\u0000\u0aca\u0ac8\u0001\u0000"+
		"\u0000\u0000\u0acb\u0acc\u0003\u01da\u00ed\u0000\u0acc\u0acd\u0005\u00a8"+
		"\u0000\u0000\u0acd\u0ace\u0003\u0192\u00c9\u0000\u0ace\u0191\u0001\u0000"+
		"\u0000\u0000\u0acf\u0ad0\u0003$\u0012\u0000\u0ad0\u0193\u0001\u0000\u0000"+
		"\u0000\u0ad1\u0ad2\u0003\u01da\u00ed\u0000\u0ad2\u0ad3\u0005\u0096\u0000"+
		"\u0000\u0ad3\u0ad4\u0003$\u0012\u0000\u0ad4\u0ad5\u0005\u0097\u0000\u0000"+
		"\u0ad5\u0195\u0001\u0000\u0000\u0000\u0ad6\u0ad7\u0005_\u0000\u0000\u0ad7"+
		"\u0ad8\u0003\u0006\u0003\u0000\u0ad8\u0ad9\u0005\u0096\u0000\u0000\u0ad9"+
		"\u0ada\u0003$\u0012\u0000\u0ada\u0adb\u0005\u0097\u0000\u0000\u0adb\u0af5"+
		"\u0001\u0000\u0000\u0000\u0adc\u0ade\u0005_\u0000\u0000\u0add\u0adf\u0003"+
		"\u0006\u0003\u0000\u0ade\u0add\u0001\u0000\u0000\u0000\u0ade\u0adf\u0001"+
		"\u0000\u0000\u0000\u0adf\u0ae0\u0001\u0000\u0000\u0000\u0ae0\u0ae2\u0005"+
		"\u0096\u0000\u0000\u0ae1\u0ae3\u0003$\u0012\u0000\u0ae2\u0ae1\u0001\u0000"+
		"\u0000\u0000\u0ae2\u0ae3\u0001\u0000\u0000\u0000\u0ae3\u0ae4\u0001\u0000"+
		"\u0000\u0000\u0ae4\u0ae5\u0005\u0097\u0000\u0000\u0ae5\u0af1\u0005\u0094"+
		"\u0000\u0000\u0ae6\u0aeb\u0003$\u0012\u0000\u0ae7\u0ae8\u0005\u009b\u0000"+
		"\u0000\u0ae8\u0aea\u0003$\u0012\u0000\u0ae9\u0ae7\u0001\u0000\u0000\u0000"+
		"\u0aea\u0aed\u0001\u0000\u0000\u0000\u0aeb\u0ae9\u0001\u0000\u0000\u0000"+
		"\u0aeb\u0aec\u0001\u0000\u0000\u0000\u0aec\u0aef\u0001\u0000\u0000\u0000"+
		"\u0aed\u0aeb\u0001\u0000\u0000\u0000\u0aee\u0af0\u0005\u009b\u0000\u0000"+
		"\u0aef\u0aee\u0001\u0000\u0000\u0000\u0aef\u0af0\u0001\u0000\u0000\u0000"+
		"\u0af0\u0af2\u0001\u0000\u0000\u0000\u0af1\u0ae6\u0001\u0000\u0000\u0000"+
		"\u0af1\u0af2\u0001\u0000\u0000\u0000\u0af2\u0af3\u0001\u0000\u0000\u0000"+
		"\u0af3\u0af5\u0005\u0095\u0000\u0000\u0af4\u0ad6\u0001\u0000\u0000\u0000"+
		"\u0af4\u0adc\u0001\u0000\u0000\u0000\u0af5\u0197\u0001\u0000\u0000\u0000"+
		"\u0af6\u0af7\u0005\u00a8\u0000\u0000\u0af7\u0af8\u0005\u00aa\u0000\u0000"+
		"\u0af8\u0af9\u0004\u00cc4\u0000\u0af9\u0199\u0001\u0000\u0000\u0000\u0afa"+
		"\u0afb\u0005\u00aa\u0000\u0000\u0afb\u0afc\u0005\u00aa\u0000\u0000\u0afc"+
		"\u0afd\u0004\u00cd5\u0000\u0afd\u019b\u0001\u0000\u0000\u0000\u0afe\u0aff"+
		"\u0005\u00aa\u0000\u0000\u0aff\u0b00\u0005\u00b6\u0000\u0000\u0b00\u0b01"+
		"\u0004\u00ce6\u0000\u0b01\u019d\u0001\u0000\u0000\u0000\u0b02\u0b03\u0005"+
		"\u00aa\u0000\u0000\u0b03\u0b04\u0005\u00aa\u0000\u0000\u0b04\u0b05\u0005"+
		"\u00aa\u0000\u0000\u0b05\u0b06\u0004\u00cf7\u0000\u0b06\u019f\u0001\u0000"+
		"\u0000\u0000\u0b07\u0b08\u0005\u00aa\u0000\u0000\u0b08\u0b09\u0005\u00aa"+
		"\u0000\u0000\u0b09\u0b0a\u0005\u00b6\u0000\u0000\u0b0a\u0b0b\u0004\u00d0"+
		"8\u0000\u0b0b\u01a1\u0001\u0000\u0000\u0000\u0b0c\u0b15\u0003\u01a4\u00d2"+
		"\u0000\u0b0d\u0b15\u0003\u01a6\u00d3\u0000\u0b0e\u0b15\u0005\u008b\u0000"+
		"\u0000\u0b0f\u0b15\u0005\u008c\u0000\u0000\u0b10\u0b15\u0005\u008d\u0000"+
		"\u0000\u0b11\u0b15\u0005\u008e\u0000\u0000\u0b12\u0b15\u0005\u008f\u0000"+
		"\u0000\u0b13\u0b15\u0005I\u0000\u0000\u0b14\u0b0c\u0001\u0000\u0000\u0000"+
		"\u0b14\u0b0d\u0001\u0000\u0000\u0000\u0b14\u0b0e\u0001\u0000\u0000\u0000"+
		"\u0b14\u0b0f\u0001\u0000\u0000\u0000\u0b14\u0b10\u0001\u0000\u0000\u0000"+
		"\u0b14\u0b11\u0001\u0000\u0000\u0000\u0b14\u0b12\u0001\u0000\u0000\u0000"+
		"\u0b14\u0b13\u0001\u0000\u0000\u0000\u0b15\u01a3\u0001\u0000\u0000\u0000"+
		"\u0b16\u0b17\u0007\u0012\u0000\u0000\u0b17\u01a5\u0001\u0000\u0000\u0000"+
		"\u0b18\u0b1d\u0003\u01a8\u00d4\u0000\u0b19\u0b1d\u0005\u0090\u0000\u0000"+
		"\u0b1a\u0b1d\u0005\u0091\u0000\u0000\u0b1b\u0b1d\u0005\u0092\u0000\u0000"+
		"\u0b1c\u0b18\u0001\u0000\u0000\u0000\u0b1c\u0b19\u0001\u0000\u0000\u0000"+
		"\u0b1c\u0b1a\u0001\u0000\u0000\u0000\u0b1c\u0b1b\u0001\u0000\u0000\u0000"+
		"\u0b1d\u01a7\u0001\u0000\u0000\u0000\u0b1e\u0b23\u0005\u0093\u0000\u0000"+
		"\u0b1f\u0b22\u0005\u0001\u0000\u0000\u0b20\u0b22\u0003\u01aa\u00d5\u0000"+
		"\u0b21\u0b1f\u0001\u0000\u0000\u0000\u0b21\u0b20\u0001\u0000\u0000\u0000"+
		"\u0b22\u0b25\u0001\u0000\u0000\u0000\u0b23\u0b21\u0001\u0000\u0000\u0000"+
		"\u0b23\u0b24\u0001\u0000\u0000\u0000\u0b24\u0b26\u0001\u0000\u0000\u0000"+
		"\u0b25\u0b23\u0001\u0000\u0000\u0000\u0b26\u0b27\u0005\u0005\u0000\u0000"+
		"\u0b27\u01a9\u0001\u0000\u0000\u0000\u0b28\u0b29\u0005\u0002\u0000\u0000"+
		"\u0b29\u0b2c\u0003$\u0012\u0000\u0b2a\u0b2b\u0005\u009b\u0000\u0000\u0b2b"+
		"\u0b2d\u0003$\u0012\u0000\u0b2c\u0b2a\u0001\u0000\u0000\u0000\u0b2c\u0b2d"+
		"\u0001\u0000\u0000\u0000\u0b2d\u0b32\u0001\u0000\u0000\u0000\u0b2e\u0b30"+
		"\u0005\u009c\u0000\u0000\u0b2f\u0b31\u0005\u0004\u0000\u0000\u0b30\u0b2f"+
		"\u0001\u0000\u0000\u0000\u0b30\u0b31\u0001\u0000\u0000\u0000\u0b31\u0b33"+
		"\u0001\u0000\u0000\u0000\u0b32\u0b2e\u0001\u0000\u0000\u0000\u0b32\u0b33"+
		"\u0001\u0000\u0000\u0000\u0b33\u0b34\u0001\u0000\u0000\u0000\u0b34\u0b35"+
		"\u0005\u0003\u0000\u0000\u0b35\u01ab\u0001\u0000\u0000\u0000\u0b36\u0b37"+
		"\u0007\u0013\u0000\u0000\u0b37\u01ad\u0001\u0000\u0000\u0000\u0b38\u0b39"+
		"\u0005 \u0000\u0000\u0b39\u0b3b\u0003\u01da\u00ed\u0000\u0b3a\u0b3c\u0003"+
		"\u0102\u0081\u0000\u0b3b\u0b3a\u0001\u0000\u0000\u0000\u0b3b\u0b3c\u0001"+
		"\u0000\u0000\u0000\u0b3c\u0b3e\u0001\u0000\u0000\u0000\u0b3d\u0b3f\u0003"+
		"\u01b4\u00da\u0000\u0b3e\u0b3d\u0001\u0000\u0000\u0000\u0b3e\u0b3f\u0001"+
		"\u0000\u0000\u0000\u0b3f\u0b41\u0001\u0000\u0000\u0000\u0b40\u0b42\u0003"+
		"\u0106\u0083\u0000\u0b41\u0b40\u0001\u0000\u0000\u0000\u0b41\u0b42\u0001"+
		"\u0000\u0000\u0000\u0b42\u0b44\u0001\u0000\u0000\u0000\u0b43\u0b45\u0003"+
		"\u010c\u0086\u0000\u0b44\u0b43\u0001\u0000\u0000\u0000\u0b44\u0b45\u0001"+
		"\u0000\u0000\u0000\u0b45\u0b4b\u0001\u0000\u0000\u0000\u0b46\u0b48\u0003"+
		"\u011a\u008d\u0000\u0b47\u0b49\u0005\u009d\u0000\u0000\u0b48\u0b47\u0001"+
		"\u0000\u0000\u0000\u0b48\u0b49\u0001\u0000\u0000\u0000\u0b49\u0b4c\u0001"+
		"\u0000\u0000\u0000\u0b4a\u0b4c\u0005\u009d\u0000\u0000\u0b4b\u0b46\u0001"+
		"\u0000\u0000\u0000\u0b4b\u0b4a\u0001\u0000\u0000\u0000\u0b4c\u01af\u0001"+
		"\u0000\u0000\u0000\u0b4d\u0b4e\u0005\u0087\u0000\u0000\u0b4e\u0b50\u0003"+
		"\u01da\u00ed\u0000\u0b4f\u0b51\u0003\u0102\u0081\u0000\u0b50\u0b4f\u0001"+
		"\u0000\u0000\u0000\u0b50\u0b51\u0001\u0000\u0000\u0000\u0b51\u0b52\u0001"+
		"\u0000\u0000\u0000\u0b52\u0b53\u0005\u0098\u0000\u0000\u0b53\u0b58\u0003"+
		"\u0006\u0003\u0000\u0b54\u0b55\u0005\u009b\u0000\u0000\u0b55\u0b57\u0003"+
		"\u0006\u0003\u0000\u0b56\u0b54\u0001\u0000\u0000\u0000\u0b57\u0b5a\u0001"+
		"\u0000\u0000\u0000\u0b58\u0b56\u0001\u0000\u0000\u0000\u0b58\u0b59\u0001"+
		"\u0000\u0000\u0000\u0b59\u0b5b\u0001\u0000\u0000\u0000\u0b5a\u0b58\u0001"+
		"\u0000\u0000\u0000\u0b5b\u0b5d\u0005\u0099\u0000\u0000\u0b5c\u0b5e\u0003"+
		"\u0106\u0083\u0000\u0b5d\u0b5c\u0001\u0000\u0000\u0000\u0b5d\u0b5e\u0001"+
		"\u0000\u0000\u0000\u0b5e\u0b60\u0001\u0000\u0000\u0000\u0b5f\u0b61\u0003"+
		"\u010c\u0086\u0000\u0b60\u0b5f\u0001\u0000\u0000\u0000\u0b60\u0b61\u0001"+
		"\u0000\u0000\u0000\u0b61\u0b67\u0001\u0000\u0000\u0000\u0b62\u0b64\u0003"+
		"\u011a\u008d\u0000\u0b63\u0b65\u0005\u009d\u0000\u0000\u0b64\u0b63\u0001"+
		"\u0000\u0000\u0000\u0b64\u0b65\u0001\u0000\u0000\u0000\u0b65\u0b68\u0001"+
		"\u0000\u0000\u0000\u0b66\u0b68\u0005\u009d\u0000\u0000\u0b67\u0b62\u0001"+
		"\u0000\u0000\u0000\u0b67\u0b66\u0001\u0000\u0000\u0000\u0b68\u01b1\u0001"+
		"\u0000\u0000\u0000\u0b69\u0b6b\u0005\u0084\u0000\u0000\u0b6a\u0b6c\u0007"+
		"\u0014\u0000\u0000\u0b6b\u0b6a\u0001\u0000\u0000\u0000\u0b6b\u0b6c\u0001"+
		"\u0000\u0000\u0000\u0b6c\u0b6d\u0001\u0000\u0000\u0000\u0b6d\u0b6f\u0003"+
		"\u01da\u00ed\u0000\u0b6e\u0b70\u0003\u0102\u0081\u0000\u0b6f\u0b6e\u0001"+
		"\u0000\u0000\u0000\u0b6f\u0b70\u0001\u0000\u0000\u0000\u0b70\u0b72\u0001"+
		"\u0000\u0000\u0000\u0b71\u0b73\u0003\u01b4\u00da\u0000\u0b72\u0b71\u0001"+
		"\u0000\u0000\u0000\u0b72\u0b73\u0001\u0000\u0000\u0000\u0b73\u0b75\u0001"+
		"\u0000\u0000\u0000\u0b74\u0b76\u0003\u0106\u0083\u0000\u0b75\u0b74\u0001"+
		"\u0000\u0000\u0000\u0b75\u0b76\u0001\u0000\u0000\u0000\u0b76\u0b78\u0001"+
		"\u0000\u0000\u0000\u0b77\u0b79\u0003\u010c\u0086\u0000\u0b78\u0b77\u0001"+
		"\u0000\u0000\u0000\u0b78\u0b79\u0001\u0000\u0000\u0000\u0b79\u0b7f\u0001"+
		"\u0000\u0000\u0000\u0b7a\u0b7c\u0003\u011a\u008d\u0000\u0b7b\u0b7d\u0005"+
		"\u009d\u0000\u0000\u0b7c\u0b7b\u0001\u0000\u0000\u0000\u0b7c\u0b7d\u0001"+
		"\u0000\u0000\u0000\u0b7d\u0b80\u0001\u0000\u0000\u0000\u0b7e\u0b80\u0005"+
		"\u009d\u0000\u0000\u0b7f\u0b7a\u0001\u0000\u0000\u0000\u0b7f\u0b7e\u0001"+
		"\u0000\u0000\u0000\u0b80\u01b3\u0001\u0000\u0000\u0000\u0b81\u0b83\u0005"+
		"\u0098\u0000\u0000\u0b82\u0b84\u0003\u0138\u009c\u0000\u0b83\u0b82\u0001"+
		"\u0000\u0000\u0000\u0b83\u0b84\u0001\u0000\u0000\u0000\u0b84\u0b85\u0001"+
		"\u0000\u0000\u0000\u0b85\u0b86\u0005\u0099\u0000\u0000\u0b86\u01b5\u0001"+
		"\u0000\u0000\u0000\u0b87\u0b89\u0005{\u0000\u0000\u0b88\u0b8a\u0003\u0102"+
		"\u0081\u0000\u0b89\u0b88\u0001\u0000\u0000\u0000\u0b89\u0b8a\u0001\u0000"+
		"\u0000\u0000\u0b8a\u0b8b\u0001\u0000\u0000\u0000\u0b8b\u0b8d\u0005\u0098"+
		"\u0000\u0000\u0b8c\u0b8e\u0003\u0180\u00c0\u0000\u0b8d\u0b8c\u0001\u0000"+
		"\u0000\u0000\u0b8d\u0b8e\u0001\u0000\u0000\u0000\u0b8e\u0b90\u0001\u0000"+
		"\u0000\u0000\u0b8f\u0b91\u0003\u013e\u009f\u0000\u0b90\u0b8f\u0001\u0000"+
		"\u0000\u0000\u0b90\u0b91\u0001\u0000\u0000\u0000\u0b91\u0b92\u0001\u0000"+
		"\u0000\u0000\u0b92\u0b94\u0003\u0006\u0003\u0000\u0b93\u0b95\u0003\u01da"+
		"\u00ed\u0000\u0b94\u0b93\u0001\u0000\u0000\u0000\u0b94\u0b95\u0001\u0000"+
		"\u0000\u0000\u0b95\u0b96\u0001\u0000\u0000\u0000\u0b96\u0b98\u0005\u0099"+
		"\u0000\u0000\u0b97\u0b99\u0003\u010c\u0086\u0000\u0b98\u0b97\u0001\u0000"+
		"\u0000\u0000\u0b98\u0b99\u0001\u0000\u0000\u0000\u0b99\u0b9a\u0001\u0000"+
		"\u0000\u0000\u0b9a\u0b9b\u0003\u011a\u008d\u0000\u0b9b\u01b7\u0001\u0000"+
		"\u0000\u0000\u0b9c\u0b9e\u0005V\u0000\u0000\u0b9d\u0b9f\u0005U\u0000\u0000"+
		"\u0b9e\u0b9d\u0001\u0000\u0000\u0000\u0b9e\u0b9f\u0001\u0000\u0000\u0000"+
		"\u0b9f\u0ba1\u0001\u0000\u0000\u0000\u0ba0\u0ba2\u0005Q\u0000\u0000\u0ba1"+
		"\u0ba0\u0001\u0000\u0000\u0000\u0ba1\u0ba2\u0001\u0000\u0000\u0000\u0ba2"+
		"\u0ba4\u0001\u0000\u0000\u0000\u0ba3\u0b9c\u0001\u0000\u0000\u0000\u0ba3"+
		"\u0ba4\u0001\u0000\u0000\u0000\u0ba4\u0ba5\u0001\u0000\u0000\u0000\u0ba5"+
		"\u0ba6\u0005b\u0000\u0000\u0ba6\u0ba8\u0003\u01da\u00ed\u0000\u0ba7\u0ba9"+
		"\u0003\u0102\u0081\u0000\u0ba8\u0ba7\u0001\u0000\u0000\u0000\u0ba8\u0ba9"+
		"\u0001\u0000\u0000\u0000\u0ba9\u0bab\u0001\u0000\u0000\u0000\u0baa\u0bac"+
		"\u0003\u01b4\u00da\u0000\u0bab\u0baa\u0001\u0000\u0000\u0000\u0bab\u0bac"+
		"\u0001\u0000\u0000\u0000\u0bac\u0bae\u0001\u0000\u0000\u0000\u0bad\u0baf"+
		"\u0003\u015c\u00ae\u0000\u0bae\u0bad\u0001\u0000\u0000\u0000\u0bae\u0baf"+
		"\u0001\u0000\u0000\u0000\u0baf\u0bb1\u0001\u0000\u0000\u0000\u0bb0\u0bb2"+
		"\u0003\u010c\u0086\u0000\u0bb1\u0bb0\u0001\u0000\u0000\u0000\u0bb1\u0bb2"+
		"\u0001\u0000\u0000\u0000\u0bb2\u0bb8\u0001\u0000\u0000\u0000\u0bb3\u0bb5"+
		"\u0003\u015e\u00af\u0000\u0bb4\u0bb6\u0005\u009d\u0000\u0000\u0bb5\u0bb4"+
		"\u0001\u0000\u0000\u0000\u0bb5\u0bb6\u0001\u0000\u0000\u0000\u0bb6\u0bb9"+
		"\u0001\u0000\u0000\u0000\u0bb7\u0bb9\u0005\u009d\u0000\u0000\u0bb8\u0bb3"+
		"\u0001\u0000\u0000\u0000\u0bb8\u0bb7\u0001\u0000\u0000\u0000\u0bb9\u01b9"+
		"\u0001\u0000\u0000\u0000\u0bba\u0bbb\u0005>\u0000\u0000\u0bbb\u0bbd\u0003"+
		"\u01da\u00ed\u0000\u0bbc\u0bbe\u0003\u0168\u00b4\u0000\u0bbd\u0bbc\u0001"+
		"\u0000\u0000\u0000\u0bbd\u0bbe\u0001\u0000\u0000\u0000\u0bbe\u0bc0\u0001"+
		"\u0000\u0000\u0000\u0bbf\u0bc1\u0003\u016e\u00b7\u0000\u0bc0\u0bbf\u0001"+
		"\u0000\u0000\u0000\u0bc0\u0bc1\u0001\u0000\u0000\u0000\u0bc1\u0bc3\u0001"+
		"\u0000\u0000\u0000\u0bc2\u0bc4\u0003\u010c\u0086\u0000\u0bc3\u0bc2\u0001"+
		"\u0000\u0000\u0000\u0bc3\u0bc4\u0001\u0000\u0000\u0000\u0bc4\u0bca\u0001"+
		"\u0000\u0000\u0000\u0bc5\u0bc7\u0003\u011a\u008d\u0000\u0bc6\u0bc8\u0005"+
		"\u009d\u0000\u0000\u0bc7\u0bc6\u0001\u0000\u0000\u0000\u0bc7\u0bc8\u0001"+
		"\u0000\u0000\u0000\u0bc8\u0bcb\u0001\u0000\u0000\u0000\u0bc9\u0bcb\u0005"+
		"\u009d\u0000\u0000\u0bca\u0bc5\u0001\u0000\u0000\u0000\u0bca\u0bc9\u0001"+
		"\u0000\u0000\u0000\u0bcb\u01bb\u0001\u0000\u0000\u0000\u0bcc\u0bcd\u0005"+
		"+\u0000\u0000\u0bcd\u0bcf\u0003\u01da\u00ed\u0000\u0bce\u0bd0\u0003\u0176"+
		"\u00bb\u0000\u0bcf\u0bce\u0001\u0000\u0000\u0000\u0bcf\u0bd0\u0001\u0000"+
		"\u0000\u0000\u0bd0\u0bd1\u0001\u0000\u0000\u0000\u0bd1\u0bd3\u0003\u0178"+
		"\u00bc\u0000\u0bd2\u0bd4\u0005\u009d\u0000\u0000\u0bd3\u0bd2\u0001\u0000"+
		"\u0000\u0000\u0bd3\u0bd4\u0001\u0000\u0000\u0000\u0bd4\u01bd\u0001\u0000"+
		"\u0000\u0000\u0bd5\u0bd6\u0005%\u0000\u0000\u0bd6\u0bd7\u0003\u0132\u0099"+
		"\u0000\u0bd7\u0bd9\u0003\u01da\u00ed\u0000\u0bd8\u0bda\u0003\u0168\u00b4"+
		"\u0000\u0bd9\u0bd8\u0001\u0000\u0000\u0000\u0bd9\u0bda\u0001\u0000\u0000"+
		"\u0000\u0bda\u0bdb\u0001\u0000\u0000\u0000\u0bdb\u0bdd\u0005\u0098\u0000"+
		"\u0000\u0bdc\u0bde\u0003\u0138\u009c\u0000\u0bdd\u0bdc\u0001\u0000\u0000"+
		"\u0000\u0bdd\u0bde\u0001\u0000\u0000\u0000\u0bde\u0bdf\u0001\u0000\u0000"+
		"\u0000\u0bdf\u0be1\u0005\u0099\u0000\u0000\u0be0\u0be2\u0003\u010c\u0086"+
		"\u0000\u0be1\u0be0\u0001\u0000\u0000\u0000\u0be1\u0be2\u0001\u0000\u0000"+
		"\u0000\u0be2\u0be3\u0001\u0000\u0000\u0000\u0be3\u0be4\u0005\u009d\u0000"+
		"\u0000\u0be4\u01bf\u0001\u0000\u0000\u0000\u0be5\u0be6\u0005-\u0000\u0000"+
		"\u0be6\u0bef\u0003\u0006\u0003\u0000\u0be7\u0be8\u0003\u012c\u0096\u0000"+
		"\u0be8\u0be9\u0005\u009d\u0000\u0000\u0be9\u0bf0\u0001\u0000\u0000\u0000"+
		"\u0bea\u0beb\u0003\u0134\u009a\u0000\u0beb\u0bec\u0005\u0094\u0000\u0000"+
		"\u0bec\u0bed\u0003\u014c\u00a6\u0000\u0bed\u0bee\u0005\u0095\u0000\u0000"+
		"\u0bee\u0bf0\u0001\u0000\u0000\u0000\u0bef\u0be7\u0001\u0000\u0000\u0000"+
		"\u0bef\u0bea\u0001\u0000\u0000\u0000\u0bf0\u01c1\u0001\u0000\u0000\u0000"+
		"\u0bf1\u0bf2\u0003\u012c\u0096\u0000\u0bf2\u0bf3\u0005\u009d\u0000\u0000"+
		"\u0bf3\u01c3\u0001\u0000\u0000\u0000\u0bf4\u0c02\u0003\u0134\u009a\u0000"+
		"\u0bf5\u0bf6\u0005\u0094\u0000\u0000\u0bf6\u0bf7\u0003\u0142\u00a1\u0000"+
		"\u0bf7\u0bfc\u0005\u0095\u0000\u0000\u0bf8\u0bf9\u0005\u00a8\u0000\u0000"+
		"\u0bf9\u0bfa\u0003\u0130\u0098\u0000\u0bfa\u0bfb\u0005\u009d\u0000\u0000"+
		"\u0bfb\u0bfd\u0001\u0000\u0000\u0000\u0bfc\u0bf8\u0001\u0000\u0000\u0000"+
		"\u0bfc\u0bfd\u0001\u0000\u0000\u0000\u0bfd\u0c03\u0001\u0000\u0000\u0000"+
		"\u0bfe\u0bff\u0003\u0198\u00cc\u0000\u0bff\u0c00\u0003@ \u0000\u0c00\u0c01"+
		"\u0005\u009d\u0000\u0000\u0c01\u0c03\u0001\u0000\u0000\u0000\u0c02\u0bf5"+
		"\u0001\u0000\u0000\u0000\u0c02\u0bfe\u0001\u0000\u0000\u0000\u0c03\u01c5"+
		"\u0001\u0000\u0000\u0000\u0c04\u0c05\u0005!\u0000\u0000\u0c05\u0c06\u0003"+
		"\u0006\u0003\u0000\u0c06\u0c07\u0003\u0128\u0094\u0000\u0c07\u0c08\u0005"+
		"\u009d\u0000\u0000\u0c08\u01c7\u0001\u0000\u0000\u0000\u0c09\u0c0a\u0005"+
		"d\u0000\u0000\u0c0a\u0c0b\u0005\u0096\u0000\u0000\u0c0b\u0c0c\u0003\u0138"+
		"\u009c\u0000\u0c0c\u0c15\u0005\u0097\u0000\u0000\u0c0d\u0c0e\u0005\u0094"+
		"\u0000\u0000\u0c0e\u0c0f\u0003\u0142\u00a1\u0000\u0c0f\u0c10\u0005\u0095"+
		"\u0000\u0000\u0c10\u0c16\u0001\u0000\u0000\u0000\u0c11\u0c12\u0003\u0198"+
		"\u00cc\u0000\u0c12\u0c13\u0003@ \u0000\u0c13\u0c14\u0005\u009d\u0000\u0000"+
		"\u0c14\u0c16\u0001\u0000\u0000\u0000\u0c15\u0c0d\u0001\u0000\u0000\u0000"+
		"\u0c15\u0c11\u0001\u0000\u0000\u0000\u0c16\u01c9\u0001\u0000\u0000\u0000"+
		"\u0c17\u0c18\u0005\u00a7\u0000\u0000\u0c18\u0c19\u0003\u01da\u00ed\u0000"+
		"\u0c19\u0c1a\u0005\u0098\u0000\u0000\u0c1a\u0c1b\u0005\u0099\u0000\u0000"+
		"\u0c1b\u0c1c\u0003\u015a\u00ad\u0000\u0c1c\u01cb\u0001\u0000\u0000\u0000"+
		"\u0c1d\u0c1e\u0003\u01da\u00ed\u0000\u0c1e\u0c20\u0005\u0098\u0000\u0000"+
		"\u0c1f\u0c21\u0003\u0138\u009c\u0000\u0c20\u0c1f\u0001\u0000\u0000\u0000"+
		"\u0c20\u0c21\u0001\u0000\u0000\u0000\u0c21\u0c22\u0001\u0000\u0000\u0000"+
		"\u0c22\u0c24\u0005\u0099\u0000\u0000\u0c23\u0c25\u0003\u0158\u00ac\u0000"+
		"\u0c24\u0c23\u0001\u0000\u0000\u0000\u0c24\u0c25\u0001\u0000\u0000\u0000"+
		"\u0c25\u0c26\u0001\u0000\u0000\u0000\u0c26\u0c27\u0003\u015a\u00ad\u0000"+
		"\u0c27\u01cd\u0001\u0000\u0000\u0000\u0c28\u0c2a\u0003\u01d0\u00e8\u0000"+
		"\u0c29\u0c2b\u0003\u0102\u0081\u0000\u0c2a\u0c29\u0001\u0000\u0000\u0000"+
		"\u0c2a\u0c2b\u0001\u0000\u0000\u0000\u0c2b\u0c2c\u0001\u0000\u0000\u0000"+
		"\u0c2c\u0c2e\u0005\u0098\u0000\u0000\u0c2d\u0c2f\u0003\u0138\u009c\u0000"+
		"\u0c2e\u0c2d\u0001\u0000\u0000\u0000\u0c2e\u0c2f\u0001\u0000\u0000\u0000"+
		"\u0c2f\u0c30\u0001\u0000\u0000\u0000\u0c30\u0c32\u0005\u0099\u0000\u0000"+
		"\u0c31\u0c33\u0003\u010c\u0086\u0000\u0c32\u0c31\u0001\u0000\u0000\u0000"+
		"\u0c32\u0c33\u0001\u0000\u0000\u0000\u0c33\u0c39\u0001\u0000\u0000\u0000"+
		"\u0c34\u0c3a\u0003\u0136\u009b\u0000\u0c35\u0c36\u0003\u0198\u00cc\u0000"+
		"\u0c36\u0c37\u0003@ \u0000\u0c37\u0c38\u0005\u009d\u0000\u0000\u0c38\u0c3a"+
		"\u0001\u0000\u0000\u0000\u0c39\u0c34\u0001\u0000\u0000\u0000\u0c39\u0c35"+
		"\u0001\u0000\u0000\u0000\u0c3a\u01cf\u0001\u0000\u0000\u0000\u0c3b\u0c41"+
		"\u0003\u01da\u00ed\u0000\u0c3c\u0c3d\u0003\u01da\u00ed\u0000\u0c3d\u0c3e"+
		"\u0005\u00ac\u0000\u0000\u0c3e\u0c3f\u0003\u01da\u00ed\u0000\u0c3f\u0c41"+
		"\u0001\u0000\u0000\u0000\u0c40\u0c3b\u0001\u0000\u0000\u0000\u0c40\u0c3c"+
		"\u0001\u0000\u0000\u0000\u0c41\u0c49\u0001\u0000\u0000\u0000\u0c42\u0c44"+
		"\u0003\u001c\u000e\u0000\u0c43\u0c42\u0001\u0000\u0000\u0000\u0c43\u0c44"+
		"\u0001\u0000\u0000\u0000\u0c44\u0c45\u0001\u0000\u0000\u0000\u0c45\u0c46"+
		"\u0005\u009a\u0000\u0000\u0c46\u0c48\u0003\u01da\u00ed\u0000\u0c47\u0c43"+
		"\u0001\u0000\u0000\u0000\u0c48\u0c4b\u0001\u0000\u0000\u0000\u0c49\u0c47"+
		"\u0001\u0000\u0000\u0000\u0c49\u0c4a\u0001\u0000\u0000\u0000\u0c4a\u01d1"+
		"\u0001\u0000\u0000\u0000\u0c4b\u0c49\u0001\u0000\u0000\u0000\u0c4c\u0c4e"+
		"\u0005L\u0000\u0000\u0c4d\u0c4f\u0005\u001f\u0000\u0000\u0c4e\u0c4d\u0001"+
		"\u0000\u0000\u0000\u0c4e\u0c4f\u0001\u0000\u0000\u0000\u0c4f\u0c50\u0001"+
		"\u0000\u0000\u0000\u0c50\u0c51\u0003\u0154\u00aa\u0000\u0c51\u0c57\u0005"+
		"\u0098\u0000\u0000\u0c52\u0c55\u0003\u013c\u009e\u0000\u0c53\u0c54\u0005"+
		"\u009b\u0000\u0000\u0c54\u0c56\u0003\u013c\u009e\u0000\u0c55\u0c53\u0001"+
		"\u0000\u0000\u0000\u0c55\u0c56\u0001\u0000\u0000\u0000\u0c56\u0c58\u0001"+
		"\u0000\u0000\u0000\u0c57\u0c52\u0001\u0000\u0000\u0000\u0c57\u0c58\u0001"+
		"\u0000\u0000\u0000\u0c58\u0c59\u0001\u0000\u0000\u0000\u0c59\u0c5a\u0005"+
		"\u0099\u0000\u0000\u0c5a\u0c5b\u0003\u015a\u00ad\u0000\u0c5b\u01d3\u0001"+
		"\u0000\u0000\u0000\u0c5c\u0c5d\u0003\u0006\u0003\u0000\u0c5d\u0c60\u0003"+
		"\u01da\u00ed\u0000\u0c5e\u0c5f\u0005\u00a8\u0000\u0000\u0c5f\u0c61\u0003"+
		"$\u0012\u0000\u0c60\u0c5e\u0001\u0000\u0000\u0000\u0c60\u0c61\u0001\u0000"+
		"\u0000\u0000\u0c61\u01d5\u0001\u0000\u0000\u0000\u0c62\u0c64\u0005\u0098"+
		"\u0000\u0000\u0c63\u0c65\u0003\u001e\u000f\u0000\u0c64\u0c63\u0001\u0000"+
		"\u0000\u0000\u0c64\u0c65\u0001\u0000\u0000\u0000\u0c65\u0c66\u0001\u0000"+
		"\u0000\u0000\u0c66\u0c67\u0005\u0099\u0000\u0000\u0c67\u01d7\u0001\u0000"+
		"\u0000\u0000\u0c68\u0c6a\u0005\u0098\u0000\u0000\u0c69\u0c6b\u0003\u001e"+
		"\u000f\u0000\u0c6a\u0c69\u0001\u0000\u0000\u0000\u0c6a\u0c6b\u0001\u0000"+
		"\u0000\u0000\u0c6b\u0c6c\u0001\u0000\u0000\u0000\u0c6c\u0c6e\u0005\u0099"+
		"\u0000\u0000\u0c6d\u0c6f\u0003N\'\u0000\u0c6e\u0c6d\u0001\u0000\u0000"+
		"\u0000\u0c6e\u0c6f\u0001\u0000\u0000\u0000\u0c6f\u01d9\u0001\u0000\u0000"+
		"\u0000\u0c70\u0ca0\u0005\u0089\u0000\u0000\u0c71\u0ca0\u0005\u0010\u0000"+
		"\u0000\u0c72\u0ca0\u0005\u0011\u0000\u0000\u0c73\u0ca0\u0005\u0012\u0000"+
		"\u0000\u0c74\u0ca0\u0005\u0014\u0000\u0000\u0c75\u0ca0\u0005\u0015\u0000"+
		"\u0000\u0c76\u0c77\u0004\u00ed9\u0000\u0c77\u0ca0\u0005\u0016\u0000\u0000"+
		"\u0c78\u0ca0\u0005\u001a\u0000\u0000\u0c79\u0ca0\u0005&\u0000\u0000\u0c7a"+
		"\u0ca0\u0005)\u0000\u0000\u0c7b\u0ca0\u0005,\u0000\u0000\u0c7c\u0ca0\u0005"+
		"6\u0000\u0000\u0c7d\u0ca0\u00057\u0000\u0000\u0c7e\u0ca0\u00059\u0000"+
		"\u0000\u0c7f\u0ca0\u0005@\u0000\u0000\u0c80\u0ca0\u0005B\u0000\u0000\u0c81"+
		"\u0ca0\u0005C\u0000\u0000\u0c82\u0ca0\u0005F\u0000\u0000\u0c83\u0ca0\u0005"+
		"K\u0000\u0000\u0c84\u0ca0\u0005M\u0000\u0000\u0c85\u0ca0\u0005Q\u0000"+
		"\u0000\u0c86\u0ca0\u0005W\u0000\u0000\u0c87\u0ca0\u0005[\u0000\u0000\u0c88"+
		"\u0ca0\u0005\\\u0000\u0000\u0c89\u0ca0\u0005l\u0000\u0000\u0c8a\u0ca0"+
		"\u0005p\u0000\u0000\u0c8b\u0ca0\u0005t\u0000\u0000\u0c8c\u0ca0\u0005u"+
		"\u0000\u0000\u0c8d\u0ca0\u0005w\u0000\u0000\u0c8e\u0ca0\u0005x\u0000\u0000"+
		"\u0c8f\u0ca0\u0005y\u0000\u0000\u0c90\u0ca0\u0005z\u0000\u0000\u0c91\u0ca0"+
		"\u0005{\u0000\u0000\u0c92\u0ca0\u0005|\u0000\u0000\u0c93\u0ca0\u0005}"+
		"\u0000\u0000\u0c94\u0ca0\u0005~\u0000\u0000\u0c95\u0ca0\u0005\u007f\u0000"+
		"\u0000\u0c96\u0ca0\u0005\u0080\u0000\u0000\u0c97\u0ca0\u0005\u0081\u0000"+
		"\u0000\u0c98\u0ca0\u0005\u0082\u0000\u0000\u0c99\u0ca0\u0005\u0083\u0000"+
		"\u0000\u0c9a\u0ca0\u0005\u0084\u0000\u0000\u0c9b\u0ca0\u0005\u0085\u0000"+
		"\u0000\u0c9c\u0ca0\u0005\u0086\u0000\u0000\u0c9d\u0ca0\u0005\u0087\u0000"+
		"\u0000\u0c9e\u0ca0\u0005\u0088\u0000\u0000\u0c9f\u0c70\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c71\u0001\u0000\u0000\u0000\u0c9f\u0c72\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c73\u0001\u0000\u0000\u0000\u0c9f\u0c74\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c75\u0001\u0000\u0000\u0000\u0c9f\u0c76\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c78\u0001\u0000\u0000\u0000\u0c9f\u0c79\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c7a\u0001\u0000\u0000\u0000\u0c9f\u0c7b\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c7c\u0001\u0000\u0000\u0000\u0c9f\u0c7d\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c7e\u0001\u0000\u0000\u0000\u0c9f\u0c7f\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c80\u0001\u0000\u0000\u0000\u0c9f\u0c81\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c82\u0001\u0000\u0000\u0000\u0c9f\u0c83\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c84\u0001\u0000\u0000\u0000\u0c9f\u0c85\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c86\u0001\u0000\u0000\u0000\u0c9f\u0c87\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c88\u0001\u0000\u0000\u0000\u0c9f\u0c89\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c8a\u0001\u0000\u0000\u0000\u0c9f\u0c8b\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c8c\u0001\u0000\u0000\u0000\u0c9f\u0c8d\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c8e\u0001\u0000\u0000\u0000\u0c9f\u0c8f\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c90\u0001\u0000\u0000\u0000\u0c9f\u0c91\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c92\u0001\u0000\u0000\u0000\u0c9f\u0c93\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c94\u0001\u0000\u0000\u0000\u0c9f\u0c95\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c96\u0001\u0000\u0000\u0000\u0c9f\u0c97\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c98\u0001\u0000\u0000\u0000\u0c9f\u0c99\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c9a\u0001\u0000\u0000\u0000\u0c9f\u0c9b\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c9c\u0001\u0000\u0000\u0000\u0c9f\u0c9d\u0001\u0000\u0000"+
		"\u0000\u0c9f\u0c9e\u0001\u0000\u0000\u0000\u0ca0\u01db\u0001\u0000\u0000"+
		"\u0000\u01b7\u01dd\u01e0\u01e3\u01e8\u01ee\u01f4\u01f6\u01ff\u0202\u0207"+
		"\u020b\u0213\u0215\u021e\u022a\u022f\u0231\u0239\u023f\u0243\u0247\u024b"+
		"\u0253\u0259\u025d\u0262\u026b\u0273\u027d\u0283\u0289\u028f\u0292\u0295"+
		"\u029a\u029f\u02a4\u02ad\u02b1\u02b3\u02b8\u02c6\u02ce\u02d5\u02f5\u02f7"+
		"\u0302\u0304\u0309\u030b\u0317\u0322\u0326\u0328\u0330\u0332\u0335\u0337"+
		"\u033c\u035c\u036c\u036e\u0376\u0379\u038a\u0390\u039c\u03a0\u03a5\u03a9"+
		"\u03b0\u03b8\u03c1\u03d6\u03db\u03de\u03ed\u03f1\u03f3\u03f6\u03fb\u0402"+
		"\u0408\u040e\u0415\u0418\u041b\u0423\u042b\u0436\u043b\u0440\u0442\u044b"+
		"\u0453\u045a\u0462\u0466\u046f\u0474\u0476\u047f\u0487\u048c\u0493\u049b"+
		"\u049f\u04a6\u04ac\u04b1\u04b9\u04be\u04c5\u04cc\u04d0\u04d6\u04dd\u04e1"+
		"\u04e4\u04ea\u04ed\u04f3\u04fa\u04fe\u0501\u0509\u0510\u0519\u051e\u0525"+
		"\u0531\u053c\u0544\u0549\u0552\u055c\u0565\u056b\u056e\u0573\u0577\u057b"+
		"\u0580\u0588\u0590\u059e\u05a8\u05be\u05c2\u05c6\u05cb\u05d6\u05e2\u05e7"+
		"\u05ef\u05f4\u05f7\u05fc\u0603\u0606\u0613\u061f\u062b\u0633\u0635\u0639"+
		"\u063d\u0646\u064a\u064f\u0652\u0655\u0659\u065b\u0665\u066c\u0671\u0676"+
		"\u0679\u067d\u0685\u068a\u0691\u0697\u06a1\u06a9\u06b2\u06b9\u06c1\u06ca"+
		"\u06d5\u06d8\u06dd\u06e5\u06e9\u06eb\u06ef\u06f3\u06f7\u06fa\u0702\u0705"+
		"\u070f\u0713\u0715\u071e\u0723\u0729\u072c\u0732\u0736\u073e\u0747\u074f"+
		"\u0752\u0759\u0760\u0764\u0767\u076d\u0771\u0777\u0785\u078b\u0791\u0794"+
		"\u0797\u079e\u07a3\u07a6\u07a9\u07b0\u07ba\u07bd\u07c1\u07c9\u07d0\u07d5"+
		"\u07da\u07df\u07e3\u07e6\u07e9\u07f2\u07f8\u0800\u0806\u080d\u0813\u0818"+
		"\u0821\u0827\u0833\u0838\u0841\u0846\u084a\u0851\u085a\u0861\u0864\u0867"+
		"\u086b\u0870\u0886\u088e\u0892\u0894\u08a1\u08a5\u08ac\u08b8\u08be\u08c2"+
		"\u08c6\u08cc\u08d2\u08d4\u08db\u08df\u08e2\u08e6\u08eb\u08ee\u08f1\u08f8"+
		"\u08fb\u0900\u0905\u0907\u090a\u090d\u0913\u0916\u0927\u092f\u0932\u093c"+
		"\u0943\u0946\u094c\u0973\u0979\u097d\u0988\u0992\u099b\u09a1\u09a4\u09ac"+
		"\u09b0\u09b6\u09bc\u09c2\u09cd\u09d1\u09d3\u09dd\u09e3\u09e6\u09f3\u09f9"+
		"\u09fc\u09ff\u0a06\u0a0b\u0a0f\u0a13\u0a24\u0a27\u0a2c\u0a30\u0a34\u0a3d"+
		"\u0a40\u0a45\u0a49\u0a4e\u0a52\u0a54\u0a5f\u0a63\u0a65\u0a6a\u0a6f\u0a76"+
		"\u0a7c\u0a81\u0a88\u0a8c\u0a92\u0a99\u0aa3\u0aa6\u0aa9\u0aae\u0ab4\u0ab8"+
		"\u0aba\u0ac1\u0ac8\u0ade\u0ae2\u0aeb\u0aef\u0af1\u0af4\u0b14\u0b1c\u0b21"+
		"\u0b23\u0b2c\u0b30\u0b32\u0b3b\u0b3e\u0b41\u0b44\u0b48\u0b4b\u0b50\u0b58"+
		"\u0b5d\u0b60\u0b64\u0b67\u0b6b\u0b6f\u0b72\u0b75\u0b78\u0b7c\u0b7f\u0b83"+
		"\u0b89\u0b8d\u0b90\u0b94\u0b98\u0b9e\u0ba1\u0ba3\u0ba8\u0bab\u0bae\u0bb1"+
		"\u0bb5\u0bb8\u0bbd\u0bc0\u0bc3\u0bc7\u0bca\u0bcf\u0bd3\u0bd9\u0bdd\u0be1"+
		"\u0bef\u0bfc\u0c02\u0c15\u0c20\u0c24\u0c2a\u0c2e\u0c32\u0c39\u0c40\u0c43"+
		"\u0c49\u0c4e\u0c55\u0c57\u0c60\u0c64\u0c6a\u0c6e\u0c9f";
	public static final String _serializedATN = Utils.join(
		new String[] {
			_serializedATNSegment0,
			_serializedATNSegment1
		},
		""
	);
	public static final ATN _ATN =
		new ATNDeserializer().deserialize(_serializedATN.toCharArray());
	static {
		_decisionToDFA = new DFA[_ATN.getNumberOfDecisions()];
		for (int i = 0; i < _ATN.getNumberOfDecisions(); i++) {
			_decisionToDFA[i] = new DFA(_ATN.getDecisionState(i), i);
		}
	}
}