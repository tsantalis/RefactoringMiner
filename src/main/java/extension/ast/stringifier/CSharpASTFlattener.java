package extension.ast.stringifier;

import java.util.List;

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

/**
 * Prints C# nodes the way RefactoringMiner prints Java nodes: a leaf statement ends with ";\n", a case label is "case X:\n",
 * a composite statement is printed as its header and its body, and the expressions keep the C# syntax, i.e., a?.b, x => y, new T(a).
 */
public class CSharpASTFlattener implements LangASTFlattener {

    private final StringBuilder builder = new StringBuilder();
    private final LangASTNode root;

    public CSharpASTFlattener(LangASTNode root) {
        this.root = root;
    }

    @Override
    public String getResult() {
        return builder.toString();
    }

    private void list(List<? extends LangASTNode> nodes) {
        for (int i = 0; i < nodes.size(); i++) {
            if (i > 0) builder.append(", ");
            nodes.get(i).accept(this);
        }
    }

    //the body of a composite statement, i.e., { f(); } of while (x) { f(); }, and a single statement without braces
    private void body(LangASTNode body) {
        if (body instanceof LangBlock) {
            body.accept(this);
        }
        else if (body != null) {
            builder.append("{\n");
            body.accept(this);
            builder.append("}\n");
        }
    }

    /** Declarations **/

    @Override
    public void visit(LangCompilationUnit unit) {
        for (LangASTNode child : unit.getChildren()) {
            child.accept(this);
        }
    }

    @Override
    public void visit(LangTypeDeclaration type) {
        builder.append("class ").append(type.getName()).append(" {\n");
        for (LangASTNode child : type.getChildren()) {
            child.accept(this);
        }
        builder.append("}\n");
    }

    @Override
    public void visit(LangMethodDeclaration method) {
        if (method.getReturnTypeAnnotation() != null) {
            builder.append(method.getReturnTypeAnnotation()).append(" ");
        }
        builder.append(method.getName()).append("(");
        list(method.getParameters());
        builder.append(")");
        if (method.getBody() != null) {
            builder.append(" ");
            method.getBody().accept(this);
        }
        else {
            builder.append(";\n");
        }
    }

    //int x = 1 in a declaration, x in an implicitly typed lambda
    @Override
    public void visit(LangSingleVariableDeclaration declaration) {
        if (declaration.getTypeName() != null) {
            builder.append(declaration.getTypeName()).append(" ");
        }
        builder.append(declaration.getLangSimpleName().getIdentifier());
        if (declaration.getDefaultValue() != null) {
            builder.append(" = ");
            declaration.getDefaultValue().accept(this);
        }
    }

    @Override
    public void visit(LangVariableDeclarationStatement statement) {
        for (String keyword : statement.getKeywords()) {
            builder.append(keyword).append(" ");
        }
        builder.append(statement.getTypeName()).append(" ");
        List<LangSingleVariableDeclaration> declarators = statement.getDeclarators();
        for (int i = 0; i < declarators.size(); i++) {
            if (i > 0) builder.append(", ");
            LangSingleVariableDeclaration declarator = declarators.get(i);
            builder.append(declarator.getLangSimpleName().getIdentifier());
            if (declarator.getDefaultValue() != null) {
                builder.append(" = ");
                declarator.getDefaultValue().accept(this);
            }
        }
        //a resource of a using statement is a declaration expression, i.e., var s = Open() in using (var s = Open())
        if (!(statement.getParent() instanceof LangWithStatement)) {
            builder.append(";\n");
        }
    }

    @Override
    public void visit(LangAnnotation annotation) {
        builder.append("[").append(annotation.getName());
        if (annotation.getArguments() != null && !annotation.getArguments().isEmpty()) {
            builder.append("(");
            list(annotation.getArguments());
            builder.append(")");
        }
        builder.append("]");
    }

    @Override
    public void visit(LangImportStatement statement) {
        for (LangImportStatement.LangImportItem item : statement.getImports()) {
            builder.append("using ");
            if (item.getAlias() != null && !item.getAlias().isEmpty()) {
                builder.append(item.getAlias()).append(" = ");
            }
            builder.append(item.getName()).append(";\n");
        }
    }

    @Override
    public void visit(LangImportStatement.LangImportItem item) {
        builder.append(item.getName());
    }

    @Override
    public void visit(LangComment comment) {
        builder.append(comment.getContent());
    }

    /** Statements **/

    @Override
    public void visit(LangBlock block) {
        builder.append("{\n");
        for (LangASTNode statement : block.getStatements()) {
            statement.accept(this);
        }
        builder.append("}\n");
    }

