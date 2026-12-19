package extension.base.lang.rust.tt;

/**
 * The id of the syntax node that a span is relative to: ported from rust-analyzer crates/span/src/ast_id.rs (MIT OR
 * Apache-2.0), where it packs the kind of the node, a hash of the node and its index among the nodes of that hash. The
 * kind is kept as its name.
 */
public record ErasedFileAstId(String kind, int hash, int index) {
	/** The id of the root node of a file. */
	public static final ErasedFileAstId ROOT = new ErasedFileAstId("Root", 0, 0);
	/** The id of the spans of the syntax node fixups. */
	public static final ErasedFileAstId FIXUP = new ErasedFileAstId("Fixup", 0, 0);
	/** The id of the syntax nodes that must not be mapped down. */
	public static final ErasedFileAstId NO_DOWNMAP = new ErasedFileAstId("NoDownmap", 0, 0);

	/** The form of `{:#?}`: Root[0000, 0]. */
	@Override
	public String toString() {
		return kind + "[" + String.format("%04X", hash & 0xFFFF) + ", " + index + "]";
	}
}
