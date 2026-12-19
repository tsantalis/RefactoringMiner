package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.Marker;

/** Parameter lists of functions, function pointers and closures: ported from rust-analyzer crates/parser/src/grammar/params.rs (MIT OR Apache-2.0). */
final class Params {
	private Params() {
	}

	private enum Flavor {
		/** Includes trait functions; omitted parameter names are not supported. */
		FN_DEF, FN_POINTER, CLOSURE
	}

	static void paramListFnDef(Parser p) {
		list(p, Flavor.FN_DEF);
	}

	static void paramListFnPtr(Parser p) {
		list(p, Flavor.FN_POINTER);
	}

	static void paramListClosure(Parser p) {
		list(p, Flavor.CLOSURE);
	}

	private static void list(Parser p, Flavor flavor) {
		SyntaxKind bra = flavor == Flavor.CLOSURE ? PIPE : L_PAREN;
		SyntaxKind ket = flavor == Flavor.CLOSURE ? PIPE : R_PAREN;
		Marker listMarker = p.start();
		p.bump(bra);
		Marker paramMarker = null;
		if(flavor == Flavor.FN_DEF) {
			Marker m = p.start();
			Attributes.outerAttrs(p);
			paramMarker = optSelfParam(p, m);
		}
		TokenSet first = PARAM_FIRST.union(OUTER_ATTR_FIRST);
		while(!p.at(EOF) && !p.at(ket)) {
			Marker m;
			if(paramMarker != null) {
				m = paramMarker;
				paramMarker = null;
			}
			else {
				m = p.start();
				Attributes.outerAttrs(p);
			}
			if(!p.atTs(first)) {
				p.error("expected value parameter");
				m.abandon(p);
				if(p.eat(COMMA)) {
					continue;
				}
				break;
			}
			param(p, m, flavor);
			if(!p.eat(COMMA)) {
				if(p.atTs(first)) {
					p.error("expected `,`");
				}
				else {
					break;
				}
			}
		}
		if(paramMarker != null) {
			paramMarker.abandon(p);
		}
		p.expect(ket);
		listMarker.complete(p, PARAM_LIST);
	}

	private static void param(Parser p, Marker m, Flavor flavor) {
		if((flavor == Flavor.FN_DEF || flavor == Flavor.FN_POINTER) && p.eat(DOT3)) {
			//a variadic parameter
		}
		else if(flavor == Flavor.FN_DEF) {
			Patterns.pattern(p);
			if(!variadicParam(p)) {
				if(p.at(COLON)) {
					Types.ascription(p);
				}
				else {
					p.error("missing type for function parameter");
				}
			}
		}
		else if(flavor == Flavor.FN_POINTER) {
			if((p.at(IDENT) || p.at(UNDERSCORE)) && p.nth(1) == COLON && !p.nthAt(1, COLON2)) {
				Patterns.patternSingle(p);
				if(!variadicParam(p)) {
					if(p.at(COLON)) {
						Types.ascription(p);
					}
					else {
						p.error("missing type for function parameter");
					}
				}
			}
			else {
				Types.type_(p);
			}
		}
		else {
			Patterns.patternSingle(p);
			if(p.at(COLON) && !p.at(COLON2)) {
				Types.ascription(p);
			}
		}
		m.complete(p, PARAM);
	}

	private static boolean variadicParam(Parser p) {
		if(p.at(COLON) && p.nthAt(1, DOT3)) {
			p.bump(COLON);
			p.bump(DOT3);
			return true;
		}
		return false;
	}

	private static boolean isIsolatedSelf(Parser p, int n) {
		return p.nthAt(n, SELF_KW) && !p.nthAt(n + 1, COLON2);
	}

	/** Parses a self parameter with the marker and returns null, or returns the marker if there is none (Err in rust-analyzer). */
	private static Marker optSelfParam(Parser p, Marker m) {
		int selfPos = 0;
		if(p.at(MUT_KW)) {
			selfPos++;
		}
		if(isIsolatedSelf(p, selfPos)) {
			p.eat(MUT_KW);
			selfAsName(p);
			if(p.at(COLON)) {
				Types.ascription(p);
			}
		}
		else {
			if(!p.at(AMP)) {
				return m;
			}
			selfPos = 1;
			if(p.nthAt(selfPos, LIFETIME_IDENT)) {
				selfPos++;
			}
			if(p.nthAt(selfPos, MUT_KW)) {
				selfPos++;
			}
			if(!isIsolatedSelf(p, selfPos)) {
				return m;
			}
			p.bump(AMP);
			if(p.at(LIFETIME_IDENT)) {
				lifetime(p);
			}
			p.eat(MUT_KW);
			selfAsName(p);
		}
		m.complete(p, SELF_PARAM);
		if(!p.at(R_PAREN)) {
			p.expect(COMMA);
		}
		return null;
	}

	private static void selfAsName(Parser p) {
		Marker m = p.start();
		p.bump(SELF_KW);
		m.complete(p, NAME);
	}
}
