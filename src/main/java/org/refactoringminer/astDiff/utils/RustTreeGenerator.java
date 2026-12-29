package org.refactoringminer.astDiff.utils;

import static extension.base.lang.rust.SyntaxKind.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.tree.TypeSet;

import extension.base.lang.rust.RustParser;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.ast.RustAst;
import gr.uom.java.xmi.decomposition.RustMacroArguments;
import gr.uom.java.xmi.decomposition.RustMacroArm;

/**
 * Generates the AST diff tree of a Rust file from the tree of the rust-analyzer parser port, with the node types and the structure
 * of the tree-sitter-rust tree after the gumtree rules (rules.yml), i.e., the punctuation, fn and -> are removed,
 * the string literals, the scoped identifiers and the visibility modifiers are flattened, and the scoped identifiers are aliased to identifier.
 * The comments are placed like the extras of tree-sitter, i.e., in the smallest node containing the tokens before and after them.
 * The tree follows the tree-sitter-rust grammar where rust-analyzer and tree-sitter parse the same code,
 * and the rust-analyzer structure where tree-sitter misparses the code.
 * It deviates from tree-sitter-rust where the model has more structure: the arguments, blocks, arms and items that the model reads
 * in a macro call have their nodes instead of flat tokens, the semicolon of an expression statement is always within the statement,
 * a receiver with a type (self: Pin<&mut Self>) is a self_parameter, and a comment is a leaf without its newline.
 */
public class RustTreeGenerator {
	//the anonymous tokens removed by the gumtree rules
	private static final Set<String> IGNORED = Set.of(";", ".", ",", "(", ")", "{", "}", "[", "]", "::", ":", "fn", "->");
	private static final Set<String> FLATTENED = Set.of("string_literal", "scoped_identifier", "visibility_modifier", "line_comment", "block_comment");
	private static final Set<String> PRIMITIVE_TYPES = Set.of("u8", "i8", "u16", "i16", "u32", "i32", "u64", "i64", "u128", "i128",
			"isize", "usize", "f32", "f64", "bool", "str", "char");
	//the keywords of the token trees of tree-sitter-rust, the other words are identifiers
	private static final Set<String> TOKEN_TREE_KEYWORDS = Set.of("as", "async", "await", "break", "const", "continue", "default", "enum",
			"fn", "for", "gen", "if", "impl", "let", "loop", "match", "mod", "pub", "return", "static", "struct", "trait", "type", "union",
			"unsafe", "use", "where", "while");
	//the punctuation of the token trees of tree-sitter-rust, longest first
	private static final String[] TOKEN_TREE_PUNCTUATION = {"<<=", ">>=", "...", "..=", "&&", "||", "<<", ">>", "+=", "-=", "*=", "/=", "%=",
			"^=", "&=", "|=", "==", "!=", ">=", "<=", "..", "::", "->", "=>", "+", "-", "*", "/", "%", "^", "!", "&", "|", "=", ">", "<", "@",
			"_", ".", ",", ";", ":", "#", "?", "$", "'"};
	private static final Set<String> FRAGMENT_SPECIFIERS = Set.of("block", "expr", "expr_2021", "ident", "item", "lifetime", "literal", "meta",
			"pat", "pat_param", "path", "stmt", "tt", "ty", "vis");
	//a sequence of nodes without a parent node, whose nodes are added to the parent
	private static final String INLINE = "";
	//the modes of the token trees: the arguments of a macro call or an attribute, the body of a macro rule, and the pattern of a macro rule
	private static final int DELIMITED = 0;
	private static final int BODY = 1;
	private static final int PATTERN = 2;

	private final String content;

	private RustTreeGenerator(String content) {
		this.content = content;
	}

	public static TreeContext generate(String content) {
		return generate(content, content.isEmpty() ? null : RustParser.parse(content));
	}

	//the tree of the parse of the content, which the model reuses
	public static TreeContext generate(String content, RustParser.Parse parse) {
		TreeContext context = new TreeContext();
		if(content.isEmpty()) {
			Tree root = context.createTree(TypeSet.type("empty_root"));
			root.setPos(0);
			root.setLength(0);
			context.setRoot(root);
			return context;
		}
		RustTreeGenerator generator = new RustTreeGenerator(content);
		Node root = generator.sourceFile(parse.root);
		root.computeRange();
		generator.addComments(root, parse.root);
		root.computeRange();
		//the source file ends at the end of the file
		root.end = content.length();
		if(root.children.isEmpty()) {
			root.start = content.length();
		}
		context.setRoot(generator.toTree(root, context));
		return context;
	}

	private static class Node {
		private final String type;
		private int start = -1;
		private int end = -1;
		private Node parent;
		private final List<Node> children = new ArrayList<>();
		//a tree-sitter leaf, which has the source code as label
		private boolean leaf;
		//a node whose range is not the range of its children, i.e., a comment or a raw string literal
		private boolean fixed;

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

		private Node add(Node... nodes) {
			for(Node node : nodes) {
				add(node);
			}
			return this;
		}

		private Node addAll(List<Node> nodes) {
			for(Node node : nodes) {
				add(node);
			}
			return this;
		}

		private void computeRange() {
			if(leaf) {
				return;
			}
			int s = -1;
			int e = -1;
			for(Node child : children) {
				child.computeRange();
				if(child.start < 0) {
					continue;
				}
				if(s < 0) {
					s = child.start;
				}
				e = child.end;
			}
			if(!fixed) {
				start = s;
				end = e;
			}
		}

		@Override
		public String toString() {
			return type + "@" + start + ".." + end;
		}
	}

	private static Node inline(List<Node> nodes) {
		Node inline = new Node(INLINE);
		inline.children.addAll(nodes);
		return inline;
	}

	private static Node inline(Node... nodes) {
		Node inline = new Node(INLINE);
		for(Node node : nodes) {
			if(node != null) {
				inline.children.add(node);
			}
		}
		return inline;
	}

	private static Node leaf(String type, int start, int end) {
		Node node = new Node(type);
		node.start = start;
		node.end = end;
		node.leaf = true;
		return node;
	}

	private static Node fixed(Node node, int start, int end) {
		node.start = start;
		node.end = end;
		node.fixed = true;
		return node;
	}

	private static Node leaf(String type, RustSyntaxNode token) {
		return leaf(type, token.start(), token.end());
	}

	private String text(RustSyntaxNode node) {
		return content.substring(node.start(), node.end());
	}

	//an anonymous token of tree-sitter, whose type is its text
	private Node anonymous(RustSyntaxNode token) {
		return leaf(text(token), token);
	}

	//the children of a node without the whitespace, the comments and the doc comments
	private static List<RustSyntaxNode> children(RustSyntaxNode node) {
		List<RustSyntaxNode> list = new ArrayList<>(node.children().size());
		for(RustSyntaxNode child : node.children()) {
			SyntaxKind kind = child.kind();
			if(kind != WHITESPACE && kind != COMMENT && kind != DOC_COMMENT && kind != NEWLINE && kind != INNER_DOC_COMMENT && kind != OUTER_DOC_COMMENT) {
				list.add(child);
			}
		}
		return list;
	}

	private static RustSyntaxNode child(RustSyntaxNode node, SyntaxKind kind) {
		for(RustSyntaxNode child : node.children()) {
			if(child.kind() == kind) {
				return child;
			}
		}
		return null;
	}

	private static boolean has(RustSyntaxNode node, SyntaxKind kind) {
		return child(node, kind) != null;
	}

	//the first token of a node, i.e., the token of a NAME or a NAME_REF
	private static RustSyntaxNode firstToken(RustSyntaxNode node) {
		if(node.isToken()) {
			return node;
		}
		for(RustSyntaxNode child : children(node)) {
			RustSyntaxNode token = firstToken(child);
			if(token != null) {
				return token;
			}
		}
		return null;
	}

	private Node sourceFile(RustSyntaxNode file) {
		Node root = new Node("source_file");
		for(RustSyntaxNode child : children(file)) {
			if(child.kind() == SHEBANG) {
				//the shebang of tree-sitter includes the newline
				int end = child.end();
				if(content.startsWith("\r\n", end)) {
					end += 2;
				}
				else if(content.startsWith("\n", end)) {
					end++;
				}
				root.add(leaf("shebang", child.start(), end));
			}
			else if(child.kind() == FRONTMATTER) {
				root.add(leaf("frontmatter", child));
			}
			else {
				root.add(item(child));
			}
		}
		return root;
	}

	//the attributes of an item, a statement, a field, a variant, a parameter or an expression, which are siblings in tree-sitter
	private Node attributes(RustSyntaxNode node) {
		List<Node> attributes = new ArrayList<>();
		for(RustSyntaxNode child : node.children()) {
			if(child.kind() == ATTR) {
				attributes.add(attribute(child));
			}
		}
		return inline(attributes);
	}

	//an item or a statement; the semicolon after a macro call or a block is a part of its statement, while it is an empty statement of tree-sitter
	//in a declaration list and after a block, i.e., after assert_value!(Foo: Send); and unsafe { free(p) };
	private Node item(RustSyntaxNode node) {
		switch(node.kind()) {
		case FN: return inline(attributes(node), function(node));
		case STRUCT: return inline(attributes(node), struct(node, "struct_item"));
		case UNION: return inline(attributes(node), struct(node, "union_item"));
		case ENUM: return inline(attributes(node), enumItem(node));
		case TRAIT: return inline(attributes(node), trait(node));
		case IMPL: return inline(attributes(node), impl(node));
		case TYPE_ALIAS: return inline(attributes(node), typeAlias(node));
		case CONST: return inline(attributes(node), constItem(node, "const_item"));
		case STATIC: return inline(attributes(node), constItem(node, "static_item"));
		case MODULE: return inline(attributes(node), module(node));
		case USE: return inline(attributes(node), use(node));
		case EXTERN_CRATE: return inline(attributes(node), externCrate(node));
		case EXTERN_BLOCK: return inline(attributes(node), externBlock(node));
		case MACRO_RULES: return inline(attributes(node), macroRules(node));
		case MACRO_CALL: {
			RustSyntaxNode semicolon = child(node, SEMICOLON);
			Node macro = macroCall(node, true);
			if(semicolon == null) {
				return inline(attributes(node), macro);
			}
			return inline(attributes(node), new Node("expression_statement").add(macro, anonymous(semicolon)));
		}
		case ATTR: return attribute(node);
		case LET_STMT: return inline(attributes(node), let(node));
		case EXPR_STMT: return expressionStatement(node);
		case SEMICOLON: return new Node("empty_statement").add(anonymous(node));
		default: return generic(node);
		}
	}

