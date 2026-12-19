package extension.base.lang.rust;

import static extension.base.lang.rust.SyntaxKind.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The parser API used by the grammar: it looks at the tokens of the {@link Input}, and records events (start a node, finish
 * it, add a token, report an error) that are turned into a tree afterwards. Ported from rust-analyzer
 * crates/parser/src/parser.rs and event.rs (MIT OR Apache-2.0).
 */
final class Parser {
	private static final int PARSER_STEP_LIMIT = 15_000_000;

	static final int EVENT_START = 0, EVENT_FINISH = 1, EVENT_TOKEN = 2, EVENT_FLOAT_SPLIT = 3, EVENT_ERROR = 4;

	private final Input input;
	private int pos;
	/** The events: their type, kind and data (the forward parent of a start, the raw tokens of a token, the error index). */
	private int[] eventTypes;
	private SyntaxKind[] eventKinds;
	private int[] eventData;
	private int eventCount;
	private final List<String> errors = new ArrayList<>();
	private int steps;

	Parser(Input input) {
		this.input = input;
		int capacity = Math.max(16, 2 * input.length());
		this.eventTypes = new int[capacity];
		this.eventKinds = new SyntaxKind[capacity];
		this.eventData = new int[capacity];
	}

	SyntaxKind current() {
		return nth(0);
	}

	SyntaxKind nth(int n) {
		if(steps >= PARSER_STEP_LIMIT) {
			throw new IllegalStateException("the parser seems stuck");
		}
		steps++;
		return input.kind(pos + n);
	}

	boolean at(SyntaxKind kind) {
		return nthAt(0, kind);
	}

	boolean nthAt(int n, SyntaxKind kind) {
		switch(kind) {
		case MINUSEQ: return atComposite2(n, MINUS, EQ);
		case THIN_ARROW: return atComposite2(n, MINUS, R_ANGLE);
		case COLON2: return atComposite2(n, COLON, COLON);
		case NEQ: return atComposite2(n, BANG, EQ);
		case DOT2: return atComposite2(n, DOT, DOT);
		case STAREQ: return atComposite2(n, STAR, EQ);
		case SLASHEQ: return atComposite2(n, SLASH, EQ);
		case AMP2: return atComposite2(n, AMP, AMP);
		case AMPEQ: return atComposite2(n, AMP, EQ);
		case PERCENTEQ: return atComposite2(n, PERCENT, EQ);
		case CARETEQ: return atComposite2(n, CARET, EQ);
		case PLUSEQ: return atComposite2(n, PLUS, EQ);
		case SHL: return atComposite2(n, L_ANGLE, L_ANGLE);
		case LTEQ: return atComposite2(n, L_ANGLE, EQ);
		case EQ2: return atComposite2(n, EQ, EQ);
		case FAT_ARROW: return atComposite2(n, EQ, R_ANGLE);
		case GTEQ: return atComposite2(n, R_ANGLE, EQ);
		case SHR: return atComposite2(n, R_ANGLE, R_ANGLE);
		case PIPEEQ: return atComposite2(n, PIPE, EQ);
		case PIPE2: return atComposite2(n, PIPE, PIPE);
		case DOT3: return atComposite3(n, DOT, DOT, DOT);
		case DOT2EQ: return atComposite3(n, DOT, DOT, EQ);
		case SHLEQ: return atComposite3(n, L_ANGLE, L_ANGLE, EQ);
		case SHREQ: return atComposite3(n, R_ANGLE, R_ANGLE, EQ);
		default: return input.kind(pos + n) == kind;
		}
	}

	boolean eat(SyntaxKind kind) {
		if(!at(kind)) {
			return false;
		}
		int rawTokens;
		switch(kind) {
		case MINUSEQ: case THIN_ARROW: case COLON2: case NEQ: case DOT2: case STAREQ: case SLASHEQ: case AMP2: case AMPEQ:
		case PERCENTEQ: case CARETEQ: case PLUSEQ: case SHL: case LTEQ: case EQ2: case FAT_ARROW: case GTEQ: case SHR:
		case PIPEEQ: case PIPE2:
			rawTokens = 2;
			break;
		case DOT3: case DOT2EQ: case SHLEQ: case SHREQ:
			rawTokens = 3;
			break;
		default:
			rawTokens = 1;
		}
		doBump(kind, rawTokens);
		return true;
	}

