package gr.uom.java.xmi.decomposition;

import static gr.uom.java.xmi.decomposition.Visitor.stringify;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.cdt.core.dom.ast.IASTEqualsInitializer;
import org.eclipse.cdt.core.dom.ast.IASTNode;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.Expression;
import org.jetbrains.kotlin.psi.KtElement;
import org.jetbrains.kotlin.psi.KtFile;

import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import extension.ast.visitor.LangVisitor;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.UMLClass;

public class AbstractExpression extends AbstractCodeFragment {
	
	private String expression;
	private CompositeStatementObject owner;
	private LambdaExpressionObject lambdaOwner;
	private List<LeafExpression> variables;
	private List<String> types;
	private List<VariableDeclaration> variableDeclarations;
	private List<AbstractCall> methodInvocations;
	private List<AnonymousClassDeclarationObject> anonymousClassDeclarations;
	private List<LeafExpression> textBlocks;
	private List<LeafExpression> stringLiterals;
	private List<LeafExpression> charLiterals;
	private List<LeafExpression> numberLiterals;
	private List<LeafExpression> nullLiterals;
	private List<LeafExpression> booleanLiterals;
	private List<LeafExpression> typeLiterals;
	private List<AbstractCall> creations;
	private List<JsxElement> jsxElements = List.of();
	private List<LeafExpression> infixExpressions;
	private List<LeafExpression> assignments;
	private List<String> infixOperators;
	private List<LeafExpression> arrayAccesses;
	private List<LeafExpression> prefixExpressions;
	private List<LeafExpression> postfixExpressions;
	private List<LeafExpression> thisExpressions;
	private List<LeafExpression> arguments;
	private List<LeafExpression> parenthesizedExpressions;
	private List<LeafExpression> castExpressions;
	private List<LeafExpression> instanceofExpressions;
	private List<LeafExpression> patternInstanceofExpressions;
	private List<CollectionLiteral> collectionLiterals;
	private List<TernaryOperatorExpression> ternaryOperatorExpressions;
	private List<LambdaExpressionObject> lambdas;
	private List<ComprehensionExpression> comprehensions;

