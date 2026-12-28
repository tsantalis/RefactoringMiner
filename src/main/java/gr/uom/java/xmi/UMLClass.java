package gr.uom.java.xmi;

import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.diff.StringDistance;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;
import java.util.Objects;
import java.util.Optional;

import org.refactoringminer.util.PathFileUtils;

public class UMLClass extends UMLAbstractClass implements Comparable<UMLClass>, Serializable, TypeParameterProvider {
	public enum ConditionallyCreated {
		IF, ELSE, NO;
	}
	private String qualifiedName;
    private String sourceFile;
    private Visibility visibility;
    private boolean isFinal;
    private boolean isStatic;
    private boolean isStrictfp;
	private boolean isAbstract;
	private boolean isSealed;
	private boolean isInterface;
	private boolean isEnum;
	private boolean isAnnotation;
	private boolean isData;
	private boolean isRecord;
	private boolean topLevel;
	private boolean isLocal;
	private boolean isModule;
	private boolean isObject;
	private boolean isTypeAlias;
	private boolean isFunctionalInterface;
	private boolean isStruct;
	private boolean isUnion;
    private List<UMLTypeParameter> typeParameters;
    private Optional<PrimaryConstructor> primaryConstructor;
    private Optional<UMLType> functionType;
    private List<AbstractExpression> superTypeCallEntries;
    private UMLJavadoc javadoc;
    private Optional<UMLPackage> packageDeclaration;
    private UMLJavadoc packageDeclarationJavadoc;
    private List<UMLComment> packageDeclarationComments;
    private List<UMLTypeAlias> typeAliasList;
    private String actualSignature;
    private ConditionallyCreated conditionallyCreated = ConditionallyCreated.NO;
    //the enclosing branches of a C/C++ type defined in sibling branches of a conditional group, i.e., #ifdef X[0] for struct Q {...} in #ifdef X struct Q {...} #else struct Q {...} #endif
    private String preprocessorBranch;
    private Optional<AbstractStatement> parentStatement;
    private List<UMLPreprocessorStatement> preprocessorStatements;
    private transient List<UMLClass> includedModules = List.of();
    private List<UMLForwardDeclaration> forwardDeclarations;
    private List<UMLProblemDeclaration> problemDeclarations;
    private List<UMLStaticAssertionDeclaration> staticAssertionDeclarations;
    //the Rust impl blocks folded into the type, or of a module for the types that are not named types, i.e., impl<T> Display for T
    private List<UMLImplBlock> implBlocks;

    public UMLClass(String packageName, String name, LocationInfo locationInfo, boolean topLevel, List<UMLImport> importedTypes) {
    	super(packageName, name, locationInfo, importedTypes, topLevel);
        if(packageName.equals(""))
        	this.qualifiedName = name;
    	else
    		this.qualifiedName = packageName + "." + name;

        this.sourceFile = getSourceFile();
        this.isAbstract = false;
        this.isInterface = false;
        this.topLevel = topLevel;
        this.typeParameters = new ArrayList<UMLTypeParameter>();
        this.primaryConstructor = Optional.empty();
        this.functionType = Optional.empty();
        this.superTypeCallEntries = new ArrayList<>();
        this.packageDeclarationComments = new ArrayList<UMLComment>();
        this.packageDeclaration = Optional.empty();
        this.typeAliasList = new ArrayList<UMLTypeAlias>();
        this.parentStatement = Optional.empty();
        this.preprocessorStatements = new ArrayList<UMLPreprocessorStatement>();
        this.forwardDeclarations = new ArrayList<UMLForwardDeclaration>();
        this.problemDeclarations = new ArrayList<UMLProblemDeclaration>();
        this.staticAssertionDeclarations = new ArrayList<UMLStaticAssertionDeclaration>();
        this.implBlocks = new ArrayList<UMLImplBlock>();
    }

    public String getTypeDeclarationKind() {
    	if(isInterface)
    		return "interface";
    	else if(isEnum)
    		return "enum";
    	else if(isAnnotation)
    		return "annotation";
    	else if(isRecord)
    		return "record";
    	else if(isObject)
    		return "object";
    	else if(isStruct)
    		return "struct";
    	else if(isUnion)
    		return "union";
    	else if(isTypeAlias)
    		return "type alias";
    	else
    		return "class";
    }

	public void setParentStatement(AbstractStatement s) {
		this.parentStatement = Optional.of(s);
	}

