package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.CompletedMarker;
import extension.base.lang.rust.Parser.Marker;

/** Patterns: ported from rust-analyzer crates/parser/src/grammar/patterns.rs (MIT OR Apache-2.0). */
final class Patterns {
	private static final SyntaxKind[] RANGE_OPS = {DOT3, DOT2EQ, DOT2};

	private Patterns() {
	}

	/** A pattern list separated by pipes. */
	static void pattern(Parser p) {
		patternR(p, PAT_RECOVERY_SET);
	}

	static void patternSingle(Parser p) {
		patternSingleR(p, PAT_RECOVERY_SET);
	}

	static void patternTopR(Parser p, TokenSet recoverySet) {
		patternR(p, recoverySet);
	}

	private static void patternR(Parser p, TokenSet recoverySet) {
		Marker m = p.start();
		boolean hasLeadingPipe = p.eat(PIPE);
		patternSingleR(p, recoverySet);
		if(!p.at(PIPE) && !hasLeadingPipe) {
			m.abandon(p);
			return;
		}
		while(p.eat(PIPE)) {
			patternSingleR(p, recoverySet);
		}
		m.complete(p, OR_PAT);
	}

	private static void patternSingleR(Parser p, TokenSet recoverySet) {
		if(p.at(DOT2EQ)) {
			Marker m = p.start();
			p.bump(DOT2EQ);
			atomPat(p, recoverySet);
			m.complete(p, RANGE_PAT);
			return;
		}
		if(p.at(DOT2)) {
			Marker m = p.start();
			p.bump(DOT2);
			if(p.atTs(RANGE_PAT_END_FIRST)) {
				atomPat(p, recoverySet);
				m.complete(p, RANGE_PAT);
			}
			else {
				m.complete(p, REST_PAT);
			}
			return;
		}
		CompletedMarker lhs = atomPat(p, recoverySet);
		if(lhs != null) {
			for(SyntaxKind rangeOp : RANGE_OPS) {
				if(p.at(rangeOp)) {
					Marker m = lhs.precede(p);
					p.bump(rangeOp);
					//a half-open range pattern has no end
					switch(p.current()) {
					case EQ: case COMMA: case COLON: case R_PAREN: case R_CURLY: case R_BRACK: case IF_KW: case PIPE: case EOF:
						break;
					default:
						atomPat(p, recoverySet);
					}
					m.complete(p, RANGE_PAT);
					return;
				}
			}
		}
	}

	private static CompletedMarker builtinPat(Parser p) {
		Marker m = p.startBuiltinKw(DEREF_KW);
		if(m != null) {
			p.expect(L_PAREN);
			pattern(p);
			p.expect(R_PAREN);
			return m.complete(p, DEREF_PAT);
		}
		m = p.startBuiltinKw(CFG_KW);
		if(m != null) {
			p.expect(L_PAREN);
			Attributes.cfgPredicate(p);
			p.eat(COMMA);
			p.expect(R_PAREN);
			return m.complete(p, CFG_PRED_PAT);
		}
		return null;
	}

	private static CompletedMarker atomPat(Parser p, TokenSet recoverySet) {
		CompletedMarker builtin = builtinPat(p);
		if(builtin != null) {
			return builtin;
		}
		SyntaxKind current = p.current();
		if(current == BOX_KW) {
			return boxPat(p);
		}
		if(current == REF_KW || current == MUT_KW) {
			return identPat(p, true);
		}
		if(current == CONST_KW) {
			return constBlockPat(p);
		}
		if(current == IDENT) {
			SyntaxKind next = p.nth(1);
			if(next == L_PAREN || next == L_CURLY || next == BANG) {
				return pathOrMacroPat(p);
			}
			if(next == COLON && p.nthAt(1, COLON2)) {
				return pathOrMacroPat(p);
			}
			return identPat(p, true);
		}
		if(Paths.isPathStart(p)) {
			return pathOrMacroPat(p);
		}
		if(isLiteralPatStart(p)) {
			return literalPat(p);
		}
		switch(current) {
		case UNDERSCORE: return wildcardPat(p);
		case AMP: return refPat(p);
		case L_PAREN: return tuplePat(p);
		case L_BRACK: return slicePat(p);
		case BANG: return notNullPat(p);
		default:
			p.errRecover("expected pattern", recoverySet);
			return null;
		}
	}

	private static boolean isLiteralPatStart(Parser p) {
		return p.at(MINUS) && (p.nth(1) == INT_NUMBER || p.nth(1) == FLOAT_NUMBER) || p.atTs(LITERAL_FIRST);
	}

	private static CompletedMarker literalPat(Parser p) {
		Marker m = p.start();
		p.eat(MINUS);
		Expressions.literal(p);
		return m.complete(p, LITERAL_PAT);
	}