    @Override
    public void visit(LangExpressionStatement statement) {
        statement.getExpression().accept(this);
        builder.append(";\n");
    }

    @Override
    public void visit(LangReturnStatement statement) {
        builder.append("return");
        if (statement.getExpression() != null) {
            builder.append(" ");
            statement.getExpression().accept(this);
        }
        builder.append(";\n");
    }

    @Override
    public void visit(LangThrowStatement statement) {
        builder.append("throw");
        if (!statement.getExpressions().isEmpty()) {
            builder.append(" ");
            list(statement.getExpressions());
        }
        builder.append(";\n");
    }

    @Override
    public void visit(LangYieldStatement statement) {
        if (statement.getExpression() == null) {
            builder.append("yield break;\n");
            return;
        }
        builder.append("yield return ");
        statement.getExpression().accept(this);
        builder.append(";\n");
    }

    @Override
    public void visit(LangBreakStatement statement) {
        builder.append("break;\n");
    }

    @Override
    public void visit(LangContinueStatement statement) {
        builder.append("continue;\n");
    }

    @Override
    public void visit(LangPassStatement statement) {
        builder.append(";\n");
    }

    @Override
    public void visit(LangGotoStatement statement) {
        builder.append("goto ").append(statement.getTarget());
        if (statement.getCaseExpression() != null) {
            builder.append(" ");
            statement.getCaseExpression().accept(this);
        }
        builder.append(";\n");
    }

    @Override
    public void visit(LangLabeledStatement statement) {
        builder.append(statement.getLabel()).append(": ");
        statement.getStatement().accept(this);
    }

    @Override
    public void visit(LangIfStatement statement) {
        builder.append("if (");
        statement.getCondition().accept(this);
        builder.append(") ");
        body(statement.getBody());
        if (statement.getElseBody() != null) {
            builder.append("else ");
            body(statement.getElseBody());
        }
    }

    @Override
    public void visit(LangWhileStatement statement) {
        builder.append("while (");
        statement.getCondition().accept(this);
        builder.append(") ");
        body(statement.getBody());
    }

    @Override
    public void visit(LangDoStatement statement) {
        builder.append("do ");
        body(statement.getBody());
        builder.append("while (");
        statement.getCondition().accept(this);
        builder.append(");\n");
    }

    @Override
    public void visit(LangForStatement statement) {
        if (Boolean.TRUE.equals(statement.getEnhanced())) {
            builder.append("foreach (");
            list(statement.getInitializers());
            builder.append(" in ");
            statement.getCondition().accept(this);
        }
        else {
            builder.append("for (");
            List<LangSingleVariableDeclaration> declarations = statement.getInitializers();
            if (!declarations.isEmpty()) {
                builder.append(declarations.get(0).getTypeName()).append(" ");
                for (int i = 0; i < declarations.size(); i++) {
                    if (i > 0) builder.append(", ");
                    builder.append(declarations.get(i).getLangSimpleName().getIdentifier());
                    if (declarations.get(i).getDefaultValue() != null) {
                        builder.append(" = ");
                        declarations.get(i).getDefaultValue().accept(this);
                    }
                }
            }
            list(statement.getInitializerExpressions());
            builder.append("; ");
            if (statement.getCondition() != null) {
                statement.getCondition().accept(this);
            }
            builder.append("; ");
            list(statement.getUpdates());
        }
        builder.append(") ");
        body(statement.getBody());
    }

    @Override
    public void visit(LangSwitchStatement statement) {
        builder.append("switch (");
        statement.getExpression().accept(this);
        builder.append(") {\n");
        for (LangASTNode sectionStatement : statement.getSectionStatements()) {
            sectionStatement.accept(this);
        }
        builder.append("}\n");
    }

    //case 1:, case int n when n > 0:, default:
    @Override
    public void visit(LangCaseStatement statement) {
        if (statement.getPattern() == null) {
            builder.append("default");
        }
        else {
            builder.append("case ");
            statement.getPattern().accept(this);
        }
        if (statement.getGuard() != null) {
            builder.append(" when ");
            statement.getGuard().accept(this);
        }
        builder.append(":\n");
    }

    @Override
    public void visit(LangTryStatement statement) {
        builder.append("try ");
        statement.getBody().accept(this);
        for (LangCatchClause catchClause : statement.getCatchClauses()) {
            catchClause.accept(this);
        }
        if (statement.getFinallyBlock() != null) {
            builder.append("finally ");
            statement.getFinallyBlock().accept(this);
        }
    }

