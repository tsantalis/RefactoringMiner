package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.CompletedMarker;
import extension.base.lang.rust.Parser.Marker;

/**
 * Statements and expressions: ported from rust-analyzer crates/parser/src/grammar/expressions.rs and expressions/atom.rs
 * (MIT OR Apache-2.0). Binary expressions use precedence climbing (a Pratt parser).
 */
final class Expressions {
	private static final SyntaxKind[] PREFIX_RANGE_OPS = {DOT2EQ, DOT2};
	private static final SyntaxKind[] ASM_OPTION_KEYWORDS = {PURE_KW, NOMEM_KW, READONLY_KW, PRESERVES_FLAGS_KW, NORETURN_KW, NOSTACK_KW,
			MAY_UNWIND_KW, ATT_SYNTAX_KW, RAW_KW};

	private Expressions() {
	}

	enum Semicolon {
		REQUIRED, OPTIONAL, FORBIDDEN
	}

	private static final class Restrictions {
		final boolean forbidStructs;
		final boolean preferStmt;

		Restrictions(boolean forbidStructs, boolean preferStmt) {
			this.forbidStructs = forbidStructs;
			this.preferStmt = preferStmt;
		}
	}

	static CompletedMarker expr(Parser p) {
		Parsed parsed = exprBp(p, null, new Restrictions(false, false), 1);
		return parsed == null ? null : parsed.marker;
	}

	static Parsed exprStmt(Parser p, Marker m) {
		return exprBp(p, m, new Restrictions(false, true), 1);
	}

	private static void exprNoStruct(Parser p) {
		exprBp(p, null, new Restrictions(true, false), 1);
	}

	/** The expression of let pattern = expression, with a lower precedence than &&, so that if let a = b && c is (let a = b) && c. */
	private static void exprLet(Parser p, Restrictions r) {
		exprBp(p, null, r, 5);
	}

	static void stmt(Parser p, Semicolon semicolon) {
		if(p.eat(SEMICOLON)) {
			return;
		}
		Marker m = p.start();
		Attributes.outerAttrs(p);
		if(p.at(LET_KW) || (p.at(SUPER_KW) && p.nthAt(1, LET_KW))) {
			letStmt(p, semicolon);
			m.complete(p, LET_STMT);
			return;
		}
		m = Items.optItem(p, m, false);
		if(m == null) {
			return;
		}
		if(!p.atTs(EXPR_FIRST)) {
			p.errAndBump("expected expression, item or let statement");
			m.abandon(p);
			return;
		}
		Parsed parsed = exprStmt(p, m);
		if(parsed != null && !(p.at(R_CURLY) || (semicolon != Semicolon.REQUIRED && p.at(EOF)))) {
			Marker statement = parsed.marker.precede(p);
			switch(semicolon) {
			case REQUIRED:
				if(parsed.blockLike.isBlock()) {
					p.eat(SEMICOLON);
				}
				else {
					p.expect(SEMICOLON);
				}
				break;
			case OPTIONAL:
				p.eat(SEMICOLON);
				break;
			default:
				break;
			}
			statement.complete(p, EXPR_STMT);
		}
	}

	static void letStmt(Parser p, Semicolon withSemi) {
		p.eat(SUPER_KW);
		p.bump(LET_KW);
		Patterns.pattern(p);
		if(p.at(COLON)) {
			Types.ascription(p);
		}
		CompletedMarker exprAfterEq = null;
		if(p.eat(EQ)) {
			exprAfterEq = expr(p);
		}
		if(p.at(ELSE_KW)) {
			if(exprAfterEq != null && exprAfterEq.lastToken(p) == R_CURLY) {
				p.error("right curly brace `}` before `else` in a `let...else` statement not allowed");
			}
			Marker m = p.start();
			p.bump(ELSE_KW);
			blockExpr(p);
			m.complete(p, LET_ELSE);
		}
		switch(withSemi) {
		case OPTIONAL:
			p.eat(SEMICOLON);
			break;
		case REQUIRED:
			p.expect(SEMICOLON);
			break;
		default:
			break;
		}
	}

	static void exprBlockContents(Parser p) {
		Attributes.innerAttrs(p);
		while(!p.at(EOF) && !p.at(R_CURLY)) {
			stmt(p, Semicolon.REQUIRED);
		}
	}

