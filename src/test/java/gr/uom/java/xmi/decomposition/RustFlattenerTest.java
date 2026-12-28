package gr.uom.java.xmi.decomposition;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import extension.base.lang.rust.RustParser;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;

public class RustFlattenerTest {

	//the first statement of the body of fn f() { … }, flattened
	private static String flatten(String statement) {
		String text = "fn f() {\n    " + statement + "\n}\n";
		RustSyntaxNode list = find(RustParser.parse(text).root, SyntaxKind.STMT_LIST);
		for(RustSyntaxNode child : list.children()) {
			if(!child.isToken()) {
				return RustFlattener.flatten(child, text);
			}
		}
		return null;
	}

	private static RustSyntaxNode find(RustSyntaxNode node, SyntaxKind kind) {
		if(node.kind() == kind) {
			return node;
		}
		for(RustSyntaxNode child : node.children()) {
			if(!child.isToken()) {
				RustSyntaxNode found = find(child, kind);
				if(found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static void assertCanonical(String statement) {
		assertEquals(statement, flatten(statement));
	}

	@Test
	public void lifetimesAndLabels() {
		assertCanonical("let s: &'a [u8] = x;");
		assertCanonical("let s: &'static [&'static str] = x;");
		assertCanonical("let s: &'a &'b T = x;");
		assertCanonical("let s: &'a (A, B) = x;");
		assertCanonical("let r: Ref<'a, T> = x;");
		assertCanonical("break 'search *v;");
		assertCanonical("break 'find (a, b);");
		assertCanonical("'outer: loop {}");
	}

	@Test
	public void keywordsAndBrackets() {
		assertCanonical("let b = &mut [0u8; 4];");
		assertCanonical("let p = x as *mut [u8];");
		assertCanonical("let p = y as *const [u8];");
		assertCanonical("let [a, b @ ..] = s;");
		assertCanonical("let n = f()? as u64;");
		assertCanonical("let p = x as *const Cell<T> as usize;");
		assertCanonical("let Some(x) = f()? else { return };");
		assertCanonical("let f: &dyn for<'b> Fn(&'b T) = g;");
		assertCanonical("let i: impl Iterator<Item = T> + use<'a> = x;");
		assertCanonical("let v = <S<'a> as Trait>::C;");
		assertCanonical("let e = &{ 1 };");
	}

	@Test
	public void patterns() {
		assertCanonical("if let A(_) | B { .. } | C = x {}");
		assertCanonical("match x { n @ 1..=9 => {} (a, b) => {} _ => {} }");
		assertCanonical("v.iter().find(|&&S { a, .. }| a > 0);");
	}

	//the attributes of a statement are not in its text, and neither is a #[cfg] in it, which is a preprocessor statement
	@Test
	public void attributesOfStatements() {
		assertEquals("log(p);", flatten("#[cfg(unix)]\n    log(p);"));
		assertEquals("a.b().c();", flatten("#[expect(deprecated)]\n    a.b().c();"));
		assertEquals("return f(a, c);", flatten("#[cfg(unix)]\n    return f(a, #[cfg(loom)] c);"));
		assertEquals("let x = match y { A => 1, _ => 2 };", flatten("let x = match y { #[cfg(unix)] A => 1, _ => 2 };"));
		assertCanonical("f(#[expect(deprecated)] a);");
	}

	@Test
	public void itemsInBodies() {
		assertCanonical("struct T { #[serde(skip)] a: u8 }");
		assertCanonical("struct S { pub(crate) a: L }");
		assertCanonical("macro_rules! m { () => {} }");
		assertCanonical("use std::{fmt, io::Read};");
		assertEquals("let m: Map<K, V> = x;", flatten("let m: Map<\n        K,\n        V,\n    > = x;"));
	}

	@Test
	public void unparsedTokenTreesKeepTheirSpacing() {
		assertCanonical("let s = info_span!(\"parse\", ?self, n = %name);");
		assertCanonical("let q = quote! {{ let x = #e; x }};");
		assertCanonical("let q = quote!({ .. });");
		assertEquals("let q = quote! { Builder::new().build() };", flatten("let q = quote! {\n        Builder::new()\n            .build()\n    };"));
		assertCanonical("let t = y.2.0;");
	}
}
