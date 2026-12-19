package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.Marker;

/**
 * Items: ported from rust-analyzer crates/parser/src/grammar/items.rs and items/adt.rs, consts.rs, traits.rs, use_item.rs
 * (MIT OR Apache-2.0).
 */
final class Items {
	private static final SyntaxKind[] NOT_A_QUALIFIED_PATH_NEXT = {POUND, R_ANGLE, CONST_KW};

	private Items() {
	}

	static void modContents(Parser p, boolean stopOnRCurly) {
		Attributes.innerAttrs(p);
		while(!(p.at(EOF) || (p.at(R_CURLY) && stopOnRCurly))) {
			itemOrMacro(p, stopOnRCurly, true);
		}
	}

	static void itemOrMacro(Parser p, boolean stopOnRCurly, boolean isInExtern) {
		Marker m = p.start();
		Attributes.outerAttrs(p);
		m = optItem(p, m, isInExtern);
		if(m == null) {
			if(p.at(SEMICOLON)) {
				p.errAndBump("expected item, found `;`\nconsider removing this semicolon");
			}
			return;
		}
		if(Paths.isUsePathStart(p)) {
			Paths.usePath(p);
			if(p.at(BANG)) {
				macroCall(p, m);
				return;
			}
			m.complete(p, ERROR);
			p.error("expected an item");
			return;
		}
		m.abandon(p);
		SyntaxKind current = p.current();
		if(current == L_CURLY) {
			errorBlock(p, "expected an item");
		}
		else if(current == R_CURLY && !stopOnRCurly) {
			Marker e = p.start();
			p.error("unmatched `}`");
			p.bump(R_CURLY);
			e.complete(p, ERROR);
		}
		else if(current == EOF || current == R_CURLY) {
			p.error("expected an item");
		}
		else if(current == LET_KW) {
			errorLetStmt(p, "expected an item");
		}
		else {
			p.errAndBump("expected an item");
		}
	}