	private Node expressionStatement(RustSyntaxNode node) {
		RustSyntaxNode semicolon = child(node, SEMICOLON);
		RustSyntaxNode expression = null;
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() != ATTR && child.kind() != SEMICOLON) {
				expression = child;
			}
		}
		if(expression == null) {
			return generic(node);
		}
		Node attributes = inline(attributes(node), attributes(expression));
		Node converted = expressionWithoutAttributes(expression);
		SyntaxKind kind = expression.kind();
		if(kind == MACRO_EXPR && semicolon == null) {
			RustSyntaxNode tokenTree = child(child(expression, MACRO_CALL), TOKEN_TREE);
			if(tokenTree != null && firstToken(tokenTree).kind() == L_CURLY) {
				return inline(attributes, converted);
			}
		}
		return inline(attributes, new Node("expression_statement").add(converted, semicolon == null ? null : anonymous(semicolon)));
	}

	private static boolean isBlockLike(RustSyntaxNode expression) {
		switch(expression.kind()) {
		case BLOCK_EXPR:
		case IF_EXPR:
		case MATCH_EXPR:
		case WHILE_EXPR:
		case LOOP_EXPR:
		case FOR_EXPR:
			return true;
		default:
			return false;
		}
	}

	//a node without a tree-sitter counterpart, with the kind of rust-analyzer as type
	private Node generic(RustSyntaxNode node) {
		if(node.isToken()) {
			return token(node);
		}
		Node result = new Node(node.kind() == ERROR ? "ERROR" : node.kind().name().toLowerCase());
		for(RustSyntaxNode child : children(node)) {
			result.add(any(child));
		}
		return result;
	}

	//a node in any position
	private Node any(RustSyntaxNode node) {
		if(node.isToken()) {
			return token(node);
		}
		switch(node.kind()) {
		case PATH: return expressionPath(node, false);
		case NAME: case NAME_REF: return name(node, "identifier");
		case LIFETIME: return lifetime(node, "lifetime");
		case ATTR: return attribute(node);
		case VISIBILITY: return visibility(node);
		case GENERIC_PARAM_LIST: return typeParameters(node);
		case GENERIC_ARG_LIST: return genericArguments(node);
		case WHERE_CLAUSE: return whereClause(node);
		case PARAM_LIST: return parameters(node);
		case RET_TYPE: return inline(anonymous(child(node, THIN_ARROW)), type(lastChild(node)));
		case TOKEN_TREE: return tokenTree(node, DELIMITED);
		case TYPE_BOUND_LIST: return inline(bounds(node));
		case STMT_LIST: return block(node, null);
		case MATCH_ARM: return matchArm(node);
		case RECORD_FIELD_LIST: case TUPLE_FIELD_LIST: return fieldList(node);
		case VARIANT_LIST: return variantList(node);
		case USE_TREE: return useTree(node);
		case ABI: return externModifier(node);
		default:
			break;
		}
		if(isType(node.kind())) {
			return type(node);
		}
		if(isPattern(node.kind())) {
			return pattern(node, false);
		}
		if(isItem(node.kind()) || node.kind() == LET_STMT || node.kind() == EXPR_STMT) {
			return item(node);
		}
		return expression(node);
	}

	private static RustSyntaxNode lastChild(RustSyntaxNode node) {
		List<RustSyntaxNode> children = children(node);
		return children.isEmpty() ? null : children.get(children.size() - 1);
	}

	private static boolean isItem(SyntaxKind kind) {
		switch(kind) {
		case FN: case STRUCT: case UNION: case ENUM: case TRAIT: case IMPL: case TYPE_ALIAS: case CONST: case STATIC: case MODULE:
		case USE: case EXTERN_CRATE: case EXTERN_BLOCK: case MACRO_RULES: case MACRO_CALL: case MACRO_DEF:
			return true;
		default:
			return false;
		}
	}

	private static boolean isType(SyntaxKind kind) {
		switch(kind) {
		case PATH_TYPE: case REF_TYPE: case PTR_TYPE: case ARRAY_TYPE: case SLICE_TYPE: case TUPLE_TYPE: case PAREN_TYPE: case NEVER_TYPE:
		case INFER_TYPE: case FN_PTR_TYPE: case FOR_TYPE: case IMPL_TRAIT_TYPE: case DYN_TRAIT_TYPE: case MACRO_TYPE:
			return true;
		default:
			return false;
		}
	}

	private static boolean isPattern(SyntaxKind kind) {
		switch(kind) {
		case IDENT_PAT: case WILDCARD_PAT: case REST_PAT: case LITERAL_PAT: case RANGE_PAT: case OR_PAT: case TUPLE_PAT: case PAREN_PAT:
		case SLICE_PAT: case TUPLE_STRUCT_PAT: case RECORD_PAT: case REF_PAT: case PATH_PAT: case MACRO_PAT: case CONST_BLOCK_PAT: case BOX_PAT:
		case DEREF_PAT:
			return true;
		default:
			return false;
		}
	}

	//a token in the position of a node
	private Node token(RustSyntaxNode token) {
		switch(token.kind()) {
		case IDENT: return leaf("identifier", token);
		case INT_NUMBER: case FLOAT_NUMBER: case STRING: case BYTE_STRING: case C_STRING: case CHAR: case BYTE: case TRUE_KW: case FALSE_KW:
			return literal(token);
		case LIFETIME_IDENT: return lifetimeToken(token, "lifetime");
		case SELF_KW: return leaf("self", token);
		case SUPER_KW: return leaf("super", token);
		case CRATE_KW: return leaf("crate", token);
		case MUT_KW: return leaf("mutable_specifier", token);
		default: return anonymous(token);
		}
	}

	private Node literal(RustSyntaxNode token) {
		String text = text(token);
		switch(token.kind()) {
		case INT_NUMBER: return leaf("integer_literal", token);
		case FLOAT_NUMBER: return leaf("float_literal", token);
		case CHAR: case BYTE: return leaf("char_literal", token);
		case TRUE_KW: case FALSE_KW: return new Node("boolean_literal").add(anonymous(token));
		default: {
			int quote = text.indexOf('"');
			if(quote > 0 && text.charAt(quote - 1) == '#' || quote > 0 && text.charAt(quote - 1) == 'r') {
				int hashes = 0;
				for(int i = quote - 1; i >= 0 && text.charAt(i) == '#'; i--) {
					hashes++;
				}
				int contentStart = quote + 1;
				int contentEnd = Math.max(contentStart, text.length() - 1 - hashes);
				//the content of tree-sitter starts after the whitespace after the quote
				while(contentStart < contentEnd && Character.isWhitespace(text.charAt(contentStart))) {
					contentStart++;
				}
				Node raw = new Node("raw_string_literal").add(leaf("string_content", token.start() + contentStart, token.start() + contentEnd));
				return fixed(raw, token.start(), token.end());
			}
			return leaf("string_literal", token);
		}
		}
	}

	//a name or a name reference, with the type of tree-sitter
	private Node name(RustSyntaxNode node, String type) {
		RustSyntaxNode token = firstToken(node);
		if(token == null) {
			return null;
		}
		switch(token.kind()) {
		case SELF_KW: return leaf("self", token);
		case SUPER_KW: return leaf("super", token);
		case CRATE_KW: return leaf("crate", token);
		case INT_NUMBER: return leaf("integer_literal", token);
		default: return leaf(type, token);
		}
	}

	//a lifetime or a label: ' and an identifier
	private Node lifetime(RustSyntaxNode node, String type) {
		RustSyntaxNode token = firstToken(node);
		return token == null ? null : lifetimeToken(token, type);
	}

	private Node lifetimeToken(RustSyntaxNode token, String type) {
		return new Node(type).add(leaf("'", token.start(), token.start() + 1), leaf("identifier", token.start() + 1, token.end()));
	}

	// attributes

	private Node attribute(RustSyntaxNode node) {
		Node result = new Node(has(node, BANG) ? "inner_attribute_item" : "attribute_item");
		for(RustSyntaxNode child : children(node)) {
			if(child.isToken()) {
				result.add(anonymous(child));
			}
			else {
				result.add(meta(child));
			}
		}
		return result;
	}

	private Node meta(RustSyntaxNode node) {
		Node attribute = new Node("attribute");
		switch(node.kind()) {
		case PATH_META:
			return attribute.add(expressionPath(child(node, PATH), false));
		case KEY_VALUE_META:
			for(RustSyntaxNode child : children(node)) {
				attribute.add(child.kind() == PATH ? expressionPath(child, false) : child.isToken() && child.kind() == EQ ? anonymous(child) : any(child));
			}
			return attribute;
		case TOKEN_TREE_META:
			return attribute.add(expressionPath(child(node, PATH), false), tokenTree(child(node, TOKEN_TREE), DELIMITED));
		default: {
			//cfg and cfg_attr, which rust-analyzer parses: the path and a token tree of the tokens after it
			List<RustSyntaxNode> tokens = new ArrayList<>();
			tokens(node, tokens);
			if(tokens.isEmpty()) {
				return attribute;
			}
			attribute.add(leaf("identifier", tokens.get(0)));
			if(tokens.size() > 1 && tokens.get(1).kind().isLeftDelimiter()) {
				int[] index = {1};
				attribute.add(tokenTree(tokens, index, DELIMITED, "token_tree"));
				for(int i = index[0]; i < tokens.size(); i++) {
					attribute.add(tokenTreeToken(tokens, new int[] {i}, DELIMITED));
				}
			}
			else {
				for(int i = 1; i < tokens.size(); i++) {
					attribute.add(anonymous(tokens.get(i)));
				}
			}
			return attribute;
		}
		}
	}

	//the tokens of a node, without the trivia
	private static void tokens(RustSyntaxNode node, List<RustSyntaxNode> tokens) {
		if(node.isToken()) {
			if(!node.kind().isTrivia() && node.kind() != INNER_DOC_COMMENT && node.kind() != OUTER_DOC_COMMENT) {
				tokens.add(node);
			}
			return;
		}
		for(RustSyntaxNode child : node.children()) {
			tokens(child, tokens);
		}
	}

	private Node visibility(RustSyntaxNode node) {
		Node result = new Node("visibility_modifier");
		List<RustSyntaxNode> tokens = new ArrayList<>();
		tokens(node, tokens);
		for(RustSyntaxNode token : tokens) {
			result.add(token(token));
		}
		return result;
	}

	// token trees

	private Node tokenTree(RustSyntaxNode node, int mode) {
		List<RustSyntaxNode> tokens = new ArrayList<>();
		tokens(node, tokens);
		return tokenTree(tokens, new int[] {0}, mode, mode == PATTERN ? "token_tree_pattern" : "token_tree");
	}

	//the token tree starting with the delimiter at index[0], which ends after the closing delimiter
	private Node tokenTree(List<RustSyntaxNode> tokens, int[] index, int mode, String type) {
		return tokenTree(tokens, index, mode, type, new TreeMap<>());
	}

	private Node tokenTree(List<RustSyntaxNode> tokens, int[] index, int mode, String type, TreeMap<Integer, Node> parsed) {
		Node tree = new Node(type);
		tree.add(anonymous(tokens.get(index[0])));
		index[0]++;
		while(index[0] < tokens.size()) {
			RustSyntaxNode token = tokens.get(index[0]);
			if(token.kind().isRightDelimiter()) {
				tree.add(anonymous(token));
				index[0]++;
				return tree;
			}
			tree.add(parsedOrToken(tokens, index, mode, parsed));
		}
		return tree;
	}

	//the parsed node starting at the token at index[0], in the place of all its tokens, or the node of the token
	private Node parsedOrToken(List<RustSyntaxNode> tokens, int[] index, int mode, TreeMap<Integer, Node> parsed) {
		Node node = parsed.get(tokens.get(index[0]).start());
		if(node == null) {
			return tokenTreeToken(tokens, index, mode);
		}
		node.computeRange();
		while(index[0] < tokens.size() && tokens.get(index[0]).start() < node.end) {
			index[0]++;
		}
		return node;
	}

	//the node of the token at index[0] of a token tree, which may consume several tokens
	private Node tokenTreeToken(List<RustSyntaxNode> tokens, int[] index, int mode) {
		RustSyntaxNode token = tokens.get(index[0]);
		SyntaxKind kind = token.kind();
		if(kind.isLeftDelimiter()) {
			return tokenTree(tokens, index, mode, mode == PATTERN ? "token_tree_pattern" : "token_tree");
		}
		if(kind == DOLLAR && mode != DELIMITED && index[0] + 1 < tokens.size()) {
			RustSyntaxNode next = tokens.get(index[0] + 1);
			if(next.start() == token.end() && isWord(next)) {
				Node metavariable = leaf("metavariable", token.start(), next.end());
				index[0] += 2;
				if(mode == PATTERN && index[0] + 1 < tokens.size() && tokens.get(index[0]).kind() == COLON && isWord(tokens.get(index[0] + 1))
						&& FRAGMENT_SPECIFIERS.contains(text(tokens.get(index[0] + 1)))) {
					Node binding = new Node("token_binding_pattern").add(metavariable, anonymous(tokens.get(index[0])),
							new Node("fragment_specifier").add(anonymous(tokens.get(index[0] + 1))));
					index[0] += 2;
					return binding;
				}
				return metavariable;
			}
			if(next.kind() == L_PAREN) {
				Node repetition = new Node(mode == PATTERN ? "token_repetition_pattern" : "token_repetition").add(anonymous(token));
				index[0]++;
				Node group = tokenTree(tokens, index, mode, INLINE);
				repetition.add(group);
				//the separator is a hidden token of tree-sitter
				int separatorEnd = index[0];
				while(separatorEnd < tokens.size() && separatorEnd - index[0] < 3 && !isRepetitionOperator(tokens.get(separatorEnd))
						&& !tokens.get(separatorEnd).kind().isDelimiter()) {
					separatorEnd++;
				}
				if(separatorEnd > index[0] && separatorEnd < tokens.size() && isRepetitionOperator(tokens.get(separatorEnd))) {
					index[0] = separatorEnd;
				}
				if(index[0] < tokens.size() && isRepetitionOperator(tokens.get(index[0]))) {
					repetition.add(anonymous(tokens.get(index[0])));
					index[0]++;
				}
				return repetition;
			}
		}
		index[0]++;
		switch(kind) {
		case LIFETIME_IDENT: {
			//the name of a lifetime is a keyword or an identifier, as in the other tokens
			String name = content.substring(token.start() + 1, token.end());
			return inline(leaf("'", token.start(), token.start() + 1), leaf(wordType(name), token.start() + 1, token.end()));
		}
		case INT_NUMBER: case FLOAT_NUMBER: case STRING: case BYTE_STRING: case C_STRING: case CHAR: case BYTE: case TRUE_KW: case FALSE_KW:
			return literal(token);
		case SELF_KW: return leaf("self", token);
		case SUPER_KW: return leaf("super", token);
		case CRATE_KW: return leaf("crate", token);
		case MUT_KW: return leaf("mutable_specifier", token);
		default:
			break;
		}
		if(isWord(token)) {
			return leaf(wordType(text(token)), token);
		}
		//the adjacent punctuation, split like the tokens of tree-sitter
		int start = token.start();
		int end = token.end();
		while(index[0] < tokens.size() && tokens.get(index[0]).start() == end && isPunctuation(tokens.get(index[0]))
				&& !(mode != DELIMITED && tokens.get(index[0]).kind() == DOLLAR)) {
			end = tokens.get(index[0]).end();
			index[0]++;
		}
		List<Node> punctuation = new ArrayList<>();
		int position = start;
		while(position < end) {
			String matched = null;
			for(String candidate : TOKEN_TREE_PUNCTUATION) {
				if(content.startsWith(candidate, position) && position + candidate.length() <= end) {
					matched = candidate;
					break;
				}
			}
			int length = matched == null ? 1 : matched.length();
			punctuation.add(leaf(content.substring(position, position + length), position, position + length));
			position += length;
		}
		return inline(punctuation);
	}

	//the type of a word in a token tree: a keyword, a primitive type or an identifier
	private static String wordType(String word) {
		if(TOKEN_TREE_KEYWORDS.contains(word) || word.equals("_")) {
			return word;
		}
		switch(word) {
		case "self": case "super": case "crate": return word;
		case "mut": return "mutable_specifier";
		default: return PRIMITIVE_TYPES.contains(word) ? "primitive_type" : "identifier";
		}
	}

	private boolean isWord(RustSyntaxNode token) {
		if(token.kind() == IDENT) {
			return true;
		}
		String text = token.kind().text();
		return text != null && !text.isEmpty() && Character.isLetter(text.charAt(0)) || text != null && text.equals("Self");
	}

	private static boolean isPunctuation(RustSyntaxNode token) {
		SyntaxKind kind = token.kind();
		return kind.text() != null && !kind.isDelimiter() && !Character.isLetter(kind.text().charAt(0));
	}

	private boolean isRepetitionOperator(RustSyntaxNode token) {
		return token.kind() == PLUS || token.kind() == STAR || token.kind() == QUESTION;
	}

	private Node macroCall(RustSyntaxNode node) {
		return macroCall(node, false);
	}

	//the token tree of a macro call, with the nodes of the parts that the model parses in the place of their tokens (D7): the items of a call outside the bodies, i.e.,
	//mod async_fd; of cfg_net_unix! { mod async_fd; }, the arms of tokio::select! { … } and the arguments of assert_eq!(a, b.len()); a block that is the only argument
	//has the braces of the call
	private Node macroTokenTree(RustSyntaxNode call, RustSyntaxNode tokenTree, boolean item) {
		List<RustSyntaxNode> items = item ? RustMacroArguments.itemNodes(RustAst.cast(call, RustAst.MacroCall.class), content) : List.of();
		TreeMap<Integer, Node> parsed = new TreeMap<>();
		for(RustSyntaxNode node : items) {
			parsed.put(firstToken(node).start(), item(node));
		}
		List<RustMacroArm> arms = items.isEmpty() ? RustMacroArm.of(call, content) : List.of();
		for(RustMacroArm arm : arms) {
			parsed.put(arm.start().start(), macroArm(tokenTree, arm));
		}
		RustMacroArguments arguments = items.isEmpty() && arms.isEmpty() ? RustMacroArguments.of(call, content) : null;
		if(arguments != null) {
			if(arguments.open() == null) {
				return expression(arguments.arguments().get(0));
			}
			for(RustSyntaxNode argument : arguments.arguments()) {
				if(argument.kind() != TOKEN_TREE) {
					parsed.put(firstToken(argument).start(), any(argument));
				}
			}
			if(arguments.repeat() != null) {
				parsed.put(firstToken(arguments.repeat()).start(), expression(arguments.repeat()));
			}
			if(arguments.guard() != null) {
				for(RustSyntaxNode part : children(arguments.guard())) {
					parsed.put(firstToken(part).start(), part.isToken() ? anonymous(part) : condition(part));
				}
			}
		}
		List<RustSyntaxNode> tokens = new ArrayList<>();
		tokens(tokenTree, tokens);
		return tokenTree(tokens, new int[] {0}, DELIMITED, "token_tree", parsed);
	}

	//an arm of a macro call as an arm of a match, i.e., Some(event) = queue.next(), if ready => { … }
	private Node macroArm(RustSyntaxNode tokenTree, RustMacroArm macroArm) {
		TreeMap<Integer, Node> parsed = new TreeMap<>();
		for(RustSyntaxNode condition : macroArm.conditions()) {
			parsed.put(firstToken(condition).start(), any(condition));
		}
		List<RustSyntaxNode> tokens = new ArrayList<>();
		tokens(tokenTree, tokens);
		tokens.removeIf(token -> token.start() < macroArm.start().start() || token.start() >= macroArm.body().start());
		Node pattern = new Node("match_pattern");
		int[] index = {0};
		while(index[0] < tokens.size() - 2) {
			pattern.add(parsedOrToken(tokens, index, DELIMITED, parsed));
		}
		return new Node("match_arm").add(pattern, tokenTreeToken(tokens, index, DELIMITED), any(macroArm.body()));
	}

	private Node macroCall(RustSyntaxNode node, boolean item) {
		Node macro = new Node("macro_invocation");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case PATH: macro.add(expressionPath(child, false)); break;
			case BANG: macro.add(anonymous(child)); break;
			case TOKEN_TREE: macro.add(macroTokenTree(node, child, item)); break;
			default: break;
			}
		}
		return macro;
	}

	private Node macroRules(RustSyntaxNode node) {
		Node definition = new Node("macro_definition");
		RustSyntaxNode keyword = child(node, MACRO_RULES_KW);
		RustSyntaxNode bang = child(node, BANG);
		if(keyword != null && bang != null) {
			definition.add(leaf("macro_rules!", keyword.start(), bang.end()));
		}
		definition.add(name(child(node, NAME), "identifier"));
		RustSyntaxNode body = child(node, TOKEN_TREE);
		if(body == null) {
			return definition;
		}
		List<RustSyntaxNode> tokens = new ArrayList<>();
		tokens(body, tokens);
		int[] index = {0};
		definition.add(anonymous(tokens.get(0)));
		index[0]++;
		while(index[0] < tokens.size()) {
			RustSyntaxNode token = tokens.get(index[0]);
			if(token.kind().isRightDelimiter() && index[0] == tokens.size() - 1) {
				definition.add(anonymous(token));
				index[0]++;
				break;
			}
			//a rule: a token tree pattern, =>, a token tree
			if(token.kind().isLeftDelimiter() && index[0] + 3 < tokens.size() && tokens.get(index[0]).kind().isLeftDelimiter()) {
				Node rule = new Node("macro_rule");
				rule.add(tokenTree(tokens, index, PATTERN, "token_tree_pattern"));
				if(index[0] + 2 < tokens.size() && tokens.get(index[0]).kind() == EQ && tokens.get(index[0] + 1).kind() == R_ANGLE) {
					rule.add(leaf("=>", tokens.get(index[0]).start(), tokens.get(index[0] + 1).end()));
					index[0] += 2;
					if(tokens.get(index[0]).kind().isLeftDelimiter()) {
						rule.add(tokenTree(tokens, index, BODY, "token_tree"));
					}
				}
				definition.add(rule);
				continue;
			}
			definition.add(tokenTreeToken(tokens, index, BODY));
		}
		//the semicolon after a macro definition with parentheses or brackets
		RustSyntaxNode semicolon = child(node, SEMICOLON);
		if(semicolon != null) {
			definition.add(anonymous(semicolon));
		}
		return definition;
	}

	// paths

	//the segments of a path, each with the :: before it
	private static List<RustSyntaxNode> segments(RustSyntaxNode path) {
		List<RustSyntaxNode> segments = new ArrayList<>();
		RustSyntaxNode current = path;
		while(current != null) {
			RustSyntaxNode segment = child(current, PATH_SEGMENT);
			if(segment != null) {
				segments.add(segment);
			}
			current = child(current, PATH);
		}
		Collections.reverse(segments);
		return segments;
	}

	private static RustSyntaxNode prefix(RustSyntaxNode path) {
		return child(path, PATH);
	}

	//a path in an expression, a pattern, a macro call, an attribute or a use declaration:
	//an identifier, a scoped identifier or, with type arguments, a generic function
	private Node expressionPath(RustSyntaxNode path, boolean asPrefix) {
		if(path == null) {
			return null;
		}
		RustSyntaxNode segment = child(path, PATH_SEGMENT);
		RustSyntaxNode prefix = prefix(path);
		if(segment == null) {
			return generic(path);
		}
		RustSyntaxNode anchor = child(segment, TYPE_ANCHOR);
		if(anchor != null) {
			return bracketedType(anchor);
		}
		RustSyntaxNode arguments = child(segment, GENERIC_ARG_LIST);
		Node name;
		RustSyntaxNode leadingColons = child(segment, COLON2);
		if(prefix != null || leadingColons != null) {
			name = new Node("scoped_identifier");
			if(prefix != null) {
				name.add(expressionPath(prefix, true));
			}
			RustSyntaxNode colons = prefix != null ? child(path, COLON2) : leadingColons;
			if(colons != null) {
				name.add(anonymous(colons));
			}
			name.add(name(child(segment, NAME_REF), "identifier"));
		}
		else {
			name = name(child(segment, NAME_REF), "identifier");
		}
		if(arguments != null) {
			if(asPrefix) {
				//a generic type with turbofish, i.e., Vec::<u8>::new
				Node type = name.type.equals("identifier") ? retype(name, "type_identifier") : name;
				return new Node("generic_type").add(type, genericArguments(arguments));
			}
			return new Node("generic_function").add(name, genericArguments(arguments));
		}
		return name;
	}

	private static Node retype(Node node, String type) {
		Node result = new Node(type);
		result.start = node.start;
		result.end = node.end;
		result.leaf = node.leaf;
		for(Node child : node.children) {
			result.add(child);
		}
		return result;
	}

	//<T> or <T as Trait>
	private Node bracketedType(RustSyntaxNode anchor) {
		Node bracketed = new Node("bracketed_type");
		RustSyntaxNode as = child(anchor, AS_KW);
		List<RustSyntaxNode> types = new ArrayList<>();
		for(RustSyntaxNode child : children(anchor)) {
			if(!child.isToken()) {
				types.add(child);
			}
		}
		bracketed.add(anonymous(child(anchor, L_ANGLE)));
		if(as != null && types.size() == 2) {
			bracketed.add(new Node("qualified_type").add(type(types.get(0)), anonymous(as), type(types.get(1))));
		}
		else {
			for(RustSyntaxNode type : types) {
				bracketed.add(type(type));
			}
		}
		RustSyntaxNode close = child(anchor, R_ANGLE);
		if(close != null) {
			bracketed.add(anonymous(close));
		}
		return bracketed;
	}

	//a path in a type: a type identifier, a primitive type, a scoped type identifier, a generic type or a function type
	private Node typePath(RustSyntaxNode path) {
		RustSyntaxNode segment = child(path, PATH_SEGMENT);
		RustSyntaxNode prefix = prefix(path);
		if(segment == null) {
			return generic(path);
		}
		RustSyntaxNode anchor = child(segment, TYPE_ANCHOR);
		if(anchor != null) {
			return bracketedType(anchor);
		}
		RustSyntaxNode arguments = child(segment, GENERIC_ARG_LIST);
		RustSyntaxNode parenthesized = child(segment, PARENTHESIZED_ARG_LIST);
		RustSyntaxNode nameRef = child(segment, NAME_REF);
		RustSyntaxNode leadingColons = child(segment, COLON2);
		Node name;
		if(prefix != null || leadingColons != null) {
			name = new Node("scoped_type_identifier");
			if(prefix != null) {
				name.add(typePathPrefix(prefix));
			}
			RustSyntaxNode colons = prefix != null ? child(path, COLON2) : leadingColons;
			if(colons != null) {
				name.add(anonymous(colons));
			}
			name.add(name(nameRef, "type_identifier"));
		}
		else {
			RustSyntaxNode token = firstToken(nameRef);
			if(token != null && arguments == null && parenthesized == null && PRIMITIVE_TYPES.contains(text(token))) {
				name = leaf("primitive_type", token);
			}
			else {
				name = name(nameRef, "type_identifier");
			}
		}
		if(arguments != null) {
			return new Node("generic_type").add(name, genericArguments(arguments));
		}
		if(parenthesized != null) {
			Node function = new Node("function_type").add(name, parenthesizedArguments(parenthesized));
			RustSyntaxNode returnType = child(segment, RET_TYPE);
			if(returnType != null) {
				function.add(any(returnType));
			}
			return function;
		}
		return name;
	}

	//the path before the last segment of a type path
	private Node typePathPrefix(RustSyntaxNode path) {
		RustSyntaxNode segment = child(path, PATH_SEGMENT);
		if(segment != null && child(segment, GENERIC_ARG_LIST) != null && !has(child(segment, GENERIC_ARG_LIST), COLON2)) {
			return typePath(path);
		}
		return expressionPath(path, true);
	}

	private Node parenthesizedArguments(RustSyntaxNode node) {
		Node parameters = new Node("parameters");
		for(RustSyntaxNode child : children(node)) {
			if(child.isToken()) {
				parameters.add(anonymous(child));
			}
			else if(child.kind() == TYPE_ARG) {
				parameters.add(type(lastChild(child)));
			}
			else {
				parameters.add(any(child));
			}
		}
		return parameters;
	}

	//the path of a struct expression or a struct pattern
	private Node structPath(RustSyntaxNode path) {
		RustSyntaxNode segment = child(path, PATH_SEGMENT);
		if(segment != null && child(segment, GENERIC_ARG_LIST) != null && has(child(segment, GENERIC_ARG_LIST), COLON2)) {
			RustSyntaxNode prefix = prefix(path);
			Node name;
			if(prefix != null) {
				name = new Node("scoped_identifier").add(expressionPath(prefix, true), anonymous(child(path, COLON2)), name(child(segment, NAME_REF), "identifier"));
			}
			else {
				name = name(child(segment, NAME_REF), "type_identifier");
			}
			return new Node("generic_type_with_turbofish").add(name, genericArguments(child(segment, GENERIC_ARG_LIST)));
		}
		return typePath(path);
	}

	// generics

	//:: and the type arguments
	private Node genericArguments(RustSyntaxNode node) {
		Node arguments = new Node("type_arguments");
		Node colons = null;
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == COLON2) {
				colons = anonymous(child);
			}
			else if(child.isToken()) {
				arguments.add(anonymous(child));
			}
			else {
				arguments.add(genericArgument(child));
			}
		}
		return inline(colons, arguments);
	}

	private Node genericArgument(RustSyntaxNode node) {
		switch(node.kind()) {
		case TYPE_ARG: return type(lastChild(node));
		case LIFETIME_ARG: return lifetime(node, "lifetime");
		case CONST_ARG: return expression(lastChild(node));
		case ASSOC_TYPE_ARG: {
			RustSyntaxNode eq = child(node, EQ);
			RustSyntaxNode nameRef = child(node, NAME_REF);
			RustSyntaxNode arguments = child(node, GENERIC_ARG_LIST);
			if(eq != null) {
				Node binding = new Node("type_binding").add(name(nameRef, "type_identifier"));
				if(arguments != null) {
					binding.add(genericArguments(arguments));
				}
				binding.add(anonymous(eq));
				RustSyntaxNode value = lastChild(node);
				binding.add(value.kind() == CONST_ARG ? expression(lastChild(value)) : type(value));
				return binding;
			}
			Node name = name(nameRef, "type_identifier");
			if(arguments != null) {
				name = new Node("generic_type").add(name, genericArguments(arguments));
			}
			RustSyntaxNode parameters = child(node, PARAM_LIST);
			RustSyntaxNode parenthesized = child(node, PARENTHESIZED_ARG_LIST);
			if(parameters != null || parenthesized != null) {
				name = new Node("function_type").add(name, parameters != null ? parameters(parameters) : parenthesizedArguments(parenthesized));
				RustSyntaxNode returnType = child(node, RET_TYPE);
				if(returnType != null) {
					name.add(any(returnType));
				}
			}
			RustSyntaxNode colon = child(node, COLON);
			RustSyntaxNode bounds = child(node, TYPE_BOUND_LIST);
			if(colon != null) {
				return inline(name, traitBounds(colon, bounds));
			}
			return name;
		}
		default: return any(node);
		}
	}

	private Node typeParameters(RustSyntaxNode node) {
		Node parameters = new Node("type_parameters");
		for(RustSyntaxNode child : children(node)) {
			if(child.isToken()) {
				parameters.add(anonymous(child));
				continue;
			}
			parameters.add(attributes(child));
			switch(child.kind()) {
			case TYPE_PARAM: {
				Node parameter = new Node("type_parameter");
				for(RustSyntaxNode part : children(child)) {
					switch(part.kind()) {
					case NAME: parameter.add(name(part, "type_identifier")); break;
					case COLON: parameter.add(traitBounds(part, child(child, TYPE_BOUND_LIST))); break;
					case TYPE_BOUND_LIST: case ATTR: break;
					case EQ: parameter.add(anonymous(part)); break;
					default: parameter.add(type(part)); break;
					}
				}
				parameters.add(parameter);
				break;
			}
			case LIFETIME_PARAM: {
				Node parameter = new Node("lifetime_parameter");
				for(RustSyntaxNode part : children(child)) {
					switch(part.kind()) {
					case LIFETIME: parameter.add(lifetime(part, "lifetime")); break;
					case COLON: parameter.add(traitBounds(part, child(child, TYPE_BOUND_LIST))); break;
					default: break;
					}
				}
				parameters.add(parameter);
				break;
			}
			case CONST_PARAM: {
				Node parameter = new Node("const_parameter");
				for(RustSyntaxNode part : children(child)) {
					switch(part.kind()) {
					case NAME: parameter.add(name(part, "identifier")); break;
					case ATTR: break;
					case CONST_ARG: {
						RustSyntaxNode value = lastChild(part);
						RustSyntaxNode literal = value.kind() == PREFIX_EXPR ? child(value, LITERAL) : null;
						if(literal != null && has(value, MINUS)) {
							parameter.add(new Node("negative_literal").add(anonymous(child(value, MINUS)), literal(lastChild(literal))));
						}
						else {
							parameter.add(expression(value));
						}
						break;
					}
					default: parameter.add(part.isToken() ? anonymous(part) : any(part)); break;
					}
				}
				parameters.add(parameter);
				break;
			}
			default:
				parameters.add(any(child));
			}
		}
		return parameters;
	}

	//: and the bounds
	private Node traitBounds(RustSyntaxNode colon, RustSyntaxNode bounds) {
		Node traitBounds = new Node("trait_bounds").add(anonymous(colon));
		if(bounds != null) {
			traitBounds.addAll(bounds(bounds));
		}
		return traitBounds;
	}

	//the bounds of a type bound list, with the + between them
	private List<Node> bounds(RustSyntaxNode list) {
		List<Node> bounds = new ArrayList<>();
		for(RustSyntaxNode child : children(list)) {
			bounds.add(child.kind() == TYPE_BOUND ? bound(child) : child.isToken() ? anonymous(child) : any(child));
		}
		return bounds;
	}

	private Node bound(RustSyntaxNode node) {
		List<RustSyntaxNode> children = children(node);
		RustSyntaxNode question = child(node, QUESTION);
		RustSyntaxNode binder = child(node, FOR_BINDER);
		RustSyntaxNode lifetime = child(node, LIFETIME);
		if(lifetime != null && children.size() == 1) {
			return lifetime(lifetime, "lifetime");
		}
		if(has(node, USE_KW)) {
			Node use = new Node("use_bounds");
			for(RustSyntaxNode child : children) {
				if(child.kind() == USE_BOUND_GENERIC_ARGS) {
					for(RustSyntaxNode argument : children(child)) {
						use.add(argument.isToken() ? anonymous(argument) : argument.kind() == LIFETIME ? lifetime(argument, "lifetime") : name(argument, "type_identifier"));
					}
				}
				else {
					use.add(child.isToken() ? anonymous(child) : any(child));
				}
			}
			return use;
		}
		RustSyntaxNode type = null;
		for(RustSyntaxNode child : children) {
			if(isType(child.kind())) {
				type = child;
			}
		}
		if(type == null) {
			return generic(node);
		}
		Node result = type(type);
		if(question != null) {
			result = new Node("removed_trait_bound").add(anonymous(question), result);
		}
		if(binder != null) {
			result = new Node("higher_ranked_trait_bound").add(anonymous(child(binder, FOR_KW)), typeParameters(child(binder, GENERIC_PARAM_LIST)), result);
		}
		RustSyntaxNode open = child(node, L_PAREN);
		RustSyntaxNode close = child(node, R_PAREN);
		if(open != null && close != null && open.start() < type.start()) {
			result = new Node("tuple_type").add(anonymous(open), result, anonymous(close));
		}
		//the modifiers, i.e., ~const, which tree-sitter does not parse
		List<Node> modifiers = new ArrayList<>();
		for(RustSyntaxNode child : children) {
			if(child.isToken() && child != question && child != open && child != close && child.start() < type.start()) {
				modifiers.add(anonymous(child));
			}
		}
		if(!modifiers.isEmpty()) {
			modifiers.add(result);
			return inline(modifiers);
		}
		return result;
	}

	private Node whereClause(RustSyntaxNode node) {
		Node clause = new Node("where_clause");
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == WHERE_PRED) {
				Node predicate = new Node("where_predicate");
				RustSyntaxNode binder = child(child, FOR_BINDER);
				for(RustSyntaxNode part : children(child)) {
					if(part.kind() == COLON) {
						predicate.add(traitBounds(part, child(child, TYPE_BOUND_LIST)));
					}
					else if(part.kind() == LIFETIME) {
						predicate.add(lifetime(part, "lifetime"));
					}
					else if(isType(part.kind())) {
						Node type = type(part);
						if(binder != null) {
							type = new Node("higher_ranked_trait_bound").add(anonymous(child(binder, FOR_KW)), typeParameters(child(binder, GENERIC_PARAM_LIST)), type);
						}
						predicate.add(type);
					}
				}
				clause.add(predicate);
			}
			else {
				clause.add(child.isToken() ? anonymous(child) : any(child));
			}
		}
		return clause;
	}

	// types

	private Node type(RustSyntaxNode node) {
		if(node == null) {
			return null;
		}
		switch(node.kind()) {
		case PATH_TYPE: return typePath(child(node, PATH));
		case REF_TYPE: return composite("reference_type", node);
		case PTR_TYPE: {
			Node pointer = new Node("pointer_type");
			for(RustSyntaxNode child : children(node)) {
				pointer.add(child.isToken() ? (child.kind() == MUT_KW ? leaf("mutable_specifier", child) : anonymous(child)) : type(child));
			}
			return pointer;
		}
		case ARRAY_TYPE: case SLICE_TYPE: {
			Node array = new Node("array_type");
			for(RustSyntaxNode child : children(node)) {
				if(child.isToken()) {
					array.add(anonymous(child));
				}
				else if(child.kind() == CONST_ARG) {
					array.add(expression(lastChild(child)));
				}
				else if(isType(child.kind())) {
					array.add(type(child));
				}
				else {
					array.add(expression(child));
				}
			}
			return array;
		}
		case TUPLE_TYPE: case PAREN_TYPE: {
			boolean unit = true;
			for(RustSyntaxNode child : children(node)) {
				if(!child.isToken()) {
					unit = false;
				}
			}
			return composite(unit ? "unit_type" : "tuple_type", node);
		}
		case NEVER_TYPE: return composite("never_type", node);
		case INFER_TYPE: return leaf("type_identifier", firstToken(node));
		case FN_PTR_TYPE: return functionPointer(node, null);
		case FOR_TYPE: {
			RustSyntaxNode binder = child(node, FOR_BINDER);
			RustSyntaxNode function = child(node, FN_PTR_TYPE);
			if(function != null && binder != null) {
				Node lifetimes = new Node("for_lifetimes").add(anonymous(child(binder, FOR_KW)));
				RustSyntaxNode parameters = child(binder, GENERIC_PARAM_LIST);
				if(parameters != null) {
					for(RustSyntaxNode child : children(parameters)) {
						lifetimes.add(child.kind() == LIFETIME_PARAM ? lifetime(child(child, LIFETIME), "lifetime") : child.isToken() ? anonymous(child) : any(child));
					}
				}
				return functionPointer(function, lifetimes);
			}
			return generic(node);
		}
		case IMPL_TRAIT_TYPE: case DYN_TRAIT_TYPE: {
			RustSyntaxNode keyword = node.kind() == IMPL_TRAIT_TYPE ? child(node, IMPL_KW) : child(node, DYN_KW);
			RustSyntaxNode list = child(node, TYPE_BOUND_LIST);
			List<Node> bounds = list == null ? new ArrayList<>() : bounds(list);
			if(bounds.isEmpty()) {
				return generic(node);
			}
			Node result = bounds.get(0);
			if(node.kind() == IMPL_TRAIT_TYPE && result.type.equals("lifetime")) {
				//impl 'a + Trait: the bounds are a bounded type in the abstract type
				for(int i = 1; i + 1 < bounds.size(); i += 2) {
					result = new Node("bounded_type").add(result, bounds.get(i), bounds.get(i + 1));
				}
				return new Node("abstract_type").add(anonymous(keyword), result);
			}
			if(keyword != null) {
				if(node.kind() == IMPL_TRAIT_TYPE && result.type.equals("higher_ranked_trait_bound")) {
					//impl for<'a> Trait
					result = new Node("abstract_type").add(anonymous(keyword)).addAll(result.children);
				}
				else {
					result = new Node(node.kind() == IMPL_TRAIT_TYPE ? "abstract_type" : "dynamic_type").add(anonymous(keyword), result);
				}
			}
			for(int i = 1; i + 1 < bounds.size(); i += 2) {
				result = new Node("bounded_type").add(result, bounds.get(i), bounds.get(i + 1));
			}
			return result;
		}
		case MACRO_TYPE: return macroCall(child(node, MACRO_CALL));
		default: return any(node);
		}
	}

	//a node whose children are the tokens and the types of a node
	private Node composite(String type, RustSyntaxNode node) {
		Node result = new Node(type);
		for(RustSyntaxNode child : children(node)) {
			if(child.isToken()) {
				result.add(token(child));
			}
			else if(child.kind() == LIFETIME) {
				result.add(lifetime(child, "lifetime"));
			}
			else {
				result.add(type(child));
			}
		}
		return result;
	}

	private Node functionPointer(RustSyntaxNode node, Node lifetimes) {
		Node function = new Node("function_type").add(lifetimes);
		Node modifiers = new Node("function_modifiers");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case UNSAFE_KW: case CONST_KW: case ASYNC_KW: case SAFE_KW: modifiers.add(anonymous(child)); break;
			case ABI: modifiers.add(externModifier(child)); break;
			case PARAM_LIST: function.add(modifiers.children.isEmpty() ? null : modifiers).add(parameters(child)); break;
			case FN_KW: if(!modifiers.children.isEmpty()) { function.add(modifiers); modifiers = new Node("function_modifiers"); } function.add(anonymous(child)); break;
			default: function.add(any(child)); break;
			}
		}
		return function;
	}

	private Node externModifier(RustSyntaxNode node) {
		Node modifier = new Node("extern_modifier");
		for(RustSyntaxNode child : children(node)) {
			modifier.add(token(child));
		}
		return modifier;
	}

	// items

	private Node function(RustSyntaxNode node) {
		Node function = new Node(has(node, BLOCK_EXPR) ? "function_item" : "function_signature_item");
		Node modifiers = new Node("function_modifiers");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: break;
			case DEFAULT_KW: case CONST_KW: case ASYNC_KW: case UNSAFE_KW: case SAFE_KW: case GEN_KW: modifiers.add(anonymous(child)); break;
			case ABI: modifiers.add(externModifier(child)); break;
			case FN_KW:
				if(!modifiers.children.isEmpty()) {
					function.add(modifiers);
				}
				function.add(anonymous(child));
				break;
			case NAME: function.add(name(child, "identifier")); break;
			case BLOCK_EXPR: function.add(expression(child)); break;
			default: function.add(any(child)); break;
			}
		}
		return function;
	}

	private Node parameters(RustSyntaxNode node) {
		boolean closure = has(node, PIPE) || has(node, PIPE2);
		Node parameters = new Node(closure ? "closure_parameters" : "parameters");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case PARAM: {
				parameters.add(attributes(child));
				RustSyntaxNode colon = child(child, COLON);
				RustSyntaxNode dots = child(child, DOT3);
				List<RustSyntaxNode> parts = new ArrayList<>();
				for(RustSyntaxNode part : children(child)) {
					if(part.kind() != ATTR) {
						parts.add(part);
					}
				}
				if(dots != null) {
					Node variadic = new Node("variadic_parameter");
					for(RustSyntaxNode part : parts) {
						variadic.add(part.isToken() ? anonymous(part) : pattern(part, true));
					}
					parameters.add(variadic);
				}
				else if(colon == null) {
					//a closure parameter without type or a parameter of a function pointer without name
					RustSyntaxNode only = parts.isEmpty() ? null : parts.get(0);
					if(only != null && only.kind() == INFER_TYPE) {
						parameters.add(anonymous(firstToken(only)));
					}
					else if(only != null) {
						parameters.add(isPattern(only.kind()) ? pattern(only, false) : type(only));
					}
				}
				else {
					Node parameter = new Node("parameter");
					for(RustSyntaxNode part : parts) {
						if(part == colon) {
							parameter.add(anonymous(part));
						}
						else if(part.start() < colon.start()) {
							parameter.add(pattern(part, true));
						}
						else {
							parameter.add(type(part));
						}
					}
					parameters.add(parameter);
				}
				break;
			}
			case SELF_PARAM: {
				parameters.add(attributes(child));
				//also self: Pin<&mut Self>, which is a parameter of tree-sitter
				Node parameter = new Node("self_parameter");
				for(RustSyntaxNode part : children(child)) {
					switch(part.kind()) {
					case ATTR: break;
					case NAME: parameter.add(name(part, "identifier")); break;
					case LIFETIME: parameter.add(lifetime(part, "lifetime")); break;
					default: parameter.add(part.isToken() ? token(part) : type(part)); break;
					}
				}
				parameters.add(parameter);
				break;
			}
			case PIPE2:
				//the || of a closure without parameters is two | in tree-sitter
				parameters.add(leaf("|", child.start(), child.start() + 1), leaf("|", child.start() + 1, child.end()));
				break;
			default:
				parameters.add(child.isToken() ? token(child) : any(child));
			}
		}
		return parameters;
	}

	private Node struct(RustSyntaxNode node, String type) {
		Node struct = new Node(type);
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: break;
			case NAME: struct.add(name(child, "type_identifier")); break;
			default: struct.add(child.isToken() ? anonymous(child) : any(child)); break;
			}
		}
		return struct;
	}

	private Node fieldList(RustSyntaxNode node) {
		boolean record = node.kind() == RECORD_FIELD_LIST;
		Node list = new Node(record ? "field_declaration_list" : "ordered_field_declaration_list");
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == RECORD_FIELD) {
				list.add(attributes(child));
				Node field = new Node("field_declaration");
				for(RustSyntaxNode part : children(child)) {
					switch(part.kind()) {
					case ATTR: break;
					case NAME: field.add(name(part, "field_identifier")); break;
					case VISIBILITY: field.add(visibility(part)); break;
					default: field.add(part.isToken() ? anonymous(part) : isType(part.kind()) ? type(part) : expression(part)); break;
					}
				}
				list.add(field);
			}
			else if(child.kind() == TUPLE_FIELD) {
				list.add(attributes(child));
				//the field has a node, as that of a struct with names, unlike in tree-sitter-rust, i.e., pub u8 of struct A(pub u8)
				Node field = new Node("field_declaration");
				for(RustSyntaxNode part : children(child)) {
					if(part.kind() == VISIBILITY) {
						field.add(visibility(part));
					}
					else if(part.kind() != ATTR) {
						field.add(type(part));
					}
				}
				list.add(field);
			}
			else {
				list.add(child.isToken() ? anonymous(child) : any(child));
			}
		}
		return list;
	}

	private Node enumItem(RustSyntaxNode node) {
		Node item = new Node("enum_item");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: break;
			case NAME: item.add(name(child, "type_identifier")); break;
			default: item.add(child.isToken() ? anonymous(child) : any(child)); break;
			}
		}
		return item;
	}

	private Node variantList(RustSyntaxNode node) {
		Node list = new Node("enum_variant_list");
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == VARIANT) {
				list.add(attributes(child));
				Node variant = new Node("enum_variant");
				for(RustSyntaxNode part : children(child)) {
					switch(part.kind()) {
					case ATTR: break;
					case NAME: variant.add(name(part, "identifier")); break;
					case EQ: variant.add(anonymous(part)); break;
					case VISIBILITY: case RECORD_FIELD_LIST: case TUPLE_FIELD_LIST: variant.add(any(part)); break;
					case CONST_ARG: variant.add(expression(lastChild(part))); break;
					default: variant.add(part.isToken() ? anonymous(part) : expression(part)); break;
					}
				}
				list.add(variant);
			}
			else {
				list.add(child.isToken() ? anonymous(child) : any(child));
			}
		}
		return list;
	}

	private Node trait(RustSyntaxNode node) {
		Node trait = new Node("trait_item");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: case TYPE_BOUND_LIST: break;
			case NAME: trait.add(name(child, "type_identifier")); break;
			case COLON: trait.add(traitBounds(child, child(node, TYPE_BOUND_LIST))); break;
			case ASSOC_ITEM_LIST: trait.add(declarationList(child)); break;
			default: trait.add(child.isToken() ? anonymous(child) : any(child)); break;
			}
		}
		return trait;
	}

	private Node impl(RustSyntaxNode node) {
		Node impl = new Node("impl_item");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: break;
			case ASSOC_ITEM_LIST: impl.add(declarationList(child)); break;
			default: impl.add(child.isToken() ? anonymous(child) : isType(child.kind()) ? type(child) : any(child)); break;
			}
		}
		return impl;
	}

	private Node declarationList(RustSyntaxNode node) {
		Node list = new Node("declaration_list");
		for(RustSyntaxNode child : children(node)) {
			list.add(child.isToken() && child.kind() != SEMICOLON ? anonymous(child) : item(child));
		}
		return list;
	}

	private Node typeAlias(RustSyntaxNode node) {
		Node alias = new Node(has(node, EQ) ? "type_item" : "associated_type");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: case TYPE_BOUND_LIST: break;
			case NAME: alias.add(name(child, "type_identifier")); break;
			case COLON: alias.add(traitBounds(child, child(node, TYPE_BOUND_LIST))); break;
			default: alias.add(child.isToken() ? anonymous(child) : isType(child.kind()) ? type(child) : any(child)); break;
			}
		}
		return alias;
	}

	private Node constItem(RustSyntaxNode node, String type) {
		Node item = new Node(type);
		RustSyntaxNode colon = child(node, COLON);
		RustSyntaxNode eq = child(node, EQ);
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == ATTR) {
				continue;
			}
			if(child.kind() == NAME) {
				item.add(name(child, "identifier"));
			}
			else if(child.kind() == UNDERSCORE) {
				item.add(leaf("identifier", child));
			}
			else if(child.isToken()) {
				item.add(token(child));
			}
			else if(colon != null && child.start() > colon.start() && (eq == null || child.start() < eq.start())) {
				item.add(type(child));
			}
			else {
				item.add(any(child));
			}
		}
		return item;
	}

	private Node module(RustSyntaxNode node) {
		Node module = new Node("mod_item");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: break;
			case NAME: module.add(name(child, "identifier")); break;
			case ITEM_LIST: module.add(declarationList(child)); break;
			default: module.add(child.isToken() ? anonymous(child) : any(child)); break;
			}
		}
		return module;
	}

	private Node externBlock(RustSyntaxNode node) {
		Node block = new Node("foreign_mod_item");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: break;
			case EXTERN_ITEM_LIST: block.add(declarationList(child)); break;
			default: block.add(child.isToken() ? anonymous(child) : any(child)); break;
			}
		}
		return block;
	}

	private Node externCrate(RustSyntaxNode node) {
		Node declaration = new Node("extern_crate_declaration");
		for(RustSyntaxNode child : children(node)) {
			switch(child.kind()) {
			case ATTR: break;
			case NAME_REF: declaration.add(leaf("identifier", firstToken(child))); break;
			case RENAME: declaration.add(rename(child)); break;
			default: declaration.add(child.isToken() ? token(child) : any(child)); break;
			}
		}
		return declaration;
	}

	//as and the name
	private Node rename(RustSyntaxNode node) {
		List<Node> nodes = new ArrayList<>();
		for(RustSyntaxNode child : children(node)) {
			nodes.add(child.kind() == NAME ? name(child, "identifier") : child.kind() == UNDERSCORE ? leaf("identifier", child) : anonymous(child));
		}
		return inline(nodes);
	}

	private Node use(RustSyntaxNode node) {
		Node use = new Node("use_declaration");
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() != ATTR) {
				use.add(child.isToken() ? anonymous(child) : any(child));
			}
		}
		return use;
	}

	private Node useTree(RustSyntaxNode node) {
		RustSyntaxNode path = child(node, PATH);
		RustSyntaxNode rename = child(node, RENAME);
		RustSyntaxNode star = child(node, STAR);
		RustSyntaxNode list = child(node, USE_TREE_LIST);
		RustSyntaxNode colons = child(node, COLON2);
		if(rename != null) {
			return new Node("use_as_clause").add(expressionPath(path, false), rename(rename));
		}
		if(star != null) {
			return new Node("use_wildcard").add(expressionPath(path, false), colons == null ? null : anonymous(colons), anonymous(star));
		}
		if(list != null) {
			Node useList = new Node("use_list");
			for(RustSyntaxNode child : children(list)) {
				useList.add(child.isToken() ? anonymous(child) : useTree(child));
			}
			if(path == null && colons == null) {
				return useList;
			}
			return new Node("scoped_use_list").add(expressionPath(path, false), colons == null ? null : anonymous(colons), useList);
		}
		return expressionPath(path, false);
	}

	// statements

	private Node let(RustSyntaxNode node) {
		Node let = new Node("let_declaration");
		RustSyntaxNode colon = child(node, COLON);
		RustSyntaxNode eq = child(node, EQ);
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == ATTR) {
				continue;
			}
			if(child.isToken()) {
				let.add(anonymous(child));
			}
			else if(child.kind() == LET_ELSE) {
				for(RustSyntaxNode part : children(child)) {
					let.add(part.isToken() ? anonymous(part) : expression(part));
				}
			}
			else if(isPattern(child.kind()) && (colon == null || child.start() < colon.start()) && (eq == null || child.start() < eq.start())) {
				let.add(pattern(child, true));
			}
			else if(colon != null && child.start() > colon.start() && (eq == null || child.start() < eq.start())) {
				let.add(type(child));
			}
			else {
				let.add(expression(child));
			}
		}
		return let;
	}

	//a block: the label, the statements and the expression at the end
	private Node block(RustSyntaxNode statements, RustSyntaxNode label) {
		Node block = new Node("block");
		if(label != null) {
			block.add(label(label));
		}
		if(statements == null) {
			return block;
		}
		for(RustSyntaxNode child : children(statements)) {
			if(child.isToken() && child.kind() != SEMICOLON) {
				block.add(anonymous(child));
			}
			else if(child.isToken() || isItem(child.kind()) || child.kind() == LET_STMT || child.kind() == EXPR_STMT || child.kind() == ATTR) {
				block.add(item(child));
			}
			else if(isBlockLike(child)) {
				block.add(inline(attributes(child), new Node("expression_statement").add(expressionWithoutAttributes(child))));
			}
			else {
				block.add(expression(child));
			}
		}
		return block;
	}

	//the label and the colon
	private Node label(RustSyntaxNode label) {
		List<Node> nodes = new ArrayList<>();
		for(RustSyntaxNode child : children(label)) {
			nodes.add(child.kind() == LIFETIME ? lifetime(child, "label") : child.kind() == LIFETIME_IDENT ? lifetimeToken(child, "label") : anonymous(child));
		}
		return inline(nodes);
	}

	// expressions

	private Node expression(RustSyntaxNode node) {
		if(node == null) {
			return null;
		}
		if(node.isToken()) {
			return token(node);
		}
		return withAttributes(node, expressionWithoutAttributes(node));
	}

	private Node expressionWithoutAttributes(RustSyntaxNode node) {
		switch(node.kind()) {
		case LITERAL: return literal(lastChild(node));
		case PATH_EXPR: return expressionPath(child(node, PATH), false);
		case UNDERSCORE_EXPR: return leaf("identifier", lastChild(node));
		case BLOCK_EXPR: return blockExpression(node);
		case IF_EXPR: return ifExpression(node);
		case MATCH_EXPR: {
			Node match = new Node("match_expression");
			for(RustSyntaxNode child : children(node)) {
				if(child.kind() == MATCH_ARM_LIST) {
					Node block = new Node("match_block");
					List<Node> attributes = new ArrayList<>();
					for(RustSyntaxNode arm : children(child)) {
						if(arm.kind() == ATTR) {
							attributes.add(attribute(arm));
						}
						else if(arm.kind() == MATCH_ARM) {
							Node converted = matchArm(arm);
							converted.children.addAll(0, attributes);
							for(Node attribute : attributes) {
								attribute.parent = converted;
							}
							attributes.clear();
							block.add(converted);
						}
						else {
							block.addAll(attributes);
							attributes.clear();
							block.add(arm.isToken() ? anonymous(arm) : any(arm));
						}
					}
					match.add(block);
				}
				else if(child.kind() != ATTR) {
					match.add(child.isToken() ? anonymous(child) : expression(child));
				}
			}
			return match;
		}
		case WHILE_EXPR: return loop("while_expression", node);
		case LOOP_EXPR: return loop("loop_expression", node);
		case FOR_EXPR: return loop("for_expression", node);
		case LET_EXPR: return letCondition(node);
		case BIN_EXPR: {
			RustSyntaxNode operator = binaryOperator(node);
			String type = "binary_expression";
			if(operator != null && operator.kind() == EQ) {
				type = "assignment_expression";
			}
			else if(operator != null && text(operator).endsWith("=") && operator.kind() != EQ2 && operator.kind() != NEQ && operator.kind() != LTEQ
					&& operator.kind() != GTEQ) {
				type = "compound_assignment_expr";
			}
			return simple(type, node);
		}
		case PREFIX_EXPR: return simple("unary_expression", node);
		case REF_EXPR: return simple("reference_expression", node);
		case RANGE_EXPR: return simple("range_expression", node);
		case TRY_EXPR: return simple("try_expression", node);
		case AWAIT_EXPR: return simple("await_expression", node);
		case INDEX_EXPR: return simple("index_expression", node);
		case PAREN_EXPR: return simple("parenthesized_expression", node);
		case ARRAY_EXPR: return simple("array_expression", node);
		case RETURN_EXPR: return simple("return_expression", node);
		case YIELD_EXPR: return simple("yield_expression", node);
		case CALL_EXPR: return simple("call_expression", node);
		case ARG_LIST: return simple("arguments", node);
		case TUPLE_EXPR: {
			boolean unit = true;
			for(RustSyntaxNode child : children(node)) {
				if(!child.isToken() && child.kind() != ATTR) {
					unit = false;
				}
			}
			return simple(unit ? "unit_expression" : "tuple_expression", node);
		}
		case CAST_EXPR: {
			Node cast = new Node("type_cast_expression");
			RustSyntaxNode as = child(node, AS_KW);
			for(RustSyntaxNode child : children(node)) {
				if(child.kind() != ATTR) {
					cast.add(child.isToken() ? anonymous(child) : as != null && child.start() > as.start() ? type(child) : expression(child));
				}
			}
			return cast;
		}
		case BREAK_EXPR: case CONTINUE_EXPR: {
			Node jump = new Node(node.kind() == BREAK_EXPR ? "break_expression" : "continue_expression");
			for(RustSyntaxNode child : children(node)) {
				if(child.kind() == LIFETIME) {
					jump.add(lifetime(child, "label"));
				}
				else if(child.kind() != ATTR) {
					jump.add(child.isToken() ? token(child) : expression(child));
				}
			}
			return jump;
		}
		case FIELD_EXPR: {
			Node field = new Node("field_expression");
			for(RustSyntaxNode child : children(node)) {
				if(child.kind() == NAME_REF) {
					field.add(name(child, "field_identifier"));
				}
				else if(child.kind() != ATTR) {
					field.add(child.isToken() ? anonymous(child) : expression(child));
				}
			}
			return field;
		}
		case METHOD_CALL_EXPR: {
			Node field = new Node("field_expression");
			Node function = field;
			Node call = new Node("call_expression");
			for(RustSyntaxNode child : children(node)) {
				switch(child.kind()) {
				case ATTR: break;
				case NAME_REF: field.add(name(child, "field_identifier")); break;
				case DOT: field.add(anonymous(child)); break;
				case GENERIC_ARG_LIST: function = new Node("generic_function").add(field, genericArguments(child)); break;
				case ARG_LIST: call.add(function, simple("arguments", child)); break;
				default: field.add(expression(child)); break;
				}
			}
			return call;
		}
		case CLOSURE_EXPR: {
			Node closure = new Node("closure_expression");
			for(RustSyntaxNode child : children(node)) {
				switch(child.kind()) {
				case ATTR: break;
				case PARAM_LIST: closure.add(parameters(child)); break;
				case RET_TYPE: closure.add(any(child)); break;
				case FOR_BINDER: closure.add(any(child)); break;
				default: closure.add(child.isToken() ? anonymous(child) : expression(child)); break;
				}
			}
			return closure;
		}
		case RECORD_EXPR: {
			Node struct = new Node("struct_expression");
			for(RustSyntaxNode child : children(node)) {
				switch(child.kind()) {
				case ATTR: break;
				case PATH: struct.add(structPath(child)); break;
				case RECORD_EXPR_FIELD_LIST: struct.add(fieldInitializers(child)); break;
				default: struct.add(any(child)); break;
				}
			}
			return struct;
		}
		case MACRO_EXPR: return macroCall(child(node, MACRO_CALL));
		case MACRO_CALL: return macroCall(node);
		default: return generic(node);
		}
	}

	private Node withAttributes(RustSyntaxNode node, Node expression) {
		if(!has(node, ATTR)) {
			return expression;
		}
		return inline(attributes(node), expression);
	}

	//a node whose children are the tokens and the expressions of a node
	private Node simple(String type, RustSyntaxNode node) {
		Node result = new Node(type);
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == ATTR) {
				continue;
			}
			if(child.isToken()) {
				result.add(token(child));
			}
			else {
				result.add(expression(child));
			}
		}
		return result;
	}

	private static RustSyntaxNode binaryOperator(RustSyntaxNode node) {
		for(RustSyntaxNode child : children(node)) {
			if(child.isToken()) {
				return child;
			}
		}
		return null;
	}

	private Node blockExpression(RustSyntaxNode node) {
		RustSyntaxNode label = child(node, LABEL);
		Node block = block(child(node, STMT_LIST), label);
		List<RustSyntaxNode> modifiers = new ArrayList<>();
		for(RustSyntaxNode child : children(node)) {
			if(child.isToken()) {
				modifiers.add(child);
			}
		}
		Node result = block;
		if(!modifiers.isEmpty()) {
			String type;
			switch(modifiers.get(0).kind()) {
			case UNSAFE_KW: type = "unsafe_block"; break;
			case ASYNC_KW: type = "async_block"; break;
			case CONST_KW: type = "const_block"; break;
			case GEN_KW: type = "gen_block"; break;
			case TRY_KW: type = "try_block"; break;
			default: type = "block_expression"; break;
			}
			result = new Node(type);
			for(RustSyntaxNode modifier : modifiers) {
				result.add(anonymous(modifier));
			}
			result.add(block);
		}
		else {
			for(RustSyntaxNode child : children(node)) {
				if(child.kind() == TRY_BLOCK_MODIFIER) {
					result = new Node("try_block").add(generic(child), block);
				}
			}
		}
		return result;
	}

	private Node ifExpression(RustSyntaxNode node) {
		Node result = new Node("if_expression");
		RustSyntaxNode elseKeyword = child(node, ELSE_KW);
		boolean condition = true;
		Node elseClause = null;
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == ATTR) {
				continue;
			}
			if(child == elseKeyword) {
				elseClause = new Node("else_clause").add(anonymous(child));
				result.add(elseClause);
			}
			else if(elseClause != null) {
				elseClause.add(expression(child));
			}
			else if(child.isToken()) {
				result.add(anonymous(child));
			}
			else if(condition) {
				result.add(condition(child));
				condition = false;
			}
			else {
				result.add(expression(child));
			}
		}
		return result;
	}

	private Node loop(String type, RustSyntaxNode node) {
		Node loop = new Node(type);
		RustSyntaxNode in = child(node, IN_KW);
		boolean pattern = node.kind() == FOR_EXPR;
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == ATTR) {
				continue;
			}
			if(child.kind() == LABEL) {
				loop.add(label(child));
			}
			else if(child.isToken()) {
				loop.add(anonymous(child));
			}
			else if(pattern && (in == null || child.start() < in.start())) {
				loop.add(pattern(child, false));
			}
			else if(node.kind() == WHILE_EXPR && child.kind() != BLOCK_EXPR) {
				loop.add(condition(child));
			}
			else {
				loop.add(expression(child));
			}
		}
		return loop;
	}

	//the condition of an if, a while or a match guard: an expression, a let condition or a let chain
	private Node condition(RustSyntaxNode node) {
		if(isLetChain(node)) {
			return new Node("let_chain").addAll(letChain(node));
		}
		return expression(node);
	}

	private boolean isLetChain(RustSyntaxNode node) {
		if(node.kind() != BIN_EXPR) {
			return false;
		}
		RustSyntaxNode operator = binaryOperator(node);
		if(operator == null || operator.kind() != AMP2) {
			return false;
		}
		List<RustSyntaxNode> operands = new ArrayList<>();
		for(RustSyntaxNode child : children(node)) {
			if(!child.isToken()) {
				operands.add(child);
			}
		}
		if(operands.size() != 2) {
			return false;
		}
		return operands.get(1).kind() == LET_EXPR || operands.get(0).kind() == LET_EXPR || isLetChain(operands.get(0));
	}

	//the operands of a let chain, which is left associative
	private List<Node> letChain(RustSyntaxNode node) {
		List<Node> nodes = new ArrayList<>();
		for(RustSyntaxNode child : children(node)) {
			if(child.isToken()) {
				nodes.add(anonymous(child));
			}
			else if(isLetChain(child)) {
				nodes.addAll(letChain(child));
			}
			else {
				nodes.add(expression(child));
			}
		}
		return nodes;
	}

	private Node letCondition(RustSyntaxNode node) {
		Node condition = new Node("let_condition");
		RustSyntaxNode eq = child(node, EQ);
		for(RustSyntaxNode child : children(node)) {
			if(child.isToken()) {
				condition.add(anonymous(child));
			}
			else if(eq == null || child.start() < eq.start()) {
				condition.add(pattern(child, false));
			}
			else {
				condition.add(expression(child));
			}
		}
		return condition;
	}

	private Node matchArm(RustSyntaxNode node) {
		Node arm = new Node("match_arm");
		Node pattern = new Node("match_pattern");
		boolean patternDone = false;
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == ATTR) {
				arm.add(attribute(child));
			}
			else if(!patternDone && (isPattern(child.kind()) || child.kind() == PIPE)) {
				pattern.add(child.isToken() ? anonymous(child) : pattern(child, false));
			}
			else if(child.kind() == MATCH_GUARD) {
				for(RustSyntaxNode part : children(child)) {
					pattern.add(part.isToken() ? anonymous(part) : condition(part));
				}
			}
			else if(child.kind() == FAT_ARROW) {
				arm.add(pattern);
				patternDone = true;
				arm.add(anonymous(child));
			}
			else {
				arm.add(child.isToken() ? anonymous(child) : expression(child));
			}
		}
		if(!patternDone) {
			arm.add(pattern);
		}
		return arm;
	}

	private Node fieldInitializers(RustSyntaxNode node) {
		Node list = new Node("field_initializer_list");
		Node base = null;
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == RECORD_EXPR_FIELD) {
				RustSyntaxNode colon = child(child, COLON);
				Node field = new Node(colon == null ? "shorthand_field_initializer" : "field_initializer");
				for(RustSyntaxNode part : children(child)) {
					if(part.kind() == ATTR) {
						field.add(attribute(part));
					}
					else if(part.kind() == NAME_REF) {
						field.add(name(part, "field_identifier"));
					}
					else if(part.isToken()) {
						field.add(anonymous(part));
					}
					else {
						field.add(expression(part));
					}
				}
				list.add(field);
			}
			else if(child.kind() == DOT2) {
				base = new Node("base_field_initializer").add(anonymous(child));
				list.add(base);
			}
			else if(base != null && !child.isToken()) {
				base.add(expression(child));
				base = null;
			}
			else {
				list.add(child.isToken() ? anonymous(child) : any(child));
			}
		}
		return list;
	}

	// patterns

	//a pattern; in a let declaration and a parameter, the mut of an identifier pattern is a sibling of the identifier
	private Node pattern(RustSyntaxNode node, boolean flattenMut) {
		if(node == null) {
			return null;
		}
		if(node.isToken()) {
			return token(node);
		}
		switch(node.kind()) {
		case IDENT_PAT: {
			RustSyntaxNode ref = child(node, REF_KW);
			RustSyntaxNode mut = child(node, MUT_KW);
			RustSyntaxNode at = child(node, AT);
			Node name = name(child(node, NAME), "identifier");
			if(at != null) {
				Node captured = new Node("captured_pattern").add(name, anonymous(at));
				for(RustSyntaxNode child : children(node)) {
					if(!child.isToken() && child.kind() != NAME) {
						captured.add(pattern(child, false));
					}
				}
				name = captured;
			}
			if(mut != null) {
				if(flattenMut && ref == null) {
					return inline(leaf("mutable_specifier", mut), name);
				}
				name = new Node("mut_pattern").add(leaf("mutable_specifier", mut), name);
			}
			if(ref != null) {
				name = new Node("ref_pattern").add(anonymous(ref), name);
			}
			return name;
		}
		case WILDCARD_PAT: return anonymous(firstToken(node));
		case REST_PAT: return new Node("remaining_field_pattern").add(anonymous(child(node, DOT2)));
		case LITERAL_PAT: {
			RustSyntaxNode minus = child(node, MINUS);
			Node literal = literal(firstToken(child(node, LITERAL)));
			if(minus != null) {
				return new Node("negative_literal").add(anonymous(minus), literal);
			}
			return literal;
		}
		case RANGE_PAT: {
			Node range = new Node("range_pattern");
			for(RustSyntaxNode child : children(node)) {
				range.add(child.isToken() ? anonymous(child) : pattern(child, false));
			}
			return range;
		}
		case OR_PAT: {
			Node result = null;
			Node pipe = null;
			for(RustSyntaxNode child : children(node)) {
				if(child.kind() == PIPE) {
					pipe = anonymous(child);
					continue;
				}
				Node pattern = pattern(child, false);
				if(result == null && pipe != null) {
					result = new Node("or_pattern").add(pipe, pattern);
				}
				else if(result == null) {
					result = pattern;
				}
				else {
					result = new Node("or_pattern").add(result, pipe, pattern);
				}
				pipe = null;
			}
			return result;
		}
		case TUPLE_PAT: case PAREN_PAT: return patternComposite("tuple_pattern", node);
		case SLICE_PAT: return patternComposite("slice_pattern", node);
		case TUPLE_STRUCT_PAT: {
			Node tuple = new Node("tuple_struct_pattern");
			for(RustSyntaxNode child : children(node)) {
				if(child.kind() == PATH) {
					Node path = expressionPath(child, false);
					if(path.type.equals("generic_function")) {
						Node name = path.children.get(0);
						path.children.set(0, name.type.equals("identifier") ? retype(name, "type_identifier") : name);
						path.children.get(0).parent = path;
						path = retype(path, "generic_type");
					}
					tuple.add(path);
				}
				else {
					tuple.add(child.isToken() ? anonymous(child) : pattern(child, false));
				}
			}
			return tuple;
		}
		case RECORD_PAT: {
			Node struct = new Node("struct_pattern");
			for(RustSyntaxNode child : children(node)) {
				if(child.kind() == PATH) {
					struct.add(structPath(child));
				}
				else if(child.kind() == RECORD_PAT_FIELD_LIST) {
					for(RustSyntaxNode field : children(child)) {
						struct.add(field.kind() == RECORD_PAT_FIELD ? fieldPattern(field) : field.isToken() ? anonymous(field) : pattern(field, false));
					}
				}
				else {
					struct.add(any(child));
				}
			}
			return struct;
		}
		case REF_PAT: return patternComposite("reference_pattern", node);
		case PATH_PAT: return expressionPath(child(node, PATH), false);
		case MACRO_PAT: return macroCall(child(node, MACRO_CALL));
		case CONST_BLOCK_PAT: {
			Node block = new Node("const_block");
			for(RustSyntaxNode child : children(node)) {
				block.add(child.isToken() ? anonymous(child) : child.kind() == BLOCK_EXPR ? block(child(child, STMT_LIST), child(child, LABEL)) : any(child));
			}
			return block;
		}
		default: return generic(node);
		}
	}

	private Node patternComposite(String type, RustSyntaxNode node) {
		Node result = new Node(type);
		for(RustSyntaxNode child : children(node)) {
			result.add(child.isToken() ? token(child) : pattern(child, false));
		}
		return result;
	}

	private Node fieldPattern(RustSyntaxNode node) {
		Node field = new Node("field_pattern");
		RustSyntaxNode colon = child(node, COLON);
		for(RustSyntaxNode child : children(node)) {
			if(child.kind() == ATTR) {
				field.add(attribute(child));
			}
			else if(child.kind() == NAME_REF) {
				field.add(name(child, "field_identifier"));
			}
			else if(colon == null && child.kind() == IDENT_PAT && !has(child, AT)) {
				//a shorthand field: ref, mut and the name
				for(RustSyntaxNode part : children(child)) {
					if(part.kind() == NAME) {
						field.add(name(part, "shorthand_field_identifier"));
					}
					else {
						field.add(token(part));
					}
				}
			}
			else if(child.isToken()) {
				field.add(token(child));
			}
			else {
				field.add(pattern(child, false));
			}
		}
		return field;
	}

	// comments

	private void addComments(Node root, RustSyntaxNode file) {
		List<RustSyntaxNode> comments = new ArrayList<>();
		collectComments(file, comments);
		if(comments.isEmpty()) {
			return;
		}
		List<Node> leaves = new ArrayList<>();
		collectLeaves(root, leaves);
		for(RustSyntaxNode comment : comments) {
			Node node = comment(comment);
			//the last leaf before the comment and the first leaf after it
			int low = 0;
			int high = leaves.size();
			while(low < high) {
				int middle = (low + high) >>> 1;
				if(leaves.get(middle).start < comment.start()) {
					low = middle + 1;
				}
				else {
					high = middle;
				}
			}
			Node previous = low > 0 ? leaves.get(low - 1) : null;
			Node next = low < leaves.size() ? leaves.get(low) : null;
			Node parent = previous == null || next == null ? root : commonAncestor(previous, next);
			int index = 0;
			while(index < parent.children.size() && parent.children.get(index).start <= comment.start()) {
				index++;
			}
			node.parent = parent;
			parent.children.add(index, node);
		}
	}

	private static void collectComments(RustSyntaxNode node, List<RustSyntaxNode> comments) {
		if(node.isToken()) {
			if(node.kind() == COMMENT || node.kind() == INNER_DOC_COMMENT || node.kind() == OUTER_DOC_COMMENT) {
				comments.add(node);
			}
			return;
		}
		for(RustSyntaxNode child : node.children()) {
			collectComments(child, comments);
		}
	}

	private static void collectLeaves(Node node, List<Node> leaves) {
		if(node.children.isEmpty()) {
			if(node.start >= 0) {
				leaves.add(node);
			}
			return;
		}
		for(Node child : node.children) {
			collectLeaves(child, leaves);
		}
	}

	private static Node commonAncestor(Node a, Node b) {
		List<Node> ancestors = new ArrayList<>();
		for(Node node = a.parent; node != null; node = node.parent) {
			ancestors.add(node);
		}
		for(Node node = b.parent; node != null; node = node.parent) {
			if(ancestors.contains(node)) {
				return node;
			}
		}
		return ancestors.get(ancestors.size() - 1);
	}

	//a line comment or a block comment, a leaf with its text as in the trees of the other languages; the range of a /// or //! comment does not include
	//the newline, which it includes in tree-sitter-rust, so that it is the range of the comment in the model
	private Node comment(RustSyntaxNode token) {
		return leaf(text(token).startsWith("//") ? "line_comment" : "block_comment", token.start(), token.end());
	}

	private Tree toTree(Node node, TreeContext context) {
		boolean flattened = FLATTENED.contains(node.type);
		String type = node.type.equals("scoped_identifier") ? "identifier" : node.type;
		Tree tree = node.leaf || flattened ? context.createTree(TypeSet.type(type), content.substring(node.start, node.end)) : context.createTree(TypeSet.type(type));
		tree.setPos(Math.max(node.start, 0));
		tree.setLength(Math.max(node.end - node.start, 0));
		if(!flattened) {
			for(Node child : node.children) {
				if(child.start >= 0 && !(child.leaf && IGNORED.contains(child.type))) {
					tree.addChild(toTree(child, context));
				}
			}
		}
		return tree;
	}
}
