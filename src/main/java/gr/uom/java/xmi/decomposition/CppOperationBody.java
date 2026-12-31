package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.cdt.core.dom.ast.IASTFileLocation;
import org.eclipse.cdt.core.dom.ast.IASTFunctionDefinition;
import org.eclipse.cdt.core.dom.ast.IASTMacroExpansionLocation;
import org.eclipse.cdt.core.dom.ast.IASTNodeLocation;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorFunctionStyleMacroDefinition;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorMacroExpansion;
import org.eclipse.cdt.core.dom.ast.IASTTranslationUnit;
import org.eclipse.cdt.core.dom.ast.gnu.cpp.GPPLanguage;
import org.eclipse.cdt.core.parser.DefaultLogService;
import org.eclipse.cdt.core.parser.FileContent;
import org.eclipse.cdt.core.parser.IncludeFileContentProvider;
import org.eclipse.cdt.core.parser.ScannerInfo;
import org.eclipse.cdt.internal.core.index.EmptyCIndex;
import gr.uom.java.xmi.CppLanguage;
import org.eclipse.cdt.core.dom.ast.IASTBreakStatement;
import org.eclipse.cdt.core.dom.ast.IASTCaseStatement;
import org.eclipse.cdt.core.dom.ast.IASTCompositeTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTCompoundStatement;
import org.eclipse.cdt.core.dom.ast.IASTContinueStatement;
import org.eclipse.cdt.core.dom.ast.IASTDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTDeclarationStatement;
import org.eclipse.cdt.core.dom.ast.IASTDefaultStatement;
import org.eclipse.cdt.core.dom.ast.IASTDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTDoStatement;
import org.eclipse.cdt.core.dom.ast.IASTExpressionStatement;
import org.eclipse.cdt.core.dom.ast.IASTForStatement;
import org.eclipse.cdt.core.dom.ast.IASTGotoStatement;
import org.eclipse.cdt.core.dom.ast.IASTIfStatement;
import org.eclipse.cdt.core.dom.ast.IASTLabelStatement;
import org.eclipse.cdt.core.dom.ast.IASTName;
import org.eclipse.cdt.core.dom.ast.IASTNullStatement;
import org.eclipse.cdt.core.dom.ast.IASTProblemStatement;
import org.eclipse.cdt.core.dom.ast.IASTReturnStatement;
import org.eclipse.cdt.core.dom.ast.IASTSimpleDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTStatement;
import org.eclipse.cdt.core.dom.ast.IASTSwitchStatement;
import org.eclipse.cdt.core.dom.ast.IASTWhileStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTArrayDeclarator;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTCatchHandler;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTEnumerationSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTForStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTIfStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTRangeBasedForStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTStructuredBindingDeclaration;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTSwitchStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTryBlockStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTUsingDeclaration;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTWhileStatement;
import org.eclipse.cdt.core.dom.ast.gnu.IGNUASTGotoStatement;

import gr.uom.java.xmi.CppMacroArguments;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;

public class CppOperationBody extends OperationBody {

	private List<IASTSimpleDeclaration> nestedSimpleDeclarations = new ArrayList<IASTSimpleDeclaration>();
	
