import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import extension.base.lang.rust.*;
import extension.base.lang.rust.RustParser.Parse;
import static extension.base.lang.rust.SyntaxKind.*;
/**
 * Item-position macro calls of the corpus whose name is a macro_rules! of the same file, of the same repository, or neither
 * (documentation/rust-model-spike.md). Run: java -Xss16m -cp build/classes/java/main scripts/rust/RustItemMacroCalls.java <file with one .rs path per line>
 */
public class RustItemMacroCalls {
	public static void main(String[] args) throws Exception {
		List<String> paths = Files.readAllLines(Paths.get(args[0]));
		Map<String, Set<String>> repoDefs = new HashMap<>();
		Map<String, Set<String>> fileDefs = new HashMap<>();
		Map<String, List<String>> calls = new HashMap<>();
		for(String path : paths) {
			String repo = path.replaceAll(".*/dl/([^/]+)/.*", "$1");
			Parse p = RustParser.parse(new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8), Edition.CURRENT);
			Set<String> defs = new HashSet<>(); List<String> cs = new ArrayList<>();
			walk(p, p.root, defs, cs);
			fileDefs.put(path, defs); calls.put(path, cs);
			repoDefs.computeIfAbsent(repo, k -> new HashSet<>()).addAll(defs);
		}
		int sameFile = 0, sameRepo = 0, other = 0; Map<String,Integer> others = new HashMap<>();
		for(String path : paths) {
			String repo = path.replaceAll(".*/dl/([^/]+)/.*", "$1");
			for(String c : calls.get(path)) {
				if(fileDefs.get(path).contains(c)) sameFile++;
				else if(repoDefs.get(repo).contains(c)) sameRepo++;
				else { other++; others.merge(c, 1, Integer::sum); }
			}
		}
		System.out.println("item-position calls: same file " + sameFile + ", same repo " + sameRepo + ", not found " + other);
		List<Map.Entry<String,Integer>> l = new ArrayList<>(others.entrySet()); l.sort((a,b)->b.getValue()-a.getValue());
		System.out.println(l.subList(0, Math.min(15, l.size())));
	}
	static void walk(Parse p, RustSyntaxNode n, Set<String> defs, List<String> calls) {
		if(n.isToken()) return;
		if(n.kind() == MACRO_RULES) for(RustSyntaxNode x : n.children()) if(x.kind() == NAME) defs.add(p.text(x));
		if(n.kind() == MACRO_CALL && n.parent() != null && (n.parent().kind() == SOURCE_FILE || n.parent().kind() == ITEM_LIST || n.parent().kind() == ASSOC_ITEM_LIST)) {
			for(RustSyntaxNode x : n.children()) if(x.kind() == PATH) { String t = p.text(x); calls.add(t.substring(t.lastIndexOf(':') + 1)); }
		}
		for(RustSyntaxNode x : n.children()) walk(p, x, defs, calls);
	}
}
