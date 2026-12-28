package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.ast.RustAst;
import gr.uom.java.xmi.Constants;

//an arm of a macro call that waits for one of several operations, i.e., Some(event) = queue.next(), if ready => { … } of tokio::select! { … } and
//recv(queue) -> event => { … } of crossbeam_channel::select! { … }, which is like an arm of a match: its conditions are the pattern, the operation and the
//precondition in their order, and its body, which is its end, is in the scope of the bindings of the pattern; the arm else => { … } has no conditions, and default => { … } no pattern.
//the arms of cfg_select! { unix => { … } _ => { … } } of the standard library have their configuration as the condition, and are known by the name of the macro, since
//they look like keys with their values, i.e., record! { a => 1 }.
//The nodes have the offsets of the file, as the arguments of a macro call (RustMacroArguments)
public record RustMacroArm(RustSyntaxNode start, List<RustSyntaxNode> conditions, RustSyntaxNode pattern, RustSyntaxNode body) {
	private static final String LET_PREFIX = "fn f(){let ";
	private static final String LET_SUFFIX = ";}";
	private static final String PATTERN_SUFFIX = "=0;}";
	private static final Map<RustSyntaxNode, List<RustMacroArm>> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

	//the arms of the macro call, or none when it does not have arms with an operation and a pattern, i.e., record!{ "a" => 1 }, unless it is a cfg_select!
	public static List<RustMacroArm> of(RustSyntaxNode value, String fileContent) {
		RustSyntaxNode macroCall = macroCall(value);
		if(macroCall == null) {
			return List.of();
		}
		List<RustMacroArm> arms = CACHE.get(macroCall);
		if(arms == null) {
			arms = parse(macroCall, fileContent);
			CACHE.put(macroCall, arms);
		}
		return arms;
	}

	//the macro call of an expression that is only a macro call
	static RustSyntaxNode macroCall(RustSyntaxNode value) {
		if(value.kind() == SyntaxKind.MACRO_EXPR) {
			return value.children().stream().filter(child -> child.kind() == SyntaxKind.MACRO_CALL).findFirst().orElse(null);
		}
		return value.kind() == SyntaxKind.MACRO_CALL ? value : null;
	}

	private static List<RustMacroArm> parse(RustSyntaxNode macroCall, String fileContent) {
		RustSyntaxNode tokenTree = RustMacroArguments.tokenTree(macroCall);
		if(tokenTree == null) {
			return List.of();
		}
		List<RustSyntaxNode> tokens = new ArrayList<>();
		for(RustSyntaxNode child : tokenTree.children()) {
			if(child != tokenTree.firstChild() && child != tokenTree.lastChild() && !child.kind().isTrivia()) {
				tokens.add(child);
			}
		}
		List<RustMacroArm> arms = new ArrayList<>();
		boolean cfgSelect = isCfgSelect(macroCall, fileContent);
		boolean hasOperation = false;
		//biased; before the arms of tokio::select!
		int index = tokens.size() > 1 && tokens.get(0).kind() == SyntaxKind.IDENT && tokens.get(1).kind() == SyntaxKind.SEMICOLON ? 2 : 0;
		while(index < tokens.size()) {
			int arrow = arrow(tokens, index, tokens.size(), SyntaxKind.EQ);
			if(arrow == -1 || arrow + 2 >= tokens.size()) {
				return List.of();
			}
			int bodyStart = arrow + 2;
			int bodyEnd = bodyEnd(tokens, bodyStart);
			RustSyntaxNode body = expression(tokens, bodyStart, bodyEnd, tokenTree, fileContent);
			if(body == null) {
				return List.of();
			}
			List<RustSyntaxNode> conditions = new ArrayList<>();
			RustSyntaxNode pattern = null;
			int assignment = indexOf(tokens, index, arrow, SyntaxKind.EQ);
			int operationArrow = arrow(tokens, index, arrow, SyntaxKind.MINUS);
			if(cfgSelect) {
				//unix, feature = "full" or _
				RustSyntaxNode configuration = expression(tokens, index, arrow, tokenTree, fileContent);
				if(configuration == null) {
					return List.of();
				}
				conditions.add(configuration);
			}
			else if(operationArrow != -1 && (assignment == -1 || operationArrow < assignment)) {
				//recv(queue) -> event
				RustSyntaxNode operation = expression(tokens, index, operationArrow, tokenTree, fileContent);
				RustAst.LetStmt let = let(tokens, operationArrow + 2, arrow, PATTERN_SUFFIX, tokenTree, fileContent);
				if(operation == null || let == null || let.pat() == null) {
					return List.of();
				}
				pattern = let.pat().syntax();
				conditions.add(operation);
				conditions.add(pattern);
				hasOperation = true;
			}
			else if(assignment != -1) {
				//Some(event) = queue.next(), if ready
				int comma = indexOf(tokens, assignment, arrow, SyntaxKind.COMMA);
				RustAst.LetStmt let = let(tokens, index, comma != -1 ? comma : arrow, LET_SUFFIX, tokenTree, fileContent);
				//a literal is not an operation, i.e., name = "full" => { … }
				if(let == null || let.pat() == null || let.initializer() == null || let.initializer().syntax().kind() == SyntaxKind.LITERAL) {
					return List.of();
				}
				pattern = let.pat().syntax();
				conditions.add(pattern);
				conditions.add(let.initializer().syntax());
				if(comma != -1) {
					RustSyntaxNode precondition = tokens.get(comma + 1).kind() == SyntaxKind.IF_KW ? expression(tokens, comma + 2, arrow, tokenTree, fileContent) : null;
					if(precondition == null) {
						return List.of();
					}
					conditions.add(precondition);
				}
				hasOperation = true;
			}
			else if(tokens.get(index).kind() != SyntaxKind.ELSE_KW) {
				//default or default(timeout)
				RustSyntaxNode condition = expression(tokens, index, arrow, tokenTree, fileContent);
				if(condition == null) {
					return List.of();
				}
				conditions.add(condition);
			}
			arms.add(new RustMacroArm(tokens.get(index), conditions, pattern, body));
			index = bodyEnd < tokens.size() && tokens.get(bodyEnd).kind() == SyntaxKind.COMMA ? bodyEnd + 1 : bodyEnd;
		}
		return hasOperation || cfgSelect ? arms : List.of();
	}

