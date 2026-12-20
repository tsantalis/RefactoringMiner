package extension.ast.visitor;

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

// Visitor interface for traversing the AST
public interface LangASTVisitor {
    void visit(LangCompilationUnit langCompilationUnit);
    void visit(LangTypeDeclaration langTypeDeclaration);
    void visit(LangMethodDeclaration methodDeclaration);
    void visit(LangSingleVariableDeclaration langSingleVariableDeclaration);
    //C# only: the languages without properties need no implementation
    default void visit(extension.ast.node.declaration.LangPropertyDeclaration langPropertyDeclaration) {}
    void visit(LangBlock langBlock);
    void visit(LangReturnStatement langReturnStatement);
    void visit(LangInfixExpression langInfixExpression);
    void visit(LangMethodInvocation langMethodInvocation);
    void visit(LangSimpleName langSimpleName);
    void visit(LangIfStatement langIfStatement);
    void visit(LangWhileStatement langWhileStatement);
    void visit(LangForStatement langForStatement);
    void visit(LangExpressionStatement langExpressionStatement);
    void visit(LangAssignment langAssignment);
    void visit(LangBooleanLiteral langBooleanLiteral);
    void visit(LangNumberLiteral langNumberLiteral);
    void visit(LangStringLiteral langStringLiteral);
    void visit(LangListLiteral langListLiteral);
    void visit(LangFieldAccess langFieldAccess);
    void visit(LangDictionaryLiteral langDictionaryLiteral);
    void visit(LangTupleLiteral langTupleLiteral);
    void visit(LangImportStatement langImportStatement);
    void visit(LangPrefixExpression langPrefixExpression);
    void visit(LangPostfixExpression langPostFixExpression);
    void visit(LangNullLiteral langNullLiteral);
    void visit(LangTryStatement langTryStatement);
    void visit(LangCatchClause langCatchClause);
    void visit(LangBreakStatement langBreakStatement);
    void visit(LangContinueStatement langContinueStatement);
    void visit(LangDelStatement langDelStatement);
    void visit(LangGlobalStatement langGlobalStatement);
    void visit(LangPassStatement langPassStatement);
    void visit(LangYieldStatement langYieldStatement);
    void visit(LangAnnotation langAnnotation);
    void visit(LangAssertStatement langAssertStatement);
    void visit(LangThrowStatement langThrowStatement);
    void visit(LangWithContextItem langWithContextItem);
    void visit(LangWithStatement langWithStatement);
    void visit(LangNonLocalStatement langNonLocalStatement);
    void visit(LangAsyncStatement langAsyncStatement);
    void visit(LangAwaitExpression langAwaitExpression);
    void visit(LangLambdaExpression langLambdaExpression);
    void visit(LangSwitchStatement langSwitchStatement);
    void visit(LangCaseStatement langCaseStatement);
    void visit(LangVariablePattern langVariablePattern);
    void visit(LangAsPattern langAsPattern);
    void visit(LangLiteralPattern langLiteralPattern);
    void visit(LangComment langComment);
    void visit(LangTernaryExpression langTernaryExpression);
    void visit(LangIndexAccess langIndexAccess);
    void visit(LangSliceExpression langSliceExpression);
    void visit(LangEllipsisLiteral langEllipsisLiteral);
    void visit(LangParenthesizedExpression langParenthesizedExpression);
    void visit(LangComprehensionExpression langComprehensionExpression);
    void visit(LangComprehensionExpression.LangComprehensionClause langComprehensionClause);
	void visit(LangImportStatement.LangImportItem langImportItem);
    void visit(LangTemplateStringExpression langTemplateStringExpression);
    void visit(LangTemplateExpressionPart langTemplateExpressionPart);
    //the C# nodes, which the Python visitors do not meet
    default void visit(extension.ast.node.statement.LangVariableDeclarationStatement statement) {}
    default void visit(extension.ast.node.statement.LangDoStatement statement) {}
    default void visit(extension.ast.node.statement.LangLockStatement statement) {}
    default void visit(extension.ast.node.statement.LangKeywordBlock statement) {}
    default void visit(extension.ast.node.statement.LangLabeledStatement statement) {}
    default void visit(extension.ast.node.statement.LangGotoStatement statement) {}
    default void visit(extension.ast.node.expression.LangObjectCreation creation) {}
    default void visit(extension.ast.node.expression.LangCastExpression cast) {}
    default void visit(extension.ast.node.expression.LangIsExpression isExpression) {}
    default void visit(extension.ast.node.expression.LangTokenExpression tokenExpression) {}
}
