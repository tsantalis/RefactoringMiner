package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.tree.DefaultMutableTreeNode;

import org.jetbrains.kotlin.com.intellij.psi.tree.IElementType;
import org.jetbrains.kotlin.lexer.KtSingleValueToken;
import org.jetbrains.kotlin.psi.KtArrayAccessExpression;
import org.jetbrains.kotlin.psi.KtContainerNode;
import org.jetbrains.kotlin.psi.KtWhenConditionIsPattern;
import org.jetbrains.kotlin.psi.KtWhenConditionInRange;
import org.jetbrains.kotlin.psi.KtWhenConditionWithExpression;
import org.jetbrains.kotlin.psi.KtBinaryExpression;
import org.jetbrains.kotlin.psi.KtBinaryExpressionWithTypeRHS;
import org.jetbrains.kotlin.psi.KtCallExpression;
import org.jetbrains.kotlin.psi.KtCallableReferenceExpression;
import org.jetbrains.kotlin.psi.KtClassLiteralExpression;
import org.jetbrains.kotlin.psi.KtConstantExpression;
import org.jetbrains.kotlin.psi.KtConstructorCalleeExpression;
import org.jetbrains.kotlin.psi.KtDelegatedSuperTypeEntry;
import org.jetbrains.kotlin.psi.KtDestructuringDeclaration;
import org.jetbrains.kotlin.psi.KtDestructuringDeclarationEntry;
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression;
import org.jetbrains.kotlin.psi.KtExpression;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtLabeledExpression;
import org.jetbrains.kotlin.psi.KtLambdaExpression;
import org.jetbrains.kotlin.psi.KtNameReferenceExpression;
import org.jetbrains.kotlin.psi.KtQualifiedExpression;
import org.jetbrains.kotlin.psi.KtNamedDeclaration;
import org.jetbrains.kotlin.psi.KtObjectDeclaration;
import org.jetbrains.kotlin.psi.KtObjectLiteralExpression;
import org.jetbrains.kotlin.psi.KtParenthesizedExpression;
import org.jetbrains.kotlin.psi.KtPostfixExpression;
import org.jetbrains.kotlin.psi.KtPrefixExpression;
import org.jetbrains.kotlin.psi.KtProperty;
import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.psi.KtPsiUtil;
import org.jetbrains.kotlin.psi.KtDeclaration;
import org.jetbrains.kotlin.psi.KtClassOrObject;
import org.jetbrains.kotlin.psi.KtReferenceExpression;
import org.jetbrains.kotlin.psi.KtReturnExpression;
import org.jetbrains.kotlin.psi.KtSafeQualifiedExpression;
import org.jetbrains.kotlin.psi.KtStringTemplateEntry;
import org.jetbrains.kotlin.psi.KtStringTemplateExpression;
import org.jetbrains.kotlin.psi.KtSuperTypeCallEntry;
import org.jetbrains.kotlin.psi.KtSuperTypeEntry;
import org.jetbrains.kotlin.psi.KtSuperTypeListEntry;
import org.jetbrains.kotlin.psi.KtThisExpression;
import org.jetbrains.kotlin.psi.KtThrowExpression;
import org.jetbrains.kotlin.psi.KtTypeReference;
import org.jetbrains.kotlin.psi.KtUserType;
import org.jetbrains.kotlin.psi.KtValueArgument;
import org.jetbrains.kotlin.psi.KtVariableDeclaration;
import org.jetbrains.kotlin.psi.KtVisitor;
import org.jetbrains.kotlin.psi.ValueArgument;

import static org.jetbrains.kotlin.psi.stubs.elements.KtStubElementTypes.*;

import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.KotlinFileProcessor;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLType;