    @Override
    public void visit(LangCatchClause catchClause) {
        builder.append("catch ");
        if (!catchClause.getExceptionTypes().isEmpty()) {
            builder.append("(");
            catchClause.getExceptionTypes().get(0).accept(this);
            if (catchClause.getExceptionVariable() != null) {
                builder.append(" ");
                catchClause.getExceptionVariable().accept(this);
            }
            builder.append(") ");
        }
        if (catchClause.getFilter() != null) {
            builder.append("when (");
            catchClause.getFilter().accept(this);
            builder.append(") ");
        }
        catchClause.getBody().accept(this);
    }

    @Override
    public void visit(LangLockStatement statement) {
        builder.append("lock (");
        statement.getExpression().accept(this);
        builder.append(") ");
        body(statement.getBody());
    }

    //checked { ... }, unchecked { ... } and unsafe { ... }
    @Override
    public void visit(LangKeywordBlock statement) {
        builder.append(statement.getKeyword()).append(" ");
        statement.getBody().accept(this);
    }

    //using (var s = Open()) { ... }, whose resource is printed alone as var s = Open()
    @Override
    public void visit(LangWithStatement statement) {
        builder.append("using (");
        list(statement.getContextItems());
        builder.append(") ");
        body(statement.getBody());
    }

    @Override
    public void visit(LangWithContextItem item) {
        item.getContextExpression().accept(this);
    }

    /** Expressions **/

    @Override
    public void visit(LangSimpleName name) {
        builder.append(name.getIdentifier());
    }

    @Override
    public void visit(LangFieldAccess access) {
        access.getExpression().accept(this);
        builder.append(access.isNullConditional() ? "?." : ".");
        access.getName().accept(this);
    }

    @Override
    public void visit(LangIndexAccess access) {
        access.getTarget().accept(this);
        builder.append(access.isNullConditional() ? "?[" : "[");
        LangASTNode index = access.getIndex();
        if (index instanceof LangTupleLiteral tuple) {
            list(tuple.getElements());
        }
        else {
            index.accept(this);
        }
        builder.append("]");
    }

    //f<T>(name: a, ref b, out var c)
    @Override
    public void visit(LangMethodInvocation call) {
        call.getExpression().accept(this);
        if (call.getTypeArguments() != null) {
            builder.append(call.getTypeArguments());
        }
        builder.append("(");
        arguments(call.getArguments(), call.getArgumentPrefixes());
        builder.append(")");
    }

    private void arguments(List<LangASTNode> arguments, List<String> prefixes) {
        for (int i = 0; i < arguments.size(); i++) {
            if (i > 0) builder.append(", ");
            if (i < prefixes.size()) {
                builder.append(prefixes.get(i));
            }
            arguments.get(i).accept(this);
        }
    }

    //new T(a), new T[n], new T[] { 1 }, new() { X = 1 }
    @Override
    public void visit(LangObjectCreation creation) {
        builder.append("new");
        if (creation.getTypeName() != null) {
            builder.append(" ").append(creation.getTypeName());
        }
        if (creation.isArray()) {
            if (creation.getDimensions().isEmpty()) {
                builder.append(creation.getRankSpecifiers());
            }
            else {
                builder.append("[");
                list(creation.getDimensions());
                builder.append("]");
                String ranks = creation.getRankSpecifiers();
                //the first rank holds the dimensions, i.e., [] of [n][]
                int first = ranks.indexOf(']');
                builder.append(first >= 0 ? ranks.substring(first + 1) : "");
            }
        }
        //a target-typed new() { X = 1 } keeps its parentheses, unlike new T() { X = 1 }, as new { X = 1 } is an anonymous object
        else if (creation.getTypeName() == null || creation.getInitializer() == null || !creation.getArguments().isEmpty()) {
            builder.append("(");
            arguments(creation.getArguments(), creation.getArgumentPrefixes());
            builder.append(")");
        }
        if (creation.getInitializer() != null) {
            builder.append(" ");
            creation.getInitializer().accept(this);
        }
    }

    @Override
    public void visit(LangAssignment assignment) {
        assignment.getLeftSide().accept(this);
        builder.append(" ").append(assignment.getOperator()).append(" ");
        assignment.getRightSide().accept(this);
    }

    @Override
    public void visit(LangInfixExpression expression) {
        expression.getLeft().accept(this);
        builder.append(" ").append(expression.getOperator().getSymbol()).append(" ");
        expression.getRight().accept(this);
    }

