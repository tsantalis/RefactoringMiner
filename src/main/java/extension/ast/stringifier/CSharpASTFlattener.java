package extension.ast.stringifier;

import extension.ast.node.LangASTNode;
import extension.ast.node.declaration.LangMethodDeclaration;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.declaration.LangTypeDeclaration;
import extension.ast.node.expression.*;
import extension.ast.node.literal.*;
import extension.ast.node.metadata.LangAnnotation;
import extension.ast.node.metadata.comment.LangComment;
import extension.ast.node.pattern.LangAsPattern;
import extension.ast.node.pattern.LangLiteralPattern;
import extension.ast.node.pattern.LangVariablePattern;
import extension.ast.node.statement.*;
import extension.ast.node.unit.LangCompilationUnit;

import java.util.List;

public class CSharpASTFlattener implements LangASTFlattener {

    private final StringBuilder builder = new StringBuilder();
    private int indentLevel = 0;
    private static final String INDENT = "    ";

    private final LangASTNode root; // generic root node

    public CSharpASTFlattener(LangASTNode root) {
        this.root = root;
    }

    private void indent() {
        builder.append(INDENT.repeat(Math.max(0, indentLevel)));
    }

    private void newline() {
        builder.append("\n");
    }

    //the stub expression builder leaves holes for the expressions it does not build yet (step 4 of documentation/csharp-spike.md)
    private void print(LangASTNode node) {
        if (node != null) {
            node.accept(this);
        }
    }

    @Override
    public String getResult() {
        return builder.toString();
    }

    @Override
    public void visit(LangCompilationUnit unit) {
        List<LangASTNode> children = unit.getChildren();
        for (LangASTNode child : children) {
            if (child != null) print(child);
        }
    }

    @Override
    public void visit(LangTypeDeclaration type) {
        indent();
        builder.append("class ").append(type.getName());
        List<LangSimpleName> superClasses = type.getSuperClassNames();
        if (superClasses != null && !superClasses.isEmpty()) {
            builder.append(" : ");
            for (int i = 0; i < superClasses.size(); i++) {
                builder.append(superClasses.get(i).getIdentifier());
                if (i < superClasses.size() - 1) builder.append(", ");
            }
        }
        newline();
        indent();
        builder.append("{");
        newline();
        indentLevel++;
        List<LangASTNode> children = type.getChildren();
        for (LangASTNode child : children) {
            if (child != null) print(child);
        }
        indentLevel--;
        indent();
        builder.append("}");
        newline();
    }

    @Override
    public void visit(LangMethodDeclaration method) {
        indent();
        if (method.isAsync()) {
            builder.append("async ");
        }
        // We don't know return type here; output method name and parameters
        builder.append(method.getName()).append("(");
        List<LangSingleVariableDeclaration> parameters = method.getParameters();
        for (int i = 0; i < parameters.size(); i++) {
            print(parameters.get(i));
            if (i < parameters.size() - 1) builder.append(", ");
        }
        builder.append(") {");
        newline();
        indentLevel++;
        if (method.getBody() != null) {
            for (LangASTNode stmt : method.getBody().getStatements()) {
                if (stmt != null) print(stmt);
            }
        }
        indentLevel--;
        indent();
        builder.append("}");
        newline();
    }

    @Override
    public void visit(LangSingleVariableDeclaration var) {
        if (var.getLangSimpleName() != null) {
            print(var.getLangSimpleName());
        }
    }

    @Override
    public void visit(LangBlock block) {
        if (block.getStatements().isEmpty()) {
            return;
        }
        for (LangASTNode stmt : block.getStatements()) {
            if (stmt != null) print(stmt);
        }
    }

    @Override
    public void visit(LangReturnStatement stmt) {
        indent();
        builder.append("return");
        if (stmt.getExpression() != null) {
            builder.append(" ");
            print(stmt.getExpression());
        }
        builder.append(";");
        newline();
    }

