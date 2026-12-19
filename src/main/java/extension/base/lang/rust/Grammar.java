package extension.base.lang.rust;

import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.CompletedMarker;
import extension.base.lang.rust.Parser.Marker;

/**
 * The grammar of Rust: ported from rust-analyzer crates/parser/src/grammar.rs (MIT OR Apache-2.0), with the entry points and the
 * shared productions. The other grammar files are {@link Attributes}, {@link Paths}, {@link GenericArgs}, {@link GenericParams},
 * {@link Params}, {@link Types}, {@link Patterns}, {@link Items} and {@link Expressions}. All token sets are here, in the order of
 * their dependencies, so that the classes can be initialized in any order.
 * <p>
 * Coding convention of rust-analyzer: rules like where_clause always produce either a node or an error, rules like
 * opt_where_clause may produce nothing; non-opt rules start at their first token, and the caller branches on it.
 */
final class Grammar {
	private Grammar() {
	}

	// token sets

	static final TokenSet VISIBILITY_FIRST = TokenSet.of(PUB_KW);
	static final TokenSet PATH_NAME_REF_KINDS = TokenSet.of(IDENT, SELF_KW, SUPER_KW, CRATE_KW, SELF_TYPE_KW);
	static final TokenSet PATH_NAME_REF_OR_INDEX_KINDS = PATH_NAME_REF_KINDS.union(TokenSet.of(INT_NUMBER));
	// attributes.rs
	static final TokenSet OUTER_ATTR_FIRST = TokenSet.of(POUND, OUTER_DOC_COMMENT);
	static final TokenSet CFG_PREDICATE_FIRST_SET = TokenSet.of(TRUE_KW, FALSE_KW, IDENT);
	// paths.rs
	static final TokenSet PATH_FIRST = TokenSet.of(IDENT, SELF_KW, SUPER_KW, CRATE_KW, SELF_TYPE_KW, COLON, L_ANGLE);
	// expressions/atom.rs
	static final TokenSet LITERAL_FIRST = TokenSet.of(TRUE_KW, FALSE_KW, INT_NUMBER, FLOAT_NUMBER, BYTE, CHAR, STRING, BYTE_STRING, C_STRING);
	static final TokenSet BUILTINS = TokenSet.of(OFFSET_OF_KW, FORMAT_ARGS_KW, ASM_KW, GLOBAL_ASM_KW, NAKED_ASM_KW, INCLUDE_BYTES_KW, CFG_KW);
	static final TokenSet ATOM_EXPR_FIRST = LITERAL_FIRST.union(PATH_FIRST).union(BUILTINS).union(TokenSet.of(L_PAREN, L_CURLY, L_BRACK,
			PIPE, ASYNC_KW, BREAK_KW, CONST_KW, CONTINUE_KW, DO_KW, GEN_KW, FOR_KW, IF_KW, LET_KW, LOOP_KW, MATCH_KW, MOVE_KW, RETURN_KW,
			BECOME_KW, STATIC_KW, TRY_KW, UNSAFE_KW, WHILE_KW, YIELD_KW, LIFETIME_IDENT));
	static final TokenSet EXPR_RECOVERY_SET = TokenSet.of(L_PAREN, R_CURLY, R_PAREN, R_BRACK, COMMA);
	// expressions.rs
	static final TokenSet LHS_FIRST = ATOM_EXPR_FIRST.union(TokenSet.of(AMP, STAR, BANG, DOT, MINUS, UNDERSCORE, POUND));
	static final TokenSet EXPR_FIRST = LHS_FIRST;
	// items.rs
	static final TokenSet ITEM_RECOVERY_SET = TokenSet.of(FN_KW, STRUCT_KW, ENUM_KW, IMPL_KW, TRAIT_KW, CONST_KW, ASYNC_KW, UNSAFE_KW,
			EXTERN_KW, STATIC_KW, LET_KW, MOD_KW, PUB_KW, CRATE_KW, USE_KW, MACRO_KW, SEMICOLON);
	static final TokenSet ITEM_PAREN_RECOVERY_SET = ITEM_RECOVERY_SET.union(TokenSet.of(L_PAREN));
	// types.rs
	static final TokenSet TYPE_FIRST = PATH_FIRST.union(TokenSet.of(L_PAREN, L_BRACK, L_ANGLE, BANG, STAR, AMP, UNDERSCORE, FN_KW,
			UNSAFE_KW, EXTERN_KW, FOR_KW, IMPL_KW, DYN_KW, SELF_TYPE_KW, LIFETIME_IDENT));
	static final TokenSet TYPE_RECOVERY_SET = TokenSet.of(R_PAREN, R_BRACK, R_CURLY, R_ANGLE, COMMA, PUB_KW);
	static final TokenSet WEAK_DYN_PATH_FIRST = TokenSet.of(IDENT, SELF_KW, SUPER_KW, CRATE_KW, SELF_TYPE_KW, LIFETIME_IDENT, QUESTION,
			FOR_KW, L_PAREN);
	// paths.rs
	static final TokenSet EXPR_PATH_SEGMENT_RECOVERY_SET = EXPR_RECOVERY_SET.union(ITEM_RECOVERY_SET);
	static final TokenSet TYPE_PATH_SEGMENT_RECOVERY_SET = TYPE_RECOVERY_SET;
	// generic_args.rs
	static final TokenSet GENERIC_ARG_FIRST = TokenSet.of(LIFETIME_IDENT, IDENT, L_CURLY, TRUE_KW, FALSE_KW, MINUS, INT_NUMBER,
			FLOAT_NUMBER, CHAR, BYTE, STRING, BYTE_STRING, C_STRING).union(TYPE_FIRST);
	static final TokenSet GENERIC_ARG_RECOVERY_SET = TokenSet.of(R_ANGLE, COMMA);
	// generic_params.rs
	static final TokenSet GENERIC_PARAM_FIRST = TokenSet.of(IDENT, LIFETIME_IDENT, CONST_KW);
	// patterns.rs
	static final TokenSet PATTERN_FIRST = LITERAL_FIRST.union(PATH_FIRST).union(TokenSet.of(BOX_KW, REF_KW, MUT_KW, CONST_KW, L_PAREN,
			L_BRACK, AMP, UNDERSCORE, MINUS, DOT, BANG));
	static final TokenSet PAT_TOP_FIRST = PATTERN_FIRST.union(TokenSet.of(PIPE));
	static final TokenSet RANGE_PAT_END_FIRST = LITERAL_FIRST.union(PATH_FIRST).union(TokenSet.of(MINUS, CONST_KW));
	static final TokenSet PAT_RECOVERY_SET = TokenSet.of(LET_KW, IF_KW, WHILE_KW, LOOP_KW, MATCH_KW, R_PAREN, R_BRACK, R_CURLY, COMMA, EQ,
			AMP);
	// params.rs
	static final TokenSet PARAM_FIRST = PATTERN_FIRST.union(TYPE_FIRST);
	// items/adt.rs
	static final TokenSet TUPLE_FIELD_FIRST = TYPE_FIRST.union(OUTER_ATTR_FIRST).union(VISIBILITY_FIRST);
	// items/use_item.rs
	static final TokenSet USE_TREE_LIST_RECOVERY_SET = TokenSet.of(SEMICOLON, COMMA, DOT, IDENT).union(ITEM_RECOVERY_SET);
	static final TokenSet USE_TREE_LIST_FIRST_SET = TokenSet.of(L_CURLY, IDENT);

