package org.refactoringminer.astDiff.utils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TypeSet;

import extension.base.Utf16CharStream;
import extension.base.lang.csharp.CSharpLexer;
import extension.base.lang.csharp.CSharpParser;
import extension.base.lang.csharp.CSharpParser.*;

/**
 * Generates the AST diff tree of a C# file from the ANTLR parse tree of the C# grammar, which is also used to generate the RefactoringMiner model,
 * with the node types and the structure of the tree-sitter-c-sharp trees, i.e., the trees that a correct tree-sitter parse gives.
 * The named nodes are built from the rules of the parse tree; the keywords and the punctuation are the remaining tokens,
 * placed in the smallest node that covers them, and the comments and the preprocessor directives are placed like the extras of tree-sitter.
 * The #if, #elif and #else branches are grouped in preproc_if, preproc_elif and preproc_else nodes, and the inactive branches,
 * which the grammar skips, are parsed again in a wrapper made for their context (members, statements, enum members, attributes, else clause, initializer).
 * Where tree-sitter misparses, e.g., a postfix ?. or invocation that takes a prefix, binary or cast expression, the tree is the correct one.
 */
public class CSharpTreeGenerator {
	private static final String INLINE = "";
	private static final Pattern ESCAPE = Pattern.compile("\\\\(x[0-9a-fA-F]{1,4}|u[0-9a-fA-F]{4}|U[0-9a-fA-F]{8}|[abefnrtv'\"\\\\?0])");
	private static final Set<String> CONSTRAINT_KEYWORDS = Set.of("notnull", "unmanaged");

	public static TreeContext generate(String content) {
		CSharpLexer lexer = new CSharpLexer(new Utf16CharStream(content));
		CommonTokenStream tokens = new CommonTokenStream(lexer);
		CSharpParser parser = new CSharpParser(tokens);
		Compilation_unitContext unit = parser.compilation_unit();
		return generate(content, tokens, unit);
	}

	public static TreeContext generate(String content, CommonTokenStream tokens, Compilation_unitContext unit) {
		TreeContext context = new TreeContext();
		CSharpTreeGenerator generator = new CSharpTreeGenerator(content, tokens);
		Node root = generator.root(unit);
		context.setRoot(generator.toTree(root, context));
		return context;
	}

	/**
	 * The #if groups whose branches are all code in their context, i.e., the groups placed in preproc_if nodes whose inactive branches parse,
	 * with the [start, end) offsets of the line of each directive of the group, without its line break, i.e., #if NET20 ... #else ... #endif around members;
	 * only the groups whose directives are tokens, so the groups in skipped sections are found once the directives around them are blanked.
	 */
	public static List<List<int[]>> codeGroups(String content, CommonTokenStream tokens, Compilation_unitContext unit) {
		CSharpTreeGenerator generator = new CSharpTreeGenerator(content, tokens);
		generator.codeGroups = new ArrayList<>();
		generator.root(unit);
		return generator.codeGroups;
	}

	/**
	 * The tree in the format of the tree-sitter dumps used to compare the trees: a line per node with its depth, type, start and end, and the label of a leaf.
	 */
	public static String dump(String content) {
		CSharpLexer lexer = new CSharpLexer(new Utf16CharStream(content));
		CommonTokenStream tokens = new CommonTokenStream(lexer);
		CSharpParser parser = new CSharpParser(tokens);
		Compilation_unitContext unit = parser.compilation_unit();
		CSharpTreeGenerator generator = new CSharpTreeGenerator(content, tokens);
		Node root = generator.root(unit);
		StringBuilder sb = new StringBuilder();
		generator.dump(root, 0, sb);
		return sb.toString();
	}

	private static class Node {
		private final String type;
		private int start = -1;
		private int end = -1;
		private Node parent;
		private final List<Node> children = new ArrayList<>();
		private boolean leaf;

		private Node(String type) {
			this.type = type;
		}

		private Node add(Node child) {
			if(child == null) {
				return this;
			}
			if(child.type.equals(INLINE)) {
				for(Node grandChild : new ArrayList<>(child.children)) {
					add(grandChild);
				}
			}
			else {
				child.parent = this;
				children.add(child);
			}
			return this;
		}

		private void addFirst(List<Node> nodes) {
			int index = 0;
			for(Node node : nodes) {
				node.parent = this;
				children.add(index++, node);
			}
		}

		private void computeRange() {
			for(Node child : children) {
				child.computeRange();
			}
			if(start < 0 && !children.isEmpty()) {
				start = children.get(0).start;
				end = children.get(children.size() - 1).end;
			}
		}

		private int depth() {
			int depth = 0;
			for(Node node = parent; node != null; node = node.parent) {
				depth++;
			}
			return depth;
		}
	}

	private final String content;
	private final CommonTokenStream tokens;
	//the tokens that are part of a node already
	private final BitSet consumed = new BitSet();
	//the directive lines of the placed groups whose inactive branches parse, when they are asked for
	private List<List<int[]>> codeGroups;
	//whether an inactive branch of the group being placed is not code in its context
	private boolean unparsedBranch;
	//the groups at the edge of a statement or declaration, whose code is in the statement or declaration, and whose directives are placed like comments
	private final List<List<Directive>> edgeGroups = new ArrayList<>();

	private CSharpTreeGenerator(String content, CommonTokenStream tokens) {
		this.content = content;
		this.tokens = tokens;
	}

	private Node root(Compilation_unitContext unit) {
		Node root = new Node("compilation_unit");
		root.start = 0;
		root.end = content.length();
		addChildren(root, unit);
		root.computeRange();
		addTokens(root);
		List<List<Directive>> groups = conditionalGroups();
		List<List<Directive>> unplaced = new ArrayList<>();
		for(List<Directive> group : groups) {
			unparsedBranch = false;
			if(!addConditional(root, group)) {
				unplaced.add(group);
			}
			else if(codeGroups != null && !unparsedBranch) {
				List<int[]> lines = new ArrayList<>();
				for(Directive directive : group) {
					lines.add(new int[] {directive.hash, directive.textEnd});
				}
				codeGroups.add(lines);
			}
		}
		addExtras(root, groups, unplaced);
		root.start = root.children.isEmpty() ? content.length() : root.children.get(0).start;
		return root;
	}

	// ---------------------------------------------------------------------
	// nodes
	// ---------------------------------------------------------------------

	private static Node node(String type, int start, int end) {
		Node node = new Node(type);
		node.start = start;
		node.end = end;
		return node;
	}

	private static Node node(String type, Token start, Token stop) {
		return node(type, start.getStartIndex(), stop.getStopIndex() + 1);
	}

	private static Node node(String type, ParserRuleContext ctx) {
		return node(type, ctx.start, ctx.stop);
	}

	private static Node node(String type, Node first, Node last) {
		return node(type, first.start, last.end);
	}

	private static Node group() {
		return new Node(INLINE);
	}

	//a named leaf with the text of a token
	private Node leaf(String type, Token token) {
		if(token.getTokenIndex() >= 0) {
			consumed.set(token.getTokenIndex());
		}
		Node leaf = node(type, token, token);
		leaf.leaf = true;
		return leaf;
	}

	private static Node leaf(String type, int start, int end) {
		Node leaf = node(type, start, end);
		leaf.leaf = true;
		return leaf;
	}

	//an anonymous leaf, whose type is its text
	private Node anon(Token token) {
		return leaf(token.getText(), token);
	}

	//an anonymous leaf made of several adjacent tokens, like >> from > >
	private Node anon(ParserRuleContext ctx) {
		for(int i = ctx.start.getTokenIndex(); i <= ctx.stop.getTokenIndex(); i++) {
			consumed.set(i);
		}
		String text = content.substring(ctx.start.getStartIndex(), ctx.stop.getStopIndex() + 1);
		return leaf(text, ctx.start.getStartIndex(), ctx.stop.getStopIndex() + 1);
	}

	private static Token token(ParseTree tree) {
		return tree instanceof TerminalNode ? ((TerminalNode)tree).getSymbol() : null;
	}

	private static boolean isToken(ParseTree tree, int type) {
		return tree instanceof TerminalNode && ((TerminalNode)tree).getSymbol().getType() == type;
	}

	private static List<ParseTree> kids(ParserRuleContext ctx) {
		return ctx.children == null ? List.of() : ctx.children;
	}

	private static int indexOf(ParserRuleContext ctx, int tokenType, int from) {
		List<ParseTree> children = kids(ctx);
		for(int i = from; i < children.size(); i++) {
			if(isToken(children.get(i), tokenType)) {
				return i;
			}
		}
		return -1;
	}

	private void addChildren(Node target, ParserRuleContext ctx) {
		addChildren(target, ctx, 0, kids(ctx).size());
	}

	private void addChildren(Node target, ParserRuleContext ctx, int from, int to) {
		List<ParseTree> children = kids(ctx);
		for(int i = from; i < to; i++) {
			ParseTree child = children.get(i);
			if(child instanceof Right_arrowContext && i + 1 < to && ARROW_CLAUSE_RULES.contains(ctx.getRuleIndex())) {
				Node body = build(children.get(i + 1));
				Node clause = node("arrow_expression_clause", ((Right_arrowContext)child).start.getStartIndex(), body.end);
				clause.add(anon((Right_arrowContext)child));
				clause.add(body);
				target.add(clause);
				i++;
			}
			else {
				target.add(build(child));
			}
		}
	}

	//the rules whose => expression is an arrow expression clause
	private static final Set<Integer> ARROW_CLAUSE_RULES = Set.of(CSharpParser.RULE_method_declaration, CSharpParser.RULE_property_declaration, CSharpParser.RULE_indexer_declaration,
			CSharpParser.RULE_body, CSharpParser.RULE_accessor_body, CSharpParser.RULE_event_accessor_body, CSharpParser.RULE_local_function_body);

	//the node of the children between two tokens, like the parameter list between ( and )
	private Node between(String type, ParserRuleContext ctx, int open, int close) {
		List<ParseTree> children = kids(ctx);
		Node node = node(type, token(children.get(open)), token(children.get(close)));
		addChildren(node, ctx, open + 1, close);
		return node;
	}

	//the nodes of the children, or the node of the only child
	private Node children(ParserRuleContext ctx) {
		Node group = group();
		addChildren(group, ctx);
		if(group.children.size() == 1) {
			Node child = group.children.get(0);
			child.parent = null;
			return child;
		}
		if(!group.children.isEmpty()) {
			group.start = group.children.get(0).start;
			group.end = group.children.get(group.children.size() - 1).end;
		}
		return group;
	}

