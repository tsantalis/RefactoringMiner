package extension.base.lang.rust;

import static extension.base.lang.rust.SyntaxKind.*;

/**
 * The glue between the lexer and the parser: the input of the parser from the lexed tokens, and the tree steps with the trivia
 * put back, comments attached to the item that follows. Ported from rust-analyzer crates/parser/src/shortcuts.rs (MIT OR Apache-2.0).
 */
public final class Shortcuts {
	/** The receiver of the tree steps: offsets are UTF-16 offsets of the text. */
	public interface Sink {
		void token(SyntaxKind kind, int start, int end);

		void enter(SyntaxKind kind);

		void exit();

		void error(String message, int position);
	}

	private Shortcuts() {
	}

	public static Input toInput(LexedStr lexed, Edition edition) {
		Input result = new Input(lexed.length());
		boolean wasJoint = false;
		for(int i = 0; i < lexed.length(); i++) {
			SyntaxKind kind = lexed.kind(i);
			if(kind.isTrivia()) {
				wasJoint = false;
			}
			else if(kind == IDENT) {
				SyntaxKind contextual = SyntaxKind.fromContextualKeyword(lexed.text(i), edition);
				result.pushIdent(contextual != null ? contextual : IDENT, edition);
			}
			else {
				if(wasJoint) {
					result.wasJoint();
				}
				result.push(kind, edition);
				//a float with a fractional part is joint, which tells the parser how to split it in a field access
				if(kind == FLOAT_NUMBER) {
					if(!lexed.text(i).endsWith(".")) {
						result.wasJoint();
					}
					else {
						wasJoint = false;
					}
				}
				else {
					wasJoint = true;
				}
			}
		}
		return result;
	}

	/** Sends the steps of the output with the trivia to the sink, and returns whether all tokens were used. */
	public static boolean intersperseTrivia(LexedStr lexed, Output output, Sink sink) {
		Builder builder = new Builder(lexed, sink);
		for(int i = 0; i < output.length(); i++) {
			switch(output.type(i)) {
			case Output.TOKEN:
				builder.token(output.kind(i), output.inputTokens(i));
				break;
			case Output.FLOAT_SPLIT:
				builder.floatSplit(output.endsInDot(i));
				break;
			case Output.ENTER:
				builder.enter(output.kind(i));
				break;
			case Output.EXIT:
				builder.exit();
				break;
			default:
				sink.error(output.errorMessage(i), lexed.textStart(builder.pos));
				break;
			}
		}
		State state = builder.state;
		builder.state = State.NORMAL;
		if(state != State.PENDING_EXIT) {
			throw new IllegalStateException("unbalanced tree");
		}
		builder.eatTrivias();
		sink.exit();
		return builder.pos == lexed.length();
	}

	private enum State {
		PENDING_ENTER, NORMAL, PENDING_EXIT
	}

	private static final class Builder {
		final LexedStr lexed;
		final Sink sink;
		int pos;
		State state = State.PENDING_ENTER;

		Builder(LexedStr lexed, Sink sink) {
			this.lexed = lexed;
			this.sink = sink;
		}

		private void leavePending() {
			State previous = state;
			state = State.NORMAL;
			if(previous == State.PENDING_ENTER) {
				throw new IllegalStateException();
			}
			if(previous == State.PENDING_EXIT) {
				sink.exit();
			}
		}

		void token(SyntaxKind kind, int tokens) {
			leavePending();
			eatTrivias();
			doToken(kind, tokens);
		}

		void floatSplit(boolean hasPseudoDot) {
			leavePending();
			eatTrivias();
			doFloatSplit(hasPseudoDot);
		}

		void enter(SyntaxKind kind) {
			State previous = state;
			state = State.NORMAL;
			if(previous == State.PENDING_ENTER) {
				//no previous node to attach trivia to
				sink.enter(kind);
				return;
			}
			if(previous == State.PENDING_EXIT) {
				sink.exit();
			}
			int trivias = 0;
			while(pos + trivias < lexed.length() && lexed.kind(pos + trivias).isTrivia()) {
				trivias++;
			}
			int attached = attachedTrivias(kind, trivias);
			eatNTrivias(trivias - attached);
			sink.enter(kind);
			eatNTrivias(attached);
		}

