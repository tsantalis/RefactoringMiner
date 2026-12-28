package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import extension.base.lang.rust.RustParser;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.ast.RustAst;

//the arguments of a macro call in a body, when its token tree parses as a list of expressions, i.e., a and b in assert_eq!(a, b) and 0 and n in vec![0; n]
//(decision D7 of the Rust model spike); the token tree is parsed in a call g(…) or an array […] placed at the offsets of the file, so that the nodes of the
//arguments have the offsets and the text of the file, i.e., for their locations and their flattened text; an expression and a pattern that is not an expression too,
//i.e., x and Some(n) if n > 1 in matches!(x, Some(n) if n > 1), are parsed as the match x { Some(n) if n > 1 => 0 }, with the guard apart from the arguments;
//an argument in braces that has statements, i.e., the second one of with_settings!({ filters => f }, { check(a); }), is parsed as a block, and the braces of a call that has
//statements in them, i.e., allow_duplicates! { check(a); check(b); }, are a block that is its only argument, without other brackets around it
public record RustMacroArguments(RustSyntaxNode open, RustSyntaxNode close, List<RustSyntaxNode> arguments, RustSyntaxNode repeat, RustSyntaxNode guard) {
	static final String CALL_PREFIX = "fn f(){g(";
	static final String CALL_SUFFIX = ");}";
	private static final String ARRAY_PREFIX = "fn f(){[";
	private static final String ARRAY_SUFFIX = "];}";
	private static final String MATCH_PREFIX = "fn f(){match ";
	private static final String MATCH_SUFFIX = "=>0}}";
	private static final String BLOCK_PREFIX = "fn f()";
	private static final String FUNCTION_PREFIX = "fn ";
	private static final String IMPL_PREFIX = "impl T{";
	private static final String IMPL_SUFFIX = "}";
	private static final Map<RustSyntaxNode, Optional<RustMacroArguments>> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

	//the arguments of the macro call, or null when its token tree is not a list of expressions, an expression and a pattern, or a list with a block, i.e., the
	//patterns of matches!(x, Some(_) | None) are expressions, while the arms of tokio::select! { … } are not
	public static RustMacroArguments of(RustSyntaxNode macroCall, String fileContent) {
		Optional<RustMacroArguments> cached = CACHE.get(macroCall);
		if(cached == null) {
			cached = Optional.ofNullable(parse(macroCall, fileContent));
			CACHE.put(macroCall, cached);
		}
		return cached.orElse(null);
	}

	private static RustMacroArguments parse(RustSyntaxNode macroCall, String fileContent) {
		RustSyntaxNode tokenTree = tokenTree(macroCall);
		if(tokenTree == null) {
			return null;
		}
		RustSyntaxNode open = tokenTree.firstChild();
		RustSyntaxNode close = tokenTree.lastChild();
		RustMacroArguments expressions = expressions(tokenTree, open, close, fileContent);
		if(open.kind() == SyntaxKind.L_CURLY && (expressions == null || (expressions.arguments().size() == 1 && !RustOperationBody.isExpression(expressions.arguments().get(0), fileContent)))) {
			RustSyntaxNode block = block(tokenTree, fileContent);
			if(block != null) {
				return new RustMacroArguments(null, null, List.of(block), null, null);
			}
		}
		if(expressions != null) {
			return expressions;
		}
		RustMacroArguments expressionAndPattern = expressionAndPattern(tokenTree, open, close, fileContent);
		return expressionAndPattern != null ? expressionAndPattern : argumentsWithBlock(tokenTree, open, close, fileContent);
	}

	//the token tree of the macro call with its brackets, or null when it is not complete
	static RustSyntaxNode tokenTree(RustSyntaxNode macroCall) {
		RustSyntaxNode tokenTree = null;
		for(RustSyntaxNode child : macroCall.children()) {
			if(child.kind() == SyntaxKind.TOKEN_TREE) {
				tokenTree = child;
			}
		}
		if(tokenTree == null) {
			return null;
		}
		RustSyntaxNode open = tokenTree.firstChild();
		RustSyntaxNode close = tokenTree.lastChild();
		return open == null || close == null || open == close || !open.isToken() || !close.isToken() || close.kind() == SyntaxKind.ERROR ? null : tokenTree;
	}

