package extension.ast.visitor;

import java.util.Map;
import java.util.Set;

import extension.ast.node.LangASTNode;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.expression.LangAssignment;
import extension.ast.node.expression.LangCastExpression;
import extension.ast.node.expression.LangFieldAccess;
import extension.ast.node.expression.LangIsExpression;
import extension.ast.node.expression.LangMethodInvocation;
import extension.ast.node.expression.LangObjectCreation;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.expression.LangTokenExpression;
import extension.ast.node.statement.LangCaseStatement;
import extension.ast.node.statement.LangCatchClause;
import extension.ast.node.statement.LangDoStatement;
import extension.ast.node.statement.LangForStatement;
import extension.ast.node.statement.LangGotoStatement;
import extension.ast.node.statement.LangLabeledStatement;
import extension.ast.node.statement.LangLockStatement;
import extension.ast.node.statement.LangSwitchStatement;
import extension.ast.node.statement.LangVariableDeclarationStatement;
import extension.ast.node.unit.LangCompilationUnit;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.OperationInvocation;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

/**
 * Collects the code elements of C# statements with the semantics of Java instead of Python:
 * variables are declared by declarations, not by assignments, a call is a call whatever the case of its name,
 * objects are created by new, and this and base are the this expressions.
 */
public class CSharpLangVisitor extends LangVisitor {