	/** The binding power of the current operator, its kind, and whether it is right associative; power 0 if no operator. */
	private static int currentOp(Parser p, SyntaxKind[] op, boolean[] right) {
		right[0] = false;
		switch(p.current()) {
		case PIPE:
			if(p.at(PIPE2)) { op[0] = PIPE2; return 3; }
			if(p.at(PIPEEQ)) { op[0] = PIPEEQ; right[0] = true; return 1; }
			op[0] = PIPE; return 6;
		case R_ANGLE:
			if(p.at(SHREQ)) { op[0] = SHREQ; right[0] = true; return 1; }
			if(p.at(SHR)) { op[0] = SHR; return 9; }
			if(p.at(GTEQ)) { op[0] = GTEQ; return 5; }
			op[0] = R_ANGLE; return 5;
		case EQ:
			if(p.at(EQ2)) { op[0] = EQ2; return 5; }
			if(!p.at(FAT_ARROW)) { op[0] = EQ; right[0] = true; return 1; }
			break;
		case L_ANGLE:
			if(p.at(LTEQ)) { op[0] = LTEQ; return 5; }
			if(p.at(SHLEQ)) { op[0] = SHLEQ; right[0] = true; return 1; }
			if(p.at(SHL)) { op[0] = SHL; return 9; }
			op[0] = L_ANGLE; return 5;
		case PLUS:
			if(p.at(PLUSEQ)) { op[0] = PLUSEQ; right[0] = true; return 1; }
			op[0] = PLUS; return 10;
		case CARET:
			if(p.at(CARETEQ)) { op[0] = CARETEQ; right[0] = true; return 1; }
			op[0] = CARET; return 7;
		case PERCENT:
			if(p.at(PERCENTEQ)) { op[0] = PERCENTEQ; right[0] = true; return 1; }
			op[0] = PERCENT; return 11;
		case AMP:
			if(p.at(AMPEQ)) { op[0] = AMPEQ; right[0] = true; return 1; }
			if(p.at(AMP2)) { op[0] = AMP2; return 4; }
			op[0] = AMP; return 8;
		case SLASH:
			if(p.at(SLASHEQ)) { op[0] = SLASHEQ; right[0] = true; return 1; }
			op[0] = SLASH; return 11;
		case STAR:
			if(p.at(STAREQ)) { op[0] = STAREQ; right[0] = true; return 1; }
			op[0] = STAR; return 11;
		case DOT:
			if(p.at(DOT2EQ)) { op[0] = DOT2EQ; return 2; }
			if(p.at(DOT2)) { op[0] = DOT2; return 2; }
			break;
		case BANG:
			if(p.at(NEQ)) { op[0] = NEQ; return 5; }
			break;
		case MINUS:
			if(p.at(MINUSEQ)) { op[0] = MINUSEQ; right[0] = true; return 1; }
			op[0] = MINUS; return 10;
		case AS_KW:
			op[0] = AS_KW; return 12;
		default:
			break;
		}
		op[0] = AT;
		return 0;
	}

	private static Parsed exprBp(Parser p, Marker m, Restrictions r, int bp) {
		if(m == null) {
			m = p.start();
			Attributes.outerAttrs(p);
		}
		if(!p.atTs(EXPR_FIRST)) {
			p.errRecover("expected expression", EXPR_RECOVERY_SET);
			m.abandon(p);
			return null;
		}
		Parsed parsedLhs = lhs(p, r);
		if(parsedLhs == null) {
			m.abandon(p);
			return null;
		}
		CompletedMarker lhs = parsedLhs.marker.extendTo(p, m);
		if(r.preferStmt && parsedLhs.blockLike.isBlock()) {
			return new Parsed(lhs, BlockLike.BLOCK);
		}
		SyntaxKind[] op = new SyntaxKind[1];
		boolean[] right = new boolean[1];
		while(true) {
			boolean isRange = p.at(DOT2) || p.at(DOT2EQ);
			int opBp = currentOp(p, op, right);
			if(opBp < bp) {
				break;
			}
			if(p.at(AS_KW)) {
				lhs = castExpr(p, lhs);
				continue;
			}
			Marker binary = lhs.precede(p);
			p.bump(op[0]);
			if(isRange) {
				//a range without an end: a.. or a..b.c, where the .c is a field access of the range
				boolean hasAccessAfter = p.at(DOT) && p.nthAt(1, IDENT);
				boolean structForbidden = r.forbidStructs && p.at(L_CURLY);
				boolean hasTrailingExpression = p.atTs(EXPR_FIRST) && !hasAccessAfter && !structForbidden;
				if(!hasTrailingExpression) {
					lhs = binary.complete(p, RANGE_EXPR);
					break;
				}
			}
			int nextBp = right[0] ? opBp : opBp + 1;
			exprBp(p, null, new Restrictions(r.forbidStructs, false), nextBp);
			lhs = binary.complete(p, isRange ? RANGE_EXPR : BIN_EXPR);
		}
		return new Parsed(lhs, BlockLike.NOT_BLOCK);
	}