	//cfg_select! and std::cfg_select!
	private static boolean isCfgSelect(RustSyntaxNode macroCall, String fileContent) {
		RustAst.Path path = RustAst.cast(macroCall, RustAst.MacroCall.class).path();
		return path != null && path.segment() != null && RustFlattener.flatten(path.segment().syntax(), fileContent).equals(Constants.CFG_SELECT);
	}

	//a body in braces ends with them, also without a comma, and another body ends before the comma
	private static int bodyEnd(List<RustSyntaxNode> tokens, int bodyStart) {
		RustSyntaxNode first = tokens.get(bodyStart);
		if(first.kind() == SyntaxKind.TOKEN_TREE && first.firstChild().kind() == SyntaxKind.L_CURLY) {
			return bodyStart + 1;
		}
		int comma = indexOf(tokens, bodyStart, tokens.size(), SyntaxKind.COMMA);
		return comma != -1 ? comma : tokens.size();
	}

	private static int indexOf(List<RustSyntaxNode> tokens, int from, int to, SyntaxKind kind) {
		for(int i = from; i < to; i++) {
			if(tokens.get(i).kind() == kind) {
				return i;
			}
		}
		return -1;
	}

	//the arrow => or ->, whose characters are separate tokens in a token tree
	private static int arrow(List<RustSyntaxNode> tokens, int from, int to, SyntaxKind firstCharacter) {
		for(int i = from; i < to - 1; i++) {
			if(tokens.get(i).kind() == firstCharacter && tokens.get(i + 1).kind() == SyntaxKind.R_ANGLE && tokens.get(i).end() == tokens.get(i + 1).start()) {
				return i;
			}
		}
		return -1;
	}

	private static RustSyntaxNode expression(List<RustSyntaxNode> tokens, int from, int to, RustSyntaxNode tokenTree, String fileContent) {
		if(from >= to) {
			return null;
		}
		RustSyntaxNode list = RustMacroArguments.list(RustMacroArguments.CALL_PREFIX, tokens.get(from).start(), tokens.get(to - 1).end(), RustMacroArguments.CALL_SUFFIX,
				SyntaxKind.ARG_LIST, tokenTree, fileContent);
		if(list == null) {
			return null;
		}
		List<RustSyntaxNode> expressions = list.children().stream().filter(node -> !node.isToken() && RustAst.cast(node) instanceof RustAst.Expr).toList();
		return expressions.size() == 1 ? expressions.get(0) : null;
	}

	private static RustAst.LetStmt let(List<RustSyntaxNode> tokens, int from, int to, String suffix, RustSyntaxNode tokenTree, String fileContent) {
		return from < to ? RustAst.cast(RustMacroArguments.list(LET_PREFIX, tokens.get(from).start(), tokens.get(to - 1).end(), suffix, SyntaxKind.LET_STMT, tokenTree, fileContent),
				RustAst.LetStmt.class) : null;
	}
}
