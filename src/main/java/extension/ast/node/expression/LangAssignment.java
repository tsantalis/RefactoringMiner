package extension.ast.node.expression;

import java.util.ArrayList;
import java.util.List;

import extension.ast.node.LangASTNode;
import extension.ast.node.LangType;
import extension.ast.node.NodeTypeEnum;
import extension.ast.node.PositionInfo;
import extension.ast.node.literal.LangStringLiteral;
import extension.ast.visitor.LangASTVisitor;

public class LangAssignment extends LangExpression {
    private String operator;
    private LangASTNode leftSide;
    private LangASTNode rightSide;
    //the annotation of an annotated assignment, i.e., Final in MAX_COMMENT_CHARS: Final = 60_000
    private LangType typeAnnotation;
    //the type of a type alias, i.e., list[float] in type Vector = list[float], or null for the other assignments
    private LangType aliasedType;
    //the type parameters of a type alias statement, i.e., T in type Pair[T] = tuple[T, T]
    private List<LangASTNode> typeParameters = new ArrayList<>();

    public LangAssignment() {super(NodeTypeEnum.ASSIGNMENT);}

    public LangAssignment(String operator, LangASTNode leftSide, LangASTNode rightSide, PositionInfo positionInfo) {
        super(NodeTypeEnum.ASSIGNMENT, positionInfo);
        this.operator = operator;
        this.leftSide = leftSide;
        this.rightSide = rightSide;
        addChild(leftSide);
        addChild(rightSide);
    }

    public LangAssignment(String operator, LangASTNode leftSide, LangASTNode rightSide, int startLine, int startChar, int endLine, int endChar, int startColumn, int endColumn) {
        super(NodeTypeEnum.ASSIGNMENT, startLine, startChar, endLine, endChar, startColumn, endColumn);
        this.operator = operator;
        this.leftSide = leftSide;
        this.rightSide = rightSide;
        addChild(leftSide);
        addChild(rightSide);
    }


    @Override
    public void accept(LangASTVisitor visitor) {
        visitor.visit(this);
    }

    public String getOperator() {
        return operator;
    }

    //an augmented assignment updates the variable it assigns instead of binding it, i.e., missing += [...], unlike missing = [...], x := 1 or type X = int
    public boolean isAugmented() {
        return operator != null && operator.length() > 1 && operator.endsWith("=") && !operator.equals(":=");
    }

    public void setOperator(String operator) {
        this.operator = operator;
    }

    public LangASTNode getLeftSide() {
        return leftSide;
    }

    public void setLeftSide(LangASTNode leftSide) {
        this.leftSide = leftSide;
    }

    public LangASTNode getRightSide() {
        return rightSide;
    }

    public void setRightSide(LangASTNode rightSide) {
        this.rightSide = rightSide;
    }

    public LangType getTypeAnnotation() {
        return typeAnnotation;
    }

    public void setTypeAnnotation(LangType typeAnnotation) {
        this.typeAnnotation = typeAnnotation;
    }

    public LangType getAliasedType() {
        return aliasedType;
    }

    public void setAliasedType(LangType aliasedType) {
        this.aliasedType = aliasedType;
    }

    //the type declared by the annotation, which a bare Final qualifier does not declare (PEP 591), so the type comes from the value,
    //i.e., null for MAX_BYTES: Final = 10 and int for MAX_BYTES: Final[int] = 10, also with typing.Final
    public LangType getDeclaredType() {
        if (typeAnnotation != null && typeAnnotation.kind() == LangType.Kind.NAMED && (typeAnnotation.name().equals("Final") || typeAnnotation.name().endsWith(".Final"))) {
            return typeAnnotation.components().size() == 1 ? typeAnnotation.components().get(0) : null;
        }
        return typeAnnotation;
    }

    public List<LangASTNode> getTypeParameters() {
        return typeParameters;
    }

    public void setTypeParameters(List<LangASTNode> typeParameters) {
        this.typeParameters = typeParameters;
    }

    //the call of the PEP 695 runtime constructor of a type alias, named as the variable it is assigned to, i.e., typing.TypeAliasType and typing_extensions.TypeAliasType,
    //whose arguments are the name, the value and the type_params tuple, i.e., CodecT = compat.TypeAliasType("CodecT", Codec, type_params=(T,))
    public LangMethodInvocation typeAliasTypeCall() {
        if (rightSide instanceof LangMethodInvocation call && "TypeAliasType".equals(call.getName()) &&
                leftSide instanceof LangSimpleName name && typeAnnotation == null &&
                call.getArguments().size() >= 2 && call.getArguments().size() <= 3 &&
                call.getArguments().get(0) instanceof LangStringLiteral aliasName && name.getIdentifier().equals(aliasName.getValue())) {
            return call;
        }
        return null;
    }

    public String toString() {
        return "LangAssignment{" +
                "leftSide=" + leftSide +
                ", operator=" + "'" + operator + "'"+
                ", rightSide=" + rightSide +
                '}';
    }
}
