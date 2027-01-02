package gr.uom.java.xmi.diff;

import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLAnonymousClass;
import gr.uom.java.xmi.ListCompositeType;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLClassMatcher;
import gr.uom.java.xmi.UMLClassMatcher.MatchResult;
import gr.uom.java.xmi.UMLClassMatcher.Rename;
import gr.uom.java.xmi.UMLEnumConstant;
import gr.uom.java.xmi.UMLGeneralization;
import gr.uom.java.xmi.UMLImplBlock;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLInitializer;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModelASTReader;
import gr.uom.java.xmi.UMLModule;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLPreprocessorStatement;
import gr.uom.java.xmi.UMLRealization;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.UMLTypeDeclaration;
import gr.uom.java.xmi.UMLTypeParameter;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfoProvider;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.ReplacementUtil;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.AnonymousClassDeclarationObject;
import gr.uom.java.xmi.decomposition.BodyVocabulary;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.CompositeStatementObjectMapping;
import gr.uom.java.xmi.decomposition.JsxElement;
import gr.uom.java.xmi.decomposition.JsxElementPairs;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.LeafMapping;
import gr.uom.java.xmi.decomposition.ObjectCreation;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.StringBasedHeuristics;
import gr.uom.java.xmi.decomposition.TernaryOperatorExpression;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapperComparator;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.VariableReferenceExtractor;
import gr.uom.java.xmi.decomposition.replacement.ClassInstanceCreationWithMethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.IntersectionReplacement;
import gr.uom.java.xmi.decomposition.replacement.MergeVariableReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationWithClassInstanceCreationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation;
import gr.uom.java.xmi.decomposition.replacement.VariableReplacementWithMethodInvocation.Direction;
import gr.uom.java.xmi.diff.MoveCodeRefactoring.Type;


import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.api.Refactoring;
import org.refactoringminer.api.RefactoringMinerTimedOutException;
import org.refactoringminer.api.RefactoringType;
import org.refactoringminer.rm1.GitHistoryRefactoringMinerImpl;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

public class UMLModelDiff {
	private static final Pattern RETURN_NUMBER_LITERAL = Pattern.compile("return \\d+;?\n");
	private final int MAXIMUM_NUMBER_OF_COMPARED_METHODS;
	private UMLModel parentModel;
	private UMLModel childModel;
	private List<UMLClass> addedClasses;
	private List<UMLClass> removedClasses;

	private List<UMLGeneralization> addedGeneralizations;
	private List<UMLGeneralization> removedGeneralizations;
	private List<UMLGeneralizationDiff> generalizationDiffList;
	private List<UMLRealization> addedRealizations;
	private List<UMLRealization> removedRealizations;
	private List<UMLRealizationDiff> realizationDiffList;

	private ClassDiffList<UMLClassDiff> commonClassDiffList;
	private ClassDiffList<UMLClassMoveDiff> classMoveDiffList;
	private ClassDiffList<UMLClassMoveDiff> innerClassMoveDiffList;
	private ClassDiffList<UMLClassRenameDiff> classRenameDiffList;
	private List<UMLClassMergeDiff> classMergeDiffList;
	private List<UMLClassSplitDiff> classSplitDiffList;
	private List<UMLAttributeDiff> movedAttributeDiffList;
	private List<UMLPackageInfoDiff> packageInfoDiffList;
	private List<UMLModuleDiff> moduleDiffList;
	private Set<Refactoring> refactorings;
	private Set<Refactoring> moveRenameClassRefactorings;
	private Set<String> deletedFolderPaths;
	private Set<Pair<VariableDeclarationContainer, VariableDeclarationContainer>> processedOperationPairs = new HashSet<Pair<VariableDeclarationContainer, VariableDeclarationContainer>>();
	private Set<Pair<UMLClass, UMLClass>> processedClassPairs = new HashSet<Pair<UMLClass, UMLClass>>();
	private Map<Replacement, Set<CandidateAttributeRefactoring>> renameMap = new LinkedHashMap<Replacement, Set<CandidateAttributeRefactoring>>();
	private Map<MergeVariableReplacement, Set<CandidateMergeVariableRefactoring>> mergeMap = new LinkedHashMap<MergeVariableReplacement, Set<CandidateMergeVariableRefactoring>>();
	private List<UMLCommentListDiff> commentsMovedBetweenClasses = new ArrayList<UMLCommentListDiff>();
	private List<UMLCommentListDiff> commentsMovedBetweenElements = new ArrayList<UMLCommentListDiff>();
	private Map<MethodInvocationReplacement, UMLOperationBodyMapper> consistentMethodInvocationRenames = new LinkedHashMap<>();
	private List<UMLClassMoveDiff> classMoveDiffListToBePostProcessed = new ArrayList<>();

	public UMLModelDiff(UMLModel parentModel, UMLModel childModel) {
		this.parentModel = parentModel;
		this.childModel = childModel;
		if(partialModel()) {
			MAXIMUM_NUMBER_OF_COMPARED_METHODS = 500;
		}
		else {
			MAXIMUM_NUMBER_OF_COMPARED_METHODS = 200;
		}
		this.addedClasses = new ArrayList<UMLClass>();
		this.removedClasses = new ArrayList<UMLClass>();
		this.addedGeneralizations = new ArrayList<UMLGeneralization>();
		this.removedGeneralizations = new ArrayList<UMLGeneralization>();
		this.generalizationDiffList = new ArrayList<UMLGeneralizationDiff>();
		this.realizationDiffList = new ArrayList<UMLRealizationDiff>();
		this.addedRealizations = new ArrayList<UMLRealization>();
		this.removedRealizations = new ArrayList<UMLRealization>();
		this.commonClassDiffList = new ClassDiffList<>();
		this.classMoveDiffList = new ClassDiffList<>();
		this.innerClassMoveDiffList = new ClassDiffList<>();
		this.classRenameDiffList = new ClassDiffList<>();
		this.classMergeDiffList = new ArrayList<UMLClassMergeDiff>();
		this.classSplitDiffList = new ArrayList<UMLClassSplitDiff>();
		this.movedAttributeDiffList = new ArrayList<UMLAttributeDiff>();
		this.refactorings = new LinkedHashSet<Refactoring>();
		this.deletedFolderPaths = new LinkedHashSet<String>();
		this.packageInfoDiffList = new ArrayList<UMLPackageInfoDiff>();
		this.moduleDiffList = new ArrayList<UMLModuleDiff>();
	}

	public void addUnchangedFiles(Map<String, String> fileContents, boolean astDiff) {
		parentClassByName.clear();
		childClassByName.clear();
		parentModuleClasses = null;
		childModuleClasses = null;
		Set<String> repositoryDirectories = GitHistoryRefactoringMinerImpl.populateDirectories(fileContents);
		addUnchangedModel(new UMLModelASTReader(fileContents, repositoryDirectories, astDiff).getUmlModel(), astDiff);
	}

	//the classes, modules, generalizations, realizations and, with astDiff, trees of a model of files the two revisions hold
	//as they are, added to both models: a model already parsed is added as it is
	public void addUnchangedModel(UMLModel newModel, boolean astDiff) {
		for(UMLClass umlClass : newModel.getClassList()) {
			childModel.addClass(umlClass);
			parentModel.addClass(umlClass);
		}
		for(UMLModule umlModule : newModel.getModuleList()) {
			childModel.addModule(umlModule);
			parentModel.addModule(umlModule);
		}
		for(UMLGeneralization generalization : newModel.getGeneralizationList()) {
			childModel.addGeneralization(generalization);
			parentModel.addGeneralization(generalization);
		}
		for(UMLRealization realization : newModel.getRealizationList()) {
			childModel.addRealization(realization);
			parentModel.addRealization(realization);
		}
		if(astDiff) {
			for(String key : newModel.getTreeContextMap().keySet()) {
				childModel.getTreeContextMap().put(key, newModel.getTreeContextMap().get(key));
				parentModel.getTreeContextMap().put(key, newModel.getTreeContextMap().get(key));
			}
		}
	}

	//the calls of an operation removed and of an operation added with an identical body in the same class, in any class diff of the model,
	//i.e., listener.onReset() -> listener.onChange(Reset) of a listener interface whose onReset() is renamed to onChange(change)
	public boolean matchesPairOfRemovedAddedOperationsWithIdenticalBody(AbstractCall call1, AbstractCall call2, VariableDeclarationContainer container1, VariableDeclarationContainer container2, UMLAbstractClassDiff classDiff) {
		for(UMLClassDiff diff : classDiffsWithProcessedOperations) {
			for(UMLOperation removedOperation : diff.getRemovedOperations()) {
				if(removedOperation.getName().equals(call1.getName()) && call1.matchesOperation(removedOperation, container1, classDiff, this)) {
					for(UMLOperation addedOperation : diff.getAddedOperations()) {
						if(addedOperation.getName().equals(call2.getName()) && removedOperation.getBodyHashCode() == addedOperation.getBodyHashCode() &&
								call2.matchesOperation(addedOperation, container2, classDiff, this))
							return true;
					}
				}
			}
		}
		return false;
	}

	//the operations of the classes and module functions of a file without an operation with the same name in the same class of the other version,
	//computed once per file, since the parallel candidate mappers read them
	private final Map<String, List<UMLOperation>> removedOperationsInFile = new ConcurrentHashMap<String, List<UMLOperation>>();
	private final Map<String, List<UMLOperation>> addedOperationsInFile = new ConcurrentHashMap<String, List<UMLOperation>>();

	public List<UMLOperation> getRemovedOperationsInFile(String sourceFile) {
		return removedOperationsInFile.computeIfAbsent(sourceFile, file -> operationsWithoutCounterpart(parentModel, childModel, file));
	}

	public List<UMLOperation> getAddedOperationsInFile(String sourceFile) {
		return addedOperationsInFile.computeIfAbsent(sourceFile, file -> operationsWithoutCounterpart(childModel, parentModel, file));
	}

	private static List<UMLOperation> operationsWithoutCounterpart(UMLModel model, UMLModel otherModel, String sourceFile) {
		Map<String, UMLClass> otherClasses = new HashMap<String, UMLClass>();
		for(UMLClass umlClass : otherModel.getClassList()) {
			if(umlClass.getSourceFile().equals(sourceFile)) {
				otherClasses.put(umlClass.getName(), umlClass);
			}
		}
		List<UMLOperation> operations = new ArrayList<UMLOperation>();
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getSourceFile().equals(sourceFile)) {
				UMLClass otherClass = otherClasses.get(umlClass.getName());
				for(UMLOperation operation : umlClass.getOperations()) {
					if(otherClass == null || !otherClass.containsOperationWithTheSameName(operation)) {
						operations.add(operation);
					}
				}
			}
		}
		return operations;
	}

	public UMLModel getParentModel() {
		return parentModel;
	}

	public UMLModel getChildModel() {
		return childModel;
	}

	//computed once, since the class lists change only in addUnchangedFiles (read by the parallel candidate mappers)
	private volatile Map<String, UMLClass> parentModuleClasses;
	private volatile Map<String, UMLClass> childModuleClasses;

	private static Map<String, UMLClass> moduleClassesBySourceFile(UMLModel model) {
		Map<String, UMLClass> moduleClasses = new HashMap<String, UMLClass>();
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.isModule()) {
				moduleClasses.putIfAbsent(umlClass.getSourceFile(), umlClass);
			}
		}
		return moduleClasses;
	}

	//the module class of a file in the parent model, holding the module-level functions and variables of the file
	public UMLClass getParentModuleClass(String sourceFile) {
		Map<String, UMLClass> moduleClasses = parentModuleClasses;
		if(moduleClasses == null) {
			moduleClasses = moduleClassesBySourceFile(parentModel);
			parentModuleClasses = moduleClasses;
		}
		return moduleClasses.get(sourceFile);
	}

	//the module class of a file in the child model, holding the module-level functions and variables of the file
	public UMLClass getChildModuleClass(String sourceFile) {
		Map<String, UMLClass> moduleClasses = childModuleClasses;
		if(moduleClasses == null) {
			moduleClasses = moduleClassesBySourceFile(childModel);
			childModuleClasses = moduleClasses;
		}
		return moduleClasses.get(sourceFile);
	}

	public Set<Refactoring> getDetectedRefactorings() {
		return refactorings;
	}

	//the classes found by name, computed once per name since the class lists change only in addUnchangedFiles (read by the parallel candidate mappers)
	private final Map<String, Optional<UMLAbstractClass>> parentClassByName = new ConcurrentHashMap<>();
	private final Map<String, Optional<UMLAbstractClass>> childClassByName = new ConcurrentHashMap<>();

	//the names of the type aliases of the classes, i.e., type Kind = 'a' | 'b' in a TypeScript module or typealias Handler = (Event) -> Unit in a Kotlin file
	private volatile Set<String> parentTypeAliasNames;
	private volatile Set<String> childTypeAliasNames;

	public boolean isTypeAliasInParentModel(String name) {
		if(parentTypeAliasNames == null) {
			parentTypeAliasNames = typeAliasNames(parentModel);
		}
		return parentTypeAliasNames.contains(name);
	}

	public boolean isTypeAliasInChildModel(String name) {
		if(childTypeAliasNames == null) {
			childTypeAliasNames = typeAliasNames(childModel);
		}
		return childTypeAliasNames.contains(name);
	}

	private static Set<String> typeAliasNames(UMLModel model) {
		Set<String> names = new HashSet<>();
		for(UMLClass umlClass : model.getClassList()) {
			for(UMLTypeAlias typeAlias : umlClass.getTypeAliasList()) {
				names.add(typeAlias.getNonQualifiedName());
			}
			//the type aliases declared in the operations, like the classes declared in them (see findNestedClass)
			for(UMLOperation operation : umlClass.getOperations()) {
				for(UMLTypeAlias typeAlias : operation.getTypeAliases()) {
					names.add(typeAlias.getNonQualifiedName());
				}
			}
		}
		return names;
	}

	public UMLAbstractClass findClassInParentModel(String sourceFolder, String className) {
		for(UMLClass umlClass : parentModel.getClassList()) {
			if(umlClass.getName().equals(className) && umlClass.getSourceFolder().equals(sourceFolder)) {
				return umlClass;
			}
		}
		for(UMLClass umlClass : parentModel.getClassList()) {
			if(umlClass.getName().endsWith("." + className) && umlClass.getSourceFolder().equals(sourceFolder)) {
				return umlClass;
			}
		}
		return null;
	}

	public UMLAbstractClass findClassInParentModel(String className) {
		return parentClassByName.computeIfAbsent(className, name -> Optional.ofNullable(findClassInModel(parentModel, name))).orElse(null);
	}

	public UMLAbstractClass findClassInChildModel(String sourceFolder, String className) {
		for(UMLClass umlClass : childModel.getClassList()) {
			if(umlClass.getName().equals(className) && umlClass.getSourceFolder().equals(sourceFolder)) {
				return umlClass;
			}
		}
		for(UMLClass umlClass : childModel.getClassList()) {
			if(umlClass.getName().endsWith("." + className) && umlClass.getSourceFolder().equals(sourceFolder)) {
				return umlClass;
			}
		}
		return null;
	}

	public UMLAbstractClass findClassInChildModel(String className) {
		return childClassByName.computeIfAbsent(className, name -> Optional.ofNullable(findClassInModel(childModel, name))).orElse(null);
	}

	private static UMLAbstractClass findClassInModel(UMLModel model, String className) {
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getName().equals(className) || umlClass.getName().equals(className + ".__module__")) {
				return umlClass;
			}
		}
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getName().endsWith("." + className)) {
				return umlClass;
			}
		}
		for(UMLClass umlClass : model.getClassList()) {
			UMLAbstractClass nestedClass = findNestedClass(umlClass, className);
			if(nestedClass != null) {
				return nestedClass;
			}
		}
		//fallback: the classes declared in functions nested in other functions, i.e., the object literal rBid in the arrow function makeBids
		//declared in the forEach callback of method buildRequests (issue #1265, prebid e4196275 modules/showheroes-bsBidAdapter.js)
		for(UMLClass umlClass : model.getClassList()) {
			UMLAbstractClass nestedClass = findClassInNestedOperations(umlClass, className);
			if(nestedClass != null) {
				return nestedClass;
			}
		}
		return null;
	}

	private static UMLAbstractClass findClassInNestedOperations(UMLAbstractClass umlClass, String className) {
		for(UMLOperation operation : umlClass.getOperations()) {
			UMLAbstractClass found = findClassInNestedOperations(operation, className);
			if(found != null) {
				return found;
			}
		}
		for(UMLAnonymousClass anonymousClass : umlClass.getAnonymousClassList()) {
			UMLAbstractClass found = findClassInNestedOperations(anonymousClass, className);
			if(found != null) {
				return found;
			}
		}
		return null;
	}

	private static UMLAbstractClass findClassInNestedOperations(UMLOperation operation, String className) {
		for(UMLOperation nestedOperation : operation.getNestedOperations()) {
			for(UMLClass nestedClass : nestedOperation.getNestedClasses()) {
				UMLAbstractClass found = matchOrFindNestedClass(nestedClass, className);
				if(found != null) {
					return found;
				}
			}
			for(UMLAnonymousClass anonymousClass : nestedOperation.getAnonymousClassList()) {
				UMLAbstractClass found = matchOrFindNestedClass(anonymousClass, className);
				if(found != null) {
					return found;
				}
			}
			UMLAbstractClass found = findClassInNestedOperations(nestedOperation, className);
			if(found != null) {
				return found;
			}
		}
		for(UMLClass nestedClass : operation.getNestedClasses()) {
			UMLAbstractClass found = findClassInNestedOperations(nestedClass, className);
			if(found != null) {
				return found;
			}
		}
		return null;
	}

	//the classes nested in operations and the anonymous classes, at any depth (e.g., an object literal declared in a method of an object literal)
	private static UMLAbstractClass findNestedClass(UMLAbstractClass umlClass, String className) {
		for(UMLOperation operation : umlClass.getOperations()) {
			for(UMLClass nestedClass : operation.getNestedClasses()) {
				UMLAbstractClass found = matchOrFindNestedClass(nestedClass, className);
				if(found != null) {
					return found;
				}
			}
			for(UMLAnonymousClass anonymousClass : operation.getAnonymousClassList()) {
				UMLAbstractClass found = matchOrFindNestedClass(anonymousClass, className);
				if(found != null) {
					return found;
				}
			}
		}
		for(UMLAttribute attribute : umlClass.getAttributes()) {
			for(UMLAnonymousClass anonymousClass : attribute.getAnonymousClassList()) {
				UMLAbstractClass found = matchOrFindNestedClass(anonymousClass, className);
				if(found != null) {
					return found;
				}
			}
		}
		for(UMLAnonymousClass anonymousClass : umlClass.getAnonymousClassList()) {
			UMLAbstractClass found = matchOrFindNestedClass(anonymousClass, className);
			if(found != null) {
				return found;
			}
		}
		return null;
	}

	private static UMLAbstractClass matchOrFindNestedClass(UMLAbstractClass umlClass, String className) {
		if(umlClass.getName().equals(className) || umlClass.getName().endsWith("." + className)) {
			return umlClass;
		}
		return findNestedClass(umlClass, className);
	}

	private Set<AbstractCodeFragment> findFieldAccesses(UMLAttribute attribute, UMLModel umlModel) {
		Set<AbstractCodeFragment> set = new LinkedHashSet<>();
		//references within the same class
		set.addAll(attribute.getVariableDeclaration().getStatementsInScopeUsingVariable());
		//find references in other classes, through direct field accesses
		for(UMLClass umlClass : umlModel.getClassList()) {
			for(UMLOperation operation : umlClass.getOperations()) {
				if(operation.getBody() != null) {
					for(AbstractCodeFragment statement : operation.getBody().getCompositeStatement().getAllChildren()) {
						for(LeafExpression expr : statement.getVariables()) {
							if(expr.getString().contains("." + attribute.getName())) {
								String prefix = expr.getString().substring(0, expr.getString().lastIndexOf("." + attribute.getName()));
								boolean objectVerified = false;
								if(operation.variableDeclarationMap().containsKey(prefix)) {
									Set<VariableDeclaration> declarations = operation.variableDeclarationMap().get(prefix);
									for(VariableDeclaration declaration : declarations) {
										if(attribute.getClassName().endsWith(declaration.getType().getClassType())) {
											objectVerified = true;
											break;
										}
									}
								}
								if(objectVerified) {
									set.add(statement);
								}
							}
						}
					}
				}
			}
		}
		return set;
	}

	public Set<AbstractCodeFragment> findFieldAccessesInParentModel(UMLAttribute attribute) {
		return findFieldAccesses(attribute, parentModel);
	}

	public Set<AbstractCodeFragment> findFieldAccessesInChildModel(UMLAttribute attribute) {
		return findFieldAccesses(attribute, childModel);
	}

	private List<AbstractCall> findInvocations(UMLOperation operation, UMLModel umlModel) {
		List<AbstractCall> invocations = new ArrayList<AbstractCall>();
		for(UMLClass umlClass : umlModel.getClassList()) {
			UMLClassBaseDiff classDiff = getUMLClassDiff(umlClass.getName());
			for(UMLOperation context : umlClass.getOperations()) {
				for(AbstractCall call : context.getAllOperationInvocations()) {
					if(call.matchesOperation(operation, context, classDiff, this)) {
						invocations.add(call);
					}
				}
			}
			for(UMLInitializer context : umlClass.getInitializers()) {
				for(AbstractCall call : context.getAllOperationInvocations()) {
					if(call.matchesOperation(operation, context, classDiff, this)) {
						invocations.add(call);
					}
				}
			}
			for(UMLAttribute context : umlClass.getAttributes()) {
				for(AbstractCall call : context.getAllOperationInvocations()) {
					if(call.matchesOperation(operation, context, classDiff, this)) {
						invocations.add(call);
					}
				}
			}
		}
		return invocations;
	}

	public List<AbstractCall> findInvocationsInParentModel(UMLOperation operation) {
		return findInvocations(operation, parentModel);
	}

	public List<AbstractCall> findInvocationsInChildModel(UMLOperation operation) {
		return findInvocations(operation, childModel);
	}

	public void reportAddedClass(UMLClass umlClass) {
		if(!addedClasses.contains(umlClass))
			this.addedClasses.add(umlClass);
	}

	public List<UMLClass> getAddedClasses() {
		return addedClasses;
	}

	public void reportRemovedClass(UMLClass umlClass) {
		if(!removedClasses.contains(umlClass))
			this.removedClasses.add(umlClass);
	}

	public List<UMLClass> getRemovedClasses() {
		return removedClasses;
	}

	public void reportAddedGeneralization(UMLGeneralization umlGeneralization) {
		this.addedGeneralizations.add(umlGeneralization);
	}

	public void reportRemovedGeneralization(UMLGeneralization umlGeneralization) {
		this.removedGeneralizations.add(umlGeneralization);
	}

	public void reportAddedRealization(UMLRealization umlRealization) {
		this.addedRealizations.add(umlRealization);
	}

	public void reportRemovedRealization(UMLRealization umlRealization) {
		this.removedRealizations.add(umlRealization);
	}

	//the common class diffs whose removed and added operations are known, before their bodies are mapped
	private List<UMLClassDiff> classDiffsWithProcessedOperations = new ArrayList<>();

	public void addClassDiffWithProcessedOperations(UMLClassDiff classDiff) {
		this.classDiffsWithProcessedOperations.add(classDiff);
	}

	//the classes declared as type aliases with the same name in the same file, or the reverse, i.e., interface Account extends User {} -> type Account = User
	private List<UMLClassTypeAliasDiff> classTypeAliasDiffList = new ArrayList<>();
	//the type aliases that stay in their namespace, while their file is renamed or moved, i.e., a Kotlin type alias in a file renamed in the same package
	private List<UMLTypeAliasDiff> typeAliasDiffList = new ArrayList<>();
	//the added type aliases not paired with a removed type alias or class, which may be extracted from the types they replace
	private List<UMLTypeAlias> unpairedAddedTypeAliases = new ArrayList<>();

	public void addUMLClassTypeAliasDiff(UMLClassTypeAliasDiff classTypeAliasDiff) {
		this.classTypeAliasDiffList.add(classTypeAliasDiff);
	}

	public List<UMLClassTypeAliasDiff> getClassTypeAliasDiffList() {
		return classTypeAliasDiffList;
	}

	public List<UMLTypeAliasDiff> getTypeAliasDiffList() {
		return typeAliasDiffList;
	}

	public void addUMLClassDiff(UMLClassDiff classDiff) {
		this.commonClassDiffList.add(classDiff);
		removedClasses.addAll(classDiff.getRemovedNestedClasses());
		addedClasses.addAll(classDiff.getAddedNestedClasses());
	}

	public void addUMLPackageInfoDiff(UMLPackageInfoDiff packageInfoDiff) {
		this.packageInfoDiffList.add(packageInfoDiff);
	}

	public void addUMLModuleDiff(UMLModuleDiff moduleDiff) {
		this.moduleDiffList.add(moduleDiff);
	}

	public List<UMLClassDiff> getCommonClassDiffList() {
		return commonClassDiffList;
	}

	public List<UMLClassMoveDiff> getClassMoveDiffList() {
		return classMoveDiffList;
	}

	public List<UMLClassMoveDiff> getInnerClassMoveDiffList() {
		return innerClassMoveDiffList;
	}

	public List<UMLClassRenameDiff> getClassRenameDiffList() {
		return classRenameDiffList;
	}

	public List<UMLClassMergeDiff> getClassMergeDiffList() {
		return classMergeDiffList;
	}

	public List<UMLAttributeDiff> getMovedAttributeDiffList() {
		return movedAttributeDiffList;
	}

	public List<UMLPackageInfoDiff> getPackageInfoDiffList() {
		return packageInfoDiffList;
	}

	public List<UMLModuleDiff> getModuleDiffList() {
		return moduleDiffList;
	}

	public List<UMLCommentListDiff> getCommentsMovedBetweenClasses() {
		return commentsMovedBetweenClasses;
	}

	public List<UMLCommentListDiff> getCommentsMovedBetweenElements() {
		return commentsMovedBetweenElements;
	}

	//the impl blocks whose functions moved to a block of another Rust type, i.e., impl AsyncWrite for ChildStdio -> impl AsyncWrite for ChildStdin,
	//when ChildStdio is split into ChildStdin and ChildStdout, and matched with ChildStdout (tokio 5946c3f0)
	public List<Pair<UMLImplBlock, UMLImplBlock>> getImplBlocksMovedBetweenTypes(List<Refactoring> refactorings) {
		Set<UMLImplBlock> oldBlocks = implBlocks(parentModel);
		Set<UMLImplBlock> newBlocks = implBlocks(childModel);
		if(oldBlocks.isEmpty() || newBlocks.isEmpty()) {
			return Collections.emptyList();
		}
		List<UMLOperationBodyMapper> movedFunctions = new ArrayList<>();
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof MoveOperationRefactoring move) {
				movedFunctions.add(move.getBodyMapper());
			}
		}
		oldBlocks.removeIf(block -> movedFunctions.stream().noneMatch(mapper -> block.getLocationInfo().subsumes(mapper.getContainer1().getLocationInfo())));
		newBlocks.removeIf(block -> movedFunctions.stream().noneMatch(mapper -> block.getLocationInfo().subsumes(mapper.getContainer2().getLocationInfo())));
		if(oldBlocks.isEmpty() || newBlocks.isEmpty()) {
			return Collections.emptyList();
		}
		//the blocks paired within their type
		List<UMLClassBaseDiff> classDiffs = new ArrayList<>(commonClassDiffList);
		classDiffs.addAll(classMoveDiffList);
		classDiffs.addAll(innerClassMoveDiffList);
		classDiffs.addAll(classRenameDiffList);
		for(UMLClassMergeDiff classMergeDiff : classMergeDiffList) {
			classDiffs.addAll(classMergeDiff.getClassRenameDiffs());
		}
		for(UMLClassBaseDiff classDiff : classDiffs) {
			for(Pair<UMLImplBlock, UMLImplBlock> pair : classDiff.getImplBlockListDiff().getCommonBlocks()) {
				oldBlocks.remove(pair.getLeft());
				newBlocks.remove(pair.getRight());
			}
		}
		return new UMLImplBlockListDiff(oldBlocks, newBlocks, movedFunctions).getCommonBlocks();
	}

	private static Set<UMLImplBlock> implBlocks(UMLModel model) {
		Set<UMLImplBlock> implBlocks = new LinkedHashSet<>();
		for(UMLClass umlClass : model.getClassList()) {
			implBlocks.addAll(umlClass.getImplBlocks());
		}
		return implBlocks;
	}

	public boolean commonlyImplementedOperations(UMLOperation operation1, UMLOperation operation2, UMLClassBaseDiff classDiff2) {
		UMLClassBaseDiff classDiff1 = getUMLClassDiff(operation1.getClassName());
		if(classDiff1 != null) {
			Set<UMLType> commonInterfaces = classDiff1.nextClassCommonInterfaces(classDiff2);
			for(UMLType commonInterface : commonInterfaces) {
				UMLClassBaseDiff interfaceDiff = getUMLClassDiff(commonInterface);
				if(interfaceDiff != null &&
						interfaceDiff.containsOperationWithTheSameSignatureInOriginalClass(operation1) &&
						interfaceDiff.containsOperationWithTheSameSignatureInNextClass(operation2)) {
					return true;
				}
			}
		}
		return false;
	}

	public UMLClassBaseDiff getUMLClassDiff(String className) {
		for(ClassDiffList<? extends UMLClassBaseDiff> classDiffs : List.of(commonClassDiffList, classMoveDiffList, innerClassMoveDiffList, classRenameDiffList)) {
			UMLClassBaseDiff classDiff = classDiffs.find(className);
			if(classDiff != null) {
				return classDiff;
			}
		}
		return null;
	}

	//the definitions of the renamed attributes outside their class, i.e., const int PlanFragment::kEndpointUUIDFieldNumber; in BitControl.pb.cc,
	//are renamed as their declarations, i.e., static const int kEndpointUUIDFieldNumber = 18; in class PlanFragment of BitControl.pb.h (drill a3f8b366)
	private void renameAttributeDefinitions() throws RefactoringMinerTimedOutException {
		List<RenameAttributeRefactoring> renames = new ArrayList<>();
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof RenameAttributeRefactoring rename) {
				renames.add(rename);
			}
		}
		if(renames.isEmpty()) {
			return;
		}
		List<UMLClassBaseDiff> classDiffs = new ArrayList<>(commonClassDiffList);
		classDiffs.addAll(classMoveDiffList);
		classDiffs.addAll(classRenameDiffList);
		for(UMLClassBaseDiff classDiff : classDiffs) {
			for(UMLAttribute removedAttribute : new ArrayList<>(classDiff.getRemovedAttributes())) {
				int separator1 = removedAttribute.getName().lastIndexOf("::");
				if(separator1 <= 0) {
					continue;
				}
				String qualifier = removedAttribute.getName().substring(0, separator1);
				String name1 = removedAttribute.getName().substring(separator1 + 2);
				for(UMLAttribute addedAttribute : classDiff.getAddedAttributes()) {
					int separator2 = addedAttribute.getName().lastIndexOf("::");
					if(separator2 <= 0 || !addedAttribute.getName().substring(0, separator2).equals(qualifier)) {
						continue;
					}
					String name2 = addedAttribute.getName().substring(separator2 + 2);
					if(declarationRenamed(renames, qualifier, name1, name2)) {
						refactorings.addAll(classDiff.renameAttributeDefinition(removedAttribute, addedAttribute));
						break;
					}
				}
			}
		}
	}

	//the attribute of the class named after the qualifier of its definition is renamed, i.e., kEndpointUUIDFieldNumber of exec.bit.control.PlanFragment for PlanFragment::
	private static boolean declarationRenamed(List<RenameAttributeRefactoring> renames, String qualifier, String name1, String name2) {
		String className = qualifier.replace("::", ".");
		for(RenameAttributeRefactoring rename : renames) {
			String declaringClass = rename.getClassNameBefore();
			if(rename.getOriginalAttribute().getName().equals(name1) && rename.getRenamedAttribute().getName().equals(name2) &&
					(declaringClass.equals(className) || declaringClass.endsWith("." + className))) {
				return true;
			}
		}
		return false;
	}

	//the diff of the class declaring the removed operation, which for a partial class is the diff of the part in the file of the operation,
	//i.e., the diff of Cart in Cart.cs for Scaled() of partial class Cart, and not the diff of Cart in Cart.Pricing.cs
	private UMLClassBaseDiff getUMLClassDiffOfRemovedOperation(UMLOperation removedOperation) {
		UMLClassBaseDiff classDiff = getUMLClassDiff(removedOperation.getClassName());
		if(classDiff != null && !classDiff.getOriginalClass().getLocationInfo().getFilePath().equals(removedOperation.getLocationInfo().getFilePath())) {
			for(UMLClassDiff commonClassDiff : commonClassDiffList) {
				if(commonClassDiff.matches(removedOperation.getClassName()) && commonClassDiff.getOriginalClass().getLocationInfo().getFilePath().equals(removedOperation.getLocationInfo().getFilePath()))
					return commonClassDiff;
			}
		}
		return classDiff;
	}

	public UMLClassBaseDiff getUMLClassDiff(UMLType type) {
		for(UMLClassDiff classDiff : commonClassDiffList) {
			if(classDiff.matches(type))
				return classDiff;
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			if(classDiff.matches(type))
				return classDiff;
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			if(classDiff.matches(type))
				return classDiff;
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			if(classDiff.matches(type))
				return classDiff;
		}
		return null;
	}

	private Set<UMLClass> getRemovedUMLClassWithAttribute(String attributeName) {
		Set<UMLClass> classes = new LinkedHashSet<>();
		for(UMLClass umlClass : removedClasses) {
			for(UMLAttribute attribute : umlClass.getAttributes()) {
				if(attribute.getName().equals(attributeName)) {
					classes.add(umlClass);
					break;
				}
			}
			for(UMLAttribute attribute : umlClass.getEnumConstants()) {
				if(attribute.getName().equals(attributeName)) {
					classes.add(umlClass);
					break;
				}
			}
		}
		return classes;
	}

	private Set<UMLClass> getAddedUMLClassWithAttribute(String attributeName) {
		Set<UMLClass> classes = new LinkedHashSet<>();
		for(UMLClass umlClass : addedClasses) {
			for(UMLAttribute attribute : umlClass.getAttributes()) {
				if(attribute.getName().equals(attributeName)) {
					classes.add(umlClass);
					break;
				}
			}
			for(UMLAttribute attribute : umlClass.getEnumConstants()) {
				if(attribute.getName().equals(attributeName)) {
					classes.add(umlClass);
					break;
				}
			}
		}
		return classes;
	}

	private UMLClassBaseDiff getUMLClassDiffWithAttribute(Replacement pattern) {
		List<UMLClassBaseDiff> diffs = getUMLClassDiffsWithAttribute(pattern);
		return diffs.isEmpty() ? null : diffs.get(0);
	}

	//the class diffs whose original class has the attribute before the rename and whose next class has the attribute after it
	private List<UMLClassBaseDiff> getUMLClassDiffsWithAttribute(Replacement pattern) {
		String before = new String(pattern.getBefore());
		String after = new String(pattern.getAfter());
		if(before.contains(".") && after.contains(".")) {
			before = before.substring(before.lastIndexOf(".") + 1, before.length());
			after = after.substring(after.lastIndexOf(".") + 1, after.length());
		}
		List<UMLClassBaseDiff> diffs = new ArrayList<>();
		for(List<? extends UMLClassBaseDiff> list : List.of(commonClassDiffList, classMoveDiffList, innerClassMoveDiffList, classRenameDiffList)) {
			for(UMLClassBaseDiff classDiff : list) {
				if(classDiff.findAttributeInOriginalClass(before) != null && classDiff.findAttributeInNextClass(after) != null)
					diffs.add(classDiff);
			}
		}
		return diffs;
	}

	//the evidence of an attribute rename by the class diff it was found for, when several class diffs have both attributes, i.e., use_mmap -> load_mode
	//in common_params and in cmd_params of llama.cpp e6dd0e29, where params.use_mmap with params : cmd_params is evidence for cmd_params only,
	//while the first class diff also gets the evidence that cannot be attributed to one of them, like when it was the only class diff with the evidence
	private static Map<UMLClassBaseDiff, Set<CandidateAttributeRefactoring>> attributeRenameEvidence(List<UMLClassBaseDiff> diffs, Set<CandidateAttributeRefactoring> candidates) {
		Map<UMLClassBaseDiff, Set<CandidateAttributeRefactoring>> evidence = new LinkedHashMap<>();
		if(diffs.size() <= 1) {
			evidence.put(diffs.isEmpty() ? null : diffs.get(0), candidates);
			return evidence;
		}
		for(UMLClassBaseDiff diff : diffs) {
			evidence.put(diff, new LinkedHashSet<>());
		}
		for(CandidateAttributeRefactoring candidate : candidates) {
			UMLClassBaseDiff diff = evidenceClassDiff(candidate, diffs);
			evidence.get(diff != null ? diff : diffs.get(0)).add(candidate);
		}
		evidence.values().removeIf(Set::isEmpty);
		return evidence;
	}

	//a merged attribute with evidence of a rename to another attribute of the same class, i.e., fifoScheduled -> barrierWait in if(!state->fifoScheduled) -> if(state->barrierSet && state->barrierWait)
	//and fifoScheduled = false; -> waitingOnPresentation = false; of SSurfaceState in Hyprland 6484f437, where only surfaceLocked became barrierWait
	private boolean renamedToOtherAttribute(MergeVariableReplacement merge, UMLClassBaseDiff diff) {
		for(Replacement pattern : renameMap.keySet()) {
			String before = pattern.getBefore();
			String after = pattern.getAfter();
			if(before.contains(".") && after.contains(".")) {
				before = before.substring(before.lastIndexOf(".") + 1);
				after = after.substring(after.lastIndexOf(".") + 1);
			}
			if(merge.getMergedVariables().contains(before) && !after.equals(merge.getAfter()) && getUMLClassDiffsWithAttribute(pattern).contains(diff)) {
				return true;
			}
		}
		return false;
	}

	//the class diff of the class the attribute access belongs to: the declared type of the accessed object, i.e., cmd_params for params.use_mmap
	//with the parameter const cmd_params & params, or else the class of the operation accessing its own attribute, i.e., LeakSentry for refWatcher in a method of LeakSentry
	private static UMLClassBaseDiff evidenceClassDiff(CandidateAttributeRefactoring candidate, List<UMLClassBaseDiff> diffs) {
		if(candidate.getOriginalVariableDeclaration() != null || candidate.getRenamedVariableDeclaration() != null) {
			return null;
		}
		return evidenceClassDiff(candidate.getOperationBefore(), candidate.getOriginalVariableName(), candidate.getReferences(), diffs);
	}

	private static UMLClassBaseDiff evidenceClassDiff(VariableDeclarationContainer operation, String name, Set<AbstractCodeMapping> references, List<UMLClassBaseDiff> diffs) {
		if(operation == null) {
			return null;
		}
		Set<String> qualifiers = new LinkedHashSet<>();
		if(name.contains(".")) {
			qualifiers.add(name.substring(0, name.lastIndexOf('.')));
			name = name.substring(name.lastIndexOf('.') + 1);
		}
		else {
			//the objects accessed in the references, i.e., params in params.use_mmap = false; or in params->use_mmap
			Pattern access = Pattern.compile("(?<![\\w.>])([A-Za-z_][A-Za-z0-9_]*)\\s*(?:\\.|->)\\s*" + Pattern.quote(name) + "\\b");
			for(AbstractCodeMapping reference : references) {
				Matcher matcher = access.matcher(reference.getFragment1().getString());
				while(matcher.find()) {
					qualifiers.add(matcher.group(1));
				}
			}
		}
		qualifiers.remove("this");
		qualifiers.remove("self");
		if(qualifiers.isEmpty()) {
			for(UMLClassBaseDiff diff : diffs) {
				if(diff.getOriginalClassName().equals(operation.getClassName())) {
					return diff;
				}
			}
			return null;
		}
		UMLClassBaseDiff attributed = null;
		for(String qualifier : qualifiers) {
			VariableDeclaration declaration = operation.getVariableDeclaration(qualifier);
			//the class of the type without its qualifiers, references and pointers, i.e., cmd_params for const cmd_params& or struct llama_model_params *,
			//or the class accessed by its name, i.e., LeakSentry in LeakSentry.refWatcher
			String type = declaration == null ? qualifier : declaration.getType() == null ? "" :
				declaration.getType().getClassType();
			String typeName = type.contains(".") ? type.substring(type.lastIndexOf('.') + 1) : type;
			for(UMLClassBaseDiff diff : diffs) {
				if(diff.getOriginalClass().getNonQualifiedName().equals(typeName)) {
					if(attributed != null && attributed != diff) {
						return null;
					}
					attributed = diff;
				}
			}
		}
		return attributed;
	}

	//the removed attribute overrides a superclass member that was removed without being renamed to the added attribute,
	//i.e., abstract val record became abstract fun readRecord(), so the override val record of the subclass was not renamed either
	private boolean overriddenAttributeRemovedFromSuperclass(UMLClassBaseDiff diff, UMLAttribute a1, UMLAttribute a2) {
		if(a1 == null || a2 == null || diff.getOriginalClass().getSuperclass() == null)
			return false;
		UMLClassBaseDiff superclassDiff = getUMLClassDiff(diff.getOriginalClass().getSuperclass());
		return superclassDiff != null && superclassDiff.findAttributeInOriginalClass(a1.getName()) != null &&
				superclassDiff.findAttributeInNextClass(a1.getName()) == null &&
				superclassDiff.findAttributeInNextClass(a2.getName()) == null;
	}

	private List<UMLClassBaseDiff> getUMLClassDiffWithExistingAttributeAfter(Replacement pattern) {
		List<UMLClassBaseDiff> classDiffs = new ArrayList<UMLClassBaseDiff>();
		String after = new String(pattern.getAfter());
		if(after.contains(".")) {
			after = after.substring(after.lastIndexOf(".") + 1, after.length());
		}
		for(UMLClassDiff classDiff : commonClassDiffList) {
			if(classDiff.findAttributeInOriginalClass(after) != null &&
					classDiff.findAttributeInNextClass(after) != null)
				classDiffs.add(classDiff);
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			if(classDiff.findAttributeInOriginalClass(after) != null &&
					classDiff.findAttributeInNextClass(after) != null)
				classDiffs.add(classDiff);
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			if(classDiff.findAttributeInOriginalClass(after) != null &&
					classDiff.findAttributeInNextClass(after) != null)
				classDiffs.add(classDiff);
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			if(classDiff.findAttributeInOriginalClass(after) != null &&
					classDiff.findAttributeInNextClass(after) != null)
				classDiffs.add(classDiff);
		}
		return classDiffs;
	}

	private List<UMLClassBaseDiff> getUMLClassDiffWithNewAttributeAfter(Replacement pattern) {
		List<UMLClassBaseDiff> classDiffs = new ArrayList<UMLClassBaseDiff>();
		String after = new String(pattern.getAfter());
		if(after.contains(".")) {
			after = after.substring(after.lastIndexOf(".") + 1, after.length());
		}
		for(UMLClassDiff classDiff : commonClassDiffList) {
			if(classDiff.findAttributeInOriginalClass(after) == null &&
					classDiff.findAttributeInNextClass(after) != null)
				classDiffs.add(classDiff);
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			if(classDiff.findAttributeInOriginalClass(after) == null &&
					classDiff.findAttributeInNextClass(after) != null)
				classDiffs.add(classDiff);
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			if(classDiff.findAttributeInOriginalClass(after) == null &&
					classDiff.findAttributeInNextClass(after) != null)
				classDiffs.add(classDiff);
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			if(classDiff.findAttributeInOriginalClass(after) == null &&
					classDiff.findAttributeInNextClass(after) != null)
				classDiffs.add(classDiff);
		}
		return classDiffs;
	}

	public boolean isSubclassOf(String subclass, String finalSuperclass) {
		return isSubclassOf(subclass, finalSuperclass, new LinkedHashSet<String>());
	}

	private boolean isSubclassOf(String subclass, String finalSuperclass, Set<String> visitedClasses) {
		if(visitedClasses.contains(subclass)) {
			return false;
		}
		else {
			visitedClasses.add(subclass);
		}
		UMLClassBaseDiff subclassDiff = getUMLClassDiff(subclass);
		if(subclassDiff == null) {
			subclassDiff = getUMLClassDiff(UMLType.syntheticType(subclass, Constants.JAVA));
		}
		if(subclassDiff != null) {
			UMLType superclass = subclassDiff.getSuperclass();
			if(superclass != null) {
				if(checkInheritanceRelationship(superclass, finalSuperclass, visitedClasses)) {
					return true;
				}
			}
			//the same superclass with other type arguments, i.e., AutoConfigureWindow -> AutoConfigureWindow<TSetting> made generic
			else if(subclassDiff.getOldSuperclass() != null && subclassDiff.getNewSuperclass() != null &&
					subclassDiff.getOldSuperclass().getClassType().equals(subclassDiff.getNewSuperclass().getClassType())) {
				if(checkInheritanceRelationship(subclassDiff.getNewSuperclass(), finalSuperclass, visitedClasses)) {
					return true;
				}
			}
			else if(subclassDiff.getOldSuperclass() != null && subclassDiff.getNewSuperclass() != null &&
					!subclassDiff.getOldSuperclass().equals(subclassDiff.getNewSuperclass()) && looksLikeAddedClass(subclassDiff.getNewSuperclass()) != null) {
				//the superclass may be inserted between the class and its old superclass, i.e., AbstractBuilder in Builder extends AbstractBuilder<Builder>
				//and AbstractBuilder<T> extends AbstractStreamBuilder<T> (commons-io 812d8a4b)
				UMLClass addedClass = looksLikeAddedClass(subclassDiff.getNewSuperclass());
				return checkInheritanceRelationship(UMLType.syntheticType(addedClass.getName(), addedClass.getLANG()), finalSuperclass, visitedClasses);
			}
			else if(subclassDiff.getOldSuperclass() == null && subclassDiff.getNewSuperclass() != null && looksLikeAddedClass(subclassDiff.getNewSuperclass()) != null) {
				UMLClass addedClass = looksLikeAddedClass(subclassDiff.getNewSuperclass());
				return checkInheritanceRelationship(UMLType.syntheticType(addedClass.getName(), addedClass.getLANG()), finalSuperclass, visitedClasses);
			}
			for(UMLType implementedInterface : subclassDiff.getAddedImplementedInterfaces()) {
				if(checkInheritanceRelationship(implementedInterface, finalSuperclass, visitedClasses)) {
					return true;
				}
			}
			for(UMLType implementedInterface : subclassDiff.getNextClass().getImplementedInterfaces()) {
				if(checkInheritanceRelationship(implementedInterface, finalSuperclass, visitedClasses)) {
					return true;
				}
			}
		}
		UMLClass addedClass = getAddedClass(subclass);
		if(addedClass == null) {
			addedClass = looksLikeAddedClass(UMLType.syntheticType(subclass, Constants.JAVA));
		}
		if(addedClass != null) {
			UMLType superclass = addedClass.getSuperclass();
			if(superclass != null) {
				return checkInheritanceRelationship(superclass, finalSuperclass, visitedClasses);
			}
			for(UMLType implementedInterface : addedClass.getImplementedInterfaces()) {
				if(checkInheritanceRelationship(implementedInterface, finalSuperclass, visitedClasses)) {
					return true;
				}
			}
		}
		UMLClass removedClass = getRemovedClass(subclass);
		if(removedClass == null) {
			removedClass = looksLikeRemovedClass(UMLType.syntheticType(subclass, Constants.JAVA));
		}
		if(removedClass != null) {
			UMLType superclass = removedClass.getSuperclass();
			if(superclass != null) {
				return checkInheritanceRelationship(superclass, finalSuperclass, visitedClasses);
			}
			for(UMLType implementedInterface : removedClass.getImplementedInterfaces()) {
				if(checkInheritanceRelationship(implementedInterface, finalSuperclass, visitedClasses)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean checkInheritanceRelationship(UMLType superclass, String finalSuperclass, Set<String> visitedClasses) {
		if(looksLikeSameType(superclass.getClassType(), finalSuperclass))
			return true;
		else
			return isSubclassOf(superclass.getClassType(), finalSuperclass, visitedClasses);
	}

	//a class without a package or namespace has the type name as its name, i.e., the C# class AudioScanner of the global namespace,
	//unlike the module of its file, which has the file name as its name, i.e., the module TerrainModelService of TerrainModelService.cs
	private UMLClass looksLikeAddedClass(UMLType type) {
		for(UMLClass umlClass : addedClasses) {
			if((umlClass.getName().equals(type.getClassType()) && !umlClass.isModule()) || umlClass.getName().endsWith("." + type.getClassType())) {
				return umlClass;
			}
		}
		return null;
	}

	private UMLClass looksLikeRemovedClass(UMLType type) {
		for(UMLClass umlClass : removedClasses) {
			if((umlClass.getName().equals(type.getClassType()) && !umlClass.isModule()) || umlClass.getName().endsWith("." + type.getClassType())) {
				return umlClass;
			}
		}
		return null;
	}

	public UMLOperation findOperationInAddedClasses(AbstractCall operationInvocation, VariableDeclarationContainer callerOperation, UMLAbstractClassDiff classDiff) {
		for(UMLClass umlClass : addedClasses) {
			String expression = operationInvocation.getExpression();
			if(expression != null && umlClass.getNonQualifiedName().equalsIgnoreCase(expression)) {
				for(UMLOperation operation : umlClass.getOperations()) {
					if(operationInvocation.matchesOperation(operation, callerOperation, classDiff, this)) {
						return operation;
					}
				}
			}
		}
		return null;
	}

	public UMLClass getAddedClass(String sourceFolder, String className) {
		for(UMLClass umlClass : addedClasses) {
			if(umlClass.getName().equals(className) && umlClass.getSourceFolder().equals(sourceFolder))
				return umlClass;
		}
		return null;
	}

	public UMLClass getAddedClass(String className) {
		for(UMLClass umlClass : addedClasses) {
			if(umlClass.getName().equals(className))
				return umlClass;
		}
		return null;
	}

	public UMLClass getRemovedClass(String className) {
		for(UMLClass umlClass : removedClasses) {
			if(umlClass.getName().equals(className))
				return umlClass;
		}
		return null;
	}

	//the inner classes of the removed class moved to the added class or its package
	private int matchingMovedInnerClasses(UMLClass removedClass, UMLClass addedClass) {
		int count = 0;
		for(UMLClassMoveDiff classMoveDiff : classMoveDiffList) {
			UMLClass originalClass = classMoveDiff.getOriginalClass();
			UMLClass movedClass = classMoveDiff.getMovedClass();
			boolean innerClassOfRemovedClass = originalClass.getName().startsWith(removedClass.getName() + ".");
			boolean movedToAddedClass = movedClass.getName().startsWith(addedClass.getName() + ".") || movedClass.getPackageName().equals(addedClass.getPackageName());
			//a C/C++ struct or union moved out of a file does not tell where the rest of the file went, i.e., struct VBLAS moved from lapack.cpp to lapack.simd.hpp
			//while the functions of lapack.cpp stayed in the renamed lapack.dispatch.cpp (opencv eca8ab30)
			boolean cppRecord = originalClass.isStruct() || originalClass.isUnion();
			if(innerClassOfRemovedClass && movedToAddedClass && !cppRecord) {
				count++;
			}
		}
		return count;
	}

	private String isRenamedClass(UMLClass umlClass) {
		for(UMLClassRenameDiff renameDiff : classRenameDiffList) {
			if(renameDiff.getOriginalClass().equals(umlClass))
				return renameDiff.getRenamedClass().getName();
		}
		return null;
	}

	private String isMovedClass(UMLClass umlClass) {
		for(UMLClassMoveDiff moveDiff : classMoveDiffList) {
			if(moveDiff.getOriginalClass().equals(umlClass))
				return moveDiff.getMovedClass().getName();
		}
		return null;
	}

	public void checkForGeneralizationChanges() {
		for(Iterator<UMLGeneralization> removedGeneralizationIterator = removedGeneralizations.iterator(); removedGeneralizationIterator.hasNext();) {
			UMLGeneralization removedGeneralization = removedGeneralizationIterator.next();
			String renamedChild = isRenamedClass(removedGeneralization.getChild());
			String movedChild = isMovedClass(removedGeneralization.getChild());
			for(Iterator<UMLGeneralization> addedGeneralizationIterator = addedGeneralizations.iterator(); addedGeneralizationIterator.hasNext();) {
				UMLGeneralization addedGeneralization = addedGeneralizationIterator.next();
				if(removedGeneralization.getChild().equals(addedGeneralization.getChild())) {
					UMLGeneralizationDiff generalizationDiff = new UMLGeneralizationDiff(removedGeneralization, addedGeneralization);
					addedGeneralizationIterator.remove();
					removedGeneralizationIterator.remove();
					generalizationDiffList.add(generalizationDiff);
					break;
				}
				if( (renamedChild != null && renamedChild.equals(addedGeneralization.getChild().getName())) ||
						(movedChild != null && movedChild.equals(addedGeneralization.getChild().getName()))) {
					UMLGeneralizationDiff generalizationDiff = new UMLGeneralizationDiff(removedGeneralization, addedGeneralization);
					addedGeneralizationIterator.remove();
					removedGeneralizationIterator.remove();
					generalizationDiffList.add(generalizationDiff);
					break;
				}
			}
		}
	}

	public void checkForRealizationChanges() {
		for(Iterator<UMLRealization> removedRealizationIterator = removedRealizations.iterator(); removedRealizationIterator.hasNext();) {
			UMLRealization removedRealization = removedRealizationIterator.next();
			String renamedChild = isRenamedClass(removedRealization.getClient());
			String movedChild = isMovedClass(removedRealization.getClient());
			for(Iterator<UMLRealization> addedRealizationIterator = addedRealizations.iterator(); addedRealizationIterator.hasNext();) {
				UMLRealization addedRealization = addedRealizationIterator.next();
				//String renamedParent = isRenamedClass(removedRealization.getSupplier());
				//String movedParent = isMovedClass(removedRealization.getSupplier());
				if( (renamedChild != null && renamedChild.equals(addedRealization.getClient().getName())) ||
						(movedChild != null && movedChild.equals(addedRealization.getClient().getName()))) {
					UMLRealizationDiff realizationDiff = new UMLRealizationDiff(removedRealization, addedRealization);
					addedRealizationIterator.remove();
					removedRealizationIterator.remove();
					realizationDiffList.add(realizationDiff);
					break;
				}
			}
		}
	}

	private RenamePattern prevalentPattern() {
		Map<RenamePattern, Integer> map = new LinkedHashMap<>();
		for(UMLClassMoveDiff moveDiff : classMoveDiffList) {
			RenamePattern pattern = moveDiff.extractRenamePattern();
			if(pattern != null) {
				if(map.containsKey(pattern)) {
					map.put(pattern, map.get(pattern) + 1);
				}
				else {
					map.put(pattern, 1);
				}
			}
		}
		if(map.size() == 1) {
			return map.keySet().iterator().next();
		}
		return null;
	}

	//whether a class of the rename has a move with more matched members to or from another class with its name,
	//i.e., atan.hpp renamed to core/common.hpp, while common.hpp moved to core/common.hpp matches more members (opencv 547cef4e)
	private boolean betterMoveOfRenamedClass(UMLClassRenameDiff renameDiff, UMLClassMatcher matcher) throws RefactoringMinerTimedOutException {
		UMLClass originalClass = renameDiff.getOriginalClass();
		UMLClass renamedClass = renameDiff.getRenamedClass();
		int renameMatchedMembers = renameDiff.getMatchResult().getMatchedOperations() + renameDiff.getMatchResult().getMatchedAttributes();
		for(UMLClass removedClass : removedClasses) {
			if(!removedClass.equals(originalClass) && removedClass.hasSameNameAndKind(renamedClass) && matchedMembers(matcher.match(removedClass, renamedClass)) > renameMatchedMembers) {
				return true;
			}
		}
		for(UMLClass addedClass : addedClasses) {
			if(!addedClass.equals(renamedClass) && originalClass.hasSameNameAndKind(addedClass) && matchedMembers(matcher.match(originalClass, addedClass)) > renameMatchedMembers) {
				return true;
			}
		}
		return false;
	}

	private static int matchedMembers(MatchResult matchResult) {
		return matchResult.isMatch() ? matchResult.getMatchedOperations() + matchResult.getMatchedAttributes() : 0;
	}

	public void checkForMovedClasses(Set<String> repositoryDirectories, UMLClassMatcher matcher) throws RefactoringMinerTimedOutException {
		if(removedClasses.size() <= addedClasses.size()) {
			for(Iterator<UMLClass> removedClassIterator = removedClasses.iterator(); removedClassIterator.hasNext();) {
				UMLClass removedClass = removedClassIterator.next();
				ClassMoveComparator comparator = new ClassMoveComparator(prevalentPattern());
				TreeSet<UMLClassMoveDiff> diffSet = new TreeSet<UMLClassMoveDiff>(comparator);
				//the tree set keeps only the first of the candidates the comparator ties
				List<UMLClassMoveDiff> candidates = new ArrayList<UMLClassMoveDiff>();
				for(Iterator<UMLClass> addedClassIterator = addedClasses.iterator(); addedClassIterator.hasNext();) {
					UMLClass addedClass = addedClassIterator.next();
					String removedClassSourceFile = removedClass.getSourceFile();
					String removedClassSourceFolder = "";
					if(removedClassSourceFile.contains("/")) {
						removedClassSourceFolder = removedClassSourceFile.substring(0, removedClassSourceFile.lastIndexOf("/"));
					}
					if(!repositoryDirectories.contains(removedClassSourceFolder)) {
						deletedFolderPaths.add(removedClassSourceFolder);
						//add deleted sub-directories
						String subDirectory = new String(removedClassSourceFolder);
						while(subDirectory.contains("/")) {
							subDirectory = subDirectory.substring(0, subDirectory.lastIndexOf("/"));
							if(!repositoryDirectories.contains(subDirectory)) {
								deletedFolderPaths.add(subDirectory);
							}
						}
					}
					MatchResult matchResult = matcher.match(removedClass, addedClass);
					if(matchResult.isMatch() || existingInnerClassMove(removedClass, addedClass)) {
						if(!conflictingMoveOfTopLevelClass(removedClass, addedClass)) {
							UMLClassMoveDiff classMoveDiff = new UMLClassMoveDiff(removedClass, addedClass, this, matchResult);
							diffSet.add(classMoveDiff);
							candidates.add(classMoveDiff);
						}
						else {
							UMLClassMoveDiff classMoveDiff = new UMLClassMoveDiff(removedClass, addedClass, this, matchResult);
							if(!classMoveDiffListToBePostProcessed.contains(classMoveDiff))
								classMoveDiffListToBePostProcessed.add(classMoveDiff);
						}
					}
				}
				if(!diffSet.isEmpty()) {
					UMLClassMoveDiff minClassMoveDiff = tiedCandidateInFileOfMatchingClasses(diffSet.first(), candidates, comparator);
					TreeSet<UMLClassRenameDiff> renameDiffSet = new TreeSet<>();
					if(matcher instanceof UMLClassMatcher.RelaxedMove) {
						renameDiffSet = findRenameMatchesForRemovedClass(removedClass, new UMLClassMatcher.RelaxedRename());
					}
					if(!renameDiffSet.isEmpty() && !(renameDiffSet.first().getOriginalClass().equals(minClassMoveDiff.getOriginalClass()) &&
							renameDiffSet.first().getRenamedClass().equals(minClassMoveDiff.getMovedClass()))) {
						UMLClassRenameDiff minClassRenameDiff = renameDiffSet.first();
						int matchedMembers1 = minClassMoveDiff.getMatchResult().getMatchedOperations() + minClassMoveDiff.getMatchResult().getMatchedAttributes();
						int matchedMembers2 = matchedMembers(minClassRenameDiff, new UMLClassMatcher.RelaxedRename());
						//a class with the same name and only matched members is the counterpart, even if a larger class has more matched members,
						//i.e., magnitude.hpp moved to magnitude.cpp, and not renamed to filter.cpp (opencv 547cef4e)
						if(matchedMembers2 > matchedMembers1 && !minClassMoveDiff.getMatchResult().allMembersMatched() && !betterMoveOfRenamedClass(minClassRenameDiff, matcher)) {
							minClassRenameDiff.process();
							classRenameDiffList.add(minClassRenameDiff);
							addedClasses.remove(minClassRenameDiff.getRenamedClass());
							removedClassIterator.remove();
						}
						else {
							minClassMoveDiff.process();
							classMoveDiffList.add(minClassMoveDiff);
							addedClasses.remove(minClassMoveDiff.getMovedClass());
							removedClassIterator.remove();
						}
					}
					else {
						minClassMoveDiff.process();
						classMoveDiffList.add(minClassMoveDiff);
						addedClasses.remove(minClassMoveDiff.getMovedClass());
						removedClassIterator.remove();
					}
				}
			}
		}
		else {
			for(Iterator<UMLClass> addedClassIterator = addedClasses.iterator(); addedClassIterator.hasNext();) {
				UMLClass addedClass = addedClassIterator.next();
				TreeSet<UMLClassMoveDiff> diffSet = new TreeSet<UMLClassMoveDiff>(new ClassMoveComparator(prevalentPattern()));
				for(Iterator<UMLClass> removedClassIterator = removedClasses.iterator(); removedClassIterator.hasNext();) {
					UMLClass removedClass = removedClassIterator.next();
					String removedClassSourceFile = removedClass.getSourceFile();
					String removedClassSourceFolder = "";
					if(removedClassSourceFile.contains("/")) {
						removedClassSourceFolder = removedClassSourceFile.substring(0, removedClassSourceFile.lastIndexOf("/"));
					}
					if(!repositoryDirectories.contains(removedClassSourceFolder)) {
						deletedFolderPaths.add(removedClassSourceFolder);
						//add deleted sub-directories
						String subDirectory = new String(removedClassSourceFolder);
						while(subDirectory.contains("/")) {
							subDirectory = subDirectory.substring(0, subDirectory.lastIndexOf("/"));
							if(!repositoryDirectories.contains(subDirectory)) {
								deletedFolderPaths.add(subDirectory);
							}
						}
					}
					MatchResult matchResult = matcher.match(removedClass, addedClass);
					if(matchResult.isMatch() || existingInnerClassMove(removedClass, addedClass)) {
						if(!conflictingMoveOfTopLevelClass(removedClass, addedClass)) {
							UMLClassMoveDiff classMoveDiff = new UMLClassMoveDiff(removedClass, addedClass, this, matchResult);
							diffSet.add(classMoveDiff);
						}
						else {
							UMLClassMoveDiff classMoveDiff = new UMLClassMoveDiff(removedClass, addedClass, this, matchResult);
							if(!classMoveDiffListToBePostProcessed.contains(classMoveDiff))
								classMoveDiffListToBePostProcessed.add(classMoveDiff);
						}
					}
				}
				if(!diffSet.isEmpty()) {
					UMLClassMoveDiff minClassMoveDiff = diffSet.first();
					TreeSet<UMLClassRenameDiff> renameDiffSet = new TreeSet<>();
					if(matcher instanceof UMLClassMatcher.RelaxedMove) {
						renameDiffSet = findRenameMatchesForAddedClass(addedClass, new UMLClassMatcher.RelaxedRename());
					}
					if(!renameDiffSet.isEmpty() && !(renameDiffSet.first().getOriginalClass().equals(minClassMoveDiff.getOriginalClass()) &&
							renameDiffSet.first().getRenamedClass().equals(minClassMoveDiff.getMovedClass()))) {
						UMLClassRenameDiff minClassRenameDiff = renameDiffSet.first();
						int matchedMembers1 = minClassMoveDiff.getMatchResult().getMatchedOperations() + minClassMoveDiff.getMatchResult().getMatchedAttributes();
						int matchedMembers2 = matchedMembers(minClassRenameDiff, new UMLClassMatcher.RelaxedRename());
						//a class with the same name and only matched members is the counterpart, even if a larger class has more matched members,
						//i.e., magnitude.hpp moved to magnitude.cpp, and not renamed to filter.cpp (opencv 547cef4e)
						if(matchedMembers2 > matchedMembers1 && !minClassMoveDiff.getMatchResult().allMembersMatched() && !betterMoveOfRenamedClass(minClassRenameDiff, matcher)) {
							minClassRenameDiff.process();
							classRenameDiffList.add(minClassRenameDiff);
							removedClasses.remove(minClassRenameDiff.getOriginalClass());
							addedClassIterator.remove();
						}
						else {
							minClassMoveDiff.process();
							classMoveDiffList.add(minClassMoveDiff);
							removedClasses.remove(minClassMoveDiff.getOriginalClass());
							addedClassIterator.remove();
						}
					}
					else {
						minClassMoveDiff.process();
						classMoveDiffList.add(minClassMoveDiff);
						removedClasses.remove(minClassMoveDiff.getOriginalClass());
						addedClassIterator.remove();
					}
				}
			}
		}

		List<UMLClassMoveDiff> allClassMoves = new ArrayList<UMLClassMoveDiff>(this.classMoveDiffList);
		Collections.sort(allClassMoves);

		for(int i=0; i<allClassMoves.size(); i++) {
			UMLClassMoveDiff classMoveI = allClassMoves.get(i);
			for(int j=i+1; j<allClassMoves.size(); j++) {
				UMLClassMoveDiff classMoveJ = allClassMoves.get(j);
				if(classMoveI.isInnerClassMove(classMoveJ)) {
					innerClassMoveDiffList.add(classMoveJ);
				}
			}
		}
		this.classMoveDiffList.removeAll(innerClassMoveDiffList);
	}

	//among the candidates tied with the first one, the one in the file where the other classes of the file of the removed class are renamed to, i.e., the module of
	//update-bar-renderer.jsx and its MESSAGE move to editing-footer.jsx, where its class UpdateBarRenderer becomes EditingFooter, not to deleting-footer.jsx,
	//which declares the same constants (compass 84110392)
	private UMLClassMoveDiff tiedCandidateInFileOfMatchingClasses(UMLClassMoveDiff first, List<UMLClassMoveDiff> candidates, ClassMoveComparator comparator) throws RefactoringMinerTimedOutException {
		List<UMLClassMoveDiff> tied = new ArrayList<UMLClassMoveDiff>();
		for(UMLClassMoveDiff candidate : candidates) {
			if(!candidate.equals(first) && comparator.compare(first, candidate) == 0) {
				tied.add(candidate);
			}
		}
		if(tied.isEmpty()) {
			return first;
		}
		tied.add(0, first);
		//the files the other removed classes of the file are renamed to
		UMLClass removedClass = first.getOriginalClass();
		Map<String, Integer> renamedClassesPerFile = new LinkedHashMap<String, Integer>();
		for(UMLClass otherRemovedClass : new ArrayList<UMLClass>(removedClasses)) {
			if(!otherRemovedClass.equals(removedClass) && otherRemovedClass.getSourceFile().equals(removedClass.getSourceFile()) && !otherRemovedClass.isModule()) {
				TreeSet<UMLClassRenameDiff> renameDiffSet = findRenameMatchesForRemovedClass(otherRemovedClass, new UMLClassMatcher.Rename());
				if(!renameDiffSet.isEmpty()) {
					renamedClassesPerFile.merge(renameDiffSet.first().getRenamedClass().getSourceFile(), 1, Integer::sum);
				}
			}
		}
		UMLClassMoveDiff best = null;
		int max = 0;
		for(UMLClassMoveDiff candidate : tied) {
			int renamedClasses = renamedClassesPerFile.getOrDefault(candidate.getMovedClass().getSourceFile(), 0);
			if(renamedClasses > max) {
				best = candidate;
				max = renamedClasses;
			}
			else if(renamedClasses == max) {
				best = null;
			}
		}
		return best != null ? best : first;
	}

	private boolean existingInnerClassMove(UMLClass removedClass, UMLClass addedClass) {
		if(removedClass.getNonQualifiedName().equals(addedClass.getNonQualifiedName()) && removedClass.isHeader() == addedClass.isHeader()) {
			for(UMLClassMoveDiff diff : classMoveDiffList) {
				if(diff.getOriginalClassName().startsWith(removedClass.getName() + ".") && diff.getNextClassName().startsWith(addedClass.getName() + ".")) {
					return true;
				}
				//a class moved between the files of the modules, and not to another file whose module name starts with the same name,
				//i.e., token-data.d.TokenLightData moved to token.d.foundry.documents.TokenLightData of token.d.ts, and not to token.ts (pf2e 4a785a63),
				//or another module moved between the folders of the modules with the same file names, i.e., exec.js and input.js of regression/15142
				//moved to misc/yield-sparse-array with output.js (babel 859daa3c)
				if(removedClass.isModule() && removedClass.getName().endsWith(".__module__") && addedClass.isModule() && addedClass.getName().endsWith(".__module__")) {
					if(diff.getOriginalClass().getSourceFile().equals(removedClass.getSourceFile()) && diff.getNextClass().getSourceFile().equals(addedClass.getSourceFile())) {
						return true;
					}
					if(diff.getOriginalClass().isModule() && diff.getNextClass().isModule() && fileName(removedClass.getSourceFile()).equals(fileName(addedClass.getSourceFile())) &&
							folder(diff.getOriginalClass().getSourceFile()).equals(folder(removedClass.getSourceFile())) && folder(diff.getNextClass().getSourceFile()).equals(folder(addedClass.getSourceFile()))) {
						return true;
					}
				}
			}
			if(removedClass.isModule() && addedClass.isModule() && typeAliasMovedBetween(removedClass, addedClass)) {
				return true;
			}
		}
		return false;
	}

	private static String folder(String filePath) {
		return filePath.contains("/") ? filePath.substring(0, filePath.lastIndexOf("/")) : "";
	}

	private static String fileName(String filePath) {
		return filePath.substring(filePath.lastIndexOf("/") + 1);
	}

	//a type alias of the removed module declared only by the added module, like the classes moved between the modules,
	//i.e., export type RunStatus = ... moved from the deleted contract.ts to index.ts (NikolAI pull request 128)
	private boolean typeAliasMovedBetween(UMLClass removedClass, UMLClass addedClass) {
		for(UMLTypeAlias typeAlias : removedClass.getTypeAliasList()) {
			String name = typeAlias.getNonQualifiedName();
			if(declaresTypeAlias(removedClasses, name) == removedClass && declaresTypeAlias(addedClasses, name) == addedClass) {
				return true;
			}
		}
		return false;
	}

	//the only class declaring a type alias with the given name, or null when none or several do
	private static UMLClass declaresTypeAlias(List<UMLClass> classes, String name) {
		UMLClass declaringClass = null;
		for(UMLClass umlClass : classes) {
			for(UMLTypeAlias typeAlias : umlClass.getTypeAliasList()) {
				if(typeAlias.getNonQualifiedName().equals(name)) {
					if(declaringClass != null) {
						return null;
					}
					declaringClass = umlClass;
					break;
				}
			}
		}
		return declaringClass;
	}

	private boolean conflictingMoveOfTopLevelClass(UMLClass removedClass, UMLClass addedClass) {
		if(!removedClass.isTopLevel() && !addedClass.isTopLevel()) {
			//the names of the removed and added classes, collected once instead of searching the classes for the outer classes of each move,
			//which is cubic in the number of classes when thousands of classes move (Azure/azure-sdk-for-java 248f8b76, issue #618)
			Set<String> removedClassNames = null;
			Set<String> addedClassNames = null;
			//check if classMoveDiffList contains already a move for the outer class to a different target
			for(UMLClassMoveDiff diff : classMoveDiffList) {
				if(!diff.getOriginalClass().isTopLevel() && !diff.getMovedClass().isTopLevel()) {
					String prefix1 = diff.getOriginalClassName().substring(0, diff.getOriginalClassName().lastIndexOf("."));
					String prefix2 = diff.getNextClassName().substring(0, diff.getNextClassName().lastIndexOf("."));
					if(removedClassNames == null) {
						removedClassNames = new HashSet<String>();
						for(UMLClass umlClass : removedClasses) {
							removedClassNames.add(umlClass.getName());
						}
						addedClassNames = new HashSet<String>();
						for(UMLClass umlClass : addedClasses) {
							addedClassNames.add(umlClass.getName());
						}
					}
					if(!removedClassNames.contains(prefix1) || !addedClassNames.contains(prefix2))
						continue;
				}
				if((diff.getOriginalClass().getName().startsWith(removedClass.getPackageName() + ".") &&
						!diff.getMovedClass().getName().startsWith(addedClass.getPackageName() + ".")) ||
						(!diff.getOriginalClass().getName().startsWith(removedClass.getPackageName() + ".") &&
								diff.getMovedClass().getName().startsWith(addedClass.getPackageName() + "."))) {
					if(!diff.getMovedClass().isInnerClass(addedClass))
						return true;
				}
				else if((diff.getOriginalClass().getName().equals(removedClass.getPackageName()) &&
						!diff.getMovedClass().getName().equals(addedClass.getPackageName())) ||
						(!diff.getOriginalClass().getName().equals(removedClass.getPackageName()) &&
								diff.getMovedClass().getName().equals(addedClass.getPackageName()))) {
					return true;
				}
			}
		}
		else if(!addedClass.isTopLevel()) {
			for(UMLClassMoveDiff diff : classMoveDiffList) {
				if(!diff.getOriginalClass().getName().startsWith(removedClass.getName()) &&
						diff.getMovedClass().getName().equals(addedClass.getPackageName())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean allEmptyClassDiffs(Set<UMLClassRenameDiff> union) {
		int counter = 0;
		for(UMLClassRenameDiff renameDiff : union) {
			if(renameDiff.getOriginalClass().isEmpty() && renameDiff.getNextClass().isEmpty()) {
				counter++;
			}
		}
		return counter == union.size() && counter > 0;
	}

	//the classes merged into a class match no other added class better, i.e., FakeItem matching MockActor by its constructor, getters and options parameter property,
	//but MockItem by all its members, is renamed to MockItem and not merged with FakeActor into MockActor (pf2e 4a785a63)
	private TreeSet<UMLClassRenameDiff> withoutBetterMatchedOriginalClasses(TreeSet<UMLClassRenameDiff> union, UMLClassMatcher matcher) {
		if(!sameRenamedClass(union)) {
			return union;
		}
		TreeSet<UMLClassRenameDiff> result = new TreeSet<>();
		for(UMLClassRenameDiff renameDiff : union) {
			int matchedMembers = renameDiff.getMatchResult().getMatchedOperations() + renameDiff.getMatchResult().getMatchedAttributes();
			boolean betterMatch = false;
			for(UMLClass addedClass : addedClasses) {
				if(!addedClass.equals(renameDiff.getRenamedClass())) {
					MatchResult matchResult = matcher.match(renameDiff.getOriginalClass(), addedClass);
					if(matchResult.isMatch() && matchResult.getMatchedOperations() + matchResult.getMatchedAttributes() > matchedMembers) {
						betterMatch = true;
						break;
					}
				}
			}
			if(!betterMatch) {
				result.add(renameDiff);
			}
		}
		return result;
	}

	private boolean sameRenamedClass(Set<UMLClassRenameDiff> union) {
		if(union.size() > 1) {
			UMLClass renamedClass = null;
			for(UMLClassRenameDiff renameDiff : union) {
				if(renamedClass == null) {
					renamedClass = renameDiff.getRenamedClass();
				}
				else if(!renamedClass.equals(renameDiff.getRenamedClass())) {
					return false;
				}
			}
			return true;
		}
		return false;
	}

	private boolean sameOriginalClass(Set<UMLClassRenameDiff> union) {
		if(union.size() > 1) {
			UMLClass originalClass = null;
			for(UMLClassRenameDiff renameDiff : union) {
				if(originalClass == null) {
					originalClass = renameDiff.getOriginalClass();
				}
				else if(!originalClass.equals(renameDiff.getOriginalClass())) {
					return false;
				}
			}
			return true;
		}
		return false;
	}

	//the candidates whose original class has the superclass of its renamed class, when some of them have it,
	//i.e., the edge- and level-triggered variants of a test merged into a test with their superclass, but not the tests of other superclasses with identical members
	private TreeSet<UMLClassRenameDiff> withConsistentSuperclass(TreeSet<UMLClassRenameDiff> union) {
		TreeSet<UMLClassRenameDiff> sameSuperclass = new TreeSet<>();
		for(UMLClassRenameDiff renameDiff : union) {
			UMLType superclass = renameDiff.getRenamedClass().getSuperclass();
			if(superclass != null && superclass.equals(renameDiff.getOriginalClass().getSuperclass())) {
				sameSuperclass.add(renameDiff);
			}
		}
		return sameSuperclass.isEmpty() ? union : sameSuperclass;
	}

	private static boolean containsOriginalClass(Set<UMLClassRenameDiff> union, UMLClass originalClass) {
		for(UMLClassRenameDiff renameDiff : union) {
			if(renameDiff.getOriginalClass().equals(originalClass)) {
				return true;
			}
		}
		return false;
	}

	private boolean inheritanceRelationshipBetweenMergedClasses(Set<UMLClassRenameDiff> union) {
		if(union.size() > 1) {
			UMLClass originalClass = null;
			for(UMLClassRenameDiff renameDiff : union) {
				if(originalClass == null) {
					originalClass = renameDiff.getOriginalClass();
				}
				else if(isSubclassOf(originalClass.getName(), renameDiff.getOriginalClass().getName()) ||
						isSubclassOf(renameDiff.getOriginalClass().getName(), originalClass.getName())) {
					return true;
				}
			}
		}
		return false;
	}

	//a class split into classes takes its members apart, so a split class sharing only constructors with the original class is no part of it,
	//i.e., constructor(data: foundry.data.RollTableSource) {...} of FakeRollTable in fake-roll-table.ts and the constructors of the new
	//MockRollTable in roll-table.ts and MockMacro in macro.ts, renamed from FakeMacro in fake-macro.ts (pf2e 4a785a63)
	private static boolean splitClassSharingOnlyConstructors(Set<UMLClassRenameDiff> union) {
		for(UMLClassRenameDiff renameDiff : union) {
			UMLClass originalClass = renameDiff.getOriginalClass();
			UMLClass renamedClass = renameDiff.getRenamedClass();
			if(renameDiff.getMatchResult().getMatchedAttributes() > 0 || !hasConstructor(originalClass) || !hasConstructor(renamedClass)) {
				continue;
			}
			boolean commonMember = false;
			for(UMLOperation operation : originalClass.getOperations()) {
				if(!operation.isConstructor() && renamedClass.getOperations().stream().anyMatch(o -> o.getName().equals(operation.getName()))) {
					commonMember = true;
					break;
				}
			}
			for(UMLAttribute attribute : originalClass.getAttributes()) {
				if(!commonMember && renamedClass.getAttributes().stream().anyMatch(a -> a.getName().equals(attribute.getName()))) {
					commonMember = true;
				}
			}
			if(!commonMember) {
				return true;
			}
		}
		return false;
	}

	private static boolean hasConstructor(UMLClass umlClass) {
		return umlClass.getOperations().stream().anyMatch(UMLOperation::isConstructor);
	}

	private boolean inheritanceRelationshipBetweenSplitClasses(Set<UMLClassRenameDiff> union) {
		if(union.size() > 1) {
			UMLClass renamedClass = null;
			for(UMLClassRenameDiff renameDiff : union) {
				if(renamedClass == null) {
					renamedClass = renameDiff.getRenamedClass();
				}
				else if(isSubclassOf(renamedClass.getName(), renameDiff.getRenamedClass().getName()) ||
						isSubclassOf(renameDiff.getRenamedClass().getName(), renamedClass.getName()) ||
						commonAPIs(renamedClass, renameDiff)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean commonAPIs(UMLClass renamedClass, UMLClassRenameDiff renameDiff) {
		MatchResult matchResult = renamedClass.hasCommonOperationWithTheSameSignature(renameDiff.getRenamedClass());
		if(matchResult.isMatch()) {
			if(matchResult.getIdenticalBodyOperations() == matchResult.getMatchedOperations()) {
				return true;
			}
			if(renamedClass.getSuperclass() != null && renameDiff.getOriginalClass().getSuperclass() != null && renameDiff.getNextClass().getSuperclass() != null) {
				if(renamedClass.getSuperclass().equals(renameDiff.getOriginalClass().getSuperclass()) && !renamedClass.getSuperclass().equals(renameDiff.getNextClass().getSuperclass())) {
					return true;
				}
				else if(!renamedClass.getSuperclass().equals(renameDiff.getOriginalClass().getSuperclass()) && renamedClass.getSuperclass().equals(renameDiff.getNextClass().getSuperclass())) {
					return true;
				}
			}
		}
		return false;
	}

	public void checkForRenamedClasses(UMLClassMatcher matcher) throws RefactoringMinerTimedOutException {
		if(removedClasses.size() <= addedClasses.size()) {
			removedClassesInOuterLoop(matcher);
			if(!partialModel()) {
				Set<UMLClassDiff> classDiffsToBeRemoved = new LinkedHashSet<>();
				Set<UMLClass> removedClassesToBeAdded = new LinkedHashSet<>();
				Set<UMLClass> addedClassesToBeAdded = new LinkedHashSet<>();
				for(UMLClassDiff classDiff : commonClassDiffList) {
					boolean matchFound = false;
					for(UMLClassRenameDiff classRenameDiff : classRenameDiffList) {
						if(classRenameDiff.getNextClass().equals(classDiff.getNextClass())) {
							matchFound = true;
						}
					}
					if(matchFound && !classDiff.getOriginalClass().isModule() && !classDiff.getNextClass().isModule() && classDiff.getRemovedOperations().size() > classDiff.getOperationBodyMapperList().size()) {
						for(Iterator<UMLClass> addedClassIterator = addedClasses.iterator(); addedClassIterator.hasNext();) {
							UMLClass addedClass = addedClassIterator.next();
							if(matcher instanceof UMLClassMatcher.RelaxedRename) {
								Pair<UMLClass, UMLClass> pair = Pair.of(classDiff.getOriginalClass(), addedClass);
								if(processedClassPairs.contains(pair)) {
									continue;
								}
								else {
									processedClassPairs.add(pair);
								}
							}
							MatchResult matchResult = matcher.match(classDiff.getOriginalClass(), addedClass);
							if(matchResult.isMatch()) {
								if(!conflictingMoveOfTopLevelClass(classDiff.getOriginalClass(), addedClass) && !innerClassWithTheSameName(classDiff.getOriginalClass(), addedClass)) {
									UMLClassRenameDiff classRenameDiff = new UMLClassRenameDiff(classDiff.getOriginalClass(), addedClass, this, matchResult);
									if(!classRenameDiff.getOriginalClass().getNonQualifiedName().equals(classRenameDiff.getRenamedClass().getNonQualifiedName())) {
										classRenameDiff.process();
										classRenameDiffList.add(classRenameDiff);
										removedClasses.remove(classRenameDiff.getOriginalClass());
										addedClassIterator.remove();
										classDiffsToBeRemoved.add(classDiff);
										//find the module class that classDiff belongs to
										for(UMLClassDiff diff : commonClassDiffList) {
											if(diff.getOriginalClass().isModule() && diff.getNextClass().isModule() &&
													diff.getOriginalClass().getPackageName().equals(classDiff.getOriginalClass().getPackageName())) {
												if(!removedClasses.contains(diff.getOriginalClass())) {
													removedClassesToBeAdded.add(diff.getOriginalClass());
												}
												if(!addedClasses.contains(diff.getNextClass())) {
													addedClassesToBeAdded.add(diff.getNextClass());
												}
												classDiffsToBeRemoved.add(diff);
											}
										}
									}
								}
							}
						}
					}
				}
				this.commonClassDiffList.removeAll(classDiffsToBeRemoved);
				this.removedClasses.addAll(removedClassesToBeAdded);
				this.addedClasses.addAll(addedClassesToBeAdded);
			}
		}
		else {
			addedClassesInOuterLoop(matcher);
		}

		List<UMLClassMoveDiff> allClassMoves = new ArrayList<UMLClassMoveDiff>(this.classMoveDiffList);
		Collections.sort(allClassMoves);

		for(UMLClassRenameDiff classRename : classRenameDiffList) {
			for(UMLClassMoveDiff classMove : allClassMoves) {
				if(classRename.isInnerClassMove(classMove)) {
					innerClassMoveDiffList.add(classMove);
				}
			}
		}
		this.classMoveDiffList.removeAll(innerClassMoveDiffList);
	}

	//the members of a type alias are its structure, so a type alias sharing its member names equally with two added type aliases of the same size has no counterpart among them,
	//i.e., type Action = { type: 'connected'; connectionInfo: ConnectionInfo } | { type: 'disconnected' } of home.tsx shares type and connectionInfo with both
	//SaveConnectionInfoAction = { type: ActionTypes.SaveConnectionInfo; connectionInfo: ConnectionInfo } and
	//ConnectionAttemptStartAction = { type: ActionTypes.ConnectionAttemptStart; connectionInfo: ConnectionInfo } of connections-store-redux.ts (compass 00209272)
	private boolean ambiguousTypeAliasMatch(TreeSet<UMLClassRenameDiff> diffSet) {
		if(diffSet.isEmpty()) {
			return false;
		}
		UMLClass originalClass = diffSet.first().getOriginalClass();
		UMLClass renamedClass = diffSet.first().getRenamedClass();
		if(!originalClass.isTypeAlias() || !renamedClass.isTypeAlias()) {
			return false;
		}
		Set<String> commonNames = commonAttributeNames(originalClass, renamedClass);
		if(commonNames.isEmpty()) {
			return false;
		}
		for(UMLClass addedClass : addedClasses) {
			if(addedClass != renamedClass && addedClass.isTypeAlias() && addedClass.getAttributes().size() == renamedClass.getAttributes().size() &&
					commonAttributeNames(originalClass, addedClass).equals(commonNames)) {
				return true;
			}
		}
		return false;
	}

	//the names of the attributes of the second class declared also by the first class
	private static Set<String> commonAttributeNames(UMLClass class1, UMLClass class2) {
		Set<String> names1 = new HashSet<String>();
		for(UMLAttribute attribute : class1.getAttributes()) {
			names1.add(attribute.getName());
		}
		Set<String> commonNames = new HashSet<String>();
		for(UMLAttribute attribute : class2.getAttributes()) {
			if(names1.contains(attribute.getName())) {
				commonNames.add(attribute.getName());
			}
		}
		return commonNames;
	}

	//a union type alias split into the types of its members: the added type aliases matching uniquely one member each, i.e., the member
	//{ type: 'oidc-attempt-connect-notify-device-auth'; connectionInfo; verificationUrl; userCode } of Action in connections-store.tsx became
	//OidcNotifyDeviceAuthAction = { type; connectionId; verificationUrl; userCode } of connections-store-redux.ts, while ConnectionAttemptStartAction = { type; connectionInfo }
	//matches the members of 'attempt-connect', 'connection-attempt-succeeded' and others equally (compass 00209272)
	private TreeSet<UMLClassRenameDiff> unionMemberSplit(UMLClass removedClass, TreeSet<UMLClassRenameDiff> diffSet) {
		TreeSet<UMLClassRenameDiff> split = new TreeSet<>();
		if(!removedClass.isTypeAlias() || removedClass.getAttributes().stream().noneMatch(attribute -> attribute.getUnionMember() >= 0)) {
			return split;
		}
		//the added type aliases each member is the unique best counterpart of
		Map<Integer, Set<UMLClass>> typesPerMember = new LinkedHashMap<>();
		for(UMLClass addedClass : addedClasses) {
			if(addedClass.isTypeAlias()) {
				Set<UMLAttribute> memberAttributes = UMLClassRenameDiff.pairableUnionAttributes(removedClass, addedClass);
				if(memberAttributes != null && !memberAttributes.isEmpty()) {
					typesPerMember.computeIfAbsent(memberAttributes.iterator().next().getUnionMember(), k -> new LinkedHashSet<>()).add(addedClass);
				}
			}
		}
		//a member that is the unique best counterpart of several types has no counterpart among them,
		//i.e., the member { type: 'connected'; connectionInfo } of Action in home.tsx for both SaveConnectionInfoAction and ConnectionAttemptStartAction
		for(UMLClassRenameDiff renameDiff : diffSet) {
			if(renameDiff.getOriginalClass().equals(removedClass)) {
				for(Set<UMLClass> types : typesPerMember.values()) {
					if(types.size() == 1 && types.contains(renameDiff.getRenamedClass())) {
						split.add(renameDiff);
					}
				}
			}
		}
		return split;
	}

	private void removedClassesInOuterLoop(UMLClassMatcher matcher) throws RefactoringMinerTimedOutException {
		Set<UMLClass> mergedClassesToBeRemoved = new HashSet<UMLClass>();
		for(Iterator<UMLClass> removedClassIterator = removedClasses.iterator(); removedClassIterator.hasNext();) {
			UMLClass removedClass = removedClassIterator.next();
			TreeSet<UMLClassRenameDiff> diffSet = findRenameMatchesForRemovedClass(removedClass, matcher);
			if(!diffSet.isEmpty()) {
				UMLClassRenameDiff minClassRenameDiff = diffSet.first();
				boolean mergeFound = false;
				boolean splitFound = false;
				boolean conflictFound = false;
				TreeSet<UMLClassRenameDiff> renameDiffSet = findRenameMatchesForAddedClass(minClassRenameDiff.getRenamedClass(), matcher);
				TreeSet<UMLClassRenameDiff> union = new TreeSet<>();
				union.addAll(diffSet);
				if(!minClassRenameDiff.getMatchResult().isPerfect()) {	
					union.addAll(renameDiffSet);
				}
				boolean renameMatcherWithFalseMatchResult = false;
				if(matcher instanceof UMLClassMatcher.Rename) {
					int falseMatch = 0;
					MatchResult previousMatchResult = null;
					for(UMLClassRenameDiff renameDiff : diffSet) {
						if(previousMatchResult == null) {
							previousMatchResult = renameDiff.getMatchResult();
						}
						else if(previousMatchResult.equals(renameDiff.getMatchResult())) {
							continue;
						}
						if(!renameDiff.getMatchResult().isMatch()) {
							falseMatch++;
						}
					}
					if(falseMatch == diffSet.size() && diffSet.size() > 1) {
						renameMatcherWithFalseMatchResult = true;
					}
				}
				if(matcher instanceof UMLClassMatcher.RelaxedRename || renameMatcherWithFalseMatchResult) {
					TreeSet<UMLClassRenameDiff> consistentUnion = withoutBetterMatchedOriginalClasses(withConsistentSuperclass(union), matcher);
					if(!containsOriginalClass(consistentUnion, removedClass)) {
						consistentUnion = new TreeSet<>();
					}
					TreeSet<UMLClassRenameDiff> memberSplit = unionMemberSplit(removedClass, diffSet);
					if(!memberSplit.isEmpty() && !partialModel()) {
						UMLClassSplitDiff splitDiff = new UMLClassSplitDiff(memberSplit);
						classSplitDiffList.add(splitDiff);
						for(UMLClassRenameDiff renameDiff : memberSplit) {
							addedClasses.remove(renameDiff.getRenamedClass());
						}
						mergedClassesToBeRemoved.add(removedClass);
						removedClassIterator.remove();
						splitFound = true;
					}
					else if(sameRenamedClass(consistentUnion) && !inheritanceRelationshipBetweenMergedClasses(consistentUnion) && !partialModel()) {
						UMLClassMergeDiff mergeDiff = new UMLClassMergeDiff(consistentUnion);
						classMergeDiffList.add(mergeDiff);
						for(UMLClassRenameDiff renameDiff : consistentUnion) {
							addedClasses.remove(renameDiff.getRenamedClass());
							mergedClassesToBeRemoved.add(renameDiff.getOriginalClass());
						}
						removedClassIterator.remove();
						mergeFound = true;
					}
					else if(sameOriginalClass(consistentUnion) && !inheritanceRelationshipBetweenSplitClasses(consistentUnion) && !splitClassSharingOnlyConstructors(consistentUnion) && !partialModel()) {
						UMLClassSplitDiff splitDiff = new UMLClassSplitDiff(consistentUnion);
						classSplitDiffList.add(splitDiff);
						for(UMLClassRenameDiff renameDiff : consistentUnion) {
							addedClasses.remove(renameDiff.getRenamedClass());
							mergedClassesToBeRemoved.add(renameDiff.getOriginalClass());
						}
						removedClassIterator.remove();
						splitFound = true;
					}
				}
				else if(matcher instanceof UMLClassMatcher.Rename) {
					if((union.size() > 2 && !allEmptyClassDiffs(union) && sameRenamedClass(union)) || (renameDiffSet.size() > 2 && !allEmptyClassDiffs(renameDiffSet) && sameRenamedClass(renameDiffSet))) {
						for(UMLClassRenameDiff renameDiff : union) {
							addedClasses.remove(renameDiff.getRenamedClass());
							mergedClassesToBeRemoved.add(renameDiff.getOriginalClass());
						}
						removedClassIterator.remove();
						conflictFound = true;
					}
				}
				if(!mergeFound && !splitFound && !conflictFound && !ambiguousTypeAliasMatch(diffSet)) {
					if(!renameDiffSet.isEmpty() && !(renameDiffSet.first().getOriginalClass().equals(minClassRenameDiff.getOriginalClass()) &&
							renameDiffSet.first().getRenamedClass().equals(minClassRenameDiff.getRenamedClass()))) {
						UMLClassRenameDiff minClassRenameDiff2 = renameDiffSet.first();
						int matchedMembers1 = matchedMembers(minClassRenameDiff, matcher);
						int matchedMembers2 = matchedMembers(minClassRenameDiff2, matcher);
						if(matchedMembers2 > matchedMembers1) {
							minClassRenameDiff2.process();
							classRenameDiffList.add(minClassRenameDiff2);
							addedClasses.remove(minClassRenameDiff2.getRenamedClass());
							removedClassIterator.remove();
						}
						else {
							minClassRenameDiff.process();
							classRenameDiffList.add(minClassRenameDiff);
							addedClasses.remove(minClassRenameDiff.getRenamedClass());
							removedClassIterator.remove();
						}
					}
					else {
						minClassRenameDiff.process();
						classRenameDiffList.add(minClassRenameDiff);
						addedClasses.remove(minClassRenameDiff.getRenamedClass());
						removedClassIterator.remove();
					}
				}
			}
		}
		removedClasses.removeAll(mergedClassesToBeRemoved);
	}

	private void addedClassesInOuterLoop(UMLClassMatcher matcher) throws RefactoringMinerTimedOutException {
		Set<UMLClass> renamedAddedClasses = new HashSet<UMLClass>();
		for(Iterator<UMLClass> addedClassIterator = addedClasses.iterator(); addedClassIterator.hasNext();) {
			UMLClass addedClass = addedClassIterator.next();
			if(renamedAddedClasses.contains(addedClass)) {
				continue;
			}
			TreeSet<UMLClassRenameDiff> diffSet = findRenameMatchesForAddedClass(addedClass, matcher);
			if(!diffSet.isEmpty()) {
				UMLClassRenameDiff minClassRenameDiff = diffSet.first();
				boolean mergeFound = false;
				boolean splitFound = false;
				boolean conflictFound = false;
				TreeSet<UMLClassRenameDiff> renameDiffSet = findRenameMatchesForRemovedClass(minClassRenameDiff.getOriginalClass(), matcher);
				TreeSet<UMLClassRenameDiff> union = new TreeSet<>();
				union.addAll(diffSet);
				if(!minClassRenameDiff.getMatchResult().isPerfect()) {
					union.addAll(renameDiffSet);
				}
				if(matcher instanceof UMLClassMatcher.RelaxedRename) {
					TreeSet<UMLClassRenameDiff> consistentUnion = withoutBetterMatchedOriginalClasses(withConsistentSuperclass(union), matcher);
					if(sameRenamedClass(consistentUnion) && !inheritanceRelationshipBetweenMergedClasses(consistentUnion) && !partialModel()) {
						UMLClassMergeDiff mergeDiff = new UMLClassMergeDiff(consistentUnion);
						classMergeDiffList.add(mergeDiff);
						for(UMLClassRenameDiff renameDiff : consistentUnion) {
							removedClasses.remove(renameDiff.getOriginalClass());
						}
						addedClassIterator.remove();
						mergeFound = true;
					}
					else if(sameOriginalClass(consistentUnion) && !inheritanceRelationshipBetweenSplitClasses(consistentUnion) && !splitClassSharingOnlyConstructors(consistentUnion) && !partialModel()) {
						UMLClassSplitDiff splitDiff = new UMLClassSplitDiff(consistentUnion);
						classSplitDiffList.add(splitDiff);
						for(UMLClassRenameDiff renameDiff : consistentUnion) {
							removedClasses.remove(renameDiff.getOriginalClass());
						}
						addedClassIterator.remove();
						splitFound = true;
					}
				}
				else if(matcher instanceof UMLClassMatcher.Rename) {
					if((union.size() > 2 && !allEmptyClassDiffs(union) && sameRenamedClass(union)) || (renameDiffSet.size() > 2 && !allEmptyClassDiffs(renameDiffSet) && sameRenamedClass(renameDiffSet))) {
						for(UMLClassRenameDiff renameDiff : union) {
							removedClasses.remove(renameDiff.getOriginalClass());
						}
						addedClassIterator.remove();
						conflictFound = true;
					}
				}
				if(!mergeFound && !splitFound && !conflictFound && !ambiguousTypeAliasMatch(diffSet)) {
					if(!renameDiffSet.isEmpty() && !(renameDiffSet.first().getOriginalClass().equals(minClassRenameDiff.getOriginalClass()) &&
							renameDiffSet.first().getRenamedClass().equals(minClassRenameDiff.getRenamedClass()))) {
						UMLClassRenameDiff minClassRenameDiff2 = renameDiffSet.first();
						int matchedMembers1 = matchedMembers(minClassRenameDiff, matcher);
						int matchedMembers2 = matchedMembers(minClassRenameDiff2, matcher);
						if(matchedMembers2 > matchedMembers1) {
							minClassRenameDiff2.process();
							classRenameDiffList.add(minClassRenameDiff2);
							removedClasses.remove(minClassRenameDiff2.getOriginalClass());
							addedClassIterator.remove();
						}
						else if(matchedMembers2 == matchedMembers1 && new ClassRenameComparator().compare(minClassRenameDiff2, minClassRenameDiff) < 0) {
							//the removed class is renamed to its best counterpart, an added class with as many matched members and a closer name, and the added class stays,
							//i.e., FakeRollTable to MockRollTable and not to MockMacro, both sharing only their constructors with it (pf2e 4a785a63)
							minClassRenameDiff2.process();
							classRenameDiffList.add(minClassRenameDiff2);
							removedClasses.remove(minClassRenameDiff2.getOriginalClass());
							renamedAddedClasses.add(minClassRenameDiff2.getRenamedClass());
						}
						else {
							minClassRenameDiff.process();
							classRenameDiffList.add(minClassRenameDiff);
							removedClasses.remove(minClassRenameDiff.getOriginalClass());
							addedClassIterator.remove();
						}
					}
					else {
						minClassRenameDiff.process();
						classRenameDiffList.add(minClassRenameDiff);
						removedClasses.remove(minClassRenameDiff.getOriginalClass());
						addedClassIterator.remove();
					}
				}
			}
		}
		addedClasses.removeAll(renamedAddedClasses);
	}

	private TreeSet<UMLClassRenameDiff> findRenameMatchesForRemovedClass(UMLClass removedClass, UMLClassMatcher matcher) {
		TreeSet<UMLClassRenameDiff> diffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
		for(Iterator<UMLClass> addedClassIterator = addedClasses.iterator(); addedClassIterator.hasNext();) {
			UMLClass addedClass = addedClassIterator.next();
			if(matcher instanceof UMLClassMatcher.RelaxedRename) {
				Pair<UMLClass, UMLClass> pair = Pair.of(removedClass, addedClass);
				if(processedClassPairs.contains(pair)) {
					continue;
				}
				else {
					processedClassPairs.add(pair);
				}
			}
			int matchingMovedInnerClasses = 0;
			MatchResult matchResult = matcher.match(removedClass, addedClass);
			if((addedClass.getAttributes().size() == 0 && addedClass.getOperations().size() == 0 &&
					removedClass.getAttributes().size() == 0 && removedClass.getOperations().size() == 0) || 
					matchResult.getMatchedOperations() >= 10) {
				matchingMovedInnerClasses = matchingMovedInnerClasses(removedClass, addedClass);
			}
			if((matchResult.isMatch() || matchingMovedInnerClasses > 0) && !onlyRetypedTypeAliasMembers(removedClass, addedClass)) {
				if(!conflictingMoveOfTopLevelClass(removedClass, addedClass) && !innerClassWithTheSameName(removedClass, addedClass) && !partsOfExistingClasses(removedClass, addedClass)) {
					UMLClassRenameDiff classRenameDiff = new UMLClassRenameDiff(removedClass, addedClass, this, matchResult);
					boolean renamedTypeScriptModule = PathFileUtils.isTypeScriptFile(classRenameDiff.getOriginalClass().getSourceFile()) && classRenameDiff.getOriginalClass().isModule() && !classRenameDiff.getOriginalClass().getPackageName().equals(classRenameDiff.getRenamedClass().getPackageName());
					if(!classRenameDiff.getOriginalClass().getNonQualifiedName().equals(classRenameDiff.getRenamedClass().getNonQualifiedName()) ||
							renamedTypeScriptModule) {
						diffSet.add(classRenameDiff);
					}
				}
			}
			else if(matchResult.getMatchedAttributes() > 0 && matchResult.getMatchedOperations() > 0 && removedClass.identicalMultiLineBlockComments(addedClass) &&
					!conflictingMoveOfTopLevelClass(removedClass, addedClass) && !innerClassWithTheSameName(removedClass, addedClass) && !partsOfExistingClasses(removedClass, addedClass)) {
				UMLClassRenameDiff classRenameDiff = new UMLClassRenameDiff(removedClass, addedClass, this, matchResult);
				boolean renamedTypeScriptModule = PathFileUtils.isTypeScriptFile(classRenameDiff.getOriginalClass().getSourceFile()) && classRenameDiff.getOriginalClass().isModule() && !classRenameDiff.getOriginalClass().getPackageName().equals(classRenameDiff.getRenamedClass().getPackageName());
				if(!classRenameDiff.getOriginalClass().getNonQualifiedName().equals(classRenameDiff.getRenamedClass().getNonQualifiedName()) ||
						renamedTypeScriptModule) {
					diffSet.add(classRenameDiff);
				}
			}
		}
		if(!partialModel()) {
			//include classes from commonClassDiff
			UMLType superType1 = removedClass.getSuperclass();
			for(UMLClassDiff classDiff : commonClassDiffList) {
				UMLType superType2 = classDiff.getNewSuperclass();
				boolean sameSuperType = superType1 != null && superType2 != null && superType1.equalClassType(superType2);
				//an unchanged class was neither renamed nor split, i.e., the type alias AtlasSignInCancelAction = { type: AtlasSignInActions.Cancel } of compass 63036d30,
				//and a class without added members received none of the removed class, i.e., the type alias ConnectedConnectionTreeItem of tree-data.ts,
				//whose only change is the type of connectionStatus, was not split from the removed type Action of connections-store.tsx (compass 00209272)
				boolean addedMembers = !classDiff.getAddedOperations().isEmpty() || !classDiff.getAddedAttributes().isEmpty();
				if(!sameSuperType && !classDiff.getOriginalClass().isModule() && !classDiff.getNextClass().isModule() && !classDiff.isEmpty() &&
						((addedMembers && classDiff.getAddedOperations().size() >= classDiff.getOperationBodyMapperList().size()) || betterMatchThanCounterpart(removedClass, classDiff.getNextClass(), classDiff.getOriginalClass(), matcher))) {
					if(matcher instanceof UMLClassMatcher.RelaxedRename) {
						Pair<UMLClass, UMLClass> pair = Pair.of(removedClass, classDiff.getNextClass());
						if(processedClassPairs.contains(pair)) {
							continue;
						}
						else {
							processedClassPairs.add(pair);
						}
					}
					MatchResult matchResult = matcher.match(removedClass, classDiff.getNextClass());
					if(matchResult.isMatch()) {
						if(!conflictingMoveOfTopLevelClass(removedClass, classDiff.getNextClass()) && !innerClassWithTheSameName(removedClass, classDiff.getNextClass())) {
							UMLClassRenameDiff classRenameDiff = new UMLClassRenameDiff(removedClass, classDiff.getNextClass(), this, matchResult);
							if(!classRenameDiff.getOriginalClass().getNonQualifiedName().equals(classRenameDiff.getRenamedClass().getNonQualifiedName())) {
								diffSet.add(classRenameDiff);
							}
						}
					}
				}
			}
		}
		if(matcher instanceof UMLClassMatcher.Rename && matchedOnlyByOperationNames(diffSet)) {
			TreeSet<UMLClassRenameDiff> identicalBodyDiffSet = findRenameMatchesWithIdenticalBodies(List.of(removedClass), addedClasses);
			if(!identicalBodyDiffSet.isEmpty()) {
				return identicalBodyDiffSet;
			}
		}
		TreeSet<UMLClassRenameDiff> optimized = optimize(diffSet);
		if(optimized.size() == 1) {
			return optimized;
		}
		return diffSet;
	}

	//the members a class existing in both versions shares with its rename counterpart are evidence of the rename only if the class lost them (or gained them),
	//i.e., the Shadow Priest AlwaysBeCasting keeps suggestionThresholds, suggestions and statisticOrder, which it shares with the added MoonfireUptime,
	//so the removed Moonfire, which shares statistic with MoonfireUptime, is the one renamed to it (WoWAnalyzer e8229fdf, issue #1257)
	private int matchedMembers(UMLClassRenameDiff renameDiff, UMLClassMatcher matcher) {
		MatchResult matchResult = renameDiff.getMatchResult();
		int matchedMembers = matchResult.getMatchedOperations() + matchResult.getMatchedAttributes();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			MatchResult keptMatchResult = null;
			if(classDiff.getOriginalClass() == renameDiff.getOriginalClass()) {
				keptMatchResult = matcher.match(classDiff.getNextClass(), renameDiff.getRenamedClass());
			}
			else if(classDiff.getNextClass() == renameDiff.getRenamedClass()) {
				keptMatchResult = matcher.match(renameDiff.getOriginalClass(), classDiff.getOriginalClass());
			}
			if(keptMatchResult != null) {
				return Math.max(0, matchedMembers - (keptMatchResult.getMatchedOperations() + keptMatchResult.getMatchedAttributes()));
			}
		}
		return matchedMembers;
	}

	//a class matches a version of a class with the same name better than the other version of that class does, i.e., the removed npjdist.JointDistribution
	//matches the new npdist.Distribution it became better than the old npdist.Distribution, which became npscalardist.ScalarDistribution
	private static boolean betterMatchThanCounterpart(UMLClass umlClass, UMLClass version, UMLClass otherVersion, UMLClassMatcher matcher) {
		MatchResult classMatch = matcher.match(umlClass, version);
		if(!classMatch.isMatch()) {
			return false;
		}
		MatchResult counterpartMatch = matcher.match(otherVersion, version);
		return classMatch.getMatchedOperations() + classMatch.getMatchedAttributes() > counterpartMatch.getMatchedOperations() + counterpartMatch.getMatchedAttributes();
	}

	//the members of a type alias are its structure, so two type aliases whose members with the same name all have different types share only member names,
	//i.e., type: 'update-namespace' and namespace: Namespace of type Action in home.tsx, and type: WorkspacesActions.FetchCollectionTabInfo and namespace: string
	//of the new type FetchCollectionInfoAction in workspaces.ts, or type: 'enable-editing-connection-string' of the removed type Action in connection-string-input.tsx
	//and type: 'update-connection-string' of the new interface UpdateConnectionStringAction in use-connect-form.ts (compass 199d4255);
	//so do two interfaces sharing no method, i.e., interface TableResult { readonly parent: RollTable | null; } and the new
	//interface CanvasDocument extends ClientDocument { readonly parent: ClientBaseScene | null; hidden?: boolean; } (pf2e 4a785a63)
	private static boolean onlyRetypedTypeAliasMembers(UMLClass typeAlias1, UMLClass typeAlias2) {
		if(!(typeAlias1.isTypeAlias() || typeAlias1.isInterface()) || !(typeAlias2.isTypeAlias() || typeAlias2.isInterface())) {
			return false;
		}
		for(UMLOperation operation1 : typeAlias1.getOperations()) {
			for(UMLOperation operation2 : typeAlias2.getOperations()) {
				if(operation1.getName().equals(operation2.getName())) {
					return false;
				}
			}
		}
		boolean sameName = false;
		for(UMLAttribute attribute1 : typeAlias1.getAttributes()) {
			for(UMLAttribute attribute2 : typeAlias2.getAttributes()) {
				if(attribute1.getName().equals(attribute2.getName())) {
					if(attribute1.getType().equals(attribute2.getType())) {
						return false;
					}
					sameName = true;
				}
			}
		}
		return sameName;
	}

	private TreeSet<UMLClassRenameDiff> findRenameMatchesForAddedClass(UMLClass addedClass, UMLClassMatcher matcher) {
		TreeSet<UMLClassRenameDiff> diffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
		for(Iterator<UMLClass> removedClassIterator = removedClasses.iterator(); removedClassIterator.hasNext();) {
			UMLClass removedClass = removedClassIterator.next();
			if(matcher instanceof UMLClassMatcher.RelaxedRename) {
				Pair<UMLClass, UMLClass> pair = Pair.of(removedClass, addedClass);
				if(processedClassPairs.contains(pair)) {
					continue;
				}
				else {
					processedClassPairs.add(pair);
				}
			}
			int matchingMovedInnerClasses = 0;
			MatchResult matchResult = matcher.match(removedClass, addedClass);
			if((addedClass.getAttributes().size() == 0 && addedClass.getOperations().size() == 0 &&
					removedClass.getAttributes().size() == 0 && removedClass.getOperations().size() == 0) || 
					matchResult.getMatchedOperations() >= 10) {
				matchingMovedInnerClasses = matchingMovedInnerClasses(removedClass, addedClass);
			}
			if((matchResult.isMatch() || matchingMovedInnerClasses > 0) && !onlyRetypedTypeAliasMembers(removedClass, addedClass)) {
				if(!conflictingMoveOfTopLevelClass(removedClass, addedClass) && !innerClassWithTheSameName(removedClass, addedClass) && !partsOfExistingClasses(removedClass, addedClass)) {
					UMLClassRenameDiff classRenameDiff = new UMLClassRenameDiff(removedClass, addedClass, this, matchResult);
					boolean renamedTypeScriptModule = PathFileUtils.isTypeScriptFile(classRenameDiff.getOriginalClass().getSourceFile()) && classRenameDiff.getOriginalClass().isModule() && !classRenameDiff.getOriginalClass().getPackageName().equals(classRenameDiff.getRenamedClass().getPackageName());
					if(!classRenameDiff.getOriginalClass().getNonQualifiedName().equals(classRenameDiff.getRenamedClass().getNonQualifiedName()) ||
							renamedTypeScriptModule) {
						diffSet.add(classRenameDiff);
					}
				}
			}
		}
		if(!partialModel()) {
			//include classes from commonClassDiff
			UMLType superType2 = addedClass.getSuperclass();
			for(UMLClassDiff classDiff : commonClassDiffList) {
				UMLType superType1 = classDiff.getOldSuperclass();
				boolean sameSuperType = superType1 != null && superType2 != null && superType1.equalClassType(superType2);
				//an unchanged class was neither renamed nor split, i.e., the type alias AtlasSignInCancelAction = { type: AtlasSignInActions.Cancel } of compass 63036d30
				//a class extending the added class had the added class extracted as its parent, i.e., interface Database extends DatabaseProps of compass 63036d30
				if(!sameSuperType && !classDiff.getOriginalClass().isModule() && !classDiff.getNextClass().isModule() && !classDiff.isEmpty() && !classDiff.getNextClass().isSubTypeOf(addedClass) &&
						(classDiff.getRemovedOperations().size() > classDiff.getOperationBodyMapperList().size() ||
								(betterMatchThanCounterpart(addedClass, classDiff.getOriginalClass(), classDiff.getNextClass(), matcher) && !onlyRetypedTypeAliasMembers(classDiff.getOriginalClass(), addedClass)))) {
					if(matcher instanceof UMLClassMatcher.RelaxedRename) {
						Pair<UMLClass, UMLClass> pair = Pair.of(classDiff.getOriginalClass(), addedClass);
						if(processedClassPairs.contains(pair)) {
							continue;
						}
						else {
							processedClassPairs.add(pair);
						}
					}
					MatchResult matchResult = matcher.match(classDiff.getOriginalClass(), addedClass);
					if(matchResult.isMatch()) {
						if(!conflictingMoveOfTopLevelClass(classDiff.getOriginalClass(), addedClass) && !innerClassWithTheSameName(classDiff.getOriginalClass(), addedClass)) {
							UMLClassRenameDiff classRenameDiff = new UMLClassRenameDiff(classDiff.getOriginalClass(), addedClass, this, matchResult);
							if(!classRenameDiff.getOriginalClass().getNonQualifiedName().equals(classRenameDiff.getRenamedClass().getNonQualifiedName())) {
								diffSet.add(classRenameDiff);
							}
						}
					}
				}
			}
		}
		if(matcher instanceof UMLClassMatcher.Rename && matchedOnlyByOperationNames(diffSet)) {
			TreeSet<UMLClassRenameDiff> identicalBodyDiffSet = findRenameMatchesWithIdenticalBodies(removedClasses, List.of(addedClass));
			if(!identicalBodyDiffSet.isEmpty()) {
				return identicalBodyDiffSet;
			}
		}
		TreeSet<UMLClassRenameDiff> optimized = optimize(diffSet);
		if(optimized.size() == 1) {
			return optimized;
		}
		return diffSet;
	}

	//the classes share only the names of their operations, and no attribute or operation body
	private static boolean matchedOnlyByOperationNames(TreeSet<UMLClassRenameDiff> diffSet) {
		for(UMLClassRenameDiff renameDiff : diffSet) {
			MatchResult matchResult = renameDiff.getMatchResult();
			if(matchResult.getMatchedOperations() == 0 || matchResult.getMatchedAttributes() > 0 || renameDiff.getOriginalClass().hasCommonOperationBody(renameDiff.getRenamedClass())) {
				return false;
			}
		}
		return !diffSet.isEmpty();
	}

	//the classes whose operations are identical except for their names, i.e., class InjectRemoveCrosshair { static void Prefix(CrosshairGuiLayer __instance) { __instance.HideAllCrosshairs(); } }
	//became InjectRemoveCrosshairDot, whose only change is Prefix -> Postfix, and not InjectAimSpreadInVR { static void Prefix(BulletWeapon __instance) { __instance.FPItemHolder.ItemAimTrigger = true; } }
	private TreeSet<UMLClassRenameDiff> findRenameMatchesWithIdenticalBodies(List<UMLClass> removedClasses, List<UMLClass> addedClasses) {
		UMLClassMatcher matcher = new UMLClassMatcher.IdenticalBodyRename();
		TreeSet<UMLClassRenameDiff> diffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
		for(UMLClass removedClass : removedClasses) {
			for(UMLClass addedClass : addedClasses) {
				MatchResult matchResult = matcher.match(removedClass, addedClass);
				if(matchResult.isMatch() && !conflictingMoveOfTopLevelClass(removedClass, addedClass) && !innerClassWithTheSameName(removedClass, addedClass) && !partsOfExistingClasses(removedClass, addedClass)) {
					diffSet.add(new UMLClassRenameDiff(removedClass, addedClass, this, matchResult));
				}
			}
		}
		return diffSet;
	}

	private TreeSet<UMLClassRenameDiff> optimize(TreeSet<UMLClassRenameDiff> diffSet) {
		if(diffSet.size() > 1) {
			TreeSet<UMLClassRenameDiff> identicalBodyDiffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
			TreeSet<UMLClassRenameDiff> identicalAnonymousDeclarationDiffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
			TreeSet<UMLClassRenameDiff> identicalStatementDiffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
			TreeSet<UMLClassRenameDiff> identicalSignatureDiffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
			TreeSet<UMLClassRenameDiff> identicalPackageDeclarationDocDiffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
			TreeMap<Integer, TreeSet<UMLClassRenameDiff>> matchingStatementMap = new TreeMap<Integer, TreeSet<UMLClassRenameDiff>>();
			TreeMap<Integer, TreeSet<UMLClassRenameDiff>> identicalMethodMap = new TreeMap<Integer, TreeSet<UMLClassRenameDiff>>();
			TreeMap<Integer, TreeSet<UMLClassRenameDiff>> identicalCompanionMap = new TreeMap<Integer, TreeSet<UMLClassRenameDiff>>();
			for(UMLClassRenameDiff diff : diffSet) {
				if(diff.getOriginalClass().getPackageDeclarationJavadoc() != null && diff.getNextClass().getPackageDeclarationJavadoc() != null) {
					if(diff.getOriginalClass().getPackageDeclarationJavadoc().getFullText().equals(diff.getNextClass().getPackageDeclarationJavadoc().getFullText())) {
						identicalPackageDeclarationDocDiffSet.add(diff);
					}
				}
				if(diff.getOriginalClass().getPackageDeclarationComments().size() > 0 && diff.getNextClass().getPackageDeclarationComments().size() > 0) {
					if(diff.getOriginalClass().getPackageDeclarationComments().get(0).getFullText().equals(diff.getNextClass().getPackageDeclarationComments().get(0).getFullText())) {
						identicalPackageDeclarationDocDiffSet.add(diff);
					}
				}
				List<UMLOperation> operations1 = diff.getOriginalClass().getOperations();
				List<UMLOperation> operations2 = diff.getNextClass().getOperations();
				int identicalBodies = 0;
				int identicalSignatures = 0;
				int identicalStatementSignatures = 0;
				int totalStatements = 0;
				int matchingStatements = 0;
				int operationsWithIdenticalAnonymousDeclarations = 0;
				if(operations1.size() == operations2.size()) {
					for(int i=0; i<operations1.size(); i++) {
						UMLOperation op1 = operations1.get(i);
						UMLOperation op2 = operations2.get(i);
						if(op1.getBodyHashCode() == op2.getBodyHashCode()) {
							identicalBodies++;
							if(op1.getBody() != null && op2.getBody() != null) {
								List<AbstractStatement> statements1 = op1.getBody().getCompositeStatement().getAllStatements();
								List<AbstractStatement> statements2 = op2.getBody().getCompositeStatement().getAllStatements();
								if(statements1.size() == statements2.size()) {
									totalStatements += statements1.size();
									for(int j=0; j<statements1.size(); j++) {
										AbstractStatement statement1 = statements1.get(j);
										AbstractStatement statement2 = statements2.get(j);
										String actualSignature1 = statement1.getActualSignature();
										String actualSignature2 = statement2.getActualSignature();
										if(actualSignature1 != null && actualSignature2 != null && actualSignature1.equals(actualSignature2)) {
											identicalStatementSignatures++;
										}
									}
								}
							}
						}
						else if(op1.getBody() != null && op2.getBody() != null) {
							List<String> rep1 = op1.getBody().stringRepresentation();
							List<String> rep2 = op2.getBody().stringRepresentation();
							if(rep1.containsAll(rep2) || rep2.containsAll(rep1)) {
								matchingStatements += Math.min(rep1.size(), rep2.size());
							}
							else if(rep1.size() == rep2.size()) {
								List<AbstractStatement> statements1 = op1.getBody().getCompositeStatement().getAllStatements();
								List<AbstractStatement> statements2 = op2.getBody().getCompositeStatement().getAllStatements();
								if(statements1.size() == statements2.size()) {
									for(int j=0; j<statements1.size(); j++) {
										AbstractStatement statement1 = statements1.get(j);
										AbstractStatement statement2 = statements2.get(j);
										String actualSignature1 = statement1.getActualSignature();
										String actualSignature2 = statement2.getActualSignature();
										if(actualSignature1 != null && actualSignature2 != null && actualSignature1.equals(actualSignature2)) {
											matchingStatements++;
										}
									}
								}
							}
							List<AnonymousClassDeclarationObject> anonymousList1 =  op1.getBody().getAllAnonymousClassDeclarations();
							List<AnonymousClassDeclarationObject> anonymousList2 =  op2.getBody().getAllAnonymousClassDeclarations();
							int identicalAnonymousDeclarations = 0;
							if(anonymousList1.size() == anonymousList2.size() && anonymousList1.size() > 0) {
								for(int j=0; j<anonymousList1.size(); j++) {
									AnonymousClassDeclarationObject anonymous1 = anonymousList1.get(j);
									AnonymousClassDeclarationObject anonymous2 = anonymousList2.get(j);
									if(anonymous1.toString().equals(anonymous2.toString())) {
										identicalAnonymousDeclarations++;
									}
								}
							}
							if(identicalAnonymousDeclarations == anonymousList1.size() && anonymousList1.size() > 0) {
								operationsWithIdenticalAnonymousDeclarations++;
							}
						}
						String actualSignature1 = op1.getActualSignature();
						String actualSignature2 = op2.getActualSignature();
						if(actualSignature1 != null && actualSignature2 != null && actualSignature1.equals(actualSignature2)) {
							identicalSignatures++;
						}
					}
					if(matchingStatementMap.containsKey(matchingStatements)) {
						matchingStatementMap.get(matchingStatements).add(diff);
					}
					else {
						TreeSet<UMLClassRenameDiff> set = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
						set.add(diff);
						matchingStatementMap.put(matchingStatements, set);
					}
				}
				else {
					int count = diff.getMatchResult().getIdenticalBodyOperations();
					if(identicalMethodMap.containsKey(count)) {
						identicalMethodMap.get(count).add(diff);
					}
					else {
						TreeSet<UMLClassRenameDiff> set = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
						set.add(diff);
						identicalMethodMap.put(count, set);
					}
				}
				int count = diff.getMatchResult().getMatchedCompanions();
				if(identicalCompanionMap.containsKey(count)) {
					identicalCompanionMap.get(count).add(diff);
				}
				else {
					TreeSet<UMLClassRenameDiff> set = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
					set.add(diff);
					identicalCompanionMap.put(count, set);
				}
				if(identicalBodies == operations1.size()) {
					identicalBodyDiffSet.add(diff);
				}
				if(totalStatements > 0 && totalStatements == identicalStatementSignatures) {
					identicalStatementDiffSet.add(diff);
				}
				if(identicalSignatures == operations1.size()) {
					identicalSignatureDiffSet.add(diff);
				}
				if(operationsWithIdenticalAnonymousDeclarations == operations1.size()) {
					identicalAnonymousDeclarationDiffSet.add(diff);
				}
			}
			if(identicalBodyDiffSet.size() == 1) {
				return identicalBodyDiffSet;
			}
			else if(identicalBodyDiffSet.size() < diffSet.size() && identicalStatementDiffSet.size() == 1) {
				return identicalStatementDiffSet;
			}
			if(identicalSignatureDiffSet.size() == 1) {
				return identicalSignatureDiffSet;
			}
			if(identicalPackageDeclarationDocDiffSet.size() == 1) {
				return identicalPackageDeclarationDocDiffSet;
			}
			if(identicalAnonymousDeclarationDiffSet.size() == 1) {
				return identicalAnonymousDeclarationDiffSet;
			}
			Map.Entry<Integer, TreeSet<UMLClassRenameDiff>> entry = identicalCompanionMap.lastEntry();
			if(entry != null && entry.getKey() > 0 && identicalCompanionMap.firstEntry().getKey() == 0 && entry.getValue().size() == 1) {
				return entry.getValue();
			}
			entry = identicalMethodMap.lastEntry();
			Map.Entry<Integer, TreeSet<UMLClassRenameDiff>> firstEntry = identicalMethodMap.firstEntry();
			if(entry != null && entry.getKey() > 0 && firstEntry.getKey() == 0 && entry.getValue().size() == 1) {
				return entry.getValue();
			}
			entry = matchingStatementMap.lastEntry();
			if(entry != null && entry.getKey() > 0 && entry.getValue().size() == 1) {
				return entry.getValue();
			}
		}
		return diffSet;
	}

	private boolean innerClassWithTheSameName(UMLClass removedClass, UMLClass addedClass) {
		if(!removedClass.isTopLevel() && !addedClass.isTopLevel()) {
			String removedClassName = removedClass.getName();
			String removedName = removedClassName.substring(removedClassName.lastIndexOf(".")+1, removedClassName.length());
			String addedClassName = addedClass.getName();
			String addedName = addedClassName.substring(addedClassName.lastIndexOf(".")+1, addedClassName.length());
			if(removedName.equals(addedName)) {
				return true;
			}
		}
		return false;
	}

	public void inferClassRenameBasedOnFilePaths(UMLClassMatcher matcher) throws RefactoringMinerTimedOutException {
		Set<UMLClassRenameDiff> diffsToBeAdded = new LinkedHashSet<UMLClassRenameDiff>();
		Set<UMLClass> addedClassesToBeRemoved = new LinkedHashSet<UMLClass>();
		Set<UMLClass> removedClassesToBeRemoved = new LinkedHashSet<UMLClass>();
		for(Iterator<UMLClass> removedClassIterator = removedClasses.iterator(); removedClassIterator.hasNext();) {
			UMLClass removedClass = removedClassIterator.next();
			String removedClassFilePath = removedClass.getSourceFile();
			TreeSet<UMLClassRenameDiff> diffSet = new TreeSet<UMLClassRenameDiff>(new ClassRenameComparator());
			UMLClassRenameDiff promotedDiff = null;
			for(Iterator<UMLClass> addedClassIterator = addedClasses.iterator(); addedClassIterator.hasNext();) {
				UMLClass addedClass = addedClassIterator.next();
				String addedClassFilePath = addedClass.getSourceFile();
				for(UMLClassRenameDiff classRenameDiff : classRenameDiffList) {
					Map<String, String> renameHint = new LinkedHashMap<String, String>();
					if(!classRenameDiff.getOriginalClass().isTopLevel() && !classRenameDiff.getNextClass().isTopLevel()) {
						String outerClassName = classRenameDiff.getNextClassName().substring(0, classRenameDiff.getNextClassName().lastIndexOf("."));
						UMLClassBaseDiff outerClassDiff = getUMLClassDiff(outerClassName);
						if(outerClassDiff != null) {
							for(Refactoring r : outerClassDiff.getRefactoringsBeforePostProcessing()) {
								if(r instanceof ExtractOperationRefactoring) {
									ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
									for(String key : extract.getParameterToArgumentMap().keySet()) {
										String value = extract.getParameterToArgumentMap().get(key);
										if(value.endsWith(".class")) {
											for(Replacement replacement : extract.getReplacements()) {
												if(replacement.getAfter().equals(value)) {
													String before = replacement.getBefore();
													if(replacement.getBefore().endsWith(".class")) {
														before = replacement.getBefore().substring(0, replacement.getBefore().length()-6);
													}
													String after = value.substring(0, value.length()-6);
													renameHint.put(before, after);
												}
											}
										}
									}
								}
							}
						}
					}
					if(classRenameDiff.getOriginalClass().getSourceFile().equals(removedClassFilePath) &&
							classRenameDiff.getNextClass().getSourceFile().equals(addedClassFilePath)) {
						MatchResult matchResult = matcher.match(removedClass, addedClass);
						if(matchResult.getMatchedOperations() > 0 || matchResult.getMatchedAttributes() > 0) {
							UMLClassRenameDiff newClassRenameDiff = new UMLClassRenameDiff(removedClass, addedClass, this, matchResult);
							diffSet.add(newClassRenameDiff);
							for(String key : renameHint.keySet()) {
								if(removedClass.getName().endsWith(key) && addedClass.getName().endsWith(renameHint.get(key))) {
									promotedDiff = newClassRenameDiff;
									break;
								}
							}
						}
					}
				}
			}
			if(diffSet.size() > 0) {
				UMLClassRenameDiff first = promotedDiff != null ? promotedDiff : diffSet.first();
				diffsToBeAdded.add(first);
				first.process();
				addedClassesToBeRemoved.add(first.getNextClass());
				removedClassesToBeRemoved.add(first.getOriginalClass());
			}
		}
		classRenameDiffList.addAll(diffsToBeAdded);
		removedClasses.removeAll(removedClassesToBeRemoved);
		addedClasses.removeAll(addedClassesToBeRemoved);
	}

	//a removed class renamed like other classes of the commit between the same folders to the only added class with that name, sharing members with it,
	//i.e., FakeMacro of tests/fakes/fake-macro.ts renamed to MockMacro of tests/fakes/macro.ts, like FakeActor to MockActor and FakeItem to MockItem,
	//sharing only its constructor, as _data and get data() changed to _source (pf2e 4a785a63)
	public void inferClassRenameBasedOnRenamePatterns(UMLClassMatcher matcher) throws RefactoringMinerTimedOutException {
		Set<List<Object>> patterns = new HashSet<List<Object>>();
		for(UMLClassRenameDiff classRenameDiff : classRenameDiffList) {
			List<Object> pattern = renamePatternBetweenFolders(classRenameDiff.getOriginalClass(), classRenameDiff.getRenamedClass());
			if(pattern != null) {
				patterns.add(pattern);
			}
		}
		if(patterns.isEmpty()) {
			return;
		}
		Set<UMLClassRenameDiff> diffsToBeAdded = new LinkedHashSet<UMLClassRenameDiff>();
		Set<UMLClass> addedClassesToBeRemoved = new LinkedHashSet<UMLClass>();
		for(UMLClass removedClass : removedClasses) {
			if(removedClass.isModule()) {
				continue;
			}
			UMLClassRenameDiff candidate = null;
			int candidates = 0;
			for(UMLClass addedClass : addedClasses) {
				if(addedClass.isModule() || addedClassesToBeRemoved.contains(addedClass) || !removedClass.hasSameKind(addedClass) ||
						!patterns.contains(renamePatternBetweenFolders(removedClass, addedClass))) {
					continue;
				}
				candidates++;
				MatchResult matchResult = matcher.match(removedClass, addedClass);
				if(matchResult.getMatchedOperations() > 0 || matchResult.getMatchedAttributes() > 0) {
					candidate = new UMLClassRenameDiff(removedClass, addedClass, this, matchResult);
				}
			}
			if(candidates == 1 && candidate != null) {
				candidate.process();
				diffsToBeAdded.add(candidate);
				addedClassesToBeRemoved.add(candidate.getRenamedClass());
			}
		}
		classRenameDiffList.addAll(diffsToBeAdded);
		for(UMLClassRenameDiff diff : diffsToBeAdded) {
			removedClasses.remove(diff.getOriginalClass());
		}
		addedClasses.removeAll(addedClassesToBeRemoved);
	}

	//the name pattern of two classes with the folders of their files, i.e., Fake -> Mock between tests/fakes and tests/fakes
	private static List<Object> renamePatternBetweenFolders(UMLClass originalClass, UMLClass renamedClass) {
		RenamePattern pattern = nameRenamePattern(originalClass, renamedClass);
		return pattern == null ? null : List.of(pattern, folder(originalClass.getSourceFile()), folder(renamedClass.getSourceFile()));
	}

	//the parts of the non-qualified names of two classes differing between their common prefix and suffix, i.e., Fake -> Mock for FakeMacro -> MockMacro
	private static RenamePattern nameRenamePattern(UMLClass originalClass, UMLClass renamedClass) {
		String name1 = originalClass.getNonQualifiedName();
		String name2 = renamedClass.getNonQualifiedName();
		String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(name1, name2);
		String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(name1.substring(commonPrefix.length()), name2.substring(commonPrefix.length()));
		if(commonPrefix.isEmpty() && commonSuffix.isEmpty()) {
			return null;
		}
		String diff1 = name1.substring(commonPrefix.length(), name1.length() - commonSuffix.length());
		String diff2 = name2.substring(commonPrefix.length(), name2.length() - commonSuffix.length());
		if(diff1.isEmpty() || diff2.isEmpty()) {
			return null;
		}
		return new RenamePattern(diff1, diff2);
	}

	public void inferClassRenameBasedOnReferencesInStringLiterals() throws RefactoringMinerTimedOutException {
		if(partialModel()) {
			return;
		}
		Map<String, UMLClass> removedClassNameMap = new LinkedHashMap<>();
		for(UMLClass removedClass : removedClasses) {
			removedClassNameMap.put(removedClass.getNonQualifiedName(), removedClass);
		}
		Map<String, UMLClass> addedClassNameMap = new LinkedHashMap<>();
		for(UMLClass addedClass : addedClasses) {
			addedClassNameMap.put(addedClass.getNonQualifiedName(), addedClass);
		}
		Map<String, UMLClassRenameDiff> renamedRemovedClassDiffMap = new LinkedHashMap<>();
		Map<String, UMLClass> renamedAddedClassMap = new LinkedHashMap<>();
		for(UMLClassRenameDiff classRenameDiff : classRenameDiffList) {
			renamedRemovedClassDiffMap.put(classRenameDiff.getOriginalClass().getNonQualifiedName(), classRenameDiff);
			renamedAddedClassMap.put(classRenameDiff.getNextClass().getNonQualifiedName(), classRenameDiff.getNextClass());
		}
		Set<String> removedClassNames = removedClassNameMap.keySet();
		Set<String> addedClassNames = addedClassNameMap.keySet();
		Map<Pair<String, String>, Integer> countMap = new LinkedHashMap<>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					for(Replacement r : mapping.getReplacements()) {
						if(!AbstractCall.containsAnonymousClassDeclaration(r.getBefore(), mapper.LANG1) && !AbstractCall.containsAnonymousClassDeclaration(r.getAfter(), mapper.LANG2)) {
							String matchingClassNameBefore = matches(r.getBefore(), removedClassNames, mapping.getFragment1());
							if(matchingClassNameBefore == null) {
								matchingClassNameBefore = matches(r.getBefore(), renamedRemovedClassDiffMap.keySet(), mapping.getFragment1());
							}
							String matchingClassNameAfter = matches(r.getAfter(), addedClassNames, mapping.getFragment2());
							if(condition(matchingClassNameBefore, matchingClassNameAfter, r)) {
								Pair<String, String> pair = Pair.of(matchingClassNameBefore, matchingClassNameAfter);
								if(countMap.containsKey(pair)) {
									countMap.put(pair, countMap.get(pair) + 1);
								}
								else {
									countMap.put(pair, 1);
								}
							}
						}
					}
				}
				if(mapper.getOperationSignatureDiff().isPresent()) {
					UMLOperationDiff signatureDiff = mapper.getOperationSignatureDiff().get();
					for(UMLParameterDiff parameterDiff : signatureDiff.getParameterDiffList()) {
						if(parameterDiff.isTypeChanged()) {
							UMLType typeBefore = parameterDiff.getRemovedParameter().getType();
							UMLType typeAfter = parameterDiff.getAddedParameter().getType();
							String matchingClassNameBefore = matches(typeBefore.getClassType(), removedClassNames);
							String matchingClassNameAfter = matches(typeAfter.getClassType(), addedClassNames);
							//a member removed from a union type that already had the other class is not a rename,
							//i.e., foundryDoc: ClientDocument | ClientDocument2 -> foundryDoc: ClientDocument (pf2e 4a785a63 inline-roll-links.ts)
							if(matchingClassNameBefore != null && matchingClassNameAfter != null &&
									!unionWithMember(typeBefore, matchingClassNameAfter) && !unionWithMember(typeAfter, matchingClassNameBefore)) {
								Pair<String, String> pair = Pair.of(matchingClassNameBefore, matchingClassNameAfter);
								if(countMap.containsKey(pair)) {
									countMap.put(pair, countMap.get(pair) + 1);
								}
								else {
									countMap.put(pair, 1);
								}
							}
						}
					}
				}
			}
		}
		Set<UMLClassRenameDiff> renameDiffsToBeAdded = new LinkedHashSet<UMLClassRenameDiff>();
		Set<UMLClassMoveDiff> moveDiffsToBeAdded = new LinkedHashSet<UMLClassMoveDiff>();
		Set<UMLClassRenameDiff> diffsToBeRemoved = new LinkedHashSet<UMLClassRenameDiff>();
		Set<UMLClass> addedClassesToBeRemoved = new LinkedHashSet<UMLClass>();
		Set<UMLClass> removedClassesToBeRemoved = new LinkedHashSet<UMLClass>();
		UMLClassMatcher matcher = new UMLClassMatcher.RelaxedRename();
		for(Pair<String, String> pair : countMap.keySet()) {
			if(!conflictingPair(pair, countMap.keySet())) {
				UMLClass removedClass = removedClassNameMap.get(pair.getLeft());
				UMLClassRenameDiff oldClassRenameDiff = null;
				if(removedClass == null) {
					oldClassRenameDiff = renamedRemovedClassDiffMap.get(pair.getLeft());
					removedClass = oldClassRenameDiff.getOriginalClass();
				}
				UMLClass addedClass = addedClassNameMap.get(pair.getRight());
				MatchResult matchResult = matcher.match(removedClass, addedClass);
				int removedClassConstants = 0;
				for(UMLAttribute attribute : removedClass.getAttributes()) {
					if(attribute.isFinal() && attribute.isStatic()) {
						removedClassConstants++;
					}
				}
				int addedClassConstants = 0;
				for(UMLAttribute attribute : addedClass.getAttributes()) {
					if(attribute.isFinal() && attribute.isStatic()) {
						addedClassConstants++;
					}
				}
				boolean skip = removedClass.getAttributes().size() - removedClassConstants > 0 && addedClass.getAttributes().size() - addedClassConstants > 0 && matchResult.getMatchedAttributes() == 0;
				if(oldClassRenameDiff != null) {
					MatchResult oldMatchResult = matcher.match(oldClassRenameDiff.getOriginalClass(), oldClassRenameDiff.getNextClass());
					if(oldMatchResult.isMatch() && !matchResult.isMatch()) {
						skip = true;
					}
					else if(oldMatchResult.isMatch() && matchResult.isMatch() && oldMatchResult.getMatchedOperations() + oldMatchResult.getMatchedAttributes() > matchResult.getMatchedOperations() + matchResult.getMatchedAttributes()) {
						skip = true;
					}
				}
				if(removedClass.isAbstract() != addedClass.isAbstract())
					skip = true;
				if(partsOfExistingClasses(removedClass, addedClass))
					skip = true;
				if(!skip) {
					if(removedClass.getNonQualifiedName().equals(addedClass.getNonQualifiedName())) {
						UMLClassMoveDiff newClassMoveDiff = new UMLClassMoveDiff(removedClass, addedClass, this, matchResult);
						newClassMoveDiff.process();
						moveDiffsToBeAdded.add(newClassMoveDiff);
					}
					else {
						UMLClassRenameDiff newClassRenameDiff = new UMLClassRenameDiff(removedClass, addedClass, this, matchResult);
						newClassRenameDiff.process();
						renameDiffsToBeAdded.add(newClassRenameDiff);
					}
					addedClassesToBeRemoved.add(addedClass);
					removedClassesToBeRemoved.add(removedClass);
					if(oldClassRenameDiff != null)
						diffsToBeRemoved.add(oldClassRenameDiff);
				}
			}
		}
		classRenameDiffList.removeAll(diffsToBeRemoved);
		classRenameDiffList.addAll(renameDiffsToBeAdded);
		classMoveDiffList.addAll(moveDiffsToBeAdded);
		removedClasses.removeAll(removedClassesToBeRemoved);
		addedClasses.removeAll(addedClassesToBeRemoved);
	}

	private static boolean unionWithMember(UMLType type, String className) {
		if(type instanceof ListCompositeType union) {
			for(UMLType member : union.getTypes()) {
				if(member.getClassType().equals(className)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean condition(String matchingClassNameBefore, String matchingClassNameAfter, Replacement r) {
		if(matchingClassNameBefore != null && matchingClassNameAfter != null) {
			if(matchingClassNameBefore.contains(matchingClassNameAfter) || matchingClassNameAfter.contains(matchingClassNameBefore)) {
				return true;
			}
			else {
				return !r.getAfter().contains(matchingClassNameBefore) && !r.getBefore().contains(matchingClassNameAfter);
			}
		}
		return false;
	}

	private static boolean conflictingPair(Pair<String, String> currentPair, Set<Pair<String, String>> allPairs) {
		for(Pair<String, String> pair : allPairs) {
			if(!pair.equals(currentPair)) {
				if(pair.getLeft().equals(currentPair.getLeft()) || pair.getRight().equals(currentPair.getRight()))
					return true;
			}
		}
		return false;
	}

	private static String matches(String type, Set<String> classNames) {
		Set<String> matches = new LinkedHashSet<String>();
		for(String className : classNames) {
			if(className.equals(type)) {
				matches.add(type);
			}
		}
		if(matches.size() == 1) {
			return matches.iterator().next();
		}
		return null;
	}

	private static String matches(String s, Set<String> classNames, AbstractCodeFragment fragment) {
		Set<String> matches = new LinkedHashSet<String>();
		for(String className : classNames) {
			for(LeafExpression expr : fragment.getStringLiterals()) {
				if(expr.getString().equals(s) && s.contains(className)) {
					matches.add(className);
				}
			}
			AbstractCall invocationCoveringEntireStatement = fragment.invocationCoveringEntireFragment();
			for(AbstractCall call : fragment.getMethodInvocations()) {
				if(call.actualString().equals(s) && s.contains(className)) {
					boolean skip = false;
					if(invocationCoveringEntireStatement != null && invocationCoveringEntireStatement.actualString().equals(call.actualString())) {
						skip = true;
					}
					if(!skip)
						matches.add(className);
				}
			}
			for(AbstractCall call : fragment.getCreations()) {
				if(call.getName().equals(s) && s.contains(className)) {
					matches.add(className);
				}
			}
		}
		if(matches.size() == 1) {
			return matches.iterator().next();
		}
		else if(matches.size() > 1) {
			//return the longest match
			String longest = null;
			for(String match : matches) {
				if(longest == null) {
					longest = match;
				}
				else if(match.length() > longest.length()) {
					longest = match;
				}
			}
			return longest;
		}
		return null;
	}

	public List<UMLGeneralization> getAddedGeneralizations() {
		return addedGeneralizations;
	}

	public List<UMLRealization> getAddedRealizations() {
		return addedRealizations;
	}

	private List<MoveAttributeRefactoring> checkForAttributeMovesIncludingRemovedClasses(Map<Replacement, Set<CandidateAttributeRefactoring>> renameMap, Set<Refactoring> refactorings) throws RefactoringMinerTimedOutException {
		List<UMLAttribute> addedAttributes = getAddedAttributesInCommonClasses();
		/*for(UMLClass addedClass : addedClasses) {
    	  addedAttributes.addAll(addedClass.getAttributes());
      }*/
		List<UMLAttribute> removedAttributes = getRemovedAttributesInCommonClasses();
		for(UMLClass removedClass : removedClasses) {
			removedAttributes.addAll(removedClass.getAttributes());
		}
		return checkForAttributeMoves(addedAttributes, removedAttributes, renameMap, refactorings);
	}

	private List<MoveAttributeRefactoring> checkForAttributeMovesIncludingAddedClasses(Map<Replacement, Set<CandidateAttributeRefactoring>> renameMap, Set<Refactoring> refactorings) throws RefactoringMinerTimedOutException {
		List<UMLAttribute> addedAttributes = getAddedAttributesInCommonClasses();
		for(UMLClass addedClass : addedClasses) {
			addedAttributes.addAll(addedClass.getAttributes());
		}
		List<UMLAttribute> removedAttributes = getRemovedAttributesInCommonClasses();
		/*for(UMLClass removedClass : removedClasses) {
    	  removedAttributes.addAll(removedClass.getAttributes());
      }*/
		return checkForAttributeMoves(addedAttributes, removedAttributes, renameMap, refactorings);
	}

	private List<MoveAttributeRefactoring> checkForAttributeMovesBetweenCommonClasses(Map<Replacement, Set<CandidateAttributeRefactoring>> renameMap, Set<Refactoring> refactorings) throws RefactoringMinerTimedOutException {
		List<UMLAttribute> addedAttributes = getAddedAttributesInCommonClasses();
		List<UMLAttribute> removedAttributes = getRemovedAttributesInCommonClasses();
		return checkForAttributeMoves(addedAttributes, removedAttributes, renameMap, refactorings);
	}

	private List<MoveAttributeRefactoring> checkForAttributeMovesBetweenRemovedAndAddedClasses(Map<Replacement, Set<CandidateAttributeRefactoring>> renameMap, Set<Refactoring> refactorings) throws RefactoringMinerTimedOutException {
		List<UMLAttribute> addedAttributes = new ArrayList<UMLAttribute>();
		for(UMLClass addedClass : addedClasses) {
			addedAttributes.addAll(addedClass.getAttributes());
		}
		List<UMLAttribute> removedAttributes = new ArrayList<UMLAttribute>();
		for(UMLClass removedClass : removedClasses) {
			removedAttributes.addAll(removedClass.getAttributes());
		}
		return checkForAttributeMoves(addedAttributes, removedAttributes, renameMap, refactorings);
	}

	private static Set<String> sourceFoldersOfEqualAttributes(UMLAttribute attribute, List<UMLAttribute> attributes) {
		Set<String> sourceFolders = new HashSet<>();
		for(UMLAttribute attr : attributes) {
			if(attribute.equals(attr)) {
				sourceFolders.add(attr.getLocationInfo().getSourceFolder());
			}
		}
		return sourceFolders;
	}

	private List<MoveAttributeRefactoring> checkForAttributeMoves(List<UMLAttribute> addedAttributes, List<UMLAttribute> removedAttributes,
			Map<Replacement, Set<CandidateAttributeRefactoring>> renameMap, Set<Refactoring> pastRefactorings) throws RefactoringMinerTimedOutException {
		List<MoveAttributeRefactoring> refactorings = new ArrayList<MoveAttributeRefactoring>();
		List<List<MoveAttributeRefactoring>> ambiguousCandidates = new ArrayList<>();
		//the source folders having an attribute equal to each attribute, computed once for all the attributes compared with it
		Map<UMLAttribute, Set<String>> sourceFolders = new IdentityHashMap<>();
		if(addedAttributes.size() <= removedAttributes.size()) {
			for(UMLAttribute addedAttribute : addedAttributes) {
				List<MoveAttributeRefactoring> candidates = new ArrayList<MoveAttributeRefactoring>();
				for(UMLAttribute removedAttribute : removedAttributes) {
					//if they don't belong to the same source folder, check if there is another removed attribute from the same source folder
					boolean skip = false;
					if(!removedAttribute.getLocationInfo().getSourceFolder().equals(addedAttribute.getLocationInfo().getSourceFolder())) {
						skip = sourceFolders.computeIfAbsent(removedAttribute, attribute -> sourceFoldersOfEqualAttributes(attribute, removedAttributes)).contains(addedAttribute.getLocationInfo().getSourceFolder());
					}
					if(skip) {
						continue;
					}
					MoveAttributeRefactoring candidate = processPairOfAttributes(addedAttribute, removedAttribute, renameMap, pastRefactorings);
					if(candidate != null) {
						candidates.add(candidate);
					}
				}
				if(!processCandidates(candidates, refactorings, pastRefactorings)) {
					ambiguousCandidates.add(candidates);
				}
			}
		}
		else {
			for(UMLAttribute removedAttribute : removedAttributes) {
				List<MoveAttributeRefactoring> candidates = new ArrayList<MoveAttributeRefactoring>();
				for(UMLAttribute addedAttribute : addedAttributes) {
					//if they don't belong to the same source folder, check if there is another added attribute from the same source folder
					boolean skip = false;
					if(!removedAttribute.getLocationInfo().getSourceFolder().equals(addedAttribute.getLocationInfo().getSourceFolder())) {
						skip = sourceFolders.computeIfAbsent(addedAttribute, attribute -> sourceFoldersOfEqualAttributes(attribute, addedAttributes)).contains(removedAttribute.getLocationInfo().getSourceFolder());
					}
					if(skip) {
						continue;
					}
					MoveAttributeRefactoring candidate = processPairOfAttributes(addedAttribute, removedAttribute, renameMap, pastRefactorings);
					if(candidate != null) {
						candidates.add(candidate);
					}
				}
				if(!processCandidates(candidates, refactorings, pastRefactorings)) {
					ambiguousCandidates.add(candidates);
				}
			}
		}
		for(List<MoveAttributeRefactoring> candidates : ambiguousCandidates) {
			MoveAttributeRefactoring candidate = candidateFromClassOfOtherMovedAttributes(candidates, refactorings);
			if(candidate != null) {
				processCandidates(List.of(candidate), refactorings, pastRefactorings);
			}
		}
		//an attribute of a class whose superclass is outside the commit moves to the class into which the same attribute was pulled up from another class,
		//i.e., m_Setup of InspectorBoolItem, whose unchanged superclass InspectorPropertyItem extends InspectorListItem, like m_Setup of InspectorHeaderItem
		for(UMLAttribute removedAttribute : removedAttributes) {
			if(movedAttribute(removedAttribute, refactorings) || !superclassOutsideModel(removedAttribute.getClassName())) {
				continue;
			}
			for(MoveAttributeRefactoring moved : new ArrayList<>(refactorings)) {
				if(moved instanceof PullUpAttributeRefactoring && addedAttributes.contains(moved.getMovedAttribute()) &&
						moved.getOriginalAttribute().getName().equals(removedAttribute.getName()) && moved.getOriginalAttribute().getType().equals(removedAttribute.getType()) &&
						moved.getMovedAttribute().getName().equals(removedAttribute.getName()) && moved.getMovedAttribute().getType().equals(removedAttribute.getType())) {
					UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, moved.getMovedAttribute(), new ArrayList<>());
					processCandidates(List.of(new MoveAttributeRefactoring(attributeDiff)), refactorings, pastRefactorings);
					break;
				}
			}
		}
		return refactorings;
	}

	private static boolean movedAttribute(UMLAttribute attribute, List<MoveAttributeRefactoring> refactorings) {
		for(MoveAttributeRefactoring moved : refactorings) {
			if(moved.getOriginalAttribute().getVariableDeclaration().equals(attribute.getVariableDeclaration())) {
				return true;
			}
		}
		return false;
	}

	//the class extends a class that neither revision of the commit holds, so it may be a subclass of any class
	private boolean superclassOutsideModel(String className) {
		UMLClassBaseDiff classDiff = getUMLClassDiff(className);
		UMLType superclass = classDiff != null ? classDiff.getOriginalClass().getSuperclass() : null;
		return superclass != null && getUMLClassDiff(superclass) == null && looksLikeAddedClass(superclass) == null && looksLikeRemovedClass(superclass) == null;
	}

	//among candidates without other evidence, the one moved from the class from which the most other attributes moved to the same class, i.e., context_
	//of PersistentCache and not of LocalCache, when stats_ and stats_mutex_ moved from PersistentCache to TieredCache, or none when no class has the most
	private static MoveAttributeRefactoring candidateFromClassOfOtherMovedAttributes(List<MoveAttributeRefactoring> candidates, List<MoveAttributeRefactoring> movedAttributes) {
		MoveAttributeRefactoring best = null;
		int bestCount = 0;
		boolean tie = false;
		for(MoveAttributeRefactoring candidate : candidates) {
			int count = 0;
			for(MoveAttributeRefactoring moved : movedAttributes) {
				if(moved.getSourceClassName().equals(candidate.getSourceClassName()) && moved.getTargetClassName().equals(candidate.getTargetClassName())) {
					count++;
				}
			}
			if(count > bestCount) {
				best = candidate;
				bestCount = count;
				tie = false;
			}
			else if(count == bestCount && count > 0) {
				tie = true;
			}
		}
		return tie ? null : best;
	}

	//the class diffs leave the tests of a parameterized test available for a better match, when they have more than one candidate, i.e., several removed tests merged into a parameterized test.
	//After all methods are matched, the signatures of the tests that are not matched with another method are matched too, reporting their changes,
	//i.e., customcompletions_invalid() -> a_bare_value_is_one_completion(body) (nushell b2637148)
	private void matchSignaturesOfParameterizedTests() throws RefactoringMinerTimedOutException {
		List<UMLClassBaseDiff> classDiffs = new ArrayList<>();
		classDiffs.addAll(commonClassDiffList);
		classDiffs.addAll(classMoveDiffList);
		classDiffs.addAll(innerClassMoveDiffList);
		classDiffs.addAll(classRenameDiffList);
		Map<VariableDeclarationContainer, UMLOperationBodyMapper> matchedTests1 = new HashMap<>();
		Map<VariableDeclarationContainer, UMLOperationBodyMapper> matchedTests2 = new HashMap<>();
		for(UMLClassBaseDiff classDiff : classDiffs) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				matchedTests1.put(mapper.getContainer1(), mapper);
				matchedTests2.put(mapper.getContainer2(), mapper);
			}
		}
		for(Refactoring r : refactorings) {
			if(r instanceof MoveOperationRefactoring move) {
				matchedTests1.put(move.getOriginalOperation(), move.getBodyMapper());
				matchedTests2.put(move.getMovedOperation(), move.getBodyMapper());
			}
		}
		List<UMLOperationBodyMapper> parameterizedTests = new ArrayList<>();
		List<Refactoring> falseParameterizedTests = new ArrayList<>();
		for(Refactoring r : refactorings) {
			if(r instanceof ParameterizeTestRefactoring parameterize) {
				UMLOperationBodyMapper mapper = parameterize.getBodyMapper();
				UMLOperationBodyMapper matchedTest2 = matchedTests2.get(mapper.getContainer2());
				if(matchedTest2 == null && !matchedTests1.containsKey(mapper.getContainer1())) {
					if(mapper.getClassDiff() instanceof UMLClassBaseDiff classDiff && classDiffs.contains(classDiff)) {
						parameterizedTests.add(mapper);
					}
				}
				//another test with the name of the parameterized test became it, and this test has no value of its rows,
				//i.e., testInvokeEndpoint() moved from KnativeComponentTest, and not testInvokeEndpoint() of KnativeHttpTest (camel-k-runtime be1557b1)
				else if(matchedTest2 != null && !matchedTest2.getContainer1().equals(mapper.getContainer1()) && matchedTest2.getOperation1() != null && matchedTest2.getOperation1().isTest() &&
						matchedTest2.getContainer1().getName().equals(matchedTest2.getContainer2().getName()) && mapper.compareTo(matchedTest2) > 0 && mapper.getClassDiff() != null && !mapper.getClassDiff().matchesValueOfTarget(mapper)) {
					falseParameterizedTests.add(parameterize);
					falseParameterizedTests.addAll(mapper.getRefactoringsAfterPostProcessing());
				}
			}
		}
		refactorings.removeAll(falseParameterizedTests);
		//the parameters and annotations added to a parameterized test are reported once for all removed tests merged into it
		Set<String> signatureChanges = new HashSet<>();
		for(UMLOperationBodyMapper mapper : parameterizedTests) {
			mapper.getClassDiff().addOperationBodyMapper(mapper);
			for(Refactoring r : mapper.getRefactorings()) {
				if(signatureChanges.add(mapper.getContainer2().getLocationInfo().getFilePath() + r)) {
					refactorings.add(r);
				}
			}
		}
	}

	//after all refactorings are detected, so that the detection decisions and the matching of the other statements stay as they are
	private void removeFalseMappingsOfExtractedAndInlinedCode() {
		Set<UMLOperationBodyMapper> mappers = new LinkedHashSet<>();
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractOperationRefactoring extract) {
				mappers.add(extract.getBodyMapper());
			}
			else if(r instanceof InlineOperationRefactoring inline) {
				mappers.add(inline.getBodyMapper());
			}
		}
		for(UMLOperationBodyMapper mapper : mappers) {
			new MappingOptimizer(mapper).removeNoValueReturnedAsValue(mapper, refactorings);
		}
	}

	private List<Refactoring> filterOutDuplicateRefactorings(Set<Refactoring> refactorings) {
		List<Refactoring> filtered = new ArrayList<Refactoring>();
		Map<String, List<Refactoring>> map = new LinkedHashMap<String, List<Refactoring>>();
		for(Refactoring ref : refactorings) {
			if(map.containsKey(ref.toString())) {
				map.get(ref.toString()).add(ref);
			}
			else {
				List<Refactoring> refs = new ArrayList<Refactoring>();
				refs.add(ref);
				map.put(ref.toString(), refs);
			}
		}
		for(String key : map.keySet()) {
			List<Refactoring> refs = map.get(key);
			if(refs.size() == 1) {
				filtered.addAll(refs);
			}
			else {
				filtered.addAll(filterOutBasedOnFilePath(refs));
			}
		}
		return filtered;
	}

	private List<Refactoring> filterOutBasedOnFilePath(List<Refactoring> refs) {
		List<Refactoring> filtered = new ArrayList<Refactoring>();
		Map<String, List<Refactoring>> groupBySourceFilePath = new LinkedHashMap<String, List<Refactoring>>();
		for(Refactoring ref : refs) {
			String sourceFilePath = ref.getInvolvedClassesBeforeRefactoring().iterator().next().getLeft();
			if(groupBySourceFilePath.containsKey(sourceFilePath)) {
				groupBySourceFilePath.get(sourceFilePath).add(ref);
			}
			else {
				List<Refactoring> refs2 = new ArrayList<Refactoring>();
				refs2.add(ref);
				groupBySourceFilePath.put(sourceFilePath, refs2);
			}
		}
		for(String sourceFilePath : groupBySourceFilePath.keySet()) {
			List<Refactoring> sourceFilePathGroup = groupBySourceFilePath.get(sourceFilePath);
			TreeMap<Integer, List<Refactoring>> groupByLongestCommonSourceFilePath = new TreeMap<Integer, List<Refactoring>>();
			for(Refactoring ref : sourceFilePathGroup) {
				String longestCommonFilePathPrefix = PrefixSuffixUtils.longestCommonPrefix(ref.getInvolvedClassesBeforeRefactoring().iterator().next().getLeft(),
						ref.getInvolvedClassesAfterRefactoring().iterator().next().getLeft());
				int length = longestCommonFilePathPrefix.length();
				if(groupByLongestCommonSourceFilePath.containsKey(length)) {
					groupByLongestCommonSourceFilePath.get(length).add(ref);
				}
				else {
					List<Refactoring> refs2 = new ArrayList<Refactoring>();
					refs2.add(ref);
					groupByLongestCommonSourceFilePath.put(length, refs2);
				}
			}
			filtered.addAll(groupByLongestCommonSourceFilePath.lastEntry().getValue());
		}
		return filtered;
	}

	//false when several candidates have no evidence of compatibility, so that none of them is chosen
	private boolean processCandidates(List<MoveAttributeRefactoring> candidates, List<MoveAttributeRefactoring> refactorings, Set<Refactoring> pastRefactorings) throws RefactoringMinerTimedOutException {
		if(candidates.size() > 1) {
			TreeMap<Integer, List<MoveAttributeRefactoring>> map = new TreeMap<Integer, List<MoveAttributeRefactoring>>();
			for(MoveAttributeRefactoring candidate : candidates) {
				int compatibility = computeCompatibility(candidate);
				if(map.containsKey(compatibility)) {
					map.get(compatibility).add(candidate);
				}
				else {
					List<MoveAttributeRefactoring> refs = new ArrayList<MoveAttributeRefactoring>();
					refs.add(candidate);
					map.put(compatibility, refs);
				}
			}
			int maxCompatibility = map.lastKey();
			if(maxCompatibility > 0) {
				List<MoveAttributeRefactoring> accepted = new ArrayList<>(map.get(maxCompatibility));
				for(MoveAttributeRefactoring candidate : candidates) {
					int compatibility = computeCompatibility(candidate);
					if(compatibility > 0 && compatibility < maxCompatibility && movedUpFromAnotherSubclass(candidate, candidates, refactorings)) {
						accepted.add(candidate);
					}
				}
				refactorings.addAll(accepted);
				for(MoveAttributeRefactoring moveAttributeRefactoring : accepted) {
					UMLAttributeDiff attributeDiff = moveAttributeRefactoring.getAttributeDiff().get(); 
					if(!movedAttributeDiffList.contains(attributeDiff)) {
						movedAttributeDiffList.add(attributeDiff);
					}
					pastRefactorings.addAll(attributeDiff.getRefactorings());
				}
			}
			else {
				return false;
			}
		}
		else if(candidates.size() == 1) {
			MoveAttributeRefactoring conflictingRefactoring = null;
			for(Refactoring r : refactorings) {
				if(r instanceof MoveAttributeRefactoring && !r.getRefactoringType().equals(RefactoringType.PUSH_DOWN_ATTRIBUTE)) {
					MoveAttributeRefactoring old = (MoveAttributeRefactoring)r;
					if(old.getOriginalAttribute().getVariableDeclaration().equals(candidates.get(0).getOriginalAttribute().getVariableDeclaration())) {
						conflictingRefactoring = old;
						break;
					}
				}
			}
			if(conflictingRefactoring == null) {
				refactorings.addAll(candidates);
				for(MoveAttributeRefactoring moveAttributeRefactoring : candidates) {
					UMLAttributeDiff attributeDiff = moveAttributeRefactoring.getAttributeDiff().get();
					if(!movedAttributeDiffList.contains(attributeDiff)) {
						movedAttributeDiffList.add(attributeDiff);
					}
					pastRefactorings.addAll(attributeDiff.getRefactorings());
				}
			}
			else if((conflictingRefactoring.getRefactoringType().equals(RefactoringType.MOVE_ATTRIBUTE) || conflictingRefactoring.getRefactoringType().equals(RefactoringType.MOVE_RENAME_ATTRIBUTE)) &&
					candidates.get(0).getRefactoringType().equals(RefactoringType.PULL_UP_ATTRIBUTE)) {
				refactorings.remove(conflictingRefactoring);
				UMLAttributeDiff conflictingAttributeDiff = conflictingRefactoring.getAttributeDiff().get();
				pastRefactorings.removeAll(conflictingAttributeDiff.getRefactorings());
				//the AST diff maps the moved attribute diffs, i.e., Database._id moved to CollectionProps instead of pulled up to DatabaseProps of compass 63036d30
				movedAttributeDiffList.remove(conflictingAttributeDiff);
				refactorings.addAll(candidates);
				for(MoveAttributeRefactoring moveAttributeRefactoring : candidates) {
					UMLAttributeDiff attributeDiff = moveAttributeRefactoring.getAttributeDiff().get();
					if(!movedAttributeDiffList.contains(attributeDiff)) {
						movedAttributeDiffList.add(attributeDiff);
					}
					pastRefactorings.addAll(attributeDiff.getRefactorings());
				}
			}
		}
		return true;
	}

	//the candidates moved from different subclasses into their common superclass are not alternatives, as each subclass moves its own attribute up,
	//i.e., beatScanIndex of BeatScanner and noteScanIndex of NoteScanner both renamed to scanIndex of the extracted superclass AudioScanner (VRRefMiner Edda 18321071),
	//when the rename is referenced in the code moved from the same subclass to the superclass, and the subclass has no other candidate
	private boolean movedUpFromAnotherSubclass(MoveAttributeRefactoring candidate, List<MoveAttributeRefactoring> candidates, List<MoveAttributeRefactoring> refactorings) {
		if(!(candidate instanceof MoveAndRenameAttributeRefactoring moveAndRename)) {
			return false;
		}
		String sourceClassName = candidate.getSourceClassName();
		String targetClassName = candidate.getTargetClassName();
		if(!isSubclassOf(sourceClassName, targetClassName)) {
			return false;
		}
		for(MoveAttributeRefactoring other : candidates) {
			if(other != candidate && (other.getSourceClassName().equals(sourceClassName) || !other.getTargetClassName().equals(targetClassName))) {
				return false;
			}
		}
		for(MoveAttributeRefactoring old : refactorings) {
			if(old.getOriginalAttribute().getVariableDeclaration().equals(candidate.getOriginalAttribute().getVariableDeclaration())) {
				return false;
			}
		}
		for(CandidateAttributeRefactoring rename : moveAndRename.getAttributeRenames()) {
			if(rename.getOperationBefore() != null && rename.getOperationAfter() != null &&
					rename.getOperationBefore().getClassName().equals(sourceClassName) && rename.getOperationAfter().getClassName().equals(targetClassName)) {
				return true;
			}
		}
		return false;
	}

	//a variable with a value is not moved to a member of a type alias or interface without a value, as the member declares only the type of a value,
	//i.e., const logger = createNoopLogger() of import.spec.ts -> logger: Logger of type ThunkExtraArg in connections-store-redux.ts (compass 00209272)
	private static boolean valueMovedIntoTypeMember(UMLAttribute removedAttribute, UMLAttribute addedAttribute, UMLAbstractClass addedClass) {
		if(removedAttribute.getVariableDeclaration() == null || removedAttribute.getVariableDeclaration().getInitializer() == null ||
				addedAttribute.getVariableDeclaration() == null || addedAttribute.getVariableDeclaration().getInitializer() != null) {
			return false;
		}
		return addedClass instanceof UMLClass umlClass && (umlClass.isTypeAlias() || umlClass.isInterface());
	}

	private MoveAttributeRefactoring processPairOfAttributes(UMLAttribute addedAttribute, UMLAttribute removedAttribute, Map<Replacement,
			Set<CandidateAttributeRefactoring>> renameMap, Set<Refactoring> pastRefactorings) throws RefactoringMinerTimedOutException {
		//attributes with different names are candidates only when a variable replacement renames one to the other
		if(!removedAttribute.getName().equals(addedAttribute.getName()) &&
				!renameMap.containsKey(new Replacement(removedAttribute.getName(), addedAttribute.getName(), ReplacementType.VARIABLE_NAME))) {
			return null;
		}
		Set<Refactoring> conflictingRefactorings = movedAttributeRenamed(removedAttribute.getVariableDeclaration(), addedAttribute.getVariableDeclaration(), pastRefactorings);
		boolean conflictingWithChangedType = false;
		for(Refactoring r : conflictingRefactorings) {
			if(r instanceof ChangeAttributeTypeRefactoring) {
				conflictingWithChangedType = true;
				break;
			}
		}
		boolean conflict = conflictingRefactorings.size() > 0;
		if(!removedAttribute.getName().equals(addedAttribute.getName()) && conflict) {
			Replacement rename = new Replacement(removedAttribute.getName(), addedAttribute.getName(), ReplacementType.VARIABLE_NAME);
			if(addedAttribute.getType().equals(removedAttribute.getType()) && conflictingWithChangedType && renameMap.containsKey(rename)) {
				refactorings.removeAll(conflictingRefactorings);
			}
			else {
				return null;
			}
		}
		if(removedAttribute.getName().equals(addedAttribute.getName()) && conflict && isSubclassOf(addedAttribute.getClassName(), removedAttribute.getClassName())) {
			for(Refactoring r : conflictingRefactorings) {
				if(r instanceof RenameAttributeRefactoring) {
					RenameAttributeRefactoring rename = (RenameAttributeRefactoring)r;
					if(rename.getReferences().size() > 1) {
						return null;
					}
				}
			}
		}
		ArrayList<UMLOperationBodyMapper> operationBodyMapperList = new ArrayList<>();
		if(addedAttribute.getName().equals(removedAttribute.getName()) &&
				(addedAttribute.getType().equals(removedAttribute.getType()) || (removedAttribute instanceof UMLEnumConstant && addedAttribute instanceof UMLEnumConstant))) {
			if(isSubclassOf(removedAttribute.getClassName(), addedAttribute.getClassName())) {
				UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, operationBodyMapperList); 
				PullUpAttributeRefactoring pullUpAttribute = new PullUpAttributeRefactoring(attributeDiff);
				checkForOverlappingExtractInlineAttributeRefactoringInMovedAttribute(attributeDiff);
				return pullUpAttribute;
			}
			else if(isSubclassOf(addedAttribute.getClassName(), removedAttribute.getClassName())) {
				UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, operationBodyMapperList); 
				PushDownAttributeRefactoring pushDownAttribute = new PushDownAttributeRefactoring(attributeDiff);
				checkForOverlappingExtractInlineAttributeRefactoringInMovedAttribute(attributeDiff);
				return pushDownAttribute;
			}
			else if(removedAttribute.getLocationInfo().getFilePath().equals(addedAttribute.getLocationInfo().getFilePath()) &&
					!removedAttribute.getClassName().equals(addedAttribute.getClassName())) {
				UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, operationBodyMapperList);
				MoveAttributeRefactoring moveAttribute = new MoveAttributeRefactoring(attributeDiff);
				checkForOverlappingExtractInlineAttributeRefactoringInMovedAttribute(attributeDiff);
				return moveAttribute;
			}
			else if(sourceClassImportsTargetClass(removedAttribute.getClassName(), addedAttribute.getClassName()) ||
					targetClassImportsSourceClass(removedAttribute.getClassName(), addedAttribute.getClassName()) ||
					getRemovedClass(removedAttribute.getClassName()) != null) {
				if(!initializerContainsTypeLiteral(addedAttribute, removedAttribute) && instanceAttributeMovedAlongWithMethod(addedAttribute, removedAttribute)) {
					UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, operationBodyMapperList);
					boolean initializerWithMethodCallReplacement = false;
					if(attributeDiff.getInitializerMapper().isPresent()) {
						UMLOperationBodyMapper mapper = attributeDiff.getInitializerMapper().get();
						for(AbstractCodeMapping mapping : mapper.getMappings()) {
							for(Replacement r : mapping.getReplacements()) {
								if(r instanceof MethodInvocationReplacement) {
									MethodInvocationReplacement replacement = (MethodInvocationReplacement)r;
									AbstractCall before = replacement.getInvokedOperationBefore();
									AbstractCall after = replacement.getInvokedOperationAfter();
									if(before.getExpression() != null && after.getExpression() != null &&
											before.getExpression().contains(".") && after.getExpression().contains(".")) {
										initializerWithMethodCallReplacement = true;
										break;
									}
								}
							}
						}
					}
					if(!initializerWithMethodCallReplacement) {
						MoveAttributeRefactoring moveAttribute = new MoveAttributeRefactoring(attributeDiff);
						checkForOverlappingExtractInlineAttributeRefactoringInMovedAttribute(attributeDiff);
						return moveAttribute;
					}
				}
			}
		}
		if(!removedAttribute.getClassName().equals(addedAttribute.getClassName()) &&
				(addedAttribute.getType().equals(removedAttribute.getType()) || addedAttribute.getType().equalClassType(removedAttribute.getType()))) {
			Replacement rename = new Replacement(removedAttribute.getName(), addedAttribute.getName(), ReplacementType.VARIABLE_NAME);
			if(renameMap.containsKey(rename)) {
				//a field accessed through the property of the class it moved to becomes the backing field of the property
				UMLClassBaseDiff targetClassDiff = getUMLClassDiff(addedAttribute.getClassName());
				UMLAttribute backingField = targetClassDiff != null && !removedAttribute.isProperty() ? targetClassDiff.addedBackingField(addedAttribute) : null;
				UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, backingField != null ? backingField : addedAttribute, operationBodyMapperList);
				UMLClassBaseDiff classDiff1 = getUMLClassDiff(removedAttribute.getClassName());
				UMLClassBaseDiff classDiff2 = getUMLClassDiff(addedAttribute.getClassName());
				boolean sameClass = classDiff1 != null && classDiff2 != null && classDiff1.equals(classDiff2);
				if(!sameClass) {
					Set<CandidateAttributeRefactoring> candidates = renameMap.get(rename);
					MoveAndRenameAttributeRefactoring moveAttribute = new MoveAndRenameAttributeRefactoring(attributeDiff, candidates);
					checkForOverlappingExtractInlineAttributeRefactoringInMovedAttribute(attributeDiff);
					return moveAttribute;
				}
				else {
					classDiff1.getAttributeDiffList().add(attributeDiff);
					Set<CandidateAttributeRefactoring> candidates = renameMap.get(rename);
					Set<AbstractCodeMapping> references = VariableReferenceExtractor.findReferences(removedAttribute.getVariableDeclaration(), addedAttribute.getVariableDeclaration(), classDiff1.getOperationBodyMapperList());
					RenameAttributeRefactoring renameAttribute = new RenameAttributeRefactoring(removedAttribute, addedAttribute, candidates, references);
					this.refactorings.add(renameAttribute);
				}
			}
		}
		return null;
	}

	private void checkForOverlappingExtractInlineAttributeRefactoringInMovedAttribute(UMLAttributeDiff attributeDiff) {
		if(attributeDiff.getInitializerMapper().isPresent()) {
			List<UMLAttribute> removedAttributes = getRemovedAttributesInCommonClasses();
			List<UMLAttribute> addedAttributes = getAddedAttributesInCommonClasses();
			for(AbstractCodeMapping mapping : attributeDiff.getInitializerMapper().get().getMappings()) {
				for(Replacement replacement : mapping.getReplacements()) {
					if(replacement.involvesVariable()) {
						for(UMLAttribute addedAttribute : addedAttributes) {
							VariableDeclaration declaration2 = addedAttribute.getVariableDeclaration();
							if(addedAttribute.getName().equals(replacement.getAfter())) {
								if(declaration2.getInitializer() != null) {
									if(declaration2.getInitializer().getString().equals(replacement.getBefore())) {
										List<LeafExpression> subExpressions2 = declaration2.getInitializer().findExpression(replacement.getBefore());
										if(subExpressions2.size() == 1) {
											ExtractAttributeRefactoring refactoring = new ExtractAttributeRefactoring(addedAttribute, 
													findClassInParentModel(attributeDiff.getRemovedAttribute().getClassName()), 
													findClassInChildModel(attributeDiff.getAddedAttribute().getClassName()), false);
											if(!refactorings.contains(refactoring)) {
												refactorings.add(refactoring);
												List<LeafExpression> subExpressions1 = mapping.getFragment1().findExpression(replacement.getBefore());
												for(LeafExpression subExpression : subExpressions1) {
													LeafMapping leafMapping = new LeafMapping(subExpression, subExpressions2.get(0), attributeDiff.getContainer1(), attributeDiff.getContainer2());
													refactoring.addSubExpressionMapping(leafMapping);
												}
											}
										}
									}
								}
							}
						}
						for(UMLAttribute removedAttribute : removedAttributes) {
							VariableDeclaration declaration1 = removedAttribute.getVariableDeclaration();
							if(removedAttribute.getName().equals(replacement.getBefore())) {
								if(declaration1.getInitializer() != null) {
									if(declaration1.getInitializer().getString().equals(replacement.getAfter())) {
										List<LeafExpression> subExpressions1 = declaration1.getInitializer().findExpression(replacement.getAfter());
										if(subExpressions1.size() == 1) {
											InlineAttributeRefactoring refactoring = new InlineAttributeRefactoring(removedAttribute, 
													findClassInParentModel(attributeDiff.getRemovedAttribute().getClassName()), 
													findClassInChildModel(attributeDiff.getAddedAttribute().getClassName()), false);
											if(!refactorings.contains(refactoring)) {
												refactorings.add(refactoring);
												List<LeafExpression> subExpressions2 = mapping.getFragment2().findExpression(replacement.getAfter());
												for(LeafExpression subExpression : subExpressions2) {
													LeafMapping leafMapping = new LeafMapping(subExpressions1.get(0), subExpression, attributeDiff.getContainer1(), attributeDiff.getContainer2());
													refactoring.addSubExpressionMapping(leafMapping);
												}
											}
										}
									}
								}
							}
						}
					}
				}
			}
		}
	}

	private boolean initializerContainsTypeLiteral(VariableDeclaration v1, VariableDeclaration v2) {
		if(v1.getInitializer() != null && v2.getInitializer() != null) {
			List<String> typeLiterals1 = new ArrayList<>();
			for(LeafExpression expression : v1.getInitializer().getTypeLiterals()) {
				typeLiterals1.add(expression.getString());
			}
			List<String> typeLiterals2 = new ArrayList<>();
			for(LeafExpression expression : v2.getInitializer().getTypeLiterals()) {
				typeLiterals2.add(expression.getString());
			}
			if(typeLiterals1.equals(typeLiterals2) && typeLiterals1.size() > 0) {
				return true;
			}
		}
		return false;
	}

	private static boolean sameDirectoryCFunctions(UMLOperation operation1, UMLOperation operation2) {
		String filePath1 = operation1.getLocationInfo().getFilePath();
		String filePath2 = operation2.getLocationInfo().getFilePath();
		return (PathFileUtils.isCFile(filePath1) || PathFileUtils.isCppFile(filePath1)) && (PathFileUtils.isCFile(filePath2) || PathFileUtils.isCppFile(filePath2)) &&
				directory(filePath1).equals(directory(filePath2));
	}

	private static String directory(String filePath) {
		return filePath.contains("/") ? filePath.substring(0, filePath.lastIndexOf("/")) : "";
	}

	private boolean instanceAttributeMovedAlongWithMethod(UMLAttribute addedAttribute, UMLAttribute removedAttribute) {
		if(addedAttribute.isStatic() || removedAttribute.isStatic()) {
			return true;
		}
		if(addedAttribute.getName().equals(addedAttribute.getName().toUpperCase())) {
			return true;
		}
		if(removedAttribute.getName().equals(removedAttribute.getName().toUpperCase())) {
			return true;
		}
		if(addedAttribute.getClassName().startsWith(removedAttribute.getClassName())) {
			return true;
		}
		if(removedAttribute.getClassName().startsWith(addedAttribute.getClassName())) {
			return true;
		}
		//same package
		String package1 = removedAttribute.getClassName().contains(".") ? 
				removedAttribute.getClassName().substring(0, removedAttribute.getClassName().lastIndexOf(".")) : 
				removedAttribute.getClassName();
		String package2 = addedAttribute.getClassName().contains(".") ? 
				addedAttribute.getClassName().substring(0, addedAttribute.getClassName().lastIndexOf(".")) : 
					addedAttribute.getClassName();
		if(package1.equals(package2)) {
			return true;
		}
		//same directory for C and C++, whose class names start with the module of the file, i.e., persistent_cache.xla.PersistentCache,
		//so that the classes of different files are in the same package like the Java classes of the same directory
		String filePath1 = removedAttribute.getLocationInfo().getFilePath();
		String filePath2 = addedAttribute.getLocationInfo().getFilePath();
		if((PathFileUtils.isCppFile(filePath1) || PathFileUtils.isCFile(filePath1)) && (PathFileUtils.isCppFile(filePath2) || PathFileUtils.isCFile(filePath2)) &&
				directory(filePath1).equals(directory(filePath2))) {
			return true;
		}
		if(childModel.getClassList().size() == 2 && parentModel.getClassList().size() == 2 && !childModel.isPartial() && !parentModel.isPartial()) {
			return true;
		}
		UMLClassBaseDiff sourceClassDiff = getUMLClassDiff(removedAttribute.getClassName());
		UMLClassBaseDiff targetClassDiff = getUMLClassDiff(addedAttribute.getClassName());
		if(sourceClassDiff != null) {
			for(UMLAttribute attribute : sourceClassDiff.getNextClass().getAttributes()) {
				if(attribute.getType() != null && addedAttribute.getClassName().endsWith("." + attribute.getType().getClassType())) {
					return true;
				}
				if(targetClassDiff != null) {
					for(UMLType interfaceType : targetClassDiff.getNextClass().getImplementedInterfaces()) {
						if(attribute.getType().equals(interfaceType)) {
							return true;
						}
					}
					UMLType superclassType = targetClassDiff.getNextClass().getSuperclass();
					if(superclassType != null) {
						if(attribute.getType().equals(superclassType)) {
							return true;
						}
					}
				}
			}
		}
		if(targetClassDiff != null) {
			for(UMLAttribute attribute : targetClassDiff.getRemovedAttributes()) {
				if(attribute.getType() != null && removedAttribute.getClassName().endsWith("." + attribute.getType().getClassType())) {
					return true;
				}
			}
		}
		for(Refactoring r : refactorings) {
			if(r instanceof MoveOperationRefactoring) {
				MoveOperationRefactoring move = (MoveOperationRefactoring)r;
				if(move.getOriginalOperation().getClassName().equals(removedAttribute.getClassName()) &&
						move.getMovedOperation().getClassName().equals(addedAttribute.getClassName())) {
					return true;
				}
			}
			else if(r instanceof MoveCodeRefactoring) {
				MoveCodeRefactoring move = (MoveCodeRefactoring)r;
				if(move.getSourceContainer().getClassName().equals(removedAttribute.getClassName()) &&
						move.getTargetContainer().getClassName().equals(addedAttribute.getClassName())) {
					return true;
				}
			}
			else if(r instanceof ExtractOperationRefactoring) {
				ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
				if(extract.getSourceOperationBeforeExtraction().getClassName().equals(removedAttribute.getClassName()) &&
						extract.getExtractedOperation().getClassName().equals(addedAttribute.getClassName())) {
					return true;
				}
			}
			else if(r instanceof InlineOperationRefactoring) {
				InlineOperationRefactoring inline = (InlineOperationRefactoring)r;
				if(inline.getInlinedOperation().getClassName().equals(removedAttribute.getClassName()) &&
						inline.getTargetOperationAfterInline().getClassName().equals(addedAttribute.getClassName())) {
					return true;
				}
			}
			else if(r instanceof MoveAttributeRefactoring) {
				MoveAttributeRefactoring move = (MoveAttributeRefactoring)r;
				if(move.getOriginalAttribute().getClassName().equals(removedAttribute.getClassName()) &&
						move.getMovedAttribute().getClassName().equals(addedAttribute.getClassName())) {
					return true;
				}
				//allow for attributes moved from many different classes to the same target class
				if(move.getMovedAttribute().getClassName().equals(addedAttribute.getClassName()) &&
						move.getMovedAttribute().getName().equals(addedAttribute.getName())) {
					return true;
				}
			}
			else if(r instanceof MoveAndRenameAttributeRefactoring) {
				MoveAndRenameAttributeRefactoring move = (MoveAndRenameAttributeRefactoring)r;
				if(move.getOriginalAttribute().getClassName().equals(removedAttribute.getClassName()) &&
						move.getMovedAttribute().getClassName().equals(addedAttribute.getClassName())) {
					return true;
				}
			}
			else if(r instanceof AddParameterRefactoring) {
				AddParameterRefactoring add = (AddParameterRefactoring)r;
				//implicitly typed lambda parameters have no type
				if(add.getParameter().getType() != null && add.getParameter().getType().equals(addedAttribute.getType()) && add.getParameter().getVariableName().equals(addedAttribute.getName()) &&
						add.getOperationAfter().getClassName().equals(addedAttribute.getClassName())) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean initializerContainsTypeLiteral(UMLAttribute addedAttribute, UMLAttribute removedAttribute) {
		VariableDeclaration v1 = addedAttribute.getVariableDeclaration();
		VariableDeclaration v2 = removedAttribute.getVariableDeclaration();
		if(v1.getInitializer() != null && v2.getInitializer() != null) {
			List<String> typeLiterals1 = new ArrayList<>();
			for(LeafExpression expression : v1.getInitializer().getTypeLiterals()) {
				typeLiterals1.add(expression.getString());
			}
			List<String> typeLiterals2 = new ArrayList<>();
			for(LeafExpression expression : v2.getInitializer().getTypeLiterals()) {
				typeLiterals2.add(expression.getString());
			}
			String className1 = addedAttribute.getNonQualifiedClassName();
			String className2 = removedAttribute.getNonQualifiedClassName();
			if(typeLiterals1.contains(className1 + ".class") && typeLiterals2.contains(className2 + ".class") &&
					addedAttribute.getType().getClassType().endsWith("Logger") && removedAttribute.getType().getClassType().endsWith("Logger")) {
				return true;
			}
		}
		return false;
	}

	private int computeCompatibility(MoveAttributeRefactoring candidate) {
		int count = 0;
		for(Refactoring ref : refactorings) {
			if(ref instanceof MoveOperationRefactoring) {
				MoveOperationRefactoring moveRef = (MoveOperationRefactoring)ref;
				if(moveRef.compatibleWith(candidate)) {
					count++;
				}
			}
			else if(ref.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION)) {
				InlineOperationRefactoring inlineRef = (InlineOperationRefactoring)ref;
				if(candidate.getMovedAttribute().getClassName().equals(inlineRef.getTargetOperationAfterInline().getClassName()) &&
						candidate.getOriginalAttribute().getClassName().equals(inlineRef.getInlinedOperation().getClassName())) {
					List<String> originalOperationVariables = inlineRef.getTargetOperationAfterInline().getAllVariables();
					List<String> movedOperationVariables = inlineRef.getInlinedOperation().getAllVariables();
					if(originalOperationVariables.contains(candidate.getOriginalAttribute().getName()) &&
							movedOperationVariables.contains(candidate.getMovedAttribute().getName())) {
						count++;
					}
				}
			}
		}
		UMLClassBaseDiff sourceClassDiff = getUMLClassDiff(candidate.getSourceClassName());
		UMLClassBaseDiff targetClassDiff = getUMLClassDiff(candidate.getTargetClassName());
		if(sourceClassDiff != null) {
			UMLType targetSuperclass = null;
			if(targetClassDiff != null) {
				targetSuperclass = targetClassDiff.getSuperclass();
			}
			List<UMLAttribute> addedAttributes = sourceClassDiff.getAddedAttributes();
			for(UMLAttribute addedAttribute : addedAttributes) {
				if(looksLikeSameType(addedAttribute.getType().getClassType(), candidate.getTargetClassName())) {
					count++;
				}
				if(targetSuperclass != null && looksLikeSameType(addedAttribute.getType().getClassType(), targetSuperclass.getClassType())) {
					count++;
				}
				if(targetClassDiff != null) {
					for(UMLType addedImplementedInterface : targetClassDiff.getAddedImplementedInterfaces()) {
						if(looksLikeSameType(addedAttribute.getType().getClassType(), addedImplementedInterface.getClassType())) {
							count++;
						}
					}
				}
			}
			List<UMLAttribute> originalAttributes = sourceClassDiff.originalClassAttributesOfType(candidate.getTargetClassName());
			List<UMLAttribute> nextAttributes = sourceClassDiff.nextClassAttributesOfType(candidate.getTargetClassName());
			if(targetSuperclass != null) {
				originalAttributes.addAll(sourceClassDiff.originalClassAttributesOfType(targetSuperclass.getClassType()));
				nextAttributes.addAll(sourceClassDiff.nextClassAttributesOfType(targetSuperclass.getClassType()));
			}
			if(targetClassDiff != null) {
				for(UMLType addedImplementedInterface : targetClassDiff.getAddedImplementedInterfaces()) {
					originalAttributes.addAll(sourceClassDiff.originalClassAttributesOfType(addedImplementedInterface.getClassType()));
					nextAttributes.addAll(sourceClassDiff.nextClassAttributesOfType(addedImplementedInterface.getClassType()));
				}
			}
			Set<UMLAttribute> intersection = new LinkedHashSet<UMLAttribute>(originalAttributes);
			intersection.retainAll(nextAttributes);
			if(!intersection.isEmpty()) {
				count++;
			}
		}
		if(sourceClassDiff != null && targetClassDiff != null) {
			boolean parameterDeletedFromConstructor = false;
			for(UMLOperationBodyMapper mapper : sourceClassDiff.getOperationBodyMapperList()) {
				if(mapper.getContainer1().isConstructor() && mapper.getContainer2().isConstructor()) {
					if(mapper.getOperationSignatureDiff().isPresent()) {
						UMLOperationDiff signatureDiff = mapper.getOperationSignatureDiff().get();
						for(VariableDeclaration parameter : signatureDiff.getRemovedParameters()) {
							if(parameter.getVariableDeclaration().toString().equals(candidate.getOriginalAttribute().getVariableDeclaration().toString())) {
								parameterDeletedFromConstructor = true;
								break;
							}
						}
					}
				}
			}
			boolean parameterAddedToConstructor = false;
			for(UMLOperationBodyMapper mapper : targetClassDiff.getOperationBodyMapperList()) {
				if(mapper.getContainer1().isConstructor() && mapper.getContainer2().isConstructor()) {
					if(mapper.getOperationSignatureDiff().isPresent()) {
						UMLOperationDiff signatureDiff = mapper.getOperationSignatureDiff().get();
						for(VariableDeclaration parameter : signatureDiff.getAddedParameters()) {
							if(parameter.getVariableDeclaration().toString().equals(candidate.getMovedAttribute().getVariableDeclaration().toString())) {
								parameterAddedToConstructor = true;
								break;
							}
						}
					}
				}
			}
			if(parameterDeletedFromConstructor && parameterAddedToConstructor) {
				count++;
			}
		}
		//moved from inner class
		if(sourceClassDiff != null && targetClassDiff != null &&
				targetClassDiff.getOriginalClass().isInnerClass(sourceClassDiff.getOriginalClass()) &&
				targetClassDiff.getNextClass().isInnerClass(sourceClassDiff.getNextClass())) {
			count++;
		}
		//moved to superclass
		if(candidate.getRefactoringType().equals(RefactoringType.PULL_UP_ATTRIBUTE)) {
			count++;
		}
		return count;
	}

	private boolean sourceClassImportsSuperclassOfTargetClass(String sourceClassName, String targetClassName) {
		UMLClassBaseDiff targetClassDiff = getUMLClassDiff(targetClassName);
		if(targetClassDiff != null && targetClassDiff.getSuperclass() != null) {
			UMLClassBaseDiff superclassOfTargetClassDiff = getUMLClassDiff(targetClassDiff.getSuperclass());
			if(superclassOfTargetClassDiff != null) {
				return sourceClassImportsTargetClass(sourceClassName, superclassOfTargetClassDiff.getNextClassName());
			}
		}
		return false;
	}

	private boolean sourceClassImportsTargetClass(String sourceClassName, String targetClassName) {
		UMLClassBaseDiff classDiff = getUMLClassDiff(sourceClassName);
		if(classDiff == null) {
			classDiff = getUMLClassDiff(UMLType.syntheticType(sourceClassName, Constants.JAVA));
		}
		if(classDiff != null) {
			return classDiff.nextClassImportsType(targetClassName) || classDiff.originalClassImportsType(targetClassName);
		}
		UMLClass removedClass = getRemovedClass(sourceClassName);
		if(removedClass == null) {
			removedClass = looksLikeRemovedClass(UMLType.syntheticType(sourceClassName, Constants.JAVA));
		}
		if(removedClass != null) {
			return removedClass.importsType(targetClassName);
		}
		return false;
	}

	private boolean targetClassImportsSourceClass(String sourceClassName, String targetClassName) {
		UMLClassBaseDiff classDiff = getUMLClassDiff(targetClassName);
		if(classDiff == null) {
			classDiff = getUMLClassDiff(UMLType.syntheticType(targetClassName, Constants.JAVA));
		}
		if(classDiff != null) {
			return classDiff.originalClassImportsType(sourceClassName) || classDiff.nextClassImportsType(sourceClassName);
		}
		UMLClass addedClass = getAddedClass(targetClassName);
		if(addedClass == null) {
			addedClass = looksLikeAddedClass(UMLType.syntheticType(targetClassName, Constants.JAVA));
		}
		if(addedClass != null) {
			return addedClass.importsType(sourceClassName);
		}
		return false;
	}

	public List<UMLAttribute> getAttributesInAddedClasses() {
		List<UMLAttribute> addedAttributes = new ArrayList<UMLAttribute>();
		for(UMLClass umlClass : addedClasses) {
			addedAttributes.addAll(umlClass.getAttributes());
			addedAttributes.addAll(umlClass.getEnumConstants());
		}
		return addedAttributes;
	}

	//the object literal initializing the attribute is an object class, which is reported as Replace Anonymous With Class,
	//i.e., classExtractor: createClassExtractor({...}) -> const javaClassConfig: ClassExtractionConfig = {...}
	private boolean initializerModeledAsObject(UMLAttribute attribute) {
		VariableDeclaration variableDeclaration = attribute.getVariableDeclaration();
		if(childModel == null || variableDeclaration == null || variableDeclaration.getInitializer() == null) {
			return false;
		}
		LocationInfo initializer = variableDeclaration.getInitializer().getLocationInfo();
		for(UMLClass umlClass : childModel.getClassList()) {
			LocationInfo location = umlClass.getLocationInfo();
			if(umlClass.isObject() && location.getFilePath().equals(initializer.getFilePath()) &&
					location.getStartOffset() == initializer.getStartOffset() && location.getEndOffset() == initializer.getEndOffset()) {
				return true;
			}
		}
		return false;
	}

	public List<UMLAttribute> getAddedAttributesInCommonClasses() {
		List<UMLAttribute> addedAttributes = new ArrayList<UMLAttribute>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			addedAttributes.addAll(classDiff.getAddedAttributesExceptFieldReplacements());
			addedAttributes.addAll(classDiff.getAddedEnumConstants());
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			addedAttributes.addAll(classDiff.getAddedAttributesExceptFieldReplacements());
			addedAttributes.addAll(classDiff.getAddedEnumConstants());
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			addedAttributes.addAll(classDiff.getAddedAttributesExceptFieldReplacements());
			addedAttributes.addAll(classDiff.getAddedEnumConstants());
		}
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			addedAttributes.addAll(classTypeAliasDiff.getAddedAttributes());
		}
		return addedAttributes;
	}

	public List<UMLAttribute> getRemovedAttributesInCommonClasses() {
		List<UMLAttribute> removedAttributes = new ArrayList<UMLAttribute>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			removedAttributes.addAll(classDiff.getRemovedAttributes());
			removedAttributes.addAll(classDiff.getRemovedEnumConstants());
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			removedAttributes.addAll(classDiff.getRemovedAttributes());
			removedAttributes.addAll(classDiff.getRemovedEnumConstants());
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			removedAttributes.addAll(classDiff.getRemovedAttributes());
			removedAttributes.addAll(classDiff.getRemovedEnumConstants());
		}
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			removedAttributes.addAll(classTypeAliasDiff.getRemovedAttributes());
		}
		return removedAttributes;
	}

	private List<UMLOperation> getOperationsInRemovedClasses() {
		List<UMLOperation> removedOperations = new ArrayList<UMLOperation>();
		for(UMLClass removedClass : removedClasses) {
			//if(!removedClass.isTopLevel()) {
			UMLClassBaseDiff parentModule = getUMLClassDiff(removedClass.getPackageName() + ".__module__");
			if(parentModule != null) {
				for(UMLOperation operation : removedClass.getOperations()) {
					if(!parentModule.containsMapperForOperation1(operation) && !operation.isGetter() && !operation.isSetter() && !operation.getName().equals("build")) {
						removedOperations.add(operation);
					}
				}
			}
			else {
				for(UMLOperation operation : removedClass.getOperations()) {
					if(!operation.isGetter() && !operation.isSetter() && !operation.getName().equals("build")) {
						removedOperations.add(operation);
					}
				}
			}
			//}
		}
		return removedOperations;
	}

	private List<UMLOperation> getOperationsInAddedClasses() {
		List<UMLOperation> addedOperations = new ArrayList<UMLOperation>();
		for(UMLClass addedClass : addedClasses) {
			for(UMLOperation operation : addedClass.getOperations()) {
				//check if the method is moved
				boolean movedMethod = false;
				int count = 0;
				for(Refactoring r : refactorings) {
					if(r instanceof MoveOperationRefactoring) {
						MoveOperationRefactoring move = (MoveOperationRefactoring)r;
						if(move.getMovedOperation().equals(operation) && count < refactorings.size()-1) {
							movedMethod = true;
							break;
						}
					}
					count++;
				}
				if(!movedMethod) {
					addedOperations.add(operation);
				}
			}
		}
		return addedOperations;
	}

	private List<UMLOperation> getAddedOperationsInCommonClasses() {
		List<UMLOperation> addedOperations = new ArrayList<UMLOperation>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			addedOperations.addAll(classDiff.getAddedOperations());
		}
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			addedOperations.addAll(classTypeAliasDiff.getAddedOperations());
		}
		return addedOperations;
	}

	private List<UMLOperation> getRemovedOperationsConvertedToAbstractInCommonClasses() {
		List<UMLOperation> removedOperations = new ArrayList<UMLOperation>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				//an arrow function with an expression body is not abstract, i.e., const refetch = useCallback((variables) => subscription.refetch(variables), ...)
				if(mapper.getOperation1() != null && mapper.getContainer1().getBody() != null && mapper.getContainer2().getBody() == null &&
						!(mapper.getOperation2() != null && mapper.getOperation2().getDefaultExpression() != null)) {
					removedOperations.add(mapper.getOperation1());
				}
			}
		}
		return removedOperations;
	}

	//the statements of a moved method left behind in an added method calling it, like UMLClassBaseDiff.codeMovedToAddedCaller for the methods of a class,
	//i.e., createEvent(e, chart) of the object returned by platform.dom moved to a function of the module, whose added fromNativeEvent(event, chart)
	//keeps var relativePosition = helpers.getRelativePosition(e, chart); and calls createEvent(type, chart, pos.x, pos.y, event) (Chart.js 312773ba)
	private void checkForCodeMovedToAddedCallers(List<UMLOperation> addedOperations) throws RefactoringMinerTimedOutException {
		for(Refactoring r : new ArrayList<>(refactorings)) {
			if(r instanceof MoveOperationRefactoring move) {
				UMLOperationBodyMapper mapper = move.getBodyMapper();
				for(UMLOperation addedOperation : addedOperations) {
					UMLOperationBodyMapper moveCodeMapper = UMLClassBaseDiff.codeMovedToAddedCaller(mapper, addedOperation, mapper.getClassDiff());
					if(moveCodeMapper != null) {
						refactorings.add(new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_TO_ADDED));
					}
				}
			}
		}
	}

	private List<UMLOperation> getAddedAndExtractedOperationsInCommonClasses() throws RefactoringMinerTimedOutException {
		List<UMLOperation> addedOperations = new ArrayList<UMLOperation>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			addedOperations.addAll(classDiff.getAddedOperations());
			addedOperations.addAll(classDiff.getAddedNestedOperationsRecursively());
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				Set<UMLAnonymousClassDiff> diffs = mapper.getAnonymousClassDiffs();
				for(UMLAnonymousClassDiff diff : diffs) {
					addedOperations.addAll(diff.getAddedOperations());
				}
			}
			for(Refactoring ref : classDiff.getRefactoringsBeforePostProcessing()) {
				if(ref instanceof ExtractOperationRefactoring) {
					ExtractOperationRefactoring extractRef = (ExtractOperationRefactoring)ref;
					VariableDeclarationContainer extractedOperation = extractRef.getExtractedOperation();
					if(extractedOperation instanceof UMLOperation op)
						addedOperations.add(op);
				}
			}
		}
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			addedOperations.addAll(classTypeAliasDiff.getAddedOperations());
		}
		return addedOperations;
	}

	private List<UMLOperation> getAddedOperationsInMovedAndRenamedClasses() {
		List<UMLOperation> addedOperations = new ArrayList<UMLOperation>();
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			addedOperations.addAll(classDiff.getAddedOperations());
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			addedOperations.addAll(classDiff.getAddedOperations());
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			addedOperations.addAll(classDiff.getAddedOperations());
		}
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			addedOperations.addAll(classTypeAliasDiff.getAddedOperations());
		}
		return addedOperations;
	}

	private List<UMLOperation> getRemovedOperationsInCommonClasses() {
		List<UMLOperation> removedOperations = new ArrayList<UMLOperation>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			removedOperations.addAll(classDiff.getRemovedOperations());
		}
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			removedOperations.addAll(classTypeAliasDiff.getRemovedOperations());
		}
		return removedOperations;
	}

	private List<UMLOperation> getRemovedOperationsInCommonMovedRenamedClasses() {
		List<UMLOperation> removedOperations = new ArrayList<UMLOperation>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			removedOperations.addAll(classDiff.getRemovedOperations());
			removedOperations.addAll(classDiff.getRemovedNestedOperationsRecursively());
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				Set<UMLAnonymousClassDiff> diffs = mapper.getAnonymousClassDiffs();
				for(UMLAnonymousClassDiff diff : diffs) {
					removedOperations.addAll(diff.getRemovedOperations());
				}
			}
			for(Refactoring ref : classDiff.getRefactoringsBeforePostProcessing()) {
				if(ref instanceof InlineOperationRefactoring) {
					InlineOperationRefactoring inlineRef = (InlineOperationRefactoring)ref;
					removedOperations.add(inlineRef.getInlinedOperation());
				}
			}
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			removedOperations.addAll(classDiff.getRemovedOperations());
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			removedOperations.addAll(classDiff.getRemovedOperations());
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			removedOperations.addAll(classDiff.getRemovedOperations());
		}
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			removedOperations.addAll(classTypeAliasDiff.getRemovedOperations());
		}
		return removedOperations;
	}

	private List<UMLOperation> getRemovedAndInlinedOperationsInCommonClasses() throws RefactoringMinerTimedOutException {
		List<UMLOperation> removedOperations = new ArrayList<UMLOperation>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			removedOperations.addAll(classDiff.getRemovedOperations());
			for(Refactoring ref : classDiff.getRefactoringsBeforePostProcessing()) {
				//a method inlined to several methods is listed once, i.e., isStartMin() inlined to contains(range) and isEmpty() (commons-lang 13e38e1f)
				if(ref instanceof InlineOperationRefactoring inlineRef && !removedOperations.contains(inlineRef.getInlinedOperation())) {
					removedOperations.add(inlineRef.getInlinedOperation());
				}
			}
		}
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			removedOperations.addAll(classTypeAliasDiff.getRemovedOperations());
		}
		return removedOperations;
	}

	private List<UMLOperationBodyMapper> getOperationBodyMappersInCommonAndRenamedClasses() {
		List<UMLOperationBodyMapper> mappers = new ArrayList<UMLOperationBodyMapper>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			mappers.addAll(classDiff.getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			mappers.addAll(classDiff.getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		}
		return mappers;
	}

	private List<UMLOperationBodyMapper> getOperationBodyMappersInCommonClasses() {
		List<UMLOperationBodyMapper> mappers = new ArrayList<UMLOperationBodyMapper>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			mappers.addAll(classDiff.getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		}
		return mappers;
	}

	private List<UMLOperationBodyMapper> getOperationBodyMappersInMovedClasses() {
		List<UMLOperationBodyMapper> mappers = new ArrayList<UMLOperationBodyMapper>();
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			mappers.addAll(classDiff.getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			mappers.addAll(classDiff.getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		}
		return mappers;
	}

	private List<UMLOperationBodyMapper> getOperationBodyMappersInMovedAndRenamedClasses() {
		List<UMLOperationBodyMapper> mappers = new ArrayList<UMLOperationBodyMapper>();
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			mappers.addAll(classDiff.getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			mappers.addAll(classDiff.getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			mappers.addAll(classDiff.getOperationBodyMapperListIncludingNestedMappersInAnonymousClassDiffs());
		}
		return mappers;
	}

	private List<ExtractClassRefactoring> identifyExtractClassRefactorings(List<? extends UMLClassBaseDiff> classDiffs) throws RefactoringMinerTimedOutException {
		List<ExtractClassRefactoring> refactorings = new ArrayList<ExtractClassRefactoring>();
		for(UMLClass addedClass : addedClasses) {
			TreeSet<CandidateExtractClassRefactoring> candidates = new TreeSet<CandidateExtractClassRefactoring>();
			UMLType addedClassSuperType = addedClass.getSuperclass();
			if(!addedClass.isInterface()) {
				for(UMLClassBaseDiff classDiff : classDiffs) {
					//an object literal (not a Kotlin object declaration) is a value, and not extracted from the members of a type, i.e., const tabsProps = { namespace, initialAggregation, ... }
					//in the component CollectionTab is not extracted from type CollectionState = { ...; initialAggregation?: unknown; ... } (compass 63036d30)
					if(addedClass.isObject() && addedClass.getLocationInfo().getCodeElementType() != CodeElementType.OBJECT_DECLARATION &&
							(classDiff.getOriginalClass().isTypeAlias() || classDiff.getOriginalClass().isInterface())) {
						continue;
					}
					UMLType classDiffSuperType = classDiff.getNewSuperclass();
					boolean commonSuperType = addedClassSuperType != null && classDiffSuperType != null &&
							addedClassSuperType.getClassType().equals(classDiffSuperType.getClassType());
					boolean commonInterface = false;
					for(UMLType addedClassInterface : addedClass.getImplementedInterfaces()) {
						for(UMLType classDiffInterface : classDiff.getNextClass().getImplementedInterfaces()) {
							if(addedClassInterface.getClassType().equals(classDiffInterface.getClassType())) {
								commonInterface = true;
								break;
							}
						}
						if(commonInterface)
							break;
					}
					boolean extendsAddedClass = classDiff.getNewSuperclass() != null &&
							addedClass.getName().endsWith("." + classDiff.getNewSuperclass().getClassType());
					UMLAttribute attributeOfExtractedClassType = attributeOfExtractedClassType(addedClass, classDiff);
					boolean isTestClass =  addedClass.isTestClass() && classDiff.getOriginalClass().isTestClass();
					UMLImportListDiff importDiff = classDiff.getImportDiffList();
					boolean foundInAddedImport = false;
					if(importDiff != null) {
						for(UMLImport addedImport : importDiff.getAddedImports()) {
							if(addedImport.getName().contains(addedClass.getName())) {
								foundInAddedImport = true;
							}
						}
					}
					if((!commonSuperType && !commonInterface && !extendsAddedClass) || attributeOfExtractedClassType != null || isTestClass || foundInAddedImport) {
						Set<VariableDeclaration> variablesOfExtractedClassType = variablesOfExtractedClassType(addedClass, classDiff);
						ExtractClassRefactoring refactoring = atLeastOneCommonAttributeOrOperation(addedClass, classDiff, attributeOfExtractedClassType, variablesOfExtractedClassType, foundInAddedImport);
						if(refactoring != null) {
							CandidateExtractClassRefactoring candidate = new CandidateExtractClassRefactoring(classDiff, refactoring, classMoveDiffList);
							candidates.add(candidate);
						}
					}
				}
			}
			if(!candidates.isEmpty()) {
				CandidateExtractClassRefactoring firstCandidate = candidates.first();
				if(firstCandidate.innerClassExtract() || firstCandidate.subclassExtract() || firstCandidate.sameFileExtract()) {
					detectSubRefactorings(firstCandidate.getClassDiff(),
							firstCandidate.getRefactoring().getExtractedClass(),
							firstCandidate.getRefactoring().getRefactoringType());
					refactorings.add(firstCandidate.getRefactoring());
				}
				else {
					for(CandidateExtractClassRefactoring candidate : candidates) {
						detectSubRefactorings(candidate.getClassDiff(),
								candidate.getRefactoring().getExtractedClass(),
								candidate.getRefactoring().getRefactoringType());
						refactorings.add(candidate.getRefactoring());
					}
				}
			}
		}
		return refactorings;
	}

	private Set<VariableDeclaration> variablesOfExtractedClassType(UMLClass umlClass, UMLClassBaseDiff classDiff) {
		Set<VariableDeclaration> set = new LinkedHashSet<>();
		for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
			for(AbstractCodeFragment fragment : mapper.getNonMappedLeavesT2()) {
				if(fragment.getVariableDeclarations().size() > 0) {
					VariableDeclaration variable = fragment.getVariableDeclarations().get(0);
					if(umlClass.getName().endsWith("." + variable.getType().getClassType()) ||
							umlClass.getName().equals(variable.getType().getClassType())) {
						set.add(variable);
					}
				}
			}
		}
		return set;
	}

	private UMLAttribute attributeOfExtractedClassType(UMLClass umlClass, UMLClassBaseDiff classDiff) {
		List<UMLAttribute> addedAttributes = classDiff.getAddedAttributes();
		for(UMLAttribute addedAttribute : addedAttributes) {
			if(umlClass.getName().endsWith("." + addedAttribute.getType().getClassType()) ||
					umlClass.getName().equals(addedAttribute.getType().getClassType())) {
				return addedAttribute;
			}
		}
		return null;
	}

	private boolean testMethodsMovedToAddedTestClass(UMLClass umlClass, UMLClassBaseDiff classDiff, Map<UMLOperation, UMLOperation> commonOperations) {
		if(commonOperations.isEmpty() || !umlClass.isTestClass() || !classDiff.getOriginalClass().isTestClass()) {
			return false;
		}
		for(Map.Entry<UMLOperation, UMLOperation> entry : commonOperations.entrySet()) {
			if(!entry.getKey().hasTestAnnotation() || !(entry.getValue().hasTestAnnotation() || entry.getValue().hasParameterizedTestAnnotation())) {
				return false;
			}
			if(!similarTestBodies(entry.getKey(), entry.getValue())) {
				return false;
			}
		}
		return true;
	}

	//at least half of the statements of the shorter test body appear identically in the other test body
	private static boolean similarTestBodies(UMLOperation operation1, UMLOperation operation2) {
		if(operation1.getBody() == null || operation2.getBody() == null) {
			return false;
		}
		List<String> leaves1 = new ArrayList<>();
		for(AbstractCodeFragment leaf : operation1.getBody().getCompositeStatement().getLeaves()) {
			leaves1.add(leaf.getString());
		}
		List<String> leaves2 = new ArrayList<>();
		for(AbstractCodeFragment leaf : operation2.getBody().getCompositeStatement().getLeaves()) {
			leaves2.add(leaf.getString());
		}
		int minSize = Math.min(leaves1.size(), leaves2.size());
		if(minSize == 0) {
			return false;
		}
		int identical = 0;
		for(String leaf : leaves1) {
			if(leaves2.remove(leaf)) {
				identical++;
			}
		}
		return identical * 2 >= minSize;
	}

	private ExtractClassRefactoring atLeastOneCommonAttributeOrOperation(UMLClass umlClass, UMLClassBaseDiff classDiff, UMLAttribute attributeOfExtractedClassType, Set<VariableDeclaration> variablesOfExtractedClassType, boolean addedClassFoundInAddedImport) {
		Map<UMLOperation, UMLOperation> commonOperations = new LinkedHashMap<>();
		for(UMLOperation operation : classDiff.getRemovedOperations()) {
			if(!operation.isConstructor() && !operation.overridesObject()) {
				UMLOperation matchedOperation = umlClass.operationWithTheSameSignatureIgnoringChangedTypes(operation);
				if(matchedOperation != null &&
						operation.getAnonymousClassList().size() == matchedOperation.getAnonymousClassList().size() &&
						operation.getSynchronizedStatements().size() == matchedOperation.getSynchronizedStatements().size()) {
					AbstractCall call1 = operation.singleStatementCallingMethod();
					AbstractCall call2 = matchedOperation.singleStatementCallingMethod();
					boolean incompatible = (call1 != null && call2 == null) || (call1 == null && call2 != null);
					if(!incompatible) {
						commonOperations.put(operation, matchedOperation);
					}
				}
				if(matchedOperation == null && !operation.hasEmptyBody()) {
					matchedOperation = umlClass.operationWithIdenticalBody(operation);
					if(matchedOperation != null && matchedOperation.singleThrowStatement() == null) {
						commonOperations.put(operation, matchedOperation);
					}
				}
			}
		}
		for(UMLOperation operation : classDiff.getRemovedOperations()) {
			if(!operation.isConstructor() && !operation.overridesObject() && !commonOperations.containsKey(operation)) {
				List<UMLOperation> matchedOperations = umlClass.operationsWithTheSameName(operation);
				for(UMLOperation matchedOperation : matchedOperations) {
					if(!commonOperations.containsValue(matchedOperation)) {
						boolean matchedOperationEmptyBody = matchedOperation.getBody() == null || matchedOperation.hasEmptyBody();
						boolean operationEmptyBody = operation.getBody() == null || operation.hasEmptyBody();
						Set<String> commonParameters = operation.commonParameters(matchedOperation);
						if(matchedOperationEmptyBody == operationEmptyBody && (commonParameters.size() > 0 || operation.getParameters().size() == matchedOperation.getParameters().size()) &&
								operation.getAnonymousClassList().size() == matchedOperation.getAnonymousClassList().size() &&
								operation.getSynchronizedStatements().size() == matchedOperation.getSynchronizedStatements().size()) {
							AbstractCall call1 = operation.singleStatementCallingMethod();
							AbstractCall call2 = matchedOperation.singleStatementCallingMethod();
							boolean incompatible = (call1 != null && call2 == null) || (call1 == null && call2 != null);
							if(!incompatible) {
								commonOperations.put(operation, matchedOperation);
							}
						}
					}
				}
			}
		}
		Map<UMLAttribute, UMLAttribute> commonAttributes = new LinkedHashMap<>();
		for(UMLAttribute attribute : classDiff.getRemovedAttributes()) {
			UMLAttribute matchedAttribute = umlClass.attributeWithTheSameNameIgnoringChangedType(attribute);
			if(matchedAttribute != null) {
				if(!valueMovedIntoTypeMember(attribute, matchedAttribute, umlClass)) {
					commonAttributes.put(attribute, matchedAttribute);
				}
			}
			else if(attributeOfExtractedClassType != null) {
				for(UMLAttribute addedClassAttribute : umlClass.getAttributes()) {
					if(attribute.getType().equalClassType(addedClassAttribute.getType())) {
						String[] tokens1 = LeafType.splitCamelCase(attribute.getName());
						String[] tokens2 = LeafType.splitCamelCase(addedClassAttribute.getName());
						boolean matchFound = false;
						for(String token1 : tokens1) {
							for(String token2 : tokens2) {
								if(token1.toLowerCase().equals(token2.toLowerCase())) {
									matchFound = true;
									break;
								}
							}
						}
						if(matchFound) {
							commonAttributes.put(attribute, addedClassAttribute);
						}
					}
				}
			}
		}
		for(UMLAttributeDiff diff : classDiff.getAttributeDiffList()) {
			if(umlClass.getNonQualifiedName().equals(diff.getAddedAttribute().getType().getClassType()) && diff.isTypeChanged()) {
				for(UMLAttribute matchedAttribute : umlClass.getAttributes()) {
					if(diff.getRemovedAttribute().getType().equalClassType(matchedAttribute.getType())) {
						commonAttributes.put(diff.getRemovedAttribute(), matchedAttribute);
					}
				}
			}
		}
		int threshold = 1;
		if(attributeOfExtractedClassType != null || variablesOfExtractedClassType.size() > 0 || classDiff.getNextClass().isInnerClass(umlClass) || addedClassFoundInAddedImport || testMethodsMovedToAddedTestClass(umlClass, classDiff, commonOperations))
			threshold = 0;
		boolean innerClassExtracted = false;
		for(UMLClassRenameDiff diff : classRenameDiffList) {
			if(classDiff.getOriginalClass().isInnerClass(diff.getOriginalClass()) && umlClass.isInnerClass(diff.getNextClass())) {
				innerClassExtracted = true;
			}
		}
		for(UMLClassMoveDiff diff : classMoveDiffList) {
			if(classDiff.getOriginalClass().isInnerClass(diff.getOriginalClass()) && umlClass.isInnerClass(diff.getNextClass())) {
				innerClassExtracted = true;
			}
		}
		boolean subclassExtraction = false;
		if(umlClass.getSuperclass() != null && classDiff.getNextClassName().endsWith(umlClass.getSuperclass().getClassType())) {
			boolean skip = false;
			if(commonAttributes.size() == 0 && commonOperations.size() == 1) {
				Map.Entry<UMLOperation, UMLOperation> entry = commonOperations.entrySet().iterator().next();
				if(entry.getKey().isGetter() || entry.getValue().isGetter()) {
					skip = true;
				}
				if(entry.getKey().singleReturnStatement() != null ^ entry.getValue().singleReturnStatement() != null) {
					skip = true;
				}
				if(childModel.getClassList().size() == 2 && parentModel.getClassList().size() == 1 && !childModel.isPartial() && !parentModel.isPartial()) {
					skip = false;
				}
			}
			if(!skip) {
				subclassExtraction = true;
			}
		}
		if((commonOperations.size() > threshold || commonAttributes.size() > threshold || ((innerClassExtracted || subclassExtraction) && commonOperations.size() + commonAttributes.size() >= 1)) &&
				!onlyRetypedTypeAliasMembers(classDiff.getOriginalClass(), umlClass)) {
			ExtractClassRefactoring extractClassRefactoring = new ExtractClassRefactoring(umlClass, classDiff, commonOperations, commonAttributes, attributeOfExtractedClassType);
			Set<UMLAttributeDiff> diffsToBeRemoved = new LinkedHashSet<UMLAttributeDiff>();
			for(UMLAttributeDiff diff : classDiff.getAttributeDiffList()) {
				if(diff.getAddedAttribute().equals(extractClassRefactoring.getAttributeOfExtractedClassTypeInOriginalClass()) &&
						extractClassRefactoring.getExtractedAttributes().keySet().contains(diff.getRemovedAttribute())) {
					diffsToBeRemoved.add(diff);
				}
			}
			for(UMLAttributeDiff diff : diffsToBeRemoved) {
				classDiff.getAttributeDiffList().remove(diff);
				classDiff.getAddedAttributes().add(diff.getAddedAttribute());
				classDiff.getRemovedAttributes().add(diff.getRemovedAttribute());
			}
			return extractClassRefactoring;
		}
		return null;
	}

	private List<CollapseHierarchyRefactoring> identifyCollapseHierarchyRefactorings() throws RefactoringMinerTimedOutException {
		List<CollapseHierarchyRefactoring> refactorings = new ArrayList<CollapseHierarchyRefactoring>();
		for(UMLClass removedClass : removedClasses) {
			for(UMLRealization removedRealization : removedRealizations) {
				UMLClass client = removedRealization.getClient();
				UMLClassBaseDiff supplierClassDiff = getUMLClassDiff(UMLType.syntheticType(removedRealization.getSupplier(), client.getLANG()));
				if(removedClass.equals(client) && supplierClassDiff != null) {
					int commonOperations = 0;
					for(UMLOperation operation : removedClass.getOperations()) {
						if(supplierClassDiff.containsConcreteOperationWithTheSameSignatureInNextClass(operation)) {
							commonOperations++;
						}
					}
					if(commonOperations > 0) {
						CollapseHierarchyRefactoring refactoring = new CollapseHierarchyRefactoring(removedClass, supplierClassDiff.getNextClass());
						refactorings.add(refactoring);
						for(UMLOperation removedOperation : removedClass.getOperations()) {
							UMLOperation addedOperation = supplierClassDiff.containsAddedOperationWithTheSameSignature(removedOperation);
							if(addedOperation != null) {
								supplierClassDiff.getAddedOperations().remove(addedOperation);
								UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(removedOperation, addedOperation, supplierClassDiff);
								Refactoring ref = new PullUpOperationRefactoring(mapper);
								this.refactorings.add(ref);
								this.refactorings.addAll(mapper.getRefactorings());
								checkForExtractedOperationsWithinMovedMethod(mapper, supplierClassDiff.getRemovedOperations(), supplierClassDiff.getAddedOperations(), supplierClassDiff);
							}
						}
						for(UMLAttribute removedAttribute : removedClass.getAttributes()) {
							UMLAttribute addedAttribute = supplierClassDiff.containsAddedAttributeWithTheSameSignature(removedAttribute);
							if(addedAttribute != null) {
								supplierClassDiff.getAddedAttributes().remove(addedAttribute);
								Refactoring ref = new PullUpAttributeRefactoring(removedAttribute, addedAttribute);
								this.refactorings.add(ref);
							}
						}
					}
				}
			}
		}
		return refactorings;
	}

	private List<ExtractSuperclassRefactoring> identifyExtractSuperclassRefactorings() throws RefactoringMinerTimedOutException {
		List<ExtractSuperclassRefactoring> refactorings = new ArrayList<ExtractSuperclassRefactoring>();
		for(UMLClass addedClass : addedClasses) {
			if(addedClass.isModule() && addedClass.getAttributes().isEmpty() && addedClass.getOperations().isEmpty()) {
				continue;
			}
			Set<UMLClass> subclassSetBefore = new LinkedHashSet<UMLClass>();
			Set<UMLClass> subclassSetAfter = new LinkedHashSet<UMLClass>();
			String addedClassName = addedClass.getName();
			for(UMLGeneralization addedGeneralization : addedGeneralizations) {
				processAddedGeneralization(addedClass, subclassSetBefore, subclassSetAfter, addedGeneralization);
			}
			for(UMLGeneralizationDiff generalizationDiff : generalizationDiffList) {
				UMLGeneralization addedGeneralization = generalizationDiff.getAddedGeneralization();
				UMLGeneralization removedGeneralization = generalizationDiff.getRemovedGeneralization();
				if(!addedGeneralization.getParent().equals(removedGeneralization.getParent())) {
					boolean inferRename = addedGeneralization.getChild().getName().endsWith(addedGeneralization.getParent()) &&
							removedGeneralization.getChild().getName().endsWith(removedGeneralization.getParent());
					UMLClassBaseDiff classDiff = getUMLClassDiff(UMLType.syntheticType(removedGeneralization.getParent(), addedClass.getLANG()));
					if(!(classDiff instanceof UMLClassMoveDiff) && !(classDiff instanceof UMLClassRenameDiff) && !inferRename) {
						processAddedGeneralization(addedClass, subclassSetBefore, subclassSetAfter, addedGeneralization);
					}
				}
			}
			Map<String, Integer> nonConflictingSourceFolders = new LinkedHashMap<String, Integer>();
			Map<String, Integer> conflictingSourceFolders = new LinkedHashMap<String, Integer>();
			for(UMLRealization addedRealization : addedRealizations) {
				String supplier = addedRealization.getSupplier();
				if(addedClass.getLocationInfo().getSourceFolder().equals(addedRealization.getClient().getLocationInfo().getSourceFolder())) {
					if(nonConflictingSourceFolders.containsKey(supplier))
						nonConflictingSourceFolders.put(supplier, nonConflictingSourceFolders.get(supplier) + 1);
					else
						nonConflictingSourceFolders.put(supplier, 1);
				}
				else {
					if(conflictingSourceFolders.containsKey(supplier))
						conflictingSourceFolders.put(supplier, conflictingSourceFolders.get(supplier) + 1);
					else
						conflictingSourceFolders.put(supplier, 1);
				}
			}
			for(UMLRealization addedRealization : addedRealizations) {
				String supplier = addedRealization.getSupplier();
				boolean conflict = conflictingSourceFolders.containsKey(supplier) && nonConflictingSourceFolders.containsKey(supplier) && conflictingSourceFolders.get(supplier) == nonConflictingSourceFolders.get(supplier);
				if(conflict && !addedClass.getLocationInfo().getSourceFolder().equals(addedRealization.getClient().getLocationInfo().getSourceFolder())) {
					continue;
				}
				if(looksLikeSameType(supplier, addedClassName) && topLevelOrSameOuterClass(addedClass, addedRealization.getClient()) && getAddedClass(addedRealization.getClient().getName()) == null) {
					UMLClassBaseDiff clientClassDiff = getUMLClassDiff(addedRealization.getClient().getName());
					int implementedInterfaceOperations = 0;
					boolean clientImplementsSupplier = false;
					if(clientClassDiff != null) {
						for(UMLOperation interfaceOperation : addedClass.getOperations()) {
							if(clientClassDiff.containsOperationWithTheSameSignatureInOriginalClass(interfaceOperation)) {
								implementedInterfaceOperations++;
							}
						}
						clientImplementsSupplier = clientClassDiff.getOriginalClass().getImplementedInterfaces().contains(UMLType.syntheticType(supplier, clientClassDiff.LANG1));
					}
					if((implementedInterfaceOperations > 0 || addedClass.getOperations().size() == 0) && !clientImplementsSupplier && clientClassDiff != null) {
						subclassSetBefore.add(clientClassDiff.getOriginalClass());
						subclassSetAfter.add(clientClassDiff.getNextClass());
					}
				}
			}
			if(subclassSetBefore.size() > 0) {
				ExtractSuperclassRefactoring extractSuperclassRefactoring = new ExtractSuperclassRefactoring(addedClass, subclassSetBefore, subclassSetAfter);
				refactorings.add(extractSuperclassRefactoring);
			}
		}
		return refactorings;
	}

	//a class matched as moved or renamed cannot be an extracted supertype
	private void removeExtractSuperclassRefactorings(UMLAbstractClass extractedClass) {
		refactorings.removeIf(r -> r instanceof ExtractSuperclassRefactoring extract && extract.getExtractedClass().equals(extractedClass));
	}

	//the added class is the superclass extracted from the class, which the Extract Superclass of all its subclasses reports,
	//i.e., VirtualControlButtons extracted from VirtualJoystickButtons and VirtualThrottleButtons, not once more per subclass
	private static boolean extractedSuperclassOf(UMLAbstractClass addedClass, UMLAbstractClass originalClass, Collection<Refactoring> refactorings) {
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractSuperclassRefactoring extract && extract.getExtractedClass().equals(addedClass) && extract.getUMLSubclassSetBefore().contains(originalClass)) {
				return true;
			}
		}
		return false;
	}

	private void processAddedGeneralization(UMLClass addedClass, Set<UMLClass> subclassSetBefore, Set<UMLClass> subclassSetAfter, UMLGeneralization addedGeneralization) throws RefactoringMinerTimedOutException {
		String parent = addedGeneralization.getParent();
		UMLClass subclass = addedGeneralization.getChild();
		if(looksLikeSameType(parent, addedClass.getName()) && topLevelOrSameOuterClass(addedClass, subclass) && getAddedClass(subclass.getName()) == null) {
			UMLClassBaseDiff subclassDiff = getUMLClassDiff(subclass.getName());
			if(subclassDiff != null) {
				detectSubRefactorings(subclassDiff, addedClass, RefactoringType.EXTRACT_SUPERCLASS);
				subclassSetBefore.add(subclassDiff.getOriginalClass());
				subclassSetAfter.add(subclassDiff.getNextClass());
			}
		}
	}

	//another added class declaring the same attribute received more members removed from the original class
	private boolean addedClassWithHigherArity(UMLClassBaseDiff classDiff, UMLClass addedClass, UMLAttribute removedAttribute) {
		int arity = membersMovedFromOriginalClass(classDiff, addedClass);
		for(UMLClass otherAddedClass : addedClasses) {
			if(!otherAddedClass.equals(addedClass) && otherAddedClass.attributeWithTheSameNameIgnoringChangedType(removedAttribute) != null &&
					membersMovedFromOriginalClass(classDiff, otherAddedClass) > arity) {
				return true;
			}
		}
		return false;
	}

	private static int membersMovedFromOriginalClass(UMLClassBaseDiff classDiff, UMLClass addedClass) {
		UMLClass originalClass = classDiff.getOriginalClass();
		UMLClass nextClass = classDiff.getNextClass();
		int count = 0;
		for(UMLOperation operation : originalClass.getOperations()) {
			if(nextClass.operationWithTheSameSignatureIgnoringChangedTypes(operation) == null && addedClass.operationWithTheSameSignatureIgnoringChangedTypes(operation) != null) {
				count++;
			}
		}
		for(UMLAttribute attribute : originalClass.getAttributes()) {
			if(nextClass.attributeWithTheSameNameIgnoringChangedType(attribute) == null && addedClass.attributeWithTheSameNameIgnoringChangedType(attribute) != null) {
				count++;
			}
		}
		return count;
	}

	//the move of a member to a class of the parent refactoring: up to an extracted superclass, down to an extracted subclass,
	//or else to another class, i.e., the class extracted from, merged into or split from the original class
	private static MoveOperationRefactoring moveOperationRefactoring(UMLOperationBodyMapper mapper, RefactoringType parentType) throws RefactoringMinerTimedOutException {
		return switch(parentType) {
			case EXTRACT_SUPERCLASS -> new PullUpOperationRefactoring(mapper);
			case EXTRACT_SUBCLASS -> new PushDownOperationRefactoring(mapper);
			default -> new MoveOperationRefactoring(mapper);
		};
	}

	private static MoveAttributeRefactoring moveAttributeRefactoring(UMLAttributeDiff attributeDiff, RefactoringType parentType) {
		return switch(parentType) {
			case EXTRACT_SUPERCLASS -> new PullUpAttributeRefactoring(attributeDiff);
			case EXTRACT_SUBCLASS -> new PushDownAttributeRefactoring(attributeDiff);
			default -> new MoveAttributeRefactoring(attributeDiff);
		};
	}

	private void detectSubRefactorings(UMLClassBaseDiff classDiff, UMLClass addedClass, RefactoringType parentType) throws RefactoringMinerTimedOutException {
		int refactoringsBefore = refactorings.size();
		Constants LANG1 = classDiff.LANG1;
		Constants LANG2 = classDiff.LANG2;
		//the operations of the original class already moved to the added class, which the merged class looks up again in the original class,
		//i.e., the constructor DrumPlayer(basePath, streams, desiredLatency) moved to ParallelAudioPlayer(basePath, streams, desiredLatency, isEnabled),
		//and not also to the constructor ParallelAudioPlayer(basePath, streams, desiredLatency) : this(basePath, streams, desiredLatency, true)
		Set<UMLOperation> movedOperations = new HashSet<>();
		for(UMLOperation addedOperation : addedClass.getOperations()) {
			UMLOperation removedOperation = classDiff.containsRemovedOperationWithTheSameSignature(addedOperation);
			if(parentType.equals(RefactoringType.MERGE_CLASS) && removedOperation == null) {
				removedOperation = classDiff.getOriginalClass().operationWithTheSameSignature(addedOperation);
				if(addedOperation.isConstructor() && removedOperation == null) {
					RenamePattern renamePattern = new RenamePattern(classDiff.getOriginalClass().getNonQualifiedName(), classDiff.getNextClass().getNonQualifiedName());
					removedOperation = classDiff.getOriginalClass().operationWithTheSameRenamePattern(addedOperation, renamePattern);
				}
				if(movedOperations.contains(removedOperation)) {
					removedOperation = null;
				}
			}
			List<UMLOperation> removedOperationsWithSameName = classDiff.removedOperationWithTheSameName(addedOperation);
			if(removedOperation == null && removedOperationsWithSameName.size() == 1) {
				removedOperation = removedOperationsWithSameName.get(0);
			}
			if(removedOperation != null) {
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(removedOperation, addedOperation, classDiff);
				int mappings = mapper.mappingsWithoutBlocks();
				List<UMLType> removedParameterTypeList = removedOperation.getParameterTypeList();
				Set<UMLType> parameterTypeIntersection = new LinkedHashSet<>(removedParameterTypeList);
				List<UMLType> addedParameterTypeList = addedOperation.getParameterTypeList();
				parameterTypeIntersection.retainAll(addedParameterTypeList);
				boolean equalParameterNames = removedOperation.getParameterNameList().equals(addedOperation.getParameterNameList()) && removedOperation.getParameterNameList().size() > 0;
				boolean parameterTypeCompatible = parameterTypeIntersection.size() > 0 || addedParameterTypeList.size() == 0 || removedParameterTypeList.size() == 0;
				if(removedOperation.equalSignature(addedOperation) || equalParameterNames || (mappings > 0 && parameterTypeCompatible && mappedElementsMoreThanNonMappedT1AndT2(mappings, mapper))) {
					if(!parentType.equals(RefactoringType.EXTRACT_SUBCLASS)) {
						classDiff.getRemovedOperations().remove(removedOperation);
					}
					MoveOperationRefactoring ref = moveOperationRefactoring(mapper, parentType);
					movedOperations.add(removedOperation);
					this.refactorings.add(ref);
					refactorings.addAll(mapper.getRefactorings());
					for(CandidateAttributeRefactoring candidate : mapper.getCandidateAttributeRenames()) {
						String before = PrefixSuffixUtils.normalize(candidate.getOriginalVariableName(), LANG1);
						String after = PrefixSuffixUtils.normalize(candidate.getRenamedVariableName(), LANG2);
						if(before.contains(".") && after.contains(".")) {
							String prefix1 = before.substring(0, before.lastIndexOf(".") + 1);
							String prefix2 = after.substring(0, after.lastIndexOf(".") + 1);
							if(prefix1.equals(prefix2)) {
								before = before.substring(prefix1.length(), before.length());
								after = after.substring(prefix2.length(), after.length());
							}
						}
						Replacement renamePattern = new Replacement(before, after, ReplacementType.VARIABLE_NAME);
						if(renameMap.containsKey(renamePattern)) {
							renameMap.get(renamePattern).add(candidate);
						}
						else {
							Set<CandidateAttributeRefactoring> set = new LinkedHashSet<CandidateAttributeRefactoring>();
							set.add(candidate);
							renameMap.put(renamePattern, set);
						}
					}
				}
			}
		}
		for(Refactoring r : new ArrayList<>(this.refactorings)) {
			if(r instanceof MoveOperationRefactoring) {
				MoveOperationRefactoring moveRefactoring = (MoveOperationRefactoring)r;
				checkForExtractedOperationsWithinMovedMethod(moveRefactoring.getBodyMapper(), classDiff.getRemovedOperations(), addedClass.getOperations(), classDiff);
			}
		}
		for(UMLAttribute addedAttribute : addedClass.getAttributes()) {
			UMLAttribute removedAttribute = classDiff.containsRemovedAttributeWithTheSameSignature(addedAttribute);
			//the attribute with the same name the class diff paired with the added attribute, and not another one with the same name, i.e., type: 'oidc-attempt-connect-notify-device-auth'
			//of the member of the union Action that became OidcNotifyDeviceAuthAction, and not type: 'attempt-connect' of another member (compass 00209272)
			if(removedAttribute == null) {
				for(UMLAttributeDiff diff : classDiff.getAttributeDiffList()) {
					if(diff.getAddedAttribute().equals(addedAttribute) && !diff.isRenamed() && diff.getRemovedAttribute().getUnionMember() >= 0) {
						removedAttribute = diff.getRemovedAttribute();
						break;
					}
				}
			}
			if(parentType.equals(RefactoringType.MERGE_CLASS) && removedAttribute == null) {
				removedAttribute = classDiff.getOriginalClass().attributeWithTheSameSignature(addedAttribute);
			}
			if(removedAttribute == null) {
				removedAttribute = classDiff.containsRemovedAttributeWithTheSameNameIgnoringChangedType(addedAttribute);
			}
			UMLAttributeDiff renameDiff = null;
			if(removedAttribute == null) {
				for(UMLAttributeDiff diff : classDiff.getAttributeDiffList()) {
					//a field that became the backing field of its property is not moved to the added class, which declares a property of the same name,
					//i.e., the virtual followingDuration of an extracted GrabbableBase that the property of the original class overrides
					if((diff.isRenamed() || diff.isTypeChanged()) && diff.getRemovedAttribute().equalsIgnoringChangedVisibility(addedAttribute) && !classDiff.pairsFieldWithBackingField(diff)) {
						renameDiff = diff;
						break;
					}
				}
				if(renameDiff != null) {
					removedAttribute = classDiff.getOriginalClass().containsAttributeWithTheSameSignature(addedAttribute);
				}
			}
			if(removedAttribute != null && parentType.equals(RefactoringType.EXTRACT_SUPERCLASS) && addedClassWithHigherArity(classDiff, addedClass, removedAttribute)) {
				removedAttribute = null;
			}
			if(removedAttribute != null) {
				classDiff.getRemovedAttributes().remove(removedAttribute);
				//the attribute moved to the added class is no longer renamed in the original class, i.e., file_index moved to the extracted MultiFileScanJob instead of renamed to scan_chunk_file_index,
				//while an attribute with a changed type keeps its declaration in the original class, i.e., val context = GraphContext() -> val context: GraphContext in the interface HeapGraph
				if(renameDiff != null && renameDiff.isRenamed() && renameDiff.getRemovedAttribute().equals(removedAttribute)) {
					classDiff.getAttributeDiffList().remove(renameDiff);
					classDiff.getAddedAttributes().add(renameDiff.getAddedAttribute());
				}
				ArrayList<UMLOperationBodyMapper> operationBodyMapperList = new ArrayList<>();
				UMLAttributeDiff attributeDiff = new UMLAttributeDiff(removedAttribute, addedAttribute, operationBodyMapperList);
				Refactoring ref = moveAttributeRefactoring(attributeDiff, parentType);
				Set<Refactoring> conflictingRefactorings = movedAttributeRenamed(removedAttribute.getVariableDeclaration(), addedAttribute.getVariableDeclaration(), new LinkedHashSet<>(classDiff.getRefactoringsBeforePostProcessing()));
				if(!conflictingRefactorings.isEmpty()) {
					classDiff.getRefactoringsBeforePostProcessing().removeAll(conflictingRefactorings);
					this.refactorings.removeAll(conflictingRefactorings);
				}
				this.refactorings.add(ref); 
				if(!movedAttributeDiffList.contains(attributeDiff)) {
					movedAttributeDiffList.add(attributeDiff);
					for(UMLOperationBodyMapper mapper : operationBodyMapperList) {
						if(mapper.getContainer1().getPropertyAccessor().isPresent() && mapper.getContainer2().getPropertyAccessor().isPresent()) {
							this.refactorings.add(moveOperationRefactoring(mapper, parentType));
						}
					}
				}
				refactorings.addAll(attributeDiff.getRefactorings()); 
			}
		}
		if(refactorings.size() > refactoringsBefore) {
			//check if comments are moved
			UMLCommentListDiff diff = new UMLCommentListDiff(classDiff.getCommentListDiff().getDeletedComments(), addedClass.getComments());
			if(diff.getCommonComments().size() > 0) {
				commentsMovedBetweenClasses.add(diff);
			}
		}
	}

	private void checkForExtractedOperationsWithinMovedMethod(UMLOperationBodyMapper movedMethodMapper, List<UMLOperation> potentiallyMovedOperations, List<UMLOperation> addedOperations, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		for(Refactoring r : refactorings) {
			if(r instanceof PushDownOperationRefactoring) {
				PushDownOperationRefactoring push = (PushDownOperationRefactoring)r;
				if(push.getBodyMapper().equals(movedMethodMapper)) {
					return;
				}
			}
		}
		VariableDeclarationContainer removedOperation = movedMethodMapper.getContainer1();
		VariableDeclarationContainer addedOperation = movedMethodMapper.getContainer2();
		List<AbstractCall> removedInvocations = removedOperation.getAllOperationInvocations();
		List<AbstractCall> addedInvocations = addedOperation.getAllOperationInvocations();
		Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(removedInvocations);
		intersection.retainAll(addedInvocations);
		Set<AbstractCall> newInvocations = new LinkedHashSet<AbstractCall>(addedInvocations);
		newInvocations.removeAll(intersection);
		for(AbstractCall newInvocation : newInvocations) {
			for(UMLOperation operation : addedOperations) {
				//a method is not extracted from its own body, i.e., the call parseHeaderOf(it) in parseHeaderOf(hprofFile) calls the overload parseHeaderOf(source)
				if(!operation.equals(addedOperation) && !operation.isAbstract() && !operation.hasEmptyBody() &&
						!refactoringListContainsAnotherMoveRefactoringWithTheSameAddedOperation(operation) &&
						newInvocation.matchesOperation(operation, addedOperation, classDiff, this)) {
					//check if removedOperation has nested operation with the same name. possible extraction of nested operation to parent container
					boolean nestedOperationExtraction = false;
					if(removedOperation instanceof UMLOperation umlRemovedOperation) {
						for(UMLOperation nestedOperation : umlRemovedOperation.getNestedOperations()) {
							MoveOperationRefactoring refactoring = nestedOperationMovedToContainer(nestedOperation, umlRemovedOperation, addedOperation, operation, classDiff);
							if(refactoring != null) {
								this.refactorings.add(refactoring);
								refactorings.addAll(refactoring.getBodyMapper().getRefactorings());
								nestedOperationExtraction = true;
								break;
							}
						}
					}
					if(!nestedOperationExtraction) {
						ExtractOperationDetection detection = new ExtractOperationDetection(movedMethodMapper, potentiallyMovedOperations, addedOperations, getUMLClassDiff(operation.getClassName()), this);
						List<ExtractOperationRefactoring> refs = detection.check(operation);
						for(ExtractOperationRefactoring extractRefactoring : refs) {
							if(!refactoringListContainsAnotherMoveRefactoringWithTheSameAddedOperation(extractRefactoring.getExtractedOperation()) &&
									!containsRefactoringWithIdenticalMappings(extractRefactoring.getBodyMapper())) {
								this.refactorings.add(extractRefactoring);
								refactorings.addAll(extractRefactoring.getBodyMapper().getRefactorings());
							}
						}
					}
				}
			}
		}
	}

	//a nested function moved out of the function nesting it to its container, with the same name, or renamed when the function nesting it calls the moved function
	//instead of the nested function, i.e., async def run(): ... nested in run_sql() -> async def read_sql(url, statement, params): ... called as asyncio.run(read_sql(url, statement, params))
	public MoveOperationRefactoring nestedOperationMovedToContainer(UMLOperation nestedOperation, VariableDeclarationContainer enclosingOperation1, VariableDeclarationContainer enclosingOperation2,
			UMLOperation operation, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		if(nestedOperation.getName().equals(operation.getName())) {
			UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(nestedOperation, operation, classDiff);
			if(movedMethodSignature(nestedOperation, operation, mapper, false) && !refactoringListContainsAnotherMoveRefactoringWithTheSameOperations(nestedOperation, operation)) {
				return new MoveOperationRefactoring(mapper);
			}
		}
		else if(callsOperation(enclosingOperation1, nestedOperation.getName()) && !callsOperation(enclosingOperation2, nestedOperation.getName())) {
			boolean operationCalled = false;
			for(AbstractCall invocation : enclosingOperation2.getAllOperationInvocations()) {
				if(invocation.matchesOperation(operation, enclosingOperation2, classDiff, this)) {
					operationCalled = true;
					break;
				}
			}
			if(operationCalled) {
				UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(nestedOperation, operation, classDiff);
				int mappings = mapper.mappingsWithoutBlocks();
				if(mappings > 0 && mappings > mapper.nonMappedElementsT1() && mappings > mapper.nonMappedElementsT2() &&
						!refactoringListContainsAnotherMoveRefactoringWithTheSameOperations(nestedOperation, operation)) {
					return new MoveOperationRefactoring(mapper);
				}
			}
		}
		return null;
	}

	//a function moved into a function nesting it, with the same Move Method logic as for a nested function moved to its container,
	//i.e., the functions of a module wrapped in the function applyDecs2203Factory() { function memberDec(...) {...} ... }
	public MoveOperationRefactoring operationMovedToNestedOperation(UMLOperation operation, UMLOperation nestedOperation, UMLAbstractClassDiff classDiff) throws RefactoringMinerTimedOutException {
		if(operation.getName().equals(nestedOperation.getName())) {
			UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(operation, nestedOperation, classDiff);
			if(movedMethodSignature(operation, nestedOperation, mapper, false) && !refactoringListContainsAnotherMoveRefactoringWithTheSameOperations(operation, nestedOperation)) {
				return new MoveOperationRefactoring(mapper);
			}
		}
		return null;
	}

	private static boolean callsOperation(VariableDeclarationContainer container, String name) {
		for(AbstractCall invocation : container.getAllOperationInvocations()) {
			if(invocation.getName().equals(name) && invocation.getExpression() == null) {
				return true;
			}
		}
		return false;
	}

	private boolean topLevelOrSameOuterClass(UMLClass class1, UMLClass class2) {
		if(!class1.isTopLevel() && !class2.isTopLevel()) {
			return class1.getPackageName().equals(class2.getPackageName());
		}
		return true;
	}

	public static boolean looksLikeSameType(String parent, String addedClassName) {
		if (addedClassName.contains(".") && !parent.contains(".")) {
			return parent.equals(addedClassName.substring(addedClassName.lastIndexOf(".") + 1));
		}
		if (parent.contains(".") && !addedClassName.contains(".")) {
			return addedClassName.equals(parent.substring(parent.lastIndexOf(".") + 1));
		}
		if (parent.contains(".") && addedClassName.contains(".")) {
			return UMLType.syntheticType(parent, Constants.JAVA).equalClassType(UMLType.syntheticType(addedClassName, Constants.JAVA));
		}
		return parent.equals(addedClassName);
	}

	private List<Refactoring> identifyConvertAnonymousClassToTypeRefactorings() throws RefactoringMinerTimedOutException {
		List<Refactoring> refactorings = new ArrayList<Refactoring>();
		List<UMLClass> addedClassesToBeRemoved = new ArrayList<>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			//the mappers of the parent containers, including the operations of object literals already replaced with module-level objects
			List<UMLOperationBodyMapper> parentMappers = new ArrayList<>(classDiff.getOperationBodyMapperList());
			//the object literals nested in the operations of other removed object literals come after them, so that their parent mappers exist
			List<UMLAnonymousClass> removedAnonymousClasses = new ArrayList<>(classDiff.getRemovedAnonymousClasses());
			List<UMLAnonymousClass> nestedObjectLiterals = new ArrayList<>();
			for(UMLAnonymousClass anonymousClass : removedAnonymousClasses) {
				if(PathFileUtils.isTypeScriptFile(anonymousClass.getSourceFile()) &&
						removedAnonymousClasses.stream().anyMatch(other -> other != anonymousClass && other.getLocationInfo().subsumes(anonymousClass.getLocationInfo()))) {
					nestedObjectLiterals.add(anonymousClass);
				}
			}
			removedAnonymousClasses.removeAll(nestedObjectLiterals);
			removedAnonymousClasses.addAll(nestedObjectLiterals);
			for(UMLAnonymousClass anonymousClass : removedAnonymousClasses) {
				List<UMLAnonymousToClassDiff> matchingDiffs = new ArrayList<>();
				for(UMLClass addedClass : addedClasses) {
					MatchResult matchResult = anonymousClass.hasSameAttributesAndOperations(addedClass);
					if(matchResult.getMatchedOperations() > 0 || matchResult.getMatchedAttributes() > 0 || objectLiteralReferenceFound(parentMappers, anonymousClass, addedClass)) {
						UMLAnonymousToClassDiff diff = new UMLAnonymousToClassDiff(anonymousClass, addedClass, this);
						diff.process();
						List<UMLOperationBodyMapper> matchedOperationMappers = diff.getOperationBodyMapperList();
						if(matchedOperationMappers.size() > 0 || diff.identicalAttributesAndAllMethodsMatched()) {
							matchingDiffs.add(diff);
						}
					}
				}
				if(matchingDiffs.size() > 1) {
					List<UMLAnonymousToClassDiff> referencedDiffs = new ArrayList<>();
					for(UMLAnonymousToClassDiff diff : matchingDiffs) {
						if(objectLiteralReferenceFound(parentMappers, anonymousClass, diff.getNextClass())) {
							referencedDiffs.add(diff);
						}
					}
					if(referencedDiffs.size() == 1) {
						matchingDiffs = referencedDiffs;
					}
				}
				if(matchingDiffs.size() == 1) {
					UMLAnonymousToClassDiff diff = matchingDiffs.get(0);
					if((diff.containsStatementMappings() && (constructorCallFound(classDiff, diff) || objectLiteralReferenceFound(parentMappers, anonymousClass, diff.getNextClass()))) || diff.identicalAttributesAndAllMethodsMatched()) {
						List<Refactoring> anonymousClassDiffRefactorings = diff.getRefactorings();
						Set<Refactoring> toBeRemoved = new LinkedHashSet<>();
						for(Refactoring r : anonymousClassDiffRefactorings) {
							if(r instanceof RenameAttributeRefactoring) {
								UMLAttribute attribute = ((RenameAttributeRefactoring) r).getOriginalAttribute();
								for(Pair<UMLAttribute, UMLAttribute> pair: classDiff.getCommonAtrributes()) {
									if(pair.getLeft().getVariableDeclaration().equals(attribute.getVariableDeclaration())) {
										toBeRemoved.add(r);
										break;
									}
								}
								for(UMLAttributeDiff attributeDiff : classDiff.getAttributeDiffList()) {
									if(attributeDiff.getRemovedAttribute().getVariableDeclaration().equals(attribute.getVariableDeclaration())) {
										toBeRemoved.add(r);
										break;
									}
								}
							}
						}
						anonymousClassDiffRefactorings.removeAll(toBeRemoved);
						ReplaceAnonymousWithClassRefactoring refactoring = new ReplaceAnonymousWithClassRefactoring(anonymousClass, diff.getNextClass(), diff);
						refactorings.addAll(anonymousClassDiffRefactorings);
						refactorings.add(refactoring);
						addedClassesToBeRemoved.add(diff.getNextClass());
						parentMappers.addAll(diff.getOperationBodyMapperList());
					}
				}
				else if(matchingDiffs.size() > 1) {
					for(UMLAnonymousToClassDiff diff : matchingDiffs) {
						boolean mappingsAndConstructorCallFound = diff.containsStatementMappings() && constructorCallFound(classDiff, diff);
						if(nameCompatibility(diff) && (mappingsAndConstructorCallFound || diff.identicalAttributesAndAllMethodsMatched())) {
							List<Refactoring> anonymousClassDiffRefactorings = diff.getRefactorings();
							Set<Refactoring> toBeRemoved = new LinkedHashSet<>();
							for(Refactoring r : anonymousClassDiffRefactorings) {
								if(r instanceof RenameAttributeRefactoring) {
									UMLAttribute attribute = ((RenameAttributeRefactoring) r).getOriginalAttribute();
									for(Pair<UMLAttribute, UMLAttribute> pair: classDiff.getCommonAtrributes()) {
										if(pair.getLeft().getVariableDeclaration().equals(attribute.getVariableDeclaration())) {
											toBeRemoved.add(r);
											break;
										}
									}
									for(UMLAttributeDiff attributeDiff : classDiff.getAttributeDiffList()) {
										if(attributeDiff.getRemovedAttribute().getVariableDeclaration().equals(attribute.getVariableDeclaration())) {
											toBeRemoved.add(r);
											break;
										}
									}
								}
							}
							anonymousClassDiffRefactorings.removeAll(toBeRemoved);
							ReplaceAnonymousWithClassRefactoring refactoring = new ReplaceAnonymousWithClassRefactoring(anonymousClass, diff.getNextClass(), diff);
							refactorings.addAll(anonymousClassDiffRefactorings);
							refactorings.add(refactoring);
							addedClassesToBeRemoved.add(diff.getNextClass());
						}
					}
				}
			}
		}
		addedClasses.removeAll(addedClassesToBeRemoved);
		return refactorings;
	}

	//a JavaScript object literal replaced with a module-level object, which the parent container references by name, i.e., traverse(node, { enter: function (node) {...} }) and traverse(node, traverser)
	private static boolean objectLiteralReferenceFound(List<UMLOperationBodyMapper> parentMappers, UMLAnonymousClass anonymousClass, UMLClass addedClass) {
		if(!PathFileUtils.isTypeScriptFile(anonymousClass.getSourceFile()) || !anonymousClass.getSourceFile().equals(addedClass.getSourceFile())) {
			return false;
		}
		//the innermost mapped container enclosing the object literal, i.e., a function or the operation of an enclosing object literal
		UMLOperationBodyMapper parentMapper = null;
		for(UMLOperationBodyMapper mapper : parentMappers) {
			LocationInfo location1 = mapper.getContainer1().getLocationInfo();
			if(location1.getFilePath().equals(anonymousClass.getSourceFile()) && location1.subsumes(anonymousClass.getLocationInfo()) &&
					(parentMapper == null || parentMapper.getContainer1().getLocationInfo().subsumes(location1))) {
				parentMapper = mapper;
			}
		}
		String name = addedClass.getNonQualifiedName();
		return parentMapper != null && referencesName(parentMapper.getContainer2(), name) && !referencesName(parentMapper.getContainer1(), name);
	}

	private static boolean referencesName(VariableDeclarationContainer container, String name) {
		if(container.getAllVariables().contains(name)) {
			return true;
		}
		for(AbstractCall call : container.getAllOperationInvocations()) {
			if(call.arguments().contains(name)) {
				return true;
			}
		}
		return false;
	}

	private boolean nameCompatibility(UMLAnonymousToClassDiff anonymousToClassDiff) {
		VariableDeclarationContainer container = anonymousToClassDiff.getOriginalClass().getParentContainers().iterator().next();
		if(anonymousToClassDiff.getNextClassName().startsWith(container.getClassName())) {
			return true;
		}
		String[] tokens1 = LeafType.splitCamelCase(container.getClassName());
		String[] tokens2 = LeafType.splitCamelCase(anonymousToClassDiff.getNextClassName());
		int commonTokens = 0;
		for(String token1 : tokens1) {
			for(String token2 : tokens2) {
				if(token1.equals(token2)) {
					commonTokens++;
				}
				else if(token2.endsWith("." + token1)) {
					commonTokens++;
				}
			}
		}
		if(commonTokens == Math.min(tokens1.length, tokens2.length)) {
			return true;
		}
		return false;
	}

	private boolean constructorCallFound(UMLClassDiff classDiff, UMLAnonymousToClassDiff anonymousToClassDiff) {
		VariableDeclarationContainer container = anonymousToClassDiff.getOriginalClass().getParentContainers().iterator().next();
		for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
			if(mapper.getContainer1().equals(container)) {
				VariableDeclarationContainer container2 = mapper.getContainer2();
				List<AbstractCall> creations = container2.getAllCreations();
				for(AbstractCall creation : creations) {
					String creationName = creation.getName();
					if(creationName.contains("<") && creationName.contains(">")) {
						creationName = creationName.substring(0, creationName.indexOf("<"));
					}
					if(anonymousToClassDiff.getNextClass().getNonQualifiedName().equals(creationName)) {
						return true;
					}
				}
			}
			if(mapper.getContainer1().isConstructor() && mapper.getContainer2().isConstructor()) {
				if(mapper.getContainer1().getAllVariables().contains(container.getName()) && mapper.getContainer2().getAllVariables().contains(anonymousToClassDiff.getNextClass().getNonQualifiedName())) {
					return true;
				}
				VariableDeclarationContainer container2 = mapper.getContainer2();
				List<AbstractCall> creations = container2.getAllCreations();
				for(AbstractCall creation : creations) {
					String creationName = creation.getName();
					if(creationName.contains("<") && creationName.contains(">")) {
						creationName = creationName.substring(0, creationName.indexOf("<"));
					}
					if(anonymousToClassDiff.getNextClass().getNonQualifiedName().equals(creationName)) {
						return true;
					}
				}
			}
		}
		for(UMLAttributeDiff attributeDiff : classDiff.getAttributeDiffList()) {
			if(attributeDiff.getRemovedAttribute().equals(container)) {
				VariableDeclarationContainer container2 = attributeDiff.getAddedAttribute();
				List<AbstractCall> creations = container2.getAllCreations();
				for(AbstractCall creation : creations) {
					String creationName = creation.getName();
					if(creationName.contains("<") && creationName.contains(">")) {
						creationName = creationName.substring(0, creationName.indexOf("<"));
					}
					if(anonymousToClassDiff.getNextClass().getNonQualifiedName().equals(creationName)) {
						return true;
					}
				}
			}
		}
		for(UMLOperation addedOperation : classDiff.getAddedOperations()) {
			List<AbstractCall> creations = addedOperation.getAllCreations();
			for(AbstractCall creation : creations) {
				String creationName = creation.getName();
				if(creationName.contains("<") && creationName.contains(">")) {
					creationName = creationName.substring(0, creationName.indexOf("<"));
				}
				if(anonymousToClassDiff.getNextClass().getNonQualifiedName().equals(creationName)) {
					return true;
				}
			}
		}
		return false;
	}

	private List<Refactoring> getMoveClassRefactorings() {
		List<Refactoring> refactorings = new ArrayList<Refactoring>();
		List<RenamePackageRefactoring> renamePackageRefactorings = new ArrayList<RenamePackageRefactoring>();
		List<MoveSourceFolderRefactoring> moveSourceFolderRefactorings = new ArrayList<MoveSourceFolderRefactoring>();
		for(UMLClassMoveDiff classMoveDiff : classMoveDiffList) {
			UMLClass originalClass = classMoveDiff.getOriginalClass();
			String originalName = originalClass.getName();
			UMLClass movedClass = classMoveDiff.getMovedClass();
			String movedName = movedClass.getName();

			String originalPath = originalClass.getSourceFile();
			String movedPath = movedClass.getSourceFile();
			String originalPathPrefix = "";
			if(originalPath.contains("/")) {
				originalPathPrefix = originalPath.substring(0, originalPath.lastIndexOf('/'));
			}
			String movedPathPrefix = "";
			if(movedPath.contains("/")) {
				movedPathPrefix = movedPath.substring(0, movedPath.lastIndexOf('/'));
			}
			boolean localClassInRenamedMethod = false;
			if(originalClass.isLocal() && movedClass.isLocal()) {
				String parentClass = originalClass.getPackageName().substring(0, originalClass.getPackageName().lastIndexOf("."));
				//String parentClass2 = movedClass.getPackageName().substring(0, movedClass.getPackageName().lastIndexOf("."));
				UMLClassBaseDiff classDiff = getUMLClassDiff(parentClass);
				if(classDiff != null) {
					for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
						if(originalClass.getPackageName().endsWith("." + mapper.getContainer1().getName()) &&
								movedClass.getPackageName().endsWith("." + mapper.getContainer2().getName())) {
							localClassInRenamedMethod = true;
							break;
						}
					}
				}
			}
			if (!originalName.equals(movedName) && !localClassInRenamedMethod) {
				MoveClassRefactoring refactoring = new MoveClassRefactoring(originalClass, movedClass);
				RenamePattern renamePattern = refactoring.getRenamePattern();
				//check if the the original path is a substring of the moved path and vice versa
				if(renamePattern.getBefore().contains(renamePattern.getAfter()) ||
						renamePattern.getAfter().contains(renamePattern.getBefore()) ||
						!originalClass.isTopLevel() || !movedClass.isTopLevel()) {
					refactorings.add(refactoring);
				}
				else {
					boolean foundInMatchingRenamePackageRefactoring = false;
					for(RenamePackageRefactoring renamePackageRefactoring : renamePackageRefactorings) {
						if(renamePackageRefactoring.getPattern().equals(renamePattern)) {
							renamePackageRefactoring.addMoveClassRefactoring(refactoring);
							foundInMatchingRenamePackageRefactoring = true;
							break;
						}
					}
					UMLClassBaseDiff classDiff = null;
					if(renamePattern.getAfter().endsWith(".")) {
						classDiff = getUMLClassDiff(renamePattern.getAfter().substring(0, renamePattern.getAfter().length()-1));
					}
					if(!foundInMatchingRenamePackageRefactoring && classDiff == null) {
						renamePackageRefactorings.add(new RenamePackageRefactoring(refactoring));
					}
					else {
						refactorings.add(refactoring);
					}
				}
			} else if(!originalPathPrefix.equals(movedPathPrefix)) {
				MovedClassToAnotherSourceFolder refactoring = new MovedClassToAnotherSourceFolder(originalClass, movedClass, originalPathPrefix, movedPathPrefix);
				RenamePattern renamePattern = refactoring.getRenamePattern();
				boolean foundInMatchingMoveSourceFolderRefactoring = false;
				for(MoveSourceFolderRefactoring moveSourceFolderRefactoring : moveSourceFolderRefactorings) {
					if(moveSourceFolderRefactoring.getPattern().equals(renamePattern)) {
						moveSourceFolderRefactoring.addMovedClassToAnotherSourceFolder(refactoring);
						foundInMatchingMoveSourceFolderRefactoring = true;
						break;
					}
				}
				if(!foundInMatchingMoveSourceFolderRefactoring) {
					moveSourceFolderRefactorings.add(new MoveSourceFolderRefactoring(refactoring));
				}
			}
		}
		for(RenamePackageRefactoring renamePackageRefactoring : renamePackageRefactorings) {
			List<PackageLevelRefactoring> moveClassRefactorings = renamePackageRefactoring.getMoveClassRefactorings();
			if(moveClassRefactorings.size() >= 1 && isSourcePackageDeleted(renamePackageRefactoring)) {
				refactorings.add(renamePackageRefactoring);
			}
			refactorings.addAll(moveClassRefactorings);
		}
		refactorings.addAll(moveSourceFolderRefactorings);
		return refactorings;
	}

	private boolean isSourcePackageDeleted(RenamePackageRefactoring renamePackageRefactoring) {
		for(String deletedFolderPath : deletedFolderPaths) {
			String originalPath = renamePackageRefactoring.getPattern().getBefore();
			//remove last .
			String trimmedOriginalPath = originalPath.endsWith(".") ? originalPath.substring(0, originalPath.length()-1) : originalPath;
			String convertedPackageToFilePath = trimmedOriginalPath.replaceAll("\\.", "/");
			if(deletedFolderPath.endsWith(convertedPackageToFilePath)) {
				return true;
			}
		}
		return false;
	}

	private List<Refactoring> getRenameClassRefactorings(List<RenamePackageRefactoring> previousRenamePackageRefactorings) {
		List<Refactoring> refactorings = new ArrayList<Refactoring>();
		List<RenamePackageRefactoring> newRenamePackageRefactorings = new ArrayList<RenamePackageRefactoring>();
		for(UMLClassRenameDiff classRenameDiff : classRenameDiffList) {
			if(classRenameDiff.samePackage()) {
				RenameClassRefactoring refactoring = new RenameClassRefactoring(classRenameDiff.getOriginalClass(), classRenameDiff.getRenamedClass());
				refactorings.add(refactoring);
			}
			else {
				MoveAndRenameClassRefactoring refactoring = new MoveAndRenameClassRefactoring(classRenameDiff.getOriginalClass(), classRenameDiff.getRenamedClass());
				RenamePattern renamePattern = refactoring.getRenamePattern();
				boolean foundInMatchingRenamePackageRefactoring = false;
				//search first in RenamePackage refactorings established from Move Class refactorings
				for(RenamePackageRefactoring renamePackageRefactoring : previousRenamePackageRefactorings) {
					if(renamePackageRefactoring.getPattern().equals(renamePattern)) {
						renamePackageRefactoring.addMoveClassRefactoring(refactoring);
						foundInMatchingRenamePackageRefactoring = true;
						break;
					}
				}
				for(RenamePackageRefactoring renamePackageRefactoring : newRenamePackageRefactorings) {
					if(renamePackageRefactoring.getPattern().equals(renamePattern)) {
						renamePackageRefactoring.addMoveClassRefactoring(refactoring);
						foundInMatchingRenamePackageRefactoring = true;
						break;
					}
				}
				if(!foundInMatchingRenamePackageRefactoring) {
					newRenamePackageRefactorings.add(new RenamePackageRefactoring(refactoring));
				}
				refactorings.add(refactoring);
			}
		}
		for(RenamePackageRefactoring renamePackageRefactoring : newRenamePackageRefactorings) {
			List<PackageLevelRefactoring> moveClassRefactorings = renamePackageRefactoring.getMoveClassRefactorings();
			if(moveClassRefactorings.size() >= 1 && isSourcePackageDeleted(renamePackageRefactoring)) {
				refactorings.add(renamePackageRefactoring);
				previousRenamePackageRefactorings.add(renamePackageRefactoring);
			}
		}
		return refactorings;
	}

	//a merged class differs from the merged class in its own class declaration, which is not a change of the merged class, as there are several original classes
	private static final Set<RefactoringType> CLASS_LEVEL_REFACTORING_TYPES = EnumSet.of(RefactoringType.ADD_CLASS_ANNOTATION, RefactoringType.REMOVE_CLASS_ANNOTATION,
			RefactoringType.MODIFY_CLASS_ANNOTATION, RefactoringType.CHANGE_CLASS_ACCESS_MODIFIER, RefactoringType.ADD_CLASS_MODIFIER, RefactoringType.REMOVE_CLASS_MODIFIER,
			RefactoringType.CHANGE_TYPE_DECLARATION_KIND);

	private List<Refactoring> getMergeClassRefactorings(List<RenamePackageRefactoring> previousRenamePackageRefactorings) throws RefactoringMinerTimedOutException {
		List<Refactoring> refactorings = new ArrayList<Refactoring>();
		List<RenamePackageRefactoring> newRenamePackageRefactorings = new ArrayList<RenamePackageRefactoring>();
		for(UMLClassMergeDiff classMergeDiff : classMergeDiffList) {
			MergeClassRefactoring refactoring = new MergeClassRefactoring(classMergeDiff);
			for(UMLClassRenameDiff renameDiff : classMergeDiff.getClassRenameDiffs()) {
				renameDiff.process();
				detectSubRefactorings(renameDiff, renameDiff.getRenamedClass(), refactoring.getRefactoringType());
				//the changes of the members of each merged class, i.e., the attributes renamed and the methods inlined in the merged class
				for(Refactoring r : renameDiff.getRefactorings()) {
					if(!CLASS_LEVEL_REFACTORING_TYPES.contains(r.getRefactoringType()) && !refactorings.contains(r) && !this.refactorings.contains(r)) {
						refactorings.add(r);
					}
				}
			}
			if(!classMergeDiff.samePackage()) {
				RenamePattern renamePattern = refactoring.getRenamePattern();
				boolean foundInMatchingRenamePackageRefactoring = false;
				//search first in RenamePackage refactorings established from Move Class refactorings
				for(RenamePackageRefactoring renamePackageRefactoring : previousRenamePackageRefactorings) {
					if(renamePackageRefactoring.getPattern().equals(renamePattern)) {
						renamePackageRefactoring.addMoveClassRefactoring(refactoring);
						foundInMatchingRenamePackageRefactoring = true;
						break;
					}
				}
				for(RenamePackageRefactoring renamePackageRefactoring : newRenamePackageRefactorings) {
					if(renamePackageRefactoring.getPattern().equals(renamePattern)) {
						renamePackageRefactoring.addMoveClassRefactoring(refactoring);
						foundInMatchingRenamePackageRefactoring = true;
						break;
					}
				}
				if(!foundInMatchingRenamePackageRefactoring) {
					newRenamePackageRefactorings.add(new RenamePackageRefactoring(refactoring));
				}
			}
			refactorings.add(refactoring);
		}
		for(RenamePackageRefactoring renamePackageRefactoring : newRenamePackageRefactorings) {
			List<PackageLevelRefactoring> moveClassRefactorings = renamePackageRefactoring.getMoveClassRefactorings();
			if(moveClassRefactorings.size() >= 1 && isSourcePackageDeleted(renamePackageRefactoring)) {
				refactorings.add(renamePackageRefactoring);
				previousRenamePackageRefactorings.add(renamePackageRefactoring);
			}
		}
		return refactorings;
	}

	private List<Refactoring> getSplitClassRefactorings(List<RenamePackageRefactoring> previousRenamePackageRefactorings) throws RefactoringMinerTimedOutException {
		List<Refactoring> refactorings = new ArrayList<Refactoring>();
		List<RenamePackageRefactoring> newRenamePackageRefactorings = new ArrayList<RenamePackageRefactoring>();
		for(UMLClassSplitDiff classSplitDiff : classSplitDiffList) {
			SplitClassRefactoring refactoring = new SplitClassRefactoring(classSplitDiff);
			for(UMLClassRenameDiff renameDiff : classSplitDiff.getClassRenameDiffs()) {
				renameDiff.process();
				renameDiff.getRefactorings();
				detectSubRefactorings(renameDiff, renameDiff.getRenamedClass(), refactoring.getRefactoringType());
				for(UMLOperationBodyMapper mapper : renameDiff.getOperationBodyMapperList()) {
					MoveOperationRefactoring move = new MoveOperationRefactoring(mapper);
					Set<Refactoring> mapperRefactorings = mapper.getRefactorings();
					refactorings.add(move);
					refactorings.addAll(mapperRefactorings);
				}
				for(Pair<UMLAttribute, UMLAttribute> pair : renameDiff.getCommonAtrributes()) {
					MoveAttributeRefactoring move = new MoveAttributeRefactoring(pair.getLeft(), pair.getRight());
					refactorings.add(move);
				}
				for(Pair<UMLEnumConstant, UMLEnumConstant> pair : renameDiff.getCommonEnumConstants()) {
					MoveAttributeRefactoring move = new MoveAttributeRefactoring(pair.getLeft(), pair.getRight());
					refactorings.add(move);
				}
				for(UMLAttributeDiff attributeDiff : renameDiff.getAttributeDiffList()) {
					MoveAttributeRefactoring move = new MoveAttributeRefactoring(attributeDiff);
					refactorings.add(move);
					refactorings.addAll(attributeDiff.getRefactorings());
				}
				for(UMLEnumConstantDiff attributeDiff : renameDiff.getEnumConstantDiffList()) {
					MoveAttributeRefactoring move = new MoveAttributeRefactoring(attributeDiff.getRemovedEnumConstant(), attributeDiff.getAddedEnumConstant());
					refactorings.add(move);
					refactorings.addAll(attributeDiff.getRefactorings());
				}
			}
			if(!classSplitDiff.samePackage()) {
				RenamePattern renamePattern = refactoring.getRenamePattern();
				boolean foundInMatchingRenamePackageRefactoring = false;
				//search first in RenamePackage refactorings established from Move Class refactorings
				for(RenamePackageRefactoring renamePackageRefactoring : previousRenamePackageRefactorings) {
					if(renamePackageRefactoring.getPattern().equals(renamePattern)) {
						renamePackageRefactoring.addMoveClassRefactoring(refactoring);
						foundInMatchingRenamePackageRefactoring = true;
						break;
					}
				}
				for(RenamePackageRefactoring renamePackageRefactoring : newRenamePackageRefactorings) {
					if(renamePackageRefactoring.getPattern().equals(renamePattern)) {
						renamePackageRefactoring.addMoveClassRefactoring(refactoring);
						foundInMatchingRenamePackageRefactoring = true;
						break;
					}
				}
				if(!foundInMatchingRenamePackageRefactoring) {
					newRenamePackageRefactorings.add(new RenamePackageRefactoring(refactoring));
				}
			}
			refactorings.add(refactoring);
		}
		for(RenamePackageRefactoring renamePackageRefactoring : newRenamePackageRefactorings) {
			List<PackageLevelRefactoring> moveClassRefactorings = renamePackageRefactoring.getMoveClassRefactorings();
			if(moveClassRefactorings.size() >= 1 && isSourcePackageDeleted(renamePackageRefactoring)) {
				refactorings.add(renamePackageRefactoring);
				previousRenamePackageRefactorings.add(renamePackageRefactoring);
			}
		}
		return refactorings;
	}

	private void postProcessRenamedPackages(List<RenamePackageRefactoring> renamePackageRefactorings, Set<Refactoring> allRefactorings) {
		Map<String, Set<RenamePackageRefactoring>> groupBasedOnOriginalPackage = new LinkedHashMap<String, Set<RenamePackageRefactoring>>();
		Map<String, Set<RenamePackageRefactoring>> groupBasedOnNewPackage = new LinkedHashMap<String, Set<RenamePackageRefactoring>>();
		for(RenamePackageRefactoring refactoring : renamePackageRefactorings) {
			RenamePattern pattern = refactoring.getPattern();
			String before = pattern.getBefore();
			String after = pattern.getAfter();
			if(groupBasedOnOriginalPackage.containsKey(before)) {
				groupBasedOnOriginalPackage.get(before).add(refactoring);
			}
			else {
				Set<RenamePackageRefactoring> initialRenamePackageRefactorings = new LinkedHashSet<>();
				initialRenamePackageRefactorings.add(refactoring);
				groupBasedOnOriginalPackage.put(before, initialRenamePackageRefactorings);
			}
			if(groupBasedOnNewPackage.containsKey(after)) {
				groupBasedOnNewPackage.get(after).add(refactoring);
			}
			else {
				Set<RenamePackageRefactoring> initialRenamePackageRefactorings = new LinkedHashSet<>();
				initialRenamePackageRefactorings.add(refactoring);
				groupBasedOnNewPackage.put(after, initialRenamePackageRefactorings);
			}
		}
		for(String key : groupBasedOnOriginalPackage.keySet()) {
			Set<RenamePackageRefactoring> value = groupBasedOnOriginalPackage.get(key);
			if(value.size() > 1) {
				SplitPackageRefactoring refactoring = new SplitPackageRefactoring(value);
				allRefactorings.add(refactoring);
				allRefactorings.removeAll(value);
			}
		}
		for(String key : groupBasedOnNewPackage.keySet()) {
			Set<RenamePackageRefactoring> value = groupBasedOnNewPackage.get(key);
			if(value.size() > 1) {
				MergePackageRefactoring refactoring = new MergePackageRefactoring(value);
				allRefactorings.add(refactoring);
				allRefactorings.removeAll(value);
			}
		}
	}

	//an inline type replaced by an added type alias of the same type, in a declaration of an operation or in an attribute, is extracted to the type alias, one extraction
	//for each operation or attribute, and the type changes of the declarations are reported too, i.e., the parameter type { options: PlanningSessionOptions; canPlan: boolean; ... }
	//of PlanningSessionOptionsList -> OptionsListProps, where type OptionsListProps = { options: PlanningSessionOptions; canPlan: boolean; viewerId: string; ... }
	//(NikolAI pull request 271 PlanningSessionOptions.tsx), and the return type (HprofParser) -> List<Exclusion> of exclusionsFactory -> ExclusionsFactory,
	//where typealias ExclusionsFactory = (HprofParser) -> List<Exclusion> (leakcanary 01210bbb Exclusion.kt)
	private void identifyExtractTypeAliasRefactorings() {
		Map<Pair<UMLTypeDeclaration, Pair<VariableDeclarationContainer, VariableDeclarationContainer>>, Set<ChangeTypeRefactoring>> typeChanges = new LinkedHashMap<>();
		for(Refactoring refactoring : refactorings) {
			UMLType originalType = ExtractTypeAliasRefactoring.originalType(refactoring);
			if(originalType != null) {
				VariableDeclarationContainer containerAfter = ExtractTypeAliasRefactoring.containerAfter(refactoring);
				UMLTypeDeclaration typeAlias = extractedTypeAlias(originalType, ExtractTypeAliasRefactoring.changedType(refactoring), containerAfter);
				if(typeAlias != null) {
					typeChanges.computeIfAbsent(Pair.of(typeAlias, Pair.of(ExtractTypeAliasRefactoring.containerBefore(refactoring), containerAfter)), k -> new LinkedHashSet<>()).add((ChangeTypeRefactoring)refactoring);
				}
			}
		}
		for(Map.Entry<Pair<UMLTypeDeclaration, Pair<VariableDeclarationContainer, VariableDeclarationContainer>>, Set<ChangeTypeRefactoring>> entry : typeChanges.entrySet()) {
			Pair<VariableDeclarationContainer, VariableDeclarationContainer> containers = entry.getKey().getRight();
			refactorings.add(new ExtractTypeAliasRefactoring(entry.getKey().getLeft(), containers.getLeft(), containers.getRight(), entry.getValue()));
		}
	}

	//a type declaration replaced by a type alias, whose members are moved to an added type alias that the replacing type alias aliases, is extracted to the added type alias,
	//i.e., interface SortProps extends Omit<ButtonProps, 'onChange'> { sort: SortValue; ...; onChange?(sort: SortValue): void } -> type CustomProps = { sort: SortValue; ...;
	//onChange?(sort: SortValue): void } and type SortProps = Overwrite<ButtonProps, CustomProps> (start-ui-web e94236ec Sort/index.tsx); the moves are reported too
	private List<ExtractTypeAliasRefactoring> identifyExtractTypeAliasFromTypeDeclarations(Set<Refactoring> refactorings) {
		List<ExtractTypeAliasRefactoring> extractions = new ArrayList<>();
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			if(!(classTypeAliasDiff.getOriginalDeclaration() instanceof UMLClass originalClass) || !(classTypeAliasDiff.getNextDeclaration() instanceof UMLTypeAlias nextTypeAlias)) {
				continue;
			}
			//the file and the name of each target class, since the modules of files with the same name, like index.tsx, have the same name
			Set<Pair<String, String>> targetClasses = new LinkedHashSet<>();
			for(Refactoring refactoring : refactorings) {
				if(refactoring instanceof MoveAttributeRefactoring move && move.getOriginalAttribute().getClassName().equals(originalClass.getName())) {
					targetClasses.add(Pair.of(move.getMovedAttribute().getLocationInfo().getFilePath(), move.getMovedAttribute().getClassName()));
				}
				else if(refactoring instanceof MoveOperationRefactoring move && move.getOriginalOperation().getClassName().equals(originalClass.getName())) {
					targetClasses.add(Pair.of(move.getMovedOperation().getLocationInfo().getFilePath(), move.getMovedOperation().getClassName()));
				}
			}
			for(UMLClass addedClass : addedClasses) {
				if(addedClass.isTypeAlias() && targetClasses.contains(Pair.of(addedClass.getLocationInfo().getFilePath(), addedClass.getName())) && referencesType(nextTypeAlias.getRightType(), addedClass.getNonQualifiedName())) {
					extractions.add(new ExtractTypeAliasRefactoring(addedClass, originalClass, nextTypeAlias));
				}
			}
		}
		return extractions;
	}

	//whether the type is, or contains as a type argument or as a member, the named type, i.e., CustomProps in Overwrite<ButtonProps, CustomProps>
	private static boolean referencesType(UMLType type, String typeName) {
		if(type == null) {
			return false;
		}
		if(type.getClassType().equals(typeName)) {
			return true;
		}
		for(UMLType typeArgument : type.getTypeArguments()) {
			if(referencesType(typeArgument, typeName)) {
				return true;
			}
		}
		if(type instanceof ListCompositeType composite) {
			for(UMLType member : composite.getTypes()) {
				if(referencesType(member, typeName)) {
					return true;
				}
			}
		}
		return false;
	}

	//the added type alias the changed type names, preferring the one in the file of the operation or attribute: a type alias class declaring every member
	//of the original type literal with the same type, or a type alias whose aliased type is the original type
	private UMLTypeDeclaration extractedTypeAlias(UMLType originalType, UMLType changedType, VariableDeclarationContainer containerAfter) {
		if(originalType == null || changedType == null) {
			return null;
		}
		String filePath = containerAfter.getLocationInfo().getFilePath();
		UMLTypeDeclaration typeAlias = null;
		if(originalType instanceof ListCompositeType literal && literal.getKind() == ListCompositeType.Kind.LITERAL) {
			if(literal.getKeys().isEmpty() || literal.getKeys().size() != literal.getTypes().size()) {
				return null;
			}
			for(UMLClass addedClass : addedClasses) {
				if(addedClass.isTypeAlias() && addedClass.getNonQualifiedName().equals(changedType.getClassType()) && declaresMembers(addedClass, literal)) {
					if(typeAlias == null || addedClass.getLocationInfo().getFilePath().equals(filePath)) {
						typeAlias = addedClass;
					}
				}
			}
			return typeAlias;
		}
		for(UMLTypeAlias addedTypeAlias : unpairedAddedTypeAliases) {
			if(addedTypeAlias.getNonQualifiedName().equals(changedType.getClassType()) && aliasesType(addedTypeAlias, changedType, originalType)) {
				if(typeAlias == null || addedTypeAlias.getLocationInfo().getFilePath().equals(filePath)) {
					typeAlias = addedTypeAlias;
				}
			}
		}
		return typeAlias;
	}

	//the type alias stands for the original type, when used with its own type parameters as type arguments,
	//i.e., EffectEmitter<C> for ObservableEmitter<List<ConfigurationFeature.Effect<C>>>, where typealias EffectEmitter<C> = ObservableEmitter<List<ConfigurationFeature.Effect<C>>>
	private static boolean aliasesType(UMLTypeAlias typeAlias, UMLType changedType, UMLType originalType) {
		List<UMLTypeParameter> typeParameters = typeAlias.getTypeParameters();
		List<UMLType> typeArguments = changedType.getTypeArguments();
		if(typeParameters.size() != typeArguments.size()) {
			return false;
		}
		for(int i=0; i<typeParameters.size(); i++) {
			if(!typeParameters.get(i).getName().equals(typeArguments.get(i).toString())) {
				return false;
			}
		}
		return typeAlias.getRightType().equals(originalType);
	}

	private static boolean declaresMembers(UMLClass typeAlias, ListCompositeType literal) {
		for(int i=0; i<literal.getKeys().size(); i++) {
			String key = literal.getKeys().get(i).getString();
			UMLType type = literal.getTypes().get(i);
			boolean found = false;
			for(UMLAttribute attribute : typeAlias.getAttributes()) {
				if(attribute.getName().equals(key) && type.equals(attribute.getType())) {
					found = true;
					break;
				}
			}
			if(!found) {
				return false;
			}
		}
		return true;
	}

	//the refactorings of the type aliases: the renamed type aliases and the type aliases with changed visibility of each pair of classes,
	//the type aliases of a pair of classes in different files (a moved or renamed module) as moved, and the type aliases removed from a class
	//and added to another class with the same name, when the name is unique among the removed and among the added type aliases,
	//i.e., export type NotFoundCode = ... moved from contract.ts to http.ts
	private List<Refactoring> identifyTypeAliasRefactorings() {
		List<Refactoring> typeAliasRefactorings = new ArrayList<>();
		List<UMLTypeAlias> removedTypeAliases = new ArrayList<>();
		List<UMLTypeAlias> addedTypeAliases = new ArrayList<>();
		Map<UMLTypeAlias, UMLClass> containers = new IdentityHashMap<>();
		List<UMLClassBaseDiff> classDiffs = new ArrayList<>();
		classDiffs.addAll(commonClassDiffList);
		classDiffs.addAll(classMoveDiffList);
		classDiffs.addAll(innerClassMoveDiffList);
		classDiffs.addAll(classRenameDiffList);
		for(UMLClassBaseDiff classDiff : classDiffs) {
			for(UMLTypeAlias typeAlias : classDiff.getOriginalClass().getTypeAliasList()) {
				containers.put(typeAlias, classDiff.getOriginalClass());
			}
			for(UMLTypeAlias typeAlias : classDiff.getNextClass().getTypeAliasList()) {
				containers.put(typeAlias, classDiff.getNextClass());
			}
			Optional<UMLTypeAliasListDiff> typeAliasListDiff = classDiff.getTypeAliasListDiff();
			if(typeAliasListDiff.isEmpty()) {
				//one of the classes has no type aliases
				removedTypeAliases.addAll(classDiff.getOriginalClass().getTypeAliasList());
				addedTypeAliases.addAll(classDiff.getNextClass().getTypeAliasList());
				continue;
			}
			//the type aliases of a moved or renamed class move with it, like its inner classes, while those of a module move when its namespace changes
			boolean moved = classDiff.getOriginalClass().isModule() && classDiff.getNextClass().isModule() && namespaceChanged(classDiff.getOriginalClass(), classDiff.getNextClass());
			if(moved) {
				for(Pair<UMLTypeAlias, UMLTypeAlias> pair : typeAliasListDiff.get().getCommonTypeAliases()) {
					typeAliasRefactorings.add(new MoveTypeAliasRefactoring(pair.getLeft(), pair.getRight()));
				}
			}
			for(UMLTypeAliasDiff typeAliasDiff : typeAliasListDiff.get().getTypeAliasDiffs()) {
				UMLTypeAlias typeAlias1 = typeAliasDiff.getRemovedTypeAlias();
				UMLTypeAlias typeAlias2 = typeAliasDiff.getAddedTypeAlias();
				if(typeAliasDiff.isNameChanged() && typeAliasDiff.isTypeChanged()) {
					//the leftover type aliases paired by their position, which may be type aliases moved to or from other classes
					removedTypeAliases.add(typeAlias1);
					addedTypeAliases.add(typeAlias2);
					continue;
				}
				if(typeAliasDiff.isNameChanged()) {
					typeAliasRefactorings.add(moved ? new MoveAndRenameTypeAliasRefactoring(typeAlias1, typeAlias2) : new RenameTypeAliasRefactoring(typeAlias1, typeAlias2));
				}
				else if(moved) {
					typeAliasRefactorings.add(new MoveTypeAliasRefactoring(typeAlias1, typeAlias2));
				}
				if(typeAliasDiff.isVisibilityChanged()) {
					typeAliasRefactorings.add(new ChangeTypeAliasAccessModifierRefactoring(typeAlias1.getVisibility(), typeAlias2.getVisibility(), typeAlias1, typeAlias2));
				}
			}
			removedTypeAliases.addAll(typeAliasListDiff.get().getRemovedTypeAliases());
			addedTypeAliases.addAll(typeAliasListDiff.get().getAddedTypeAliases());
		}
		for(UMLClass removedClass : removedClasses) {
			for(UMLTypeAlias typeAlias : removedClass.getTypeAliasList()) {
				removedTypeAliases.add(typeAlias);
				containers.put(typeAlias, removedClass);
			}
		}
		for(UMLClass addedClass : addedClasses) {
			for(UMLTypeAlias typeAlias : addedClass.getTypeAliasList()) {
				addedTypeAliases.add(typeAlias);
				containers.put(typeAlias, addedClass);
			}
		}
		pairTypeAliasClassesAcrossFiles(removedTypeAliases, addedTypeAliases);
		//the type aliases paired with classes are not removed or added
		for(UMLClassTypeAliasDiff classTypeAliasDiff : classTypeAliasDiffList) {
			typeAliasRefactorings.addAll(classTypeAliasDiff.getRefactorings());
			removedTypeAliases.removeIf(typeAlias -> typeAlias == classTypeAliasDiff.getOriginalDeclaration());
			addedTypeAliases.removeIf(typeAlias -> typeAlias == classTypeAliasDiff.getNextDeclaration());
		}
		Map<String, List<UMLTypeAlias>> removedByName = new LinkedHashMap<>();
		for(UMLTypeAlias typeAlias : removedTypeAliases) {
			removedByName.computeIfAbsent(typeAlias.getNonQualifiedName(), k -> new ArrayList<>()).add(typeAlias);
		}
		Map<String, List<UMLTypeAlias>> addedByName = new LinkedHashMap<>();
		for(UMLTypeAlias typeAlias : addedTypeAliases) {
			addedByName.computeIfAbsent(typeAlias.getNonQualifiedName(), k -> new ArrayList<>()).add(typeAlias);
		}
		for(String name : removedByName.keySet()) {
			List<UMLTypeAlias> removed = removedByName.get(name);
			List<UMLTypeAlias> added = addedByName.get(name);
			if(removed.size() == 1 && added != null && added.size() == 1) {
				UMLTypeAlias typeAlias1 = removed.get(0);
				UMLTypeAlias typeAlias2 = added.get(0);
				UMLClass container1 = containers.get(typeAlias1);
				UMLClass container2 = containers.get(typeAlias2);
				if(container1 != null && container2 != null && container1.isModule() && container2.isModule() && !namespaceChanged(container1, container2)) {
					typeAliasDiffList.add(new UMLTypeAliasDiff(typeAlias1, typeAlias2));
				}
				else {
					typeAliasRefactorings.add(new MoveTypeAliasRefactoring(typeAlias1, typeAlias2));
				}
				if(typeAlias1.getVisibility() != typeAlias2.getVisibility()) {
					typeAliasRefactorings.add(new ChangeTypeAliasAccessModifierRefactoring(typeAlias1.getVisibility(), typeAlias2.getVisibility(), typeAlias1, typeAlias2));
				}
				addedTypeAliases.removeIf(typeAlias -> typeAlias == typeAlias2);
			}
		}
		unpairedAddedTypeAliases.addAll(addedTypeAliases);
		return typeAliasRefactorings;
	}

	//an object type alias, which is a class, removed from one file and declared with the same name as a type alias in another file, or the reverse, when no other
	//removed or added declaration has the name, i.e., export type AtlasUserConfig = { enabledAIFeature: boolean } in util.ts moved to user-config-store.ts as
	//export type AtlasUserConfig = z.infer<typeof AtlasUserConfigSchema> (compass 63036d30)
	private void pairTypeAliasClassesAcrossFiles(List<UMLTypeAlias> removedTypeAliases, List<UMLTypeAlias> addedTypeAliases) {
		for(UMLClass removedClass : new ArrayList<>(removedClasses)) {
			UMLTypeAlias addedTypeAlias = removedClass.isTypeAlias() && !removedClass.isModule() ? onlyTypeAliasNamed(addedTypeAliases, removedClass.getNonQualifiedName()) : null;
			if(addedTypeAlias != null && onlyTypeAliasNamed(removedTypeAliases, removedClass.getNonQualifiedName()) == null &&
					typeAliasClassesNamed(removedClasses, removedClass.getNonQualifiedName()) == 1 && typeAliasClassesNamed(addedClasses, removedClass.getNonQualifiedName()) == 0) {
				classTypeAliasDiffList.add(new UMLClassTypeAliasDiff(removedClass, addedTypeAlias));
				removedClasses.remove(removedClass);
			}
		}
		for(UMLClass addedClass : new ArrayList<>(addedClasses)) {
			UMLTypeAlias removedTypeAlias = addedClass.isTypeAlias() && !addedClass.isModule() ? onlyTypeAliasNamed(removedTypeAliases, addedClass.getNonQualifiedName()) : null;
			if(removedTypeAlias != null && onlyTypeAliasNamed(addedTypeAliases, addedClass.getNonQualifiedName()) == null &&
					typeAliasClassesNamed(addedClasses, addedClass.getNonQualifiedName()) == 1 && typeAliasClassesNamed(removedClasses, addedClass.getNonQualifiedName()) == 0) {
				classTypeAliasDiffList.add(new UMLClassTypeAliasDiff(removedTypeAlias, addedClass));
				addedClasses.remove(addedClass);
			}
		}
	}

	//the only type alias with the name, or null when none or several have it
	private static UMLTypeAlias onlyTypeAliasNamed(List<UMLTypeAlias> typeAliases, String name) {
		UMLTypeAlias found = null;
		for(UMLTypeAlias typeAlias : typeAliases) {
			if(typeAlias.getNonQualifiedName().equals(name)) {
				if(found != null) {
					return null;
				}
				found = typeAlias;
			}
		}
		return found;
	}

	private static int typeAliasClassesNamed(List<UMLClass> classes, String name) {
		int count = 0;
		for(UMLClass umlClass : classes) {
			if(umlClass.isTypeAlias() && umlClass.getNonQualifiedName().equals(name)) {
				count++;
			}
		}
		return count;
	}

	//the namespace of the type aliases of a module: the package of a Kotlin file, i.e., private typealias Action stays in mockwebserver3.internal.duplex,
	//when MockDuplexResponseBody.kt is renamed to MockStreamHandler.kt (okhttp 34bb1253), and the file of a TypeScript or Python module
	private static boolean namespaceChanged(UMLClass module1, UMLClass module2) {
		if(module1.getSourceFile().endsWith(".kt") && module2.getSourceFile().endsWith(".kt")) {
			return !module1.getPackageName().equals(module2.getPackageName());
		}
		return !module1.getSourceFile().equals(module2.getSourceFile());
	}

	public List<Refactoring> getRefactorings() throws RefactoringMinerTimedOutException {
		refactorings.addAll(getMoveRenameClassRefactorings());
		refactorings.addAll(identifyConvertAnonymousClassToTypeRefactorings());
		for(UMLClassDiff classDiff : commonClassDiffList) {
			List<Refactoring> classDiffRefactorings = classDiff.getRefactorings();
			refactorings.addAll(classDiffRefactorings);
			detectImportDeclarationChangesBasedOnTypeChanges(classDiff, classDiffRefactorings);
			detectInterfaceChangesBasedOnTypeChanges(classDiff, classDiffRefactorings);
			extractMergePatterns(classDiff, mergeMap);
			extractRenamePatterns(classDiff, renameMap);
			checkForExtractedAndMovedOperationsToInnerClasses(classDiff);
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			List<Refactoring> classDiffRefactorings = classDiff.getRefactorings();
			refactorings.addAll(classDiffRefactorings);
			detectImportDeclarationChangesBasedOnTypeChanges(classDiff, classDiffRefactorings);
			detectInterfaceChangesBasedOnTypeChanges(classDiff, classDiffRefactorings);
			extractMergePatterns(classDiff, mergeMap);
			extractRenamePatterns(classDiff, renameMap);
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			List<Refactoring> classDiffRefactorings = classDiff.getRefactorings();
			refactorings.addAll(classDiffRefactorings);
			detectImportDeclarationChangesBasedOnTypeChanges(classDiff, classDiffRefactorings);
			detectInterfaceChangesBasedOnTypeChanges(classDiff, classDiffRefactorings);
			extractMergePatterns(classDiff, mergeMap);
			extractRenamePatterns(classDiff, renameMap);
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			List<Refactoring> classDiffRefactorings = classDiff.getRefactorings();
			refactorings.addAll(classDiffRefactorings);
			detectImportDeclarationChangesBasedOnTypeChanges(classDiff, classDiffRefactorings);
			detectInterfaceChangesBasedOnTypeChanges(classDiff, classDiffRefactorings);
			extractMergePatterns(classDiff, mergeMap);
			extractRenamePatterns(classDiff, renameMap);
		}
		renameAttributeDefinitions();
		Map<RenamePattern, Integer> typeRenamePatternMap = typeRenamePatternMap(refactorings);
		for(RenamePattern pattern : typeRenamePatternMap.keySet()) {
			if(typeRenamePatternMap.get(pattern) > 1) {
				UMLClass removedClass = looksLikeRemovedClass(UMLType.syntheticType(pattern.getBefore(), Constants.JAVA));
				UMLClass addedClass = looksLikeAddedClass(UMLType.syntheticType(pattern.getAfter(), Constants.JAVA));
				if(removedClass != null && addedClass != null) {
					UMLClassRenameDiff renameDiff = new UMLClassRenameDiff(removedClass, addedClass, this, new Rename().match(removedClass, addedClass));
					renameDiff.process();
					refactorings.addAll(renameDiff.getRefactorings());
					extractMergePatterns(renameDiff, mergeMap);
					extractRenamePatterns(renameDiff, renameMap);
					classRenameDiffList.add(renameDiff);
					Refactoring refactoring = null;
					if(renameDiff.samePackage())
						refactoring = new RenameClassRefactoring(renameDiff.getOriginalClass(), renameDiff.getRenamedClass());
					else
						refactoring = new MoveAndRenameClassRefactoring(renameDiff.getOriginalClass(), renameDiff.getRenamedClass());
					refactorings.add(refactoring);
					removedClasses.remove(removedClass);
					addedClasses.remove(addedClass);
				}
			}
		}
		//the merged attributes by the class diff they are attributed to and the attribute they are merged into, so that the merges found in different functions are combined,
		//i.e., use_mmap, use_direct_io and use_mlock -> load_mode of common_params in llama.cpp e6dd0e29, found in common_params_parser_init and other functions,
		//while params.use_mmap with params : cmd_params is evidence for the merge in cmd_params only
		Map<Pair<UMLClassBaseDiff, String>, Set<String>> mergedAttributeNames = new LinkedHashMap<>();
		Map<Pair<UMLClassBaseDiff, String>, Set<CandidateMergeVariableRefactoring>> mergeEvidence = new LinkedHashMap<>();
		for(MergeVariableReplacement merge : mergeMap.keySet()) {
			for(CandidateMergeVariableRefactoring candidate : mergeMap.get(merge)) {
				//all merged variables of the candidate must be attributes of the same class diff
				UMLClassBaseDiff candidateDiff = null;
				for(String mergedVariable : merge.getMergedVariables()) {
					List<UMLClassBaseDiff> diffs = getUMLClassDiffsWithAttribute(new Replacement(mergedVariable, merge.getAfter(), ReplacementType.VARIABLE_NAME));
					//the class declaring the attribute, not an inner class accessing the attribute of its outer class, i.e., edges in AllEdgeIterator of GraphHopperStorage
					diffs.removeIf(d -> d.findAttributeInOriginalClass(mergedVariable) != null && !d.findAttributeInOriginalClass(mergedVariable).getClassName().equals(d.getOriginalClassName()));
					UMLClassBaseDiff diff = diffs.isEmpty() ? null : diffs.size() == 1 ? diffs.get(0) : evidenceClassDiff(candidate.getOperationBefore(), mergedVariable, candidate.getReferences(), diffs);
					if(diff == null && !diffs.isEmpty()) {
						diff = diffs.get(0);
					}
					if(diff == null || (candidateDiff != null && candidateDiff != diff)) {
						candidateDiff = null;
						break;
					}
					candidateDiff = diff;
				}
				//the merged attributes moved to the class of the new attribute are not merged, i.e., edges -> baseGraph.edges of graphhopper 7f80425b, where edges moved to BaseGraph
				if(candidateDiff != null && candidateDiff.movedAttributeCount(candidate) != merge.getMergedVariables().size() &&
						!renamedToOtherAttribute(merge, candidateDiff)) {
					Pair<UMLClassBaseDiff, String> key = Pair.of(candidateDiff, merge.getAfter());
					mergedAttributeNames.computeIfAbsent(key, k -> new LinkedHashSet<>()).addAll(merge.getMergedVariables());
					mergeEvidence.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(candidate);
				}
			}
		}
		//an attribute renamed to the attribute others are merged into in the same class is merged with them, i.e., use_mlock -> load_mode of llama_model_params
		//in llama.cpp e6dd0e29, where the functions accessing use_mlock do not access the other merged attributes use_mmap and use_direct_io
		for(Replacement pattern : renameMap.keySet()) {
			String before = pattern.getBefore();
			String after = pattern.getAfter();
			if(before.contains(".") && after.contains(".")) {
				before = before.substring(before.lastIndexOf(".") + 1);
				after = after.substring(after.lastIndexOf(".") + 1);
			}
			for(Map.Entry<UMLClassBaseDiff, Set<CandidateAttributeRefactoring>> classEvidence : attributeRenameEvidence(getUMLClassDiffsWithAttribute(pattern), renameMap.get(pattern)).entrySet()) {
				Pair<UMLClassBaseDiff, String> key = Pair.of(classEvidence.getKey(), after);
				if(classEvidence.getKey() != null && mergedAttributeNames.containsKey(key) && mergedAttributeNames.get(key).size() > 1 &&
						classEvidence.getValue().stream().anyMatch(c -> c.getOriginalVariableDeclaration() == null && c.getRenamedVariableDeclaration() == null)) {
					mergedAttributeNames.get(key).add(before);
				}
			}
		}
		for(Pair<UMLClassBaseDiff, String> key : mergedAttributeNames.keySet()) {
			UMLClassBaseDiff diff = key.getLeft();
			Set<String> mergedAttributeNamesOfDiff = mergedAttributeNames.get(key);
			//the attribute the others are merged into is new, and the merged attributes are removed
			if(!diff.getOriginalClass().containsAttributeWithName(key.getRight()) && mergedAttributeNamesOfDiff.stream().noneMatch(diff.getNextClass()::containsAttributeWithName)) {
				Set<UMLAttribute> mergedAttributes = new LinkedHashSet<UMLAttribute>();
				Set<VariableDeclaration> mergedVariables = new LinkedHashSet<VariableDeclaration>();
				for(String mergedVariable : mergedAttributeNamesOfDiff) {
					UMLAttribute a1 = diff.findAttributeInOriginalClass(mergedVariable);
					if(a1 != null) {
						mergedAttributes.add(a1);
						mergedVariables.add(a1.getVariableDeclaration());
					}
				}
				UMLAttribute a2 = diff.findAttributeInNextClass(key.getRight());
				Set<CandidateMergeVariableRefactoring> set = mergeEvidence.get(key);
				if(mergedVariables.size() > 1 && mergedVariables.size() == mergedAttributeNamesOfDiff.size() && a2 != null && a2.getClassName().equals(diff.getNextClassName())) {
					MergeAttributeRefactoring ref = new MergeAttributeRefactoring(mergedAttributes, a2, diff.getOriginalClassName(), diff.getNextClassName(), set);
					if(!refactorings.contains(ref)) {
						refactorings.add(ref);
						Set<Refactoring> conflictingRefactorings = attributeRenamed(mergedVariables, a2.getVariableDeclaration(), refactorings);
						if(!conflictingRefactorings.isEmpty()) {
							refactorings.removeAll(conflictingRefactorings);
						}
						//the declarations of all merged attributes are matched with the declaration of the new attribute, i.e., use_mmap, use_direct_io and use_mlock with load_mode in common_params
						for(UMLAttribute mergedAttribute : mergedAttributes) {
							UMLAttributeDiff attributeDiff = new UMLAttributeDiff(mergedAttribute, a2, diff, this);
							if(!diff.getAttributeDiffList().contains(attributeDiff)) {
								diff.getAttributeDiffList().add(attributeDiff);
							}
						}
					}
				}
			}
		}
		Map<Pair<UMLClass, UMLClass>, Map<Replacement, Set<CandidateAttributeRefactoring>>> inferredClassRenames = new LinkedHashMap<>();
		for(Replacement pattern : renameMap.keySet()) {
			List<UMLClassBaseDiff> diffs = getUMLClassDiffsWithAttribute(pattern);
			UMLClassBaseDiff diff = diffs.isEmpty() ? null : diffs.get(0);
			Set<CandidateAttributeRefactoring> set = renameMap.get(pattern);
			if(diff == null) {
				Set<UMLClass> removedClassesWithAttribute = getRemovedUMLClassWithAttribute(pattern.getBefore());
				Set<UMLClass> addedClassesWithAttribute = getAddedUMLClassWithAttribute(pattern.getAfter());
				if(removedClassesWithAttribute.size() == 1 && addedClassesWithAttribute.size() == 1) {
					Pair<UMLClass, UMLClass> pair = Pair.of(removedClassesWithAttribute.iterator().next(), addedClassesWithAttribute.iterator().next());
					inferredClassRenames
						.computeIfAbsent(pair, k -> new LinkedHashMap<>())
						.computeIfAbsent(pattern, k -> new LinkedHashSet<>())
						.addAll(set);
				}
			}
			String before = new String(pattern.getBefore());
			String after = new String(pattern.getAfter());
			if(before.contains(".") && after.contains(".")) {
				before = before.substring(before.lastIndexOf(".") + 1, before.length());
				after = after.substring(after.lastIndexOf(".") + 1, after.length());
			}
			//each class diff with both attributes gets only the evidence found in it, and the first one also the evidence that cannot be attributed
			for(Map.Entry<UMLClassBaseDiff, Set<CandidateAttributeRefactoring>> classEvidence : attributeRenameEvidence(diffs, set).entrySet()) {
				diff = classEvidence.getKey();
				set = classEvidence.getValue();
				for(CandidateAttributeRefactoring candidate : set) {
					if(candidate.getOriginalVariableDeclaration() == null && candidate.getRenamedVariableDeclaration() == null) {
						if(diff != null) {
							UMLAttribute a1 = diff.findAttributeInOriginalClass(before);
							UMLAttribute a2 = diff.findAttributeInNextClass(after);
							List<UMLAttribute[]> variantPairs = diff.renamedAttributeVariants(a1, a2);
							if(!variantPairs.isEmpty()) {
								a1 = variantPairs.get(0)[0];
								a2 = variantPairs.get(0)[1];
							}
							if(!diff.getOriginalClass().containsAttributeWithName(after) &&
									!diff.getNextClass().containsAttributeWithName(before) &&
									!attributeMerged(a1, a2, refactorings) &&
									!overriddenAttributeRemovedFromSuperclass(diff, a1, a2)) {
								if(innerClassMoveDiffList.contains(diff)) {
									if(a1 instanceof UMLEnumConstant && a2 instanceof UMLEnumConstant) {
										UMLEnumConstantDiff enumConstantDiff = new UMLEnumConstantDiff((UMLEnumConstant)a1, (UMLEnumConstant)a2, diff, this);
										if(!diff.getEnumConstantDiffList().contains(enumConstantDiff)) {
											diff.getEnumConstantDiffList().add(enumConstantDiff);
										}
										Set<Refactoring> enumConstantDiffRefactorings = enumConstantDiff.getRefactorings(set);
										if(!refactorings.containsAll(enumConstantDiffRefactorings)) {
											refactorings.addAll(enumConstantDiffRefactorings);
											break;//it's not necessary to repeat the same process for all candidates in the set
										}
									}
									else {
										UMLAttributeDiff attributeDiff = new UMLAttributeDiff(a1, a2, diff, this);
										if(!diff.getAttributeDiffList().contains(attributeDiff)) {
											diff.getAttributeDiffList().add(attributeDiff);
										}
										Set<Refactoring> attributeDiffRefactorings = attributeDiff.getRefactorings(set);
										if(!refactorings.containsAll(attributeDiffRefactorings)) {
											refactorings.addAll(attributeDiffRefactorings);
											break;//it's not necessary to repeat the same process for all candidates in the set
										}
									}
								}
								else {
									if(a1 instanceof UMLEnumConstant && a2 instanceof UMLEnumConstant) {
										UMLEnumConstantDiff enumConstantDiff = new UMLEnumConstantDiff((UMLEnumConstant)a1, (UMLEnumConstant)a2, diff, this);
										if(!diff.getEnumConstantDiffList().contains(enumConstantDiff)) {
											diff.getEnumConstantDiffList().add(enumConstantDiff);
										}
										Set<Refactoring> enumConstantDiffRefactorings = enumConstantDiff.getRefactorings(set);
										if(!refactorings.containsAll(enumConstantDiffRefactorings)) {
											Set<Refactoring> conflictingRefactorings = movedAttributeRenamed(a1.getVariableDeclaration(), a2.getVariableDeclaration(), refactorings);
											if(!conflictingRefactorings.isEmpty()) {
												Set<AbstractCodeMapping> conflictingReferences = new LinkedHashSet<>();
												Set<Replacement> conflictingReplacements = new LinkedHashSet<>();
												ReferenceBasedRefactoring conflictingRefactoring = null;
												for(Refactoring r : conflictingRefactorings) {
													if(r instanceof ReferenceBasedRefactoring) {
														conflictingRefactoring = (ReferenceBasedRefactoring)r;
														Set<AbstractCodeMapping> references = conflictingRefactoring.getReferences();
														conflictingReferences.addAll(references);
														for(AbstractCodeMapping mapping : references) {
															conflictingReplacements.addAll(mapping.getReplacements());
														}
													}
												}
												Set<AbstractCodeMapping> references = new LinkedHashSet<>();
												Set<Replacement> replacements = new LinkedHashSet<>();
												for(Refactoring r : enumConstantDiffRefactorings) {
													if(r instanceof ReferenceBasedRefactoring) {
														Set<AbstractCodeMapping> references2 = ((ReferenceBasedRefactoring)r).getReferences();
														references.addAll(references2);
														for(AbstractCodeMapping mapping : references2) {
															replacements.addAll(mapping.getReplacements());
														}
													}
												}
												if(references.size() > conflictingReferences.size()) {
													refactorings.removeAll(conflictingRefactorings);
													if(conflictingRefactoring != null && conflictingRefactoring instanceof RenameAttributeRefactoring) {
														UMLAttribute removed = ((RenameAttributeRefactoring)conflictingRefactoring).getOriginalAttribute();
														UMLAttribute added = ((RenameAttributeRefactoring)conflictingRefactoring).getRenamedAttribute();
														for(UMLEnumConstantDiff d : new ArrayList<>(diff.getEnumConstantDiffList())) {
															if(d.getRemovedEnumConstant().equals(removed) && d.getAddedEnumConstant().equals(added)) {
																diff.getEnumConstantDiffList().remove(d);
															}
														}
													}
												}
												else if(references.size() == conflictingReferences.size() && replacements.size() < conflictingReplacements.size()) {
													refactorings.removeAll(conflictingRefactorings);
													if(conflictingRefactoring != null && conflictingRefactoring instanceof RenameAttributeRefactoring) {
														UMLAttribute removed = ((RenameAttributeRefactoring)conflictingRefactoring).getOriginalAttribute();
														UMLAttribute added = ((RenameAttributeRefactoring)conflictingRefactoring).getRenamedAttribute();
														for(UMLEnumConstantDiff d : new ArrayList<>(diff.getEnumConstantDiffList())) {
															if(d.getRemovedEnumConstant().equals(removed) && d.getAddedEnumConstant().equals(added)) {
																diff.getEnumConstantDiffList().remove(d);
															}
														}
													}
												}
											}
											refactorings.addAll(enumConstantDiffRefactorings);
											break;//it's not necessary to repeat the same process for all candidates in the set
										}
									}
									else {
										//a field accessed through the property replacing it becomes the backing field of the property, i.e., facade -> _facade of
										//public Facade facade; -> public Facade Facade { get { return _facade; } }
										UMLAttribute backingField = !a1.isProperty() ? diff.addedBackingField(a2) : null;
										if(backingField != null) {
											a2 = backingField;
										}
										refactorings.addAll(diff.renamedBackingField(a1, a2));
										UMLAttributeDiff attributeDiff = new UMLAttributeDiff(a1, a2, diff, this);
										if(!movedAttributeDiffList.contains(attributeDiff) && !a1.getClassName().equals(a2.getClassName())) {
											movedAttributeDiffList.add(attributeDiff);
										}
										if(a1.getClassName().equals(a2.getClassName()) && diff.getOriginalClassName().equals(a1.getClassName()) &&
												!diff.getAttributeDiffList().contains(attributeDiff)) {
											diff.getAttributeDiffList().add(attributeDiff);
										}
										Set<Refactoring> attributeDiffRefactorings = attributeDiff.getRefactorings(set);
										if(!refactorings.containsAll(attributeDiffRefactorings)) {
											refactorings.addAll(attributeDiffRefactorings);
											//the other variants of the renamed attribute, renamed with the same references
											for(UMLAttribute[] variantPair : variantPairs.subList(Math.min(1, variantPairs.size()), variantPairs.size())) {
												UMLAttributeDiff variantDiff = new UMLAttributeDiff(variantPair[0], variantPair[1], diff, this);
												if(!diff.getAttributeDiffList().contains(variantDiff)) {
													diff.getAttributeDiffList().add(variantDiff);
												}
												refactorings.addAll(variantDiff.getRefactorings(set));
											}
											break;//it's not necessary to repeat the same process for all candidates in the set
										}
									}
								}
							}
						}
					}
					else if(candidate.getOriginalVariableDeclaration() != null) {
						List<UMLClassBaseDiff> diffs1 = getUMLClassDiffWithExistingAttributeAfter(pattern);
						List<UMLClassBaseDiff> diffs2 = getUMLClassDiffWithNewAttributeAfter(pattern);
						if(!diffs1.isEmpty()) {
							UMLClassBaseDiff diff1 = diffs1.get(0);
							UMLClassBaseDiff originalClassDiff = null;
							if(candidate.getOriginalAttribute() != null) {
								originalClassDiff = getUMLClassDiff(candidate.getOriginalAttribute().getClassName()); 
							}
							else {
								originalClassDiff = getUMLClassDiff(candidate.getOperationBefore().getClassName());
							}
							if(diffs1.size() > 1 && originalClassDiff != null) {
								for(UMLClassBaseDiff classDiff : diffs1) {
									if(isSubclassOf(originalClassDiff.nextClass.getName(), classDiff.nextClass.getName())) {
										diff1 = classDiff;
										break;
									}
								}
							}
							UMLAttribute a2 = diff1.findAttributeInNextClass(after);
							if(a2 != null) {
								if(candidate.getOriginalVariableDeclaration().isAttribute()) {
									if(originalClassDiff != null && originalClassDiff.removedAttributes.contains(candidate.getOriginalAttribute())) {
										ReplaceAttributeRefactoring ref = new ReplaceAttributeRefactoring(candidate.getOriginalAttribute(), a2, set);
										if(!refactorings.contains(ref)) {
											refactorings.add(ref);
											break;//it's not necessary to repeat the same process for all candidates in the set
										}
									}
								}
								else {
									RenameVariableRefactoring ref = new RenameVariableRefactoring(candidate.getOriginalVariableDeclaration(), a2.getVariableDeclaration(), candidate.getOperationBefore(), candidate.getOperationAfter(), candidate.getReferences(), false);
									if(!refactorings.contains(ref)) {
										refactorings.add(ref);
										break;//it's not necessary to repeat the same process for all candidates in the set
									}
								}
							}
						}
						else if(!diffs2.isEmpty()) {
							UMLClassBaseDiff diff2 = diffs2.get(0);
							UMLClassBaseDiff originalClassDiff = null;
							if(candidate.getOriginalAttribute() != null) {
								originalClassDiff = getUMLClassDiff(candidate.getOriginalAttribute().getClassName()); 
							}
							else {
								originalClassDiff = getUMLClassDiff(candidate.getOperationBefore().getClassName());
							}
							if(diffs2.size() > 1 && originalClassDiff != null) {
								for(UMLClassBaseDiff classDiff : diffs2) {
									if(isSubclassOf(originalClassDiff.nextClass.getName(), classDiff.nextClass.getName())) {
										diff2 = classDiff;
										break;
									}
								}
							}
							UMLAttribute a2 = diff2.findAttributeInNextClass(after);
							if(a2 != null) {
								if(candidate.getOriginalVariableDeclaration().isAttribute()) {
									if(originalClassDiff != null && originalClassDiff.removedAttributes.contains(candidate.getOriginalAttribute())) {
										//a field accessed through the property of the class it moved to becomes the backing field of the property
										UMLAttribute backingField = !candidate.getOriginalAttribute().isProperty() ? diff2.addedBackingField(a2) : null;
										if(backingField != null) {
											a2 = backingField;
										}
										UMLAttributeDiff attributeDiff = new UMLAttributeDiff(candidate.getOriginalAttribute(), a2, diff2, this);
										if(!movedAttributeDiffList.contains(attributeDiff)) {
											movedAttributeDiffList.add(attributeDiff);
										}
										Refactoring ref = null;
										if(isSubclassOf(candidate.getOriginalAttribute().getClassName(), a2.getClassName())) {
											ref = new PullUpAttributeRefactoring(attributeDiff);
										}
										else if(isSubclassOf(a2.getClassName(), candidate.getOriginalAttribute().getClassName())) {
											ref = new PushDownAttributeRefactoring(attributeDiff);
										}
										else if(candidate.getOriginalAttribute().getName().equals(a2.getName())) {
											ref = new MoveAttributeRefactoring(attributeDiff);
										}
										else {
											ref = new MoveAndRenameAttributeRefactoring(attributeDiff, set);
										}
										if(ref != null && !refactorings.contains(ref)) {
											refactorings.add(ref);
											break;//it's not necessary to repeat the same process for all candidates in the set
										}
									}
								}
								else {
									RenameVariableRefactoring ref = new RenameVariableRefactoring(candidate.getOriginalVariableDeclaration(), a2.getVariableDeclaration(), candidate.getOperationBefore(), candidate.getOperationAfter(), candidate.getReferences(), false);
									if(!refactorings.contains(ref)) {
										refactorings.add(ref);
										break;//it's not necessary to repeat the same process for all candidates in the set
									}
								}
							}
						}
					}
				}
			}
		}
		if(!partialModel()) {
			for(Pair<UMLClass, UMLClass> pair : inferredClassRenames.keySet()) {
				UMLClass parentClass = pair.getLeft();
				UMLClass childClass = pair.getRight();
				Map<Replacement, Set<CandidateAttributeRefactoring>> patternCandidates = inferredClassRenames.get(pair);
				int candidateCount = 0;
				for(Set<CandidateAttributeRefactoring> candidates : patternCandidates.values()) {
					candidateCount += candidates.size();
				}
				if(candidateCount > 1) {
					if(!parentClass.getNonQualifiedName().equals(childClass.getNonQualifiedName())) {
						int totalOperations = parentClass.getOperations().size() + childClass.getOperations().size();
						int totalAttributes = parentClass.getAttributes().size() + childClass.getAttributes().size();
						MatchResult matchResult = new MatchResult(0, candidateCount, 0, 0, totalOperations, totalAttributes, 0, 0, true);
						UMLClassRenameDiff renameDiff = new UMLClassRenameDiff(parentClass, childClass, this, matchResult);
						renameDiff.process();
						refactorings.addAll(renameDiff.getRefactorings());
						classRenameDiffList.add(renameDiff);
						Refactoring refactoring = null;
						if(renameDiff.samePackage())
							refactoring = new RenameClassRefactoring(renameDiff.getOriginalClass(), renameDiff.getRenamedClass());
						else
							refactoring = new MoveAndRenameClassRefactoring(renameDiff.getOriginalClass(), renameDiff.getRenamedClass());
						refactorings.add(refactoring);
						removedClasses.remove(parentClass);
						addedClasses.remove(childClass);
						processInferredClassRenameCandidates(parentClass, childClass, renameDiff, patternCandidates);
						//eliminate inner classes being reported as moved
						List<MoveClassRefactoring> toBeRemoved = new ArrayList<MoveClassRefactoring>();
						for(Refactoring r : refactorings) {
							if(r instanceof MoveClassRefactoring) {
								MoveClassRefactoring moveClass = (MoveClassRefactoring)r;
								if(moveClass.getOriginalClassName().startsWith(renameDiff.getOriginalClassName() + ".") &&
										moveClass.getMovedClassName().startsWith(renameDiff.getNextClassName() + ".")) {
									toBeRemoved.add(moveClass);
								}
							}
						}
						this.refactorings.removeAll(toBeRemoved);
					}
					else {
						int totalOperations = parentClass.getOperations().size() + childClass.getOperations().size();
						int totalAttributes = parentClass.getAttributes().size() + childClass.getAttributes().size();
						MatchResult matchResult = new MatchResult(0, candidateCount, 0, 0, totalOperations, totalAttributes, 0, 0, true);
						UMLClassMoveDiff moveDiff = new UMLClassMoveDiff(parentClass, childClass, this, matchResult);
						moveDiff.process();
						refactorings.addAll(moveDiff.getRefactorings());
						classMoveDiffList.add(moveDiff);
						UMLClassBaseDiff parentClassDiff = getUMLClassDiff(parentClass.getPackageName());
						boolean parentClassIsMoved = parentClassDiff instanceof UMLClassMoveDiff m && m.getNextClassName().equals(childClass.getPackageName());
						if(!parentClassIsMoved) {
							Refactoring refactoring = new MoveClassRefactoring(moveDiff.getOriginalClass(), moveDiff.getMovedClass());
							refactorings.add(refactoring);
						}
						removedClasses.remove(parentClass);
						addedClasses.remove(childClass);
						processInferredClassRenameCandidates(parentClass, childClass, moveDiff, patternCandidates);
						//eliminate inner classes being reported as moved
						List<MoveClassRefactoring> toBeRemoved = new ArrayList<MoveClassRefactoring>();
						for(Refactoring r : refactorings) {
							if(r instanceof MoveClassRefactoring) {
								MoveClassRefactoring moveClass = (MoveClassRefactoring)r;
								if(moveClass.getOriginalClassName().startsWith(moveDiff.getOriginalClassName() + ".") &&
										moveClass.getMovedClassName().startsWith(moveDiff.getNextClassName() + ".")) {
									toBeRemoved.add(moveClass);
								}
							}
						}
						this.refactorings.removeAll(toBeRemoved);
					}
				}
			}
		}
		refactorings.addAll(identifyTypeAliasRefactorings());
		identifyExtractTypeAliasRefactorings();
		refactorings.addAll(identifyExtractSuperclassRefactorings());
		refactorings.addAll(identifyCollapseHierarchyRefactorings());
		refactorings.addAll(identifyExtractClassRefactorings(commonClassDiffList));
		refactorings.addAll(identifyExtractClassRefactorings(classMoveDiffList));
		refactorings.addAll(identifyExtractClassRefactorings(innerClassMoveDiffList));
		refactorings.addAll(identifyExtractClassRefactorings(classRenameDiffList));
		inferPushDownRefactorings();
		checkForSubclassDataProviderOverrides();
		checkForOperationMovesBetweenCommonClasses();
		checkForOperationMovesIncludingRemovedAndAddedClasses();
		checkForMatchedOperationMovesInAddedClasses();
		List<UMLOperation> addedAndExtractedOperationsInCommonClasses = getAddedAndExtractedOperationsInCommonClasses();
		List<UMLOperation> addedOperationsInMovedAndRenamedClasses = getAddedOperationsInMovedAndRenamedClasses();
		List<UMLOperation> allAddedOperations = new ArrayList<UMLOperation>(addedAndExtractedOperationsInCommonClasses);
		allAddedOperations.addAll(addedOperationsInMovedAndRenamedClasses);
		if(addedAndExtractedOperationsInCommonClasses.size() <= MAXIMUM_NUMBER_OF_COMPARED_METHODS) {
			checkForExtractedAndMovedOperations(getOperationBodyMappersInCommonClasses(), allAddedOperations);
		}
		if(addedOperationsInMovedAndRenamedClasses.size() <= MAXIMUM_NUMBER_OF_COMPARED_METHODS) {
			checkForExtractedAndMovedOperations(getOperationBodyMappersInMovedAndRenamedClasses(), allAddedOperations);
		}
		checkForCodeMovedToAddedCallers(allAddedOperations);
		List<UMLOperation> removedAndInlinedOperationsInCommonClasses = getRemovedAndInlinedOperationsInCommonClasses();
		if(removedAndInlinedOperationsInCommonClasses.size() <= MAXIMUM_NUMBER_OF_COMPARED_METHODS) {
			checkForMovedAndInlinedOperations(getOperationBodyMappersInCommonClasses(), removedAndInlinedOperationsInCommonClasses);
		}
		List<UMLOperation> operationsInRemovedClasses = getOperationsInRemovedClasses();
		if(operationsInRemovedClasses.size() <= MAXIMUM_NUMBER_OF_COMPARED_METHODS) {
			checkForMovedAndInlinedOperations(getOperationBodyMappersInCommonClasses(), operationsInRemovedClasses);
			//the operations of a removed class inlined into a moved or renamed class, i.e., the constructor of the removed superclass Scheduler inlined into the constructor of MuteScheduler,
			//moved from MuteScheduler.js to MuteScheduler.ts (yuudachi e00f37b6), and train(mini_batch) of the removed NatrueQNetwork inlined into train_qnet() of NatureDQNAgent,
			//renamed from DeepQNetwork (texar f5a2b259)
			checkForMovedAndInlinedOperations(getOperationBodyMappersInMovedAndRenamedClasses(), operationsInRemovedClasses);
		}
		checkForExtractedOperationsWithinInlinedOperations();
		List<UMLOperation> allOperationsInAddedClasses = getOperationsInAddedClasses();
		checkForExtractedAndMovedLambdas(getOperationBodyMappersInMovedAndRenamedClasses(), allOperationsInAddedClasses);
		if(allOperationsInAddedClasses.size() <= MAXIMUM_NUMBER_OF_COMPARED_METHODS) {
			processedOperationPairs.clear();
			checkForExtractedAndMovedOperations(getOperationBodyMappersInCommonAndRenamedClasses(), allOperationsInAddedClasses);
			processedOperationPairs.clear();
			checkForExtractedAndMovedOperations(getOperationBodyMappersInMovedClasses(), allOperationsInAddedClasses);
		}
		checkForOperationsInlinedToExtractedAndMovedOperations();
		List<UMLAttribute> attributesInAddedClasses = getAttributesInAddedClasses();
		for(UMLClassBaseDiff classDiff : commonClassDiffList) {
			for(UMLAttributeDiff attributeDiff : classDiff.getAttributeDiffList()) {
				if(attributeDiff.getInitializerMapper().isPresent()) {
					List<AbstractCall> calls = attributeDiff.getInitializerMapper().get().getContainer2().getAllOperationInvocations();
					for(AbstractCall call : calls) {
						for(UMLAttribute addedAttribute : classDiff.getAddedAttributes()) {
							if(call.getName().equals(addedAttribute.getName()) && !initializerModeledAsObject(addedAttribute)) {
								UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(attributeDiff.getRemovedAttribute(), addedAttribute, classDiff, this);
								if(mapper.getMappings().size() > 0) {
									ExtractOperationRefactoring extractOperationRefactoring =
											new ExtractOperationRefactoring(mapper, attributeDiff.getAddedAttribute(), List.of(call));
									refactorings.add(extractOperationRefactoring);
								}
							}
						}
						for(UMLAttribute addedAttribute : attributesInAddedClasses) {
							if(call.getName().equals(addedAttribute.getName()) && !initializerModeledAsObject(addedAttribute)) {
								UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(attributeDiff.getRemovedAttribute(), addedAttribute, classDiff, this);
								if(mapper.getMappings().size() > 0) {
									ExtractOperationRefactoring extractOperationRefactoring =
											new ExtractOperationRefactoring(mapper, attributeDiff.getAddedAttribute(), List.of(call));
									refactorings.add(extractOperationRefactoring);
								}
							}
						}
					}
				}
			}
		}
		checkForMovedCodeBetweenTestFixtures();
		checkForMovedCodeWithoutCalls();
		checkForMovedCodeFromRemovedModules();
		List<MoveAttributeRefactoring> moveAttributeRefactorings = new ArrayList<MoveAttributeRefactoring>();
		moveAttributeRefactorings.addAll(checkForAttributeMovesBetweenCommonClasses(renameMap, refactorings));
		moveAttributeRefactorings.addAll(checkForAttributeMovesIncludingAddedClasses(renameMap, refactorings));
		moveAttributeRefactorings.addAll(checkForAttributeMovesIncludingRemovedClasses(renameMap, refactorings));
		refactorings.addAll(moveAttributeRefactorings);
		for(MoveAttributeRefactoring moveAttributeRefactoring : moveAttributeRefactorings) {
			UMLAttribute originalAttribute = moveAttributeRefactoring.getOriginalAttribute();
			UMLAttribute movedAttribute = moveAttributeRefactoring.getMovedAttribute();
			Set<Refactoring> conflictingRefactorings = movedAttributeRenamed(originalAttribute.getVariableDeclaration(), movedAttribute.getVariableDeclaration(), refactorings);
			if(!conflictingRefactorings.isEmpty()) {
				refactorings.removeAll(conflictingRefactorings);
			}
			if(moveAttributeRefactoring.getAttributeDiff().isPresent()) {
				UMLAttributeDiff attributeDiff = moveAttributeRefactoring.getAttributeDiff().get();
				for(UMLOperationBodyMapper mapper : attributeDiff.getOperationBodyMapperList()) {
					if(mapper.getContainer1().getPropertyAccessor().isPresent() && mapper.getContainer2().getPropertyAccessor().isPresent()) {
						if(moveAttributeRefactoring instanceof PullUpAttributeRefactoring) {
							this.refactorings.add(new PullUpOperationRefactoring(mapper));
						}
						else if(moveAttributeRefactoring instanceof PushDownAttributeRefactoring) {
							this.refactorings.add(new PushDownOperationRefactoring(mapper));
						}
						else {
							this.refactorings.add(new MoveOperationRefactoring(mapper));
						}
					}
				}
				refactorings.addAll(attributeDiff.getRefactorings());
			}
		}
		refactorings.addAll(this.refactorings);
		refactorings.addAll(identifyExtractTypeAliasFromTypeDeclarations(refactorings));
		Set<Refactoring> packageRefactorings = filterPackageRefactorings(refactorings);
		Map<Pair<UMLOperation, UMLOperation>, Set<MethodInvocationReplacement>> map = new LinkedHashMap<Pair<UMLOperation, UMLOperation>, Set<MethodInvocationReplacement>>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			inferMethodSignatureRelatedRefactorings(classDiff, refactorings, map);
			inferPreprocessorDefinitionChanges(classDiff);
			detectImportDeclarationChanges(classDiff, packageRefactorings);
			detectImportChangesOfMovedAttributes(classDiff, refactorings);
			detectInterfaceChanges(classDiff, packageRefactorings);
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			inferMethodSignatureRelatedRefactorings(classDiff, refactorings, map);
			inferPreprocessorDefinitionChanges(classDiff);
			detectImportDeclarationChanges(classDiff, packageRefactorings);
			detectImportChangesOfMovedAttributes(classDiff, refactorings);
			detectInterfaceChanges(classDiff, packageRefactorings);
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			inferMethodSignatureRelatedRefactorings(classDiff, refactorings, map);
			inferPreprocessorDefinitionChanges(classDiff);
			detectImportDeclarationChanges(classDiff, packageRefactorings);
			detectImportChangesOfMovedAttributes(classDiff, refactorings);
			detectInterfaceChanges(classDiff, packageRefactorings);
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			inferMethodSignatureRelatedRefactorings(classDiff, refactorings, map);
			inferPreprocessorDefinitionChanges(classDiff);
			detectImportDeclarationChanges(classDiff, packageRefactorings);
			detectImportChangesOfMovedAttributes(classDiff, refactorings);
			detectInterfaceChanges(classDiff, packageRefactorings);
		}
		Map<Pair<UMLAbstractClass, UMLAbstractClass>, List<MoveOperationRefactoring>> classPairsBasedOnMovedMethods = new LinkedHashMap<>();
		Map<Pair<UMLAbstractClass, UMLAbstractClass>, List<ExtractOperationRefactoring>> extractedClassPairsBasedOnMovedMethods = new LinkedHashMap<>();
		Map<Pair<UMLAbstractClass, UMLAbstractClass>, List<MoveAttributeRefactoring>> extractedClassPairsBasedOnMovedAttributes = new LinkedHashMap<>();
		for(Refactoring r : refactorings) {
			UMLOperationBodyMapper bodyMapper = null;
			if(r.getRefactoringType().equals(RefactoringType.MOVE_AND_RENAME_OPERATION) || r.getRefactoringType().equals(RefactoringType.MOVE_OPERATION)) {
				MoveOperationRefactoring move = (MoveOperationRefactoring)r;
				bodyMapper = move.getBodyMapper();
				UMLAbstractClass parentClass = findClassInParentModel(move.getOriginalOperation().getClassName());
				UMLAbstractClass childClass = findClassInChildModel(move.getMovedOperation().getClassName());
				if(removedClasses.contains(parentClass) && addedClasses.contains(childClass)) {
					Pair<UMLAbstractClass, UMLAbstractClass> pair = Pair.of(parentClass, childClass);
					if(classPairsBasedOnMovedMethods.containsKey(pair)) {
						classPairsBasedOnMovedMethods.get(pair).add(move);
					}
					else {
						List<MoveOperationRefactoring> list = new ArrayList<>();
						list.add(move);
						classPairsBasedOnMovedMethods.put(pair, list);
					}
				}
			}
			else if(r instanceof MoveAttributeRefactoring) {
				MoveAttributeRefactoring move = (MoveAttributeRefactoring)r;
				UMLAbstractClass parentClass = findClassInParentModel(move.getOriginalAttribute().getClassName());
				UMLAbstractClass childClass = findClassInChildModel(move.getMovedAttribute().getClassName());
				if(parentClass != null && childClass != null && !removedClasses.contains(parentClass) && addedClasses.contains(childClass)) {
					Pair<UMLAbstractClass, UMLAbstractClass> pair = Pair.of(parentClass, childClass);
					if(extractedClassPairsBasedOnMovedAttributes.containsKey(pair)) {
						extractedClassPairsBasedOnMovedAttributes.get(pair).add(move);
					}
					else {
						List<MoveAttributeRefactoring> list = new ArrayList<>();
						list.add(move);
						extractedClassPairsBasedOnMovedAttributes.put(pair, list);
					}
				}
			}
			else if(r.getRefactoringType().equals(RefactoringType.EXTRACT_AND_MOVE_OPERATION)) {
				ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
				bodyMapper = extract.getBodyMapper();
				UMLAbstractClass parentClass = findClassInParentModel(extract.getSourceOperationBeforeExtraction().getClassName());
				UMLAbstractClass childClass = findClassInChildModel(extract.getExtractedOperation().getClassName());
				if(parentClass != null && childClass != null && !removedClasses.contains(parentClass) && addedClasses.contains(childClass)) {
					Pair<UMLAbstractClass, UMLAbstractClass> pair = Pair.of(parentClass, childClass);
					if(extractedClassPairsBasedOnMovedMethods.containsKey(pair)) {
						extractedClassPairsBasedOnMovedMethods.get(pair).add(extract);
					}
					else {
						List<ExtractOperationRefactoring> list = new ArrayList<>();
						list.add(extract);
						extractedClassPairsBasedOnMovedMethods.put(pair, list);
					}
				}
			}
			if(bodyMapper != null && bodyMapper.getNonMappedLeavesT1().size() > 0 && bodyMapper.getNonMappedLeavesT2().size() > 0) {
				for(AbstractCodeFragment fragment1 : bodyMapper.getNonMappedLeavesT1()) {
					AbstractCall invocation1 = fragment1.invocationCoveringEntireFragment();
					if(invocation1 != null) {
						for(AbstractCodeFragment fragment2 : bodyMapper.getNonMappedLeavesT2()) {
							AbstractCall invocation2 = fragment2.invocationCoveringEntireFragment();
							if(invocation2 != null) {
								for(Refactoring r2 : refactorings) {
									if(r2.getRefactoringType().equals(RefactoringType.MOVE_AND_RENAME_OPERATION)) {
										MoveOperationRefactoring move2 = (MoveOperationRefactoring)r2;
										boolean matchesOperation1 = invocation1.matchesOperation(move2.getOriginalOperation(), bodyMapper.getContainer1(), bodyMapper.getClassDiff(), this);
										boolean matchesOperation2 = invocation2.matchesOperation(move2.getMovedOperation(), bodyMapper.getContainer2(), bodyMapper.getClassDiff(), this);
										if(matchesOperation1 && matchesOperation2) {
											LeafMapping mapping = new LeafMapping(fragment1, fragment2, bodyMapper.getContainer1(), bodyMapper.getContainer2());
											if(bodyMapper.containsParentMapping(mapping) || bodyMapper.parentIsContainerBody(mapping)) {
												bodyMapper.addMapping(mapping);
												break;
											}
										}
									}
								}
							}
						}
					}
				}
			}
		}
		if(!partialModel()) {
			for(Pair<UMLAbstractClass, UMLAbstractClass> pair : extractedClassPairsBasedOnMovedMethods.keySet()) {
				UMLAbstractClass parentClass = pair.getLeft();
				UMLAbstractClass childClass = pair.getRight();
				UMLClassBaseDiff classDiff = getUMLClassDiff(parentClass.getName());
				if(classDiff != null && extractedClassPairsBasedOnMovedAttributes.containsKey(pair) && !extractedSuperclassOf(childClass, parentClass, refactorings)) {
					ExtractClassRefactoring extractClassRefactoring = new ExtractClassRefactoring((UMLClass)childClass, classDiff, Collections.emptyMap(), Collections.emptyMap(), null);
					if(!refactorings.contains(extractClassRefactoring)) {
						refactorings.add(extractClassRefactoring);
					}
				}
			}
			for(Pair<UMLAbstractClass, UMLAbstractClass> pair : classPairsBasedOnMovedMethods.keySet()) {
				List<MoveOperationRefactoring> refs = classPairsBasedOnMovedMethods.get(pair);
				UMLAbstractClass parentClass = pair.getLeft();
				UMLAbstractClass childClass = pair.getRight();
				if(refs.size() >= parentClass.getOperations().size()/2 && refs.size() >= childClass.getOperations().size()/2) {
					if(parentClass instanceof UMLClass && childClass instanceof UMLClass && !partsOfExistingClasses((UMLClass)parentClass, (UMLClass)childClass)) {
						if(!parentClass.getNonQualifiedName().equals(childClass.getNonQualifiedName())) {
							int totalOperations = parentClass.getOperations().size() + childClass.getOperations().size();
							int totalAttributes = parentClass.getAttributes().size() + childClass.getAttributes().size();
							MatchResult matchResult = new MatchResult(refs.size(), 0, 0, 0, totalOperations, totalAttributes, 0, 0, true);
							UMLClassRenameDiff renameDiff = new UMLClassRenameDiff((UMLClass)parentClass, (UMLClass)childClass, this, matchResult);
							renameDiff.process();
							List<Refactoring> renameDiffRefactorings = renameDiff.getRefactorings();
							refactorings.addAll(renameDiffRefactorings);
							classRenameDiffList.add(renameDiff);
							Refactoring refactoring = null;
							if(renameDiff.samePackage())
								refactoring = new RenameClassRefactoring(renameDiff.getOriginalClass(), renameDiff.getRenamedClass());
							else
								refactoring = new MoveAndRenameClassRefactoring(renameDiff.getOriginalClass(), renameDiff.getRenamedClass());
							refactorings.add(refactoring);
							removedClasses.remove(parentClass);
							addedClasses.remove(childClass);
							removeExtractSuperclassRefactorings(childClass);
							for(MoveOperationRefactoring moveRef : refs) {
								//the class diff may have paired the operations of a tentative move differently
								if(!renameDiff.mapperListContainsOperation(moveRef.getOriginalOperation(), moveRef.getMovedOperation())) {
									renameDiff.getOperationBodyMapperList().add(moveRef.getBodyMapper());
								}
								refactorings.remove(moveRef);
							}
							Set<Refactoring> movesMatchedInClassDiff = movesOfOperationsMatchedInClassDiff(renameDiff, refactorings);
							refactorings.removeAll(movesMatchedInClassDiff);
							removeParameterizedTestsOfMoves(refs, renameDiffRefactorings);
							removeParameterizedTestsOfMoves(movesMatchedInClassDiff, renameDiffRefactorings);
							//eliminate inner classes being reported as moved
							List<MoveClassRefactoring> toBeRemoved = new ArrayList<MoveClassRefactoring>();
							for(Refactoring r : refactorings) {
								if(r instanceof MoveClassRefactoring) {
									MoveClassRefactoring moveClass = (MoveClassRefactoring)r;
									if(moveClass.getOriginalClassName().startsWith(renameDiff.getOriginalClassName() + ".") &&
											moveClass.getMovedClassName().startsWith(renameDiff.getNextClassName() + ".")) {
										toBeRemoved.add(moveClass);
									}
								}
							}
							this.refactorings.removeAll(toBeRemoved);
						}
						else {
							int totalOperations = parentClass.getOperations().size() + childClass.getOperations().size();
							int totalAttributes = parentClass.getAttributes().size() + childClass.getAttributes().size();
							MatchResult matchResult = new MatchResult(refs.size(), 0, 0, 0, totalOperations, totalAttributes, 0, 0, true);
							UMLClassMoveDiff moveDiff = new UMLClassMoveDiff((UMLClass)parentClass, (UMLClass)childClass, this, matchResult);
							moveDiff.process();
							List<Refactoring> moveDiffRefactorings = moveDiff.getRefactorings();
							refactorings.addAll(moveDiffRefactorings);
							classMoveDiffList.add(moveDiff);
							Refactoring refactoring = new MoveClassRefactoring(moveDiff.getOriginalClass(), moveDiff.getMovedClass());
							refactorings.add(refactoring);
							removedClasses.remove(parentClass);
							addedClasses.remove(childClass);
							removeExtractSuperclassRefactorings(childClass);
							for(MoveOperationRefactoring moveRef : refs) {
								//the class diff may have paired the operations of a tentative move differently
								if(!moveDiff.mapperListContainsOperation(moveRef.getOriginalOperation(), moveRef.getMovedOperation())) {
									moveDiff.getOperationBodyMapperList().add(moveRef.getBodyMapper());
								}
								refactorings.remove(moveRef);
							}
							//eliminate inner classes being reported as moved
							List<Refactoring> toBeRemoved = new ArrayList<Refactoring>();
							for(Refactoring r : refactorings) {
								if(r instanceof MoveClassRefactoring) {
									MoveClassRefactoring moveClass = (MoveClassRefactoring)r;
									if(moveClass.getOriginalClassName().startsWith(moveDiff.getOriginalClassName() + ".") &&
											moveClass.getMovedClassName().startsWith(moveDiff.getNextClassName() + ".")) {
										toBeRemoved.add(moveClass);
									}
								}
								else if(r instanceof MoveOperationRefactoring) {
									MoveOperationRefactoring moveOperation = (MoveOperationRefactoring)r;
									if(moveDiff.getMovedClass().getOperations().contains(moveOperation.getMovedOperation())) {
										for(UMLOperationBodyMapper mapper : moveDiff.getOperationBodyMapperList()) {
											if(mapper.getContainer2().equals(moveOperation.getMovedOperation())) {
												toBeRemoved.add(moveOperation);
												break;
											}
										}
									}
								}
							}
							this.refactorings.removeAll(toBeRemoved);
							removeParameterizedTestsOfMoves(refs, moveDiffRefactorings);
							removeParameterizedTestsOfMoves(toBeRemoved, moveDiffRefactorings);
						}
					}
				}
			}
		}
		//check the presence of the same class being moved to multiple targets
		Map<String, Set<String>> moveTargetMap = new LinkedHashMap<>();
		for(Refactoring r : refactorings) {
			if(r instanceof PackageLevelRefactoring pack) {
				UMLClass originalClass = pack.getOriginalClass();
				UMLClass movedClass = pack.getMovedClass();
				if(!originalClass.isTopLevel() && !movedClass.isTopLevel()) {
					String outerOriginalClass = originalClass.getPackageName();
					String outerMovedClass = movedClass.getPackageName();
					String topOriginalClass = outerOriginalClass.contains(".") ? outerOriginalClass.substring(0, outerOriginalClass.lastIndexOf(".")) : outerOriginalClass;
					String topMovedClass = outerMovedClass.contains(".") ? outerMovedClass.substring(0, outerMovedClass.lastIndexOf(".")) : outerMovedClass;
					if(moveTargetMap.containsKey(outerOriginalClass)) {
						moveTargetMap.get(outerOriginalClass).add(outerMovedClass);
					}
					else if(moveTargetMap.containsKey(topOriginalClass)) {
						moveTargetMap.get(topOriginalClass).add(topMovedClass);
					}
					else {
						Set<String> set = new LinkedHashSet<>();
						set.add(outerMovedClass);
						moveTargetMap.put(outerOriginalClass, set);
					}
				}
			}
		}
		for(UMLClassMoveDiff moveDiff : classMoveDiffListToBePostProcessed) {
			boolean proceed = false;
			UMLClass originalClass = moveDiff.getOriginalClass();
			UMLClass movedClass = moveDiff.getMovedClass();
			if(!originalClass.isTopLevel() && !movedClass.isTopLevel()) {
				String outerOriginalClass = originalClass.getPackageName();
				if(moveTargetMap.containsKey(outerOriginalClass) && moveTargetMap.get(outerOriginalClass).size() > 1) {
					proceed = true;
				}
			}
			if(!classMoveDiffList.contains(moveDiff) && proceed) {
				moveDiff.process();
				refactorings.addAll(moveDiff.getRefactorings());
				classMoveDiffList.add(moveDiff);
				Refactoring refactoring = new MoveClassRefactoring(moveDiff.getOriginalClass(), moveDiff.getMovedClass());
				refactorings.add(refactoring);
				removedClasses.remove(moveDiff.getOriginalClass());
				addedClasses.remove(moveDiff.getMovedClass());
				//eliminate inner classes being reported as moved
				List<MoveClassRefactoring> toBeRemoved = new ArrayList<MoveClassRefactoring>();
				for(Refactoring r : refactorings) {
					if(r instanceof MoveClassRefactoring) {
						MoveClassRefactoring moveClass = (MoveClassRefactoring)r;
						if(moveClass.getOriginalClassName().startsWith(moveDiff.getOriginalClassName() + ".") &&
								moveClass.getMovedClassName().startsWith(moveDiff.getNextClassName() + ".")) {
							toBeRemoved.add(moveClass);
						}
					}
				}
				this.refactorings.removeAll(toBeRemoved);
			}
		}
		//match any remaining methods of interfaces and type aliases with changes in signature,
		//i.e., type HadronPluginComponent = ... & { withMockServices(mocks): FunctionComponent<T> } -> { withMockServices(mocks, options?): FunctionComponent<T> } (compass 63036d30)
		for(UMLClassDiff classDiff : commonClassDiffList) {
			if((classDiff.getOriginalClass().isInterface() && classDiff.getNextClass().isInterface()) ||
					(classDiff.getOriginalClass().isTypeAlias() && classDiff.getNextClass().isTypeAlias())) {
				List<UMLOperation> removedOperations = classDiff.getRemovedOperations();
				List<UMLOperation> addedOperations = classDiff.getAddedOperations();
				for(UMLOperation removedOperation : removedOperations) {
					for(UMLOperation addedOperation : addedOperations) {
						if(removedOperation.getName().equals(addedOperation.getName()) && removedOperation.getBody() == null && addedOperation.getBody() == null &&
								declaredOnceInBothVersions(classDiff, removedOperation.getName()) &&
								!classDiff.containsMapperForOperation1(removedOperation) && !classDiff.containsMapperForOperation2(addedOperation)) {
							matchOperationsWithChangedSignature(classDiff, removedOperation, addedOperation);
						}
					}
				}
				if(removedOperations.size() == addedOperations.size()) {
					for(int i=0; i<removedOperations.size(); i++) {
						UMLOperation removedOperation = removedOperations.get(i);
						UMLOperation addedOperation = addedOperations.get(i);
						int index1 = classDiff.getOriginalClass().getOperations().indexOf(removedOperation);
						int index2 = classDiff.getNextClass().getOperations().indexOf(addedOperation);
						if (index1 == index2 && !keepsName(classDiff, removedOperation, addedOperation)) {
							matchOperationsWithChangedSignature(classDiff, removedOperation, addedOperation);
						}
					}
				}
			}
		}
		List<UMLOperation> deletedOperations = getRemovedOperationsInCommonMovedRenamedClasses();
		List<Refactoring> inferredMoveOperationRefactorings = new ArrayList<>();
		for(Refactoring r : refactorings) {
			if(r instanceof MoveOperationRefactoring move) {
				UMLClassBaseDiff classDiff = getUMLClassDiff(move.getOriginalOperation().getClassName());
				if(classDiff != null) {
					List<UMLOperation> operations = classDiff.getOriginalClass().getOperations();
					int index1 = operations.indexOf(move.getOriginalOperation());
					if(index1 != -1) {
						if(index1 > 0) {
							UMLOperation previous = operations.get(index1-1);
							if(deletedOperations.contains(previous)) {
								UMLClass addedClass = getAddedClass(move.getMovedOperation().getClassName());
								if(addedClass != null) {
									int index2 = addedClass.getOperations().indexOf(move.getMovedOperation());
									if(index2 != -1 && index2 > 0) {
										UMLOperation previousMoved = addedClass.getOperations().get(index2-1);
										if(previous.equalParameterTypes(previousMoved) && previous.isConstructor() == previousMoved.isConstructor() && previous.getParameterTypeList().size() > 0 &&
												!refactoringListContainsAnotherMoveRefactoringWithTheSameRemovedOperation(previous) &&
												!refactoringListContainsAnotherMoveRefactoringWithTheSameAddedOperation(previousMoved)) {
											UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(previous, previousMoved, classDiff);
											MoveOperationRefactoring ref = null;
											if(r.getRefactoringType().equals(RefactoringType.PULL_UP_OPERATION))
												ref = new PullUpOperationRefactoring(operationBodyMapper);
											else if(r.getRefactoringType().equals(RefactoringType.PUSH_DOWN_OPERATION))
												ref = new PushDownOperationRefactoring(operationBodyMapper);
											else
												ref = new MoveOperationRefactoring(operationBodyMapper);
											inferredMoveOperationRefactorings.add(ref);
											//the variables of the inferred move, i.e., the unchanged parameters matched in the AST diff, as for the other moved operations
											operationBodyMapper.computeRefactoringsWithinBody();
											inferredMoveOperationRefactorings.addAll(operationBodyMapper.getRefactoringsAfterPostProcessing());
											UMLOperationDiff operationSignatureDiff = operationBodyMapper.getOperationSignatureDiff().get();
											Set<Refactoring> signatureRefactorings = operationSignatureDiff.getRefactorings();
											inferredMoveOperationRefactorings.addAll(signatureRefactorings);
											classDiff.getRemovedOperations().remove(previous);
										}
									}
								}
							}
						}
						if(index1 < operations.size()-1) {
							UMLOperation next = operations.get(index1+1);
							if(deletedOperations.contains(next)) {
								UMLClass addedClass = getAddedClass(move.getMovedOperation().getClassName());
								if(addedClass != null) {
									int index2 = addedClass.getOperations().indexOf(move.getMovedOperation());
									if(index2 != -1 && index2 < addedClass.getOperations().size()-1) {
										UMLOperation nextMoved = addedClass.getOperations().get(index2+1);
										if(next.equalParameterTypes(nextMoved) && next.isConstructor() == nextMoved.isConstructor() && next.getParameterTypeList().size() > 0 &&
												!refactoringListContainsAnotherMoveRefactoringWithTheSameRemovedOperation(next) &&
												!refactoringListContainsAnotherMoveRefactoringWithTheSameAddedOperation(nextMoved)) {
											UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(next, nextMoved, classDiff);
											MoveOperationRefactoring ref = null;
											if(r.getRefactoringType().equals(RefactoringType.PULL_UP_OPERATION))
												ref = new PullUpOperationRefactoring(operationBodyMapper);
											else if(r.getRefactoringType().equals(RefactoringType.PUSH_DOWN_OPERATION))
												ref = new PushDownOperationRefactoring(operationBodyMapper);
											else
												ref = new MoveOperationRefactoring(operationBodyMapper);
											inferredMoveOperationRefactorings.add(ref);
											//the variables of the inferred move, i.e., the unchanged parameters matched in the AST diff, as for the other moved operations
											operationBodyMapper.computeRefactoringsWithinBody();
											inferredMoveOperationRefactorings.addAll(operationBodyMapper.getRefactoringsAfterPostProcessing());
											UMLOperationDiff operationSignatureDiff = operationBodyMapper.getOperationSignatureDiff().get();
											Set<Refactoring> signatureRefactorings = operationSignatureDiff.getRefactorings();
											inferredMoveOperationRefactorings.addAll(signatureRefactorings);
											classDiff.getRemovedOperations().remove(next);
										}
									}
								}
							}
						}
					}
				}
			}
		}
		refactorings.addAll(inferredMoveOperationRefactorings);
		refactorings.addAll(partialClassRefactorings());
		matchSignaturesOfParameterizedTests();
		removeFalseMappingsOfExtractedAndInlinedCode();
		commentsMovedBetweenElements = CommentsMovedBetweenElements.match(this, refactorings);
		return filterOutDuplicateRefactorings(refactorings);
	}

	private void processInferredClassRenameCandidates(UMLClass parentClass, UMLClass childClass,
			UMLClassBaseDiff classDiff, Map<Replacement, Set<CandidateAttributeRefactoring>> patternCandidates) throws RefactoringMinerTimedOutException {
		for(Map.Entry<Replacement, Set<CandidateAttributeRefactoring>> entry : patternCandidates.entrySet()) {
			Replacement pattern = entry.getKey();
			Set<CandidateAttributeRefactoring> set = entry.getValue();
			UMLAttribute a1 = parentClass.attributeWithName(pattern.getBefore());
			UMLAttribute a2 = childClass.attributeWithName(pattern.getAfter());
			if(a1 instanceof UMLEnumConstant && a2 instanceof UMLEnumConstant) {
				UMLEnumConstantDiff enumConstantDiff = new UMLEnumConstantDiff((UMLEnumConstant)a1, (UMLEnumConstant)a2, classDiff, this);
				if(!classDiff.getEnumConstantDiffList().contains(enumConstantDiff)) {
					classDiff.getEnumConstantDiffList().add(enumConstantDiff);
				}
				Set<Refactoring> enumConstantDiffRefactorings = enumConstantDiff.getRefactorings(set);
				if(!refactorings.containsAll(enumConstantDiffRefactorings)) {
					refactorings.addAll(enumConstantDiffRefactorings);
				}
			}
			else {
				UMLAttributeDiff attributeDiff = new UMLAttributeDiff(a1, a2, classDiff, this);
				if(!classDiff.getAttributeDiffList().contains(attributeDiff)) {
					classDiff.getAttributeDiffList().add(attributeDiff);
				}
				Set<Refactoring> attributeDiffRefactorings = attributeDiff.getRefactorings(set);
				if(!refactorings.containsAll(attributeDiffRefactorings)) {
					refactorings.addAll(attributeDiffRefactorings);
				}
			}
		}
	}

	public Set<Refactoring> getMoveRenameClassRefactorings() throws RefactoringMinerTimedOutException {
		if(moveRenameClassRefactorings != null) {
			return this.moveRenameClassRefactorings;
		}
		Set<Refactoring> refactorings = new LinkedHashSet<Refactoring>();
		refactorings.addAll(getMoveClassRefactorings());
		List<RenamePackageRefactoring> renamePackageRefactorings = new ArrayList<RenamePackageRefactoring>();
		for(Refactoring r : refactorings) {
			if(r instanceof RenamePackageRefactoring) {
				renamePackageRefactorings.add((RenamePackageRefactoring)r);
			}
		}
		refactorings.addAll(getRenameClassRefactorings(renamePackageRefactorings));
		refactorings.addAll(getMergeClassRefactorings(renamePackageRefactorings));
		refactorings.addAll(getSplitClassRefactorings(renamePackageRefactorings));
		postProcessRenamedPackages(renamePackageRefactorings, refactorings);
		this.moveRenameClassRefactorings = refactorings;
		return refactorings;
	}

	private Map<RenamePattern, Integer> typeRenamePatternMap(Set<Refactoring> refactorings) {
		Map<RenamePattern, Integer> typeRenamePatternMap = new LinkedHashMap<RenamePattern, Integer>();
		for(Refactoring ref : refactorings) {
			if(ref instanceof ChangeVariableTypeRefactoring) {
				ChangeVariableTypeRefactoring refactoring = (ChangeVariableTypeRefactoring)ref;
				if(refactoring.getOriginalVariable().getType() != null && refactoring.getChangedTypeVariable().getType() != null) {
					RenamePattern pattern = new RenamePattern(refactoring.getOriginalVariable().getType().toString(), refactoring.getChangedTypeVariable().getType().toString());
					if(typeRenamePatternMap.containsKey(pattern)) {
						typeRenamePatternMap.put(pattern, typeRenamePatternMap.get(pattern) + 1);
					}
					else {
						typeRenamePatternMap.put(pattern, 1);
					}
				}
			}
			else if(ref instanceof ChangeAttributeTypeRefactoring) {
				ChangeAttributeTypeRefactoring refactoring = (ChangeAttributeTypeRefactoring)ref;
				if(refactoring.getAttributeBefore().getType() != null && refactoring.getAttributeAfter().getType() != null) {
					RenamePattern pattern = new RenamePattern(refactoring.getAttributeBefore().getType().toString(), refactoring.getAttributeAfter().getType().toString());
					if(typeRenamePatternMap.containsKey(pattern)) {
						typeRenamePatternMap.put(pattern, typeRenamePatternMap.get(pattern) + 1);
					}
					else {
						typeRenamePatternMap.put(pattern, 1);
					}
				}
			}
			else if(ref instanceof ChangeReturnTypeRefactoring) {
				ChangeReturnTypeRefactoring refactoring = (ChangeReturnTypeRefactoring)ref;
				if(refactoring.getOriginalType() != null && refactoring.getChangedType() != null) {
					RenamePattern pattern = new RenamePattern(refactoring.getOriginalType().toString(), refactoring.getChangedType().toString());
					if(typeRenamePatternMap.containsKey(pattern)) {
						typeRenamePatternMap.put(pattern, typeRenamePatternMap.get(pattern) + 1);
					}
					else {
						typeRenamePatternMap.put(pattern, 1);
					}
				}
			}
		}
		return typeRenamePatternMap;
	}

	private Set<Refactoring> filterPackageRefactorings(Set<Refactoring> refactoringsAtRevision) {
		Set<RefactoringType> refactoringTypesToConsider = new HashSet<>();
		refactoringTypesToConsider.add(RefactoringType.MOVE_CLASS);
		refactoringTypesToConsider.add(RefactoringType.RENAME_CLASS);
		refactoringTypesToConsider.add(RefactoringType.MOVE_RENAME_CLASS);
		refactoringTypesToConsider.add(RefactoringType.RENAME_PACKAGE);
		refactoringTypesToConsider.add(RefactoringType.MOVE_PACKAGE);
		refactoringTypesToConsider.add(RefactoringType.SPLIT_PACKAGE);
		refactoringTypesToConsider.add(RefactoringType.MERGE_PACKAGE);
		Set<Refactoring> filtered = new LinkedHashSet<Refactoring>();
		for (Refactoring ref : refactoringsAtRevision) {
			if (refactoringTypesToConsider.contains(ref.getRefactoringType())) {
				filtered.add(ref);
			}
		}
		return filtered;
	}

	private void detectInterfaceChanges(UMLClassBaseDiff classDiff, Set<Refactoring> refactorings) {
		if(classDiff.hasBothAddedAndRemovedInterfaces()) {
			for(Refactoring ref : refactorings) {
				if(ref instanceof RenameClassRefactoring) {
					RenameClassRefactoring rename = (RenameClassRefactoring)ref;
					classDiff.findInterfaceChanges(rename.getOriginalClassName(), rename.getRenamedClassName());
					classDiff.findPermittedTypeChanges(rename.getOriginalClassName(), rename.getRenamedClassName());
				}
				else if(ref instanceof MoveClassRefactoring) {
					MoveClassRefactoring move = (MoveClassRefactoring)ref;
					classDiff.findInterfaceChanges(move.getOriginalClassName(), move.getMovedClassName());
					classDiff.findPermittedTypeChanges(move.getOriginalClassName(), move.getMovedClassName());
				}
				else if(ref instanceof MoveAndRenameClassRefactoring) {
					MoveAndRenameClassRefactoring move = (MoveAndRenameClassRefactoring)ref;
					classDiff.findInterfaceChanges(move.getOriginalClassName(), move.getMovedClassName());
					classDiff.findPermittedTypeChanges(move.getOriginalClassName(), move.getMovedClassName());
				}
			}
		}
	}

	//the import of a moved attribute changed with the attribute, i.e., from app.services.pr_review import MAX_COMMENT_CHARS -> from app.github.comments import MAX_COMMENT_CHARS
	private void detectImportChangesOfMovedAttributes(UMLClassBaseDiff classDiff, Set<Refactoring> refactorings) {
		if(classDiff.hasBothAddedAndRemovedImports()) {
			for(Refactoring ref : refactorings) {
				if(ref instanceof MoveAttributeRefactoring) {
					MoveAttributeRefactoring move = (MoveAttributeRefactoring)ref;
					classDiff.findImportChanges(importName(move.getOriginalAttribute()), importName(move.getMovedAttribute()));
				}
			}
		}
	}

	//the attributes of a Python module are imported with the module name, i.e., app.services.pr_review.MAX_COMMENT_CHARS
	private static String importName(UMLAttribute attribute) {
		String className = attribute.getClassName();
		if(className.endsWith(".__module__")) {
			className = className.substring(0, className.length() - ".__module__".length());
		}
		return className + "." + attribute.getName();
	}

	private void detectImportDeclarationChanges(UMLClassBaseDiff classDiff, Set<Refactoring> refactorings) {
		if(classDiff.hasBothAddedAndRemovedImports()) {
			for(Refactoring ref : refactorings) {
				if(ref instanceof RenameClassRefactoring) {
					RenameClassRefactoring rename = (RenameClassRefactoring)ref;
					classDiff.findImportChanges(rename.getOriginalClassName(), rename.getRenamedClassName());
				}
				else if(ref instanceof MoveClassRefactoring) {
					MoveClassRefactoring move = (MoveClassRefactoring)ref;
					classDiff.findImportChanges(move.getOriginalClassName(), move.getMovedClassName());
				}
				else if(ref instanceof MoveAndRenameClassRefactoring) {
					MoveAndRenameClassRefactoring move = (MoveAndRenameClassRefactoring)ref;
					classDiff.findImportChanges(move.getOriginalClassName(), move.getMovedClassName());
				}
			}
		}
		if(classDiff.hasBothAddedAndRemovedPreprocessorStatements()) {
			for(Refactoring ref : refactorings) {
				if(ref instanceof RenameClassRefactoring) {
					RenameClassRefactoring rename = (RenameClassRefactoring)ref;
					classDiff.findPreprocessorStatementChanges(rename.getOriginalClass().getSourceFile(), rename.getRenamedClass().getSourceFile());
				}
				else if(ref instanceof MoveClassRefactoring) {
					MoveClassRefactoring move = (MoveClassRefactoring)ref;
					classDiff.findPreprocessorStatementChanges(move.getOriginalClass().getSourceFile(), move.getMovedClass().getSourceFile());
				}
				else if(ref instanceof MoveAndRenameClassRefactoring) {
					MoveAndRenameClassRefactoring move = (MoveAndRenameClassRefactoring)ref;
					classDiff.findPreprocessorStatementChanges(move.getOriginalClass().getSourceFile(), move.getMovedClass().getSourceFile());
				}
			}
		}
	}

	private void detectInterfaceChangesBasedOnTypeChanges(UMLClassBaseDiff classDiff, List<Refactoring> refactorings) {
		if(classDiff.hasBothAddedAndRemovedInterfaces() || classDiff.hasBothAddedAndRemovedPermittedTypes()) {
			for(Refactoring ref : refactorings) {
				if(ref instanceof ChangeReturnTypeRefactoring) {
					ChangeReturnTypeRefactoring changeReturnType = (ChangeReturnTypeRefactoring)ref;
					classDiff.findInterfaceChanges(changeReturnType.getOriginalType(), changeReturnType.getChangedType());
					classDiff.findPermittedTypeChanges(changeReturnType.getOriginalType(), changeReturnType.getChangedType());
				}
				else if(ref instanceof ChangeAttributeTypeRefactoring) {
					ChangeAttributeTypeRefactoring changeAttributeType = (ChangeAttributeTypeRefactoring)ref;
					classDiff.findInterfaceChanges(changeAttributeType.getAttributeBefore().getType(), changeAttributeType.getAttributeAfter().getType());
					classDiff.findPermittedTypeChanges(changeAttributeType.getAttributeBefore().getType(), changeAttributeType.getAttributeAfter().getType());
					if(changeAttributeType.getAttributeDiff().getInitializerMapper().isPresent()) {
						UMLOperationBodyMapper initializerMapper = changeAttributeType.getAttributeDiff().getInitializerMapper().get();
						for(Replacement r : initializerMapper.getReplacements()) {
							if(r.getType().equals(ReplacementType.TYPE)) {
								UMLType typeBefore = UMLType.syntheticType(r.getBefore(), initializerMapper.LANG1);
								UMLType typeAfter = UMLType.syntheticType(r.getAfter(), initializerMapper.LANG2);
								classDiff.findInterfaceChanges(typeBefore, typeAfter);
								classDiff.findPermittedTypeChanges(typeBefore, typeAfter);
							}
						}
					}
				}
				else if(ref instanceof ChangeVariableTypeRefactoring) {
					ChangeVariableTypeRefactoring changeVariableType = (ChangeVariableTypeRefactoring)ref;
					classDiff.findInterfaceChanges(changeVariableType.getOriginalVariable().getType(), changeVariableType.getChangedTypeVariable().getType());
					classDiff.findPermittedTypeChanges(changeVariableType.getOriginalVariable().getType(), changeVariableType.getChangedTypeVariable().getType());
				}
			}
			Set<Replacement> replacements = classDiff.getReplacementsOfType(ReplacementType.TYPE);
			for(Replacement r : replacements) {
				if(r.getType().equals(ReplacementType.TYPE)) {
					UMLType typeBefore = UMLType.syntheticType(r.getBefore(), classDiff.LANG1);
					UMLType typeAfter = UMLType.syntheticType(r.getAfter(), classDiff.LANG2);
					classDiff.findInterfaceChanges(typeBefore, typeAfter);
					classDiff.findPermittedTypeChanges(typeBefore, typeAfter);
				}
			}
		}
	}

	private void detectImportDeclarationChangesBasedOnTypeChanges(UMLClassBaseDiff classDiff, List<Refactoring> refactorings) {
		if(classDiff.hasBothAddedAndRemovedImports()) {
			for(Refactoring ref : refactorings) {
				if(ref instanceof ChangeReturnTypeRefactoring) {
					ChangeReturnTypeRefactoring changeReturnType = (ChangeReturnTypeRefactoring)ref;
					classDiff.findImportChanges(changeReturnType.getOriginalType(), changeReturnType.getChangedType());
				}
				else if(ref instanceof ChangeAttributeTypeRefactoring) {
					ChangeAttributeTypeRefactoring changeAttributeType = (ChangeAttributeTypeRefactoring)ref;
					classDiff.findImportChanges(changeAttributeType.getAttributeBefore().getType(), changeAttributeType.getAttributeAfter().getType());
					if(changeAttributeType.getAttributeDiff().getInitializerMapper().isPresent()) {
						UMLOperationBodyMapper initializerMapper = changeAttributeType.getAttributeDiff().getInitializerMapper().get();
						for(Replacement r : initializerMapper.getReplacements()) {
							if(r.getType().equals(ReplacementType.TYPE)) {
								LeafType typeBefore = UMLType.syntheticType(r.getBefore(), initializerMapper.LANG1);
								LeafType typeAfter = UMLType.syntheticType(r.getAfter(), initializerMapper.LANG2);
								classDiff.findImportChanges(typeBefore, typeAfter);
							}
						}
					}
				}
				else if(ref instanceof ChangeVariableTypeRefactoring) {
					ChangeVariableTypeRefactoring changeVariableType = (ChangeVariableTypeRefactoring)ref;
					classDiff.findImportChanges(changeVariableType.getOriginalVariable().getType(), changeVariableType.getChangedTypeVariable().getType());
				}
			}
			Set<Replacement> replacements = classDiff.getReplacementsOfType(ReplacementType.TYPE);
			for(Replacement r : replacements) {
				if(r.getType().equals(ReplacementType.TYPE)) {
					LeafType typeBefore = UMLType.syntheticType(r.getBefore(), classDiff.LANG1);
					LeafType typeAfter = UMLType.syntheticType(r.getAfter(), classDiff.LANG2);
					classDiff.findImportChanges(typeBefore, typeAfter);
				}
			}
		}
	}

	private void matchOperationsWithChangedSignature(UMLClassBaseDiff classDiff, UMLOperation removedOperation, UMLOperation addedOperation) throws RefactoringMinerTimedOutException {
		UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(removedOperation, addedOperation, classDiff);
		if(!classDiff.getOperationBodyMapperList().contains(mapper)) {
			classDiff.addOperationBodyMapper(mapper);
			mapper.computeRefactoringsWithinBody();
			refactorings.addAll(mapper.getRefactoringsAfterPostProcessing());
			UMLOperationDiff operationSignatureDiff = mapper.getOperationSignatureDiff().get();
			if(operationSignatureDiff.isOperationRenamed()) {
				RenameOperationRefactoring refactoring = new RenameOperationRefactoring(removedOperation, addedOperation);
				refactorings.add(refactoring);
			}
			Set<Refactoring> signatureRefactorings = operationSignatureDiff.getRefactorings();
			refactorings.addAll(signatureRefactorings);
		}
	}

	private void inferMethodSignatureRelatedRefactorings(UMLClassBaseDiff classDiff, Set<Refactoring> refactorings, Map<Pair<UMLOperation, UMLOperation>, Set<MethodInvocationReplacement>> map) throws RefactoringMinerTimedOutException {
		Set<UMLOperation> removedOperationsToBeRemoved = new LinkedHashSet<UMLOperation>();
		Set<UMLOperation> addedOperationsToBeRemoved = new LinkedHashSet<UMLOperation>();
		//the differing calls of the mappings are the same for all the pairs of operations, until a new mapper is added
		Map<AbstractCodeMapping, UMLClassBaseDiff.DifferingCalls> differingCallsPerMapping = new IdentityHashMap<>();
		for(UMLOperation removedOperation : classDiff.getRemovedOperations()) {
			for(UMLOperation addedOperation : classDiff.getAddedAndExtractedOperations()) {
				if(allowInference(classDiff, removedOperation, addedOperation)) {
					List<UMLOperationBodyMapper> mappers = findMappersWithMatchingSignatures(removedOperation, addedOperation);
					if(!mappers.isEmpty() && (!classDiff.containsMapperForOperation1(removedOperation) || mappers.size() > 1)) {
						UMLOperationBodyMapper bodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, classDiff);
						if(!classDiff.getOperationBodyMapperList().contains(bodyMapper)) {
							classDiff.addOperationBodyMapper(bodyMapper);
							differingCallsPerMapping.clear();
							removedOperationsToBeRemoved.add(removedOperation);
							addedOperationsToBeRemoved.add(addedOperation);
							bodyMapper.computeRefactoringsWithinBody();
							refactorings.addAll(bodyMapper.getRefactoringsAfterPostProcessing());
							UMLOperationDiff operationSignatureDiff = bodyMapper.getOperationSignatureDiff().get();
							if(operationSignatureDiff.isOperationRenamed()) {
								RenameOperationRefactoring refactoring = new RenameOperationRefactoring(removedOperation, addedOperation);
								refactorings.add(refactoring);
							}
							Set<Refactoring> signatureRefactorings = operationSignatureDiff.getRefactorings();
							refactorings.addAll(signatureRefactorings);
							if(signatureRefactorings.isEmpty()) {
								inferRefactoringsFromMatchingMappers(mappers, operationSignatureDiff, refactorings);
							}
						}
					}
					else {
						Set<MethodInvocationReplacement> replacements = keepsName(classDiff, removedOperation, addedOperation) ? Collections.emptySet() :
								findMethodInvocationReplacementWithMatchingSignatures(removedOperation, addedOperation, differingCallsPerMapping);
						if(exactMatchingMethodInvocationReplacements(replacements, removedOperation, addedOperation)) {
							Set<Pair<UMLOperation, UMLOperation>> conflictingPairs = new LinkedHashSet<Pair<UMLOperation, UMLOperation>>();
							for(Pair<UMLOperation, UMLOperation> pair : map.keySet()) {
								if(pair.getLeft().equals(removedOperation) || pair.getRight().equals(addedOperation)) {
									conflictingPairs.add(pair);
								}
							}
							if(conflictingPairs.isEmpty()) {
								boolean conflictFound = false;
								for(UMLOperationBodyMapper bodyMapper : classDiff.getOperationBodyMapperList()) {
									if(bodyMapper.getContainer1().equals(removedOperation) || bodyMapper.getContainer2().equals(addedOperation)) {
										conflictFound = true;
										break;
									}
								}
								if(!conflictFound) {
									map.put(Pair.of(removedOperation, addedOperation), replacements);
								}
							}
							else {
								for(Pair<UMLOperation, UMLOperation> pair : conflictingPairs) {
									map.remove(pair);
								}
							}
						}
						if(removedOperation.getAnnotations().size() > 0 && addedOperation.getAnnotations().size() > 0 &&
								removedOperation.getAnnotations().size() == addedOperation.getAnnotations().size()) {
							AbstractExpression removedValue = null;
							for(UMLAnnotation annotation : removedOperation.getAnnotations()) {
								for(String key : annotation.getMemberValuePairs().keySet()) {
									if(key.equals("id")) {
										removedValue = annotation.getMemberValuePairs().get(key);
										break;
									}
								}
							}
							AbstractExpression addedValue = null;
							for(UMLAnnotation annotation : addedOperation.getAnnotations()) {
								for(String key : annotation.getMemberValuePairs().keySet()) {
									if(key.equals("id")) {
										addedValue = annotation.getMemberValuePairs().get(key);
										break;
									}
								}
							}
							if(removedValue != null && addedValue != null && removedValue.getString().equals(addedValue.getString())) {
								UMLOperationBodyMapper bodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, classDiff);
								classDiff.addOperationBodyMapper(bodyMapper);
								differingCallsPerMapping.clear();
								removedOperationsToBeRemoved.add(removedOperation);
								addedOperationsToBeRemoved.add(addedOperation);
								bodyMapper.computeRefactoringsWithinBody();
								refactorings.addAll(bodyMapper.getRefactoringsAfterPostProcessing());
								UMLOperationDiff operationSignatureDiff = bodyMapper.getOperationSignatureDiff().get();
								if(operationSignatureDiff.isOperationRenamed()) {
									RenameOperationRefactoring refactoring = new RenameOperationRefactoring(removedOperation, addedOperation);
									refactorings.add(refactoring);
								}
								Set<Refactoring> signatureRefactorings = operationSignatureDiff.getRefactorings();
								refactorings.addAll(signatureRefactorings);
							}
						}
					}
				}
			}
		}
		classDiff.getRemovedOperations().removeAll(removedOperationsToBeRemoved);
		classDiff.getAddedOperations().removeAll(addedOperationsToBeRemoved);
		for(Pair<UMLOperation, UMLOperation> pair : map.keySet()) {
			UMLOperation removedOperation = pair.getLeft();
			UMLOperation addedOperation = pair.getRight();
			if(classDiff.getOriginalClass().containsOperationWithTheSameSignature(removedOperation) &&
					classDiff.getNextClass().containsOperationWithTheSameSignature(addedOperation)) {
				UMLOperationBodyMapper bodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, classDiff);
				if(!classDiff.getOperationBodyMapperList().contains(bodyMapper) && !rewrittenBodyOfExtractedOperation(classDiff, bodyMapper)) {
					classDiff.addOperationBodyMapper(bodyMapper);
					bodyMapper.computeRefactoringsWithinBody();
					refactorings.addAll(bodyMapper.getRefactoringsAfterPostProcessing());
					UMLOperationDiff operationSignatureDiff = bodyMapper.getOperationSignatureDiff().get();
					if(operationSignatureDiff.isOperationRenamed()) {
						RenameOperationRefactoring refactoring = new RenameOperationRefactoring(removedOperation, addedOperation);
						refactorings.add(refactoring);
					}
					Set<Refactoring> signatureRefactorings = operationSignatureDiff.getRefactorings();
					refactorings.addAll(signatureRefactorings);
				}
			}
		}
		inferAttributeRenames(classDiff, refactorings);
	}

	//a removed and an added attribute of the class are renamed as a superclass, an implemented interface or a subclass of the class renamed an attribute
	//with the same name and type to the same name and type, like the operations with matching signatures, i.e., the property toggleLocked : Func<bool>
	//of SelectionTool, not used in its class, renamed to setLocked : Action<GameObject,bool> as in the interface ILocking it implements (EditorXR b5376c87)
	private void inferAttributeRenames(UMLClassBaseDiff classDiff, Set<Refactoring> refactorings) throws RefactoringMinerTimedOutException {
		List<RenameAttributeRefactoring> renames = new ArrayList<>();
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof RenameAttributeRefactoring rename && !rename.getClassNameBefore().equals(classDiff.getOriginalClassName()) &&
					relatedByInheritance(classDiff, rename.getClassNameBefore())) {
				renames.add(rename);
			}
		}
		if(renames.isEmpty()) {
			return;
		}
		for(UMLAttribute removedAttribute : new ArrayList<>(classDiff.getRemovedAttributes())) {
			//a property declared by a constructor parameter, whose change the constructor reports, i.e., override val referenceFromParent of the primary constructor
			//of NormalNode, split into refFromParentType and refFromParentName, with Remove Parameter and Add Parameter (leakcanary 50b3d175)
			if(declaredByConstructorParameter(classDiff.getOriginalClass(), removedAttribute.getName())) {
				continue;
			}
			UMLAttribute match = null;
			boolean ambiguous = false;
			for(UMLAttribute addedAttribute : classDiff.getAddedAttributes()) {
				for(RenameAttributeRefactoring rename : renames) {
					if(sameNameAndType(rename.getOriginalAttribute(), removedAttribute) && sameNameAndType(rename.getRenamedAttribute(), addedAttribute)) {
						if(match != null && !match.equals(addedAttribute)) {
							ambiguous = true;
						}
						match = addedAttribute;
					}
				}
			}
			if(match != null && !ambiguous && !otherwiseReplacedInClass(classDiff, removedAttribute.getName(), match.getName())) {
				refactorings.addAll(classDiff.renameAttributeDefinition(removedAttribute, match));
			}
		}
	}

	//the class replaces an access to the removed attribute in its own code with something else than the added attribute, i.e., Details.Point -> focusDetails.EndPoint
	//in focusDetails.Point = Details.Point; -> focusDetails.EndPoint = focusDetails.EndPoint; of PointerData, whose new property EndPoint is not the removed Details (com.realitytoolkit.core 095be323)
	private static boolean otherwiseReplacedInClass(UMLClassBaseDiff classDiff, String removedName, String addedName) {
		Pattern removed = Pattern.compile("\\b" + Pattern.quote(removedName) + "\\b");
		for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				for(Replacement replacement : mapping.getReplacements()) {
					if(removed.matcher(replacement.getBefore()).find() &&
							!removed.matcher(replacement.getBefore()).replaceAll(Matcher.quoteReplacement(addedName)).equals(replacement.getAfter())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//the class of the rename is a superclass or an implemented interface of the class, or the class is one of its own
	private boolean relatedByInheritance(UMLClassBaseDiff classDiff, String otherClassName) {
		String other = otherClassName.contains(".") ? otherClassName.substring(otherClassName.lastIndexOf('.') + 1) : otherClassName;
		if(supertypeNames(classDiff.getNextClass()).contains(other)) {
			return true;
		}
		UMLClassBaseDiff otherDiff = getUMLClassDiff(otherClassName);
		if(otherDiff != null) {
			String name = classDiff.getNextClass().getNonQualifiedName();
			return supertypeNames(otherDiff.getNextClass()).contains(name);
		}
		return false;
	}

	private static Set<String> supertypeNames(UMLAbstractClass umlClass) {
		Set<String> names = new LinkedHashSet<>();
		if(umlClass.getSuperclass() != null) {
			names.add(nonQualifiedTypeName(umlClass.getSuperclass()));
		}
		for(UMLType implementedInterface : umlClass.getImplementedInterfaces()) {
			names.add(nonQualifiedTypeName(implementedInterface));
		}
		return names;
	}

	private static String nonQualifiedTypeName(UMLType type) {
		String name = type.getClassType();
		return name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : name;
	}

	private static boolean declaredByConstructorParameter(UMLAbstractClass umlClass, String name) {
		if(umlClass instanceof UMLClass c && c.getPrimaryConstructor().isPresent() && c.getPrimaryConstructor().get().getParameterNameList().contains(name)) {
			return true;
		}
		for(UMLOperation operation : umlClass.getOperations()) {
			if(operation.isConstructor() && operation.getParameterNameList().contains(name)) {
				return true;
			}
		}
		return false;
	}

	private static boolean sameNameAndType(UMLAttribute attribute1, UMLAttribute attribute2) {
		return attribute1.getName().equals(attribute2.getName()) && attribute1.getType().equals(attribute2.getType());
	}

	//call sites alone are not enough evidence when the bodies share nothing and the added operation is already explained as extracted
	private static boolean rewrittenBodyOfExtractedOperation(UMLClassBaseDiff classDiff, UMLOperationBodyMapper bodyMapper) {
		return bodyMapper.mappingsWithoutBlocks() == 0 && !classDiff.getAddedOperations().contains(bodyMapper.getOperation2());
	}

	private boolean exactMatchingMethodInvocationReplacements(Set<MethodInvocationReplacement> replacements, UMLOperation removedOperation, UMLOperation addedOperation) {
		if(!replacements.isEmpty()) {
			int count = 0;
			for(MethodInvocationReplacement r : replacements) {
				AbstractCall invocationBefore = r.getInvokedOperationBefore();
				AbstractCall invocationAfter = r.getInvokedOperationAfter();
				if(invocationBefore.getName().equals(removedOperation.getName()) && invocationBefore.arguments().size() == removedOperation.getParametersWithoutReturnType().size() &&
						invocationAfter.getName().equals(addedOperation.getName()) && invocationAfter.arguments().size() == addedOperation.getParametersWithoutReturnType().size()) {
					count++;
				}
			}
			return count == replacements.size();
		}
		return false;
	}

	//both versions of the class declare one method with the name of the removed or the added method, so the call of one replaced with a call of the other is not a rename,
	//i.e., DropHeldObjects(rayOrigin, out positionOffset, out rotationOffset) -> DropHeldObjects(node), although a call to it is replaced with SuspendHoldingObjects(node) (EditorXR 32ebfdc9)
	private static boolean keepsName(UMLClassBaseDiff classDiff, UMLOperation removedOperation, UMLOperation addedOperation) {
		return !removedOperation.getName().equals(addedOperation.getName()) &&
				(declaredOnceInBothVersions(classDiff, removedOperation.getName()) || declaredOnceInBothVersions(classDiff, addedOperation.getName()));
	}

	//an extracted method can take the name of a renamed method,
	//i.e., getPathToJSBundleDir() -> getJSBundleDir() with the extracted getPathToJSBundleDir(target) (buck cfea606b)
	private static boolean declaredOnceInBothVersions(UMLClassBaseDiff classDiff, String name) {
		return classDiff.getOriginalClass().getOperations().stream().filter(operation -> operation.getName().equals(name)).count() == 1 &&
				classDiff.getNextClass().getOperations().stream().filter(operation -> operation.getName().equals(name)).count() == 1 &&
				classDiff.getNextClass().getOperations().stream().noneMatch(operation -> operation.getName().equals(name) && classDiff.extractedOperation(operation));
	}

	private boolean allowInference(UMLClassBaseDiff classDiff, UMLOperation removedOperation, UMLOperation addedOperation) {
		return removedOperation.isAbstract() == addedOperation.isAbstract();
	}

	private void inferRefactoringsFromMatchingMappers(List<UMLOperationBodyMapper> mappers, UMLOperationDiff operationSignatureDiff, Set<Refactoring> refactorings) {
		Set<Refactoring> refactoringsToBeAdded = new HashSet<Refactoring>();
		for(UMLOperationBodyMapper mapper : mappers) {
			for(Refactoring refactoring : refactorings) {
				if(refactoring instanceof RenameVariableRefactoring) {
					RenameVariableRefactoring rename = (RenameVariableRefactoring)refactoring;
					if(mapper.getContainer1().equals(rename.getOperationBefore()) && mapper.getContainer2().equals(rename.getOperationAfter())) {
						VariableDeclaration matchingRemovedParameter = null;
						for(VariableDeclaration parameter : operationSignatureDiff.getRemovedParameters()) {
							if(parameter.getVariableName().equals(rename.getOriginalVariable().getVariableName()) &&
									parameter.getVariableDeclaration().equalType(rename.getOriginalVariable())) {
								matchingRemovedParameter = parameter;
								break;
							}
						}
						VariableDeclaration matchingAddedParameter = null;
						for(VariableDeclaration parameter : operationSignatureDiff.getAddedParameters()) {
							if(parameter.getVariableName().equals(rename.getRenamedVariable().getVariableName()) &&
									parameter.getVariableDeclaration().equalType(rename.getRenamedVariable())) {
								matchingAddedParameter = parameter;
								break;
							}
						}
						if(matchingRemovedParameter != null && matchingAddedParameter != null) {
							RenameVariableRefactoring newRename = new RenameVariableRefactoring(matchingRemovedParameter.getVariableDeclaration(), matchingAddedParameter.getVariableDeclaration(),
									operationSignatureDiff.getRemovedOperation(), operationSignatureDiff.getAddedOperation(), new LinkedHashSet<AbstractCodeMapping>(), false);
							refactoringsToBeAdded.add(newRename);
						}
					}
				}
				else if(refactoring instanceof ChangeVariableTypeRefactoring) {
					ChangeVariableTypeRefactoring changeType = (ChangeVariableTypeRefactoring)refactoring;
					if(mapper.getContainer1().equals(changeType.getOperationBefore()) && mapper.getContainer2().equals(changeType.getOperationAfter())) {
						VariableDeclaration matchingRemovedParameter = null;
						for(VariableDeclaration parameter : operationSignatureDiff.getRemovedParameters()) {
							if(parameter.getVariableName().equals(changeType.getOriginalVariable().getVariableName()) &&
									parameter.getVariableDeclaration().equalType(changeType.getOriginalVariable())) {
								matchingRemovedParameter = parameter;
								break;
							}
						}
						VariableDeclaration matchingAddedParameter = null;
						for(VariableDeclaration parameter : operationSignatureDiff.getAddedParameters()) {
							if(parameter.getVariableName().equals(changeType.getChangedTypeVariable().getVariableName()) &&
									parameter.getVariableDeclaration().equalType(changeType.getChangedTypeVariable())) {
								matchingAddedParameter = parameter;
								break;
							}
						}
						if(matchingRemovedParameter != null && matchingAddedParameter != null) {
							ChangeVariableTypeRefactoring newChangeType = new ChangeVariableTypeRefactoring(matchingRemovedParameter.getVariableDeclaration(), matchingAddedParameter.getVariableDeclaration(),
									operationSignatureDiff.getRemovedOperation(), operationSignatureDiff.getAddedOperation(), new LinkedHashSet<AbstractCodeMapping>(), false);
							refactoringsToBeAdded.add(newChangeType);
						}
					}
				}
				else if(refactoring instanceof AddParameterRefactoring) {
					AddParameterRefactoring addParameter = (AddParameterRefactoring)refactoring;
					if(mapper.getContainer1().equals(addParameter.getOperationBefore()) && mapper.getContainer2().equals(addParameter.getOperationAfter())) {
						VariableDeclaration matchingAddedParameter = null;
						for(VariableDeclaration parameter : operationSignatureDiff.getAddedParameters()) {
							if(parameter.getVariableName().equals(addParameter.getParameter().getVariableName()) &&
									parameter.getType().equals(addParameter.getParameter().getType())) {
								matchingAddedParameter = parameter;
								break;
							}
						}
						if(matchingAddedParameter != null) {
							AddParameterRefactoring newAddParameter = new AddParameterRefactoring(matchingAddedParameter.getVariableDeclaration(),
									operationSignatureDiff.getRemovedOperation(), operationSignatureDiff.getAddedOperation());
							refactoringsToBeAdded.add(newAddParameter);
						}
					}
				}
				else if(refactoring instanceof RemoveParameterRefactoring) {
					RemoveParameterRefactoring removeParameter = (RemoveParameterRefactoring)refactoring;
					if(mapper.getContainer1().equals(removeParameter.getOperationBefore()) && mapper.getContainer2().equals(removeParameter.getOperationAfter())) {
						VariableDeclaration matchingRemovedParameter = null;
						for(VariableDeclaration parameter : operationSignatureDiff.getRemovedParameters()) {
							if(parameter.getVariableName().equals(removeParameter.getParameter().getVariableName()) &&
									parameter.getType().equals(removeParameter.getParameter().getType())) {
								matchingRemovedParameter = parameter;
								break;
							}
						}
						if(matchingRemovedParameter != null) {
							RemoveParameterRefactoring newRemovedParameter = new RemoveParameterRefactoring(matchingRemovedParameter.getVariableDeclaration(),
									operationSignatureDiff.getRemovedOperation(), operationSignatureDiff.getAddedOperation());
							refactoringsToBeAdded.add(newRemovedParameter);
						}
					}
				}
			}
		}
		refactorings.addAll(refactoringsToBeAdded);
	}

	//the mappings are collected for each moved operation, as more mappers are added, but the differing calls of a mapping do not change
	private final Map<AbstractCodeMapping, UMLClassBaseDiff.DifferingCalls> differingCallsPerMapping = new IdentityHashMap<>();

	private List<UMLClassBaseDiff.MappingWithDifferingCalls> mappingsWithDifferingCalls() {
		List<UMLClassBaseDiff.MappingWithDifferingCalls> mappingsWithDifferingCalls = new ArrayList<>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			classDiff.collectMappingsWithDifferingCalls(mappingsWithDifferingCalls, differingCallsPerMapping);
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			classDiff.collectMappingsWithDifferingCalls(mappingsWithDifferingCalls, differingCallsPerMapping);
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			classDiff.collectMappingsWithDifferingCalls(mappingsWithDifferingCalls, differingCallsPerMapping);
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			classDiff.collectMappingsWithDifferingCalls(mappingsWithDifferingCalls, differingCallsPerMapping);
		}
		return mappingsWithDifferingCalls;
	}

	private Set<MethodInvocationReplacement> findMethodInvocationReplacementWithMatchingSignatures(UMLOperation operation1, UMLOperation operation2,
			Map<AbstractCodeMapping, UMLClassBaseDiff.DifferingCalls> differingCallsPerMapping) {
		Set<MethodInvocationReplacement> replacements = new LinkedHashSet<>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			replacements.addAll(classDiff.findMethodInvocationReplacementWithMatchingSignatures(operation1, operation2, differingCallsPerMapping));
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			replacements.addAll(classDiff.findMethodInvocationReplacementWithMatchingSignatures(operation1, operation2, differingCallsPerMapping));
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			replacements.addAll(classDiff.findMethodInvocationReplacementWithMatchingSignatures(operation1, operation2, differingCallsPerMapping));
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			replacements.addAll(classDiff.findMethodInvocationReplacementWithMatchingSignatures(operation1, operation2, differingCallsPerMapping));
		}
		return replacements;
	}

	//the removed and added macro definitions with the names of an operation and its counterpart matched elsewhere in the model are changed definitions,
	//like the removed and added interface operations with the signatures of matched implementations,
	//i.e., #define alloc_thread_info_node(tsk, node) -> #define alloc_thread_stack_node(tsk, node) with alloc_thread_info_node renamed to alloc_thread_stack_node in fork.c
	private void inferPreprocessorDefinitionChanges(UMLClassBaseDiff classDiff) {
		if(classDiff.getPreprocessorStatementListDiff().isEmpty() || !classDiff.hasBothAddedAndRemovedPreprocessorStatements()) {
			return;
		}
		UMLPreprocessorStatementListDiff preprocessorDiff = classDiff.getPreprocessorStatementListDiff().get();
		Set<Pair<String, String>> renamedDefinitions = new LinkedHashSet<>();
		for(UMLPreprocessorStatement removedStatement : preprocessorDiff.getRemovedStatements()) {
			if(!removedStatement.isDefinition() || removedStatement.getName().isEmpty()) {
				continue;
			}
			for(UMLPreprocessorStatement addedStatement : preprocessorDiff.getAddedStatements()) {
				if(addedStatement.isDefinition() && addedStatement.getName().isPresent() && !addedStatement.getName().equals(removedStatement.getName()) &&
						mapperWithMatchingNamesExists(removedStatement.getName().get(), addedStatement.getName().get())) {
					renamedDefinitions.add(Pair.of(removedStatement.getName().get(), addedStatement.getName().get()));
				}
			}
		}
		for(Pair<String, String> renamedDefinition : renamedDefinitions) {
			preprocessorDiff.pairRenamedDefinitions(renamedDefinition.getLeft(), renamedDefinition.getRight());
		}
	}

	private boolean mapperWithMatchingNamesExists(String name1, String name2) {
		List<UMLClassBaseDiff> classDiffs = new ArrayList<>(commonClassDiffList);
		classDiffs.addAll(classMoveDiffList);
		classDiffs.addAll(innerClassMoveDiffList);
		classDiffs.addAll(classRenameDiffList);
		for(UMLClassBaseDiff classDiff : classDiffs) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				if(mapper.getOperation1() != null && mapper.getOperation2() != null && mapper.getOperation1().getName().equals(name1) && mapper.getOperation2().getName().equals(name2)) {
					return true;
				}
			}
		}
		return false;
	}

	private List<UMLOperationBodyMapper> findMappersWithMatchingSignatures(UMLOperation operation1, UMLOperation operation2) {
		List<UMLOperationBodyMapper> mappers = new ArrayList<UMLOperationBodyMapper>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			UMLOperationBodyMapper mapper = classDiff.findMapperWithMatchingSignatures(operation1, operation2);
			if(mapper != null) {
				mappers.add(mapper);
			}
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			UMLOperationBodyMapper mapper = classDiff.findMapperWithMatchingSignatures(operation1, operation2);
			if(mapper != null) {
				mappers.add(mapper);
			}
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			UMLOperationBodyMapper mapper = classDiff.findMapperWithMatchingSignatures(operation1, operation2);
			if(mapper != null) {
				mappers.add(mapper);
			}
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			UMLOperationBodyMapper mapper = classDiff.findMapperWithMatchingSignatures(operation1, operation2);
			if(mapper != null) {
				mappers.add(mapper);
			}
		}
		return mappers;
	}

	public List<UMLOperationBodyMapper> findMappersWithMatchingSignature2(UMLOperation operation2) {
		List<UMLOperationBodyMapper> mappers = new ArrayList<UMLOperationBodyMapper>();
		for(UMLClassDiff classDiff : commonClassDiffList) {
			UMLOperationBodyMapper mapper = classDiff.findMapperWithMatchingSignature2(operation2);
			if(mapper != null) {
				mappers.add(mapper);
			}
		}
		for(UMLClassMoveDiff classDiff : classMoveDiffList) {
			UMLOperationBodyMapper mapper = classDiff.findMapperWithMatchingSignature2(operation2);
			if(mapper != null) {
				mappers.add(mapper);
			}
		}
		for(UMLClassMoveDiff classDiff : innerClassMoveDiffList) {
			UMLOperationBodyMapper mapper = classDiff.findMapperWithMatchingSignature2(operation2);
			if(mapper != null) {
				mappers.add(mapper);
			}
		}
		for(UMLClassRenameDiff classDiff : classRenameDiffList) {
			UMLOperationBodyMapper mapper = classDiff.findMapperWithMatchingSignature2(operation2);
			if(mapper != null) {
				mappers.add(mapper);
			}
		}
		return mappers;
	}

	private void extractMergePatterns(UMLClassBaseDiff classDiff, Map<MergeVariableReplacement, Set<CandidateMergeVariableRefactoring>> mergeMap) {
		Constants LANG1 = classDiff.LANG1;
		Constants LANG2 = classDiff.LANG2;
		for(CandidateMergeVariableRefactoring candidate : classDiff.getCandidateAttributeMerges()) {
			Set<String> before = new LinkedHashSet<String>();
			for(String mergedVariable : candidate.getMergedVariables()) {
				before.add(PrefixSuffixUtils.normalize(mergedVariable, LANG1));
			}
			String after = PrefixSuffixUtils.normalize(candidate.getNewVariable(), LANG2);
			MergeVariableReplacement merge = new MergeVariableReplacement(before, after);
			if(mergeMap.containsKey(merge)) {
				mergeMap.get(merge).add(candidate);
			}
			else {
				Set<CandidateMergeVariableRefactoring> set = new LinkedHashSet<CandidateMergeVariableRefactoring>();
				set.add(candidate);
				mergeMap.put(merge, set);
			}
		}
	}

	private void extractRenamePatterns(UMLClassBaseDiff classDiff, Map<Replacement, Set<CandidateAttributeRefactoring>> map) {
		Constants LANG1 = classDiff.LANG1;
		Constants LANG2 = classDiff.LANG2;
		for(CandidateAttributeRefactoring candidate : classDiff.getCandidateAttributeRenames()) {
			String before = PrefixSuffixUtils.normalize(candidate.getOriginalVariableName(), LANG1);
			String after = PrefixSuffixUtils.normalize(candidate.getRenamedVariableName(), LANG2);
			if(before.contains(".") && after.contains(".")) {
				String prefix1 = before.substring(0, before.lastIndexOf(".") + 1);
				String prefix2 = after.substring(0, after.lastIndexOf(".") + 1);
				if(prefix1.equals(prefix2)) {
					before = before.substring(prefix1.length(), before.length());
					after = after.substring(prefix2.length(), after.length());
				}
			}
			Replacement renamePattern = new Replacement(before, after, ReplacementType.VARIABLE_NAME);
			if(map.containsKey(renamePattern)) {
				map.get(renamePattern).add(candidate);
			}
			else {
				Set<CandidateAttributeRefactoring> set = new LinkedHashSet<CandidateAttributeRefactoring>();
				set.add(candidate);
				map.put(renamePattern, set);
			}
		}
	}

	//the mapper of an operation extracted to an added class has no class diff
	private UMLAbstractClassDiff classDiffOfCaller(UMLOperationBodyMapper mapper) {
		return mapper.getClassDiff() != null ? mapper.getClassDiff() : getUMLClassDiff(mapper.getContainer1().getClassName());
	}

	//the removed operations called from the code extracted and moved to another class may be inlined to the extracted operation,
	//i.e., material.PbrMetallicRoughness = ExportPBRMetallicRoughness(materialObj); extracted from ExportMaterial() to FillProperties() as material.PbrMetallicRoughness = pbr; (cvr-sdk-unity f0a0c3a1)
	private void checkForOperationsInlinedToExtractedAndMovedOperations() throws RefactoringMinerTimedOutException {
		List<UMLOperationBodyMapper> extractedOperationMappers = new ArrayList<UMLOperationBodyMapper>();
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractOperationRefactoring extract && extract.getRefactoringType().equals(RefactoringType.EXTRACT_AND_MOVE_OPERATION)) {
				extractedOperationMappers.add(extract.getBodyMapper());
			}
		}
		if(extractedOperationMappers.isEmpty()) {
			return;
		}
		for(UMLOperation removedOperation : getRemovedAndInlinedOperationsInCommonClasses()) {
			List<UMLOperationBodyMapper> callers = new ArrayList<UMLOperationBodyMapper>();
			for(UMLOperationBodyMapper mapper : extractedOperationMappers) {
				if(classDiffOfCaller(mapper) != null && mapper.getContainer1().getAllOperationInvocations().stream().anyMatch(call -> call.matchesOperation(removedOperation, mapper.getContainer1(), mapper.getClassDiff(), this)) &&
						includesReplacementInvolvingRemovedMethod(mapper, removedOperation, mapper.getContainer1(), mapper.getClassDiff())) {
					callers.add(mapper);
				}
			}
			if(callers.size() > 0) {
				checkForMovedAndInlinedOperations(callers, new ArrayList<UMLOperation>(List.of(removedOperation)));
			}
		}
	}

	//the inlined operations may have code extracted to added operations called from the target, i.e., computeShallowSize branches extracted to readSize() of the record classes
	private void checkForExtractedOperationsWithinInlinedOperations() throws RefactoringMinerTimedOutException {
		List<InlineOperationRefactoring> inlineRefactorings = new ArrayList<InlineOperationRefactoring>();
		for(Refactoring r : refactorings) {
			if(r instanceof InlineOperationRefactoring inline) {
				inlineRefactorings.add(inline);
			}
		}
		if(inlineRefactorings.isEmpty()) {
			return;
		}
		List<UMLOperation> addedOperations = new ArrayList<UMLOperation>(getAddedAndExtractedOperationsInCommonClasses());
		addedOperations.addAll(getAddedOperationsInMovedAndRenamedClasses());
		addedOperations.addAll(getOperationsInAddedClasses());
		for(InlineOperationRefactoring inline : inlineRefactorings) {
			UMLOperationBodyMapper mapper = inline.getBodyMapper();
			UMLClassBaseDiff targetOperationClassDiff = getUMLClassDiff(inline.getTargetOperationAfterInline().getClassName());
			//the target operation calls dealTasks() in place of assignActiveStatefulTasks(), which is replaced and not extracted to dealTasks() (kafka 24ce9e6f)
			if(!keepsPartOfInlinedOperation(mapper, inline.getTargetOperationBeforeInline(), inline.getTargetOperationAfterInline(), targetOperationClassDiff, addedOperations)) {
				continue;
			}
			UMLClassBaseDiff inlinedOperationClassDiff = getUMLClassDiff(inline.getInlinedOperation().getClassName());
			List<UMLOperation> potentiallyMovedOperations = inlinedOperationClassDiff != null ? inlinedOperationClassDiff.getRemovedOperations() : Collections.emptyList();
			Set<Refactoring> refactoringsBefore = new LinkedHashSet<Refactoring>(refactorings);
			checkForExtractedOperationsWithinMovedMethod(mapper, potentiallyMovedOperations, addedOperations, targetOperationClassDiff);
			Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
			for(Refactoring r : refactorings) {
				if(!refactoringsBefore.contains(r) && r instanceof ExtractOperationRefactoring extract && (expressionOfNonMappedComposite(extract.getBodyMapper(), mapper) ||
						!containsPartOfInlinedOperation(extract, inline) || inlinedToExtractedOperation(extract))) {
					refactoringsToBeRemoved.add(extract);
					refactoringsToBeRemoved.addAll(extract.getBodyMapper().getRefactorings());
				}
			}
			refactoringsToBeRemoved.removeAll(refactoringsBefore);
			refactorings.removeAll(refactoringsToBeRemoved);
		}
	}

	//the extracted operation has a call, statement or Rust path of the inlined operation, which the target operation did not have before the inline,
	//i.e., astCache.clear() of cleanup() was also in runPipelineFromRepo(), from which runChunkedParseAndResolve() is extracted (GitNexus 7999b6ba)
	private static boolean containsPartOfInlinedOperation(ExtractOperationRefactoring extract, InlineOperationRefactoring inline) {
		VariableDeclarationContainer targetOperation = inline.getTargetOperationBeforeInline();
		List<AbstractCall> targetCalls = targetOperation.getAllOperationInvocations();
		Set<String> targetVariables = new HashSet<String>(targetOperation.getAllVariables());
		Set<String> targetStatements = new HashSet<String>();
		if(targetOperation.getBody() != null) {
			for(AbstractCodeFragment leaf : targetOperation.getBody().getCompositeStatement().getLeaves()) {
				targetStatements.add(leaf.getString());
			}
		}
		for(AbstractCodeMapping mapping : extract.getBodyMapper().getMappings()) {
			if(commonCalls(mapping, extract.getBodyMapper().getContainer1()).stream().anyMatch(call1 -> targetCalls.stream().noneMatch(call -> sameCall(call1, call) && call1.arguments().equals(call.arguments()))) ||
					(mapping instanceof LeafMapping && mapping.isExact() && !targetStatements.contains(mapping.getFragment1().getString()))) {
				return true;
			}
			for(LeafExpression variable1 : mapping.getFragment1().getVariables()) {
				if(variable1.getString().contains(Constants.RUST_PATH_SEPARATOR) && !targetVariables.contains(variable1.getString()) &&
						mapping.getFragment2().getVariables().stream().anyMatch(variable2 -> variable2.getString().equals(variable1.getString()))) {
					return true;
				}
			}
		}
		return false;
	}

	//the source operation is inlined to the extracted operation, i.e., appendToValueSet() is inlined to addEntryExceptToHashTable(), which is not extracted from it (guava 7cd44b35)
	private boolean inlinedToExtractedOperation(ExtractOperationRefactoring extract) {
		for(Refactoring r : refactorings) {
			if(r instanceof InlineOperationRefactoring inline && inline.getInlinedOperation().equals(extract.getSourceOperationBeforeExtraction()) &&
					inline.getTargetOperationAfterInline().equals(extract.getExtractedOperation())) {
				return true;
			}
		}
		return false;
	}

	//the expression of a composite left unmapped by the inlined operation alone is no evidence of extraction, i.e., if(matching_mode_ == KeyMatchingMode::kLoose) to return a.target().device() == b.target().device() && ...
	private static boolean expressionOfNonMappedComposite(UMLOperationBodyMapper extractedOperationMapper, UMLOperationBodyMapper inlinedOperationMapper) {
		if(extractedOperationMapper.getMappings().size() == 1) {
			AbstractCodeFragment fragment1 = extractedOperationMapper.getMappings().iterator().next().getFragment1();
			if(fragment1 instanceof AbstractExpression) {
				for(CompositeStatementObject composite1 : inlinedOperationMapper.getNonMappedInnerNodesT1()) {
					if(composite1.getExpressions().contains(fragment1)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//super.m(args) calls an operation of an ancestor of the caller's class, so it cannot call the operation of another class, i.e., super.registerAttributes(resourceRegistration)
	//in TransportResourceDefinition, which extends SimpleResourceDefinition, does not call registerAttributes(registry) of the removed SubsystemWriteAttributeHandler (infinispan 8f446b6d)
	private boolean superCallOutsideAncestors(AbstractCall invocation, UMLOperation removedOperation, VariableDeclarationContainer caller) {
		if(!invocation.isSuperCall() || invocation.getName().equals("super")) {
			return false;
		}
		UMLAbstractClass umlClass = findClassInParentModel(caller.getClassName());
		Set<UMLAbstractClass> visited = new HashSet<UMLAbstractClass>();
		while(umlClass instanceof UMLClass subclass && subclass.getSuperclass() != null && visited.add(subclass)) {
			String superclass = subclass.getSuperclass().getClassType();
			if(looksLikeSameType(superclass, removedOperation.getClassName())) {
				return false;
			}
			umlClass = findClassInParentModel(superclass);
		}
		return true;
	}

	//super(args) calls the constructor of the superclass of the caller's class, i.e., super(client, model, { checkRate }) in the constructor of MuteScheduler,
	//which extends Scheduler, calls constructor(client, model, { checkRate = 5 * 60 * 1000 } = {}) of Scheduler (yuudachi e00f37b6)
	private boolean superConstructorCall(AbstractCall invocation, UMLOperation removedOperation, VariableDeclarationContainer caller) {
		if(!invocation.getName().equals("super") || invocation.getExpression() != null || !removedOperation.isConstructor()) {
			return false;
		}
		UMLAbstractClass callerClass = findClassInParentModel(caller.getClassName());
		if(callerClass instanceof UMLClass umlClass && umlClass.getSuperclass() != null && looksLikeSameType(umlClass.getSuperclass().getClassType(), removedOperation.getClassName())) {
			//among overloaded constructors, the one with as many parameters as the arguments
			UMLClass removedClass = getRemovedClass(removedOperation.getClassName());
			int constructors = 0;
			if(removedClass != null) {
				for(UMLOperation operation : removedClass.getOperations()) {
					if(operation.isConstructor()) {
						constructors++;
					}
				}
			}
			return constructors <= 1 || invocation.arguments().size() == removedOperation.getParametersWithoutReturnType().size();
		}
		return false;
	}

	private void checkForMovedAndInlinedOperations(List<UMLOperationBodyMapper> mappers, List<UMLOperation> removedOperations) throws RefactoringMinerTimedOutException {
		//the inference is repeated for a class diff only when the refactorings or the mappers of the class diff changed since it was last made,
		//as it compares all the removed and added operations of the class diff, i.e., once instead of once per removed operation of document.d.ts Document (pf2e 4a785a63)
		Map<UMLClassBaseDiff, Pair<Integer, Integer>> inferredClassDiffs = new IdentityHashMap<UMLClassBaseDiff, Pair<Integer, Integer>>();
		//the changed calls of each mapper, computed once per mapper until the inference is made or a candidate mapper is built (they may change the mappers)
		Map<UMLOperationBodyMapper, ChangedCalls> changedCalls = new IdentityHashMap<>();
		for(Iterator<UMLOperation> removedOperationIterator = removedOperations.iterator(); removedOperationIterator.hasNext();) {
			UMLOperation removedOperation = removedOperationIterator.next();
			UMLClassBaseDiff removedOperationClassDiff = getUMLClassDiffOfRemovedOperation(removedOperation);
			if(removedOperationClassDiff != null) {
				if(alreadyMatchedRemovedOperation(removedOperation, removedOperationClassDiff)) {
					continue;
				}
				Pair<Integer, Integer> state = Pair.of(refactorings.size(), removedOperationClassDiff.getOperationBodyMapperList().size());
				if(!state.equals(inferredClassDiffs.get(removedOperationClassDiff))) {
					inferMethodSignatureRelatedRefactorings(removedOperationClassDiff, refactorings, new LinkedHashMap<Pair<UMLOperation, UMLOperation>, Set<MethodInvocationReplacement>>());
					changedCalls.clear();
					inferredClassDiffs.put(removedOperationClassDiff, Pair.of(refactorings.size(), removedOperationClassDiff.getOperationBodyMapperList().size()));
				}
				if(alreadyMatchedRemovedOperation(removedOperation, removedOperationClassDiff)) {
					continue;
				}
			}
			boolean localFunction = localFunction(removedOperation);
			for(UMLOperationBodyMapper mapper : mappers) {
				//a local function is visible only inside the function declaring it, so a call with its name in another file calls something else,
				//i.e., the prop setConnectionStringUrl(connectionStringUrl) of ConnectStringInput in connection-string-input.tsx, not the function setConnectionStringUrl declared inside useConnectForm in use-connect-form.ts (compass 199d4255)
				if(localFunction && !mapper.getContainer1().getLocationInfo().getFilePath().equals(removedOperation.getLocationInfo().getFilePath())) {
					continue;
				}
				if((mapper.nonMappedElementsT2() > 0 || includesReplacementInvolvingRemovedMethod(changedCalls.computeIfAbsent(mapper, ChangedCalls::new), removedOperation, mapper.getContainer1(), mapper.getClassDiff())) && !mapper.containsInlineOperationRefactoring(removedOperation)) {
					List<AbstractCall> operationInvocations = mapper.getContainer1().getAllOperationInvocations();
					List<AbstractCall> removedOperationInvocations = new ArrayList<AbstractCall>();
					for(AbstractCall invocation : operationInvocations) {
						if((invocation.matchesOperation(removedOperation, mapper.getContainer1(), mapper.getClassDiff(), this) && !superCallOutsideAncestors(invocation, removedOperation, mapper.getContainer1())) ||
								superConstructorCall(invocation, removedOperation, mapper.getContainer1())) {
							removedOperationInvocations.add(invocation);
						}
					}
					if(removedOperationInvocations.size() > 0) {
						for(AbstractCodeMapping mapping : mapper.getMappings()) {
							if(mapping.isExact() && mapping.getReplacementsInvolvingMethodInvocation().isEmpty()) {
								for(AbstractCall invocation : mapping.getFragment1().getMethodInvocations()) {
									for(ListIterator<AbstractCall> iterator = removedOperationInvocations.listIterator(); iterator.hasNext();) {
										AbstractCall matchingInvocation = iterator.next();
										if(invocation == matchingInvocation || invocation.actualString().equals(matchingInvocation.actualString())) {
											iterator.remove();
											break;
										}
									}
								}
							}
							else if(mapping.getReplacementsInvolvingMethodInvocation().size() > 0) {
								Set<Replacement> replacements = mapping.getReplacementsInvolvingMethodInvocation();
								for(Replacement r : replacements) {
									if(r instanceof MethodInvocationReplacement) {
										MethodInvocationReplacement m = (MethodInvocationReplacement)r;
										for(ListIterator<AbstractCall> iterator = removedOperationInvocations.listIterator(); iterator.hasNext();) {
											AbstractCall matchingInvocation = iterator.next();
											if(m.getInvokedOperationBefore() == matchingInvocation || m.getInvokedOperationBefore().actualString().equals(matchingInvocation.actualString())) {
												if(m.getInvokedOperationAfter().getName().equals(matchingInvocation.getName()) &&
														m.getInvokedOperationAfter().identicalExpression(matchingInvocation) &&
														(m.getInvokedOperationAfter().argumentIntersection(matchingInvocation).size() == Math.min(m.getInvokedOperationAfter().arguments().size(), matchingInvocation.arguments().size()) ||
																(m.getInvokedOperationAfter().argumentIntersection(matchingInvocation).size() > 0 && m.getInvokedOperationAfter().arguments().size() == matchingInvocation.arguments().size()))) {
													iterator.remove();
													break;
												}
											}
										}
									}
								}
							}
						}
					}
					List<AbstractCall> creations = mapper.getContainer1().getAllCreations();
					List<AbstractCall> removedCreations = new ArrayList<AbstractCall>();
					for(AbstractCall creation : creations) {
						if(removedOperation.getClassName().endsWith("." + creation.getName())) {
							removedCreations.add(creation);
						}
					}
					if(removedCreations.size() > 0) {
						for(AbstractCodeMapping mapping : mapper.getMappings()) {
							if(mapping.isExact() && mapping.getReplacementsInvolvingMethodInvocation().isEmpty()) {
								for(AbstractCall invocation : mapping.getFragment1().getCreations()) {
									for(ListIterator<AbstractCall> iterator = removedCreations.listIterator(); iterator.hasNext();) {
										AbstractCall matchingInvocation = iterator.next();
										if(invocation == matchingInvocation || invocation.actualString().equals(matchingInvocation.actualString())) {
											iterator.remove();
											break;
										}
									}
								}
							}
						}
					}
					Constants LANG1 = mapper.LANG1;
					Constants LANG2 = mapper.LANG2;
					if(removedOperationInvocations.size() > 0) {
						for(AbstractCall removedOperationInvocation : removedOperationInvocations) {
							if(!invocationMatchesWithAddedOperation(removedOperationInvocation, mapper.getContainer1(), mapper.getClassDiff(), mapper.getContainer2().getAllOperationInvocations()) &&
									!setterInBuildChain(removedOperation, removedOperationInvocation, mapper.getContainer1()) &&
									!refactoringListContainsAnotherMoveRefactoringWithTheSameRemovedOperation(removedOperation)) {
								Map<String, String> parameterToArgumentMap1 = removedOperationInvocation.parameterToArgumentMap(removedOperation);
								Map<String, String> parameterToArgumentMap2 = new LinkedHashMap<String, String>();
								//the arguments of the call are expressed with the parameters of the extracted operation, in which the removed operation is inlined,
								//i.e., materialObj is passed as parameter materialAsset to FillProperties() (cvr-sdk-unity f0a0c3a1)
								if(mapper.getParentMapper() != null && mapper.getParameterToArgumentMap2().isPresent()) {
									for(Map.Entry<String, String> entry : mapper.getParameterToArgumentMap2().get().entrySet()) {
										parameterToArgumentMap1.replaceAll((parameter, argument) -> argument.equals(entry.getValue()) ? entry.getKey() : argument);
									}
								}
								String expression = removedOperationInvocation.getExpression();
								if(expression != null && !removedOperation.getClassName().endsWith("." + expression)) {
									parameterToArgumentMap2.put(expression + ".", "");
									parameterToArgumentMap1.put(LANG1.THIS_DOT, "");
								}
								changedCalls.clear();
								UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, mapper, parameterToArgumentMap1, parameterToArgumentMap2, getUMLClassDiffOfRemovedOperation(removedOperation), removedOperationInvocation, false);
								if(moveAndInlineMatchCondition(operationBodyMapper, mapper)) {
									InlineOperationRefactoring inlineOperationRefactoring =	new InlineOperationRefactoring(operationBodyMapper, mapper.getContainer1(), removedOperationInvocations);
									//the removed operation was in another part of the partial class of the caller, i.e., Scaled() of partial class Cart in Cart.cs inlined to Discount() in Cart.Pricing.cs
									if(inAnotherPartOfPartialClass(mapper.getContainer1(), removedOperation, parentModel)) {
										inlineOperationRefactoring.setInlinedFromAnotherPart();
									}
									//each call has its own refactoring, which covers that call
									inlineOperationRefactoring.mapReturnedExpressionAtCallSites(List.of(removedOperationInvocation));
									Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
									boolean skip = false;
									for(Refactoring r : refactorings) {
										if(r instanceof InlineOperationRefactoring) {
											InlineOperationRefactoring inline = (InlineOperationRefactoring)r;
											//the calls of an operation inlined once are replaced with the same code, so they share the refactoring,
											//i.e., the seven calls of add_parsed_keybinding() in the branches of add_keybinding() (nushell 47ad8aad)
											if(inline.getRefactoringType().equals(inlineOperationRefactoring.getRefactoringType()) && inline.getInlinedOperation().equals(removedOperation) &&
													inline.getBodyMapper().getMappings().containsAll(operationBodyMapper.getMappings())) {
												inline.mapReturnedExpressionAtCallSites(List.of(removedOperationInvocation));
												skip = true;
											}
											if(inline.getBodyMapper().identicalMappings(operationBodyMapper)) {
												if(inlineOperationRefactoring.getRefactoringType().equals(RefactoringType.INLINE_OPERATION) &&
														inline.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION)) {
													refactoringsToBeRemoved.add(inline);
												}
												else if(inlineOperationRefactoring.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION) &&
														inline.getRefactoringType().equals(RefactoringType.INLINE_OPERATION)) {
													skip = true;
												}
											}
											if(inline.getInlinedOperation().getClassName().startsWith(inline.getTargetOperationBeforeInline().getClassName() + ".") &&
													!inlineOperationRefactoring.getInlinedOperation().getClassName().startsWith(inlineOperationRefactoring.getTargetOperationBeforeInline().getClassName() + ".")) {
												skip = true;
											}
										}
									}
									refactorings.removeAll(refactoringsToBeRemoved);
									if(!skip) {
										refactorings.add(inlineOperationRefactoring);
										//compute refactorings
										operationBodyMapper.getRefactorings();
										deleteRemovedOperation(removedOperation);
										mapper.addChildMapper(operationBodyMapper);
										MappingOptimizer optimizer = new MappingOptimizer(classDiffOfCaller(mapper));
										optimizer.optimizeDuplicateMappingsForInline(mapper, refactorings);
										refactorings.addAll(operationBodyMapper.getRefactoringsAfterPostProcessing());
										for(CandidateAttributeRefactoring candidate : operationBodyMapper.getCandidateAttributeRenames()) {
											String before = PrefixSuffixUtils.normalize(candidate.getOriginalVariableName(), LANG1);
											String after = PrefixSuffixUtils.normalize(candidate.getRenamedVariableName(), LANG2);
											if(before.contains(".") && after.contains(".")) {
												String prefix1 = before.substring(0, before.lastIndexOf(".") + 1);
												String prefix2 = after.substring(0, after.lastIndexOf(".") + 1);
												if(prefix1.equals(prefix2)) {
													before = before.substring(prefix1.length(), before.length());
													after = after.substring(prefix2.length(), after.length());
												}
											}
											Replacement renamePattern = new Replacement(before, after, ReplacementType.VARIABLE_NAME);
											if(renameMap.containsKey(renamePattern)) {
												renameMap.get(renamePattern).add(candidate);
											}
											else {
												Set<CandidateAttributeRefactoring> set = new LinkedHashSet<CandidateAttributeRefactoring>();
												set.add(candidate);
												renameMap.put(renamePattern, set);
											}
										}
									}
								}
								else {
									for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
										AbstractCodeFragment fragment2 = mapping.getFragment2();
										if(mapping instanceof LeafMapping && !mapper.getNonMappedLeavesT2().contains(fragment2) && fragment2 instanceof StatementObject) {
											mapper.getNonMappedLeavesT2().add((StatementObject) fragment2);
										}
										else if(mapping instanceof CompositeStatementObjectMapping && !mapper.getNonMappedInnerNodesT2().contains(fragment2) && fragment2 instanceof CompositeStatementObject) {
											mapper.getNonMappedInnerNodesT2().add((CompositeStatementObject) fragment2);
										}
									}
								}
							}
						}
					}
					else if(removedCreations.size() > 0 && !removedOperation.isConstructor()) {
						for(AbstractCall removedCreation : removedCreations) {
							if(!invocationMatchesWithAddedOperation(removedCreation, mapper.getContainer1(), mapper.getClassDiff(), mapper.getContainer2().getAllOperationInvocations()) &&
									!refactoringListContainsAnotherMoveRefactoringWithTheSameRemovedOperation(removedOperation)) {
								Map<String, String> parameterToArgumentMap1 = removedCreation.parameterToArgumentMap(removedOperation);
								Map<String, String> parameterToArgumentMap2 = new LinkedHashMap<String, String>();
								String expression = removedCreation.getExpression();
								if(expression != null && !removedOperation.getClassName().endsWith("." + expression)) {
									parameterToArgumentMap2.put(expression + ".", "");
									parameterToArgumentMap1.put(LANG1.THIS_DOT, "");
								}
								changedCalls.clear();
								UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, mapper, parameterToArgumentMap1, parameterToArgumentMap2, getUMLClassDiffOfRemovedOperation(removedOperation), removedCreation, false);
								if(moveAndInlineMatchCondition(operationBodyMapper, mapper)) {
									InlineOperationRefactoring inlineOperationRefactoring =	new InlineOperationRefactoring(operationBodyMapper, mapper.getContainer1(), removedOperationInvocations);
									//the removed operation was in another part of the partial class of the caller, i.e., Scaled() of partial class Cart in Cart.cs inlined to Discount() in Cart.Pricing.cs
									if(inAnotherPartOfPartialClass(mapper.getContainer1(), removedOperation, parentModel)) {
										inlineOperationRefactoring.setInlinedFromAnotherPart();
									}
									Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
									boolean skip = false;
									for(Refactoring r : refactorings) {
										if(r instanceof InlineOperationRefactoring) {
											InlineOperationRefactoring inline = (InlineOperationRefactoring)r;
											if(inline.getBodyMapper().identicalMappings(operationBodyMapper)) {
												if(inlineOperationRefactoring.getRefactoringType().equals(RefactoringType.INLINE_OPERATION) &&
														inline.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION)) {
													refactoringsToBeRemoved.add(inline);
												}
												else if(inlineOperationRefactoring.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION) &&
														inline.getRefactoringType().equals(RefactoringType.INLINE_OPERATION)) {
													skip = true;
												}
											}
											if(inline.getInlinedOperation().equals(inlineOperationRefactoring.getInlinedOperation()) &&
													inlineOperationRefactoring.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION) &&
													inline.getRefactoringType().equals(RefactoringType.INLINE_OPERATION) &&
													inline.getBodyMapper().getMappings().size() > inlineOperationRefactoring.getBodyMapper().getMappings().size()) {
												skip = true;
											}
											if(inline.getInlinedOperation().getClassName().startsWith(inline.getTargetOperationBeforeInline().getClassName() + ".") &&
													!inlineOperationRefactoring.getInlinedOperation().getClassName().startsWith(inlineOperationRefactoring.getTargetOperationBeforeInline().getClassName() + ".")) {
												skip = true;
											}
										}
									}
									refactorings.removeAll(refactoringsToBeRemoved);
									if(!skip) {
										refactorings.add(inlineOperationRefactoring);
										deleteRemovedOperation(removedOperation);
										mapper.addChildMapper(operationBodyMapper);
										MappingOptimizer optimizer = new MappingOptimizer(classDiffOfCaller(mapper));
										optimizer.optimizeDuplicateMappingsForInline(mapper, refactorings);
									}
								}
								else {
									for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
										AbstractCodeFragment fragment2 = mapping.getFragment2();
										if(mapping instanceof LeafMapping && !mapper.getNonMappedLeavesT2().contains(fragment2) && fragment2 instanceof StatementObject) {
											mapper.getNonMappedLeavesT2().add((StatementObject) fragment2);
										}
										else if(mapping instanceof CompositeStatementObjectMapping && !mapper.getNonMappedInnerNodesT2().contains(fragment2) && fragment2 instanceof CompositeStatementObject) {
											mapper.getNonMappedInnerNodesT2().add((CompositeStatementObject) fragment2);
										}
									}
								}
							}
						}
					}
				}
			}
		}
	}

	private boolean setterInBuildChain(UMLOperation removedOperation, AbstractCall removedOperationInvocation, VariableDeclarationContainer container1) {
		if(container1.getBody() != null && removedOperation.isSetter()) {
			for(AbstractCodeFragment leaf1 : container1.getBody().getCompositeStatement().getLeaves()) {
				if(leaf1.getLocationInfo().subsumes(removedOperationInvocation.getLocationInfo())) {
					AbstractCall invocation = leaf1.invocationCoveringEntireFragment();
					if(invocation == null) {
						invocation = leaf1.assignmentInvocationCoveringEntireStatement();
					}
					if(invocation != null && invocation.getName().equals("build")) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//a function declared inside another function of the parent model, i.e., function setConnectionStringUrl(connectionStringUrl) inside export function useConnectForm(...)
	private boolean localFunction(UMLOperation operation) {
		String filePath = operation.getLocationInfo().getFilePath();
		for(UMLClass umlClass : parentModel.getClassList()) {
			if(umlClass.getSourceFile().equals(filePath)) {
				for(UMLOperation enclosingOperation : umlClass.getOperations()) {
					if(enclosingOperation.getNestedOperations().contains(operation)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean alreadyMatchedRemovedOperation(UMLOperation removedOperation, UMLClassBaseDiff removedOperationClassDiff) {
		if(!removedOperationClassDiff.getRemovedOperations().contains(removedOperation)) {
			boolean inlineOperationFound = false;
			for(Refactoring r : removedOperationClassDiff.getRefactoringsBeforePostProcessing()) {
				if(r instanceof InlineOperationRefactoring) {
					InlineOperationRefactoring inline = (InlineOperationRefactoring)r;
					if(inline.getInlinedOperation().equals(removedOperation)) {
						inlineOperationFound = true;
						break;
					}
				}
			}
			if(!inlineOperationFound) {
				return true;
			}
		}
		return false;
	}

	//the replacements involving method invocations and the non-exact mappings of a mapper, which are the same for all the added or removed operations checked for the mapper
	private static class ChangedCalls {
		private final UMLOperationBodyMapper mapper;
		private Set<Replacement> replacements;
		private List<AbstractCodeMapping> nonExactMappings;
		//the existing methods, whose calls replaced non-mapped statements in their place
		private List<UMLOperation> calledInPlace;

		private ChangedCalls(UMLOperationBodyMapper mapper) {
			this.mapper = mapper;
		}

		private Set<Replacement> replacements() {
			if(replacements == null) {
				replacements = mapper.getReplacementsInvolvingMethodInvocation();
			}
			return replacements;
		}

		private List<AbstractCodeMapping> nonExactMappings() {
			if(nonExactMappings == null) {
				nonExactMappings = new ArrayList<AbstractCodeMapping>();
				for(AbstractCodeMapping mapping : mapper.getMappings()) {
					if(!mapping.isExact()) {
						nonExactMappings.add(mapping);
					}
				}
			}
			return nonExactMappings;
		}
	}

	private boolean includesReplacementInvolvingRemovedMethod(UMLOperationBodyMapper mapper, UMLOperation removedOperation, VariableDeclarationContainer caller, UMLAbstractClassDiff classDiff) {
		return includesReplacementInvolvingRemovedMethod(new ChangedCalls(mapper), removedOperation, caller, classDiff);
	}

	//like includesReplacementInvolvingAddedMethod, a non-exact mapping of a statement calling the removed method, which returns a single expression found in place of the call,
	//i.e., if(range.isStartMin()) -> if(range.start == Character.MIN_VALUE) in the inner class CharRange.CharacterIterator, where isStartMin() of CharRange returns
	//start == Character.MIN_VALUE (commons-lang 13e38e1f), and not return counter.count(cache.get(key)) -> return cache.get(key) for count(item) counting before return item
	//(neo4j a26b6120), nor if(!graph.isJavaString(record)) -> if(className != "java.lang.String") (leakcanary 9e84be45)
	private boolean includesReplacementInvolvingRemovedMethod(ChangedCalls changedCalls, UMLOperation removedOperation, VariableDeclarationContainer caller, UMLAbstractClassDiff classDiff) {
		if(includesReplacementInvolvingRemovedMethod(changedCalls.replacements(), removedOperation, caller, classDiff)) {
			return true;
		}
		StatementObject returnStatement = removedOperation.singleReturnStatement();
		if(returnStatement == null) {
			return false;
		}
		Constants LANG = changedCalls.mapper.LANG1;
		String statement = returnStatement.getString();
		if(!statement.endsWith(LANG.STATEMENT_TERMINATION)) {
			return false;
		}
		String returnedExpression = statement.substring(LANG.RETURN_SPACE.length(), statement.length() - LANG.STATEMENT_TERMINATION.length());
		for(AbstractCodeMapping mapping : changedCalls.nonExactMappings()) {
			for(AbstractCall call : mapping.getFragment1().getMethodInvocations()) {
				if(call.matchesOperation(removedOperation, caller, classDiff, this)) {
					String expressionAtCallSite = ExtractOperationRefactoring.expressionAtCallSite(returnedExpression, returnStatement, removedOperation, call, LANG);
					if(expressionAtCallSite != null && !mapping.getFragment2().findExpression(expressionAtCallSite).isEmpty()) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean includesReplacementInvolvingRemovedMethod(Set<Replacement> replacements, UMLOperation removedOperation, VariableDeclarationContainer caller, UMLAbstractClassDiff classDiff) {
		for(Replacement replacement : replacements) {
			if(replacement instanceof MethodInvocationWithClassInstanceCreationReplacement) {
				MethodInvocationWithClassInstanceCreationReplacement r = (MethodInvocationWithClassInstanceCreationReplacement)replacement;
				if(r.getInvokedOperationBefore().matchesOperation(removedOperation, caller, classDiff, this)) {
					return true;
				}
			}
			else if(replacement instanceof MethodInvocationReplacement) {
				MethodInvocationReplacement r = (MethodInvocationReplacement)replacement;
				if(r.getInvokedOperationBefore().matchesOperation(removedOperation, caller, classDiff, this)) {
					return true;
				}
				String[] tokens1 = LeafType.splitCamelCase(r.getInvokedOperationBefore().getName());
				String[] tokens2 = LeafType.splitCamelCase(removedOperation.getNonQualifiedClassName());
				int commonTokens = 0;
				for(String token1 : tokens1) {
					for(String token2 : tokens2) {
						if(token1.equals(token2)) {
							commonTokens++;
						}
					}
				}
				if(commonTokens > 0 && commonTokens >= Math.min(tokens1.length, tokens2.length)-1) {
					return true;
				}
			}
			else if(replacement instanceof VariableReplacementWithMethodInvocation) {
				VariableReplacementWithMethodInvocation r = (VariableReplacementWithMethodInvocation)replacement;
				if(r.getDirection().equals(Direction.INVOCATION_TO_VARIABLE) && r.getInvokedOperation().matchesOperation(removedOperation, caller, classDiff, this)) {
					return true;
				}
			}
			else if(replacement instanceof IntersectionReplacement) {
				if(replacement.getBefore().contains(removedOperation.getName() + "(")) {
					return true;
				}
			}
			else if(replacement.getBefore().equals(removedOperation.getNonQualifiedClassName())) {
				return true;
			}
		}
		return false;
	}

	//the non-mapped statements of the inlined operation that moved to an added operation called from the inlined code,
	//i.e., the branch is A -> when (x) {...} is inlined as is A -> a.readSize(), where the added A.readSize() contains when (x) {...}
	private int nonMappedElementsT1MovedToCalledOperations(UMLOperationBodyMapper operationBodyMapper) {
		List<AbstractCall> calls = new ArrayList<AbstractCall>();
		List<AbstractCodeFragment> fragments2 = new ArrayList<AbstractCodeFragment>(operationBodyMapper.getNonMappedLeavesT2());
		fragments2.addAll(operationBodyMapper.getNonMappedInnerNodesT2());
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			fragments2.add(mapping.getFragment2());
		}
		for(AbstractCodeFragment fragment2 : fragments2) {
			calls.addAll(fragment2.getMethodInvocations());
		}
		if(calls.isEmpty())
			return 0;
		Set<String> calledStatements = new HashSet<String>();
		for(UMLOperation addedOperation : getAddedOperationsInCommonClasses()) {
			if(addedOperation.getBody() != null && calls.stream().anyMatch(call -> call.matchesOperation(addedOperation, operationBodyMapper.getContainer2(), operationBodyMapper.getClassDiff(), this))) {
				CompositeStatementObject body = addedOperation.getBody().getCompositeStatement();
				for(AbstractCodeFragment leaf : body.getLeaves()) {
					calledStatements.add(leaf.getString());
				}
				for(CompositeStatementObject innerNode : body.getInnerNodes()) {
					calledStatements.add(innerNode.getString());
				}
			}
		}
		if(calledStatements.isEmpty())
			return 0;
		Set<AbstractCodeFragment> moved = new HashSet<AbstractCodeFragment>();
		for(AbstractCodeFragment leaf1 : operationBodyMapper.getNonMappedLeavesT1()) {
			if(calledStatements.contains(leaf1.getString())) {
				moved.add(leaf1);
			}
		}
		//nested composites first, so that a composite whose statements all moved is also moved
		List<CompositeStatementObject> innerNodes1 = new ArrayList<CompositeStatementObject>(operationBodyMapper.getNonMappedInnerNodesT1());
		innerNodes1.sort(Comparator.comparingInt(CompositeStatementObject::getDepth).reversed());
		for(CompositeStatementObject innerNode1 : innerNodes1) {
			//a block has no content of its own, so it moved only when its statements moved
			boolean block = innerNode1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK);
			if((!block && calledStatements.contains(innerNode1.getString())) ||
					(!innerNode1.getChildren().isEmpty() && moved.containsAll(innerNode1.getChildren()))) {
				moved.add(innerNode1);
			}
		}
		return moved.size();
	}

	//the returned value replaces the call of the inlined operation, so the return of an operation with a non-boolean return type cannot become a condition,
	//i.e., return (name != null) ? SERVICE_NAME.append(name) : SERVICE_NAME; of getServiceName(name) : ServiceName
	//-> the condition (defaultStack != null) && !defaultStack.equals(ProtocolStackServiceNameFactory.DEFAULT_STACK) (infinispan 8f446b6d)
	private static boolean nonBooleanReturnMappedToCondition(AbstractCodeMapping mapping, VariableDeclarationContainer inlinedOperation, Constants LANG1) {
		if(!(inlinedOperation instanceof UMLOperation operation) || operation.getReturnParameter() == null || operation.getReturnParameter().getType() == null) {
			return false;
		}
		if(!mapping.getFragment1().getString().startsWith(LANG1.RETURN_SPACE)) {
			return false;
		}
		CodeElementType type = mapping.getFragment2().getLocationInfo().getCodeElementType();
		if(!type.equals(CodeElementType.IF_STATEMENT_CONDITION) && !type.equals(CodeElementType.WHILE_STATEMENT_CONDITION) && !type.equals(CodeElementType.DO_STATEMENT_CONDITION) &&
				!type.equals(CodeElementType.FOR_STATEMENT_CONDITION) && !type.equals(CodeElementType.TERNARY_OPERATOR_CONDITION)) {
			return false;
		}
		//the types that may hold a boolean value
		String returnType = operation.getReturnParameter().getType().getClassType();
		return !Set.of("boolean", "Boolean", "bool", "Object", "any", "unknown", "Inferred").contains(returnType);
	}

	private boolean moveAndInlineMatchCondition(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper) throws RefactoringMinerTimedOutException {
		List<AbstractCodeMapping> mappingList = new ArrayList<AbstractCodeMapping>(operationBodyMapper.getMappings());
		boolean inlinedIntoCallingComposite = false;
		if((operationBodyMapper.getContainer1().isGetter() || operationBodyMapper.getContainer1().isDelegate() != null) && mappingList.size() == 1) {
			AbstractCall invocation = operationBodyMapper.getOperationInvocation();
			List<AbstractCodeMapping> parentMappingList = new ArrayList<AbstractCodeMapping>(parentMapper.getMappings());
			for(AbstractCodeMapping mapping : parentMappingList) {
				if(mapping.getFragment2().equals(mappingList.get(0).getFragment2())) {
					return false;
				}
				//like extractAndMoveMatchCondition, the expression of a composite statement is inlined only if the composite statement called the inlined method in its place
				//and the inlined method computes more than a returned variable, i.e., if(range.isStartMin()) -> if(range.start == Character.MIN_VALUE) in the inner class
				//CharRange.CharacterIterator (commons-lang 13e38e1f), and not if the expression was already in place
				if(mapping instanceof CompositeStatementObjectMapping) {
					CompositeStatementObjectMapping compositeMapping = (CompositeStatementObjectMapping)mapping;
					CompositeStatementObject fragment2 = (CompositeStatementObject)compositeMapping.getFragment2();
					for(AbstractExpression expression : fragment2.getExpressions()) {
						if(expression.equals(mappingList.get(0).getFragment2())) {
							if(invocation == null || !compositeMapping.getFragment1().getMethodInvocations().contains(invocation) || returnsVariable(mappingList.get(0).getFragment1(), operationBodyMapper.LANG1) ||
									compositeMapping.getFragment1().getString().contains(expression.getString())) {
								return false;
							}
							inlinedIntoCallingComposite = true;
						}
					}
				}
			}
			if(mappingList.get(0).containsReplacement(ReplacementType.ARGUMENT_REPLACED_WITH_RETURN_EXPRESSION)) {
				return false;
			}
		}
		int delegateStatements = 0;
		for(AbstractCodeFragment statement : operationBodyMapper.getNonMappedLeavesT1()) {
			AbstractCall invocation = statement.invocationCoveringEntireFragment();
			if(invocation != null && invocation.matchesOperation(operationBodyMapper.getContainer1(), parentMapper.getContainer1(), parentMapper.getClassDiff(), this)) {
				delegateStatements++;
			}
		}
		int mappings = operationBodyMapper.mappingsWithoutBlocks();
		int nonMappedElementsT1 = operationBodyMapper.nonMappedElementsT1()+operationBodyMapper.nonMappedLambdaElementsT1()-delegateStatements;
		for(AbstractCodeMapping mapping : mappingList) {
			if(mapping.getFragment1() instanceof AbstractExpression) {
				if(mapping.getFragment1().getVariables().size() == 1 && mapping.getFragment1().getString().equals(mapping.getFragment1().getVariables().get(0).getString())) {
					mappings--;
				}
			}
			else if(mapping.getFragment2() instanceof AbstractExpression) {
				if(mapping.getFragment2().getVariables().size() == 1 && mapping.getFragment2().getString().equals(mapping.getFragment2().getVariables().get(0).getString())) {
					mappings--;
				}
			}
			if(mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) ||
					mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.FINALLY_BLOCK)) {
				CompositeStatementObjectMapping compositeMapping = (CompositeStatementObjectMapping)mapping;
				int nestedMappings = operationBodyMapper.mappingsNestedUnderCompositeExcludingBlocks(compositeMapping);
				if(nestedMappings == 0) {
					mappings--;
				}
			}
			if(mapping.getFragment1() instanceof StatementObject && mapping.getFragment2() instanceof AbstractExpression &&
					(mapping.getFragment2().getString().endsWith("++") || (mapping.getFragment2().getString().contains(" == ") && !inlinedIntoCallingComposite))) {
				mappings--;
			}
			else if(mapping.getFragment1() instanceof StatementObject && mapping.getFragment2() instanceof StatementObject &&
					mapping.getFragment1().getArrayAccesses().size() != mapping.getFragment2().getArrayAccesses().size()) {
				mappings--;
			}
			else if(nonBooleanReturnMappedToCondition(mapping, operationBodyMapper.getContainer1(), operationBodyMapper.LANG1)) {
				mappings--;
			}
		}
		for(AbstractCodeFragment fragment1 : operationBodyMapper.getNonMappedLeavesT1()) {
			List<VariableDeclaration> variableDeclarations = fragment1.getVariableDeclarations();
			if(variableDeclarations.size() > 0) {
				for(VariableDeclaration variableDeclaration : variableDeclarations) {
					for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
						if(!(mapping.getFragment2() instanceof AbstractExpression)) {
							boolean matchingReplacementFound = false;
							for(Replacement r : mapping.getReplacements()) {
								if(r.getBefore().equals(variableDeclaration.getVariableName())) {
									matchingReplacementFound = true;
								}
							}
							for(TernaryOperatorExpression exp : mapping.getFragment1().getTernaryOperatorExpressions()) {
								if(exp.getThenExpression().getString().equals(variableDeclaration.getVariableName()) ||
										exp.getElseExpression().getString().equals(variableDeclaration.getVariableName())) {
									matchingReplacementFound = true;
								}
							}
							if(matchingReplacementFound) {
								nonMappedElementsT1--;
								break;
							}
						}
					}
	 			}
			}
		}
		nonMappedElementsT1 -= nonMappedElementsT1MovedToCalledOperations(operationBodyMapper);
		List<AbstractCodeMapping> exactMatchList = operationBodyMapper.getExactMatches();
		List<AbstractCodeMapping> exactMatchListWithoutMatchesInNestedContainers = operationBodyMapper.getExactMatchesWithoutMatchesInNestedContainers();
		int exactMatches = exactMatchList.size();
		int exactMatchesWithoutMatchesInNestedContainers = exactMatchListWithoutMatchesInNestedContainers.size();
		return mappings > 0 && (mappings > nonMappedElementsT1 ||
				(exactMatchesWithoutMatchesInNestedContainers == 1 && !exactMatchListWithoutMatchesInNestedContainers.get(0).getFragment1().throwsNewException() && nonMappedElementsT1-exactMatchesWithoutMatchesInNestedContainers < 10) ||
				(exactMatches > 1 && nonMappedElementsT1-exactMatches < 20) ||
				(mappings > operationBodyMapper.nonMappedElementsT2() && isPartOfInlinedOperationExtracted(operationBodyMapper, parentMapper)) ||
				isPartOfInlinedOperationExtractedToCalledOperations(operationBodyMapper, parentMapper));
	}

	//the target operation is itself extracted, and the statements of the inlined operation without a mapping are extracted to operations called from the target operation,
	//i.e., var mainTex = material.GetTexture("_MainTex"); of ExportPBRMetallicRoughness() in TryGetAlbedoMap() called from FillProperties() (cvr-sdk-unity f0a0c3a1)
	private boolean isPartOfInlinedOperationExtracted(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper) throws RefactoringMinerTimedOutException {
		if(parentMapper.getParentMapper() != null && operationBodyMapper.getContainer1() instanceof UMLOperation inlinedOperation && operationBodyMapper.getContainer2() instanceof UMLOperation targetOperation) {
			return isPartOfMethodExtracted(inlinedOperation, targetOperation, allAddedOperations(), parentMapper.getClassDiff());
		}
		return false;
	}

	//most of the calls of the inlined operation that are not in the target operation are in added operations of any class called from the target operation,
	//i.e., add_parsed_keybinding() is inlined to its caller add_keybinding(), and its statements reading the key are extracted to key_code() of ParsedKeybinding,
	//which add_keybinding() calls (nushell 47ad8aad)
	private boolean isPartOfInlinedOperationExtractedToCalledOperations(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper) throws RefactoringMinerTimedOutException {
		if(operationBodyMapper.getContainer1() instanceof UMLOperation inlinedOperation && operationBodyMapper.getContainer2() instanceof UMLOperation targetOperation) {
			List<UMLOperation> addedOperations = allAddedOperations();
			return callsExtractedToCalledOperations(inlinedOperation, targetOperation, addedOperations, parentMapper.getClassDiff()) &&
					keepsPartOfInlinedOperation(operationBodyMapper, parentMapper.getContainer1(), targetOperation, parentMapper.getClassDiff(), addedOperations);
		}
		return false;
	}

	//a part of the inlined operation is in the target operation itself, i.e., candidate.assignInElseBlock = true; of markFinalVariableCandidateAsAssignedInElseBlock()
	//in visitToken() (checkstyle bf69cf16). When it is also in an operation called from the target operation, the inlined operation was replaced by the called operation,
	//i.e., addCheckboxController() is renamed to makeTriStateCheckBox(), and both call synchronize() (rstudio 9a581e07)
	private boolean keepsPartOfInlinedOperation(UMLOperationBodyMapper operationBodyMapper, VariableDeclarationContainer targetOperationBeforeInline,
			VariableDeclarationContainer targetOperation, UMLAbstractClassDiff classDiff, List<UMLOperation> addedOperations) {
		List<VariableDeclarationContainer> excludedOperations = new ArrayList<VariableDeclarationContainer>();
		excludedOperations.add(targetOperationBeforeInline);
		List<AbstractCall> callsToAddedOperations = new ArrayList<AbstractCall>();
		for(UMLOperation addedOperation : addedOperations) {
			if(!addedOperation.equals(targetOperation) && addedOperation.getBody() != null) {
				List<AbstractCall> calls = targetOperation.getAllOperationInvocations().stream()
						.filter(call -> call.matchesOperation(addedOperation, targetOperation, classDiff, this)).toList();
				if(!calls.isEmpty()) {
					excludedOperations.add(addedOperation);
					callsToAddedOperations.addAll(calls);
				}
			}
		}
		Set<String> excludedNames = new HashSet<String>(operationBodyMapper.getContainer1().getParameterNameList());
		for(VariableDeclarationContainer excludedOperation : excludedOperations) {
			for(String variable : excludedOperation.getAllVariables()) {
				excludedNames.add(memberName(variable));
			}
		}
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			//the mapping can be with a statement of an operation called from the target operation, i.e., addSubmoduleBare() is inlined to renameProjects(), which call() calls (jgit 6658f367)
			if(targetOperation.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
				if(commonCalls(mapping, operationBodyMapper.getContainer1()).stream().anyMatch(call1 -> excludedOperations.stream().noneMatch(operation -> operation.getAllOperationInvocations().stream().anyMatch(call -> sameCall(call1, call))))) {
					return true;
				}
				//the arguments of the called operation are not a part of the inlined operation,
				//i.e., process -> process.statefulActiveTasks of dealTasks(processesById, period, 0, statefulTasks, process -> process.statefulActiveTasks) (kafka 24ce9e6f)
				if(callsToAddedOperations.stream().anyMatch(call -> mapping.getFragment2().getMethodInvocations().contains(call) ||
						call.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo()))) {
					continue;
				}
				Set<String> commonNames = variableNames(mapping.getFragment1());
				commonNames.retainAll(variableNames(mapping.getFragment2()));
				commonNames.removeAll(excludedNames);
				if(!commonNames.isEmpty()) {
					return true;
				}
			}
		}
		return false;
	}

	//the calls of the first fragment, for which the second fragment has a call with the same name, and the same expression or arguments
	private static List<AbstractCall> commonCalls(AbstractCodeMapping mapping, VariableDeclarationContainer operation1) {
		List<AbstractCall> commonCalls = new ArrayList<AbstractCall>();
		Set<String> variables = new HashSet<String>();
		for(LeafExpression variable : mapping.getFragment1().getVariables()) {
			variables.add(variable.getString());
		}
		for(AbstractCall call1 : mapping.getFragment1().getMethodInvocations()) {
			//a call without arguments on a type creates a default object, i.e., HashMap::new() in let mut threads = HashMap::new(); and let mut user_names = HashMap::new(); (nushell b6671f5c)
			boolean defaultObject = call1.arguments().isEmpty() && call1.getExpression() != null && !call1.getExpression().contains("(") && !variables.contains(call1.getExpression());
			if(!defaultObject && mapping.getFragment2().getMethodInvocations().stream().anyMatch(call2 -> sameCall(call1, call2) || calledInClassOfParameter(call1, call2, operation1))) {
				commonCalls.add(call1);
			}
		}
		return commonCalls;
	}

	private static boolean sameCall(AbstractCall call1, AbstractCall call2) {
		return call1.getName().equals(call2.getName()) &&
				(Objects.equals(call1.getExpression(), call2.getExpression()) || (!call1.arguments().isEmpty() && call1.arguments().equals(call2.arguments())));
	}

	//the code moved to the class of a parameter calls its methods without the parameter, i.e., graphObject.readRecord() in computeShallowSize(graphObject) -> readRecord() in readSize() (leakcanary 41c69a5d)
	private static boolean calledInClassOfParameter(AbstractCall call1, AbstractCall call2, VariableDeclarationContainer operation1) {
		return call1.getName().equals(call2.getName()) && call2.getExpression() == null && operation1.getParameterNameList().contains(call1.getExpression()) && call1.arguments().equals(call2.arguments());
	}

	private static Set<String> variableNames(AbstractCodeFragment fragment) {
		Set<String> names = new HashSet<String>();
		for(LeafExpression variable : fragment.getVariables()) {
			names.add(memberName(variable.getString()));
		}
		for(VariableDeclaration declaration : fragment.getVariableDeclarations()) {
			names.add(declaration.getVariableName());
		}
		return names;
	}

	private static String memberName(String variable) {
		return variable.substring(variable.lastIndexOf(".") + 1);
	}

	private List<UMLOperation> allAddedOperations() throws RefactoringMinerTimedOutException {
		List<UMLOperation> addedOperations = new ArrayList<UMLOperation>(getAddedAndExtractedOperationsInCommonClasses());
		addedOperations.addAll(getAddedOperationsInMovedAndRenamedClasses());
		addedOperations.addAll(getOperationsInAddedClasses());
		return addedOperations;
	}

	private boolean invocationMatchesWithAddedOperation(AbstractCall removedOperationInvocation, VariableDeclarationContainer callerOperation, UMLAbstractClassDiff classDiff, List<AbstractCall> operationInvocationsInNewMethod) {
		if(operationInvocationsInNewMethod.contains(removedOperationInvocation)) {
			for(UMLOperation addedOperation : getAddedOperationsInCommonClasses()) {
				if(removedOperationInvocation.matchesOperation(addedOperation, callerOperation, classDiff, this)) {
					return true;
				}
			}
		}
		for(Refactoring r : refactorings) {
			if(r instanceof RenameOperationRefactoring) {
				RenameOperationRefactoring rename = (RenameOperationRefactoring)r;
				if(removedOperationInvocation.getName().equals(rename.getOperationBefore().getName())) {
					for(AbstractCall invocation : operationInvocationsInNewMethod) {
						if(invocation.getName().equals(rename.getOperationAfter().getName())) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private boolean getterOrSetterCorrespondingToRenamedAttribute(UMLOperation addedOperation) {
		UMLClassBaseDiff classDiff = getUMLClassDiff(addedOperation.getClassName());
		if(classDiff != null) {
			if(classDiff.matchesCandidateAttributeRename(addedOperation)) {
				return true;
			}
		}
		return false;
	}

	private boolean includesReplacementInvolvingAddedMethod(UMLOperationBodyMapper mapper, UMLOperation addedOperation, VariableDeclarationContainer caller, UMLAbstractClassDiff classDiff) {
		return includesReplacementInvolvingAddedMethod(new ChangedCalls(mapper), addedOperation, caller, classDiff);
	}

	private boolean includesReplacementInvolvingAddedMethod(ChangedCalls changedCalls, UMLOperation addedOperation, VariableDeclarationContainer caller, UMLAbstractClassDiff classDiff) {
		for(Replacement replacement : changedCalls.replacements()) {
			if(replacement instanceof ClassInstanceCreationWithMethodInvocationReplacement) {
				ClassInstanceCreationWithMethodInvocationReplacement r = (ClassInstanceCreationWithMethodInvocationReplacement)replacement;
				if(r.getInvokedOperationAfter().matchesOperation(addedOperation, caller, classDiff, this)) {
					return true;
				}
			}
			else if(replacement instanceof MethodInvocationReplacement) {
				MethodInvocationReplacement r = (MethodInvocationReplacement)replacement;
				if(r.getInvokedOperationAfter().matchesOperation(addedOperation, caller, classDiff, this)) {
					return true;
				}
				String[] tokens1 = LeafType.splitCamelCase(r.getInvokedOperationAfter().getName());
				String[] tokens2 = LeafType.splitCamelCase(addedOperation.getNonQualifiedClassName());
				int commonTokens = 0;
				for(String token1 : tokens1) {
					for(String token2 : tokens2) {
						if(token1.equals(token2)) {
							commonTokens++;
						}
					}
				}
				if(commonTokens > 0 && commonTokens >= Math.min(tokens1.length, tokens2.length)-1) {
					return true;
				}
			}
			else if(replacement instanceof VariableReplacementWithMethodInvocation) {
				VariableReplacementWithMethodInvocation r = (VariableReplacementWithMethodInvocation)replacement;
				if(r.getDirection().equals(Direction.VARIABLE_TO_INVOCATION) && r.getInvokedOperation().matchesOperation(addedOperation, caller, classDiff, this)) {
					return true;
				}
			}
			else if(replacement instanceof IntersectionReplacement) {
				if(replacement.getAfter().contains(addedOperation.getName() + "(")) {
					return true;
				}
			}
			else if(replacement.getAfter().equals(addedOperation.getNonQualifiedClassName()) ||
					replacement.getAfter().startsWith(addedOperation.getNonQualifiedClassName() + ".")) {
				return true;
			}
		}
		for(AbstractCodeMapping mapping : changedCalls.nonExactMappings()) {
			for(AbstractCall call : mapping.getFragment2().getMethodInvocations()) {
				if(call.matchesOperation(addedOperation, caller, classDiff, this)) {
					return true;
				}
			}
			for(JsxElement element : JsxElementPairs.componentCalls(mapping.getFragment2())) {
				if(element.matchesOperation(addedOperation, caller, classDiff, this)) {
					return true;
				}
			}
		}
		return false;
	}

	private void checkForExtractedAndMovedOperationsToInnerClasses(UMLClassBaseDiff classDiff) throws RefactoringMinerTimedOutException {
		List<UMLOperation> addedOperations = new ArrayList<>();
		for(UMLClass addedClass : addedClasses) {
			//addedClass is inner class of classDiff
			if(addedClass.getName().startsWith(classDiff.getNextClassName() + ".")) {
				for(UMLOperation addedOperation : addedClass.getOperations()) {
					if(!refactoringListContainsAnotherMoveRefactoringWithTheSameAddedOperation(addedOperation)) {
						addedOperations.add(addedOperation);
					}
				}
			}
			//addedClass in inner sibling class to classDiff
			else if(!addedClass.isTopLevel() && !classDiff.getNextClass().isTopLevel() && addedClass.getName().contains(".") && classDiff.getNextClassName().contains(".") &&
					addedClass.getName().substring(0, addedClass.getName().lastIndexOf(".")).equals(classDiff.getNextClassName().substring(0, classDiff.getNextClassName().lastIndexOf(".")))) {
				for(UMLOperation addedOperation : addedClass.getOperations()) {
					if(!refactoringListContainsAnotherMoveRefactoringWithTheSameAddedOperation(addedOperation)) {
						addedOperations.add(addedOperation);
					}
				}
			}
		}
		if(addedOperations.size() > 0) {
			checkForExtractedAndMovedOperations(classDiff.getOperationBodyMapperList(), addedOperations);
		}
	}

	//the added operations called by the source operation of a mapper
	private List<UMLOperation> operationsCalledByMappers(List<UMLOperation> addedOperations, List<UMLOperationBodyMapper> mappers) {
		List<UMLOperation> calledOperations = new ArrayList<UMLOperation>();
		for(UMLOperation operation : addedOperations) {
			if(calledByMapper(operation, mappers)) {
				calledOperations.add(operation);
			}
		}
		return calledOperations;
	}

	private boolean calledByMapper(UMLOperation operation, List<UMLOperationBodyMapper> mappers) {
		for(UMLOperationBodyMapper mapper : mappers) {
			for(AbstractCall invocation : mapper.getInvocationsInSourceOperationAfterExtraction()) {
				if(invocation.matchesOperation(operation, mapper.getContainer2(), mapper.getClassDiff(), this)) {
					return true;
				}
			}
		}
		return false;
	}

	private void checkForExtractedAndMovedLambdas(List<UMLOperationBodyMapper> mappers, List<UMLOperation> addedOperations) throws RefactoringMinerTimedOutException {
		//without mappers there is no lambda to extract from (javaparser 37f93be6, issue #1277)
		if(mappers.isEmpty()) {
			return;
		}
		//the calls and creations of each added operation, and the added operations called by a mapper, collected once instead of for each added operation,
		//which is quadratic in the number of added operations (hapifhir/hapi-fhir be5c5ebe, issue #641)
		Map<UMLOperation, List<AbstractCall>> operationInvocations = new IdentityHashMap<>();
		Map<UMLOperation, List<AbstractCall>> operationCreations = new IdentityHashMap<>();
		List<UMLOperation> calledOperations = null;
		for(Iterator<UMLOperation> addedOperationIterator = addedOperations.iterator(); addedOperationIterator.hasNext();) {
			UMLOperation addedOperation = addedOperationIterator.next();
			List<AbstractCall> addedOperationInvocations = new ArrayList<AbstractCall>();
			for(UMLOperationBodyMapper mapper : mappers) {
				for(AbstractCall invocation : mapper.getInvocationsInSourceOperationAfterExtraction()) {
					if(invocation.matchesOperation(addedOperation, mapper.getContainer2(), mapper.getClassDiff(), this)) {
						addedOperationInvocations.add(invocation);
					}
				}
			}
			if(addedOperationInvocations.isEmpty()) {
				if(calledOperations == null) {
					calledOperations = operationsCalledByMappers(addedOperations, mappers);
				}
				for(UMLOperation operation : calledOperations) {
					for(AbstractCall invocation : operationInvocations.computeIfAbsent(operation, UMLOperation::getAllOperationInvocations)) {
						if(invocation.matchesOperation(addedOperation, operation, null, this)) {
							addedOperationInvocations.add(invocation);
						}
					}
					for(AbstractCall creation : operationCreations.computeIfAbsent(operation, UMLOperation::getAllCreations)) {
						if(addedOperation.getClassName().endsWith("." + creation.getName())) {
							addedOperationInvocations.add(creation);
						}
					}
				}
			}
			if(!addedOperationInvocations.isEmpty()) {
				int addedOperationStatementCount = addedOperation.getBody() != null ? addedOperation.getBody().statementCountIncludingBlocks() - 1 : 0;
				int castingStamentsInAddedOperation = 0;
				boolean instanceofInAddedOperation = false;
				if(addedOperation.getBody() != null) {
					for(AbstractCodeFragment f : addedOperation.getBody().getCompositeStatement().getLeaves()) {
						if(f.getCastExpressions().size() > 0) {
							castingStamentsInAddedOperation++;
						}
						if(f.getString().contains(" instanceof ")) {
							instanceofInAddedOperation = true;
						}
					}
					for(AbstractCodeFragment f : addedOperation.getBody().getCompositeStatement().getInnerNodes()) {
						if(f.getString().contains(" instanceof ")) {
							instanceofInAddedOperation = true;
							break;
						}
					}
				}
				for(UMLOperationBodyMapper mapper : mappers) {
					Pair<VariableDeclarationContainer, VariableDeclarationContainer> pair = Pair.of(mapper.getContainer1(), addedOperation);
					String className = mapper.getContainer2().getClassName();
					if(!className.equals(addedOperation.getClassName()) && (mapper.nonMappedElementsT1() > 0 || includesReplacementInvolvingAddedMethod(mapper, addedOperation, mapper.getContainer2(), mapper.getClassDiff())) && !mapper.containsExtractOperationRefactoring(addedOperation) && !processedOperationPairs.contains(pair)) {
						Constants LANG1 = mapper.LANG1;
						processedOperationPairs.add(pair);
						Map<String, Set<VariableDeclaration>> variableDeclarationMap = mapper.getContainer2().variableDeclarationMap();
						UMLAbstractClass childCallerClass = this.findClassInChildModel(mapper.getContainer2().getClassName());
						Map<String, VariableDeclaration> childFieldDeclarationMap = childCallerClass != null ? childCallerClass.getFieldDeclarationMap() : null;
						for(AbstractCodeFragment fragment : new ArrayList<>(mapper.getNonMappedLeavesT1())) {
							if(fragment.getLambdas().size() > 0 && fragment.getLambdas().get(0).getBody() != null) {
								int lambdaStatementCount = fragment.getLambdas().get(0).getBody().statementCountIncludingBlocks() - 1;
								int castingStatements = 0;
								boolean instanceofInLambda = false;
								for(AbstractCodeFragment f : fragment.getLambdas().get(0).getBody().getCompositeStatement().getLeaves()) {
									if(f.getCastExpressions().size() > 0) {
										castingStatements++;
									}
									if(f.getString().contains(" instanceof ")) {
										instanceofInLambda = true;
									}
								}
								for(AbstractCodeFragment f : fragment.getLambdas().get(0).getBody().getCompositeStatement().getInnerNodes()) {
									if(f.getString().contains(" instanceof ")) {
										instanceofInLambda = true;
										break;
									}
								}
								castingStatements -= castingStamentsInAddedOperation;
								if(addedOperationStatementCount == lambdaStatementCount || (instanceofInAddedOperation && instanceofInLambda && addedOperationStatementCount == lambdaStatementCount - castingStatements)) {
									AbstractCall addedOperationInvocation = addedOperationInvocations.get(0);
									ArrayList<AbstractCodeFragment> subList = new ArrayList<AbstractCodeFragment>();
									subList.add(fragment);
									UMLOperationBodyMapper operationBodyMapper = createMapperForExtractAndMove(addedOperation,
											mapper, className, addedOperationInvocation, Optional.of(subList), addedOperations, false);
									if(!anotherAddedMethodExistsWithBetterMatchingInvocationExpression(addedOperationInvocation, addedOperation, addedOperations) &&
											!conflictingExpression(addedOperationInvocation, addedOperation, variableDeclarationMap, childFieldDeclarationMap) &&
											!callsOperationOfCallerClass(addedOperationInvocation, addedOperation, mapper.getContainer2(), mapper.getClassDiff()) &&
											operationBodyMapper.getMappings().size() >= lambdaStatementCount - castingStatements &&
											extractAndMoveMatchCondition(operationBodyMapper, mapper, addedOperationInvocation)) {
										createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, false);
										for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
											if(fragment.getLambdas().get(0).getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo())) {
												mapper.getNonMappedLeavesT1().remove(fragment);
												break;
											}
										}
										break;
									}
								}
								else if(lambdaStatementCount < addedOperationStatementCount) {
									//check if a possibly inlined method is called
									Map<UMLOperation, AbstractCall> possiblyInlinedOperations = new LinkedHashMap<UMLOperation, AbstractCall>();
									for(AbstractCodeFragment f : fragment.getLambdas().get(0).getBody().getCompositeStatement().getLeaves()) {
										AbstractCall inlinedInvocation = f.invocationCoveringEntireFragment();
										if(inlinedInvocation != null && mapper.getClassDiff() != null && (inlinedInvocation.getExpression() == null || (inlinedInvocation.getExpression() != null && inlinedInvocation.getExpression().endsWith(LANG1.THIS_DOT)))) {
											for(UMLOperation removedOperation : mapper.getClassDiff().getRemovedOperations()) {
												if(inlinedInvocation.matchesOperation(removedOperation, mapper.getContainer1(), mapper.getClassDiff(), this)) {
													possiblyInlinedOperations.put(removedOperation, inlinedInvocation);
													break;
												}
											}
										}
									}
									int inlinedOperationStatementCount = 0;
									for(UMLOperation inlinedOperation : possiblyInlinedOperations.keySet()) {
										inlinedOperationStatementCount += inlinedOperation.getBody() != null ? inlinedOperation.getBody().statementCountIncludingBlocks() - 1 : 0;
									}
									int leftSideStatementCount = lambdaStatementCount + inlinedOperationStatementCount - possiblyInlinedOperations.size();
									if(possiblyInlinedOperations.size() > 0 && leftSideStatementCount == addedOperationStatementCount) {
										AbstractCall addedOperationInvocation = addedOperationInvocations.get(0);
										ArrayList<AbstractCodeFragment> subList = new ArrayList<AbstractCodeFragment>();
										subList.add(fragment);
										UMLOperationBodyMapper operationBodyMapper = createMapperForExtractAndMove(addedOperation,
												mapper, className, addedOperationInvocation, Optional.of(subList), addedOperations, false);
										if(!anotherAddedMethodExistsWithBetterMatchingInvocationExpression(addedOperationInvocation, addedOperation, addedOperations) &&
												!conflictingExpression(addedOperationInvocation, addedOperation, variableDeclarationMap, childFieldDeclarationMap) &&
												!callsOperationOfCallerClass(addedOperationInvocation, addedOperation, mapper.getContainer2(), mapper.getClassDiff()) &&
												operationBodyMapper.getMappings().size() >= lambdaStatementCount - castingStatements - possiblyInlinedOperations.size() &&
												extractAndMoveMatchCondition(operationBodyMapper, mapper, addedOperationInvocation)) {
											createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, false);
											for(UMLOperation inlinedOperation : possiblyInlinedOperations.keySet()) {
												AbstractCall inlinedOperationInvocation = possiblyInlinedOperations.get(inlinedOperation);
												Map<String, String> parameterToArgumentMap1 = inlinedOperationInvocation.parameterToArgumentMap(inlinedOperation);
												Map<String, String> parameterToArgumentMap2 = new LinkedHashMap<String, String>();
												String expression = inlinedOperationInvocation.getExpression();
												if(expression != null && !inlinedOperation.getClassName().endsWith("." + expression)) {
													parameterToArgumentMap2.put(expression + ".", "");
													parameterToArgumentMap1.put(LANG1.THIS_DOT, "");
												}
												UMLOperationBodyMapper inlinedOperationBodyMapper = new UMLOperationBodyMapper(inlinedOperation, operationBodyMapper, parameterToArgumentMap1, parameterToArgumentMap2, getUMLClassDiff(inlinedOperation.getClassName()), inlinedOperationInvocation, false);
												if(moveAndInlineMatchCondition(inlinedOperationBodyMapper, operationBodyMapper)) {
													InlineOperationRefactoring inlineOperationRefactoring =	new InlineOperationRefactoring(inlinedOperationBodyMapper, operationBodyMapper.getContainer1(), List.of(inlinedOperationInvocation));
													Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
													boolean skip = false;
													for(Refactoring r : refactorings) {
														if(r instanceof InlineOperationRefactoring) {
															InlineOperationRefactoring inline = (InlineOperationRefactoring)r;
															if(inline.getBodyMapper().identicalMappings(inlinedOperationBodyMapper)) {
																if(inlineOperationRefactoring.getRefactoringType().equals(RefactoringType.INLINE_OPERATION) &&
																		inline.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION)) {
																	refactoringsToBeRemoved.add(inline);
																}
																else if(inlineOperationRefactoring.getRefactoringType().equals(RefactoringType.MOVE_AND_INLINE_OPERATION) &&
																		inline.getRefactoringType().equals(RefactoringType.INLINE_OPERATION)) {
																	skip = true;
																}
															}
														}
													}
													refactorings.removeAll(refactoringsToBeRemoved);
													if(!skip) {
														refactorings.add(inlineOperationRefactoring);
														deleteRemovedOperation(inlinedOperation);
														mapper.addChildMapper(inlinedOperationBodyMapper);
														MappingOptimizer optimizer = new MappingOptimizer(mapper.getClassDiff());
														optimizer.optimizeDuplicateMappingsForInline(mapper, refactorings);
													}
												}
											}
										}
									}
								}
							}
						}
					}
				}
			}
		}
	}

	//a C# partial class part added with members moved from an existing part of the class (Extract Partial Class), or removed with its members moved to
	//an existing part (Inline Partial Class), one for each existing part, i.e., Discount() moved from partial class Cart in Cart.cs to the added Cart.Pricing.cs;
	//a part holding only added or removed members is not one
	private List<Refactoring> partialClassRefactorings() {
		List<Refactoring> partialClassRefactorings = new ArrayList<>();
		for(UMLClass addedClass : addedClasses) {
			if(addedClass.isPartial()) {
				partialClassRefactorings.addAll(partialClassRefactorings(RefactoringType.EXTRACT_PARTIAL_CLASS, addedClass));
			}
		}
		for(UMLClass removedClass : removedClasses) {
			if(removedClass.isPartial()) {
				partialClassRefactorings.addAll(partialClassRefactorings(RefactoringType.INLINE_PARTIAL_CLASS, removedClass));
			}
		}
		return partialClassRefactorings;
	}

	private List<Refactoring> partialClassRefactorings(RefactoringType refactoringType, UMLClass part) {
		boolean extract = refactoringType.equals(RefactoringType.EXTRACT_PARTIAL_CLASS);
		String partFile = part.getLocationInfo().getFilePath();
		//the moves from (Extract) or to (Inline) each other part of the class, by the file of the other part
		Map<String, List<Refactoring>> movesByOtherPart = new LinkedHashMap<>();
		for(Refactoring refactoring : refactorings) {
			LocationInfoProvider before = null, after = null;
			if(refactoring instanceof MoveOperationRefactoring move && (move.getRefactoringType().equals(RefactoringType.MOVE_OPERATION) || move.getRefactoringType().equals(RefactoringType.MOVE_AND_RENAME_OPERATION))) {
				before = move.getOriginalOperation();
				after = move.getMovedOperation();
			}
			else if(refactoring instanceof MoveAttributeRefactoring move && (move.getRefactoringType().equals(RefactoringType.MOVE_ATTRIBUTE) || move.getRefactoringType().equals(RefactoringType.MOVE_RENAME_ATTRIBUTE))) {
				before = move.getOriginalAttribute();
				after = move.getMovedAttribute();
			}
			if(before == null) {
				continue;
			}
			LocationInfoProvider inPart = extract ? after : before;
			LocationInfoProvider inOtherPart = extract ? before : after;
			String otherFile = inOtherPart.getLocationInfo().getFilePath();
			if(inPart.getLocationInfo().getFilePath().equals(partFile) && !otherFile.equals(partFile) &&
					className(before).equals(part.getName()) && className(after).equals(part.getName())) {
				movesByOtherPart.computeIfAbsent(otherFile, k -> new ArrayList<>()).add(refactoring);
			}
		}
		List<Refactoring> partialClassRefactorings = new ArrayList<>();
		for(Map.Entry<String, List<Refactoring>> entry : movesByOtherPart.entrySet()) {
			for(UMLClassDiff classDiff : commonClassDiffList) {
				UMLClass otherPart = extract ? classDiff.getOriginalClass() : classDiff.getNextClass();
				if(otherPart.isPartial() && otherPart.getName().equals(part.getName()) && otherPart.getLocationInfo().getFilePath().equals(entry.getKey())) {
					partialClassRefactorings.add(new PartialClassRefactoring(refactoringType, part, classDiff, entry.getValue()));
					break;
				}
			}
		}
		return partialClassRefactorings;
	}

	private static String className(LocationInfoProvider member) {
		return member instanceof UMLAttribute attribute ? attribute.getClassName() : ((VariableDeclarationContainer)member).getClassName();
	}

	//the added operation is in another part of the partial class of the caller, i.e., Scaled() added to partial class Cart in Cart.cs,
	//called from Discount() of partial class Cart in Cart.Pricing.cs
	private boolean inAnotherPartOfPartialClass(VariableDeclarationContainer caller, UMLOperation addedOperation) {
		return inAnotherPartOfPartialClass(caller, addedOperation, childModel);
	}

	private static boolean inAnotherPartOfPartialClass(VariableDeclarationContainer caller, UMLOperation operation, UMLModel model) {
		String callerFile = caller.getLocationInfo().getFilePath();
		String operationFile = operation.getLocationInfo().getFilePath();
		return caller.getClassName().equals(operation.getClassName()) && !callerFile.equals(operationFile) &&
				isPartialClass(model, operation.getClassName(), callerFile) && isPartialClass(model, operation.getClassName(), operationFile);
	}

	//the removed class is a part of a class that has another part after the change, or the added class a part of a class that had another part before it, so that the
	//class was not renamed, i.e., the parts of Shared and Inject in inject/rt_multi_thread.rs of tokio 6b3c90cc, where two functions moved from the impl of Shared to
	//the impl of Inject, while Inject is declared in inject.rs before the change too
	private boolean partsOfExistingClasses(UMLClass removedClass, UMLClass addedClass) {
		return partOfExistingClass(removedClass, childModel) || partOfExistingClass(addedClass, parentModel);
	}

	private static boolean partOfExistingClass(UMLClass part, UMLModel otherModel) {
		return part.isPartial() && otherModel.getClassList().stream().anyMatch(umlClass -> umlClass.getName().equals(part.getName()));
	}

	private static boolean isPartialClass(UMLModel model, String className, String filePath) {
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getName().equals(className) && umlClass.getLocationInfo().getFilePath().equals(filePath)) {
				return umlClass.isPartial();
			}
		}
		return false;
	}

	private void checkForExtractedAndMovedOperations(List<UMLOperationBodyMapper> mappers, List<UMLOperation> addedOperations) throws RefactoringMinerTimedOutException {
		//the changed calls of each mapper, computed once per mapper until a candidate mapper is built (it may change the mappers)
		Map<UMLOperationBodyMapper, ChangedCalls> changedCalls = new IdentityHashMap<>();
		for(Iterator<UMLOperation> addedOperationIterator = addedOperations.iterator(); addedOperationIterator.hasNext();) {
			UMLOperation addedOperation = addedOperationIterator.next();
			AbstractCall delegateCall = addedOperation.isDelegate();
			if(delegateCall == null) {
				delegateCall = addedOperation.isDelegateToAnotherClass(this);
			}
			if(!getterOrSetterCorrespondingToRenamedAttribute(addedOperation)) {
				//the source folders of the added methods with the same signature, computed once for all the mappers
				Set<String> sourceFoldersWithSameSignature = null;
				for(UMLOperationBodyMapper mapper : mappers) {
					Pair<VariableDeclarationContainer, VariableDeclarationContainer> pair = Pair.of(mapper.getContainer1(), addedOperation);
					String className = mapper.getContainer2().getClassName();
					//if they don't belong to the same source folder, check if there is another added method from the same source folder
					String sourceFolder = mapper.getContainer2().getLocationInfo().getSourceFolder();
					if(!sourceFolder.equals(addedOperation.getLocationInfo().getSourceFolder())) {
						if(sourceFoldersWithSameSignature == null) {
							sourceFoldersWithSameSignature = new HashSet<>();
							for(UMLOperation op : addedOperations) {
								if(addedOperation.equalSignature(op)) {
									sourceFoldersWithSameSignature.add(op.getLocationInfo().getSourceFolder());
								}
							}
						}
						if(sourceFoldersWithSameSignature.contains(sourceFolder)) {
							continue;
						}
					}
					if((!className.equals(addedOperation.getClassName()) || inAnotherPartOfPartialClass(mapper.getContainer2(), addedOperation)) && (mapper.nonMappedElementsT1() > 0 || includesReplacementInvolvingAddedMethod(changedCalls.computeIfAbsent(mapper, ChangedCalls::new), addedOperation, mapper.getContainer2(), mapper.getClassDiff())) && !mapper.containsExtractOperationRefactoring(addedOperation) && !processedOperationPairs.contains(pair)) {
						processedOperationPairs.add(pair);
						List<AbstractCall> operationInvocations = mapper.getInvocationsInSourceOperationAfterExtraction();
						List<AbstractCall> addedOperationInvocations = new ArrayList<AbstractCall>();
						String nonQualifiedAddedOperationClassName = addedOperation.getClassName().contains(".") ?
								addedOperation.getClassName().substring(addedOperation.getClassName().lastIndexOf(".") + 1) :
								addedOperation.getClassName();
						if(nonQualifiedAddedOperationClassName.equals("Companion")) {
							String tmp = addedOperation.getClassName().substring(0, addedOperation.getClassName().indexOf(".Companion"));
							if(tmp.contains(".")) {
								nonQualifiedAddedOperationClassName = tmp.substring(tmp.lastIndexOf(".") + 1);
							}
						}
						Map<String, Set<VariableDeclaration>> variableDeclarationMap = mapper.getContainer2().variableDeclarationMap();
						UMLAbstractClass childCallerClass = this.findClassInChildModel(mapper.getContainer2().getClassName());
						Map<String, VariableDeclaration> childFieldDeclarationMap = childCallerClass != null ? childCallerClass.getFieldDeclarationMap() : null;
						for(AbstractCall invocation : operationInvocations) {
							if(invocation.matchesOperation(addedOperation, mapper.getContainer2(), mapper.getClassDiff(), this)) {
								addedOperationInvocations.add(0, invocation);
							}
							if(addedOperation.getClassName().startsWith(mapper.getContainer2().getClassName() + ".") &&
									!addedOperation.isConstructor() && !addedOperation.isGetter() && !addedOperation.isSetter()) {
								boolean match = false;
								for(String arg : invocation.arguments()) {
									if(arg.contains("new " + nonQualifiedAddedOperationClassName)) {
										match = true;
									}
									else {
										if(variableDeclarationMap.containsKey(arg)) {
											Set<VariableDeclaration> set = variableDeclarationMap.get(arg);
											for(VariableDeclaration declaration : set) {
												if(declaration.getType() != null && declaration.getType().getClassType().equals(nonQualifiedAddedOperationClassName)) {
													match = true;
													break;
												}
											}
										}
										else if(childFieldDeclarationMap != null) {
							    			if(childFieldDeclarationMap.containsKey(arg)) {
							    				VariableDeclaration declaration = childFieldDeclarationMap.get(arg);
							    				if(declaration.getType() != null && declaration.getType().getClassType().equals(nonQualifiedAddedOperationClassName)) {
													match = true;
												}
							    			}
										}
									}
								}
								if(match) {
									addedOperationInvocations.add(invocation);
								}
							}
						}
						if(addedOperation.isConstructor()) {
							addedOperationInvocations.addAll(creationsOfAddedConstructor(mapper, addedOperation, nonQualifiedAddedOperationClassName));
						}
						boolean reachedThroughReplacingCall = false;
						if(addedOperationInvocations.isEmpty()) {
							addedOperationInvocations.addAll(invocationsReachedThroughReplacingCall(mapper, changedCalls.computeIfAbsent(mapper, ChangedCalls::new), addedOperation, addedOperations, childCallerClass));
							reachedThroughReplacingCall = !addedOperationInvocations.isEmpty();
						}
						if(!addedOperationInvocations.isEmpty()) {
							changedCalls.clear();
						}
						//the arguments of the calls, for which no statement of the added operation is matched
						Set<Pair<String, Map<String, String>>> argumentsWithoutMatches = new HashSet<>();
						for(AbstractCall addedOperationInvocation : addedOperationInvocations) {
							if(extractedFrom(addedOperation, mapper.getContainer1(), addedOperationInvocation)) {
								continue;
							}
							Pair<String, Map<String, String>> arguments = Pair.of(addedOperationInvocation.getExpression(), addedOperationInvocation.parameterToArgumentMap(addedOperation));
							if(argumentsWithoutMatches.contains(arguments)) {
								continue;
							}
							if(!anotherAddedMethodExistsWithBetterMatchingInvocationExpression(addedOperationInvocation, addedOperation, addedOperations) &&
									!conflictingExpression(addedOperationInvocation, addedOperation, variableDeclarationMap, childFieldDeclarationMap) &&
									!callsOperationOfCallerClass(addedOperationInvocation, addedOperation, mapper.getContainer2(), mapper.getClassDiff())) {
								int refactoringsBefore = refactorings.size();
								UMLOperationBodyMapper operationBodyMapper = createMapperForExtractAndMove(addedOperation,
										mapper, className, addedOperationInvocation, Optional.empty(), addedOperations, false);
								JsxElementPairs.map(operationBodyMapper, mapper, new CallTreeNode(mapper.getContainer1(), addedOperation, addedOperationInvocation));
								if(operationBodyMapper.getMappings().isEmpty()) {
									ExtractOperationDetection.mapReturnedExpressionReplacedWithCall(operationBodyMapper, mapper, addedOperation, addedOperationInvocation,
											addedOperationInvocation.getExpression(), addedOperationInvocation.expressionIsNullOrThis() && isSubclassOf(className, addedOperation.getClassName()));
								}
								if(operationBodyMapper.getMappings().isEmpty()) {
									ExtractOperationDetection.mapRemovedCallWithinReturnedExpression(operationBodyMapper, mapper, addedOperation, addedOperationInvocation);
								}
								if(delegateCall == null && operationBodyMapper.getMappings().isEmpty() && operationBodyMapper.getChildMappers().isEmpty() && refactorings.size() == refactoringsBefore) {
									argumentsWithoutMatches.add(arguments);
								}
								//code reached through another method's call moved only from the statements the method no longer has
								if(reachedThroughReplacingCall && !mapsOnlyNonMappedStatements(operationBodyMapper, mapper)) {
									continue;
								}
								if(extractAndMoveMatchCondition(operationBodyMapper, mapper, addedOperationInvocation) && !skipRefactoring(operationBodyMapper, mapper)) {
									createExtractAndMoveMethodRefactoringBasedOnClassName(addedOperation, mapper,
											className, addedOperationInvocations, operationBodyMapper, false);
									if(addedOperation.getNestedOperations().size() > 0 && extractedFrom(addedOperation, mapper.getContainer1())) {
										//the nested functions of the extracted function, which are returned to the caller, i.e., const { handleStop } = useDraggable(...) extracted
										//together with the inline function replaced with handleStop in <Draggable onStop={handleStop} />
										checkForExtractedAndMovedOperations(List.of(mapper), new ArrayList<>(addedOperation.getNestedOperations()));
									}
								}
								else if(delegateCall != null) {
									//find added operation that delegates to
									UMLOperation delegateDeclaration = null;
									for(UMLOperation op : new ArrayList<>(addedOperations)) {
										if(delegateCall.matchesOperation(op, addedOperation, mapper.getClassDiff(), this)) {
											delegateDeclaration = op;
											break;
										}
									}
									if(delegateDeclaration != null) {
										UMLOperationBodyMapper nestedOperationBodyMapper = createMapperForExtractAndMove(delegateDeclaration,
												mapper, className, delegateCall, Optional.empty(), addedOperations, false);
										if(extractAndMoveMatchCondition(nestedOperationBodyMapper, mapper, delegateCall)) {
											createExtractAndMoveMethodRefactoringBasedOnClassName(addedOperation, mapper,
													className, addedOperationInvocations, nestedOperationBodyMapper, true);
										}	
									}
								}
								else {
									for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
										AbstractCodeFragment fragment1 = mapping.getFragment1();
										if(mapping instanceof LeafMapping && !mapper.getNonMappedLeavesT1().contains(fragment1) && fragment1 instanceof StatementObject) {
											mapper.getNonMappedLeavesT1().add((StatementObject) fragment1);
										}
										else if(mapping instanceof CompositeStatementObjectMapping && !mapper.getNonMappedInnerNodesT1().contains(fragment1) && fragment1 instanceof CompositeStatementObject) {
											mapper.getNonMappedInnerNodesT1().add((CompositeStatementObject) fragment1);
										}
									}
								}
							}
						}
					}
				}
			}
		}
	}

	//the object creations calling a constructor the code is extracted to, outside the exactly mapped statements of the caller, the counterpart of the removedCreations of Move And Inline,
	//i.e., CellBitMasks cellBitMasks(onlyCellPixelRatio, markerSize, validBitIdThreshold); calling the constructor of the new struct CellBitMasks, where the bit mask code of identify() moved (opencv 37f3c753)
	private static List<AbstractCall> creationsOfAddedConstructor(UMLOperationBodyMapper mapper, UMLOperation addedConstructor, String nonQualifiedClassName) {
		List<AbstractCall> creations = new ArrayList<AbstractCall>();
		int parameters = addedConstructor.getParametersWithoutReturnType().size();
		for(AbstractCall creation : mapper.getContainer2().getAllCreations()) {
			if(creation.getName().equals(nonQualifiedClassName) && creation.arguments().size() == parameters) {
				creations.add(creation);
			}
		}
		if(creations.size() > 0) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				if(mapping.isExact() && mapping.getReplacementsInvolvingMethodInvocation().isEmpty()) {
					for(AbstractCall creation : mapping.getFragment2().getCreations()) {
						creations.removeIf(c -> c == creation || c.actualString().equals(creation.actualString()));
					}
				}
			}
		}
		return creations;
	}

	//the calls of the added operation reached through an existing method, whose call replaced unmapped statements in their place,
	//i.e., the try body of OnSongLoaderLoadedSongs() replaced with UpdateSongList(), which calls _model.UpdateSongLists(true), which calls UpdateSongInfos(),
	//the method the try body moved to: the existing method's calls, and the calls of the added operations it calls
	private List<AbstractCall> invocationsReachedThroughReplacingCall(UMLOperationBodyMapper mapper, ChangedCalls changedCalls, UMLOperation addedOperation, List<UMLOperation> addedOperations, UMLAbstractClass childCallerClass) {
		List<AbstractCall> reached = new ArrayList<AbstractCall>();
		if(childCallerClass == null || mapper.getNonMappedLeavesT1().isEmpty()) {
			return reached;
		}
		if(changedCalls.calledInPlace == null) {
			changedCalls.calledInPlace = calledInPlaceOfNonMappedStatements(mapper, addedOperations, childCallerClass);
		}
		for(UMLOperation called : changedCalls.calledInPlace) {
			for(AbstractCall invocation : called.getAllOperationInvocations()) {
				if(invocation.matchesOperation(addedOperation, called, null, this)) {
					reached.add(invocation);
					continue;
				}
				for(UMLOperation intermediate : addedOperations) {
					if(!intermediate.equals(addedOperation) && invocation.matchesOperation(intermediate, called, null, this)) {
						for(AbstractCall nested : intermediate.getAllOperationInvocations()) {
							if(nested.matchesOperation(addedOperation, intermediate, null, this)) {
								reached.add(nested);
							}
						}
					}
				}
			}
		}
		return reached;
	}

	//the existing methods of the class, whose calls replaced non-mapped statements in their place
	private List<UMLOperation> calledInPlaceOfNonMappedStatements(UMLOperationBodyMapper mapper, List<UMLOperation> addedOperations, UMLAbstractClass childCallerClass) {
		List<UMLOperation> calledInPlace = new ArrayList<UMLOperation>();
		//the replacing call may be mapped to a call of the method it calls, i.e., sortedSongList = ProcessSongList(); -> UpdateSongList(); for ProcessSongList renamed to UpdateSongList
		List<AbstractCodeFragment> leaves2 = new ArrayList<AbstractCodeFragment>(mapper.getNonMappedLeavesT2());
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping instanceof LeafMapping && mapping.getFragment2() instanceof StatementObject) {
				leaves2.add(mapping.getFragment2());
			}
		}
		for(AbstractCodeFragment leaf2 : leaves2) {
			if(!replacesNonMappedStatementInPlace(mapper, leaf2)) {
				continue;
			}
			for(AbstractCall call : leaf2.getMethodInvocations()) {
				for(UMLOperation called : childCallerClass.getOperations()) {
					if(!called.equals(mapper.getContainer2()) && !addedOperations.contains(called) && call.matchesOperation(called, mapper.getContainer2(), mapper.getClassDiff(), this)) {
						calledInPlace.add(called);
					}
				}
			}
		}
		return calledInPlace;
	}

	private static boolean mapsOnlyNonMappedStatements(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper) {
		if(operationBodyMapper.getMappings().isEmpty()) {
			return false;
		}
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			AbstractCodeFragment fragment1 = mapping.getFragment1();
			if(!parentMapper.getNonMappedLeavesT1().contains(fragment1) && !parentMapper.getNonMappedInnerNodesT1().contains(fragment1)) {
				return false;
			}
		}
		return true;
	}

	//a statement of the second method in a mapped block whose counterpart has non-mapped statements of the first method
	private static boolean replacesNonMappedStatementInPlace(UMLOperationBodyMapper mapper, AbstractCodeFragment leaf2) {
		CompositeStatementObject parent2 = leaf2.getParent();
		if(parent2 == null) {
			return false;
		}
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping.getFragment2().equals(parent2) && mapping.getFragment1() instanceof CompositeStatementObject parent1) {
				for(AbstractCodeFragment leaf1 : mapper.getNonMappedLeavesT1()) {
					if(parent1.equals(leaf1.getParent())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean extractedFrom(UMLOperation extractedOperation, VariableDeclarationContainer sourceOperation) {
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractOperationRefactoring extract && extract.getExtractedOperation().equals(extractedOperation) &&
					extract.getSourceOperationBeforeExtraction().equals(sourceOperation)) {
				return true;
			}
		}
		return false;
	}

	//the extraction is already reported for this call, i.e., when an added inner class was checked before all added classes
	private boolean extractedFrom(UMLOperation extractedOperation, VariableDeclarationContainer sourceOperation, AbstractCall call) {
		for(Refactoring r : refactorings) {
			if(r instanceof ExtractOperationRefactoring extract && extract.getExtractedOperation().equals(extractedOperation) &&
					extract.getSourceOperationBeforeExtraction().equals(sourceOperation) && extract.getBodyMapper().getOperationInvocation() != null &&
					extract.getBodyMapper().getOperationInvocation().getLocationInfo().equals(call.getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	//the object, on which the added operation is called, was an object of its class before, as the original code called on it an operation declared in this class,
	//i.e., pair.Value.IsDefault() -> pair.Value.InternalIsDefault() with return IsDefault(); in InternalIsDefault() of ModuleSetting, which is not imported, because
	//the type of pair is not written (VRCOSC 4eff3662)
	private boolean callsMovedToObjectOfTargetClass(UMLOperationBodyMapper operationBodyMapper, UMLOperation addedOperation) {
		AbstractCall addedOperationInvocation = operationBodyMapper.getOperationInvocation();
		UMLAbstractClass targetClass = findClassInParentModel(addedOperation.getClassName());
		if(targetClass == null || addedOperationInvocation == null || addedOperationInvocation.expressionIsNullOrThis() || addedOperationInvocation.expressionIsEnclosingObject()) {
			return false;
		}
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			for(AbstractCall call1 : callsWithin(mapping.getFragment1(), operationBodyMapper.getContainer1())) {
				if(addedOperationInvocation.getExpression().equals(call1.getExpression()) &&
						callsWithin(mapping.getFragment2(), addedOperation).stream().anyMatch(call2 -> call2.expressionIsNullOrThis() && call2.identicalName(call1)) &&
						targetClass.getOperations().stream().anyMatch(operation -> operation.getName().equals(call1.getName()) && operation.getParameterNameList().size() == call1.arguments().size())) {
					return true;
				}
			}
		}
		return false;
	}

	//the mapped fragment may be only a part of a statement, which does not hold its calls
	private static List<AbstractCall> callsWithin(AbstractCodeFragment fragment, VariableDeclarationContainer container) {
		return container.getAllOperationInvocations().stream().filter(call -> fragment.getLocationInfo().subsumes(call.getLocationInfo())).toList();
	}

	private void createExtractAndMoveMethodRefactoringBasedOnClassName(UMLOperation addedOperation,
			UMLOperationBodyMapper mapper, String className, List<AbstractCall> addedOperationInvocations,
			UMLOperationBodyMapper operationBodyMapper, boolean nested) throws RefactoringMinerTimedOutException {
		Constants LANG1 = mapper.LANG1;
		Constants LANG2 = mapper.LANG2;
		if(className.equals(addedOperation.getClassName())) {
			//extract inside moved or renamed class
			createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, nested);
		}
		else if(isSubclassOf(className, addedOperation.getClassName())) {
			createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, nested);
		}
		else if(isSubclassOf(addedOperation.getClassName(), className)) {
			createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, nested);
		}
		else if(addedOperation.getClassName().startsWith(className + ".")) {
			createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, nested);
		}
		else if(className.startsWith(addedOperation.getClassName() + ".")) {
			createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, nested);
		}
		else if(sourceClassImportsTargetClass(className, addedOperation.getClassName()) ||
				sourceClassImportsSuperclassOfTargetClass(className, addedOperation.getClassName()) ||
				targetClassImportsSourceClass(className, addedOperation.getClassName()) ||
				callsMovedToObjectOfTargetClass(operationBodyMapper, addedOperation)) {
			createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, nested);
		}
		else if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT) && addedOperationInvocations.get(0).getExpression() != null) {
			createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, nested);
		}
		else if(LANG1.equals(Constants.TYPESCRIPT) && LANG2.equals(Constants.TYPESCRIPT) && mapper.getClassDiff() != null &&
				!mapper.getClassDiff().getNextClassName().equals(className) &&
				mapper.getClassDiff().getNextClass().getLocationInfo().getFilePath().equals(mapper.getContainer2().getLocationInfo().getFilePath()) &&
				sourceClassImportsTargetClass(mapper.getClassDiff().getNextClassName(), addedOperation.getClassName())) {
			//a function nested in a function of the module, i.e., const handleClick = useCallback(...) in a component, calling a function imported by the module
			createExtractAndMoveMethodRefactoring(addedOperation, mapper, addedOperationInvocations, operationBodyMapper, nested);
		}
		for(CandidateAttributeRefactoring candidate : operationBodyMapper.getCandidateAttributeRenames()) {
			String before = PrefixSuffixUtils.normalize(candidate.getOriginalVariableName(), LANG1);
			String after = PrefixSuffixUtils.normalize(candidate.getRenamedVariableName(), LANG2);
			if(before.contains(".") && after.contains(".")) {
				String prefix1 = before.substring(0, before.lastIndexOf(".") + 1);
				String prefix2 = after.substring(0, after.lastIndexOf(".") + 1);
				if(prefix1.equals(prefix2)) {
					before = before.substring(prefix1.length(), before.length());
					after = after.substring(prefix2.length(), after.length());
				}
			}
			Replacement renamePattern = new Replacement(before, after, ReplacementType.VARIABLE_NAME);
			if(renameMap.containsKey(renamePattern)) {
				renameMap.get(renamePattern).add(candidate);
			}
			else {
				Set<CandidateAttributeRefactoring> set = new LinkedHashSet<CandidateAttributeRefactoring>();
				set.add(candidate);
				renameMap.put(renamePattern, set);
			}
		}
	}

	private static boolean samePackage(AbstractCodeMapping mapping) {
		String filePath1 = mapping.getFragment1().getLocationInfo().getFilePath();
		String filePath2 = mapping.getFragment2().getLocationInfo().getFilePath();
		if(filePath1.contains("/") && filePath2.contains("/")) {
			String filePathBefore = filePath1.substring(0, filePath1.lastIndexOf("/"));
			String filePathAfter = filePath2.substring(0, filePath2.lastIndexOf("/"));
			return filePathBefore.equals(filePathAfter);
		}
		return false;
	}

	private boolean skipRefactoring(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper) {
		Set<AbstractCodeMapping> mappings = operationBodyMapper.getMappings();
		boolean skip = false;
		Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<Refactoring>();
		for(Refactoring r : this.refactorings) {
			if(r instanceof ExtractOperationRefactoring) {
				ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
				//the same code extracted from the same method into two methods of the same class, both called by the method, as within a class,
				//i.e., the inner function of build(), returned by build() and build(true), extracted from transform(file) into enter and exit (babel ddb1c718)
				if(extract.getSourceOperationAfterExtraction().equals(parentMapper.getContainer2()) &&
						extract.getExtractedOperation().getClassName().equals(operationBodyMapper.getContainer2().getClassName()) &&
						!extract.getExtractedOperation().equals(operationBodyMapper.getContainer2())) {
					continue;
				}
				for(AbstractCodeMapping newMapping : mappings) {
					boolean newMappingSamePackage = samePackage(newMapping);
					for(AbstractCodeMapping oldMapping : extract.getBodyMapper().getMappings()) {
						if(newMapping.getFragment1().equals(oldMapping.getFragment1())) {
							boolean oldMappingSamePackage = samePackage(oldMapping);
							if(newMappingSamePackage && !oldMappingSamePackage) {
								refactoringsToBeRemoved.add(r);
							}
							else if(!newMappingSamePackage && oldMappingSamePackage) {
								skip = true;
							}
							else if(newMappingSamePackage && oldMappingSamePackage && !(newMapping.getFragment1() instanceof AbstractExpression)) {
								skip = true;
							}
						}
					}
				}
			}
		}
		this.refactorings.removeAll(refactoringsToBeRemoved);
		return skip;
	}

	private Set<UMLOperationBodyMapper> findMappersWithTheSameFragment1(Set<AbstractCodeMapping> mappings) {
		Set<UMLOperationBodyMapper> mappers = new LinkedHashSet<UMLOperationBodyMapper>();
		for(Refactoring r : this.refactorings) {
			if(r instanceof ExtractOperationRefactoring && r.getRefactoringType().equals(RefactoringType.EXTRACT_AND_MOVE_OPERATION)) {
				ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
				for(AbstractCodeMapping newMapping : mappings) {
					for(AbstractCodeMapping oldMapping : extract.getBodyMapper().getMappings()) {
						if(newMapping.getFragment1().equals(oldMapping.getFragment1()) && !newMapping.equals(oldMapping)) {
							mappers.add(extract.getBodyMapper());
							break;
						}
					}
				}
			}
		}
		return mappers;
	}

	//the declarations mapped only with the return statement of the extracted operation are inlined in the statements, where the call of the extracted operation replaced the variable
	private void processInlinedVariablesReplacedWithCall(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper, List<AbstractCall> addedOperationInvocations) {
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			if(mapping.getFragment2().getString().startsWith(operationBodyMapper.LANG2.RETURN_SPACE) && !parentMapper.alreadyMatched1(mapping.getFragment1())) {
				for(VariableDeclaration declaration : mapping.getFragment1().getVariableDeclarations()) {
					for(AbstractCodeMapping parentMapping : parentMapper.getMappings()) {
						for(AbstractCall call : addedOperationInvocations) {
							parentMapping.inlinedVariableReplacedWithCallOfExtractedMethod(declaration, call, refactorings);
						}
					}
				}
			}
		}
	}

	private void createExtractAndMoveMethodRefactoring(UMLOperation addedOperation, UMLOperationBodyMapper mapper,
			List<AbstractCall> addedOperationInvocations, UMLOperationBodyMapper operationBodyMapper, boolean nested)
			throws RefactoringMinerTimedOutException {
		ExtractOperationRefactoring extractOperationRefactoring =
				new ExtractOperationRefactoring(operationBodyMapper, mapper.getContainer2(), addedOperationInvocations);
		if(inAnotherPartOfPartialClass(mapper.getContainer2(), addedOperation)) {
			extractOperationRefactoring.setExtractedToAnotherPart();
		}
		//each call has its own refactoring, which covers that call
		extractOperationRefactoring.mapReturnedExpressionAtCallSites(operationBodyMapper.getOperationInvocation() != null ? List.of(operationBodyMapper.getOperationInvocation()) : addedOperationInvocations);
		refactorings.add(extractOperationRefactoring);
		//compute refactorings
		operationBodyMapper.getRefactorings();
		deleteAddedOperation(addedOperation);
		mapper.addChildMapper(operationBodyMapper);
		//the refactorings of the parent mapper are already added to this model diff
		refactorings.removeIf(operationBodyMapper::declaresInlinedVariable);
		UMLClass addedClass = getAddedClass(addedOperation.getClassName());
		if(addedClass != null) {
			//extracted in the class where the method is moved after refactoring
			List<UMLOperation> potentiallyMovedOperations = new ArrayList<>();
			UMLClassBaseDiff removedClassDiff = getUMLClassDiff(operationBodyMapper.getContainer1().getClassName());
			if(removedClassDiff != null) {
				potentiallyMovedOperations.addAll(removedClassDiff.getRemovedOperations());
			}
			else {
				UMLClass removedClass = getRemovedClass(operationBodyMapper.getContainer1().getClassName());
				if(removedClass != null) {
					potentiallyMovedOperations.addAll(removedClass.getOperations());
				}
			}
			checkForExtractedOperationsWithinMovedMethod(operationBodyMapper, potentiallyMovedOperations, addedClass.getOperations(), operationBodyMapper.getClassDiff());
		}
		if(!nested) {
			MappingOptimizer optimizer = new MappingOptimizer(mapper.getClassDiff());
			optimizer.optimizeDuplicateMappingsForExtract(mapper, refactorings);
			refactorings.addAll(operationBodyMapper.getRefactoringsAfterPostProcessing());
			if(refactorings.contains(extractOperationRefactoring)) {
				processInlinedVariablesReplacedWithCall(operationBodyMapper, mapper, addedOperationInvocations);
			}
			
			Set<UMLOperationBodyMapper> mappers = findMappersWithTheSameFragment1(operationBodyMapper.getMappings());
			if(mappers.size() > 0) {
				mappers.add(operationBodyMapper);
				optimizer.optimizeDuplicateMappingsForMoveCode(new ArrayList<>(mappers), refactorings);
			}
		}
		else {
			refactorings.addAll(operationBodyMapper.getRefactoringsAfterPostProcessing());
		}
	}

	private UMLOperationBodyMapper createMapperForExtractAndMove(UMLOperation addedOperation,
			UMLOperationBodyMapper mapper, String className, AbstractCall addedOperationInvocation, Optional<List<AbstractCodeFragment>> leaves1Sublist, List<UMLOperation> addedOperations, boolean nested)
			throws RefactoringMinerTimedOutException {
		Map<String, String> parameterToArgumentMap2 = addedOperationInvocation.parameterToArgumentMap(addedOperation);
		UMLClassBaseDiff umlClassDiff = null;
		List<UMLAttribute> attributes = new ArrayList<UMLAttribute>();
		//the code path of the body of an enum constant ends with the name of the constant, i.e., p.Component.USER
		if(className.contains(".") && (isAnonymousClassName(className) || mapper.getContainer2().isDeclaredInAnonymousClass()) && addedOperationInvocation.getLANG().equals(Constants.JAVA)) {
			//add enclosing class fields + anonymous class fields
			umlClassDiff = getUMLClassDiff(className);
			if(umlClassDiff == null && mapper.getClassDiff() instanceof UMLClassBaseDiff enclosingClassDiff) {
				//the code path of the anonymous class may start with a constructor name, so the enclosing class is taken from the mapper
				umlClassDiff = enclosingClassDiff;
			}
			if(umlClassDiff != null) {
				attributes.addAll(umlClassDiff.originalClassAttributesOfType(addedOperation.getClassName()));
				for(UMLAnonymousClass anonymousClass : umlClassDiff.getOriginalClass().getAnonymousClassList()) {
					if(className.equals(anonymousClass.getCodePath())) {
						attributes.addAll(anonymousClass.attributesOfType(addedOperation.getClassName()));
						break;
					}
				}
			}
		}
		else {
			umlClassDiff = getUMLClassDiff(className);
			if(umlClassDiff == null) {
				for(UMLClassDiff classDiff : commonClassDiffList) {
					for(UMLAnonymousClass anonymousClass : classDiff.getAddedAnonymousClasses()) {
						if(className.equals(anonymousClass.getCodePath())) {
							umlClassDiff = classDiff;
							attributes.addAll(anonymousClass.attributesOfType(addedOperation.getClassName()));
							break;
						}
					}
					if(umlClassDiff != null) {
						break;
					}
				}
			}
			if(umlClassDiff != null) {
				attributes.addAll(umlClassDiff.originalClassAttributesOfType(addedOperation.getClassName()));
			}
		}
		Constants LANG2 = mapper.LANG2;
		Map<String, String> parameterToArgumentMap1 = new LinkedHashMap<String, String>();
		for(UMLAttribute attribute : attributes) {
			parameterToArgumentMap1.put(attribute.getName() + ".", "");
			parameterToArgumentMap2.put(LANG2.THIS_DOT, "");
		}
		if(addedOperationInvocation.getExpression() != null && !fieldMovedToTargetClass(addedOperationInvocation.getExpression(), addedOperation, umlClassDiff, LANG2)) {
			parameterToArgumentMap1.put(addedOperationInvocation.getExpression() + ".", "");
			parameterToArgumentMap2.put(LANG2.THIS_DOT, "");
		}
		UMLClassBaseDiff classDiff = getUMLClassDiff(addedOperation.getClassName());
		UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(mapper, addedOperation, parameterToArgumentMap1, parameterToArgumentMap2, classDiff, addedOperationInvocation, nested, leaves1Sublist, Optional.of(this));
		if(!nested) {
			CallTreeNode root = new CallTreeNode(mapper.getContainer1(), addedOperation, addedOperationInvocation);
			CallTree callTree = new CallTree(root);
			//filter added operations in the same class as addedOperation.getClassName(), or the C/C++ functions added in the files of the same directory,
			//i.e., ScharrDerivInvoker_impl of lkpyramid.dispatch.cpp calling ScharrDerivInvoker_SIMD of lkpyramid.simd.hpp (opencv 00833f98)
			List<UMLOperation> filteredAddedOperations = addedOperations.stream()
					.filter(op -> (op.getClassName().equals(addedOperation.getClassName()) || sameDirectoryCFunctions(op, addedOperation)) && !op.equals(addedOperation))
					.collect(Collectors.toList());
			generateCallTree(addedOperation, root, callTree, umlClassDiff, filteredAddedOperations);
			List<CallTreeNode> nodesInBreadthFirstOrder = callTree.getNodesInBreadthFirstOrder();
			for(int i=1; i<nodesInBreadthFirstOrder.size(); i++) {
				CallTreeNode node = nodesInBreadthFirstOrder.get(i);
				if(callTree.representedByCallWithoutExtractedCode(node, mapper.getContainer1())) {
					continue;
				}
				UMLOperationBodyMapper nestedMapper = createMapperForExtractAndMove(node.getInvokedOperation(), mapper, className, node.getInvocation(), leaves1Sublist, addedOperations, true);
				JsxElementPairs.map(nestedMapper, mapper, node);
				if((nestedMapper.getMappings().size() > 1 || (node.getInvocation() instanceof JsxElement && !nestedMapper.getMappings().isEmpty())) && extractAndMoveMatchCondition(nestedMapper, mapper, node.getInvocation()) && !containsRefactoringWithIdenticalMappings(nestedMapper)) {
					createExtractAndMoveMethodRefactoringBasedOnClassName(node.getInvokedOperation(), mapper,
							className, List.of(node.getInvocation()), nestedMapper, true);
					operationBodyMapper.addChildMapper(nestedMapper);
				}
				else {
					callTree.addCallWithoutExtractedCode(node);
				}
			}
		}
		return operationBodyMapper;
	}

	//the receiver was a field of another type, which the class of the added operation holds now, i.e., List<RecipeMatch> modifierItems -> RecipeMatchRegistry modifierItems
	//with the field List<RecipeMatch> items, so modifierItems.add(...) corresponds to items.add(...), and not to add(...) (TinkersConstruct 71820e57)
	private boolean fieldMovedToTargetClass(String receiver, UMLOperation addedOperation, UMLClassBaseDiff callerClassDiff, Constants LANG) {
		UMLAbstractClass targetClass = callerClassDiff != null ? findClassInChildModel(addedOperation.getClassName()) : null;
		if(targetClass == null) {
			return false;
		}
		String fieldName = receiver.startsWith(LANG.THIS_DOT) ? receiver.substring(LANG.THIS_DOT.length()) : receiver;
		List<UMLAttribute> attributesOfTargetType = callerClassDiff.originalClassAttributesOfType(addedOperation.getClassName());
		for(UMLAttribute attribute : callerClassDiff.getOriginalClass().getAttributes()) {
			if(attribute.getName().equals(fieldName) && attribute.getType() != null && !attributesOfTargetType.contains(attribute)) {
				for(UMLAttribute targetAttribute : targetClass.getAttributes()) {
					if(attribute.getType().equals(targetAttribute.getType())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean containsRefactoringWithIdenticalMappings(UMLOperationBodyMapper mapper) {
		Set<AbstractCodeMapping> newMappings = mapper.getMappings();
		for(Refactoring ref : this.refactorings) {
			if(ref instanceof ExtractOperationRefactoring extract) {
				Set<AbstractCodeMapping> oldMappings = extract.getBodyMapper().getMappings();
				if(ref.getRefactoringType().equals(RefactoringType.EXTRACT_OPERATION)) {
					int matches = 0;
					for(AbstractCodeMapping oldMapping : oldMappings) {
						for(AbstractCodeMapping newMapping : newMappings) {
							if(oldMapping.getFragment1().equals(newMapping.getFragment1()) ||
									oldMapping.getFragment2().equals(newMapping.getFragment2())) {
								matches++;
								break;
							}
						}
					}
					if(matches == oldMappings.size() && matches > 0) {
						return true;
					}
				}
				if(newMappings.containsAll(oldMappings) || oldMappings.containsAll(newMappings)) {
					return true;
				}
			}
		}
		return false;
	}

	private void generateCallTree(UMLOperation operation, CallTreeNode parent, CallTree callTree, UMLClassBaseDiff classDiff, List<UMLOperation> addedOperations) {
		List<AbstractCall> invocations = ExtractOperationDetection.callsIn(operation);
		for(UMLOperation addedOperation : addedOperations) {
			for(AbstractCall invocation : invocations) {
				if(invocation.matchesOperation(addedOperation, operation, classDiff, this)) {
					if(!callTree.containsInPathToRootOrSibling(parent, addedOperation)) {
						CallTreeNode node = new CallTreeNode(parent, operation, addedOperation, invocation);
						parent.addChild(node);
						generateCallTree(addedOperation, node, callTree, classDiff, addedOperations);
					}
				}
			}
		}
	}

	private boolean isAnonymousClassName(String className) {
		String anonymousID = className.substring(className.lastIndexOf(".")+1, className.length());
		return StringDistance.isNumeric(anonymousID) || Character.isLowerCase(anonymousID.charAt(0));
	}

	//the scope functions pass their receiver as the implicit lambda parameter, the other functions taking a lambda pass the elements of their receiver
	private static final Set<String> KOTLIN_SCOPE_FUNCTIONS_WITH_IT = Set.of("let", "also", "takeIf", "takeUnless");

	private static UMLType implicitLambdaParameterType(AbstractCall invocation, Map<String, Set<VariableDeclaration>> variableDeclarationMap, Map<String, VariableDeclaration> childFieldDeclarationMap) {
		VariableDeclarationContainer container = invocation.getContainer();
		//the innermost lambda without parameters enclosing the call, which is the container of the call made directly in its body
		LambdaExpressionObject lambda = null;
		if(container instanceof LambdaExpressionObject enclosingLambda) {
			if(!enclosingLambda.getParameters().isEmpty()) {
				return null;
			}
			lambda = enclosingLambda;
			container = enclosingLambda.getOwner();
		}
		if(container == null) {
			return null;
		}
		for(LambdaExpressionObject l : lambda != null ? List.<LambdaExpressionObject>of() : container.getAllLambdas()) {
			if(l.getParameters().isEmpty() && l.getLocationInfo().subsumes(invocation.getLocationInfo()) &&
					(lambda == null || lambda.getLocationInfo().subsumes(l.getLocationInfo()))) {
				lambda = l;
			}
		}
		if(lambda == null) {
			return null;
		}
		//the innermost call taking the lambda
		AbstractCall caller = null;
		for(AbstractCall call : container.getAllOperationInvocations()) {
			if(call != invocation && call.getLocationInfo().subsumes(lambda.getLocationInfo()) && !lambda.getLocationInfo().subsumes(call.getLocationInfo()) &&
					(caller == null || caller.getLocationInfo().subsumes(call.getLocationInfo()))) {
				caller = call;
			}
		}
		if(caller == null || caller.getExpression() == null) {
			return null;
		}
		VariableDeclaration receiver = null;
		if(variableDeclarationMap.containsKey(caller.getExpression())) {
			Set<VariableDeclaration> declarations = variableDeclarationMap.get(caller.getExpression());
			if(declarations.size() == 1) {
				receiver = declarations.iterator().next();
			}
		}
		else if(childFieldDeclarationMap != null) {
			receiver = childFieldDeclarationMap.get(caller.getExpression());
		}
		if(receiver == null) {
			return null;
		}
		UMLType receiverType = receiver.getType();
		List<UMLType> elementTypes = receiverType != null && !(receiverType instanceof InferredType) ? receiverType.getTypeArguments() : List.of();
		if((receiverType == null || receiverType instanceof InferredType) && receiver.getInitializer() != null) {
			//a collection created by a factory function with its element type, i.e., mutableListOf<Closeable>()
			AbstractCall factory = receiver.getInitializer().invocationCoveringEntireFragment();
			if(factory != null && factory.getExpression() == null && factory.getName().endsWith("Of")) {
				elementTypes = factory.getTypeArguments();
			}
			receiverType = null;
		}
		if(KOTLIN_SCOPE_FUNCTIONS_WITH_IT.contains(caller.getName())) {
			return receiverType;
		}
		return elementTypes.size() == 1 ? elementTypes.get(0) : null;
	}

	//a call without a receiver calls the operation declared in the class of the caller or its ancestors, i.e., Iterators.clear(internalEntryIterator()) in TreeMultiset
	//calls TreeMultiset.internalEntryIterator(), and not internalEntryIterator() of ForwardingNavigableMap.StandardDescendingMap (guava 2a11c2a3)
	private boolean callsOperationOfCallerClass(AbstractCall invocation, UMLOperation addedOperation, VariableDeclarationContainer caller, UMLAbstractClassDiff classDiff) {
		//the call may only pass an object of the class of the added operation as an argument
		if(!invocation.expressionIsNullOrThis() || !invocation.getName().equals(addedOperation.getName())) {
			return false;
		}
		for(UMLAnonymousClass anonymousClass : caller.getAnonymousClassList()) {
			if(anonymousClass.getLocationInfo().subsumes(invocation.getLocationInfo()) && declaresCalledOperation(anonymousClass, invocation, caller, classDiff)) {
				return !anonymousClass.getOperations().contains(addedOperation);
			}
		}
		UMLAbstractClass umlClass = findClassInChildModel(caller.getClassName());
		Set<UMLAbstractClass> visited = new HashSet<UMLAbstractClass>();
		while(umlClass != null && visited.add(umlClass)) {
			if(umlClass.getName().equals(addedOperation.getClassName())) {
				return false;
			}
			if(declaresCalledOperation(umlClass, invocation, caller, classDiff)) {
				//the added operation may override the called one
				return !isSubclassOf(addedOperation.getClassName(), umlClass.getName());
			}
			umlClass = umlClass instanceof UMLClass subclass && subclass.getSuperclass() != null ? findClassInChildModel(subclass.getSuperclass().getClassType()) : null;
		}
		return false;
	}

	//the caller already called an overload, which is still declared, and now calls the added overload, thus nothing is extracted from the caller,
	//i.e., buildLogReadResult(List.of(tp0)) -> buildLogReadResult(Map.of(tp0, new LogOffsetMetadata(0, 1, 0))) (kafka ea6afaa4)
	boolean switchedToAddedOverload(UMLOperationBodyMapper operationBodyMapper) {
		if(!(operationBodyMapper.getContainer2() instanceof UMLOperation addedOperation)) {
			return false;
		}
		UMLAbstractClass parentClass = findClassInParentModel(addedOperation.getClassName());
		UMLAbstractClass childClass = findClassInChildModel(addedOperation.getClassName());
		if(parentClass == null || childClass == null) {
			return false;
		}
		boolean switched = false;
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			AbstractCall call1 = mapping.getFragment1().invocationCoveringEntireFragment();
			AbstractCall call2 = mapping.getFragment2().invocationCoveringEntireFragment();
			if(call1 == null || call2 == null || !call1.getName().equals(addedOperation.getName()) || !call2.getName().equals(addedOperation.getName()) ||
					shareArgument(call1, call2) || shareArgument(call1, operationBodyMapper.getOperationInvocation())) {
				return false;
			}
			boolean stillDeclared = false;
			for(UMLOperation operation : parentClass.getOperations()) {
				if(operation.getName().equals(call1.getName()) && childClass.containsOperationWithTheSameSignature(operation) &&
						call1.matchesOperation(operation, operationBodyMapper.getContainer1(), operationBodyMapper.getClassDiff(), this)) {
					stillDeclared = true;
					break;
				}
			}
			if(!stillDeclared) {
				return false;
			}
			switched = true;
		}
		return switched;
	}

	//an argument of a call is passed, or used within an argument of the other call, i.e., print(checkNotNull(s).toString().toCharArray()) and print(s, getCursorPosition())
	private static boolean shareArgument(AbstractCall call1, AbstractCall call2) {
		if(call1.arguments().isEmpty() || call2 == null) {
			return true;
		}
		for(String argument1 : call1.arguments()) {
			for(String argument2 : call2.arguments()) {
				if(argument1.equals(argument2) || ReplacementUtil.contains(argument1, argument2) || ReplacementUtil.contains(argument2, argument1)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean declaresCalledOperation(UMLAbstractClass umlClass, AbstractCall invocation, VariableDeclarationContainer caller, UMLAbstractClassDiff classDiff) {
		for(UMLOperation operation : umlClass.getOperations()) {
			if(operation.getName().equals(invocation.getName()) && invocation.matchesOperation(operation, caller, classDiff, this)) {
				return true;
			}
		}
		return false;
	}

	private boolean conflictingExpression(AbstractCall invocation, UMLOperation addedOperation, Map<String, Set<VariableDeclaration>> variableDeclarationMap, Map<String, VariableDeclaration> childFieldDeclarationMap) {
		String expression = invocation.getExpression();
		if(expression != null && expression.startsWith(invocation.getLANG().THIS_DOT)) {
			expression = expression.substring(invocation.getLANG().THIS_DOT.length());
		}
		if(expression != null && expression.startsWith("((") && expression.contains(")")) {
			expression = expression.substring(2, expression.indexOf(")"));
		}
		//the implicit lambda parameter has the type of the element of the collection the lambda iterates, i.e., it in closeables.forEach { it.close() } with closeables = mutableListOf<Closeable>()
		UMLType implicitParameterType = expression != null && expression.equals("it") && invocation.getLANG().equals(Constants.KOTLIN) ?
				implicitLambdaParameterType(invocation, variableDeclarationMap, childFieldDeclarationMap) : null;
		if(implicitParameterType != null) {
			return !addedOperation.getNonQualifiedClassName().equals(implicitParameterType.getClassType()) && !superclassRelationship(addedOperation, implicitParameterType);
		}
		if(expression != null && variableDeclarationMap.containsKey(expression)) {
			Set<VariableDeclaration> variableDeclarations = variableDeclarationMap.get(expression);
			UMLClassBaseDiff classDiff = getUMLClassDiff(addedOperation.getClassName());
			boolean superclassRelationship = false;
			for(VariableDeclaration variableDeclaration : variableDeclarations) {
				UMLType type = variableDeclaration.getType();
				if(classDiff != null && type != null && classDiff.getNewSuperclass() != null &&
						classDiff.getNewSuperclass().equals(type) && callThroughSupertype(addedOperation, type)) {
					superclassRelationship = true;
				}
				if(type != null && type.isInferred()) {
					UMLType initializerType = variableDeclaration.getScope().subsumes(invocation.getLocationInfo()) ? typeOfCallInitializer(variableDeclaration) : null;
					if(initializerType != null && !addedOperation.getNonQualifiedClassName().equals(initializerType.getReferencedClassType()) && !superclassRelationship(addedOperation, initializerType)) {
						return true;
					}
				}
				else if(type != null && !addedOperation.getNonQualifiedClassName().equals(type.getReferencedClassType()) && !superclassRelationship) {
					return true;
				}
			}
		}
		else if(expression != null && childFieldDeclarationMap != null && childFieldDeclarationMap.containsKey(expression)) {
			VariableDeclaration variableDeclaration = childFieldDeclarationMap.get(expression);
			UMLType type = variableDeclaration.getType();
			boolean superclassRelationship = superclassRelationship(addedOperation, type);
			String addedOperationClassName = addedOperation.getNonQualifiedClassName();
			String outerClassName = null;
			if(addedOperation.getClassName().length() > addedOperation.getNonQualifiedClassName().length()) {
				String addedOperationFullQualifiedClassName = addedOperation.getClassName().substring(0, addedOperation.getClassName().lastIndexOf(addedOperationClassName)-1);
				if(addedOperationFullQualifiedClassName.contains(".")) {
					String name = addedOperationFullQualifiedClassName.substring(addedOperationFullQualifiedClassName.lastIndexOf(".")+1, addedOperationFullQualifiedClassName.length());
					if(name.length() > 0 && Character.isUpperCase(name.charAt(0))) {
						outerClassName = name;
					}
				}
			}
			if(type != null && !type.isInferred() && !addedOperationClassName.equals(type.getReferencedClassType()) && !type.getClassType().equals(outerClassName) && !superclassRelationship) {
				return true;
			}
		}
		return false;
	}

	//the type returned by the method, whose call initializes a variable without a written type, i.e., IStreamGeometryBuilder for var builder = factory.CreateStreamGeometryBuilder(); (Avalonia fd6f6fff),
	//or null if it is unknown, as the methods of the model with this name and number of arguments do not return the same type
	private UMLType typeOfCallInitializer(VariableDeclaration variableDeclaration) {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		AbstractCall call = initializer != null ? initializer.invocationCoveringEntireFragment() : null;
		if(call == null || !initializer.getString().equals(call.actualString())) {
			return null;
		}
		UMLType returnType = null;
		for(UMLClass umlClass : childModel.getClassList()) {
			for(UMLOperation operation : umlClass.getOperations()) {
				if(operation.getName().equals(call.getName()) && acceptsArguments(operation, call)) {
					UMLType type = operation.getReturnParameter() != null ? operation.getReturnParameter().getType() : null;
					if(type == null || type.isInferred() || operation.getTypeParameterNames().contains(type.getClassType()) || (returnType != null && !returnType.equals(type))) {
						return null;
					}
					returnType = type;
				}
			}
		}
		return returnType;
	}

	//a call may omit the arguments of optional parameters, i.e., CreateStreamGeometryBuilder() calling CreateStreamGeometryBuilder(IGeometryImpl? source = null)
	private static boolean acceptsArguments(UMLOperation operation, AbstractCall call) {
		return call.arguments().size() <= operation.getParametersWithoutReturnType().size() || operation.hasVarargsParameter();
	}

	private static boolean overridesSupertypeMethod(UMLOperation operation) {
		return operation.hasOverrideAnnotation() || operation.getModifiers().stream().anyMatch(modifier -> modifier.getKeyword().equals("override"));
	}

	//a call on a receiver of a library supertype dispatches to the overriding methods of all its implementations, so it is not a call to an extracted method overriding the library method,
	//i.e., it.close() on a Closeable in closeables.forEach { it.close() } is not a call to RandomAccessHprofReader.close() overriding Closeable.close(),
	//while a call on a supertype of the project is, i.e., params.getSerializer(...) on NetworkParameters calling AbstractBitcoinNetParams.getSerializer(...)
	private boolean callThroughSupertype(UMLOperation addedOperation, UMLType type) {
		return type == null || !overridesSupertypeMethod(addedOperation) || findClassInChildModel(type.getClassType()) != null;
	}

	private boolean superclassRelationship(UMLOperation addedOperation, UMLType type) {
		boolean supertypeCall = callThroughSupertype(addedOperation, type);
		UMLClassBaseDiff classDiff = getUMLClassDiff(addedOperation.getClassName());
		if(supertypeCall && classDiff != null && type != null) {
			if(classDiff.getNewSuperclass() != null && classDiff.getNewSuperclass().equals(type)) {
				return true;
			}
			for(UMLType interfaceType : classDiff.getNextClass().getImplementedInterfaces()) {
				if(interfaceType.equals(type)) {
					return true;
				}
			}
			
		}
		UMLClassBaseDiff delegateClassDiff = getUMLClassDiff(type);
		if(delegateClassDiff != null && type != null) {
			//check for possible delegation
			for(UMLOperation operation : delegateClassDiff.getAddedOperations()) {
				List<AbstractCall> invocations = operation.getAllOperationInvocations();
				for(AbstractCall invocation : invocations) {
					if(invocation.matchesOperation(addedOperation, operation, delegateClassDiff, this)) {
						return true;
					}
				}
			}
			for(UMLOperationBodyMapper mapper : delegateClassDiff.getOperationBodyMapperList()) {
				List<AbstractCall> invocations = mapper.getContainer2().getAllOperationInvocations();
				for(AbstractCall invocation : invocations) {
					if(invocation.matchesOperation(addedOperation, mapper.getContainer2(), delegateClassDiff, this)) {
						return true;
					}
				}
			}
		}
		UMLClass addedClass = getAddedClass(addedOperation.getClassName());
		if(supertypeCall && addedClass != null && type != null) {
			if(addedClass.getSuperclass() != null && addedClass.getSuperclass().equals(type)) {
				return true;
			}
			for(UMLType interfaceType : addedClass.getImplementedInterfaces()) {
				if(interfaceType.equals(type)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean anotherAddedMethodExistsWithBetterMatchingInvocationExpression(AbstractCall invocation, UMLOperation addedOperation, List<UMLOperation> addedOperations) {
		String expression = invocation.getExpression();
		if(expression != null) {
			for(UMLOperation operation : addedOperations) {
				UMLClassBaseDiff classDiff = getUMLClassDiff(operation.getClassName());
				boolean isInterface = classDiff != null ? classDiff.nextClass.isInterface() : false;
				if(!operation.equals(addedOperation) && !operation.getNonQualifiedClassName().equals(addedOperation.getNonQualifiedClassName()) && addedOperation.equalSignature(operation) && !operation.isAbstract() && !isInterface) {
					if(expression.equals(operation.getNonQualifiedClassName())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	//a return statement of a single variable, i.e., return added; or return this.attributes;
	static boolean returnsVariable(AbstractCodeFragment fragment, Constants LANG) {
		return fragment.getVariables().size() == 1 &&
				fragment.getString().equals(LANG.RETURN_SPACE + fragment.getVariables().get(0).getString() + LANG.STATEMENT_TERMINATION);
	}

	//a call in the statement with the receiver and the arguments of the given call, which is the same call under another name
	private static boolean callWithSameReceiverAndArguments(AbstractCodeFragment fragment, AbstractCall call) {
		for(AbstractCall invocation : fragment.getMethodInvocations()) {
			if(Objects.equals(invocation.getExpression(), call.getExpression()) && invocation.equalArguments(call)) {
				return true;
			}
		}
		return false;
	}

	private static boolean storesParameterInField(AbstractCodeFragment fragment, VariableDeclarationContainer container, Constants LANG) {
		for(String parameterName : container.getParameterNameList()) {
			if(fragment.getString().equals(LANG.THIS_DOT + parameterName + LANG.ASSIGNMENT + parameterName + LANG.STATEMENT_TERMINATION)) {
				return true;
			}
		}
		return false;
	}

	private boolean extractAndMoveMatchCondition(UMLOperationBodyMapper operationBodyMapper, UMLOperationBodyMapper parentMapper, AbstractCall addedOperationInvocation) {
		Constants LANG1 = operationBodyMapper.LANG1;
		Constants LANG2 = operationBodyMapper.LANG2;
		List<AbstractCodeMapping> mappingList = new ArrayList<AbstractCodeMapping>(operationBodyMapper.getMappings());
		if(operationBodyMapper.containsOnlySystemCalls() || ExtractOperationDetection.systemCallReplacedWithDelegation(operationBodyMapper) ||
				ExtractOperationDetection.onlyReturnedParameterExtracted(operationBodyMapper) || switchedToAddedOverload(operationBodyMapper)) {
			return false;
		}
		//a constructor, which only stores its parameters in fields, initializes the instance of an extracted class, and extracts no code,
		//i.e., this.street = street; in Address(street, city, postalCode) called by new Address(street, city, postalCode) in the constructor of CustomerProfile,
		//or reached through the delegation this(false, false, null) of the constructor new TargetDeviceOptions() calls (buck 1c7c03dd)
		if(operationBodyMapper.getContainer2().isConstructor() && !mappingList.isEmpty() && mappingList.stream().allMatch(m -> storesParameterInField(m.getFragment2(), operationBodyMapper.getContainer2(), LANG2))) {
			return false;
		}
		if(addedOperationInvocation.getContainer() != null && parentMapper.getMappings().isEmpty()) {
			for(UMLAnonymousClass anonymous : addedOperationInvocation.getContainer().getAnonymousClassList()) {
				if(anonymous.getLocationInfo().subsumes(addedOperationInvocation.getLocationInfo())) {
					return false;
				}
			}
		}
		if(operationBodyMapper.getContainer2().isGetter() && mappingList.size() == 1) {
			List<AbstractCodeMapping> parentMappingList = new ArrayList<AbstractCodeMapping>(parentMapper.getMappings());
			AbstractCodeMapping callerMapping = null;
			for(AbstractCodeMapping mapping : parentMappingList) {
				if(mapping.getFragment2().getMethodInvocations().contains(addedOperationInvocation)) {
					callerMapping = mapping;
				}
				if(mapping.getFragment1().equals(mappingList.get(0).getFragment1()) && mapping.isExact()) {
					return false;
				}
				//the expression of a composite statement is extracted only if the composite statement calls the extracted method in its place and the extracted method
				//computes more than a returned variable, i.e., if(range.start == Character.MIN_VALUE) -> if(range.isStartMin()) in the inner class CharRange.CharacterIterator
				//(commons-lang e66ad3dd), but not for(nuri : added) -> for(nuri : assignment.getAdded()) for getAdded() returning added (voltdb 7527cfc7),
				//and not if the expression is still in place, i.e., if(ser == null) -> if(ser == null && !delegateType.isJavaLangObject()) (JacksonDatabind 15)
				if(mapping instanceof CompositeStatementObjectMapping) {
					CompositeStatementObjectMapping compositeMapping = (CompositeStatementObjectMapping)mapping;
					CompositeStatementObject fragment1 = (CompositeStatementObject)compositeMapping.getFragment1();
					for(AbstractExpression expression : fragment1.getExpressions()) {
						if(expression.equals(mappingList.get(0).getFragment1()) &&
								(!compositeMapping.getFragment2().getMethodInvocations().contains(addedOperationInvocation) || returnsVariable(mappingList.get(0).getFragment2(), LANG2) ||
								compositeMapping.getFragment2().getString().contains(expression.getString()))) {
							return false;
						}
					}
				}
			}
			//the caller statement called the method before, i.e., overrideMetadata.getExpectedBeanName() -> overrideMetadata.getBeanName() for getExpectedBeanName renamed to
			//getBeanName (spring-framework 2d33aac3), and not a statement mapped by its identical body, whose replaced condition is the extracted code
			if(callerMapping != null && (callerMapping.isExact() || (callerMapping.getReplacements().isEmpty() && callWithSameReceiverAndArguments(callerMapping.getFragment1(), addedOperationInvocation)))) {
				return false;
			}
			String fragment1 = mappingList.get(0).getFragment1().getString();
			String fragment2 = mappingList.get(0).getFragment2().getString();
			if(operationBodyMapper.getContainer1().isGetter()) {
				if(fragment1.equals(LANG1.RETURN_THIS) || fragment2.equals(LANG2.RETURN_THIS)) {
					return false;
				}
			}
			if(fragment1.startsWith(LANG1.RETURN_SPACE) && fragment2.startsWith(LANG2.RETURN_SPACE)) {
				for(UMLAnonymousClass anonymousClass : operationBodyMapper.getContainer1().getAnonymousClassList()) {
					if(anonymousClass.getLocationInfo().subsumes(mappingList.get(0).getFragment1().getLocationInfo()) &&
							parentMapper.getContainer2().getAnonymousClassList().isEmpty()) {
						return false;
					}
				}
				UMLOperation extractedOperation = operationBodyMapper.getOperation2();
				//an operation without a declared return type has no type to compare, i.e., getPushActions() in JavaScript (matrix-js-sdk 71f23ffc)
				if(extractedOperation != null && extractedOperation.getReturnParameter() != null) {
					UMLType returnType = extractedOperation.getReturnParameter().getType();
					String fragment1VariableName = fragment1.substring(LANG1.RETURN_SPACE.length(), fragment1.indexOf(LANG1.STATEMENT_TERMINATION));
					VariableDeclaration fragment1VariableDeclaration = operationBodyMapper.getContainer1().getVariableDeclaration(fragment1VariableName);
					if(fragment1VariableDeclaration != null) {
						if(!returnType.equals(fragment1VariableDeclaration.getType())) {
							return false;
						}
					}
				}
			}
		}
		if(mappingList.size() == 1 && mappingList.get(0).getFragment1() instanceof AbstractExpression) {
			AbstractExpression expression = (AbstractExpression)mappingList.get(0).getFragment1();
			AbstractCall call = expression.invocationCoveringEntireFragment();
			if(call != null && call.identicalName(addedOperationInvocation) && call.equalArguments(addedOperationInvocation)) {
				return false;
			}
		}
		if(mappingList.size() == 1 && mappingList.get(0).getFragment1() instanceof StatementObject) {
			AbstractCall invocation1 = mappingList.get(0).getFragment1().invocationCoveringEntireFragment();
			AbstractCall invocation2 = mappingList.get(0).getFragment2().invocationCoveringEntireFragment();
			if(invocation1 != null && invocation2 != null && invocation1.getExpression() != null && invocation2.getExpression() != null) {
				String expression1 = invocation1.getExpression();
				String expression2 = invocation2.getExpression();
				if(expression1.startsWith(LANG1.THIS_DOT)) {
					expression1 = expression1.substring(LANG1.THIS_DOT.length());
				}
				if(expression2.startsWith(LANG2.THIS_DOT)) {
					expression2 = expression2.substring(LANG2.THIS_DOT.length());
				}
				if(!expression1.equals(expression2) && operationBodyMapper.getClassDiff() != null) {
					UMLAttribute attr1 = operationBodyMapper.getClassDiff().findAttributeInNextClass(expression1);
					UMLAttribute attr2 = operationBodyMapper.getClassDiff().findAttributeInNextClass(expression2);
					if(attr1 != null && attr2 != null) {
						boolean matchFound = false;
						for(UMLAttributeDiff diff : operationBodyMapper.getClassDiff().getAttributeDiffList()) {
							if(diff.getRemovedAttribute().equals(attr1) && diff.getAddedAttribute().equals(attr2)) {
								matchFound = true;
								break;
							}
						}
						if(!matchFound) {
							return false;
						}
					}
				}
				if(invocation1.isSuperCall() && invocation2.isSuperCall()) {
					return false;
				}
			}
			AbstractCodeFragment fragment1 = mappingList.get(0).getFragment1();
			AbstractCodeFragment fragment2 = mappingList.get(0).getFragment2();
			if(parentMapper.getContainer2().isDelegate() == null &&
					fragment1.getVariables().size() == 1 && fragment2.getVariables().size() == 1 &&
					fragment1.getString().equals(LANG1.RETURN_SPACE + fragment1.getVariables().get(0).getString() + LANG1.STATEMENT_TERMINATION) &&
					fragment2.getString().equals(LANG2.RETURN_SPACE + fragment2.getVariables().get(0).getString() + LANG2.STATEMENT_TERMINATION)) {
				return false;
			}
		}
		if(operationBodyMapper.getContainer2().getBodyHashCode() == parentMapper.getContainer2().getBodyHashCode()) {
			return false;
		}
		//a return of an entirely different expression from a nested function is no evidence of the extraction, i.e., return queryStorage; -> return !!wrapperState.connectionsStore...; (compass 00209272)
		int mappings = operationBodyMapper.mappingsWithoutBlocks() - operationBodyMapper.lambdaShellMappings() - operationBodyMapper.nestedReplacedReturnMappings();
		int nonMappedElementsT1 = operationBodyMapper.nonMappedElementsT1();
		int nonMappedElementsT2 = operationBodyMapper.nonMappedElementsT2();
		List<AbstractCodeMapping> exactMatchList = operationBodyMapper.getExactMatches();
		List<AbstractCodeMapping> exactMatchListWithoutMatchesInNestedContainers = operationBodyMapper.getExactMatchesWithoutMatchesInNestedContainers();
		int exactMatches = exactMatchList.size();
		int exactMatchesWithoutMatchesInNestedContainers = exactMatchListWithoutMatchesInNestedContainers.size();
		return mappings > 0 && (mappings > nonMappedElementsT2 || (mappings > 1 && mappings >= nonMappedElementsT2) || operationBodyMapper.getChildMappers().size() > 0 ||
				(exactMatches == mappings && nonMappedElementsT1 == 0) ||
				(exactMatchesWithoutMatchesInNestedContainers == 1 && !exactMatchListWithoutMatchesInNestedContainers.get(0).getFragment1().throwsNewException() && nonMappedElementsT2-exactMatchesWithoutMatchesInNestedContainers <= 10) ||
				(exactMatches > 1 && nonMappedElementsT2-exactMatches < 20) ||
				(mappings == 1 && mappings > operationBodyMapper.nonMappedLeafElementsT2()));
	}

	private void checkForMatchedOperationMovesInAddedClasses() throws RefactoringMinerTimedOutException {
		List<UMLOperation> convertedToInterfaceOperations = getRemovedOperationsConvertedToAbstractInCommonClasses();
		List<UMLOperation> allOperationsInAddedClasses = getOperationsInAddedClasses();
		if(condition(allOperationsInAddedClasses.size(), convertedToInterfaceOperations.size())) {
			checkForOperationMoves(allOperationsInAddedClasses, convertedToInterfaceOperations);
		}
	}

	private void checkForOperationMovesIncludingRemovedAndAddedClasses() throws RefactoringMinerTimedOutException {
		Set<UMLType> interfacesImplementedByAddedClasses = new LinkedHashSet<UMLType>();
		for(UMLClass addedClass : addedClasses) {
			interfacesImplementedByAddedClasses.addAll(addedClass.getImplementedInterfaces());
			UMLType superclass = addedClass.getSuperclass();
			if(superclass != null && superclass.getClassType().startsWith("Abstract")) {
				interfacesImplementedByAddedClasses.add(superclass);
			}
		}
		Set<UMLType> interfacesImplementedByRemovedClasses = new LinkedHashSet<UMLType>();
		for(UMLClass removedClass : removedClasses) {
			interfacesImplementedByRemovedClasses.addAll(removedClass.getImplementedInterfaces());
			UMLType superclass = removedClass.getSuperclass();
			if(superclass != null && superclass.getClassType().startsWith("Abstract")) {
				interfacesImplementedByRemovedClasses.add(superclass);
			}
		}
		Set<UMLType> interfaceIntersection = new LinkedHashSet<UMLType>(interfacesImplementedByAddedClasses);
		interfaceIntersection.retainAll(interfacesImplementedByRemovedClasses);
		interfaceIntersection.remove(UMLType.syntheticType("Serializable", Constants.JAVA));
		List<UMLOperation> addedOperations = getAddedAndExtractedOperationsInCommonClasses();
		addedOperations.addAll(getAddedOperationsInMovedAndRenamedClasses());
		for(UMLClass addedClass : addedClasses) {
			if(!addedClass.implementsInterface(interfaceIntersection) && !addedClass.extendsSuperclass(interfaceIntersection) && !outerClassMovedOrRenamed(addedClass)) {
				UMLClassBaseDiff parentModule = getUMLClassDiff(addedClass.getPackageName() + ".__module__");
				List<UMLOperation> addedClassOperations = new ArrayList<UMLOperation>();
				if(parentModule != null) {
					for(UMLOperation op : addedClass.getOperations()) {
						if(!parentModule.containsMapperForOperation2(op)) {
							addedClassOperations.add(op);
						}
					}
				}
				else {
					addedClassOperations.addAll(addedClass.getOperations());
				}
				addedOperations.addAll(addedClassOperations);
				if(PathFileUtils.isTypeScriptFile(addedClass.getSourceFile())) {
					for(UMLOperation op : addedClassOperations) {
						addedOperations.addAll(op.getNestedOperations());
						for(UMLAnonymousClass anonymous : op.getAnonymousClassList()) {
							addedOperations.addAll(anonymous.getOperations());
						}
					}
				}
			}
			else if(addedOperations.size() <= MAXIMUM_NUMBER_OF_COMPARED_METHODS &&
					addedClass.getOperationsWithOverrideAnnotation().size() > 0) {
				addedOperations.addAll(addedClass.getOperations());
			}
		}
		List<UMLOperation> removedOperations = new ArrayList<UMLOperation>();
		for(UMLClass removedClass : removedClasses) {
			if(!removedClass.implementsInterface(interfaceIntersection) && !removedClass.extendsSuperclass(interfaceIntersection) && !outerClassMovedOrRenamed(removedClass)) {
				UMLClassBaseDiff parentModule = getUMLClassDiff(removedClass.getPackageName() + ".__module__");
				List<UMLOperation> removedClassOperations = new ArrayList<UMLOperation>();
				if(parentModule != null) {
					for(UMLOperation op : removedClass.getOperations()) {
						if(!parentModule.containsMapperForOperation1(op)) {
							removedClassOperations.add(op);
						}
					}
				}
				else {
					removedClassOperations.addAll(removedClass.getOperations());
				}
				removedOperations.addAll(removedClassOperations);
				if(PathFileUtils.isTypeScriptFile(removedClass.getSourceFile())) {
					for(UMLOperation op : removedClassOperations) {
						removedOperations.addAll(op.getNestedOperations());
						for(UMLAnonymousClass anonymous : op.getAnonymousClassList()) {
							removedOperations.addAll(anonymous.getOperations());
						}
					}
				}
			}
			else if(addedOperations.size() <= MAXIMUM_NUMBER_OF_COMPARED_METHODS && removedOperations.size() <= MAXIMUM_NUMBER_OF_COMPARED_METHODS &&
					removedClass.getOperationsWithOverrideAnnotation().size() > 0) {
				removedOperations.addAll(removedClass.getOperations());
			}
		}
		List<UMLOperation> removedOperations1 = getRemovedOperationsInCommonClasses();
		List<UMLOperation> removedOperations2 = getRemovedOperationsInCommonMovedRenamedClasses();
		if(condition(addedOperations.size(), removedOperations.size() + removedOperations2.size())) {
			for(UMLOperation operation : removedOperations2) {
				if(removedOperations1.contains(operation)) {
					removedOperations.add(operation);
				}
				else if(!operation.isGetter() && !operation.isSetter() && !operation.isMultiSetter()) {
					removedOperations.add(operation);
				}
			}
		}
		else {
			removedOperations.addAll(removedOperations1);
		}
		if(condition(addedOperations.size(), removedOperations.size())) {
			checkForOperationMoves(addedOperations, removedOperations);
		}
	}

	private void inferPushDownRefactorings() throws RefactoringMinerTimedOutException {
		List<UMLOperation> addedOperations = getAddedOperationsInCommonClasses();
		for(UMLClassDiff diff : commonClassDiffList) {
			for(UMLOperationBodyMapper mapper : diff.getOperationBodyMapperList()) {
				if(mapper.getOperationSignatureDiff().isPresent() && mapper.getOperationSignatureDiff().get().isAbstractionChanged() && mapper.getOperation2().isAbstract()) {
					for(UMLOperation addedOperation : addedOperations) {
						if(addedOperation.equalSignature(mapper.getOperation1())) {
							UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(mapper.getOperation1(), addedOperation, diff);
							createRefactoring(mapper.getOperation1(), addedOperation, operationBodyMapper, false);
							deleteAddedOperation(addedOperation);
						}
					}
				}
			}
		}
	}

	//detects subclasses that redeclare their own JUnit4/JUnit5 DataProvider pair for a @ParameterizedTest
	//method they inherit but do not override - a real JUnit5 pattern where a bare/same-named
	//@MethodSource is resolved against the runtime test class via Java static-method hiding, so each
	//subclass can supply its own data for an inherited parameterized test without overriding it
	private void checkForSubclassDataProviderOverrides() throws RefactoringMinerTimedOutException {
		List<ParameterizeTestRefactoring> parameterizeTestRefactorings = new ArrayList<ParameterizeTestRefactoring>();
		for(Refactoring r : refactorings) {
			if(r instanceof ParameterizeTestRefactoring) {
				ParameterizeTestRefactoring parameterizeTestRefactoring = (ParameterizeTestRefactoring) r;
				if(parameterizeTestRefactoring.getDataProviderAfter() != null) {
					parameterizeTestRefactorings.add(parameterizeTestRefactoring);
				}
			}
		}
		if(parameterizeTestRefactorings.isEmpty()) {
			return;
		}
		for(UMLClassDiff subclassDiff : commonClassDiffList) {
			UMLType superclassType = subclassDiff.getNextClass().getSuperclass();
			if(superclassType == null) {
				continue;
			}
			UMLClassBaseDiff superclassDiff = getUMLClassDiff(superclassType);
			if(superclassDiff == null) {
				//matches(UMLType) only handles an unqualified suffix match; fall back to an exact
				//name match for a fully-qualified superclass reference (e.g. a cross-package extends)
				superclassDiff = getUMLClassDiff(superclassType.getClassType());
			}
			if(superclassDiff == null) {
				continue;
			}
			for(ParameterizeTestRefactoring parentRefactoring : parameterizeTestRefactorings) {
				UMLOperation parentTestOperation = parentRefactoring.getParameterizedTestOperation();
				if(!parentTestOperation.getClassName().equals(superclassDiff.getNextClassName())) {
					continue;
				}
				//compare full signature, not just name: a subclass's own same-named DataProvider
				//redeclaration (the bare @MethodSource convention) must not be mistaken for a local
				//override of the (differently-signatured) test method itself
				boolean locallyOverridden = false;
				for(UMLOperation op : subclassDiff.getNextClass().getOperations()) {
					if(op.equalSignature(parentTestOperation)) {
						locallyOverridden = true;
						break;
					}
				}
				if(locallyOverridden) {
					continue;
				}
				//resolveDataProviderMapping already builds a standalone UMLOperationBodyMapper for the
				//pair, reachable via override.getBodyMapper() - it is intentionally not registered in
				//subclassDiff's own operationBodyMapperList, since doing so makes model-wide cross-class
				//passes (e.g. consistent-rename inference) misreport it as a genuine method rename
				//between two methods that only coincidentally share the DataProvider's identity
				ParameterizeTestRefactoring.DataProviderOverride override =
						subclassDiff.resolveDataProviderMapping(parentTestOperation, subclassDiff.getRemovedOperations());
				if(override != null) {
					parentRefactoring.addDataProviderOverride(override);
				}
			}
		}
	}

	private void checkForOperationMovesBetweenCommonClasses() throws RefactoringMinerTimedOutException {
		List<UMLOperation> addedOperations = getAddedAndExtractedOperationsInCommonClasses();
		addedOperations.addAll(getAddedOperationsInMovedAndRenamedClasses());
		List<UMLOperation> removedOperations = getRemovedOperationsInCommonMovedRenamedClasses();
		if(condition(addedOperations.size(), removedOperations.size())) {
			checkForOperationMoves(addedOperations, removedOperations);
		}
	}

	private boolean condition(int size1, int size2) {
		if(partialModel()) {
			return size1 <= MAXIMUM_NUMBER_OF_COMPARED_METHODS && size2 <= MAXIMUM_NUMBER_OF_COMPARED_METHODS;
		}
		else {
			return (size1 <= MAXIMUM_NUMBER_OF_COMPARED_METHODS || size2 <= MAXIMUM_NUMBER_OF_COMPARED_METHODS) &&
					size1*size2 <= MAXIMUM_NUMBER_OF_COMPARED_METHODS*MAXIMUM_NUMBER_OF_COMPARED_METHODS;
		}
	}

	public boolean partialModel() {
		return childModel.isPartial() || parentModel.isPartial();
	}

	private boolean outerClassMovedOrRenamed(UMLClass umlClass) {
		if(!umlClass.isTopLevel()) {
			for(UMLClassMoveDiff diff : classMoveDiffList) {
				if(diff.getOriginalClass().getName().equals(umlClass.getPackageName())) {
					String nestedClassExpectedName = diff.getMovedClass().getName() + 
							umlClass.getName().substring(diff.getOriginalClass().getName().length(), umlClass.getName().length());
					for(UMLClass addedClass : addedClasses) {
						if(addedClass.getName().equals(nestedClassExpectedName)) {
							return true;
						}
					}
					for(UMLClassMoveDiff innerClassDiff : innerClassMoveDiffList) {
						if(innerClassDiff.getNextClassName().equals(nestedClassExpectedName)) {
							return true;
						}
					}
				}
				else if(diff.getMovedClass().getName().equals(umlClass.getPackageName())) {
					String nestedClassExpectedName = diff.getOriginalClass().getName() +
							umlClass.getName().substring(diff.getMovedClass().getName().length(), umlClass.getName().length());
					for(UMLClass removedClass : removedClasses) {
						if(removedClass.getName().equals(nestedClassExpectedName)) {
							return true;
						}
					}
					for(UMLClassMoveDiff innerClassDiff : innerClassMoveDiffList) {
						if(innerClassDiff.getOriginalClassName().equals(nestedClassExpectedName)) {
							return true;
						}
					}
				}
			}
			for(UMLClassRenameDiff diff : classRenameDiffList) {
				if(diff.getOriginalClass().getName().equals(umlClass.getPackageName())) {
					String nestedClassExpectedName = diff.getRenamedClass().getName() + 
							umlClass.getName().substring(diff.getOriginalClass().getName().length(), umlClass.getName().length());
					for(UMLClass addedClass : addedClasses) {
						if(addedClass.getName().equals(nestedClassExpectedName)) {
							return true;
						}
					}
					for(UMLClassMoveDiff innerClassDiff : innerClassMoveDiffList) {
						if(innerClassDiff.getNextClassName().equals(nestedClassExpectedName)) {
							return true;
						}
					}
				}
				else if(diff.getRenamedClass().getName().equals(umlClass.getPackageName())) {
					String nestedClassExpectedName = diff.getOriginalClass().getName() +
							umlClass.getName().substring(diff.getRenamedClass().getName().length(), umlClass.getName().length());
					for(UMLClass removedClass : removedClasses) {
						if(removedClass.getName().equals(nestedClassExpectedName)) {
							return true;
						}
					}
					for(UMLClassMoveDiff innerClassDiff : innerClassMoveDiffList) {
						if(innerClassDiff.getOriginalClassName().equals(nestedClassExpectedName)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	//the operation with an identical signature, or the test with the same name, since a test keeps its name when it is moved and parameterized,
	//i.e., testConsumeContent() of CloudEventsV01Test -> testConsumeContent(CloudEvent) of the moved KnativeHttpTest (camel-k-runtime be1557b1)
	private UMLOperation findOperationKeepingItsName(UMLOperation operation, List<UMLOperation> otherOperations) {
		List<UMLOperation> matchingOperations = new ArrayList<UMLOperation>();
		for(UMLOperation otherOperation : otherOperations) {
			if(otherOperation.equalSignature(operation)) {
				matchingOperations.add(otherOperation);
			}
		}
		if(matchingOperations.isEmpty() && testMethod(operation)) {
			for(UMLOperation otherOperation : otherOperations) {
				if(testMethod(otherOperation) && otherOperation.getName().equals(operation.getName())) {
					matchingOperations.add(otherOperation);
				}
			}
		}
		if(matchingOperations.size() == 1) {
			return matchingOperations.get(0);
		}
		return null;
	}

	private void checkForOperationMoves(List<UMLOperation> addedOperations, List<UMLOperation> removedOperations) throws RefactoringMinerTimedOutException {
		if(addedOperations.size() <= removedOperations.size()) {
			for(Iterator<UMLOperation> addedOperationIterator = addedOperations.iterator(); addedOperationIterator.hasNext();) {
				UMLOperation addedOperation = addedOperationIterator.next();
				if(addedOperation.getLANG().equals(Constants.CPP) && addedOperation.getName().endsWith("_Test::TestBody"))
					continue;
				TreeMap<Integer, List<UMLOperationBodyMapper>> operationBodyMapperMap = new TreeMap<Integer, List<UMLOperationBodyMapper>>();
				UMLOperation removedOperation2 = findOperationKeepingItsName(addedOperation, removedOperations);
				if(removedOperation2 != null) {
					Pair<VariableDeclarationContainer, VariableDeclarationContainer> pair = Pair.of(removedOperation2, addedOperation);
					if(!processedOperationPairs.contains(pair) && removedOperation2.testMethodCheck(addedOperation) && !removedOperation2.getClassName().equals(addedOperation.getClassName())) {
						UMLClassBaseDiff umlClassDiff = getUMLClassDiff(removedOperation2.getClassName());
						if(umlClassDiff == null) {
							umlClassDiff = getUMLClassDiff(addedOperation.getClassName());
						}
						UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation2, addedOperation, umlClassDiff);
						processedOperationPairs.add(pair);
						int mappings = operationBodyMapper.mappingsWithoutBlocks();
						if(mappings > 0 && operationBodyMapper.nonMappedElementsT1() == 0 && operationBodyMapper.nonMappedElementsT2() == 0) {
							createRefactoring(removedOperation2, addedOperation, operationBodyMapper, false);
							continue;
						}
						else if((mappings > 0 && mappedElementsMoreThanNonMappedT1AndT2(mappings, operationBodyMapper)) || addedOperation.equalSignatureForAbstractMethods(removedOperation2) ||
								(mappings > 0 && isPartOfMethodExtracted(removedOperation2, addedOperation, addedOperations, umlClassDiff)) ||
								(mappings > 0 && isPartOfMethodInlined(removedOperation2, addedOperation, removedOperations, umlClassDiff))) {
							int exactMatches = operationBodyMapper.exactMatches();
							List<AbstractCodeMapping> exactMappings = operationBodyMapper.getExactMatches();
							for(AbstractCodeMapping mapping : exactMappings) {
								String fragment1 = mapping.getFragment1().getString();
								if(RETURN_NUMBER_LITERAL.matcher(fragment1).matches()) {
									exactMatches--;
								}
							}
							if(operationBodyMapperMap.containsKey(exactMatches)) {
								List<UMLOperationBodyMapper> mapperList = operationBodyMapperMap.get(exactMatches);
								mapperList.add(operationBodyMapper);
							}
							else {
								List<UMLOperationBodyMapper> mapperList = new ArrayList<UMLOperationBodyMapper>();
								mapperList.add(operationBodyMapper);
								operationBodyMapperMap.put(exactMatches, mapperList);
							}
						}
					}
				}
				//a moved test keeping its name is preferred over the tests with other names
				boolean testKeepingItsName = removedOperation2 != null && movedTest(removedOperation2, addedOperation) && !operationBodyMapperMap.isEmpty();
				List<OperationPair> candidatePairs = new ArrayList<OperationPair>();
				for(Iterator<UMLOperation> removedOperationIterator = removedOperations.iterator(); removedOperationIterator.hasNext();) {
					UMLOperation removedOperation = removedOperationIterator.next();
					if(removedOperation.getLANG().equals(Constants.CPP) && removedOperation.getName().endsWith("_Test::TestBody"))
						continue;
					Pair<VariableDeclarationContainer, VariableDeclarationContainer> pair = Pair.of(removedOperation, addedOperation);
					boolean sameClassNameButDifferentFilePath = removedOperation.getClassName().equals(addedOperation.getClassName()) &&
							(!removedOperation.getLocationInfo().getFilePath().equals(addedOperation.getLocationInfo().getFilePath()) || removedOperation.getAnonymousClassContainer().isPresent() || addedOperation.getAnonymousClassContainer().isPresent());
					if(!processedOperationPairs.contains(pair) && removedOperation.testMethodCheck(addedOperation) && (!removedOperation.getClassName().equals(addedOperation.getClassName()) || sameClassNameButDifferentFilePath) &&
							!(testKeepingItsName && movedTest(removedOperation, addedOperation)) && !testNameKeptElsewhere(removedOperation, addedOperation)) {
						candidatePairs.add(new OperationPair(removedOperation, addedOperation));
					}
				}
				processMethodPairs(removedOperations, addedOperations, candidatePairs, operationBodyMapperMap);
				if(!operationBodyMapperMap.isEmpty()) {
					List<UMLOperationBodyMapper> firstMappers = firstMappers(operationBodyMapperMap);
					Collections.sort(firstMappers, new UMLOperationBodyMapperComparator());
					addedOperationIterator.remove();
					boolean sameSourceAndTargetClass = sameSourceAndTargetClass(firstMappers);
					if(sameSourceAndTargetClass) {
						TreeSet<UMLOperationBodyMapper> set = null;
						if(allRenamedOperations(firstMappers)) {
							set = new TreeSet<UMLOperationBodyMapper>();
						}
						else {
							set = new TreeSet<UMLOperationBodyMapper>(new UMLOperationBodyMapperComparator());
						}
						set.addAll(firstMappers);
						UMLOperationBodyMapper bestMapper = set.first();
						firstMappers.clear();
						firstMappers.add(bestMapper);
					}
					List<UMLOperationBodyMapper> filteredFirstMappers = promoteSameSourceFolderMoves(firstMappers);
					for(UMLOperationBodyMapper firstMapper : filteredFirstMappers) {
						if(betterMatchWithRelatedName(firstMapper.getOperation1(), firstMapper.getOperation2(), addedOperations, firstMapper.exactMatches(), true)) {
							continue;
						}
						UMLOperation removedOperation = firstMapper.getOperation1();
						//if(sameSourceAndTargetClass) {
						//	removedOperations.remove(removedOperation);
						//}
						UMLOperation newRemovedOperation = null;
						UMLOperationBodyMapper newMapper = null;
						if(firstMapper.getClassDiff() instanceof UMLClassBaseDiff && !addedOperation.hasVarargsParameter() && !removedOperation.hasVarargsParameter()) {
							Map<MethodInvocationReplacement, UMLOperationBodyMapper> map = ((UMLClassBaseDiff)firstMapper.getClassDiff()).getConsistentMethodInvocationRenames();
							if(map.isEmpty()) {
								map = consistentMethodInvocationRenames;
							}
							for(Map.Entry<MethodInvocationReplacement, UMLOperationBodyMapper> r : map.entrySet()) {
								AbstractCall call1 = r.getKey().getInvokedOperationBefore();
								AbstractCall call2 = r.getKey().getInvokedOperationAfter();
								UMLOperationBodyMapper callerMapper = r.getValue();
								if(call2.matchesOperation(addedOperation, callerMapper.getContainer2(), firstMapper.getClassDiff(), this)) {
									if(!call1.matchesOperation(removedOperation, callerMapper.getContainer1(), firstMapper.getClassDiff(), this)) {
										boolean callToExtractMethodFound = false;
										for(Refactoring ref : firstMapper.getClassDiff().getRefactoringsBeforePostProcessing()) {
											if(ref instanceof ExtractOperationRefactoring) {
												ExtractOperationRefactoring extract = (ExtractOperationRefactoring)ref;
												if(extract.getExtractedOperationInvocations().contains(call2)) {
													callToExtractMethodFound = true;
												}
											}
										}
										if(!callToExtractMethodFound) {
											for(UMLOperation removed : removedOperations) {
												if(call1.matchesOperation(removed, callerMapper.getContainer1(), firstMapper.getClassDiff(), this)) {
													newRemovedOperation = removed;
													newMapper = new UMLOperationBodyMapper(newRemovedOperation, addedOperation, firstMapper.getClassDiff());
													if(!consistentMethodInvocationRenames.containsKey(r.getKey())) {
														consistentMethodInvocationRenames.put(r.getKey(), r.getValue());
													}
													break;
												}
											}
											if(newRemovedOperation != null) {
												break;
											}
										}
									}
								}
							}
						}
						createRefactoring(newRemovedOperation != null ? newRemovedOperation : removedOperation, 
								addedOperation,
								newMapper != null ? newMapper : firstMapper, filteredFirstMappers.size() > 1);
					}
				}
			}
		}
		else {
			for(Iterator<UMLOperation> removedOperationIterator = removedOperations.iterator(); removedOperationIterator.hasNext();) {
				UMLOperation removedOperation = removedOperationIterator.next();
				if(removedOperation.getLANG().equals(Constants.CPP) && removedOperation.getName().endsWith("_Test::TestBody"))
					continue;
				TreeMap<Integer, List<UMLOperationBodyMapper>> operationBodyMapperMap = new TreeMap<Integer, List<UMLOperationBodyMapper>>();
				UMLOperation addedOperation2 = findOperationKeepingItsName(removedOperation, addedOperations);
				if(addedOperation2 != null) {
					Pair<VariableDeclarationContainer, VariableDeclarationContainer> pair = Pair.of(removedOperation, addedOperation2);
					if(!processedOperationPairs.contains(pair) && removedOperation.testMethodCheck(addedOperation2) && !removedOperation.getClassName().equals(addedOperation2.getClassName())) {
						UMLClassBaseDiff umlClassDiff = getUMLClassDiff(removedOperation.getClassName());
						if(umlClassDiff == null) {
							umlClassDiff = getUMLClassDiff(addedOperation2.getClassName());
						}
						UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation2, umlClassDiff);
						processedOperationPairs.add(pair);
						int mappings = operationBodyMapper.mappingsWithoutBlocks();
						if(mappings > 0 && operationBodyMapper.nonMappedElementsT1() == 0 && operationBodyMapper.nonMappedElementsT2() == 0) {
							createRefactoring(removedOperation, addedOperation2, operationBodyMapper, false);
							continue;
						}
						else if((mappings > 0 && mappedElementsMoreThanNonMappedT1AndT2(mappings, operationBodyMapper)) || removedOperation.equalSignatureForAbstractMethods(addedOperation2) ||
								(mappings > 0 && isPartOfMethodExtracted(removedOperation, addedOperation2, addedOperations, umlClassDiff)) ||
								(mappings > 0 && isPartOfMethodInlined(removedOperation, addedOperation2, removedOperations, umlClassDiff))) {
							int exactMatches = operationBodyMapper.exactMatches();
							List<AbstractCodeMapping> exactMappings = operationBodyMapper.getExactMatches();
							for(AbstractCodeMapping mapping : exactMappings) {
								String fragment1 = mapping.getFragment1().getString();
								if(RETURN_NUMBER_LITERAL.matcher(fragment1).matches()) {
									exactMatches--;
								}
							}
							if(operationBodyMapperMap.containsKey(exactMatches)) {
								List<UMLOperationBodyMapper> mapperList = operationBodyMapperMap.get(exactMatches);
								mapperList.add(operationBodyMapper);
							}
							else {
								List<UMLOperationBodyMapper> mapperList = new ArrayList<UMLOperationBodyMapper>();
								mapperList.add(operationBodyMapper);
								operationBodyMapperMap.put(exactMatches, mapperList);
							}
						}
					}
				}
				//a moved test keeping its name is preferred over the tests with other names
				boolean testKeepingItsName = addedOperation2 != null && movedTest(removedOperation, addedOperation2) && !operationBodyMapperMap.isEmpty();
				List<OperationPair> candidatePairs = new ArrayList<OperationPair>();
				for(Iterator<UMLOperation> addedOperationIterator = addedOperations.iterator(); addedOperationIterator.hasNext();) {
					UMLOperation addedOperation = addedOperationIterator.next();
					if(addedOperation.getLANG().equals(Constants.CPP) && addedOperation.getName().endsWith("_Test::TestBody"))
						continue;
					Pair<VariableDeclarationContainer, VariableDeclarationContainer> pair = Pair.of(removedOperation, addedOperation);
					boolean sameClassNameButDifferentFilePath = removedOperation.getClassName().equals(addedOperation.getClassName()) &&
							(!removedOperation.getLocationInfo().getFilePath().equals(addedOperation.getLocationInfo().getFilePath()) || removedOperation.getAnonymousClassContainer().isPresent() || addedOperation.getAnonymousClassContainer().isPresent());
					if(!processedOperationPairs.contains(pair) && removedOperation.testMethodCheck(addedOperation) && (!removedOperation.getClassName().equals(addedOperation.getClassName()) || sameClassNameButDifferentFilePath) &&
							!(testKeepingItsName && movedTest(removedOperation, addedOperation)) && !testNameKeptElsewhere(removedOperation, addedOperation)) {
						candidatePairs.add(new OperationPair(removedOperation, addedOperation));
					}
				}
				processMethodPairs(removedOperations, addedOperations, candidatePairs, operationBodyMapperMap);
				if(!operationBodyMapperMap.isEmpty()) {
					List<UMLOperationBodyMapper> firstMappers = firstMappers(operationBodyMapperMap);
					Collections.sort(firstMappers, new UMLOperationBodyMapperComparator());
					removedOperationIterator.remove();
					boolean sameSourceAndTargetClass = sameSourceAndTargetClass(firstMappers);
					if(sameSourceAndTargetClass) {
						TreeSet<UMLOperationBodyMapper> set = null;
						if(allRenamedOperations(firstMappers)) {
							set = new TreeSet<UMLOperationBodyMapper>();
						}
						else {
							set = new TreeSet<UMLOperationBodyMapper>(new UMLOperationBodyMapperComparator());
						}
						set.addAll(firstMappers);
						UMLOperationBodyMapper bestMapper = set.first();
						firstMappers.clear();
						firstMappers.add(bestMapper);
					}
					List<UMLOperationBodyMapper> filteredFirstMappers = promoteSameSourceFolderMoves(firstMappers);
					for(UMLOperationBodyMapper firstMapper : filteredFirstMappers) {
						if(betterMatchWithRelatedName(firstMapper.getOperation2(), firstMapper.getOperation1(), removedOperations, firstMapper.exactMatches(), false)) {
							continue;
						}
						UMLOperation addedOperation = firstMapper.getOperation2();
						if(sameSourceAndTargetClass) {
							addedOperations.remove(addedOperation);
						}
						UMLOperation newAddedOperation = null;
						UMLOperationBodyMapper newMapper = null;
						if(firstMapper.getClassDiff() instanceof UMLClassBaseDiff && !addedOperation.hasVarargsParameter() && !removedOperation.hasVarargsParameter()) {
							Map<MethodInvocationReplacement, UMLOperationBodyMapper> map = ((UMLClassBaseDiff)firstMapper.getClassDiff()).getConsistentMethodInvocationRenames();
							if(map.isEmpty()) {
								map = consistentMethodInvocationRenames;
							}
							for(Map.Entry<MethodInvocationReplacement, UMLOperationBodyMapper> r : map.entrySet()) {
								AbstractCall call1 = r.getKey().getInvokedOperationBefore();
								AbstractCall call2 = r.getKey().getInvokedOperationAfter();
								UMLOperationBodyMapper callerMapper = r.getValue();
								if(call1.matchesOperation(removedOperation, callerMapper.getContainer1(), firstMapper.getClassDiff(), this)) {
									if(!call2.matchesOperation(addedOperation, callerMapper.getContainer2(), firstMapper.getClassDiff(), this)) {
										for(UMLOperation added : addedOperations) {
											if(call2.matchesOperation(added, callerMapper.getContainer2(), firstMapper.getClassDiff(), this)) {
												newAddedOperation = added;
												newMapper = new UMLOperationBodyMapper(removedOperation, newAddedOperation, firstMapper.getClassDiff());
												if(!consistentMethodInvocationRenames.containsKey(r.getKey())) {
													consistentMethodInvocationRenames.put(r.getKey(), r.getValue());
												}
												break;
											}
										}
										if(newAddedOperation != null) {
											break;
										}
									}
								}
							}
						}
						createRefactoring(removedOperation, 
								newAddedOperation != null ? newAddedOperation : addedOperation,
								newMapper != null ? newMapper : firstMapper, filteredFirstMappers.size() > 1);
					}
				}
			}
		}
	}

	private record OperationPair(UMLOperation removedOperation, UMLOperation addedOperation) {}

	private final Map<UMLOperation, BodyVocabulary> bodyVocabularies = new IdentityHashMap<>();

	//two operations with different names and nothing in common in their bodies are related only if the references to the removed operation became references to the added one,
	//i.e., getRetryCount() { return this.retryCount; } -> getMaxRetryCount() { return maxRetryCount; } with the calls retryPolicy.getRetryCount() -> retryPolicy.getMaxRetryCount() (hadoop 1336c362),
	//and not compareTo(o) { return 0; } -> getDialogWidth() { return 400; } (DataCleaner d947a330), so the statements of the other pairs are not mapped
	private void removeUnrelatedPairs(List<OperationPair> candidatePairs) {
		List<UMLClassBaseDiff.MappingWithDifferingCalls> mappingsWithDifferingCalls = null;
		for(Iterator<OperationPair> pairIterator = candidatePairs.iterator(); pairIterator.hasNext();) {
			OperationPair pair = pairIterator.next();
			if(nothingInCommon(pair)) {
				if(mappingsWithDifferingCalls == null) {
					mappingsWithDifferingCalls = mappingsWithDifferingCalls();
				}
				if(!replacedReference(pair.removedOperation(), pair.addedOperation(), mappingsWithDifferingCalls)) {
					processedOperationPairs.add(Pair.of(pair.removedOperation(), pair.addedOperation()));
					pairIterator.remove();
				}
			}
		}
	}

	private boolean replacedReference(UMLOperation removedOperation, UMLOperation addedOperation, List<UMLClassBaseDiff.MappingWithDifferingCalls> mappingsWithDifferingCalls) {
		if(removedOperation.isConstructor() && addedOperation.isConstructor()) {
			return replacedClassReference(removedOperation.getNonQualifiedClassName(), addedOperation.getNonQualifiedClassName());
		}
		for(UMLClassBaseDiff.MappingWithDifferingCalls mapping : mappingsWithDifferingCalls) {
			if(mapping.replacesCall(removedOperation, addedOperation)) {
				return true;
			}
		}
		return false;
	}

	private boolean nothingInCommon(OperationPair pair) {
		UMLOperation removedOperation = pair.removedOperation();
		UMLOperation addedOperation = pair.addedOperation();
		return removedOperation.getBody() != null && addedOperation.getBody() != null && !removedOperation.getName().equals(addedOperation.getName()) &&
				bodyVocabularies.computeIfAbsent(removedOperation, BodyVocabulary::new).hasNothingInCommonWith(bodyVocabularies.computeIfAbsent(addedOperation, BodyVocabulary::new));
	}

	//the constructors of a class are referenced by the creations of its objects, and by the super constructor calls of its subclasses,
	//i.e., QWE extends JavaConcepts -> QWE extends JavaConceptsInnerClasses with the same super(x[0]) call (javaparser 2f5b010e)
	private boolean replacedClassReference(String className1, String className2) {
		for(List<? extends UMLClassBaseDiff> classDiffs : List.of(commonClassDiffList, classMoveDiffList, innerClassMoveDiffList, classRenameDiffList)) {
			for(UMLClassBaseDiff classDiff : classDiffs) {
				UMLType superclass1 = classDiff.getOriginalClass().getSuperclass();
				UMLType superclass2 = classDiff.getNextClass().getSuperclass();
				if(superclass1 != null && superclass2 != null && superclass1.getClassType().equals(className1) && superclass2.getClassType().equals(className2)) {
					return true;
				}
				for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
					for(AbstractCodeMapping mapping : mapper.getMappings()) {
						if(!mapping.isExact() && createsObject(mapping.getFragment1(), className1) && createsObject(mapping.getFragment2(), className2)) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean createsObject(AbstractCodeFragment fragment, String className) {
		return fragment.getCreations().stream().anyMatch(creation -> creation instanceof ObjectCreation objectCreation && objectCreation.getType().getClassType().equals(className));
	}

	private record MoveCandidateMapper(UMLOperationBodyMapper mapper, List<Runnable> anonymousClassChanges) {}

	private static final int MOVE_CANDIDATE_THREADS = Runtime.getRuntime().availableProcessors();
	private static final ExecutorService MOVE_CANDIDATE_POOL = Executors.newFixedThreadPool(MOVE_CANDIDATE_THREADS, runnable -> {
		Thread thread = new Thread(runnable, "move-candidate-mapper");
		thread.setDaemon(true);
		return thread;
	});

	private UMLClassBaseDiff moveCandidateClassDiff(UMLOperation removedOperation, UMLOperation addedOperation) {
		UMLClassBaseDiff umlClassDiff = getUMLClassDiff(removedOperation.getClassName());
		if(umlClassDiff == null) {
			umlClassDiff = getUMLClassDiff(addedOperation.getClassName());
		}
		return umlClassDiff;
	}

	//a moved test keeps its name: a removed test whose name is still declared by another test of the target class became that test, not another test of the class,
	//i.e., testCacheSegmentWithCopySegmentStartedState() is moved to testCacheSegmentWithCopySegmentStartedState(RemoteLogSegmentLifecycleManager) of RemoteLogSegmentLifecycleTest,
	//not to testRemoteLogSegmentLifeCycle(RemoteLogSegmentLifecycleManager) of the same class (kafka e8ce93bd),
	//and an added test whose name was declared by another test of the source class comes from that test,
	//i.e., testAddConsumer(CloudEvent) of the moved KnativeHttpTest comes from its testAddConsumer(), not from its testWithRexFilters() (camel-k-runtime be1557b1),
	//while the methods of production code often keep their name for a new body, i.e., parse(string, tokens, classLoader) of PredicateParser is moved to parsePredicate(string, classLoader),
	//while PredicateParser still declares parse(string, classLoader) (undertow d5b2bb8c)
	private boolean testNameKeptElsewhere(UMLOperation removedOperation, UMLOperation addedOperation) {
		return movedTest(removedOperation, addedOperation) && !removedOperation.getName().equals(addedOperation.getName()) &&
				(otherTestNamed(childModel, addedOperation, removedOperation.getName()) || otherTestNamed(parentModel, removedOperation, addedOperation.getName()));
	}

	private static boolean movedTest(UMLOperation removedOperation, UMLOperation addedOperation) {
		return testMethod(removedOperation) && testMethod(addedOperation);
	}

	private static boolean testMethod(UMLOperation operation) {
		return operation.hasTestAnnotation() || operation.hasParameterizedTestAnnotation();
	}

	//another test with the name, declared by the class declaring the operation in its file
	private static boolean otherTestNamed(UMLModel model, UMLOperation operation, String name) {
		for(UMLClass umlClass : model.getClassList()) {
			if(umlClass.getName().equals(operation.getClassName()) && umlClass.getSourceFile().equals(operation.getLocationInfo().getFilePath())) {
				for(UMLOperation op : umlClass.getOperations()) {
					if(op != operation && op.getName().equals(name) && testMethod(op)) {
						return true;
					}
				}
				return false;
			}
		}
		return false;
	}

	private void processMethodPairs(List<UMLOperation> removedOperations, List<UMLOperation> addedOperations,
			List<OperationPair> candidatePairs,
			TreeMap<Integer, List<UMLOperationBodyMapper>> operationBodyMapperMap)
			throws RefactoringMinerTimedOutException {
		removeUnrelatedPairs(candidatePairs);
		//the mappings with differing calls do not depend on the pair of operations, so they are collected once for all the pairs of declarations without bodies,
		//instead of checking all the mappings of the model for each pair, i.e., the many changed declarations of .d.ts files (pf2e 4a785a63)
		List<UMLClassBaseDiff.MappingWithDifferingCalls> mappingsWithDifferingCalls = new ArrayList<>();
		for(OperationPair candidatePair : candidatePairs) {
			if(candidatePair.removedOperation().getBody() == null && candidatePair.addedOperation().getBody() == null) {
				mappingsWithDifferingCalls = mappingsWithDifferingCalls();
				break;
			}
		}
		if(candidatePairs.size() < 2 || MOVE_CANDIDATE_THREADS < 2) {
			for(OperationPair candidatePair : candidatePairs) {
				UMLOperation removedOperation = candidatePair.removedOperation();
				UMLOperation addedOperation = candidatePair.addedOperation();
				UMLOperationBodyMapper operationBodyMapper = new UMLOperationBodyMapper(removedOperation, addedOperation, moveCandidateClassDiff(removedOperation, addedOperation));
				processMethodPair(removedOperations, addedOperations, removedOperation, addedOperation, operationBodyMapperMap, operationBodyMapper, mappingsWithDifferingCalls);
			}
			return;
		}
		List<MoveCandidateMapper> candidateMappers = createMoveCandidateMappersInParallel(candidatePairs);
		for(int i=0; i<candidatePairs.size(); i++) {
			OperationPair candidatePair = candidatePairs.get(i);
			MoveCandidateMapper candidateMapper = candidateMappers.get(i);
			//apply the changes in the anonymous class lists in the same order as in a sequential execution
			for(Runnable change : candidateMapper.anonymousClassChanges()) {
				change.run();
			}
			processMethodPair(removedOperations, addedOperations, candidatePair.removedOperation(), candidatePair.addedOperation(), operationBodyMapperMap, candidateMapper.mapper(), mappingsWithDifferingCalls);
		}
	}

	private List<MoveCandidateMapper> createMoveCandidateMappersInParallel(List<OperationPair> candidatePairs) throws RefactoringMinerTimedOutException {
		List<Future<MoveCandidateMapper>> futures = new ArrayList<Future<MoveCandidateMapper>>();
		for(OperationPair candidatePair : candidatePairs) {
			UMLOperation removedOperation = candidatePair.removedOperation();
			UMLOperation addedOperation = candidatePair.addedOperation();
			UMLClassBaseDiff umlClassDiff = moveCandidateClassDiff(removedOperation, addedOperation);
			futures.add(MOVE_CANDIDATE_POOL.submit(() -> {
				List<Runnable> anonymousClassChanges = UMLAbstractClassDiff.startRecordingAnonymousClassChanges();
				try {
					return new MoveCandidateMapper(new UMLOperationBodyMapper(removedOperation, addedOperation, umlClassDiff), anonymousClassChanges);
				}
				finally {
					UMLAbstractClassDiff.stopRecordingAnonymousClassChanges();
				}
			}));
		}
		List<MoveCandidateMapper> candidateMappers = new ArrayList<MoveCandidateMapper>();
		try {
			for(Future<MoveCandidateMapper> future : futures) {
				candidateMappers.add(future.get());
			}
		}
		catch(InterruptedException e) {
			//the detection timed out
			cancel(futures);
			throw new RefactoringMinerTimedOutException();
		}
		catch(ExecutionException e) {
			cancel(futures);
			Throwable cause = e.getCause();
			if(cause instanceof RefactoringMinerTimedOutException timedOutException) {
				throw timedOutException;
			}
			if(cause instanceof RuntimeException runtimeException) {
				throw runtimeException;
			}
			if(cause instanceof Error error) {
				throw error;
			}
			throw new IllegalStateException(cause);
		}
		return candidateMappers;
	}

	private static void cancel(List<? extends Future<?>> futures) {
		for(Future<?> future : futures) {
			future.cancel(true);
		}
	}

	private void processMethodPair(List<UMLOperation> removedOperations, List<UMLOperation> addedOperations,
			UMLOperation removedOperation, UMLOperation addedOperation,
			TreeMap<Integer, List<UMLOperationBodyMapper>> operationBodyMapperMap,
			UMLOperationBodyMapper operationBodyMapper, List<UMLClassBaseDiff.MappingWithDifferingCalls> mappingsWithDifferingCalls)
			throws RefactoringMinerTimedOutException {
		UMLClassBaseDiff umlClassDiff = moveCandidateClassDiff(removedOperation, addedOperation);
		Pair<VariableDeclarationContainer, VariableDeclarationContainer> pair = Pair.of(removedOperation, addedOperation);
		processedOperationPairs.add(pair);
		int mappings = operationBodyMapper.mappingsWithoutBlocks();
		//a method moved keeping a name no other removed or added method has may grow in its new class, so only the statements of the removed method count,
		//i.e., MakeLauncherScript of KinematicSubject keeping its File.Delete and StreamWriter statements in Logger, where it reads its lines from a template (janelia-unity-toolkit ba97c0be)
		if((mappings > 0 && mappedElementsMoreThanNonMappedT1AndT2(mappings, operationBodyMapper)) || removedOperation.equalSignatureForAbstractMethods(addedOperation) ||
				(mappings > operationBodyMapper.nonMappedElementsT1() && keepsUniqueName(removedOperation, addedOperation, removedOperations, addedOperations) &&
						!movedFromOperationWithTheSameName(addedOperation)) ||
				(mappings > 0 && isPartOfMethodExtracted(removedOperation, addedOperation, addedOperations, umlClassDiff)) ||
				(mappings > 0 && isPartOfMethodInlined(removedOperation, addedOperation, removedOperations, umlClassDiff) && removedOperation.getName().equals(addedOperation.getName()))) {
			int exactMatches = operationBodyMapper.exactMatchesWithoutLeafExpressions();
			List<AbstractCodeMapping> exactMappings = operationBodyMapper.getExactMatches();
			for(AbstractCodeMapping mapping : exactMappings) {
				String fragment1 = mapping.getFragment1().getString();
				if(RETURN_NUMBER_LITERAL.matcher(fragment1).matches()) {
					exactMatches--;
				}
			}
			if(!partialModel() && operationBodyMapperMap.size() > 0 && operationBodyMapperMap.lastKey() > exactMatches && operationBodyMapperMap.lastEntry().getValue().get(0).mappingsWithoutBlocks() < mappings) {
				List<UMLOperationBodyMapper> mapperList = operationBodyMapperMap.get(operationBodyMapperMap.lastKey());
				mapperList.add(operationBodyMapper);
			}
			else if(operationBodyMapperMap.containsKey(exactMatches)) {
				List<UMLOperationBodyMapper> mapperList = operationBodyMapperMap.get(exactMatches);
				mapperList.add(operationBodyMapper);
			}
			else {
				List<UMLOperationBodyMapper> mapperList = new ArrayList<UMLOperationBodyMapper>();
				mapperList.add(operationBodyMapper);
				operationBodyMapperMap.put(exactMatches, mapperList);
			}
		}
		else if(mappings == 0 && removedOperation.getBody() == null && addedOperation.getBody() == null) {
			Set<MethodInvocationReplacement> replacements = new LinkedHashSet<MethodInvocationReplacement>();
			for(UMLClassBaseDiff.MappingWithDifferingCalls mappingWithDifferingCalls : mappingsWithDifferingCalls) {
				mappingWithDifferingCalls.addMethodInvocationReplacement(removedOperation, addedOperation, replacements);
			}
			if(exactMatchingMethodInvocationReplacements(replacements, removedOperation, addedOperation)) {
				boolean skip = false;
				if(umlClassDiff != null && (umlClassDiff.getNextClass().containsOperationWithTheSameSignature(addedOperation)
						|| umlClassDiff.getNextClass().containsOperationWithTheSameSignatureRelaxedReturnType(addedOperation)
						|| umlClassDiff.getInterfaceListDiff().getAddedTypes().size() > 0)) {
					skip = true;
				}
				if(!skip) {
					int exactMatches = 0;
					if(operationBodyMapperMap.containsKey(exactMatches)) {
						List<UMLOperationBodyMapper> mapperList = operationBodyMapperMap.get(exactMatches);
						mapperList.add(operationBodyMapper);
					}
					else {
						List<UMLOperationBodyMapper> mapperList = new ArrayList<UMLOperationBodyMapper>();
						mapperList.add(operationBodyMapper);
						operationBodyMapperMap.put(exactMatches, mapperList);
					}
				}
			}
		}
	}

	private List<UMLOperationBodyMapper> promoteSameSourceFolderMoves(List<UMLOperationBodyMapper> firstMappers) {
		List<UMLOperationBodyMapper> list = new ArrayList<UMLOperationBodyMapper>(firstMappers);
		//filter based on source folder
		for(int i=0; i<firstMappers.size(); i++) {
			UMLOperationBodyMapper mapperI = firstMappers.get(i);
			boolean sameSourceFolderI = mapperI.getContainer1().getLocationInfo().getSourceFolder().equals(mapperI.getContainer2().getLocationInfo().getSourceFolder());
			if(sameSourceFolderI) {
				for(int j=i+1; j<firstMappers.size(); j++) {
					UMLOperationBodyMapper mapperJ = firstMappers.get(j);
					boolean sameSourceFolderJ = mapperJ.getContainer1().getLocationInfo().getSourceFolder().equals(mapperJ.getContainer2().getLocationInfo().getSourceFolder());
					if(mapperI.toString().equals(mapperJ.toString()) && !sameSourceFolderJ) {
						list.remove(mapperJ);
					}
				}
			}
		}
		List<UMLOperationBodyMapper> list2 = new ArrayList<UMLOperationBodyMapper>(list);
		//filter based on signature
		for(int i=0; i<list.size(); i++) {
			UMLOperationBodyMapper mapperI = list.get(i);
			boolean sameSignatureI = mapperI.getContainer1() instanceof UMLOperation && mapperI.getContainer2() instanceof UMLOperation ?
					((UMLOperation)mapperI.getContainer1()).equalSignature((UMLOperation)mapperI.getContainer2()) : false;
			if(sameSignatureI) {
				for(int j=i+1; j<list.size(); j++) {
					UMLOperationBodyMapper mapperJ = list.get(j);
					boolean sameSignatureJ = mapperJ.getContainer1() instanceof UMLOperation && mapperJ.getContainer2() instanceof UMLOperation ?
							((UMLOperation)mapperJ.getContainer1()).equalSignature((UMLOperation)mapperJ.getContainer2()) : false;
					if(!sameSignatureJ) {
						list2.remove(mapperJ);
					}
				}
			}
		}
		List<UMLOperationBodyMapper> list3 = new ArrayList<UMLOperationBodyMapper>(list2);
		//filter based on outer class names
		for(int i=0; i<list2.size(); i++) {
			UMLOperationBodyMapper mapperI = list2.get(i);
			boolean sameClassI = sameOuterClass(mapperI);
			if(sameClassI) {
				for(int j=i+1; j<list2.size(); j++) {
					UMLOperationBodyMapper mapperJ = list2.get(j);
					boolean sameClassJ = sameOuterClass(mapperJ);
					if(!sameClassJ && !isSubclassOf(mapperJ.getContainer1().getClassName(), mapperJ.getContainer2().getClassName())) {
						list3.remove(mapperJ);
					}
				}
			}
		}
		List<UMLOperationBodyMapper> list4 = new ArrayList<UMLOperationBodyMapper>(list3);
		//filter based on superclass relationship
		int max = 0;
		for(int i=0; i<list3.size(); i++) {
			UMLOperationBodyMapper mapperI = list3.get(i);
			int matchesI = superclassRelationship(mapperI);
			if(matchesI > 1) {
				for(int j=i+1; j<list3.size(); j++) {
					UMLOperationBodyMapper mapperJ = list3.get(j);
					int matchesJ = superclassRelationship(mapperJ);
					if(matchesJ < matchesI) {
						list4.remove(mapperJ);
						if(matchesI > max)
							max = matchesI;
					}
				}
				if(matchesI > max) {
					for(int j=0; j<list3.size(); j++) {
						UMLOperationBodyMapper mapperJ = list3.get(j);
						int matchesJ = superclassRelationship(mapperJ);
						if(matchesJ < matchesI) {
							list4.remove(mapperJ);
						}
					}
				}
			}
		}
		//filter based on common supertype, i.e., source and target classes extending the same superclass or implementing the same interface
		List<UMLOperationBodyMapper> list5 = new ArrayList<UMLOperationBodyMapper>();
		for(UMLOperationBodyMapper mapper : list4) {
			if(commonSupertype(mapper)) {
				list5.add(mapper);
			}
		}
		if(list5.size() > 0 && list5.size() < list4.size()) {
			return list5;
		}
		return list4;
	}

	//the parameterized tests reported with dropped moves, which are tentative moves of a test, i.e., queryRelationshipsMustApplyLimit() of the @Nested class FulltextProceduresTest.SkipAndLimitRelationships
	//-> queryEntitiesWithSkipAndLimitMustIncludeEntitiesAddedInTransaction(EntityUtil) of FulltextIndexSkipAndLimitTest, while the class diff pairs it with queryEntitiesMustApplyLimit(EntityUtil) (neo4j 0ca1583e),
	//and the parameterized tests of the class diff taking over the moves are added again, as an equal report of a dropped move kept them out of the refactorings
	private void removeParameterizedTestsOfMoves(Collection<? extends Refactoring> moves, Collection<Refactoring> classDiffRefactorings) {
		Set<UMLOperationBodyMapper> mappers = new HashSet<>();
		for(Refactoring r : moves) {
			if(r instanceof MoveOperationRefactoring move) {
				mappers.add(move.getBodyMapper());
			}
		}
		if(!mappers.isEmpty()) {
			refactorings.removeIf(r -> r instanceof ParameterizeTestRefactoring parameterize && mappers.contains(parameterize.getBodyMapper()));
			for(Refactoring r : classDiffRefactorings) {
				if(r instanceof ParameterizeTestRefactoring) {
					refactorings.add(r);
				}
			}
		}
	}

	//moves of operations that are matched by another mapper in the class diff, i.e., the same method also moved to another class
	private Set<Refactoring> movesOfOperationsMatchedInClassDiff(UMLClassBaseDiff classDiff, Set<Refactoring> refactorings) {
		Set<Refactoring> moves = new LinkedHashSet<Refactoring>();
		for(Refactoring r : refactorings) {
			if(r.getRefactoringType().equals(RefactoringType.MOVE_OPERATION) || r.getRefactoringType().equals(RefactoringType.MOVE_AND_RENAME_OPERATION)) {
				MoveOperationRefactoring move = (MoveOperationRefactoring)r;
				for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
					if(!mapper.equals(move.getBodyMapper()) &&
							(mapper.getContainer1().equals(move.getOriginalOperation()) || mapper.getContainer2().equals(move.getMovedOperation()))) {
						moves.add(move);
						break;
					}
				}
			}
		}
		return moves;
	}

	private boolean commonSupertype(UMLOperationBodyMapper mapper) {
		UMLAbstractClass class1 = findClassInParentModel(mapper.getContainer1().getClassName());
		UMLAbstractClass class2 = findClassInChildModel(mapper.getContainer2().getClassName());
		if(class1 == null || class2 == null) {
			return false;
		}
		Set<UMLType> supertypes1 = new LinkedHashSet<UMLType>(class1.getImplementedInterfaces());
		if(class1.getSuperclass() != null) {
			supertypes1.add(class1.getSuperclass());
		}
		Set<UMLType> supertypes2 = new LinkedHashSet<UMLType>(class2.getImplementedInterfaces());
		if(class2.getSuperclass() != null) {
			supertypes2.add(class2.getSuperclass());
		}
		supertypes1.retainAll(supertypes2);
		return !supertypes1.isEmpty();
	}

	private boolean sameOuterClass(UMLOperationBodyMapper mapper) {
		String className1 = mapper.getContainer1().getClassName();
		String className2 = mapper.getContainer2().getClassName();
		boolean sameClass = className1.equals(className2);
		if(className1.contains(".") && className2.contains(".")) {
			String outerName1 = className1.substring(0, className1.lastIndexOf("."));
			String outerName2 = className2.substring(0, className2.lastIndexOf("."));
			sameClass = outerName1.equals(outerName2) && getUMLClassDiff(outerName1) != null;
		}
		return sameClass;
	}

	private int superclassRelationship(UMLOperationBodyMapper mapper) {
		UMLClassBaseDiff classDiff = getUMLClassDiff(mapper.getContainer1().getClassName());
		if(classDiff != null && classDiff.getSuperclass() != null) {
			String superclassType = classDiff.getSuperclass().getClassType();
			String container2ClassName = mapper.getContainer2().getClassName();
			if(container2ClassName.contains(".")) {
				container2ClassName = container2ClassName.substring(container2ClassName.lastIndexOf(".") + 1, container2ClassName.length());
			}
			String[] tokens1 = LeafType.splitCamelCase(superclassType);
			int matches = 0;
			for(String token : tokens1) {
				if(container2ClassName.contains(token)) {
					matches++;
				}
			}
			return matches;
		}
		UMLClass addedClass = getAddedClass(mapper.getContainer2().getClassName());
		if(addedClass != null && addedClass.getSuperclass() != null) {
			String superclassType = addedClass.getSuperclass().getClassType();
			String container1ClassName = mapper.getContainer1().getClassName();
			if(container1ClassName.contains(".")) {
				container1ClassName = container1ClassName.substring(container1ClassName.lastIndexOf(".") + 1, container1ClassName.length());
			}
			String[] tokens1 = LeafType.splitCamelCase(superclassType);
			int matches = 0;
			for(String token : tokens1) {
				if(container1ClassName.contains(token)) {
					matches++;
				}
			}
			return matches;
		}
		return 0;
	}

	//the class of a C/C++ definition outside its class body is the class named by its qualifier, preferably declared in the same file,
	//i.e., ScintillaWin.Scintilla.Internal.ScintillaWin for ScintillaWin::MoveImeCarets of the module ScintillaWin of ScintillaWin.cxx, whose superclass is ScintillaBase,
	//so its move to ScintillaBase::MoveImeCarets of ScintillaBase.cxx is a Pull Up Method, as the move of its declaration (notepad-plus-plus e85c3541)
	private static String declaringClassName(UMLOperation operation, UMLModel model) {
		int separator = operation.getName().lastIndexOf("::");
		if(model == null || !operation.getLANG().equals(Constants.CPP) || separator <= 0) {
			return operation.getClassName();
		}
		String qualifier = operation.getName().substring(0, separator).replace("::", ".");
		List<UMLClass> matches = new ArrayList<UMLClass>();
		for(UMLClass umlClass : model.getClassList()) {
			if(!umlClass.isModule() && (umlClass.getName().equals(qualifier) || umlClass.getName().endsWith("." + qualifier))) {
				if(umlClass.getSourceFile().equals(operation.getLocationInfo().getFilePath())) {
					return umlClass.getName();
				}
				matches.add(umlClass);
			}
		}
		return matches.size() == 1 ? matches.get(0).getName() : operation.getClassName();
	}

	//the method is still declared in its class, so it is not a method with another name in the superclass,
	//i.e., OnDrag(PointerEventData) still in Draggable after its statements moved to OnGrabTransform() of the superclass (ViveInputUtility 6ba68b49)
	private boolean renamedButStillDeclared(UMLOperation removedOperation, UMLOperation addedOperation) {
		if(removedOperation.isConstructor() || nonQualifiedName(removedOperation).equals(nonQualifiedName(addedOperation))) {
			return false;
		}
		UMLClassBaseDiff classDiff = getUMLClassDiff(removedOperation.getClassName());
		return classDiff != null && classDiff.containsOperationWithTheSameSignatureInNextClass(removedOperation);
	}

	private void createRefactoring(UMLOperation removedOperation, UMLOperation addedOperation,
			UMLOperationBodyMapper firstMapper, boolean multipleMappers)
			throws RefactoringMinerTimedOutException {
		Constants LANG1 = firstMapper.LANG1;
		Constants LANG2 = firstMapper.LANG2;
		Refactoring refactoring = null;
		String removedClassName = declaringClassName(removedOperation, parentModel);
		String addedClassName = declaringClassName(addedOperation, childModel);
		if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
				isSubclassOf(removedClassName, addedClassName) && addedOperation.compatibleSignature(removedOperation, typeParameterToTypeArgumentMap(removedClassName, addedClassName)) &&
				!renamedButStillDeclared(removedOperation, addedOperation) &&
				!refactoringListContainsAnotherMoveRefactoringWithTheSameOperations(removedOperation, addedOperation)) {
			boolean singleSuperConstructorInvocationMatch = false;
			if(removedOperation.isConstructor() && addedOperation.isConstructor() && firstMapper.getMappings().size() == 1) {
				AbstractCodeMapping mapping = firstMapper.getMappings().iterator().next();
				if(mapping.getFragment1().getString().startsWith("super(") && mapping.getFragment2().getString().startsWith("super(")) {
					singleSuperConstructorInvocationMatch = true;
				}
			}
			if(!singleSuperConstructorInvocationMatch) {
				refactoring = new PullUpOperationRefactoring(firstMapper);
			}
		}
		else if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
				isSubclassOf(addedClassName, removedClassName) && addedOperation.compatibleSignature(removedOperation, typeParameterToTypeArgumentMap(addedClassName, removedClassName))) {
			boolean singleSuperConstructorInvocationMatch = false;
			if(removedOperation.isConstructor() && addedOperation.isConstructor() && firstMapper.getMappings().size() == 1) {
				AbstractCodeMapping mapping = firstMapper.getMappings().iterator().next();
				if(mapping.getFragment1().getString().startsWith("super(") && mapping.getFragment2().getString().startsWith("super(")) {
					singleSuperConstructorInvocationMatch = true;
				}
			}
			if(!singleSuperConstructorInvocationMatch) {
				refactoring = new PushDownOperationRefactoring(firstMapper);
			}
		}
		else if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
				movedMethodSignature(removedOperation, addedOperation, firstMapper, multipleMappers) && !refactoringListContainsAnotherMoveRefactoringWithTheSameOperations(removedOperation, addedOperation)) {
			refactoring = new MoveOperationRefactoring(firstMapper);
		}
		else if(removedOperation.isConstructor() == addedOperation.isConstructor() &&
				movedAndRenamedMethodSignature(removedOperation, addedOperation, firstMapper, multipleMappers) && !refactoringListContainsAnotherMoveRefactoringWithTheSameOperations(removedOperation, addedOperation)) {
			if(removedOperation.isConstructor()) {
				if(firstMapper.getContainer1().getLocationInfo().getSourceFolder().equals(firstMapper.getContainer2().getLocationInfo().getSourceFolder())) {
					refactoring = new MoveOperationRefactoring(firstMapper);
				}
			}
			else {
				if(isMovedClass(firstMapper)) {
					refactoring = new RenameOperationRefactoring(firstMapper.getOperation1(), firstMapper.getOperation2());
				}
				else if(!firstMapper.getContainer1().getClassName().equals(firstMapper.getContainer2().getClassName()) ||
						!firstMapper.getContainer1().getLocationInfo().getFilePath().equals(firstMapper.getContainer2().getLocationInfo().getFilePath())) {
					refactoring = new MoveOperationRefactoring(firstMapper);
				}
			}
		}
		if(refactoring != null) {
			deleteRemovedOperation(removedOperation);
			deleteAddedOperation(addedOperation);
			Set<Refactoring> refactoringsToBeRemoved = new LinkedHashSet<>();
			boolean skip = false;
			for(Refactoring r : this.refactorings) {
				if(r instanceof ExtractOperationRefactoring) {
					ExtractOperationRefactoring extract = (ExtractOperationRefactoring)r;
					if(extract.getExtractedOperation().equals(addedOperation)) {
						if(firstMapper.getMappings().size() > extract.getBodyMapper().getMappings().size() && (firstMapper.exactMatches() > extract.getBodyMapper().exactMatches() || firstMapper.getExactMatchesIncludingVariableRenames().size() > extract.getBodyMapper().getExactMatchesIncludingVariableRenames().size())) {
							refactoringsToBeRemoved.add(r);
							refactoringsToBeRemoved.addAll(extract.getBodyMapper().getRefactoringsAfterPostProcessing());
						}
						else if(!firstMapper.getContainer1().getName().equals(firstMapper.getContainer2().getName())) {
							skip = true;
						}
					}
				}
				else if(r instanceof MoveOperationRefactoring) {
					MoveOperationRefactoring move = (MoveOperationRefactoring)r;
					if(move.getMovedOperation().equals(addedOperation)) {
						if(move.getRefactoringType().equals(RefactoringType.MOVE_AND_RENAME_OPERATION) && refactoring.getRefactoringType().equals(RefactoringType.MOVE_AND_RENAME_OPERATION)) {
							UMLOperationBodyMapper movedBodyMapper = move.getBodyMapper();
							if(movedBodyMapper.getMappings().size() >= firstMapper.getMappings().size()) {
								int movedMapperNonMapped = movedBodyMapper.getNonMappedLeavesT1().size() + movedBodyMapper.getNonMappedLeavesT2().size() +
										movedBodyMapper.getNonMappedInnerNodesT1().size() + movedBodyMapper.getNonMappedInnerNodesT2().size();
								int firstMapperNonMapped = firstMapper.getNonMappedLeavesT1().size() + firstMapper.getNonMappedLeavesT2().size() +
										firstMapper.getNonMappedInnerNodesT1().size() + firstMapper.getNonMappedInnerNodesT2().size();
								if(movedMapperNonMapped < firstMapperNonMapped && movedMapperNonMapped == 0) {
									skip = true;
								}
							}
						}
					}
				}
			}
			refactorings.removeAll(refactoringsToBeRemoved);
			if(!skip) {
				refactorings.addAll(firstMapper.getRefactorings());
				refactorings.add(refactoring);
				//a test moved from a removed class to an added class and parameterized, which the refactorings of its mapper without a class diff cannot report,
				//i.e., testGetTotalSpace() -> testGetTotalSpace(long num) (cryptofs 5741bccf), dropped with the move if the move is tentative
				if(firstMapper.getClassDiff() == null && UMLAbstractClassDiff.parameterizedByPairing(removedOperation, addedOperation)) {
					refactorings.add(new ParameterizeTestRefactoring(firstMapper, UMLAbstractClassDiff.migratedTest(removedOperation, this, null)));
				}
				for(CandidateAttributeRefactoring candidate : firstMapper.getCandidateAttributeRenames()) {
					String before = PrefixSuffixUtils.normalize(candidate.getOriginalVariableName(), LANG1);
					String after = PrefixSuffixUtils.normalize(candidate.getRenamedVariableName(), LANG2);
					if(before.contains(".") && after.contains(".")) {
						String prefix1 = before.substring(0, before.lastIndexOf(".") + 1);
						String prefix2 = after.substring(0, after.lastIndexOf(".") + 1);
						if(prefix1.equals(prefix2)) {
							before = before.substring(prefix1.length(), before.length());
							after = after.substring(prefix2.length(), after.length());
						}
					}
					Replacement renamePattern = new Replacement(before, after, ReplacementType.VARIABLE_NAME);
					if(renameMap.containsKey(renamePattern)) {
						renameMap.get(renamePattern).add(candidate);
					}
					else {
						Set<CandidateAttributeRefactoring> set = new LinkedHashSet<CandidateAttributeRefactoring>();
						set.add(candidate);
						renameMap.put(renamePattern, set);
					}
				}
				List<UMLOperation> potentiallyMovedOperations = new ArrayList<>();
				List<UMLOperationBodyMapper> mappersWithUnmatchedStatements = new ArrayList<UMLOperationBodyMapper>();
				UMLClassBaseDiff removedClassDiff = getUMLClassDiff(removedOperation.getClassName());
				List<UMLClassDiff> classDiffsWithUnmatchedStatements = new ArrayList<UMLClassDiff>();
				if(removedClassDiff != null) {
					potentiallyMovedOperations.addAll(removedClassDiff.getRemovedOperations());
					for(UMLClassDiff classDiff : getCommonClassDiffList()) {
						if(removedClassDiff.getOriginalClassName().startsWith(classDiff.getOriginalClassName() + ".")) {
							for(UMLOperationBodyMapper classDiffMapper : classDiff.getOperationBodyMapperList()) {
								if(classDiffMapper.getNonMappedLeavesT1().size() > 0 || classDiffMapper.getNonMappedInnerNodesT1().size() > 0) {
									mappersWithUnmatchedStatements.add(classDiffMapper);
									if(!classDiffsWithUnmatchedStatements.contains(classDiff)) {
										classDiffsWithUnmatchedStatements.add(classDiff);
									}
								}
							}
						}
					}
				}
				else {
					UMLClass removedClass = getRemovedClass(removedOperation.getClassName());
					if(removedClass != null) {
						potentiallyMovedOperations.addAll(removedClass.getOperations());
					}
				}
				UMLClass addedClass = getAddedClass(addedOperation.getClassName());
				if(addedClass != null) {
					//extracted in the class where the method is moved after refactoring
					checkForExtractedOperationsWithinMovedMethod(firstMapper, potentiallyMovedOperations, addedClass.getOperations(), firstMapper.getClassDiff());
					//extracted in the class from which the method is moved before refactoring
					if(removedClassDiff != null) {
						checkForExtractedOperationsWithinMovedMethod(firstMapper, potentiallyMovedOperations, removedClassDiff.getAddedOperations(), firstMapper.getClassDiff());
					}
					for(UMLImport umlImport : addedClass.getImportedTypes()) {
						if(umlImport.isStatic()) {
							String name = umlImport.getName();
							if(name.contains(".")) {
								String className = name.substring(0, name.lastIndexOf("."));
								String methodName = name.substring(name.lastIndexOf(".") + 1, name.length());
								UMLClassBaseDiff modifiedClassDiff = getUMLClassDiff(className);
								if(modifiedClassDiff != null) {
									for(UMLOperation operation : modifiedClassDiff.getAddedOperations()) {
										if(operation.getName().equals(methodName)) {
											checkForExtractedOperationsWithinMovedMethod(firstMapper, potentiallyMovedOperations, modifiedClassDiff.getAddedOperations(), firstMapper.getClassDiff());
										}
									}
								}
							}
						}
					}
					List<UMLOperationBodyMapper> moveCodeMappers = new ArrayList<>();
					for(UMLOperationBodyMapper mapper : mappersWithUnmatchedStatements) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, firstMapper, mapper.getClassDiff());
						if(moveCodeMapper.getMappings().size() > 0) {
							MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_EXISTING);
							if(!moveCodeMappers.contains(moveCodeMapper))
								moveCodeMappers.add(moveCodeMapper);
							refactorings.add(ref);
						}
					}
					if(classDiffsWithUnmatchedStatements.size() == 1 && moveCodeMappers.size() > 0) {
						MappingOptimizer optimizer = new MappingOptimizer(classDiffsWithUnmatchedStatements.get(0));
						moveCodeMappers.addAll(mappersWithUnmatchedStatements);
						optimizer.optimizeDuplicateMappingsForMoveCode(moveCodeMappers, new ArrayList<>(refactorings));
					}
				}
				UMLClassBaseDiff targetClassDiff = getUMLClassDiff(addedOperation.getClassName());
				if(targetClassDiff != null) {
					checkForExtractedOperationsWithinMovedMethod(firstMapper, potentiallyMovedOperations, targetClassDiff.getAddedOperations(), firstMapper.getClassDiff());
				}
			}
		}
	}

	private boolean isMovedClass(UMLOperationBodyMapper firstMapper) {
		for(UMLClassMoveDiff moveDiff : classMoveDiffList) {
			if(moveDiff.getOriginalClassName().equals(firstMapper.getContainer1().getClassName()) &&
					moveDiff.getNextClassName().equals(firstMapper.getContainer2().getClassName())) {
				return true;
			}
		}
		if(firstMapper.getOperation1() != null && firstMapper.getOperation2() != null && firstMapper.getContainer1().getClassName().equals(firstMapper.getContainer2().getClassName())) {
			UMLAnonymousClass anonymous1 = firstMapper.getOperation1().getAnonymousClassContainer().isPresent() ? firstMapper.getOperation1().getAnonymousClassContainer().get() : null;
			UMLAnonymousClass anonymous2 = firstMapper.getOperation2().getAnonymousClassContainer().isPresent() ? firstMapper.getOperation2().getAnonymousClassContainer().get() : null;
			if(anonymous1 != null && anonymous2 == null) {
				return true;
			}
			else if(anonymous1 == null && anonymous2 != null) {
				return true;
			}
			else if(anonymous1 != null && anonymous2 != null && !anonymous1.equals(anonymous2)) {
				return true;
			}
		}
		return false;
	}

	private void checkForMovedCodeWithoutCalls() throws RefactoringMinerTimedOutException {
		for(UMLClassDiff classDiff  : commonClassDiffList) {
			Map<String, Set<VariableDeclarationContainer>> movedOperationMap = new LinkedHashMap<>();
			Map<String, Set<UMLAttribute>> movedAttributeMap = new LinkedHashMap<>();
			for(Refactoring r : refactorings) {
				if(r instanceof MoveOperationRefactoring move) {
					if(move.getOriginalOperation().getClassName().equals(classDiff.getOriginalClassName())) {
						VariableDeclarationContainer movedOperation = move.getMovedOperation();
						if(movedOperationMap.containsKey(movedOperation.getClassName())) {
							movedOperationMap.get(movedOperation.getClassName()).add(movedOperation);
						}
						else {
							Set<VariableDeclarationContainer> movedOperations = new LinkedHashSet<>();
							movedOperations.add(movedOperation);
							movedOperationMap.put(movedOperation.getClassName(), movedOperations);
						}
					}
				}
				else if(r instanceof ExtractOperationRefactoring extract && r.getRefactoringType().equals(RefactoringType.EXTRACT_AND_MOVE_OPERATION)) {
					if(extract.getSourceOperationBeforeExtraction().getClassName().equals(classDiff.getOriginalClassName())) {
						VariableDeclarationContainer movedOperation = extract.getExtractedOperation();
						if(movedOperationMap.containsKey(movedOperation.getClassName())) {
							movedOperationMap.get(movedOperation.getClassName()).add(movedOperation);
						}
						else {
							Set<VariableDeclarationContainer> movedOperations = new LinkedHashSet<>();
							movedOperations.add(movedOperation);
							movedOperationMap.put(movedOperation.getClassName(), movedOperations);
						}
					}
				}
				else if(r instanceof MoveAttributeRefactoring move) {
					if(move.getOriginalAttribute().getClassName().equals(classDiff.getOriginalClassName())) {
						UMLAttribute movedAttribute = move.getMovedAttribute();
						if(movedAttributeMap.containsKey(movedAttribute.getClassName())) {
							movedAttributeMap.get(movedAttribute.getClassName()).add(movedAttribute);
						}
						else {
							Set<UMLAttribute> movedAttributes = new LinkedHashSet<>();
							movedAttributes.add(movedAttribute);
							movedAttributeMap.put(movedAttribute.getClassName(), movedAttributes);
						}
					}
				}
			}
			List<UMLOperationBodyMapper> moveCodeMappers = new ArrayList<>();
			if(movedOperationMap.size() == 1 || movedAttributeMap.size() == 1) {
				String addedClassName = !movedOperationMap.isEmpty() ? movedOperationMap.keySet().iterator().next() : null;
				if(addedClassName == null) {
					addedClassName = !movedAttributeMap.isEmpty() ? movedAttributeMap.keySet().iterator().next() : null;
				}
				UMLClass addedClass = getAddedClass(addedClassName);
				Set<VariableDeclarationContainer> movedOperations = movedOperationMap.get(addedClassName);
				if(addedClass != null) {
					for(UMLOperation operation : addedClass.getOperations()) {
						boolean isMoved = movedOperations != null && movedOperations.contains(operation);
						if(!isMoved && !operation.isConstructor()) {
							for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
								UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapper, operation, mapper.getClassDiff());
								for(AbstractCodeMapping mapping : new LinkedHashSet<>(moveCodeMapper.getMappings())) {
									for(Refactoring r : refactorings) {
										if(r instanceof MoveOperationRefactoring move) {
											if(move.getBodyMapper().alreadyMatched1(mapping.getFragment1()) || move.getBodyMapper().alreadyMatched2(mapping.getFragment2())) {
												moveCodeMapper.removeMapping(mapping);
												break;
											}
										}
										else if(r instanceof ExtractOperationRefactoring move) {
											if(move.getBodyMapper().alreadyMatched1(mapping.getFragment1()) || move.getBodyMapper().alreadyMatched2(mapping.getFragment2())) {
												moveCodeMapper.removeMapping(mapping);
												break;
											}
										}
									}
								}
								if(moveCodeMapper.mappingsWithoutBlocks() > 1 || moveCodeMapper.exactMatches() > 0) {									
									MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_FILES);
									if(!moveCodeMappers.contains(moveCodeMapper))
										moveCodeMappers.add(moveCodeMapper);
									refactorings.add(ref);
								}
							}
						}
					}
					
				}
			}
		}
	}

	//the top-level statements of a deleted JavaScript/TypeScript module moved to an existing module,
	//i.e., a test fixture file merged into another fixture file of the same kind
	private void checkForMovedCodeFromRemovedModules() throws RefactoringMinerTimedOutException {
		for(UMLClass removedClass : removedClasses) {
			if(!removedClass.isModule() || removedClass.getContainer().isEmpty() || !PathFileUtils.isTypeScriptFile(removedClass.getSourceFile())) {
				continue;
			}
			ModuleContainer container1 = removedClass.getContainer().get();
			if(container1.getStatementList().isEmpty() || !container1.getDescribeMap().isEmpty() || !allOperationsMoved(removedClass)) {
				continue;
			}
			String fileName1 = removedClass.getSourceFile().substring(removedClass.getSourceFile().lastIndexOf('/') + 1);
			UMLOperationBodyMapper bestMapper = null;
			boolean bestSameFileName = false;
			for(UMLClassDiff classDiff : commonClassDiffList) {
				if(!classDiff.getNextClass().isModule()) {
					continue;
				}
				for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
					if(mapper.getContainer2() instanceof ModuleContainer && mapper.nonMappedElementsT2() > 0) {
						UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(container1, mapper, classDiff, f -> declaresClassMovedFromAnotherFile(f, removedClass.getSourceFile()));
						if(allTopLevelStatementsMapped(container1, moveCodeMapper)) {
							String nextFile = classDiff.getNextClass().getSourceFile();
							boolean sameFileName = nextFile.substring(nextFile.lastIndexOf('/') + 1).equals(fileName1);
							//the target with the most mappings, or the one with the same file name among equal ones
							if(bestMapper == null || moveCodeMapper.getMappings().size() > bestMapper.getMappings().size() ||
									(moveCodeMapper.getMappings().size() == bestMapper.getMappings().size() && sameFileName && !bestSameFileName)) {
								bestMapper = moveCodeMapper;
								bestSameFileName = sameFileName;
							}
						}
					}
				}
			}
			if(bestMapper != null) {
				refactorings.add(new MoveCodeRefactoring(bestMapper.getContainer1(), bestMapper.getContainer2(), bestMapper, Type.MOVE_BETWEEN_FILES));
			}
		}
	}

	//the functions of the deleted module are part of it too, so that a module whose functions are deleted is not moved because of its few top-level statements,
	//i.e., const debug = Debug('compass-e2e-tests').extend('keychain') of the deleted keychain.ts and the new const debug = Debug('import-export-connections') of a test
	private boolean allOperationsMoved(UMLClass removedClass) {
		for(UMLOperation operation : removedClass.getOperations()) {
			boolean moved = false;
			for(Refactoring r : refactorings) {
				if(r instanceof MoveOperationRefactoring move && move.getOriginalOperation().equals(operation)) {
					moved = true;
					break;
				}
			}
			if(!moved) {
				return false;
			}
		}
		return true;
	}

	//the statement declares a class moved from another file, i.e., an object literal of another deleted fixture merged into the same file
	private boolean declaresClassMovedFromAnotherFile(AbstractCodeFragment fragment2, String filePath1) {
		List<UMLClassBaseDiff> classDiffs = new ArrayList<>();
		classDiffs.addAll(classMoveDiffList);
		classDiffs.addAll(innerClassMoveDiffList);
		classDiffs.addAll(classRenameDiffList);
		for(UMLClassBaseDiff classDiff : classDiffs) {
			if(!classDiff.getOriginalClass().getSourceFile().equals(filePath1) &&
					classDiff.getNextClass().getSourceFile().equals(fragment2.getLocationInfo().getFilePath()) &&
					fragment2.getLocationInfo().subsumes(classDiff.getNextClass().getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	//the whole deleted module is moved, so that a few statements matching by chance are not reported as moved code
	private static boolean allTopLevelStatementsMapped(ModuleContainer container1, UMLOperationBodyMapper moveCodeMapper) {
		Set<AbstractCodeFragment> mapped = new HashSet<>();
		for(AbstractCodeMapping mapping : moveCodeMapper.getMappings()) {
			mapped.add(mapping.getFragment1());
		}
		for(AbstractStatement statement : container1.getStatementList()) {
			if(!mapped.contains(statement)) {
				return false;
			}
		}
		return true;
	}

	private void checkForMovedCodeBetweenTestFixtures() throws RefactoringMinerTimedOutException {
		List<UMLOperationBodyMapper> mappersWithUnmatchedStatementsInSetUpT1 = new ArrayList<UMLOperationBodyMapper>();
		List<UMLOperationBodyMapper> mappersWithUnmatchedStatementsInSetUpT2 = new ArrayList<UMLOperationBodyMapper>();
		List<UMLOperationBodyMapper> mappersWithUnmatchedStatementsInTearDownT1 = new ArrayList<UMLOperationBodyMapper>();
		List<UMLOperationBodyMapper> mappersWithUnmatchedStatementsInTearDownT2 = new ArrayList<UMLOperationBodyMapper>();
		for(UMLClassDiff classDiff  : commonClassDiffList) {
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				if(mapper.involvesSetUpMethods()) {
					if(mapper.getNonMappedLeavesT1().size() > 0 || mapper.getNonMappedInnerNodesT1().size() > 0) {
						mappersWithUnmatchedStatementsInSetUpT1.add(mapper);
					}
					else if(mapper.getNonMappedLeavesT2().size() > 0 || mapper.getNonMappedInnerNodesT2().size() > 0) {
						mappersWithUnmatchedStatementsInSetUpT2.add(mapper);
					}
				}
				else if(mapper.involvesTearDownMethods()) {
					if(mapper.getNonMappedLeavesT1().size() > 0 || mapper.getNonMappedInnerNodesT1().size() > 0) {
						mappersWithUnmatchedStatementsInTearDownT1.add(mapper);
					}
					else if(mapper.getNonMappedLeavesT2().size() > 0 || mapper.getNonMappedInnerNodesT2().size() > 0) {
						mappersWithUnmatchedStatementsInTearDownT2.add(mapper);
					}
				}
			}
		}
		List<UMLOperationBodyMapper> moveCodeMappers = new ArrayList<>();
		for(UMLOperationBodyMapper mapperT1 : mappersWithUnmatchedStatementsInSetUpT1) {
			for(UMLOperationBodyMapper mapperT2 : mappersWithUnmatchedStatementsInSetUpT2) {
				UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapperT1, mapperT2, mapperT1.getClassDiff());
				for(AbstractCodeMapping mapping : new LinkedHashSet<>(moveCodeMapper.getMappings())) {
					for(Refactoring r : refactorings) {
						if(r instanceof MoveOperationRefactoring move) {
							if(move.getBodyMapper().alreadyMatched1(mapping.getFragment1()) || move.getBodyMapper().alreadyMatched2(mapping.getFragment2())) {
								moveCodeMapper.removeMapping(mapping);
								break;
							}
						}
						else if(r instanceof ExtractOperationRefactoring move) {
							if(move.getBodyMapper().alreadyMatched1(mapping.getFragment1()) || move.getBodyMapper().alreadyMatched2(mapping.getFragment2())) {
								moveCodeMapper.removeMapping(mapping);
								break;
							}
						}
					}
				}
				moveCodeMapper.removeMappingsToPreexistingStatements();
				if(moveCodeMapper.containsMovedCode()) {
					MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_FILES);
					if(!moveCodeMappers.contains(moveCodeMapper))
						moveCodeMappers.add(moveCodeMapper);
					refactorings.add(ref);
				}
			}
		}
		for(UMLOperationBodyMapper mapperT1 : mappersWithUnmatchedStatementsInTearDownT1) {
			for(UMLOperationBodyMapper mapperT2 : mappersWithUnmatchedStatementsInTearDownT2) {
				UMLOperationBodyMapper moveCodeMapper = new UMLOperationBodyMapper(mapperT1, mapperT2, mapperT1.getClassDiff());
				for(AbstractCodeMapping mapping : new LinkedHashSet<>(moveCodeMapper.getMappings())) {
					for(Refactoring r : refactorings) {
						if(r instanceof MoveOperationRefactoring move) {
							if(move.getBodyMapper().alreadyMatched1(mapping.getFragment1()) || move.getBodyMapper().alreadyMatched2(mapping.getFragment2())) {
								moveCodeMapper.removeMapping(mapping);
								break;
							}
						}
						else if(r instanceof ExtractOperationRefactoring move) {
							if(move.getBodyMapper().alreadyMatched1(mapping.getFragment1()) || move.getBodyMapper().alreadyMatched2(mapping.getFragment2())) {
								moveCodeMapper.removeMapping(mapping);
								break;
							}
						}
					}
				}
				moveCodeMapper.removeMappingsToPreexistingStatements();
				if(moveCodeMapper.containsMovedCode()) {
					MoveCodeRefactoring ref = new MoveCodeRefactoring(moveCodeMapper.getContainer1(), moveCodeMapper.getContainer2(), moveCodeMapper, Type.MOVE_BETWEEN_FILES);
					if(!moveCodeMappers.contains(moveCodeMapper))
						moveCodeMappers.add(moveCodeMapper);
					refactorings.add(ref);
				}
			}
		}
	}

	private Map<UMLTypeParameter, UMLType> typeParameterToTypeArgumentMap(String subclass, String superclass) {
		Map<UMLTypeParameter, UMLType> typeParameterToTypeArgumentMap = new LinkedHashMap<UMLTypeParameter, UMLType>();
		UMLClassBaseDiff subclassDiff = getUMLClassDiff(subclass);
		if(subclassDiff != null) {
			UMLType superclassType = subclassDiff.getNewSuperclass();
			if(superclassType != null) {
				UMLClassBaseDiff superclassDiff = getUMLClassDiff(superclass);
				if(superclassDiff != null) {
					List<UMLTypeParameter> typeParameters = superclassDiff.getNextClass().getTypeParameters();
					List<UMLType> typeArguments = superclassType.getTypeArguments();
					if(typeParameters.size() == typeArguments.size()) {
						for(int i=0; i<typeParameters.size(); i++) {
							typeParameterToTypeArgumentMap.put(typeParameters.get(i), typeArguments.get(i));
						}
					}
				}
			}
		}
		return typeParameterToTypeArgumentMap;
	}

	//the best partner of an operation is left to another operation of its side whose name contains the partner's name or is contained in it, and that matches
	//more of the partner's statements exactly, i.e., LocalVectorToWorldVector() is the moved LocalVectorToWorldVectorWithoutRotation() with the same body,
	//not CalculateLeftPaddingOfChildTextLabel(), removed before it in the same class (createthis_vr_ui d6743a9d)
	private boolean betterMatchWithRelatedName(UMLOperation partner, UMLOperation chosen, List<UMLOperation> sameSideOperations, int exactMatches, boolean partnerIsRemoved) throws RefactoringMinerTimedOutException {
		String partnerName = partner.getName().toLowerCase();
		String chosenName = chosen.getName().toLowerCase();
		if(partnerName.contains(chosenName) || chosenName.contains(partnerName)) {
			return false;
		}
		for(UMLOperation other : sameSideOperations) {
			if(other.equals(chosen) || other.getClassName().equals(partner.getClassName())) {
				continue;
			}
			String otherName = other.getName().toLowerCase();
			if(!otherName.contains(partnerName) && !partnerName.contains(otherName)) {
				continue;
			}
			UMLOperation removed = partnerIsRemoved ? partner : other;
			UMLOperation added = partnerIsRemoved ? other : partner;
			UMLClassBaseDiff classDiff = getUMLClassDiff(removed.getClassName());
			if(classDiff == null) {
				classDiff = getUMLClassDiff(added.getClassName());
			}
			UMLOperationBodyMapper mapper = new UMLOperationBodyMapper(removed, added, classDiff);
			if(mapper.exactMatches() > exactMatches) {
				return true;
			}
		}
		return false;
	}

	private List<UMLOperationBodyMapper> firstMappers(TreeMap<Integer, List<UMLOperationBodyMapper>> operationBodyMapperMap) {
		List<UMLOperationBodyMapper> firstMappers = new ArrayList<UMLOperationBodyMapper>(operationBodyMapperMap.get(operationBodyMapperMap.lastKey()));
		List<UMLOperationBodyMapper> extraMappers = operationBodyMapperMap.get(0);
		if(extraMappers != null && operationBodyMapperMap.lastKey() != 0) {
			for(UMLOperationBodyMapper extraMapper : extraMappers) {
				UMLOperation operation1 = extraMapper.getOperation1();
				UMLOperation operation2 = extraMapper.getOperation2();
				if(operation1.equalSignature(operation2)) {
					List<AbstractCodeMapping> mappings = new ArrayList<AbstractCodeMapping>(extraMapper.getMappings());
					if(mappings.size() == 1) {
						Set<Replacement> replacements = mappings.get(0).getReplacements();
						if(replacements.size() == 1) {
							Replacement replacement = replacements.iterator().next();
							List<String> parameterNames1 = operation1.getParameterNameList();
							List<String> parameterNames2 = operation2.getParameterNameList();
							for(int i=0; i<parameterNames1.size(); i++) {
								String parameterName1 = parameterNames1.get(i);
								String parameterName2 = parameterNames2.get(i);
								if(replacement.getBefore().equals(parameterName1) &&
										replacement.getAfter().equals(parameterName2)) {
									firstMappers.add(extraMapper);
									break;
								}
							}
						}
					}
				}
			}
		}
		return firstMappers;
	}

	private boolean allRenamedOperations(List<UMLOperationBodyMapper> mappers) {
		for (UMLOperationBodyMapper mapper : mappers) {
			if(mapper.getContainer1().getName().equals(mapper.getContainer2().getName())) {
				return false;
			}
			else if(mapper.getContainer1().getName().contains(".") && !mapper.getContainer2().getName().contains(".")) {
				String name1 = mapper.getContainer1().getName().substring(mapper.getContainer1().getName().lastIndexOf(".")+1, mapper.getContainer1().getName().length());
				if(name1.equals(mapper.getContainer2().getName()))
					return false;
			}
			else if(!mapper.getContainer1().getName().contains(".") && mapper.getContainer2().getName().contains(".")) {
				String name2 = mapper.getContainer2().getName().substring(mapper.getContainer2().getName().lastIndexOf(".")+1, mapper.getContainer2().getName().length());
				if(name2.equals(mapper.getContainer1().getName()))
					return false;
			}
		}
		return true;
	}

	private boolean sameSourceAndTargetClass(List<UMLOperationBodyMapper> mappers) {
		if(mappers.size() == 1) {
			return false;
		}
		String sourceClassName = null;
		String targetClassName = null;
		for (UMLOperationBodyMapper mapper : mappers) {
			String mapperSourceClassName = mapper.getContainer1().getClassName();
			if(sourceClassName == null) {
				sourceClassName = mapperSourceClassName;
			}
			else if(!mapperSourceClassName.equals(sourceClassName)) {
				return false;
			}
			String mapperTargetClassName = mapper.getContainer2().getClassName();
			if(targetClassName == null) {
				targetClassName = mapperTargetClassName;
			}
			else if(!mapperTargetClassName.equals(targetClassName)) {
				return false;
			}
		}
		return true;
	}

	//the expression is the whole value assigned by the statement, i.e., x = new Foo(); moved to the initializer of field x of an extracted class,
	//not a sub-expression of the assigned value, like DateTime.MinValue in a lambda of songList = songList.OrderBy(...).ThenByDescending(x => ... ? DateTime.MinValue : ...)
	//(BeatSaberSongBrowser 828c7987)
	private static boolean assignedValueOfStatement(AbstractCodeFragment statement, LeafExpression expression, String value, String assignmentOperator) {
		for(LeafExpression assignment : statement.getAssignments()) {
			if(statement.getString().startsWith(assignment.getString()) && assignment.getString().endsWith(assignmentOperator + value) &&
					assignment.getLocationInfo().getEndOffset() == expression.getLocationInfo().getEndOffset()) {
				return true;
			}
		}
		return false;
	}

	private boolean mappedElementsMoreThanNonMappedT1AndT2(int mappings, UMLOperationBodyMapper operationBodyMapper) {
		Constants LANG1 = operationBodyMapper.LANG1;
		int nonMappedElementsT1 = operationBodyMapper.nonMappedElementsT1();
		int nonMappedElementsT2 = operationBodyMapper.nonMappedElementsT2();
		UMLClass addedClass = getAddedClass(operationBodyMapper.getContainer2().getClassName());
		int nonMappedStatementsDeclaringSameVariable = 0;
		for(ListIterator<AbstractCodeFragment> leafIterator1 = operationBodyMapper.getNonMappedLeavesT1().listIterator(); leafIterator1.hasNext();) {
			AbstractCodeFragment s1 = leafIterator1.next();
			for(AbstractCodeFragment s2 : operationBodyMapper.getNonMappedLeavesT2()) {
				if(s1.getVariableDeclarations().size() == 1 && s2.getVariableDeclarations().size() == 1) {
					VariableDeclaration v1 = s1.getVariableDeclarations().get(0);
					VariableDeclaration v2 = s2.getVariableDeclarations().get(0);
					if(v1.getVariableName().equals(v2.getVariableName()) && v1.equalType(v2)) {
						nonMappedStatementsDeclaringSameVariable++;
					}
				}
			}
			if(addedClass != null && s1.getVariableDeclarations().size() == 1) {
				VariableDeclaration v1 = s1.getVariableDeclarations().get(0);
				for(UMLAttribute attribute : addedClass.getAttributes()) {
					VariableDeclaration attributeDeclaration = attribute.getVariableDeclaration();
					if(attributeDeclaration.getInitializer() != null && v1.getInitializer() != null) {
						String attributeInitializer = attributeDeclaration.getInitializer().getString();
						String variableInitializer = v1.getInitializer().getString();
						if(attributeInitializer.equals(variableInitializer) && attributeDeclaration.equalType(v1) && !initializerContainsTypeLiteral(v1, attributeDeclaration) &&
								matchingName(v1, attribute)) {
							nonMappedStatementsDeclaringSameVariable++;
							leafIterator1.remove();
							LeafMapping mapping = new LeafMapping(v1.getInitializer(), attributeDeclaration.getInitializer(),
									operationBodyMapper.getContainer1(),
									operationBodyMapper.getContainer2());
							operationBodyMapper.addMapping(mapping);
							Set<AbstractCodeMapping> variableReferences = VariableReferenceExtractor.findReferences(v1, attributeDeclaration, operationBodyMapper.getMappings());
							RenameVariableRefactoring ref = new RenameVariableRefactoring(v1, attributeDeclaration, operationBodyMapper.getContainer1(), operationBodyMapper.getContainer2(), variableReferences, false);
							//reported with the refactorings of the mapper only if the move is accepted
							operationBodyMapper.getRefactoringsAfterPostProcessing().add(ref);
							mappings++;
							break;
						}
					}
				}
			}
			else if(addedClass != null && s1.getString().contains(LANG1.ASSIGNMENT)) {
				for(UMLAttribute attribute : addedClass.getAttributes()) {
					VariableDeclaration attributeDeclaration = attribute.getVariableDeclaration();
					if(attributeDeclaration.getInitializer() != null) {
						String attributeInitializer = attributeDeclaration.getInitializer().getString();
						List<LeafExpression> matchingExpressions = s1.findExpression(attributeInitializer);
						for(LeafExpression expression : matchingExpressions) {
							LeafMapping mapping = new LeafMapping(expression, attributeDeclaration.getInitializer(),
									operationBodyMapper.getContainer1(),
									operationBodyMapper.getContainer2());
							operationBodyMapper.addMapping(mapping);
						}
						if(matchingExpressions.size() > 0) {
							nonMappedStatementsDeclaringSameVariable++;
							leafIterator1.remove();
							mappings++;
							break;
						}
					}
				}
			}
		}
		Set<AbstractCodeMapping> mappingsToBeRemoved = new HashSet<>();
		Set<AbstractCodeMapping> mappingsToBeAdded = new HashSet<>();
		for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
			if(operationBodyMapper.getContainer1().getName().equals(operationBodyMapper.getContainer2().getName()) &&
					(mapping.isIdenticalWithExtractedVariable() || mapping.isIdenticalWithInlinedVariable())) {
				mappings++;
			}
			AbstractCodeFragment s1 = mapping.getFragment1();
			if(addedClass != null && s1.getVariableDeclarations().size() == 1) {
				VariableDeclaration v1 = s1.getVariableDeclarations().get(0);
				for(UMLAttribute attribute : addedClass.getAttributes()) {
					VariableDeclaration attributeDeclaration = attribute.getVariableDeclaration();
					if(attributeDeclaration.getInitializer() != null && v1.getInitializer() != null) {
						String attributeInitializer = attributeDeclaration.getInitializer().getString();
						String variableInitializer = v1.getInitializer().getString();
						if(attributeInitializer.equals(variableInitializer) && attributeDeclaration.equalType(v1) &&
								matchingName(v1, attribute)) {
							LeafMapping newMapping = new LeafMapping(v1.getInitializer(), attributeDeclaration.getInitializer(),
									operationBodyMapper.getContainer1(),
									operationBodyMapper.getContainer2());
							mappingsToBeAdded.add(newMapping);
							nonMappedStatementsDeclaringSameVariable++;
							mappingsToBeRemoved.add(mapping);
							break;
						}
					}
				}
			}
			else if(addedClass != null && s1.getString().contains(LANG1.ASSIGNMENT) && !s1.getString().contains("==") && !s1.getString().contains("!=") && !s1.getString().contains("<=") && !s1.getString().contains(">=")) {
				for(UMLAttribute attribute : addedClass.getAttributes()) {
					VariableDeclaration attributeDeclaration = attribute.getVariableDeclaration();
					if(attributeDeclaration.getInitializer() != null) {
						String attributeInitializer = attributeDeclaration.getInitializer().getString();
						List<LeafExpression> matchingExpressions = new ArrayList<>();
						for(LeafExpression expression : s1.findExpression(attributeInitializer)) {
							if(assignedValueOfStatement(s1, expression, attributeInitializer, LANG1.ASSIGNMENT)) {
								matchingExpressions.add(expression);
							}
						}
						for(LeafExpression expression : matchingExpressions) {
							LeafMapping newMapping = new LeafMapping(expression, attributeDeclaration.getInitializer(),
									operationBodyMapper.getContainer1(),
									operationBodyMapper.getContainer2());
							mappingsToBeAdded.add(newMapping);
						}
						if(matchingExpressions.size() > 0) {
							nonMappedStatementsDeclaringSameVariable++;
							mappingsToBeRemoved.add(mapping);
							break;
						}
					}
				}
			}
		}
		for(AbstractCodeMapping mappingToBeRemoved : mappingsToBeRemoved) {
			operationBodyMapper.removeMapping(mappingToBeRemoved);
		}
		for(AbstractCodeMapping mappingToBeAdded : mappingsToBeAdded) {
			operationBodyMapper.addMapping(mappingToBeAdded);
		}
		int nonMappedLoopsIteratingOverSameVariable = 0;
		for(CompositeStatementObject c1 : operationBodyMapper.getNonMappedInnerNodesT1()) {
			if(c1.isLoop()) {
				for(CompositeStatementObject c2 : operationBodyMapper.getNonMappedInnerNodesT2()) {
					if(c2.isLoop()) {
						Set<String> intersection = StringBasedHeuristics.convertToStringSet(c1.getVariables());
						intersection.retainAll(StringBasedHeuristics.convertToStringSet(c2.getVariables()));
						if(!intersection.isEmpty()) {
							nonMappedLoopsIteratingOverSameVariable++;
						}
					}
				}
			}
		}
		UMLOperation operation1 = operationBodyMapper.getOperation1();
		UMLOperation operation2 = operationBodyMapper.getOperation2();
		boolean identicalJavadoc = false;
		if(operation1 != null && operation2 != null && operation1.getJavadoc() != null && operation2.getJavadoc() != null && operation1.getJavadoc().equalText(operation2.getJavadoc())) {
			identicalJavadoc = true;
		}
		boolean matchingClassName = false;
		if(operationBodyMapper.getContainer1().isConstructor() && operationBodyMapper.getContainer2().isConstructor()) {
			String[] tokens1 = LeafType.splitCamelCase(operationBodyMapper.getContainer1().getClassName());
			String[] tokens2 = LeafType.splitCamelCase(operationBodyMapper.getContainer2().getClassName());
			int commonTokens = 0;
			for(String token1 : tokens1) {
				for(String token2 : tokens2) {
					if(token1.equals(token2)) {
						commonTokens++;
					}
				}
			}
			matchingClassName = commonTokens >= Math.max(tokens1.length, tokens2.length)/2;
		}
		int fragmentsNestedUnderMapping = 0;
		for(AbstractCodeFragment s2 : operationBodyMapper.getNonMappedLeavesT2()) {
			for(AbstractCodeMapping mapping : operationBodyMapper.getMappings()) {
				if(mapping.getFragment2() instanceof StatementObject && mapping.getFragment2().getLocationInfo().subsumes(s2.getLocationInfo())) {
					fragmentsNestedUnderMapping++;
					break;
				}
			}
		}
		return (mappings > nonMappedElementsT1-nonMappedStatementsDeclaringSameVariable-nonMappedLoopsIteratingOverSameVariable &&
				mappings > nonMappedElementsT2-nonMappedStatementsDeclaringSameVariable-nonMappedLoopsIteratingOverSameVariable-fragmentsNestedUnderMapping) ||
				(mappings > 10 && mappings >= nonMappedElementsT1-nonMappedStatementsDeclaringSameVariable-nonMappedLoopsIteratingOverSameVariable &&
						mappings >= nonMappedElementsT2-nonMappedStatementsDeclaringSameVariable-nonMappedLoopsIteratingOverSameVariable) ||
				(nonMappedElementsT1-nonMappedStatementsDeclaringSameVariable-nonMappedLoopsIteratingOverSameVariable <= 0 && mappings > Math.floor(nonMappedElementsT2/2.0)) ||
				(nonMappedElementsT2-nonMappedStatementsDeclaringSameVariable-nonMappedLoopsIteratingOverSameVariable <= 0 && mappings > Math.floor(nonMappedElementsT1/2.0)) ||
				(mappings > Math.floor(nonMappedElementsT2/2.0) && mappings > Math.floor(nonMappedElementsT1/2.0) && (identicalJavadoc || matchingClassName));
	}

	private boolean matchingName(VariableDeclaration v1, UMLAttribute attribute) {
		if(attribute.getName().equals(v1.getVariableName())) {
			return true;
		}
		if(attribute.getName().toLowerCase().contains(v1.getVariableName().toLowerCase()) && v1.getVariableName().length() > 1) {
			return true;
		}
		if(v1.getVariableName().toLowerCase().contains(attribute.getName().toLowerCase()) && attribute.getName().length() > 1) {
			return true;
		}
		return false;
	}

	private boolean isPartOfMethodInlined(VariableDeclarationContainer removedOperation, VariableDeclarationContainer addedOperation, List<UMLOperation> removedOperations, UMLAbstractClassDiff classDiff) {
		//filter removedOperations that belong to the same class as the removedOperation
		List<UMLOperation> filteredRemovedOperations = new ArrayList<>();
		for(UMLOperation operation : removedOperations) {
			if(operation.getClassName().equals(removedOperation.getClassName())) {
				filteredRemovedOperations.add(operation);
			}
		}
		List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
		List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
		Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
		intersection.retainAll(addedOperationInvocations);
		int numberOfInvocationsMissingFromAddedOperation = new LinkedHashSet<AbstractCall>(addedOperationInvocations).size() - intersection.size();
		
		Set<AbstractCall> operationInvocationsInMethodsCalledByRemovedOperation = new LinkedHashSet<AbstractCall>();
		for(AbstractCall removedOperationInvocation : removedOperationInvocations) {
			if(!intersection.contains(removedOperationInvocation)) {
				for(UMLOperation operation : filteredRemovedOperations) {
					if(!operation.equals(removedOperation) && operation.getBody() != null) {
						if(removedOperationInvocation.matchesOperation(operation, removedOperation, classDiff, this)) {
							//removedOperation calls another removed method
							operationInvocationsInMethodsCalledByRemovedOperation.addAll(operation.getAllOperationInvocations());
						}
					}
				}
			}
		}
		Set<AbstractCall> newIntersection = new LinkedHashSet<AbstractCall>(addedOperationInvocations);
		newIntersection.retainAll(operationInvocationsInMethodsCalledByRemovedOperation);
		
		Set<AbstractCall> addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted = new LinkedHashSet<AbstractCall>(addedOperationInvocations);
		addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.removeAll(intersection);
		addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.removeAll(newIntersection);
		for(Iterator<AbstractCall> operationInvocationIterator = addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.iterator(); operationInvocationIterator.hasNext();) {
			AbstractCall invocation = operationInvocationIterator.next();
			if(invocation.getName().startsWith("get") || invocation.getName().equals("add") || invocation.getName().equals("contains")) {
				operationInvocationIterator.remove();
			}
		}
		
		int numberOfInvocationsCalledByAddedOperationFoundInOtherRemovedOperations = newIntersection.size();
		int numberOfInvocationsMissingFromAddedOperationWithoutThoseFoundInOtherRemovedOperations = numberOfInvocationsMissingFromAddedOperation - numberOfInvocationsCalledByAddedOperationFoundInOtherRemovedOperations;
		return numberOfInvocationsCalledByAddedOperationFoundInOtherRemovedOperations > numberOfInvocationsMissingFromAddedOperationWithoutThoseFoundInOtherRemovedOperations ||
				numberOfInvocationsCalledByAddedOperationFoundInOtherRemovedOperations > addedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.size();
	}

	private boolean isPartOfMethodExtracted(UMLOperation removedOperation, UMLOperation addedOperation, List<UMLOperation> addedOperations, UMLAbstractClassDiff classDiff) {
		//filter addedOperations that belong to the same class as the addedOperation
		List<UMLOperation> filteredAddedOperations = new ArrayList<>();
		for(UMLOperation operation : addedOperations) {
			if(operation.getClassName().equals(addedOperation.getClassName())) {
				filteredAddedOperations.add(operation);
			}
		}
		return callsExtractedToCalledOperations(removedOperation, addedOperation, filteredAddedOperations, classDiff);
	}

	//most of the calls of the removed operation that are not in the added operation are in the candidate operations called from the added operation
	private boolean callsExtractedToCalledOperations(UMLOperation removedOperation, UMLOperation addedOperation, List<UMLOperation> candidateOperations, UMLAbstractClassDiff classDiff) {
		List<AbstractCall> removedOperationInvocations = removedOperation.getAllOperationInvocations();
		List<AbstractCall> addedOperationInvocations = addedOperation.getAllOperationInvocations();
		Set<AbstractCall> intersection = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
		intersection.retainAll(addedOperationInvocations);
		int numberOfInvocationsMissingFromRemovedOperation = new LinkedHashSet<AbstractCall>(removedOperationInvocations).size() - intersection.size();

		Set<AbstractCall> operationInvocationsInMethodsCalledByAddedOperation = new LinkedHashSet<AbstractCall>();
		for(AbstractCall addedOperationInvocation : addedOperationInvocations) {
			if(!intersection.contains(addedOperationInvocation)) {
				for(UMLOperation operation : candidateOperations) {
					if(!operation.equals(addedOperation) && operation.getBody() != null) {
						if(addedOperationInvocation.matchesOperation(operation, addedOperation, classDiff, this)) {
							//addedOperation calls another added method
							operationInvocationsInMethodsCalledByAddedOperation.addAll(operation.getAllOperationInvocations());
						}
					}
				}
			}
		}
		Set<AbstractCall> newIntersection = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
		newIntersection.retainAll(operationInvocationsInMethodsCalledByAddedOperation);

		Set<AbstractCall> removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted = new LinkedHashSet<AbstractCall>(removedOperationInvocations);
		removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.removeAll(intersection);
		removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.removeAll(newIntersection);
		for(Iterator<AbstractCall> operationInvocationIterator = removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.iterator(); operationInvocationIterator.hasNext();) {
			AbstractCall invocation = operationInvocationIterator.next();
			if(invocation.getName().startsWith("get")) {
				operationInvocationIterator.remove();
			}
		}
		int numberOfInvocationsOriginallyCalledByRemovedOperationFoundInOtherAddedOperations = newIntersection.size();
		int numberOfInvocationsMissingFromRemovedOperationWithoutThoseFoundInOtherAddedOperations = numberOfInvocationsMissingFromRemovedOperation - numberOfInvocationsOriginallyCalledByRemovedOperationFoundInOtherAddedOperations;
		return numberOfInvocationsOriginallyCalledByRemovedOperationFoundInOtherAddedOperations > numberOfInvocationsMissingFromRemovedOperationWithoutThoseFoundInOtherAddedOperations ||
				numberOfInvocationsOriginallyCalledByRemovedOperationFoundInOtherAddedOperations > removedOperationInvocationsWithIntersectionsAndGetterInvocationsSubtracted.size();
	}

	//the operation is already moved from an operation with the same name, which is no longer in the removed operations,
	//i.e., getDataServiceForConnection() of ConnectionsManager, while TestConnectionsManager has another operation with this name (compass 00209272)
	private boolean movedFromOperationWithTheSameName(UMLOperation addedOperation) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof MoveOperationRefactoring move && move.getMovedOperation().equals(addedOperation) &&
					move.getOriginalOperation().getName().equals(addedOperation.getName())) {
				return true;
			}
		}
		return false;
	}

	//the removed and the added operation have the same name, which no other removed or added operation has
	private static boolean keepsUniqueName(UMLOperation removedOperation, UMLOperation addedOperation, List<UMLOperation> removedOperations, List<UMLOperation> addedOperations) {
		String name = removedOperation.getName();
		if(!name.equals(addedOperation.getName())) {
			return false;
		}
		for(UMLOperation operation : removedOperations) {
			if(operation != removedOperation && operation.getName().equals(name)) {
				return false;
			}
		}
		for(UMLOperation operation : addedOperations) {
			if(operation != addedOperation && operation.getName().equals(name)) {
				return false;
			}
		}
		return true;
	}

	private boolean movedAndRenamedMethodSignature(UMLOperation removedOperation, UMLOperation addedOperation, UMLOperationBodyMapper mapper, boolean multipleMappers) {
		Constants LANG1 = mapper.LANG1;
		Constants LANG2 = mapper.LANG2;
		boolean default1 = removedOperation.getDefaultExpression() != null;
		boolean default2 = addedOperation.getDefaultExpression() != null;
		if(default1 != default2 && LANG1.equals(Constants.KOTLIN) && LANG2.equals(Constants.KOTLIN)) {
			return false;
		}
		List<AbstractCodeMapping> exactMatchListWithoutMatchesInNestedContainers = mapper.getExactMatchesWithoutMatchesInNestedContainers();
		int exactMatchesWithoutMatchesInNestedContainers = exactMatchListWithoutMatchesInNestedContainers.size();
		if(!removedOperation.getName().equals(addedOperation.getName()) &&
				mapper.getMappings().size() == 1 && exactMatchesWithoutMatchesInNestedContainers == 1 && exactMatchListWithoutMatchesInNestedContainers.get(0).getFragment1().throwsNewException()) {
			return false;
		}
		UMLClassBaseDiff addedOperationClassDiff = getUMLClassDiff(addedOperation.getClassName());
		if(addedOperationClassDiff != null) {
			for(Refactoring r : addedOperationClassDiff.getRefactoringsBeforePostProcessing()) {
				if(r instanceof ExtractOperationRefactoring) {
					ExtractOperationRefactoring extractRefactoring = (ExtractOperationRefactoring)r;
					if(extractRefactoring.getExtractedOperation().equals(addedOperation)) {
						return false;
					}
				}
			}
		}
		UMLClassBaseDiff removedOperationClassDiff = getUMLClassDiff(removedOperation.getClassName());
		if(removedOperationClassDiff != null && removedOperationClassDiff.containsOperationWithTheSameSignatureInNextClass(removedOperation)) {
			return false;
		}
		if((removedOperation.isGetter() || removedOperation.isSetter() || addedOperation.isGetter() || addedOperation.isSetter()) &&
				mapper.mappingsWithoutBlocks() == 1 && mapper.getMappings().size() == 1) {
			if(!mapper.getMappings().iterator().next().isExact() || multipleMappers) {
				return false;
			}
		}
		if((removedOperation.isConstructor() || addedOperation.isConstructor()) && mapper.mappingsWithoutBlocks() > 0) {
			if(!(mapper.allMappingsAreExactMatches() && mapper.nonMappedElementsT1() == 0 && mapper.nonMappedElementsT2() == 0)) {
				return false;
			}
			if(mapper.mappingsWithoutBlocks() == 1 && mapper.getMappings().size() == 1 && mapper.exactMatches() == 1 && multipleMappers) {
				return false;
			}
		}
		int exactLeafMappings = 0;
		boolean identicalStringLiterals = false;
		int todoMappings = 0;
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			if(mapping instanceof LeafMapping && mapping.isExact() && !mapping.getFragment1().getString().startsWith(LANG1.RETURN_SPACE)
					&& !(mapping.getFragment1() instanceof LeafExpression && mapping.getFragment2() instanceof LeafExpression)) {
				boolean pipelineRef = false;
				for(Refactoring r : mapping.getRefactorings()) {
					if(r.getRefactoringType().equals(RefactoringType.REPLACE_LOOP_WITH_PIPELINE) || r.getRefactoringType().equals(RefactoringType.REPLACE_PIPELINE_WITH_LOOP))
						pipelineRef = true;
				}
				if(!pipelineRef) {
					exactLeafMappings++;
				}
			}
			List<LeafExpression> expressions1 = mapping.getFragment1().getStringLiterals();
			List<LeafExpression> expressions2 = mapping.getFragment2().getStringLiterals();
			int matches = 0;
			if(expressions1.size() == expressions2.size()) {
				for(int i=0; i<expressions1.size(); i++) {
					LeafExpression expr1 = expressions1.get(i);
					LeafExpression expr2 = expressions2.get(i);
					if(expr1.getString().equals(expr2.getString())) {
						matches++;
					}
				}
			}
			if(matches == expressions1.size() && matches >= 10) {
				identicalStringLiterals = true;
			}
			AbstractCall call1 = mapping.getFragment1().invocationCoveringEntireFragment();
			AbstractCall call2 = mapping.getFragment2().invocationCoveringEntireFragment();
			if(call1 != null && call2 != null && call1.getName().equals("TODO") && call2.getName().equals("TODO")) {
				todoMappings++;
			}
		}
		if(todoMappings == mapper.getMappings().size() && todoMappings > 0) {
			return false;
		}
		double normalizedEditDistance = mapper.normalizedEditDistance();
		boolean zeroNonMapped = mapper.getNonMappedLeavesT1().size() == 0 && mapper.getNonMappedLeavesT2().size() == 0 &&
				mapper.getNonMappedInnerNodesT1().size() == 0 && mapper.getNonMappedInnerNodesT2().size() == 0 &&
				removedOperation.hasTestAnnotation() && addedOperation.hasTestAnnotation();
		boolean containsName = false;
		if(addedOperation.getName().contains(".") && !removedOperation.getName().contains(".")) {
			String finalPart = addedOperation.getName().substring(addedOperation.getName().lastIndexOf(".")+1, addedOperation.getName().length());
			if(removedOperation.getName().contains(finalPart))
				containsName = true;
		}
		if(exactLeafMappings == 0 && !zeroNonMapped && !identicalStringLiterals && normalizedEditDistance > 0.24 && !containsName) {
			return false;
		}
		if(exactLeafMappings == 1 && normalizedEditDistance > 0.51 && (mapper.nonMappedElementsT1() > 0 || mapper.nonMappedElementsT2() > 0)) {
			return false;
		}
		if(mapper.mappingsWithoutBlocks() == 1) {
			for(AbstractCodeMapping mapping : mapper.getMappings()) {
				String fragment1 = mapping.getFragment1().getString();
				String fragment2 = mapping.getFragment2().getString();
				if(fragment1.equals(LANG1.RETURN_TRUE) || fragment1.equals(LANG1.RETURN_FALSE) || fragment1.equals(LANG1.RETURN_THIS) || fragment1.equals(LANG1.RETURN_NULL) || fragment1.equals(LANG1.RETURN_STATEMENT) ||
						fragment2.equals(LANG2.RETURN_TRUE) || fragment2.equals(LANG2.RETURN_FALSE) || fragment2.equals(LANG2.RETURN_THIS) || fragment2.equals(LANG2.RETURN_NULL) || fragment2.equals(LANG2.RETURN_STATEMENT)) {
					return false;
				}
				if(mapping.getFragment1().getVariables().size() == 1 && mapping.getFragment2().getVariables().size() == 1 &&
						fragment1.equals(LANG1.RETURN_SPACE + mapping.getFragment1().getVariables().get(0).getString() + LANG1.STATEMENT_TERMINATION) &&
						fragment2.equals(LANG2.RETURN_SPACE + mapping.getFragment2().getVariables().get(0).getString() + LANG2.STATEMENT_TERMINATION) &&
						!removedOperation.getParameterNameList().contains(mapping.getFragment1().getVariables().get(0).getString()) &&
						!addedOperation.getParameterNameList().contains(mapping.getFragment2().getVariables().get(0).getString())) {
					return false;
				}
			}
			if(removedOperation.hasTestAnnotation() && addedOperation.hasTestAnnotation()) {
				return false;
			}
		}
		if(addedOperation.isAbstract() == removedOperation.isAbstract() &&
				addedOperation.equalTypeParametersOfCommonParameters(removedOperation)) {
			List<UMLType> addedOperationParameterTypeList = addedOperation.getParameterTypeList();
			List<UMLType> removedOperationParameterTypeList = removedOperation.getParameterTypeList();
			if(addedOperationParameterTypeList.equals(removedOperationParameterTypeList) && addedOperationParameterTypeList.size() > 0) {
				return true;
			}
			else {
				// ignore parameters of types sourceClass and targetClass
				List<UMLParameter> oldParameters = new ArrayList<UMLParameter>();
				Set<String> oldParameterNames = new LinkedHashSet<String>();
				for (UMLParameter oldParameter : removedOperation.getParameters()) {
					if (!oldParameter.getKind().equals("return") && !isSourceOrTargetClass(oldParameter.getType(), removedOperation, addedOperation)) {
						oldParameters.add(oldParameter);
						oldParameterNames.add(oldParameter.getName());
					}
				}
				List<UMLParameter> newParameters = new ArrayList<UMLParameter>();
				Set<String> newParameterNames = new LinkedHashSet<String>();
				for (UMLParameter newParameter : addedOperation.getParameters()) {
					if (!newParameter.getKind().equals("return") && !isSourceOrTargetClass(newParameter.getType(), removedOperation, addedOperation)) {
						newParameters.add(newParameter);
						newParameterNames.add(newParameter.getName());
					}
				}
				Set<String> intersection = new LinkedHashSet<String>(oldParameterNames);
				intersection.retainAll(newParameterNames);
				boolean parameterMatch = oldParameters.equals(newParameters) || oldParameters.containsAll(newParameters) || newParameters.containsAll(oldParameters) || intersection.size() > 0 ||
						removedOperation.isStatic() || addedOperation.isStatic();
				boolean parametersAnnotation = removedOperation.hasParametersAnnotation() || addedOperation.hasParametersAnnotation();
				return (parameterMatch && oldParameters.size() > 0 && newParameters.size() > 0) ||
						(parameterMatch && addedOperation.equalReturnParameter(removedOperation) && (oldParameters.size() == 0 || newParameters.size() == 0)) ||
						 exactLeafMappings > 1 || parametersAnnotation;
			}
		}
		if(removedOperation.getBody() == null && addedOperation.getBody() == null) {
			return true;
		}
		return false;
	}

	//a module is not a class its functions can have as a parameter, i.e., the module of thread_info.h and struct thread_info* in C
	private boolean isSourceOrTargetClass(UMLType type, UMLOperation removedOperation, UMLOperation addedOperation) {
		return (looksLikeSameType(type.getClassType(), addedOperation.getClassName()) &&
				!(findClassInChildModel(addedOperation.getClassName()) instanceof UMLClass addedClass && addedClass.isModule())) ||
				(looksLikeSameType(type.getClassType(), removedOperation.getClassName()) &&
				!(findClassInParentModel(removedOperation.getClassName()) instanceof UMLClass removedClass && removedClass.isModule()));
	}

	private boolean movedMethodSignature(UMLOperation removedOperation, UMLOperation addedOperation, UMLOperationBodyMapper mapper, boolean multipleMappers) {
		Constants LANG1 = mapper.LANG1;
		if((removedOperation.isGetter() || removedOperation.isSetter() || addedOperation.isGetter() || addedOperation.isSetter()) &&
				mapper.mappingsWithoutBlocks() == 1 && mapper.getMappings().size() == 1) {
			if(!mapper.getMappings().iterator().next().isExact() || multipleMappers) {
				return false;
			}
		}
		if(removedOperation.isConstructor() && addedOperation.isConstructor()) {
			UMLAbstractClass class1 = findClassInParentModel(removedOperation.getClassName());
			UMLAbstractClass class2 = findClassInChildModel(addedOperation.getClassName());
			boolean commonSuperclass = class1 != null && class2 != null && class1.getSuperclass() != null && class2.getSuperclass() != null &&
					class1.getSuperclass().equals(class2.getSuperclass());
			//the constructor of a moved class, i.e., constructor(c, roundNumber) of class Block in block.js and in block.ts, which extends JSONRequest (algorand 65ef211b)
			boolean sameClassName = class1 != null && class2 != null && class1.getNonQualifiedName().equals(class2.getNonQualifiedName());
			if(!commonSuperclass && !sameClassName)
				return false;
		}
		boolean equalReturnTypeAndTypeParameter = (addedOperation.equalReturnParameter(removedOperation) || addedOperation.equalReturnParameterWithPluralClassType(removedOperation)) &&
						addedOperation.equalTypeParametersOfCommonParameters(removedOperation);
		boolean allMappingsAreIdentical = mapper.allMappingsAreIdentical() && !removedOperation.isGetter() && !addedOperation.isGetter();
		//the types of a moved method with more than one statement may change, when all its statements are mapped,
		//i.e., getDataServiceForConnection(connectionInfoId: ConnectionInfoId): DataService -> getDataServiceForConnection(connectionId: ConnectionId) (compass 00209272)
		boolean allStatementsAreMapped = mapper.mappingsWithoutBlocks() > 1 && mapper.nonMappedElementsT1() == 0 && mapper.nonMappedElementsT2() == 0 &&
				addedOperation.equalTypeParametersOfCommonParameters(removedOperation);
		if(addedOperation.getName().equals(removedOperation.getName()) &&
				addedOperation.isAbstract() == removedOperation.isAbstract() &&
				(equalReturnTypeAndTypeParameter || allMappingsAreIdentical || allStatementsAreMapped)) {
			if(addedOperation.getParameters().equals(removedOperation.getParameters()) || allMappingsAreIdentical || allStatementsAreMapped) {
				UMLClass addedClass = getAddedClass(addedOperation.getClassName());
				UMLClass removedClass = getRemovedClass(removedOperation.getClassName());
				if(removedClass != null && addedClass != null) {
					Set<UMLType> interfacesImplementedByAddedClasses = new LinkedHashSet<UMLType>();
					interfacesImplementedByAddedClasses.addAll(addedClass.getImplementedInterfaces());
					if(addedClass.getSuperclass() != null && addedClass.getSuperclass().getClassType().startsWith("Abstract")) {
						interfacesImplementedByAddedClasses.add(addedClass.getSuperclass());
					}
					Set<UMLType> interfacesImplementedByRemovedClasses = new LinkedHashSet<UMLType>();
					interfacesImplementedByRemovedClasses.addAll(removedClass.getImplementedInterfaces());
					if(removedClass.getSuperclass() != null && removedClass.getSuperclass().getClassType().startsWith("Abstract")) {
						interfacesImplementedByRemovedClasses.add(removedClass.getSuperclass());
					}
					Set<UMLType> interfaceIntersection = new LinkedHashSet<UMLType>(interfacesImplementedByAddedClasses);
					interfaceIntersection.retainAll(interfacesImplementedByRemovedClasses);
					if(interfaceIntersection.size() > 0) {
						int exactLeafMappings = 0;
						for(AbstractCodeMapping mapping : mapper.getMappings()) {
							if(mapping instanceof LeafMapping && mapping.isExact() && !mapping.getFragment1().getString().startsWith(LANG1.RETURN_SPACE)
									&& !(mapping.getFragment1() instanceof LeafExpression && mapping.getFragment2() instanceof LeafExpression)) {
								exactLeafMappings++;
							}
						}
						return exactLeafMappings > 1;
					}
				}
				return true;
			}
			else {
				// ignore parameters of types sourceClass and targetClass
				List<UMLParameter> oldParameters = new ArrayList<UMLParameter>();
				Set<String> oldParameterNames = new LinkedHashSet<String>();
				for (UMLParameter oldParameter : removedOperation.getParameters()) {
					if (!oldParameter.getKind().equals("return") && !isSourceOrTargetClass(oldParameter.getType(), removedOperation, addedOperation)) {
						oldParameters.add(oldParameter);
						oldParameterNames.add(oldParameter.getName());
					}
				}
				List<UMLParameter> newParameters = new ArrayList<UMLParameter>();
				Set<String> newParameterNames = new LinkedHashSet<String>();
				for (UMLParameter newParameter : addedOperation.getParameters()) {
					if (!newParameter.getKind().equals("return") && !isSourceOrTargetClass(newParameter.getType(), removedOperation, addedOperation)) {
						newParameters.add(newParameter);
						newParameterNames.add(newParameter.getName());
					}
				}
				Set<String> intersection = new LinkedHashSet<String>(oldParameterNames);
				intersection.retainAll(newParameterNames);
				return oldParameters.equals(newParameters) || oldParameters.containsAll(newParameters) || newParameters.containsAll(oldParameters) || intersection.size() > 0 ||
						removedOperation.isStatic() || addedOperation.isStatic();
			}
		}
		return false;
	}

	private boolean refactoringListContainsAnotherMoveRefactoringWithTheSameOperations(UMLOperation removedOperation, UMLOperation addedOperation) {
		String removedClassName = declaringClassName(removedOperation, parentModel);
		String addedClassName = declaringClassName(addedOperation, childModel);
		boolean pullUp = isSubclassOf(removedClassName, addedClassName);
		boolean pushDown = isSubclassOf(addedClassName, removedClassName);
		List<Refactoring> toBeRemoved = new ArrayList<>();
		boolean competingPullUp = false;
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof MoveOperationRefactoring) {
				MoveOperationRefactoring moveRefactoring = (MoveOperationRefactoring)refactoring;
				VariableDeclarationContainer originalOperation = moveRefactoring.getOriginalOperation();
				VariableDeclarationContainer movedOperation = moveRefactoring.getMovedOperation();
				if(originalOperation.equals(removedOperation) && !addedOperation.getClassName().startsWith(removedOperation.getClassName() + ".")) {
					//promote pull-up push-down over move
					if(!pullUp && !pushDown) {
						return true;
					}
					else {
						toBeRemoved.add(refactoring);
						if(refactoring.getRefactoringType().equals(RefactoringType.PULL_UP_OPERATION) ||
								refactoring.getRefactoringType().equals(RefactoringType.PUSH_DOWN_OPERATION)) {
							competingPullUp = true;
						}
					}
				}
				else if(moveRefactoring.getMovedOperation().equals(addedOperation)) {
					//promote move over move+rename
					if(refactoring.getRefactoringType().equals(RefactoringType.MOVE_AND_RENAME_OPERATION) &&
							removedOperation.equalSignature(addedOperation)) {
						toBeRemoved.add(refactoring);
						for(Refactoring r : refactorings) {
							if(r instanceof MethodLevelRefactoring methodRefactoring) {
								if(methodRefactoring.getOperationBefore().equals(originalOperation) &&
										methodRefactoring.getOperationAfter().equals(movedOperation)) {
									toBeRemoved.add(r);
								}
							}
						}
					}
					else if(refactoring.getRefactoringType().equals(RefactoringType.MOVE_OPERATION) &&
							((UMLOperation)originalOperation).equalSignature((UMLOperation)movedOperation) &&
							!removedOperation.equalSignature(addedOperation)) {
						return true;
					}
					else if(refactoring.getRefactoringType().equals(RefactoringType.PULL_UP_OPERATION) ||
							refactoring.getRefactoringType().equals(RefactoringType.PUSH_DOWN_OPERATION)) {
						//a method keeping its name is moved to the superclass of other classes, from which the method is pulled up,
						//i.e., ScintillaEditBase::MoveImeCarets is moved to ScintillaBase, while ScintillaWin::MoveImeCarets is pulled up to ScintillaBase (notepad-plus-plus e85c3541)
						//the same holds for a method of the class, from which the method keeping its name is pulled up,
						//i.e., setNewInstance is not onBindViewHolder, which is pulled up from the same class (BaseRecyclerViewAdapterHelper 1b6c8013)
						boolean sameSourceClass = removedOperation.getClassName().equals(originalOperation.getClassName()) &&
								nonQualifiedName((UMLOperation)originalOperation).equals(nonQualifiedName(addedOperation));
						if(((!pullUp && !pushDown) || sameSourceClass) && !nonQualifiedName(removedOperation).equals(nonQualifiedName(addedOperation))) {
							return true;
						}
					}
				}
			}
			else if(refactoring instanceof RenameOperationRefactoring) {
				RenameOperationRefactoring renameRefactoring = (RenameOperationRefactoring)refactoring;
				VariableDeclarationContainer originalOperation = renameRefactoring.getOriginalOperation();
				VariableDeclarationContainer renamedOperation = renameRefactoring.getRenamedOperation();
				if(renamedOperation.equals(addedOperation)) {
					return true;
				}
			}
		}
		refactorings.removeAll(toBeRemoved);
		removeParameterizedTestsOfMoves(toBeRemoved, List.of());
		if(competingPullUp) {
			return true;
		}
		return false;
	}

	//the name without the class qualifier of a C/C++ definition outside its class body, i.e., MoveImeCarets for ScintillaBase::MoveImeCarets
	private static String nonQualifiedName(UMLOperation operation) {
		String name = operation.getName();
		return name.contains("::") ? name.substring(name.lastIndexOf("::") + 2) : name;
	}

	public MoveOperationRefactoring anotherMoveRefactoringWithTheSameRemovedOperation(UMLOperationBodyMapper mapper) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof MoveOperationRefactoring) {
				MoveOperationRefactoring moveRefactoring = (MoveOperationRefactoring)refactoring;
				if(moveRefactoring.getOriginalOperation().equals(mapper.getOperation1()) &&
						!moveRefactoring.getMovedOperation().equals(mapper.getOperation2())) {
					return moveRefactoring;
				}
			}
		}
		return null;
	}

	public boolean refactoringListContainsAnotherMoveRefactoringWithTheSameAddedOperation(VariableDeclarationContainer addedOperation) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof MoveOperationRefactoring) {
				MoveOperationRefactoring moveRefactoring = (MoveOperationRefactoring)refactoring;
				if(moveRefactoring.getMovedOperation().equals(addedOperation)) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean refactoringListContainsAnotherMoveRefactoringWithTheSameRemovedOperation(UMLOperation removedOperation) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof MoveOperationRefactoring) {
				MoveOperationRefactoring moveRefactoring = (MoveOperationRefactoring)refactoring;
				if(moveRefactoring.getOriginalOperation().equals(removedOperation)) {
					return true;
				}
			}
		}
		return false;
	}

	private boolean attributeMerged(UMLAttribute a1, UMLAttribute a2, Set<Refactoring> refactorings) {
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof MergeAttributeRefactoring) {
				MergeAttributeRefactoring merge = (MergeAttributeRefactoring)refactoring;
				if(merge.getMergedVariables().contains(a1.getVariableDeclaration()) && merge.getNewAttribute().getVariableDeclaration().equals(a2.getVariableDeclaration())) {
					return true;
				}
			}
		}
		return false;
	}

	private Set<Refactoring> movedAttributeRenamed(VariableDeclaration a1, VariableDeclaration a2, Set<Refactoring> refactorings) {
		Set<Refactoring> matchingRefactorings = new HashSet<Refactoring>();
		boolean renameFound = false;
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof RenameAttributeRefactoring) {
				RenameAttributeRefactoring rename = (RenameAttributeRefactoring)refactoring;
				if(a1.equals(rename.getOriginalAttribute().getVariableDeclaration()) || a2.equals(rename.getRenamedAttribute().getVariableDeclaration())) {
					matchingRefactorings.add(rename);
					renameFound = true;
				}
			}
			else if(refactoring instanceof ChangeAttributeTypeRefactoring) {
				ChangeAttributeTypeRefactoring changeType = (ChangeAttributeTypeRefactoring)refactoring;
				if(a1.equals(changeType.getAttributeBefore().getVariableDeclaration()) || a2.equals(changeType.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(changeType);
				}
			}
			else if(refactoring instanceof ChangeAttributeAccessModifierRefactoring) {
				ChangeAttributeAccessModifierRefactoring changeAccessModifer = (ChangeAttributeAccessModifierRefactoring)refactoring;
				if(a1.equals(changeAccessModifer.getAttributeBefore().getVariableDeclaration()) || a2.equals(changeAccessModifer.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(changeAccessModifer);
				}
			}
			else if(refactoring instanceof AddAttributeModifierRefactoring) {
				AddAttributeModifierRefactoring addModifer = (AddAttributeModifierRefactoring)refactoring;
				if(a1.equals(addModifer.getAttributeBefore().getVariableDeclaration()) || a2.equals(addModifer.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(addModifer);
				}
			}
			else if(refactoring instanceof RemoveAttributeModifierRefactoring) {
				RemoveAttributeModifierRefactoring removeModifer = (RemoveAttributeModifierRefactoring)refactoring;
				if(a1.equals(removeModifer.getAttributeBefore().getVariableDeclaration()) || a2.equals(removeModifer.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(removeModifer);
				}
			}
			else if(refactoring instanceof AddAttributeAnnotationRefactoring) {
				AddAttributeAnnotationRefactoring addAnnotation = (AddAttributeAnnotationRefactoring)refactoring;
				if(a1.equals(addAnnotation.getAttributeBefore().getVariableDeclaration()) || a2.equals(addAnnotation.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(addAnnotation);
				}
			}
			else if(refactoring instanceof RemoveAttributeAnnotationRefactoring) {
				RemoveAttributeAnnotationRefactoring removeAnnotation = (RemoveAttributeAnnotationRefactoring)refactoring;
				if(a1.equals(removeAnnotation.getAttributeBefore().getVariableDeclaration()) || a2.equals(removeAnnotation.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(removeAnnotation);
				}
			}
		}
		if(renameFound)
			return matchingRefactorings;
		else
			return Collections.emptySet();
	}

	private Set<Refactoring> attributeRenamed(Set<VariableDeclaration> mergedAttributes, VariableDeclaration a2, Set<Refactoring> refactorings) {
		Set<Refactoring> matchingRefactorings = new HashSet<Refactoring>();
		boolean renameFound = false;
		for(Refactoring refactoring : refactorings) {
			if(refactoring instanceof RenameAttributeRefactoring) {
				RenameAttributeRefactoring rename = (RenameAttributeRefactoring)refactoring;
				if(mergedAttributes.contains(rename.getOriginalAttribute().getVariableDeclaration()) && a2.equals(rename.getRenamedAttribute().getVariableDeclaration())) {
					matchingRefactorings.add(rename);
					renameFound = true;
				}
			}
			else if(refactoring instanceof ChangeAttributeTypeRefactoring) {
				ChangeAttributeTypeRefactoring changeType = (ChangeAttributeTypeRefactoring)refactoring;
				if(mergedAttributes.contains(changeType.getAttributeBefore().getVariableDeclaration()) && a2.equals(changeType.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(changeType);
				}
			}
			else if(refactoring instanceof ChangeAttributeAccessModifierRefactoring) {
				ChangeAttributeAccessModifierRefactoring changeAccessModifer = (ChangeAttributeAccessModifierRefactoring)refactoring;
				if(mergedAttributes.contains(changeAccessModifer.getAttributeBefore().getVariableDeclaration()) && a2.equals(changeAccessModifer.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(changeAccessModifer);
				}
			}
			else if(refactoring instanceof AddAttributeModifierRefactoring) {
				AddAttributeModifierRefactoring addModifer = (AddAttributeModifierRefactoring)refactoring;
				if(mergedAttributes.contains(addModifer.getAttributeBefore().getVariableDeclaration()) && a2.equals(addModifer.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(addModifer);
				}
			}
			else if(refactoring instanceof RemoveAttributeModifierRefactoring) {
				RemoveAttributeModifierRefactoring removeModifer = (RemoveAttributeModifierRefactoring)refactoring;
				if(mergedAttributes.contains(removeModifer.getAttributeBefore().getVariableDeclaration()) && a2.equals(removeModifer.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(removeModifer);
				}
			}
			else if(refactoring instanceof AddAttributeAnnotationRefactoring) {
				AddAttributeAnnotationRefactoring addAnnotation = (AddAttributeAnnotationRefactoring)refactoring;
				if(mergedAttributes.contains(addAnnotation.getAttributeBefore().getVariableDeclaration()) && a2.equals(addAnnotation.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(addAnnotation);
				}
			}
			else if(refactoring instanceof RemoveAttributeAnnotationRefactoring) {
				RemoveAttributeAnnotationRefactoring removeAnnotation = (RemoveAttributeAnnotationRefactoring)refactoring;
				if(mergedAttributes.contains(removeAnnotation.getAttributeBefore().getVariableDeclaration()) && a2.equals(removeAnnotation.getAttributeAfter().getVariableDeclaration())) {
					matchingRefactorings.add(removeAnnotation);
				}
			}
		}
		if(renameFound)
			return matchingRefactorings;
		else
			return Collections.emptySet();
	}

	private void deleteRemovedOperation(UMLOperation operation) {
		UMLClassBaseDiff classDiff = getUMLClassDiff(operation.getClassName());
		if(classDiff != null) {
			classDiff.getRemovedOperations().remove(operation);
			classDiff.getRemovedNestedOperations().remove(operation);
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				for(UMLAnonymousClassDiff anonymousDiff : mapper.getAnonymousClassDiffs()) {
					anonymousDiff.getRemovedNestedOperations().remove(operation);
				}
			}
		}
	}

	private void deleteAddedOperation(UMLOperation operation) {
		UMLClassBaseDiff classDiff = getUMLClassDiff(operation.getClassName());
		if(classDiff != null) {
			classDiff.getAddedOperations().remove(operation);
			classDiff.getAddedNestedOperations().remove(operation);
			for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
				for(UMLAnonymousClassDiff anonymousDiff : mapper.getAnonymousClassDiffs()) {
					anonymousDiff.getAddedNestedOperations().remove(operation);
				}
			}
		}
	}
}
