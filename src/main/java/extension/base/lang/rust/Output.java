package extension.base.lang.rust;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The output of the parser, the steps that build the tree without trivia: ported from rust-analyzer crates/parser/src/output.rs
 * (MIT OR Apache-2.0).
 */
public final class Output {
	public static final int TOKEN = 0, ENTER = 1, EXIT = 2, FLOAT_SPLIT = 3, ERROR = 4;

	private int[] types;
	private SyntaxKind[] kinds;
	/** The input tokens of a token step, whether a float split ends in a dot, or the error index. */
	private int[] data;
	private int size;
	private final List<String> errors = new ArrayList<>();

	Output(int capacity) {
		capacity = Math.max(capacity, 16);
		types = new int[capacity];
		kinds = new SyntaxKind[capacity];
		data = new int[capacity];
	}

	public int length() {
		return size;
	}

	public int type(int i) {
		return types[i];
	}

	public SyntaxKind kind(int i) {
		return kinds[i];
	}

	/** The number of input tokens of a token step. */
	public int inputTokens(int i) {
		return data[i];
	}

	public boolean endsInDot(int i) {
		return data[i] != 0;
	}

	public String errorMessage(int i) {
		return errors.get(data[i]);
	}

	private void push(int type, SyntaxKind kind, int value) {
		if(size == types.length) {
			types = Arrays.copyOf(types, size * 2);
			kinds = Arrays.copyOf(kinds, size * 2);
			data = Arrays.copyOf(data, size * 2);
		}
		types[size] = type;
		kinds[size] = kind;
		data[size] = value;
		size++;
	}

	void token(SyntaxKind kind, int inputTokens) {
		push(TOKEN, kind, inputTokens);
	}

	void floatSplitHack(boolean endsInDot) {
		push(FLOAT_SPLIT, null, endsInDot ? 1 : 0);
	}

	void enterNode(SyntaxKind kind) {
		push(ENTER, kind, 0);
	}

	void leaveNode() {
		push(EXIT, null, 0);
	}

	void error(String message) {
		push(ERROR, null, errors.size());
		errors.add(message);
	}
}
