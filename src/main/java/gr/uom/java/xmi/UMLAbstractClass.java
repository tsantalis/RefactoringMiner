package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLClassMatcher.MatchResult;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.diff.RenamePattern;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.diff.UMLAnnotationListDiff;

public abstract class UMLAbstractClass implements UMLTypeDeclaration, CommentProvider {
	protected LocationInfo locationInfo;
	protected String packageName;
	protected String name;
	private String sourceFolder;
	//the qualified name is declared in several source folders of the same version, i.e., build variants in src/debug and src/release
	private boolean declaredInSeveralSourceFolders;
	protected List<UMLOperation> operations;
	protected List<UMLAttribute> attributes;
	protected List<UMLComment> comments;
	protected Optional<ModuleContainer> container;
	private List<UMLAnonymousClass> anonymousClassList;
	private Map<List<String>, Integer> operationIdentifierSignatureMap;
	private volatile Map<String, VariableDeclaration> fieldDeclarationMap;
	private List<UMLInitializer> initializers;
	private UMLType superclass;
    private List<UMLType> implementedInterfaces;
    private List<UMLType> permittedTypes;
    private List<UMLImport> importedTypes;
    private List<UMLAnnotation> annotations;
    private List<UMLModifier> modifiers;
    private List<UMLEnumConstant> enumConstants;
    private List<UMLClass> companionObjects;
    protected final Constants LANG;
    public static final List<String> reactFunctionComponentNames = List.of("FC", "React.FC", "FunctionComponent", "React.FunctionComponent");

	public UMLAbstractClass(String packageName, String name, LocationInfo locationInfo, List<UMLImport> importedTypes, boolean topLevel) {
		this.packageName = packageName;
		this.name = name;
		this.locationInfo = locationInfo;
		this.importedTypes = importedTypes;
        this.operations = new ArrayList<UMLOperation>();
        this.attributes = new ArrayList<UMLAttribute>();
        this.comments = new ArrayList<UMLComment>();
        this.container = Optional.empty();
        this.anonymousClassList = new ArrayList<UMLAnonymousClass>();
        this.initializers = new ArrayList<UMLInitializer>();
        this.operationIdentifierSignatureMap = new LinkedHashMap<>();
        this.superclass = null;
        this.implementedInterfaces = new ArrayList<UMLType>();
        this.permittedTypes = new ArrayList<UMLType>();
        this.annotations = new ArrayList<UMLAnnotation>();
        this.modifiers = new ArrayList<UMLModifier>();
        this.enumConstants = new ArrayList<UMLEnumConstant>();
        this.companionObjects = new ArrayList<UMLClass>();
        this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
        String sourceFile = locationInfo.getFilePath();
        this.sourceFolder = "";
        if(packageName.equals("")) {
        	int index = sourceFile.indexOf(name);
        	if(index != -1) {
    			this.sourceFolder = sourceFile.substring(0, index);
    		}
        }
        else {
        	if(topLevel) {
        		this.sourceFolder = LANG.equals(Constants.JAVA) ? javaSourceFolder(sourceFile, packageName) : sourceFolder(sourceFile, packageName.replace('.', '/'));
        	}
        	else {
        		String realPackageName = packageName.contains(".") ? packageName.substring(0, packageName.lastIndexOf('.')) : packageName;
        		this.sourceFolder = LANG.equals(Constants.JAVA) && packageName.contains(".") ? javaSourceFolder(sourceFile, realPackageName) :
        			sourceFolder(sourceFile, packageName.contains(".") ? realPackageName.replace('.', '/') : packageName);
        	}
        }
        //the classes of the languages without declared packages, whose package names are not folders, i.e., ns.Foo of module foo in src/a/foo.hpp,
        //are in the folder of their locations, like their members (#1251)
        if(this.sourceFolder.isEmpty() && !LANG.equals(Constants.JAVA) && !LANG.equals(Constants.KOTLIN)) {
        	this.sourceFolder = locationInfo.getSourceFolder();
        }
	}

	private static String sourceFolder(String filePath, String packagePath) {
		int index = filePath.indexOf(packagePath);
		return index != -1 ? filePath.substring(0, index) : "";
	}

	//the folder of the file path before the folders of the package, or else before the longest leading part of them, when the folders of the file
	//do not match its package, i.e., src/java/ for src/java/org/apache/commons/lang3/time/DateUtils.java in package org.apache.commons.lang.time,
	//moved to the folder of its new package before its package declaration is changed (commons-lang debc02c6, #1270)
	public static String javaSourceFolder(String filePath, String packageName) {
		String packagePath = packageName.replace('.', '/');
		int index = filePath.indexOf(packagePath);
		if(index != -1) {
			return filePath.substring(0, index);
		}
		String[] packageFolders = packageName.split("\\.");
		for(int length = packageFolders.length - 1; length > 0; length--) {
			String leadingFolders = String.join("/", java.util.Arrays.copyOf(packageFolders, length)) + "/";
			if(filePath.startsWith(leadingFolders)) {
				return "";
			}
			int folderIndex = filePath.indexOf("/" + leadingFolders);
			if(folderIndex != -1) {
				return filePath.substring(0, folderIndex + 1);
			}
		}
		return "";
	}

	public Constants getLANG() {
		return LANG;
	}

	public void addCompanion(UMLClass companion) {
		this.companionObjects.add(companion);
	}

	public List<UMLClass> getCompanionObjects() {
		return companionObjects;
	}

	public boolean isEmpty() {
		return operations.size() == 0 && attributes.size() == 0 && initializers.size() == 0 && enumConstants.size() == 0;
	}

	public List<UMLOperation> getOperationsWithOverrideAnnotation() {
		List<UMLOperation> operations = new ArrayList<>();
		for(UMLOperation operation : this.operations) {
			if(operation.hasOverrideAnnotation() && !operation.isConstructor() && !operation.overridesObject()) {
				operations.add(operation);
			}
		}
		return operations;
	}
	
	public List<UMLOperation> getOperationsWithoutOverrideAnnotation() {
		List<UMLOperation> operations = new ArrayList<>();
		for(UMLOperation operation : this.operations) {
			if(!operation.hasOverrideAnnotation() && !operation.isConstructor() && !operation.overridesObject()) {
				operations.add(operation);
			}
		}
		return operations;
	}
	
	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	public String getPackageName() {
		return this.packageName;
	}

	public String getSourceFolder() {
		return sourceFolder;
	}

	public void setDeclaredInSeveralSourceFolders(boolean declaredInSeveralSourceFolders) {
		this.declaredInSeveralSourceFolders = declaredInSeveralSourceFolders;
	}

	public void addOperation(UMLOperation operation) {
		this.operations.add(operation);
		if(importsType("junit.framework.TestCase")) {
			operation.setImportsTestCase(true);
		}
		List<String> signature = operation.getSignatureIdentifiers();
		if(operationIdentifierSignatureMap.containsKey(signature)) {
			operationIdentifierSignatureMap.put(signature, operationIdentifierSignatureMap.get(signature) + 1);
		}
		else {
			operationIdentifierSignatureMap.put(signature, 1);
		}
	}

	void removeOperation(UMLOperation operation) {
		for(int i = 0; i < operations.size(); i++) {
			if(operations.get(i) == operation) {
				operations.remove(i);
				List<String> signature = operation.getSignatureIdentifiers();
				Integer instances = operationIdentifierSignatureMap.get(signature);
				if(instances != null && instances > 1) {
					operationIdentifierSignatureMap.put(signature, instances - 1);
				}
				else {
					operationIdentifierSignatureMap.remove(signature);
				}
				return;
			}
		}
	}

	public void setContainer(ModuleContainer container) {
		this.container = Optional.of(container);
	}

	public void addAttribute(UMLAttribute attribute) {
		this.attributes.add(attribute);
	}

	public List<UMLOperation> getOperations() {
		return operations;
	}

	public List<UMLAttribute> getAttributes() {
		return attributes;
	}

	public List<UMLComment> getComments() {
		return comments;
	}

	//a module without code: no container, or a Python module container (always created) without statements
	private static boolean withoutStatements(Optional<ModuleContainer> container) {
		return container.isEmpty() || (container.get().getStatementList().isEmpty() && PathFileUtils.isPythonFile(container.get().getLocationInfo().getFilePath()));
	}

	public Optional<ModuleContainer> getContainer() {
		return container;
	}

	public void addInitializer(UMLInitializer initializer) {
		this.initializers.add(initializer);
	}

	public List<UMLInitializer> getInitializers() {
		return initializers;
	}

    public UMLType getSuperclass() {
		return superclass;
	}

	public void setSuperclass(UMLType superclass) {
		this.superclass = superclass;
	}

	public void addImplementedInterface(UMLType implementedInterface) {
		this.implementedInterfaces.add(implementedInterface);
	}

	public List<UMLType> getImplementedInterfaces() {
		return implementedInterfaces;
	}

	public void addPermittedType(UMLType type) {
		this.permittedTypes.add(type);
	}

	public List<UMLType> getPermittedTypes() {
		return permittedTypes;
	}

	public List<UMLImport> getImportedTypes() {
		return importedTypes;
	}

    public List<UMLAnnotation> getAnnotations() {
		return annotations;
	}

    public void addAnnotation(UMLAnnotation annotation) {
    	annotations.add(annotation);
    }

    //a part of a C# partial type, i.e., partial class Cart, whose other parts are classes with the same name in other files,
    //or a Rust type, whose impl blocks in other files are parts of it (decision D1 of the Rust model spike)
    public boolean isPartial() {
        if(!(this instanceof UMLClass umlClass && umlClass.isModule()) && PathFileUtils.isRustFile(getSourceFile())) {
            return true;
        }
        for(UMLModifier modifier : getModifiers()) {
            if(modifier.getKeyword().equals("partial")) {
                return true;
            }
        }
        return false;
    }

    public List<UMLModifier> getModifiers() {
		return modifiers;
	}

    public void addModifier(UMLModifier modifier) {
    	modifiers.add(modifier);
    }

	public boolean hasDeprecatedAnnotation() {
		for(UMLAnnotation annotation : annotations) {
			if(annotation.getTypeName().equals("Deprecated")) {
				return true;
			}
		}
		return false;
	}

