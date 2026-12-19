package extension.base.lang.rust;

/** A set of token kinds, a bit set over their ordinals: ported from rust-analyzer crates/parser/src/token_set.rs (MIT OR Apache-2.0). */
final class TokenSet {
	static final TokenSet EMPTY = new TokenSet(0, 0, 0);
	private static final int LAST_TOKEN_KIND = SyntaxKind.SHEBANG.ordinal();

	private final long bits0, bits1, bits2;

	private TokenSet(long bits0, long bits1, long bits2) {
		this.bits0 = bits0;
		this.bits1 = bits1;
		this.bits2 = bits2;
	}

	static TokenSet of(SyntaxKind... kinds) {
		long[] bits = new long[3];
		for(SyntaxKind kind : kinds) {
			int ordinal = kind.ordinal();
			if(ordinal > LAST_TOKEN_KIND) {
				throw new IllegalArgumentException("Expected a token SyntaxKind: " + kind);
			}
			bits[ordinal / 64] |= 1L << (ordinal % 64);
		}
		return new TokenSet(bits[0], bits[1], bits[2]);
	}

	TokenSet union(TokenSet other) {
		return new TokenSet(bits0 | other.bits0, bits1 | other.bits1, bits2 | other.bits2);
	}

	boolean contains(SyntaxKind kind) {
		int ordinal = kind.ordinal();
		if(ordinal > LAST_TOKEN_KIND) {
			return false;
		}
		long bits = ordinal < 64 ? bits0 : ordinal < 128 ? bits1 : bits2;
		return (bits & (1L << (ordinal % 64))) != 0;
	}
}