    @Override
    public void visit(LangPrefixExpression expression) {
        builder.append(expression.getOperator().getSymbol());
        expression.getOperand().accept(this);
    }

    @Override
    public void visit(LangPostfixExpression expression) {
        expression.getOperand().accept(this);
        builder.append(expression.getOperator().getSymbol());
    }

    @Override
    public void visit(LangTernaryExpression expression) {
        expression.getCondition().accept(this);
        builder.append(" ? ");
        expression.getThenExpression().accept(this);
        builder.append(" : ");
        expression.getElseExpression().accept(this);
    }

    @Override
    public void visit(LangParenthesizedExpression expression) {
        builder.append("(");
        expression.getParenthesizedExpression().accept(this);
        builder.append(")");
    }

    @Override
    public void visit(LangCastExpression cast) {
        if (cast.isAs()) {
            cast.getExpression().accept(this);
            builder.append(" as ").append(cast.getTypeName());
        }
        else {
            builder.append("(").append(cast.getTypeName()).append(")");
            cast.getExpression().accept(this);
        }
    }

    @Override
    public void visit(LangIsExpression expression) {
        expression.getExpression().accept(this);
        builder.append(" is ");
        expression.getPattern().accept(this);
    }

    @Override
    public void visit(LangTokenExpression expression) {
        builder.append(expression.getText());
    }

    @Override
    public void visit(LangAwaitExpression expression) {
        builder.append("await ");
        expression.getExpression().accept(this);
    }

    //x => x + 1, (int a, int b) => { ... }, () => f()
    @Override
    public void visit(LangLambdaExpression lambda) {
        List<LangASTNode> parameters = lambda.getParameters();
        boolean typed = parameters.stream().anyMatch(p -> p instanceof LangSingleVariableDeclaration d && d.getTypeName() != null);
        if (parameters.size() == 1 && !typed) {
            parameters.get(0).accept(this);
        }
        else {
            builder.append("(");
            list(parameters);
            builder.append(")");
        }
        builder.append(" => ");
        lambda.getBody().accept(this);
    }

    /** Literals **/

    @Override
    public void visit(LangBooleanLiteral literal) {
        builder.append(literal.getValue());
    }

    @Override
    public void visit(LangNumberLiteral literal) {
        builder.append(literal.getValue());
    }

    //the literal as written, with its quotes and prefixes, i.e., "a", @"a\b", 'c'
    @Override
    public void visit(LangStringLiteral literal) {
        builder.append(literal.getValue());
    }

    @Override
    public void visit(LangNullLiteral literal) {
        builder.append("null");
    }

    //a collection expression, i.e., [1, ..rest]
    @Override
    public void visit(LangListLiteral literal) {
        builder.append("[");
        list(literal.getElements());
        builder.append("]");
    }

    @Override
    public void visit(LangTupleLiteral literal) {
        builder.append("(");
        list(literal.getElements());
        builder.append(")");
    }

    /** Python nodes, which the C# builders do not create **/

    @Override
    public void visit(LangDictionaryLiteral literal) {
        //an anonymous object, i.e., new { A = 1, b.C }, where the name of the member b.C is implied by its value
        builder.append("new {");
        String separator = " ";
        for (LangDictionaryLiteral.Entry entry : literal.getEntries()) {
            builder.append(separator);
            if (entry.getStartChar() != entry.getValue().getStartChar()) {
                entry.getKey().accept(this);
                builder.append(" = ");
            }
            entry.getValue().accept(this);
            separator = ", ";
        }
        builder.append(" }");
    }

    @Override
    public void visit(LangTemplateStringExpression expression) {
    }

    @Override
    public void visit(LangTemplateExpressionPart part) {
    }

    @Override
    public void visit(LangDelStatement statement) {
    }

    @Override
    public void visit(LangGlobalStatement statement) {
    }

    @Override
    public void visit(LangNonLocalStatement statement) {
    }

    @Override
    public void visit(LangAsyncStatement statement) {
    }

    @Override
    public void visit(LangAssertStatement statement) {
    }

    @Override
    public void visit(LangVariablePattern pattern) {
    }

    @Override
    public void visit(LangAsPattern pattern) {
    }

    @Override
    public void visit(LangLiteralPattern pattern) {
    }

    @Override
    public void visit(LangSliceExpression expression) {
    }

    @Override
    public void visit(LangEllipsisLiteral literal) {
    }

    @Override
    public void visit(LangComprehensionExpression expression) {
    }

    @Override
    public void visit(LangComprehensionExpression.LangComprehensionClause clause) {
    }
}