	/** A production for delimited: it must consume a token if it returns true; if it returns false, the list stops. */
	interface ListElement {
		boolean parse(Parser p);
	}

	enum BlockLike {
		BLOCK, NOT_BLOCK;

		boolean isBlock() {
			return this == BLOCK;
		}

		static boolean isBlocklike(SyntaxKind kind) {
			switch(kind) {
			case BLOCK_EXPR: case IF_EXPR: case WHILE_EXPR: case FOR_EXPR: case LOOP_EXPR: case MATCH_EXPR:
				return true;
			default:
				return false;
			}
		}
	}

	// entry points: grammar::entry::top

	/** The entry points of a whole text. */
	enum TopEntryPoint {
		SOURCE_FILE, MACRO_STMTS, MACRO_ITEMS, PATTERN, TYPE, EXPR, META_ITEM
	}

	static void parse(Parser p, TopEntryPoint entryPoint) {
		switch(entryPoint) {
		case SOURCE_FILE:
			sourceFile(p);
			break;
		case MACRO_STMTS: {
			Marker m = p.start();
			while(!p.at(EOF)) {
				Expressions.stmt(p, Expressions.Semicolon.OPTIONAL);
			}
			m.complete(p, MACRO_STMTS);
			break;
		}
		case MACRO_ITEMS: {
			Marker m = p.start();
			Items.modContents(p, false);
			m.complete(p, MACRO_ITEMS);
			break;
		}
		default: {
			Marker m = p.start();
			switch(entryPoint) {
			case PATTERN:
				Patterns.pattern(p);
				break;
			case TYPE:
				Types.type_(p);
				break;
			case EXPR:
				Expressions.expr(p);
				break;
			default:
				Attributes.meta(p);
				break;
			}
			if(p.at(EOF)) {
				m.abandon(p);
				return;
			}
			while(!p.at(EOF)) {
				p.bumpAny();
			}
			m.complete(p, ERROR);
		}
		}
	}

