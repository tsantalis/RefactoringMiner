package extension.base.lang.rust;

/**
 * The entry points of the parser for a whole text or token tree: a source file, the statements or items of a macro expansion,
 * a pattern, a type, an expression, or a meta item (cfg_attr). Ported from rust-analyzer crates/parser/src/lib.rs (MIT OR Apache-2.0).
 */
public enum TopEntryPoint {
	SOURCE_FILE, MACRO_STMTS, MACRO_ITEMS, PATTERN, TYPE, EXPR, META_ITEM
}
