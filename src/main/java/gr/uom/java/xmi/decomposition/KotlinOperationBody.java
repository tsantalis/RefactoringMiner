package gr.uom.java.xmi.decomposition;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.com.intellij.psi.util.PsiTreeUtil;
import org.jetbrains.kotlin.lexer.KtTokens;
import org.jetbrains.kotlin.psi.KtAnnotatedExpression;
import org.jetbrains.kotlin.psi.KtBinaryExpression;
import org.jetbrains.kotlin.psi.KtBlockExpression;
import org.jetbrains.kotlin.psi.KtBreakExpression;
import org.jetbrains.kotlin.psi.KtCallExpression;
import org.jetbrains.kotlin.psi.KtCatchClause;
import org.jetbrains.kotlin.psi.KtContainerNode;
import org.jetbrains.kotlin.psi.KtContinueExpression;
import org.jetbrains.kotlin.psi.KtDeclaration;
import org.jetbrains.kotlin.psi.KtDestructuringDeclaration;
import org.jetbrains.kotlin.psi.KtDestructuringDeclarationEntry;
import org.jetbrains.kotlin.psi.KtDoWhileExpression;
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression;
import org.jetbrains.kotlin.psi.KtExpression;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtFinallySection;
import org.jetbrains.kotlin.psi.KtForExpression;
import org.jetbrains.kotlin.psi.KtIfExpression;
import org.jetbrains.kotlin.psi.KtLabeledExpression;
import org.jetbrains.kotlin.psi.KtLambdaArgument;
import org.jetbrains.kotlin.psi.KtLoopExpression;
import org.jetbrains.kotlin.psi.KtNameReferenceExpression;
import org.jetbrains.kotlin.psi.KtParameter;
import org.jetbrains.kotlin.psi.KtParenthesizedExpression;
import org.jetbrains.kotlin.psi.KtProperty;
import org.jetbrains.kotlin.psi.KtReturnExpression;
import org.jetbrains.kotlin.psi.KtThrowExpression;
import org.jetbrains.kotlin.psi.KtTryExpression;
import org.jetbrains.kotlin.psi.KtValueArgument;
import org.jetbrains.kotlin.psi.KtVariableDeclaration;
import org.jetbrains.kotlin.psi.KtWhenCondition;
import org.jetbrains.kotlin.psi.KtWhenEntry;
import org.jetbrains.kotlin.psi.KtWhenExpression;
import org.jetbrains.kotlin.psi.KtWhileExpression;

import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;

public class KotlinOperationBody extends OperationBody {

