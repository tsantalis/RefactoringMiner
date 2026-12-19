package extension.base.lang.rust;

import java.util.Arrays;

/**
 * The input of the parser: the tokens without trivia, the contextual keyword of each identifier, and whether a token is
 * joint with the next one (no trivia between them), so that the parser can read >> as one token or two. Ported from
 * rust-analyzer crates/parser/src/input.rs (MIT OR Apache-2.0); one edition for all tokens, since the tokens come from one text.
 */
public final class Input {
	private SyntaxKind[] kinds;
	private SyntaxKind[] contextualKinds;
	private long[] joint;
	private int size;
	private final Edition edition;

	Input(int capacity, Edition edition) {
		capacity = Math.max(capacity, 16);
		this.kinds = new SyntaxKind[capacity];
		this.contextualKinds = new SyntaxKind[capacity];
		this.joint = new long[capacity / 64 + 1];
		this.edition = edition;
	}

	void push(SyntaxKind kind) {
		pushImpl(kind, SyntaxKind.EOF);
	}

	void pushIdent(SyntaxKind contextualKind) {
		pushImpl(SyntaxKind.IDENT, contextualKind);
	}

	/** Marks the last token as joint with the next one. */
	void wasJoint() {
		int n = size - 1;
		joint[n / 64] |= 1L << (n % 64);
	}

	private void pushImpl(SyntaxKind kind, SyntaxKind contextualKind) {
		if(size == kinds.length) {
			kinds = Arrays.copyOf(kinds, size * 2);
			contextualKinds = Arrays.copyOf(contextualKinds, size * 2);
		}
		if(size / 64 >= joint.length) {
			joint = Arrays.copyOf(joint, joint.length * 2);
		}
		kinds[size] = kind;
		contextualKinds[size] = contextualKind;
		size++;
	}

	SyntaxKind kind(int index) {
		return index < size ? kinds[index] : SyntaxKind.EOF;
	}

	SyntaxKind contextualKind(int index) {
		return index < size ? contextualKinds[index] : SyntaxKind.EOF;
	}

	Edition edition() {
		return edition;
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
