package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.cdt.core.dom.ast.IASTStatement;
import org.eclipse.jdt.core.dom.ASTNode;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.jetbrains.kotlin.psi.KtElement;
import org.jetbrains.kotlin.psi.KtFile;

import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;

import extension.ast.node.LangASTNode;
import extension.ast.node.unit.LangCompilationUnit;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.ListCompositeType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.VariableDeclarationContainer;

public class CompositeStatementObject extends AbstractStatement {
	private String label;

	private List<AbstractStatement> statementList;
	private List<CompositeStatementObject> compositeStatements;
	private int compositeStatementsOf = -1;
	private AbstractExpression tailExpression;
	private List<AbstractExpression> expressionList;
	private List<VariableDeclaration> variableDeclarations;
	//lazily computed by getAllVariableDeclarations(), after the parser has built the tree
	private List<VariableDeclaration> allVariableDeclarations;
	private Optional<TryStatementObject> tryContainer;
	//for composites which are roots, owner is the VariableDeclarationContainer
	private Optional<VariableDeclarationContainer> owner = Optional.empty();

	public CompositeStatementObject(LangCompilationUnit cu, String sourceFolder, String filePath,
			LangASTNode statement, int depth, CodeElementType codeElementType, String fileContent) {
		super(new LocationInfo(cu, sourceFolder, filePath, statement, codeElementType));
		this.setDepth(depth);
		this.statementList = new ArrayList<AbstractStatement>();
		this.expressionList = new ArrayList<AbstractExpression>();
		this.variableDeclarations = new ArrayList<VariableDeclaration>();
		this.tryContainer = Optional.empty();

		int start = statement.getStartChar();
		int end = start + statement.getLength();
		if(end > fileContent.length()) {
			end = fileContent.length();
		}
		String whole = fileContent.substring(start, end);
		if (codeElementType.equals(CodeElementType.BLOCK)) {
			this.actualSignature = CodeElementType.BLOCK.getName();
		}
		else if (whole.contains(":")) {
			// For Python statements like "if condition:", "for item in list:", etc.
			this.actualSignature = whole.substring(0, whole.indexOf(":") + 1);
		} else {
			// For statements without colons or single-line statements
			if (whole.contains("\n")) {
				String[] lineArray = whole.split("\\r?\\n");
				int chars = 0;
				for (String line : lineArray) {
					chars += line.length();
					if (line.endsWith(":") || line.trim().isEmpty()) {
						break;
					}
				}
				this.actualSignature = whole.substring(0, Math.min(chars, whole.length()));
			} else {
				this.actualSignature = whole;
			}
		}
	}

	public CompositeStatementObject(CompilationUnit cu, String sourceFolder, String filePath, ASTNode statement, int depth, CodeElementType codeElementType, String javaFileContent) {
		super(new LocationInfo(cu, sourceFolder, filePath, statement, codeElementType));
		this.setDepth(depth);
		this.statementList = new ArrayList<AbstractStatement>();
		this.expressionList = new ArrayList<AbstractExpression>();
		this.variableDeclarations = new ArrayList<VariableDeclaration>();
		int start = statement.getStartPosition();
		int end = start + statement.getLength();
		computeActualSignature(javaFileContent, start, end);
	}

	//a composite located by its parser, i.e., a Rust if, match or loop
	public CompositeStatementObject(LocationInfo locationInfo, int depth, String fileContent) {
		super(locationInfo);
		this.setDepth(depth);
		this.statementList = new ArrayList<AbstractStatement>();
		this.expressionList = new ArrayList<AbstractExpression>();
		this.variableDeclarations = new ArrayList<VariableDeclaration>();
		computeActualSignature(fileContent, this.locationInfo.getStartOffset(), this.locationInfo.getEndOffset());
	}

	private void computeActualSignature(String fileContent, int start, int end) {
		String whole = fileContent.substring(start, end);
		if(whole.contains("{")) {
			this.actualSignature = whole.substring(0, whole.indexOf("{") + 1);
		}
		else {
			if(whole.contains("\n")) {
				String[] lineArray = whole.split("\\r?\\n");
				int chars = 0;
				for(String line : lineArray) {
					chars += line.length();
					if(line.endsWith(")")) {
						break;
					}
				}
				this.actualSignature = whole.substring(0, chars);
			}
			else
				this.actualSignature = whole;
		}
	}

	public CompositeStatementObject(KtFile ktFile, String sourceFolder, String filePath, KtElement statement, int depth, CodeElementType codeElementType, String fileContent) {
		super(new LocationInfo(ktFile, sourceFolder, filePath, statement, codeElementType));
		this.setDepth(depth);
		this.statementList = new ArrayList<AbstractStatement>();
		this.expressionList = new ArrayList<AbstractExpression>();
		this.variableDeclarations = new ArrayList<VariableDeclaration>();
		computeActualSignature(fileContent, this.locationInfo.getStartOffset(), this.locationInfo.getEndOffset());
	}