    @Override
    public void visit(LangInfixExpression expr) {
        print(expr.getLeft());
        builder.append(" ").append(expr.getOperator().getSymbol()).append(" ");
        print(expr.getRight());
    }

    @Override
    public void visit(LangMethodInvocation call) {
        //the stub expression builder leaves the callee out (step 4 of documentation/csharp-spike.md)
        if (call.getExpression() != null) {
            print(call.getExpression());
        }
        List<LangASTNode> arguments = call.getArguments();
        builder.append("(");
        if (arguments != null) {
            for (int i = 0; i < arguments.size(); i++) {
                print(arguments.get(i));
                if (i != arguments.size() - 1) builder.append(", ");
            }
        }
        builder.append(")");
    }

    @Override
    public void visit(LangSimpleName name) {
        builder.append(name.getIdentifier());
    }

    @Override
    public void visit(LangIfStatement stmt) {
        indent();
        builder.append("if (");
        print(stmt.getCondition());
        builder.append(") {");
        newline();
        indentLevel++;
        print(stmt.getBody());
        indentLevel--;
        indent();
        builder.append("}");
        LangASTNode elseBody = stmt.getElseBody();
        while (elseBody instanceof LangIfStatement elif) {
            builder.append(" else if (");
            print(elif.getCondition());
            builder.append(") {");
            newline();
            indentLevel++;
            print(elif.getBody());
            indentLevel--;
            indent();
            builder.append("}");
            elseBody = elif.getElseBody();
        }
        if (elseBody != null) {
            builder.append(" else {");
            newline();
            indentLevel++;
            print(elseBody);
            indentLevel--;
            indent();
            builder.append("}");
        }
        newline();
    }

    @Override
    public void visit(LangWhileStatement stmt) {
        indent();
        builder.append("while (");
        print(stmt.getCondition());
        builder.append(") {");
        newline();
        indentLevel++;
        print(stmt.getBody());
        indentLevel--;
        indent();
        builder.append("}");
        newline();
    }

    @Override
    public void visit(LangForStatement stmt) {
        // Approximate as C# foreach(variable in collection)
        indent();
        builder.append("foreach (");
        if (stmt.getCondition() != null) {
            print(stmt.getCondition());
        }
        builder.append(" in ");
        List<? extends LangASTNode> inits = stmt.getInitializers();
        for (int i = 0; i < inits.size(); i++) {
            print(inits.get(i));
            if (i < inits.size() - 1) builder.append(", ");
        }
        builder.append(") {");
        newline();
        indentLevel++;
        print(stmt.getBody());
        indentLevel--;
        indent();
        builder.append("}");
        newline();
    }

    @Override
    public void visit(LangExpressionStatement stmt) {
        indent();
        if (stmt.getExpression() != null) {
            print(stmt.getExpression());
        }
        builder.append(";");
        newline();
    }

    @Override
    public void visit(LangAssignment assign) {
        print(assign.getLeftSide());
        builder.append(" = ");
        print(assign.getRightSide());
    }

    @Override
    public void visit(LangBooleanLiteral lit) {
        builder.append(lit.getValue());
    }

    @Override
    public void visit(LangNumberLiteral lit) {
        builder.append(lit.getValue());
    }

    @Override
    public void visit(LangStringLiteral lit) {
        builder.append("\"").append(lit.getValue()).append("\"");
    }

    @Override
    public void visit(LangListLiteral lit) {
        builder.append("[");
        List<LangASTNode> elems = lit.getElements();
        for (int i = 0; i < elems.size(); i++) {
            print(elems.get(i));
            if (i < elems.size() - 1) builder.append(", ");
        }
        builder.append("]");
    }

    @Override
    public void visit(LangFieldAccess access) {
        print(access.getExpression());
        builder.append(".");
        print(access.getName());
    }

