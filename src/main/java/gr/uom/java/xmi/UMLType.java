package gr.uom.java.xmi;

import gr.uom.java.xmi.decomposition.TypeScriptFlattener;
import gr.uom.java.xmi.decomposition.TypeScriptVisitor;
import gr.uom.java.xmi.decomposition.CppVisitor;

import static gr.uom.java.xmi.decomposition.Visitor.stringify;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.eclipse.cdt.core.dom.ast.IASTExpression;
import org.eclipse.cdt.core.dom.ast.IASTIdExpression;
import org.eclipse.cdt.core.dom.ast.IASTArrayDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTArrayModifier;
import org.eclipse.cdt.core.dom.ast.IASTTypeId;
import org.eclipse.cdt.core.dom.ast.IASTName;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTemplateId;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTypeId;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTDeclarator;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTQualifiedName;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTNameSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTPackExpansionExpression;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTDeclSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTCompositeTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTEnumerationSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTNode;
import org.eclipse.cdt.core.dom.ast.IASTNodeLocation;
import org.eclipse.cdt.core.dom.ast.IASTMacroExpansionLocation;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorMacroDefinition;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorFunctionStyleMacroDefinition;
import org.eclipse.cdt.core.dom.ast.IASTDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTFileLocation;
import org.eclipse.cdt.core.dom.ast.IASTFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTParameterDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTStandardFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTPointerOperator;
import org.eclipse.cdt.core.dom.ast.IASTPointer;
import org.eclipse.cdt.core.dom.ast.ASTSignatureUtil;
import org.eclipse.cdt.core.dom.ast.IASTSimpleDeclSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTNamedTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTElaboratedTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTReferenceOperator;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTCompositeTypeSpecifier.ICPPASTBaseSpecifier;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTDeclarator;
import org.eclipse.jdt.core.dom.AnnotatableType;
import org.eclipse.jdt.core.dom.Annotation;
import org.eclipse.jdt.core.dom.ArrayType;
import org.eclipse.jdt.core.dom.CompilationUnit;
import org.eclipse.jdt.core.dom.Dimension;
import org.eclipse.jdt.core.dom.IntersectionType;
import org.eclipse.jdt.core.dom.Name;
import org.eclipse.jdt.core.dom.NameQualifiedType;
import org.eclipse.jdt.core.dom.ParameterizedType;
import org.eclipse.jdt.core.dom.QualifiedType;
import org.eclipse.jdt.core.dom.Type;
import org.eclipse.jdt.core.dom.UnionType;
import org.eclipse.jdt.core.dom.WildcardType;
import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.lexer.KtTokens;
import org.jetbrains.kotlin.psi.KtAnnotationEntry;
import org.jetbrains.kotlin.psi.KtElement;
import org.jetbrains.kotlin.psi.KtFile;
import org.jetbrains.kotlin.psi.KtFunctionType;
import org.jetbrains.kotlin.psi.KtIntersectionType;
import org.jetbrains.kotlin.psi.KtModifierList;
import org.jetbrains.kotlin.psi.KtNullableType;
import org.jetbrains.kotlin.psi.KtParameter;
import org.jetbrains.kotlin.psi.KtTypeProjection;
import org.jetbrains.kotlin.psi.KtTypeReference;
import org.jetbrains.kotlin.psi.KtUserType;
import org.refactoringminer.util.PathFileUtils;

import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdent;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstIdentName;
import com.caoccao.javet.swc4j.ast.expr.Swc4jAstMemberExpr;
import com.caoccao.javet.swc4j.ast.expr.lit.Swc4jAstStr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAst;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstExpr;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsEntityName;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsFnParam;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsType;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsTypeElement;
import com.caoccao.javet.swc4j.ast.interfaces.ISwc4jAstTsTypeQueryExpr;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstArrayPat;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstBindingIdent;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstObjectPat;
import com.caoccao.javet.swc4j.ast.pat.Swc4jAstRestPat;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsArrayType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsCallSignatureDecl;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsConditionalType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsConstructSignatureDecl;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsConstructorType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsExprWithTypeArgs;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsFnType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsImportType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsIndexedAccessType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsIndexSignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsInferType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsIntersectionType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsKeywordType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsLitType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsMappedType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTplLitType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsMethodSignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsOptionalType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsParenthesizedType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsPropertySignature;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsRestType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsThisType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsQualifiedName;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTupleElement;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTupleType;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeAnn;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeLit;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeOperator;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeParamInstantiation;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypePredicate;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeQuery;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsTypeRef;
import com.caoccao.javet.swc4j.ast.ts.Swc4jAstTsUnionType;
import com.caoccao.javet.swc4j.span.Swc4jSpan;

import extension.ast.node.LangType;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.ast.RustAst;
import gr.uom.java.xmi.ListCompositeType.Kind;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.RustFlattener;
import gr.uom.java.xmi.diff.CodeRange;
import gr.uom.java.xmi.diff.StringDistance;
import gr.uom.java.xmi.diff.UMLTypeParameterDiff;

public abstract class UMLType implements Serializable, AnnotationProvider {
	//the language of the type, or null for the types other than a LeafType of the languages whose operators are not modelled yet
	protected final Constants LANG;
	private LocationInfo locationInfo;
	//the operators applied on this type, from the outermost to the innermost one, in an immutable list, which is shared with the clones of the type
	private List<TypeOperator> operators = Collections.emptyList();
	private boolean parameterized;
	//most types have no type arguments or annotations, the lists are created on the first element (Issue #1220)
	private List<UMLType> typeArguments = Collections.emptyList();
	protected List<UMLAnnotation> annotations = Collections.emptyList();

	protected UMLType() {
		this(null);
	}

	protected UMLType(Constants LANG) {
		this.LANG = LANG;
	}

	public Constants getLANG() {
		return LANG;
	}

	public LocationInfo getLocationInfo() {
		return locationInfo;
	}

	public int getArrayDimension() {
		int arrayDimension = 0;
		for(int i=0; i<operators.size(); i++) {
			if(operators.get(i).kind() == TypeOperator.Kind.ARRAY) {
				arrayDimension++;
			}
		}
		return arrayDimension;
	}

	public List<TypeOperator> getOperators() {
		return operators;
	}

	//applies an operator on this type together with its current operators
	void applyOperator(TypeOperator operator) {
		List<TypeOperator> list = new ArrayList<>(operators.size() + 1);
		list.add(operator);
		list.addAll(operators);
		operators = List.copyOf(list);
	}

	private void addArrayDimensions(int dimensions) {
		for(int i=0; i<dimensions; i++) {
			applyOperator(TypeOperator.ARRAY_DIMENSION);
		}
	}

	public void addTypeArgument(UMLType typeArgument) {
		if(typeArguments.isEmpty()) {
			typeArguments = new ArrayList<>();
		}
		typeArguments.add(typeArgument);
	}

	protected void addAnnotation(UMLAnnotation annotation) {
		if(annotations.isEmpty()) {
			annotations = new ArrayList<>();
		}
		annotations.add(annotation);
	}

	public List<UMLType> getTypeArguments() {
		return typeArguments;
	}

	public List<UMLAnnotation> getAnnotations() {
		return annotations;
	}

	public CodeRange codeRange() {
		return locationInfo.codeRange();
	}

	public void setVarargs() {
		addArrayDimensions(1);
	}

	public boolean isNullable() {
		return operators.stream().anyMatch(operator -> operator.kind() == TypeOperator.Kind.NULLABLE);
	}

	public String typeArgumentsToString() {
		boolean isPython = LANG == Constants.PYTHON;
		String openingTag = isPython ? "[" : "<";
		String closingTag = isPython ? "]" : ">";
		StringBuilder sb = new StringBuilder();
		if(typeArguments.isEmpty()) {
			if(parameterized) {
				sb.append(openingTag + closingTag);
			}
		}
		else {
			sb.append(openingTag);
			for(int i = 0; i < typeArguments.size(); i++) {
				sb.append(typeArguments.get(i).toQualifiedString());
				if(i < typeArguments.size() - 1)
					sb.append(LANG == Constants.RUST || LANG == Constants.CPP ? ", " : ",");
			}
			sb.append(closingTag);
		}
		return sb.toString();
	}

	/**
	 * @param type the text of this type without its operators
	 * @return the text with the operators around it, i.e., &[&str] for str in Rust
	 */
	protected String withOperators(String type) {
		if(LANG == Constants.CSHARP || LANG == Constants.CPP || LANG == Constants.KOTLIN || LANG == Constants.TYPESCRIPT) {
			return withOperatorsAfter(type);
		}
		//several bounds are parenthesized after a reference or a pointer, i.e., &(dyn Read + Send)
		boolean bounds = isListOfBounds();
		for(int i=operators.size()-1; i>=0; i--) {
			TypeOperator operator = operators.get(i);
			switch(operator.kind()) {
				case ARRAY -> type = "[" + type + operator.text().substring(1);
				case REFERENCE, POINTER -> type = operator.text() + (bounds ? "(" + type + ")" : type);
				default -> type = operator.text() + type;
			}
			bounds = bounds && operator.kind() == TypeOperator.Kind.QUALIFIER;
		}
		return type;
	}

	//the C#, C++, Kotlin and TypeScript operators are written after the type, except for the keywords before it, i.e., ref int[] and const A&, but A const& in C++
	private String withOperatorsAfter(String type) {
		boolean parenthesized = parenthesizedBeforeOperator();
		for(int i=operators.size()-1; i>=0; i--) {
			TypeOperator operator = operators.get(i);
			if(operator.isPrefix()) {
				//i.e., keyof (A|B) and (keyof A)[] in TypeScript, but suspend (A) -> B in Kotlin
				boolean keyword = LANG == Constants.TYPESCRIPT && operator.text().endsWith(" ");
				type = operator.text() + (parenthesized && keyword ? "(" + type + ")" : type);
				parenthesized = parenthesized || keyword;
			}
			else {
				type = (parenthesized ? "(" + type + ")" : type) + operator.text();
				parenthesized = false;
			}
		}
		return type;
	}

	boolean isListOfBounds() {
		return false;
	}

	//i.e., the Kotlin (suspend (A) -> B)? and the TypeScript (A|B)[]
	boolean parenthesizedBeforeOperator() {
		return false;
	}

	//the operators around the bounds are only keywords, i.e., dyn Read + Send, but not &(dyn Read + Send)
	boolean printedAsListOfBounds() {
		return isListOfBounds() && operators.stream().allMatch(operator -> operator.kind() == TypeOperator.Kind.QUALIFIER);
	}

	protected String typeArgumentsAndArrayDimensionToString() {
		StringBuilder sb = new StringBuilder();
		if(isParameterized())
			sb.append(typeArgumentsToString());
		for(int i=0; i<getArrayDimension(); i++) {
			for(int j=0; j<annotations.size(); j++) {
				if(i == j) {
					sb.append(" " + annotations.get(j) + " ");
				}
			}
			sb.append("[]");
		}
		return sb.toString();
	}

	private boolean equalTypeArguments(UMLType type) {
		String thisTypeArguments = this.typeArgumentsToString();
		String otherTypeArguments = type.typeArgumentsToString();
		if((thisTypeArguments.equals("<?>") && otherTypeArguments.startsWith("<? ")) ||
				(thisTypeArguments.startsWith("<? ") && otherTypeArguments.equals("<?>"))) {
			return true;
		}
		if((thisTypeArguments.equals("<Object>") && otherTypeArguments.contains("<Object>")) ||
				(otherTypeArguments.equals("<Object>") && thisTypeArguments.contains("<Object>"))) {
			return true;
		}
		if(this.typeArguments.size() != type.typeArguments.size()) {
			return false;
		}
		for(int i=0; i<this.typeArguments.size(); i++) {
			UMLType thisComponent = this.typeArguments.get(i);
			UMLType otherComponent = type.typeArguments.get(i);
			if(!thisComponent.equals(otherComponent)) {
				return false;
			}
		}
		return true;
	}