	public Optional<AbstractStatement> getParentStatement() {
		return parentStatement;
	}

	public ConditionallyCreated getConditionallyCreated() {
		return conditionallyCreated;
	}

	public void setConditionallyCreated(ConditionallyCreated conditionallyCreated) {
		this.conditionallyCreated = conditionallyCreated;
	}

	public String getPreprocessorBranch() {
		return preprocessorBranch;
	}

	public void setPreprocessorBranch(String preprocessorBranch) {
		this.preprocessorBranch = preprocessorBranch;
	}

	public String getActualSignature() {
		return actualSignature;
	}

	public void setActualSignature(String actualSignature) {
		this.actualSignature = actualSignature;
	}

	public List<UMLTypeParameter> getTypeParameters() {
		return typeParameters;
	}

	public List<UMLTypeAlias> getTypeAliasList() {
		return typeAliasList;
	}

	public void addTypeAlias(UMLTypeAlias typeAlias) {
		//the type aliases of a module are qualified by the module, i.e., api.RequirementKind and not api.__module__.RequirementKind
		typeAlias.setPackageName(isModule() && getName().contains(".") ? getName().substring(0, getName().lastIndexOf(".")) : getName());
		this.typeAliasList.add(typeAlias);
	}

	public List<UMLPreprocessorStatement> getPreprocessorStatements() {
		return preprocessorStatements;
	}

	//the C/C++ files of the model included by this file, whose declarations are textually part of it
	public List<UMLClass> getIncludedModules() {
		return includedModules;
	}

	public void addIncludedModule(UMLClass module) {
		if(includedModules.isEmpty()) {
			includedModules = new ArrayList<>();
		}
		includedModules.add(module);
	}

	public void addPreprocessorStatement(UMLPreprocessorStatement statement) {
		this.preprocessorStatements.add(statement);
	}

	public List<UMLForwardDeclaration> getForwardDeclarations() {
		return forwardDeclarations;
	}

	public void addForwardDeclaration(UMLForwardDeclaration statement) {
		this.forwardDeclarations.add(statement);
	}

	public void addProblemDeclaration(UMLProblemDeclaration decl) {
		this.problemDeclarations.add(decl);
	}

	public List<UMLProblemDeclaration> getProblemDeclarations() {
		return problemDeclarations;
	}

	public void addStaticAssertionDeclaration(UMLStaticAssertionDeclaration decl) {
		this.staticAssertionDeclarations.add(decl);
	}

	public List<UMLStaticAssertionDeclaration> getStaticAssertionDeclarations() {
		return staticAssertionDeclarations;
	}

	public void addImplBlock(UMLImplBlock implBlock) {
		this.implBlocks.add(implBlock);
	}

	public List<UMLImplBlock> getImplBlocks() {
		return implBlocks;
	}

	public void addSuperTypeCallEntry(AbstractExpression expr) {
		this.superTypeCallEntries.add(expr);
	}

	public List<AbstractExpression> getSuperTypeCallEntries() {
		return superTypeCallEntries;
	}

	public void setFunctionType(UMLType type) {
		functionType = Optional.of(type);
	}

	public Optional<UMLType> getFunctionType() {
		return functionType;
	}

	public void setPrimaryConstructor(PrimaryConstructor primary) {
		primaryConstructor = Optional.of(primary);
	}

	public Optional<PrimaryConstructor> getPrimaryConstructor() {
		return primaryConstructor;
	}

	public void addTypeParameter(UMLTypeParameter typeParameter) {
		typeParameters.add(typeParameter);
	}

	public String getName() {
		return this.qualifiedName;
	}

	public boolean isTopLevel() {
		return topLevel;
	}

	public void setTopLevel(boolean topLevel) {
		this.topLevel = topLevel;
	}

	public boolean isLocal() {
		return isLocal;
	}

	public void setLocal(boolean isLocal) {
		this.isLocal = isLocal;
	}

	public Visibility getVisibility() {
		return visibility;
	}

	public void setVisibility(Visibility visibility) {
		this.visibility = visibility;
	}

	public boolean isFinal() {
		return isFinal;
	}

	public void setFinal(boolean isFinal) {
		this.isFinal = isFinal;
	}

	public boolean isStatic() {
		return isStatic;
	}

	public void setStatic(boolean isStatic) {
		this.isStatic = isStatic;
	}

