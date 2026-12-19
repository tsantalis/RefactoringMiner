package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.CompletedMarker;
import extension.base.lang.rust.Parser.Marker;

/** Generic arguments: ported from rust-analyzer crates/parser/src/grammar/generic_args.rs (MIT OR Apache-2.0). */
final class GenericArgs {
	private GenericArgs() {
	}

	static void optGenericArgListExpr(Parser p) {
		Marker m;
		if(p.at(COLON2) && p.nth(2) == L_ANGLE) {
			m = p.start();
			p.bump(COLON2);
		}
		else {
			return;
		}
		delimited(p, L_ANGLE, R_ANGLE, COMMA, "expected generic argument", GENERIC_ARG_FIRST, GenericArgs::genericArg);
		m.complete(p, GENERIC_ARG_LIST);
	}

	static boolean genericArg(Parser p) {
		SyntaxKind current = p.current();
		if(current == LIFETIME_IDENT && !p.nthAt(1, PLUS)) {
			lifetimeArg(p);
		}
		else if(current == L_CURLY || current == TRUE_KW || current == FALSE_KW || current == MINUS) {
			constArg(p);
		}
		else if(current.isLiteral()) {
			constArg(p);
		}
		else if(current == IDENT && !p.currentEdition().atLeast2018() && Types.isDynWeak(p)) {
			typeArg(p);
		}
		else if(PATH_NAME_REF_KINDS.contains(current)) {
			Marker m = p.start();
			nameRefModPath(p);
			Paths.optPathTypeArgs(p);
			SyntaxKind next = p.current();
			if(next == EQ) {
				p.bumpAny();
				if(TYPE_FIRST.contains(p.current())) {
					Types.type_(p);
				}
				else if(p.atTs(GENERIC_ARG_RECOVERY_SET)) {
					p.error("missing associated item binding");
				}
				else {
					constArg(p);
				}
				m.complete(p, ASSOC_TYPE_ARG);
			}
			else if(next == COLON && !p.at(COLON2)) {
				GenericParams.bounds(p);
				m.complete(p, ASSOC_TYPE_ARG);
			}
			else {
				CompletedMarker path = m.complete(p, PATH_SEGMENT).precede(p).complete(p, PATH);
				path = Paths.typePathForQualifier(p, path);
				CompletedMarker type;
				if(p.at(BANG) && !p.at(NEQ)) {
					Marker call = path.precede(p);
					Items.macroCallAfterExcl(p);
					type = call.complete(p, MACRO_CALL).precede(p).complete(p, MACRO_TYPE);
				}
				else {
					type = path.precede(p).complete(p, PATH_TYPE);
				}
				Types.optTypeBoundsAsDynTraitType(p, type).precede(p).complete(p, TYPE_ARG);
			}
		}
		else if(p.atTs(TYPE_FIRST)) {
			typeArg(p);
		}
		else {
			return false;
		}
		return true;
	}

	private static void lifetimeArg(Parser p) {
		Marker m = p.start();
		lifetime(p);
		m.complete(p, LIFETIME_ARG);
	}

	static void constArgExpr(Parser p) {
		SyntaxKind current = p.current();
		if(current == L_CURLY) {
			Expressions.blockExpr(p);
		}
		else if(current.isLiteral()) {
			Expressions.literal(p);
		}
		else if(current == TRUE_KW || current == FALSE_KW) {
			Expressions.literal(p);
		}
		else if(current == MINUS) {
			Marker lm = p.start();
			p.bump(MINUS);
			Expressions.literal(p);
			lm.complete(p, PREFIX_EXPR);
		}
		else if(Paths.isPathStart(p)) {
			Marker lm = p.start();
			Paths.exprPath(p);
			lm.complete(p, PATH_EXPR);
		}
		else {
			p.errRecover("expected a generic const argument", GENERIC_ARG_RECOVERY_SET);
		}
	}

	static void constArg(Parser p) {
		Marker m = p.start();
		constArgExpr(p);
		m.complete(p, CONST_ARG);
	}

	static void typeArg(Parser p) {
		Marker m = p.start();
		Types.type_(p);
		m.complete(p, TYPE_ARG);
	}
}
