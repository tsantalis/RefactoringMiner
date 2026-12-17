package gr.uom.java.xmi;

import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.AnonymousClassDeclarationObject;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.OperationBody;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.diff.StringDistance;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.refactoringminer.util.PathFileUtils;

public class UMLAttribute implements Comparable<UMLAttribute>, Serializable, VariableDeclarationProvider, VariableDeclarationContainer, AnnotationProvider, TypeParameterProvider {
	private LocationInfo locationInfo;
	private LocationInfo fieldDeclarationLocationInfo;
	private String name;
	private UMLType type;
	private Visibility visibility;
	private String className;
	private boolean isFinal;
	private boolean isStatic;
	private boolean isTransient;
	private boolean isVolatile;
	private boolean isInline;
	private boolean isConstexpr;
	//the index of the member of a union type alias declaring the attribute, i.e., 0 for type, connectionInfo and isAutoConnect of
	//type Action = { type: 'attempt-connect'; connectionInfo: ConnectionInfo; isAutoConnect: boolean } | { type: 'connection-attempt-succeeded'; ... }, or -1 outside unions
	private int unionMember = -1;
	private List<UMLTypeParameter> typeParameters;
	private Optional<UMLAnonymousClass> anonymousClassContainer;
	private VariableDeclaration variableDeclaration;
	private List<UMLAnonymousClass> anonymousClassList;
	private UMLJavadoc javadoc;
	private List<UMLComment> comments;
	private volatile Map<String, Set<VariableDeclaration>> variableDeclarationMap;
	private Optional<UMLOperation> customGetter;
	private Optional<UMLOperation> customSetter;
	//whether the attribute is declared as a property, with or without accessor bodies, i.e., public int Count { get; private set; } in C# or val count: Int in Kotlin,
	//and not as a field, which can become the backing field of a same-named property
	private boolean property;
	//the receiver type of a Kotlin extension property, i.e., Int in val Int.dp
	private UMLType receiverType;
	//the branches enclosing a C/C++ or C# field declared in sibling branches of a conditional group, from the outermost one, i.e., #ifdef X[1] > #if Y[0],
	//as for the variants of the operations, so that int size of #ifdef X[0] and long size of #ifdef X[1] are two variants of the field;
	//not part of the identity of the field, since a variant whose sibling is renamed or removed is no longer a variant, and the variants are paired by their closest branches
	private String preprocessorBranch;
	//the branches enclosing a C/C++ field in a conditional group, variant or not, used only to pair the variants by their closest branches,
	//i.e., long size of #ifdef X[1] with long size of #ifdef X[1] when int size of #ifdef X[0] is renamed and long size is no longer a variant
	private String enclosingPreprocessorBranch;
	private final Constants LANG;

	public UMLAttribute(String name, UMLType type, LocationInfo locationInfo, String className) {
		this.locationInfo = locationInfo;
		this.name = name;
		this.type = type;
		this.className = className;
		this.anonymousClassList = new ArrayList<UMLAnonymousClass>();
		this.comments = new ArrayList<UMLComment>();
		this.typeParameters = new ArrayList<UMLTypeParameter>();
		this.customGetter = Optional.empty();
		this.customSetter = Optional.empty();
		this.anonymousClassContainer = Optional.empty();
		this.LANG = PathFileUtils.getLang(locationInfo.getFilePath());
	}

	public Constants getLANG() {
		return LANG;
	}

	public boolean isProperty() {
		return property;
	}

	public void setProperty(boolean property) {
		this.property = property;
	}

	public void setCustomGetter(UMLOperation getter) {
		this.customGetter = Optional.of(getter);
	}

	public void setCustomSetter(UMLOperation setter) {
		this.customSetter = Optional.of(setter);
	}

	public Optional<UMLOperation> getCustomGetter() {
		return customGetter;
	}

	public Optional<UMLOperation> getCustomSetter() {
		return customSetter;
	}

	public LocationInfo getFieldDeclarationLocationInfo() {
		return fieldDeclarationLocationInfo;
	}

	public void setFieldDeclarationLocationInfo(LocationInfo fieldDeclarationLocationInfo) {
		this.fieldDeclarationLocationInfo = fieldDeclarationLocationInfo;
	}

	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	public String getElementType() {
		return "attribute";
	}

	public UMLType getType() {
		return type;
	}

	public UMLType getReceiverType() {
		return receiverType;
	}

	public void setReceiverType(UMLType receiverType) {
		this.receiverType = receiverType;
	}

	public String getPreprocessorBranch() {
		return preprocessorBranch;
	}

	public void setPreprocessorBranch(String preprocessorBranch) {
		this.preprocessorBranch = preprocessorBranch;
	}

	public String getEnclosingPreprocessorBranch() {
		return enclosingPreprocessorBranch != null ? enclosingPreprocessorBranch : preprocessorBranch;
	}