	private static Parsed lhs(Parser p, Restrictions r) {
		Marker m;
		SyntaxKind kind;
		SyntaxKind current = p.current();
		if(current == AMP) {
			m = p.start();
			p.bump(AMP);
			if(p.atContextualKw(RAW_KW)) {
				SyntaxKind next = p.nth(1);
				if(next == MUT_KW || next == CONST_KW) {
					p.bumpRemap(RAW_KW);
					p.bumpAny();
				}
				else if(p.nthAt(1, IDENT)) {
					p.bumpRemap(RAW_KW);
				}
			}
			else {
				p.eat(MUT_KW);
			}
			kind = REF_EXPR;
		}
		else if(current == STAR || current == BANG || current == MINUS) {
			m = p.start();
			p.bumpAny();
			kind = PREFIX_EXPR;
		}
		else {
			for(SyntaxKind op : PREFIX_RANGE_OPS) {
				if(p.at(op)) {
					m = p.start();
					p.bump(op);
					boolean hasAccessAfter = p.at(DOT) && p.nthAt(1, IDENT);
					boolean structForbidden = r.forbidStructs && p.at(L_CURLY);
					if(p.atTs(EXPR_FIRST) && !hasAccessAfter && !structForbidden) {
						exprBp(p, null, r, 2);
					}
					return new Parsed(m.complete(p, RANGE_EXPR), BlockLike.NOT_BLOCK);
				}
			}
			Parsed atom = atomExpr(p, r);
			if(atom == null) {
				return null;
			}
			return postfixExpr(p, atom.marker, atom.blockLike, !(r.preferStmt && atom.blockLike.isBlock()));
		}
		exprBp(p, null, r, 255);
		return new Parsed(m.complete(p, kind), BlockLike.NOT_BLOCK);
	}

	private static Parsed postfixExpr(Parser p, CompletedMarker lhs, BlockLike blockLike, boolean allowCalls) {
		while(true) {
			SyntaxKind current = p.current();
			if(current == L_PAREN && allowCalls) {
				lhs = callExpr(p, lhs);
			}
			else if(current == L_BRACK && allowCalls) {
				lhs = indexExpr(p, lhs);
			}
			else if(current == DOT) {
				CompletedMarker[] result = new CompletedMarker[1];
				if(!postfixDotExpr(p, lhs, false, result)) {
					lhs = result[0];
					break;
				}
				lhs = result[0];
			}
			else if(current == QUESTION) {
				lhs = tryExpr(p, lhs);
			}
			else {
				break;
			}
			allowCalls = true;
			blockLike = BlockLike.NOT_BLOCK;
		}
		return new Parsed(lhs, blockLike);
	}

	/** A method call, await or field access after the dot; false (Err in rust-analyzer) if a range follows instead. */
	private static boolean postfixDotExpr(Parser p, CompletedMarker lhs, boolean floatRecovery, CompletedMarker[] result) {
		int nth1 = floatRecovery ? 0 : 1;
		int nth2 = floatRecovery ? 1 : 2;
		if(PATH_NAME_REF_KINDS.contains(p.nth(nth1)) && (p.nth(nth2) == L_PAREN || p.nthAt(nth2, COLON2)) || p.nth(nth1) == L_PAREN) {
			result[0] = methodCallExpr(p, lhs, floatRecovery);
			return true;
		}
		if(p.nth(nth1) == AWAIT_KW) {
			Marker m = lhs.precede(p);
			if(!floatRecovery) {
				p.bump(DOT);
			}
			p.bump(AWAIT_KW);
			result[0] = m.complete(p, AWAIT_EXPR);
			return true;
		}
		if(p.at(DOT2EQ) || p.at(DOT2)) {
			result[0] = lhs;
			return false;
		}
		return fieldExpr(p, lhs, floatRecovery, result);
	}

	private static CompletedMarker callExpr(Parser p, CompletedMarker lhs) {
		Marker m = lhs.precede(p);
		argList(p);
		return m.complete(p, CALL_EXPR);
	}

	private static CompletedMarker indexExpr(Parser p, CompletedMarker lhs) {
		Marker m = lhs.precede(p);
		p.bump(L_BRACK);
		expr(p);
		p.expect(R_BRACK);
		return m.complete(p, INDEX_EXPR);
	}

	private static CompletedMarker methodCallExpr(Parser p, CompletedMarker lhs, boolean floatRecovery) {
		Marker m = lhs.precede(p);
		if(!floatRecovery) {
			p.bump(DOT);
		}
		if(p.atTs(PATH_NAME_REF_KINDS)) {
			nameRefModPath(p);
		}
		else {
			p.error("expected method name, field name or number");
		}
		GenericArgs.optGenericArgListExpr(p);
		if(p.at(L_PAREN)) {
			argList(p);
		}
		else {
			p.error("expected argument list");
		}
		return m.complete(p, METHOD_CALL_EXPR);
	}

	private static boolean fieldExpr(Parser p, CompletedMarker lhs, boolean floatRecovery, CompletedMarker[] result) {
		Marker m = lhs.precede(p);
		if(!floatRecovery) {
			p.bump(DOT);
		}
		if(p.atTs(PATH_NAME_REF_OR_INDEX_KINDS)) {
			nameRefModPathOrIndex(p);
		}
		else if(p.at(FLOAT_NUMBER)) {
			Object[] split = p.splitFloat(m);
			boolean endsInDot = (Boolean)split[0];
			Marker marker = (Marker)split[1];
			if(endsInDot) {
				CompletedMarker field = marker.complete(p, FIELD_EXPR);
				return postfixDotExpr(p, field, true, result);
			}
			result[0] = marker.complete(p, FIELD_EXPR);
			return true;
		}
		else {
			p.error("expected field name or number");
		}
		result[0] = m.complete(p, FIELD_EXPR);
		return true;
	}