	/** Parses an item and completes the marker, returning null; returns the marker if there is no item (Err in rust-analyzer). */
	static Marker optItem(Parser p, Marker m, boolean isInExtern) {
		boolean hasVisibility = optVisibility(p, false);
		m = optItemWithoutModifiers(p, m);
		if(m == null) {
			return null;
		}
		boolean hasMods = false;
		boolean hasExtern = false;

		if(p.at(IMPL_KW) && p.nth(1) == L_PAREN
				&& (((p.nth(2) == CRATE_KW || p.nth(2) == SUPER_KW || p.nth(2) == SELF_KW) && p.nth(3) == R_PAREN) || p.nth(2) == IN_KW)) {
			Marker restriction = p.start();
			p.bump(IMPL_KW);
			if(!optVisibilityInner(p, false)) {
				p.error("expected an impl restriction");
			}
			restriction.complete(p, IMPL_RESTRICTION);
			hasMods = true;
		}
		if(p.eat(FINAL_KW)) {
			hasMods = true;
		}
		if(p.at(CONST_KW) && p.nth(1) != L_CURLY) {
			p.eat(CONST_KW);
			hasMods = true;
		}
		if(p.at(ASYNC_KW)) {
			SyntaxKind next = p.nth(1);
			if(!(next == L_CURLY || next == GEN_KW || next == MOVE_KW || next == PIPE) || (next == GEN_KW && p.nth(2) == FN_KW)) {
				p.eat(ASYNC_KW);
				hasMods = true;
			}
		}
		if(p.at(GEN_KW) && p.nth(1) == FN_KW) {
			p.eat(GEN_KW);
			hasMods = true;
		}
		if(p.at(UNSAFE_KW) && p.nth(1) != L_CURLY) {
			p.eat(UNSAFE_KW);
			hasMods = true;
		}
		if(isInExtern && p.atContextualKw(SAFE_KW)) {
			p.eatContextualKw(SAFE_KW);
			hasMods = true;
		}
		if(p.at(EXTERN_KW)) {
			hasExtern = true;
			hasMods = true;
			abi(p);
		}
		if(p.atContextualKw(AUTO_KW) && p.nth(1) == TRAIT_KW) {
			p.bumpRemap(AUTO_KW);
			hasMods = true;
		}
		if(p.atContextualKw(DEFAULT_KW)) {
			SyntaxKind next = p.nth(1);
			if(next == FN_KW || next == TYPE_KW || next == CONST_KW || next == IMPL_KW) {
				p.bumpRemap(DEFAULT_KW);
				hasMods = true;
			}
			else if(next == UNSAFE_KW && (p.nth(2) == IMPL_KW || p.nth(2) == FN_KW)) {
				p.bumpRemap(DEFAULT_KW);
				p.bump(UNSAFE_KW);
				hasMods = true;
			}
			else if(next == ASYNC_KW && (p.nthAt(2, FN_KW) || (p.nthAt(2, UNSAFE_KW) && p.nthAt(3, FN_KW)))) {
				p.bumpRemap(DEFAULT_KW);
				p.bump(ASYNC_KW);
				p.eat(UNSAFE_KW);
				hasMods = true;
			}
		}

		SyntaxKind current = p.current();
		if(current == FN_KW) {
			fn(p, m);
		}
		else if(current == CONST_KW && p.nth(1) != L_CURLY) {
			konst(p, m);
		}
		else if(current == STATIC_KW && (p.nth(1) == IDENT || p.nth(1) == UNDERSCORE || p.nth(1) == MUT_KW)) {
			static_(p, m);
		}
		else if(current == TRAIT_KW) {
			trait(p, m);
		}
		else if(current == IMPL_KW) {
			impl(p, m);
		}
		else if(current == TYPE_KW && p.nth(1) == CONST_KW) {
			konst(p, m);
		}
		else if(current == TYPE_KW) {
			typeAlias(p, m);
		}
		else if(current == L_CURLY && hasExtern) {
			externItemList(p);
			m.complete(p, EXTERN_BLOCK);
		}
		else if(hasVisibility || hasMods) {
			if(hasMods) {
				p.error("expected fn, trait or impl");
			}
			else {
				p.error("expected an item");
			}
			m.complete(p, ERROR);
		}
		else {
			return m;
		}
		return null;
	}

	private static Marker optItemWithoutModifiers(Parser p, Marker m) {
		SyntaxKind la = p.nth(1);
		SyntaxKind current = p.current();
		if(current == EXTERN_KW && la == CRATE_KW) {
			externCrate(p, m);
		}
		else if(current == USE_KW) {
			use(p, m);
		}
		else if(current == MOD_KW) {
			modItem(p, m);
		}
		else if(current == TYPE_KW && la == CONST_KW) {
			konst(p, m);
		}
		else if(current == TYPE_KW) {
			typeAlias(p, m);
		}
		else if(current == STRUCT_KW) {
			strukt(p, m);
		}
		else if(current == ENUM_KW) {
			enum_(p, m);
		}
		else if(current == IDENT && p.atContextualKw(UNION_KW) && p.nth(1) == IDENT) {
			union(p, m);
		}
		else if(current == MACRO_KW) {
			macroDef(p, m);
		}
		else if(current == IDENT && p.atContextualKw(MACRO_RULES_KW) && p.nthAt(1, BANG) && p.nthAt(2, IDENT)) {
			macroRules(p, m);
		}
		else if(current == CONST_KW && (la == IDENT || la == UNDERSCORE || la == MUT_KW)) {
			konst(p, m);
		}
		else if(current == STATIC_KW && (la == IDENT || la == UNDERSCORE || la == MUT_KW)) {
			static_(p, m);
		}
		else if(p.eatBuiltinKw(GLOBAL_ASM_KW)) {
			Expressions.parseAsmExpr(p, m);
		}
		else {
			return m;
		}
		return null;
	}

	private static void externCrate(Parser p, Marker m) {
		p.bump(EXTERN_KW);
		p.bump(CRATE_KW);
		nameRefOrSelf(p);
		optRename(p);
		p.expect(SEMICOLON);
		m.complete(p, EXTERN_CRATE);
	}