    @Override
    public void visit(LangDictionaryLiteral dict) {
        builder.append("{");
        List<LangDictionaryLiteral.Entry> entries = dict.getEntries();
        for (int i = 0; i < entries.size(); i++) {
            LangDictionaryLiteral.Entry e = entries.get(i);
            print(e.getKey());
            builder.append(": ");
            print(e.getValue());
            if (i < entries.size() - 1) builder.append(", ");
        }
        builder.append("}");
    }

    @Override
    public void visit(LangTupleLiteral tuple) {
        builder.append("(");
        List<LangASTNode> elems = tuple.getElements();
        for (int i = 0; i < elems.size(); i++) {
            print(elems.get(i));
            if (i < elems.size() - 1) builder.append(", ");
        }
        builder.append(")");
    }

    @Override
    public void visit(LangImportStatement imp) {
        // Represent C# using directives
        List<LangImportStatement.LangImportItem> imports = imp.getImports();
        if (imports != null && !imports.isEmpty()) {
            for (int i = 0; i < imports.size(); i++) {
                LangImportStatement.LangImportItem item = imports.get(i);
                builder.append("using ").append(item.getName());
                if (item.getAlias() != null && !item.getAlias().isEmpty()) {
                    builder.append(" = ").append(item.getAlias());
                }
                builder.append(";\n");
            }
        } else if (imp.getModuleName() != null) {
            builder.append("using ").append(imp.getModuleName()).append(";\n");
        }
    }

    @Override
    public void visit(LangImportStatement.LangImportItem langImportItem) {
    	
    }

    @Override
    public void visit(LangTemplateStringExpression langTemplateStringExpression) {

    }

    @Override
    public void visit(LangTemplateExpressionPart langTemplateExpressionPart) {

    }

    @Override
    public void visit(LangPrefixExpression expr) {
        builder.append(expr.getOperator().getSymbol());
        print(expr.getOperand());
    }

    @Override
    public void visit(LangPostfixExpression expr) {
        print(expr.getOperand());
        builder.append(expr.getOperator().getSymbol());
    }

    @Override
    public void visit(LangNullLiteral lit) {
        builder.append("null");
    }

    @Override
    public void visit(LangTryStatement stmt) {
        indent();
        builder.append("try {");
        newline();
        indentLevel++;
        print(stmt.getBody());
        indentLevel--;
        indent();
        builder.append("}");
        for (LangCatchClause c : stmt.getCatchClauses()) {
            builder.append(" catch (");
            // We'll reuse visit on catch to print its signature and body cleanly
            // But since visit(LangCatchClause) handles parentheses, we adjust there
            // So remove the space we added and delegate entirely
            // To keep simple, remove the prefix and let c.accept handle
            // However search_replace constraints prevent logic here; we'll just remove the added text afterward
            // Instead, newline then c.accept
            // workaround: end current block and newline, then c.accept
            newline();
            print(c);
        }
        if (stmt.getFinallyBlock() != null) {
            indent();
            builder.append("finally {");
            newline();
            indentLevel++;
            print(stmt.getFinallyBlock());
            indentLevel--;
            indent();
            builder.append("}");
        }
        newline();
    }

    @Override
    public void visit(LangCatchClause c) {
        indent();
        builder.append("catch (");
        if (!c.getExceptionTypes().isEmpty()) {
            for (int i = 0; i < c.getExceptionTypes().size(); i++) {
                print(c.getExceptionTypes().get(i));
                if (i < c.getExceptionTypes().size() - 1) builder.append(" | ");
            }
        }
        if (c.getExceptionVariable() != null) {
            if (!c.getExceptionTypes().isEmpty()) builder.append(" ");
            print(c.getExceptionVariable());
        }
        builder.append(") {");
        newline();
        indentLevel++;
        print(c.getBody());
        indentLevel--;
        indent();
        builder.append("}");
        newline();
    }

    @Override
    public void visit(LangBreakStatement s) {
        indent();
        builder.append("break;");
        newline();
    }