	public CompositeStatementObject(String sourceFolder, String filePath, ISwc4jAst statement, int depth, CodeElementType codeElementType, String fileContent) {
		super(new LocationInfo(sourceFolder, filePath, statement, codeElementType, fileContent));
		this.setDepth(depth);
		this.statementList = new ArrayList<AbstractStatement>();
		this.expressionList = new ArrayList<AbstractExpression>();
		this.variableDeclarations = new ArrayList<VariableDeclaration>();
		computeActualSignature(fileContent, this.locationInfo.getStartOffset(), this.locationInfo.getEndOffset());
	}

	public CompositeStatementObject(String sourceFolder, String filePath, IASTStatement statement, int depth, CodeElementType codeElementType, String fileContent) {
		super(new LocationInfo(sourceFolder, filePath, statement, codeElementType, fileContent));
		this.setDepth(depth);
		this.statementList = new ArrayList<AbstractStatement>();
		this.expressionList = new ArrayList<AbstractExpression>();
		this.variableDeclarations = new ArrayList<VariableDeclaration>();
		this.actualSignature = statement.getRawSignature().contains("{") ? statement.getRawSignature().substring(0, statement.getRawSignature().indexOf("{") + 1) : statement.getRawSignature();
		//computeActualSignature(fileContent, this.locationInfo.getStartOffset(), this.locationInfo.getEndOffset());
	}

	//the statement ending at the semicolon after its last clause, which the C++ model takes as part of the macro call of the clause
	void extendTo(int endOffset, String fileContent) {
		this.locationInfo = locationInfo.withEndOffset(endOffset, fileContent);
	}

	public void setOwner(VariableDeclarationContainer container) {
		this.owner = Optional.of(container);
	}

	public Optional<VariableDeclarationContainer> getOwner() {
		return owner;
	}

	public void addStatement(AbstractStatement statement) {
		statement.setIndex(statementList.size());
		statementList.add(statement);
		statement.setParent(this);
		statement.getVariableDeclarations().stream().forEach(variableDeclaration -> {
			variableDeclaration.getScope().setParentSignature(this.getSignature());
		});
	}

	public List<AbstractStatement> getStatements() {
		return statementList;
	}

	//the composite statements among the statements, computed again only when statements were added, as LeafMapping.compareTo asks for them
	//in every comparison, i.e., for the module body of 8,876 statements of material-ui df07ba51 packages/material-ui-icons/lib/index.js (issue #1269)
	public List<CompositeStatementObject> getCompositeStatements() {
		if(compositeStatements == null || compositeStatementsOf != statementList.size()) {
			List<CompositeStatementObject> composites = new ArrayList<CompositeStatementObject>();
			for(AbstractStatement statement : statementList) {
				if(statement instanceof CompositeStatementObject) {
					composites.add((CompositeStatementObject)statement);
				}
			}
			compositeStatements = Collections.unmodifiableList(composites);
			compositeStatementsOf = statementList.size();
		}
		return compositeStatements;
	}

	public Optional<TryStatementObject> getTryContainer() {
		return tryContainer;
	}

	public void setTryContainer(TryStatementObject tryContainer) {
		this.tryContainer = Optional.ofNullable(tryContainer);
	}