	static void modItem(Parser p, Marker m) {
		p.bump(MOD_KW);
		name(p);
		if(p.at(L_CURLY)) {
			itemList(p);
		}
		else if(!p.eat(SEMICOLON)) {
			p.error("expected `;` or `{`");
		}
		m.complete(p, MODULE);
	}

	private static void typeAlias(Parser p, Marker m) {
		p.bump(TYPE_KW);
		name(p);
		GenericParams.optGenericParamList(p);
		if(p.at(COLON)) {
			GenericParams.bounds(p);
		}
		GenericParams.optWhereClause(p);
		if(p.eat(EQ)) {
			Types.type_(p);
		}
		GenericParams.optWhereClause(p);
		p.expect(SEMICOLON);
		m.complete(p, TYPE_ALIAS);
	}

	static void itemList(Parser p) {
		Marker m = p.start();
		p.bump(L_CURLY);
		modContents(p, true);
		p.expect(R_CURLY);
		m.complete(p, ITEM_LIST);
	}

	static void externItemList(Parser p) {
		Marker m = p.start();
		p.bump(L_CURLY);
		modContents(p, true);
		p.expect(R_CURLY);
		m.complete(p, EXTERN_ITEM_LIST);
	}

	private static void macroRules(Parser p, Marker m) {
		p.bumpRemap(MACRO_RULES_KW);
		p.expect(BANG);
		name(p);
		SyntaxKind current = p.current();
		if(current == L_BRACK || current == L_PAREN) {
			tokenTree(p);
			p.expect(SEMICOLON);
		}
		else if(current == L_CURLY) {
			tokenTree(p);
		}
		else {
			p.error("expected `{`, `[`, `(`");
		}
		m.complete(p, MACRO_RULES);
	}

	private static void macroDef(Parser p, Marker m) {
		p.expect(MACRO_KW);
		nameR(p, ITEM_RECOVERY_SET);
		if(p.at(L_CURLY)) {
			tokenTree(p);
		}
		else if(p.at(L_PAREN)) {
			tokenTree(p);
			SyntaxKind current = p.current();
			if(current == L_CURLY || current == L_BRACK || current == L_PAREN) {
				tokenTree(p);
			}
			else {
				p.error("expected `{`, `[`, `(`");
			}
		}
		else {
			p.error("unmatched `(`");
		}
		m.complete(p, MACRO_DEF);
	}

	private static void fn(Parser p, Marker m) {
		p.bump(FN_KW);
		nameR(p, ITEM_PAREN_RECOVERY_SET);
		GenericParams.optGenericParamList(p);
		if(p.at(L_PAREN)) {
			Params.paramListFnDef(p);
		}
		else {
			p.error("expected function arguments");
		}
		if(!optRetType(p)) {
			optNoArrowRetType(p);
		}
		while(p.at(R_PAREN) | p.at(R_BRACK) | p.at(R_ANGLE)) {
			p.errAndBump("expected a curly brace");
		}
		GenericParams.optWhereClause(p);
		if(!p.eat(SEMICOLON)) {
			Expressions.blockExpr(p);
		}
		m.complete(p, FN);
	}

	private static void macroCall(Parser p, Marker m) {
		if(macroCallAfterExcl(p) == BlockLike.NOT_BLOCK) {
			p.expect(SEMICOLON);
		}
		m.complete(p, MACRO_CALL);
	}

	static BlockLike macroCallAfterExcl(Parser p) {
		p.expect(BANG);
		SyntaxKind current = p.current();
		if(current == L_CURLY) {
			tokenTree(p);
			return BlockLike.BLOCK;
		}
		if(current == L_PAREN || current == L_BRACK) {
			tokenTree(p);
			return BlockLike.NOT_BLOCK;
		}
		p.error("expected `{`, `[`, `(`");
		return BlockLike.NOT_BLOCK;
	}