	public boolean isStrictfp() {
		return isStrictfp;
	}

	public void setStrictfp(boolean isStrictfp) {
		this.isStrictfp = isStrictfp;
	}

	public boolean isSealed() {
		return isSealed;
	}

	public void setSealed(boolean isSealed) {
		this.isSealed = isSealed;
	}

	public boolean isEnum() {
		return isEnum;
	}

	public void setEnum(boolean isEnum) {
		this.isEnum = isEnum;
	}

	public boolean isAnnotation() {
		return isAnnotation;
	}

	public void setAnnotation(boolean isAnnotation) {
		this.isAnnotation = isAnnotation;
	}

	public boolean isRecord() {
		return isRecord;
	}

	public void setRecord(boolean isRecord) {
		this.isRecord = isRecord;
	}

	public boolean isData() {
		return isData;
	}

	public void setData(boolean isData) {
		this.isData = isData;
	}

	public boolean isInterface() {
		return isInterface;
	}

	public void setInterface(boolean isInterface) {
		this.isInterface = isInterface;
	}

	public boolean isAbstract() {
		return isAbstract;
	}

	public void setAbstract(boolean isAbstract) {
		this.isAbstract = isAbstract;
	}

	public boolean isModule() {
		return isModule;
	}

	public void setModule(boolean isModule) {
		this.isModule = isModule;
	}

	public boolean isObject() {
		return isObject;
	}

	public void setObject(boolean isObject) {
		this.isObject = isObject;
	}

	public boolean isFunctionalInterface() {
		return isFunctionalInterface;
	}

	public void setFunctionalInterface(boolean isFunctionalInterface) {
		this.isFunctionalInterface = isFunctionalInterface;
	}

	public boolean isTypeAlias() {
		return isTypeAlias;
	}

	public void setTypeAlias(boolean isTypeAlias) {
		this.isTypeAlias = isTypeAlias;
	}

	public boolean isStruct() {
		return isStruct;
	}

	public void setStruct(boolean isStruct) {
		this.isStruct = isStruct;
	}

	public boolean isUnion() {
		return isUnion;
	}

	public void setUnion(boolean isUnion) {
		this.isUnion = isUnion;
	}

	public UMLJavadoc getJavadoc() {
		return javadoc;
	}

	public void setJavadoc(UMLJavadoc javadoc) {
		this.javadoc = javadoc;
	}

    public UMLJavadoc getPackageDeclarationJavadoc() {
		return packageDeclarationJavadoc;
	}

	public void setPackageDeclarationJavadoc(UMLJavadoc packageJavadoc) {
		this.packageDeclarationJavadoc = packageJavadoc;
	}

	public List<UMLComment> getPackageDeclarationComments() {
		return packageDeclarationComments;
	}

    public Optional<UMLPackage> getPackageDeclaration() {
		return packageDeclaration;
	}

	public void setPackageDeclaration(UMLPackage packageDeclaration) {
		if(packageDeclaration != null)
			this.packageDeclaration = Optional.of(packageDeclaration);
	}

	public boolean isHeader() {
		return PathFileUtils.isCppHeaderFile(sourceFile);
	}

    public UMLOperation matchOperation(UMLOperation otherOperation) {
    	ListIterator<UMLOperation> operationIt = operations.listIterator();
    	while(operationIt.hasNext()) {
    		UMLOperation operation = operationIt.next();
    		if(operation.getName().equals(otherOperation.getName())) {
    			if(operation.getParameters().size() == otherOperation.getParameters().size()) {
    				boolean match = true;
    				int i = 0;
    				for(UMLParameter parameter : operation.getParameters()) {
    					UMLParameter otherParameter = otherOperation.getParameters().get(i);
    					String thisParameterType = parameter.getType().getClassType();
    					String otherParameterType = otherParameter.getType().getClassType();
    					int thisArrayDimension = parameter.getType().getArrayDimension();
    					int otherArrayDimension = otherParameter.getType().getArrayDimension();
    					String thisParameterTypeComparedString = null;
    	    			if(thisParameterType.contains("."))
    	    				thisParameterTypeComparedString = thisParameterType.substring(thisParameterType.lastIndexOf(".")+1);
    	    			else
    	    				thisParameterTypeComparedString = thisParameterType;
    	    			String otherParameterTypeComparedString = null;
    	    			if(otherParameterType.contains("."))
    	    				otherParameterTypeComparedString = otherParameterType.substring(otherParameterType.lastIndexOf(".")+1);
    	    			else
    	    				otherParameterTypeComparedString = otherParameterType;
    	    			if(!thisParameterTypeComparedString.equals(otherParameterTypeComparedString) || thisArrayDimension != otherArrayDimension) {
    						match = false;
    						break;
    					}
    					i++;
    				}
    				if(match)
    					return operation;
    			}
    		}
    	}
    	return null;
    }