	public void setEnclosingPreprocessorBranch(String enclosingPreprocessorBranch) {
		this.enclosingPreprocessorBranch = enclosingPreprocessorBranch;
	}

	//extension properties with the same name on other receivers are other properties, i.e., val Int.dp and val Float.dp
	private boolean sameReceiver(UMLAttribute attribute) {
		return Objects.equals(this.receiverType, attribute.receiverType);
	}

	public void setType(UMLType type) {
		this.type = type;
	}

	public List<UMLTypeParameter> getTypeParameters() {
		return typeParameters;
	}

	public void addTypeParameter(UMLTypeParameter typeParameter) {
		typeParameters.add(typeParameter);
	}

	public boolean isDeclaredInAnonymousClass() {
		return anonymousClassContainer != null && anonymousClassContainer.isPresent();
	}

	public Optional<UMLAnonymousClass> getAnonymousClassContainer() {
		return anonymousClassContainer;
	}

	public void setAnonymousClassContainer(UMLAnonymousClass anonymousClass) {
		this.anonymousClassContainer = Optional.of(anonymousClass);
	}

	public void addAnonymousClass(UMLAnonymousClass anonymous) {
		this.anonymousClassList.add(anonymous);
	}

	public List<UMLAnonymousClass> getAnonymousClassList() {
		return anonymousClassList;
	}