	static void tokenTree(Parser p) {
		SyntaxKind closingParenKind;
		switch(p.current()) {
		case L_CURLY: closingParenKind = R_CURLY; break;
		case L_PAREN: closingParenKind = R_PAREN; break;
		case L_BRACK: closingParenKind = R_BRACK; break;
		default: throw new IllegalStateException("token tree at " + p.current());
		}
		Marker m = p.start();
		p.bumpAny();
		while(!p.at(EOF) && !p.at(closingParenKind)) {
			SyntaxKind current = p.current();
			if(current == L_CURLY || current == L_PAREN || current == L_BRACK) {
				tokenTree(p);
			}
			else if(current == R_CURLY) {
				p.error("unmatched `}`");
				m.complete(p, TOKEN_TREE);
				return;
			}
			else if(current == R_PAREN || current == R_BRACK) {
				p.errAndBump("unmatched brace");
			}
			else {
				p.bumpAny();
			}
		}
		p.expect(closingParenKind);
		m.complete(p, TOKEN_TREE);
	}

	// items/adt.rs

	private static void strukt(Parser p, Marker m) {
		p.bump(STRUCT_KW);
		structOrUnion(p, m, true);
	}

	private static void union(Parser p, Marker m) {
		p.bumpRemap(UNION_KW);
		structOrUnion(p, m, false);
	}

	private static void structOrUnion(Parser p, Marker m, boolean isStruct) {
		nameR(p, ITEM_RECOVERY_SET);
		GenericParams.optGenericParamList(p);
		SyntaxKind current = p.current();
		if(current == WHERE_KW) {
			GenericParams.optWhereClause(p);
			SyntaxKind next = p.current();
			if(next == SEMICOLON) {
				p.bump(SEMICOLON);
			}
			else if(next == L_CURLY) {
				recordFieldList(p);
			}
			else {
				p.error("expected `;` or `{`");
			}
		}
		else if(current == L_CURLY) {
			recordFieldList(p);
		}
		else if(current == SEMICOLON && isStruct) {
			p.bump(SEMICOLON);
		}
		else if(current == L_PAREN && isStruct) {
			tupleFieldList(p);
			GenericParams.optWhereClause(p);
			p.expect(SEMICOLON);
		}
		else {
			p.error(isStruct ? "expected `;`, `{`, or `(`" : "expected `{`");
		}
		m.complete(p, isStruct ? STRUCT : UNION);
	}

	private static void enum_(Parser p, Marker m) {
		p.bump(ENUM_KW);
		nameR(p, ITEM_RECOVERY_SET);
		GenericParams.optGenericParamList(p);
		GenericParams.optWhereClause(p);
		if(p.at(L_CURLY)) {
			variantList(p);
		}
		else {
			p.error("expected `{`");
		}
		m.complete(p, ENUM);
	}

	static void variantList(Parser p) {
		Marker m = p.start();
		p.bump(L_CURLY);
		while(!p.at(EOF) && !p.at(R_CURLY)) {
			if(p.at(L_CURLY)) {
				errorBlock(p, "expected enum variant");
				continue;
			}
			variant(p);
			if(!p.at(R_CURLY)) {
				p.expect(COMMA);
			}
		}
		p.expect(R_CURLY);
		m.complete(p, VARIANT_LIST);
	}

	private static void variant(Parser p) {
		Marker m = p.start();
		Attributes.outerAttrs(p);
		if(p.at(IDENT)) {
			name(p);
		}
		else if(p.at(UNDERSCORE)) {
			p.bump(UNDERSCORE);
		}
		else {
			m.abandon(p);
			if(!p.at(R_CURLY)) {
				p.errAndBump("expected enum variant");
			}
			else {
				p.error("expected enum variant");
			}
			return;
		}
		SyntaxKind current = p.current();
		if(current == L_CURLY) {
			recordFieldList(p);
		}
		else if(current == L_PAREN) {
			tupleFieldList(p);
		}
		if(p.eat(EQ)) {
			Marker arg = p.start();
			Expressions.expr(p);
			arg.complete(p, CONST_ARG);
		}
		m.complete(p, VARIANT);
	}

