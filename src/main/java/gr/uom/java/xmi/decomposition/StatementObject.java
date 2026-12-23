package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.cdt.core.dom.ast.IASTAttributeOwner;
import org.eclipse.cdt.core.dom.ast.IASTAttributeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTDeclarationStatement;
import org.eclipse.cdt.core.dom.ast.IASTFileLocation;
import org.eclipse.cdt.core.dom.ast.IASTExpressionStatement;
import org.eclipse.cdt.core.dom.ast.IASTForStatement;
import org.eclipse.cdt.core.dom.ast.IASTStatement;
import org.eclipse.cdt.core.dom.ast.IASTNodeLocation;
import org.eclipse.cdt.core.dom.ast.IASTMacroExpansionLocation;
import org.eclipse.jdt.core.dom.ClassInstanceCreation;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.Expression;
import org.eclipse.jdt.core.dom.ExpressionStatement;
import org.eclipse.jdt.core.dom.IExtendedModifier;
import org.eclipse.jdt.core.dom.MethodInvocation;
import org.eclipse.jdt.core.dom.ReturnStatement;
import org.eclipse.jdt.core.dom.Statement;
import org.eclipse.jdt.core.dom.VariableDeclarationFragment;
import org.eclipse.jdt.core.dom.VariableDeclarationStatement;
import org.jetbrains.kotlin.psi.KtExpression;
import org.jetbrains.kotlin.psi.KtFile;

import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstStmt;
import com.caoccao.javet.swc4j.ast.module.Swc4jAstExportDefaultExpr;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import extension.ast.visitor.LangVisitor;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.VariableDeclarationContainer;
import static gr.uom.java.xmi.decomposition.Visitor.stringify;

public class StatementObject extends AbstractStatement {
	
	private String statement;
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
	private boolean tailExpression;