	public void addEnumConstant(UMLEnumConstant enumConstant) {
    	enumConstants.add(enumConstant);
    }

    public List<UMLEnumConstant> getEnumConstants() {
		return enumConstants;
	}

	public UMLEnumConstant containsEnumConstant(UMLEnumConstant otherEnumConstant) {
    	ListIterator<UMLEnumConstant> enumConstantIt = enumConstants.listIterator();
    	while(enumConstantIt.hasNext()) {
    		UMLEnumConstant enumConstant = enumConstantIt.next();
    		if(enumConstant.equals(otherEnumConstant)) {
    			return enumConstant;
    		}
    	}
    	return null;
    }

	public UMLEnumConstant containsEnumConstantWithSameName(UMLAttribute attribute) {
    	ListIterator<UMLEnumConstant> enumConstantIt = enumConstants.listIterator();
    	while(enumConstantIt.hasNext()) {
    		UMLEnumConstant enumConstant = enumConstantIt.next();
    		if(enumConstant.getName().equals(attribute.getName())) {
    			return enumConstant;
    		}
    	}
    	return null;
    }

	public boolean implementsInterface(Set<UMLType> interfaces) {
		for(UMLType type : interfaces) {
			if(implementedInterfaces.contains(type))
				return true;
		}
		return false;
	}

	public boolean extendsSuperclass(Set<UMLType> types) {
		for(UMLType type : types) {
			if(superclass != null && superclass.equals(type))
				return true;
		}
		return false;
	}

	public boolean isSubTypeOf(UMLClass umlClass) {
		if(superclass != null) {
			if(umlClass.getName().endsWith("." + superclass.getClassType()) ||
					umlClass.getName().equals(superclass.getClassType())) {
				return true;
			}
		}
		for(UMLType implementedInterface : implementedInterfaces) {
			if(umlClass.getName().endsWith("." + implementedInterface.getClassType()) ||
					umlClass.getName().equals(implementedInterface.getClassType())) {
				return true;
			}
		}
		return false;
	}

	//an explicit import of the qualified name, or an on-demand import of its package, i.e., import org.junit.jupiter.api.*
	public boolean imports(String qualifiedName) {
		String packageName = qualifiedName.contains(".") ? qualifiedName.substring(0, qualifiedName.lastIndexOf(".")) : "";
		for(UMLImport imported : getImportedTypes()) {
			if(!imported.isStatic() && (imported.isOnDemand() ? imported.getName().equals(packageName) : imported.getName().equals(qualifiedName))) {
				return true;
			}
		}
		return false;
	}

	public boolean importsType(String targetClass) {
		if(targetClass.contains(".__module__")) {
			targetClass = targetClass.replace(".__module__", "");
		}
		if(targetClass.startsWith(getPackageName()))
			return true;
		for(UMLImport imported : getImportedTypes()) {
			//importedType.startsWith(targetClass) -> special handling for import static
			//importedType.equals(targetClassPackage) -> special handling for import with asterisk (*) wildcard
			String importedType = imported.getName();
			if(importedType.equals(targetClass) || importedType.startsWith(targetClass) ||
					importedType.endsWith("." + targetClass) || importedType.contains("." + targetClass) ||
					// handle JavaScript and TypeScript imports prefixed with ./ or ../
					importedType.contains("/" + targetClass)) {
				return true;
			}
			if(targetClass.contains(".")) {
				String targetClassPackage = targetClass.substring(0, targetClass.lastIndexOf("."));
				if(importedType.equals(targetClassPackage)) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean explicitStaticImportOrCall(String targetClass) {
		boolean searchForStaticCall = false;
		for(UMLImport imported : getImportedTypes()) {
			if(imported.isStatic() && imported.getName().startsWith(targetClass)) {
				return true;
			}
			if(imported.getName().equals(targetClass)) {
				searchForStaticCall = true;
			}
		}
		if(searchForStaticCall) {
			for(UMLOperation operation : operations) {
				for(AbstractCall call : operation.getAllOperationInvocations()) {
					if(call.getExpression() != null && targetClass.endsWith("." + call.getExpression())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	public Map<String, VariableDeclaration> getFieldDeclarationMap() {
		Map<String, VariableDeclaration> fieldDeclarationMap = this.fieldDeclarationMap;
		if(fieldDeclarationMap == null) {
			fieldDeclarationMap = new LinkedHashMap<String, VariableDeclaration>();
			for(UMLAttribute attribute : attributes) {
				fieldDeclarationMap.put(attribute.getName(), attribute.getVariableDeclaration());
			}
			this.fieldDeclarationMap = fieldDeclarationMap;
		}
		return fieldDeclarationMap;
	}

	//returns true if the "innerClass" parameter is inner class of this
	public boolean isInnerClass(UMLAbstractClass innerClass) {
		if(this.getName().equals(innerClass.packageName))
			return true;
		return false;
	}

	public UMLOperation operationWithTheSameSignature(UMLOperation operation) {
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.equalSignature(operation))
				return originalOperation;
		}
		return null;
	}

	public boolean containsOperationWithTheSameSignature(UMLOperation operation) {
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.equalSignature(operation))
				return true;
		}
		return false;
	}

	public boolean containsOperationWithTheSameSignatureRelaxedReturnType(UMLOperation operation) {
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.equalSignatureRelaxedReturnType(operation))
				return true;
		}
		return false;
	}

	public boolean containsOperationWithTheSameSignatureIgnoringTypeParameters(UMLOperation operation) {
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.equalsIgnoringTypeParameters(operation))
				return true;
		}
		return false;
	}

	public UMLOperation operationWithTheSameSignatureIgnoringChangedTypes(UMLOperation operation) {
		List<UMLOperation> matchingOperations = new ArrayList<UMLOperation>();
		for(UMLOperation originalOperation : operations) {
			boolean matchesOperation = isInterface() || originalOperation.isNative() ?
				originalOperation.equalSignatureIgnoringChangedTypes(operation) :
				originalOperation.equalSignatureWithIdenticalNameIgnoringChangedTypes(operation);
			if(matchesOperation) {
				boolean originalOperationEmptyBody = originalOperation.getBody() == null || originalOperation.hasEmptyBody();
				boolean operationEmptyBody = operation.getBody() == null || operation.hasEmptyBody();
				if(originalOperationEmptyBody == operationEmptyBody)
					matchingOperations.add(originalOperation);
			}
		}
		if(matchingOperations.size() == 1) {
			return matchingOperations.get(0);
		}
		else if(matchingOperations.size() > 1) {
			int minDistance = StringDistance.editDistance(matchingOperations.get(0).toString(), operation.toString());
			UMLOperation matchingOperation = matchingOperations.get(0);
			for(int i=1; i<matchingOperations.size(); i++) {
				int distance = StringDistance.editDistance(matchingOperations.get(i).toString(), operation.toString());
				if(distance < minDistance) {
					minDistance = distance;
					matchingOperation = matchingOperations.get(i);
				}
			}
			return matchingOperation;
		}
		return null;
	}

