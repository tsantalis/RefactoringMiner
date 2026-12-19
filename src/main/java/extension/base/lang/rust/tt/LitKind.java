package extension.base.lang.rust.tt;

/** The kind of a literal, with the number of # of a raw string; ported from rust-analyzer crates/tt/src/leaf_types.rs (MIT OR Apache-2.0). */
public record LitKind(Tag tag, int hashes) {
	public enum Tag {
		BYTE("Byte"), CHAR("Char"), INTEGER("Integer"), FLOAT("Float"), STR("Str"), STR_RAW("StrRaw"), BYTE_STR("ByteStr"),
		BYTE_STR_RAW("ByteStrRaw"), C_STR("CStr"), C_STR_RAW("CStrRaw"), ERR("Err");

		private final String debugName;

		Tag(String debugName) {
			this.debugName = debugName;
		}
	}

	public static final LitKind BYTE = new LitKind(Tag.BYTE, 0);
	public static final LitKind CHAR = new LitKind(Tag.CHAR, 0);
	public static final LitKind INTEGER = new LitKind(Tag.INTEGER, 0);
	public static final LitKind FLOAT = new LitKind(Tag.FLOAT, 0);
	public static final LitKind STR = new LitKind(Tag.STR, 0);
	public static final LitKind BYTE_STR = new LitKind(Tag.BYTE_STR, 0);
	public static final LitKind C_STR = new LitKind(Tag.C_STR, 0);
	public static final LitKind ERR = new LitKind(Tag.ERR, 0);

	public static LitKind strRaw(int hashes) {
		return new LitKind(Tag.STR_RAW, hashes);
	}

	public static LitKind byteStrRaw(int hashes) {
		return new LitKind(Tag.BYTE_STR_RAW, hashes);
	}

	public static LitKind cStrRaw(int hashes) {
		return new LitKind(Tag.C_STR_RAW, hashes);
	}

	public boolean isRaw() {
		return tag == Tag.STR_RAW || tag == Tag.BYTE_STR_RAW || tag == Tag.C_STR_RAW;
	}

	/** The form of {:?}: Integer, StrRaw(1), Err(()). */
	@Override
	public String toString() {
		if(isRaw()) {
			return tag.debugName + "(" + hashes + ")";
		}
		return tag == Tag.ERR ? "Err(())" : tag.debugName;
	}
}