	private static CompletedMarker tryExpr(Parser p, CompletedMarker lhs) {
		Marker m = lhs.precede(p);
		p.bump(QUESTION);
		return m.complete(p, TRY_EXPR);
	}

	private static CompletedMarker castExpr(Parser p, CompletedMarker lhs) {
		Marker m = lhs.precede(p);
		p.bump(AS_KW);
		Types.typeNoBounds(p);
		return m.complete(p, CAST_EXPR);
	}

	private static void argList(Parser p) {
		Marker m = p.start();
		delimited(p, L_PAREN, R_PAREN, COMMA, "expected expression", EXPR_FIRST, q -> expr(q) != null);
		m.complete(p, ARG_LIST);
	}

	private static Parsed pathExpr(Parser p, Restrictions r) {
		Marker m = p.start();
		Paths.exprPath(p);
		SyntaxKind current = p.current();
		if(current == L_CURLY && !r.forbidStructs) {
			recordExprFieldList(p);
			return new Parsed(m.complete(p, RECORD_EXPR), BlockLike.NOT_BLOCK);
		}
		if(current == BANG && !p.at(NEQ)) {
			BlockLike blockLike = Items.macroCallAfterExcl(p);
			return new Parsed(m.complete(p, MACRO_CALL).precede(p).complete(p, MACRO_EXPR), blockLike);
		}
		return new Parsed(m.complete(p, PATH_EXPR), BlockLike.NOT_BLOCK);
	}

	static void recordExprFieldList(Parser p) {
		Marker m = p.start();
		p.bump(L_CURLY);
		while(!p.at(EOF) && !p.at(R_CURLY)) {
			Marker field = p.start();
			Attributes.outerAttrs(p);
			SyntaxKind current = p.current();
			if((current == IDENT || current == INT_NUMBER) && p.nthAt(1, COLON2)) {
				field.abandon(p);
				p.expect(DOT2);
				expr(p);
			}
			else if((current == IDENT || current == INT_NUMBER) && p.nthAt(1, DOT2)) {
				nameRefOrIndex(p);
				p.error("expected `:`");
				field.complete(p, RECORD_EXPR_FIELD);
			}
			else if(current == IDENT || current == INT_NUMBER) {
				if(p.nthAt(1, COLON)) {
					nameRefOrIndex(p);
					p.bump(COLON);
				}
				else if(p.nthAt(1, EQ)) {
					nameRefOrIndex(p);
					p.errAndBump("expected `:`");
				}
				expr(p);
				field.complete(p, RECORD_EXPR_FIELD);
			}
			else if(current == DOT && p.at(DOT2)) {
				field.abandon(p);
				p.bump(DOT2);
				if(!p.at(R_CURLY)) {
					expr(p);
					if(p.at(COMMA)) {
						p.error("cannot use a comma after the base struct");
					}
				}
			}
			else if(current == L_CURLY) {
				errorBlock(p, "expected a field");
				field.abandon(p);
			}
			else {
				p.errAndBump("expected identifier");
				field.abandon(p);
			}
			if(!p.at(R_CURLY)) {
				p.expect(COMMA);
			}
		}
		p.expect(R_CURLY);
		m.complete(p, RECORD_EXPR_FIELD_LIST);
	}

	// expressions/atom.rs

	static CompletedMarker literal(Parser p) {
		if(!p.atTs(LITERAL_FIRST)) {
			return null;
		}
		Marker m = p.start();
		p.bumpAny();
		return m.complete(p, LITERAL);
	}