	static void sourceFile(Parser p) {
		Marker m = p.start();
		p.eat(SHEBANG);
		p.eat(FRONTMATTER);
		Items.modContents(p, false);
		m.complete(p, SOURCE_FILE);
	}

	// shared productions

	static boolean optVisibility(Parser p, boolean inTupleField) {
		if(!p.at(PUB_KW)) {
			return false;
		}
		Marker m = p.start();
		p.bump(PUB_KW);
		optVisibilityInner(p, inTupleField);
		m.complete(p, VISIBILITY);
		return true;
	}

	static boolean optVisibilityInner(Parser p, boolean inTupleField) {
		if(!p.at(L_PAREN)) {
			return false;
		}
		SyntaxKind next = p.nth(1);
		if((next == CRATE_KW || next == SELF_KW || next == SUPER_KW || next == IDENT || next == R_PAREN) && p.nth(2) != COLON
				//in a tuple struct, the parentheses after pub may be a tuple field, not part of the visibility
				&& !(inTupleField && (p.nth(1) == IDENT || p.nth(1) == R_PAREN))) {
			Marker m = p.start();
			p.bump(L_PAREN);
			Paths.visPath(p);
			p.expect(R_PAREN);
			m.complete(p, VISIBILITY_INNER);
			return true;
		}
		if(next == IN_KW) {
			Marker m = p.start();
			p.bump(L_PAREN);
			p.bump(IN_KW);
			Paths.visPath(p);
			p.expect(R_PAREN);
			m.complete(p, VISIBILITY_INNER);
			return true;
		}
		return false;
	}

	static void optRename(Parser p) {
		if(p.at(AS_KW)) {
			Marker m = p.start();
			p.bump(AS_KW);
			if(!p.eat(UNDERSCORE)) {
				name(p);
			}
			m.complete(p, RENAME);
		}
	}

	static void abi(Parser p) {
		Marker abi = p.start();
		p.bump(EXTERN_KW);
		p.eat(STRING);
		abi.complete(p, ABI);
	}

	static boolean optRetType(Parser p) {
		if(p.at(THIN_ARROW)) {
			Marker m = p.start();
			p.bump(THIN_ARROW);
			Types.typeNoBounds(p);
			m.complete(p, RET_TYPE);
			return true;
		}
		return false;
	}

	static boolean optNoArrowRetType(Parser p) {
		if(p.atTs(PATH_NAME_REF_KINDS)) {
			Marker m = p.start();
			p.error("missing thin-arrow `->`");
			Types.typeNoBounds(p);
			m.complete(p, RET_TYPE);
			return true;
		}
		return false;
	}

