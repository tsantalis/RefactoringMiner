package extension.ast.node.declaration;

import extension.ast.node.LangASTNode;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.visitor.LangASTVisitor;
import gr.uom.java.xmi.Visibility;

/**
 * A C# property, i.e., public string Name { get; private set; } = "";, or public int Count => items.Count;
 * Modelled like a Kotlin property: the property is an attribute, and the accessors with a body are its custom getter and setter.
 */
public class LangPropertyDeclaration extends LangDeclaration {
    private final LangSimpleName langSimpleName;
    private final String typeName;
    private final PositionInfo typePositionInfo;
    private Visibility visibility;
    private LangASTNode initializer;
    //the accessors with a body or an expression body, i.e., get => field; an auto-accessor get; has none
    private LangMethodDeclaration getter;
    private LangMethodDeclaration setter;
    //the accessors written in the declaration, with bodies or not, i.e., get, set, init
    private final java.util.List<String> accessorKeywords = new java.util.ArrayList<>();

    public LangPropertyDeclaration(LangSimpleName langSimpleName, String typeName, PositionInfo typePositionInfo, PositionInfo positionInfo) {
        super(NodeTypeEnum.PROPERTY_DECLARATION, positionInfo);
        this.langSimpleName = langSimpleName;
        this.typeName = typeName;
        this.typePositionInfo = typePositionInfo;
        addChild(langSimpleName);
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    public LangSimpleName getLangSimpleName() {
        return langSimpleName;
    }

    public String getName() {
        return langSimpleName.getIdentifier();
    }

    public String getTypeName() {
        return typeName;
    }

    public PositionInfo getTypePositionInfo() {
        return typePositionInfo;
    }

    public Visibility getVisibility() {
        return visibility;
    }

    public void setVisibility(Visibility visibility) {
        this.visibility = visibility;
    }

    public LangASTNode getInitializer() {
        return initializer;
    }

    public void setInitializer(LangASTNode initializer) {
        this.initializer = initializer;
        addChild(initializer);
    }

    public LangMethodDeclaration getGetter() {
        return getter;
    }

    public void setGetter(LangMethodDeclaration getter) {
        this.getter = getter;
        addChild(getter);
    }

    public LangMethodDeclaration getSetter() {
        return setter;
    }

    public void setSetter(LangMethodDeclaration setter) {
        this.setter = setter;
        addChild(setter);
    }

    public java.util.List<String> getAccessorKeywords() {
        return accessorKeywords;
    }

    @Override
    public String toString() {
        return "LangPropertyDeclaration{" + typeName + " " + getName() + "}";
    }
}