	boolean eatContextualKw(SyntaxKind kind) {
		if(!atContextualKw(kind)) {
			return false;
		}
		bumpRemap(kind);
		return true;
	}

	void bumpRemapAnyIdent() {
		if(!current().isAnyIdentifier()) {
			throw new IllegalStateException("expected an identifier: " + current());
		}
		bumpRemap(IDENT);
	}

	private boolean atComposite2(int n, SyntaxKind k1, SyntaxKind k2) {
		return input.kind(pos + n) == k1 && input.kind(pos + n + 1) == k2 && input.isJoint(pos + n);
	}

	private boolean atComposite3(int n, SyntaxKind k1, SyntaxKind k2, SyntaxKind k3) {
		return input.kind(pos + n) == k1 && input.kind(pos + n + 1) == k2 && input.kind(pos + n + 2) == k3
				&& input.isJoint(pos + n) && input.isJoint(pos + n + 1);
	}

	boolean atTs(TokenSet kinds) {
		return kinds.contains(current());
	}

	boolean atContextualKw(SyntaxKind keyword) {
		return input.contextualKind(pos) == keyword;
	}

	boolean nthAtContextualKw(int n, SyntaxKind keyword) {
		return input.contextualKind(pos + n) == keyword;
	}

	boolean nthAtContextualTs(int n, TokenSet kinds) {
		return kinds.contains(input.contextualKind(pos + n));
	}

	Marker start() {
		int position = eventCount;
		pushEvent(EVENT_START, TOMBSTONE, 0);
		return new Marker(position);
	}

	void bump(SyntaxKind kind) {
		if(!eat(kind)) {
			throw new IllegalStateException("expected " + kind + ", found " + current());
		}
	}

	void bumpAny() {
		SyntaxKind kind = nth(0);
		if(kind == EOF) {
			return;
		}
		doBump(kind, 1);
	}

	/** Splits a float into a field access: (whether it ends in a dot, the marker that replaces the given one). */
	Object[] splitFloat(Marker marker) {
		if(!at(FLOAT_NUMBER)) {
			throw new IllegalStateException();
		}
		boolean endsInDot = !input.isJoint(pos);
		if(!endsInDot) {
			Marker newMarker = start();
			eventKinds[marker.pos] = FIELD_EXPR;
			eventData[marker.pos] = newMarker.pos - marker.pos;
			marker = newMarker;
		}
		pos++;
		pushEvent(EVENT_FLOAT_SPLIT, null, endsInDot ? 1 : 0);
		return new Object[] {endsInDot, marker};
	}

	void bumpRemap(SyntaxKind kind) {
		if(nth(0) == EOF) {
			return;
		}
		doBump(kind, 1);
	}

	/** Starts a node with a builtin keyword, either the keyword or builtin # keyword; null if not at one. */
	Marker startBuiltinKw(SyntaxKind keyword) {
		if(at(keyword)) {
			Marker m = start();
			bump(keyword);
			return m;
		}
		if(atContextualKw(BUILTIN_KW) && nthAt(1, POUND) && nthAtContextualKw(2, keyword)) {
			Marker m = start();
			bumpRemap(BUILTIN_KW);
			bump(POUND);
			bumpRemap(keyword);
			return m;
		}
		return null;
	}

	boolean eatBuiltinKw(SyntaxKind keyword) {
		Marker m = startBuiltinKw(keyword);
		if(m != null) {
			m.abandon(this);
			return true;
		}
		return false;
	}

	boolean atBuiltinTs(TokenSet keywords) {
		return atTs(keywords) || (atContextualKw(BUILTIN_KW) && nthAt(1, POUND) && nthAtContextualTs(2, keywords));
	}

	void error(String message) {
		int index = errors.size();
		errors.add(message);
		pushEvent(EVENT_ERROR, null, index);
	}

	boolean expect(SyntaxKind kind) {
		if(eat(kind)) {
			return true;
		}
		error("expected " + kind);
		return false;
	}

	void errAndBump(String message) {
		Marker m = start();
		error(message);
		bumpAny();
		m.complete(this, ERROR);
	}

	boolean errRecover(String message, TokenSet recovery) {
		SyntaxKind current = current();
		if(current == L_CURLY || current == R_CURLY) {
			error(message);
			return true;
		}
		if(atTs(recovery)) {
			error(message);
			return true;
		}
		Marker m = start();
		error(message);
		bumpAny();
		m.complete(this, ERROR);
		return false;
	}