	private Node build(ParseTree tree) {
		if(tree instanceof TerminalNode) {
			return null;
		}
		ParserRuleContext ctx = (ParserRuleContext)tree;
		switch(ctx.getRuleIndex()) {
			case CSharpParser.RULE_identifier:
				return identifier(ctx.start);
			case CSharpParser.RULE_global_statement:
				return withChildren("global_statement", ctx);
			case CSharpParser.RULE_extern_alias_directive:
				return withChildren("extern_alias_directive", ctx);
			case CSharpParser.RULE_using_directive:
				return withChildren("using_directive", ctx);
			case CSharpParser.RULE_namespace_declaration:
				return withBody("namespace_declaration", ctx);
			case CSharpParser.RULE_file_scoped_namespace_declaration:
				return fileScopedNamespace((File_scoped_namespace_declarationContext)ctx);
			case CSharpParser.RULE_qualified_identifier:
				return qualifiedIdentifier((Qualified_identifierContext)ctx);
			case CSharpParser.RULE_namespace_body:
			case CSharpParser.RULE_class_body:
			case CSharpParser.RULE_struct_body:
				return withChildren("declaration_list", ctx);
			case CSharpParser.RULE_global_attribute_section:
				return withChildren("global_attribute", ctx);
			case CSharpParser.RULE_global_attribute_target:
				return anon(ctx.start);
			case CSharpParser.RULE_attribute_section:
				return attributeSection(ctx);
			case CSharpParser.RULE_attribute:
				return attribute((AttributeContext)ctx);
			case CSharpParser.RULE_attribute_argument:
				return attributeArgument((Attribute_argumentContext)ctx);
			case CSharpParser.RULE_namespace_or_type_name:
				if(ctx.getChildCount() == 1 && (ctx.getText().equals("nint") || ctx.getText().equals("nuint"))) {
					return leaf("predefined_type", ctx.start);
				}
				return name((Namespace_or_type_nameContext)ctx).node;
			case CSharpParser.RULE_qualified_alias_member:
				return qualifiedAliasMember((Qualified_alias_memberContext)ctx);
			case CSharpParser.RULE_unbound_type_name:
				return unboundTypeName((Unbound_type_nameContext)ctx);
			case CSharpParser.RULE_type_:
				return type((Type_Context)ctx);
			case CSharpParser.RULE_base_type:
				return baseType((Base_typeContext)ctx);
			case CSharpParser.RULE_simple_type:
			case CSharpParser.RULE_numeric_type:
			case CSharpParser.RULE_integral_type:
			case CSharpParser.RULE_floating_point_type:
			case CSharpParser.RULE_predefined_type:
				return leaf("predefined_type", ctx.start);
			case CSharpParser.RULE_class_type:
				return isToken(ctx.getChild(0), CSharpLexer.OBJECT) || isToken(ctx.getChild(0), CSharpLexer.STRING) ? leaf("predefined_type", ctx.start) : children(ctx);
			case CSharpParser.RULE_return_type:
				return isToken(ctx.getChild(0), CSharpLexer.VOID) ? leaf("predefined_type", ctx.start) : children(ctx);
			case CSharpParser.RULE_tuple_type:
				return withChildren("tuple_type", ctx);
			case CSharpParser.RULE_tuple_element:
				return withChildren("tuple_element", ctx);
			case CSharpParser.RULE_function_pointer_type:
				return functionPointerType(ctx);
			case CSharpParser.RULE_function_pointer_parameter:
				return withChildren("function_pointer_parameter", ctx);
			case CSharpParser.RULE_pointer_type:
				return pointerType((Pointer_typeContext)ctx);
			case CSharpParser.RULE_rank_specifier:
				return withChildren("array_rank_specifier", ctx);
			case CSharpParser.RULE_type_argument_list:
			case CSharpParser.RULE_generic_dimension_specifier:
				return withChildren("type_argument_list", ctx);
			case CSharpParser.RULE_type_parameter_list:
			case CSharpParser.RULE_variant_type_parameter_list:
				return withChildren("type_parameter_list", ctx);
			case CSharpParser.RULE_type_parameter:
			case CSharpParser.RULE_variant_type_parameter:
				return withChildren("type_parameter", ctx);
			case CSharpParser.RULE_class_base:
				return classBase((Class_baseContext)ctx);
			case CSharpParser.RULE_struct_interfaces:
			case CSharpParser.RULE_interface_base:
			case CSharpParser.RULE_enum_base:
				return withChildren("base_list", ctx);
			case CSharpParser.RULE_argument_list_parens:
			case CSharpParser.RULE_method_invocation:
				return withChildren("argument_list", ctx);
			case CSharpParser.RULE_type_parameter_constraints_clause:
				return withChildren("type_parameter_constraints_clause", ctx);
			case CSharpParser.RULE_type_parameter_constraint:
				return typeParameterConstraint(ctx);
			case CSharpParser.RULE_constructor_constraint:
				return withChildren("constructor_constraint", ctx);
			case CSharpParser.RULE_type_declaration:
			case CSharpParser.RULE_class_member_declaration:
			case CSharpParser.RULE_struct_member_declaration:
				return member(ctx);
			case CSharpParser.RULE_all_member_modifier:
				return withChildren("modifier", ctx);
			case CSharpParser.RULE_common_member_declaration:
				return commonMember((Common_member_declarationContext)ctx);
			case CSharpParser.RULE_typed_member_declaration:
				return typedMember((Typed_member_declarationContext)ctx);
			case CSharpParser.RULE_class_definition:
				return withBody("class_declaration", ctx);
			case CSharpParser.RULE_record_definition:
				return withBody("record_declaration", ctx);
			case CSharpParser.RULE_struct_definition:
				return withBody("struct_declaration", ctx);
			case CSharpParser.RULE_interface_definition:
				return withBody("interface_declaration", ctx);
			case CSharpParser.RULE_union_definition:
				return withChildren("union_declaration", ctx);
			case CSharpParser.RULE_extension_definition:
				return extension((Extension_definitionContext)ctx);
			case CSharpParser.RULE_enum_definition:
				return withBody("enum_declaration", ctx);
			case CSharpParser.RULE_enum_body:
				return withChildren("enum_member_declaration_list", ctx);
			case CSharpParser.RULE_enum_member_declaration:
				return withChildren("enum_member_declaration", ctx);
			case CSharpParser.RULE_delegate_definition:
				return withParameterList("delegate_declaration", ctx);
			case CSharpParser.RULE_parameter_list:
				return withChildren("parameter_list", ctx);
			case CSharpParser.RULE_fixed_parameter:
			//tree-sitter has no node for a params parameter, but the model has a parameter there, so it is a parameter node
			case CSharpParser.RULE_parameter_array:
				return withChildren("parameter", ctx);
			case CSharpParser.RULE_explicit_anonymous_function_parameter:
				return lambdaParameter(ctx);
			case CSharpParser.RULE_parameter_modifier:
			case CSharpParser.RULE_local_function_modifiers:
				return modifierLeaves(ctx);
			case CSharpParser.RULE_accessor_modifier:
				return modifierNodes(ctx);
			case CSharpParser.RULE_constructor_declaration:
				return withParameterList("constructor_declaration", ctx);
			case CSharpParser.RULE_constructor_initializer:
				return withArgumentList("constructor_initializer", ctx);
			case CSharpParser.RULE_destructor_definition:
				return withParameterList("destructor_declaration", ctx);
			case CSharpParser.RULE_overloadable_operator:
				return anon(ctx);
			case CSharpParser.RULE_constant_declaration:
				return constantDeclaration((Constant_declarationContext)ctx);
			case CSharpParser.RULE_constant_declarator:
			case CSharpParser.RULE_variable_declarator:
			case CSharpParser.RULE_local_variable_declarator:
			case CSharpParser.RULE_fixed_pointer_declarator:
				return variableDeclarator(ctx);
			case CSharpParser.RULE_fixed_size_buffer_declarator:
				return fixedSizeBufferDeclarator(ctx);
			case CSharpParser.RULE_array_initializer:
			case CSharpParser.RULE_object_initializer:
			case CSharpParser.RULE_collection_initializer:
			case CSharpParser.RULE_anonymous_object_initializer:
				return withChildren("initializer_expression", ctx);
			case CSharpParser.RULE_element_initializer:
				return ctx.getChild(0) instanceof TerminalNode ? withChildren("initializer_expression", ctx) : children(ctx);
			case CSharpParser.RULE_member_initializer:
				return memberInitializer((Member_initializerContext)ctx);
			case CSharpParser.RULE_member_declarator:
				return children(ctx);
			case CSharpParser.RULE_accessor_declarations:
			case CSharpParser.RULE_event_accessor_declarations:
				return accessorDeclarations(ctx);
			case CSharpParser.RULE_get_accessor_declaration:
			case CSharpParser.RULE_set_accessor_declaration:
			case CSharpParser.RULE_add_accessor_declaration:
			case CSharpParser.RULE_remove_accessor_declaration:
				return withChildren("accessor_declaration", ctx);
			case CSharpParser.RULE_event_declaration:
				return eventDeclaration((Event_declarationContext)ctx);
			case CSharpParser.RULE_right_arrow:
			case CSharpParser.RULE_right_shift:
			case CSharpParser.RULE_right_shift_assignment:
			case CSharpParser.RULE_unsigned_right_shift:
			case CSharpParser.RULE_unsigned_right_shift_assignment:
				return anon(ctx);
			case CSharpParser.RULE_literal:
				return literal(ctx);
			case CSharpParser.RULE_boolean_literal:
				return withChildren("boolean_literal", ctx);
			case CSharpParser.RULE_string_literal:
				return stringLiteral(ctx);
			case CSharpParser.RULE_interpolation:
				return interpolation((InterpolationContext)ctx);
			// statements
			case CSharpParser.RULE_labeled_Statement:
				return withChildren("labeled_statement", ctx);
			case CSharpParser.RULE_declarationStatement:
				return declarationStatement((DeclarationStatementContext)ctx);
			case CSharpParser.RULE_local_function_declaration:
				return localFunction((Local_function_declarationContext)ctx);
			case CSharpParser.RULE_local_function_header:
				return localFunctionHeader(ctx);
			case CSharpParser.RULE_local_variable_declaration:
				return localVariableDeclaration((Local_variable_declarationContext)ctx);
			case CSharpParser.RULE_local_constant_declaration:
				return localConstantDeclaration((Local_constant_declarationContext)ctx);
			case CSharpParser.RULE_local_variable_type:
				return isToken(ctx.getChild(0), CSharpLexer.VAR) ? withChildren("implicit_type", ctx) : children(ctx);
			case CSharpParser.RULE_block:
				return withChildren("block", ctx);
			case CSharpParser.RULE_simple_embedded_statement:
				return statement(ctx);
			case CSharpParser.RULE_switch_section:
				return switchSection((Switch_sectionContext)ctx);
			case CSharpParser.RULE_case_guard:
			case CSharpParser.RULE_switch_expression_arm_guard:
				return withChildren("when_clause", ctx);
			case CSharpParser.RULE_switch_governing_expression:
				return ctx.getChildCount() > 1 ? tupleOfElements(ctx) : children(ctx);
			case CSharpParser.RULE_specific_catch_clause:
				return specificCatchClause((Specific_catch_clauseContext)ctx);
			case CSharpParser.RULE_general_catch_clause:
				return withChildren("catch_clause", ctx);
			case CSharpParser.RULE_exception_filter:
				return withChildren("catch_filter_clause", ctx);
			case CSharpParser.RULE_finally_clause:
				return withChildren("finally_clause", ctx);
			case CSharpParser.RULE_foreach_deconstruction:
				return foreachDeconstruction(ctx);
			// expressions
			case CSharpParser.RULE_argument:
			case CSharpParser.RULE_indexer_argument:
				return argument(ctx);
			case CSharpParser.RULE_tuple_element_expression:
				return argument(ctx);
			case CSharpParser.RULE_expression:
				return expression((ExpressionContext)ctx);
			case CSharpParser.RULE_conditional_expression:
				return ctx.getChildCount() > 1 ? withChildren("conditional_expression", ctx) : children(ctx);
			case CSharpParser.RULE_null_coalescing_expression:
				return nullCoalescing((Null_coalescing_expressionContext)ctx);
			case CSharpParser.RULE_as_type:
				return children(ctx);
			case CSharpParser.RULE_shift_expression:
				return shift((Shift_expressionContext)ctx);
			case CSharpParser.RULE_switch_expression_arm:
				return withChildren("switch_expression_arm", ctx);
			case CSharpParser.RULE_unary_expression:
				return unary(ctx);
			case CSharpParser.RULE_cast_expression:
				return withChildren("cast_expression", ctx);
			case CSharpParser.RULE_primary_expression:
				return primary(ctx);
			case CSharpParser.RULE_primary_expression_start:
				return primaryStart((Primary_expression_startContext)ctx);
			case CSharpParser.RULE_collection_element:
				return collectionElement(ctx);
			case CSharpParser.RULE_throwable_expression:
			case CSharpParser.RULE_anonymous_function_body:
			case CSharpParser.RULE_local_variable_initializer:
				return isToken(ctx.getChild(0), CSharpLexer.REF) ? withChildren("ref_expression", ctx) : children(ctx);
			case CSharpParser.RULE_throw_expression:
				return withChildren("throw_expression", ctx);
			case CSharpParser.RULE_lambda_expression:
				return lambda(ctx);
			case CSharpParser.RULE_conversion_operator_declarator:
				return conversionOperator(ctx);
			case CSharpParser.RULE_anonymous_function_signature:
				return lambdaSignature(ctx);
			case CSharpParser.RULE_lambda_return_type:
				return isToken(ctx.getChild(0), CSharpLexer.VOID) ? leaf("predefined_type", ctx.start) :
					isToken(ctx.getChild(0), CSharpLexer.REF) ? withChildren("ref_type", ctx) : children(ctx);
			case CSharpParser.RULE_implicit_anonymous_function_parameter:
				return withChildren("parameter", ctx);
			case CSharpParser.RULE_query_expression:
				return withChildren("query_expression", ctx);
			case CSharpParser.RULE_from_clause:
				return withChildren("from_clause", ctx);
			case CSharpParser.RULE_let_clause:
				return withChildren("let_clause", ctx);
			case CSharpParser.RULE_where_clause:
				return withChildren("where_clause", ctx);
			case CSharpParser.RULE_combined_join_clause:
				return joinClause(ctx);
			case CSharpParser.RULE_orderby_clause:
				return withChildren("order_by_clause", ctx);
			case CSharpParser.RULE_select_or_group_clause:
				return withChildren(isToken(ctx.getChild(0), CSharpLexer.SELECT) ? "select_clause" : "group_clause", ctx);
			case CSharpParser.RULE_stackalloc_initializer:
				return stackalloc(ctx);
			// patterns
			case CSharpParser.RULE_pattern:
			case CSharpParser.RULE_switch_pattern:
				return binaryPattern(ctx, "or_pattern");
			case CSharpParser.RULE_pattern_and:
			case CSharpParser.RULE_switch_pattern_and:
				return binaryPattern(ctx, "and_pattern");
			case CSharpParser.RULE_pattern_not:
			case CSharpParser.RULE_switch_pattern_not:
				return patternNot(ctx);
			case CSharpParser.RULE_primary_pattern:
				return primaryPattern((Primary_patternContext)ctx);
			case CSharpParser.RULE_positional_pattern_clause:
				return withChildren("positional_pattern_clause", ctx);
			case CSharpParser.RULE_property_pattern_clause:
				return withChildren("property_pattern_clause", ctx);
			case CSharpParser.RULE_subpattern:
				return subpattern(ctx);
			case CSharpParser.RULE_list_pattern_element:
				return isToken(ctx.getChild(0), CSharpLexer.OP_RANGE) ? withChildren("slice_pattern", ctx) : children(ctx);
			case CSharpParser.RULE_simple_designation:
				return designation(ctx.start);
			case CSharpParser.RULE_parenthesized_variable_designation:
				return withChildren("parenthesized_variable_designation", ctx);
			default:
				return children(ctx);
		}
	}

	//the contextual keywords of tree-sitter are identifiers with the keyword as child
	private static final Set<String> RESERVED_IDENTIFIERS = Set.of("alias", "ascending", "by", "descending", "equals", "field", "file", "from", "global", "group", "into",
			"join", "let", "method", "notnull", "on", "orderby", "param", "property", "scoped", "select", "type", "typevar", "unmanaged", "var", "when", "where", "yield");

	private Node identifier(Token token) {
		return named("identifier", token);
	}

	private Node named(String type, Token token) {
		if(RESERVED_IDENTIFIERS.contains(token.getText())) {
			Node identifier = node(type, token, token);
			identifier.add(anon(token));
			return identifier;
		}
		return leaf(type, token);
	}

	//the semicolon after the body of a declaration is hidden in tree-sitter
	private Node withBody(String type, ParserRuleContext ctx) {
		List<ParseTree> children = kids(ctx);
		int last = children.size() - 1;
		if(last > 0 && isToken(children.get(last), CSharpLexer.SEMICOLON) && !(children.get(last - 1) instanceof TerminalNode)) {
			ParseTree body = children.get(last - 1);
			if(body instanceof Namespace_bodyContext || body instanceof Class_bodyContext || body instanceof Struct_bodyContext || body instanceof Enum_bodyContext) {
				consumed.set(token(children.get(last)).getTokenIndex());
			}
		}
		return withChildren(type, ctx);
	}

	//in tree-sitter, the first lambda parameter has a ref type when it starts with ref alone; out, in, ref readonly, scoped ref, attributes and later parameters give modifiers
	private Node lambdaParameter(ParserRuleContext ctx) {
		List<ParseTree> children = kids(ctx);
		if(children.size() > 1 && ctx.getParent().getChild(0) == ctx && children.get(0) instanceof Parameter_modifierContext modifier && modifier.getChildCount() == 1 && modifier.REF().size() == 1
				&& children.get(1) instanceof Type_Context type) {
			Node node = node("parameter", ctx);
			Node refType = node("ref_type", modifier.start, type.stop);
			refType.add(anon(modifier.start));
			refType.add(build(type));
			node.add(refType);
			addChildren(node, ctx, 2, children.size());
			return node;
		}
		return withChildren("parameter", ctx);
	}

	private Node withChildren(String type, ParserRuleContext ctx) {
		Node node = node(type, ctx);
		addChildren(node, ctx);
		return node;
	}

	//the parentheses of the declaration are the parameter list
	private Node withParameterList(String type, ParserRuleContext ctx) {
		return withBetween(type, ctx, "parameter_list", CSharpLexer.OPEN_PARENS, CSharpLexer.CLOSE_PARENS);
	}

	private Node withArgumentList(String type, ParserRuleContext ctx) {
		return withBetween(type, ctx, "argument_list", CSharpLexer.OPEN_PARENS, CSharpLexer.CLOSE_PARENS);
	}

	private Node withBetween(String type, ParserRuleContext ctx, String innerType, int openType, int closeType) {
		Node node = node(type, ctx);
		addWithBetween(node, ctx, innerType, openType, closeType);
		return node;
	}

	private void addWithBetween(Node node, ParserRuleContext ctx, String innerType, int openType, int closeType) {
		int open = indexOf(ctx, openType, 0);
		int close = open < 0 ? -1 : indexOf(ctx, closeType, open);
		if(open < 0 || close < 0) {
			addChildren(node, ctx);
			return;
		}
		addChildren(node, ctx, 0, open);
		node.add(between(innerType, ctx, open, close));
		addChildren(node, ctx, close + 1, kids(ctx).size());
	}

	private Node modifierLeaves(ParserRuleContext ctx) {
		Node group = group();
		for(ParseTree child : kids(ctx)) {
			if(child instanceof TerminalNode) {
				group.add(leaf("modifier", token(child)));
			}
		}
		return group;
	}

	private Node modifierNodes(ParserRuleContext ctx) {
		Node group = group();
		for(ParseTree child : kids(ctx)) {
			if(child instanceof TerminalNode) {
				Token token = token(child);
				group.add(node("modifier", token, token));
			}
		}
		return group;
	}

	// ---------------------------------------------------------------------
	// names and types
	// ---------------------------------------------------------------------

	private Node fileScopedNamespace(File_scoped_namespace_declarationContext ctx) {
		//the members after the declaration are members of the compilation unit
		List<ParseTree> children = kids(ctx);
		int semicolon = indexOf(ctx, CSharpLexer.SEMICOLON, 0);
		Node node = node("file_scoped_namespace_declaration", ctx.start, token(children.get(semicolon)));
		addChildren(node, ctx, 0, semicolon);
		Node group = group();
		group.add(node);
		addChildren(group, ctx, semicolon + 1, children.size());
		return group;
	}

