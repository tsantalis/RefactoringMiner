package extension.base.lang.rust;

import java.util.Arrays;

/**
 * The input of the parser: the tokens without trivia, the contextual keyword of each identifier, the edition of each token,
 * and whether a token is joint with the next one (no trivia between them), so that the parser can read >> as one token or two.
 * Ported from rust-analyzer crates/parser/src/input.rs (MIT OR Apache-2.0). The tokens of a text have the edition of the text;
 * the tokens of a macro expansion have the editions of the code they come from.
 */
public final class Input {
	private SyntaxKind[] kinds;
	private SyntaxKind[] contextualKinds;
	private Edition[] editions;
	private long[] joint;
	private int size;

	public Input(int capacity) {
		capacity = Math.max(capacity, 16);
		this.kinds = new SyntaxKind[capacity];
		this.contextualKinds = new SyntaxKind[capacity];
		this.editions = new Edition[capacity];
		this.joint = new long[capacity / 64 + 1];
	}

	public void push(SyntaxKind kind, Edition edition) {
		pushImpl(kind, SyntaxKind.EOF, edition);
	}

	/** An identifier, with its contextual keyword kind (IDENT if it is none). */
	public void pushIdent(SyntaxKind contextualKind, Edition edition) {
		pushImpl(SyntaxKind.IDENT, contextualKind, edition);
	}

	/** Marks the last token as joint with the next one. */
	public void wasJoint() {
		int n = size - 1;
		joint[n / 64] |= 1L << (n % 64);
	}

	private void pushImpl(SyntaxKind kind, SyntaxKind contextualKind, Edition edition) {
		if(size == kinds.length) {
			kinds = Arrays.copyOf(kinds, size * 2);
			contextualKinds = Arrays.copyOf(contextualKinds, size * 2);
			editions = Arrays.copyOf(editions, size * 2);
		}
		if(size / 64 >= joint.length) {
			joint = Arrays.copyOf(joint, joint.length * 2);
		}
		kinds[size] = kind;
		contextualKinds[size] = contextualKind;
		editions[size] = edition;
		size++;
	}

	SyntaxKind kind(int index) {
		return index < size ? kinds[index] : SyntaxKind.EOF;
	}

	SyntaxKind contextualKind(int index) {
		return index < size ? contextualKinds[index] : SyntaxKind.EOF;
	}

	/** The edition of the token at the index; past the end, the edition of the last token (rust-analyzer would panic). */
	Edition edition(int index) {
		if(size == 0) {
			return Edition.CURRENT;
		}
		return editions[Math.min(index, size - 1)];
	}

	boolean isJoint(int n) {
		if(n / 64 >= joint.length) {
			return false;
		}
		return (joint[n / 64] & (1L << (n % 64))) != 0;
	}

	public int length() {
		return size;
	}
}