	public AbstractExpression(LangCompilationUnit cu, String sourceFolder, String filePath, LangASTNode langASTNode, CodeElementType codeElementType, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		super(new LocationInfo(cu, sourceFolder, filePath, langASTNode, codeElementType));
		LangVisitor visitor = LangVisitor.create(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
		langASTNode.accept(visitor);
		this.variables = compact(visitor.getVariables());
		this.types = compact(visitor.getTypes());
		this.variableDeclarations = compact(visitor.getVariableDeclarations());
		this.methodInvocations = compact(visitor.getMethodInvocations());
		this.anonymousClassDeclarations = compact(visitor.getAnonymousClassDeclarations());
		this.textBlocks = compact(visitor.getTextBlocks());
		this.stringLiterals = compact(visitor.getStringLiterals());
		this.charLiterals = compact(visitor.getCharLiterals());
		this.numberLiterals = compact(visitor.getNumberLiterals());
		this.nullLiterals = compact(visitor.getNullLiterals());
		this.booleanLiterals = compact(visitor.getBooleanLiterals());
		this.typeLiterals = compact(visitor.getTypeLiterals());
		this.creations = compact(visitor.getCreations());
		this.infixExpressions = compact(visitor.getInfixExpressions());
		this.assignments = compact(visitor.getAssignments());
		this.infixOperators = compact(visitor.getInfixOperators());
		this.arrayAccesses = compact(visitor.getArrayAccesses());
		this.prefixExpressions = compact(visitor.getPrefixExpressions());
		this.postfixExpressions = compact(visitor.getPostfixExpressions());
		this.thisExpressions = compact(visitor.getThisExpressions());
		this.arguments = compact(visitor.getArguments());
		this.parenthesizedExpressions = compact(visitor.getParenthesizedExpressions());
		this.castExpressions = compact(visitor.getCastExpressions());
		this.instanceofExpressions = compact(visitor.getInstanceofExpressions());
		this.patternInstanceofExpressions = compact(visitor.getPatternInstanceofExpressions());
		this.collectionLiterals = compact(visitor.getCollectionLiterals());
		this.ternaryOperatorExpressions = compact(visitor.getTernaryOperatorExpressions());
		this.lambdas = compact(visitor.getLambdas());
		this.comprehensions = compact(visitor.getComprehensions());
		this.expression = LangVisitor.stringify(langASTNode);
		this.owner = null;
		this.lambdaOwner = null;
	}

	public AbstractExpression(CompilationUnit cu, String sourceFolder, String filePath, Expression expression, CodeElementType codeElementType, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		super(new LocationInfo(cu, sourceFolder, filePath, expression, codeElementType));
		Visitor visitor = new Visitor(cu, sourceFolder, filePath, container, activeVariableDeclarations, javaFileContent);
		expression.accept(visitor);
		this.variables = compact(visitor.getVariables());
		this.types = compact(visitor.getTypes());
		this.variableDeclarations = compact(visitor.getVariableDeclarations());
		this.methodInvocations = compact(visitor.getMethodInvocations());
		this.anonymousClassDeclarations = compact(visitor.getAnonymousClassDeclarations());
		this.textBlocks = compact(visitor.getTextBlocks());
		this.stringLiterals = compact(visitor.getStringLiterals());
		this.charLiterals = compact(visitor.getCharLiterals());
		this.numberLiterals = compact(visitor.getNumberLiterals());
		this.nullLiterals = compact(visitor.getNullLiterals());
		this.booleanLiterals = compact(visitor.getBooleanLiterals());
		this.typeLiterals = compact(visitor.getTypeLiterals());
		this.creations = compact(visitor.getCreations());
		this.infixExpressions = compact(visitor.getInfixExpressions());
		this.assignments = compact(visitor.getAssignments());
		this.infixOperators = compact(visitor.getInfixOperators());
		this.arrayAccesses = compact(visitor.getArrayAccesses());
		this.prefixExpressions = compact(visitor.getPrefixExpressions());
		this.postfixExpressions = compact(visitor.getPostfixExpressions());
		this.thisExpressions = compact(visitor.getThisExpressions());
		this.arguments = compact(visitor.getArguments());
		this.parenthesizedExpressions = compact(visitor.getParenthesizedExpressions());
		this.castExpressions = compact(visitor.getCastExpressions());
		this.instanceofExpressions = compact(visitor.getInstanceofExpressions());
		this.patternInstanceofExpressions = compact(visitor.getPatternInstanceofExpressions());
		this.collectionLiterals = compact(visitor.getCollectionLiterals());
		this.ternaryOperatorExpressions = compact(visitor.getTernaryOperatorExpressions());
		this.lambdas = compact(visitor.getLambdas());
		this.comprehensions = compact(visitor.getComprehensions());
		this.expression = stringify(expression);
		this.owner = null;
		this.lambdaOwner = null;
	}

	public AbstractExpression(KtFile cu, String sourceFolder, String filePath, KtElement expression, CodeElementType codeElementType, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		super(new LocationInfo(cu, sourceFolder, filePath, expression, codeElementType));
		KotlinVisitor visitor = new KotlinVisitor(cu, sourceFolder, filePath, container, activeVariableDeclarations, javaFileContent);
		expression.accept(visitor);
		this.variables = compact(visitor.getVariables());
		this.types = compact(visitor.getTypes());
		this.variableDeclarations = compact(visitor.getVariableDeclarations());
		this.methodInvocations = compact(visitor.getMethodInvocations());
		this.anonymousClassDeclarations = compact(visitor.getAnonymousClassDeclarations());
		this.textBlocks = compact(visitor.getTextBlocks());
		this.stringLiterals = compact(visitor.getStringLiterals());
		this.charLiterals = compact(visitor.getCharLiterals());
		this.numberLiterals = compact(visitor.getNumberLiterals());
		this.nullLiterals = compact(visitor.getNullLiterals());
		this.booleanLiterals = compact(visitor.getBooleanLiterals());
		this.typeLiterals = compact(visitor.getTypeLiterals());
		this.creations = compact(visitor.getCreations());
		this.infixExpressions = compact(visitor.getInfixExpressions());
		this.assignments = compact(visitor.getAssignments());
		this.infixOperators = compact(visitor.getInfixOperators());
		this.arrayAccesses = compact(visitor.getArrayAccesses());
		this.prefixExpressions = compact(visitor.getPrefixExpressions());
		this.postfixExpressions = compact(visitor.getPostfixExpressions());
		this.thisExpressions = compact(visitor.getThisExpressions());
		this.arguments = compact(visitor.getArguments());
		this.parenthesizedExpressions = compact(visitor.getParenthesizedExpressions());
		this.castExpressions = compact(visitor.getCastExpressions());
		this.instanceofExpressions = compact(visitor.getInstanceofExpressions());
		this.patternInstanceofExpressions = compact(visitor.getPatternInstanceofExpressions());
		this.collectionLiterals = compact(visitor.getCollectionLiterals());
		this.ternaryOperatorExpressions = compact(visitor.getTernaryOperatorExpressions());
		this.lambdas = compact(visitor.getLambdas());
		this.comprehensions = compact(visitor.getComprehensions());
		//the tail expression of a Kotlin block is written like any other statement of the block, and has the text of a statement, unlike a Rust tail expression, which has no semicolon
		String text = KotlinFlattener.flatten(expression);
		this.expression = codeElementType.equals(CodeElementType.BLOCK_TAIL_EXPRESSION) && !text.endsWith(Constants.KOTLIN.STATEMENT_TERMINATION) ? text + Constants.KOTLIN.STATEMENT_TERMINATION : text;
		this.owner = null;
		this.lambdaOwner = null;
	}

	//an expression modeled from the elements a visitor collected for it, i.e., a part of a ternary operator (see ExpressionElements)
	public AbstractExpression(LocationInfo locationInfo, String expression, ExpressionElements elements) {
		super(locationInfo);
		this.variables = compact(elements.getVariables());
		this.types = compact(elements.getTypes());
		this.variableDeclarations = compact(elements.getVariableDeclarations());
		this.methodInvocations = compact(elements.getMethodInvocations());
		this.anonymousClassDeclarations = compact(elements.getAnonymousClassDeclarations());
		this.textBlocks = compact(elements.getTextBlocks());
		this.stringLiterals = compact(elements.getStringLiterals());
		this.charLiterals = compact(elements.getCharLiterals());
		this.numberLiterals = compact(elements.getNumberLiterals());
		this.nullLiterals = compact(elements.getNullLiterals());
		this.booleanLiterals = compact(elements.getBooleanLiterals());
		this.typeLiterals = compact(elements.getTypeLiterals());
		this.creations = compact(elements.getCreations());
		this.jsxElements = compact(elements.getJsxElements());
		this.infixExpressions = compact(elements.getInfixExpressions());
		this.assignments = compact(elements.getAssignments());
		this.infixOperators = compact(elements.getInfixOperators());
		this.arrayAccesses = compact(elements.getArrayAccesses());
		this.prefixExpressions = compact(elements.getPrefixExpressions());
		this.postfixExpressions = compact(elements.getPostfixExpressions());
		this.thisExpressions = compact(elements.getThisExpressions());
		this.arguments = compact(elements.getArguments());
		this.parenthesizedExpressions = compact(elements.getParenthesizedExpressions());
		this.castExpressions = compact(elements.getCastExpressions());
		this.instanceofExpressions = compact(elements.getInstanceofExpressions());
		this.patternInstanceofExpressions = compact(elements.getPatternInstanceofExpressions());
		this.collectionLiterals = compact(elements.getCollectionLiterals());
		this.ternaryOperatorExpressions = compact(elements.getTernaryOperatorExpressions());
		this.lambdas = compact(elements.getLambdas());
		this.comprehensions = compact(elements.getComprehensions());
		this.expression = expression;
		this.owner = null;
		this.lambdaOwner = null;
	}

	public AbstractExpression(String sourceFolder, String filePath, ISwc4jAst expression, CodeElementType codeElementType, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		super(new LocationInfo(sourceFolder, filePath, expression, codeElementType, fileContent));
		TypeScriptVisitor visitor = new TypeScriptVisitor(sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
		expression.visit(visitor);
		this.variables = compact(visitor.getVariables());
		this.types = compact(visitor.getTypes());
		this.variableDeclarations = compact(visitor.getVariableDeclarations());
		this.methodInvocations = compact(visitor.getMethodInvocations());
		this.anonymousClassDeclarations = compact(visitor.getAnonymousClassDeclarations());
		this.textBlocks = compact(visitor.getTextBlocks());
		this.stringLiterals = compact(visitor.getStringLiterals());
		this.charLiterals = compact(visitor.getCharLiterals());
		this.numberLiterals = compact(visitor.getNumberLiterals());
		this.nullLiterals = compact(visitor.getNullLiterals());
		this.booleanLiterals = compact(visitor.getBooleanLiterals());
		this.typeLiterals = compact(visitor.getTypeLiterals());
		this.creations = compact(visitor.getCreations());
		this.jsxElements = compact(visitor.getJsxElements());
		this.infixExpressions = compact(visitor.getInfixExpressions());
		this.assignments = compact(visitor.getAssignments());
		this.infixOperators = compact(visitor.getInfixOperators());
		this.arrayAccesses = compact(visitor.getArrayAccesses());
		this.prefixExpressions = compact(visitor.getPrefixExpressions());
		this.postfixExpressions = compact(visitor.getPostfixExpressions());
		this.thisExpressions = compact(visitor.getThisExpressions());
		this.arguments = compact(visitor.getArguments());
		this.parenthesizedExpressions = compact(visitor.getParenthesizedExpressions());
		this.castExpressions = compact(visitor.getCastExpressions());
		this.instanceofExpressions = compact(visitor.getInstanceofExpressions());
		this.patternInstanceofExpressions = compact(visitor.getPatternInstanceofExpressions());
		this.collectionLiterals = compact(visitor.getCollectionLiterals());
		this.ternaryOperatorExpressions = compact(visitor.getTernaryOperatorExpressions());
		this.lambdas = compact(visitor.getLambdas());
		this.comprehensions = compact(visitor.getComprehensions());
		this.expression = TypeScriptVisitor.text(fileContent, expression);
		this.owner = null;
		this.lambdaOwner = null;
	}

	public AbstractExpression(String sourceFolder, String filePath, IASTNode expression, CodeElementType codeElementType, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		//the initializer is located at the value after =, which is a sibling of = in the AST, i.e., int x = 10; and void f(int x = 10)
		super(new LocationInfo(sourceFolder, filePath, expression instanceof IASTEqualsInitializer equalsInitializer ? equalsInitializer.getInitializerClause() : expression, codeElementType, fileContent));
		CppVisitor visitor = new CppVisitor(sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
		expression.accept(visitor);
		this.variables = compact(visitor.getVariables());
		this.types = compact(visitor.getTypes());
		this.variableDeclarations = compact(visitor.getVariableDeclarations());
		this.methodInvocations = compact(visitor.getMethodInvocations());
		this.anonymousClassDeclarations = compact(visitor.getAnonymousClassDeclarations());
		this.textBlocks = compact(visitor.getTextBlocks());
		this.stringLiterals = compact(visitor.getStringLiterals());
		this.charLiterals = compact(visitor.getCharLiterals());
		this.numberLiterals = compact(visitor.getNumberLiterals());
		this.nullLiterals = compact(visitor.getNullLiterals());
		this.booleanLiterals = compact(visitor.getBooleanLiterals());
		this.typeLiterals = compact(visitor.getTypeLiterals());
		this.creations = compact(visitor.getCreations());
		this.infixExpressions = compact(visitor.getInfixExpressions());
		this.assignments = compact(visitor.getAssignments());
		this.infixOperators = compact(visitor.getInfixOperators());
		this.arrayAccesses = compact(visitor.getArrayAccesses());
		this.prefixExpressions = compact(visitor.getPrefixExpressions());
		this.postfixExpressions = compact(visitor.getPostfixExpressions());
		this.thisExpressions = compact(visitor.getThisExpressions());
		this.arguments = compact(visitor.getArguments());
		this.parenthesizedExpressions = compact(visitor.getParenthesizedExpressions());
		this.castExpressions = compact(visitor.getCastExpressions());
		this.instanceofExpressions = compact(visitor.getInstanceofExpressions());
		this.patternInstanceofExpressions = compact(visitor.getPatternInstanceofExpressions());
		this.collectionLiterals = compact(visitor.getCollectionLiterals());
		this.ternaryOperatorExpressions = compact(visitor.getTernaryOperatorExpressions());
		this.lambdas = compact(visitor.getLambdas());
		this.comprehensions = compact(visitor.getComprehensions());
		this.expression = CppVisitor.singleLine(expression.getRawSignature());
		this.owner = null;
		this.lambdaOwner = null;
	}

    public void setOwner(CompositeStatementObject owner) {
    	this.owner = owner;
    }

    public CompositeStatementObject getOwner() {
    	return this.owner;
    }

	public LambdaExpressionObject getLambdaOwner() {
		return lambdaOwner;
	}

	public void setLambdaOwner(LambdaExpressionObject lambdaOwner) {
		this.lambdaOwner = lambdaOwner;
	}

	@Override
	public CompositeStatementObject getParent() {
		return getOwner();
	}

    public String getExpression() {
    	return expression;
    }

	public String getString() {
    	return toString();
    }
  
	public String toString() {
		return getExpression().toString();
	}

	@Override
	public List<LeafExpression> getVariables() {
		return variables;
	}

	@Override
	public List<String> getTypes() {
		return types;
	}

	@Override
	public List<VariableDeclaration> getVariableDeclarations() {
		return variableDeclarations;
	}

	public List<AbstractCall> getAllOperationInvocations() {
		List<AbstractCall> list = new ArrayList<>();
		list.addAll(getMethodInvocations());
		for(LambdaExpressionObject lambda : this.getLambdas()) {
			if(lambda.hasCode()) {
				list.addAll(lambda.getAllOperationInvocations());
			}
		}
		for(AnonymousClassDeclarationObject anonymous : this.getAnonymousClassDeclarations()) {
			list.addAll(anonymous.getMethodInvocations());
		}
		return list;
	}

	public List<AbstractCall> getAllCreations() {
		List<AbstractCall> list = new ArrayList<>();
		list.addAll(getCreations());
		for(LambdaExpressionObject lambda : this.getLambdas()) {
			if(lambda.hasCode()) {
				list.addAll(lambda.getAllCreations());
			}
		}
		for(AnonymousClassDeclarationObject anonymous : this.getAnonymousClassDeclarations()) {
			list.addAll(anonymous.getCreations());
		}
		return list;
	}

	public List<LeafExpression> getAllStringLiterals() {
		List<LeafExpression> list = new ArrayList<>();
		list.addAll(getStringLiterals());
		for(LambdaExpressionObject lambda : this.getLambdas()) {
			if(lambda.hasCode()) {
				list.addAll(lambda.getAllStringLiterals());
			}
		}
		for(AnonymousClassDeclarationObject anonymous : this.getAnonymousClassDeclarations()) {
			list.addAll(anonymous.getStringLiterals());
		}
		return list;
	}

	public List<LambdaExpressionObject> getAllLambdas() {
		List<LambdaExpressionObject> list = new ArrayList<>();
		list.addAll(getLambdas());
		for(LambdaExpressionObject lambda : this.getLambdas()) {
			if(lambda.hasCode()) {
				list.addAll(lambda.getAllLambdas());
			}
		}
		for(AnonymousClassDeclarationObject anonymous : this.getAnonymousClassDeclarations()) {
			list.addAll(anonymous.getLambdas());
		}
		return list;
	}

	public List<VariableDeclaration> getAllVariableDeclarations() {
		List<VariableDeclaration> list = new ArrayList<>();
		list.addAll(getVariableDeclarations());
		for(LambdaExpressionObject lambda : this.getLambdas()) {
			if(lambda.hasCode()) {
				list.addAll(lambda.getAllVariableDeclarations());
			}
		}
		for(AnonymousClassDeclarationObject anonymous : this.getAnonymousClassDeclarations()) {
			list.addAll(anonymous.getVariableDeclarations());
		}
		return list;
	}

	public List<VariableDeclaration> getVariableDeclarationsInScope(LocationInfo location) {
		List<VariableDeclaration> variableDeclarations = new ArrayList<VariableDeclaration>();
		for(VariableDeclaration variableDeclaration : getAllVariableDeclarations()) {
			if(variableDeclaration.getScope().subsumes(location)) {
				variableDeclarations.add(variableDeclaration);
			}
		}
		return variableDeclarations;
	}

	public List<String> getAllVariables() {
		List<String> list = new ArrayList<>();
		for(LeafExpression variable : getVariables()) {
			list.add(variable.getString());
		}
		for(LambdaExpressionObject lambda : this.getLambdas()) {
			if(lambda.hasCode()) {
				list.addAll(lambda.getAllVariables());
			}
		}
		for(AnonymousClassDeclarationObject anonymous : this.getAnonymousClassDeclarations()) {
			for(LeafExpression variable : anonymous.getVariables()) {
				list.add(variable.getString());
			}
		}
		return list;
	}

	@Override
	public List<AbstractCall> getMethodInvocations() {
		return methodInvocations;
	}

	@Override
	public List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations() {
		return anonymousClassDeclarations;
	}

	@Override
	public List<LeafExpression> getTextBlocks() {
		return textBlocks;
	}

	@Override
	public List<LeafExpression> getStringLiterals() {
		return stringLiterals;
	}

	@Override
	public List<LeafExpression> getCharLiterals() {
		return charLiterals;
	}

	@Override
	public List<LeafExpression> getNumberLiterals() {
		return numberLiterals;
	}

	@Override
	public List<LeafExpression> getNullLiterals() {
		return nullLiterals;
	}

	@Override
	public List<LeafExpression> getBooleanLiterals() {
		return booleanLiterals;
	}

	@Override
	public List<LeafExpression> getTypeLiterals() {
		return typeLiterals;
	}

	@Override
	public List<AbstractCall> getCreations() {
		return creations;
	}

	@Override
	public List<JsxElement> getJsxElements() {
		return jsxElements;
	}

	@Override
	public List<LeafExpression> getInfixExpressions() {
		return infixExpressions;
	}

	@Override
	public List<LeafExpression> getAssignments() {
		return assignments;
	}

	@Override
	public List<String> getInfixOperators() {
		return infixOperators;
	}

	@Override
	public List<LeafExpression> getArrayAccesses() {
		return arrayAccesses;
	}

	@Override
	public List<LeafExpression> getPrefixExpressions() {
		return prefixExpressions;
	}

	@Override
	public List<LeafExpression> getPostfixExpressions() {
		return postfixExpressions;
	}

	@Override
	public List<LeafExpression> getThisExpressions() {
		return thisExpressions;
	}

	@Override
	public List<LeafExpression> getArguments() {
		return arguments;
	}

	@Override
	public List<LeafExpression> getParenthesizedExpressions() {
		return parenthesizedExpressions;
	}

	@Override
	public List<LeafExpression> getCastExpressions() {
		return castExpressions;
	}

	@Override
	public List<LeafExpression> getInstanceofExpressions() {
		return instanceofExpressions;
	}

	@Override
	public List<LeafExpression> getPatternInstanceofExpressions() {
		return patternInstanceofExpressions;
	}

	@Override
	public List<CollectionLiteral> getCollectionLiterals() {
		return collectionLiterals;
	}

	@Override
	public List<TernaryOperatorExpression> getTernaryOperatorExpressions() {
		return ternaryOperatorExpressions;
	}

	@Override
	public List<LambdaExpressionObject> getLambdas() {
		return lambdas;
	}

	@Override
	public List<ComprehensionExpression> getComprehensions() {
		return comprehensions;
	}

	public VariableDeclaration searchVariableDeclaration(String variableName) {
		VariableDeclaration variableDeclaration = this.getVariableDeclaration(variableName);
		if(variableDeclaration != null) {
			return variableDeclaration;
		}
		else if(owner != null) {
			return owner.searchVariableDeclaration(variableName);
		}
		else if(lambdaOwner != null) {
			for(VariableDeclaration declaration : lambdaOwner.getParameters()) {
				if(declaration.getVariableName().equals(variableName)) {
					return declaration;
				}
			}
		}
		return null;
	}

	public VariableDeclaration getVariableDeclaration(String variableName) {
		List<VariableDeclaration> variableDeclarations = getVariableDeclarations();
		for(VariableDeclaration declaration : variableDeclarations) {
			if(declaration.getVariableName().equals(variableName)) {
				return declaration;
			}
		}
		return null;
	}
}