	static void recordFieldList(Parser p) {
		Marker m = p.start();
		p.bump(L_CURLY);
		while(!p.at(R_CURLY) && !p.at(EOF)) {
			if(p.at(L_CURLY)) {
				errorBlock(p, "expected field");
				continue;
			}
			recordField(p);
			if(!p.at(R_CURLY)) {
				p.expect(COMMA);
			}
		}
		p.expect(R_CURLY);
		m.complete(p, RECORD_FIELD_LIST);
	}

	private static void mutRestriction(Parser p) {
		Marker m = p.start();
		p.bump(MUT_KW);
		if(!optVisibilityInner(p, false)) {
			p.error("expected a mut restriction");
		}
		m.complete(p, MUT_RESTRICTION);
	}

	private static void recordField(Parser p) {
		Marker m = p.start();
		Attributes.outerAttrs(p);
		optVisibility(p, false);
		if(p.at(MUT_KW) && p.nth(1) == L_PAREN) {
			mutRestriction(p);
		}
		if(p.eat(UNSAFE_KW) && p.at(MUT_KW) && p.nth(1) == L_PAREN) {
			mutRestriction(p);
		}
		if(p.at(IDENT)) {
			name(p);
			p.expect(COLON);
			Types.type_(p);
			if(p.eat(EQ)) {
				Marker arg = p.start();
				Expressions.expr(p);
				arg.complete(p, CONST_ARG);
			}
			m.complete(p, RECORD_FIELD);
		}
		else {
			m.abandon(p);
			if(!p.at(R_CURLY)) {
				p.errAndBump("expected field declaration");
			}
			else {
				p.error("expected field declaration");
			}
		}
	}

	private static void tupleFieldList(Parser p) {
		Marker m = p.start();
		delimited(p, L_PAREN, R_PAREN, COMMA, "expected tuple field", TUPLE_FIELD_FIRST, q -> {
			Marker field = q.start();
			Attributes.outerAttrs(q);
			boolean hasVis = optVisibility(q, true);
			if(q.at(MUT_KW) && q.nth(1) == L_PAREN) {
				mutRestriction(q);
			}
			if(!q.atTs(TYPE_FIRST)) {
				q.error("expected a type");
				if(hasVis) {
					field.complete(q, ERROR);
				}
				else {
					field.abandon(q);
				}
				return false;
			}
			Types.type_(q);
			field.complete(q, TUPLE_FIELD);
			return true;
		});
		m.complete(p, TUPLE_FIELD_LIST);
	}

	// items/consts.rs

	private static void konst(Parser p, Marker m) {
		p.eat(TYPE_KW);
		p.bump(CONST_KW);
		constOrStatic(p, m, true);
	}

	private static void static_(Parser p, Marker m) {
		p.bump(STATIC_KW);
		constOrStatic(p, m, false);
	}

	private static void constOrStatic(Parser p, Marker m, boolean isConst) {
		p.eat(MUT_KW);
		if(isConst && p.eat(UNDERSCORE)) {
			//const _: () = ...;
		}
		else {
			name(p);
		}
		if(!isConst && p.at(L_ANGLE)) {
			p.error("`static` may not have generic parameters");
		}
		GenericParams.optGenericParamList(p);
		if(p.at(COLON)) {
			Types.ascription(p);
		}
		else if(isConst) {
			p.error("missing type for `const`");
		}
		else {
			p.error("missing type for `static`");
		}
		if(p.eat(EQ)) {
			Expressions.expr(p);
		}
		if(isConst) {
			GenericParams.optWhereClause(p);
		}
		p.expect(SEMICOLON);
		m.complete(p, isConst ? CONST : STATIC);
	}

	// items/traits.rs

	private static void trait(Parser p, Marker m) {
		p.bump(TRAIT_KW);
		nameR(p, ITEM_RECOVERY_SET);
		GenericParams.optGenericParamList(p);
		if(p.eat(EQ)) {
			//a trait alias
			GenericParams.boundsWithoutColon(p);
			GenericParams.optWhereClause(p);
			p.expect(SEMICOLON);
			m.complete(p, TRAIT);
			return;
		}
		if(p.at(COLON)) {
			GenericParams.bounds(p);
		}
		GenericParams.optWhereClause(p);
		if(p.at(L_CURLY)) {
			assocItemList(p);
		}
		else {
			p.error("expected `{`");
		}
		m.complete(p, TRAIT);
	}