	public boolean containsOperationWithTheSameSignatureIgnoringChangedTypes(UMLOperation operation) {
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.equalSignatureIgnoringChangedTypes(operation)) {
				if(!originalOperation.isConstructor() && !originalOperation.equalSignature(operation)) {
					List<String> signature = originalOperation.getSignatureIdentifiers();
					Integer instances = operationIdentifierSignatureMap.get(signature);
					if(instances != null && instances > 1) {
						return false;
					}
				}
				boolean originalOperationEmptyBody = originalOperation.getBody() == null || originalOperation.hasEmptyBody();
				boolean operationEmptyBody = operation.getBody() == null || operation.hasEmptyBody();
				if(originalOperationEmptyBody == operationEmptyBody)
					return true;
			}
		}
		return false;
	}

	public boolean containsOperationWithIdenticalComments(UMLOperation operation) {
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.identicalComments(operation))
				return true;
		}
		return false;
	}

	public boolean containsOperationWithTheSameName(UMLOperation operation) {
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.getName().equals(operation.getName()))
				return true;
		}
		return false;
	}

	public List<UMLOperation> operationsWithTheSameName(UMLOperation operation) {
		List<UMLOperation> list = new ArrayList<>();
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.getName().equals(operation.getName()))
				list.add(originalOperation);
		}
		return list;
	}

	public List<UMLOperation> operationsWithTheSameQualifiedSignature(UMLOperation operation) {
		List<UMLOperation> list = new ArrayList<>();
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.equalsQualified(operation))
				list.add(originalOperation);
		}
		return list;
	}

	public boolean containsOperationWithName(String name) {
		for(UMLOperation originalOperation : operations) {
			if(originalOperation.getName().equals(name))
				return true;
		}
		return false;
	}

	public boolean containsOperationWithTheSameRenamePattern(UMLOperation operation, RenamePattern pattern) {
		if(pattern == null)
			return false;
		for(UMLOperation originalOperation : operations) {
			String originalOperationName = originalOperation.getName();
			if(renamedWithFileNamePattern(originalOperationName, operation.getName(), pattern)) {
				return true;
			}
			if(originalOperationName.contains(pattern.getBefore()) && !pattern.getBefore().isEmpty()) {
				String originalOperationNameAfterReplacement = originalOperationName.replace(pattern.getBefore(), pattern.getAfter());
				if(originalOperationNameAfterReplacement.equals(operation.getName()))
					return true;
			}
			else if(operation.getName().contains(pattern.getAfter()) && pattern.getBefore().isEmpty()) {
				String operationNameAfterReplacement = operation.getName().replace(pattern.getAfter(), "");
				if(operationNameAfterReplacement.equals(originalOperation.getName())) {
					return true;
				}
			}
		}
		return false;
	}

	public UMLOperation operationWithTheSameRenamePattern(UMLOperation operation, RenamePattern pattern) {
		if(pattern == null)
			return null;
		for(UMLOperation originalOperation : operations) {
			String originalOperationName = originalOperation.getName();
			if(originalOperationName.contains(pattern.getBefore()) && !pattern.getBefore().isEmpty()) {
				String originalOperationNameAfterReplacement = originalOperationName.replace(pattern.getBefore(), pattern.getAfter());
				if(originalOperationNameAfterReplacement.equals(operation.getName()))
					return originalOperation;
			}
			else if(operation.getName().contains(pattern.getAfter()) && pattern.getBefore().isEmpty()) {
				String operationNameAfterReplacement = operation.getName().replace(pattern.getAfter(), "");
				if(operationNameAfterReplacement.equals(originalOperation.getName())) {
					return originalOperation;
				}
			}
		}
		return null;
	}

	public boolean containsOperationWithIdenticalBody(UMLOperation operation) {
		if(operation.getBody() != null) {
			for(UMLOperation originalOperation : operations) {
				if(originalOperation.getBody() != null && originalOperation.getBodyHashCode() == operation.getBodyHashCode())
					return true;
			}
		}
		return false;
	}

	public UMLOperation operationWithIdenticalBody(UMLOperation operation) {
		if(operation.getBody() != null) {
			for(UMLOperation originalOperation : operations) {
				if(originalOperation.getBody() != null && originalOperation.getBodyHashCode() == operation.getBodyHashCode())
					return originalOperation;
			}
		}
		return null;
	}

	public boolean containsOperationWithIdenticalBodyAndActualSignature(UMLOperation operation) {
		if(operation.getBody() != null) {
			for(UMLOperation originalOperation : operations) {
				if(operation.getActualSignature().equals(originalOperation.getActualSignature()) && originalOperation.getBody() != null && (originalOperation.getBodyHashCode() == operation.getBodyHashCode() ||
						originalOperation.stringRepresentation().equals(operation.stringRepresentation())))
					return true;
			}
		}
		return false;
	}

	//each operation has its own counterpart, which can differ only in its name
	public boolean hasIdenticalOperationsIgnoringNames(UMLAbstractClass umlClass) {
		if(operations.isEmpty() || operations.size() != umlClass.operations.size()) {
			return false;
		}
		List<UMLOperation> otherOperations = new ArrayList<UMLOperation>(umlClass.operations);
		for(UMLOperation operation : operations) {
			boolean found = false;
			for(UMLOperation otherOperation : otherOperations) {
				if(identicalNonEmptyBodies(operation, otherOperation) && operation.equalSignatureIgnoringOperationName(otherOperation)) {
					otherOperations.remove(otherOperation);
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

	public boolean hasCommonOperationBody(UMLAbstractClass umlClass) {
		for(UMLOperation operation : operations) {
			for(UMLOperation otherOperation : umlClass.operations) {
				if(identicalNonEmptyBodies(operation, otherOperation)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean identicalNonEmptyBodies(UMLOperation operation1, UMLOperation operation2) {
		return operation1.getBody() != null && operation2.getBody() != null && !operation1.hasEmptyBody() && !operation2.hasEmptyBody() &&
				operation1.stringRepresentation().equals(operation2.stringRepresentation());
	}

	private boolean containsSingleStatementWithRenamedCall(UMLAbstractClass umlClass, UMLOperation operation2) {
		if(operation2.stringRepresentation().size() == 3) {
			for(UMLOperation operation1 : operations) {
				if(operation1.stringRepresentation().size() == 3) {
					List<AbstractCodeFragment> leaves2 = new ArrayList<>();
					List<AbstractCodeFragment> leaves1 = new ArrayList<>();
					if(operation2.getBody() != null) {
						leaves2 = operation2.getBody().getCompositeStatement().getLeaves();
					}
					else if(operation2.getDefaultExpression() != null) {
						if(operation2.getDefaultExpression().getLambdas().size() > 0 && operation2.getDefaultExpression().getLambdas().get(0).getBody() != null) {
							leaves2 = operation2.getDefaultExpression().getLambdas().get(0).getBody().getCompositeStatement().getLeaves();
						}
					}
					if(operation1.getBody() != null) {
						leaves1 = operation1.getBody().getCompositeStatement().getLeaves();
					}
					else if(operation1.getDefaultExpression() != null) {
						if(operation1.getDefaultExpression().getLambdas().size() > 0 && operation1.getDefaultExpression().getLambdas().get(0).getBody() != null) {
							leaves1 = operation1.getDefaultExpression().getLambdas().get(0).getBody().getCompositeStatement().getLeaves();
						}
					}
					if(leaves2.size() == 1 && leaves1.size() == 1) {
						AbstractCodeFragment leaf2 = leaves2.get(0);
						AbstractCodeFragment leaf1 = leaves1.get(0);
						AbstractCall invocation1 = leaf1.invocationCoveringEntireFragment();
						AbstractCall invocation2 = leaf2.invocationCoveringEntireFragment();
						if(invocation1 != null && invocation2 != null &&
								invocation1.equalArguments(invocation2) &&
								invocation1.identicalExpression(invocation2) &&
								this.containsOperationWithName(invocation1.getName()) &&
								umlClass.containsOperationWithName(invocation2.getName())) {
							return true;
						}
					}
				}
			}
		}
		return false;
	}

	public UMLAttribute attributeWithTheSameNameIgnoringChangedType(UMLAttribute attribute) {
		List<UMLAttribute> attributesWithTheSameName = new ArrayList<UMLAttribute>();
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.equalsIgnoringChangedType(attribute))
				attributesWithTheSameName.add(originalAttribute);
		}
		if(attributesWithTheSameName.size() > 0)
			return attributeWithIdenticalInitializer(attributesWithTheSameName, attribute);
		List<UMLAttribute> enumConstantsWithTheSameName = new ArrayList<UMLAttribute>();
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.equalsIgnoringChangedType(attribute))
				enumConstantsWithTheSameName.add(originalAttribute);
		}
		if(enumConstantsWithTheSameName.size() > 0)
			return PreprocessorBranch.closestVariants(enumConstantsWithTheSameName, attribute.getEnclosingPreprocessorBranch(), UMLAttribute::getEnclosingPreprocessorBranch).get(0);
		return null;
	}

	public UMLAttribute attributeWithTheSameSignature(UMLAttribute attribute) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.equalsIgnoringChangedVisibility(attribute))
				return originalAttribute;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.equalsIgnoringChangedVisibility(attribute))
				return originalAttribute;
		}
		return null;
	}

	public boolean containsIdenticalAttributeIncludingAnnotation(UMLAttribute attribute) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.identicalIncludingAnnotation(attribute))
				return true;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.identicalIncludingAnnotation(attribute))
				return true;
		}
		return false;
	}

	public boolean containsAttributeWithTheSameNameIgnoringCase(UMLAttribute attribute) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.equalsIgnoringNameCase(attribute))
				return true;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.equalsIgnoringNameCase(attribute))
				return true;
		}
		return false;
	}

	public boolean containsAttributeWithTheSameNameIgnoringChangedType(UMLAttribute attribute) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.equalsIgnoringChangedType(attribute))
				return true;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.equalsIgnoringChangedType(attribute))
				return true;
		}
		return false;
	}

	public boolean containsAttributeWithTheSameNameAndInitializer(UMLAttribute attribute) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.equalsIgnoringChangedTypeWithIdenticalInitializer(attribute))
				return true;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.equalsIgnoringChangedTypeWithIdenticalInitializer(attribute))
				return true;
		}
		return false;
	}

	public boolean containsRenamedAttributeWithIdenticalTypeAndInitializer(UMLAttribute attribute) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.renamedWithIdenticalTypeAndInitializer(attribute))
				return true;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.renamedWithIdenticalTypeAndInitializer(attribute))
				return true;
		}
		return false;
	}

	public boolean containsRenamedAttributeWithIdenticalType(UMLAttribute attribute) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.renamedWithIdenticalType(attribute))
				return true;
		}
		return false;
	}

	public boolean containsAttributeWithTheSameName(UMLAttribute attribute) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.getName().equals(attribute.getName()))
				return true;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.getName().equals(attribute.getName()))
				return true;
		}
		return false;
	}

	//the rename pattern of a module file name written in kebab case applies to its member names in any case, i.e., is-columnstore.ts renamed to has-columnstore-projection.ts
	//renames TOGGLE_IS_COLUMNSTORE to TOGGLE_HAS_COLUMNSTORE_PROJECTION and toggleIsColumnstore to toggleHasColumnstoreProjection (compass 5f1e7cdb)
	private static boolean renamedWithFileNamePattern(String name1, String name2, RenamePattern pattern) {
		if(!pattern.getBefore().contains("-") && !pattern.getAfter().contains("-")) {
			return false;
		}
		String before = withoutCaseAndSeparators(pattern.getBefore());
		String after = withoutCaseAndSeparators(pattern.getAfter());
		String normalizedName1 = withoutCaseAndSeparators(name1);
		//a member named after the file itself does not follow the rename of the file, i.e., the component WorkspaceContent of workspace-content.tsx is not Collections of collections.tsx
		return !before.isEmpty() && normalizedName1.length() > before.length() && normalizedName1.contains(before) && normalizedName1.replace(before, after).equals(withoutCaseAndSeparators(name2));
	}

	private static String withoutCaseAndSeparators(String name) {
		return name.replace("-", "").replace("_", "").toLowerCase();
	}

	public boolean containsAttributeWithTheSameRenamePattern(UMLAttribute attribute, RenamePattern pattern) {
		if(pattern == null)
			return false;
		for(UMLAttribute originalAttribute : attributes) {
			String originalAttributeName = originalAttribute.getName();
			if(renamedWithFileNamePattern(originalAttributeName, attribute.getName(), pattern)) {
				return true;
			}
			if(originalAttributeName.contains(pattern.getBefore()) && !pattern.getBefore().isEmpty()) {
				String originalAttributeNameAfterReplacement = originalAttributeName.replace(pattern.getBefore(), pattern.getAfter());
				if(originalAttributeNameAfterReplacement.equals(attribute.getName()))
					return true;
			}
			else if(attribute.getName().contains(pattern.getAfter()) && pattern.getBefore().isEmpty()) {
				String attributeNameAfterReplacement = attribute.getName().replace(pattern.getAfter(), "");
				if(attributeNameAfterReplacement.equals(originalAttribute.getName())) {
					return true;
				}
			}
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			String originalAttributeName = originalAttribute.getName();
			if(renamedWithFileNamePattern(originalAttributeName, attribute.getName(), pattern)) {
				return true;
			}
			if(originalAttributeName.contains(pattern.getBefore()) && !pattern.getBefore().isEmpty()) {
				String originalAttributeNameAfterReplacement = originalAttributeName.replace(pattern.getBefore(), pattern.getAfter());
				if(originalAttributeNameAfterReplacement.equals(attribute.getName()))
					return true;
			}
			else if(attribute.getName().contains(pattern.getAfter()) && pattern.getBefore().isEmpty()) {
				String attributeNameAfterReplacement = attribute.getName().replace(pattern.getAfter(), "");
				if(attributeNameAfterReplacement.equals(originalAttribute.getName())) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean containsAttributeWithName(String attributeName) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.getName().equals(attributeName))
				return true;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.getName().equals(attributeName))
				return true;
		}
		return false;
	}

	public UMLAttribute attributeWithName(String attributeName) {
		for(UMLAttribute originalAttribute : attributes) {
			if(originalAttribute.getName().equals(attributeName))
				return originalAttribute;
		}
		for(UMLAttribute originalAttribute : enumConstants) {
			if(originalAttribute.getName().equals(attributeName))
				return originalAttribute;
		}
		return null;
	}

	//a constructor named after its class (Java, Kotlin, C++, with the destructors), compared through the names of the classes, while the constructors of the other languages
	//have the same name in every class (constructor in TypeScript and JavaScript, __init__ in Python) and are compared as the other operations,
	//i.e., constructor(c, roundNumber) of class Block in block.js and in block.ts (algorand 65ef211b)
	private static boolean constructorNamedAfterClass(UMLOperation operation) {
		return operation.isConstructor() && !operation.getName().equals("constructor") && !operation.getName().equals("__init__");
	}

	public MatchResult hasAttributesAndOperationsWithCommonNames(UMLAbstractClass umlClass) {
		List<UMLOperation> commonOperations = new ArrayList<UMLOperation>();
		List<UMLOperation> identicalOperations = new ArrayList<UMLOperation>();
		int totalOperations = 0;
		for(UMLOperation operation : operations) {
			if(!constructorNamedAfterClass(operation) && !operation.overridesObject()) {
				totalOperations++;
	    		if(umlClass.containsOperationWithTheSameName(operation)) {
	    			commonOperations.add(operation);
	    		}
	    		if(umlClass.containsOperationWithIdenticalBodyAndActualSignature(operation) || umlClass.containsSingleStatementWithRenamedCall(this, operation)) {
					identicalOperations.add(operation);
				}
			}
		}
		for(UMLOperation operation : umlClass.operations) {
			if(!constructorNamedAfterClass(operation) && !operation.overridesObject()) {
				totalOperations++;
	    		if(this.containsOperationWithTheSameName(operation)) {
	    			commonOperations.add(operation);
	    		}
	    		if(this.containsOperationWithIdenticalBodyAndActualSignature(operation) || this.containsSingleStatementWithRenamedCall(umlClass, operation)) {
					identicalOperations.add(operation);
				}
			}
		}
		List<UMLAttribute> commonAttributes = new ArrayList<UMLAttribute>();
		int totalAttributes = 0;
		int identicalInitializerAttributes = 0;
		for(UMLAttribute attribute : attributes) {
			totalAttributes++;
			if(umlClass.containsAttributeWithTheSameName(attribute)) {
				commonAttributes.add(attribute);
			}
			if(umlClass.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : umlClass.attributes) {
			totalAttributes++;
			if(this.containsAttributeWithTheSameName(attribute)) {
				commonAttributes.add(attribute);
			}
			if(this.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : enumConstants) {
			totalAttributes++;
			if(umlClass.containsAttributeWithTheSameName(attribute)) {
				commonAttributes.add(attribute);
			}
			if(umlClass.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : umlClass.enumConstants) {
			totalAttributes++;
			if(this.containsAttributeWithTheSameName(attribute)) {
				commonAttributes.add(attribute);
			}
			if(this.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		int matchedCompanions = 0;
		int totalCompanions = Math.max(this.getCompanionObjects().size(), umlClass.getCompanionObjects().size());
		if(this.getCompanionObjects().size() == umlClass.getCompanionObjects().size()) {
			for(int i=0; i<this.getCompanionObjects().size(); i++) {
				UMLClass companion1 = this.getCompanionObjects().get(i);
				UMLClass companion2 = umlClass.getCompanionObjects().get(i);
				MatchResult match = companion1.hasCommonAttributesAndOperations(companion2);
				if(match.isMatch()) {
					matchedCompanions++;
				}
			}
		}
		if(this.isTestClass() && umlClass.isTestClass()) {
			if(commonOperations.size() > Math.floor(totalOperations/2.0) || commonOperations.containsAll(this.operations)) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
			else {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
			}
		}
		if(this.isSingleAbstractMethodInterface() && umlClass.isSingleAbstractMethodInterface()) {
			if(commonOperations.size() == totalOperations) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
			else {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
			}
		}
		if((commonOperations.size() >= Math.floor(totalOperations/2.0) && (commonAttributes.size() > 2 || totalAttributes == 0)) ||
				(commonAttributes.size() >= Math.floor(totalAttributes/2.0) && (commonOperations.size() > 2 || totalOperations == 0)) ||
				(commonOperations.size() == totalOperations && commonOperations.size() > 2 && this.attributes.size() == umlClass.attributes.size()) ||
				(commonOperations.size() == totalOperations && commonOperations.size() > 2 && totalAttributes == 1)) {
			return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
		}
		else {
			return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
		}
	}

	public MatchResult hasCommonAttributesAndOperations(UMLAbstractClass umlClass) {
		String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(this.name, umlClass.name);
		String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(this.name, umlClass.name);
		String[] tokens1 = LeafType.splitCamelCase(this.name);
		String[] tokens2 = LeafType.splitCamelCase(umlClass.name);
		int commonTokens = 0;
		for(String token1 : tokens1) {
			for(String token2 : tokens2) {
				if(token1.equals(token2)) {
					commonTokens++;
				}
			}
		}
		RenamePattern pattern = null;
		if(!commonPrefix.isEmpty() || !commonSuffix.isEmpty()) {
			int beginIndexS1 = this.name.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS1 = this.name.lastIndexOf(commonSuffix);
			String diff1 = beginIndexS1 > endIndexS1 ? "" :	this.name.substring(beginIndexS1, endIndexS1);
			int beginIndexS2 = umlClass.name.indexOf(commonPrefix) + commonPrefix.length();
			int endIndexS2 = umlClass.name.lastIndexOf(commonSuffix);
			String diff2 = beginIndexS2 > endIndexS2 ? "" :	umlClass.name.substring(beginIndexS2, endIndexS2);
			pattern = new RenamePattern(diff1, diff2);
		}
		RenamePattern fileNamePattern = moduleFileNamePattern(umlClass);
		List<UMLOperation> commonOperations = new ArrayList<UMLOperation>();
		List<UMLOperation> commonConstructors = new ArrayList<UMLOperation>();
		List<UMLOperation> identicalOperations = new ArrayList<UMLOperation>();
		int totalOperations = 0;
		int totalDefaultOperations = 0;
		int totalAbstractOperations = 0;
		for(UMLOperation operation : operations) {
			if(!constructorNamedAfterClass(operation) && !operation.overridesObject()) {
				totalOperations++;
				if(operation.isAbstract()) {
					totalAbstractOperations++;
				}
				if(operation.isDefault()) {
					totalDefaultOperations++;
				}
				if(umlClass.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation) ||
						(umlClass.containsOperationWithIdenticalComments(operation) && !operation.hasTestAnnotation()) ||
						(pattern != null && umlClass.containsOperationWithTheSameRenamePattern(operation, pattern.reverse())) ||
						(fileNamePattern != null && umlClass.containsOperationWithTheSameRenamePattern(operation, fileNamePattern.reverse()))) {
					if(!operation.getName().equals("module.exports"))
						commonOperations.add(operation);
				}
				if(umlClass.containsOperationWithIdenticalBodyAndActualSignature(operation) || umlClass.containsSingleStatementWithRenamedCall(this, operation)) {
					identicalOperations.add(operation);
				}
			}
			else if(operation.isConstructor() && commonPrefix.equals(commonSuffix) && commonPrefix.length() > 0) {
				if(umlClass.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation) ||
						(pattern != null && umlClass.containsOperationWithTheSameRenamePattern(operation, pattern.reverse()))) {
					commonOperations.add(operation);
					commonConstructors.add(operation);
				}
			}
			else if(operation.isConstructor() && commonPrefix.isEmpty() && commonSuffix.equals(this.name)) {
				if(umlClass.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation) ||
						(pattern != null && umlClass.containsOperationWithTheSameRenamePattern(operation, pattern.reverse()))) {
					commonOperations.add(operation);
					commonConstructors.add(operation);
				}
			}
			else if(operation.isConstructor() && !commonPrefix.isEmpty() && !commonSuffix.isEmpty() &&
					containsToken(commonPrefix, tokens1) && containsToken(commonPrefix, tokens2) &&
					containsToken(commonSuffix, tokens1) && containsToken(commonSuffix, tokens2)) {
				if(pattern != null && umlClass.containsOperationWithTheSameRenamePattern(operation, pattern.reverse())) {
					commonOperations.add(operation);
					commonConstructors.add(operation);
				}
			}
			else if(operation.isConstructor() && commonTokens >= Math.max(tokens1.length, tokens2.length)/2 &&
					!this.isTopLevel() && !umlClass.isTopLevel() && this.getPackageName().equals(umlClass.getPackageName())) {
				if(pattern != null && umlClass.containsOperationWithTheSameRenamePattern(operation, pattern.reverse())) {
					commonOperations.add(operation);
					commonConstructors.add(operation);
				}
			}
		}
		for(UMLOperation operation : umlClass.operations) {
			if(!constructorNamedAfterClass(operation) && !operation.overridesObject()) {
				totalOperations++;
				if(operation.isAbstract()) {
					totalAbstractOperations++;
				}
				if(operation.isDefault()) {
					totalDefaultOperations++;
				}
				if(this.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation) ||
						(this.containsOperationWithIdenticalComments(operation) && !operation.hasTestAnnotation()) ||
						(pattern != null && this.containsOperationWithTheSameRenamePattern(operation, pattern)) ||
						(fileNamePattern != null && this.containsOperationWithTheSameRenamePattern(operation, fileNamePattern))) {
					if(!operation.getName().equals("module.exports"))
						commonOperations.add(operation);
				}
				if(this.containsOperationWithIdenticalBodyAndActualSignature(operation) || this.containsSingleStatementWithRenamedCall(umlClass, operation)) {
					identicalOperations.add(operation);
				}
			}
			else if(operation.isConstructor() && commonPrefix.equals(commonSuffix) && commonPrefix.length() > 0) {
				if(this.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation) ||
						(pattern != null && this.containsOperationWithTheSameRenamePattern(operation, pattern))) {
					commonOperations.add(operation);
					commonConstructors.add(operation);
				}
			}
			else if(operation.isConstructor() && commonPrefix.isEmpty() && commonSuffix.equals(this.name)) {
				if(this.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation) ||
						(pattern != null && this.containsOperationWithTheSameRenamePattern(operation, pattern))) {
					commonOperations.add(operation);
					commonConstructors.add(operation);
				}
			}
			else if(operation.isConstructor() && !commonPrefix.isEmpty() && !commonSuffix.isEmpty() &&
					containsToken(commonPrefix, tokens1) && containsToken(commonPrefix, tokens2) &&
					containsToken(commonSuffix, tokens1) && containsToken(commonSuffix, tokens2)) {
				if(pattern != null && this.containsOperationWithTheSameRenamePattern(operation, pattern)) {
					commonOperations.add(operation);
					commonConstructors.add(operation);
				}
			}
			else if(operation.isConstructor() && commonTokens >= Math.max(tokens1.length, tokens2.length)/2 &&
					!this.isTopLevel() && !umlClass.isTopLevel() && this.getPackageName().equals(umlClass.getPackageName())) {
				if(pattern != null && this.containsOperationWithTheSameRenamePattern(operation, pattern)) {
					commonOperations.add(operation);
					commonConstructors.add(operation);
				}
			}
		}
		List<UMLAttribute> commonAttributes = new ArrayList<UMLAttribute>();
		List<UMLAttribute> identicalAttributes = new ArrayList<UMLAttribute>();
		List<UMLAttribute> commonTypeAttributes = new ArrayList<UMLAttribute>();
		int totalAttributes = 0;
		int identicalInitializerAttributes = 0;
		for(UMLAttribute attribute : attributes) {
			totalAttributes++;
			if(umlClass.containsAttributeWithTheSameNameIgnoringChangedType(attribute) ||
					umlClass.containsRenamedAttributeWithIdenticalTypeAndInitializer(attribute) ||
					umlClass.containsAttributeWithTheSameNameIgnoringCase(attribute) ||
					(pattern != null && umlClass.containsAttributeWithTheSameRenamePattern(attribute, pattern.reverse())) ||
					(fileNamePattern != null && umlClass.containsAttributeWithTheSameRenamePattern(attribute, fileNamePattern.reverse()))) {
				commonAttributes.add(attribute);
				if(umlClass.containsIdenticalAttributeIncludingAnnotation(attribute)) {
					identicalAttributes.add(attribute);
				}
			}
			if(umlClass.containsRenamedAttributeWithIdenticalType(attribute)) {
				commonTypeAttributes.add(attribute);
			}
			if(umlClass.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : umlClass.attributes) {
			totalAttributes++;
			if(this.containsAttributeWithTheSameNameIgnoringChangedType(attribute) ||
					this.containsRenamedAttributeWithIdenticalTypeAndInitializer(attribute) ||
					this.containsAttributeWithTheSameNameIgnoringCase(attribute) ||
					(pattern != null && this.containsAttributeWithTheSameRenamePattern(attribute, pattern)) ||
					(fileNamePattern != null && this.containsAttributeWithTheSameRenamePattern(attribute, fileNamePattern)) ||
					includedModuleContainsAttribute(attribute)) {
				commonAttributes.add(attribute);
				if(this.containsIdenticalAttributeIncludingAnnotation(attribute)) {
					identicalAttributes.add(attribute);
				}
			}
			if(this.containsRenamedAttributeWithIdenticalType(attribute)) {
				commonTypeAttributes.add(attribute);
			}
			if(this.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : enumConstants) {
			totalAttributes++;
			if(umlClass.containsAttributeWithTheSameNameIgnoringChangedType(attribute) ||
					umlClass.containsRenamedAttributeWithIdenticalTypeAndInitializer(attribute) ||
					(pattern != null && umlClass.containsAttributeWithTheSameRenamePattern(attribute, pattern.reverse()))) {
				commonAttributes.add(attribute);
				if(umlClass.containsIdenticalAttributeIncludingAnnotation(attribute)) {
					identicalAttributes.add(attribute);
				}
			}
			if(umlClass.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : umlClass.enumConstants) {
			totalAttributes++;
			if(this.containsAttributeWithTheSameNameIgnoringChangedType(attribute) ||
					this.containsRenamedAttributeWithIdenticalTypeAndInitializer(attribute) ||
					(pattern != null && this.containsAttributeWithTheSameRenamePattern(attribute, pattern))) {
				commonAttributes.add(attribute);
				if(this.containsIdenticalAttributeIncludingAnnotation(attribute)) {
					identicalAttributes.add(attribute);
				}
			}
			if(this.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		int matchedCompanions = 0;
		int totalCompanions = Math.max(this.getCompanionObjects().size(), umlClass.getCompanionObjects().size());
		if(this.getCompanionObjects().size() == umlClass.getCompanionObjects().size()) {
			for(int i=0; i<this.getCompanionObjects().size(); i++) {
				UMLClass companion1 = this.getCompanionObjects().get(i);
				UMLClass companion2 = umlClass.getCompanionObjects().get(i);
				MatchResult match = companion1.hasCommonAttributesAndOperations(companion2);
				if(match.isMatch()) {
					matchedCompanions++;
				}
			}
		}
		if(this.getNonQualifiedName().equals(umlClass.getNonQualifiedName()) && (this.getSourceFile().equals(umlClass.getSourceFile()) || sameFileInMovedSourceFolder(umlClass))) {
			if(commonAttributes.size() > 0 || commonOperations.size() > 0 || commonTypeAttributes.size() > 0) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
		}
		if(this.isTestClass() && umlClass.isTestClass()) {
			if(commonOperations.size() > Math.floor(totalOperations/2.0) || commonOperations.containsAll(this.operations)) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
			else {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
			}
		}
		if(this.isSingleAbstractMethodInterface() && umlClass.isSingleAbstractMethodInterface()) {
			if(commonOperations.size() == totalOperations) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
			else {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
			}
		}
		if(this.isSingleMethodClass() && umlClass.isSingleMethodClass() && this.getNonQualifiedName().equals(umlClass.getNonQualifiedName())) {
			if(commonOperations.size() >= totalOperations) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
		}
		if(this.getNonQualifiedName().equals(umlClass.getNonQualifiedName())) {
			int mainCount = 0;
			for(UMLOperation op : commonOperations) {
				if(op.getName().equals("main")) {
					mainCount++;
				}
			}
			if(mainCount == 2) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
		}
		if(this.isSingleAbstractMethodInterface() || umlClass.isSingleAbstractMethodInterface()) {
			if(commonOperations.size() == 2) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
			else {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
			}
		}
		if(this.isInterface() && umlClass.isInterface() && totalOperations > 0) {
			if(commonOperations.size() > Math.floor(totalOperations/2.0)) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
			else if(commonOperations.size() >= Math.floor((totalOperations-totalDefaultOperations)/2.0)) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
		}
		if(this.isObject() && umlClass.isObject()) {
			if(commonAttributes.size() > Math.floor(totalAttributes/2.0) && commonAttributes.size() >= 10)
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
		}
		boolean allAttributesMatched = commonAttributes.size() == totalAttributes && totalAttributes > 0;
		boolean containsName = this.getNonQualifiedName().contains(umlClass.getNonQualifiedName()) || umlClass.getNonQualifiedName().contains(this.getNonQualifiedName());
		if(commonConstructors.size() == commonOperations.size() && commonConstructors.size() > 0 && !allAttributesMatched && !containsName) {
			//return false match result if only constructors have been matched
			return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
		}
		int abstractOperationsToBeDeducted = this.isAbstract() != umlClass.isAbstract() ? totalAbstractOperations : 0;
		boolean typeScriptObjectWithNonIdenticalValues = this.isObject() && umlClass.isObject() && PathFileUtils.isTypeScriptFile(this.getSourceFile()) && PathFileUtils.isTypeScriptFile(umlClass.getSourceFile()) && identicalInitializerAttributes != commonAttributes.size();
		boolean javaScriptToTypeScript = PathFileUtils.isJavaScriptFile(this.getSourceFile()) && PathFileUtils.isTypeScriptFile(umlClass.getSourceFile());
		if(this instanceof UMLClass class1 && class1.isModule() && umlClass instanceof UMLClass class2 && class2.isModule() && class1.getContainer().isPresent() && class2.getContainer().isPresent() && class1.getName().equals(class2.getName())) {
			ModuleContainer moduleContainer1 = class1.getContainer().get();
			ModuleContainer moduleContainer2 = class2.getContainer().get();
			List<UMLAnonymousClass> anonymousList1 = moduleContainer1.getAnonymousClassList();
			List<UMLAnonymousClass> anonymousList2 = moduleContainer2.getAnonymousClassList();
			for(UMLAnonymousClass anonymous1 : anonymousList1) {
				for(UMLAnonymousClass anonymous2 : anonymousList2) {
					if(anonymous1.getOperations().size() > 0 && anonymous2.getOperations().size() > 0) {
						MatchResult matchResult = anonymous1.hasSameAttributesAndOperations(anonymous2);
						if(matchResult.isMatch()) {
							return matchResult;
						}
					}
				}
			}
			for(UMLClass nestedClass1 : moduleContainer1.getNestedClasses()) {
				for(UMLOperation nestedOperation2 : moduleContainer2.getNestedOperations()) {
					if(nestedClass1.getNonQualifiedName().equals(nestedOperation2.getName()) && nestedOperation2.getReturnParameter() != null
							&& nestedOperation2.getReturnParameter().getType() != null) {
						if(reactFunctionComponentNames.contains(nestedOperation2.getReturnParameter().getType().getClassType())) {
							List<UMLOperation> commonNestedOperations = new ArrayList<UMLOperation>();
							int totalNestedOperations = 0;
							for(UMLOperation operation : nestedOperation2.getNestedOperations()) {
								totalNestedOperations++;
								if(nestedClass1.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation)) {
									if(!operation.getName().equals("module.exports"))
										commonNestedOperations.add(operation);
								}
							}
							if(commonNestedOperations.size() > 0) {
								return new MatchResult(commonNestedOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalNestedOperations, totalAttributes, matchedCompanions, totalCompanions, true);
							}
						}
					}
				}
			}
		}
		if((commonOperations.size() > Math.floor(totalOperations/2.0) && (commonAttributes.size() > 2 || totalAttributes == 0 || javaScriptToTypeScript)) ||
				(commonOperations.size() > Math.floor(totalOperations/3.0*2.0) && (commonAttributes.size() >= 2 || totalAttributes == 0)) ||
				(identicalOperations.size() > Math.floor(commonOperations.size()/3.0*2.0) && commonOperations.size() >= 2 && identicalOperations.size() >= Math.floor((totalOperations - abstractOperationsToBeDeducted)/3.0*2.0)) ||
				(commonAttributes.size() > Math.floor(totalAttributes/2.0) && (commonOperations.size() > 2 || totalOperations == 0) && !typeScriptObjectWithNonIdenticalValues) ||
				(commonOperations.size() == totalOperations && commonOperations.size() > 2 && this.attributes.size() == umlClass.attributes.size()) ||
				(commonOperations.size() == totalOperations && commonOperations.size() > 2 && totalAttributes == 1) ||
				(identicalAttributes.size() == totalAttributes && totalAttributes > 0) ||
				(commonOperations.size() >= 10 && commonAttributes.size() >= 10 && identicalOperations.size() > 0 && identicalAttributes.size() > 0) ||
				(matchedCompanions > 0 && matchedCompanions == this.getCompanionObjects().size())) {
			return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
		}
		Set<UMLOperation> unmatchedOperations = new LinkedHashSet<UMLOperation>(umlClass.operations);
		unmatchedOperations.removeAll(commonOperations);
		Set<UMLOperation> unmatchedCalledOperations = new LinkedHashSet<UMLOperation>();
		for(UMLOperation operation : umlClass.operations) {
			if(commonOperations.contains(operation)) {
				for(AbstractCall invocation : operation.getAllOperationInvocations()) {
					for(UMLOperation unmatchedOperation : unmatchedOperations) {
						if(invocation.matchesOperation(unmatchedOperation, operation, null, null)) {
							unmatchedCalledOperations.add(unmatchedOperation);
							break;
						}
					}
				}
			}
		}
		//the added operations of a class with the same name calling the common operations, i.e., magnitude32f and magnitude64f calling the template magnitude
		//in magnitude.hpp moved to magnitude.cpp (opencv 547cef4e)
		if(this.getNonQualifiedName().equals(umlClass.getNonQualifiedName())) {
			for(UMLOperation unmatchedOperation : unmatchedOperations) {
				if(!unmatchedCalledOperations.contains(unmatchedOperation) && callsAnyOperation(unmatchedOperation, commonOperations)) {
					unmatchedCalledOperations.add(unmatchedOperation);
				}
			}
		}
		if((commonOperations.size() + unmatchedCalledOperations.size() > Math.floor(totalOperations/2.0) && (commonAttributes.size() > 2 || totalAttributes == 0))) {
			return new MatchResult(commonOperations.size() + unmatchedCalledOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
		}
		if(unmatchedOperations.size() == 0 && commonOperations.size() > Math.floor(totalOperations/3.0*2.0)) {
			return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
		}
		return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
	}

	//an attribute declared in a C/C++ file included by this file, which is textually part of this file,
	//i.e., the constants of hal_rvv_1p0/sincos.hpp included by polar_to_cart.hpp and inlined in polar_to_cart.cpp (opencv 547cef4e)
	private boolean includedModuleContainsAttribute(UMLAttribute attribute) {
		if(this instanceof UMLClass umlClass) {
			for(UMLClass includedModule : umlClass.getIncludedModules()) {
				if(includedModule.containsAttributeWithTheSameNameIgnoringChangedType(attribute)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean callsAnyOperation(UMLOperation caller, List<UMLOperation> operations) {
		for(AbstractCall invocation : caller.getAllOperationInvocations()) {
			for(UMLOperation operation : operations) {
				if(operation != caller && invocation.matchesOperation(operation, caller, null, null)) {
					return true;
				}
			}
		}
		return false;
	}

	//the same file of the same declared package in another source folder, i.e., a module renamed from avro-serializer-deserializer to serializer-deserializer
	//moves avro-serializer-deserializer/src/test/java/com/amazonaws/services/schemaregistry/utils/RecordGenerator.java to
	//serializer-deserializer/src/test/java/com/amazonaws/services/schemaregistry/utils/RecordGenerator.java
	//(JavaScript/TypeScript/Python packages are derived from the file path, so they say nothing about the identity of the file;
	//a qualified name declared in several source folders of a version, i.e., src/debug/.../ExampleTvApplication.kt and src/release/.../ExampleTvApplication.kt,
	//belongs to build variants, as a moved source folder moves one file to one file)
	private boolean sameFileInMovedSourceFolder(UMLAbstractClass umlClass) {
		boolean declaredPackages = (this.LANG.equals(Constants.JAVA) || this.LANG.equals(Constants.KOTLIN)) && this.LANG.equals(umlClass.LANG);
		if(!declaredPackages || this.declaredInSeveralSourceFolders || umlClass.declaredInSeveralSourceFolders || this.packageName.isEmpty() || !this.packageName.equals(umlClass.packageName) || this.sourceFolder.isEmpty() || umlClass.sourceFolder.isEmpty()) {
			return false;
		}
		String pathInSourceFolder1 = this.getSourceFile().substring(this.sourceFolder.length());
		String pathInSourceFolder2 = umlClass.getSourceFile().substring(umlClass.sourceFolder.length());
		return pathInSourceFolder1.equals(pathInSourceFolder2);
	}

	//the rename of the files of two modules, i.e., is-columnstore -> has-columnstore-projection for is-columnstore.ts renamed to has-columnstore-projection.ts
	private RenamePattern moduleFileNamePattern(UMLAbstractClass umlClass) {
		if(!(this instanceof UMLClass class1) || !class1.isModule() || !(umlClass instanceof UMLClass class2) || !class2.isModule() ||
				this.getSourceFile().equals(umlClass.getSourceFile())) {
			return null;
		}
		String fileName1 = fileNameWithoutExtension(this.getSourceFile());
		String fileName2 = fileNameWithoutExtension(umlClass.getSourceFile());
		return fileName1.equals(fileName2) ? null : new RenamePattern(fileName1, fileName2);
	}

	private static String fileNameWithoutExtension(String filePath) {
		String fileName = filePath.contains("/") ? filePath.substring(filePath.lastIndexOf("/") + 1) : filePath;
		return fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf(".")) : fileName;
	}

	private static boolean containsToken(String input, String[] tokens) {
		for(String token : tokens) {
			if(input.contains(token)) {
				return true;
			}
		}
		return false;
	}

	public MatchResult hasSameAttributesAndOperations(UMLAbstractClass umlClass) {
		List<UMLOperation> commonOperations = new ArrayList<UMLOperation>();
		List<UMLOperation> identicalOperations = new ArrayList<UMLOperation>();
		int totalOperations = 0;
		for(UMLOperation operation : operations) {
			totalOperations++;
			if(umlClass.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation)) {
				if(!operation.getName().equals("module.exports"))
					commonOperations.add(operation);
			}
			if(umlClass.containsOperationWithIdenticalBodyAndActualSignature(operation) || umlClass.containsSingleStatementWithRenamedCall(this, operation)) {
				identicalOperations.add(operation);
			}
		}
		for(UMLOperation operation : umlClass.operations) {
			totalOperations++;
			if(this.containsOperationWithTheSameSignatureIgnoringChangedTypes(operation)) {
				if(!operation.getName().equals("module.exports"))
					commonOperations.add(operation);
			}
			if(this.containsOperationWithIdenticalBodyAndActualSignature(operation) || this.containsSingleStatementWithRenamedCall(umlClass, operation)) {
				identicalOperations.add(operation);
			}
		}
		List<UMLAttribute> commonAttributes = new ArrayList<UMLAttribute>();
		int totalAttributes = 0;
		int identicalInitializerAttributes = 0;
		int allAttributes = 0;
		int identicalAllAttributes = 0;
		for(UMLAttribute attribute : attributes) {
			totalAttributes++;
			if(umlClass.containsAttributeWithTheSameNameIgnoringChangedType(attribute)) {
				if(attribute.getName().equals("__all__")) {
					allAttributes++;
				}
				commonAttributes.add(attribute);
			}
			if(umlClass.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : umlClass.attributes) {
			totalAttributes++;
			if(this.containsAttributeWithTheSameNameIgnoringChangedType(attribute)) {
				if(attribute.getName().equals("__all__")) {
					for(UMLAttribute a : commonAttributes) {
						AbstractExpression initializer1 = a.getVariableDeclaration().getInitializer();
						AbstractExpression initializer2 = attribute.getVariableDeclaration().getInitializer();
						if(initializer1 != null &&
								initializer2 != null &&
								initializer1.getString().equals(initializer2.getString())) {
							identicalAllAttributes+=2;
							break;
						}
					}
					allAttributes++;
				}
				commonAttributes.add(attribute);
			}
			if(this.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : enumConstants) {
			totalAttributes++;
			if(umlClass.containsAttributeWithTheSameNameIgnoringChangedType(attribute)) {
				commonAttributes.add(attribute);
			}
			if(umlClass.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		for(UMLAttribute attribute : umlClass.enumConstants) {
			totalAttributes++;
			if(this.containsAttributeWithTheSameNameIgnoringChangedType(attribute)) {
				commonAttributes.add(attribute);
			}
			if(this.containsAttributeWithTheSameNameAndInitializer(attribute)) {
				identicalInitializerAttributes++;
			}
		}
		int matchedCompanions = 0;
		int totalCompanions = Math.max(this.getCompanionObjects().size(), umlClass.getCompanionObjects().size());
		if(this.getCompanionObjects().size() == umlClass.getCompanionObjects().size()) {
			for(int i=0; i<this.getCompanionObjects().size(); i++) {
				UMLClass companion1 = this.getCompanionObjects().get(i);
				UMLClass companion2 = umlClass.getCompanionObjects().get(i);
				MatchResult match = companion1.hasCommonAttributesAndOperations(companion2);
				if(match.isMatch()) {
					matchedCompanions++;
				}
			}
		}
		UMLAnnotationListDiff annotationListDiff = new UMLAnnotationListDiff(this.getAnnotations(), umlClass.getAnnotations());
		boolean identicalAnnotations = this.getAnnotations().size() > 0 && umlClass.getAnnotations().size() > 0 && annotationListDiff.isEmpty();
		if(totalOperations == 0 && totalAttributes == 0 && (this.getEnumConstants().size() == 0 || umlClass.getEnumConstants().size() == 0) && !this.getNonQualifiedName().equals(umlClass.getNonQualifiedName()) && !identicalAnnotations && !identicalComments(umlClass)) {
			return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
		}
		boolean emptyAnnotations = this instanceof UMLClass class1 && class1.isAnnotation() && umlClass instanceof UMLClass class2 && class2.isAnnotation() && totalAttributes + totalOperations == 0;
		if(emptyAnnotations) {
			String[] tokens1 = LeafType.splitCamelCase(this.name);
			String[] tokens2 = LeafType.splitCamelCase(umlClass.name);
			int commonTokens = 0;
			for(String token1 : tokens1) {
				for(String token2 : tokens2) {
					if(token1.equals(token2)) {
						commonTokens++;
					}
				}
			}
			if(commonTokens >= Math.min(tokens1.length, tokens2.length)-1) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
			}
			else {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
			}
		}
		boolean emptyModules = this instanceof UMLClass class1 && class1.isModule() && umlClass instanceof UMLClass class2 && class2.isModule() && (withoutStatements(this.container) || withoutStatements(umlClass.container)) && totalAttributes + totalOperations == 0;
		boolean modulesWithNestedClasses = this instanceof UMLClass class1 && class1.isModule() && umlClass instanceof UMLClass class2 && class2.isModule() && this.container.isPresent() && umlClass.container.isPresent() && this.container.get().getNestedClasses().size() > 0 && umlClass.container.get().getNestedClasses().size() > 0;
		boolean testVsNonTest = this instanceof UMLClass class1 && class1.isModule() && umlClass instanceof UMLClass class2 && class2.isModule() && this.container.isPresent() && umlClass.container.isPresent() && this.container.get().getDescribeMap().isEmpty() != umlClass.container.get().getDescribeMap().isEmpty();
		boolean unrelatedMemberlessModules = totalAttributes + totalOperations == 0 && unrelatedMemberlessModules(umlClass);
		if(commonOperations.size() == totalOperations && commonAttributes.size() == totalAttributes && !emptyModules && !modulesWithNestedClasses && !testVsNonTest && !unrelatedMemberlessModules) {
			if(allAttributes == totalAttributes && identicalAllAttributes != allAttributes && totalOperations == 0) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
			}
			if(this.isObject() && umlClass.isObject() && PathFileUtils.isTypeScriptFile(this.getSourceFile()) && PathFileUtils.isTypeScriptFile(umlClass.getSourceFile()) && identicalInitializerAttributes != commonAttributes.size()) {
				return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
			}
			if(this.container.isPresent() && umlClass.container.isPresent() && !this.container.get().getDescribeMap().isEmpty() && !umlClass.container.get().getDescribeMap().isEmpty()) {
				Set<String> keySet1 = this.container.get().getTestKeysRecursively();
				Set<String> keySet2 = umlClass.container.get().getTestKeysRecursively();
				Set<String> intersection = new LinkedHashSet<>(keySet1);
				intersection.retainAll(keySet2);
				if(intersection.isEmpty()) {
					return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
				}
			}
			return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, true);
		}
		else {
			return new MatchResult(commonOperations.size(), commonAttributes.size(), identicalOperations.size(), identicalInitializerAttributes, totalOperations, totalAttributes, matchedCompanions, totalCompanions, false);
		}
	}

	//TypeScript and JavaScript modules without functions and variables have no members in common, unless they share a type declaration, an import or a statement,
	//i.e., the module of mixins/index.d.ts with import "./canvas-document-mixin"; ... and the module of item/types.ts with interface ItemInstances {...} (pf2e 4a785a63)
	private boolean unrelatedMemberlessModules(UMLAbstractClass umlClass) {
		if(!(this instanceof UMLClass class1 && class1.isModule() && umlClass instanceof UMLClass class2 && class2.isModule()) ||
				!this.LANG.equals(Constants.TYPESCRIPT) || !umlClass.LANG.equals(Constants.TYPESCRIPT) || this.container.isEmpty() || umlClass.container.isEmpty()) {
			return false;
		}
		//the test modules are matched by their test keys, i.e., describe('...', () => {...}) of core.layoutService.tests.js -> core.layouts.tests.js (Chart.js 6bea15e7)
		if(!this.container.get().getDescribeMap().isEmpty() || !umlClass.container.get().getDescribeMap().isEmpty()) {
			return false;
		}
		//the modules of files with the same name in the same folder, i.e., index.js -> index.ts (react-containers ae86a2d4), themes.js -> themes.ts (playroom 1d59ba34),
		//and role_states.js -> RoleStates.ts (yuudachi e00f37b6), but not mixins/index.d.ts -> document-sheet/index.d.ts (pf2e 4a785a63)
		if(folder(this.getSourceFile()).equals(folder(umlClass.getSourceFile())) &&
				normalizedFileName(this.getSourceFile()).equals(normalizedFileName(umlClass.getSourceFile()))) {
			return false;
		}
		Set<String> nestedClassNames = new HashSet<>();
		for(UMLClass nestedClass : this.container.get().getNestedClasses()) {
			nestedClassNames.add(nestedClass.getNonQualifiedName());
		}
		for(UMLClass nestedClass : umlClass.container.get().getNestedClasses()) {
			if(nestedClassNames.contains(nestedClass.getNonQualifiedName())) {
				return false;
			}
		}
		Set<String> imports = new HashSet<>();
		for(UMLImport umlImport : this.getImportedTypes()) {
			imports.add(umlImport.getName());
		}
		for(UMLImport umlImport : umlClass.getImportedTypes()) {
			if(imports.contains(umlImport.getName())) {
				return false;
			}
		}
		Set<String> statements = new HashSet<>();
		for(AbstractStatement statement : this.container.get().getStatementList()) {
			statements.add(statement.getString());
		}
		for(AbstractStatement statement : umlClass.container.get().getStatementList()) {
			if(statements.contains(statement.getString())) {
				return false;
			}
		}
		return true;
	}

	private static String folder(String filePath) {
		return filePath.contains("/") ? filePath.substring(0, filePath.lastIndexOf("/")) : "";
	}

	//the file name without folders, extension and declaration suffix, in lower case without separators, i.e., rolestates for src/bot/models/role_states.js and RoleStates.ts
	private static String normalizedFileName(String filePath) {
		String path = PathFileUtils.filePathWithoutExtension(filePath);
		String name = path.contains("/") ? path.substring(path.lastIndexOf("/") + 1) : path;
		if(name.endsWith(".d")) {
			name = name.substring(0, name.length() - 2);
		}
		return name.replaceAll("[^A-Za-z0-9]", "").toLowerCase();
	}

	private boolean identicalComments(UMLAbstractClass umlClass) {
		List<UMLComment> comments1 = this.getComments();
		List<UMLComment> comments2 = umlClass.getComments();
		if(comments1.size() == comments2.size() && comments1.size() > 0) {
			int identicalComments = 0;
			for(int i=0; i<comments1.size(); i++) {
				if(comments1.get(i).getText().equals(comments2.get(i).getText())) {
					identicalComments++;
				}
			}
			return identicalComments == comments1.size();
		}
		return false;
	}

	public boolean identicalMultiLineBlockComments(UMLAbstractClass umlClass) {
		List<UMLComment> comments1 = this.getComments();
		List<UMLComment> comments2 = umlClass.getComments();
		if(comments1.size() == comments2.size() && comments1.size() > 0) {
			int identicalComments = 0;
			int multiLineComments = 0;
			for(int i=0; i<comments1.size(); i++) {
				UMLComment comment1 = comments1.get(i);
				UMLComment comment2 = comments2.get(i);
				if(comment1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK_COMMENT) &&
						comment2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK_COMMENT) &&
						comment1.getFullText().contains("\n") && comment2.getFullText().contains("\n")) {
					if(comment1.getFullText().equals(comment2.getFullText())) {
						identicalComments++;
					}
					multiLineComments++;
				}
			}
			//without multi-line block comments, i.e., only line comments, the Python docstrings are compared
			if(multiLineComments > 0)
				return identicalComments == multiLineComments;
		}
		if(this instanceof UMLClass class1 && umlClass instanceof UMLClass class2 && this.LANG.equals(Constants.PYTHON) && umlClass.LANG.equals(Constants.PYTHON)) {
			UMLJavadoc doc1 = class1.getJavadoc();
			UMLJavadoc doc2 = class2.getJavadoc();
			if(doc1 != null && doc2 != null) {
				if(doc1.getFullText().equals(doc2.getFullText()))
					return true;
			}
		}
		return false;
	}

	public MatchResult hasCommonOperationWithTheSameSignature(UMLAbstractClass umlClass) {
		List<UMLOperation> commonOperations = new ArrayList<UMLOperation>();
		List<UMLOperation> identicalOperations = new ArrayList<UMLOperation>();
		int totalOperations = 0;
		for(UMLOperation operation : operations) {
			if(!constructorNamedAfterClass(operation) && !operation.overridesObject()) {
				totalOperations++;
				if(umlClass.containsOperationWithTheSameSignature(operation)) {
					commonOperations.add(operation);
				}
				if(umlClass.containsOperationWithIdenticalBodyAndActualSignature(operation) || umlClass.containsSingleStatementWithRenamedCall(this, operation)) {
					identicalOperations.add(operation);
				}
			}
		}
		for(UMLOperation operation : umlClass.operations) {
			if(!constructorNamedAfterClass(operation) && !operation.overridesObject()) {
				totalOperations++;
				if(this.containsOperationWithTheSameSignature(operation)) {
					commonOperations.add(operation);
				}
				if(this.containsOperationWithIdenticalBodyAndActualSignature(operation) || this.containsSingleStatementWithRenamedCall(umlClass, operation)) {
					identicalOperations.add(operation);
				}
			}
		}
		if(commonOperations.size() > 2) {
			return new MatchResult(commonOperations.size(), 0, identicalOperations.size(), 0, totalOperations, 0, 0, 0, true);
		}
		else {
			return new MatchResult(commonOperations.size(), 0, identicalOperations.size(), 0, totalOperations, 0, 0, 0, false);
		}
	}

	public boolean isTestClass() {
		for(UMLOperation operation : operations) {
			if(operation.hasTestAnnotation()) {
				return true;
			}
		}
		if(superclass != null && superclass.getClassType().equals("TestCase")) {
			return true;
		}
		return false;
	}

	public List<UMLAttribute> attributesOfType(String targetClass) {
		List<UMLAttribute> attributesOfType = new ArrayList<UMLAttribute>();
		for(UMLAttribute attribute : attributes) {
			if(targetClass.endsWith("." + attribute.getType().getClassType()) ||
					targetClass.equals(attribute.getType().getClassType())) {
				attributesOfType.add(attribute);
			}
		}
		return attributesOfType;
	}

    public UMLAttribute containsAttribute(UMLAttribute otherAttribute) {
    	List<UMLAttribute> equalAttributes = new ArrayList<UMLAttribute>();
    	for(UMLAttribute attribute : attributes) {
    		if(attribute.equals(otherAttribute)) {
    			equalAttributes.add(attribute);
    		}
    	}
    	if(equalAttributes.size() > 0)
    		return attributeWithIdenticalInitializer(equalAttributes, otherAttribute);
    	return null;
    }

    //an equal attribute not matched yet, as the members of a type alias union can declare equal properties,
    //i.e., message?: string in { kind: "not-found"; ...; message?: string } | { kind: "forbidden"; ...; message?: string }
    public UMLAttribute containsUnmatchedAttribute(UMLAttribute otherAttribute, Set<UMLAttribute> matchedAttributes) {
    	List<UMLAttribute> equalAttributes = new ArrayList<UMLAttribute>();
    	for(UMLAttribute attribute : attributes) {
    		if(attribute.equals(otherAttribute) && !matchedAttributes.contains(attribute)) {
    			equalAttributes.add(attribute);
    		}
    	}
    	if(equalAttributes.size() > 0)
    		return attributeWithIdenticalInitializer(equalAttributes, otherAttribute);
    	return containsAttribute(otherAttribute);
    }

    //a module can assign the same name more than once, i.e., tool = known_args.tool and later tool = bench_data.tool, and each assignment is an attribute;
    //among the C/C++ and C# variants of a field in sibling preprocessor branches, only the ones in the branches closest to the other attribute are candidates
    private static UMLAttribute attributeWithIdenticalInitializer(List<UMLAttribute> attributesWithTheSameName, UMLAttribute otherAttribute) {
    	attributesWithTheSameName = PreprocessorBranch.closestVariants(attributesWithTheSameName, otherAttribute.getEnclosingPreprocessorBranch(), UMLAttribute::getEnclosingPreprocessorBranch);
    	if(attributesWithTheSameName.size() > 1 && otherAttribute.getVariableDeclaration() != null && otherAttribute.getVariableDeclaration().getInitializer() != null) {
    		String initializer = otherAttribute.getVariableDeclaration().getInitializer().getString();
    		for(UMLAttribute attribute : attributesWithTheSameName) {
    			if(attribute.getVariableDeclaration() != null && attribute.getVariableDeclaration().getInitializer() != null &&
    					attribute.getVariableDeclaration().getInitializer().getString().equals(initializer)) {
    				return attribute;
    			}
    		}
    	}
    	return attributesWithTheSameName.get(0);
    }

    public UMLAttribute containsAttributeWithTheSameSignature(UMLAttribute otherAttribute) {
    	ListIterator<UMLAttribute> attributeIt = attributes.listIterator();
    	while(attributeIt.hasNext()) {
    		UMLAttribute attribute = attributeIt.next();
    		if(attribute.equalsIgnoringChangedVisibility(otherAttribute)) {
    			return attribute;
    		}
    	}
    	return null;
    }

    public UMLAttribute matchAttribute(UMLAttribute otherAttribute) {
    	ListIterator<UMLAttribute> attributeIt = attributes.listIterator();
    	while(attributeIt.hasNext()) {
    		UMLAttribute attribute = attributeIt.next();
    		if(attribute.getName().equals(otherAttribute.getName())) {
    			String thisAttributeType = attribute.getType().getClassType();
				String otherAttributeType = otherAttribute.getType().getClassType();
				int thisArrayDimension = attribute.getType().getArrayDimension();
				int otherArrayDimension = otherAttribute.getType().getArrayDimension();
				String thisAttributeTypeComparedString = null;
    			if(thisAttributeType.contains("."))
    				thisAttributeTypeComparedString = thisAttributeType.substring(thisAttributeType.lastIndexOf(".")+1);
    			else
    				thisAttributeTypeComparedString = thisAttributeType;
    			String otherAttributeTypeComparedString = null;
    			if(otherAttributeType.contains("."))
    				otherAttributeTypeComparedString = otherAttributeType.substring(otherAttributeType.lastIndexOf(".")+1);
    			else
    				otherAttributeTypeComparedString = otherAttributeType;
    			if(thisAttributeTypeComparedString.equals(otherAttributeTypeComparedString) && thisArrayDimension == otherArrayDimension)
    				return attribute;
    		}
    	}
    	return null;
    }

	public abstract boolean isSingleAbstractMethodInterface();
	
	public abstract boolean isSingleMethodClass();

	public abstract boolean isInterface();
	
	public abstract String getName();
	
	public abstract boolean isAbstract();
	
	public abstract String getTypeDeclarationKind();
	public abstract boolean isFinal();
	public abstract boolean isObject();
	public abstract boolean isStatic();
	public abstract boolean isSealed();
	public abstract boolean isTopLevel();
	public abstract Visibility getVisibility();

	public String getNonQualifiedName() {
		return name;
	}

	public String getSourceFile() {
		return locationInfo.getFilePath();
	}

	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

	public Map<String, Set<String>> aliasedAttributes() {
		for(UMLOperation operation : getOperations()) {
			if(operation.isConstructor()) {
				Map<String, Set<String>> aliased = operation.aliasedAttributes();
				if(!aliased.isEmpty()) {
					return aliased;
				}
			}
		}
		return new LinkedHashMap<String, Set<String>>();
	}

	public void addAnonymousClass(UMLAnonymousClass anonymousClass) {
		anonymousClassList.add(anonymousClass);
	}

	public List<UMLAnonymousClass> getAnonymousClassList() {
		return anonymousClassList;
	}

	public boolean containsAnonymousWithSameAttributesAndOperations(UMLAnonymousClass anonymous) {
		for(UMLAnonymousClass thisAnonymous : anonymousClassList) {
			MatchResult matchResult = thisAnonymous.hasSameAttributesAndOperations(anonymous);
			if(matchResult.isMatch())
				return true;
		}
		return false;
	}

	public boolean uniqueInitializer(UMLAttribute attributeToCheck) {
		AbstractExpression initializer = attributeToCheck.getVariableDeclaration().getInitializer();
		if(initializer == null) {
			return false;
		}
		int matches = 0;
		//an enum constant is compared with the other enum constants, i.e., the values of C# enum members
		List<? extends UMLAttribute> members = attributeToCheck instanceof UMLEnumConstant ? enumConstants : attributes;
		for(UMLAttribute attribute : members) {
			if(!attribute.equals(attributeToCheck)) {
				if(attribute.getVariableDeclaration().getInitializer() != null &&
						attribute.getVariableDeclaration().getInitializer().getString().equals(initializer.getString())) {
					matches++;
				}
			}
		}
		if(matches == 0) {
			return true;
		}
		return false;
	}

	public boolean uniqueJavadoc(UMLAttribute attributeToCheck) {
		UMLJavadoc javadoc = attributeToCheck.getJavadoc();
		if(javadoc == null) {
			return false;
		}
		int matches = 0;
		for(UMLAttribute attribute : attributes) {
			if(!attribute.equals(attributeToCheck)) {
				if(attribute.getJavadoc() != null &&
						attribute.getJavadoc().equalText(javadoc)) {
					matches++;
				}
			}
		}
		if(matches == 0) {
			return true;
		}
		return false;
	}

	public boolean uniqueAnnotation(UMLOperation operationToCheck) {
		List<UMLAnnotation> annotations = operationToCheck.getAnnotations();
		if(annotations.isEmpty()) {
			return false;
		}
		int matches = 0;
		for(UMLOperation operation : operations) {
			if(!operation.equals(operationToCheck)) {
				if(!operation.getAnnotations().isEmpty() &&
						operation.getAnnotations().equals(annotations)) {
					matches++;
				}
			}
		}
		if(matches == 0) {
			return true;
		}
		return false;
	}
}
