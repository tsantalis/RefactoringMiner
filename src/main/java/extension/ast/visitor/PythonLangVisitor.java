package extension.ast.visitor;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import extension.ast.node.LangASTNode;
import extension.ast.node.OperatorEnum;
import extension.ast.node.declaration.LangMethodDeclaration;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.declaration.LangTypeDeclaration;
import extension.ast.node.expression.LangAssignment;
import extension.ast.node.expression.LangFieldAccess;
import extension.ast.node.expression.LangInfixExpression;
import extension.ast.node.expression.LangLambdaExpression;
import extension.ast.node.expression.LangMethodInvocation;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.literal.LangTupleLiteral;
import extension.ast.node.metadata.LangAnnotation;
import extension.ast.node.statement.LangCaseStatement;
import extension.ast.node.statement.LangCatchClause;
import extension.ast.node.statement.LangSwitchStatement;
import extension.ast.node.unit.LangCompilationUnit;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.OperationInvocation;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

/**
 * Collects the code elements of Python statements with the semantics of Python where they differ from Java's:
 * an assignment to a new name declares a variable, a call of a capitalized name creates an object,
 * self and cls are the this expressions, a read of a @property method is a call,
 * and x + y * 2 has the partial expression x + y.
 */
public class PythonLangVisitor extends LangVisitor {

