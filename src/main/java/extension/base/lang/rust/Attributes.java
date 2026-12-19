package extension.base.lang.rust;

import static extension.base.lang.rust.Grammar.*;
import static extension.base.lang.rust.SyntaxKind.*;

import extension.base.lang.rust.Parser.Marker;

/** Attributes and doc comments: ported from rust-analyzer crates/parser/src/grammar/attributes.rs (MIT OR Apache-2.0). */
final class Attributes {
	private Attributes() {
	}

	static void innerAttrs(Parser p) {
		while(p.at(INNER_DOC_COMMENT) || (p.at(POUND) && p.nthAt(1, BANG))) {
			attr(p, true);
		}
	}

	static void outerAttrs(Parser p) {
		while(p.atTs(OUTER_ATTR_FIRST)) {
			attr(p, false);
		}
	}

	private static void attr(Parser p, boolean inner) {
		if((inner && p.at(INNER_DOC_COMMENT)) || (!inner && p.at(OUTER_DOC_COMMENT))) {
			Marker m = p.start();
			p.bumpAny();
			m.complete(p, DOC_COMMENT);
			return;
		}
		Marker attr = p.start();
		p.bump(POUND);
		if(inner) {
			p.bump(BANG);
		}
		if(p.expect(L_BRACK)) {
			meta(p);
			p.expect(R_BRACK);
		}
		attr.complete(p, ATTR);
	}

	private static void cfgAttrMeta(Parser p, Marker m) {
		p.eatContextualKw(CFG_ATTR_KW);
		p.bump(L_PAREN);
		cfgPredicate(p);
		p.expect(COMMA);
		while(!p.at(R_PAREN) && !p.at(EOF)) {
			meta(p);
			if(!p.eat(COMMA)) {
				break;
			}
		}
		p.expect(R_PAREN);
		m.complete(p, CFG_ATTR_META);
	}

	static void cfgPredicate(Parser p) {
		Marker m = p.start();
		if(p.eat(TRUE_KW) || p.eat(FALSE_KW)) {
			m.complete(p, CFG_ATOM);
			return;
		}
		p.expect(IDENT);
		if(p.eat(EQ)) {
			if(p.at(IDENT)) {
				p.errAndBump("expected a string literal");
			}
			else {
				p.expect(STRING);
			}
			m.complete(p, CFG_ATOM);
		}
		else if(p.at(L_PAREN)) {
			delimited(p, L_PAREN, R_PAREN, COMMA, "expected a cfg predicate", CFG_PREDICATE_FIRST_SET, q -> {
				if(q.atTs(CFG_PREDICATE_FIRST_SET)) {
					cfgPredicate(q);
					return true;
				}
				return false;
			});
			m.complete(p, CFG_COMPOSITE);
		}
		else {
			m.complete(p, CFG_ATOM);
		}
	}

	private static void cfgMeta(Parser p, Marker m) {
		p.eatContextualKw(CFG_KW);
		p.bump(L_PAREN);
		cfgPredicate(p);
		p.eat(COMMA);
		p.expect(R_PAREN);
		m.complete(p, CFG_META);
	}

	static void meta(Parser p) {
		Marker m = p.start();
		if(p.eat(UNSAFE_KW)) {
			p.expect(L_PAREN);
			meta(p);
			p.expect(R_PAREN);
			m.complete(p, UNSAFE_META);
			return;
		}
		if(p.nthAt(1, L_PAREN)) {
			if(p.atContextualKw(CFG_ATTR_KW)) {
				cfgAttrMeta(p, m);
				return;
			}
			else if(p.atContextualKw(CFG_KW)) {
				cfgMeta(p, m);
				return;
			}
		}
		Paths.attrPath(p);
		SyntaxKind current = p.current();
		if(current == EQ && !p.at(FAT_ARROW) && !p.at(EQ2)) {
			p.bump(EQ);
			if(Expressions.expr(p) == null) {
				p.error("expected expression");
			}
			m.complete(p, KEY_VALUE_META);
		}
		else if(current == L_PAREN || current == L_BRACK || current == L_CURLY) {
			Items.tokenTree(p);
			m.complete(p, TOKEN_TREE_META);
		}
		else {
			m.complete(p, PATH_META);
		}
	}
}