	private static CompletedMarker pathOrMacroPat(Parser p) {
		Marker m = p.start();
		Paths.exprPath(p);
		SyntaxKind kind;
		switch(p.current()) {
		case L_PAREN:
			tuplePatFields(p);
			kind = TUPLE_STRUCT_PAT;
			break;
		case L_CURLY:
			recordPatFieldList(p);
			kind = RECORD_PAT;
			break;
		case BANG:
			Items.macroCallAfterExcl(p);
			return m.complete(p, MACRO_CALL).precede(p).complete(p, MACRO_PAT);
		default:
			kind = PATH_PAT;
		}
		return m.complete(p, kind);
	}

	private static void tuplePatFields(Parser p) {
		p.bump(L_PAREN);
		patList(p, R_PAREN);
		p.expect(R_PAREN);
	}

	private static void recordPatField(Parser p) {
		SyntaxKind current = p.current();
		if((current == IDENT || current == INT_NUMBER) && p.nth(1) == COLON) {
			nameRefOrIndex(p);
			p.bump(COLON);
			pattern(p);
		}
		else if((current == IDENT || current == INT_NUMBER) && p.nth(1) == EQ) {
			nameRefOrIndex(p);
			p.errAndBump("expected `:`");
			pattern(p);
		}
		else if(current == BOX_KW) {
			boxPat(p);
		}
		else if(current == REF_KW || current == MUT_KW || current == IDENT) {
			identPat(p, false);
		}
		else {
			p.errAndBump("expected identifier");
		}
	}

	private static void recordPatFieldList(Parser p) {
		Marker m = p.start();
		p.bump(L_CURLY);
		while(!p.at(EOF) && !p.at(R_CURLY)) {
			Marker field = p.start();
			Attributes.outerAttrs(p);
			SyntaxKind current = p.current();
			if(current == DOT && p.at(DOT2)) {
				p.bump(DOT2);
				field.complete(p, REST_PAT);
			}
			else if(current == L_CURLY) {
				errorBlock(p, "expected ident");
				field.abandon(p);
			}
			else {
				recordPatField(p);
				field.complete(p, RECORD_PAT_FIELD);
			}
			if(!p.at(R_CURLY)) {
				p.expect(COMMA);
			}
		}
		p.expect(R_CURLY);
		m.complete(p, RECORD_PAT_FIELD_LIST);
	}

	private static CompletedMarker wildcardPat(Parser p) {
		Marker m = p.start();
		p.bump(UNDERSCORE);
		return m.complete(p, WILDCARD_PAT);
	}

	private static CompletedMarker refPat(Parser p) {
		Marker m = p.start();
		p.bump(AMP);
		p.eat(MUT_KW);
		patternSingle(p);
		return m.complete(p, REF_PAT);
	}

	private static CompletedMarker notNullPat(Parser p) {
		Marker m = p.start();
		p.bump(BANG);
		patternSingle(p);
		return m.complete(p, NOT_NULL);
	}

	private static CompletedMarker tuplePat(Parser p) {
		Marker m = p.start();
		p.bump(L_PAREN);
		boolean hasComma = false;
		boolean hasPat = false;
		boolean hasRest = false;
		if(p.eat(COMMA)) {
			p.error("expected pattern");
			hasComma = true;
		}
		while(!p.at(EOF) && !p.at(R_PAREN)) {
			hasPat = true;
			if(!p.atTs(PAT_TOP_FIRST)) {
				p.error("expected a pattern");
				break;
			}
			hasRest |= !p.at(DOT2EQ) && p.at(DOT2) && !RANGE_PAT_END_FIRST.contains(p.nth(2));
			pattern(p);
			if(!p.at(R_PAREN)) {
				hasComma = true;
				p.expect(COMMA);
			}
		}
		p.expect(R_PAREN);
		return m.complete(p, !hasComma && !hasRest && hasPat ? PAREN_PAT : TUPLE_PAT);
	}

	private static CompletedMarker slicePat(Parser p) {
		Marker m = p.start();
		p.bump(L_BRACK);
		patList(p, R_BRACK);
		p.expect(R_BRACK);
		return m.complete(p, SLICE_PAT);
	}

	private static void patList(Parser p, SyntaxKind ket) {
		while(!p.at(EOF) && !p.at(ket)) {
			pattern(p);
			if(!p.eat(COMMA)) {
				if(p.atTs(PAT_TOP_FIRST)) {
					p.error("expected " + COMMA + ", got " + p.current());
				}
				else {
					break;
				}
			}
		}
	}

	private static CompletedMarker identPat(Parser p, boolean withAt) {
		Marker m = p.start();
		p.eat(REF_KW);
		p.eat(MUT_KW);
		nameR(p, PAT_RECOVERY_SET);
		if(withAt && p.eat(AT)) {
			patternSingle(p);
		}
		return m.complete(p, IDENT_PAT);
	}

	private static CompletedMarker boxPat(Parser p) {
		Marker m = p.start();
		p.bump(BOX_KW);
		patternSingle(p);
		return m.complete(p, BOX_PAT);
	}

	private static CompletedMarker constBlockPat(Parser p) {
		Marker m = p.start();
		p.bump(CONST_KW);
		Expressions.blockExpr(p);
		return m.complete(p, CONST_BLOCK_PAT);
	}
}