	private static Parsed atomExpr(Parser p, Restrictions r) {
		CompletedMarker literal = literal(p);
		if(literal != null) {
			return new Parsed(literal, BlockLike.NOT_BLOCK);
		}
		if(p.atBuiltinTs(BUILTINS)) {
			CompletedMarker builtin = builtinExpr(p);
			return builtin == null ? null : new Parsed(builtin, BlockLike.NOT_BLOCK);
		}
		if(Paths.isPathStart(p)) {
			return pathExpr(p, r);
		}
		SyntaxKind la = p.nth(1);
		SyntaxKind current = p.current();
		CompletedMarker done;
		if(current == L_PAREN) {
			done = tupleExpr(p);
		}
		else if(current == L_BRACK) {
			done = arrayExpr(p);
		}
		else if(current == IF_KW) {
			done = ifExpr(p);
		}
		else if(current == LET_KW) {
			done = letExpr(p, r);
		}
		else if(current == UNDERSCORE) {
			Marker m = p.start();
			p.bump(UNDERSCORE);
			done = m.complete(p, UNDERSCORE_EXPR);
		}
		else if(current == LOOP_KW) {
			done = loopExpr(p, null);
		}
		else if(current == WHILE_KW) {
			done = whileExpr(p, null);
		}
		else if(current == TRY_KW) {
			done = tryBlockExpr(p, null);
		}
		else if(current == MATCH_KW) {
			done = matchExpr(p);
		}
		else if(current == RETURN_KW) {
			done = returnExpr(p);
		}
		else if(current == BECOME_KW) {
			done = becomeExpr(p);
		}
		else if(current == YIELD_KW) {
			done = yieldExpr(p);
		}
		else if(current == DO_KW && p.nthAtContextualKw(1, YEET_KW)) {
			done = yeetExpr(p);
		}
		else if(current == CONTINUE_KW) {
			done = continueExpr(p);
		}
		else if(current == BREAK_KW) {
			done = breakExpr(p, r);
		}
		else if(current == LIFETIME_IDENT && la == COLON) {
			Marker m = p.start();
			label(p);
			SyntaxKind next = p.current();
			if(next == LOOP_KW) {
				done = loopExpr(p, m);
			}
			else if(next == FOR_KW) {
				done = forExpr(p, m);
			}
			else if(next == WHILE_KW) {
				done = whileExpr(p, m);
			}
			else if(next == L_CURLY) {
				stmtList(p);
				done = m.complete(p, BLOCK_EXPR);
			}
			else {
				p.error("expected a loop or block");
				m.complete(p, ERROR);
				return null;
			}
		}
		else if((current == CONST_KW || current == UNSAFE_KW || current == ASYNC_KW || current == GEN_KW) && la == L_CURLY) {
			Marker m = p.start();
			p.bumpAny();
			stmtList(p);
			done = m.complete(p, BLOCK_EXPR);
		}
		else if(current == ASYNC_KW && la == GEN_KW && p.nth(2) == L_CURLY) {
			Marker m = p.start();
			p.bump(ASYNC_KW);
			p.eat(GEN_KW);
			stmtList(p);
			done = m.complete(p, BLOCK_EXPR);
		}
		else if((current == ASYNC_KW || current == GEN_KW) && la == MOVE_KW && p.nth(2) == L_CURLY) {
			Marker m = p.start();
			p.bumpAny();
			p.bump(MOVE_KW);
			stmtList(p);
			done = m.complete(p, BLOCK_EXPR);
		}
		else if(current == ASYNC_KW && la == GEN_KW && p.nth(2) == MOVE_KW && p.nth(3) == L_CURLY) {
			Marker m = p.start();
			p.bump(ASYNC_KW);
			p.bump(GEN_KW);
			p.bump(MOVE_KW);
			stmtList(p);
			done = m.complete(p, BLOCK_EXPR);
		}
		else if(current == L_CURLY) {
			Marker m = p.start();
			stmtList(p);
			done = m.complete(p, BLOCK_EXPR);
		}
		else if(current == CONST_KW || current == STATIC_KW || current == ASYNC_KW || current == MOVE_KW || current == PIPE) {
			done = closureExpr(p);
		}
		else if(current == FOR_KW && la == L_ANGLE) {
			done = closureExpr(p);
		}
		else if(current == FOR_KW) {
			done = forExpr(p, null);
		}
		else {
			p.errAndBump("expected expression");
			return null;
		}
		BlockLike blockLike = BlockLike.isBlocklike(done.kind()) ? BlockLike.BLOCK : BlockLike.NOT_BLOCK;
		return new Parsed(done, blockLike);
	}

	private static CompletedMarker tupleExpr(Parser p) {
		Marker m = p.start();
		p.expect(L_PAREN);
		boolean sawComma = false;
		boolean sawExpr = false;
		while(!p.at(EOF) && !p.at(R_PAREN)) {
			if(p.current() == COMMA) {
				p.error("expected expression");
				p.bump(COMMA);
				sawComma = true;
				continue;
			}
			sawExpr = true;
			if(expr(p) == null) {
				break;
			}
			if(!p.at(R_PAREN)) {
				sawComma = true;
				p.expect(COMMA);
			}
		}
		p.expect(R_PAREN);
		return m.complete(p, sawExpr && !sawComma ? PAREN_EXPR : TUPLE_EXPR);
	}