public class KotlinVisitor extends KtVisitor<Object, Object> {
	private KtFile cu;
	private String sourceFolder;
	private String filePath;
	private VariableDeclarationContainer container;
	private List<LeafExpression> variables = new ArrayList<>();
	private List<String> types = new ArrayList<>();
	private List<AbstractCall> methodInvocations = new ArrayList<>();
	private List<VariableDeclaration> variableDeclarations = new ArrayList<VariableDeclaration>();
	private List<AnonymousClassDeclarationObject> anonymousClassDeclarations = new ArrayList<AnonymousClassDeclarationObject>();
	private List<LeafExpression> textBlocks = new ArrayList<>();
	private List<LeafExpression> stringLiterals = new ArrayList<>();
	private List<LeafExpression> charLiterals = new ArrayList<>();
	private List<LeafExpression> numberLiterals = new ArrayList<>();
	private List<LeafExpression> nullLiterals = new ArrayList<>();
	private List<LeafExpression> booleanLiterals = new ArrayList<>();
	private List<LeafExpression> typeLiterals = new ArrayList<>();
	private List<AbstractCall> creations = new ArrayList<>();
	private List<LeafExpression> infixExpressions = new ArrayList<>();
	private List<LeafExpression> assignments = new ArrayList<>();
	private List<String> infixOperators = new ArrayList<>();
	private List<LeafExpression> arrayAccesses = new ArrayList<>();
	private List<LeafExpression> prefixExpressions = new ArrayList<>();
	private List<LeafExpression> postfixExpressions = new ArrayList<>();
	private List<LeafExpression> thisExpressions = new ArrayList<>();
	private List<LeafExpression> arguments = new ArrayList<>();
	private List<LeafExpression> parenthesizedExpressions = new ArrayList<>();
	private List<LeafExpression> castExpressions = new ArrayList<>();
	private List<LeafExpression> instanceofExpressions = new ArrayList<>();
	private List<LeafExpression> patternInstanceofExpressions = new ArrayList<>();
	private List<CollectionLiteral> collectionLiterals = new ArrayList<>();
	private List<TernaryOperatorExpression> ternaryOperatorExpressions = new ArrayList<TernaryOperatorExpression>();
	private List<LambdaExpressionObject> lambdas = new ArrayList<LambdaExpressionObject>();
	private List<ComprehensionExpression> comprehensions = new ArrayList<ComprehensionExpression>();
	private DefaultMutableTreeNode root = new DefaultMutableTreeNode();
	private DefaultMutableTreeNode current = root;
	private Map<String, Set<VariableDeclaration>> activeVariableDeclarations; 
	private final String fileContent;

	public KotlinVisitor(KtFile cu, String sourceFolder, String filePath, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.cu = cu;
		this.sourceFolder = sourceFolder;
		this.filePath = filePath;
		this.container = container;
		this.activeVariableDeclarations = activeVariableDeclarations;
		this.fileContent = fileContent;
	}

