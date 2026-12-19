package extension.base.lang.rust.mbe;

/**
 * The style of a macro call: function-like (foo!(...)), attribute (#[foo]) or derive (#[derive(Foo)]). Ported from rust-analyzer
 * crates/mbe/src/macro_call_style.rs (MIT OR Apache-2.0).
 */
public enum MacroCallStyle {
	FN_LIKE, ATTR, DERIVE
}