		void exit() {
			State previous = state;
			state = State.PENDING_EXIT;
			if(previous == State.PENDING_ENTER) {
				throw new IllegalStateException();
			}
			if(previous == State.PENDING_EXIT) {
				sink.exit();
			}
		}

		void eatTrivias() {
			while(pos < lexed.length()) {
				SyntaxKind kind = lexed.kind(pos);
				if(!kind.isTrivia()) {
					break;
				}
				doToken(kind, 1);
			}
		}

		private void eatNTrivias(int n) {
			for(int i = 0; i < n; i++) {
				doToken(lexed.kind(pos), 1);
			}
		}

		private void doToken(SyntaxKind kind, int tokens) {
			int start = lexed.textStart(pos);
			int end = lexed.textStart(pos + tokens);
			pos += tokens;
			sink.token(kind, start, end);
		}

		private void doFloatSplit(boolean hasPseudoDot) {
			int start = lexed.textStart(pos);
			String text = lexed.text(pos);
			int dot = text.indexOf('.');
			if(dot >= 0) {
				sink.enter(NAME_REF);
				sink.token(INT_NUMBER, start, start + dot);
				sink.exit();
				//the exit is moved up, the original one was removed when the events were processed
				sink.exit();
				sink.token(DOT, start + dot, start + dot + 1);
				if(hasPseudoDot) {
					state = State.NORMAL;
				}
				else {
					sink.enter(NAME_REF);
					sink.token(INT_NUMBER, start + dot + 1, start + text.length());
					sink.exit();
					//the parser creates an unbalanced start node, closed here
					state = State.PENDING_EXIT;
				}
			}
			else {
				//a float without a dot, like 1e0; rust-analyzer reports the token index as the position
				sink.error("illegal float literal", pos);
				sink.enter(ERROR);
				sink.token(FLOAT_NUMBER, start, start + text.length());
				sink.exit();
				sink.exit();
				state = hasPseudoDot ? State.NORMAL : State.PENDING_EXIT;
			}
			pos++;
		}

		/** The number of trivia tokens before the position that belong to a node of the kind: its doc comments (n_attached_trivias). */
		private int attachedTrivias(SyntaxKind kind, int trivias) {
			switch(kind) {
			case CONST: case ENUM: case FN: case IMPL: case MACRO_CALL: case MACRO_DEF: case MACRO_RULES: case MODULE: case RECORD_FIELD:
			case STATIC: case STRUCT: case TRAIT: case TUPLE_FIELD: case TYPE_ALIAS: case UNION: case USE: case VARIANT: case EXTERN_CRATE:
				break;
			default:
				return 0;
			}
			int result = 0;
			//the trivia from the node backwards
			for(int i = 0; i < trivias; i++) {
				int index = pos + trivias - 1 - i;
				SyntaxKind triviaKind = lexed.kind(index);
				String text = lexed.text(index);
				if(triviaKind == WHITESPACE && (text.contains("\n\n") || text.contains("\n\r\n"))) {
					//a doc comment before a blank line is still attached
					if(i + 1 < trivias) {
						int next = index - 1;
						if(lexed.kind(next) == COMMENT && isOuter(lexed.text(next))) {
							continue;
						}
					}
					break;
				}
				if(triviaKind == COMMENT) {
					if(isInner(text)) {
						break;
					}
					result = i + 1;
				}
			}
			return result;
		}
	}

	private static boolean isOuter(String text) {
		if(text.startsWith("////") || text.startsWith("/***")) {
			return false;
		}
		return text.startsWith("///") || text.startsWith("/**");
	}

	private static boolean isInner(String text) {
		return text.startsWith("//!") || text.startsWith("/*!");
	}
}