	@Override
	public Object visitExpression(KtExpression expression, Object data) {
		if (expression instanceof KtBinaryExpression binaryExpression) {
			this.processBinaryExpression(binaryExpression, data);
		} else if (expression instanceof KtBinaryExpressionWithTypeRHS binaryExpression) {
			this.processBinaryExpression(binaryExpression, data);
		} else if (expression instanceof KtReturnExpression) {
			this.processReturnExpression((KtReturnExpression) expression, data);
		} else if (expression instanceof KtThrowExpression throwExpression) {
			this.processThrowExpression(throwExpression, data);
		} else if (expression instanceof KtDotQualifiedExpression dotQualifiedExpression) {
			this.processDotQualifiedExpression(dotQualifiedExpression, data);
		} else if (expression instanceof KtCallExpression callExpression) {
			this.processCallExpression(callExpression, data);
		} else if (expression instanceof KtConstructorCalleeExpression callExpression) {
			this.processConstructorCallExpression(callExpression, data);
		} else if (expression instanceof KtPrefixExpression prefixExpression) {
			this.processPrefixExpression(prefixExpression, data);
		} else if (expression instanceof KtPostfixExpression postfixExpression) {
			this.processPostfixExpression(postfixExpression, data);
		} else if (expression instanceof KtThisExpression thisExpression) {
			this.processThisExpression(thisExpression);
		} else if (expression instanceof KtConstantExpression constantExpression) {
			this.processConstantExpression(constantExpression);
		} else if (expression instanceof KtNameReferenceExpression nameReferenceExpression) {
			this.processReferenceExpression(nameReferenceExpression);
		} else if (expression instanceof KtParenthesizedExpression parenthesizedExpression) {
			this.processParenthesizedExpression(parenthesizedExpression, data);
		} else if (expression instanceof KtStringTemplateExpression stringTemplate) {
			this.processStringTemplateExpression(stringTemplate, data);
		} else if (expression instanceof KtArrayAccessExpression arrayAccess) {
			this.processArrayAccess(arrayAccess, data);
		} else if (expression instanceof KtSafeQualifiedExpression qualifiedExpression) {
			this.processSafeQualifiedExpression(qualifiedExpression, data);
		} else if (expression instanceof KtLambdaExpression lambdaExpression) {
			this.processLambdaExpression(lambdaExpression, data);
		} else if (expression instanceof KtProperty property) {
			this.processPropertyExpression(property, data);
		} else if (expression instanceof KtObjectLiteralExpression objectLiteralExpression) {
			this.processObjectLiteralExpression(objectLiteralExpression, data);
		} else if (expression instanceof KtLabeledExpression labeledExpression) {
			this.processLabeledExpression(labeledExpression, data);
		} else if (expression instanceof KtDestructuringDeclaration destructuringDeclaration) {
			this.processDestructuringDeclaration(destructuringDeclaration, data);
		} else if (expression instanceof KtVariableDeclaration variableDeclaration) {
			this.processVariableDeclaration(variableDeclaration, data);
		} else if (expression instanceof KtCallableReferenceExpression callableReferenceExpression) {
			this.processCallableReferenceExpression(callableReferenceExpression, data);
		} else if (expression instanceof KtClassLiteralExpression classLiteralExpression) {
			this.processClassLiteralExpression(classLiteralExpression, data);
		}
		return super.visitExpression(expression, data);
	}

	private void processCallableReferenceExpression(KtCallableReferenceExpression callableReferenceExpression, Object data) {
		MethodReference reference = new MethodReference(cu, sourceFolder, filePath, callableReferenceExpression, container, fileContent);
		methodInvocations.add(reference);
	}

	private void processClassLiteralExpression(KtClassLiteralExpression classLiteralExpression, Object data) {
		LeafExpression expression = new LeafExpression(cu, sourceFolder, filePath, classLiteralExpression, CodeElementType.TYPE_LITERAL, container);
		typeLiterals.add(expression);
	}

	private void processObjectLiteralExpression(KtObjectLiteralExpression objectLiteralExpression, Object data) {
		KtObjectDeclaration objectDeclaration = objectLiteralExpression.getObjectDeclaration();
		UMLType type = null;
		for(KtSuperTypeListEntry entry : objectDeclaration.getSuperTypeListEntries()) {
			type = UMLType.extractTypeObject(cu, sourceFolder, filePath, fileContent, entry.getTypeReference(), 0);
			ObjectCreation invocation = new ObjectCreation(cu, sourceFolder, filePath, entry, container, fileContent);
			creations.add(invocation);
			invocation.setAnonymousClassDeclaration(KotlinFlattener.flatten(objectDeclaration.getBody()));
			break;
		}
		LocationInfo anonymousLocationInfo = new LocationInfo(cu, sourceFolder, filePath, objectDeclaration, CodeElementType.ANONYMOUS_CLASS_DECLARATION);
		String leftSide = null;
		if(objectLiteralExpression.getParent() instanceof KtBinaryExpression binary) {
			leftSide = "." + KotlinFlattener.flatten(binary.getLeft()) + ".";
		}
		else {
			leftSide = ".";
		}
		//the object expression without supertypes implicitly extends Object, i.e., object {}.javaClass.classLoader
		String codePath = container.getName() + leftSide + (type != null ? type.getClassType() : "Object");
		UMLAnonymousClass anonymousClass =  new UMLAnonymousClass(container.getClassName(), codePath, codePath, anonymousLocationInfo, Collections.emptyList());
		KotlinFileProcessor.processClassBody(cu, sourceFolder, filePath, fileContent, Collections.emptyList(), container.getComments(), anonymousClass, activeVariableDeclarations, objectDeclaration.getBody(), null);
		if(container instanceof LambdaExpressionObject lambda) {
			VariableDeclarationContainer owner = lambda.getOwner();
			owner.getAnonymousClassList().add(anonymousClass);
			while(owner instanceof LambdaExpressionObject parentLambda && parentLambda.getOwner() != null) {
				parentLambda.getOwner().getAnonymousClassList().add(anonymousClass);
				owner = parentLambda.getOwner();
			}
		}
		else {
			container.getAnonymousClassList().add(anonymousClass);
		}
		anonymousClass.addParentContainer(container);
		AnonymousClassDeclarationObject anonymousObject = new AnonymousClassDeclarationObject(cu, sourceFolder, filePath, objectDeclaration);
		anonymousObject.setAnonymousClass(anonymousClass);
		anonymousClassDeclarations.add(anonymousObject);
	}

