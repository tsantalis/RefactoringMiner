package extension.ast.visitor;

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
import extension.ast.stringifier.CSharpASTFlattener;
import extension.ast.stringifier.LangASTFlattener;
import extension.ast.stringifier.PyASTFlattener;
import extension.base.LangSupportedEnum;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.Visibility;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.*;

import javax.swing.tree.DefaultMutableTreeNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Collects the code elements of a statement or expression of a LangAST, i.e., variables, calls, creations, literals and lambdas.
 * The base class reads the nodes with the semantics of Java, which the model is built around:
 * variables are declared by declarations, not by assignments, a call is a call whatever the case of its name,
 * objects are created by creation expressions, and a lambda's parameters and body belong to its lambda object.
 * Each language has a subclass, chosen by {@link #create}, which overrides only where the language differs from Java.
 */
public abstract class LangVisitor implements LangASTVisitor {

    protected LangCompilationUnit cu;
    protected String sourceFolder;
    protected String filePath;
    protected VariableDeclarationContainer container;
    protected List<LeafExpression> variables = new ArrayList<>();
    protected List<String> types = new ArrayList<>();
    protected List<AbstractCall> methodInvocations = new ArrayList<>();
    protected List<VariableDeclaration> variableDeclarations = new ArrayList<VariableDeclaration>();
    protected List<AnonymousClassDeclarationObject> anonymousClassDeclarations = new ArrayList<AnonymousClassDeclarationObject>();
    protected List<LeafExpression> textBlocks = new ArrayList<>();
    protected List<LeafExpression> stringLiterals = new ArrayList<>();
    protected List<LeafExpression> charLiterals = new ArrayList<>();
    protected List<LeafExpression> numberLiterals = new ArrayList<>();
    protected List<LeafExpression> nullLiterals = new ArrayList<>();
    protected List<LeafExpression> booleanLiterals = new ArrayList<>();
    protected List<LeafExpression> typeLiterals = new ArrayList<>();
    protected List<AbstractCall> creations = new ArrayList<>();
    protected List<LeafExpression> infixExpressions = new ArrayList<>();
    protected List<LeafExpression> assignments = new ArrayList<>();
    protected List<String> infixOperators = new ArrayList<>();
    protected List<LeafExpression> arrayAccesses = new ArrayList<>();
    protected List<LeafExpression> prefixExpressions = new ArrayList<>();
    protected List<LeafExpression> postfixExpressions = new ArrayList<>();
    protected List<LeafExpression> thisExpressions = new ArrayList<>();
    protected List<LeafExpression> arguments = new ArrayList<>();
    protected List<LeafExpression> parenthesizedExpressions = new ArrayList<>();
    protected List<LeafExpression> castExpressions = new ArrayList<>();
    protected List<LeafExpression> instanceofExpressions = new ArrayList<>();
    protected List<LeafExpression> patternInstanceofExpressions = new ArrayList<>();
    protected List<CollectionLiteral> collectionLiterals = new ArrayList<>();
    protected List<TernaryOperatorExpression> ternaryOperatorExpressions = new ArrayList<TernaryOperatorExpression>();
    protected List<LambdaExpressionObject> lambdas = new ArrayList<LambdaExpressionObject>();
    protected List<ComprehensionExpression> comprehensions = new ArrayList<ComprehensionExpression>();
    protected DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    protected DefaultMutableTreeNode current = root;
    protected Map<String, Set<VariableDeclaration>> activeVariableDeclarations; 
	protected final String fileContent;

    //the visitor of the language of the compilation unit; a compilation unit without a language is Python's
    public static LangVisitor create(LangCompilationUnit cu, String sourceFolder, String filePath, VariableDeclarationContainer container,
    		Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
        LangSupportedEnum language = cu != null && cu.getLanguage() != null ? cu.getLanguage() : LangSupportedEnum.PYTHON;
        return switch (language) {
            case PYTHON -> new PythonLangVisitor(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
            case CSHARP -> new CSharpLangVisitor(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
        };
    }

    public LangVisitor(LangCompilationUnit cu, String sourceFolder, String filePath, VariableDeclarationContainer container,
    		Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
        this.cu = cu;
        this.sourceFolder = sourceFolder;
        this.filePath = filePath;
        this.container = container;
        this.activeVariableDeclarations = activeVariableDeclarations;
		this.fileContent = fileContent;
    }

    //whether the name refers to the current object, like this in Java
    protected abstract boolean isThisReference(String identifier);

    protected void visitNode(LangASTNode node) {
        if (node != null) {
            node.accept(this);
        }
    }

    protected LeafExpression leaf(LangASTNode node, LocationInfo.CodeElementType type) {
        return new LeafExpression(cu, sourceFolder, filePath, node, type, container);
    }

    @Override
    public void visit(LangCompilationUnit langCompilationUnit) {

    }

    @Override
    public void visit(LangTypeDeclaration langTypeDeclaration) {
        // Visit class body members
        for (LangASTNode member : langTypeDeclaration.getMethods()) {
            member.accept(this);
        }

        // Visit decorators
        for (LangAnnotation decorator : langTypeDeclaration.getAnnotations()) {
            decorator.accept(this);
        }
    }

    @Override
    public void visit(LangMethodDeclaration methodDeclaration) {
        // Visit method parameters
        for (LangSingleVariableDeclaration param : methodDeclaration.getParameters()) {
            param.accept(this);
        }

        // Visit method body
        if (methodDeclaration.getBody() != null) {
            methodDeclaration.getBody().accept(this);
        }

        // Visit decorators/annotations
        for (LangAnnotation decorator : methodDeclaration.getAnnotations()) {
            decorator.accept(this);
        }
    }

    //a declared variable with its initializer, i.e., x = f() in var x = f();, or a lambda parameter
    @Override
    public void visit(LangSingleVariableDeclaration langSingleVariableDeclaration) {
        variableDeclarations.add(new VariableDeclaration(cu, sourceFolder, filePath, langSingleVariableDeclaration, container, activeVariableDeclarations, fileContent));
        //the declared name is a variable, as in Java
        variables.add(leaf(langSingleVariableDeclaration.getLangSimpleName(), LocationInfo.CodeElementType.SIMPLE_NAME));
        visitNode(langSingleVariableDeclaration.getDefaultValue());
    }

    @Override
    public void visit(LangVariableDeclarationStatement statement) {
        for (LangSingleVariableDeclaration declarator : statement.getDeclarators()) {
            declarator.accept(this);
        }
    }

    @Override
    public void visit(LangBlock langBlock) {
        // For blocks, visit all child statements
        for (LangASTNode statement : langBlock.getStatements()) {
            statement.accept(this);
        }
    }

    @Override
    public void visit(LangReturnStatement langReturnStatement) {
        if (langReturnStatement.getExpression() != null) {
            langReturnStatement.getExpression().accept(this);
        }
    }

    //the infix expression alone, as in Java, without partial expressions
    @Override
    public void visit(LangInfixExpression infix) {
        infixExpressions.add(leaf(infix, LocationInfo.CodeElementType.INFIX_EXPRESSION));
        infixOperators.add(infix.getOperator().getSymbol());
        visitNode(infix.getLeft());
        visitNode(infix.getRight());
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
        if (argument instanceof LangSimpleName || argument instanceof LangStringLiteral ||
                argument instanceof LangBooleanLiteral || argument instanceof LangNumberLiteral ||
                argument instanceof LangFieldAccess fieldAccess && (fieldAccess.getExpression() instanceof LangSimpleName || fieldAccess.getExpression() instanceof LangFieldAccess) ||
                argument instanceof LangIndexAccess indexAccess && indexAccess.getTarget() instanceof LangSimpleName && simpleNameOrNumberLiteral(indexAccess.getIndex()) ||
                argument instanceof LangInfixExpression infix && simpleNameOrNumberLiteral(infix.getLeft()) && simpleNameOrNumberLiteral(infix.getRight()) ||
                argument instanceof LangSingleVariableDeclaration) {
            return;
        }
        arguments.add(leaf(argument, LocationInfo.CodeElementType.EXPRESSION));
    }

    private static boolean simpleNameOrNumberLiteral(LangASTNode node) {
        return node instanceof LangSimpleName || node instanceof LangNumberLiteral;
    }

    @Override
    public void visit(LangSimpleName langSimpleName) {
        if (isThisReference(langSimpleName.getIdentifier())) {
            thisExpressions.add(leaf(langSimpleName, LocationInfo.CodeElementType.THIS_EXPRESSION));
        }
        else {
            variables.add(leaf(langSimpleName, LocationInfo.CodeElementType.SIMPLE_NAME));
        }
    }

    @Override
    public void visit(LangIfStatement langIfStatement) {
        // Visit condition
        if (langIfStatement.getCondition() != null) {
            langIfStatement.getCondition().accept(this);
        }

        // Visit then block
        if (langIfStatement.getElseBody() != null) {
            langIfStatement.getElseBody().accept(this);
        }

    }

    @Override
    public void visit(LangWhileStatement langWhileStatement) {
        // Visit condition
        if (langWhileStatement.getCondition() != null) {
            langWhileStatement.getCondition().accept(this);
        }

        // Visit body
        if (langWhileStatement.getBody() != null) {
            langWhileStatement.getBody().accept(this);
        }
    }

    @Override
    public void visit(LangForStatement langForStatement) {
        for (LangASTNode initializer : langForStatement.getInitializerExpressions()) {
            visitNode(initializer);
        }
        // Handle for loop variable declarations: for var in collection:
        if (langForStatement.getInitializers() != null) {
            // Process each loop variable (e.g., 'num' in 'for num in numbers:')
            for (LangSingleVariableDeclaration initializer : langForStatement.getInitializers()) {
                // Let the single variable declaration visitor handle it
                initializer.accept(this);
            }
        }

        // Visit the iterable expression (condition field contains the iterable in Python for loops)
        if (langForStatement.getCondition() != null) {
            langForStatement.getCondition().accept(this);
        }

        // Visit update expressions (typically empty in Python for-each loops)
        if (langForStatement.getUpdates() != null) {
            for (LangASTNode update : langForStatement.getUpdates()) {
                update.accept(this);
            }
        }

        // Visit the body
        if (langForStatement.getBody() != null) {
            langForStatement.getBody().accept(this);
        }

        // Visit the else body (Python-specific: for-else construct)
        if (langForStatement.getElseBody() != null) {
            langForStatement.getElseBody().accept(this);
        }
    }

    @Override
    public void visit(LangExpressionStatement langExpressionStatement) {
        LangASTNode expression = langExpressionStatement.getExpression();
        if (expression != null) {
            expression.accept(this);  // This will traverse into the assignment and find method invocations
        }
    }

    //an assignment declares nothing, as in Java
    @Override
    public void visit(LangAssignment langAssignment) {
        assignments.add(leaf(langAssignment, LocationInfo.CodeElementType.ASSIGNMENT));
        visitNode(langAssignment.getLeftSide());
        visitNode(langAssignment.getRightSide());
    }

    protected boolean addVariableDeclaration(String varName) {
        if(!activeVariableDeclarations.containsKey(varName)) {
            return true;
        }
        else {
            Set<VariableDeclaration> variables = activeVariableDeclarations.get(varName);
            boolean attribute = false;
            boolean parameter = false;
            boolean local = false;
            for(VariableDeclaration variable : variables) {
                if(variable.isAttribute())
                    attribute = true;
                if(variable.isParameter())
                    parameter = true;
                if(!variable.isAttribute() && !variable.isParameter() && !variable.isDeclaredInIfElseStatement())
                    local = true;
            }
            if(local) return true;
            return attribute && !parameter;
        }
    }

    @Override
    public void visit(LangBooleanLiteral langBooleanLiteral) {
        // Add boolean literals
        LeafExpression booleanLit = new LeafExpression(cu, sourceFolder, filePath,
                langBooleanLiteral, LocationInfo.CodeElementType.BOOLEAN_LITERAL, container);
        booleanLiterals.add(booleanLit);
    }

    @Override
    public void visit(LangNumberLiteral langNumberLiteral) {
        // Add number literals
        LeafExpression numberLit = new LeafExpression(cu, sourceFolder, filePath,
                langNumberLiteral, LocationInfo.CodeElementType.NUMBER_LITERAL, container);
        numberLiterals.add(numberLit);
    }

    @Override
    public void visit(LangStringLiteral langStringLiteral) {
        // Add string literals
        LeafExpression stringLit = new LeafExpression(cu, sourceFolder, filePath,
                langStringLiteral, LocationInfo.CodeElementType.STRING_LITERAL, container);
        stringLiterals.add(stringLit);
    }

    @Override
    public void visit(LangListLiteral langListLiteral) {
        // Process list elements: [1, 2, 3, variable]
        collectionLiterals.add(new CollectionLiteral(cu, sourceFolder, filePath,
                langListLiteral, langListLiteral.getElements(), LocationInfo.CodeElementType.LIST_LITERAL, container));
        for (LangASTNode element : langListLiteral.getElements()) {
            element.accept(this);
        }
    }

    //a.b is a field access, whose receiver is visited too, like a Java field access or qualified name
    @Override
    public void visit(LangFieldAccess langFieldAccess) {
        variables.add(leaf(langFieldAccess, LocationInfo.CodeElementType.FIELD_ACCESS));
        visitNode(langFieldAccess.getExpression());
    }

    @Override
    public void visit(LangDictionaryLiteral langDictionaryLiteral) {
        //a dictionary is an anonymous class with an attribute per key, like a TypeScript object literal, so that its entries are matched individually
        if (!langDictionaryLiteral.getEntries().isEmpty()) {
            UMLAnonymousClass anonymousClass = createAnonymousClass(langDictionaryLiteral);
            AnonymousClassDeclarationObject anonymousObject = new AnonymousClassDeclarationObject(cu, sourceFolder, filePath, langDictionaryLiteral, fileContent);
            anonymousObject.setAnonymousClass(anonymousClass);
            anonymousClassDeclarations.add(anonymousObject);
        }
        // Process dictionary key-value pairs: {"key": value}
        for (LangDictionaryLiteral.Entry entry : langDictionaryLiteral.getEntries()) {
            // Visit the key
            if (entry.getKey() != null) {
                visitDictionaryKey(entry.getKey());
            }
            // Visit the value
            if (entry.getValue() != null) {
                entry.getValue().accept(this);
            }
        }
    }

    protected void visitDictionaryKey(LangASTNode key) {
        key.accept(this);
    }

    private UMLAnonymousClass createAnonymousClass(LangDictionaryLiteral dictionary) {
        LocationInfo location = new LocationInfo(cu, sourceFolder, filePath, dictionary, LocationInfo.CodeElementType.ANONYMOUS_CLASS_DECLARATION);
        UMLAnonymousClass anonymousClass = null;
        boolean alreadyAdded = false;
        for (UMLAnonymousClass anonymous : container.getAnonymousClassList()) {
            if (anonymous.getLocationInfo().equals(location)) {
                alreadyAdded = true;
                anonymousClass = anonymous;
                break;
            }
        }
        if (anonymousClass == null) {
            String codePath = anonymousCodePath(dictionary);
            anonymousClass = new UMLAnonymousClass(container.getClassName(), codePath, codePath, location, new ArrayList<>());
            for (LangDictionaryLiteral.Entry entry : dictionary.getEntries()) {
                LangASTNode key = entry.getKey();
                LangASTNode value = entry.getValue();
                VariableDeclaration vd = new VariableDeclaration(cu, sourceFolder, filePath, key, dictionary.getEndChar(), fileContent);
                vd.setAttribute(true);
                //the entry at its key-value pair, like the pair of the tree
                LocationInfo attributeLocation = new LocationInfo(sourceFolder, filePath, entry.getStartChar(), entry.getEndChar() - entry.getStartChar(), entry.getEndChar(), LocationInfo.CodeElementType.FIELD_DECLARATION, fileContent);
                UMLAttribute attribute = new UMLAttribute(vd.getVariableName(), vd.getType(), attributeLocation, anonymousClass.getName());
                attribute.setVariableDeclaration(vd);
                attribute.setVisibility(Visibility.PRIVATE);
                vd.setInitializer(new AbstractExpression(cu, sourceFolder, filePath, value, LocationInfo.CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent));
                //the dictionaries nested in the value
                for (UMLAnonymousClass nested : container.getAnonymousClassList()) {
                    if (attributeLocation.subsumes(nested.getLocationInfo())) {
                        attribute.addAnonymousClass(nested);
                        nested.addParentContainer(attribute);
                    }
                }
                anonymousClass.addAttribute(attribute);
            }
        }
        if (container instanceof LambdaExpressionObject lambda) {
            VariableDeclarationContainer owner = lambda.getOwner();
            owner.getAnonymousClassList().add(anonymousClass);
            while (owner instanceof LambdaExpressionObject parentLambda && parentLambda.getOwner() != null) {
                parentLambda.getOwner().getAnonymousClassList().add(anonymousClass);
                owner = parentLambda.getOwner();
            }
        }
        else if (!alreadyAdded) {
            container.getAnonymousClassList().add(anonymousClass);
        }
        if (!anonymousClass.getParentContainers().contains(container))
            anonymousClass.addParentContainer(container);
        return anonymousClass;
    }

    //the path of the dictionary through its enclosing functions, assigned names, keys and calls, like the code path of a TypeScript object literal
    private String anonymousCodePath(LangDictionaryLiteral dictionary) {
        String name = "";
        LangASTNode child = dictionary;
        for (LangASTNode parent = dictionary.getParent(); parent != null; child = parent, parent = parent.getParent()) {
            String part = null;
            if (parent instanceof LangMethodDeclaration method) {
                part = method.getName();
            }
            else if (parent instanceof LangAssignment assignment && assignment.getLeftSide() != null && assignment.getLeftSide() != child) {
                part = fileContent.substring(assignment.getLeftSide().getStartChar(), assignment.getLeftSide().getEndChar());
            }
            else if (parent instanceof LangDictionaryLiteral parentDictionary) {
                for (LangDictionaryLiteral.Entry entry : parentDictionary.getEntries()) {
                    if (entry.getValue() == child) {
                        part = fileContent.substring(entry.getKey().getStartChar(), entry.getKey().getEndChar());
                    }
                }
            }
            else if (parent instanceof LangMethodInvocation invocation) {
                part = invocation.getName();
            }
            if (part != null) {
                name = name.isEmpty() ? part : part + "." + name;
            }
        }
        return name;
    }

    @Override
    public void visit(LangTupleLiteral langTupleLiteral) {
        // Process tuple elements: (1, 2, variable)
        collectionLiterals.add(new CollectionLiteral(cu, sourceFolder, filePath,
                langTupleLiteral, langTupleLiteral.getElements(), LocationInfo.CodeElementType.TUPLE_LITERAL, container));
        for (LangASTNode element : langTupleLiteral.getElements()) {
            element.accept(this);
        }
    }

    @Override
    public void visit(LangImportStatement langImportStatement) {

    }

    @Override
    public void visit(LangImportStatement.LangImportItem langImportItem) {

    }

    @Override
    public void visit(LangPrefixExpression langPrefixExpression) {
        // Add prefix expressions
        LeafExpression prefixExpr = new LeafExpression(cu, sourceFolder, filePath,
                langPrefixExpression, LocationInfo.CodeElementType.PREFIX_EXPRESSION, container);
        prefixExpressions.add(prefixExpr);

        // Visit the operand
        if (langPrefixExpression.getOperand() != null) {
            langPrefixExpression.getOperand().accept(this);
        }
    }

    @Override
    public void visit(LangPostfixExpression langPostFixExpression) {
        // Add postfix expressions
        LeafExpression postfixExpr = new LeafExpression(cu, sourceFolder, filePath,
                langPostFixExpression, LocationInfo.CodeElementType.POSTFIX_EXPRESSION, container);
        postfixExpressions.add(postfixExpr);

        // Visit the operand
        if (langPostFixExpression.getOperand() != null) {
            langPostFixExpression.getOperand().accept(this);
        }
    }

    @Override
    public void visit(LangNullLiteral langNullLiteral) {
        // Add null literals
        LeafExpression nullLit = new LeafExpression(cu, sourceFolder, filePath,
                langNullLiteral, LocationInfo.CodeElementType.NULL_LITERAL, container);
        nullLiterals.add(nullLit);
    }

    @Override
    public void visit(LangTryStatement langTryStatement) {
        // Visit try block
        if (langTryStatement.getBody() != null) {
            langTryStatement.getBody().accept(this);
        }

        // Visit catch clauses
        for (LangCatchClause catchClause : langTryStatement.getCatchClauses()) {
            catchClause.accept(this);
        }

        // Visit finally block
        if (langTryStatement.getFinallyBlock() != null) {
            langTryStatement.getFinallyBlock().accept(this);
        }
    }

    @Override
    public void visit(LangCatchClause langCatchClause) {
        visitNode(langCatchClause.getFilter());
        visitNode(langCatchClause.getBody());
    }

    @Override
    public void visit(LangBreakStatement langBreakStatement) {

    }

    @Override
    public void visit(LangContinueStatement langContinueStatement) {

    }

    @Override
    public void visit(LangDelStatement langDelStatement) {

    }

    @Override
    public void visit(LangGlobalStatement langGlobalStatement) {
        // Handle global variable declarations
        for (LangSimpleName varName : langGlobalStatement.getVariableNames()) {
            LeafExpression globalVar = new LeafExpression(cu, sourceFolder, filePath,
                    varName, LocationInfo.CodeElementType.SIMPLE_NAME, container);
            variables.add(globalVar);
        }
    }

    @Override
    public void visit(LangPassStatement langPassStatement) {

    }

    @Override
    public void visit(LangYieldStatement langYieldStatement) {
        // Visit yielded expression
        if (langYieldStatement.getExpression() != null) {
            langYieldStatement.getExpression().accept(this);
        }
    }

    @Override
    public void visit(LangAnnotation langAnnotation) {

    }

    @Override
    public void visit(LangAssertStatement langAssertStatement) {
        // Visit the test expression (the condition being asserted)
        if (langAssertStatement.getExpression() != null) {
            langAssertStatement.getExpression().accept(this);
        }

        // Visit the optional message expression
        if (langAssertStatement.getMessage() != null) {
            langAssertStatement.getMessage().accept(this);
        }

    }

    @Override
    public void visit(LangThrowStatement langThrowStatement) {
        // Visit the thrown expression
        if (langThrowStatement.getExpressions() != null) {
            langThrowStatement.getExpressions().forEach(expression -> expression.accept(this));
        }
    }

    @Override
    public void visit(LangWithContextItem langWithContextItem) {
        // Visit the context expression
        if (langWithContextItem.getContextExpression() != null) {
            langWithContextItem.getContextExpression().accept(this);
        }

        // Visit the optional variables (could be name, tuple, etc.)
        if (langWithContextItem.getAlias() != null) {
            langWithContextItem.getAlias().accept(this);
        }
    }

    @Override
    public void visit(LangWithStatement langWithStatement) {
        // Visit context items
        for (LangASTNode item : langWithStatement.getContextItems()) {
            item.accept(this);
        }

        // Visit body
        if (langWithStatement.getBody() != null) {
            langWithStatement.getBody().accept(this);
        }
    }

    @Override
    public void visit(LangNonLocalStatement langNonLocalStatement) {

    }

    @Override
    public void visit(LangAsyncStatement langAsyncStatement) {
        // Visit the wrapped statement (async def, async with, async for)
        if (langAsyncStatement.getBody() != null) {
            langAsyncStatement.getBody().accept(this);
        }
    }

    @Override
    public void visit(LangAwaitExpression langAwaitExpression) {
        if (langAwaitExpression.getExpression() != null) {
            langAwaitExpression.getExpression().accept(this);
        }
    }

    //a lambda is a code element of its own, whose parameters and body belong to its lambda object, as in Java
    @Override
    public void visit(LangLambdaExpression langLambdaExpression) {
        lambdas.add(new LambdaExpressionObject(cu, sourceFolder, filePath, langLambdaExpression, container, activeVariableDeclarations, fileContent));
    }

    //a switch holds its labels and statements in order, as in Java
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
    public void visit(LangVariablePattern langVariablePattern) {
        if (langVariablePattern.getVariableName() != null) {
            addVariableDeclaration(langVariablePattern.getVariableName());
        }
    }

    @Override
    public void visit(LangAsPattern langAsPattern) {
        if (langAsPattern.getPattern() != null) {
            langAsPattern.getPattern().accept(this);
        }
        if (langAsPattern.getTarget() != null) {
            langAsPattern.getTarget().accept(this);
        }
    }

    @Override
    public void visit(LangLiteralPattern langLiteralPattern) {

    }

    @Override
    public void visit(LangComment langComment) {

    }

    @Override
    public void visit(LangTernaryExpression langTernaryExpression) {

        TernaryOperatorExpression ternaryOperatorExpression = new TernaryOperatorExpression(cu, sourceFolder, filePath,
                langTernaryExpression, container, activeVariableDeclarations, fileContent);

        if (langTernaryExpression.getThenExpression() != null) {
            langTernaryExpression.getThenExpression().accept(this);
        }
        if (langTernaryExpression.getCondition() != null) {
            langTernaryExpression.getCondition().accept(this);
        }
        if (langTernaryExpression.getElseExpression() != null) {
            langTernaryExpression.getElseExpression().accept(this);
        }
        ternaryOperatorExpressions.add(ternaryOperatorExpression);
    }

    @Override
    public void visit(LangIndexAccess langIndexAccess) {
        // Create LeafExpression for the array/index access
        LeafExpression indexAccess = new LeafExpression(
                cu,
                sourceFolder,
                filePath,
                langIndexAccess,
                LocationInfo.CodeElementType.ARRAY_ACCESS,
                container
        );

        arrayAccesses.add(indexAccess);

        if (langIndexAccess.getTarget() != null) {
            langIndexAccess.getTarget().accept(this);
        }

        if (langIndexAccess.getIndex() != null) {
            langIndexAccess.getIndex().accept(this);
        }
    }

    @Override
    public void visit(LangSliceExpression langSliceExpression) {

    }

    @Override
    public void visit(LangEllipsisLiteral langEllipsisLiteral) {

    }

    @Override
    public void visit(LangParenthesizedExpression langParenthesizedExpression) {
        if (langParenthesizedExpression.getParenthesizedExpression() != null) {
            langParenthesizedExpression.getParenthesizedExpression().accept(this);
        }
    }

    @Override
    public void visit(LangComprehensionExpression langComprehensionExpression) {
        ComprehensionExpression comprehensionExpression = new ComprehensionExpression(cu, sourceFolder, filePath,
                langComprehensionExpression, container, activeVariableDeclarations, fileContent);
        if (langComprehensionExpression.getExpression() != null) {
            langComprehensionExpression.getExpression().accept(this);
        }
        if (langComprehensionExpression.getKeyExpression() != null) {
            langComprehensionExpression.getKeyExpression().accept(this);
        }
        if (langComprehensionExpression.getValueExpression() != null) {
            langComprehensionExpression.getValueExpression().accept(this);
        }

        for (LangComprehensionExpression.LangComprehensionClause clause : langComprehensionExpression.getClauses()) {
            clause.accept(this);
        }
        comprehensions.add(comprehensionExpression);
    }

    @Override
    public void visit(LangComprehensionExpression.LangComprehensionClause langComprehensionClause) {
        if (langComprehensionClause.getTargets() != null) {
            for (LangASTNode target : langComprehensionClause.getTargets()) {
                target.accept(this);
            }
        }

        if (langComprehensionClause.getIterable() != null) {
            langComprehensionClause.getIterable().accept(this);
        }

        if (langComprehensionClause.getFilters() != null) {
            for (LangASTNode filter : langComprehensionClause.getFilters()) {
                filter.accept(this);
            }
        }
    }

    @Override
    public void visit(LangTemplateStringExpression langTemplateStringExpression) {
        LeafExpression templateStringExpr = new LeafExpression(cu, sourceFolder, filePath,
                langTemplateStringExpression, LocationInfo.CodeElementType.STRING_LITERAL, container);
        stringLiterals.add(templateStringExpr);

        // Visit all template expression parts
        if (langTemplateStringExpression.getParts() != null) {
            for (LangTemplateExpressionPart part : langTemplateStringExpression.getParts()) {
                if (part.getExpression() != null) {
                    part.getExpression().accept(this);
                }
            }
        }
    }

    @Override
    public void visit(LangTemplateExpressionPart langTemplateExpressionPart) {
        // Visit the contained expression
        if (langTemplateExpressionPart.getExpression() != null) {
            langTemplateExpressionPart.getExpression().accept(this);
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
        castExpressions.add(leaf(cast, LocationInfo.CodeElementType.CAST_EXPRESSION));
        visitNode(cast.getExpression());
    }

    //o is string s is a pattern instanceof, o is string an instanceof, and o is null or o is > 0 are comparisons
    @Override
    public void visit(LangIsExpression isExpression) {
        if (isExpression.getTypeName() != null) {
            if (isExpression.getDeclarations().isEmpty()) {
                instanceofExpressions.add(leaf(isExpression, LocationInfo.CodeElementType.INSTANCEOF_EXPRESSION));
            }
            else {
                patternInstanceofExpressions.add(leaf(isExpression, LocationInfo.CodeElementType.PATTERN_INSTANCEOF_EXPRESSION));
            }
        }
        visitNode(isExpression.getExpression());
        visitNode(isExpression.getPattern());
    }

    @Override
    public void visit(LangTokenExpression tokenExpression) {
        for (LangASTNode child : tokenExpression.getChildren()) {
            visitNode(child);
        }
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
    public void visit(LangKeywordBlock statement) {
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

    public LangCompilationUnit getCu() {
        return cu;
    }

    public String getSourceFolder() {
        return sourceFolder;
    }

    public String getFilePath() {
        return filePath;
    }

    public VariableDeclarationContainer getContainer() {
        return container;
    }

    public List<LeafExpression> getVariables() {
        return variables;
    }

    public List<String> getTypes() {
        return types;
    }

    public List<AbstractCall> getMethodInvocations() {
        return methodInvocations;
    }

    public List<VariableDeclaration> getVariableDeclarations() {
        return variableDeclarations;
    }

    public List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations() {
        return anonymousClassDeclarations;
    }

    public List<LeafExpression> getTextBlocks() {
        return textBlocks;
    }

    public List<LeafExpression> getStringLiterals() {
        return stringLiterals;
    }

    public List<LeafExpression> getCharLiterals() {
        return charLiterals;
    }

    public List<LeafExpression> getNumberLiterals() {
        return numberLiterals;
    }

    public List<LeafExpression> getNullLiterals() {
        return nullLiterals;
    }

    public List<LeafExpression> getBooleanLiterals() {
        return booleanLiterals;
    }

    public List<LeafExpression> getTypeLiterals() {
        return typeLiterals;
    }

    public List<AbstractCall> getCreations() {
        return creations;
    }

    public List<LeafExpression> getInfixExpressions() {
        return infixExpressions;
    }

    public List<LeafExpression> getAssignments() {
        return assignments;
    }

    public List<String> getInfixOperators() {
        return infixOperators;
    }

    public List<LeafExpression> getArrayAccesses() {
        return arrayAccesses;
    }

    public List<LeafExpression> getPrefixExpressions() {
        return prefixExpressions;
    }

    public List<LeafExpression> getPostfixExpressions() {
        return postfixExpressions;
    }

    public List<LeafExpression> getThisExpressions() {
        return thisExpressions;
    }

    public List<LeafExpression> getArguments() {
        return arguments;
    }

    public List<LeafExpression> getParenthesizedExpressions() {
        return parenthesizedExpressions;
    }

    public List<LeafExpression> getCastExpressions() {
        return castExpressions;
    }

	public List<CollectionLiteral> getCollectionLiterals() {
		return collectionLiterals;
	}

	public List<LeafExpression> getInstanceofExpressions() {
		return instanceofExpressions;
	}

	public List<LeafExpression> getPatternInstanceofExpressions() {
		return patternInstanceofExpressions;
	}

    public List<TernaryOperatorExpression> getTernaryOperatorExpressions() {
        return ternaryOperatorExpressions;
    }

    public List<LambdaExpressionObject> getLambdas() {
        return lambdas;
    }

    public List<ComprehensionExpression> getComprehensions() {
		return comprehensions;
	}

	public DefaultMutableTreeNode getRoot() {
        return root;
    }

    public DefaultMutableTreeNode getCurrent() {
        return current;
    }

    public static String stringify(LangASTNode node) {
        LangCompilationUnit cu = node.getRootCompilationUnit();

        LangASTFlattener printer;
        if (cu != null && cu.getLanguage() != null) {
            printer = switch (cu.getLanguage()) {
                case PYTHON -> new PyASTFlattener(node);
                case CSHARP -> new CSharpASTFlattener(node);
            };
        } else {
            printer = new PyASTFlattener(node);
        }

        node.accept(printer);
        return printer.getResult();
    }

}