    public boolean hasSameNameAndKind(UMLClass umlClass) {
    	if(!this.name.equals(umlClass.name))
    		return false;
    	if(!hasSameKind(umlClass))
    		return false;
    	return true;
    }

    public boolean hasSameKind(UMLClass umlClass) {
    	//a TypeScript interface and type alias declare the same kind of type, i.e., interface Item { id: string } and type Item = { id: string }
    	boolean interfaceAndTypeAlias = (this.isInterface && umlClass.isTypeAlias) || (this.isTypeAlias && umlClass.isInterface);
    	if(this.isInterface != umlClass.isInterface && !interfaceAndTypeAlias)
    		return false;
    	if(!equalTypeParameters(umlClass))
    		return false;
    	return true;
    }

	private boolean equalTypeParameters(UMLClass umlClass) {
		return this.typeParameters.equals(umlClass.typeParameters) || this.getTypeParameterNames().equals(umlClass.getTypeParameterNames()) ||
				this.renamedParameterizedType(umlClass) || this.renamedTypeParametersInSupertypes(umlClass);
	}

	//the type parameters renamed in the type arguments of the extended types, like in the signatures of the operations,
	//i.e., interface TokenConfigData<T extends TokenDocument> extends DocumentSheetData<T>
	//-> interface TokenConfigData<TDocument extends TokenDocument<Scene | null>> extends DocumentSheetData<TDocument> (pf2e 4a785a63 token-config.d.ts)
	private boolean renamedTypeParametersInSupertypes(UMLClass umlClass) {
		if(this.typeParameters.isEmpty()) {
			return false;
		}
		List<UMLType> supertypes1 = new ArrayList<UMLType>(this.getImplementedInterfaces());
		List<UMLType> supertypes2 = new ArrayList<UMLType>(umlClass.getImplementedInterfaces());
		if(this.getSuperclass() != null && umlClass.getSuperclass() != null) {
			supertypes1.add(this.getSuperclass());
			supertypes2.add(umlClass.getSuperclass());
		}
		for(UMLType supertype1 : supertypes1) {
			if(typeArgumentNames(supertype1).equals(this.getTypeParameterNames())) {
				for(UMLType supertype2 : supertypes2) {
					if(supertype1.getClassType().equals(supertype2.getClassType()) && typeArgumentNames(supertype2).equals(umlClass.getTypeParameterNames())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static List<String> typeArgumentNames(UMLType type) {
		List<String> names = new ArrayList<String>();
		for(UMLType typeArgument : type.getTypeArguments()) {
			names.add(typeArgument.toString());
		}
		return names;
	}

	private boolean renamedParameterizedType(UMLClass umlClass) {
		for(UMLOperation operation1 : this.operations) {
			List<UMLParameter> parameterized1 = operation1.getParameterizedTypesInSignature();
			if(!parameterized1.isEmpty()) {
				for(UMLOperation operation2 : umlClass.operations) {
					if(operation1.equalSignatureWithIdenticalNameIgnoringChangedTypes(operation2)) {
						List<UMLParameter> parameterized2 = operation2.getParameterizedTypesInSignature();
						if(parameterized1.size() == parameterized2.size()) {
							int renamed = 0;
							for(int i=0; i<parameterized1.size(); i++) {
								UMLType type1 = parameterized1.get(i).getType();
								UMLType type2 = parameterized2.get(i).getType();
								if(type1.getTypeArguments().toString().equals(this.typeParameters.toString()) &&
										type2.getTypeArguments().toString().equals(umlClass.typeParameters.toString())) {
									renamed++;
								}
								boolean b1 = this.typeParameters.stream().anyMatch(p -> type1.toString().equals(p.toString()));
								boolean b2 = umlClass.typeParameters.stream().anyMatch(p -> type2.toString().equals(p.toString()));
								if(b1 && b2) {
									renamed++;
								}
							}
							if(renamed == parameterized1.size()) {
								return true;
							}
						}
						break;
					}
				}
			}
		}
		return false;
	}

    public boolean equals(Object o) {
    	if(this == o) {
    		return true;
    	}

    	if(o instanceof UMLClass umlClass) {
    		return equalsIgnoringPreprocessorBranch(umlClass) && Objects.equals(this.preprocessorBranch, umlClass.preprocessorBranch);
    	}
    	return false;
    }

    //the same class, possibly defined in other preprocessor branches, i.e., struct Q {...} of #ifdef X[0] and of #ifdef X[1]
    public boolean equalsIgnoringPreprocessorBranch(UMLClass umlClass) {
    	boolean fileMatch = this.sourceFile.equals(umlClass.sourceFile);
    	//the TypeScript modules whose files change extension are the same module, i.e., src/index.ts -> src/index.tsx (compass 00209272),
    	//and so are the JavaScript modules, unlike a JavaScript module migrated to TypeScript, whose operations gain types
    	if(!this.LANG.equals(umlClass.LANG) || (this.LANG.equals(Constants.TYPESCRIPT) &&
    			PathFileUtils.isJavaScriptFile(this.sourceFile) == PathFileUtils.isJavaScriptFile(umlClass.sourceFile))) {
    		String path1 = PathFileUtils.filePathWithoutExtension(this.getSourceFile());
    		String path2 = PathFileUtils.filePathWithoutExtension(umlClass.getSourceFile());
    		fileMatch = path1.equals(path2);
    	}
    	//a module class is only the module class of the other version, and not a class named after its file, i.e., the module class Axis of Axis.cs
    	//and the class Axis in the global namespace of Axis.cs, moved into namespace DxR (DxR 23ce3772)
    	return this.packageName.equals(umlClass.packageName) && this.name.equals(umlClass.name) && fileMatch && this.conditionallyCreated.equals(umlClass.conditionallyCreated) &&
    			this.isModule == umlClass.isModule;
    }

    //the number of enclosing preprocessor branches the classes have in common, from the outermost one
    public int commonPreprocessorBranches(UMLClass umlClass) {
    	String[] branches1 = preprocessorBranch == null ? new String[0] : preprocessorBranch.split(" > ");
    	String[] branches2 = umlClass.preprocessorBranch == null ? new String[0] : umlClass.preprocessorBranch.split(" > ");
    	int common = 0;
    	while(common < branches1.length && common < branches2.length && branches1[common].equals(branches2[common])) {
    		common++;
    	}
    	return common;
    }

    public int hashCode() {
		final int prime = 31;
		int result = 1;
		result = prime * result + ((packageName == null) ? 0 : packageName.hashCode());
		result = prime * result + ((name == null) ? 0 : name.hashCode());
		result = prime * result + ((sourceFile == null) ? 0 : (LANG.equals(Constants.TYPESCRIPT) ? PathFileUtils.filePathWithoutExtension(sourceFile) : sourceFile).hashCode());
		result = prime * result + conditionallyCreated.hashCode();
		result = prime * result + ((preprocessorBranch == null) ? 0 : preprocessorBranch.hashCode());
		return result;
	}

    public String toString() {
    	return getName();
    }

	public int compareTo(UMLClass umlClass) {
		return this.toString().compareTo(umlClass.toString());
	}

	public double normalizedNameDistance(UMLClass c) {
		String s1 = name.toLowerCase();
		String s2 = c.name.toLowerCase();
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}

	public double normalizedPackageNameDistance(UMLClass c) {
		String s1 = packageName.toLowerCase();
		String s2 = c.packageName.toLowerCase();
		if(s1.length() == 0 && s2.length() == 0) {
			return 0;
		}
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}

	public double normalizedSourceFolderDistance(UMLClass c) {
		String s1 = getSourceFolder().toLowerCase();
		String s2 = c.getSourceFolder().toLowerCase();
		if(s1.isEmpty() && s2.isEmpty()) {
			return 0;
		}
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}

	public boolean isSingleAbstractMethodInterface() {
		return isInterface && operations.size() == 1;
	}

	public boolean isSingleMethodClass() {
		if(!isInterface && !isEnum && !isAnnotation && !isRecord) {
			int counter = 0;
			for(UMLOperation operation : operations) {
				if(!operation.isConstructor()) {
					counter++;
				}
			}
			return counter == 1;
		}
		return false;
	}
}