	public Object visitDelegatedSuperTypeEntry(KtDelegatedSuperTypeEntry entry, Object data) {
		KtExpression delegateExpression = entry.getDelegateExpression();
		this.visitExpression(delegateExpression, data);
		return super.visitDelegatedSuperTypeEntry(entry, data);
	}

	public Object visitSuperTypeCallEntry(KtSuperTypeCallEntry entry, Object data) {
		ObjectCreation invocation = new ObjectCreation(cu, sourceFolder, filePath, entry, container, fileContent);
		creations.add(invocation);
		KtConstructorCalleeExpression callee = entry.getCalleeExpression();
		this.visitExpression(callee, data);
		List<? extends ValueArgument> arguments = entry.getValueArguments();
		for (ValueArgument argument : arguments) {
			processArgument(argument, data);
		}
		return super.visitSuperTypeCallEntry(entry, data);
	}

	//the condition of a when entry, i.e., x in c -> ..., is not an expression, so its expression is visited
	public Object visitWhenConditionWithExpression(KtWhenConditionWithExpression condition, Object data) {
		if(condition.getExpression() != null)
			this.visitExpression(condition.getExpression(), data);
		return super.visitWhenConditionWithExpression(condition, data);
	}

	public Object visitWhenConditionInRange(KtWhenConditionInRange condition, Object data) {
		if(condition.getRangeExpression() != null)
			this.visitExpression(condition.getRangeExpression(), data);
		return super.visitWhenConditionInRange(condition, data);
	}

	public Object visitWhenConditionIsPattern(KtWhenConditionIsPattern condition, Object data) {
		if(condition.getTypeReference() != null)
			visitTypeReference(condition.getTypeReference(), data);
		return super.visitWhenConditionIsPattern(condition, data);
	}

	public Object visitSuperTypeEntry(KtSuperTypeEntry entry, Object data) {
		visitTypeReference(entry.getTypeReference(), data);
		return super.visitSuperTypeEntry(entry, data);
	}

	@Override
	public Object visitArgument(KtValueArgument argument, Object data) {
		if (argument.getArgumentExpression() != null)
			this.visitExpression(argument.getArgumentExpression(), data);
		return super.visitArgument(argument, data);
	}

	private void processVariableDeclaration(KtVariableDeclaration decl, Object data) {
		processDeclaredName(decl);
		KtExpression initializer = decl.getInitializer();
		if(initializer != null) {
			this.visitExpression(initializer, data);
		}
	}

	private void processDestructuringDeclaration(KtDestructuringDeclaration decl, Object data) {
		for(KtDestructuringDeclarationEntry entry : decl.getEntries()) {
			processDeclaredName(entry);
		}
		KtExpression initializer = decl.getInitializer();
		if(initializer != null) {
			this.visitExpression(initializer, data);
		}
	}