	//the token tree in braces parsed as a block, or null when it does not hold statements or an expression, i.e., { filters => f } and { "a": 1 }
	private static RustSyntaxNode block(RustSyntaxNode tokenTree, String fileContent) {
		if(tokenTree.start() < BLOCK_PREFIX.length()) {
			return null;
		}
		RustParser.Parse parse = RustParser.parse(" ".repeat(tokenTree.start() - BLOCK_PREFIX.length()) + BLOCK_PREFIX + fileContent.substring(tokenTree.start(), tokenTree.end()));
		RustSyntaxNode block = parse.errors.isEmpty() ? find(parse.root, SyntaxKind.BLOCK_EXPR) : null;
		return block != null && isBlock(block) ? block : null;
	}

	//a block without a keyword or a label, which is not empty
	static boolean isBlock(RustSyntaxNode node) {
		RustAst.BlockExpr block = RustAst.cast(node, RustAst.BlockExpr.class);
		return block != null && block.stmtList() != null && node.start() == block.stmtList().syntax().start() && (!block.statements().isEmpty() || block.tailExpr() != null);
	}

	//{ filters => f } and { check(a); } of with_settings!({ filters => f }, { check(a); }), where the arguments that are not a block are expressions or token trees
	private static RustMacroArguments argumentsWithBlock(RustSyntaxNode tokenTree, RustSyntaxNode open, RustSyntaxNode close, String fileContent) {
		List<RustSyntaxNode> arguments = new ArrayList<>();
		List<RustSyntaxNode> argument = new ArrayList<>();
		boolean hasBlock = false;
		for(RustSyntaxNode child : tokenTree.children()) {
			if(child == open || child.kind().isTrivia()) {
				continue;
			}
			if(child != close && child.kind() != SyntaxKind.COMMA) {
				argument.add(child);
				continue;
			}
			if(argument.isEmpty() && child == close) {
				continue;
			}
			if(argument.size() != 1 || argument.get(0).kind() != SyntaxKind.TOKEN_TREE || argument.get(0).firstChild().kind() != SyntaxKind.L_CURLY) {
				RustSyntaxNode list = argument.isEmpty() ? null : list(CALL_PREFIX, argument.get(0).start(), argument.get(argument.size() - 1).end(), CALL_SUFFIX,
						SyntaxKind.ARG_LIST, tokenTree, fileContent);
				if(list == null) {
					return null;
				}
				list.children().stream().filter(node -> RustAst.cast(node) instanceof RustAst.Expr).forEach(arguments::add);
			}
			else {
				RustSyntaxNode block = block(argument.get(0), fileContent);
				hasBlock |= block != null;
				arguments.add(block != null ? block : argument.get(0));
			}
			argument.clear();
		}
		return hasBlock ? new RustMacroArguments(open, close, arguments, null, null) : null;
	}

	private static RustMacroArguments expressions(RustSyntaxNode tokenTree, RustSyntaxNode open, RustSyntaxNode close, String fileContent) {
		boolean array = open.kind() == SyntaxKind.L_BRACK;
		RustSyntaxNode list = list(array ? ARRAY_PREFIX : CALL_PREFIX, open.end(), close.start(), array ? ARRAY_SUFFIX : CALL_SUFFIX,
				array ? SyntaxKind.ARRAY_EXPR : SyntaxKind.ARG_LIST, tokenTree, fileContent);
		if(list == null) {
			return null;
		}
		List<RustSyntaxNode> arguments = new ArrayList<>();
		RustSyntaxNode repeat = null;
		boolean afterSemicolon = false;
		for(RustSyntaxNode child : list.children()) {
			if(child.isToken() && child.kind() == SyntaxKind.SEMICOLON) {
				afterSemicolon = true;
			}
			else if(!child.isToken() && RustAst.cast(child) instanceof RustAst.Expr) {
				if(afterSemicolon) {
					repeat = child;
				}
				else {
					arguments.add(child);
				}
			}
		}
		return new RustMacroArguments(open, close, arguments, repeat, null);
	}