    public CSharpLangVisitor(LangCompilationUnit cu, String sourceFolder, String filePath, VariableDeclarationContainer container,
                             Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
        super(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
    }

    private void visitNode(LangASTNode node) {
        if (node != null) {
            node.accept(this);
        }
    }

    private LeafExpression leaf(LangASTNode node, CodeElementType type) {
        return new LeafExpression(cu, sourceFolder, filePath, node, type, container);
    }

    @Override
    public void visit(LangSimpleName langSimpleName) {
        String identifier = langSimpleName.getIdentifier();
        if (identifier.equals("this") || identifier.equals("base")) {
            thisExpressions.add(leaf(langSimpleName, CodeElementType.THIS_EXPRESSION));
        }
        else {
            variables.add(leaf(langSimpleName, CodeElementType.SIMPLE_NAME));
        }
    }

    //the name of the called method is not a variable, but its receiver is, i.e., items in items.Add(x)
    @Override
    public void visit(LangMethodInvocation langMethodInvocation) {
        methodInvocations.add(new OperationInvocation(cu, sourceFolder, filePath, langMethodInvocation, container, fileContent));
        LangASTNode callee = langMethodInvocation.getExpression();
        if (callee instanceof LangFieldAccess fieldAccess) {
            visitNode(fieldAccess.getExpression());
        }
        else if (!(callee instanceof LangSimpleName)) {
            visitNode(callee);
        }
        for (LangASTNode argument : langMethodInvocation.getArguments()) {
            processArgument(argument);
            visitNode(argument);
        }
    }

    //the arguments that are compound expressions, as in Java, i.e., a + b in f(a + b), but not x, 1 or this.x in f(x, 1, this.x)
    private void processArgument(LangASTNode argument) {
        if (argument instanceof LangSimpleName || argument instanceof extension.ast.node.literal.LangStringLiteral ||
                argument instanceof extension.ast.node.literal.LangBooleanLiteral || argument instanceof extension.ast.node.literal.LangNumberLiteral ||
                argument instanceof LangFieldAccess fieldAccess && (fieldAccess.getExpression() instanceof LangSimpleName || fieldAccess.getExpression() instanceof LangFieldAccess) ||
                argument instanceof extension.ast.node.expression.LangIndexAccess indexAccess && indexAccess.getTarget() instanceof LangSimpleName && simpleNameOrNumberLiteral(indexAccess.getIndex()) ||
                argument instanceof extension.ast.node.expression.LangInfixExpression infix && simpleNameOrNumberLiteral(infix.getLeft()) && simpleNameOrNumberLiteral(infix.getRight()) ||
                argument instanceof LangSingleVariableDeclaration) {
            return;
        }
        arguments.add(leaf(argument, CodeElementType.EXPRESSION));
    }

    private static boolean simpleNameOrNumberLiteral(LangASTNode node) {
        return node instanceof LangSimpleName || node instanceof extension.ast.node.literal.LangNumberLiteral;
    }

    //the infix expression alone, as in Java, without the partial expressions that the Python visitor adds
    @Override
    public void visit(extension.ast.node.expression.LangInfixExpression infix) {
        infixExpressions.add(leaf(infix, CodeElementType.INFIX_EXPRESSION));
        infixOperators.add(infix.getOperator().getSymbol());
        visitNode(infix.getLeft());
        visitNode(infix.getRight());
    }

    //a.b is a field access, whose receiver is visited too, like a Java field access or qualified name
    @Override
    public void visit(LangFieldAccess langFieldAccess) {
        variables.add(leaf(langFieldAccess, CodeElementType.FIELD_ACCESS));
        visitNode(langFieldAccess.getExpression());
    }

    //an assignment declares nothing in C#
    @Override
    public void visit(LangAssignment langAssignment) {
        assignments.add(leaf(langAssignment, CodeElementType.ASSIGNMENT));
        visitNode(langAssignment.getLeftSide());
        visitNode(langAssignment.getRightSide());
    }

    //a declared variable with its initializer, i.e., x = f() in var x = f();, or a lambda parameter
    @Override
    public void visit(LangSingleVariableDeclaration langSingleVariableDeclaration) {
        variableDeclarations.add(new VariableDeclaration(cu, sourceFolder, filePath, langSingleVariableDeclaration, container, activeVariableDeclarations, fileContent));
        //the declared name is a variable, as in Java
        variables.add(leaf(langSingleVariableDeclaration.getLangSimpleName(), CodeElementType.SIMPLE_NAME));
        visitNode(langSingleVariableDeclaration.getDefaultValue());
    }

    @Override
    public void visit(LangVariableDeclarationStatement statement) {
        for (LangSingleVariableDeclaration declarator : statement.getDeclarators()) {
            declarator.accept(this);
        }
    }

    @Override
    public void visit(LangObjectCreation creation) {
        creations.add(new ObjectCreation(cu, sourceFolder, filePath, creation, container, fileContent));
        for (LangASTNode argument : creation.getArguments()) {
            processArgument(argument);
            visitNode(argument);
        }
        for (LangASTNode dimension : creation.getDimensions()) {
            visitNode(dimension);
        }
        visitNode(creation.getInitializer());
    }

    @Override
    public void visit(LangCastExpression cast) {
        castExpressions.add(leaf(cast, CodeElementType.CAST_EXPRESSION));
        visitNode(cast.getExpression());
    }

    //o is string s is a pattern instanceof, o is string an instanceof, and o is null or o is > 0 are comparisons
    @Override
    public void visit(LangIsExpression isExpression) {
        if (isExpression.getTypeName() != null) {
            if (isExpression.getDeclarations().isEmpty()) {
                instanceofExpressions.add(leaf(isExpression, CodeElementType.INSTANCEOF_EXPRESSION));
            }
            else {
                patternInstanceofExpressions.add(leaf(isExpression, CodeElementType.PATTERN_INSTANCEOF_EXPRESSION));
            }
        }
        visitNode(isExpression.getExpression());
        visitNode(isExpression.getPattern());
    }

    //a lambda is a code element of its own, whose parameters and body belong to its lambda object, as in Java
    @Override
    public void visit(extension.ast.node.expression.LangLambdaExpression lambda) {
        lambdas.add(new gr.uom.java.xmi.decomposition.LambdaExpressionObject(cu, sourceFolder, filePath, lambda, container, activeVariableDeclarations, fileContent));
    }

    @Override
    public void visit(LangTokenExpression tokenExpression) {
        for (LangASTNode child : tokenExpression.getChildren()) {
            visitNode(child);
        }
    }

    @Override
    public void visit(LangForStatement langForStatement) {
        for (LangASTNode initializer : langForStatement.getInitializerExpressions()) {
            visitNode(initializer);
        }
        super.visit(langForStatement);
    }

    @Override
    public void visit(LangSwitchStatement langSwitchStatement) {
        visitNode(langSwitchStatement.getExpression());
        for (LangASTNode statement : langSwitchStatement.getSectionStatements()) {
            visitNode(statement);
        }
    }

    @Override
    public void visit(LangCaseStatement langCaseStatement) {
        visitNode(langCaseStatement.getPattern());
        visitNode(langCaseStatement.getGuard());
        visitNode(langCaseStatement.getBody());
    }

    @Override
    public void visit(LangCatchClause langCatchClause) {
        visitNode(langCatchClause.getFilter());
        visitNode(langCatchClause.getBody());
    }

    @Override
    public void visit(LangDoStatement statement) {
        visitNode(statement.getBody());
        visitNode(statement.getCondition());
    }

    @Override
    public void visit(LangLockStatement statement) {
        visitNode(statement.getExpression());
        visitNode(statement.getBody());
    }

    @Override
    public void visit(LangLabeledStatement statement) {
        visitNode(statement.getStatement());
    }

    @Override
    public void visit(LangGotoStatement statement) {
        visitNode(statement.getCaseExpression());
    }
}
