package extension.ast.visitor;

import extension.ast.node.LangASTNode;
import extension.ast.node.OperatorEnum;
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
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.Visibility;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.*;

import javax.swing.tree.DefaultMutableTreeNode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class LangVisitor implements LangASTVisitor {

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
    protected List<LeafExpression> tupleLiterals = new ArrayList<>();
    protected List<TernaryOperatorExpression> ternaryOperatorExpressions = new ArrayList<TernaryOperatorExpression>();
    protected List<LambdaExpressionObject> lambdas = new ArrayList<LambdaExpressionObject>();
    protected List<ComprehensionExpression> comprehensions = new ArrayList<ComprehensionExpression>();
    protected DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    protected DefaultMutableTreeNode current = root;
    protected Map<String, Set<VariableDeclaration>> activeVariableDeclarations; 
	protected final String fileContent;

    //the visitor of the language of the compilation unit, i.e., the C# visitor, which reads the C# nodes with C# semantics
    public static LangVisitor create(LangCompilationUnit cu, String sourceFolder, String filePath, VariableDeclarationContainer container,
    		Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
        if (cu != null && cu.getLanguage() == extension.base.LangSupportedEnum.CSHARP) {
            return new CSharpLangVisitor(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
        }
        return new LangVisitor(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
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

                    //System.out.println("Created synthetic: " + LangVisitor.stringify(syntheticExpr));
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

        if (expression instanceof LangSimpleName) {
            LangSimpleName simpleName = (LangSimpleName) expression;
            if ("self".equals(simpleName.getIdentifier()) || "cls".equals(simpleName.getIdentifier())) {
                // This is a 'this' expression in Python (self.method())
                LeafExpression thisExpr = new LeafExpression(cu, sourceFolder, filePath,
                        expression, LocationInfo.CodeElementType.THIS_EXPRESSION, container);
                thisExpressions.add(thisExpr);
            }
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
        else if(!"self".equals(langSimpleName.getIdentifier()) && !"cls".equals(langSimpleName.getIdentifier())) {
            variables.add(variable);
        }
        else if("self".equals(langSimpleName.getIdentifier()) || "cls".equals(langSimpleName.getIdentifier())) {
            thisExpressions.add(variable);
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

    private boolean addVariableDeclaration(String varName) {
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
        for (LangASTNode element : langListLiteral.getElements()) {
            element.accept(this);
        }
    }


    //a read of self.x or cls.x, where x is a @property method of the enclosing class, calls that method like a getter,
    //i.e., return ceil(self.model_call_budget_seconds / 60) for @property def model_call_budget_seconds(self)
    private static boolean propertyRead(LangFieldAccess fieldAccess) {
        if (!(fieldAccess.getExpression() instanceof LangSimpleName receiver) ||
                !(receiver.getIdentifier().equals("self") || receiver.getIdentifier().equals("cls"))) {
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
                    if (method.getName().equals(name) && method.getLangAnnotations().stream().anyMatch(LangVisitor::propertyDecorator)) {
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
        // Check if this is a 'self' reference (Python's equivalent of 'this')
        LangASTNode expression = langFieldAccess.getExpression();
        if (propertyRead(langFieldAccess)) {
            OperationInvocation invocation = new OperationInvocation(cu, sourceFolder, filePath, langFieldAccess, container, fileContent);
            methodInvocations.add(invocation);
            thisExpressions.add(new LeafExpression(cu, sourceFolder, filePath, expression, LocationInfo.CodeElementType.THIS_EXPRESSION, container));
            expression.accept(this);
            return;
        }
        if (expression instanceof LangSimpleName simpleName) {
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
        else if (expression instanceof LangFieldAccess parentFieldAccess) {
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
                entry.getKey().accept(this);
            }
            // Visit the value
            if (entry.getValue() != null) {
                entry.getValue().accept(this);
            }
        }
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
        LeafExpression tupleLiteral = new LeafExpression(cu, sourceFolder, filePath,
                langTupleLiteral, LocationInfo.CodeElementType.TUPLE_LITERAL, container);
        tupleLiterals.add(tupleLiteral);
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

	public List<LeafExpression> getTupleLiterals() {
		return tupleLiterals;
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