	protected boolean equalTypeArgumentsAndArrayDimension(UMLType typeObject) {
		if(!this.isParameterized() && !typeObject.isParameterized())
			return this.equalOperatorsForMatching(typeObject) && this.annotations.equals(typeObject.annotations);
		else if(this.isParameterized() && typeObject.isParameterized())
			return equalTypeArguments(typeObject) && this.equalOperatorsForMatching(typeObject) && this.annotations.equals(typeObject.annotations);
		else if(this.isParameterized() != typeObject.isParameterized())
			return equalTypeArguments(typeObject) && this.equalOperatorsForMatching(typeObject) && this.annotations.equals(typeObject.annotations);
		return false;
	}

	protected boolean equalTypeArgumentsAndArrayDimensionForSubType(UMLType typeObject) {
		if(!this.isParameterized() && !typeObject.isParameterized())
			return this.equalOperatorsForMatching(typeObject) && this.annotations.equals(typeObject.annotations);
		else if(this.isParameterized() && typeObject.isParameterized())
			return equalTypeArguments(typeObject) && this.equalOperatorsForMatching(typeObject) && this.annotations.equals(typeObject.annotations);
		else if(this.isParameterized() && this.typeArgumentsToString().equals("<?>") && !typeObject.isParameterized())
			return this.equalOperatorsForMatching(typeObject) && this.annotations.equals(typeObject.annotations);
		else if(!this.isParameterized() && typeObject.isParameterized() && typeObject.typeArgumentsToString().equals("<?>"))
			return this.equalOperatorsForMatching(typeObject) && this.annotations.equals(typeObject.annotations);
		return false;
	}

	public boolean containsTypeArgument(String type) {
		for(UMLType typeArgument : typeArguments) {
			if(typeArgument.toString().equals(type)) {
				return true;
			}
		}
		return false;
	}

	public boolean isParameterized() {
		return typeArguments.size() > 0 || parameterized;
	}

	public abstract boolean equals(Object o);
	public abstract int hashCode();
	public abstract String toString();
	public abstract String toQualifiedString();
	public abstract String getClassType();

	//the class named by the type
	public String getReferencedClassType() {
		return getClassType();
	}

	public boolean equalsQualified(UMLType type) {
		if(this.getClass() == type.getClass()) {
			return this.equals(type);
		}
		return false;
	}
	/**
	 * Whether this type did not change to the given one. In contrast to {@link #equalsQualified(UMLType)}, which is meant for matching,
	 * it also compares the operators that are not part of equality, i.e., ? in String?, in all parts of the types.
	 */
	public boolean unchanged(UMLType type) {
		return equalsQualified(type) && equalOperators(type);
	}

	//the operators of two languages are not comparable, i.e., the Java String corresponds to both String and String? in Kotlin
	public boolean equalOperators(UMLType type) {
		if(this.getClass() != type.getClass() || !sameLanguage(type)) {
			return true;
		}
		//in their order, i.e., string?[] is not string[]? in C#
		if(operators.size() != type.operators.size()) {
			return false;
		}
		for(int i=0; i<operators.size(); i++) {
			if(!operators.get(i).sameOperator(type.operators.get(i))) {
				return false;
			}
		}
		List<UMLType> thisComponents = this.components();
		List<UMLType> otherComponents = type.components();
		//the equal types with a different number of components have no corresponding components, i.e., List<?> and List
		if(thisComponents.size() == otherComponents.size()) {
			for(int i=0; i<thisComponents.size(); i++) {
				if(!thisComponents.get(i).equalOperators(otherComponents.get(i))) {
					return false;
				}
			}
		}
		return true;
	}

	//whether the operators applied on the two types themselves, which are part of equality, are the same and in the same order
	protected boolean equalOperatorsForMatching(UMLType type) {
		if(operators.isEmpty() && type.operators.isEmpty()) {
			return true;
		}
		int i = nextOperatorOfEquality(0), j = type.nextOperatorOfEquality(0);
		while(i < operators.size() && j < type.operators.size()) {
			if(!operators.get(i).sameOperator(type.operators.get(j))) {
				return false;
			}
			i = nextOperatorOfEquality(i + 1);
			j = type.nextOperatorOfEquality(j + 1);
		}
		return i == operators.size() && j == type.operators.size();
	}

	//whether the two types are written in the same way; the operators that only one of two languages has are ignored, i.e., the Java String and the Kotlin String?
	public boolean equalText(UMLType type) {
		return toString().equals(type.toString()) || (!sameLanguage(type) && equalNames(type));
	}

	private boolean equalNames(UMLType type) {
		//the Java MockResponse.Builder is a LeafType, and the Kotlin one is a CompositeType
		if(this.getClass() != type.getClass()) {
			return equals(type);
		}
		List<UMLType> thisComponents = this.components();
		List<UMLType> otherComponents = type.components();
		if(!getClassType().equals(type.getClassType()) || getArrayDimension() != type.getArrayDimension() || thisComponents.size() != otherComponents.size()) {
			return false;
		}
		for(int i=0; i<thisComponents.size(); i++) {
			if(!thisComponents.get(i).equalNames(otherComponents.get(i))) {
				return false;
			}
		}
		return true;
	}

	private int nextOperatorOfEquality(int index) {
		while(index < operators.size() && !operators.get(index).kind().isPartOfEquality()) {
			index++;
		}
		return index;
	}

	private boolean sameLanguage(UMLType type) {
		return this.LANG == null || type.LANG == null || this.LANG.equals(type.LANG);
	}

	//the type is left to be inferred, either without a written type, or with a keyword in its place, i.e., var in Java and C#, and auto in C++
	public boolean isInferred() {
		return false;
	}

	//no type is written on both sides, with the same operators, i.e., var x and x -> ... in C#, but not auto and const auto& in C++
	public boolean bothInferred(UMLType type) {
		return isInferred() && type.isInferred() && equalOperators(type);
	}

	//the types this type consists of, in the order they are written
	protected List<UMLType> components() {
		return typeArguments;
	}

	//whether this type is the type with the given name, or one of the types it consists of is, i.e., Vec<T> consists of T
	public boolean consistsOf(String typeName) {
		if(getClassType().equals(typeName)) {
			return true;
		}
		for(UMLType component : components()) {
			if(component.consistsOf(typeName)) {
				return true;
			}
		}
		return false;
	}

	public boolean equalsWithSubType(UMLType type) {
		if(this.getClass() == type.getClass()) {
			return this.equals(type);
		}
		return false;
	}
	public boolean equalClassType(UMLType type) {
		if(this.getClass() == type.getClass()) {
			return this.equals(type);
		}
		return false;
	}
	public boolean pluralClassType(UMLType type) {
		if(this.getClass() == type.getClass()) {
			return this.equals(type);
		}
		return false;
	}
	public boolean compatibleTypes(UMLType type) {
		if(this.getClass() == type.getClass()) {
			return this.equals(type);
		}
		return false;
	}

	public double normalizedNameDistance(UMLType type) {
		String s1 = this.toString();
		String s2 = type.toString();
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}

	/**
	 * This method should be used only to generate types that do not correspond to an actual program element in the source code, i.e., the inferred type of an argument.
	 * It parses the text of the type, and the type has no LocationInfo. The types in the source code are created from their nodes.
	 */
	public static LeafType syntheticType(String text, Constants LANG) {
		int arrayDimension = 0;
		while(text.endsWith("[]")) {
			text = text.substring(0, text.length() - 2);
			arrayDimension++;
		}
		String name = text;
		List<UMLType> typeArguments = Collections.emptyList();
		int start = text.indexOf('<');
		int end = text.lastIndexOf('>');
		boolean parameterized = start != -1 && start < end && !text.contains(">=") && !text.contains("<=");
		if(parameterized) {
			List<String> arguments = splitTypeArguments(text.substring(start + 1, end));
			//the first and the last tag do not enclose the same type arguments, i.e., A<B>.C<D>
			parameterized = arguments != null;
			if(parameterized) {
				name = text.substring(0, start);
				typeArguments = new ArrayList<>();
				for(String argument : arguments) {
					typeArguments.add(syntheticType(argument, LANG));
				}
			}
		}
		UMLType type = new LeafType(name, LANG);
		type.addArrayDimensions(arrayDimension);
		type.typeArguments = typeArguments;
		type.parameterized = parameterized;
		return (LeafType)type;
	}

	//the type arguments separated by the commas outside of nested type arguments, or null if a closing tag comes before its opening tag
	private static List<String> splitTypeArguments(String text) {
		List<String> arguments = new ArrayList<>();
		int depth = 0;
		int start = 0;
		for(int i=0; i<text.length(); i++) {
			char c = text.charAt(i);
			if(c == '<') {
				depth++;
			}
			//the arrow of a function type is not a closing tag, i.e., (A) -> B
			else if(c == '>' && !(i > 0 && (text.charAt(i-1) == '-' || text.charAt(i-1) == '=')) && --depth < 0) {
				return null;
			}
			else if(c == ',' && depth == 0 && i > start) {
				arguments.add(text.substring(start, i));
				start = i + 1;
			}
		}
		if(start < text.length()) {
			arguments.add(text.substring(start));
		}
		return arguments;
	}

	/**
	 * @return the type of a declaration without a written type, located at the declaration
	 */
	public static UMLType inferredType(LocationInfo location) {
		UMLType type = new InferredType();
		type.locationInfo = location;
		return type;
	}

	/**
	 * @return the type with the given name, which is written as a name, and not as a type, in the source code, i.e., the class of a creation in Python and Kotlin
	 */
	public static LeafType namedType(String name, LocationInfo location, Constants LANG) {
		UMLType type = new LeafType(name, LANG);
		type.locationInfo = location;
		return (LeafType)type;
	}