	private Node qualifiedIdentifier(Qualified_identifierContext ctx) {
		Node result = null;
		for(IdentifierContext identifier : ctx.identifier()) {
			Node part = build(identifier);
			result = result == null ? part : qualified(result, part);
		}
		return result;
	}

	private static Node qualified(Node left, Node right) {
		Node node = node("qualified_name", left, right);
		node.add(left);
		node.add(right);
		return node;
	}

	private static class Name {
		private Node node;
		//the name before the last dot and the last dot, for an explicit interface specifier
		private Node qualifier;
		private Token lastDot;
		private Node last;
	}

	private Name name(Namespace_or_type_nameContext ctx) {
		Name name = new Name();
		List<ParseTree> children = kids(ctx);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			Node part;
			if(child instanceof IdentifierContext) {
				part = build(child);
				if(i + 1 < children.size() && children.get(i + 1) instanceof Type_argument_listContext) {
					part = generic(part, build(children.get(++i)));
				}
			}
			else if(child instanceof Qualified_alias_memberContext) {
				part = build(child);
			}
			else {
				if(isToken(child, CSharpLexer.DOT)) {
					name.lastDot = token(child);
				}
				continue;
			}
			name.qualifier = name.node;
			name.last = part;
			name.node = name.node == null ? part : qualified(name.node, part);
		}
		if(name.qualifier == null) {
			name.lastDot = null;
		}
		return name;
	}

	private static Node generic(Node identifier, Node typeArguments) {
		Node node = node("generic_name", identifier, typeArguments);
		node.add(identifier);
		node.add(typeArguments);
		return node;
	}

	private Node qualifiedAliasMember(Qualified_alias_memberContext ctx) {
		Node node = node("alias_qualified_name", ctx);
		List<IdentifierContext> identifiers = ctx.identifier();
		node.add(build(identifiers.get(0)));
		Node right = build(identifiers.get(1));
		if(ctx.type_argument_list() != null) {
			right = generic(right, build(ctx.type_argument_list()));
		}
		node.add(right);
		return node;
	}

	private Node unboundTypeName(Unbound_type_nameContext ctx) {
		Node result = null;
		List<ParseTree> children = kids(ctx);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(child instanceof IdentifierContext) {
				Node part = build(child);
				if(i + 1 < children.size() && isToken(children.get(i + 1), CSharpLexer.DOUBLE_COLON)) {
					Node right = build(children.get(i + 2));
					Node alias = node("alias_qualified_name", part, right);
					alias.add(part);
					i += 2;
					if(i + 1 < children.size() && children.get(i + 1) instanceof Generic_dimension_specifierContext) {
						right = generic(right, build(children.get(++i)));
						alias.end = right.end;
					}
					alias.add(right);
					part = alias;
				}
				else if(i + 1 < children.size() && children.get(i + 1) instanceof Generic_dimension_specifierContext) {
					part = generic(part, build(children.get(++i)));
				}
				result = result == null ? part : qualified(result, part);
			}
		}
		return result;
	}

	private Node type(Type_Context ctx) {
		List<ParseTree> children = kids(ctx);
		Node result = build(children.get(0));
		for(int i = 1; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(child instanceof Rank_specifierContext) {
				Node rank = build(child);
				Node array = node("array_type", result, rank);
				array.add(result);
				array.add(rank);
				result = array;
			}
			else if(isToken(child, CSharpLexer.INTERR)) {
				Node nullable = node("nullable_type", result.start, token(child).getStopIndex() + 1);
				nullable.add(result);
				result = nullable;
			}
			else if(isToken(child, CSharpLexer.STAR)) {
				Node pointer = node("pointer_type", result.start, token(child).getStopIndex() + 1);
				pointer.add(result);
				result = pointer;
			}
		}
		return result;
	}

	private Node baseType(Base_typeContext ctx) {
		if(isToken(ctx.getChild(0), CSharpLexer.VOID)) {
			Node pointer = node("pointer_type", ctx);
			pointer.add(leaf("predefined_type", ctx.start));
			return pointer;
		}
		return children(ctx);
	}

	private static final Set<String> CALLING_CONVENTIONS = Set.of("Cdecl", "Stdcall", "Thiscall", "Fastcall");

	private Node functionPointerType(ParserRuleContext ctx) {
		Node node = node("function_pointer_type", ctx);
		List<ParseTree> children = kids(ctx);
		int convention = -1;
		for(int i = 0; i < children.size(); i++) {
			if(isToken(children.get(i), CSharpLexer.MANAGED) || isToken(children.get(i), CSharpLexer.UNMANAGED)) {
				convention = i;
				break;
			}
		}
		if(convention < 0) {
			addFunctionPointerParameters(node, ctx, 0, children.size());
			return node;
		}
		int last = convention;
		if(convention + 1 < children.size() && isToken(children.get(convention + 1), CSharpLexer.OPEN_BRACKET)) {
			last = indexOf(ctx, CSharpLexer.CLOSE_BRACKET, convention);
		}
		addChildren(node, ctx, 0, convention);
		Node callingConvention = node("calling_convention", token(children.get(convention)), token(children.get(last)));
		for(int i = convention + 1; i < last; i++) {
			if(children.get(i) instanceof IdentifierContext) {
				Token identifier = ((IdentifierContext)children.get(i)).start;
				callingConvention.add(CALLING_CONVENTIONS.contains(identifier.getText()) ? anon(identifier) : identifier(identifier));
			}
		}
		node.add(callingConvention);
		addFunctionPointerParameters(node, ctx, last + 1, children.size());
		return node;
	}

	private void addFunctionPointerParameters(Node node, ParserRuleContext ctx, int from, int to) {
		List<ParseTree> children = kids(ctx);
		int returnType = -1;
		for(int i = from; i < to; i++) {
			if(children.get(i) instanceof Function_pointer_parameterContext) {
				returnType = i;
			}
		}
		for(int i = from; i < to; i++) {
			ParseTree child = children.get(i);
			node.add(i == returnType ? children((ParserRuleContext)child) : build(child));
		}
	}

	private Node pointerType(Pointer_typeContext ctx) {
		List<ParseTree> children = kids(ctx);
		Node result = isToken(children.get(0), CSharpLexer.VOID) ? leaf("predefined_type", ctx.start) : build(children.get(0));
		for(int i = 1; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(child instanceof Rank_specifierContext) {
				Node rank = build(child);
				Node array = node("array_type", result, rank);
				array.add(result);
				array.add(rank);
				result = array;
			}
			else if(isToken(child, CSharpLexer.INTERR)) {
				Node nullable = node("nullable_type", result.start, token(child).getStopIndex() + 1);
				nullable.add(result);
				result = nullable;
			}
			else if(isToken(child, CSharpLexer.STAR)) {
				Node pointer = node("pointer_type", result.start, token(child).getStopIndex() + 1);
				pointer.add(result);
				result = pointer;
			}
		}
		return result;
	}

	private Node classBase(Class_baseContext ctx) {
		Node node = node("base_list", ctx);
		List<ParseTree> children = kids(ctx);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(child instanceof Class_typeContext && i + 1 < children.size() && children.get(i + 1) instanceof Argument_list_parensContext && ctx.getParent() instanceof Record_definitionContext) {
				Node type = build(child);
				Node arguments = build(children.get(++i));
				Node primary = node("primary_constructor_base_type", type, arguments);
				primary.add(type);
				primary.add(arguments);
				node.add(primary);
			}
			else {
				node.add(build(child));
			}
		}
		return node;
	}

	private Node typeParameterConstraint(ParserRuleContext ctx) {
		Node node = node("type_parameter_constraint", ctx);
		ParseTree first = ctx.getChild(0);
		if(first instanceof Type_Context && CONSTRAINT_KEYWORDS.contains(first.getText())) {
			node.add(anon(ctx.start));
		}
		else {
			addChildren(node, ctx);
		}
		return node;
	}

	// ---------------------------------------------------------------------
	// declarations
	// ---------------------------------------------------------------------

	private Node attributeSection(ParserRuleContext ctx) {
		Node node = node("attribute_list", ctx);
		List<ParseTree> children = kids(ctx);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(child instanceof Attribute_targetContext) {
				Token colon = token(children.get(i + 1));
				Node specifier = node("attribute_target_specifier", ((Attribute_targetContext)child).start, colon);
				specifier.add(anon(((Attribute_targetContext)child).start));
				specifier.add(anon(colon));
				node.add(specifier);
				i++;
			}
			else {
				node.add(build(child));
			}
		}
		return node;
	}

	private Node attribute(AttributeContext ctx) {
		return withBetween("attribute", ctx, "attribute_argument_list", CSharpLexer.OPEN_PARENS, CSharpLexer.CLOSE_PARENS);
	}

	private Node attributeArgument(Attribute_argumentContext ctx) {
		Node node = node("attribute_argument", ctx);
		ExpressionContext expression = ctx.expression();
		//Name = value is a named argument
		if(ctx.identifier() == null && expression.assignment_operator() != null && expression.assignment_operator().getText().equals("=")
				&& isSimpleName(expression.conditional_expression())) {
			node.add(identifier(expression.conditional_expression().start));
			node.add(anon(expression.assignment_operator().start));
			node.add(build(expression.expression()));
			return node;
		}
		addChildren(node, ctx);
		return node;
	}

	private static boolean isSimpleName(ParserRuleContext ctx) {
		return ctx != null && ctx.start == ctx.stop && ctx.start.getType() != CSharpLexer.THIS && Character.isJavaIdentifierStart(ctx.getText().charAt(0))
				|| ctx != null && ctx.start == ctx.stop && ctx.getText().startsWith("@");
	}

	//the attributes and the modifiers are children of the declaration
	private Node member(ParserRuleContext ctx) {
		List<Node> prefix = new ArrayList<>();
		Node declaration = null;
		for(ParseTree child : kids(ctx)) {
			if(child instanceof AttributesContext || child instanceof All_member_modifiersContext) {
				Node built = build(child);
				prefix.addAll(built.type.equals(INLINE) ? built.children : List.of(built));
			}
			else if(child instanceof TerminalNode && declaration == null && ctx instanceof Struct_member_declarationContext && ((Struct_member_declarationContext)ctx).FIXED() != null) {
				//fixed size buffer: fixed int a[10];
				declaration = fixedBuffer(ctx);
				break;
			}
			else {
				Node built = build(child);
				if(built != null) {
					declaration = built;
				}
			}
		}
		if(declaration == null) {
			Node group = group();
			for(Node node : prefix) {
				group.add(node);
			}
			return group;
		}
		Node target = declaration;
		if(target.type.equals(INLINE) && !target.children.isEmpty()) {
			target = target.children.get(0);
		}
		target.addFirst(prefix);
		target.start = ctx.start.getStartIndex();
		return declaration;
	}

	private Node fixedBuffer(ParserRuleContext ctx) {
		Struct_member_declarationContext member = (Struct_member_declarationContext)ctx;
		Node node = node("field_declaration", member.FIXED().getSymbol(), ctx.stop);
		node.add(modifier(member.FIXED().getSymbol()));
		Node type = build(member.type_());
		List<Fixed_size_buffer_declaratorContext> declarators = member.fixed_size_buffer_declarator();
		Node declaration = node("variable_declaration", type.start, declarators.get(declarators.size() - 1).stop.getStopIndex() + 1);
		declaration.add(type);
		for(Fixed_size_buffer_declaratorContext declarator : declarators) {
			declaration.add(build(declarator));
		}
		node.add(declaration);
		return node;
	}

	private Node modifier(Token token) {
		Node modifier = node("modifier", token, token);
		modifier.add(anon(token));
		return modifier;
	}

	private Node commonMember(Common_member_declarationContext ctx) {
		if(ctx.conversion_operator_declarator() != null) {
			Node node = withChildren("conversion_operator_declaration", ctx);
			return node;
		}
		if(ctx.VOID() != null) {
			Node type = leaf("predefined_type", ctx.VOID().getSymbol());
			if(ctx.method_declaration() != null) {
				return method(ctx, type, ctx.method_declaration());
			}
			Node node = node("operator_declaration", ctx);
			node.add(type);
			if(ctx.namespace_or_type_name() != null) {
				node.add(explicitInterface(ctx.namespace_or_type_name(), token(ctx.getChild(2))));
			}
			addOperator(node, ctx.operator_declaration());
			return node;
		}
		return children(ctx);
	}

	private Node extension(Extension_definitionContext ctx) {
		Node node = node("extension_declaration", ctx);
		List<ParseTree> children = kids(ctx);
		int open = indexOf(ctx, CSharpLexer.OPEN_PARENS, 0);
		int close = indexOf(ctx, CSharpLexer.CLOSE_PARENS, open);
		addChildren(node, ctx, 0, open + 1);
		if(close > open + 1) {
			Node receiver = node("receiver_parameter", ((ParserRuleContext)children.get(open + 1)).start, ((ParserRuleContext)children.get(close - 1)).stop);
			addChildren(receiver, ctx, open + 1, close);
			node.add(receiver);
		}
		addChildren(node, ctx, close, children.size());
		Node body = node.children.get(node.children.size() - 1);
		if(body.type.equals("declaration_list")) {
			Node extensionBody = node("extension_body", body.start, body.end);
			for(Node child : body.children) {
				extensionBody.add(child);
			}
			extensionBody.parent = node;
			node.children.set(node.children.size() - 1, extensionBody);
		}
		return node;
	}

	private Node explicitInterface(Namespace_or_type_nameContext name, Token dot) {
		Node built = build(name);
		Node node = node("explicit_interface_specifier", built.start, dot.getStopIndex() + 1);
		node.add(built);
		node.add(anon(dot));
		return node;
	}

	private Node typedMember(Typed_member_declarationContext ctx) {
		Node type;
		if(ctx.REF() != null) {
			Node inner = build(ctx.type_());
			type = node("ref_type", ctx.REF().getSymbol().getStartIndex(), inner.end);
			type.add(inner);
		}
		else {
			type = build(ctx.type_());
		}
		if(ctx.method_declaration() != null) {
			return method(ctx, type, ctx.method_declaration());
		}
		if(ctx.property_declaration() != null) {
			return property(ctx, type, ctx.property_declaration());
		}
		if(ctx.indexer_declaration() != null) {
			Node node = node("indexer_declaration", ctx);
			node.add(type);
			if(ctx.namespace_or_type_name() != null) {
				node.add(explicitInterface(ctx.namespace_or_type_name(), token(ctx.getChild(ctx.getChildCount() - 2))));
			}
			Indexer_declarationContext indexer = ctx.indexer_declaration();
			int open = indexOf(indexer, CSharpLexer.OPEN_BRACKET, 0);
			int close = indexOf(indexer, CSharpLexer.CLOSE_BRACKET, open);
			addChildren(node, indexer, 0, open);
			node.add(between("bracketed_parameter_list", indexer, open, close));
			int brace = indexOf(indexer, CSharpLexer.OPEN_BRACE, close);
			if(brace >= 0) {
				node.add(between("accessor_list", indexer, brace, indexOf(indexer, CSharpLexer.CLOSE_BRACE, brace)));
			}
			else {
				addChildren(node, indexer, close + 1, indexer.getChildCount());
			}
			return node;
		}
		if(ctx.operator_declaration() != null) {
			Node node = node("operator_declaration", ctx);
			node.add(type);
			if(ctx.namespace_or_type_name() != null) {
				Token dot = token(ctx.getChild(ctx.getChildCount() - 2));
				node.add(explicitInterface(ctx.namespace_or_type_name(), dot));
			}
			addOperator(node, ctx.operator_declaration());
			return node;
		}
		Field_declarationContext field = ctx.field_declaration();
		Node node = node("field_declaration", ctx);
		Variable_declaratorsContext declarators = field.variable_declarators();
		Node declaration = node("variable_declaration", type.start, declarators.stop.getStopIndex() + 1);
		declaration.add(type);
		declaration.add(build(declarators));
		node.add(declaration);
		return node;
	}

	private void addOperator(Node node, Operator_declarationContext operator) {
		addWithBetween(node, operator, "parameter_list", CSharpLexer.OPEN_PARENS, CSharpLexer.CLOSE_PARENS);
	}

	private Node method(ParserRuleContext ctx, Node type, Method_declarationContext method) {
		Node node = node("method_declaration", ctx);
		node.add(type);
		List<ParseTree> children = kids(method);
		Method_member_nameContext name = method.method_member_name();
		addMethodName(node, name);
		int open = indexOf(method, CSharpLexer.OPEN_PARENS, 0);
		int close = indexOf(method, CSharpLexer.CLOSE_PARENS, open);
		addChildren(node, method, 1, open);
		node.add(between("parameter_list", method, open, close));
		addChildren(node, method, close + 1, children.size());
		return node;
	}

	private void addMethodName(Node node, Method_member_nameContext name) {
		List<Node> parts = new ArrayList<>();
		Token lastDot = null;
		List<ParseTree> children = kids(name);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(child instanceof IdentifierContext) {
				Node part = build(child);
				if(i + 1 < children.size() && isToken(children.get(i + 1), CSharpLexer.DOUBLE_COLON)) {
					Node right = build(children.get(i + 2));
					Node alias = node("alias_qualified_name", part, right);
					alias.add(part);
					alias.add(right);
					part = alias;
					i += 2;
				}
				if(i + 1 < children.size() && children.get(i + 1) instanceof Type_argument_listContext) {
					Node arguments = build(children.get(++i));
					if(part.type.equals("alias_qualified_name")) {
						Node right = part.children.remove(1);
						Node generic = generic(right, arguments);
						part.add(generic);
						part.end = generic.end;
					}
					else {
						part = generic(part, arguments);
					}
				}
				parts.add(part);
			}
			else if(isToken(child, CSharpLexer.DOT)) {
				lastDot = token(child);
			}
		}
		if(parts.size() > 1) {
			Node qualifier = null;
			for(int i = 0; i < parts.size() - 1; i++) {
				qualifier = qualifier == null ? parts.get(i) : qualified(qualifier, parts.get(i));
			}
			Node specifier = node("explicit_interface_specifier", qualifier.start, lastDot.getStopIndex() + 1);
			specifier.add(qualifier);
			specifier.add(anon(lastDot));
			node.add(specifier);
		}
		node.add(parts.get(parts.size() - 1));
	}

	private void addMemberName(Node node, Member_nameContext memberName) {
		Name name = name(memberName.namespace_or_type_name());
		if(name.qualifier != null) {
			Node specifier = node("explicit_interface_specifier", name.qualifier.start, name.lastDot.getStopIndex() + 1);
			specifier.add(name.qualifier);
			specifier.add(anon(name.lastDot));
			node.add(specifier);
			node.add(name.last);
		}
		else {
			node.add(name.node);
		}
	}

	private Node property(ParserRuleContext ctx, Node type, Property_declarationContext property) {
		Node node = node("property_declaration", ctx);
		node.add(type);
		addMemberName(node, property.member_name());
		int brace = indexOf(property, CSharpLexer.OPEN_BRACE, 0);
		if(brace >= 0) {
			int close = indexOf(property, CSharpLexer.CLOSE_BRACE, brace);
			node.add(between("accessor_list", property, brace, close));
			addChildren(node, property, close + 1, property.getChildCount());
		}
		else {
			addChildren(node, property, 1, property.getChildCount());
		}
		return node;
	}

	private Node accessorDeclarations(ParserRuleContext ctx) {
		//the first accessor is the rule itself up to the declaration of the second one
		List<ParseTree> children = kids(ctx);
		int last = children.size();
		ParseTree second = children.get(children.size() - 1);
		boolean hasSecond = second instanceof Get_accessor_declarationContext || second instanceof Set_accessor_declarationContext
				|| second instanceof Add_accessor_declarationContext || second instanceof Remove_accessor_declarationContext;
		if(hasSecond) {
			last--;
		}
		ParserRuleContext body = (ParserRuleContext)children.get(last - 1);
		Node first = node("accessor_declaration", ctx.start, body.stop);
		addChildren(first, ctx, 0, last);
		Node group = group();
		group.add(first);
		if(hasSecond) {
			group.add(build(second));
		}
		return group;
	}

	private Node eventDeclaration(Event_declarationContext ctx) {
		Node type = build(ctx.type_());
		if(ctx.variable_declarators() != null) {
			Node node = node("event_field_declaration", ctx);
			Node declaration = node("variable_declaration", type.start, ctx.variable_declarators().stop.getStopIndex() + 1);
			declaration.add(type);
			declaration.add(build(ctx.variable_declarators()));
			node.add(declaration);
			return node;
		}
		Node node = node("event_declaration", ctx);
		node.add(type);
		addMemberName(node, ctx.member_name());
		int brace = indexOf(ctx, CSharpLexer.OPEN_BRACE, 0);
		node.add(between("accessor_list", ctx, brace, indexOf(ctx, CSharpLexer.CLOSE_BRACE, brace)));
		return node;
	}

	private Node constantDeclaration(Constant_declarationContext ctx) {
		Node node = node("field_declaration", ctx);
		node.add(modifier(ctx.CONST().getSymbol()));
		Node type = build(ctx.type_());
		Node declaration = node("variable_declaration", type.start, ctx.constant_declarators().stop.getStopIndex() + 1);
		declaration.add(type);
		declaration.add(build(ctx.constant_declarators()));
		node.add(declaration);
		return node;
	}

	private Node variableDeclarator(ParserRuleContext ctx) {
		Node node = node("variable_declarator", ctx);
		List<ParseTree> children = kids(ctx);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(isToken(child, CSharpLexer.REF) && i + 1 < children.size()) {
				//= ref x
				Node value = build(children.get(++i));
				Node ref = node("ref_expression", token(child).getStartIndex(), value.end);
				ref.add(value);
				node.add(ref);
			}
			else {
				node.add(build(child));
			}
		}
		return node;
	}

	private Node conversionOperator(ParserRuleContext ctx) {
		Node group = group();
		List<ParseTree> children = kids(ctx);
		int open = indexOf(ctx, CSharpLexer.OPEN_PARENS, 0);
		int close = indexOf(ctx, CSharpLexer.CLOSE_PARENS, open);
		for(int i = 0; i < open; i++) {
			ParseTree child = children.get(i);
			if(child instanceof Namespace_or_type_nameContext) {
				group.add(explicitInterface((Namespace_or_type_nameContext)child, token(children.get(++i))));
			}
			else {
				group.add(build(child));
			}
		}
		group.add(between("parameter_list", ctx, open, close));
		return group;
	}

	private Node lambda(ParserRuleContext ctx) {
		Node node = node("lambda_expression", ctx);
		for(ParseTree child : kids(ctx)) {
			if(isToken(child, CSharpLexer.ASYNC) || isToken(child, CSharpLexer.STATIC)) {
				node.add(leaf("modifier", token(child)));
			}
			else {
				node.add(build(child));
			}
		}
		return node;
	}

	private Node fixedSizeBufferDeclarator(ParserRuleContext ctx) {
		Node node = node("variable_declarator", ctx);
		node.add(build(ctx.getChild(0)));
		int open = indexOf(ctx, CSharpLexer.OPEN_BRACKET, 0);
		int close = indexOf(ctx, CSharpLexer.CLOSE_BRACKET, open);
		Node list = node("bracketed_argument_list", token(ctx.getChild(open)), token(ctx.getChild(close)));
		for(int i = open + 1; i < close; i++) {
			list.add(argumentOf(ctx.getChild(i)));
		}
		node.add(list);
		return node;
	}

	private Node argumentOf(ParseTree expression) {
		Node built = build(expression);
		if(built == null) {
			return null;
		}
		Node argument = node("argument", built.start, built.end);
		argument.add(built);
		return argument;
	}

	private Node memberInitializer(Member_initializerContext ctx) {
		Node node = node("assignment_expression", ctx);
		if(ctx.identifier() != null) {
			node.add(build(ctx.identifier()));
		}
		else {
			int open = indexOf(ctx, CSharpLexer.OPEN_BRACKET, 0);
			int close = indexOf(ctx, CSharpLexer.CLOSE_BRACKET, open);
			Node binding = node("element_binding_expression", token(ctx.getChild(open)), token(ctx.getChild(close)));
			binding.add(argumentOf(ctx.expression()));
			node.add(binding);
		}
		node.add(build(ctx.initializer_value()));
		return node;
	}

	// ---------------------------------------------------------------------
	// statements
	// ---------------------------------------------------------------------

	private Node declarationStatement(DeclarationStatementContext ctx) {
		if(ctx.local_function_declaration() != null) {
			return build(ctx.local_function_declaration());
		}
		return withChildren("local_declaration_statement", ctx);
	}

	private Node localFunction(Local_function_declarationContext ctx) {
		Node node = node("local_function_statement", ctx);
		addChildren(node, ctx);
		return node;
	}

	private Node localFunctionHeader(ParserRuleContext ctx) {
		Node group = group();
		List<ParseTree> children = kids(ctx);
		int open = indexOf(ctx, CSharpLexer.OPEN_PARENS, 0);
		int close = indexOf(ctx, CSharpLexer.CLOSE_PARENS, open);
		for(int i = 0; i < open; i++) {
			ParseTree child = children.get(i);
			if(child instanceof Local_function_modifiersContext) {
				for(ParseTree modifier : kids((ParserRuleContext)child)) {
					group.add(modifier(token(modifier)));
				}
			}
			else {
				group.add(build(child));
			}
		}
		group.add(between("parameter_list", ctx, open, close));
		addChildren(group, ctx, close + 1, children.size());
		return group;
	}

	private Node localVariableDeclaration(Local_variable_declarationContext ctx) {
		Node group = group();
		List<ParseTree> children = kids(ctx);
		if(ctx.FIXED() != null) {
			//fixed statement
			Node type = build(ctx.pointer_type());
			Node declaration = node("variable_declaration", type.start, ctx.stop.getStopIndex() + 1);
			declaration.add(type);
			declaration.add(build(ctx.fixed_pointer_declarators()));
			return declaration;
		}
		int typeIndex = children.indexOf(ctx.local_variable_type());
		Node type = build(ctx.local_variable_type());
		int first = typeIndex;
		if(ctx.REF() != null) {
			Token ref = ctx.REF().getSymbol();
			Node refType = node("ref_type", ref.getStartIndex(), type.end);
			refType.add(type);
			type = refType;
			first = children.indexOf(ctx.REF());
		}
		if(ctx.SCOPED() != null) {
			Token scoped = ctx.SCOPED().getSymbol();
			Node scopedType = node("scoped_type", scoped.getStartIndex(), type.end);
			scopedType.add(type);
			type = scopedType;
			first = children.indexOf(ctx.SCOPED());
		}
		Node declaration = node("variable_declaration", type.start, ctx.stop.getStopIndex() + 1);
		declaration.add(type);
		addChildren(declaration, ctx, typeIndex + 1, children.size());
		group.add(declaration);
		return group;
	}

	private Node localConstantDeclaration(Local_constant_declarationContext ctx) {
		Node group = group();
		group.add(modifier(ctx.CONST().getSymbol()));
		Node type = build(ctx.type_());
		Node declaration = node("variable_declaration", type.start, ctx.stop.getStopIndex() + 1);
		declaration.add(type);
		declaration.add(build(ctx.constant_declarators()));
		group.add(declaration);
		return group;
	}

	private Node statement(ParserRuleContext ctx) {
		if(ctx instanceof TheEmptyStatementContext) {
			return withChildren("empty_statement", ctx);
		}
		if(ctx instanceof ExpressionStatementContext) {
			Node deconstruction = varDeconstruction(((ExpressionStatementContext)ctx).expression());
			if(deconstruction != null) {
				Node node = node("local_declaration_statement", ctx);
				node.add(deconstruction);
				return node;
			}
			return withChildren("expression_statement", ctx);
		}
		if(ctx instanceof IfStatementContext) {
			return withChildren("if_statement", ctx);
		}
		if(ctx instanceof SwitchStatementContext) {
			Node node = node("switch_statement", ctx);
			int brace = indexOf(ctx, CSharpLexer.OPEN_BRACE, 0);
			SwitchStatementContext switchStatement = (SwitchStatementContext)ctx;
			if(switchStatement.switch_governing_expression().getChildCount() > 1) {
				//switch (a, b): the parentheses are those of the tuple
				Node tuple = tupleOfElements(switchStatement.switch_governing_expression());
				int open = indexOf(ctx, CSharpLexer.OPEN_PARENS, 0);
				int close = indexOf(ctx, CSharpLexer.CLOSE_PARENS, open);
				tuple.start = token(ctx.getChild(open)).getStartIndex();
				tuple.end = token(ctx.getChild(close)).getStopIndex() + 1;
				node.add(tuple);
			}
			else {
				addChildren(node, ctx, 0, brace);
			}
			node.add(between("switch_body", ctx, brace, indexOf(ctx, CSharpLexer.CLOSE_BRACE, brace)));
			return node;
		}
		if(ctx instanceof WhileStatementContext) {
			return withChildren("while_statement", ctx);
		}
		if(ctx instanceof DoStatementContext) {
			return withChildren("do_statement", ctx);
		}
		if(ctx instanceof ForStatementContext) {
			return withChildren("for_statement", ctx);
		}
		if(ctx instanceof ForeachStatementContext || ctx instanceof ForeachDeconstructStatementContext) {
			return withChildren("foreach_statement", ctx);
		}
		if(ctx instanceof BreakStatementContext) {
			return withChildren("break_statement", ctx);
		}
		if(ctx instanceof ContinueStatementContext) {
			return withChildren("continue_statement", ctx);
		}
		if(ctx instanceof GotoStatementContext) {
			return withChildren("goto_statement", ctx);
		}
		if(ctx instanceof ReturnStatementContext) {
			ReturnStatementContext returnStatement = (ReturnStatementContext)ctx;
			Node node = node("return_statement", ctx);
			if(returnStatement.REF() != null) {
				Node expression = build(returnStatement.expression());
				Node ref = node("ref_expression", returnStatement.REF().getSymbol().getStartIndex(), expression.end);
				ref.add(expression);
				node.add(ref);
				return node;
			}
			addChildren(node, ctx);
			return node;
		}
		if(ctx instanceof ThrowStatementContext) {
			return withChildren("throw_statement", ctx);
		}
		if(ctx instanceof TryStatementContext) {
			return withChildren("try_statement", ctx);
		}
		if(ctx instanceof CheckedStatementContext || ctx instanceof UncheckedStatementContext) {
			return withChildren("checked_statement", ctx);
		}
		if(ctx instanceof LockStatementContext) {
			return withChildren("lock_statement", ctx);
		}
		if(ctx instanceof UsingStatementContext) {
			return withChildren("using_statement", ctx);
		}
		if(ctx instanceof YieldStatementContext) {
			return withChildren("yield_statement", ctx);
		}
		if(ctx instanceof UnsafeStatementContext) {
			return withChildren("unsafe_statement", ctx);
		}
		if(ctx instanceof FixedStatementContext) {
			FixedStatementContext fixed = (FixedStatementContext)ctx;
			Node node = node("fixed_statement", ctx);
			Node type = build(fixed.pointer_type());
			Node declaration = node("variable_declaration", type.start, fixed.fixed_pointer_declarators().stop.getStopIndex() + 1);
			declaration.add(type);
			declaration.add(build(fixed.fixed_pointer_declarators()));
			node.add(declaration);
			node.add(build(fixed.embedded_statement()));
			return node;
		}
		return children(ctx);
	}

	//every label is a section, and the statements are in the section of the last label
	//a switch_section for each label, which holds only the label, as the case_statement of the C++ trees, and the statements after the labels in the switch body:
	//tree-sitter puts the statements in the section of the last label, but the RefactoringMiner model has the labels and the statements as children of the switch, as in Java
	private Node switchSection(Switch_sectionContext ctx) {
		Node group = group();
		for(Switch_labelContext label : ctx.switch_label()) {
			Node section = node("switch_section", label.start, label.stop);
			addChildren(section, label);
			group.add(section);
		}
		group.add(build(ctx.statement_list()));
		return group;
	}

	//var (a, b) = e; is an invocation of var for the parser
	private Node varDeconstruction(ExpressionContext expression) {
		if(expression.assignment_operator() == null || !expression.assignment_operator().getText().equals("=")) {
			return null;
		}
		Primary_expressionContext primary = primaryOf(expression.conditional_expression());
		if(primary == null || primary.getChildCount() != 2 || !primary.getChild(0).getText().equals("var") || !(primary.getChild(1) instanceof Method_invocationContext)) {
			return null;
		}
		Method_invocationContext invocation = (Method_invocationContext)primary.getChild(1);
		Node pattern = tuplePatternOf(invocation, invocation.argument_list() == null ? List.of() : invocation.argument_list().argument());
		if(pattern == null) {
			return null;
		}
		Token var = primary.start;
		Node implicit = node("implicit_type", var, var);
		implicit.add(anon(var));
		Node value = build(expression.expression());
		Node declarator = node("variable_declarator", pattern, value);
		declarator.add(pattern);
		declarator.add(value);
		Node declaration = node("variable_declaration", implicit, value);
		declaration.add(implicit);
		declaration.add(declarator);
		return declaration;
	}

	private static Primary_expressionContext primaryOf(ParserRuleContext ctx) {
		ParserRuleContext current = ctx;
		while(current != null && !(current instanceof Primary_expressionContext)) {
			if(current.getChildCount() != 1 || !(current.getChild(0) instanceof ParserRuleContext)) {
				return null;
			}
			current = (ParserRuleContext)current.getChild(0);
		}
		return (Primary_expressionContext)current;
	}

	private Node tuplePatternOf(ParserRuleContext parentheses, List<? extends ParserRuleContext> elements) {
		Node node = node("tuple_pattern", parentheses);
		for(ParserRuleContext element : elements) {
			if(element.getChildCount() != 1) {
				return null;
			}
			Primary_expressionContext primary = primaryOf(element);
			if(primary == null || primary.getChildCount() != 1) {
				return null;
			}
			ParseTree start = primary.getChild(0);
			if(start instanceof SimpleNameExpressionContext && start.getChildCount() == 1) {
				node.add(designation(primary.start));
			}
			else if(start instanceof TupleExpressionContext) {
				Node nested = tuplePatternOf((ParserRuleContext)start, ((TupleExpressionContext)start).tuple_element_expression());
				if(nested == null) {
					return null;
				}
				node.add(nested);
			}
			else {
				return null;
			}
		}
		return node;
	}

	private Node specificCatchClause(Specific_catch_clauseContext ctx) {
		Node node = node("catch_clause", ctx);
		int open = indexOf(ctx, CSharpLexer.OPEN_PARENS, 0);
		int close = indexOf(ctx, CSharpLexer.CLOSE_PARENS, open);
		node.add(between("catch_declaration", ctx, open, close));
		addChildren(node, ctx, close + 1, ctx.getChildCount());
		return node;
	}

	private Node foreachDeconstruction(ParserRuleContext ctx) {
		Foreach_deconstructionContext deconstruction = (Foreach_deconstructionContext)ctx;
		if(deconstruction.VAR() == null) {
			return children(ctx);
		}
		Node group = group();
		Token var = deconstruction.VAR().getSymbol();
		Node implicit = node("implicit_type", var, var);
		implicit.add(anon(var));
		group.add(implicit);
		group.add(tuplePattern(deconstruction.parenthesized_variable_designation()));
		return group;
	}

	private Node tuplePattern(Parenthesized_variable_designationContext ctx) {
		Node node = node("tuple_pattern", ctx);
		for(Variable_designationContext designation : ctx.variable_designation()) {
			if(designation.parenthesized_variable_designation() != null) {
				node.add(tuplePattern(designation.parenthesized_variable_designation()));
			}
			else {
				node.add(designation(designation.start));
			}
		}
		return node;
	}

	private Node designation(Token token) {
		return token.getText().equals("_") ? leaf("discard", token) : identifier(token);
	}

	// ---------------------------------------------------------------------
	// expressions
	// ---------------------------------------------------------------------

	private Node argument(ParserRuleContext ctx) {
		Node node = node("argument", ctx);
		List<ParseTree> children = kids(ctx);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(child instanceof Variable_designationContext) {
				//out var x, out int x, (int a, var b) = t
				int typeIndex = i - 1;
				ParseTree typeTree = children.get(typeIndex);
				Node type;
				if(isToken(typeTree, CSharpLexer.VAR)) {
					Token var = token(typeTree);
					type = node("implicit_type", var, var);
					type.add(anon(var));
				}
				else {
					type = node.children.remove(node.children.size() - 1);
				}
				Variable_designationContext designation = (Variable_designationContext)child;
				Node name = designation.parenthesized_variable_designation() != null ? build(designation.parenthesized_variable_designation()) : identifier(designation.start);
				Node declaration = node("declaration_expression", type, name);
				declaration.add(type);
				declaration.add(name);
				node.add(declaration);
			}
			else {
				node.add(build(child));
			}
		}
		return node;
	}

	private Node tupleOfElements(ParserRuleContext ctx) {
		Node node = node("tuple_expression", ctx);
		addChildren(node, ctx);
		return node;
	}

	private Node expression(ExpressionContext ctx) {
		if(ctx.assignment_operator() == null && ctx.OP_COALESCING_ASSIGNMENT() == null) {
			return children(ctx);
		}
		Node node = node("assignment_expression", ctx);
		List<ParseTree> children = kids(ctx);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(isToken(child, CSharpLexer.REF)) {
				Node right = build(children.get(i + 1));
				Node ref = node("ref_expression", token(child).getStartIndex(), right.end);
				ref.add(right);
				node.add(ref);
				i++;
			}
			else if(child instanceof Assignment_operatorContext) {
				node.add(anon((Assignment_operatorContext)child));
			}
			else {
				node.add(build(child));
			}
		}
		return node;
	}

	private Node nullCoalescing(Null_coalescing_expressionContext ctx) {
		if(ctx.getChildCount() == 1) {
			return children(ctx);
		}
		if(ctx.THROW() != null) {
			return withChildren("throw_expression", ctx);
		}
		if(ctx.IS() != null) {
			PatternContext pattern = ctx.pattern();
			ParserRuleContext type = plainType(pattern);
			if(type != null) {
				Node built = build(type);
				if(isName(built)) {
					Node node = node("is_pattern_expression", ctx);
					node.add(build(ctx.null_coalescing_expression(0)));
					node.add(constantPattern(built));
					return node;
				}
				Node node = node("is_expression", ctx);
				node.add(build(ctx.null_coalescing_expression(0)));
				node.add(built);
				return node;
			}
			Node node = node("is_pattern_expression", ctx);
			addChildren(node, ctx);
			return node;
		}
		if(ctx.AS() != null) {
			return withChildren("as_expression", ctx);
		}
		return withChildren("binary_expression", ctx);
	}

	//the type of a pattern that is only a type, like in o is string
	private static ParserRuleContext plainType(ParserRuleContext pattern) {
		ParserRuleContext current = pattern;
		while(current.getChildCount() == 1 && current.getChild(0) instanceof ParserRuleContext
				&& !(current instanceof Primary_patternContext) && !(current.getChild(0) instanceof Shift_expressionContext)
				&& !(current.getChild(0) instanceof Null_coalescing_expressionContext)) {
			current = (ParserRuleContext)current.getChild(0);
		}
		if(current instanceof Primary_patternContext && current.getChildCount() == 1 && current.getChild(0) instanceof Type_Context) {
			return (ParserRuleContext)current.getChild(0);
		}
		return null;
	}

	private Node shift(Shift_expressionContext ctx) {
		if(ctx.SWITCH() != null) {
			return withChildren("switch_expression", ctx);
		}
		if(ctx.WITH() != null) {
			Node node = node("with_expression", ctx);
			List<ParseTree> children = kids(ctx);
			for(ParseTree child : children) {
				if(child instanceof Member_initializer_listContext) {
					for(Member_initializerContext initializer : ((Member_initializer_listContext)child).member_initializer()) {
						Node with = node("with_initializer", initializer);
						addChildren(with, initializer);
						node.add(with);
					}
				}
				else {
					node.add(build(child));
				}
			}
			return node;
		}
		if(ctx.OP_RANGE() != null) {
			return withChildren("range_expression", ctx);
		}
		if(ctx.getChildCount() == 1) {
			return children(ctx);
		}
		return withChildren("binary_expression", ctx);
	}

	private Node unary(ParserRuleContext ctx) {
		if(ctx.getChildCount() == 1) {
			return children(ctx);
		}
		if(isToken(ctx.getChild(0), CSharpLexer.AWAIT)) {
			return withChildren("await_expression", ctx);
		}
		return withChildren("prefix_unary_expression", ctx);
	}

	private Node primary(ParserRuleContext ctx) {
		List<ParseTree> children = kids(ctx);
		Node result = build(children.get(0));
		for(int i = 1; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(child instanceof Member_accessContext) {
				Member_accessContext access = (Member_accessContext)child;
				Node name = build(access.identifier());
				if(access.type_argument_list() != null) {
					name = generic(name, build(access.type_argument_list()));
				}
				else if(access.generic_dimension_specifier() != null) {
					name = generic(name, build(access.generic_dimension_specifier()));
				}
				if(access.INTERR() != null) {
					Node binding = node("member_binding_expression", access.DOT().getSymbol().getStartIndex(), name.end);
					binding.add(name);
					Node conditional = node("conditional_access_expression", result.start, name.end);
					conditional.add(result);
					conditional.add(binding);
					result = conditional;
				}
				else {
					Node member = node("member_access_expression", result.start, name.end);
					member.add(result);
					member.add(name);
					result = member;
				}
			}
			else if(child instanceof Bracket_expressionContext) {
				Bracket_expressionContext bracket = (Bracket_expressionContext)child;
				int open = indexOf(bracket, CSharpLexer.OPEN_BRACKET, 0);
				int close = indexOf(bracket, CSharpLexer.CLOSE_BRACKET, open);
				if(bracket.INTERR() != null) {
					Node binding = between("element_binding_expression", bracket, open, close);
					Node conditional = node("conditional_access_expression", result.start, binding.end);
					conditional.add(result);
					conditional.add(binding);
					result = conditional;
				}
				else {
					Node arguments = between("bracketed_argument_list", bracket, open, close);
					Node element = node("element_access_expression", result.start, arguments.end);
					element.add(result);
					element.add(arguments);
					result = element;
				}
			}
			else if(child instanceof Method_invocationContext) {
				Node arguments = build(child);
				Node invocation = node("invocation_expression", result.start, arguments.end);
				invocation.add(result);
				invocation.add(arguments);
				result = invocation;
			}
			else if(isToken(child, CSharpLexer.OP_PTR)) {
				Node name = build(children.get(++i));
				Node member = node("member_access_expression", result.start, name.end);
				member.add(result);
				member.add(name);
				result = member;
			}
			else if(child instanceof TerminalNode) {
				//! ++ --
				Node postfix = node("postfix_unary_expression", result.start, token(child).getStopIndex() + 1);
				postfix.add(result);
				result = postfix;
			}
		}
		return result;
	}

	private Node primaryStart(Primary_expression_startContext ctx) {
		if(ctx instanceof LiteralExpressionContext) {
			return build(ctx.getChild(0));
		}
		if(ctx instanceof SimpleNameExpressionContext) {
			if(ctx.getChildCount() == 1 && (ctx.getText().equals("nint") || ctx.getText().equals("nuint"))) {
				return leaf("predefined_type", ctx.start);
			}
			Node name = build(ctx.getChild(0));
			if(ctx.getChildCount() > 1) {
				name = generic(name, build(ctx.getChild(1)));
			}
			return name;
		}
		if(ctx instanceof ParenthesisExpressionsContext) {
			return withChildren("parenthesized_expression", ctx);
		}
		if(ctx instanceof MemberAccessExpressionContext) {
			return build(ctx.getChild(0));
		}
		if(ctx instanceof LiteralAccessExpressionContext) {
			//1.ToString
			Token token = ctx.start;
			consumed.set(token.getTokenIndex());
			String text = token.getText();
			int dot = text.indexOf('.');
			int start = token.getStartIndex();
			Node member = node("member_access_expression", token, token);
			member.add(leaf("integer_literal", start, start + dot));
			member.add(leaf(".", start + dot, start + dot + 1));
			member.add(leaf("identifier", start + dot + 1, token.getStopIndex() + 1));
			return member;
		}
		if(ctx instanceof ThisReferenceExpressionContext) {
			return anon(ctx.start);
		}
		if(ctx instanceof BaseAccessExpressionContext) {
			Node base = anon(ctx.start);
			BaseAccessExpressionContext access = (BaseAccessExpressionContext)ctx;
			if(access.identifier() != null) {
				Node name = build(access.identifier());
				if(access.type_argument_list() != null) {
					name = generic(name, build(access.type_argument_list()));
				}
				Node member = node("member_access_expression", base, name);
				member.add(base);
				member.add(name);
				return member;
			}
			int open = indexOf(ctx, CSharpLexer.OPEN_BRACKET, 0);
			int close = indexOf(ctx, CSharpLexer.CLOSE_BRACKET, open);
			Node arguments = node("bracketed_argument_list", token(ctx.getChild(open)), token(ctx.getChild(close)));
			for(ExpressionContext expression : access.expression_list().expression()) {
				arguments.add(argumentOf(expression));
			}
			Node element = node("element_access_expression", base, arguments);
			element.add(base);
			element.add(arguments);
			return element;
		}
		if(ctx instanceof ObjectCreationExpressionContext) {
			return objectCreation((ObjectCreationExpressionContext)ctx);
		}
		if(ctx instanceof TupleExpressionContext) {
			return tupleOfElements(ctx);
		}
		if(ctx instanceof TypeofExpressionContext) {
			Node node = node("typeof_expression", ctx);
			TypeofExpressionContext typeOf = (TypeofExpressionContext)ctx;
			if(typeOf.VOID() != null) {
				node.add(leaf("predefined_type", typeOf.VOID().getSymbol()));
			}
			else {
				addChildren(node, ctx);
			}
			return node;
		}
		if(ctx instanceof CheckedExpressionContext || ctx instanceof UncheckedExpressionContext) {
			return withChildren("checked_expression", ctx);
		}
		if(ctx instanceof DefaultValueExpressionContext) {
			return withChildren("default_expression", ctx);
		}
		if(ctx instanceof AnonymousMethodExpressionContext) {
			Node node = node("anonymous_method_expression", ctx);
			AnonymousMethodExpressionContext method = (AnonymousMethodExpressionContext)ctx;
			if(method.ASYNC() != null) {
				node.add(leaf("modifier", method.ASYNC().getSymbol()));
			}
			addWithBetween(node, ctx, "parameter_list", CSharpLexer.OPEN_PARENS, CSharpLexer.CLOSE_PARENS);
			return node;
		}
		if(ctx instanceof SizeofExpressionContext) {
			return withChildren("sizeof_expression", ctx);
		}
		if(ctx instanceof StackallocExpressionContext) {
			return build(ctx.getChild(0));
		}
		if(ctx instanceof CollectionExpressionContext) {
			return withChildren("collection_expression", ctx);
		}
		return children(ctx);
	}

	private Node objectCreation(ObjectCreationExpressionContext ctx) {
		if(ctx.anonymous_object_initializer() != null) {
			Node node = node("anonymous_object_creation_expression", ctx);
			//the braces are those of the creation
			addChildren(node, ctx.anonymous_object_initializer());
			return node;
		}
		if(ctx.type_() == null && ctx.rank_specifier().size() > 0) {
			//new[] { ... }
			Node node = node("implicit_array_creation_expression", ctx);
			addChildren(node, ctx.rank_specifier(0));
			node.add(build(ctx.array_initializer()));
			return node;
		}
		if(ctx.type_() == null) {
			//new(...)
			Node node = node("implicit_object_creation_expression", ctx);
			addObjectCreationArguments(node, ctx.object_creation_expression());
			return node;
		}
		Node type = build(ctx.type_());
		if(ctx.object_creation_expression() != null || ctx.object_or_collection_initializer() != null) {
			Node node = node("object_creation_expression", ctx);
			node.add(type);
			if(ctx.object_creation_expression() != null) {
				addObjectCreationArguments(node, ctx.object_creation_expression());
			}
			else {
				node.add(build(ctx.object_or_collection_initializer()));
			}
			return node;
		}
		//new T[n] { ... }, new T[] { ... }
		Node node = node("array_creation_expression", ctx);
		Node arrayType = type;
		List<ParseTree> children = kids(ctx);
		int open = indexOf(ctx, CSharpLexer.OPEN_BRACKET, 0);
		if(open >= 0) {
			int close = indexOf(ctx, CSharpLexer.CLOSE_BRACKET, open);
			Node rank = node("array_rank_specifier", token(children.get(open)), token(children.get(close)));
			addChildren(rank, ctx, open + 1, close);
			arrayType = array(arrayType, rank);
		}
		for(Rank_specifierContext rankSpecifier : ctx.rank_specifier()) {
			arrayType = array(arrayType, build(rankSpecifier));
		}
		node.add(arrayType);
		if(ctx.array_initializer() != null) {
			node.add(build(ctx.array_initializer()));
		}
		return node;
	}

	private static Node array(Node type, Node rank) {
		Node array = node("array_type", type, rank);
		array.add(type);
		array.add(rank);
		return array;
	}

	private void addObjectCreationArguments(Node node, Object_creation_expressionContext creation) {
		int open = indexOf(creation, CSharpLexer.OPEN_PARENS, 0);
		int close = indexOf(creation, CSharpLexer.CLOSE_PARENS, open);
		node.add(between("argument_list", creation, open, close));
		addChildren(node, creation, close + 1, creation.getChildCount());
	}

	private Node collectionElement(ParserRuleContext ctx) {
		Collection_elementContext element = (Collection_elementContext)ctx;
		Node node = node("collection_element", ctx);
		if(element.OP_RANGE() != null) {
			node.add(withChildren("spread_element", ctx));
		}
		else if(element.WITH() != null) {
			addWithBetween(node, ctx, "argument_list", CSharpLexer.OPEN_PARENS, CSharpLexer.CLOSE_PARENS);
		}
		else {
			node.add(withChildren("expression_element", ctx));
		}
		return node;
	}

	private Node lambdaSignature(ParserRuleContext ctx) {
		Anonymous_function_signatureContext signature = (Anonymous_function_signatureContext)ctx;
		if(signature.identifier() != null && ctx.getChildCount() == 1) {
			return named("implicit_parameter", ctx.start);
		}
		Node group = group();
		int open = indexOf(ctx, CSharpLexer.OPEN_PARENS, 0);
		int close = indexOf(ctx, CSharpLexer.CLOSE_PARENS, open);
		addChildren(group, ctx, 0, open);
		group.add(between("parameter_list", ctx, open, close));
		return group;
	}

	private Node joinClause(ParserRuleContext ctx) {
		Combined_join_clauseContext join = (Combined_join_clauseContext)ctx;
		Node node = node("join_clause", ctx);
		int into = indexOf(ctx, CSharpLexer.INTO, 0);
		if(into < 0) {
			addChildren(node, ctx);
			return node;
		}
		addChildren(node, ctx, 0, into);
		Node intoClause = node("join_into_clause", join.INTO().getSymbol(), ctx.stop);
		addChildren(intoClause, ctx, into, ctx.getChildCount());
		node.add(intoClause);
		return node;
	}

	private Node stackalloc(ParserRuleContext ctx) {
		Stackalloc_initializerContext stackalloc = (Stackalloc_initializerContext)ctx;
		if(stackalloc.type_() == null) {
			Node node = node("implicit_stackalloc_expression", ctx);
			int brace = indexOf(ctx, CSharpLexer.OPEN_BRACE, 0);
			addChildren(node, ctx, 0, brace);
			node.add(between("initializer_expression", ctx, brace, indexOf(ctx, CSharpLexer.CLOSE_BRACE, brace)));
			return node;
		}
		Node node = node("stackalloc_expression", ctx);
		Node type = build(stackalloc.type_());
		int open = indexOf(ctx, CSharpLexer.OPEN_BRACKET, 0);
		int close = indexOf(ctx, CSharpLexer.CLOSE_BRACKET, open);
		Node rank = between("array_rank_specifier", ctx, open, close);
		node.add(array(type, rank));
		int brace = indexOf(ctx, CSharpLexer.OPEN_BRACE, close);
		if(brace >= 0) {
			node.add(between("initializer_expression", ctx, brace, indexOf(ctx, CSharpLexer.CLOSE_BRACE, brace)));
		}
		return node;
	}

	// ---------------------------------------------------------------------
	// literals
	// ---------------------------------------------------------------------

	private Node literal(ParserRuleContext ctx) {
		if(ctx.getChild(0) instanceof ParserRuleContext) {
			return build(ctx.getChild(0));
		}
		Token token = ctx.start;
		switch(token.getType()) {
			case CSharpLexer.INTEGER_LITERAL:
			case CSharpLexer.HEX_INTEGER_LITERAL:
			case CSharpLexer.BIN_INTEGER_LITERAL:
				return leaf("integer_literal", token);
			case CSharpLexer.REAL_LITERAL:
				return leaf("real_literal", token);
			case CSharpLexer.NULL_:
				return leaf("null_literal", token);
			case CSharpLexer.CHARACTER_LITERAL: {
				consumed.set(token.getTokenIndex());
				Node node = node("character_literal", token, token);
				int start = token.getStartIndex();
				int end = token.getStopIndex() + 1;
				node.add(leaf("'", start, start + 1));
				node.add(leaf(content.charAt(start + 1) == '\\' ? "escape_sequence" : "character_literal_content", start + 1, end - 1));
				node.add(leaf("'", end - 1, end));
				return node;
			}
			default:
				return leaf("literal", token);
		}
	}

	private Node stringLiteral(ParserRuleContext ctx) {
		if(ctx.getChild(0) instanceof ParserRuleContext) {
			return interpolatedString((ParserRuleContext)ctx.getChild(0));
		}
		Token token = ctx.start;
		int start = token.getStartIndex();
		int end = token.getStopIndex() + 1;
		switch(token.getType()) {
			case CSharpLexer.VERBATIUM_STRING:
				return leaf("verbatim_string_literal", token);
			case CSharpLexer.RAW_STRING: {
				consumed.set(token.getTokenIndex());
				Node node = node("raw_string_literal", token, token);
				int quotes = 0;
				while(start + quotes < end && content.charAt(start + quotes) == '"') {
					quotes++;
				}
				int closing = end;
				while(closing > start + quotes && content.charAt(closing - 1) != '"') {
					closing--;
				}
				int contentEnd = closing;
				while(contentEnd > start + quotes && closing - contentEnd < quotes && content.charAt(contentEnd - 1) == '"') {
					contentEnd--;
				}
				node.add(leaf("raw_string_start", start, start + quotes));
				if(contentEnd > start + quotes) {
					node.add(leaf("raw_string_content", start + quotes, contentEnd));
				}
				node.add(leaf("raw_string_end", contentEnd, closing));
				return node;
			}
			default: {
				consumed.set(token.getTokenIndex());
				Node node = node("string_literal", token, token);
				int closing = end - 1;
				while(content.charAt(closing) != '"') {
					closing--;
				}
				node.add(leaf("\"", start, start + 1));
				addStringContent(node, start + 1, closing, "string_literal_content", true, false);
				node.add(leaf("\"", closing, closing + 1));
				if(closing + 1 < end) {
					node.add(leaf("string_literal_encoding", closing + 1, end));
				}
				return node;
			}
		}
	}

	private void addStringContent(Node node, int start, int end, String contentType, boolean escapes, boolean interpolated) {
		int runStart = start;
		int i = start;
		while(i < end) {
			char c = content.charAt(i);
			if(escapes && c == '\\') {
				Matcher matcher = ESCAPE.matcher(content).region(i, end);
				int escapeEnd = matcher.lookingAt() ? matcher.end() : Math.min(i + 2, end);
				if(runStart < i) {
					node.add(leaf(contentType, runStart, i));
				}
				node.add(leaf("escape_sequence", i, escapeEnd));
				i = escapeEnd;
				runStart = i;
			}
			else if(interpolated && c == '{' && runStart < i && content.charAt(i - 1) != '{') {
				node.add(leaf(contentType, runStart, i));
				runStart = i;
				i++;
			}
			else {
				i++;
			}
		}
		if(runStart < end) {
			node.add(leaf(contentType, runStart, end));
		}
	}

	private Node interpolatedString(ParserRuleContext ctx) {
		Node node = node("interpolated_string_expression", ctx);
		Token start = ctx.start;
		consumed.set(start.getTokenIndex());
		String startText = start.getText();
		int quote = startText.indexOf('"');
		boolean raw = startText.length() - quote >= 3;
		boolean verbatim = startText.contains("@");
		node.add(leaf("interpolation_start", start.getStartIndex(), start.getStartIndex() + quote));
		node.add(leaf(raw ? "interpolation_quote" : "\"", start.getStartIndex() + quote, start.getStopIndex() + 1));
		for(ParseTree child : kids(ctx)) {
			if(child instanceof InterpolationContext) {
				node.add(build(child));
			}
			else if(isToken(child, CSharpLexer.INTERPOLATED_TEXT)) {
				Token text = token(child);
				consumed.set(text.getTokenIndex());
				addStringContent(node, text.getStartIndex(), text.getStopIndex() + 1, "string_content", !raw && !verbatim, true);
			}
			else if(isToken(child, CSharpLexer.INTERPOLATED_STRING_END)) {
				Token end = token(child);
				consumed.set(end.getTokenIndex());
				node.add(leaf(raw ? "interpolation_quote" : "\"", end.getStartIndex(), end.getStopIndex() + 1));
			}
		}
		return node;
	}

	private Node interpolation(InterpolationContext ctx) {
		Node node = node("interpolation", ctx);
		List<ParseTree> children = kids(ctx);
		for(int i = 0; i < children.size(); i++) {
			ParseTree child = children.get(i);
			if(isToken(child, CSharpLexer.INTERPOLATION_OPEN)) {
				node.add(leaf("interpolation_brace", token(child)));
			}
			else if(isToken(child, CSharpLexer.INTERPOLATION_CLOSE)) {
				//the closing brace starts after the previous token
				Token close = token(child);
				consumed.set(close.getTokenIndex());
				int start = close.getStartIndex();
				Node previous = node.children.isEmpty() ? null : node.children.get(node.children.size() - 1);
				if(previous != null && previous.end < start && content.substring(previous.end, start).isBlank()) {
					start = previous.end;
				}
				node.add(leaf("interpolation_brace", start, close.getStopIndex() + 1));
			}
			else if(isToken(child, CSharpLexer.COMMA)) {
				Node expression = build(children.get(i + 1));
				Node alignment = node("interpolation_alignment_clause", token(child).getStartIndex(), expression.end);
				alignment.add(anon(token(child)));
				alignment.add(expression);
				node.add(alignment);
				i++;
			}
			else if(isToken(child, CSharpLexer.COLON)) {
				//tree-sitter has no node for the format text, which is a string_content leaf here, so that a changed format is in the tree
				Token colon = token(child);
				Node clause = node("interpolation_format_clause", colon, colon);
				clause.add(anon(colon));
				if(isToken(children.get(i + 1), CSharpLexer.INTERPOLATION_FORMAT)) {
					Token format = token(children.get(++i));
					clause.add(leaf("string_content", format));
					clause.end = format.getStopIndex() + 1;
				}
				node.add(clause);
			}
			else {
				node.add(build(child));
			}
		}
		return node;
	}

	// ---------------------------------------------------------------------
	// patterns
	// ---------------------------------------------------------------------

	private Node binaryPattern(ParserRuleContext ctx, String type) {
		List<ParseTree> children = kids(ctx);
		Node result = build(children.get(0));
		for(int i = 1; i + 1 < children.size(); i += 2) {
			Node right = build(children.get(i + 1));
			Node binary = node(type, result, right);
			binary.add(result);
			binary.add(right);
			result = binary;
		}
		return result;
	}

	private Node patternNot(ParserRuleContext ctx) {
		if(ctx.getChildCount() == 2) {
			return withChildren("negated_pattern", ctx);
		}
		ParseTree child = ctx.getChild(0);
		if(child instanceof Primary_patternContext) {
			return build(child);
		}
		//a constant pattern
		if(child.getText().equals("_")) {
			return leaf("discard", ctx.start);
		}
		return withChildren("constant_pattern", ctx);
	}

	private Node primaryPattern(Primary_patternContext ctx) {
		ParseTree first = ctx.getChild(0);
		if(isToken(first, CSharpLexer.OPEN_PARENS)) {
			return withChildren("parenthesized_pattern", ctx);
		}
		if(isToken(first, CSharpLexer.VAR)) {
			Variable_designationContext designation = ctx.variable_designation();
			Node node = node(designation.parenthesized_variable_designation() != null ? "var_pattern" : "declaration_pattern", ctx);
			if(designation.parenthesized_variable_designation() == null) {
				Token var = ctx.start;
				Node implicit = node("implicit_type", var, var);
				implicit.add(anon(var));
				node.add(implicit);
			}
			node.add(designation.parenthesized_variable_designation() != null ? build(designation.parenthesized_variable_designation()) : designation(designation.start));
			return node;
		}
		if(isToken(first, CSharpLexer.OPEN_BRACKET)) {
			return withChildren("list_pattern", ctx);
		}
		if(first instanceof TerminalNode) {
			return withChildren("relational_pattern", ctx);
		}
		if(ctx.recursive_pattern_clauses() != null) {
			return withChildren("recursive_pattern", ctx);
		}
		if(ctx.pattern_designation() != null) {
			return withChildren("declaration_pattern", ctx);
		}
		if(ctx.type_().getText().equals("_")) {
			return leaf("discard", ctx.start);
		}
		Node type = build(ctx.type_());
		if(isName(type)) {
			return constantPattern(type);
		}
		Node node = node("type_pattern", ctx);
		node.add(type);
		return node;
	}

	private static boolean isName(Node type) {
		return type.type.equals("identifier") || type.type.equals("qualified_name") || type.type.equals("generic_name") || type.type.equals("alias_qualified_name");
	}

	//a name in a pattern is a constant, whose qualified names are member accesses
	private static Node constantPattern(Node name) {
		Node pattern = node("constant_pattern", name.start, name.end);
		pattern.add(expressionOf(name));
		return pattern;
	}

	private static Node expressionOf(Node name) {
		if(!name.type.equals("qualified_name")) {
			return name;
		}
		Node member = node("member_access_expression", name.start, name.end);
		member.add(expressionOf(name.children.get(0)));
		member.add(name.children.get(1));
		return member;
	}

	private Node subpattern(ParserRuleContext ctx) {
		SubpatternContext subpattern = (SubpatternContext)ctx;
		Node node = node("subpattern", ctx);
		List<IdentifierContext> identifiers = subpattern.identifier();
		if(!identifiers.isEmpty()) {
			Node name = null;
			for(IdentifierContext identifier : identifiers) {
				Node part = build(identifier);
				if(name == null) {
					name = part;
				}
				else {
					Node member = node("member_access_expression", name, part);
					member.add(name);
					member.add(part);
					name = member;
				}
			}
			node.add(name);
		}
		node.add(build(subpattern.pattern()));
		return node;
	}

	// ---------------------------------------------------------------------
	// tokens and extras
	// ---------------------------------------------------------------------

	private void addTokens(Node root) {
		for(Token token : tokens.getTokens()) {
			if(token.getChannel() != Token.DEFAULT_CHANNEL || token.getType() == Token.EOF || consumed.get(token.getTokenIndex())) {
				continue;
			}
			int start = token.getStartIndex();
			int end = token.getStopIndex() + 1;
			if(end <= start) {
				continue;
			}
			insert(root, leaf(token.getText(), start, end));
		}
	}

	//inserts a leaf in the smallest node that covers it
	private static void insert(Node root, Node leaf) {
		Node parent = root;
		while(true) {
			Node container = null;
			for(Node child : parent.children) {
				if(!child.leaf && child.start <= leaf.start && leaf.end <= child.end) {
					container = child;
					break;
				}
				if(child.start > leaf.start) {
					break;
				}
			}
			if(container == null) {
				break;
			}
			parent = container;
		}
		int position = 0;
		while(position < parent.children.size() && parent.children.get(position).start < leaf.start) {
			position++;
		}
		leaf.parent = parent;
		parent.children.add(position, leaf);
	}

	//a /// documentation line, but not a //// comment
	private boolean isDocLine(Node comment) {
		return comment.type.equals("comment") && content.startsWith("///", comment.start) && !content.startsWith("////", comment.start);
	}

	private void addExtras(Node root, List<List<Directive>> groups, List<List<Directive>> unplaced) {
		List<Node> extras = new ArrayList<>();
		List<Node> directives = directives();
		int directive = 0;
		for(Token token : tokens.getTokens()) {
			if(token.getChannel() == CSharpLexer.COMMENTS_CHANNEL) {
				int start = token.getStartIndex();
				while(directive < directives.size() && directives.get(directive).end <= start) {
					directive++;
				}
				if(directive < directives.size() && directives.get(directive).start <= start) {
					//a comment in a directive is a child of the directive
					continue;
				}
				Node previous = extras.isEmpty() ? null : extras.get(extras.size() - 1);
				if(token.getType() == CSharpLexer.SINGLE_LINE_DOC_COMMENT && previous != null && isDocLine(previous) && content.substring(previous.end, start).isBlank()) {
					//a deliberate deviation from tree-sitter: consecutive /// lines are one comment, as they are one Javadoc in the model
					previous.end = token.getStopIndex() + 1;
					continue;
				}
				extras.add(leaf("comment", start, token.getStopIndex() + 1));
			}
		}
		extras.addAll(directives);
		for(List<Directive> group : unplaced) {
			extras.addAll(unplacedConditional(group, true));
		}
		for(List<Directive> group : edgeGroups) {
			extras.addAll(unplacedConditional(group, false));
		}
		for(List<Directive> group : groups) {
			for(Directive conditional : group) {
				if(conditional.comment != null) {
					extras.add(conditional.comment);
				}
			}
		}
		extras.sort(Comparator.comparingInt(n -> n.start));
		if(extras.isEmpty()) {
			return;
		}
		List<Node> leaves = new ArrayList<>();
		collectLeaves(root, leaves);
		leaves.sort(Comparator.comparingInt(n -> n.start));
		for(Node extra : extras) {
			int low = 0;
			int high = leaves.size();
			while(low < high) {
				int middle = (low + high) / 2;
				if(leaves.get(middle).start < extra.start) {
					low = middle + 1;
				}
				else {
					high = middle;
				}
			}
			Node previous = low > 0 ? leaves.get(low - 1) : null;
			Node next = low < leaves.size() ? leaves.get(low) : null;
			Node parent = previous == null || next == null ? root : commonAncestor(previous, next);
			if(parent.leaf) {
				parent = parent.parent;
			}
			int position = 0;
			while(position < parent.children.size() && parent.children.get(position).start < extra.start) {
				position++;
			}
			extra.parent = parent;
			parent.children.add(position, extra);
		}
	}

	// ---------------------------------------------------------------------
	// conditional compilation
	// ---------------------------------------------------------------------

	//a group that does not hold whole nodes, e.g., one that splits a base list or an expression, as in the C++ trees:
	//its directives are preproc_call nodes, and the text of its inactive branches, which is not code on its own, is a preproc_arg leaf,
	//unless the branches are code in the statement or declaration at whose edge the group is
	private List<Node> unplacedConditional(List<Directive> group, boolean branchText) {
		List<Node> nodes = new ArrayList<>();
		for(int i = 0; i < group.size(); i++) {
			Directive directive = group.get(i);
			int argumentEnd = directive.comment != null ? directive.comment.start : directive.textEnd;
			Node call = node("preproc_call", directive.hash, directive.keywordEnd);
			call.add(leaf("preproc_directive", directive.hash, directive.keywordEnd));
			Node argument = trimmed("preproc_arg", directive.keywordEnd, argumentEnd);
			if(argument != null) {
				call.add(argument);
				call.end = argument.end;
			}
			nodes.add(call);
			if(branchText && i + 1 < group.size()) {
				int branchStart = Math.min(directive.lineEnd, group.get(i + 1).hash);
				if(isSkipped(branchStart)) {
					Node text = trimmed("preproc_arg", branchStart, group.get(i + 1).hash);
					if(text != null) {
						nodes.add(text);
					}
				}
			}
		}
		return nodes;
	}

	//a leaf of the text between the offsets without the whitespace around it, or null for whitespace only
	private Node trimmed(String type, int start, int end) {
		while(start < end && Character.isWhitespace(content.charAt(start))) {
			start++;
		}
		while(end > start && Character.isWhitespace(content.charAt(end - 1))) {
			end--;
		}
		return start < end ? leaf(type, start, end) : null;
	}

	private static class Directive {
		private String kind;
		private int hash;
		private int keywordEnd;
		private int textEnd;
		//after the newline
		private int lineEnd;
		//the comment after the directive, which the lexer drops
		private Node comment;
	}

	private static final Pattern CONDITIONAL = Pattern.compile("#[ \\t]*(if|elif|else|endif)\\b");

	//the #if groups whose directives are tokens, i.e., not in a skipped section, the inner groups first
	private List<List<Directive>> conditionalGroups() {
		List<List<Directive>> groups = new ArrayList<>();
		Deque<List<Directive>> open = new ArrayDeque<>();
		int lastLine = -1;
		for(Token token : tokens.getTokens()) {
			if(token.getChannel() != CSharpLexer.DIRECTIVE || token.getLine() == lastLine) {
				continue;
			}
			lastLine = token.getLine();
			int hash = content.lastIndexOf('#', token.getStartIndex());
			if(hash < 0) {
				continue;
			}
			int newLine = content.indexOf('\n', hash);
			int textEnd = newLine < 0 ? content.length() : newLine;
			Matcher matcher = CONDITIONAL.matcher(content).region(hash, textEnd);
			if(!matcher.lookingAt()) {
				continue;
			}
			Directive directive = new Directive();
			directive.kind = matcher.group(1);
			directive.hash = hash;
			directive.keywordEnd = matcher.end();
			directive.textEnd = textEnd;
			directive.lineEnd = newLine < 0 ? content.length() : newLine + 1;
			int comment = content.indexOf("//", directive.keywordEnd);
			if(comment >= 0 && comment < textEnd) {
				int commentEnd = textEnd;
				while(commentEnd > comment && content.charAt(commentEnd - 1) == '\r') {
					commentEnd--;
				}
				directive.comment = leaf("comment", comment, commentEnd);
			}
			switch(directive.kind) {
				case "if":
					List<Directive> group = new ArrayList<>();
					group.add(directive);
					open.push(group);
					break;
				case "endif":
					if(!open.isEmpty()) {
						List<Directive> closed = open.pop();
						closed.add(directive);
						groups.add(closed);
					}
					break;
				default:
					if(!open.isEmpty()) {
						open.peek().add(directive);
					}
			}
		}
		return groups;
	}

	private Set<Integer> skippedSections;

	private boolean isSkipped(int start) {
		if(skippedSections == null) {
			skippedSections = new HashSet<>();
			for(Token token : tokens.getTokens()) {
				if(token.getType() == CSharpLexer.SKIPPED_SECTION) {
					skippedSections.add(token.getStartIndex());
				}
			}
		}
		return skippedSections.contains(start);
	}

	//places the group in a preproc_if node, unless it does not hold whole nodes
	private boolean addConditional(Node root, List<Directive> group) {
		int start = group.get(0).hash;
		int end = group.get(group.size() - 1).keywordEnd;
		Node container = root;
		boolean descended = true;
		while(descended) {
			descended = false;
			for(Node child : container.children) {
				if(!child.leaf && child.start <= start && end <= child.end) {
					container = child;
					descended = true;
					break;
				}
			}
		}
		Node elseOf = elseOf(container, group);
		if(elseOf != null) {
			container = elseOf;
		}
		List<Node> items = new ArrayList<>();
		Node declaration = null;
		for(Node child : container.children) {
			if(child.end <= start || child.start >= end) {
				continue;
			}
			if(child.start >= start && child.end > end && child.type.endsWith("_declaration") && declaration == null) {
				//#if around the first attribute lists of a declaration
				declaration = child;
				continue;
			}
			if(child.start < start || child.end > end) {
				//the group is not made of whole items
				return false;
			}
			items.add(child);
		}
		if(declaration == null && items.isEmpty() && startsWithAttribute(group)) {
			//only skipped attribute lists, before the declaration after the group
			for(Node child : container.children) {
				if(child.start >= end && child.type.endsWith("_declaration")) {
					declaration = child;
					break;
				}
			}
		}
		if(declaration != null) {
			if(!items.isEmpty()) {
				return false;
			}
			container = declaration;
			for(Node child : declaration.children) {
				if(child.start >= start && child.end <= end) {
					items.add(child);
				}
			}
		}
		String context = context(container, items);
		if(context == null || context.equals("attributes") && items.isEmpty() && !startsWithAttribute(group)) {
			//e.g., a group that adds a base type or a modifier to a declaration
			return false;
		}
		if(context.equals("else") || context.equals("attributes")) {
			addEdgeConditional(container, group, context);
			return true;
		}
		Node conditional = branch(group, 0, context, items);
		if(context.equals("attributes")) {
			conditional = renamed(conditional, "preproc_if_in_attribute_list");
			container.start = Math.min(container.start, conditional.start);
		}
		container.children.removeIf(child -> items.stream().anyMatch(item -> item == child));
		int position = 0;
		while(position < container.children.size() && container.children.get(position).start < conditional.start) {
			position++;
		}
		conditional.parent = container;
		container.children.add(position, conditional);
		//an if statement ends with the #if group of its else clause
		for(Node node = elseOf; node != null && node.type.equals("if_statement") && node.end < conditional.end; node = node.parent) {
			node.end = conditional.end;
		}
		return true;
	}

	//as in the C++ trees, a group at the edge of a statement or declaration is not a node: the code of its branches is in the statement or declaration,
	//i.e., the else clause of an if statement or the attribute lists of a method, and its directives are preproc_call nodes placed like comments,
	//so that the statement or declaration has the range of its code, as in the model, i.e., if (a) {...} #if HAVE_X else {...} #endif ends with the else block
	private void addEdgeConditional(Node container, List<Directive> group, String context) {
		int end = container.end;
		for(int i = 0; i + 1 < group.size(); i++) {
			int branchStart = Math.min(group.get(i).lineEnd, group.get(i + 1).hash);
			int branchEnd = group.get(i + 1).hash;
			if(!isSkipped(branchStart)) {
				continue;
			}
			for(Node item : parseBranch(context, branchStart, branchEnd)) {
				int position = 0;
				while(position < container.children.size() && container.children.get(position).start < item.start) {
					position++;
				}
				item.parent = container;
				container.children.add(position, item);
				container.start = Math.min(container.start, item.start);
				end = Math.max(end, item.end);
			}
		}
		if(context.equals("else")) {
			nestFollowingElse(container, group);
		}
		//an if statement ends with its else clause, as do the if statements of its else if chain
		for(Node node = container; node != null && node.type.equals(container.type) && node.end < end; node = node.parent) {
			node.end = end;
		}
		edgeGroups.add(group);
	}

	//the else after an else if of the group belongs to the if statement of the group, as when the branch is active,
	//i.e., if (a) {...} #if HAVE_X else if (b) {...} #endif else {...}, where the last else is the else of if (b)
	private void nestFollowingElse(Node container, List<Directive> group) {
		int groupEnd = group.get(group.size() - 1).keywordEnd;
		int groupStart = group.get(0).hash;
		Node inserted = null;
		int elses = 0;
		int following = -1;
		for(int i = 0; i < container.children.size(); i++) {
			Node child = container.children.get(i);
			if(child.start > groupStart && child.end <= groupEnd) {
				if(child.type.equals("else")) {
					elses++;
				}
				inserted = child;
			}
			else if(child.start >= groupEnd && child.type.equals("else") && following < 0) {
				following = i;
			}
		}
		//an if statement with several else clauses of the branches cannot hold the following else
		if(following < 0 || elses != 1 || inserted == null || !inserted.type.equals("if_statement")) {
			return;
		}
		Node innermost = inserted;
		while(!innermost.children.isEmpty() && innermost.children.get(innermost.children.size() - 1).type.equals("if_statement")) {
			innermost = innermost.children.get(innermost.children.size() - 1);
		}
		for(Node child : innermost.children) {
			if(child.type.equals("else")) {
				return;
			}
		}
		List<Node> moved = new ArrayList<>(container.children.subList(following, container.children.size()));
		container.children.removeAll(moved);
		for(Node child : moved) {
			child.parent = innermost;
			innermost.children.add(child);
		}
		int end = moved.get(moved.size() - 1).end;
		for(Node node = innermost; node != container && node != null; node = node.parent) {
			node.end = Math.max(node.end, end);
		}
	}

	//the if statement of a group whose first branch starts with else, as tree-sitter puts the preproc_if in the if statement;
	//in an else if chain, the innermost if statement
	private Node elseOf(Node container, List<Directive> group) {
		int start = group.get(0).hash;
		String text = content.substring(group.get(0).lineEnd, Math.max(group.get(0).lineEnd, group.get(1).hash)).strip();
		if(!text.startsWith("else") || (text.length() > 4 && Character.isJavaIdentifierPart(text.charAt(4)))) {
			return null;
		}
		//the statement before the group, or the one that holds the active else of the group
		Node previous = null;
		for(Node child : container.children) {
			if(child.start < start) {
				previous = child;
			}
		}
		if(previous == null || !previous.type.equals("if_statement")) {
			return null;
		}
		//in an else if chain, the if statement just before the group, i.e., else if (value is Enum) before #if HAVE_BIG_INTEGER else if (value is BigInteger) #endif else if (...)
		while(!previous.children.isEmpty() && previous.children.get(previous.children.size() - 1).type.equals("if_statement") &&
				previous.children.get(previous.children.size() - 1).start < start) {
			previous = previous.children.get(previous.children.size() - 1);
		}
		return previous;
	}

	//whether the branches hold only attribute lists, and at least one
	private boolean startsWithAttribute(List<Directive> group) {
		boolean attribute = false;
		for(int i = 0; i + 1 < group.size(); i++) {
			String text = content.substring(group.get(i).lineEnd, Math.max(group.get(i).lineEnd, group.get(i + 1).hash)).strip();
			if(!text.isEmpty()) {
				if(!text.startsWith("[") || !text.endsWith("]")) {
					return false;
				}
				attribute = true;
			}
		}
		return attribute;
	}

	private static Node renamed(Node node, String type) {
		Node renamed = node(type, node.start, node.end);
		for(Node child : node.children) {
			child.parent = renamed;
			renamed.children.add(child);
		}
		return renamed;
	}

	//what an #if group contains, like the tree-sitter rules of its content
	private static String context(Node container, List<Node> items) {
		switch(container.type) {
			case "compilation_unit":
				return "top";
			case "declaration_list":
				return container.parent != null && container.parent.type.equals("namespace_declaration") ? "top" : "members";
			case "block":
			case "switch_body":
				return "statements";
			case "enum_member_declaration_list":
				return "enum";
			case "if_statement":
				return "else";
			case "initializer_expression":
				return "initializer";
			default:
				if(container.type.endsWith("_declaration") && items.stream().allMatch(item -> item.type.equals("attribute_list") || item.type.equals("comment"))) {
					return "attributes";
				}
				return null;
		}
	}

	private Node branch(List<Directive> group, int index, String context, List<Node> activeItems) {
		Directive directive = group.get(index);
		Directive next = group.get(index + 1);
		String type = index == 0 ? "preproc_if" : directive.kind.equals("elif") ? "preproc_elif" : "preproc_else";
		Node node = node(type, directive.hash, directive.keywordEnd);
		node.add(leaf("#" + directive.kind, directive.hash, directive.keywordEnd));
		if(!directive.kind.equals("else")) {
			Node condition = new ConditionParser(directive.keywordEnd, directive.textEnd).parse();
			if(condition != null) {
				node.add(condition);
			}
		}
		int branchStart = Math.min(directive.lineEnd, next.hash);
		int branchEnd = next.hash;
		List<Node> items;
		if(isSkipped(branchStart)) {
			items = parseBranch(context, branchStart, branchEnd);
		}
		else {
			items = new ArrayList<>();
			for(Node item : activeItems) {
				if(item.start >= branchStart && item.end <= branchEnd) {
					items.add(item);
				}
			}
		}
		for(Node item : items) {
			if(item.type.equals("global_statement") && item.children.size() == 1) {
				item = item.children.get(0);
			}
			item.parent = node;
			node.children.add(item);
		}
		if(!next.kind.equals("endif")) {
			node.add(branch(group, index + 1, context, activeItems));
		}
		if(index == 0) {
			Directive endif = group.get(group.size() - 1);
			node.add(leaf("#endif", endif.hash, endif.keywordEnd));
			node.end = endif.keywordEnd;
		}
		else {
			Node last = node.children.get(node.children.size() - 1);
			node.end = Math.max(node.end, last.end);
		}
		return node;
	}

	//the items of a skipped section, parsed in their context
	private List<Node> parseBranch(String context, int start, int end) {
		List<Node> items = new ArrayList<>();
		String text = content.substring(start, end);
		if(text.isBlank()) {
			return items;
		}
		String prefix;
		String suffix;
		String containerType;
		switch(context) {
			case "members":
				prefix = "class C {\n";
				suffix = "}";
				containerType = "declaration_list";
				break;
			case "statements":
				prefix = "class C { void M() {\n";
				suffix = "}}";
				containerType = "block";
				break;
			case "enum":
				prefix = "enum E {\n";
				suffix = "}";
				containerType = "enum_member_declaration_list";
				break;
			case "attributes":
				prefix = "";
				suffix = "class C {}";
				containerType = "class_declaration";
				break;
			case "else":
				prefix = "class C { void M() { if (true) {}\n";
				suffix = "}}";
				containerType = "if_statement";
				break;
			case "initializer":
				prefix = "class C { object o = new C {\n";
				suffix = "}; }";
				containerType = "initializer_expression";
				break;
			default:
				prefix = "";
				suffix = "";
				containerType = "compilation_unit";
		}
		String snippet = prefix + text + suffix;
		CSharpLexer lexer = new CSharpLexer(new Utf16CharStream(snippet));
		lexer.removeErrorListeners();
		CommonTokenStream snippetTokens = new CommonTokenStream(lexer);
		CSharpParser parser = new CSharpParser(snippetTokens);
		parser.removeErrorListeners();
		Compilation_unitContext unit = parser.compilation_unit();
		if(parser.getNumberOfSyntaxErrors() > 0) {
			//a branch that is not code on its own, e.g., if (x) { without its closing brace, is a preproc_arg leaf, as in an unplaced group
			unparsedBranch = true;
			Node leaf = trimmed("preproc_arg", start, end);
			if(leaf != null) {
				items.add(leaf);
			}
			return items;
		}
		CSharpTreeGenerator generator = new CSharpTreeGenerator(snippet, snippetTokens);
		Node root = generator.root(unit);
		Node container = find(root, containerType);
		if(container == null) {
			return items;
		}
		int delta = start - prefix.length();
		for(Node child : container.children) {
			if(child.start >= prefix.length() && child.end <= prefix.length() + text.length()) {
				if(context.equals("attributes") && !child.type.equals("attribute_list") && !child.type.equals("comment")) {
					continue;
				}
				shift(child, delta);
				items.add(child);
			}
		}
		return items;
	}

	private static Node find(Node node, String type) {
		if(node.type.equals(type)) {
			return node;
		}
		for(Node child : node.children) {
			Node found = find(child, type);
			if(found != null) {
				return found;
			}
		}
		return null;
	}

	private static void shift(Node node, int delta) {
		node.start += delta;
		node.end += delta;
		for(Node child : node.children) {
			shift(child, delta);
		}
	}

	//the condition of #if and #elif
	private class ConditionParser {
		private int position;
		private final int end;

		private ConditionParser(int start, int end) {
			int comment = content.indexOf("//", start);
			this.position = start;
			this.end = comment >= 0 && comment < end ? comment : end;
		}

		private Node parse() {
			return or();
		}

		private void skipSpace() {
			while(position < end && Character.isWhitespace(content.charAt(position))) {
				position++;
			}
		}

		private boolean at(String operator) {
			skipSpace();
			return content.startsWith(operator, position) && position + operator.length() <= end;
		}

		private Node operator(String operator) {
			Node leaf = leaf(operator, position, position + operator.length());
			position += operator.length();
			return leaf;
		}

		private Node binary(Node left, Node operator, Node right) {
			if(left == null || right == null) {
				return left == null ? right : left;
			}
			Node binary = node("binary_expression", left, right);
			binary.add(left);
			binary.add(operator);
			binary.add(right);
			return binary;
		}

		private Node or() {
			Node left = and();
			while(at("||")) {
				Node operator = operator("||");
				left = binary(left, operator, and());
			}
			return left;
		}

		private Node and() {
			Node left = equality();
			while(at("&&")) {
				Node operator = operator("&&");
				left = binary(left, operator, equality());
			}
			return left;
		}

		private Node equality() {
			Node left = unary();
			while(at("==") || at("!=")) {
				Node operator = operator(content.substring(position, position + 2));
				left = binary(left, operator, unary());
			}
			return left;
		}

		private Node unary() {
			if(at("!")) {
				int start = position;
				Node operator = operator("!");
				Node operand = unary();
				Node unary = node("unary_expression", start, operand == null ? operator.end : operand.end);
				unary.add(operator);
				unary.add(operand);
				return unary;
			}
			if(at("(")) {
				int start = position;
				Node open = operator("(");
				Node inner = or();
				Node parenthesized = node("parenthesized_expression", start, position);
				parenthesized.add(open);
				parenthesized.add(inner);
				if(at(")")) {
					parenthesized.add(operator(")"));
				}
				parenthesized.end = position;
				return parenthesized;
			}
			skipSpace();
			int start = position;
			while(position < end && (Character.isLetterOrDigit(content.charAt(position)) || content.charAt(position) == '_')) {
				position++;
			}
			if(start == position) {
				return null;
			}
			String word = content.substring(start, position);
			if(word.equals("true") || word.equals("false")) {
				Node literal = node("boolean_literal", start, position);
				literal.add(leaf(word, start, position));
				return literal;
			}
			return leaf(Character.isDigit(word.charAt(0)) ? "integer_literal" : "identifier", start, position);
		}
	}

	private static final Pattern DIRECTIVE = Pattern.compile("#[ \\t]*([a-z]+)");

	//the preprocessor directives, which are extras of tree-sitter, except the conditional ones
	private List<Node> directives() {
		List<Node> directives = new ArrayList<>();
		int lastLine = -1;
		for(Token token : tokens.getTokens()) {
			if(token.getChannel() != CSharpLexer.DIRECTIVE || token.getLine() == lastLine) {
				continue;
			}
			lastLine = token.getLine();
			int hash = content.lastIndexOf('#', token.getStartIndex());
			if(hash < 0) {
				continue;
			}
			int lineEnd = content.indexOf('\n', hash);
			int textEnd = lineEnd < 0 ? content.length() : lineEnd;
			int end = directiveEnd(textEnd);
			Matcher matcher = DIRECTIVE.matcher(content).region(hash, textEnd);
			if(!matcher.lookingAt()) {
				continue;
			}
			String kind = matcher.group(1);
			int keywordEnd = matcher.end();
			Node directive;
			switch(kind) {
				case "region":
				case "endregion":
				case "define":
				case "undef":
				case "error":
				case "warning": {
					directive = node("preproc_" + kind, hash, end);
					directive.add(leaf("#" + kind, hash, keywordEnd));
					int argStart = keywordEnd;
					while(argStart < textEnd && Character.isWhitespace(content.charAt(argStart))) {
						argStart++;
					}
					if(argStart < textEnd) {
						directive.add(leaf("preproc_arg", argStart, textEnd));
					}
					break;
				}
				case "nullable":
				case "pragma":
				case "line": {
					directive = node("preproc_" + kind, hash, end);
					directive.add(leaf("#" + kind, hash, keywordEnd));
					addDirectiveWords(directive, keywordEnd, textEnd);
					break;
				}
				default:
					continue;
			}
			directives.add(directive);
		}
		return directives;
	}

	//the newline token of a directive: tree-sitter skips the spaces and takes all the newlines that follow
	private int directiveEnd(int textEnd) {
		int end = textEnd;
		while(end < content.length() && (content.charAt(end) == ' ' || content.charAt(end) == '\t' || content.charAt(end) == '\r')) {
			end++;
		}
		if(end >= content.length() || content.charAt(end) != '\n') {
			return textEnd;
		}
		while(end < content.length() && content.charAt(end) == '\n') {
			end++;
		}
		return end;
	}

	private static final Pattern DIRECTIVE_WORD = Pattern.compile("//|[A-Za-z_][A-Za-z0-9_]*|[0-9]+|\"[^\"]*\"|[,()\\-]");

	private void addDirectiveWords(Node directive, int start, int end) {
		Matcher matcher = DIRECTIVE_WORD.matcher(content).region(start, end);
		boolean keywords = true;
		while(matcher.find()) {
			String word = matcher.group();
			if(word.equals("//")) {
				int commentEnd = matcher.start();
				while(commentEnd < end && content.charAt(commentEnd) != '\r') {
					commentEnd++;
				}
				directive.add(leaf("comment", matcher.start(), commentEnd));
				break;
			}
			String type;
			if(Character.isDigit(word.charAt(0))) {
				type = "integer_literal";
			}
			else if(word.startsWith("\"")) {
				type = "string_literal";
			}
			else if(Character.isLetter(word.charAt(0)) || word.charAt(0) == '_') {
				type = keywords && DIRECTIVE_KEYWORDS.contains(word) ? word : "identifier";
				if(!DIRECTIVE_KEYWORDS.contains(word)) {
					keywords = false;
				}
			}
			else {
				type = word;
			}
			directive.add(leaf(type, matcher.start(), matcher.end()));
		}
	}

	private static final Set<String> DIRECTIVE_KEYWORDS = Set.of("enable", "disable", "restore", "annotations", "warnings", "warning", "checksum", "default", "hidden");

	private static void collectLeaves(Node node, List<Node> leaves) {
		if(node.children.isEmpty()) {
			leaves.add(node);
		}
		for(Node child : node.children) {
			collectLeaves(child, leaves);
		}
	}

	private static Node commonAncestor(Node a, Node b) {
		int depthA = a.depth();
		int depthB = b.depth();
		while(depthA > depthB) {
			a = a.parent;
			depthA--;
		}
		while(depthB > depthA) {
			b = b.parent;
			depthB--;
		}
		while(a != b) {
			a = a.parent;
			b = b.parent;
		}
		return a;
	}

	// ---------------------------------------------------------------------
	// output
	// ---------------------------------------------------------------------

	private Tree toTree(Node node, TreeContext context) {
		boolean leaf = node.children.isEmpty();
		Tree tree = leaf ? context.createTree(TypeSet.type(node.type), content.substring(node.start, node.end)) : context.createTree(TypeSet.type(node.type));
		tree.setPos(Math.max(node.start, 0));
		tree.setLength(Math.max(node.end - node.start, 0));
		for(Node child : node.children) {
			tree.addChild(toTree(child, context));
		}
		return tree;
	}

	private void dump(Node node, int depth, StringBuilder sb) {
		sb.append(depth).append(' ').append(node.type).append(' ').append(node.start).append(' ').append(node.end);
		if(node.children.isEmpty()) {
			sb.append(' ');
			String label = content.substring(Math.max(node.start, 0), Math.max(node.end, 0));
			for(int i = 0; i < label.length(); i++) {
				char c = label.charAt(i);
				switch(c) {
					case '\n': sb.append("\\n"); break;
					case '\r': sb.append("\\r"); break;
					case '\t': sb.append("\\t"); break;
					case '\\': sb.append("\\\\"); break;
					default: sb.append(c);
				}
			}
		}
		sb.append('\n');
		for(Node child : node.children) {
			dump(child, depth + 1, sb);
		}
	}
}
