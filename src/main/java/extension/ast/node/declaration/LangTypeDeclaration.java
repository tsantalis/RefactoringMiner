package extension.ast.node.declaration;

import extension.ast.node.LangASTNode;
import extension.ast.node.LangType;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.node.expression.LangAssignment;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.metadata.LangAnnotation;
import extension.ast.node.metadata.comment.LangComment;
import extension.ast.visitor.LangASTVisitor;
import gr.uom.java.xmi.Visibility;

import java.util.ArrayList;
import java.util.List;

// Class representing a type (e.g., class or interface)
public class LangTypeDeclaration extends LangDeclaration {
    private String name;
    private List<LangMethodDeclaration> methods = new ArrayList<>();
    private List<LangAssignment> classLevelAssignments = new ArrayList<>();
    private List<LangASTNode> statements = new ArrayList<>();
    private List<LangSimpleName> superClassNames = new ArrayList<>();
    //the types of the Python base classes in the order of their names, i.e., Generic[T] in class Box(Generic[T])
    private List<LangType> superClassTypes = new ArrayList<>();
    private Visibility visibility;
    private boolean isAbstract;
    private boolean isInterface;
    private boolean isFinal;
    private boolean isStatic;
    private boolean isEnum;
    private boolean isAnnotation;
    private boolean isSealed;
    private boolean isRecord;
    private boolean isTopLevel;
    private String actualSignature;
    //C#: the namespace of the type, its kind beyond the flags above, and its members that Python models differently
    private String namespaceName;
    private boolean isStruct;
    private boolean isDelegate;
    private final List<LangSingleVariableDeclaration> typeParameters = new ArrayList<>();
    private final List<LangSingleVariableDeclaration> fields = new ArrayList<>();
    private final List<LangPropertyDeclaration> properties = new ArrayList<>();
    private final List<LangTypeDeclaration> nestedTypes = new ArrayList<>();
    private List<LangComment> comments = new ArrayList<>();
    private List<LangAnnotation> langAnnotations = new ArrayList<>();


    public LangTypeDeclaration() {super(NodeTypeEnum.TYPE_DECLARATION);}

    public LangTypeDeclaration(PositionInfo positionInfo) {
        super(NodeTypeEnum.TYPE_DECLARATION, positionInfo);
    }

    public LangTypeDeclaration(int startLine, int startChar, int endLine, int endChar, int startColumn, int endColumn) {
        super(NodeTypeEnum.TYPE_DECLARATION, startLine, startChar, endLine, endChar, startColumn, endColumn);
    }

    public LangTypeDeclaration(NodeTypeEnum nodeType, PositionInfo positionInfo, String name, List<LangMethodDeclaration> methods, Visibility visibility, boolean isAbstract, boolean isInterface, boolean isFinal, boolean isStatic, boolean isEnum, boolean isAnnotation, boolean isSealed, boolean isRecord, boolean isTopLevel, String actualSignature) {
        super(nodeType, positionInfo);
        this.name = name;
        this.methods = methods;
        this.visibility = visibility;
        this.isAbstract = isAbstract;
        this.isInterface = isInterface;
        this.isFinal = isFinal;
        this.isStatic = isStatic;
        this.isEnum = isEnum;
        this.isAnnotation = isAnnotation;
        this.isSealed = isSealed;
        this.isRecord = isRecord;
        this.isTopLevel = isTopLevel;
        this.actualSignature = actualSignature;
    }

    public void addMethod(LangMethodDeclaration method) {
        methods.add(method);
        addChild(method);
    }

    public void addAssignment(LangAssignment assignment) {
        classLevelAssignments.add(assignment);
        addChild(assignment);
    }

    public void addComment(LangComment comment) {
        comments.add(comment);
        addChild(comment);
    }