	/**
	 * @return the type of a Rust type node, built from its nodes, and located on them. A type inside operators has them in its list of operators,
	 * i.e., Vec with the type argument u8 and the operators & and [] for &[Vec<u8>], and the locations of these operators are &[Vec<u8>] and [Vec<u8>].
	 */
	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, RustAst.Type type) {
		if(type instanceof RustAst.RefType reference && reference.ty() != null) {
			String operator = "&" + (reference.lifetime() != null ? rustText(reference.lifetime().syntax(), fileContent) + " " : "") + (reference.mutToken() != null ? "mut " : "");
			return rustOperator(sourceFolder, filePath, fileContent, reference.ty(), TypeOperator.Kind.REFERENCE, operator, type);
		}
		else if(type instanceof RustAst.PtrType pointer && pointer.ty() != null) {
			return rustOperator(sourceFolder, filePath, fileContent, pointer.ty(), TypeOperator.Kind.POINTER, pointer.mutToken() != null ? "*mut " : "*const ", type);
		}
		else if(type instanceof RustAst.SliceType slice && slice.ty() != null) {
			return rustOperator(sourceFolder, filePath, fileContent, slice.ty(), TypeOperator.Kind.ARRAY, "[]", type);
		}
		else if(type instanceof RustAst.ArrayType array && array.ty() != null) {
			String length = array.constArg() != null ? rustText(array.constArg().syntax(), fileContent) : "";
			return rustOperator(sourceFolder, filePath, fileContent, array.ty(), TypeOperator.Kind.ARRAY, "[; " + length + "]", type);
		}
		else if(type instanceof RustAst.ForType forType && forType.ty() != null && forType.forBinder() != null) {
			String operator = rustText(forType.forBinder().syntax(), fileContent) + " ";
			return rustOperator(sourceFolder, filePath, fileContent, forType.ty(), TypeOperator.Kind.QUALIFIER, operator, type);
		}
		else if(type instanceof RustAst.ParenType parenthesized && parenthesized.ty() != null) {
			UMLType umlType = extractTypeObject(sourceFolder, filePath, fileContent, parenthesized.ty());
			umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, type.syntax());
			return umlType;
		}
		else if(type instanceof RustAst.DynTraitType dynType && dynType.typeBoundList() != null) {
			return rustBounds(sourceFolder, filePath, fileContent, dynType.typeBoundList(), dynType.dynToken() != null ? "dyn " : null, type);
		}
		else if(type instanceof RustAst.ImplTraitType implType && implType.typeBoundList() != null) {
			return rustBounds(sourceFolder, filePath, fileContent, implType.typeBoundList(), "impl ", type);
		}
		//the unit type () is a name, like void in other languages
		else if(type instanceof RustAst.TupleType tuple && !tuple.fields().isEmpty()) {
			List<UMLType> types = new ArrayList<>();
			for(RustAst.Type field : tuple.fields()) {
				types.add(extractTypeObject(sourceFolder, filePath, fileContent, field));
			}
			UMLType umlType = new ListCompositeType(types, Kind.TUPLE, Constants.RUST);
			umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, type.syntax());
			return umlType;
		}
		else if(type instanceof RustAst.FnPtrType function && function.paramList() != null) {
			List<UMLType> parameterTypes = new ArrayList<>();
			for(RustAst.Param param : function.paramList().params()) {
				if(param.ty() == null) {
					parameterTypes.add(rustName(sourceFolder, filePath, fileContent, param.syntax()));
				}
				else {
					UMLType parameterType = extractTypeObject(sourceFolder, filePath, fileContent, param.ty());
					parameterTypes.add(param.pat() == null ? parameterType :
						rustNamedType(sourceFolder, filePath, fileContent, rustText(param.pat().syntax(), fileContent), ": ", parameterType, param.syntax()));
				}
			}
			//the keywords before the parameters, i.e., unsafe extern "C" fn
			String text = rustText(type.syntax(), fileContent);
			return rustFunction(sourceFolder, filePath, fileContent, text.substring(0, text.indexOf('(')), parameterTypes, function.retType(), type.syntax());
		}
		else if(type instanceof RustAst.PathType pathType && pathType.path() != null) {
			return extractTypeObject(sourceFolder, filePath, fileContent, pathType.path());
		}
		return rustName(sourceFolder, filePath, fileContent, type.syntax());
	}

	/**
	 * @return the type named by a Rust path, i.e., HashMap with the type arguments K and V for std::collections::HashMap<K, V>, the composite type of Vec<T> and Item for Vec<T>::Item,
	 * and the function type named Fn for Fn(A) -> B; a path with a qualified type, i.e., <T as Iterator>::Item, is one name
	 */
	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, RustAst.Path path) {
		RustAst.PathSegment segment = path.segment();
		if(segment == null || segment.nameRef() == null || segment.returnTypeSyntax() != null) {
			return rustName(sourceFolder, filePath, fileContent, path.syntax());
		}
		UMLType qualifierType = null;
		String prefix = "";
		if(path.qualifier() != null) {
			qualifierType = extractTypeObject(sourceFolder, filePath, fileContent, path.qualifier());
			if(!(qualifierType instanceof LeafType || qualifierType instanceof CompositeType) || qualifierType.getClassType().startsWith("<")) {
				return rustName(sourceFolder, filePath, fileContent, path.syntax());
			}
			if(qualifierType instanceof LeafType && !qualifierType.isParameterized()) {
				prefix = qualifierType.getClassType() + ".";
				qualifierType = null;
			}
		}
		//a path from the root, i.e., ::std::vec::Vec
		else if(segment.coloncolonToken() != null) {
			prefix = ".";
		}
		String name = prefix + rustText(segment.nameRef().syntax(), fileContent);
		if(segment.parenthesizedArgList() != null) {
			if(qualifierType != null) {
				return rustName(sourceFolder, filePath, fileContent, path.syntax());
			}
			List<UMLType> parameterTypes = new ArrayList<>();
			for(RustAst.TypeArg typeArg : segment.parenthesizedArgList().typeArgs()) {
				parameterTypes.add(extractTypeObject(sourceFolder, filePath, fileContent, typeArg.ty()));
			}
			return rustFunction(sourceFolder, filePath, fileContent, name, parameterTypes, segment.retType(), path.syntax());
		}
		LeafType leafType = new LeafType(name, Constants.RUST);
		if(segment.genericArgList() != null) {
			UMLType parameterizedType = leafType;
			parameterizedType.parameterized = true;
			for(RustAst.GenericArg argument : segment.genericArgList().genericArgs()) {
				leafType.addTypeArgument(rustTypeArgument(sourceFolder, filePath, fileContent, argument));
			}
		}
		UMLType umlType = leafType;
		if(qualifierType != null) {
			umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, segment.syntax());
			umlType = new CompositeType(qualifierType, leafType, Constants.RUST);
		}
		umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, path.syntax());
		return umlType;
	}

	private static UMLType rustTypeArgument(String sourceFolder, String filePath, String fileContent, RustAst.GenericArg argument) {
		if(argument instanceof RustAst.TypeArg typeArg && typeArg.ty() != null) {
			return extractTypeObject(sourceFolder, filePath, fileContent, typeArg.ty());
		}
		//an associated type, i.e., Item = u8 or Item: Display; one with parameters of its own, i.e., Item<'a> = &'a u8, is one name
		if(argument instanceof RustAst.AssocTypeArg associatedType && associatedType.nameRef() != null) {
			String name = rustText(associatedType.nameRef().syntax(), fileContent);
			String text = rustText(argument.syntax(), fileContent);
			if(associatedType.ty() != null && text.startsWith(name + " = ")) {
				return rustNamedType(sourceFolder, filePath, fileContent, name, " = ", extractTypeObject(sourceFolder, filePath, fileContent, associatedType.ty()), argument.syntax());
			}
			if(associatedType.typeBoundList() != null && text.startsWith(name + ": ")) {
				return rustNamedType(sourceFolder, filePath, fileContent, name, ": ", extractTypeObject(sourceFolder, filePath, fileContent, associatedType.typeBoundList()), argument.syntax());
			}
		}
		return rustName(sourceFolder, filePath, fileContent, argument.syntax());
	}

	/**
	 * @return the type of a list of Rust bounds, i.e., Clone + Send, which is the bound itself, if there is only one
	 */
	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, RustAst.TypeBoundList bounds) {
		return rustBounds(sourceFolder, filePath, fileContent, bounds, null, bounds);
	}

	private static UMLType rustBounds(String sourceFolder, String filePath, String fileContent, RustAst.TypeBoundList bounds, String keyword, RustAst.AstNode node) {
		List<UMLType> types = new ArrayList<>();
		for(RustAst.TypeBound bound : bounds.bounds()) {
			types.add(extractTypeObject(sourceFolder, filePath, fileContent, bound));
		}
		UMLType umlType = types.size() == 1 ? types.get(0) : new ListCompositeType(types, Kind.INTERSECTION, Constants.RUST);
		umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, node.syntax());
		if(keyword != null) {
			umlType.applyOperator(new TypeOperator(TypeOperator.Kind.QUALIFIER, keyword, umlType.locationInfo));
		}
		return umlType;
	}

	/**
	 * @return the type of a Rust bound with its modifiers, i.e., Sized with the operator ? for ?Sized, or the name of a lifetime, i.e., 'a
	 */
	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, RustAst.TypeBound bound) {
		if(bound.ty() == null) {
			return rustName(sourceFolder, filePath, fileContent, bound.syntax());
		}
		StringBuilder modifiers = new StringBuilder();
		if(bound.forBinder() != null) {
			modifiers.append(rustText(bound.forBinder().syntax(), fileContent)).append(" ");
		}
		if(bound.constToken() != null) {
			modifiers.append(bound.tildeToken() != null ? "~const " : bound.lBrackToken() != null ? "[const] " : "const ");
		}
		if(bound.asyncToken() != null) {
			modifiers.append("async ");
		}
		if(bound.questionMarkToken() != null) {
			modifiers.append("?");
		}
		if(modifiers.isEmpty()) {
			return extractTypeObject(sourceFolder, filePath, fileContent, bound.ty());
		}
		return rustOperator(sourceFolder, filePath, fileContent, bound.ty(), TypeOperator.Kind.QUALIFIER, modifiers.toString(), bound);
	}

	private static UMLType rustOperator(String sourceFolder, String filePath, String fileContent, RustAst.Type type, TypeOperator.Kind kind, String text, RustAst.AstNode node) {
		UMLType umlType = extractTypeObject(sourceFolder, filePath, fileContent, type);
		umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, node.syntax());
		umlType.applyOperator(new TypeOperator(kind, text, umlType.locationInfo));
		return umlType;
	}

	private static UMLType rustFunction(String sourceFolder, String filePath, String fileContent, String name, List<UMLType> parameterTypes, RustAst.RetType retType, RustSyntaxNode node) {
		UMLType returnType = retType != null && retType.ty() != null ? extractTypeObject(sourceFolder, filePath, fileContent, retType.ty()) : null;
		UMLType umlType = new FunctionType(name, returnType, parameterTypes, Constants.RUST);
		umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, node);
		return umlType;
	}

	private static UMLType rustNamedType(String sourceFolder, String filePath, String fileContent, String name, String separator, UMLType type, RustSyntaxNode node) {
		UMLType umlType = new NamedType(name, separator, type, Constants.RUST);
		umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, node);
		return umlType;
	}

	private static UMLType rustName(String sourceFolder, String filePath, String fileContent, RustSyntaxNode node) {
		UMLType umlType = new LeafType(rustText(node, fileContent), Constants.RUST);
		umlType.locationInfo = rustLocation(sourceFolder, filePath, fileContent, node);
		return umlType;
	}

	private static LocationInfo rustLocation(String sourceFolder, String filePath, String fileContent, RustSyntaxNode node) {
		return new LocationInfo(sourceFolder, filePath, node, CodeElementType.TYPE, fileContent);
	}

	//the canonical text of a node inside a type, with . for ::
	private static String rustText(RustSyntaxNode node, String fileContent) {
		return RustFlattener.flatten(node, fileContent).replace("::", ".");
	}

	/**
	 * @return the type of a type node of the Lang AST, with the locations of the types it consists of
	 */
	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, LangType type) {
		Constants LANG = PathFileUtils.getLang(filePath);
		LocationInfo location = type.position() == null ? null : new LocationInfo(sourceFolder, filePath, type.position().getStartChar(),
				type.position().getEndChar() + 1 - type.position().getStartChar(), type.position().getEndChar() + 1, CodeElementType.TYPE, fileContent);
		List<UMLType> components = new ArrayList<>();
		for(LangType component : type.components()) {
			components.add(extractTypeObject(sourceFolder, filePath, fileContent, component));
		}
		UMLType umlType;
		switch(type.kind()) {
			case UNION -> umlType = new ListCompositeType(components, Kind.UNION, LANG);
			case LIST -> umlType = new ListCompositeType(components, Kind.TUPLE, LANG);
			case NAMED_ELEMENT -> umlType = new NamedType(type.name(), " ", components.get(0), LANG);
			case NESTED -> umlType = new CompositeType(components.get(0), (LeafType)components.get(1), LANG);
			case ARRAY, NULLABLE, POINTER, QUALIFIER -> {
				umlType = components.get(0);
				umlType.applyOperator(new TypeOperator(TypeOperator.Kind.valueOf(type.kind().name()), type.name(), location));
			}
			default -> {
				umlType = new LeafType(type.name(), LANG);
				components.forEach(umlType::addTypeArgument);
			}
		}
		umlType.locationInfo = location;
		return umlType;
	}

	/**
	 * Use this method to generate a type for a Java program element present in the source code.
	 * @param cu
	 * @param sourceFolder
	 * @param filePath
	 * @param type
	 * @param extraDimensions
	 * @param javaFileContent
	 * @return
	 */
	public static UMLType extractTypeObject(CompilationUnit cu, String sourceFolder, String filePath, Type type, int extraDimensions, String javaFileContent) {
		UMLType umlType = extractTypeObject(cu, sourceFolder, filePath, type, javaFileContent);
		umlType.locationInfo = new LocationInfo(cu, sourceFolder, filePath, type, CodeElementType.TYPE);
		umlType.addArrayDimensions(extraDimensions);
		return umlType;
	}

	//the name of a part of a qualified type, i.e., B in A<X>.B
	private static LeafType extractTypeObject(CompilationUnit cu, String sourceFolder, String filePath, Name name) {
		LeafType leafType = new LeafType(name.getFullyQualifiedName(), PathFileUtils.getLang(filePath));
		((UMLType)leafType).locationInfo = new LocationInfo(cu, sourceFolder, filePath, name, CodeElementType.TYPE);
		return leafType;
	}

	private static UMLType extractTypeObject(CompilationUnit cu, String sourceFolder, String filePath, Type type, String javaFileContent) {
		if(type.isPrimitiveType() || type.isSimpleType()) {
			LeafType leafType = new LeafType(stringify(type), PathFileUtils.getLang(filePath));
			AnnotatableType annotatableType = (AnnotatableType)type;
			List<Annotation> annotations = annotatableType.annotations();
			for(Annotation annotation : annotations) {
				leafType.addAnnotation(new UMLAnnotation(cu, sourceFolder, filePath, annotation, javaFileContent));
			}
			return leafType;
		}
		else if(type instanceof QualifiedType) {
			QualifiedType qualified = (QualifiedType)type;
			UMLType leftType = extractTypeObject(cu, sourceFolder, filePath, qualified.getQualifier(), 0, javaFileContent);
			LeafType rightType = extractTypeObject(cu, sourceFolder, filePath, qualified.getName());
			AnnotatableType annotatableType = (AnnotatableType)qualified;
			List<Annotation> annotations = annotatableType.annotations();
			for(Annotation annotation : annotations) {
				rightType.addAnnotation(new UMLAnnotation(cu, sourceFolder, filePath, annotation, javaFileContent));
			}
			return new CompositeType(leftType, rightType);
		}
		else if(type instanceof NameQualifiedType) {
			NameQualifiedType nameQualified = (NameQualifiedType)type;
			LeafType leftType = extractTypeObject(cu, sourceFolder, filePath, nameQualified.getQualifier());
			LeafType rightType = extractTypeObject(cu, sourceFolder, filePath, nameQualified.getName());
			AnnotatableType annotatableType = (AnnotatableType)nameQualified;
			List<Annotation> annotations = annotatableType.annotations();
			for(Annotation annotation : annotations) {
				rightType.addAnnotation(new UMLAnnotation(cu, sourceFolder, filePath, annotation, javaFileContent));
			}
			return new CompositeType(leftType, rightType);
		}
		else if(type instanceof WildcardType) {
			WildcardType wildcard = (WildcardType)type;
			gr.uom.java.xmi.WildcardType myWildcardType = null;
			if(wildcard.getBound() != null) {
				UMLType bound = extractTypeObject(cu, sourceFolder, filePath, wildcard.getBound(), 0, javaFileContent);
				myWildcardType = new gr.uom.java.xmi.WildcardType(bound, wildcard.isUpperBound());
			}
			else {
				myWildcardType = new gr.uom.java.xmi.WildcardType(null, false);
			}
			AnnotatableType annotatableType = (AnnotatableType)wildcard;
			List<Annotation> annotations = annotatableType.annotations();
			for(Annotation annotation : annotations) {
				myWildcardType.addAnnotation(new UMLAnnotation(cu, sourceFolder, filePath, annotation, javaFileContent));
			}
			return myWildcardType;
		}
		else if(type instanceof ArrayType) {
			ArrayType array = (ArrayType)type;
			UMLType arrayType = extractTypeObject(cu, sourceFolder, filePath, array.getElementType(), javaFileContent);
			for(Object dim : array.dimensions()) {
				Dimension dimension = (Dimension)dim;
				List<Annotation> annotations = dimension.annotations();
				for(Annotation annotation : annotations) {
					arrayType.addAnnotation(new UMLAnnotation(cu, sourceFolder, filePath, annotation, javaFileContent));
				}
			}
			arrayType.addArrayDimensions(array.getDimensions());
			return arrayType;
		}
		else if(type instanceof ParameterizedType) {
			ParameterizedType parameterized = (ParameterizedType)type;
			UMLType container = extractTypeObject(cu, sourceFolder, filePath, parameterized.getType(), javaFileContent);
			UMLType genericType = container;
			//the type arguments belong to the right type, as in Kotlin, i.e., B<Y> in A<X>.B<Y>
			if(container instanceof CompositeType compositeType) {
				genericType = compositeType.getRightType();
				int startOffset = genericType.locationInfo.getStartOffset();
				genericType.locationInfo = new LocationInfo(cu, sourceFolder, filePath, startOffset, type.getStartPosition() + type.getLength() - startOffset, CodeElementType.TYPE);
			}
			genericType.parameterized = true;
			List<Type> typeArguments = parameterized.typeArguments();
			for(Type argument : typeArguments) {
				genericType.addTypeArgument(extractTypeObject(cu, sourceFolder, filePath, argument, 0, javaFileContent));
			}
			return container;
		}
		else if(type instanceof UnionType) {
			UnionType union = (UnionType)type;
			List<Type> types = union.types();
			List<UMLType> umlTypes = new ArrayList<UMLType>();
			for(Type unionType : types) {
				umlTypes.add(extractTypeObject(cu, sourceFolder, filePath, unionType, 0, javaFileContent));
			}
			return new ListCompositeType(umlTypes, Kind.UNION);
		}
		else if(type instanceof IntersectionType) {
			IntersectionType intersection = (IntersectionType)type;
			List<Type> types = intersection.types();
			List<UMLType> umlTypes = new ArrayList<UMLType>();
			for(Type unionType : types) {
				umlTypes.add(extractTypeObject(cu, sourceFolder, filePath, unionType, 0, javaFileContent));
			}
			return new ListCompositeType(umlTypes, Kind.INTERSECTION);
		}
		return null;
	}

	public LeafExpression asLeafExpression() {
		return new LeafExpression(toQualifiedString(), getLocationInfo());
	}

	public boolean matchWithParentClassTypeParameterChange(UMLType otherType, Set<UMLTypeParameterDiff> set) {
		if(equalClassType(otherType)) {
			List<UMLType> thisTypeArguments = getTypeArguments();
			List<UMLType> otherTypeArguments = otherType.getTypeArguments();
			int matchingTypeArguments = 0;
			if(thisTypeArguments.size() == otherTypeArguments.size()) {
				for(int i=0; i<thisTypeArguments.size(); i++) {
					UMLType type1 = thisTypeArguments.get(i);
					UMLType type2 = otherTypeArguments.get(i);
					if(type1.equals(type2)) {
						matchingTypeArguments++;
					}
					else {
						for(UMLTypeParameterDiff diff : set) {
							if(type1.getClassType().equals(diff.getRemovedTypeParameter().getName()) &&
									type2.getClassType().equals(diff.getAddedTypeParameter().getName())) {
								matchingTypeArguments++;
								break;
							}
						}
					}
				}
				if(matchingTypeArguments == thisTypeArguments.size()) {
					return true;
				}
			}
		}
		return false;
	}

	public static UMLType extractTypeObject(KtFile ktFile, String sourceFolder, String filePath, String fileContent, KtElement type, int extraDimensions) {
		if(type == null) {
			return new InferredType();
		}
		UMLType umlType = kotlinType(ktFile, sourceFolder, filePath, fileContent, type);
		umlType.locationInfo = new LocationInfo(ktFile, sourceFolder, filePath, type, CodeElementType.TYPE);
		umlType.addArrayDimensions(extraDimensions);
		return umlType;
	}

	private static UMLType extractTypeObject(KtFile ktFile, String sourceFolder, String filePath, String fileContent, KtElement type) {
		return extractTypeObject(ktFile, sourceFolder, filePath, fileContent, type, 0);
	}

	private static UMLType kotlinType(KtFile ktFile, String sourceFolder, String filePath, String fileContent, KtElement type) {
		if(type instanceof KtTypeReference typeReference && typeReference.getTypeElement() != null) {
			UMLType umlType = kotlinType(ktFile, sourceFolder, filePath, fileContent, typeReference.getTypeElement());
			applyModifiers(ktFile, sourceFolder, filePath, fileContent, typeReference.getModifierList(), typeReference, umlType);
			return umlType;
		}
		else if(type instanceof KtNullableType nullableType && nullableType.getInnerType() != null) {
			UMLType umlType = kotlinType(ktFile, sourceFolder, filePath, fileContent, nullableType.getInnerType());
			//the modifiers inside the parentheses, i.e., (suspend () -> Unit)?
			applyModifiers(ktFile, sourceFolder, filePath, fileContent, nullableType.getModifierList(), nullableType, umlType);
			umlType.applyOperator(new TypeOperator(TypeOperator.Kind.NULLABLE, "?", new LocationInfo(ktFile, sourceFolder, filePath, nullableType, CodeElementType.TYPE)));
			return umlType;
		}
		else if(type instanceof KtUserType userType && userType.getReferencedName() != null) {
			LeafType leafType = new LeafType(userType.getReferencedName(), Constants.KOTLIN);
			for(KtTypeProjection typeProjection : userType.getTypeArguments()) {
				leafType.addTypeArgument(extractTypeObject(ktFile, sourceFolder, filePath, fileContent, typeProjection));
			}
			if(userType.getQualifier() == null) {
				return leafType;
			}
			((UMLType)leafType).locationInfo = new LocationInfo(ktFile, sourceFolder, filePath, userType.getReferenceExpression(), userType.getLastChild(), CodeElementType.TYPE);
			return new CompositeType(extractTypeObject(ktFile, sourceFolder, filePath, fileContent, userType.getQualifier()), leafType, Constants.KOTLIN);
		}
		else if(type instanceof KtFunctionType functionType) {
			return kotlinFunctionType(ktFile, sourceFolder, filePath, fileContent, functionType);
		}
		else if(type instanceof KtIntersectionType intersectionType) {
			List<UMLType> types = new ArrayList<UMLType>();
			types.add(extractTypeObject(ktFile, sourceFolder, filePath, fileContent, intersectionType.getLeftTypeRef()));
			types.add(extractTypeObject(ktFile, sourceFolder, filePath, fileContent, intersectionType.getRightTypeRef()));
			return new ListCompositeType(types, Kind.INTERSECTION, Constants.KOTLIN);
		}
		else if(type instanceof KtTypeProjection typeProjection && typeProjection.getTypeReference() != null) {
			UMLType umlType = kotlinType(ktFile, sourceFolder, filePath, fileContent, typeProjection.getTypeReference());
			if(typeProjection.getProjectionToken() != null) {
				umlType.applyOperator(new TypeOperator(TypeOperator.Kind.MODIFIER, typeProjection.getProjectionToken().getText() + " ",
						new LocationInfo(ktFile, sourceFolder, filePath, typeProjection, CodeElementType.TYPE)));
			}
			return umlType;
		}
		//the types without parts, i.e., * and dynamic
		return new LeafType(type.getText(), Constants.KOTLIN);
	}

	private static FunctionType kotlinFunctionType(KtFile ktFile, String sourceFolder, String filePath, String fileContent, KtFunctionType functionType) {
		KtTypeReference receiver = functionType.getReceiverTypeReference();
		UMLType receiverType = receiver == null ? null : extractTypeObject(ktFile, sourceFolder, filePath, fileContent, receiver);
		UMLType returnType = extractTypeObject(ktFile, sourceFolder, filePath, fileContent, functionType.getReturnTypeReference());
		List<UMLType> parameterTypes = new ArrayList<>();
		for(KtParameter parameter : functionType.getParameters()) {
			parameterTypes.add(extractTypeObject(ktFile, sourceFolder, filePath, fileContent, parameter.getTypeReference()));
		}
		return new FunctionType(receiverType, returnType, parameterTypes, Constants.KOTLIN);
	}

	//the annotations of a type, and the suspend keyword of a function type
	private static void applyModifiers(KtFile ktFile, String sourceFolder, String filePath, String fileContent, KtModifierList modifierList, KtElement type, UMLType umlType) {
		if(modifierList == null) {
			return;
		}
		if(modifierList.hasModifier(KtTokens.SUSPEND_KEYWORD)) {
			umlType.applyOperator(new TypeOperator(TypeOperator.Kind.MODIFIER, "suspend ", new LocationInfo(ktFile, sourceFolder, filePath, type, CodeElementType.TYPE)));
		}
		for(PsiElement modifier : modifierList.getChildren()) {
			if(modifier instanceof KtAnnotationEntry annotationEntry) {
				umlType.addAnnotation(new UMLAnnotation(ktFile, sourceFolder, filePath, annotationEntry, fileContent));
			}
		}
	}

	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, Swc4jAstIdent type, int extraDimensions) {
		UMLType umlType = new LeafType(type.getSym(), PathFileUtils.getLang(filePath));
		umlType.locationInfo = new LocationInfo(sourceFolder, filePath, type, CodeElementType.TYPE, fileContent);
		umlType.addArrayDimensions(extraDimensions);
		return umlType;
	}

	//the type in an implements or interface extends clause, i.e., Subscribable<T> in class X implements Subscribable<T>, located on the whole type with its type arguments
	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, Swc4jAstTsExprWithTypeArgs type) {
		String name;
		if(type.getExpr() instanceof Swc4jAstIdent ident) {
			name = ident.getSym();
		}
		//the qualified types, i.e., interface ActorFlagsPF2e extends foundry.documents.ActorFlags (pf2e 4a785a63)
		else if(type.getExpr() instanceof Swc4jAstMemberExpr memberExpr) {
			name = fileContent.substring(memberExpr.getSpan().getStart(), memberExpr.getSpan().getEnd()).replaceAll("\\s", "");
		}
		else {
			return null;
		}
		UMLType umlType = new LeafType(name, PathFileUtils.getLang(filePath));
		if(type.getTypeArgs().isPresent()) {
			for(ISwc4jAstTsType typeArg : type.getTypeArgs().get().getParams()) {
				umlType.addTypeArgument(extractTypeObject(sourceFolder, filePath, fileContent, typeArg, 0));
			}
		}
		umlType.locationInfo = new LocationInfo(sourceFolder, filePath, type, CodeElementType.TYPE, fileContent);
		return umlType;
	}

	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, ISwc4jAstTsType type, int extraDimensions) {
		UMLType umlType = extractTypeObject(type, sourceFolder, filePath, fileContent);
		if (!(umlType instanceof InferredType)) {
			umlType.locationInfo = new LocationInfo(sourceFolder, filePath, type, CodeElementType.TYPE, fileContent);
			umlType.addArrayDimensions(extraDimensions);
		}
		return umlType;
	}

	private static List<UMLType> extractParameterTypes(List<ISwc4jAstTsFnParam> params, String sourceFolder, String filePath, String fileContent) {
		List<UMLType> parameterTypeList = new ArrayList<>();
		for(ISwc4jAstTsFnParam fnParam : params) {
			UMLType umlType = typeOrAny(extractTypeAnnotation(fnParam), fnParam, sourceFolder, filePath, fileContent);
			//i.e., (a?: A) => B
			if(isOptional(fnParam)) {
				umlType.applyOperator(new TypeOperator(TypeOperator.Kind.NULLABLE, "?", new LocationInfo(sourceFolder, filePath, fnParam, CodeElementType.TYPE, fileContent)));
			}
			parameterTypeList.add(umlType);
		}
		return parameterTypeList;
	}

	private static boolean isOptional(ISwc4jAst pattern) {
		return pattern instanceof Swc4jAstBindingIdent binding && binding.getId().isOptional() ||
				pattern instanceof Swc4jAstObjectPat object && object.isOptional() ||
				pattern instanceof Swc4jAstArrayPat array && array.isOptional();
	}

	//the annotated type, or any located on the node without a type annotation, i.e., any for a in (a) => B
	private static UMLType typeOrAny(Swc4jAstTsTypeAnn typeAnnotation, ISwc4jAst node, String sourceFolder, String filePath, String fileContent) {
		if(typeAnnotation != null) {
			return extractTypeObject(sourceFolder, filePath, fileContent, typeAnnotation.getTypeAnn(), 0);
		}
		UMLType umlType = new LeafType("any", Constants.TYPESCRIPT);
		umlType.locationInfo = new LocationInfo(sourceFolder, filePath, node, CodeElementType.TYPE, fileContent);
		return umlType;
	}

	//a type printed as it is written, i.e., 'a.B', which is not the class B of the package a
	private static UMLType textType(String text) {
		return new LeafType(text, Constants.TYPESCRIPT).cloneAsQualified();
	}

	private static List<UMLType> extractTypeObjects(List<ISwc4jAstTsType> types, String sourceFolder, String filePath, String fileContent) {
		List<UMLType> list = new ArrayList<>();
		for(ISwc4jAstTsType type : types) {
			list.add(extractTypeObject(sourceFolder, filePath, fileContent, type, 0));
		}
		return list;
	}

	private static UMLType extractTypeObject(ISwc4jAstTsType type, String sourceFolder, String filePath, String fileContent) {
		if(type == null) {
			return new InferredType();
		}
		else if(type instanceof Swc4jAstTsArrayType arrayType) {
			UMLType elementType = extractTypeObject(arrayType.getElemType(), sourceFolder, filePath, fileContent);
			elementType.applyOperator(new TypeOperator(TypeOperator.Kind.ARRAY, "[]", new LocationInfo(sourceFolder, filePath, type, CodeElementType.TYPE, fileContent)));
			return elementType;
		}
		else if(type instanceof Swc4jAstTsConditionalType conditionalType) {
			UMLType checkType = extractTypeObject(sourceFolder, filePath, fileContent, conditionalType.getCheckType(), 0);
			UMLType extendsType = extractTypeObject(sourceFolder, filePath, fileContent, conditionalType.getExtendsType(), 0);
			UMLType trueType = extractTypeObject(sourceFolder, filePath, fileContent, conditionalType.getTrueType(), 0);
			UMLType falseType = extractTypeObject(sourceFolder, filePath, fileContent, conditionalType.getFalseType(), 0);
			return new ConditionalType(checkType, extendsType, trueType, falseType);
		}
		else if(type instanceof Swc4jAstTsInferType inferType) {
			//the type variable declared in the extends clause of a conditional type, i.e., infer T in C extends Check<infer T> ? T : never
			return textType("infer " + inferType.getTypeParam().getName().getSym());
		}
		else if(type instanceof Swc4jAstTsTypePredicate typePredicate) {
			//the checked parameter, or this, i.e., x is A, asserts x is A and asserts x
			String name = (typePredicate.isAsserts() ? "asserts " : "") + (typePredicate.getParamName() instanceof Swc4jAstIdent ident ? ident.getSym() : "this");
			if(typePredicate.getTypeAnn().isEmpty()) {
				return textType(name);
			}
			return new NamedType(name, " is ", extractTypeObject(sourceFolder, filePath, fileContent, typePredicate.getTypeAnn().get().getTypeAnn(), 0), Constants.TYPESCRIPT);
		}
		else if(type instanceof Swc4jAstTsUnionType unionType) {
			return new ListCompositeType(extractTypeObjects(unionType.getTypes(), sourceFolder, filePath, fileContent), Kind.UNION, Constants.TYPESCRIPT);
		}
		else if(type instanceof Swc4jAstTsIntersectionType intersectionType) {
			return new ListCompositeType(extractTypeObjects(intersectionType.getTypes(), sourceFolder, filePath, fileContent), Kind.INTERSECTION, Constants.TYPESCRIPT);
		}
		else if(type instanceof Swc4jAstTsKeywordType keywordType) {
			return new LeafType(keywordType.getKind().getName(), Constants.TYPESCRIPT);
		}
		else if(type instanceof Swc4jAstTsTypeRef typeRef) {
			return typeWithArguments(typeRef.getTypeName(), null, typeRef.getTypeParams(), type, sourceFolder, filePath, fileContent);
		}
		else if(type instanceof Swc4jAstTsImportType importType) {
			UMLType module = textType("import('" + importType.getArg().getValue() + "')");
			module.locationInfo = new LocationInfo(sourceFolder, filePath, type, CodeElementType.TYPE, fileContent);
			if(importType.getQualifier().isPresent()) {
				//the qualified type of the module, i.e., import('x').A<B>
				return typeWithArguments(importType.getQualifier().get(), module, importType.getTypeArgs(), type, sourceFolder, filePath, fileContent);
			}
			return module;
		}
		else if(type instanceof Swc4jAstTsTypeLit typeLiteral) {
			return typeLiteral(typeLiteral, sourceFolder, filePath, fileContent);
		}
		else if(type instanceof Swc4jAstTsThisType) {
			//the polymorphic this type, i.e., restore(data): this
			return new LeafType("this", Constants.TYPESCRIPT);
		}
		else if(type instanceof Swc4jAstTsLitType literalType) {
			//a template literal type has no text of its own (its toString is the identity of the node), so it is printed, i.e., `"${AssumptionName}"`
			if(literalType.getLit() instanceof Swc4jAstTsTplLitType templateLiteralType) {
				return textType(TypeScriptFlattener.flatten(templateLiteralType, fileContent));
			}
			//1 is not the string '1'
			String literal = literalType.getLit().toString();
			return textType(literalType.getLit() instanceof Swc4jAstStr ? "'" + literal + "'" : literal);
		}
		else if(type instanceof Swc4jAstTsFnType functionType) {
			List<UMLType> parameterTypeList = extractParameterTypes(functionType.getParams(), sourceFolder, filePath, fileContent);
			UMLType returnType = extractTypeObject(sourceFolder, filePath, fileContent, functionType.getTypeAnn().getTypeAnn(), 0);
			return new FunctionType(returnType, parameterTypeList);
		}
		//the constructor type, i.e., new (...args: any[]) => DocumentData (pf2e 9f1447ab)
		else if(type instanceof Swc4jAstTsConstructorType constructorType) {
			List<UMLType> parameterTypeList = extractParameterTypes(constructorType.getParams(), sourceFolder, filePath, fileContent);
			UMLType returnType = extractTypeObject(sourceFolder, filePath, fileContent, constructorType.getTypeAnn().getTypeAnn(), 0);
			return new ConstructorType(returnType, parameterTypeList);
		}
		else if(type instanceof Swc4jAstTsTypeQuery typeQuery) {
			ISwc4jAstTsTypeQueryExpr expr = typeQuery.getExprName();
			String ref = null;
			if(expr instanceof Swc4jAstIdent ident) {
				ref = ident.getSym();
			}
			else if(expr instanceof Swc4jAstTsQualifiedName qualified) {
				ref = qualifiedName(qualified);
			}
			else if(expr instanceof Swc4jAstTsImportType importType) {
				ref = extractTypeObject(importType, sourceFolder, filePath, fileContent).toString();
			}
			return textType("typeof " + ref);
		}
		else if(type instanceof Swc4jAstTsIndexedAccessType indexedAccessType) {
			UMLType objectType = extractTypeObject(sourceFolder, filePath, fileContent, indexedAccessType.getObjType(), 0);
			UMLType indexType = extractTypeObject(sourceFolder, filePath, fileContent, indexedAccessType.getIndexType(), 0);
			return new IndexedAccessType(objectType, indexType);
		}
		else if(type instanceof Swc4jAstTsParenthesizedType parenthesizedType) {
			return extractTypeObject(parenthesizedType.getTypeAnn(), sourceFolder, filePath, fileContent);
		}
		else if(type instanceof Swc4jAstTsTypeOperator typeOperator) {
			//i.e., keyof A, readonly A[] and unique symbol
			UMLType umlType = extractTypeObject(typeOperator.getTypeAnn(), sourceFolder, filePath, fileContent);
			umlType.applyOperator(new TypeOperator(TypeOperator.Kind.MODIFIER, typeOperator.getOp().getName() + " ", new LocationInfo(sourceFolder, filePath, type, CodeElementType.TYPE, fileContent)));
			return umlType;
		}
		else if(type instanceof Swc4jAstTsTupleType tupleType) {
			List<UMLType> elementTypes = new ArrayList<>();
			List<String> labels = new ArrayList<>();
			for(Swc4jAstTsTupleElement element : tupleType.getElemTypes()) {
				elementTypes.add(extractTypeObject(sourceFolder, filePath, fileContent, element.getTy(), 0));
				labels.add(element.getLabel().map(label -> tupleLabel(label, fileContent)).orElse(""));
			}
			ListCompositeType listCompositeType = new ListCompositeType(elementTypes, Kind.TUPLE, Constants.TYPESCRIPT);
			listCompositeType.setMemberNames(labels);
			return listCompositeType;
		}
		//an element of a tuple, i.e., [A, B?]
		else if(type instanceof Swc4jAstTsOptionalType optionalType) {
			UMLType umlType = extractTypeObject(optionalType.getTypeAnn(), sourceFolder, filePath, fileContent);
			umlType.applyOperator(new TypeOperator(TypeOperator.Kind.NULLABLE, "?", new LocationInfo(sourceFolder, filePath, type, CodeElementType.TYPE, fileContent)));
			return umlType;
		}
		//an element of a tuple, i.e., [A, ...B[]]
		else if(type instanceof Swc4jAstTsRestType restType) {
			UMLType umlType = extractTypeObject(restType.getTypeAnn(), sourceFolder, filePath, fileContent);
			umlType.applyOperator(new TypeOperator(TypeOperator.Kind.MODIFIER, "...", new LocationInfo(sourceFolder, filePath, type, CodeElementType.TYPE, fileContent)));
			return umlType;
		}
		else if(type instanceof Swc4jAstTsMappedType mappedType) {
			//a mapped type has no name, so it is its printed text, i.e., { [P in keyof T]?: T[P] }
			return textType(TypeScriptFlattener.flatten(mappedType, fileContent));
		}
		throw new IllegalArgumentException("Unsupported TypeScript type " + type.getClass().getSimpleName());
	}

	//a type with its type arguments, which belong to the last name of a qualified type, as in Kotlin, i.e., foundry.abstract.EmbeddedCollection<T>
	private static UMLType typeWithArguments(ISwc4jAstTsEntityName name, UMLType module, Optional<Swc4jAstTsTypeParamInstantiation> typeArguments, ISwc4jAstTsType type, String sourceFolder, String filePath, String fileContent) {
		UMLType left = module;
		LeafType leafType;
		ISwc4jAst start;
		if(name instanceof Swc4jAstTsQualifiedName qualified) {
			String qualifier = qualified.getLeft() instanceof Swc4jAstTsQualifiedName qualifiedName ? qualifiedName(qualifiedName) : ((Swc4jAstIdent)qualified.getLeft()).getSym();
			left = module == null ? new LeafType(qualifier, Constants.TYPESCRIPT) : textType(module + "." + qualifier);
			left.locationInfo = new LocationInfo(sourceFolder, filePath, span(type, qualified.getLeft()), CodeElementType.TYPE, fileContent);
			leafType = new LeafType(qualified.getRight().getSym(), Constants.TYPESCRIPT);
			start = qualified.getRight();
		}
		else {
			leafType = new LeafType(((Swc4jAstIdent)name).getSym(), Constants.TYPESCRIPT);
			start = name;
		}
		if(typeArguments.isPresent()) {
			for(UMLType typeArgument : extractTypeObjects(typeArguments.get().getParams(), sourceFolder, filePath, fileContent)) {
				leafType.addTypeArgument(typeArgument);
			}
		}
		if(left == null) {
			return leafType;
		}
		((UMLType)leafType).locationInfo = new LocationInfo(sourceFolder, filePath, span(start, type), CodeElementType.TYPE, fileContent);
		return new CompositeType(left, leafType, Constants.TYPESCRIPT);
	}

	//the span from the start of the first node to the end of the last node
	private static Swc4jSpan span(ISwc4jAst first, ISwc4jAst last) {
		return new Swc4jSpan(first.getSpan().getStart(), last.getSpan().getEnd(), first.getSpan().getLine(), first.getSpan().getColumn());
	}

	//the label of a tuple element without its type, i.e., x? in [x?: A]
	private static String tupleLabel(ISwc4jAst label, String fileContent) {
		if(label instanceof Swc4jAstRestPat rest) {
			return "..." + tupleLabel(rest.getArg(), fileContent);
		}
		return label instanceof Swc4jAstBindingIdent binding ? binding.getId().getSym() + (binding.getId().isOptional() ? "?" : "") : TypeScriptVisitor.text(fileContent, label);
	}

	private static ListCompositeType typeLiteral(Swc4jAstTsTypeLit typeLiteral, String sourceFolder, String filePath, String fileContent) {
		List<UMLType> memberTypes = new ArrayList<>();
		List<String> memberNames = new ArrayList<>();
		List<LeafExpression> keys = new ArrayList<>();
		for(ISwc4jAstTsTypeElement member : typeLiteral.getMembers()) {
			if(member instanceof Swc4jAstTsPropertySignature signature) {
				keys.add(new LeafExpression(sourceFolder, filePath, signature.getKey(), CodeElementType.KEY_EXPRESSION, null, fileContent));
				memberNames.add(memberName(signature.getKey(), signature.isComputed(), signature.isReadonly(), signature.isOptional(), fileContent));
				memberTypes.add(typeOrAny(signature.getTypeAnn().orElse(null), member, sourceFolder, filePath, fileContent));
			}
			else if(member instanceof Swc4jAstTsMethodSignature signature) {
				keys.add(new LeafExpression(sourceFolder, filePath, signature.getKey(), CodeElementType.KEY_EXPRESSION, null, fileContent));
				memberNames.add(memberName(signature.getKey(), signature.isComputed(), false, signature.isOptional(), fileContent));
				memberTypes.add(signatureType(signature.getParams(), signature.getTypeAnn(), member, false, sourceFolder, filePath, fileContent));
			}
			else if(member instanceof Swc4jAstTsIndexSignature signature) {
				String parameters = signature.getParams().stream().map(parameter -> TypeScriptVisitor.text(fileContent, parameter)).collect(Collectors.joining(","));
				memberNames.add((signature.isReadonly() ? "readonly " : "") + "[" + parameters + "]");
				memberTypes.add(typeOrAny(signature.getTypeAnn().orElse(null), member, sourceFolder, filePath, fileContent));
			}
			else if(member instanceof Swc4jAstTsCallSignatureDecl signature) {
				memberNames.add("");
				memberTypes.add(signatureType(signature.getParams(), signature.getTypeAnn(), member, false, sourceFolder, filePath, fileContent));
			}
			else if(member instanceof Swc4jAstTsConstructSignatureDecl signature) {
				memberNames.add("");
				memberTypes.add(signatureType(signature.getParams(), signature.getTypeAnn(), member, true, sourceFolder, filePath, fileContent));
			}
		}
		ListCompositeType listCompositeType = new ListCompositeType(memberTypes, Kind.LITERAL, Constants.TYPESCRIPT);
		listCompositeType.setKeys(keys);
		listCompositeType.setMemberNames(memberNames);
		return listCompositeType;
	}

	//the name of a member with its modifiers, i.e., readonly a? in { readonly a?: A }
	private static String memberName(ISwc4jAstExpr key, boolean computed, boolean readonly, boolean optional, String fileContent) {
		String name = TypeScriptVisitor.text(fileContent, key);
		return (readonly ? "readonly " : "") + (computed && !name.startsWith("[") ? "[" + name + "]" : name) + (optional ? "?" : "");
	}

	//the type of a method, call or construct signature, i.e., (A) -> B for f(x: A): B
	private static UMLType signatureType(List<ISwc4jAstTsFnParam> params, Optional<Swc4jAstTsTypeAnn> typeAnnotation, ISwc4jAst signature, boolean constructor, String sourceFolder, String filePath, String fileContent) {
		List<UMLType> parameterTypes = extractParameterTypes(params, sourceFolder, filePath, fileContent);
		UMLType returnType = typeOrAny(typeAnnotation.orElse(null), signature, sourceFolder, filePath, fileContent);
		UMLType umlType = constructor ? new ConstructorType(returnType, parameterTypes) : new FunctionType(returnType, parameterTypes);
		umlType.locationInfo = new LocationInfo(sourceFolder, filePath, signature, CodeElementType.TYPE, fileContent);
		return umlType;
	}

	private static String qualifiedName(Swc4jAstTsQualifiedName type) {
		StringBuilder sb = new StringBuilder();
		ISwc4jAstTsEntityName left = type.getLeft();
		if(left instanceof Swc4jAstTsQualifiedName qualified) {
			sb.append(qualifiedName(qualified));
		}
		else if(left instanceof Swc4jAstIdent ident) {
			sb.append(ident.getSym());
		}
		Swc4jAstIdentName right = type.getRight();
		sb.append(".");
		sb.append(right.getSym());
		return sb.toString();
	}

	private static Swc4jAstTsTypeAnn extractTypeAnnotation(ISwc4jAstTsFnParam namePat) {
		Swc4jAstTsTypeAnn typeAnnotation = null;
		if(namePat instanceof Swc4jAstArrayPat array) {
			if(array.getTypeAnn().isPresent())
				typeAnnotation =  array.getTypeAnn().get();
		}
		else if(namePat instanceof Swc4jAstBindingIdent binding) {
			if(binding.getTypeAnn().isPresent())
				typeAnnotation =  binding.getTypeAnn().get();
		}
		else if(namePat instanceof Swc4jAstObjectPat object) {
			if(object.getTypeAnn().isPresent())
				typeAnnotation =  object.getTypeAnn().get();
		}
		else if(namePat instanceof Swc4jAstRestPat rest) {
			if(rest.getTypeAnn().isPresent())
				typeAnnotation =  rest.getTypeAnn().get();
		}
		return typeAnnotation;
	}

	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, IASTDeclSpecifier declSpecifier, IASTDeclarator declarator, int extraDimensions) {
		return extractTypeObject(sourceFolder, filePath, fileContent, declSpecifier, declarator, extraDimensions, true);
	}

	//the return type of an operation declared with the declarator, without the parameters of the declarator, which are the parameters of the operation,
	//i.e., int for the operation f of int f(int x);
	public static UMLType extractReturnTypeObject(String sourceFolder, String filePath, String fileContent, IASTDeclSpecifier declSpecifier, IASTDeclarator declarator) {
		return extractTypeObject(sourceFolder, filePath, fileContent, declSpecifier, declarator, 0, false);
	}

	private static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, IASTDeclSpecifier declSpecifier, IASTDeclarator declarator, int extraDimensions, boolean functionPointer) {
		//a type written as an argument of a function-like macro, whose text is the call of the macro, i.e., unsigned long in SYSCALL_DEFINE1(unshare, unsigned long, unshare_flags)
		boolean expanded = inMacroCall(declSpecifier);
		UMLType umlType = cppSpecifierType(sourceFolder, filePath, fileContent, declSpecifier, declarator, expanded);
		if(umlType == null) {
			return null;
		}
		umlType.locationInfo = cppTypeLocation(sourceFolder, filePath, declSpecifier, CodeElementType.TYPE, fileContent);
		if(!expanded) {
			umlType.applyQualifiersAfter(qualifierMacros(fileContent, declSpecifier, declarator));
		}
		umlType.applyPointerOperators(declarator, expanded);
		//a function pointer is typed by its return type, its pointer and the types of its parameters, i.e., void (*)(void) for void (*init)(void)
		if(functionPointer && declarator instanceof IASTStandardFunctionDeclarator functionDeclarator && functionDeclarator.getNestedDeclarator() != null &&
				!(functionDeclarator.getNestedDeclarator() instanceof IASTFunctionDeclarator) && functionDeclarator.getNestedDeclarator().getPointerOperators().length > 0) {
			umlType = cppFunctionType(sourceFolder, filePath, fileContent, umlType, functionDeclarator);
		}
		umlType.addArrayDimensions(extraDimensions);
		return umlType;
	}

	/**
	 * @return the type written as a type id, i.e., as a template argument or as the type of an alias. In contrast to the type of a declaration, its declarator has no name,
	 * and belongs to the type as a whole, i.e., int[3] and void(int)
	 */
	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, IASTTypeId typeId) {
		IASTDeclarator declarator = typeId.getAbstractDeclarator();
		UMLType umlType = extractTypeObject(sourceFolder, filePath, fileContent, typeId.getDeclSpecifier(), declarator, 0, true);
		if(umlType == null) {
			return null;
		}
		if(declarator instanceof IASTStandardFunctionDeclarator functionDeclarator && !(umlType instanceof FunctionType)) {
			umlType = cppFunctionType(sourceFolder, filePath, fileContent, umlType, functionDeclarator);
		}
		else if(declarator instanceof IASTArrayDeclarator arrayDeclarator) {
			IASTArrayModifier[] modifiers = arrayDeclarator.getArrayModifiers();
			//the first brackets are the outermost ones, i.e., int[2][3] is an array of 2 arrays of 3 int
			for(int i=0; i<modifiers.length; i++) {
				IASTExpression size = modifiers[i].getConstantExpression();
				umlType.applyOperator(size == null ? TypeOperator.ARRAY_DIMENSION : new TypeOperator(TypeOperator.Kind.ARRAY, "[" + cppText(size, false) + "]", null));
			}
		}
		if(typeId instanceof ICPPASTTypeId cppTypeId && cppTypeId.isPackExpansion()) {
			umlType.applyOperator(PACK_EXPANSION);
		}
		return umlType;
	}

	private static final TypeOperator PACK_EXPANSION = new TypeOperator(TypeOperator.Kind.QUALIFIER, "...", null);

	private static UMLType cppFunctionType(String sourceFolder, String filePath, String fileContent, UMLType returnType, IASTStandardFunctionDeclarator declarator) {
		StringBuilder pointer = new StringBuilder();
		if(declarator.getNestedDeclarator() != null) {
			for(IASTPointerOperator pointerOperator : declarator.getNestedDeclarator().getPointerOperators()) {
				pointer.append(CppVisitor.singleLine(pointerOperator.getRawSignature()));
			}
		}
		List<UMLType> parameterTypes = new ArrayList<UMLType>();
		for(IASTParameterDeclaration parameter : declarator.getParameters()) {
			UMLType parameterType = extractTypeObject(sourceFolder, filePath, fileContent, parameter.getDeclSpecifier(), parameter.getDeclarator(), 0);
			if(parameterType == null) {
				parameterType = cppLeafType(sourceFolder, filePath, fileContent, parameter, cppText(parameter, false));
			}
			else if(parameter.getDeclarator() instanceof ICPPASTDeclarator parameterDeclarator && parameterDeclarator.declaresParameterPack()) {
				parameterType.applyOperator(PACK_EXPANSION);
			}
			parameterTypes.add(parameterType);
		}
		if(declarator.takesVarArgs()) {
			parameterTypes.add(new LeafType("...", Constants.CPP));
		}
		String qualifiers = "";
		if(declarator instanceof ICPPASTFunctionDeclarator cppDeclarator) {
			//the return type written after the parameters, i.e., bool in auto(int) -> bool
			if(cppDeclarator.getTrailingReturnType() != null) {
				UMLType trailingReturnType = extractTypeObject(sourceFolder, filePath, fileContent, cppDeclarator.getTrailingReturnType());
				returnType = trailingReturnType != null ? trailingReturnType : returnType;
			}
			qualifiers = (cppDeclarator.isConst() ? "const " : "") + (cppDeclarator.isVolatile() ? "volatile " : "") +
					(cppDeclarator.getRefQualifier() == null ? "" : cppDeclarator.getRefQualifier() == ICPPASTFunctionDeclarator.RefQualifier.RVALUE ? "&& " : "& ") +
					(cppDeclarator.getNoexceptExpression() != null ? "noexcept" : "");
		}
		UMLType umlType = new FunctionType(pointer.isEmpty() ? "" : "(" + pointer + ")", returnType, parameterTypes, Constants.CPP);
		umlType.locationInfo = returnType.locationInfo;
		umlType.applyQualifiersAfter(qualifiers.strip());
		return umlType;
	}

	//the type written in the specifiers of a declaration, i.e., std::vector with the type argument int and the qualifier const for static const std::vector<int> v;
	private static UMLType cppSpecifierType(String sourceFolder, String filePath, String fileContent, IASTDeclSpecifier declSpecifier, IASTDeclarator declarator, boolean expanded) {
		String rawType = declSpecifier.getRawSignature();
		//the type of the variables declared with the definition of their type is the head of the definition, i.e., struct S in static struct S {...} *p = 0;
		boolean definition = declSpecifier instanceof IASTCompositeTypeSpecifier || declSpecifier instanceof IASTEnumerationSpecifier;
		if(definition && rawType.contains("{")) {
			rawType = rawType.substring(0, rawType.indexOf('{'));
		}
		IASTName name = cppTypeName(declSpecifier);
		if(name != null && !name.toString().isEmpty()) {
			UMLType umlType = cppNamedType(sourceFolder, filePath, fileContent, name, expanded);
			if(expanded) {
				String text = expandedText(declSpecifier);
				umlType.applyQualifiersBefore(cleanTypeText(text.substring(0, text.length() - name.toString().length())));
				return umlType;
			}
			IASTFileLocation specifierLocation = declSpecifier.getFileLocation();
			IASTFileLocation nameLocation = name.getFileLocation();
			int start = nameLocation.getNodeOffset() - specifierLocation.getNodeOffset();
			int end = start + nameLocation.getNodeLength();
			umlType.applyQualifiersBefore(cppSpecifierText(rawType.substring(0, start), declSpecifier));
			if(!definition) {
				umlType.applyQualifiersAfter(cppSpecifierText(rawType.substring(end), declSpecifier));
			}
			return umlType;
		}
		String type = expanded ? cleanTypeText(expandedText(declSpecifier)) : cppSpecifierText(rawType, declSpecifier);
		if(type.isEmpty() && declarator instanceof CASTDeclarator cDeclarator) {
			type = cleanTypeText(cDeclarator.getName().toString());
		}
		if(type.isEmpty()) {
			return null;
		}
		//a type without a name has only keywords, i.e., const unsigned int
		int start = 0;
		int end = type.length();
		for(int space = type.indexOf(' '); space != -1 && CPP_TYPE_SURROUNDING_KEYWORDS.contains(type.substring(start, space)); space = type.indexOf(' ', start)) {
			start = space + 1;
		}
		for(int space = type.lastIndexOf(' '); space >= start && CPP_TYPE_SURROUNDING_KEYWORDS.contains(type.substring(space + 1, end)); space = type.lastIndexOf(' ', end - 1)) {
			end = space;
		}
		UMLType umlType = new LeafType(type.substring(start, end).replace("::", "."), Constants.CPP);
		umlType.applyQualifiersBefore(type.substring(0, start).strip());
		umlType.applyQualifiersAfter(type.substring(end).strip());
		return umlType;
	}

	private static String cppSpecifierText(String text, IASTDeclSpecifier declSpecifier) {
		return cleanTypeText(withoutSpecifierMacros(CppVisitor.singleLine(text), declSpecifier));
	}

	private static IASTName cppTypeName(IASTDeclSpecifier declSpecifier) {
		if(declSpecifier instanceof IASTNamedTypeSpecifier named)
			return named.getName();
		if(declSpecifier instanceof IASTElaboratedTypeSpecifier elaborated)
			return elaborated.getName();
		if(declSpecifier instanceof IASTCompositeTypeSpecifier composite)
			return composite.getName();
		if(declSpecifier instanceof IASTEnumerationSpecifier enumeration)
			return enumeration.getName();
		return null;
	}

	/**
	 * @return the type with the given name, i.e., std.map with the type arguments K and V for std::map<K, V>, and the composite type of std.vector<int> and iterator for std::vector<int>::iterator
	 */
	private static UMLType cppNamedType(String sourceFolder, String filePath, String fileContent, IASTNode name, boolean expanded) {
		//the name of an object-like macro is the name of the type, i.e., STRING_MAP defined as std::map<std::string, std::string>
		if(!expanded && inObjectMacro(name)) {
			return cppLeafType(sourceFolder, filePath, fileContent, name, cppText(name, false));
		}
		if(name instanceof ICPPASTTemplateId templateId) {
			return cppTemplateType(sourceFolder, filePath, fileContent, "", templateId, templateId, expanded);
		}
		if(!(name instanceof ICPPASTQualifiedName qualifiedName)) {
			return cppLeafType(sourceFolder, filePath, fileContent, name, cppText(name, expanded));
		}
		UMLType umlType = null;
		StringBuilder prefix = new StringBuilder(qualifiedName.isFullyQualified() ? "." : "");
		for(ICPPASTNameSpecifier qualifier : qualifiedName.getQualifier()) {
			if(qualifier instanceof ICPPASTTemplateId templateId) {
				umlType = nestedIn(umlType, cppTemplateType(sourceFolder, filePath, fileContent, prefix.toString(), qualifiedName, templateId, expanded));
				prefix.setLength(0);
			}
			else {
				prefix.append(cppText(qualifier, expanded)).append(".");
			}
		}
		IASTName lastName = qualifiedName.getLastName();
		LeafType lastType = lastName instanceof ICPPASTTemplateId templateId ?
				cppTemplateType(sourceFolder, filePath, fileContent, prefix.toString(), umlType == null ? qualifiedName : templateId, templateId, expanded) :
				cppLeafType(sourceFolder, filePath, fileContent, umlType == null ? qualifiedName : lastName, prefix + cppText(lastName, expanded));
		if(umlType == null) {
			return lastType;
		}
		umlType = nestedIn(umlType, lastType);
		umlType.locationInfo = new LocationInfo(sourceFolder, filePath, qualifiedName, CodeElementType.TYPE, fileContent);
		return umlType;
	}

	private static UMLType nestedIn(UMLType outerType, LeafType type) {
		if(outerType == null) {
			return type;
		}
		UMLType umlType = new CompositeType(outerType, type, Constants.CPP);
		umlType.locationInfo = outerType.locationInfo;
		return umlType;
	}

	//the type is located from the start of the given node, which is the qualified name for its first type with arguments, i.e., std::vector<int> in std::vector<int>::iterator
	private static LeafType cppTemplateType(String sourceFolder, String filePath, String fileContent, String prefix, IASTNode start, ICPPASTTemplateId templateId, boolean expanded) {
		LeafType leafType = cppLeafType(sourceFolder, filePath, fileContent, templateId, prefix + cppText(templateId.getTemplateName(), expanded));
		UMLType umlType = leafType;
		if(!prefix.isEmpty() && !expanded) {
			int startOffset = start.getFileLocation().getNodeOffset();
			int endOffset = umlType.locationInfo.getEndOffset();
			umlType.locationInfo = new LocationInfo(sourceFolder, filePath, startOffset, endOffset - startOffset, endOffset, CodeElementType.TYPE, fileContent);
		}
		umlType.parameterized = true;
		for(IASTNode argument : templateId.getTemplateArguments()) {
			umlType.addTypeArgument(cppTemplateArgument(sourceFolder, filePath, fileContent, argument, expanded));
		}
		return leafType;
	}

	private static UMLType cppTemplateArgument(String sourceFolder, String filePath, String fileContent, IASTNode argument, boolean expanded) {
		//the call of a function-like macro is the name of the argument, i.e., REMOVE_REFERENCE(T) in Matcher<REMOVE_REFERENCE(T)>
		if(!expanded && inMacroCall(argument)) {
			return cppLeafType(sourceFolder, filePath, fileContent, argument, cppText(argument, false));
		}
		if(argument instanceof IASTTypeId typeId && typeId.getDeclSpecifier() != null) {
			UMLType umlType = extractTypeObject(sourceFolder, filePath, fileContent, typeId);
			if(umlType != null) {
				umlType.locationInfo = new LocationInfo(sourceFolder, filePath, typeId, CodeElementType.TYPE, fileContent);
				return umlType;
			}
		}
		if(argument instanceof ICPPASTPackExpansionExpression pack) {
			UMLType umlType = cppTemplateArgument(sourceFolder, filePath, fileContent, pack.getPattern(), expanded);
			umlType.applyOperator(PACK_EXPANSION);
			return umlType;
		}
		//the parser does not know whether a name is a type or a constant
		if(argument instanceof IASTIdExpression idExpression) {
			return cppNamedType(sourceFolder, filePath, fileContent, idExpression.getName(), expanded);
		}
		return cppLeafType(sourceFolder, filePath, fileContent, argument, cppText(argument, expanded));
	}

	private static LeafType cppLeafType(String sourceFolder, String filePath, String fileContent, IASTNode node, String name) {
		LeafType leafType = new LeafType(name, Constants.CPP);
		((UMLType)leafType).locationInfo = new LocationInfo(sourceFolder, filePath, node, CodeElementType.TYPE, fileContent);
		return leafType;
	}

	private static String cppText(IASTNode node, boolean expanded) {
		String text = expanded ? node instanceof IASTExpression expression ? ASTSignatureUtil.getExpressionString(expression) : node.toString() : CppVisitor.singleLine(node.getRawSignature());
		return cleanTypeText(text).replace("::", ".");
	}

	private static boolean inObjectMacro(IASTNode node) {
		IASTNodeLocation[] locations = node.getNodeLocations();
		return locations.length == 1 && locations[0] instanceof IASTMacroExpansionLocation;
	}

	//the qualifiers written before the type, i.e., const struct for const struct A
	private void applyQualifiersBefore(String qualifiers) {
		if(!qualifiers.isEmpty()) {
			String[] words = qualifiers.split(" ");
			for(int i=words.length-1; i>=0; i--) {
				applyOperator(new TypeOperator(TypeOperator.Kind.QUALIFIER, words[i] + " ", null));
			}
		}
	}

	//the qualifiers written after the type, i.e., const for A const
	private void applyQualifiersAfter(String qualifiers) {
		if(!qualifiers.isEmpty()) {
			for(String word : qualifiers.split(" ")) {
				applyOperator(new TypeOperator(TypeOperator.Kind.QUALIFIER, " " + word, null));
			}
		}
	}

	private void applyPointerOperators(IASTDeclarator declarator, boolean expanded) {
		if(declarator != null) {
			for(IASTPointerOperator pointerOperator : declarator.getPointerOperators()) {
				String text = expanded ? pointerOperatorText(pointerOperator) : pointerOperator.getRawSignature().strip();
				applyOperator(new TypeOperator(pointerOperator instanceof ICPPASTReferenceOperator ? TypeOperator.Kind.REFERENCE : TypeOperator.Kind.POINTER, text.replace("::", "."), null));
			}
		}
	}

	private static final Pattern QUALIFIER_MACROS = Pattern.compile("(?:\\s|/\\*.*?\\*/)*((?:[A-Za-z_][A-Za-z0-9_]*(?:\\s|/\\*.*?\\*/)*)+)", Pattern.DOTALL);

	//the macros expanding to nothing between the type and the name of a variable, which stand where a qualifier stands, and are part of the type like it,
	//i.e., SQLITE_WIN32_VOLATILE in LONG SQLITE_WIN32_VOLATILE sqlite3_os_type = 0; changed to LONG volatile sqlite3_os_type = 0; (sqlite c549e28c os_win.c),
	//where the parser has neither the macro in the declaration specifier nor in the declarator, but not the calling conventions of functions, i.e., SQLITE_STDCALL in int SQLITE_STDCALL f()
	private static String qualifierMacros(String fileContent, IASTDeclSpecifier declSpecifier, IASTDeclarator declarator) {
		if(fileContent == null || declarator == null || declarator instanceof IASTFunctionDeclarator) {
			return "";
		}
		IASTFileLocation specifierLocation = declSpecifier.getFileLocation();
		IASTFileLocation declaratorLocation = declarator.getFileLocation();
		if(specifierLocation == null || declaratorLocation == null || !specifierLocation.getFileName().equals(declaratorLocation.getFileName())) {
			return "";
		}
		int start = specifierLocation.getNodeOffset() + specifierLocation.getNodeLength();
		int end = declaratorLocation.getNodeOffset();
		if(start >= end || end > fileContent.length()) {
			return "";
		}
		Matcher matcher = QUALIFIER_MACROS.matcher(fileContent.substring(start, end));
		if(!matcher.matches()) {
			return "";
		}
		return matcher.group(1).replaceAll("/\\*.*?\\*/", " ").trim().replaceAll("\\s+", " ");
	}

	//whether the node comes only from the expansion of a function-like macro called in the file, i.e., long in SYSCALL_DEFINE1(...) expanded to long sys_unshare(...)
	private static boolean inMacroCall(IASTNode node) {
		IASTNodeLocation[] locations = node.getNodeLocations();
		if(locations.length == 0) {
			return false;
		}
		for(IASTNodeLocation location : locations) {
			if(!(location instanceof IASTMacroExpansionLocation expansion) || !(expansion.getExpansion().getMacroDefinition() instanceof IASTPreprocessorFunctionStyleMacroDefinition)) {
				return false;
			}
		}
		return node.getRawSignature().contains("(");
	}

	//the text of a type specifier built from its AST, for a type written as a macro argument, whose tokens CDT does not give, i.e., unsigned long or struct clone_args
	private static String expandedText(IASTDeclSpecifier declSpecifier) {
		StringBuilder text = new StringBuilder();
		if(declSpecifier.isConst()) {
			text.append("const ");
		}
		if(declSpecifier.isVolatile()) {
			text.append("volatile ");
		}
		if(declSpecifier instanceof IASTSimpleDeclSpecifier simple) {
			if(simple.isSigned()) {
				text.append("signed ");
			}
			if(simple.isUnsigned()) {
				text.append("unsigned ");
			}
			if(simple.isShort()) {
				text.append("short ");
			}
			if(simple.isLong()) {
				text.append("long ");
			}
			if(simple.isLongLong()) {
				text.append("long long ");
			}
			String keyword = switch(simple.getType()) {
				case IASTSimpleDeclSpecifier.t_void -> "void";
				case IASTSimpleDeclSpecifier.t_char -> "char";
				case IASTSimpleDeclSpecifier.t_int -> "int";
				case IASTSimpleDeclSpecifier.t_float -> "float";
				case IASTSimpleDeclSpecifier.t_double -> "double";
				case IASTSimpleDeclSpecifier.t_bool -> "bool";
				case IASTSimpleDeclSpecifier.t_auto -> "auto";
				default -> text.isEmpty() || text.toString().matches("(const |volatile )*") ? ASTSignatureUtil.getSignature(declSpecifier) : "";
			};
			text.append(keyword);
		}
		else if(declSpecifier instanceof IASTNamedTypeSpecifier named) {
			text.append(named.getName().toString());
		}
		else if(declSpecifier instanceof IASTElaboratedTypeSpecifier elaborated) {
			text.append(elaborated.getKind() == IASTElaboratedTypeSpecifier.k_struct ? "struct " : elaborated.getKind() == IASTElaboratedTypeSpecifier.k_union ? "union " :
				elaborated.getKind() == IASTElaboratedTypeSpecifier.k_enum ? "enum " : "class ").append(elaborated.getName().toString());
		}
		else {
			return ASTSignatureUtil.getSignature(declSpecifier);
		}
		return text.toString().strip();
	}

	private static String pointerOperatorText(IASTPointerOperator pointerOperator) {
		if(pointerOperator instanceof ICPPASTReferenceOperator reference) {
			return reference.isRValueReference() ? "&&" : "&";
		}
		if(pointerOperator instanceof IASTPointer pointer) {
			return "*" + (pointer.isConst() ? " const" : "") + (pointer.isVolatile() ? " volatile" : "");
		}
		return pointerOperator.getRawSignature();
	}

	public static UMLType extractTypeObject(String sourceFolder, String filePath, String fileContent, ICPPASTBaseSpecifier baseSpecifier) {
		UMLType umlType = cppNamedType(sourceFolder, filePath, fileContent, baseSpecifier.getNameSpecifier(), inMacroCall(baseSpecifier));
		umlType.locationInfo = cppTypeLocation(sourceFolder, filePath, baseSpecifier, CodeElementType.TYPE, fileContent);
		if(baseSpecifier.isPackExpansion()) {
			umlType.applyOperator(PACK_EXPANSION);
		}
		return umlType;
	}

	//the specifiers and qualifiers around a C++ type are siblings of the type in the AST, i.e., static const int and public Base
	private static final Set<String> CPP_TYPE_SURROUNDING_KEYWORDS = Set.of("static", "extern", "inline", "virtual", "explicit", "constexpr", "consteval", "constinit",
			"const", "volatile", "mutable", "register", "thread_local", "typedef", "friend", "public", "protected", "private");

	//the C++ type is located without the specifiers and qualifiers around it, like its AST node, i.e., int in static const int
	static LocationInfo cppTypeLocation(String sourceFolder, String filePath, IASTNode declSpecifier, CodeElementType codeElementType, String fileContent) {
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, declSpecifier, codeElementType, fileContent);
		Set<String> specifierMacros = specifierMacros(declSpecifier);
		int start = locationInfo.getStartOffset();
		int end = locationInfo.getEndOffset();
		while(true) {
			int wordEnd = start;
			while(wordEnd < end && Character.isJavaIdentifierPart(fileContent.charAt(wordEnd))) {
				wordEnd++;
			}
			int next = wordEnd;
			while(next < end && Character.isWhitespace(fileContent.charAt(next))) {
				next++;
			}
			if(wordEnd == start || next == wordEnd || next >= end || !isSurroundingKeyword(fileContent.substring(start, wordEnd), specifierMacros))
				break;
			start = next;
		}
		while(true) {
			int wordStart = end;
			while(wordStart > start && Character.isJavaIdentifierPart(fileContent.charAt(wordStart - 1))) {
				wordStart--;
			}
			int previous = wordStart;
			while(previous > start && Character.isWhitespace(fileContent.charAt(previous - 1))) {
				previous--;
			}
			if(wordStart == end || previous == wordStart || previous <= start || !isSurroundingKeyword(fileContent.substring(wordStart, end), specifierMacros))
				break;
			end = previous;
		}
		if(start == locationInfo.getStartOffset() && end == locationInfo.getEndOffset())
			return locationInfo;
		return new LocationInfo(sourceFolder, filePath, start, end - start, end, codeElementType, fileContent);
	}

	private static boolean isSurroundingKeyword(String word, Set<String> specifierMacros) {
		return CPP_TYPE_SURROUNDING_KEYWORDS.contains(word) || specifierMacros.contains(word);
	}

	//the macros in the specifiers of a declaration that expand to specifiers or to nothing, which are not part of the type,
	//i.e., __always_inline defined as inline in static __always_inline long f(...)
	private static Set<String> specifierMacros(IASTNode declSpecifier) {
		Set<String> macros = new HashSet<>();
		for(IASTNodeLocation location : declSpecifier.getNodeLocations()) {
			if(location instanceof IASTMacroExpansionLocation expansionLocation) {
				IASTPreprocessorMacroDefinition definition = expansionLocation.getExpansion().getMacroDefinition();
				if(definition != null && !(definition instanceof IASTPreprocessorFunctionStyleMacroDefinition) && definition.getExpansion() != null) {
					boolean specifiers = true;
					for(String word : definition.getExpansion().trim().split("\\s+")) {
						if(!word.isEmpty() && !CPP_TYPE_SURROUNDING_KEYWORDS.contains(word)) {
							specifiers = false;
							break;
						}
					}
					if(specifiers) {
						macros.add(definition.getName().toString());
					}
				}
			}
		}
		return macros;
	}

	private static String withoutSpecifierMacros(String rawType, IASTNode declSpecifier) {
		for(String macro : specifierMacros(declSpecifier)) {
			rawType = rawType.replaceAll("\\b" + Pattern.quote(macro) + "\\b", "");
		}
		return rawType;
	}

	public static String cleanTypeText(String rawType) {
		if(rawType == null) {
			return "";
		}
		return rawType.replaceAll("\\b(static|public|extern|inline|virtual|explicit|friend|constexpr|consteval|constinit|_Noreturn)\\b", "")
				.trim()
				.replaceAll("\\s+", " ");
	}
}