	//the node of the kind that the text of the file between the offsets, which is a part of the token tree, is between the prefix and the suffix, or null when it does not parse
	static RustSyntaxNode list(String prefix, int start, int end, String suffix, SyntaxKind kind, RustSyntaxNode tokenTree, String fileContent) {
		if(start < prefix.length() || end < start) {
			return null;
		}
		StringBuilder text = new StringBuilder(end + suffix.length());
		text.append(" ".repeat(start - prefix.length())).append(prefix).append(fileContent, start, end).append(suffix);
		for(RustSyntaxNode child : tokenTree.children()) {
			if(child.kind() == SyntaxKind.AT && child.start() >= start && child.start() < end && isInlineSnapshot(child.end(), fileContent)) {
				text.setCharAt(child.start(), ' ');
			}
		}
		RustParser.Parse parse = RustParser.parse(text.toString());
		return parse.errors.isEmpty() ? find(parse.root, kind) : null;
	}

	//the @ before the string at the offset, i.e., the inline snapshot @"…" or @r#"…"# of insta's assert_snapshot!(value, @"…"), which is not an expression
	static boolean isInlineSnapshot(int offset, String fileContent) {
		return offset > 0 && offset < fileContent.length() && fileContent.charAt(offset - 1) == '@' &&
				(fileContent.charAt(offset) == '"' || fileContent.startsWith("r\"", offset) || fileContent.startsWith("r#", offset));
	}

	//x and Some(n) of matches!(x, Some(n) if n > 1), with the guard if n > 1; the first comma is replaced with the brace of the match, and a trailing comma with a space
	private static RustMacroArguments expressionAndPattern(RustSyntaxNode tokenTree, RustSyntaxNode open, RustSyntaxNode close, String fileContent) {
		RustSyntaxNode comma = null;
		RustSyntaxNode last = null;
		for(RustSyntaxNode child : tokenTree.children()) {
			if(comma == null && child.kind() == SyntaxKind.COMMA) {
				comma = child;
			}
			if(child != close && !child.kind().isTrivia()) {
				last = child;
			}
		}
		int innerStart = open.end();
		if(comma == null || comma == last || innerStart < MATCH_PREFIX.length()) {
			return null;
		}
		StringBuilder text = new StringBuilder(close.start() + MATCH_SUFFIX.length());
		text.append(" ".repeat(innerStart - MATCH_PREFIX.length())).append(MATCH_PREFIX).append(fileContent, innerStart, close.start()).append(MATCH_SUFFIX);
		text.setCharAt(comma.start(), '{');
		if(last.kind() == SyntaxKind.COMMA) {
			text.setCharAt(last.start(), ' ');
		}
		RustParser.Parse parse = RustParser.parse(text.toString());
		if(!parse.errors.isEmpty()) {
			return null;
		}
		RustAst.MatchExpr match = RustAst.cast(find(parse.root, SyntaxKind.MATCH_EXPR), RustAst.MatchExpr.class);
		if(match == null || match.expr() == null || match.matchArmList() == null || match.matchArmList().arms().size() != 1) {
			return null;
		}
		RustAst.MatchArm arm = match.matchArmList().arms().get(0);
		if(arm.pat() == null) {
			return null;
		}
		return new RustMacroArguments(open, close, List.of(match.expr().syntax(), arm.pat().syntax()), null, arm.guard() != null ? arm.guard().syntax() : null);
	}

	private static RustSyntaxNode find(RustSyntaxNode node, SyntaxKind kind) {
		if(node.kind() == kind) {
			return node;
		}
		if(node.isToken()) {
			return null;
		}
		for(RustSyntaxNode child : node.children()) {
			RustSyntaxNode found = find(child, kind);
			if(found != null) {
				return found;
			}
		}
		return null;
	}

