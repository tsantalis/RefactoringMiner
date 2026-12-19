package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.CompletedMarker;
import extension.base.lang.rust.Parser.Marker;

/** Paths: ported from rust-analyzer crates/parser/src/grammar/paths.rs (MIT OR Apache-2.0). */
final class Paths {
	private Paths() {
	}

	enum Mode {
		USE, ATTR, TYPE, EXPR, VIS
	}

	static boolean isPathStart(Parser p) {
		return isUsePathStart(p) || p.at(L_ANGLE) || p.at(SELF_TYPE_KW);
	}

	static boolean isUsePathStart(Parser p) {
		SyntaxKind current = p.current();
		switch(current) {
		case IDENT: case SELF_KW: case SUPER_KW: case CRATE_KW:
			return true;
		case COLON:
			return p.at(COLON2);
		default:
			return false;
		}
	}

	static void usePath(Parser p) {
		path(p, Mode.USE);
	}

	static void visPath(Parser p) {
		path(p, Mode.VIS);
	}

	static void attrPath(Parser p) {
		path(p, Mode.ATTR);
	}

	static void typePath(Parser p) {
		path(p, Mode.TYPE);
	}

	static void exprPath(Parser p) {
		path(p, Mode.EXPR);
	}

	static CompletedMarker typePathForQualifier(Parser p, CompletedMarker qual) {
		return pathForQualifier(p, Mode.TYPE, qual);
	}

	private static CompletedMarker path(Parser p, Mode mode) {
		Marker path = p.start();
		if(pathSegment(p, mode, true) == null) {
			path.abandon(p);
			return null;
		}
		CompletedMarker qual = path.complete(p, PATH);
		return pathForQualifier(p, mode, qual);
	}

	private static CompletedMarker pathForQualifier(Parser p, Mode mode, CompletedMarker qual) {
		while(true) {
			boolean useTree = mode == Mode.USE && (p.nth(2) == STAR || p.nth(2) == L_CURLY);
			if(p.at(COLON2) && !useTree) {
				Marker path = qual.precede(p);
				p.bump(COLON2);
				pathSegment(p, mode, false);
				qual = path.complete(p, PATH);
			}
			else {
				return qual;
			}
		}
	}

	private static CompletedMarker pathSegment(Parser p, Mode mode, boolean first) {
		Marker m = p.start();
		if(first && p.at(L_ANGLE)) {
			Marker anchor = p.start();
			p.bump(L_ANGLE);
			Types.type_(p);
			if(p.eat(AS_KW)) {
				if(isUsePathStart(p)) {
					Types.pathTypeBounds(p, true);
				}
				else {
					p.error("expected a trait");
				}
			}
			p.expect(R_ANGLE);
			anchor.complete(p, TYPE_ANCHOR);
			if(!p.at(COLON2)) {
				p.error("expected `::`");
			}
		}
		else {
			boolean empty = first ? !p.eat(COLON2) : true;
			if(p.atTs(PATH_NAME_REF_KINDS)) {
				nameRefModPath(p);
				optPathArgs(p, mode);
			}
			else {
				TokenSet recoverSet;
				switch(mode) {
				case USE:
					recoverSet = ITEM_RECOVERY_SET;
					break;
				case ATTR:
					recoverSet = ITEM_RECOVERY_SET.union(TokenSet.of(R_BRACK, EQ, POUND));
					break;
				case VIS:
					recoverSet = ITEM_RECOVERY_SET.union(TokenSet.of(R_PAREN));
					break;
				case TYPE:
					recoverSet = TYPE_PATH_SEGMENT_RECOVERY_SET;
					break;
				default:
					recoverSet = EXPR_PATH_SEGMENT_RECOVERY_SET;
					break;
				}
				empty &= p.errRecover("expected identifier, `self`, `super`, `crate`, or `Self`", recoverSet);
				if(empty) {
					m.abandon(p);
					return null;
				}
			}
		}
		return m.complete(p, PATH_SEGMENT);
	}

	static void optPathTypeArgs(Parser p) {
		Marker m;
		if(p.at(COLON2) && (p.nth(2) == L_ANGLE || p.nth(2) == L_PAREN)) {
			m = p.start();
			p.bump(COLON2);
		}
		else if((p.current() == L_ANGLE && p.nth(1) != EQ) || p.current() == L_PAREN) {
			m = p.start();
		}
		else {
			return;
		}
		SyntaxKind current = p.current();
		if(current == L_ANGLE) {
			delimited(p, L_ANGLE, R_ANGLE, COMMA, "expected generic argument", GENERIC_ARG_FIRST, GenericArgs::genericArg);
			m.complete(p, GENERIC_ARG_LIST);
		}
		else if(p.nthAt(1, DOT2)) {
			p.bump(L_PAREN);
			p.bump(DOT2);
			p.expect(R_PAREN);
			m.complete(p, RETURN_TYPE_SYNTAX);
		}
		else {
			delimited(p, L_PAREN, R_PAREN, COMMA, "expected type", TYPE_FIRST, q -> {
				boolean progress = TYPE_FIRST.contains(q.current());
				GenericArgs.typeArg(q);
				return progress;
			});
			m.complete(p, PARENTHESIZED_ARG_LIST);
			optRetType(p);
		}
	}

	private static void optPathArgs(Parser p, Mode mode) {
		if(mode == Mode.TYPE) {
			optPathTypeArgs(p);
		}
		else if(mode == Mode.EXPR) {
			GenericArgs.optGenericArgListExpr(p);
		}
	}
}