	private static CompletedMarker builtinExpr(Parser p) {
		Marker m = p.start();
		if(p.eatBuiltinKw(OFFSET_OF_KW)) {
			p.expect(L_PAREN);
			Types.type_(p);
			p.expect(COMMA);
			boolean wrappedInParens = p.eat(L_PAREN);
			while(!p.at(EOF) && !p.at(R_PAREN)) {
				nameRefModPathOrIndex(p);
				if(!p.at(R_PAREN)) {
					p.expect(DOT);
				}
			}
			p.expect(R_PAREN);
			if(wrappedInParens) {
				p.expect(R_PAREN);
			}
			return m.complete(p, OFFSET_OF_EXPR);
		}
		if(p.eatBuiltinKw(FORMAT_ARGS_KW)) {
			p.expect(L_PAREN);
			expr(p);
			if(p.eat(COMMA)) {
				while(!p.at(EOF) && !p.at(R_PAREN)) {
					Marker arg = p.start();
					if(p.current().isAnyIdentifier() && p.nthAt(1, EQ) && !p.nthAt(2, EQ)) {
						nameAnyIdentifier(p);
						p.bump(EQ);
					}
					if(expr(p) == null) {
						arg.abandon(p);
						break;
					}
					arg.complete(p, FORMAT_ARGS_ARG);
					if(!p.at(R_PAREN)) {
						p.expect(COMMA);
					}
				}
			}
			p.expect(R_PAREN);
			return m.complete(p, FORMAT_ARGS_EXPR);
		}
		if(p.eatBuiltinKw(ASM_KW) || p.eatBuiltinKw(GLOBAL_ASM_KW) || p.eatBuiltinKw(NAKED_ASM_KW)) {
			return parseAsmExpr(p, m);
		}
		if(p.eatBuiltinKw(INCLUDE_BYTES_KW)) {
			return m.complete(p, INCLUDE_BYTES_EXPR);
		}
		if(p.eatBuiltinKw(CFG_KW)) {
			p.expect(L_PAREN);
			Attributes.cfgPredicate(p);
			p.eat(COMMA);
			p.expect(R_PAREN);
			return m.complete(p, CFG_PRED_EXPR);
		}
		m.abandon(p);
		return null;
	}

	static CompletedMarker parseAsmExpr(Parser p, Marker m) {
		p.expect(L_PAREN);
		if(expr(p) == null) {
			p.errAndBump("expected asm template");
		}
		boolean allowTemplates = true;
		while(!p.at(EOF) && !p.at(R_PAREN)) {
			p.expect(COMMA);
			if(p.at(R_PAREN)) {
				break;
			}
			Marker opN = p.start();
			Attributes.outerAttrs(p);
			if(p.eatContextualKw(CLOBBER_ABI_KW)) {
				parseClobberAbi(p);
				opN.complete(p, ASM_CLOBBER_ABI);
				allowTemplates = false;
				continue;
			}
			if(p.eatContextualKw(OPTIONS_KW)) {
				parseOptions(p);
				opN.complete(p, ASM_OPTIONS);
				allowTemplates = false;
				continue;
			}
			if(p.current().isAnyIdentifier() && p.nthAt(1, EQ)) {
				nameAnyIdentifier(p);
				p.bump(EQ);
				allowTemplates = false;
			}
			Marker op = p.start();
			Marker dirSpec = p.start();
			if(p.eat(IN_KW) || p.eatContextualKw(OUT_KW) || p.eatContextualKw(LATEOUT_KW)) {
				dirSpec.complete(p, ASM_DIR_SPEC);
				parseReg(p);
				Marker opExpr = p.start();
				expr(p);
				opExpr.complete(p, ASM_OPERAND_EXPR);
				op.complete(p, ASM_REG_OPERAND);
				opN.complete(p, ASM_OPERAND_NAMED);
			}
			else if(p.eatContextualKw(INOUT_KW) || p.eatContextualKw(INLATEOUT_KW)) {
				dirSpec.complete(p, ASM_DIR_SPEC);
				parseReg(p);
				Marker opExpr = p.start();
				expr(p);
				if(p.eat(FAT_ARROW)) {
					expr(p);
				}
				opExpr.complete(p, ASM_OPERAND_EXPR);
				op.complete(p, ASM_REG_OPERAND);
				opN.complete(p, ASM_OPERAND_NAMED);
			}
			else if(p.eatContextualKw(LABEL_KW)) {
				dirSpec.abandon(p);
				blockExpr(p);
				op.complete(p, ASM_LABEL);
				opN.complete(p, ASM_OPERAND_NAMED);
			}
			else if(p.eat(CONST_KW)) {
				dirSpec.abandon(p);
				expr(p);
				op.complete(p, ASM_CONST);
				opN.complete(p, ASM_OPERAND_NAMED);
			}
			else if(p.eatContextualKw(SYM_KW)) {
				dirSpec.abandon(p);
				if(p.at(L_PAREN)) {
					p.bump(L_PAREN);
					Paths.typePath(p);
					p.expect(R_PAREN);
				}
				else {
					Paths.typePath(p);
				}
				op.complete(p, ASM_SYM);
				opN.complete(p, ASM_OPERAND_NAMED);
			}
			else if(allowTemplates) {
				dirSpec.abandon(p);
				op.abandon(p);
				opN.abandon(p);
				if(expr(p) == null) {
					p.errAndBump("expected asm template");
				}
				continue;
			}
			else {
				dirSpec.abandon(p);
				op.abandon(p);
				opN.abandon(p);
				if(p.at(L_CURLY)) {
					p.error("expected asm operand");
					expr(p);
				}
				else {
					p.errAndBump("expected asm operand");
				}
				if(p.at(R_CURLY)) {
					break;
				}
				continue;
			}
			allowTemplates = false;
		}
		p.expect(R_PAREN);
		return m.complete(p, ASM_EXPR);
	}

