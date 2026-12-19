package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.CompletedMarker;
import extension.base.lang.rust.Parser.Marker;

/** Generic parameters, bounds and where clauses: ported from rust-analyzer crates/parser/src/grammar/generic_params.rs (MIT OR Apache-2.0). */
final class GenericParams {
	private GenericParams() {
	}

	static void optGenericParamList(Parser p) {
		if(p.at(L_ANGLE)) {
			genericParamList(p);
		}
	}

	static void genericParamList(Parser p) {
		Marker m = p.start();
		delimited(p, L_ANGLE, R_ANGLE, COMMA, "expected generic parameter", GENERIC_PARAM_FIRST.union(OUTER_ATTR_FIRST), q -> {
			Marker param = q.start();
			Attributes.outerAttrs(q);
			return genericParam(q, param);
		});
		m.complete(p, GENERIC_PARAM_LIST);
	}

	private static boolean genericParam(Parser p, Marker m) {
		SyntaxKind current = p.current();
		if(current == LIFETIME_IDENT) {
			lifetimeParam(p, m);
		}
		else if(current == IDENT) {
			typeParam(p, m);
		}
		else if(current == CONST_KW) {
			constParam(p, m);
		}
		else {
			m.abandon(p);
			p.errAndBump("expected generic parameter");
			return false;
		}
		return true;
	}

	private static void lifetimeParam(Parser p, Marker m) {
		lifetime(p);
		if(p.eat(COLON)) {
			lifetimeBounds(p);
		}
		m.complete(p, LIFETIME_PARAM);
	}

	private static void typeParam(Parser p, Marker m) {
		name(p);
		if(p.at(COLON)) {
			bounds(p);
		}
		if(p.at(EQ)) {
			p.bump(EQ);
			Types.type_(p);
		}
		m.complete(p, TYPE_PARAM);
	}

	private static void constParam(Parser p, Marker m) {
		p.bump(CONST_KW);
		name(p);
		if(p.at(COLON)) {
			Types.ascription(p);
		}
		else {
			p.error("missing type for const parameter");
		}
		if(p.eat(EQ)) {
			GenericArgs.constArg(p);
		}
		m.complete(p, CONST_PARAM);
	}

	private static void lifetimeBounds(Parser p) {
		Marker marker = p.start();
		while(true) {
			SyntaxKind current = p.current();
			if(current != LIFETIME_IDENT && current != R_ANGLE && current != COMMA) {
				p.error("expected lifetime");
			}
			if(!typeBound(p)) {
				break;
			}
			if(!p.eat(PLUS)) {
				break;
			}
		}
		marker.complete(p, TYPE_BOUND_LIST);
	}

	static void bounds(Parser p) {
		p.expect(COLON);
		boundsWithoutColon(p);
	}

	static void boundsWithoutColon(Parser p) {
		Marker m = p.start();
		boundsWithoutColonM(p, m);
	}

	static CompletedMarker boundsWithoutColonM(Parser p, Marker marker) {
		while(typeBound(p)) {
			if(!p.eat(PLUS)) {
				break;
			}
		}
		return marker.complete(p, TYPE_BOUND_LIST);
	}

	private static boolean typeBound(Parser p) {
		Marker m = p.start();
		boolean hasParen = p.eat(L_PAREN);
		SyntaxKind current = p.current();
		if(current == LIFETIME_IDENT) {
			lifetime(p);
		}
		else if(current == FOR_KW) {
			Types.forBinder(p);
			if(!pathTypeBound(p)) {
				m.abandon(p);
				return false;
			}
		}
		else if(current == USE_KW && p.nthAt(1, L_ANGLE)) {
			p.bumpAny();
			Marker args = p.start();
			delimited(p, L_ANGLE, R_ANGLE, COMMA, "expected identifier or lifetime", TokenSet.of(SELF_TYPE_KW, IDENT, LIFETIME_IDENT), q -> {
				if(q.at(LIFETIME_IDENT)) {
					lifetime(q);
				}
				else {
					nameRefOrUpperSelf(q);
				}
				return true;
			});
			args.complete(p, USE_BOUND_GENERIC_ARGS);
		}
		else {
			if(!pathTypeBound(p)) {
				m.abandon(p);
				return false;
			}
		}
		if(hasParen) {
			p.expect(R_PAREN);
		}
		m.complete(p, TYPE_BOUND);
		return true;
	}

	/** A path bound with its modifiers; false if there is no path (Err in rust-analyzer). */
	private static boolean pathTypeBound(Parser p) {
		if(p.eat(TILDE)) {
			p.expect(CONST_KW);
		}
		else if(p.eat(L_BRACK)) {
			p.expect(CONST_KW);
			p.expect(R_BRACK);
		}
		else {
			p.eat(CONST_KW);
		}
		p.eat(ASYNC_KW);
		p.eat(QUESTION);
		if(Paths.isUsePathStart(p)) {
			Types.pathTypeBounds(p, false);
			if(p.at(BANG)) {
				Marker m = p.start();
				p.bump(BANG);
				p.error("unexpected `!` in type path, macro calls are not allowed here");
				if(p.atTs(TokenSet.of(L_CURLY, L_BRACK, L_PAREN))) {
					Items.tokenTree(p);
				}
				m.complete(p, ERROR);
			}
			return true;
		}
		return false;
	}

	static void optWhereClause(Parser p) {
		if(!p.at(WHERE_KW)) {
			return;
		}
		Marker m = p.start();
		p.bump(WHERE_KW);
		while(isWherePredicate(p)) {
			wherePredicate(p);
			boolean comma = p.eat(COMMA);
			SyntaxKind current = p.current();
			if(current == L_CURLY || current == SEMICOLON || current == EQ) {
				break;
			}
			if(!comma) {
				p.error("expected comma");
			}
		}
		m.complete(p, WHERE_CLAUSE);
	}

	private static boolean isWherePredicate(Parser p) {
		SyntaxKind current = p.current();
		if(current == LIFETIME_IDENT) {
			return true;
		}
		if(current == IMPL_KW) {
			return false;
		}
		return TYPE_FIRST.contains(current);
	}

	private static void wherePredicate(Parser p) {
		Marker m = p.start();
		SyntaxKind current = p.current();
		if(current == LIFETIME_IDENT) {
			lifetime(p);
			if(p.at(COLON)) {
				bounds(p);
			}
			else {
				p.error("expected colon");
			}
		}
		else if(current == IMPL_KW) {
			p.error("expected lifetime or type");
		}
		else {
			if(p.at(FOR_KW)) {
				Types.forBinder(p);
			}
			Types.type_(p);
			if(p.at(COLON)) {
				bounds(p);
			}
			else {
				p.error("expected colon");
			}
		}
		m.complete(p, WHERE_PRED);
	}
}