	public List<VariableDeclaration> getParameterDeclarationList() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			for(LambdaExpressionObject lambda : initializer.getLambdas()) {
				if(match(initializer, lambda)) {
					return lambda.getParameters();
				}
			}
		}
		return Collections.emptyList();
	}

	public List<UMLType> getParameterTypeList() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			for(LambdaExpressionObject lambda : initializer.getLambdas()) {
				if(match(initializer, lambda)) {
					return lambda.getParameterTypeList();
				}
			}
		}
		return Collections.emptyList();
	}

	public List<String> getParameterNameList() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			for(LambdaExpressionObject lambda : initializer.getLambdas()) {
				if(match(initializer, lambda)) {
					return lambda.getParameterNameList();
				}
			}
		}
		return Collections.emptyList();
	}

	public List<UMLParameter> getParametersWithoutReturnType() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			for(LambdaExpressionObject lambda : initializer.getLambdas()) {
				if(match(initializer, lambda)) {
					return lambda.getUmlParameters();
				}
			}
		}
		return Collections.emptyList();
	}

	public int getNumberOfNonVarargsParameters() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			for(LambdaExpressionObject lambda : initializer.getLambdas()) {
				if(match(initializer, lambda)) {
					return lambda.getNumberOfNonVarargsParameters();
				}
			}
		}
		return 0;
	}

	public boolean hasVarargsParameter() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			for(LambdaExpressionObject lambda : initializer.getLambdas()) {
				if(match(initializer, lambda)) {
					return lambda.hasVarargsParameter();
				}
			}
		}
		return false;
	}

	public OperationBody getBody() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			for(LambdaExpressionObject lambda : initializer.getLambdas()) {
				if(match(initializer, lambda)) {
					return lambda.getBody();
				}
			}
		}
		return null;
	}

	public AbstractExpression getDefaultExpression() {
		return null;
	}

	private boolean match(AbstractExpression initializer, LambdaExpressionObject lambda) {
		return lambda.getLocationInfo().getStartLine() == initializer.getLocationInfo().getStartLine() &&
				lambda.getLocationInfo().getEndLine() == initializer.getLocationInfo().getEndLine();
	}

	public List<LambdaExpressionObject> getAllLambdas() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			return initializer.getLambdas();
		}
		return Collections.emptyList();
	}

	public List<AbstractCall> getAllOperationInvocations() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			List<AbstractCall> list = new ArrayList<>(initializer.getMethodInvocations());
			for(LambdaExpressionObject lambda : initializer.getLambdas()) {
				if(lambda.hasCode()) {
					list.addAll(lambda.getAllOperationInvocations());
				}
			}
			for(AnonymousClassDeclarationObject anonymous : initializer.getAnonymousClassDeclarations()) {
				list.addAll(anonymous.getMethodInvocations());
			}
			return list;
		}
		return Collections.emptyList();
	}

	public List<AbstractCall> getAllCreations() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			return new ArrayList<>(initializer.getCreations());
		}
		return Collections.emptyList();
	}

	public List<LeafExpression> getAllStringLiterals() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			return new ArrayList<>(initializer.getStringLiterals());
		}
		return Collections.emptyList();
	}

	public List<String> getAllVariables() {
		AbstractExpression initializer = variableDeclaration.getInitializer();
		if(initializer != null) {
			List<String> variables = new ArrayList<>();
			for(LeafExpression variable : initializer.getVariables()) {
				variables.add(variable.getString());
			}
			return variables;
		}
		return Collections.emptyList();
	}

	public Map<String, Set<VariableDeclaration>> variableDeclarationMap() {
		//build the map before publishing it, because operations are shared between mappers constructed in parallel
		Map<String, Set<VariableDeclaration>> variableDeclarationMap = this.variableDeclarationMap;
		if(variableDeclarationMap == null) {
			variableDeclarationMap = new LinkedHashMap<String, Set<VariableDeclaration>>();
			for(VariableDeclaration declaration : getAllVariableDeclarations()) {
				if(variableDeclarationMap.containsKey(declaration.getVariableName())) {
					variableDeclarationMap.get(declaration.getVariableName()).add(declaration);
				}
				else {
					Set<VariableDeclaration> variableDeclarations = new LinkedHashSet<VariableDeclaration>();
					variableDeclarations.add(declaration);
					variableDeclarationMap.put(declaration.getVariableName(), variableDeclarations);
				}
			}
			this.variableDeclarationMap = variableDeclarationMap;
		}
		return variableDeclarationMap;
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

	public int getUnionMember() {
		return unionMember;
	}

	public void setUnionMember(int unionMember) {
		this.unionMember = unionMember;
	}

	public boolean isStatic() {
		return isStatic;
	}

	public void setStatic(boolean isStatic) {
		this.isStatic = isStatic;
	}

	public boolean isTransient() {
		return isTransient;
	}

	public void setTransient(boolean isTransient) {
		this.isTransient = isTransient;
	}

	public boolean isVolatile() {
		return isVolatile;
	}

	public void setVolatile(boolean isVolatile) {
		this.isVolatile = isVolatile;
	}

	public boolean isInline() {
		return isInline;
	}

	public void setInline(boolean isInline) {
		this.isInline = isInline;
	}

	public boolean isConstexpr() {
		return isConstexpr;
	}

	public void setConstexpr(boolean isConstexpr) {
		this.isConstexpr = isConstexpr;
	}

	public String getNonQualifiedClassName() {
		return className.contains(".") ? className.substring(className.lastIndexOf(".")+1, className.length()) : className;
	}

	public String getClassName() {
		return className;
	}

	public String getName() {
		return name;
	}

	public VariableDeclaration getVariableDeclaration() {
		return variableDeclaration;
	}

	public void setVariableDeclaration(VariableDeclaration variableDeclaration) {
		this.variableDeclaration = variableDeclaration;
	}

	public UMLJavadoc getJavadoc() {
		return javadoc;
	}

	public void setJavadoc(UMLJavadoc javadoc) {
		this.javadoc = javadoc;
	}

	public List<UMLComment> getComments() {
		return comments;
	}

	public List<UMLAnnotation> getAnnotations() {
		return variableDeclaration.getAnnotations();
	}

	public boolean identicalIncludingAnnotation(UMLAttribute attribute) {
		AbstractExpression thisInitializer = this.getVariableDeclaration().getInitializer();
		AbstractExpression otherInitializer = attribute.getVariableDeclaration().getInitializer();
		//ignore type if it is enum constant
		boolean equalType = this instanceof UMLEnumConstant && attribute instanceof UMLEnumConstant ? true : this.type.equals(attribute.type);
		boolean equalQualifiedType = this instanceof UMLEnumConstant && attribute instanceof UMLEnumConstant ? true : this.type.equalsQualified(attribute.type);
		boolean equal = this.name.equals(attribute.name) && equalType && equalQualifiedType &&
				this.visibility.equals(attribute.visibility) && this.getAnnotations().equals(attribute.getAnnotations());
		if(thisInitializer != null && otherInitializer != null) {
			return equal && thisInitializer.getExpression().equals(otherInitializer.getExpression());
		}
		if(thisInitializer == null && otherInitializer == null) {
			return equal;
		}
		return false;
	}

	public boolean renamedWithIdenticalTypeAndInitializer(UMLAttribute attribute) {
		AbstractExpression thisInitializer = this.getVariableDeclaration().getInitializer();
		AbstractExpression otherInitializer = attribute.getVariableDeclaration().getInitializer();
		if(thisInitializer != null && otherInitializer != null && !this.name.equals(attribute.name)) {
			return thisInitializer.getExpression().equals(otherInitializer.getExpression()) && this.type.equals(attribute.type) && this.type.equalsQualified(attribute.type);
		}
		return false;
	}

	public boolean renamedWithIdenticalType(UMLAttribute attribute) {
		if(!this.name.equals(attribute.name)) {
			return this.type.equals(attribute.type) && this.type.equalsQualified(attribute.type);
		}
		return false;
	}

	public boolean equalsIgnoringChangedType(UMLAttribute attribute) {
		if(!sameReceiver(attribute))
			return false;
		if(this.name.equals(attribute.name) && this.type.equals(attribute.type) && this.type.equalsQualified(attribute.type))
			return true;
		if(!this.type.equals(attribute.type) || !this.type.equalsQualified(attribute.type)) {
			boolean equalAnnotations = true;
			if(this instanceof UMLEnumConstant && attribute instanceof UMLEnumConstant) {
				equalAnnotations = this.getAnnotations().equals(attribute.getAnnotations());
			}
			return equalAnnotations && this.name.equals(attribute.name);
		}
		return false;
	}

	public boolean equalsIgnoringChangedTypeWithIdenticalInitializer(UMLAttribute attribute) {
		if(!sameReceiver(attribute))
			return false;
		AbstractExpression expr1 = this.getVariableDeclaration().getInitializer();
		AbstractExpression expr2 = attribute.getVariableDeclaration().getInitializer();
		boolean identicalInitializer = expr1 != null && expr2 != null && expr1.getString().equals(expr2.getString());
		if(identicalInitializer && this.name.equals(attribute.name) && this.type.equals(attribute.type) && this.type.equalsQualified(attribute.type))
			return true;
		if(!this.type.equals(attribute.type) || !this.type.equalsQualified(attribute.type)) {
			boolean equalAnnotations = true;
			if(this instanceof UMLEnumConstant && attribute instanceof UMLEnumConstant) {
				equalAnnotations = this.getAnnotations().equals(attribute.getAnnotations());
			}
			return identicalInitializer && equalAnnotations && this.name.equals(attribute.name);
		}
		return false;
	}

	public boolean equalsIgnoringChangedVisibility(UMLAttribute attribute) {
		if(this.name.equals(attribute.name) && this.type.equals(attribute.type) && sameReceiver(attribute))
			return true;
		return false;
	}

	public boolean equalsIgnoringNameCase(UMLAttribute attribute) {
		return this.name.equalsIgnoreCase(attribute.name) && this.type.equals(attribute.type) && sameReceiver(attribute);
	}

	public CodeRange codeRange() {
		LocationInfo info = getLocationInfo();
		return info.codeRange();
	}

	public boolean equals(Object o) {
		if(this == o) {
    		return true;
    	}
    	
    	if(o instanceof UMLAttribute) {
    		UMLAttribute umlAttribute = (UMLAttribute)o;
    		if(!sameReceiver(umlAttribute))
    			return false;
    		if(this.type == null && umlAttribute.type != null)
    			return false;
    		if(this.type == null && umlAttribute.type == null) {
    			return this.name.equals(umlAttribute.name) &&
    			this.visibility.equals(umlAttribute.visibility);
    		}
    		return this.name.equals(umlAttribute.name) &&
    				this.visibility.equals(umlAttribute.visibility) &&
    				this.type.equals(umlAttribute.type);
    	}
    	return false;
	}

	public boolean equalsQualified(UMLAttribute umlAttribute) {
		if(!sameReceiver(umlAttribute))
			return false;
		if(this.type == null && umlAttribute.type != null)
			return false;
		if(this.type == null && umlAttribute.type == null) {
			return this.name.equals(umlAttribute.name) &&
			this.visibility.equals(umlAttribute.visibility);
		}
		return this.name.equals(umlAttribute.name) &&
				this.visibility.equals(umlAttribute.visibility) &&
				this.type.equalsQualified(umlAttribute.type);
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		if(LANG.equals(Constants.PYTHON) && type.getClassType().equals("Object")) {
			sb.append(name);
			return sb.toString();
		}
		sb.append(visibility);
		sb.append(" ");
		sb.append(name);
		sb.append(" : ");
		sb.append(type);
		return sb.toString();
	}

	public String toQualifiedString() {
		StringBuilder sb = new StringBuilder();
		if(LANG.equals(Constants.PYTHON) && type.getClassType().equals("Object")) {
			sb.append(name);
			return sb.toString();
		}
		if(!(this instanceof UMLEnumConstant)) {
			sb.append(visibility);
			sb.append(" ");
		}
		sb.append(name);
		sb.append(" : ");
		if(this instanceof UMLEnumConstant) {
			String string = type.toString();
			if(string.contains(".")) {
				String suffix = string.substring(string.lastIndexOf(".")+1, string.length());
				sb.append(suffix);
			}
			else {
				sb.append(type);
			}
		}
		else {
			sb.append(type.toQualifiedString());
		}
		return sb.toString();
	}

	public int compareTo(UMLAttribute attribute) {
		return this.toString().compareTo(attribute.toString());
	}

	public double normalizedNameDistance(UMLAttribute attribute) {
		String s1 = getName().toLowerCase();
		String s2 = attribute.getName().toLowerCase();
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}
}