	//the items written in a macro call outside a body, i.e., the module async_fd of cfg_net_unix! { mod async_fd; } and the function r16 of rgtest!(r16, |dir: Dir| { … }),
	//or none when its token tree does not hold items
	public static List<RustAst.Item> items(RustAst.MacroCall macroCall, String fileContent) {
		RustAst.SourceFile items = RustAst.cast(itemTree(macroCall, "", "", SyntaxKind.SOURCE_FILE, fileContent), RustAst.SourceFile.class);
		if(items != null) {
			return items.items();
		}
		RustAst.Fn function = function(macroCall, fileContent);
		return function != null ? List.of(function) : List.of();
	}

	//the nodes of the items written in a macro call, also in an impl or trait, or none when its token tree does not hold items
	public static List<RustSyntaxNode> itemNodes(RustAst.MacroCall macroCall, String fileContent) {
		RustAst.SourceFile items = RustAst.cast(itemTree(macroCall, "", "", SyntaxKind.SOURCE_FILE, fileContent), RustAst.SourceFile.class);
		return items != null ? items.items().stream().map(item -> ((RustAst.Node)item).syntax()).toList() : List.of();
	}

	//the function that a macro call with a name and a closure defines, i.e., fn r16(dir: Dir) { … } for rgtest!(r16, |dir: Dir| { … }), or null for the other calls;
	//it is parsed in the place of the call, with the brackets of its parameters in the place of the bars of the closure, so that it has the offsets of the file
	private static RustAst.Fn function(RustAst.MacroCall macroCall, String fileContent) {
		RustMacroArguments arguments = of(macroCall.syntax(), fileContent);
		if(arguments == null || arguments.arguments().size() != 2 || arguments.arguments().get(0).kind() != SyntaxKind.PATH_EXPR) {
			return null;
		}
		RustSyntaxNode name = arguments.arguments().get(0);
		RustAst.ClosureExpr closure = RustAst.cast(arguments.arguments().get(1), RustAst.ClosureExpr.class);
		int callStart = macroCall.path().syntax().start();
		if(closure == null || closure.paramList() == null || closure.body() == null || name.start() - callStart < FUNCTION_PREFIX.length()) {
			return null;
		}
		RustSyntaxNode parameters = closure.paramList().syntax();
		StringBuilder text = new StringBuilder(closure.syntax().end());
		text.append(" ".repeat(macroCall.syntax().start())).append(fileContent, macroCall.syntax().start(), callStart);
		text.append(FUNCTION_PREFIX).append(" ".repeat(name.start() - text.length())).append(fileContent, name.start(), name.end());
		text.append(" ".repeat(parameters.start() - name.end())).append("(").append(fileContent, parameters.start() + 1, parameters.end() - 1).append(")");
		text.append(fileContent, parameters.end(), closure.syntax().end());
		RustParser.Parse parse = RustParser.parse(text.toString());
		return parse.errors.isEmpty() ? RustAst.cast(find(parse.root, SyntaxKind.FN), RustAst.Fn.class) : null;
	}

	//the items written in a macro call in an impl or trait, i.e., the function depth of cfg_metrics! { fn depth(&self) -> usize { 0 } }
	public static List<RustAst.AssocItem> assocItems(RustAst.MacroCall macroCall, String fileContent) {
		RustAst.AssocItemList items = RustAst.cast(itemTree(macroCall, IMPL_PREFIX, IMPL_SUFFIX, SyntaxKind.ASSOC_ITEM_LIST, fileContent), RustAst.AssocItemList.class);
		return items != null ? items.assocItems() : List.of();
	}

	private static RustSyntaxNode itemTree(RustAst.MacroCall macroCall, String prefix, String suffix, SyntaxKind kind, String fileContent) {
		RustSyntaxNode tokenTree = tokenTree(macroCall.syntax());
		return tokenTree != null ? list(prefix, tokenTree.firstChild().end(), tokenTree.lastChild().start(), suffix, kind, tokenTree, fileContent) : null;
	}

	//the macro call is the call of the macro_rules! of a name, i.e., assert_eq for assert_eq!(a, b) and tokio::select for tokio::select! { … }
	public static String name(RustSyntaxNode macroCall, String fileContent) {
		RustAst.MacroCall call = RustAst.cast(macroCall, RustAst.MacroCall.class);
		if(call == null || call.path() == null) {
			return "";
		}
		return RustFlattener.flatten(call.path().syntax(), fileContent);
	}
}
