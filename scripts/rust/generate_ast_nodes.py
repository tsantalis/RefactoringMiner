#!/usr/bin/env python3
"""Generates extension/base/lang/rust/ast/RustAst.java, the typed view of rust-analyzer's syntax tree, from
rust-analyzer's crates/syntax/src/ast/generated/nodes.rs (itself generated from rust.ungram).

Usage: python3 -I scripts/rust/generate_ast_nodes.py <rust-analyzer> <output .java>

Translated from nodes.rs:
- pub struct X (an AST node of one SyntaxKind) -> a class X with its accessors:
  support::child -> the first child node of the type, support::children -> all of them, support::token(T![t]) -> the
  first child token of the kind;
- pub enum E { A(A), ... } -> an interface E implemented by its variants (Stmt::Item makes Item extend Stmt);
- impl ast::HasX for Y {} -> Y implements the trait interface HasX (the traits of ast/traits.rs, written below);
- the AnyHasX structs are left out (a Java interface type does the same).
The accessors that rust-analyzer writes by hand in ast/node_ext.rs and ast/expr_ext.rs, which pick a child by its
position (i.e., the self type and the trait of an impl, the operands of a binary expression), are ported in EXTRAS.
"""
import re
import sys

JAVA_KEYWORDS = {'abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class', 'const', 'continue',
                 'default', 'do', 'double', 'else', 'enum', 'extends', 'final', 'finally', 'float', 'for', 'goto', 'if',
                 'implements', 'import', 'instanceof', 'int', 'interface', 'long', 'native', 'new', 'package', 'private',
                 'protected', 'public', 'return', 'short', 'static', 'strictfp', 'super', 'switch', 'synchronized', 'this',
                 'throw', 'throws', 'transient', 'try', 'void', 'volatile', 'while', 'true', 'false', 'null', 'var',
                 'record', 'yield', 'sealed', 'permits'}

# the traits of ast/traits.rs: interface -> Java default methods
TRAITS = {
    'HasName': ['default Name name() { return child(syntax(), Name.class); }'],
    'HasVisibility': ['default Visibility visibility() { return child(syntax(), Visibility.class); }'],
    'HasLoopBody': ['default BlockExpr loopBody() { return child(syntax(), BlockExpr.class); }',
                    'default Label label() { return child(syntax(), Label.class); }'],
    'HasArgList': ['default ArgList argList() { return child(syntax(), ArgList.class); }'],
    'HasModuleItem': ['default List<Item> items() { return children(syntax(), Item.class); }'],
    'HasGenericParams': ['default GenericParamList genericParamList() { return child(syntax(), GenericParamList.class); }',
                         'default WhereClause whereClause() { return child(syntax(), WhereClause.class); }'],
    'HasGenericArgs': ['default GenericArgList genericArgList() { return child(syntax(), GenericArgList.class); }'],
    'HasTypeBounds': ['default TypeBoundList typeBoundList() { return child(syntax(), TypeBoundList.class); }',
                      'default RustSyntaxNode colonToken() { return token(syntax(), SyntaxKind.COLON); }'],
    'HasAttrs': ['default List<Attr> attrs() { return children(syntax(), Attr.class); }',
                 'default List<DocComment> docComments() { return children(syntax(), DocComment.class); }',
                 'default List<AnyAttr> attrsWithDoc() { return children(syntax(), AnyAttr.class); }'],
}