	public KotlinOperationBody(KtFile ktFile, String sourceFolder, String filePath, KtBlockExpression methodBody, VariableDeclarationContainer container, List<UMLAttribute> attributes, String fileContent) {
		this.compositeStatement = new CompositeStatementObject(ktFile, sourceFolder, filePath, methodBody, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		this.comments = container.getComments();
		this.container = container;
		// TODO replace with stringify
		this.bodyHashCode = methodBody.getText().hashCode();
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
		List<KtExpression> statements = methodBody.getStatements();
		for(KtExpression statement : statements) {
			processStatement(ktFile, sourceFolder, filePath, compositeStatement, statement, fileContent);
		}
		for(AbstractCall invocation : getAllOperationInvocations()) {
			if(invocation.isAssertion()) {
				containsAssertion = true;
				break;
			}
		}
		this.activeVariableDeclarations = null;
	}

	// Use this constructor when the body of a Kotlin function is when expression
	public KotlinOperationBody(KtFile ktFile, String sourceFolder, String filePath, KtWhenExpression whenExpression, VariableDeclarationContainer container, List<UMLAttribute> attributes, String fileContent) {
		this.comments = container.getComments();
		this.container = container;
		// TODO replace with stringify
		this.bodyHashCode = whenExpression.getText().hashCode();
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
		//the when needs a parent block to be mapped, as in a Java method body with a switch statement
		this.compositeStatement = new CompositeStatementObject(ktFile, sourceFolder, filePath, whenExpression, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		processWhenStatement(ktFile, sourceFolder, filePath, compositeStatement, fileContent, whenExpression);
		for(AbstractCall invocation : getAllOperationInvocations()) {
			if(invocation.isAssertion()) {
				containsAssertion = true;
				break;
			}
		}
		this.activeVariableDeclarations = null;
	}

	public KotlinOperationBody(KtFile ktFile, String sourceFolder, String filePath, KtIfExpression ifExpression, VariableDeclarationContainer container, List<UMLAttribute> attributes, String fileContent) {
		this.comments = container.getComments();
		this.container = container;
		// TODO replace with stringify
		this.bodyHashCode = ifExpression.getText().hashCode();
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
		//the if needs a parent block to be mapped, as in a Java method body with an if statement
		this.compositeStatement = new CompositeStatementObject(ktFile, sourceFolder, filePath, ifExpression, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		processIfStatement(ktFile, sourceFolder, filePath, compositeStatement, fileContent, ifExpression);
		for(AbstractCall invocation : getAllOperationInvocations()) {
			if(invocation.isAssertion()) {
				containsAssertion = true;
				break;
			}
		}
		this.activeVariableDeclarations = null;
	}

	// Use this constructor when the body of a Kotlin function is try expression
	public KotlinOperationBody(KtFile ktFile, String sourceFolder, String filePath, KtTryExpression tryExpression, VariableDeclarationContainer container, List<UMLAttribute> attributes, String fileContent) {
		this.comments = container.getComments();
		this.container = container;
		// TODO replace with stringify
		this.bodyHashCode = tryExpression.getText().hashCode();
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
		//the try and catch clauses are siblings, so they need a parent block, as in a Java method body with a try statement
		this.compositeStatement = new CompositeStatementObject(ktFile, sourceFolder, filePath, tryExpression, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		processTryStatement(ktFile, sourceFolder, filePath, compositeStatement, fileContent, tryExpression);
		for(AbstractCall invocation : getAllOperationInvocations()) {
			if(invocation.isAssertion()) {
				containsAssertion = true;
				break;
			}
		}
		this.activeVariableDeclarations = null;
	}

	public KotlinOperationBody(KtFile ktFile, String sourceFolder, String filePath, KtBlockExpression methodBody, VariableDeclarationContainer container, Map<String, Set<VariableDeclaration>> activeVariableDeclarations, String fileContent) {
		this.compositeStatement = new CompositeStatementObject(ktFile, sourceFolder, filePath, methodBody, 0, CodeElementType.BLOCK, fileContent);
		this.compositeStatement.setOwner(container);
		this.comments = container.getComments();
		this.container = container;
		// TODO replace with stringify
		this.bodyHashCode = methodBody.getText().hashCode();
		this.activeVariableDeclarations = new HashMap<>(activeVariableDeclarations);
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
		List<KtExpression> statements = methodBody.getStatements();
		for(KtExpression statement : statements) {
			processStatement(ktFile, sourceFolder, filePath, compositeStatement, statement, fileContent);
		}
		for(AbstractCall invocation : getAllOperationInvocations()) {
			if(invocation.isAssertion()) {
				containsAssertion = true;
				break;
			}
		}
		this.activeVariableDeclarations = null;
	}

	private void assignComments(CompositeStatementObject parent) {
		for(UMLComment comment : comments) {
			if(comment.getParent() != null && comment.getParent().equals(parent))
				continue;
			if(parent.getLocationInfo().subsumes(comment.getLocationInfo())) {
				if(comment.getParent() != null) {
					if(!parent.getLocationInfo().subsumes(comment.getParent().getLocationInfo())) {
						comment.setParent(parent);
					}
				}
				else {
					comment.setParent(parent);
				}
			}
		}
	}

	private void processStatement(KtFile ktFile, String sourceFolder, String filePath, CompositeStatementObject parent, KtExpression statement, String fileContent) {
		assignComments(parent);
		if(statement instanceof KtBlockExpression block) {
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, block, parent.getDepth()+1, CodeElementType.BLOCK, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			processBlockStatements(ktFile, sourceFolder, filePath, child, block, fileContent);
		}
		else if(statement instanceof KtIfExpression ifStatement) {
			processIfStatement(ktFile, sourceFolder, filePath, parent, fileContent, ifStatement);
		}
		else if(statement instanceof KtWhileExpression whileStatement) {
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, whileStatement, parent.getDepth()+1, CodeElementType.WHILE_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(ktFile, sourceFolder, filePath, whileStatement.getCondition(), CodeElementType.WHILE_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			processStatement(ktFile, sourceFolder, filePath, child, whileStatement.getBody(), fileContent);
		}
		else if(statement instanceof KtDoWhileExpression doStatement) {
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, doStatement, parent.getDepth()+1, CodeElementType.DO_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(ktFile, sourceFolder, filePath, doStatement.getCondition(), CodeElementType.DO_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			processStatement(ktFile, sourceFolder, filePath, child, doStatement.getBody(), fileContent);
		}
		else if(statement instanceof KtForExpression forStatement) {
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, forStatement, parent.getDepth()+1, CodeElementType.ENHANCED_FOR_STATEMENT, fileContent);
			parent.addStatement(child);
			KtParameter loopParameter = forStatement.getLoopParameter();
			KtDestructuringDeclaration destructuringDeclaration = forStatement.getDestructuringDeclaration();
			if (destructuringDeclaration != null) {
				AbstractExpression variableDeclarationName = new AbstractExpression(ktFile, sourceFolder, filePath, destructuringDeclaration, CodeElementType.ENHANCED_FOR_STATEMENT_DESTRUCTURING_DECLARATION, container, activeVariableDeclarations, fileContent);
				child.addExpression(variableDeclarationName);
				List<KtDestructuringDeclarationEntry> entries = destructuringDeclaration.getEntries();
				for (KtDestructuringDeclarationEntry entry : entries) {
					VariableDeclaration vd = new VariableDeclaration(ktFile, sourceFolder, filePath, entry, container, activeVariableDeclarations, fileContent, child.getLocationInfo());
					child.addVariableDeclaration(vd);
				}
			}
			else if (loopParameter != null) {
				VariableDeclaration vd = new VariableDeclaration(ktFile, sourceFolder, filePath, loopParameter, container, activeVariableDeclarations, fileContent, child.getLocationInfo());
				child.addVariableDeclaration(vd);
				AbstractExpression variableDeclarationName = new AbstractExpression(ktFile, sourceFolder, filePath, loopParameter, CodeElementType.ENHANCED_FOR_STATEMENT_PARAMETER_NAME, container, activeVariableDeclarations, fileContent);
				child.addExpression(variableDeclarationName);
				if(loopParameter.getDefaultValue() != null) {
					AbstractExpression variableDeclarationInitializer = new AbstractExpression(ktFile, sourceFolder, filePath, loopParameter.getDefaultValue(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent);
					child.addExpression(variableDeclarationInitializer);
				}
			}
			if (forStatement.getLoopRange() != null) {
				AbstractExpression abstractExpression = new AbstractExpression(ktFile, sourceFolder, filePath, forStatement.getLoopRange(), CodeElementType.ENHANCED_FOR_STATEMENT_EXPRESSION, container, activeVariableDeclarations, fileContent);
				child.addExpression(abstractExpression);
			}
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			processStatement(ktFile, sourceFolder, filePath, child, forStatement.getBody(), fileContent);
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else if(statement instanceof KtTryExpression tryStatement) {
			processTryStatement(ktFile, sourceFolder, filePath, parent, fileContent, tryStatement);
		}
		else if(statement instanceof KtWhenExpression whenStatement) {
			processWhenStatement(ktFile, sourceFolder, filePath, parent, fileContent, whenStatement);
		}
		else if(statement instanceof KtLabeledExpression labeledStatement) {
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, labeledStatement, parent.getDepth()+1, CodeElementType.LABELED_STATEMENT, fileContent);
			child.setLabel(labeledStatement.getLabelName());
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			if(labeledStatement.getBaseExpression() != null) {
				processStatement(ktFile, sourceFolder, filePath, child, labeledStatement.getBaseExpression(), fileContent);
			}
		}
		else if(statement instanceof KtReturnExpression returnStatement) {
			processValue(ktFile, sourceFolder, filePath, parent, fileContent, returnStatement.getReturnedExpression());
			StatementObject child = new StatementObject(ktFile, sourceFolder, filePath, returnStatement, parent.getDepth()+1, CodeElementType.RETURN_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof KtThrowExpression throwStatement) {
			StatementObject child = new StatementObject(ktFile, sourceFolder, filePath, throwStatement, parent.getDepth()+1, CodeElementType.THROW_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof KtBreakExpression breakStatement) {
			StatementObject child = new StatementObject(ktFile, sourceFolder, filePath, breakStatement, parent.getDepth()+1, CodeElementType.BREAK_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof KtContinueExpression continueStatement) {
			StatementObject child = new StatementObject(ktFile, sourceFolder, filePath, continueStatement, parent.getDepth()+1, CodeElementType.CONTINUE_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
		else if(statement instanceof KtVariableDeclaration variableDeclaration) {
			processValue(ktFile, sourceFolder, filePath, parent, fileContent, variableDeclaration.getInitializer());
			StatementObject child = new StatementObject(ktFile, sourceFolder, filePath, variableDeclaration, parent.getDepth()+1, CodeElementType.VARIABLE_DECLARATION_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			VariableDeclaration vd = variableDeclaration instanceof KtProperty ?
					new VariableDeclaration(ktFile, sourceFolder, filePath, (KtProperty)variableDeclaration, container, activeVariableDeclarations, fileContent, parent.getLocationInfo()) :
					new VariableDeclaration(ktFile, sourceFolder, filePath, (KtDestructuringDeclarationEntry)variableDeclaration, container, activeVariableDeclarations, fileContent, parent.getLocationInfo());
			child.addVariableDeclaration(vd);
			addStatementInVariableScopes(child);
			addAllInActiveVariableDeclarations(child.getVariableDeclarations());
		}
		else if(statement instanceof KtDestructuringDeclaration destructuringDeclaration) {
			processValue(ktFile, sourceFolder, filePath, parent, fileContent, destructuringDeclaration.getInitializer());
			StatementObject child = new StatementObject(ktFile, sourceFolder, filePath, destructuringDeclaration, parent.getDepth()+1, CodeElementType.VARIABLE_DECLARATION_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			for(KtDestructuringDeclarationEntry entry : destructuringDeclaration.getEntries()) {
				VariableDeclaration vd = new VariableDeclaration(ktFile, sourceFolder, filePath, entry, container, activeVariableDeclarations, fileContent, parent.getLocationInfo());
				child.addVariableDeclaration(vd);
			}
			addStatementInVariableScopes(child);
			addAllInActiveVariableDeclarations(child.getVariableDeclarations());
		}
		else if(statement instanceof KtCallExpression invocation && invocation.getCalleeExpression() instanceof KtNameReferenceExpression nameReference && nameReference.getReferencedName().equals("synchronized") && invocation.getValueArguments().size() == 2) {
			// synchronized(lock) {}
			// first argument is lock, second argument is a lambda
			// model as a composite synchronized statement
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, statement, parent.getDepth()+1, CodeElementType.SYNCHRONIZED_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(ktFile, sourceFolder, filePath, invocation.getValueArguments().get(0).getArgumentExpression(), CodeElementType.SYNCHRONIZED_STATEMENT_EXPRESSION, container, activeVariableDeclarations, fileContent);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			KtValueArgument lambdaArgument = invocation.getValueArguments().get(1);
			if(lambdaArgument instanceof KtLambdaArgument lambda) {
				processStatement(ktFile, sourceFolder, filePath, child, lambda.getLambdaExpression().getBodyExpression(), fileContent);
			}
		}
		else if(statement instanceof KtCallExpression invocation && invocation.getCalleeExpression() instanceof KtNameReferenceExpression nameReference && (nameReference.getReferencedName().equals("require") || nameReference.getReferencedName().equals("check") ||
				nameReference.getReferencedName().equals("requireNotNull") || nameReference.getReferencedName().equals("checkNotNull")) && invocation.getValueArguments().size() == 2) {
			// require/check/requireNotNull/checkNotNull(condition) {}
			// first argument is the condition, second argument is a lambda
			// model as a composite if statement
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, statement, parent.getDepth()+1, CodeElementType.IF_STATEMENT, fileContent);
			parent.addStatement(child);
			AbstractExpression abstractExpression = new AbstractExpression(ktFile, sourceFolder, filePath, invocation.getValueArguments().get(0).getArgumentExpression(), CodeElementType.IF_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
			child.addExpression(abstractExpression);
			addStatementInVariableScopes(child);
			KtValueArgument lambdaArgument = invocation.getValueArguments().get(1);
			if(lambdaArgument instanceof KtLambdaArgument lambda) {
				processStatement(ktFile, sourceFolder, filePath, child, lambda.getLambdaExpression().getBodyExpression(), fileContent);
			}
		}
		else if(statement instanceof KtCallExpression invocation && invocation.getCalleeExpression() instanceof KtNameReferenceExpression nameReference && nameReference.getReferencedName().equals("ignoreIoExceptions") && invocation.getValueArguments().size() == 1) {
			// ignoreIoExceptions {}
			// first argument is a lambda
			// model as a composite try statement
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, statement, parent.getDepth()+1, CodeElementType.TRY_STATEMENT, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
			KtValueArgument lambdaArgument = invocation.getValueArguments().get(0);
			if(lambdaArgument instanceof KtLambdaArgument lambda) {
				processStatement(ktFile, sourceFolder, filePath, child, lambda.getLambdaExpression().getBodyExpression(), fileContent);
			}
		}
		else if(statement instanceof KtDotQualifiedExpression qualifiedExpression && qualifiedExpression.getSelectorExpression() instanceof KtCallExpression invocation &&
				invocation.getCalleeExpression() instanceof KtNameReferenceExpression nameReference &&
				nameReference.getReferencedName().equals("use") && invocation.getValueArguments().size() == 1) {
			// resource.use {}
			// first argument is a lambda
			// model as a composite try statement
			CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, statement, parent.getDepth()+1, CodeElementType.TRY_STATEMENT, fileContent);
			parent.addStatement(child);
			// the receiver is the resource, as in the Java try-with-resources
			AbstractExpression resource = new AbstractExpression(ktFile, sourceFolder, filePath, qualifiedExpression.getReceiverExpression(), CodeElementType.TRY_STATEMENT_RESOURCE, container, activeVariableDeclarations, fileContent);
			child.addExpression(resource);
			KtValueArgument lambdaArgument = invocation.getValueArguments().get(0);
			// the lambda parameter is the resource variable, as in the Java try-with-resources
			if(lambdaArgument instanceof KtLambdaArgument lambda) {
				for(KtParameter parameter : lambda.getLambdaExpression().getValueParameters()) {
					if(parameter.getDestructuringDeclaration() != null) {
						for(KtDestructuringDeclarationEntry entry : parameter.getDestructuringDeclaration().getEntries()) {
							child.addVariableDeclaration(new VariableDeclaration(ktFile, sourceFolder, filePath, entry, container, activeVariableDeclarations, fileContent, child.getLocationInfo()));
						}
					}
					else {
						child.addVariableDeclaration(new VariableDeclaration(ktFile, sourceFolder, filePath, parameter, container, activeVariableDeclarations, fileContent, child.getLocationInfo()));
					}
				}
			}
			addStatementInVariableScopes(child);
			List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
			addAllInActiveVariableDeclarations(variableDeclarations);
			if(lambdaArgument instanceof KtLambdaArgument lambda) {
				processStatement(ktFile, sourceFolder, filePath, child, lambda.getLambdaExpression().getBodyExpression(), fileContent);
			}
			removeAllFromActiveVariableDeclarations(variableDeclarations);
		}
		else {
			//the value assigned to a variable, i.e., listener = try {...} catch (...) {...}, is processed like the initializer of a variable declaration
			if(statement instanceof KtBinaryExpression assignment && assignment.getOperationToken() == KtTokens.EQ) {
				processValue(ktFile, sourceFolder, filePath, parent, fileContent, assignment.getRight());
			}
			StatementObject child = new StatementObject(ktFile, sourceFolder, filePath, statement, parent.getDepth()+1, CodeElementType.EXPRESSION_STATEMENT, container, activeVariableDeclarations, fileContent);
			parent.addStatement(child);
			addStatementInVariableScopes(child);
		}
	}

	//the statements of a block, and its tail expression when the block is a branch of an if, when or try used as a value, as for a Rust block,
	//i.e., builder of titleView.text = when { position < count - 1 -> { val builder = ...; builder } } (leakcanary 50b3d175)
	private void processBlockStatements(KtFile ktFile, String sourceFolder, String filePath, CompositeStatementObject parent, KtBlockExpression block, String fileContent) {
		List<KtExpression> statements = block.getStatements();
		KtExpression tail = isBranchUsedAsValue(block) ? tail(statements) : null;
		for(KtExpression statement : statements) {
			if(statement != tail) {
				processStatement(ktFile, sourceFolder, filePath, parent, statement, fileContent);
			}
		}
		if(tail != null) {
			assignComments(parent);
			AbstractExpression tailExpression = new AbstractExpression(ktFile, sourceFolder, filePath, tail, CodeElementType.BLOCK_TAIL_EXPRESSION, container, activeVariableDeclarations, fileContent);
			parent.setTailExpression(tailExpression);
			addStatementInVariableScopes(tailExpression);
		}
	}

	//the last expression of a block, unless it is processed as a composite or another kind of statement
	private static KtExpression tail(List<KtExpression> statements) {
		if(statements.isEmpty()) {
			return null;
		}
		KtExpression last = statements.get(statements.size()-1);
		if(last instanceof KtIfExpression || last instanceof KtWhenExpression || last instanceof KtTryExpression || last instanceof KtBlockExpression || last instanceof KtLoopExpression ||
				last instanceof KtLabeledExpression || last instanceof KtReturnExpression || last instanceof KtThrowExpression || last instanceof KtBreakExpression || last instanceof KtContinueExpression ||
				last instanceof KtDeclaration || last instanceof KtDestructuringDeclaration || isProcessedAsComposite(last) ||
				(last instanceof KtBinaryExpression binary && KtTokens.ALL_ASSIGNMENTS.contains(binary.getOperationToken()))) {
			return null;
		}
		return last;
	}

	//synchronized(lock) {}, require(condition) {}, ignoreIoExceptions {}, and resource.use {}
	private static boolean isProcessedAsComposite(KtExpression expression) {
		KtExpression call = expression instanceof KtDotQualifiedExpression qualified ? qualified.getSelectorExpression() : expression;
		return call instanceof KtCallExpression invocation && invocation.getCalleeExpression() instanceof KtNameReferenceExpression name &&
				(expression instanceof KtDotQualifiedExpression ? name.getReferencedName().equals("use") :
				List.of("synchronized", "require", "check", "requireNotNull", "checkNotNull", "ignoreIoExceptions").contains(name.getReferencedName()));
	}

	//the block is a branch of an if with an else, a when, or a try with its value used by the code around it
	private static boolean isBranchUsedAsValue(KtBlockExpression block) {
		PsiElement parent = enclosing(block);
		if(parent instanceof KtWhenEntry entry) {
			return isUsedAsValue(entry.getParent());
		}
		if(parent instanceof KtCatchClause catchClause) {
			return isUsedAsValue(catchClause.getParent());
		}
		return (parent instanceof KtIfExpression || parent instanceof KtTryExpression) && isUsedAsValue(parent);
	}

	private static boolean isUsedAsValue(PsiElement expression) {
		if(expression instanceof KtIfExpression ifExpression && ifExpression.getElse() == null) {
			return false;
		}
		PsiElement parent = enclosing(expression);
		if(parent instanceof KtBlockExpression block) {
			//the last expression of a branch, whose value is the value of the branch
			List<KtExpression> statements = block.getStatements();
			return statements.get(statements.size()-1) == expression && isBranchUsedAsValue(block);
		}
		if(parent instanceof KtWhenEntry entry) {
			return isUsedAsValue(entry.getParent());
		}
		if(parent instanceof KtIfExpression ifExpression && !PsiTreeUtil.isAncestor(ifExpression.getCondition(), expression, false)) {
			return isUsedAsValue(ifExpression);
		}
		return !(parent instanceof KtLoopExpression) && !(parent instanceof KtLabeledExpression) && !(parent instanceof KtAnnotatedExpression);
	}

	//the parent of an expression, without the parentheses around it, and the nodes holding the condition and the branches of an if
	private static PsiElement enclosing(PsiElement expression) {
		PsiElement parent = expression.getParent();
		while(parent instanceof KtParenthesizedExpression || parent instanceof KtContainerNode) {
			parent = parent.getParent();
		}
		return parent;
	}

	//a when, if or try that is the value of a statement (returned, initializing a variable or a destructuring declaration, or assigned)
	//is a composite placed before the statement, i.e., return when (x) {...}, val (a, b) = if (c) p else q, listener = try {...} catch (...) {...}
	private void processValue(KtFile ktFile, String sourceFolder, String filePath, CompositeStatementObject parent, String fileContent, KtExpression value) {
		if(value instanceof KtWhenExpression whenStatement) {
			processWhenStatement(ktFile, sourceFolder, filePath, parent, fileContent, whenStatement);
		}
		else if(value instanceof KtIfExpression ifStatement) {
			processIfStatement(ktFile, sourceFolder, filePath, parent, fileContent, ifStatement);
		}
		else if(value instanceof KtTryExpression tryStatement) {
			processTryStatement(ktFile, sourceFolder, filePath, parent, fileContent, tryStatement);
		}
	}

	private TryStatementObject processTryStatement(KtFile ktFile, String sourceFolder, String filePath,
			CompositeStatementObject parent, String fileContent, KtTryExpression tryStatement) {
		int depth = parent != null ? parent.getDepth()+1 : 0;
		TryStatementObject child = new TryStatementObject(ktFile, sourceFolder, filePath, tryStatement, depth, fileContent);
		if (parent != null)
			parent.addStatement(child);
		addStatementInVariableScopes(child);
		List<VariableDeclaration> variableDeclarations = child.getVariableDeclarations();
		addAllInActiveVariableDeclarations(variableDeclarations);
		KtBlockExpression tryBlock = tryStatement.getTryBlock();
		processBlockStatements(ktFile, sourceFolder, filePath, child, tryBlock, fileContent);
		removeAllFromActiveVariableDeclarations(variableDeclarations);
		List<KtCatchClause> catchClauses = tryStatement.getCatchClauses();
		for(KtCatchClause catchClause : catchClauses) {
			KtExpression catchClauseBody = catchClause.getCatchBody();
			CompositeStatementObject catchClauseStatementObject = new CompositeStatementObject(ktFile, sourceFolder, filePath, catchClause, depth, CodeElementType.CATCH_CLAUSE, fileContent);
			child.addCatchClause(catchClauseStatementObject);
			if (parent != null)
				parent.addStatement(catchClauseStatementObject);
			catchClauseStatementObject.setTryContainer(child);
			KtParameter variableDeclaration = catchClause.getCatchParameter();
			VariableDeclaration vd = new VariableDeclaration(ktFile, sourceFolder, filePath, variableDeclaration, container, activeVariableDeclarations, fileContent, catchClauseStatementObject.getLocationInfo());
			catchClauseStatementObject.addVariableDeclaration(vd);
			AbstractExpression variableDeclarationName = new AbstractExpression(ktFile, sourceFolder, filePath, variableDeclaration, CodeElementType.CATCH_CLAUSE_EXCEPTION_NAME, container, activeVariableDeclarations, fileContent);
			catchClauseStatementObject.addExpression(variableDeclarationName);
			if(variableDeclaration.getDefaultValue() != null) {
				AbstractExpression variableDeclarationInitializer = new AbstractExpression(ktFile, sourceFolder, filePath, variableDeclaration.getDefaultValue(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, container, activeVariableDeclarations, fileContent);
				catchClauseStatementObject.addExpression(variableDeclarationInitializer);
			}
			addStatementInVariableScopes(catchClauseStatementObject);
			List<VariableDeclaration> catchClauseVariableDeclarations = catchClauseStatementObject.getVariableDeclarations();
			addAllInActiveVariableDeclarations(catchClauseVariableDeclarations);
			if(catchClauseBody instanceof KtBlockExpression catchBlock) {
				processBlockStatements(ktFile, sourceFolder, filePath, catchClauseStatementObject, catchBlock, fileContent);
			}
			removeAllFromActiveVariableDeclarations(catchClauseVariableDeclarations);
		}
		KtFinallySection finallyBlock = tryStatement.getFinallyBlock();
		if(finallyBlock != null) {
			CompositeStatementObject finallyClauseStatementObject = new CompositeStatementObject(ktFile, sourceFolder, filePath, finallyBlock, depth, CodeElementType.FINALLY_BLOCK, fileContent);
			child.setFinallyClause(finallyClauseStatementObject);
			if (parent != null)
				parent.addStatement(finallyClauseStatementObject);
			finallyClauseStatementObject.setTryContainer(child);
			addStatementInVariableScopes(finallyClauseStatementObject);
			KtBlockExpression finalExpression = finallyBlock.getFinalExpression();
			for(KtExpression blockStatement : finalExpression.getStatements()) {
				processStatement(ktFile, sourceFolder, filePath, finallyClauseStatementObject, blockStatement, fileContent);
			}
		}
		return child;
	}

	private CompositeStatementObject processIfStatement(KtFile ktFile, String sourceFolder, String filePath,
			CompositeStatementObject parent, String fileContent, KtIfExpression ifStatement) {
		int depth = parent != null ? parent.getDepth()+1 : 0;
		CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, ifStatement, depth, CodeElementType.IF_STATEMENT, fileContent);
		if (parent != null)
			parent.addStatement(child);
		AbstractExpression abstractExpression = new AbstractExpression(ktFile, sourceFolder, filePath, ifStatement.getCondition(), CodeElementType.IF_STATEMENT_CONDITION, container, activeVariableDeclarations, fileContent);
		child.addExpression(abstractExpression);
		addStatementInVariableScopes(child);
		processStatement(ktFile, sourceFolder, filePath, child, ifStatement.getThen(), fileContent);
		if(ifStatement.getElse() != null) {
			processStatement(ktFile, sourceFolder, filePath, child, ifStatement.getElse(), fileContent);
		}
		return child;
	}

	private CompositeStatementObject processWhenStatement(KtFile ktFile, String sourceFolder, String filePath,
			CompositeStatementObject parent, String fileContent, KtWhenExpression whenStatement) {
		int depth = parent != null ? parent.getDepth()+1 : 0;
		CompositeStatementObject child = new CompositeStatementObject(ktFile, sourceFolder, filePath, whenStatement, depth, CodeElementType.WHEN_STATEMENT, fileContent);
		if (parent != null)
			parent.addStatement(child);
		//the variable declared by the subject, i.e., when (val record = readRecord())
		if(whenStatement.getSubjectVariable() != null) {
			VariableDeclaration vd = new VariableDeclaration(ktFile, sourceFolder, filePath, whenStatement.getSubjectVariable(), container, activeVariableDeclarations, fileContent, child.getLocationInfo());
			child.addVariableDeclaration(vd);
		}
		KtExpression subjectExpression = whenStatement.getSubjectExpression();
		if(subjectExpression != null) {
			AbstractExpression expr = new AbstractExpression(ktFile, sourceFolder, filePath, subjectExpression, CodeElementType.WHEN_SUBJECT_EXPRESSION, container, activeVariableDeclarations, fileContent);
			child.addExpression(expr);
		}
		addStatementInVariableScopes(child);
		addAllInActiveVariableDeclarations(child.getVariableDeclarations());
		for(KtWhenEntry whenEntry : whenStatement.getEntries()) {
			CompositeStatementObject grandChild = new CompositeStatementObject(ktFile, sourceFolder, filePath, whenEntry, child.getDepth()+1, CodeElementType.WHEN_ENTRY, fileContent);
			KtWhenCondition[] whenConditions = whenEntry.getConditions();
			for(KtWhenCondition whenCondition : whenConditions) {
				AbstractExpression expr = new AbstractExpression(ktFile, sourceFolder, filePath, whenCondition, CodeElementType.WHEN_ENTRY_CONDITION, container, activeVariableDeclarations, fileContent);
				grandChild.addExpression(expr);
			}
			KtExpression expression = whenEntry.getExpression();
			if(expression != null) {
				if(expression instanceof KtBlockExpression bodyExpression) {
					processStatement(ktFile, sourceFolder, filePath, grandChild, bodyExpression, fileContent);
				}
				else {
					//a when nested as the expression of the entry, as in return when (...) {...}
					if(expression instanceof KtWhenExpression nestedWhen) {
						processWhenStatement(ktFile, sourceFolder, filePath, grandChild, fileContent, nestedWhen);
					}
					//an if without else as the expression of the entry is a statement, as in "sun.misc.Cleaner" -> if (computeRetainedSize) cleaners.add(record.id),
					//while an if with else can be the value of the entry, like a conditional expression
					else if(expression instanceof KtIfExpression nestedIf && nestedIf.getElse() == null) {
						processIfStatement(ktFile, sourceFolder, filePath, grandChild, fileContent, nestedIf);
					}
					AbstractExpression expr = new AbstractExpression(ktFile, sourceFolder, filePath, expression, CodeElementType.WHEN_ENTRY_EXPRESSION, container, activeVariableDeclarations, fileContent);
					grandChild.addExpression(expr);
				}
			}
			child.addStatement(grandChild);
			addStatementInVariableScopes(grandChild);
		}
		return child;
	}
}
