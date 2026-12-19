package extension.base.lang.rust;

/**
 * The entry points of the parser for a prefix of a token tree, which the macro matcher uses for the fragments ($v:vis, $b:block,
 * $s:stmt, $p:pat_param, $p:pat, $t:ty, $e:expr, $p:path, $i:item, $m:meta): the parser stops where the fragment ends and leaves
 * the rest. Ported from rust-analyzer crates/parser/src/lib.rs and grammar.rs (MIT OR Apache-2.0).
 */
public enum PrefixEntryPoint {
	VIS, BLOCK, STMT, PAT, PAT_TOP, TY, EXPR, PATH, ITEM, META_ITEM;

	/** The name of the entry point in rust-analyzer's Debug form, as in its error messages (PatTop, MetaItem). */
	public String debugName() {
		StringBuilder sb = new StringBuilder();
		for(String part : name().split("_")) {
			sb.append(part.charAt(0)).append(part.substring(1).toLowerCase());
		}
		return sb.toString();
	}

	/** The output of the parser for the longest prefix of the input that is a fragment of this kind. */
	public Output parse(Input input) {
		Parser p = new Parser(input);
		switch(this) {
		case VIS: Grammar.optVisibility(p, false); break;
		case BLOCK: Expressions.blockExpr(p); break;
		case STMT: Expressions.stmt(p, Expressions.Semicolon.FORBIDDEN); break;
		case PAT: Patterns.patternSingle(p); break;
		case PAT_TOP: Patterns.pattern(p); break;
		case TY: Types.type_(p); break;
		case EXPR: Expressions.expr(p); break;
		case PATH: Paths.typePath(p); break;
		//isInExtern=true only allows `safe fn`, with no ambiguity
		case ITEM: Items.itemOrMacro(p, true, true); break;
		default: Attributes.meta(p); break;
		}
		return p.finish();
	}
}