	public StatementObject(LangCompilationUnit cu, String sourceFolder, String filePath,
			LangASTNode statement, int depth, CodeElementType codeElementType,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		super(new LocationInfo(cu, sourceFolder, filePath, statement, codeElementType));
		LangVisitor visitor = LangVisitor.create(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
		statement.accept(visitor);

		// Initialize collections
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
		this.statement = LangVisitor.stringify(statement);
		int start = statement.getStartChar();
		int end = start + statement.getLength();
		if(end > fileContent.length()) {
			end = fileContent.length();
		}
		this.actualSignature = fileContent.substring(start, end);
		setDepth(depth);
	}

	public StatementObject(CompilationUnit cu, String sourceFolder, String filePath, Statement statement, int depth, CodeElementType codeElementType, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String javaFileContent) {
		super(new LocationInfo(cu, sourceFolder, filePath, statement, codeElementType));
		Visitor visitor = new Visitor(cu, sourceFolder, filePath, container, activeVariableDeclarations, javaFileContent);
		statement.accept(visitor);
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
		int start = statement.getStartPosition();
		int end = start + statement.getLength();
		if(this.anonymousClassDeclarations.isEmpty()) {
			this.actualSignature = javaFileContent.substring(start, end);
		}
		else {
			int endOffset = this.anonymousClassDeclarations.get(0).getLocationInfo().getStartOffset() + 1;
			this.actualSignature = javaFileContent.substring(start, endOffset);
		}
		setDepth(depth);
		String statementAsString = stringify(statement);
		if(Visitor.METHOD_INVOCATION_PATTERN.matcher(statementAsString).matches()) {
			if(statement instanceof VariableDeclarationStatement) {
				VariableDeclarationStatement variableDeclarationStatement = (VariableDeclarationStatement)statement;
				StringBuilder sb = new StringBuilder();
				List<IExtendedModifier> modifiers = variableDeclarationStatement.modifiers();
				for(IExtendedModifier modifier : modifiers) {
					sb.append(modifier.toString()).append(" ");
				}
				sb.append(stringify(variableDeclarationStatement.getType()));
				List<VariableDeclarationFragment> fragments = variableDeclarationStatement.fragments();
				for(VariableDeclarationFragment fragment : fragments) {
					sb.append(fragment.getName().getIdentifier());
					Expression initializer = fragment.getInitializer();
					if(initializer != null) {
						sb.append(" = ");
						if(initializer instanceof MethodInvocation) {
							MethodInvocation methodInvocation = (MethodInvocation)initializer;
							sb.append(Visitor.processMethodInvocation(methodInvocation));
						}
						else if(initializer instanceof ClassInstanceCreation) {
							ClassInstanceCreation classInstanceCreation = (ClassInstanceCreation)initializer;
							sb.append(Visitor.processClassInstanceCreation(classInstanceCreation));
						}
					}
				}
				this.statement = sb.toString();
			}
			else if(statement instanceof ReturnStatement) {
				ReturnStatement returnStatement = (ReturnStatement)statement;
				StringBuilder sb = new StringBuilder();
				sb.append("return").append(" ");
				Expression expression = returnStatement.getExpression();
				if(expression instanceof MethodInvocation) {
					MethodInvocation methodInvocation = (MethodInvocation)expression;
					sb.append(Visitor.processMethodInvocation(methodInvocation));
				}
				else if(expression instanceof ClassInstanceCreation) {
					ClassInstanceCreation classInstanceCreation = (ClassInstanceCreation)expression;
					sb.append(Visitor.processClassInstanceCreation(classInstanceCreation));
				}
				this.statement = sb.toString();
			}
			else if(statement instanceof ExpressionStatement) {
				ExpressionStatement expressionStatement = (ExpressionStatement)statement;
				StringBuilder sb = new StringBuilder();
				Expression expression = expressionStatement.getExpression();
				if(expression instanceof MethodInvocation) {
					MethodInvocation methodInvocation = (MethodInvocation)expression;
					sb.append(Visitor.processMethodInvocation(methodInvocation));
				}
				else if(expression instanceof ClassInstanceCreation) {
					ClassInstanceCreation classInstanceCreation = (ClassInstanceCreation)expression;
					sb.append(Visitor.processClassInstanceCreation(classInstanceCreation));
				}
				this.statement = sb.toString();
			}
			else {
				this.statement = statementAsString;
			}
		}
		else {
			this.statement = statementAsString;
		}
	}

	public StatementObject(KtFile cu, String sourceFolder, String filePath,
			KtExpression statement, int depth, CodeElementType codeElementType,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		super(new LocationInfo(cu, sourceFolder, filePath, statement, codeElementType));
		KotlinVisitor visitor = new KotlinVisitor(cu, sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
		statement.accept(visitor);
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
		this.statement = KotlinFlattener.flatten(statement);
		if(!this.statement.endsWith("\n")) {
			this.statement += "\n";
		}
		int start = getLocationInfo().getStartOffset();
		int end = getLocationInfo().getEndOffset();
		this.actualSignature = fileContent.substring(start, end);
		setDepth(depth);
	}

	public StatementObject(String sourceFolder, String filePath,
			ISwc4jAstStmt statement, int depth, CodeElementType codeElementType,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		super(new LocationInfo(sourceFolder, filePath, statement, codeElementType, fileContent));
		TypeScriptVisitor visitor = new TypeScriptVisitor(sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
		statement.visit(visitor);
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
		this.statement = TypeScriptVisitor.text(fileContent, statement);
		if(!this.statement.endsWith("\n")) {
			this.statement += "\n";
		}
		this.actualSignature = this.statement;
		setDepth(depth);
	}

	public StatementObject(String sourceFolder, String filePath,
			Swc4jAstExportDefaultExpr statement, int depth, CodeElementType codeElementType,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent, List<UMLClass> typeDeclarations) {
		super(new LocationInfo(sourceFolder, filePath, statement, codeElementType, fileContent));
		TypeScriptVisitor visitor = new TypeScriptVisitor(sourceFolder, filePath, container, activeVariableDeclarations, fileContent, typeDeclarations);
		statement.visit(visitor);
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
		this.statement = TypeScriptVisitor.text(fileContent, statement);
		if(!this.statement.endsWith("\n")) {
			this.statement += "\n";
		}
		this.actualSignature = this.statement;
		setDepth(depth);
	}

	//the location of a declaration statement starting at the attributes of its declaration, which CDT excludes from it, i.e., [[maybe_unused]] in [[maybe_unused]] auto y = f();
	private static LocationInfo withAttributes(IASTStatement statement, LocationInfo locationInfo, String fileContent) {
		if(statement instanceof IASTDeclarationStatement declarationStatement && declarationStatement.getDeclaration() instanceof IASTAttributeOwner owner) {
			int start = locationInfo.getStartOffset();
			for(IASTAttributeSpecifier specifier : owner.getAttributeSpecifiers()) {
				IASTFileLocation location = specifier.getFileLocation();
				if(location != null && location.getNodeOffset() < start && fileContent.substring(location.getNodeOffset() + location.getNodeLength(), start).isBlank()) {
					start = location.getNodeOffset();
				}
			}
			if(start < locationInfo.getStartOffset()) {
				return locationInfo.withStartOffset(start, fileContent);
			}
		}
		return locationInfo;
	}

	//the location of the macro call whose argument is the statement, as the text of the statement is the call,
	//i.e., MUTEX_LOGIC( sqlite3_mutex *pMainMtx; ) with #define MUTEX_LOGIC(...) __VA_ARGS__, and not its argument sqlite3_mutex *pMainMtx; (sqlite c549e28c)
	private static LocationInfo atMacroCall(IASTStatement statement, LocationInfo locationInfo, String fileContent) {
		IASTNodeLocation[] locations = statement.getNodeLocations();
		if(locations.length != 1 || !(locations[0] instanceof IASTMacroExpansionLocation macroLocation)) {
			return locationInfo;
		}
		IASTFileLocation call = macroLocation.asFileLocation();
		if(call == null) {
			return locationInfo;
		}
		int start = call.getNodeOffset();
		int end = start + call.getNodeLength();
		if(end > fileContent.length() || (start == locationInfo.getStartOffset() && end == locationInfo.getEndOffset()) ||
				start > locationInfo.getStartOffset() || end < locationInfo.getEndOffset() || !fileContent.substring(start, end).equals(statement.getRawSignature())) {
			return locationInfo;
		}
		return new LocationInfo(locationInfo.getSourceFolder(), locationInfo.getFilePath(), start, end - start, end, locationInfo.getCodeElementType(), fileContent);
	}

	//the problem statement extended with the rest of the statement that CDT split, i.e., , c)); in ASSIGN_OR_RETURN(auto x, f({{a, b}}, c));
	void extendTo(IASTStatement next, String fileContent) {
		int start = locationInfo.getStartOffset();
		int end = next.getFileLocation().getNodeOffset() + next.getFileLocation().getNodeLength();
		this.locationInfo = new LocationInfo(locationInfo.getSourceFolder(), locationInfo.getFilePath(), start, end - start, end, locationInfo.getCodeElementType(), fileContent);
		this.statement = CppVisitor.singleLine(fileContent.substring(start, end)) + "\n";
		this.actualSignature = this.statement;
	}

	public StatementObject(String sourceFolder, String filePath,
			IASTStatement statement, int depth, CodeElementType codeElementType,
			VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		//the expression initializing a for loop is located without the semicolon, which belongs to the for statement in the AST, i.e., c = 0 in for (c = 0; c < n; c++)
		super(new LocationInfo(sourceFolder, filePath, statement instanceof IASTExpressionStatement expressionStatement && statement.getParent() instanceof IASTForStatement forStatement
				&& forStatement.getInitializerStatement() == statement ? expressionStatement.getExpression() : statement, codeElementType, fileContent));
		this.locationInfo = atMacroCall(statement, withAttributes(statement, locationInfo, fileContent), fileContent);
		CppVisitor visitor = new CppVisitor(sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
		statement.accept(visitor);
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
		this.statement = CppVisitor.singleLine(statement.getRawSignature());
		if(!this.statement.endsWith("\n")) {
			this.statement += "\n";
		}
		this.actualSignature = this.statement;
		setDepth(depth);
	}

	//a statement modeled from the elements a visitor collected for it, i.e., a Rust statement collected by RustVisitor, with its flattened text
	public StatementObject(LocationInfo locationInfo, String statement, ExpressionElements elements, int depth) {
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
		this.statement = statement.endsWith("\n") ? statement : statement + "\n";
		this.actualSignature = this.statement;
		setDepth(depth);
	}

	@Override
	public List<AbstractCodeFragment> getLeaves() {
		List<AbstractCodeFragment> leaves = new ArrayList<AbstractCodeFragment>();
		leaves.add(this);
		return leaves;
	}

	public String toString() {
		return statement;
	}

	@Override
	public List<LeafExpression> getVariables() {
		return variables;
	}

	@Override
	public List<String> getTypes() {
		return types;
	}

	public void addVariableDeclaration(VariableDeclaration variableDeclaration) {
		if(variableDeclarations.isEmpty()) {
			variableDeclarations = new ArrayList<>();
		}
		variableDeclarations.add(variableDeclaration);
	}

	@Override
	public List<VariableDeclaration> getVariableDeclarations() {
		return variableDeclarations;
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

	@Override
	public int statementCount() {
		return 1;
	}

	@Override
	public int statementCountIncludingBlocks() {
		return 1;
	}

	public VariableDeclaration getVariableDeclaration(String variableName) {
		List<VariableDeclaration> variableDeclarations = getVariableDeclarations();
		for(VariableDeclaration declaration : variableDeclarations) {
			if(declaration.getVariableName().equals(variableName)) {
				return declaration;
			}
		}
		for(LambdaExpressionObject lambda : getLambdas()) {
			for(VariableDeclaration declaration : lambda.getParameters()) {
				if(declaration.getVariableName().equals(variableName)) {
					return declaration;
				}
			}
		}
		return null;
	}

	@Override
	public List<String> stringRepresentation() {
		List<String> stringRepresentation = new ArrayList<String>();
		stringRepresentation.add(this.toString());
		return stringRepresentation;
	}

	//the last expression of a Kotlin block, which is the value of the block, i.e., builder of position < count - 1 -> { val builder = ...; builder }
	public boolean isTailExpression() {
		return tailExpression;
	}

	void setTailExpression(boolean tailExpression) {
		this.tailExpression = tailExpression;
	}
}