	private static void parseOptions(Parser p) {
		p.expect(L_PAREN);
		while(!p.eat(R_PAREN) && !p.at(EOF)) {
			Marker m = p.start();
			boolean found = false;
			for(SyntaxKind option : ASM_OPTION_KEYWORDS) {
				if(p.eatContextualKw(option)) {
					found = true;
					break;
				}
			}
			if(!found) {
				p.errAndBump("expected asm option");
				m.abandon(p);
				continue;
			}
			m.complete(p, ASM_OPTION);
			if(p.eat(R_PAREN)) {
				break;
			}
			p.expect(COMMA);
		}
	}

	private static void parseClobberAbi(Parser p) {
		p.expect(L_PAREN);
		while(!p.eat(R_PAREN) && !p.at(EOF)) {
			if(!p.expect(STRING)) {
				break;
			}
			if(p.eat(R_PAREN)) {
				break;
			}
			p.expect(COMMA);
		}
	}

	private static void parseReg(Parser p) {
		p.expect(L_PAREN);
		if(p.atTs(PATH_NAME_REF_KINDS)) {
			Marker m = p.start();
			nameRefModPath(p);
			m.complete(p, ASM_REG_SPEC);
		}
		else if(p.at(STRING)) {
			Marker m = p.start();
			p.bumpAny();
			m.complete(p, ASM_REG_SPEC);
		}
		else {
			p.errAndBump("expected register name");
		}
		p.expect(R_PAREN);
	}

	private static CompletedMarker arrayExpr(Parser p) {
		Marker m = p.start();
		int exprs = 0;
		boolean hasSemi = false;
		p.bump(L_BRACK);
		while(!p.at(EOF) && !p.at(R_BRACK)) {
			exprs++;
			if(expr(p) == null) {
				break;
			}
			if(exprs == 1 && p.eat(SEMICOLON)) {
				hasSemi = true;
				continue;
			}
			if(hasSemi || !p.at(R_BRACK) && !p.expect(COMMA)) {
				break;
			}
		}
		p.expect(R_BRACK);
		return m.complete(p, ARRAY_EXPR);
	}

	private static CompletedMarker closureExpr(Parser p) {
		Marker m = p.start();
		if(p.at(FOR_KW)) {
			Types.forBinder(p);
		}
		p.eat(CONST_KW);
		p.eat(STATIC_KW);
		p.eat(ASYNC_KW);
		p.eat(GEN_KW);
		p.eat(MOVE_KW);
		if(!p.at(PIPE)) {
			p.error("expected `|`");
			return m.complete(p, CLOSURE_EXPR);
		}
		Params.paramListClosure(p);
		if(optRetType(p)) {
			while(p.at(R_ANGLE)) {
				p.errAndBump("expected a curly brace");
			}
			blockExpr(p);
		}
		else if(p.atTs(EXPR_FIRST)) {
			expr(p);
		}
		else {
			p.error("expected expression");
		}
		return m.complete(p, CLOSURE_EXPR);
	}

	private static CompletedMarker ifExpr(Parser p) {
		Marker m = p.start();
		p.bump(IF_KW);
		exprNoStruct(p);
		blockExpr(p);
		if(p.eat(ELSE_KW)) {
			if(p.at(IF_KW)) {
				ifExpr(p);
			}
			else {
				blockExpr(p);
			}
		}
		return m.complete(p, IF_EXPR);
	}

	private static void label(Parser p) {
		Marker m = p.start();
		lifetime(p);
		p.bumpAny();
		m.complete(p, LABEL);
	}

	private static CompletedMarker loopExpr(Parser p, Marker m) {
		if(m == null) {
			m = p.start();
		}
		p.bump(LOOP_KW);
		blockExpr(p);
		return m.complete(p, LOOP_EXPR);
	}

	private static CompletedMarker whileExpr(Parser p, Marker m) {
		if(m == null) {
			m = p.start();
		}
		p.bump(WHILE_KW);
		exprNoStruct(p);
		blockExpr(p);
		return m.complete(p, WHILE_EXPR);
	}

	private static CompletedMarker forExpr(Parser p, Marker m) {
		if(m == null) {
			m = p.start();
		}
		p.bump(FOR_KW);
		Patterns.pattern(p);
		p.expect(IN_KW);
		exprNoStruct(p);
		blockExpr(p);
		return m.complete(p, FOR_EXPR);
	}