	private void doBump(SyntaxKind kind, int rawTokens) {
		pos += rawTokens;
		steps = 0;
		pushEvent(EVENT_TOKEN, kind, rawTokens);
	}

	private void pushEvent(int type, SyntaxKind kind, int data) {
		if(eventCount == eventTypes.length) {
			int capacity = eventCount * 2;
			eventTypes = Arrays.copyOf(eventTypes, capacity);
			eventKinds = Arrays.copyOf(eventKinds, capacity);
			eventData = Arrays.copyOf(eventData, capacity);
		}
		eventTypes[eventCount] = type;
		eventKinds[eventCount] = kind;
		eventData[eventCount] = data;
		eventCount++;
	}

	Edition currentEdition() {
		return input.edition(pos);
	}

	/** A node in progress: completed with a kind, or abandoned. */
	static final class Marker {
		final int pos;

		Marker(int pos) {
			this.pos = pos;
		}

		CompletedMarker complete(Parser p, SyntaxKind kind) {
			p.eventKinds[pos] = kind;
			p.pushEvent(EVENT_FINISH, null, 0);
			return new CompletedMarker(pos, p.eventCount, kind);
		}

		void abandon(Parser p) {
			if(pos == p.eventCount - 1) {
				if(p.eventTypes[pos] != EVENT_START || p.eventKinds[pos] != TOMBSTONE || p.eventData[pos] != 0) {
					throw new IllegalStateException();
				}
				p.eventCount--;
			}
		}
	}

	static final class CompletedMarker {
		private final int startPos;
		private final int endPos;
		private final SyntaxKind kind;

		CompletedMarker(int startPos, int endPos, SyntaxKind kind) {
			this.startPos = startPos;
			this.endPos = endPos;
			this.kind = kind;
		}

		/** A new node that starts before this one and becomes its parent. */
		Marker precede(Parser p) {
			Marker newPos = p.start();
			p.eventData[startPos] = newPos.pos - startPos;
			return newPos;
		}

		/** Extends this node to the left, to the start of the marker, which is dropped. */
		CompletedMarker extendTo(Parser p, Marker m) {
			p.eventData[m.pos] = startPos - m.pos;
			return this;
		}

		SyntaxKind kind() {
			return kind;
		}

		/** The kind of the last token of the node, or null. */
		SyntaxKind lastToken(Parser p) {
			for(int i = endPos - 1; i >= 0; i--) {
				if(p.eventTypes[i] == EVENT_TOKEN) {
					return p.eventKinds[i];
				}
			}
			return null;
		}
	}

	/** Turns the events into the output: forward parents are resolved and tombstones dropped (event.rs process). */
	Output finish() {
		Output output = new Output(eventCount);
		List<SyntaxKind> forwardParents = new ArrayList<>();
		for(int i = 0; i < eventCount; i++) {
			switch(eventTypes[i]) {
			case EVENT_START: {
				forwardParents.add(eventKinds[i]);
				int index = i;
				int forwardParent = eventData[i];
				while(forwardParent != 0) {
					index += forwardParent;
					if(eventTypes[index] != EVENT_START) {
						throw new IllegalStateException();
					}
					forwardParents.add(eventKinds[index]);
					forwardParent = eventData[index];
					//the parent is entered here, so it is replaced with a tombstone
					eventKinds[index] = TOMBSTONE;
					eventData[index] = 0;
				}
				for(int k = forwardParents.size() - 1; k >= 0; k--) {
					SyntaxKind kind = forwardParents.get(k);
					if(kind != TOMBSTONE) {
						output.enterNode(kind);
					}
				}
				forwardParents.clear();
				break;
			}
			case EVENT_FINISH:
				output.leaveNode();
				break;
			case EVENT_TOKEN:
				output.token(eventKinds[i], eventData[i]);
				break;
			case EVENT_FLOAT_SPLIT:
				output.floatSplitHack(eventData[i] != 0);
				if(eventTypes[i + 1] != EVENT_FINISH) {
					throw new IllegalStateException();
				}
				eventTypes[i + 1] = EVENT_START;
				eventKinds[i + 1] = TOMBSTONE;
				eventData[i + 1] = 0;
				break;
			default:
				output.error(errors.get(eventData[i]));
				break;
			}
		}
		return output;
	}
}