    public PythonLangVisitor(LangCompilationUnit cu, String sourceFolder, String filePath, VariableDeclarationContainer container,
                             Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
        super(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
    }

    @Override
    protected boolean isThisReference(String identifier) {
        return identifier.equals("self") || identifier.equals("cls");
    }

    @Override
    public void visit(LangSingleVariableDeclaration langSingleVariableDeclaration) {
        // Create variable declaration for parameters
        VariableDeclaration varDecl = new VariableDeclaration(
                cu, sourceFolder, filePath, langSingleVariableDeclaration, container, activeVariableDeclarations, fileContent);

        variableDeclarations.add(varDecl);

        LeafExpression variable = new LeafExpression(cu, sourceFolder, filePath,
                langSingleVariableDeclaration,
                LocationInfo.CodeElementType.SIMPLE_NAME,
                container);
        variables.add(variable);
    }

    @Override
    public void visit(LangInfixExpression langInfixExpression) {
        // Add infix expressions and operators
        LeafExpression infix = new LeafExpression(cu, sourceFolder, filePath,
                langInfixExpression, LocationInfo.CodeElementType.INFIX_EXPRESSION, container);
        infixExpressions.add(infix);
        infixOperators.add(langInfixExpression.getOperator().getSymbol());
        LangASTNode leftSide = langInfixExpression.getLeft();
        LangASTNode rightSide = langInfixExpression.getRight();

        // Pattern: x + y * 2 -> we want to create "x + y"
        if (langInfixExpression.getOperator() == OperatorEnum.PLUS) {
            leftSide = langInfixExpression.getLeft();
            rightSide = langInfixExpression.getRight();

            if (rightSide instanceof LangInfixExpression rightInfix) {
                if (rightInfix.getOperator() == OperatorEnum.MULTIPLY) {
                    LangInfixExpression syntheticExpr = new LangInfixExpression(
                            leftSide,
                            OperatorEnum.PLUS,
                            rightInfix.getLeft(),
                            langInfixExpression.getPositionInfo()
                    );

                    LeafExpression syntheticLeaf = new LeafExpression(cu, sourceFolder, filePath,
                            syntheticExpr, LocationInfo.CodeElementType.INFIX_EXPRESSION, container);
                    infixExpressions.add(syntheticLeaf);
                    infixOperators.add(OperatorEnum.PLUS.getSymbol());
                }
            }
        }

        // Visit operands
        leftSide.accept(this);
        rightSide.accept(this);
    }

    //a capitalized name is a class, also when it is private by a leading underscore, i.e., _DatabaseStepError in raise _DatabaseStepError(...)
    private static boolean isClassName(String identifier) {
        int start = 0;
        while (start < identifier.length() && identifier.charAt(start) == '_')
            start++;
        return start < identifier.length() && Character.isUpperCase(identifier.charAt(start));
    }

    @Override
    public void visit(LangMethodInvocation langMethodInvocation) {
        LangASTNode expression = langMethodInvocation.getExpression();
        if(expression != null && expression instanceof LangSimpleName simpleName && isClassName(simpleName.getIdentifier())) {
            ObjectCreation creation = new ObjectCreation(cu, sourceFolder, filePath, langMethodInvocation, container, fileContent);
            creations.add(creation);
        }
        else if(expression != null && expression instanceof LangFieldAccess fieldAccess && isClassName(fieldAccess.getName().getIdentifier())) {
            ObjectCreation creation = new ObjectCreation(cu, sourceFolder, filePath, langMethodInvocation, container, fileContent);
            creations.add(creation);
        }
        else {
            OperationInvocation invocation = new OperationInvocation(cu, sourceFolder, filePath, langMethodInvocation, container, fileContent);
            methodInvocations.add(invocation);
        }

        if (expression instanceof LangSimpleName simpleName && isThisReference(simpleName.getIdentifier())) {
            // This is a 'this' expression in Python (self.method())
            LeafExpression thisExpr = new LeafExpression(cu, sourceFolder, filePath,
                    expression, LocationInfo.CodeElementType.THIS_EXPRESSION, container);
            thisExpressions.add(thisExpr);
        }

        // Visit child nodes for further processing
        if (langMethodInvocation.getExpression() != null) {
            langMethodInvocation.getExpression().accept(this);
        }

        // Visit child nodes for further processing (but don't re-process arguments)
        List<LangASTNode> arguments = langMethodInvocation.getArguments();
        for(LangASTNode argument : arguments) {
            argument.accept(this);
        }
    }

    @Override
    public void visit(LangSimpleName langSimpleName) {
        // Add variable references to the variables list
        LeafExpression variable = new LeafExpression(cu, sourceFolder, filePath,
                langSimpleName, LocationInfo.CodeElementType.SIMPLE_NAME, container);
        if(langSimpleName.getParent() instanceof LangMethodInvocation parent) {
            // Avoid adding function name as a variable
            String parentAsString = LangVisitor.stringify(parent);
            if(!parentAsString.contains(langSimpleName.getIdentifier() + "(") || parent.getArguments().contains(langSimpleName)) {
                variables.add(variable);
            }
        }
        else if(!isThisReference(langSimpleName.getIdentifier())) {
            variables.add(variable);
        }
        else {
            thisExpressions.add(variable);
        }
    }

    @Override
    public void visit(LangAssignment langAssignment) {
        // Add assignments, but not declarations without a value, i.e., id: int
        if (langAssignment.getRightSide() != null) {
            LeafExpression assignment = new LeafExpression(cu, sourceFolder, filePath,
                    langAssignment, LocationInfo.CodeElementType.ASSIGNMENT, container);
            assignments.add(assignment);
        }

        if (langAssignment.getLeftSide() != null) {
            langAssignment.getLeftSide().accept(this);
        }
        if (langAssignment.getRightSide() != null) {
            langAssignment.getRightSide().accept(this);
        }

        if (langAssignment.isAugmented()) {
            return;
        }
        if (langAssignment.getLeftSide() instanceof LangSimpleName) {
            String varName = ((LangSimpleName) langAssignment.getLeftSide()).getIdentifier();
            if (addVariableDeclaration(varName)) {
                VariableDeclaration varDecl = new VariableDeclaration(cu, sourceFolder, filePath,
                        langAssignment, container, varName, activeVariableDeclarations, fileContent);
                variableDeclarations.add(varDecl);
                if(varDecl.getScope().getEndOffset() == container.getLocationInfo().getEndOffset()) {
                    if(activeVariableDeclarations.containsKey(varName)) {
                        activeVariableDeclarations.get(varName).add(varDecl);
                    }
                    else {
                        Set<VariableDeclaration> list = new LinkedHashSet<VariableDeclaration>();
                        list.add(varDecl);
                        activeVariableDeclarations.put(varName, list);
                    }
                }
            }
        }
        else if(langAssignment.getLeftSide() instanceof LangTupleLiteral tuple) {
            for(LangASTNode element : tuple.getElements()) {
                if(element instanceof LangSimpleName simpleName) {
                    String varName = simpleName.getIdentifier();
                    if (addVariableDeclaration(varName)) {
                        VariableDeclaration varDecl = new VariableDeclaration(cu, sourceFolder, filePath,
                                langAssignment, container, varName, activeVariableDeclarations, fileContent);
                        variableDeclarations.add(varDecl);
                        if(varDecl.getScope().getEndOffset() == container.getLocationInfo().getEndOffset()) {
                            if(activeVariableDeclarations.containsKey(varName)) {
                                activeVariableDeclarations.get(varName).add(varDecl);
                            }
                            else {
                                Set<VariableDeclaration> list = new LinkedHashSet<VariableDeclaration>();
                                list.add(varDecl);
                                activeVariableDeclarations.put(varName, list);
                            }
                        }
                    }
                }
                // TODO handle scenarios, where element is not SimpleName
            }
        }
    }

    //a read of self.x or cls.x, where x is a @property method of the enclosing class, calls that method like a getter,
    //i.e., return ceil(self.model_call_budget_seconds / 60) for @property def model_call_budget_seconds(self)
    private boolean propertyRead(LangFieldAccess fieldAccess) {
        if (!(fieldAccess.getExpression() instanceof LangSimpleName receiver) || !isThisReference(receiver.getIdentifier())) {
            return false;
        }
        LangASTNode parent = fieldAccess.getParent();
        //self.x(...) is a call already and self.x = value assigns through the setter
        if (parent instanceof LangMethodInvocation call && call.getExpression() == fieldAccess ||
                parent instanceof LangAssignment assignment && assignment.getLeftSide() == fieldAccess) {
            return false;
        }
        String name = fieldAccess.getName().getIdentifier();
        for (LangASTNode node = parent; node != null; node = node.getParent()) {
            if (node instanceof LangTypeDeclaration type) {
                for (LangMethodDeclaration method : type.getMethods()) {
                    if (method.getName().equals(name) && method.getLangAnnotations().stream().anyMatch(PythonLangVisitor::propertyDecorator)) {
                        return true;
                    }
                }
                return false;
            }
        }
        return false;
    }

    private static boolean propertyDecorator(LangAnnotation annotation) {
        String name = annotation.getName().getIdentifier();
        return name.equals("property") || name.equals("cached_property") || name.equals("functools.cached_property");
    }

    @Override
    public void visit(LangFieldAccess langFieldAccess) {
        // Handle field access like self.add, self.value, etc.
        LangASTNode expression = langFieldAccess.getExpression();
        if (propertyRead(langFieldAccess)) {
            OperationInvocation invocation = new OperationInvocation(cu, sourceFolder, filePath, langFieldAccess, container, fileContent);
            methodInvocations.add(invocation);
            thisExpressions.add(new LeafExpression(cu, sourceFolder, filePath, expression, LocationInfo.CodeElementType.THIS_EXPRESSION, container));
            expression.accept(this);
            return;
        }
        if (expression instanceof LangSimpleName) {
            if(langFieldAccess.getParent() != null) {
                String parentAsString = LangVisitor.stringify(langFieldAccess.getParent());
                String fieldAccessAsString = LangVisitor.stringify(langFieldAccess);
                if(!parentAsString.contains(fieldAccessAsString + "(")) {
                    LeafExpression fieldAccessExpression = new LeafExpression(cu, sourceFolder, filePath, langFieldAccess, LocationInfo.CodeElementType.FIELD_ACCESS, container);
                    variables.add(fieldAccessExpression);
                }
            }
            else {
                LeafExpression fieldAccessExpression = new LeafExpression(cu, sourceFolder, filePath, langFieldAccess, LocationInfo.CodeElementType.FIELD_ACCESS, container);
                variables.add(fieldAccessExpression);
            }
        }
        else if (expression instanceof LangFieldAccess) {
            // This is a composite field access self.location.address
            // Avoid adding self.functionName as a variable
            if (langFieldAccess.getParent() != null) {
                String parentAsString = LangVisitor.stringify(langFieldAccess.getParent());
                String fieldAccessAsString = LangVisitor.stringify(langFieldAccess);
                if (!parentAsString.contains(fieldAccessAsString + "(")) {
                    LeafExpression fieldAccessExpression = new LeafExpression(cu, sourceFolder, filePath, langFieldAccess, LocationInfo.CodeElementType.FIELD_ACCESS, container);
                    variables.add(fieldAccessExpression);
                }
            }
        }
        expression.accept(this);
    }

    //the catch clauses are visited as statements of their own
    @Override
    public void visit(LangCatchClause langCatchClause) {

    }

    //the parameters and the body of a lambda are visited too
    @Override
    public void visit(LangLambdaExpression langLambdaExpression) {
        // Create lambda expression object
        LambdaExpressionObject lambdaObj = new LambdaExpressionObject(
                cu, sourceFolder, filePath, langLambdaExpression, container, activeVariableDeclarations, fileContent);
        lambdas.add(lambdaObj);

        // Visit lambda parameters
        for (LangASTNode param : langLambdaExpression.getParameters()) {
            param.accept(this);
        }

        // Visit lambda body
        if (langLambdaExpression.getBody() != null) {
            langLambdaExpression.getBody().accept(this);
        }
    }

    @Override
    public void visit(LangSwitchStatement langSwitchStatement) {
        // Visit the match expression
        if (langSwitchStatement.getExpression() != null) {
            langSwitchStatement.getExpression().accept(this);
        }

        // Visit all case statements
        for (LangCaseStatement caseStmt : langSwitchStatement.getCases()) {
            caseStmt.accept(this);
        }
    }

    //the guard is not visited
    @Override
    public void visit(LangCaseStatement langCaseStatement) {
        // Visit the case pattern (can contain variables and expressions)
        if (langCaseStatement.getPattern() != null) {
            langCaseStatement.getPattern().accept(this);
        }

        // Visit the case body
        if (langCaseStatement.getBody() != null) {
            langCaseStatement.getBody().accept(this);
        }
    }
}