# the accessors of ast/node_ext.rs and ast/expr_ext.rs that pick a child by its position
EXTRAS = {
    'Impl': [
        '//the implemented trait, i.e., Display in impl Display for S: the type before the for keyword',
        'public Type trait_() { RustSyntaxNode forToken = forToken(); if(forToken == null) return null; Type first = child(syntax, Type.class); return first != null && first.syntax().start() < forToken.start() ? first : null; }',
        '//the type of the impl, i.e., S in impl S and in impl Display for S',
        'public Type selfTy() { List<Type> types = children(syntax, Type.class); return trait_() != null ? (types.size() > 1 ? types.get(1) : null) : (types.isEmpty() ? null : types.get(0)); }',
    ],
    'IfExpr': [
        '//the condition; a block first is the condition only when the then branch follows it, as in rust-analyzer',
        'public Expr condition() { List<Expr> exprs = children(syntax, Expr.class); if(exprs.isEmpty()) return null; Expr first = exprs.get(0); return first instanceof BlockExpr && exprs.size() < 2 ? null : first; }',
        'public BlockExpr thenBranch() { List<Expr> exprs = children(syntax, Expr.class); return exprs.size() > 1 && exprs.get(1) instanceof BlockExpr block ? block : null; }',
        '//the else branch, a BlockExpr or an IfExpr',
        'public Expr elseBranch() { List<Expr> exprs = children(syntax, Expr.class); return exprs.size() > 2 && (exprs.get(2) instanceof BlockExpr || exprs.get(2) instanceof IfExpr) ? exprs.get(2) : null; }',
    ],
    'BinExpr': [
        'private static final java.util.Set<SyntaxKind> OPERATORS = java.util.EnumSet.of(SyntaxKind.PIPE2, SyntaxKind.AMP2, SyntaxKind.EQ2, SyntaxKind.NEQ, SyntaxKind.LTEQ, SyntaxKind.GTEQ, SyntaxKind.L_ANGLE, SyntaxKind.R_ANGLE,',
        '        SyntaxKind.PLUS, SyntaxKind.STAR, SyntaxKind.MINUS, SyntaxKind.SLASH, SyntaxKind.PERCENT, SyntaxKind.SHL, SyntaxKind.SHR, SyntaxKind.CARET, SyntaxKind.PIPE, SyntaxKind.AMP,',
        '        SyntaxKind.EQ, SyntaxKind.PLUSEQ, SyntaxKind.STAREQ, SyntaxKind.MINUSEQ, SyntaxKind.SLASHEQ, SyntaxKind.PERCENTEQ, SyntaxKind.SHLEQ, SyntaxKind.SHREQ, SyntaxKind.CARETEQ, SyntaxKind.PIPEEQ, SyntaxKind.AMPEQ);',
        '//the operator, the first operator token among the children',
        'public RustSyntaxNode opToken() { for(RustSyntaxNode child : syntax.children()) { if(child.isToken() && OPERATORS.contains(child.kind())) return child; } return null; }',
        'public Expr lhs() { List<Expr> exprs = children(syntax, Expr.class); return exprs.isEmpty() ? null : exprs.get(0); }',
        'public Expr rhs() { List<Expr> exprs = children(syntax, Expr.class); return exprs.size() > 1 ? exprs.get(1) : null; }',
    ],
    'PrefixExpr': [
        '//the operator, *, ! or -, the first child',
        'public RustSyntaxNode opToken() { RustSyntaxNode first = syntax.firstChild(); return first != null && first.isToken() ? first : null; }',
    ],
    'IndexExpr': [
        'public Expr base() { List<Expr> exprs = children(syntax, Expr.class); return exprs.isEmpty() ? null : exprs.get(0); }',
        'public Expr index() { List<Expr> exprs = children(syntax, Expr.class); return exprs.size() > 1 ? exprs.get(1) : null; }',
    ],
    'RangeExpr': [
        '//the operator, .. or ..=',
        'public RustSyntaxNode opToken() { for(RustSyntaxNode child : syntax.children()) { if(child.isToken() && (child.kind() == SyntaxKind.DOT2 || child.kind() == SyntaxKind.DOT2EQ)) return child; } return null; }',
        'public Expr start() { RustSyntaxNode op = opToken(); if(op == null) return null; for(RustSyntaxNode child : syntax.children()) { if(child == op) break; if(cast(child) instanceof Expr e) return e; } return null; }',
        'public Expr end() { RustSyntaxNode op = opToken(); if(op == null) return null; boolean after = false; for(RustSyntaxNode child : syntax.children()) { if(child == op) after = true; else if(after && cast(child) instanceof Expr e) return e; } return null; }',
    ],
    'Fn': [
        'public BlockExpr body() { return child(syntax, BlockExpr.class); }',
    ],
    'Const': [
        '//the value, i.e., 1 in const N: usize = 1;',
        'public Expr body() { return child(syntax, Expr.class); }',
    ],
    'Static': [
        'public Expr body() { return child(syntax, Expr.class); }',
    ],
    'ClosureExpr': [
        'public Expr body() { return child(syntax, Expr.class); }',
    ],
    'MacroDef': [
        '//the parameters, i.e., ($x:expr) in macro m($x:expr) { ... }, which only a macro with two token trees has',
        'public TokenTree args() { List<TokenTree> tts = children(syntax, TokenTree.class); return tts.size() > 1 ? tts.get(0) : null; }',
        'public TokenTree body() { List<TokenTree> tts = children(syntax, TokenTree.class); return tts.isEmpty() ? null : tts.get(tts.size() - 1); }',
    ],
    'ArgList': [
        'public List<Expr> args() { return children(syntax, Expr.class); }',
    ],
    'FormatArgsExpr': [
        'public List<FormatArgsArg> args() { return children(syntax, FormatArgsArg.class); }',
    ],
    'ForExpr': [
        '//the iterated expression, the first expression, which precedes the loop body; a block alone is the loop body',
        'public Expr iterable() { List<Expr> exprs = children(syntax, Expr.class); if(exprs.isEmpty()) return null; return exprs.size() > 1 || !(exprs.get(0) instanceof BlockExpr) ? exprs.get(0) : null; }',
    ],
    'WhileExpr': [
        '//the condition, the first expression, which precedes the loop body; a block alone is the loop body',
        'public Expr condition() { List<Expr> exprs = children(syntax, Expr.class); if(exprs.isEmpty()) return null; return exprs.size() > 1 || !(exprs.get(0) instanceof BlockExpr) ? exprs.get(0) : null; }',
    ],
    'MatchGuard': [
        'public Expr condition() { return child(syntax, Expr.class); }',
    ],
    'BlockExpr': [
        'public List<Stmt> statements() { StmtList list = stmtList(); return list == null ? List.of() : list.statements(); }',
        'public Expr tailExpr() { StmtList list = stmtList(); return list == null ? null : list.tailExpr(); }',
    ],
    'TypeAnchor': [
        '//T and Trait in <T as Trait>',
        'public Type selfTy() { return child(syntax, Type.class); }',
        'public PathType trait_() { if(asToken() == null) return null; List<Type> types = children(syntax, Type.class); return types.size() > 1 && types.get(1) instanceof PathType pathType ? pathType : null; }',
    ],
    'RangePat': [
        '//the operator, .., ..= or ...',
        'public RustSyntaxNode opToken() { for(RustSyntaxNode child : syntax.children()) { if(child.isToken() && (child.kind() == SyntaxKind.DOT2 || child.kind() == SyntaxKind.DOT2EQ || child.kind() == SyntaxKind.DOT3)) return child; } return null; }',
        'public Pat start() { RustSyntaxNode op = opToken(); if(op == null) return null; for(RustSyntaxNode child : syntax.children()) { if(child == op) break; if(cast(child) instanceof Pat p) return p; } return null; }',
        'public Pat end() { RustSyntaxNode op = opToken(); if(op == null) return null; boolean after = false; for(RustSyntaxNode child : syntax.children()) { if(child == op) after = true; else if(after && cast(child) instanceof Pat p) return p; } return null; }',
    ],
    'Literal': [
        '//the literal token, the first child that is neither an attribute nor trivia',
        'public RustSyntaxNode token() { for(RustSyntaxNode child : syntax.children()) { if(child.isToken() && !child.kind().isTrivia()) return child; } return null; }',
    ],
}