	public List<AbstractStatement> getAllStatements() {
		List<AbstractStatement> allStatements = new ArrayList<>();
		for(AbstractStatement statement : statementList) {
			allStatements.add(statement);
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				allStatements.addAll(composite.getAllStatements());
			}
		}
		return allStatements;
	}

	public void addExpression(AbstractExpression expression) {
		//an expression has the same index and depth as the composite statement it belong to
		expression.setDepth(this.getDepth());
		expression.setIndex(this.getIndex());
		expressionList.add(expression);
		expression.setOwner(this);
		expression.getVariableDeclarations().stream().forEach(variableDeclaration -> {
			variableDeclaration.getScope().setParentSignature(this.getSignature());
		});
	}

	public List<AbstractExpression> getExpressions() {
		return expressionList;
	}

	//the tail expression of a Rust or Kotlin block, its value, i.e., doubled of if ok { let doubled = x * 2; doubled } else { 0 }, which follows the statements of the block,
	//like the default expression of a function with its body; it is not one of the expressions of the composite, which are checked or iterated by it
	public void setTailExpression(AbstractExpression tailExpression) {
		tailExpression.setDepth(this.getDepth() + 1);
		tailExpression.setIndex(statementList.size());
		tailExpression.setOwner(this);
		this.tailExpression = tailExpression;
	}

	public AbstractExpression getTailExpression() {
		return tailExpression;
	}

	//the tail expressions of the branches of a composite used as a value, i.e., a and b of let x = if ok { a } else { b };
	public List<AbstractExpression> getBranchValues() {
		if(tailExpression != null) {
			return List.of(tailExpression);
		}
		//the value of a block without tail expression is that of its last statement, i.e., { let y = 1; if ok { a } else { b } }
		boolean block = getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
		List<AbstractStatement> branches = block && !statementList.isEmpty() ? List.of(statementList.get(statementList.size()-1)) : statementList;
		List<AbstractExpression> values = new ArrayList<>();
		for(AbstractStatement branch : branches) {
			if(branch instanceof CompositeStatementObject composite) {
				values.addAll(composite.getBranchValues());
			}
		}
		return values;
	}

	//the statements of the composite followed by its tail expression, i.e., the content of a block
	public List<? extends AbstractCodeFragment> getChildren() {
		if(tailExpression == null) {
			return statementList;
		}
		List<AbstractCodeFragment> children = new ArrayList<>(statementList);
		children.add(tailExpression);
		return children;
	}

	//the statements nested in the composite at any depth, and the tail expressions of its blocks
	public List<AbstractCodeFragment> getAllChildren() {
		List<AbstractCodeFragment> allChildren = new ArrayList<>();
		for(AbstractCodeFragment child : getChildren()) {
			allChildren.add(child);
			if(child instanceof CompositeStatementObject composite) {
				allChildren.addAll(composite.getAllChildren());
			}
		}
		return allChildren;
	}

	public void addVariableDeclaration(VariableDeclaration declaration) {
		this.variableDeclarations.add(declaration);
		declaration.getScope().setParentSignature(this.getSignature());
	}

	@Override
	public List<AbstractCodeFragment> getLeaves() {
		List<AbstractCodeFragment> leaves = new ArrayList<AbstractCodeFragment>();
		for(AbstractStatement statement : statementList) {
			leaves.addAll(statement.getLeaves());
		}
		if(tailExpression != null) {
			leaves.add(tailExpression);
		}
		return leaves;
	}

	//whether getLeaves() is not empty, without copying the leaves, i.e., for the checks in the loops over all mappings
	public boolean hasLeaves() {
		if(tailExpression != null) {
			return true;
		}
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject composite ? composite.hasLeaves() : !statement.getLeaves().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	public List<CompositeStatementObject> getInnerNodes() {
		List<CompositeStatementObject> innerNodes = new ArrayList<CompositeStatementObject>();
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				innerNodes.addAll(composite.getInnerNodes());
			}
		}
		innerNodes.add(this);
		return innerNodes;
	}

	public boolean contains(AbstractCodeFragment fragment) {
		if(fragment instanceof StatementObject) {
			return getLeaves().contains(fragment);
		}
		else if(fragment instanceof CompositeStatementObject) {
			return getInnerNodes().contains(fragment);
		}
		else if(fragment instanceof AbstractExpression) {
			return getExpressions().contains(fragment) || getLeaves().contains(fragment);
		}
		return false;
	}

	//the label of a labeled statement, i.e., out in out: x = y;
	public String getLabel() {
		return label;
	}

	public void setLabel(String label) {
		this.label = label;
	}

	//the name of the kind of the statement, or the label of a labeled statement
	public String getCodeElementName() {
		return label != null ? label : locationInfo.getCodeElementType().getName();
	}

	private static String codeElementName(AbstractStatement statement) {
		return statement instanceof CompositeStatementObject composite ? composite.getCodeElementName() : statement.getLocationInfo().getCodeElementType().getName();
	}

	public String toString() {
		if(locationInfo.getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) && LANG.equals(Constants.PYTHON)) {
			return pythonCatchClauseString();
		}
		AbstractExpression filter = catchClauseFilter();
		List<AbstractExpression> expressionList = filter != null ? this.expressionList.subList(0, this.expressionList.size()-1) : this.expressionList;
		StringBuilder sb = new StringBuilder();
		sb.append(getCodeElementName());
		if(expressionList.size() > 0) {
			sb.append("(");
			for(int i=0; i<expressionList.size()-1; i++) {
				AbstractExpression expression = expressionList.get(i);
				//special handling for the string representation of enhanced-for parameter declaration
				if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME)) {
					VariableDeclaration parameterDeclaration = this.getVariableDeclaration(expression.toString());
					if(parameterDeclaration != null) {
						if(parameterDeclaration.isFinal()) {
							sb.append("final").append(" ");
						}
						sb.append(parameterDeclaration.getVariableName());
						if(i == variableDeclarations.size()-1)
							sb.append(LANG.equals(Constants.JAVA) ? ": " : " in ");
						else
							sb.append(","); // for with multiple variables
					}
				}
				else if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_DESTRUCTURING_DECLARATION)) {
					sb.append(expression.toString()).append(" in ");
				}
				else {
					sb.append(expression.toString()).append("; ");
				}
			}
			AbstractExpression lastExpression = expressionList.get(expressionList.size()-1);
			if(lastExpression.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE_EXCEPTION_NAME)) {
				VariableDeclaration exceptionDeclaration = this.getVariableDeclaration(lastExpression.toString());
				if(exceptionDeclaration != null) {
					if(exceptionDeclaration.isFinal()) {
						sb.append("final").append(" ");
					}
					sb.append(exceptionDeclaration.getVariableName());
				}
			}
			else {
				sb.append(lastExpression.toString());
			}
			sb.append(")");
		}
		if(filter != null) {
			sb.append(" when (").append(filter).append(")");
		}
		return sb.toString();
	}

	//the last expression of a C# catch clause with an exception filter, i.e., ex is IOException in catch (Exception ex) when (ex is IOException)
	private AbstractExpression catchClauseFilter() {
		if(!expressionList.isEmpty()) {
			AbstractExpression lastExpression = expressionList.get(expressionList.size()-1);
			if(lastExpression.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE_FILTER)) {
				return lastExpression;
			}
		}
		return null;
	}

	//the exception types caught by a catch clause, from the except clause of Python or from the declaration of the exception variable,
	//i.e., [DatabaseError] for except DatabaseError, [IOException, SQLException] for catch(IOException | SQLException e)
	public List<String> getCatchClauseExceptionTypes() {
		List<String> types = new ArrayList<>();
		if(!locationInfo.getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
			return types;
		}
		for(AbstractExpression expression : expressionList) {
			if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.TYPE)) {
				types.add(expression.getString());
			}
		}
		if(types.isEmpty() && variableDeclarations.size() > 0 && variableDeclarations.get(0).getType() != null) {
			UMLType type = variableDeclarations.get(0).getType();
			if(type instanceof ListCompositeType composite) {
				for(UMLType t : composite.getTypes()) {
					types.add(t.toString());
				}
			}
			else {
				types.add(type.toString());
			}
		}
		return types;
	}

	//an except clause shows its exception types like the declaration of a Java catch clause: except ValueError as e -> catch(ValueError e),
	//except (DatabaseError, TimeoutError) -> catch(DatabaseError | TimeoutError), a bare except -> catch
	private String pythonCatchClauseString() {
		List<String> types = new ArrayList<>();
		String name = null;
		for(AbstractExpression expression : expressionList) {
			if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.TYPE)) {
				types.add(expression.getString());
			}
			else if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE_EXCEPTION_NAME)) {
				name = expression.getString();
			}
		}
		StringBuilder sb = new StringBuilder(getCodeElementName());
		if(!types.isEmpty()) {
			sb.append("(").append(String.join(" | ", types));
			if(name != null) {
				sb.append(" ").append(name);
			}
			sb.append(")");
		}
		return sb.toString();
	}

	public String toStringForStringRepresentation() {
		if(locationInfo.getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) && LANG.equals(Constants.PYTHON)) {
			return pythonCatchClauseString();
		}
		AbstractExpression filter = catchClauseFilter();
		List<AbstractExpression> expressionList = filter != null ? this.expressionList.subList(0, this.expressionList.size()-1) : this.expressionList;
		StringBuilder sb = new StringBuilder();
		sb.append(getCodeElementName());
		if(expressionList.size() > 0) {
			sb.append("(");
			for(int i=0; i<expressionList.size()-1; i++) {
				AbstractExpression expression = expressionList.get(i);
				//special handling for the string representation of enhanced-for parameter declaration
				if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME)) {
					VariableDeclaration parameterDeclaration = this.getVariableDeclaration(expression.toString());
					if(parameterDeclaration != null) {
						if(parameterDeclaration.isFinal()) {
							sb.append("final").append(" ");
						}
						sb.append(parameterDeclaration.getType()).append(" ");
						sb.append(parameterDeclaration.getVariableName());
						if(i == variableDeclarations.size()-1)
							sb.append(LANG.equals(Constants.JAVA) ? ": " : " in ");
						else
							sb.append(","); // for with multiple variables
					}
				}
				else if(expression.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT_DESTRUCTURING_DECLARATION)) {
					sb.append(expression.toString()).append(" in ");
				}
				else {
					sb.append(expression.toString()).append("; ");
				}
			}
			AbstractExpression lastExpression = expressionList.get(expressionList.size()-1);
			if(lastExpression.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE_EXCEPTION_NAME)) {
				VariableDeclaration exceptionDeclaration = this.getVariableDeclaration(lastExpression.toString());
				if(exceptionDeclaration != null) {
					if(exceptionDeclaration.isFinal()) {
						sb.append("final").append(" ");
					}
					sb.append(exceptionDeclaration.getType()).append(" ");
					sb.append(exceptionDeclaration.getVariableName());
				}
			}
			else {
				sb.append(lastExpression.toString());
			}
			sb.append(")");
		}
		if(filter != null) {
			sb.append(" when (").append(filter).append(")");
		}
		return sb.toString();
	}

	@Override
	public List<LeafExpression> getVariables() {
		List<LeafExpression> variables = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			variables.addAll(expression.getVariables());
		}
		return variables;
	}

	@Override
	public List<String> getTypes() {
		List<String> types = new ArrayList<String>();
		for(AbstractExpression expression : expressionList) {
			types.addAll(expression.getTypes());
		}
		return types;
	}

	@Override
	public List<VariableDeclaration> getVariableDeclarations() {
		List<VariableDeclaration> variableDeclarations = new ArrayList<VariableDeclaration>();
		//special handling for enhanced-for formal parameter
		variableDeclarations.addAll(this.variableDeclarations);
		for(AbstractExpression expression : expressionList) {
			variableDeclarations.addAll(expression.getVariableDeclarations());
		}
		return variableDeclarations;
	}

	@Override
	public List<AbstractCall> getMethodInvocations() {
		List<AbstractCall> list = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			list.addAll(expression.getMethodInvocations());
		}
		return list;
	}

	@Override
	public List<AnonymousClassDeclarationObject> getAnonymousClassDeclarations() {
		List<AnonymousClassDeclarationObject> anonymousClassDeclarations = new ArrayList<AnonymousClassDeclarationObject>();
		for(AbstractExpression expression : expressionList) {
			anonymousClassDeclarations.addAll(expression.getAnonymousClassDeclarations());
		}
		return anonymousClassDeclarations;
	}

	@Override
	public List<LeafExpression> getTextBlocks() {
		List<LeafExpression> textBlocks = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			textBlocks.addAll(expression.getTextBlocks());
		}
		return textBlocks;
	}

	@Override
	public List<LeafExpression> getStringLiterals() {
		List<LeafExpression> stringLiterals = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			stringLiterals.addAll(expression.getStringLiterals());
		}
		return stringLiterals;
	}

	@Override
	public List<LeafExpression> getCharLiterals() {
		List<LeafExpression> charLiterals = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			charLiterals.addAll(expression.getCharLiterals());
		}
		return charLiterals;
	}

	@Override
	public List<LeafExpression> getNumberLiterals() {
		List<LeafExpression> numberLiterals = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			numberLiterals.addAll(expression.getNumberLiterals());
		}
		return numberLiterals;
	}

	@Override
	public List<LeafExpression> getNullLiterals() {
		List<LeafExpression> nullLiterals = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			nullLiterals.addAll(expression.getNullLiterals());
		}
		return nullLiterals;
	}

	@Override
	public List<LeafExpression> getBooleanLiterals() {
		List<LeafExpression> booleanLiterals = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			booleanLiterals.addAll(expression.getBooleanLiterals());
		}
		return booleanLiterals;
	}

	@Override
	public List<LeafExpression> getTypeLiterals() {
		List<LeafExpression> typeLiterals = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			typeLiterals.addAll(expression.getTypeLiterals());
		}
		return typeLiterals;
	}

	@Override
	public List<LeafExpression> getInfixExpressions() {
		List<LeafExpression> infixExpressions = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			infixExpressions.addAll(expression.getInfixExpressions());
		}
		return infixExpressions;
	}

	@Override
	public List<LeafExpression> getAssignments() {
		List<LeafExpression> assignments = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			assignments.addAll(expression.getAssignments());
		}
		return assignments;
	}

	@Override
	public List<String> getInfixOperators() {
		List<String> infixOperators = new ArrayList<String>();
		for(AbstractExpression expression : expressionList) {
			infixOperators.addAll(expression.getInfixOperators());
		}
		return infixOperators;
	}

	@Override
	public List<LeafExpression> getArrayAccesses() {
		List<LeafExpression> arrayAccesses = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			arrayAccesses.addAll(expression.getArrayAccesses());
		}
		return arrayAccesses;
	}

	@Override
	public List<LeafExpression> getPrefixExpressions() {
		List<LeafExpression> prefixExpressions = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			prefixExpressions.addAll(expression.getPrefixExpressions());
		}
		return prefixExpressions;
	}

	@Override
	public List<LeafExpression> getPostfixExpressions() {
		List<LeafExpression> postfixExpressions = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			postfixExpressions.addAll(expression.getPostfixExpressions());
		}
		return postfixExpressions;
	}

	@Override
	public List<LeafExpression> getThisExpressions() {
		List<LeafExpression> thisExpressions = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			thisExpressions.addAll(expression.getThisExpressions());
		}
		return thisExpressions;
	}

	@Override
	public List<LeafExpression> getArguments() {
		List<LeafExpression> arguments = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			arguments.addAll(expression.getArguments());
		}
		return arguments;
	}

	@Override
	public List<LeafExpression> getParenthesizedExpressions() {
		List<LeafExpression> parenthesizedExpressions = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			parenthesizedExpressions.addAll(expression.getParenthesizedExpressions());
		}
		return parenthesizedExpressions;
	}

	@Override
	public List<LeafExpression> getCastExpressions() {
		List<LeafExpression> castExpressions = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			castExpressions.addAll(expression.getCastExpressions());
		}
		return castExpressions;
	}

	@Override
	public List<LeafExpression> getInstanceofExpressions() {
		List<LeafExpression> instanceofExpressions = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			instanceofExpressions.addAll(expression.getInstanceofExpressions());
		}
		return instanceofExpressions;
	}

	@Override
	public List<LeafExpression> getPatternInstanceofExpressions() {
		List<LeafExpression> instanceofExpressions = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			instanceofExpressions.addAll(expression.getPatternInstanceofExpressions());
		}
		return instanceofExpressions;
	}

	@Override
	public List<CollectionLiteral> getCollectionLiterals() {
		List<CollectionLiteral> collectionLiterals = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			collectionLiterals.addAll(expression.getCollectionLiterals());
		}
		return collectionLiterals;
	}

	@Override
	public List<TernaryOperatorExpression> getTernaryOperatorExpressions() {
		List<TernaryOperatorExpression> ternaryOperatorExpressions = new ArrayList<TernaryOperatorExpression>();
		for(AbstractExpression expression : expressionList) {
			ternaryOperatorExpressions.addAll(expression.getTernaryOperatorExpressions());
		}
		return ternaryOperatorExpressions;
	}

	@Override
	public List<LambdaExpressionObject> getLambdas() {
		List<LambdaExpressionObject> lambdas = new ArrayList<LambdaExpressionObject>();
		for(AbstractExpression expression : expressionList) {
			lambdas.addAll(expression.getLambdas());
		}
		return lambdas;
	}

	@Override
	public List<ComprehensionExpression> getComprehensions() {
		List<ComprehensionExpression> comprehensions = new ArrayList<ComprehensionExpression>();
		for(AbstractExpression expression : expressionList) {
			comprehensions.addAll(expression.getComprehensions());
		}
		return comprehensions;
	}

	@Override
	public List<AbstractCall> getCreations() {
		List<AbstractCall> list = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			list.addAll(expression.getCreations());
		}
		return list;
	}

	@Override
	public List<JsxElement> getJsxElements() {
		List<JsxElement> list = new ArrayList<>();
		for(AbstractExpression expression : expressionList) {
			list.addAll(expression.getJsxElements());
		}
		return list;
	}

	public List<LeafExpression> getAllStringLiterals() {
		List<LeafExpression> list = new ArrayList<>();
		list.addAll(getStringLiterals());
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				list.addAll(composite.getAllStringLiterals());
			}
			else if(statement instanceof StatementObject) {
				StatementObject statementObject = (StatementObject)statement;
				list.addAll(statementObject.getStringLiterals());
				for(LambdaExpressionObject lambda : statementObject.getLambdas()) {
					list.addAll(lambda.getAllStringLiterals());
				}
				for(AnonymousClassDeclarationObject anonymous : statementObject.getAnonymousClassDeclarations()) {
					list.addAll(anonymous.getStringLiterals());
				}
			}
		}
		if(tailExpression != null) {
			list.addAll(tailExpression.getAllStringLiterals());
		}
		return list;
	}

	public List<AbstractCall> getAllCreations() {
		List<AbstractCall> list = new ArrayList<>();
		list.addAll(getCreations());
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				list.addAll(composite.getAllCreations());
			}
			else if(statement instanceof StatementObject) {
				StatementObject statementObject = (StatementObject)statement;
				list.addAll(statementObject.getCreations());
				for(LambdaExpressionObject lambda : statementObject.getLambdas()) {
					list.addAll(lambda.getAllCreations());
				}
				for(AnonymousClassDeclarationObject anonymous : statementObject.getAnonymousClassDeclarations()) {
					list.addAll(anonymous.getCreations());
				}
			}
		}
		if(tailExpression != null) {
			list.addAll(tailExpression.getAllCreations());
		}
		return list;
	}

	public List<AbstractCall> getAllMethodInvocations() {
		List<AbstractCall> list = new ArrayList<>();
		list.addAll(getMethodInvocations());
		//the lambdas in the condition of the statement, i.e., if(entries.stream().anyMatch(e -> hasJson(e)))
		for(LambdaExpressionObject lambda : getLambdas()) {
			if(lambda.hasCode()) {
				list.addAll(lambda.getAllOperationInvocations());
			}
		}
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				list.addAll(composite.getAllMethodInvocations());
			}
			else if(statement instanceof StatementObject) {
				StatementObject statementObject = (StatementObject)statement;
				list.addAll(statementObject.getMethodInvocations());
				for(LambdaExpressionObject lambda : statementObject.getLambdas()) {
					if(lambda.hasCode()) {
						list.addAll(lambda.getAllOperationInvocations());
					}
				}
				for(AnonymousClassDeclarationObject anonymous : statementObject.getAnonymousClassDeclarations()) {
					list.addAll(anonymous.getMethodInvocations());
				}
			}
		}
		if(tailExpression != null) {
			list.addAll(tailExpression.getAllOperationInvocations());
		}
		return list;
	}

	public List<AnonymousClassDeclarationObject> getAllAnonymousClassDeclarations() {
		List<AnonymousClassDeclarationObject> anonymousClassDeclarations = new ArrayList<AnonymousClassDeclarationObject>();
		anonymousClassDeclarations.addAll(getAnonymousClassDeclarations());
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				anonymousClassDeclarations.addAll(composite.getAllAnonymousClassDeclarations());
			}
			else if(statement instanceof StatementObject) {
				StatementObject statementObject = (StatementObject)statement;
				anonymousClassDeclarations.addAll(statementObject.getAnonymousClassDeclarations());
			}
		}
		if(tailExpression != null) {
			anonymousClassDeclarations.addAll(tailExpression.getAnonymousClassDeclarations());
		}
		return anonymousClassDeclarations;
	}

	public List<LambdaExpressionObject> getAllLambdas() {
		List<LambdaExpressionObject> lambdas = new ArrayList<LambdaExpressionObject>();
		lambdas.addAll(getLambdas());
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				lambdas.addAll(composite.getAllLambdas());
			}
			else if(statement instanceof StatementObject) {
				StatementObject statementObject = (StatementObject)statement;
				lambdas.addAll(statementObject.getLambdas());
			}
		}
		if(tailExpression != null) {
			lambdas.addAll(tailExpression.getLambdas());
		}
		return lambdas;
	}

	public List<String> getAllVariables() {
		List<String> variables = new ArrayList<>();
		for(LeafExpression variable : getVariables()) {
			variables.add(variable.getString());
		}
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				variables.addAll(composite.getAllVariables());
			}
			else if(statement instanceof StatementObject) {
				StatementObject statementObject = (StatementObject)statement;
				for(LeafExpression variable : statementObject.getVariables()) {
					variables.add(variable.getString());
				}
			}
		}
		if(tailExpression != null) {
			for(LeafExpression variable : tailExpression.getVariables()) {
				variables.add(variable.getString());
			}
		}
		return variables;
	}

	//unmodifiable, computed once and shared by all callers
	public List<VariableDeclaration> getAllVariableDeclarations() {
		if(allVariableDeclarations == null) {
			allVariableDeclarations = Collections.unmodifiableList(computeAllVariableDeclarations());
		}
		return allVariableDeclarations;
	}

	private List<VariableDeclaration> computeAllVariableDeclarations() {
		List<VariableDeclaration> variableDeclarations = new ArrayList<VariableDeclaration>();
		variableDeclarations.addAll(getVariableDeclarations());
		for(AbstractStatement statement : statementList) {
			if(statement instanceof CompositeStatementObject) {
				CompositeStatementObject composite = (CompositeStatementObject)statement;
				variableDeclarations.addAll(composite.getAllVariableDeclarations());
			}
			else if(statement instanceof StatementObject) {
				StatementObject statementObject = (StatementObject)statement;
				variableDeclarations.addAll(statementObject.getVariableDeclarations());
				for(LambdaExpressionObject lambda : statementObject.getLambdas()) {
					variableDeclarations.addAll(lambda.getParameters());
					if(lambda.getBody() != null) {
						variableDeclarations.addAll(lambda.getBody().getAllVariableDeclarations());
					}
				}
			}
		}
		if(tailExpression != null) {
			variableDeclarations.addAll(tailExpression.getAllVariableDeclarations());
		}
		return variableDeclarations;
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

	@Override
	public int statementCount() {
		int count = 0;
		//the string of a composite is its code element name, followed by its expressions in parentheses when it has any
		if(!(expressionList.isEmpty() && getCodeElementName().equals(LANG.OPEN_BLOCK)))
			count++;
		for(AbstractStatement statement : statementList) {
			count += statement.statementCount();
		}
		if(tailExpression != null)
			count++;
		return count;
	}

	public int statementCountIncludingBlocks() {
		int count = 0;
		count++;
		for(AbstractStatement statement : statementList) {
			count += statement.statementCountIncludingBlocks();
		}
		if(tailExpression != null)
			count++;
		return count;
	}

	public VariableDeclaration getVariableDeclaration(String variableName) {
		List<VariableDeclaration> variableDeclarations = getAllVariableDeclarations();
		List<VariableDeclaration> matchingDeclarations = new ArrayList<>();
		for(VariableDeclaration declaration : variableDeclarations) {
			if(declaration.getVariableName().equals(variableName)) {
				matchingDeclarations.add(declaration);
			}
		}
		if(matchingDeclarations.size() > 0) {
			return matchingDeclarations.get(matchingDeclarations.size()-1);
		}
		return null;
	}

	public Map<String, Set<String>> aliasedVariables() {
		Map<String, Set<String>> map = new LinkedHashMap<String, Set<String>>();
		for(AbstractCodeFragment statement : getLeaves()) {
			String s = statement.getString();
			if(!s.startsWith(LANG.THIS_DOT) && s.endsWith(LANG.STATEMENT_TERMINATION)) {
				String firstLine = s.substring(0, s.indexOf("\n"));
				if(firstLine.contains(LANG.ASSIGNMENT)) {
					String variable = s.substring(0, s.indexOf(LANG.ASSIGNMENT));
					String value = s.substring(s.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length(), s.indexOf(LANG.STATEMENT_TERMINATION));
					if(map.containsKey(value)) {
						map.get(value).add(variable);
					}
					else {
						Set<String> set = new LinkedHashSet<String>();
						set.add(variable);
						map.put(value, set);
					}
				}
			}
		}
		return map;
	}

	public Map<String, Set<String>> aliasedAttributes() {
		Map<String, Set<String>> map = new LinkedHashMap<String, Set<String>>();
		for(AbstractCodeFragment statement : getLeaves()) {
			String s = statement.getString();
			if(s.startsWith(LANG.THIS_DOT) && s.endsWith(LANG.STATEMENT_TERMINATION)) {
				String firstLine = s.substring(0, s.indexOf("\n"));
				if(firstLine.contains(LANG.ASSIGNMENT)) {
					String attribute = s.substring(LANG.THIS_DOT.length(), s.indexOf(LANG.ASSIGNMENT));
					String value = s.substring(s.indexOf(LANG.ASSIGNMENT) + LANG.ASSIGNMENT.length(), s.indexOf(LANG.STATEMENT_TERMINATION));
					if(map.containsKey(value)) {
						map.get(value).add(attribute);
					}
					else {
						Set<String> set = new LinkedHashSet<String>();
						set.add(attribute);
						map.put(value, set);
					}
				}
			}
		}
		Set<String> keysToBeRemoved = new LinkedHashSet<String>();
		for(String key : map.keySet()) {
			if(map.get(key).size() <= 1) {
				keysToBeRemoved.add(key);
			}
		}
		for(String key : keysToBeRemoved) {
			map.remove(key);
		}
		return map;
	}

	public boolean isBlock() {
		return this.locationInfo.getCodeElementType().equals(CodeElementType.BLOCK) ||
				this.locationInfo.getCodeElementType().equals(CodeElementType.FINALLY_BLOCK) ||
				this.locationInfo.getCodeElementType().equals(CodeElementType.CATCH_CLAUSE);
	}

	public boolean isLoop() {
		return this.locationInfo.getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) ||
				this.locationInfo.getCodeElementType().equals(CodeElementType.FOR_STATEMENT) ||
				this.locationInfo.getCodeElementType().equals(CodeElementType.WHILE_STATEMENT) ||
				this.locationInfo.getCodeElementType().equals(CodeElementType.DO_STATEMENT);
	}

	public CompositeStatementObject loopWithVariables(String currentElementName, String collectionName) {
		for(CompositeStatementObject innerNode : getInnerNodes()) {
			if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT)) {
				boolean currentElementNameMatched = false;
				for(VariableDeclaration declaration : innerNode.getVariableDeclarations()) {
					if(declaration.getVariableName().equals(currentElementName)) {
						currentElementNameMatched = true;
						break;
					}
				}
				boolean collectionNameMatched = false;
				for(AbstractExpression expression : innerNode.getExpressions()) {
					for(LeafExpression variable : expression.getVariables()) {
						if(variable.getString().equals(collectionName)) {
							collectionNameMatched = true;
							break;
						}
					}
				}
				if(currentElementNameMatched && collectionNameMatched) {
					return innerNode;
				}
			}
			else if(innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.FOR_STATEMENT) ||
					innerNode.getLocationInfo().getCodeElementType().equals(CodeElementType.WHILE_STATEMENT)) {
				boolean collectionNameMatched = false;
				for(AbstractExpression expression : innerNode.getExpressions()) {
					for(LeafExpression variable : expression.getVariables()) {
						if(variable.getString().equals(collectionName)) {
							collectionNameMatched = true;
							break;
						}
					}
				}
				boolean currentElementNameMatched = false;
				for(AbstractCodeFragment statement : innerNode.getLeaves()) {
					VariableDeclaration variableDeclaration = statement.getVariableDeclaration(currentElementName);
					if(variableDeclaration != null) {
						for(LeafExpression variable : statement.getVariables()) {
							if(variable.getString().equals(collectionName)) {
								currentElementNameMatched = true;
								break;
							}
						}
					}
				}
				if(currentElementNameMatched && collectionNameMatched) {
					return innerNode;
				}
			}
		}
		return null;
	}

	public boolean isBlockReturningDefault() {
		if(locationInfo.getCodeElementType().equals(CodeElementType.BLOCK) && statementList.size() == 1) {
			AbstractStatement statement = statementList.get(0);
			String string = statement.getString();
			if(string.equals(LANG.RETURN_STATEMENT) || string.equals(LANG.RETURN_NULL) || string.equals(LANG.RETURN_TRUE) ||
					string.equals(LANG.RETURN_FALSE) || string.equals(LANG.RETURN_THIS)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public List<String> stringRepresentation() {
		List<String> stringRepresentation = new ArrayList<String>();
		stringRepresentation.add(this.toStringForStringRepresentation());
		for(AbstractStatement statement : statementList) {
			stringRepresentation.addAll(statement.stringRepresentation());
		}
		if(tailExpression != null) {
			stringRepresentation.add(tailExpression.getString());
		}
		if(getLocationInfo().getCodeElementType().isBlockWithBraces()) {
			stringRepresentation.add(LANG.CLOSE_BLOCK);
		}
		return stringRepresentation;
	}

	public List<String> bodyStringRepresentation() {
		List<String> stringRepresentation = new ArrayList<String>();
		for(AbstractStatement statement : statementList) {
			stringRepresentation.addAll(statement.stringRepresentation());
		}
		if(tailExpression != null) {
			stringRepresentation.add(tailExpression.getString());
		}
		if(getLocationInfo().getCodeElementType().isBlockWithBraces()) {
			stringRepresentation.add(LANG.CLOSE_BLOCK);
		}
		return stringRepresentation;
	}

	public String getSignature() {
		String statementType = getCodeElementName() != null ? getCodeElementName() : toString();
		CompositeStatementObject parent = getParent();
		if (parent == null) {
			if(owner.isPresent() && owner.get() instanceof LambdaExpressionObject) {
				LambdaExpressionObject lambda = (LambdaExpressionObject)owner.get();
				return lambda.getString();
			}
			return statementType;
		}
		List<AbstractStatement> sameTypeSibling = parent.getStatements().stream().filter(st -> statementType.equals(codeElementName(st))).collect(Collectors.toList());
		int typeIndex = 1;
		for (AbstractStatement abstractStatement : sameTypeSibling) {
			if (abstractStatement.getIndex() == getIndex()) {
				break;
			}
			typeIndex++;
		}
		return String.format("%s:%s%d", parent.getSignature(), statementType, typeIndex);
	}
}