    public void addStatement(LangASTNode statement) {
        statements.add(statement);
        addChild(statement);
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<LangMethodDeclaration> getMethods() {
        return methods;
    }

    public void setMethods(List<LangMethodDeclaration> methods) {
        this.methods = methods;
    }

    public Visibility getVisibility() {
        return visibility;
    }

    public void setVisibility(Visibility visibility) {
        this.visibility = visibility;
    }

    public boolean isAbstract() {
        return isAbstract;
    }

    public void setAbstract(boolean anAbstract) {
        isAbstract = anAbstract;
    }

    public boolean isInterface() {
        return isInterface;
    }

    public void setInterface(boolean anInterface) {
        isInterface = anInterface;
    }

    public boolean isFinal() {
        return isFinal;
    }

    public void setFinal(boolean aFinal) {
        isFinal = aFinal;
    }

    public boolean isStatic() {
        return isStatic;
    }

    public void setStatic(boolean aStatic) {
        isStatic = aStatic;
    }

    public boolean isEnum() {
        return isEnum;
    }

    public void setEnum(boolean anEnum) {
        isEnum = anEnum;
    }

    public boolean isAnnotation() {
        return isAnnotation;
    }

    public void setAnnotation(boolean annotation) {
        isAnnotation = annotation;
    }

    public boolean isSealed() {
        return isSealed;
    }

    public void setSealed(boolean sealed) {
        isSealed = sealed;
    }

    public boolean isRecord() {
        return isRecord;
    }

    public void setRecord(boolean record) {
        isRecord = record;
    }

    public boolean isTopLevel() {
        return isTopLevel;
    }

    public void setTopLevel(boolean topLevel) {
        isTopLevel = topLevel;
    }

    public String getActualSignature() {
        return actualSignature;
    }

    public void setActualSignature(String actualSignature) {
        this.actualSignature = actualSignature;
    }

    public List<LangType> getSuperClassTypes() {
        return superClassTypes;
    }

    public List<LangSimpleName> getSuperClassNames() {
        return superClassNames;
    }

    public void setSuperClassNames(List<LangSimpleName> superClassNames) {
        this.superClassNames = superClassNames;
    }

    public List<LangComment> getComments() {
        return comments;
    }

    public void setComments(List<LangComment> comments) {
        this.comments = comments;
    }


    public List<LangAnnotation> getLangAnnotations() {
        return langAnnotations;
    }

    public void setLangAnnotations(List<LangAnnotation> annotations) {
        this.langAnnotations = annotations;
        for (LangAnnotation annotation : annotations) {
            addChild(annotation);
        }
    }

    public List<LangAssignment> getClassLevelAssignments() {
        return classLevelAssignments;
    }

    public List<LangASTNode> getStatements() {
        return statements;
    }

    public String toString() {
        return "LangTypeDeclaration{" +
                "name='" + name + '\'' +
                ", methods=" + methods +
                '}';
    }


    public String getNamespaceName() {
        return namespaceName;
    }

    public void setNamespaceName(String namespaceName) {
        this.namespaceName = namespaceName;
    }

    public boolean isStruct() {
        return isStruct;
    }

    public void setStruct(boolean struct) {
        isStruct = struct;
    }

    public boolean isDelegate() {
        return isDelegate;
    }

    public void setDelegate(boolean delegate) {
        isDelegate = delegate;
    }

    public List<LangSingleVariableDeclaration> getTypeParameters() {
        return typeParameters;
    }

    public void addTypeParameter(LangSingleVariableDeclaration typeParameter) {
        typeParameters.add(typeParameter);
        addChild(typeParameter);
    }

    //the fields and the enum members, one declaration per declarator, i.e., two for int a, b;
    public List<LangSingleVariableDeclaration> getFields() {
        return fields;
    }

    public void addField(LangSingleVariableDeclaration field) {
        fields.add(field);
        addChild(field);
    }

    public List<LangPropertyDeclaration> getProperties() {
        return properties;
    }

    public void addProperty(LangPropertyDeclaration property) {
        properties.add(property);
        addChild(property);
    }

    public List<LangTypeDeclaration> getNestedTypes() {
        return nestedTypes;
    }

    public void addNestedType(LangTypeDeclaration nestedType) {
        nestedTypes.add(nestedType);
        addChild(nestedType);
    }
}