	public CppOperationBody(String sourceFolder, String filePath, IASTCompoundStatement methodBody, VariableDeclarationContainer container, List<UMLAttribute> attributes, String fileContent) {
		this.compositeStatement = new CompositeStatementObject(sourceFolder, filePath, methodBody, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		this.comments = container.getComments();
		this.container = container;
		this.bodyHashCode = methodBody.getRawSignature().hashCode();
		this.activeVariableDeclarations = new HashMap<String, Set<VariableDeclaration>>();
		for(UMLAttribute attribute : attributes) {
			addInActiveVariableDeclarations(attribute.getVariableDeclaration());
		}
		addAllInActiveVariableDeclarations(container != null ? container.getParameterDeclarationList() : Collections.emptyList());
		if(container.isDeclaredInAnonymousClass()) {
			UMLAnonymousClass anonymousClassContainer = container.getAnonymousClassContainer().get();
			for(VariableDeclarationContainer parentContainer : anonymousClassContainer.getParentContainers()) {
				for(VariableDeclaration parameterDeclaration : parentContainer.getParameterDeclarationList()) {
					if(parameterDeclaration.isFinal()) {
						addInActiveVariableDeclarations(parameterDeclaration);
					}
				}
			}
		}
		for(IASTStatement statement : blockStatements(methodBody, fileContent)) {
			processStatement(sourceFolder, filePath, compositeStatement, statement, fileContent);
		}
		for(AbstractCall invocation : getAllOperationInvocations()) {
			if(invocation.isAssertion()) {
				containsAssertion = true;
				break;
			}
		}
		//kept for the catch handlers, trailing return type and constructor initializers, see releaseActiveVariableDeclarations()
	}

	public CppOperationBody(String sourceFolder, String filePath, IASTCompoundStatement methodBody, VariableDeclarationContainer container, Map<String,Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.compositeStatement = new CompositeStatementObject(sourceFolder, filePath, methodBody, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		this.comments = container.getComments();
		this.container = container;
		this.bodyHashCode = methodBody.getRawSignature().hashCode();
		this.activeVariableDeclarations = new HashMap<>(activeVariableDeclarations);
		//a lambda parameter shadows the enclosing variable with the same name, i.e., [](common_params & params) {...} in an operation with parameter params,
		//and its own set keeps the parameter out of the enclosing scope
		if(container != null) {
			for(VariableDeclaration parameter : container.getParameterDeclarationList()) {
				this.activeVariableDeclarations.remove(parameter.getVariableName());
			}
		}
		addAllInActiveVariableDeclarations(container != null ? container.getParameterDeclarationList() : Collections.emptyList());
		if(container.isDeclaredInAnonymousClass()) {
			UMLAnonymousClass anonymousClassContainer = container.getAnonymousClassContainer().get();
			for(VariableDeclarationContainer parentContainer : anonymousClassContainer.getParentContainers()) {
				for(VariableDeclaration parameterDeclaration : parentContainer.getParameterDeclarationList()) {
					if(parameterDeclaration.isFinal()) {
						addInActiveVariableDeclarations(parameterDeclaration);
					}
				}
			}
		}
		for(IASTStatement statement : blockStatements(methodBody, fileContent)) {
			processStatement(sourceFolder, filePath, compositeStatement, statement, fileContent);
		}
		for(AbstractCall invocation : getAllOperationInvocations()) {
			if(invocation.isAssertion()) {
				containsAssertion = true;
				break;
			}
		}
		this.activeVariableDeclarations = null;
	}

	public void releaseActiveVariableDeclarations() {
		this.activeVariableDeclarations = null;
	}

	public List<IASTSimpleDeclaration> getNestedSimpleDeclarations() {
		return nestedSimpleDeclarations;
	}

	private void processStatement(String sourceFolder, String filePath, CompositeStatementObject parent, IASTStatement statement, String fileContent) {
		assignComments(parent);
		//the clause of a statement that is the expansion of a function-like macro defined in the file, followed by a semicolon, is the call,
		//i.e., FLUSH_BLOCK(s, 0); in if (bflush) FLUSH_BLOCK(s, 0); expanded to a block, whose semicolon CDT parses as an empty statement after the if statement
		int semicolonEnd = clauseSemicolonEnd(statement, statement, fileContent);
		if(semicolonEnd >= 0) {
			IASTFileLocation expansion = fileMacroExpansion(statement);
			IASTStatement call = macroCall(fileContent, expansion.getNodeOffset(), semicolonEnd, null);
			if(call != null) {
				statement = call;
			}
		}
		//https://help.eclipse.org/latest/index.jsp?topic=%2Forg.eclipse.cdt.doc.isv%2Freference%2Fapi%2Forg%2Feclipse%2Fcdt%2Fcore%2Fdom%2Fast%2FIASTStatement.html
		if(statement instanceof IASTCompoundStatement compoundStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, compoundStatement, parent.getDepth()+1, CodeElementType.BLOCK, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			for(IASTStatement blockStatement : blockStatements(compoundStatement, fileContent)) {
				processStatement(sourceFolder, filePath, child, blockStatement, fileContent);
			}
		}
		else if(statement instanceof IASTBreakStatement breakStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, breakStatement, parent.getDepth()+1, CodeElementType.BREAK_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof IASTCaseStatement caseStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, caseStatement, parent.getDepth()+1, CodeElementType.SWITCH_CASE, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof IASTContinueStatement continueStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, continueStatement, parent.getDepth()+1, CodeElementType.CONTINUE_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof IASTDeclarationStatement declarationStatement) {
			if(declarationStatement.getDeclaration() instanceof ICPPASTUsingDeclaration cppUsingDeclaration) {
				IASTName name = cppUsingDeclaration.getName();
				String importName = name.toString().replace("::", ".");
				LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, cppUsingDeclaration, CodeElementType.IMPORT_DECLARATION, fileContent);
				UMLImport umlImport = new UMLImport(importName, false, false, locationInfo);
				if(container instanceof UMLOperation op) {
					op.addNestedImport(umlImport);
				}
			}
			else if(declarationStatement.getDeclaration() instanceof IASTSimpleDeclaration simpleDeclaration &&
					(simpleDeclaration.getDeclSpecifier() instanceof IASTCompositeTypeSpecifier || simpleDeclaration.getDeclSpecifier() instanceof ICPPASTEnumerationSpecifier) &&
					!(simpleDeclaration.getDeclarators().length > 0 && simpleDeclaration.getDeclarators()[0] instanceof ICPPASTArrayDeclarator)) {
				nestedSimpleDeclarations.add(simpleDeclaration);
			}
			else {
				StatementObject child = new StatementObject(sourceFolder, filePath, declarationStatement, parent.getDepth()+1, CodeElementType.VARIABLE_DECLARATION_STATEMENT, container, activeVariableDeclarations, fileContent);
				parent.addStatement(child);
				addStatementInVariableScopes(child);
				// TODO: handle non-simple C++ local declarations such as structured bindings.
				addAllInActiveVariableDeclarations(child.getVariableDeclarations());
			}
		}
		else if(statement instanceof IASTDefaultStatement defaultStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, defaultStatement, parent.getDepth()+1, CodeElementType.SWITCH_CASE, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof IASTDoStatement doStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, doStatement, parent.getDepth()+1, CodeElementType.DO_STATEMENT, fileContent);
			parent.addStatement(child);
			if(doStatement.getCondition() != null) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, doStatement.getCondition(), CodeElementType.DO_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
				child.addExpression(abstractExpression);
			}
			addStatementInVariableScopes(child);
			if(doStatement.getBody() != null) {
				processStatement(sourceFolder, filePath, child, doStatement.getBody(), fileContent);
			}
		}
		else if(statement instanceof IASTExpressionStatement expressionStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, expressionStatement, parent.getDepth()+1, CodeElementType.EXPRESSION_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof IASTForStatement forStatement) {
			// IASTForStatement models a generic for loop; ICPPASTForStatement adds C++ condition declarations.
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, forStatement, parent.getDepth()+1, CodeElementType.FOR_STATEMENT, fileContent);
			extendToClauseSemicolon(child, forStatement, fileContent);
			parent.addStatement(child);
			if(forStatement.getInitializerStatement() != null) {
				processStatement(sourceFolder, filePath, child, forStatement.getInitializerStatement(), fileContent);
			}
			if(forStatement instanceof ICPPASTForStatement cppForStatement) {
				if(cppForStatement.getConditionDeclaration() != null) {
					addDeclarationExpression(sourceFolder, filePath, child, cppForStatement.getConditionDeclaration(), CodeElementType.FOR_STATEMENT_CONDITION, fileContent);
				}
			}
			if(forStatement.getConditionExpression() != null) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, forStatement.getConditionExpression(), CodeElementType.FOR_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
				child.addExpression(abstractExpression);
			}
			if(forStatement.getIterationExpression() != null) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, forStatement.getIterationExpression(), CodeElementType.FOR_STATEMENT_UPDATER, container, activeVariableDeclarations, fileContent);
				child.addExpression(abstractExpression);
			}
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			if(forStatement.getBody() != null) {
				processStatement(sourceFolder, filePath, child, forStatement.getBody(), fileContent);
			}
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof IASTGotoStatement gotoStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, gotoStatement, parent.getDepth()+1, CodeElementType.GOTO_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof IASTIfStatement ifStatement) {
			// IASTIfStatement has a condition expression; ICPPASTIfStatement also supports C++ init-statements, condition declarations, constexpr, and scope.
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, ifStatement, parent.getDepth()+1, CodeElementType.IF_STATEMENT, fileContent);
			extendToClauseSemicolon(child, ifStatement, fileContent);
			parent.addStatement(child);
			if(ifStatement instanceof ICPPASTIfStatement cppIfStatement) {
				if(cppIfStatement.getInitializerStatement() != null) {
					processStatement(sourceFolder, filePath, child, cppIfStatement.getInitializerStatement(), fileContent);
				}
				if(cppIfStatement.getConditionDeclaration() != null) {
					addDeclarationExpression(sourceFolder, filePath, child, cppIfStatement.getConditionDeclaration(), CodeElementType.IF_STATEMENT_CONDITION, fileContent);
				}
			}
			if(ifStatement.getConditionExpression() != null) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, ifStatement.getConditionExpression(), CodeElementType.IF_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
				child.addExpression(abstractExpression);
			}
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			if(ifStatement.getThenClause() != null) {
				processStatement(sourceFolder, filePath, child, ifStatement.getThenClause(), fileContent);
			}
			if(ifStatement.getElseClause() != null) {
				processStatement(sourceFolder, filePath, child, ifStatement.getElseClause(), fileContent);
			}
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof IASTLabelStatement labelStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, labelStatement, parent.getDepth()+1, CodeElementType.LABELED_STATEMENT, fileContent);
			extendToClauseSemicolon(child, labelStatement, fileContent);
			child.setLabel(labelStatement.getName().toString());
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			if(labelStatement.getNestedStatement() != null) {
				processStatement(sourceFolder, filePath, child, labelStatement.getNestedStatement(), fileContent);
			}
		}
		else if(statement instanceof IASTNullStatement nullStatement) {
			IASTStatement call = emptyMacroCall(nullStatement, fileContent);
			if(call != null) {
				processStatement(sourceFolder, filePath, parent, call, fileContent);
			}
			else {
				StatementObject child = new StatementObject(sourceFolder, filePath, nullStatement, parent.getDepth()+1, CodeElementType.EMPTY_STATEMENT, container, activeVariableDeclarations, fileContent);
				parent.addStatement(child);
				addStatementInVariableScopes(child);
			}
		}
		else if(statement instanceof IASTProblemStatement problemStatement) {
			//CDT splits a statement into problems at an argument it cannot parse, i.e., ASSIGN_OR_RETURN(auto x, f({{a, b}}, c));
			List<AbstractStatement> siblings = parent.getStatements();
			//a problem at code of the previous statement, which CDT reports again, i.e., the ) of for_each_possible_cpu(cpu) followed by the statement it repeats,
			//which CDT parses as a declaration without its semicolon, like the tree that has no node for it
			if(!siblings.isEmpty() && problemStatement.getFileLocation() != null) {
				LocationInfo previous = siblings.get(siblings.size() - 1).getLocationInfo();
				int start = problemStatement.getFileLocation().getNodeOffset();
				int end = start + problemStatement.getFileLocation().getNodeLength();
				if(start >= previous.getStartOffset() && end <= previous.getEndOffset()) {
					return;
				}
			}
			if(!siblings.isEmpty() && siblings.get(siblings.size() - 1) instanceof StatementObject previous &&
					previous.getLocationInfo().getCodeElementType().equals(CodeElementType.PROBLEM_STATEMENT) &&
					CppVisitor.unbalancedParentheses(fileContent.substring(previous.getLocationInfo().getStartOffset(), previous.getLocationInfo().getEndOffset()))) {
				previous.extendTo(problemStatement, fileContent);
				return;
			}
			StatementObject child = new StatementObject(sourceFolder, filePath, problemStatement, parent.getDepth()+1, CodeElementType.PROBLEM_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			//the declaration in the first argument of the call of a macro, i.e., auto x in ASSIGN_OR_RETURN(auto x, f(a));, declaring x for the next statements
			IASTDeclarationStatement declaration = CppMacroArguments.declaration(problemStatement);
			if(declaration != null) {
				CppVisitor visitor = new CppVisitor(sourceFolder, filePath, container, activeVariableDeclarations, fileContent);
				declaration.accept(visitor);
				for(VariableDeclaration variableDeclaration : visitor.getVariableDeclarations()) {
					child.addVariableDeclaration(variableDeclaration);
				}
				addAllInActiveVariableDeclarations(visitor.getVariableDeclarations());
			}
		}
		else if(statement instanceof IASTReturnStatement returnStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, returnStatement, parent.getDepth()+1, CodeElementType.RETURN_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof IASTSwitchStatement switchStatement) {
			// IASTSwitchStatement uses a controller expression; ICPPASTSwitchStatement also supports C++ init-statements, controller declarations, and scope.
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, switchStatement, parent.getDepth()+1, CodeElementType.SWITCH_STATEMENT, fileContent);
			parent.addStatement(child);
			if(switchStatement instanceof ICPPASTSwitchStatement cppSwitchStatement) {
				if(cppSwitchStatement.getInitializerStatement() != null) {
					processStatement(sourceFolder, filePath, child, cppSwitchStatement.getInitializerStatement(), fileContent);
				}
				if(cppSwitchStatement.getControllerDeclaration() != null) {
					addDeclarationExpression(sourceFolder, filePath, child, cppSwitchStatement.getControllerDeclaration(), CodeElementType.SWITCH_STATEMENT_CONDITION, fileContent);
				}
			}
			if(switchStatement.getControllerExpression() != null) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, switchStatement.getControllerExpression(), CodeElementType.SWITCH_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
				child.addExpression(abstractExpression);
			}
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			if(switchStatement.getBody() != null) {
				processStatement(sourceFolder, filePath, child, switchStatement.getBody(), fileContent);
			}
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof IASTWhileStatement whileStatement) {
			// IASTWhileStatement uses a condition expression; ICPPASTWhileStatement also supports C++ condition declarations and scope.
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, whileStatement, parent.getDepth()+1, CodeElementType.WHILE_STATEMENT, fileContent);
			extendToClauseSemicolon(child, whileStatement, fileContent);
			parent.addStatement(child);
			if(whileStatement instanceof ICPPASTWhileStatement cppWhileStatement) {
				if(cppWhileStatement.getConditionDeclaration() != null) {
					addDeclarationExpression(sourceFolder, filePath, child, cppWhileStatement.getConditionDeclaration(), CodeElementType.WHILE_STATEMENT_CONDITION, fileContent);
				}
			}
			if(whileStatement.getCondition() != null) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, whileStatement.getCondition(), CodeElementType.WHILE_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
				child.addExpression(abstractExpression);
			}
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			if(whileStatement.getBody() != null) {
				processStatement(sourceFolder, filePath, child, whileStatement.getBody(), fileContent);
			}
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof ICPPASTRangeBasedForStatement rangeBasedForStatement) {
			CompositeStatementObject child = new CompositeStatementObject(sourceFolder, filePath, rangeBasedForStatement, parent.getDepth()+1, CodeElementType.ENHANCED_FOR_STATEMENT, fileContent);
			extendToClauseSemicolon(child, rangeBasedForStatement, fileContent);
			parent.addStatement(child);
			addRangeBasedForDeclaration(sourceFolder, filePath, child, rangeBasedForStatement.getDeclaration(), fileContent);
			if(rangeBasedForStatement.getInitializerClause() != null) {
				AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, rangeBasedForStatement.getInitializerClause(), CodeElementType.ENHANCED_FOR_STATEMENT_EXPRESSION, container, activeVariableDeclarations, fileContent);
				child.addExpression(abstractExpression);
			}
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			if(rangeBasedForStatement.getBody() != null) {
				processStatement(sourceFolder, filePath, child, rangeBasedForStatement.getBody(), fileContent);
			}
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof ICPPASTTryBlockStatement tryBlockStatement) {
			TryStatementObject child = new TryStatementObject(sourceFolder, filePath, tryBlockStatement, parent.getDepth()+1, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			IASTStatement tryBody = tryBlockStatement.getTryBody();
			if(tryBody instanceof IASTCompoundStatement compoundStatement) {
				for(IASTStatement blockStatement : blockStatements(compoundStatement, fileContent)) {
					processStatement(sourceFolder, filePath, child, blockStatement, fileContent);
				}
			}
			removeAllFromActiveVariableDeclarations(variableDeclarations);
			for(ICPPASTCatchHandler catchHandler : tryBlockStatement.getCatchHandlers()) {
				CompositeStatementObject catchClauseStatementObject = new CompositeStatementObject(sourceFolder, filePath, catchHandler, parent.getDepth()+1, CodeElementType.CATCH_CLAUSE, fileContent);
				child.addCatchClause(catchClauseStatementObject);
				parent.addStatement(catchClauseStatementObject);
				catchClauseStatementObject.setTryContainer(child);
				addCatchHandlerDeclaration(sourceFolder, filePath, catchClauseStatementObject, catchHandler.getDeclaration(), fileContent);
				addStatementInVariableScopes(catchClauseStatementObject);
				List<VariableDeclaration> catchClauseVariableDeclarations = catchClauseStatementObject.getVariableDeclarations();
				addAllInActiveVariableDeclarations(catchClauseVariableDeclarations);
				IASTStatement catchBody = catchHandler.getCatchBody();
				if(catchBody instanceof IASTCompoundStatement compoundStatement) {
					for(IASTStatement blockStatement : blockStatements(compoundStatement, fileContent)) {
						processStatement(sourceFolder, filePath, catchClauseStatementObject, blockStatement, fileContent);
					}
				}
				removeAllFromActiveVariableDeclarations(catchClauseVariableDeclarations);
			}
		}
		else if(statement instanceof IGNUASTGotoStatement gnuGotoStatement) {
			StatementObject child = new StatementObject(sourceFolder, filePath, gnuGotoStatement, parent.getDepth()+1, CodeElementType.GOTO_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
	}
	// Normalizes the C++ range-for declaration into the same enhanced-for shape used by other languages:
	// loop variable declarations plus parameter-name expressions on the loop composite.
	private void addRangeBasedForDeclaration(String sourceFolder, String filePath, CompositeStatementObject child, IASTDeclaration declaration, String fileContent) {
		if(declaration instanceof ICPPASTStructuredBindingDeclaration) {
			AbstractExpression destructuringDeclaration = new AbstractExpression(sourceFolder, filePath, declaration, CodeElementType.ENHANCED_FOR_STATEMENT_DESTRUCTURING_DECLARATION, container, activeVariableDeclarations, fileContent);
			//the bound variables of the structured binding are the variable declarations of the destructuring declaration, i.e., config and executable in for (auto& [config, executable] : results)
			child.addExpression(destructuringDeclaration);
		}
		else if(declaration instanceof IASTSimpleDeclaration simpleDeclaration) {
			for(IASTDeclarator declarator : simpleDeclaration.getDeclarators()) {
				VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, declarator, simpleDeclaration.getDeclSpecifier(), container, activeVariableDeclarations, fileContent);
				child.addVariableDeclaration(variableDeclaration);
				IASTName name = declarator.getName();
				if(name != null) {
					AbstractExpression variableDeclarationName = new AbstractExpression(sourceFolder, filePath, name, CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME, container, activeVariableDeclarations, fileContent);
					child.addExpression(variableDeclarationName);
				}
			}
		}
	}

	// Take the C++ catch header declaration and attach it to the catch clause node.
	private void addCatchHandlerDeclaration(String sourceFolder, String filePath, CompositeStatementObject catchClause, IASTDeclaration declaration, String fileContent) {
		if(declaration instanceof IASTSimpleDeclaration simpleDeclaration) {
			for(IASTDeclarator declarator : simpleDeclaration.getDeclarators()) {
				IASTName name = declarator.getName();
				if(name != null && !name.toString().isEmpty()) {
					VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, declarator, simpleDeclaration.getDeclSpecifier(), container, activeVariableDeclarations, fileContent);
					catchClause.addVariableDeclaration(variableDeclaration);
					AbstractExpression variableDeclarationName = new AbstractExpression(sourceFolder, filePath, name, CodeElementType.CATCH_CLAUSE_EXCEPTION_NAME, container, activeVariableDeclarations, fileContent);
					catchClause.addExpression(variableDeclarationName);
				}
			}
		}
	}
	// Helper for turning a CDT declaration node into an AbstractExpression.
	private void addDeclarationExpression(String sourceFolder, String filePath, CompositeStatementObject child, IASTDeclaration declaration, CodeElementType codeElementType, String fileContent) {
		if(declaration != null) {
			AbstractExpression abstractExpression = new AbstractExpression(sourceFolder, filePath, declaration, codeElementType, container, activeVariableDeclarations, fileContent);
			child.addExpression(abstractExpression);
		}
	}

	public void addCatchHandlerToFunction(String sourceFolder, String filePath, ICPPASTCatchHandler catchHandler, String fileContent) {
		CompositeStatementObject catchClauseStatementObject = new CompositeStatementObject(sourceFolder, filePath, catchHandler, this.compositeStatement.getDepth()+1, CodeElementType.CATCH_CLAUSE, fileContent);
		//child.addCatchClause(catchClauseStatementObject);
		this.compositeStatement.addStatement(catchClauseStatementObject);
		catchClauseStatementObject.setTryContainer(null);
		addCatchHandlerDeclaration(sourceFolder, filePath, catchClauseStatementObject, catchHandler.getDeclaration(), fileContent);
		this.activeVariableDeclarations = new HashMap<String, Set<VariableDeclaration>>();
		addStatementInVariableScopes(catchClauseStatementObject);
		List<VariableDeclaration> catchClauseVariableDeclarations = catchClauseStatementObject.getVariableDeclarations();
		addAllInActiveVariableDeclarations(catchClauseVariableDeclarations);
		IASTStatement catchBody = catchHandler.getCatchBody();
		if(catchBody instanceof IASTCompoundStatement compoundStatement) {
			for(IASTStatement blockStatement : blockStatements(compoundStatement, fileContent)) {
				processStatement(sourceFolder, filePath, catchClauseStatementObject, blockStatement, fileContent);
			}
		}
		removeAllFromActiveVariableDeclarations(catchClauseVariableDeclarations);
	}

	private static final String[] MACRO_CALL_PREFIX_TOKENS = {"void", "__rm_macro_call__", "(){"};

	//the tokens written before the limit in the code, each within a line and followed by a space, so that the line numbers of the code are kept,
	//i.e., the first line of the file may be shorter than the tokens
	private static boolean writeTokens(char[] code, List<String> tokens, int limit) {
		int position = 0;
		for(String token : tokens) {
			int end = position + token.length();
			for(int k = position; k <= end && k < limit; k++) {
				if(code[k] == '\n' || code[k] == '\r') {
					position = k + 1;
					end = position + token.length();
				}
			}
			if(end >= limit) {
				return false;
			}
			token.getChars(0, token.length(), code, position);
			position = end + 1;
		}
		return true;
	}

	//the statements of the block, where the statements of an expansion of a function-like macro defined in the file, which are not a single expression statement,
	//and the semicolon after the call are the call, i.e., GET_ACTION_STRING(zoomLevel, "zoom_level"); expanded to declarations, calls and an if statement,
	//which all have the range of the call, like the statement of the AST diff tree
	private static List<IASTStatement> blockStatements(IASTCompoundStatement block, String fileContent) {
		IASTStatement[] statements = block.getStatements();
		List<IASTStatement> result = new ArrayList<>();
		for(int i = 0; i < statements.length; i++) {
			IASTStatement loopMacroCall = loopMacroCall(statements, i, fileContent);
			if(loopMacroCall != null) {
				result.add(loopMacroCall);
				continue;
			}
			IASTFileLocation expansion = fileMacroExpansion(statements[i]);
			if(expansion == null) {
				result.add(statements[i]);
				//the semicolon after the call that ends the statement, which is part of the call, i.e., the ; of if (bflush) FLUSH_BLOCK(s, 0);
				int semicolonEnd = clauseSemicolonEnd(statements[i], lastClause(statements[i]), fileContent);
				if(semicolonEnd >= 0 && i + 1 < statements.length && statements[i + 1] instanceof IASTNullStatement && statements[i + 1].getFileLocation() != null &&
						statements[i + 1].getFileLocation().getNodeOffset() + statements[i + 1].getFileLocation().getNodeLength() == semicolonEnd) {
					i++;
				}
				continue;
			}
			int j = i + 1;
			while(j < statements.length && expansion.equals(fileMacroExpansion(statements[j]))) {
				j++;
			}
			int start = expansion.getNodeOffset();
			int end = start + expansion.getNodeLength();
			int next = j;
			if(next < statements.length && statements[next] instanceof IASTNullStatement && statements[next].getFileLocation() != null &&
					statements[next].getFileLocation().getNodeOffset() >= end && fileContent.substring(end, statements[next].getFileLocation().getNodeOffset()).isBlank()) {
				end = statements[next].getFileLocation().getNodeOffset() + statements[next].getFileLocation().getNodeLength();
				next++;
			}
			//an expression statement expanded from a call, unless the call's semicolon follows the expansion ending with its own semicolon,
			//i.e., IOTRACE(("PGIN %p\n", pPager)); with IOTRACE(...) defined as IOTRACE(__VA_ARGS__); for its calls without semicolon
			if(j == i + 1 && statements[i] instanceof IASTExpressionStatement && next == j) {
				result.add(statements[i]);
				continue;
			}
			IASTStatement call = macroCall(fileContent, start, end, null);
			//a call without semicolon, whose macro ends with the semicolon of its last statement, i.e., TFLITE_SHUFFLED_FC_ACCUM(0) expanded to 12 statements
			if(call == null && next == j && !fileContent.substring(start, end).stripTrailing().endsWith(";")) {
				call = macroCall(fileContent, start, end, null, true);
			}
			if(call != null) {
				result.add(call);
				i = next - 1;
			}
			else {
				for(int k = i; k < j; k++) {
					result.add(statements[k]);
				}
				i = j - 1;
			}
		}
		return result;
	}

	//the statement a statement ends with, i.e., the then clause of an if statement without else clause, or the body of a loop
	private static IASTStatement lastClause(IASTStatement statement) {
		IASTStatement last = statement;
		while(true) {
			IASTStatement next = null;
			if(last instanceof IASTIfStatement ifStatement) {
				next = ifStatement.getElseClause() != null ? ifStatement.getElseClause() : ifStatement.getThenClause();
			}
			else if(last instanceof IASTWhileStatement whileStatement) {
				next = whileStatement.getBody();
			}
			else if(last instanceof IASTForStatement forStatement) {
				next = forStatement.getBody();
			}
			else if(last instanceof ICPPASTRangeBasedForStatement rangeBasedForStatement) {
				next = rangeBasedForStatement.getBody();
			}
			else if(last instanceof IASTLabelStatement labelStatement) {
				next = labelStatement.getNestedStatement();
			}
			if(next == null) {
				return last;
			}
			last = next;
		}
	}

	//the end of the semicolon after the statement, when the clause it ends with is the expansion of a function-like macro defined in the file other than an expression statement,
	//whose semicolon CDT parses as an empty statement after the statement, i.e., FLUSH_BLOCK(s, 0); expanded to a block in if (bflush) FLUSH_BLOCK(s, 0);
	private static int clauseSemicolonEnd(IASTStatement statement, IASTStatement clause, String fileContent) {
		if(clause == null || clause instanceof IASTExpressionStatement || statement.getFileLocation() == null) {
			return -1;
		}
		IASTFileLocation expansion = fileMacroExpansion(clause);
		if(expansion == null) {
			return -1;
		}
		int end = expansion.getNodeOffset() + expansion.getNodeLength();
		if(statement.getFileLocation().getNodeOffset() + statement.getFileLocation().getNodeLength() != end) {
			return -1;
		}
		int k = end;
		while(k < fileContent.length() && Character.isWhitespace(fileContent.charAt(k))) {
			k++;
		}
		return k < fileContent.length() && fileContent.charAt(k) == ';' ? k + 1 : -1;
	}

	private static void extendToClauseSemicolon(CompositeStatementObject composite, IASTStatement statement, String fileContent) {
		int semicolonEnd = clauseSemicolonEnd(statement, lastClause(statement), fileContent);
		if(semicolonEnd >= 0) {
			composite.extendTo(semicolonEnd, fileContent);
		}
	}

	//the range of the expansion of a function-like macro defined in the file that the statement comes from
	private static IASTFileLocation fileMacroExpansion(IASTStatement statement) {
		IASTNodeLocation[] locations = statement.getNodeLocations();
		if(locations.length == 1 && locations[0] instanceof IASTMacroExpansionLocation location &&
				location.getExpansion().getMacroDefinition() instanceof IASTPreprocessorFunctionStyleMacroDefinition definition &&
				definition.isPartOfTranslationUnitFile() && statement.getFileLocation() != null) {
			IASTFileLocation fileLocation = location.getExpansion().getFileLocation();
			return fileLocation != null && fileLocation.getNodeOffset() == statement.getFileLocation().getNodeOffset() ? fileLocation : null;
		}
		return null;
	}

	//the call to a function-like macro defined in the file and expanded to nothing, which leaves only its semicolon as an empty statement,
	//i.e., mm_free_pgd(mm); with #define mm_free_pgd(mm) in the #else branch of #ifdef CONFIG_MMU, like the statement of the AST diff tree
	private static IASTStatement emptyMacroCall(IASTNullStatement statement, String fileContent) {
		IASTFileLocation location = statement.getFileLocation();
		IASTTranslationUnit translationUnit = statement.getTranslationUnit();
		if(location == null || translationUnit == null) {
			return null;
		}
		int semicolon = location.getNodeOffset();
		for(IASTPreprocessorMacroExpansion expansion : translationUnit.getMacroExpansions()) {
			IASTFileLocation expansionLocation = expansion.getFileLocation();
			if(expansionLocation == null || !expansion.isPartOfTranslationUnitFile()) {
				continue;
			}
			int end = expansionLocation.getNodeOffset() + expansionLocation.getNodeLength();
			if(end <= semicolon && fileContent.substring(end, semicolon).isBlank() &&
					expansion.getMacroDefinition() instanceof IASTPreprocessorFunctionStyleMacroDefinition definition &&
					definition.isPartOfTranslationUnitFile() && definition.getExpansion().isBlank()) {
				//the macro name is declared as a function, otherwise mm_free_pgd(mm); is parsed as the declaration of mm with type mm_free_pgd
				return macroCall(fileContent, expansionLocation.getNodeOffset(), semicolon + location.getNodeLength(), expansion.getMacroReference().toString());
			}
		}
		return null;
	}

	//the call of a macro used as a loop header without braces, i.e., for_each_possible_cpu(cpu) followed by the statement it repeats (CppVisitor.loopMacroHeader)
	private static IASTStatement loopMacroCall(IASTStatement[] statements, int i, String fileContent) {
		if(i + 2 >= statements.length || !CppVisitor.loopMacroHeader(statements[i], statements[i + 1], fileContent)) {
			return null;
		}
		IASTFileLocation location = statements[i].getFileLocation();
		return macroCall(fileContent, location.getNodeOffset(), location.getNodeOffset() + location.getNodeLength(), null, true);
	}

	private static IASTStatement macroCall(String fileContent, int start, int end, String functionName) {
		return macroCall(fileContent, start, end, functionName, false);
	}

	//the call statement between the offsets parsed without the macro, in a copy of the file with only the call, so that its offsets are the offsets in the file;
	//a call before a block, i.e., a loop header, is parsed followed by an empty block, which makes CDT parse it as a call without semicolon
	private static IASTStatement macroCall(String fileContent, int start, int end, String functionName, boolean beforeBlock) {
		if(end + (beforeBlock ? 2 : 0) >= fileContent.length()) {
			return null;
		}
		char[] code = new char[fileContent.length()];
		for(int k = 0; k < code.length; k++) {
			char c = fileContent.charAt(k);
			code[k] = c == '\n' || c == '\r' ? c : ' ';
		}
		List<String> prefix = new ArrayList<>();
		if(functionName != null) {
			prefix.addAll(List.of("void", functionName, "(...);"));
		}
		prefix.addAll(List.of(MACRO_CALL_PREFIX_TOKENS));
		if(!writeTokens(code, prefix, start)) {
			return null;
		}
		fileContent.getChars(start, end, code, start);
		if(beforeBlock) {
			code[end] = '{';
			code[end + 1] = '}';
			code[end + 2] = '}';
		}
		else {
			code[end] = '}';
		}
		try {
			IASTTranslationUnit translationUnit = CppLanguage.getDefault().getASTTranslationUnit(FileContent.create("__rm_macro_call__.cpp", code), new ScannerInfo(),
					IncludeFileContentProvider.getEmptyFilesProvider(), EmptyCIndex.INSTANCE, GPPLanguage.OPTION_IS_SOURCE_UNIT, new DefaultLogService());
			IASTDeclaration[] declarations = translationUnit.getDeclarations();
			if(declarations.length == (functionName != null ? 2 : 1) && declarations[declarations.length - 1] instanceof IASTFunctionDefinition function && function.getBody() instanceof IASTCompoundStatement body &&
					(beforeBlock || body.getStatements().length == 1) && body.getStatements().length > 0 && body.getStatements()[0] instanceof IASTExpressionStatement call && call.getFileLocation() != null &&
					call.getFileLocation().getNodeOffset() == start && call.getFileLocation().getNodeOffset() + call.getFileLocation().getNodeLength() == end) {
				return call;
			}
		}
		catch(Exception e) {
			return null;
		}
		return null;
	}

}