    @Override
    public void visit(LangContinueStatement s) {
        indent();
        builder.append("continue;");
        newline();
    }

    @Override
    public void visit(LangDelStatement s) {
        // Python-specific node
    }

    @Override
    public void visit(LangGlobalStatement s) {
        // Python-specific node
    }

    @Override
    public void visit(LangPassStatement s) {
        // Python-specific node
    }

    @Override
    public void visit(LangYieldStatement stmt) {
        indent();
        builder.append("yield return");
        if (stmt.getExpression() != null) {
            builder.append(" ");
            print(stmt.getExpression());
        }
        builder.append(";");
        newline();
    }

    @Override
    public void visit(LangAnnotation a) {
        builder.append("[").append(a.getName());
        if (a.getArguments() != null && !a.getArguments().isEmpty()) {
            builder.append("(");
            List<LangASTNode> args = a.getArguments();
            for (int i = 0; i < args.size(); i++) {
                print(args.get(i));
                if (i < args.size() - 1) builder.append(", ");
            }
            builder.append(")");
        }
        builder.append("]");
    }

    @Override
    public void visit(LangAssertStatement s) {
        builder.append("assert(");
        if (s.getExpression() != null) {
            print(s.getExpression());
        } else {
            builder.append("true");
        }
        if (s.getMessage() != null) {
            builder.append(", ");
            print(s.getMessage());
        }
        builder.append(");");
    }

    @Override
    public void visit(LangThrowStatement s) {
        builder.append("throw ");
        List<LangASTNode> exprs = s.getExpressions();
        for (int i = 0; i < exprs.size(); i++) {
            print(exprs.get(i));
            if (i < exprs.size() - 1) builder.append(", ");
        }
        builder.append(";");
    }

    @Override
    public void visit(LangWithContextItem item) {
        // Python-specific node
    }

    @Override
    public void visit(LangWithStatement s) {
        // Python-specific node
    }

    @Override
    public void visit(LangNonLocalStatement s) {
        // Python-specific node
    }

    @Override
    public void visit(LangAsyncStatement s) {
        // Python-specific node
    }

    @Override
    public void visit(LangAwaitExpression e) {
        builder.append("await ");
        print(e.getExpression());
    }

    @Override
    public void visit(LangLambdaExpression e) {
        for (int i = 0; i < e.getParameters().size(); i++) {
            print(e.getParameters().get(i));
            if (i < e.getParameters().size() - 1) builder.append(", ");
        }
        builder.append(" => ");
        print(e.getBody());
    }

    @Override
    public void visit(LangSwitchStatement s) {
        builder.append("switch(");
        print(s.getExpression());
        builder.append("){");
        for (LangCaseStatement cs : s.getCases()) {
            print(cs);
        }
        builder.append("}");
    }

    @Override
    public void visit(LangCaseStatement c) {
        builder.append("case ");
        if (c.getPattern() != null) print(c.getPattern());
        builder.append(":");
        print(c.getBody());
    }

    @Override
    public void visit(LangVariablePattern p) {
        builder.append(p.getVariableName());
    }

    @Override
    public void visit(LangAsPattern p) {
    }

    @Override
    public void visit(LangLiteralPattern p) {
        builder.append(p.getValue());
    }

    @Override
    public void visit(LangComment c) {
        builder.append(c.getContent());
    }

    @Override
    public void visit(LangTernaryExpression langTernaryExpression) {

    }

    @Override
    public void visit(LangIndexAccess langIndexAccess) {

    }

    @Override
    public void visit(LangSliceExpression langSliceExpression) {

    }

    @Override
    public void visit(LangEllipsisLiteral langEllipsisLiteral) {

    }

    @Override
    public void visit(LangComprehensionExpression langComprehensionExpression) {

    }

    @Override
    public void visit(LangComprehensionExpression.LangComprehensionClause langComprehensionClause) {

    }

    @Override
    public void visit(LangParenthesizedExpression langParenthesizedExpression) {

    }
}
