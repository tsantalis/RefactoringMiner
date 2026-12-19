package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.CompletedMarker;
import extension.base.lang.rust.Parser.Marker;

/** Types: ported from rust-analyzer crates/parser/src/grammar/types.rs (MIT OR Apache-2.0). */
final class Types {
	private Types() {
	}

	static void type_(Parser p) {
		typeWithBoundsCond(p, true);
	}

	static void typeNoBounds(Parser p) {
		typeWithBoundsCond(p, false);
	}

	private static void typeWithBoundsCond(Parser p, boolean allowBounds) {
		if(patternType(p)) {
			return;
		}
		SyntaxKind current = p.current();
		switch(current) {
		case L_PAREN: parenOrTupleType(p); return;
		case BANG: neverType(p); return;
		case STAR: ptrType(p); return;
		case L_BRACK: arrayOrSliceType(p); return;
		case AMP: refType(p); return;
		case UNDERSCORE: inferType(p); return;
		case FN_KW: case UNSAFE_KW: case EXTERN_KW: fnPtrType(p); return;
		case FOR_KW: forType(p, allowBounds); return;
		case IMPL_KW: implTraitType(p); return;
		case DYN_KW: dynTraitType(p); return;
		case L_ANGLE: pathTypeBounds(p, allowBounds); return;
		default:
			break;
		}
		if(current == IDENT && !p.currentEdition().atLeast2018() && isDynWeak(p)) {
			dynTraitTypeWeak(p);
		}
		else if(Paths.isPathStart(p)) {
			pathOrMacroType(p, allowBounds);
		}
		else if(current == LIFETIME_IDENT && p.nthAt(1, PLUS)) {
			bareDynTraitType(p);
		}
		else if(current == L_CURLY) {
			p.errRecover("expected type, found `{`", TYPE_RECOVERY_SET);
		}
		else {
			p.errRecover("expected type", TYPE_RECOVERY_SET);
		}
	}

	static boolean isDynWeak(Parser p) {
		if(!p.atContextualKw(DYN_KW)) {
			return false;
		}
		SyntaxKind la = p.nth(1);
		//the second condition is always true in rust-analyzer too
		return WEAK_DYN_PATH_FIRST.contains(la) && (la != COLON || la != L_ANGLE);
	}

	static void ascription(Parser p) {
		p.bump(COLON);
		if(p.at(EQ)) {
			p.error("missing type");
			return;
		}
		type_(p);
	}

	private static void parenOrTupleType(Parser p) {
		Marker m = p.start();
		p.bump(L_PAREN);
		int types = 0;
		boolean trailingComma = false;
		while(!p.at(EOF) && !p.at(R_PAREN)) {
			types++;
			type_(p);
			if(p.eat(COMMA)) {
				trailingComma = true;
			}
			else {
				trailingComma = false;
				break;
			}
		}
		p.expect(R_PAREN);
		m.complete(p, types == 1 && !trailingComma ? PAREN_TYPE : TUPLE_TYPE);
	}

	private static void neverType(Parser p) {
		Marker m = p.start();
		p.bump(BANG);
		m.complete(p, NEVER_TYPE);
	}

	private static void ptrType(Parser p) {
		Marker m = p.start();
		p.bump(STAR);
		SyntaxKind current = p.current();
		if(current == MUT_KW || current == CONST_KW) {
			p.bumpAny();
		}
		else {
			p.error("expected mut or const in raw pointer type (use `*mut T` or `*const T` as appropriate)");
		}
		typeNoBounds(p);
		m.complete(p, PTR_TYPE);
	}

	private static void arrayOrSliceType(Parser p) {
		Marker m = p.start();
		p.bump(L_BRACK);
		type_(p);
		SyntaxKind kind;
		SyntaxKind current = p.current();
		if(current == R_BRACK) {
			p.bump(R_BRACK);
			kind = SLICE_TYPE;
		}
		else if(current == SEMICOLON) {
			p.bump(SEMICOLON);
			Marker arg = p.start();
			Expressions.expr(p);
			arg.complete(p, CONST_ARG);
			p.expect(R_BRACK);
			kind = ARRAY_TYPE;
		}
		else {
			p.error("expected `;` or `]`");
			kind = SLICE_TYPE;
		}
		m.complete(p, kind);
	}

	private static void refType(Parser p) {
		Marker m = p.start();
		p.bump(AMP);
		if(p.at(LIFETIME_IDENT)) {
			lifetime(p);
		}
		p.eat(MUT_KW);
		typeNoBounds(p);
		m.complete(p, REF_TYPE);
	}

