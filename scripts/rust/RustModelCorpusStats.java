import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import extension.base.lang.rust.*;
import extension.base.lang.rust.RustParser.Parse;
import static extension.base.lang.rust.SyntaxKind.*;

/**
 * Corpus counts of the Rust model spike (documentation/rust-model-spike.md).
 * Run: java -Xss16m -cp build/classes/java/main scripts/rust/RustModelCorpusStats.java <file with one .rs path per line>
 */
public class RustModelCorpusStats {
	static Map<String, Integer> c = new TreeMap<>();
	static Map<String, Integer> macros = new HashMap<>();
	static void inc(String k) { c.merge(k, 1, Integer::sum); }
	public static void main(String[] args) throws Exception {
		List<String> paths = Files.readAllLines(Paths.get(args[0]));
		for(String path : paths) {
			String text = new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
			Parse p = RustParser.parse(text, Edition.CURRENT);
			inc("files");
			Set<String> typeNames = new HashSet<>();
			collectTypes(p, p.root, typeNames);
			walk(p, p.root, typeNames, path.contains("/tests/") || path.contains("/benches/") || path.contains("/examples/"));
			comments(p, p.root);
		}
		c.forEach((k, v) -> System.out.println(k + "\t" + v));
		List<Map.Entry<String, Integer>> top = new ArrayList<>(macros.entrySet());
		top.sort((a, b) -> b.getValue() - a.getValue());
		StringBuilder sb = new StringBuilder("top macros:");
		for(int i = 0; i < 30 && i < top.size(); i++) sb.append(' ').append(top.get(i).getKey()).append('=').append(top.get(i).getValue());
		System.out.println(sb);
	}
	static RustSyntaxNode child(RustSyntaxNode n, SyntaxKind k) { for(RustSyntaxNode x : n.children()) if(x.kind() == k) return x; return null; }
	static boolean hasToken(RustSyntaxNode n, SyntaxKind k) { for(RustSyntaxNode x : n.children()) if(x.isToken() && x.kind() == k) return true; return false; }
	static String name(Parse p, RustSyntaxNode n) { RustSyntaxNode nm = child(n, NAME); return nm == null ? null : p.text(nm); }
	static void collectTypes(Parse p, RustSyntaxNode n, Set<String> names) {
		if(n.isToken()) return;
		if(n.kind() == STRUCT || n.kind() == ENUM || n.kind() == UNION || n.kind() == TRAIT || n.kind() == TYPE_ALIAS) { String s = name(p, n); if(s != null) names.add(s); }
		for(RustSyntaxNode x : n.children()) collectTypes(p, x, names);
	}
	static String lastSegment(Parse p, RustSyntaxNode type) {
		if(type == null) return null;
		String last = null;
		for(RustSyntaxNode t = type.firstToken(); t != null && t.start() < type.end(); t = t.nextToken()) {
			if(t.kind() == L_ANGLE) break;
			if(t.kind() == IDENT || t.kind() == SELF_TYPE_KW) last = p.text(t);
		}
		return last;
	}
	static List<RustSyntaxNode> types(RustSyntaxNode impl) {
		List<RustSyntaxNode> l = new ArrayList<>();
		for(RustSyntaxNode x : impl.children()) if(!x.isToken() && x.kind().toString().endsWith("_TYPE")) l.add(x);
		return l;
	}
	static String container(RustSyntaxNode n) {
		for(RustSyntaxNode a = n.parent(); a != null; a = a.parent()) {
			switch(a.kind()) {
			case IMPL: return "impl";
			case TRAIT: return "trait";
			case EXTERN_BLOCK: return "extern";
			case STMT_LIST: return "block";
			case MODULE: case SOURCE_FILE: return "module";
			default:
			}
		}
		return "module";
	}
	static void walk(Parse p, RustSyntaxNode n, Set<String> typeNames, boolean testFile) {
		if(n.isToken()) return;
		SyntaxKind k = n.kind();
		switch(k) {
		case STRUCT:
			inc("item struct " + (child(n, RECORD_FIELD_LIST) != null ? "record" : child(n, TUPLE_FIELD_LIST) != null ? "tuple" : "unit")); break;
		case ENUM: inc("item enum"); break;
		case VARIANT: inc("variant " + (child(n, RECORD_FIELD_LIST) != null ? "record" : child(n, TUPLE_FIELD_LIST) != null ? "tuple" : "unit")); break;
		case UNION: inc("item union"); break;
		case TRAIT: inc("item trait"); break;
		case TYPE_ALIAS: inc("item type alias (" + container(n) + ")"); break;
		case CONST: inc("item const (" + container(n) + ")"); break;
		case STATIC: inc("item static" + (hasToken(n, MUT_KW) ? " mut" : "")); break;
		case MODULE: inc("item mod " + (child(n, ITEM_LIST) != null ? "inline" : "file")); break;
		case MACRO_RULES: inc("item macro_rules"); break;
		case MACRO_DEF: inc("item macro 2.0"); break;
		case EXTERN_BLOCK: inc("item extern block"); break;
		case EXTERN_CRATE: inc("item extern crate"); break;
		case USE: inc("item use"); if(n.parent() != null && hasVisibility(n)) inc("item use pub (re-export)"); break;
		case USE_TREE: if(child(n, USE_TREE_LIST) == null) inc("use leaf path"); break;
		case USE_TREE_LIST: inc("use group {..}"); break;
		case IMPL: {
			List<RustSyntaxNode> ts = types(n);
			boolean isTrait = hasToken(n, FOR_KW);
			RustSyntaxNode self = isTrait ? (ts.size() > 1 ? ts.get(ts.size() - 1) : null) : (ts.isEmpty() ? null : ts.get(0));
			String sn = lastSegment(p, self);
			inc("impl " + (isTrait ? "trait" : "inherent") + (sn != null && typeNames.contains(sn) ? " (type in same file)" : " (type not in file)"));
			break;
		}
		case FN: {
			String cont = container(n);
			inc("fn in " + cont);
			if(cont.equals("impl") || cont.equals("trait")) {
				RustSyntaxNode params = child(n, PARAM_LIST);
				inc("fn in " + cont + (params != null && child(params, SELF_PARAM) != null ? " with self" : " without self"));
			}
			if(child(n, BLOCK_EXPR) == null) inc("fn without body (" + cont + ")");
			for(RustSyntaxNode x : n.children()) if(x.kind() == ATTR) { String t = p.text(x); if(t.startsWith("#[test]") || t.contains("::test")) inc("fn #[test]"); if(t.startsWith("#[cfg")) inc("fn with #[cfg]"); }
			RustSyntaxNode body = child(n, BLOCK_EXPR);
			if(body != null) {
				RustSyntaxNode list = child(body, STMT_LIST);
				if(list != null) {
					RustSyntaxNode last = null;
					for(RustSyntaxNode x : list.children()) if(!x.isToken() && x.kind() != ATTR) last = x;
					if(last == null) inc("fn body empty");
					else if(last.kind() == EXPR_STMT && child(last, RETURN_EXPR) != null) inc("fn body ends with return;");
					else if(last.kind() == RETURN_EXPR) inc("fn body ends with return (no ;)");
					else if(last.kind().toString().endsWith("_EXPR") && last.kind() != RETURN_EXPR) inc("fn body ends with tail expression " + (last.kind() == IF_EXPR || last.kind() == MATCH_EXPR || last.kind() == BLOCK_EXPR || last.kind() == LOOP_EXPR ? "(if/match/block/loop)" : "(other)"));
					else inc("fn body ends with statement");
				}
			}
			break;
		}
		case VISIBILITY: {
			String t = p.text(n).replace(" ", "");
			inc("visibility " + (t.equals("pub") ? "pub" : t.startsWith("pub(crate") ? "pub(crate)" : t.startsWith("pub(super") ? "pub(super)" : t.startsWith("pub(self") ? "pub(self)" : t.startsWith("pub(in") ? "pub(in path)" : t));
			break;
		}
		case MACRO_CALL: {
			RustSyntaxNode path = child(n, PATH);
			String nm = path == null ? "?" : p.text(path);
			nm = nm.substring(nm.lastIndexOf(':') + 1);
			macros.merge(nm, 1, Integer::sum);
			inc("macro call");
			RustSyntaxNode par = n.parent();
			inc("macro call in " + (par == null ? "?" : par.kind() == MACRO_EXPR ? "expression/statement" : par.kind() == SOURCE_FILE || par.kind() == ITEM_LIST || par.kind() == ASSOC_ITEM_LIST ? "item position" : par.kind() == MACRO_PAT ? "pattern" : par.kind() == MACRO_TYPE ? "type" : par.kind().toString()));
			break;
		}
		case LET_STMT: {
			inc("let");
			if(child(n, LET_ELSE) != null) inc("let-else");
			RustSyntaxNode pat = null;
			for(RustSyntaxNode x : n.children()) if(!x.isToken() && x.kind().toString().endsWith("_PAT")) { pat = x; break; }
			if(pat != null && pat.kind() != IDENT_PAT) inc("let with destructuring pattern");
			if(pat != null && pat.kind() == IDENT_PAT) {
				// shadowing: an earlier let in the same statement list binding the same name
				String nm = name(p, pat);
				for(RustSyntaxNode s = n.prevSibling(); s != null; s = s.prevSibling()) {
					if(s.kind() == LET_STMT) { RustSyntaxNode pp = null; for(RustSyntaxNode x : s.children()) if(x.kind() == IDENT_PAT) pp = x; if(pp != null && nm != null && nm.equals(name(p, pp))) { inc("let shadowing an earlier let of the same block"); break; } }
				}
			}
			break;
		}
		case CLOSURE_EXPR: inc("expr closure"); break;
		case TRY_EXPR: inc("expr ? (try)"); break;
		case MATCH_EXPR: inc("expr match"); break;
		case IF_EXPR: inc("expr if"); break;
		case LET_EXPR: inc("expr let (if let / while let / let chain)"); break;
		case LOOP_EXPR: inc("expr loop"); break;
		case WHILE_EXPR: inc("expr while"); break;
		case FOR_EXPR: inc("expr for"); break;
		case RETURN_EXPR: inc("expr return"); break;
		case RECORD_EXPR: inc("expr struct literal"); break;
		case METHOD_CALL_EXPR: inc("expr method call"); break;
		case CALL_EXPR: inc("expr call"); break;
		case ATTR: { String t = p.text(n).replace(" ", ""); if(t.startsWith("#[cfg(") || t.startsWith("#![cfg(")) inc("attr cfg"); if(t.startsWith("#[cfg_attr")) inc("attr cfg_attr"); if(t.startsWith("#[derive")) inc("attr derive"); break; }
		default:
		}
		// same-name fns in one scope (cfg variants)
		if(k == SOURCE_FILE || k == ITEM_LIST || k == ASSOC_ITEM_LIST) {
			Map<String, Integer> names = new HashMap<>();
			for(RustSyntaxNode x : n.children()) if(x.kind() == FN && name(p, x) != null) names.merge(name(p, x), 1, Integer::sum);
			for(int v : names.values()) if(v > 1) inc("same-name fns in one item list (variants) [groups]");
		}
		// trait impl method name collisions per self type within a file
		if(k == SOURCE_FILE || k == ITEM_LIST) {
			Map<String, Set<String>> methodsBySelf = new HashMap<>();
			Map<String, Integer> collisions = new HashMap<>();
			for(RustSyntaxNode x : n.children()) {
				if(x.kind() != IMPL) continue;
				List<RustSyntaxNode> ts = types(x);
				boolean isTrait = hasToken(x, FOR_KW);
				RustSyntaxNode self = isTrait ? (ts.size() > 1 ? ts.get(ts.size() - 1) : null) : (ts.isEmpty() ? null : ts.get(0));
				String sn = self == null ? null : p.text(self).replace(" ", "");
				RustSyntaxNode items = child(x, ASSOC_ITEM_LIST);
				if(sn == null || items == null) continue;
				Set<String> seen = methodsBySelf.computeIfAbsent(sn, z -> new HashSet<>());
				for(RustSyntaxNode m : items.children()) if(m.kind() == FN) { String mn = name(p, m); if(mn != null && !seen.add(mn)) inc("method name repeated across impl blocks of one self type (same file)"); }
			}
		}
		for(RustSyntaxNode x : n.children()) walk(p, x, typeNames, testFile);
	}
	static boolean hasVisibility(RustSyntaxNode n) { return child(n, VISIBILITY) != null; }
	static void comments(Parse p, RustSyntaxNode root) {
		// runs of consecutive // comments (not doc), tested as statements or items
		List<RustSyntaxNode> run = new ArrayList<>();
		for(RustSyntaxNode t = root.firstToken(); t != null; t = t.nextToken()) {
			if(t.kind() == COMMENT) {
				String s = p.text(t);
				if(s.startsWith("///") && !s.startsWith("////") || s.startsWith("//!") || s.startsWith("/**") && !s.startsWith("/***") || s.startsWith("/*!")) { inc("comment doc"); flush(p, run); continue; }
				inc("comment " + (s.startsWith("//") ? "line" : "block"));
				if(s.startsWith("//")) { run.add(t); continue; }
				flush(p, run);
				test(p, s.substring(2, Math.max(2, s.length() - 2)), "block");
			}
			else if(t.kind() == WHITESPACE && !p.text(t).contains("\n\n")) continue;
			else flush(p, run);
		}
		flush(p, run);
	}
	static void flush(Parse p, List<RustSyntaxNode> run) {
		if(run.isEmpty()) return;
		StringBuilder sb = new StringBuilder();
		for(RustSyntaxNode t : run) sb.append(p.text(t).substring(2)).append('\n');
		run.clear();
		test(p, sb.toString(), "line run");
	}
	static void test(Parse p, String code, String kind) {
		String trimmed = code.trim();
		if(trimmed.isEmpty() || !(trimmed.endsWith(";") || trimmed.endsWith("}") || trimmed.endsWith(","))) return;
		Parse asItems = RustParser.parse(code, Edition.CURRENT);
		if(asItems.errors.isEmpty() && hasItem(asItems.root)) { inc("commented-out code: items (" + kind + ")"); return; }
		Parse asStmts = RustParser.parse("fn __w() {\n" + code + "\n}", Edition.CURRENT);
		if(asStmts.errors.isEmpty()) inc("commented-out code: statements (" + kind + ")");
	}
	static boolean hasItem(RustSyntaxNode root) { for(RustSyntaxNode x : root.children()) if(!x.isToken()) return true; return false; }
}
