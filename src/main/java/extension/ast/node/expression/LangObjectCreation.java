package extension.ast.node.expression;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.LangType;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.visitor.LangASTVisitor;

/**
 * A C# creation: new T(args) { init }, target-typed new(args), new T[n], new T[] { ... } or new[] { ... }; an anonymous new { A = 1 } is a LangDictionaryLiteral
 */
public class LangObjectCreation extends LangExpression {
    //the written type, which a target-typed new() and an implicitly typed new[] do not have
    private final String typeName;
    private final LangType type;
    private final boolean array;
    private final List<LangASTNode> arguments = new ArrayList<>();
    //the argument names and passing modes in argument order, like those of a call
    private final List<String> argumentPrefixes = new ArrayList<>();
    //the text of the members set by the object initializer, i.e., A = 1 in new T { A = 1 }
    private final List<String> memberInitializers = new ArrayList<>();
    //the sizes of an array creation, i.e., n in new int[n]
    private final List<LangASTNode> dimensions = new ArrayList<>();
    //the text after the type and arguments, i.e., [] or [,] of an array type
    private final String rankSpecifiers;
    //the object, collection or array initializer
    private LangASTNode initializer;

    public LangObjectCreation(PositionInfo positionInfo, LangType type, String typeName, boolean array, String rankSpecifiers) {
        super(NodeTypeEnum.OBJECT_CREATION, positionInfo);
        this.typeName = typeName;
        this.type = type;
        this.array = array;
        this.rankSpecifiers = rankSpecifiers;
    }

    public void addArgument(LangASTNode argument) {
        arguments.add(argument);
        addChild(argument);
    }

    public void addDimension(LangASTNode dimension) {
        dimensions.add(dimension);
        addChild(dimension);
    }

    public void setInitializer(LangASTNode initializer) {
        this.initializer = initializer;
        if (initializer != null) addChild(initializer);
    }

    public String getTypeName() {
        return typeName;
    }

    public LangType getType() {
        return type;
    }

    public boolean isArray() {
        return array;
    }

    public List<LangASTNode> getArguments() {
        return arguments;
    }

    public List<String> getArgumentPrefixes() {
        return argumentPrefixes;
    }

    public List<String> getMemberInitializers() {
        return memberInitializers;
    }

    public List<LangASTNode> getDimensions() {
        return dimensions;
    }

    public String getRankSpecifiers() {
        return rankSpecifiers;
    }

    public LangASTNode getInitializer() {
        return initializer;
    }

    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    @Override
    public String toString() {
        return "LangObjectCreation{typeName=" + typeName + ", array=" + array + ", arguments=" + arguments + ", initializer=" + initializer + "}";
    }
}