	private static void inferType(Parser p) {
		Marker m = p.start();
		p.bump(UNDERSCORE);
		m.complete(p, INFER_TYPE);
	}

	private static void fnPtrType(Parser p) {
		Marker m = p.start();
		p.eat(UNSAFE_KW);
		if(p.at(EXTERN_KW)) {
			abi(p);
		}
		if(!p.eat(FN_KW)) {
			m.abandon(p);
			p.error("expected `fn`");
			return;
		}
		if(p.at(L_PAREN)) {
			Params.paramListFnPtr(p);
		}
		else {
			p.error("expected parameters");
		}
		optRetType(p);
		m.complete(p, FN_PTR_TYPE);
	}

	static void forBinder(Parser p) {
		Marker m = p.start();
		p.bump(FOR_KW);
		if(p.at(L_ANGLE)) {
			GenericParams.genericParamList(p);
		}
		else {
			p.error("expected `<`");
		}
		m.complete(p, FOR_BINDER);
	}

	static void forType(Parser p, boolean allowBounds) {
		Marker m = p.start();
		forBinder(p);
		SyntaxKind current = p.current();
		if(current != FN_KW && current != UNSAFE_KW && current != EXTERN_KW && !Paths.isUsePathStart(p)) {
			p.error("expected a function pointer or path");
		}
		typeNoBounds(p);
		CompletedMarker completed = m.complete(p, FOR_TYPE);
		if(allowBounds) {
			optTypeBoundsAsDynTraitType(p, completed);
		}
	}

	private static void implTraitType(Parser p) {
		Marker m = p.start();
		p.bump(IMPL_KW);
		GenericParams.boundsWithoutColon(p);
		m.complete(p, IMPL_TRAIT_TYPE);
	}

	private static void dynTraitType(Parser p) {
		Marker m = p.start();
		p.bump(DYN_KW);
		GenericParams.boundsWithoutColon(p);
		m.complete(p, DYN_TRAIT_TYPE);
	}

	private static void dynTraitTypeWeak(Parser p) {
		Marker m = p.start();
		p.bumpRemap(DYN_KW);
		GenericParams.boundsWithoutColon(p);
		m.complete(p, DYN_TRAIT_TYPE);
	}

	private static void bareDynTraitType(Parser p) {
		Marker m = p.start();
		GenericParams.boundsWithoutColon(p);
		m.complete(p, DYN_TRAIT_TYPE);
	}

	private static void pathOrMacroType(Parser p, boolean allowBounds) {
		Marker r = p.start();
		Marker m = p.start();
		Paths.typePath(p);
		SyntaxKind kind;
		if(p.at(BANG) && !p.at(NEQ)) {
			Items.macroCallAfterExcl(p);
			m.complete(p, MACRO_CALL);
			kind = MACRO_TYPE;
		}
		else {
			m.abandon(p);
			kind = PATH_TYPE;
		}
		CompletedMarker path = r.complete(p, kind);
		if(allowBounds) {
			optTypeBoundsAsDynTraitType(p, path);
		}
	}

	static void pathTypeBounds(Parser p, boolean allowBounds) {
		Marker m = p.start();
		Paths.typePath(p);
		CompletedMarker path = m.complete(p, PATH_TYPE);
		if(allowBounds) {
			optTypeBoundsAsDynTraitType(p, path);
		}
	}

	/** Turns a PATH_TYPE or FOR_TYPE into a DYN_TRAIT_TYPE with a TYPE_BOUND_LIST when bounds follow. */
	static CompletedMarker optTypeBoundsAsDynTraitType(Parser p, CompletedMarker typeMarker) {
		if(!p.at(PLUS)) {
			return typeMarker;
		}
		if(typeMarker.kind() == MACRO_TYPE) {
			return typeMarker;
		}
		CompletedMarker bound = typeMarker.precede(p).complete(p, TYPE_BOUND);
		Marker m = bound.precede(p);
		p.eat(PLUS);
		CompletedMarker list = GenericParams.boundsWithoutColonM(p, m);
		return list.precede(p).complete(p, DYN_TRAIT_TYPE);
	}

	private static boolean patternType(Parser p) {
		Marker m = p.startBuiltinKw(PATTERN_TYPE_KW);
		if(m == null) {
			return false;
		}
		p.expect(L_PAREN);
		type_(p);
		if(!p.eatContextualKw(IS_KW)) {
			p.error("expected `is`");
		}
		Patterns.pattern(p);
		p.expect(R_PAREN);
		m.complete(p, PATTERN_TYPE);
		return true;
	}
}