	private static void impl(Parser p, Marker m) {
		p.bump(IMPL_KW);
		if(p.at(L_ANGLE) && notAQualifiedPath(p)) {
			GenericParams.optGenericParamList(p);
		}
		p.eat(CONST_KW);
		if(p.at(BANG) && !p.nthAt(1, L_CURLY)) {
			p.eat(BANG);
		}
		implType(p);
		if(p.eat(FOR_KW)) {
			implType(p);
		}
		GenericParams.optWhereClause(p);
		if(p.at(L_CURLY)) {
			assocItemList(p);
		}
		else {
			p.error("expected `{`");
		}
		m.complete(p, IMPL);
	}

	static void assocItemList(Parser p) {
		Marker m = p.start();
		p.bump(L_CURLY);
		Attributes.innerAttrs(p);
		while(!p.at(EOF) && !p.at(R_CURLY)) {
			if(p.at(L_CURLY)) {
				errorBlock(p, "expected an item");
				continue;
			}
			itemOrMacro(p, true, false);
		}
		p.expect(R_CURLY);
		m.complete(p, ASSOC_ITEM_LIST);
	}

	/** Whether impl < starts generic parameters, not a qualified path like impl <Foo>::Bar. */
	private static boolean notAQualifiedPath(Parser p) {
		SyntaxKind next = p.nth(1);
		for(SyntaxKind kind : NOT_A_QUALIFIED_PATH_NEXT) {
			if(next == kind) {
				return true;
			}
		}
		SyntaxKind afterNext = p.nth(2);
		return (next == LIFETIME_IDENT || next == IDENT) && (afterNext == R_ANGLE || afterNext == COMMA || afterNext == COLON || afterNext == EQ);
	}

	private static void implType(Parser p) {
		if(p.at(IMPL_KW)) {
			p.error("expected trait or type");
			return;
		}
		Types.type_(p);
	}

	// items/use_item.rs

	private static void use(Parser p, Marker m) {
		p.bump(USE_KW);
		useTree(p, true);
		p.expect(SEMICOLON);
		m.complete(p, USE);
	}

	private static boolean useTree(Parser p, boolean topLevel) {
		Marker m = p.start();
		SyntaxKind current = p.current();
		if(current == STAR) {
			p.bump(STAR);
		}
		else if(current == COLON && p.at(COLON2) && p.nth(2) == STAR) {
			p.bump(COLON2);
			p.bump(STAR);
		}
		else if(current == L_CURLY) {
			useTreeList(p);
		}
		else if(current == COLON && p.at(COLON2) && p.nth(2) == L_CURLY) {
			p.bump(COLON2);
			useTreeList(p);
		}
		else if(Paths.isUsePathStart(p)) {
			Paths.usePath(p);
			SyntaxKind next = p.current();
			if(next == AS_KW) {
				optRename(p);
			}
			else if(next == COLON && p.at(COLON2)) {
				p.bump(COLON2);
				SyntaxKind afterColons = p.current();
				if(afterColons == STAR) {
					p.bump(STAR);
				}
				else if(afterColons == L_CURLY) {
					useTreeList(p);
				}
				else {
					p.error("expected `{` or `*`");
				}
			}
		}
		else {
			m.abandon(p);
			String message = "expected one of `*`, `::`, `{`, `self`, `super` or an identifier";
			if(topLevel) {
				p.errRecover(message, ITEM_RECOVERY_SET);
			}
			else {
				p.errAndBump(message);
			}
			return false;
		}
		m.complete(p, USE_TREE);
		return true;
	}

	static void useTreeList(Parser p) {
		Marker m = p.start();
		delimited(p, L_CURLY, R_CURLY, COMMA, "expected use tree", USE_TREE_LIST_FIRST_SET,
				q -> useTree(q, false) || q.atTs(USE_TREE_LIST_RECOVERY_SET));
		m.complete(p, USE_TREE_LIST);
	}
}
