package extension.base.lang.rust.tt;

/**
 * Whether a punctuation can join with the next token into a compound token; ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). ALONE: followed by whitespace, a non-doc
 * comment or the end; JOINT: followed by a punctuation; JOINT_HIDDEN: followed by an identifier, a lifetime, a literal, a
 * delimiter or a doc comment (joint for printing, but not visible to procedural macros).
 */
public enum Spacing {
	ALONE, JOINT, JOINT_HIDDEN
}