def camel(name):
    parts = name.split('_')
    result = parts[0] + ''.join(p[:1].upper() + p[1:] for p in parts[1:] if p)
    if name.endswith('_'):
        result += '_'
    return result + '_' if result in JAVA_KEYWORDS else result


def t_macro(parser_generated):
    start = parser_generated.index('macro_rules ! T_ {')
    mapping = {}
    for m in re.finditer(r'\[(.+?)\] => \{ \$ crate :: SyntaxKind :: (\w+) \};', parser_generated[start:]):
        mapping[m.group(1).replace(' ', '')] = m.group(2)
    return mapping


def impl_bodies(source, name):
    """The bodies of the inherent impl blocks of name."""
    bodies = []
    for m in re.finditer(r'^impl ' + re.escape(name) + r' \{', source, re.M):
        depth = 0
        for i in range(m.end() - 1, len(source)):
            if source[i] == '{':
                depth += 1
            elif source[i] == '}':
                depth -= 1
                if depth == 0:
                    bodies.append(source[m.end():i])
                    break
    return bodies


def main():
    ra = sys.argv[1]
    out = sys.argv[2]
    nodes = open(ra + '/crates/syntax/src/ast/generated/nodes.rs').read()
    tokens = t_macro(open(ra + '/crates/parser/src/syntax_kind/generated.rs').read())
    structs = [s for s in re.findall(r'^pub struct (\w+) \{', nodes, re.M) if not s.startswith('AnyHas')]
    enums = {}
    for m in re.finditer(r'^pub enum (\w+) \{(.*?)^\}', nodes, re.M | re.S):
        enums[m.group(1)] = [t for _, t in re.findall(r'(\w+)\((\w+)\)', m.group(2))]
    kinds = {}
    for name in structs:
        m = re.search(r'^impl AstNode for ' + name + r' \{.*?fn can_cast\(kind: SyntaxKind\) -> bool \{ kind == (\w+) \}', nodes, re.M | re.S)
        kinds[name] = m.group(1)
    traits = {}
    for trait, name in re.findall(r'^impl ast::(\w+) for (\w+) \{\}', nodes, re.M):
        if name in kinds:
            traits.setdefault(name, []).append(trait)
    # the enums each struct or enum is a variant of
    parents = {}
    for enum, variants in enums.items():
        for v in variants:
            parents.setdefault(v, []).append(enum)
    accessor = re.compile(r'pub fn (\w+)\(&self\) -> (Option<(\w+)>|AstChildren<(\w+)>)\s*\{\s*(support::child\(&self\.syntax\)|support::children\(&self\.syntax\)|support::token\(&self\.syntax, T!\[(.+?)\]\))\s*\}', re.S)
    lines = []
    w = lines.append
    w('package extension.base.lang.rust.ast;')
    w('')
    w('import java.util.ArrayList;')
    w('import java.util.List;')
    w('')
    w('import extension.base.lang.rust.RustSyntaxNode;')
    w('import extension.base.lang.rust.SyntaxKind;')
    w('')
    w('//GENERATED by scripts/rust/generate_ast_nodes.py from rust-analyzer\'s crates/syntax/src/ast/generated/nodes.rs: do not edit')
    w('/**')
    w(' * The typed view of rust-analyzer\'s syntax tree: a class per node kind, with the accessors of rust-analyzer\'s')
    w(' * {@code ast} module, an interface per {@code ast} enum (Expr, Item, Pat, Type, ...) and per {@code ast} trait (HasName, HasAttrs, ...).')
    w(' * A node is viewed with {@link #cast(RustSyntaxNode)}; an accessor gives null when the child is missing, as rust-analyzer gives None.')
    w(' */')
    w('public final class RustAst {')
    w('')
    w('    private RustAst() {')
    w('    }')
    w('')
    w('    /** A typed view of a node of the syntax tree. */')
    w('    public interface AstNode {')
    w('        RustSyntaxNode syntax();')
    w('    }')
    w('')
    w('    /** The base class of the node classes, equal when they view the same syntax node. */')
    w('    public abstract static class Node implements AstNode {')
    w('        protected final RustSyntaxNode syntax;')
    w('')
    w('        protected Node(RustSyntaxNode syntax) {')
    w('            this.syntax = syntax;')
    w('        }')
    w('')
    w('        @Override')
    w('        public RustSyntaxNode syntax() {')
    w('            return syntax;')
    w('        }')
    w('')
    w('        @Override')
    w('        public boolean equals(Object o) {')
    w('            return o instanceof Node other && other.syntax == syntax;')
    w('        }')
    w('')
    w('        @Override')
    w('        public int hashCode() {')
    w('            return System.identityHashCode(syntax);')
    w('        }')
    w('')
    w('        @Override')
    w('        public String toString() {')
    w('            return syntax.toString();')
    w('        }')
    w('    }')
    w('')
    w('    /** The typed view of the node, or null for a token or a node kind without a class (i.e., ERROR). */')
    w('    public static AstNode cast(RustSyntaxNode node) {')
    w('        if (node == null || node.isToken()) {')
    w('            return null;')
    w('        }')
    w('        return switch (node.kind()) {')
    for name in structs:
        w('            case ' + kinds[name] + ' -> new ' + name + '(node);')
    w('            default -> null;')
    w('        };')
    w('    }')
    w('')
    w('    /** The typed view of the node as the given type, or null when it is not one. */')
    w('    public static <T extends AstNode> T cast(RustSyntaxNode node, Class<T> type) {')
    w('        AstNode ast = cast(node);')
    w('        return type.isInstance(ast) ? type.cast(ast) : null;')
    w('    }')
    w('')
    w('    /** The first child node of the given type, as rust-analyzer\'s support::child. */')
    w('    public static <T extends AstNode> T child(RustSyntaxNode parent, Class<T> type) {')
    w('        for (RustSyntaxNode child : parent.children()) {')
    w('            if (!child.isToken()) {')
    w('                AstNode ast = cast(child);')
    w('                if (type.isInstance(ast)) {')
    w('                    return type.cast(ast);')
    w('                }')
    w('            }')
    w('        }')
    w('        return null;')
    w('    }')
    w('')
    w('    /** The child nodes of the given type, as rust-analyzer\'s support::children. */')
    w('    public static <T extends AstNode> List<T> children(RustSyntaxNode parent, Class<T> type) {')
    w('        List<T> result = new ArrayList<>();')
    w('        for (RustSyntaxNode child : parent.children()) {')
    w('            if (!child.isToken()) {')
    w('                AstNode ast = cast(child);')
    w('                if (type.isInstance(ast)) {')
    w('                    result.add(type.cast(ast));')
    w('                }')
    w('            }')
    w('        }')
    w('        return result;')
    w('    }')
    w('')
    w('    /** The first child token of the kind, as rust-analyzer\'s support::token. */')
    w('    public static RustSyntaxNode token(RustSyntaxNode parent, SyntaxKind kind) {')
    w('        for (RustSyntaxNode child : parent.children()) {')
    w('            if (child.isToken() && child.kind() == kind) {')
    w('                return child;')
    w('            }')
    w('        }')
    w('        return null;')
    w('    }')
    w('')
    for trait in sorted(TRAITS):
        w('    public interface ' + trait + ' extends AstNode {')
        for method in TRAITS[trait]:
            w('        ' + method)
        w('    }')
        w('')
    for enum in sorted(enums):
        supers = ['AstNode'] + sorted(parents.get(enum, []))
        w('    public interface ' + enum + ' extends ' + ', '.join(supers) + ' {')
        w('    }')
        w('')
    for name in structs:
        interfaces = sorted(traits.get(name, [])) + sorted(parents.get(name, []))
        w('    public static final class ' + name + ' extends Node' + (' implements ' + ', '.join(interfaces) if interfaces else '') + ' {')
        w('        ' + name + '(RustSyntaxNode syntax) {')
        w('            super(syntax);')
        w('        }')
        for body in impl_bodies(nodes, name):
            for m in accessor.finditer(body):
                method = camel(m.group(1))
                if m.group(3) == 'SyntaxToken':
                    kind = tokens[m.group(6).replace(' ', '')]
                    w('')
                    w('        public RustSyntaxNode ' + method + '() {')
                    w('            return token(syntax, SyntaxKind.' + kind + ');')
                    w('        }')
                elif m.group(4):
                    w('')
                    w('        public List<' + m.group(4) + '> ' + method + '() {')
                    w('            return children(syntax, ' + m.group(4) + '.class);')
                    w('        }')
                else:
                    w('')
                    w('        public ' + m.group(3) + ' ' + method + '() {')
                    w('            return child(syntax, ' + m.group(3) + '.class);')
                    w('        }')
            # every accessor of the impl block is translated
            count = len(re.findall(r'pub fn ', body))
            found = len(accessor.findall(body))
            if count != found:
                raise ValueError('untranslated accessor in impl ' + name)
        for extra in EXTRAS.get(name, []):
            if extra.startswith('//'):
                w('')
                w('        ' + extra)
            elif extra.startswith('        '):
                w('        ' + extra)
            else:
                if not lines[-1].lstrip().startswith('//'):
                    w('')
                w('        ' + extra)
        w('    }')
        w('')
    lines[-1] = '}'
    with open(out, 'w', newline='\n') as f:
        f.write('\n'.join(lines) + '\n')


if __name__ == '__main__':
    main()