	private void processLabeledExpression(KtLabeledExpression labeledExpression, Object data) {
		KtExpression baseExpression = labeledExpression.getBaseExpression();
		if(baseExpression != null) {
			this.visitExpression(baseExpression, data);
		}
	}

	//the name declared by a variable declaration is a variable of the statement, like the name of a Java variable declaration fragment,
	//i.e., lastReachableElementIndex in var lastReachableElementIndex = 0, while the _ of a destructuring declaration declares no variable
	private void processDeclaredName(KtNamedDeclaration decl) {
		PsiElement nameIdentifier = decl.getNameIdentifier();
		if(nameIdentifier != null && !nameIdentifier.getText().equals("_")) {
			LeafExpression name = new LeafExpression(nameIdentifier.getText(), new LocationInfo(cu, sourceFolder, filePath, nameIdentifier, CodeElementType.SIMPLE_NAME), container);
			variables.add(name);
		}
	}

	private void processPropertyExpression(KtProperty ktProperty, Object data) {
		processDeclaredName(ktProperty);
		if (ktProperty.getInitializer() != null)
			this.visitExpression(ktProperty.getInitializer(), data);
		if (ktProperty.getDelegateExpression() != null)
			this.visitExpression(ktProperty.getDelegateExpression(), data);
	}