	static void nameR(Parser p, TokenSet recovery) {
		if(p.at(IDENT)) {
			Marker m = p.start();
			p.bump(IDENT);
			m.complete(p, NAME);
		}
		else {
			p.errRecover("expected a name", recovery);
		}
	}

	static void name(Parser p) {
		nameR(p, TokenSet.EMPTY);
	}

	static void nameAnyIdentifier(Parser p) {
		Marker m = p.start();
		p.bumpRemapAnyIdent();
		m.complete(p, NAME);
	}

	static void nameRefOrSelf(Parser p) {
		SyntaxKind current = p.current();
		if(current == IDENT || current == SELF_KW) {
			Marker m = p.start();
			p.bumpAny();
			m.complete(p, NAME_REF);
		}
		else {
			p.errAndBump("expected identifier or `self`");
		}
	}

	static void nameRefOrUpperSelf(Parser p) {
		SyntaxKind current = p.current();
		if(current == IDENT || current == SELF_TYPE_KW) {
			Marker m = p.start();
			p.bumpAny();
			m.complete(p, NAME_REF);
		}
		else {
			p.errAndBump("expected identifier or `Self`");
		}
	}

	static void nameRefModPath(Parser p) {
		if(p.atTs(PATH_NAME_REF_KINDS)) {
			Marker m = p.start();
			p.bumpAny();
			m.complete(p, NAME_REF);
		}
		else {
			p.errAndBump("expected identifier, `self`, `super`, `crate`, or `Self`");
		}
	}

	static void nameRefModPathOrIndex(Parser p) {
		if(p.atTs(PATH_NAME_REF_OR_INDEX_KINDS)) {
			Marker m = p.start();
			p.bumpAny();
			m.complete(p, NAME_REF);
		}
		else {
			p.errAndBump("expected integer, identifier, `self`, `super`, `crate`, or `Self`");
		}
	}

	static void nameRefOrIndex(Parser p) {
		Marker m = p.start();
		p.bumpAny();
		m.complete(p, NAME_REF);
	}

	static void lifetime(Parser p) {
		Marker m = p.start();
		p.bump(LIFETIME_IDENT);
		m.complete(p, LIFETIME);
	}

	static void errorBlock(Parser p, String message) {
		Marker m = p.start();
		p.error(message);
		p.bump(L_CURLY);
		Expressions.exprBlockContents(p);
		p.eat(R_CURLY);
		m.complete(p, ERROR);
	}

	static void errorLetStmt(Parser p, String message) {
		Marker m = p.start();
		p.error(message);
		Expressions.letStmt(p, Expressions.Semicolon.OPTIONAL);
		m.complete(p, ERROR);
	}

	/** A list between bra and ket with delimiters; an element must consume a token when it returns true, or the list stops. */
	static void delimited(Parser p, SyntaxKind bra, SyntaxKind ket, SyntaxKind delim, String unexpectedDelimMessage, TokenSet firstSet,
			ListElement parser) {
		p.bump(bra);
		while(!p.at(ket) && !p.at(EOF)) {
			if(p.at(delim)) {
				//a missing element, only a delimiter, as in (a, , b): the delimiter goes into an error node
				Marker m = p.start();
				p.error(unexpectedDelimMessage);
				p.bump(delim);
				m.complete(p, ERROR);
				continue;
			}
			if(!parser.parse(p)) {
				break;
			}
			if(!p.eat(delim)) {
				if(p.atTs(firstSet)) {
					p.error("expected " + delim);
				}
				else {
					break;
				}
			}
		}
		p.expect(ket);
	}

	/** A completed marker with whether it is like a block, the (CompletedMarker, BlockLike) of rust-analyzer. */
	static final class Parsed {
		final CompletedMarker marker;
		final BlockLike blockLike;

		Parsed(CompletedMarker marker, BlockLike blockLike) {
			this.marker = marker;
			this.blockLike = blockLike;
		}
	}
}
