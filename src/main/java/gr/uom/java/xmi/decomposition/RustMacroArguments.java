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
//arguments have the offsets and the text of the file, i.e., for their locations and their flattened text
public record RustMacroArguments(RustSyntaxNode open, RustSyntaxNode close, List<RustSyntaxNode> arguments, RustSyntaxNode repeat) {
	private static final String CALL_PREFIX = "fn f(){g(";
	private static final String CALL_SUFFIX = ");}";
	private static final String ARRAY_PREFIX = "fn f(){[";
	private static final String ARRAY_SUFFIX = "];}";
	private static final Map<RustSyntaxNode, Optional<RustMacroArguments>> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

	//the arguments of the macro call, or null when its token tree is not a list of expressions, i.e., the patterns of matches!(x, Some(_) | None) are expressions,
	//while the arms of tokio::select! { … } are not
	public static RustMacroArguments of(RustSyntaxNode macroCall, String fileContent) {
		Optional<RustMacroArguments> cached = CACHE.get(macroCall);
		if(cached == null) {
			cached = Optional.ofNullable(parse(macroCall, fileContent));
			CACHE.put(macroCall, cached);
		}
		return cached.orElse(null);
	}

	private static RustMacroArguments parse(RustSyntaxNode macroCall, String fileContent) {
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
		if(open == null || close == null || open == close || !open.isToken() || !close.isToken() || close.kind() == SyntaxKind.ERROR) {
			return null;
		}
		boolean array = open.kind() == SyntaxKind.L_BRACK;
		String prefix = array ? ARRAY_PREFIX : CALL_PREFIX;
		String suffix = array ? ARRAY_SUFFIX : CALL_SUFFIX;
		int innerStart = open.end();
		int innerEnd = close.start();
		if(innerStart < prefix.length() || innerEnd < innerStart) {
			return null;
		}
		StringBuilder text = new StringBuilder(innerEnd + suffix.length());
		text.append(" ".repeat(innerStart - prefix.length())).append(prefix).append(fileContent, innerStart, innerEnd).append(suffix);
		RustParser.Parse parse = RustParser.parse(text.toString());
		if(!parse.errors.isEmpty()) {
			return null;
		}
		RustSyntaxNode list = find(parse.root, array ? SyntaxKind.ARRAY_EXPR : SyntaxKind.ARG_LIST);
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
		return new RustMacroArguments(open, close, arguments, repeat);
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

	//the macro call is the call of the macro_rules! of a name, i.e., assert_eq for assert_eq!(a, b) and tokio::select for tokio::select! { … }
	public static String name(RustSyntaxNode macroCall, String fileContent) {
		RustAst.MacroCall call = RustAst.cast(macroCall, RustAst.MacroCall.class);
		if(call == null || call.path() == null) {
			return "";
		}
		return RustFlattener.flatten(call.path().syntax(), fileContent);
	}
}