	private void processStringTemplateExpression(KtStringTemplateExpression expression, Object data) {
		LeafExpression literal = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.STRING_LITERAL, container);
		stringLiterals.add(literal);
		for(KtStringTemplateEntry entry : expression.getEntries()) {
			KtExpression entryExpression = entry.getExpression();
			if(entryExpression != null) {
				if(entryExpression instanceof KtReferenceExpression referenceExpression) {
					processReferenceExpression(referenceExpression);
				}
				else if(entryExpression instanceof KtDotQualifiedExpression dotQualifiedExpression) {
					processDotQualifiedExpression(dotQualifiedExpression, data);
				}
			}
		}
	}

	private void processArrayAccess(KtArrayAccessExpression expression, Object data) {
		LeafExpression arrayAccess = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.ARRAY_ACCESS, container);
		arrayAccesses.add(arrayAccess);
		KtExpression arrayExpression = expression.getArrayExpression();
		if (arrayExpression != null) {
			this.visitExpression(arrayExpression, data);
		}
		for(KtExpression index : expression.getIndexExpressions()) {
			this.visitExpression(index, data);
		}
	}

	private void processReferenceExpression(KtReferenceExpression expression) {
		if (expression instanceof KtNameReferenceExpression && !(expression.getParent() instanceof KtCallExpression)) {
			if(expression.getParent() instanceof KtUserType) {
				types.add(expression.getText());
			}
			else {
				LeafExpression name = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.SIMPLE_NAME, container);
				variables.add(name);
			}
		}
	}

	private void processCallExpression(KtCallExpression expression, Object data) {
		List<KtValueArgument> arguments = expression.getValueArguments();
		for (KtValueArgument argument : arguments) {
			processArgument(argument, data);
		}
		KtExpression calleeExpression = expression.getCalleeExpression();
		if(calleeExpression instanceof KtNameReferenceExpression nameReference && Character.isUpperCase(nameReference.getReferencedName().charAt(0))) {
			ObjectCreation creation = new ObjectCreation(cu, sourceFolder, filePath, expression, container, fileContent);
			creations.add(creation);
			types.add(creation.getType().toString());
		}
		OperationInvocation invocation = new OperationInvocation(cu, sourceFolder, filePath, expression, container, fileContent);
		methodInvocations.add(invocation);
		//the class receiving a static call is a type, i.e., Platform in Platform.get(), but not a creation receiving the call, i.e., Intent(context, A::class.java) in Intent(context, A::class.java).apply {...}
		if(invocation.getExpression() != null && Character.isUpperCase(invocation.getExpression().charAt(0)) &&
				!(expression.getParent() instanceof KtQualifiedExpression qualified && qualified.getSelectorExpression() == expression && !isNameChain(qualified.getReceiverExpression()))) {
			types.add(invocation.getExpression());
		}
		if(expression.getCalleeExpression() != null) {
			this.visitExpression(expression.getCalleeExpression(), data);
		}
	}

	private void processConstructorCallExpression(KtConstructorCalleeExpression expression, Object data) {
		this.visitExpression(expression.getConstructorReferenceExpression(), data);
	}

	private void processArgument(KtValueArgument argument, Object data) {
		KtExpression argumentExpression = argument.getArgumentExpression();
		this.visitExpression(argumentExpression, data);
	}

	private void processArgument(ValueArgument argument, Object data) {
		KtExpression argumentExpression = argument.getArgumentExpression();
		this.visitExpression(argumentExpression, data);
	}

	private void processThisExpression(KtThisExpression expression) {
		//if(!(expression.getParent() instanceof FieldAccess)) {
			LeafExpression thisExpression = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.THIS_EXPRESSION, container);
			thisExpressions.add(thisExpression);
		//}
	}

	private void processConstantExpression(KtConstantExpression expression) {
		IElementType elementType = expression.getNode().getElementType();
		if (elementType == BOOLEAN_CONSTANT) {
			LeafExpression literal = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.BOOLEAN_LITERAL, container);
			booleanLiterals.add(literal);
		} else if (elementType == NULL) {
			LeafExpression literal = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.NULL_LITERAL, container);
			nullLiterals.add(literal);
		} else if (elementType == INTEGER_CONSTANT || elementType == FLOAT_CONSTANT) {
			LeafExpression literal = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.NUMBER_LITERAL, container);
			numberLiterals.add(literal);
		} else if (elementType == STRING_TEMPLATE) {
			LeafExpression literal = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.STRING_LITERAL, container);
			stringLiterals.add(literal);
		}
	}

	private void processReturnExpression(KtReturnExpression expression, Object data) {
		if (expression.getReturnedExpression() != null)
			this.visitExpression(expression.getReturnedExpression(), data);
	}

	private void processThrowExpression(KtThrowExpression expression, Object data) {
		if (expression.getThrownExpression() != null)
			this.visitExpression(expression.getThrownExpression(), data);
	}

	private void processParenthesizedExpression(KtParenthesizedExpression expression, Object data) {
		LeafExpression parenthesized = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.PARENTHESIZED_EXPRESSION, container);
		parenthesizedExpressions.add(parenthesized);
		KtExpression ktExpression = expression.getExpression();
		if (ktExpression != null) {
			this.visitExpression(ktExpression, data);
		}
	}

	private void processBinaryExpression(KtBinaryExpressionWithTypeRHS expression, Object data) {
		if (expression.getLeft() != null)
			this.visitExpression(expression.getLeft(), data);
		if (expression.getRight() != null)
			this.visitTypeReference(expression.getRight(), data);
		LeafExpression cast = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.ASSIGNMENT, container);
		castExpressions.add(cast);
	}

	public Object visitTypeReference(KtTypeReference entry, Object data) {
		UMLType type = UMLType.extractTypeObject(cu, sourceFolder, filePath, fileContent, entry, 0);
		types.add(type.toString());
		return super.visitTypeReference(entry, data);
	}

	private void processBinaryExpression(KtBinaryExpression expression, Object data) {
		IElementType operationToken = expression.getOperationToken();
		if(operationToken.toString().equals("EQ")) {
			LeafExpression assignment = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.ASSIGNMENT, container);
			assignments.add(assignment);
		}
		else {
			LeafExpression infix = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.INFIX_EXPRESSION, container);
			infixExpressions.add(infix);
			if (operationToken instanceof KtSingleValueToken singleValueToken) {
				this.infixOperators.add(singleValueToken.getValue());
			}
		}
		if (expression.getLeft() != null)
			this.visitExpression(expression.getLeft(), data);
		if (expression.getRight() != null)
			this.visitExpression(expression.getRight(), data);
	}

	private void processDotQualifiedExpression(KtDotQualifiedExpression expression, Object data) {
		//an index is the argument of the get/set operator call, i.e., refWithNoPath.key in analysisResults[refWithNoPath.key] like in analysisResults.get(refWithNoPath.key)
		if(expression.getReceiverExpression() instanceof KtNameReferenceExpression && expression.getSelectorExpression() instanceof KtNameReferenceExpression &&
				(expression.getParent() instanceof KtValueArgument || expression.getParent() instanceof KtContainerNode indices && indices.getParent() instanceof KtArrayAccessExpression)) {
			LeafExpression valueArgument = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.FIELD_ACCESS, container);
			arguments.add(valueArgument);
		}
		if(expression.getReceiverExpression() instanceof KtNameReferenceExpression receiver && Character.isUpperCase(receiver.getReferencedName().charAt(0)) &&
				expression.getSelectorExpression() instanceof KtCallExpression call && call.getCalleeExpression() instanceof KtNameReferenceExpression callee &&
				Character.isUpperCase(callee.getReferencedName().charAt(0))) {
			//the outer class of a nested class instance creation is a type, i.e., Http2Connection.Builder(false)
			types.add(receiver.getText());
		}
		else if(expression.getReceiverExpression() instanceof KtNameReferenceExpression receiver && Character.isUpperCase(receiver.getReferencedName().charAt(0)) &&
				expression.getSelectorExpression() instanceof KtNameReferenceExpression) {
			//the class of a static field access is a type, i.e., Protocol.HTTP_1_1
			types.add(receiver.getText());
		}
		else if(isPackageQualifiedCreation(expression)) {
			//the package of a qualified creation is part of the created type, like in a Java creation, i.e., leakcanary.updated in leakcanary.updated.HeapAnalyzer(listener)
		}
		else {
			this.visitExpression(expression.getReceiverExpression(), data);
		}
		if (expression.getSelectorExpression() != null)
			this.visitExpression(expression.getSelectorExpression(), data);
		if(customGetterRead(expression)) {
			OperationInvocation invocation = new OperationInvocation(cu, sourceFolder, filePath, expression, container, fileContent);
			methodInvocations.add(invocation);
		}
		//the receiver of a property access through a chain of properties is a qualified name, like the qualifier of a Java QualifiedName, i.e., hprof.reader in hprof.reader.identifierByteSize
		if(expression.getSelectorExpression() instanceof KtNameReferenceExpression && expression.getReceiverExpression() instanceof KtDotQualifiedExpression receiver &&
				isPropertyChain(receiver) && !(expression.getParent() instanceof KtQualifiedExpression parent && parent.getReceiverExpression() == expression)) {
			LeafExpression qualifiedName = new LeafExpression(cu, sourceFolder, filePath, receiver, CodeElementType.QUALIFIED_NAME, container);
			variables.add(qualifiedName);
		}
	}

	//a read of a property with a custom getter declared by the enclosing class or object calls the getter, like a read of a Python @property,
	//i.e., transaction.db.dialect.isH2Oracle for private val DatabaseDialect.isH2Oracle: Boolean get() = h2Mode == H2Dialect.H2CompatibilityMode.Oracle (Exposed deb65b96),
	//while an assignment of the property calls its setter
	private static boolean customGetterRead(KtDotQualifiedExpression expression) {
		if(!(expression.getSelectorExpression() instanceof KtNameReferenceExpression selector) ||
				expression.getParent() instanceof KtBinaryExpression assignment && assignment.getLeft() == expression && KtPsiUtil.isAssignment(assignment)) {
			return false;
		}
		String name = selector.getReferencedName();
		for(PsiElement parent = expression.getParent(); parent != null; parent = parent.getParent()) {
			if(parent instanceof KtClassOrObject type) {
				for(KtDeclaration declaration : type.getDeclarations()) {
					if(declaration instanceof KtProperty property && name.equals(property.getName()) && property.getGetter() != null && property.getGetter().hasBody()) {
						return true;
					}
				}
				return false;
			}
		}
		return false;
	}

	//a creation qualified with a package, i.e., leakcanary.updated.HeapAnalyzer(listener), since packages and properties are lower case while classes are upper case
	static boolean isPackageQualifiedCreation(KtDotQualifiedExpression expression) {
		return expression.getSelectorExpression() instanceof KtCallExpression call && call.getCalleeExpression() instanceof KtNameReferenceExpression callee &&
				Character.isUpperCase(callee.getReferencedName().charAt(0)) && isPropertyChain(expression.getReceiverExpression());
	}

	//a chain of property accesses starting with a variable, i.e., hprof.reader
	private static boolean isPropertyChain(KtExpression expression) {
		if(expression instanceof KtNameReferenceExpression name)
			return !Character.isUpperCase(name.getReferencedName().charAt(0));
		return expression instanceof KtDotQualifiedExpression qualified && qualified.getSelectorExpression() instanceof KtNameReferenceExpression &&
				isPropertyChain(qualified.getReceiverExpression());
	}

	//a name optionally qualified with names, i.e., Platform or android.util.Log, without calls
	private static boolean isNameChain(KtExpression expression) {
		if(expression instanceof KtNameReferenceExpression)
			return true;
		return expression instanceof KtDotQualifiedExpression qualified && qualified.getSelectorExpression() instanceof KtNameReferenceExpression &&
				isNameChain(qualified.getReceiverExpression());
	}

	private void processSafeQualifiedExpression(KtSafeQualifiedExpression safeQualifiedExpression, Object data) {
		if (safeQualifiedExpression.getSelectorExpression() != null)
			this.visitExpression(safeQualifiedExpression.getSelectorExpression(), data);
		this.visitExpression(safeQualifiedExpression.getReceiverExpression(), data);
	}

	private void processLambdaExpression(KtLambdaExpression expression, Object data) {
		LambdaExpressionObject lambda = new LambdaExpressionObject(cu, sourceFolder, filePath, expression, container, activeVariableDeclarations, fileContent);
		lambdas.add(lambda);
		if (expression.getBodyExpression() != null)
			this.visitExpression(expression.getBodyExpression(), data);
	}

	private void processPrefixExpression(KtPrefixExpression expression, Object data) {
		LeafExpression prefix = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.PREFIX_EXPRESSION, container);
		prefixExpressions.add(prefix);
		if (expression.getBaseExpression() != null)
			this.visitExpression(expression.getBaseExpression(), data);
	}

	private void processPostfixExpression(KtPostfixExpression expression, Object data) {
		LeafExpression postfix = new LeafExpression(cu, sourceFolder, filePath, expression, CodeElementType.POSTFIX_EXPRESSION, container);
		postfixExpressions.add(postfix);
		if (expression.getBaseExpression() != null)
			this.visitExpression(expression.getBaseExpression(), data);
	}

	public List<AbstractCall> getMethodInvocations() {
		return methodInvocations;
	}

	public List<VariableDeclaration> getVariableDeclarations() {
		return variableDeclarations;
	}

	public List<String> getTypes() {
		return types;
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
		return this.arguments;
	}

	public List<LeafExpression> getParenthesizedExpressions() {
		return parenthesizedExpressions;
	}

	public List<LeafExpression> getCastExpressions() {
		return castExpressions;
	}

	public List<LeafExpression> getInstanceofExpressions() {
		return instanceofExpressions;
	}

	public List<LeafExpression> getPatternInstanceofExpressions() {
		return patternInstanceofExpressions;
	}

	public List<CollectionLiteral> getCollectionLiterals() {
		return collectionLiterals;
	}

	public List<TernaryOperatorExpression> getTernaryOperatorExpressions() {
		return ternaryOperatorExpressions;
	}

	public List<LeafExpression> getVariables() {
		return variables;
	}

	public List<LambdaExpressionObject> getLambdas() {
		return lambdas;
	}

	public List<ComprehensionExpression> getComprehensions() {
		return comprehensions;
	}
}