	private static CompletedMarker letExpr(Parser p, Restrictions r) {
		Marker m = p.start();
		p.bump(LET_KW);
		Patterns.pattern(p);
		p.expect(EQ);
		exprLet(p, r);
		return m.complete(p, LET_EXPR);
	}

	private static CompletedMarker matchExpr(Parser p) {
		Marker m = p.start();
		p.bump(MATCH_KW);
		exprNoStruct(p);
		if(p.at(L_CURLY)) {
			matchArmList(p);
		}
		else {
			p.error("expected `{`");
		}
		return m.complete(p, MATCH_EXPR);
	}

	static void matchArmList(Parser p) {
		Marker m = p.start();
		p.eat(L_CURLY);
		Attributes.innerAttrs(p);
		while(!p.at(EOF) && !p.at(R_CURLY)) {
			if(p.at(L_CURLY)) {
				errorBlock(p, "expected match arm");
				continue;
			}
			if(p.at(COMMA)) {
				p.errAndBump("expected pattern");
				continue;
			}
			matchArm(p);
		}
		p.expect(R_CURLY);
		m.complete(p, MATCH_ARM_LIST);
	}

	private static void matchArm(Parser p) {
		Marker m = p.start();
		Attributes.outerAttrs(p);
		Patterns.patternTopR(p, TokenSet.of(EQ, IF_KW));
		if(p.at(IF_KW)) {
			matchGuard(p);
		}
		p.expect(FAT_ARROW);
		if(p.eat(COMMA)) {
			p.error("expected expression");
		}
		else {
			Parsed parsed = exprStmt(p, null);
			BlockLike blockLike = parsed == null ? BlockLike.NOT_BLOCK : parsed.blockLike;
			if(!p.eat(COMMA) && !blockLike.isBlock() && !p.at(R_CURLY)) {
				p.error("expected `,`");
			}
		}
		m.complete(p, MATCH_ARM);
	}

	private static CompletedMarker matchGuard(Parser p) {
		Marker m = p.start();
		p.bump(IF_KW);
		if(p.at(EQ)) {
			p.error("expected expression");
		}
		else {
			expr(p);
		}
		return m.complete(p, MATCH_GUARD);
	}

	static void blockExpr(Parser p) {
		if(!p.at(L_CURLY)) {
			p.error("expected a block");
			return;
		}
		Marker m = p.start();
		stmtList(p);
		m.complete(p, BLOCK_EXPR);
	}

	private static CompletedMarker stmtList(Parser p) {
		Marker m = p.start();
		p.bump(L_CURLY);
		exprBlockContents(p);
		p.expect(R_CURLY);
		return m.complete(p, STMT_LIST);
	}

	private static CompletedMarker returnExpr(Parser p) {
		Marker m = p.start();
		p.bump(RETURN_KW);
		if(p.atTs(EXPR_FIRST)) {
			expr(p);
		}
		return m.complete(p, RETURN_EXPR);
	}

	private static CompletedMarker becomeExpr(Parser p) {
		Marker m = p.start();
		p.bump(BECOME_KW);
		expr(p);
		return m.complete(p, BECOME_EXPR);
	}

	private static CompletedMarker yieldExpr(Parser p) {
		Marker m = p.start();
		p.bump(YIELD_KW);
		if(p.atTs(EXPR_FIRST)) {
			expr(p);
		}
		return m.complete(p, YIELD_EXPR);
	}

	private static CompletedMarker yeetExpr(Parser p) {
		Marker m = p.start();
		p.bump(DO_KW);
		p.bumpRemap(YEET_KW);
		if(p.atTs(EXPR_FIRST)) {
			expr(p);
		}
		return m.complete(p, YEET_EXPR);
	}

	private static CompletedMarker continueExpr(Parser p) {
		Marker m = p.start();
		p.bump(CONTINUE_KW);
		if(p.at(LIFETIME_IDENT)) {
			lifetime(p);
		}
		return m.complete(p, CONTINUE_EXPR);
	}

	private static CompletedMarker breakExpr(Parser p, Restrictions r) {
		Marker m = p.start();
		p.bump(BREAK_KW);
		if(p.at(LIFETIME_IDENT)) {
			lifetime(p);
		}
		if(p.atTs(EXPR_FIRST) && !(r.forbidStructs && p.at(L_CURLY))) {
			expr(p);
		}
		return m.complete(p, BREAK_EXPR);
	}

	private static CompletedMarker tryBlockExpr(Parser p, Marker m) {
		if(m == null) {
			m = p.start();
		}
		Marker tryModifier = p.start();
		p.bump(TRY_KW);
		if(p.eatContextualKw(BIKESHED_KW)) {
			Types.type_(p);
		}
		tryModifier.complete(p, TRY_BLOCK_MODIFIER);
		if(p.at(L_CURLY)) {
			stmtList(p);
		}
		else {
			p.error("expected a block");
		}
		return m.complete(p, BLOCK_EXPR);
	}
}
