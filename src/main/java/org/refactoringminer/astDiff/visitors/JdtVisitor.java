package org.refactoringminer.astDiff.visitors;

import com.github.gumtreediff.gen.SyntaxException;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.Type;
import org.eclipse.jdt.core.compiler.IScanner;
import org.eclipse.jdt.core.compiler.ITerminalSymbols;
import org.eclipse.jdt.core.compiler.InvalidInputException;
import org.eclipse.jdt.core.dom.*;

import static com.github.gumtreediff.tree.TypeSet.type;

public class JdtVisitor  extends AbstractJdtVisitor {

    private static final Type INFIX_EXPRESSION_OPERATOR = type("INFIX_EXPRESSION_OPERATOR");
    private static final Type METHOD_INVOCATION_RECEIVER = type("METHOD_INVOCATION_RECEIVER");
    private static final Type METHOD_INVOCATION_ARGUMENTS = type("METHOD_INVOCATION_ARGUMENTS");
    private static final Type TYPE_DECLARATION_KIND = type("TYPE_DECLARATION_KIND");
    private static final Type ASSIGNMENT_OPERATOR = type("ASSIGNMENT_OPERATOR");
    private static final Type PREFIX_EXPRESSION_OPERATOR = type("PREFIX_EXPRESSION_OPERATOR");
    private static final Type POSTFIX_EXPRESSION_OPERATOR = type("POSTFIX_EXPRESSION_OPERATOR");
    private static final Type TAG_NAME = type("TAG_NAME");
    private static final Type TYPE_INHERITANCE_KEYWORD = type("TYPE_INHERITANCE_KEYWORD");
    private static final Type PERMITS_KEYWORD = type("PERMITS_KEYWORD");
    private static final Type THROWS_KEYWORD = type("THROWS_KEYWORD");

    private static final Type ARRAY_INITIALIZER = nodeAsSymbol(ASTNode.ARRAY_INITIALIZER);
    private static final Type SIMPLE_NAME = nodeAsSymbol(ASTNode.SIMPLE_NAME);

    protected IScanner scanner;

    public JdtVisitor(IScanner scanner) {
        super();
        this.scanner = scanner;
    }

    @Override
    public void preVisit(ASTNode n) {
        pushNode(n, getLabel(n));
    }

    public boolean visit(MethodInvocation i)  {
        if (i.getExpression() !=  null) {
            push(i, METHOD_INVOCATION_RECEIVER, "", i.getExpression().getStartPosition(),
                    i.getExpression().getLength());
            i.getExpression().accept(this);
            popNode();
        }
        //the type arguments follow the receiver, i.e., Collections.<String>emptyList(), so they are children of the invocation, not of the receiver
        for (Object argument : i.typeArguments()) {
            ((ASTNode) argument).accept(this);
        }
        pushNode(i.getName(), getLabel(i.getName()));
        popNode();
        if (i.arguments().size() >  0) {
            int startPos = ((ASTNode) i.arguments().get(0)).getStartPosition();
            int length = ((ASTNode) i.arguments().get(i.arguments().size() - 1)).getStartPosition()
                         + ((ASTNode) i.arguments().get(i.arguments().size() - 1)).getLength() -  startPos;
            push(i, METHOD_INVOCATION_ARGUMENTS,"", startPos , length);
            for (Object o : i.arguments()) {
                ((ASTNode) o).accept(this);

            }
            popNode();
        }
        return false;
    }

    protected String getLabel(ASTNode n) {
        //a qualified name is split into its qualifier and name, which carry the text, as a field access
        if (n instanceof QualifiedName)
            return "";
        else if (n instanceof Name)
            return ((Name) n).getFullyQualifiedName();
        else if (n instanceof PrimitiveType)
            return n.toString();
        else if (n instanceof Modifier)
            return n.toString();
        else if (n instanceof StringLiteral)
            return ((StringLiteral) n).getEscapedValue();
        //a text block is a string literal over lines, which an edit of its content changes as it changes a string literal
        else if (n instanceof TextBlock)
            return ((TextBlock) n).getEscapedValue();
        else if (n instanceof NumberLiteral)
            return ((NumberLiteral) n).getToken();
        else if (n instanceof CharacterLiteral)
            return ((CharacterLiteral) n).getEscapedValue();
        else if (n instanceof BooleanLiteral)
            return n.toString();
        else if (n instanceof TextElement)
            return n.toString();
        else
            return "";
    }

    @Override
    public boolean visit(TypeDeclaration d) {
        return true;
    }

    @Override
    public boolean visit(TagElement e) {
        if (e.getTagName() != null && !e.getTagName().isEmpty()) {
            push(e, TAG_NAME, e.getTagName(), e.getStartPosition(), e.getTagName().length());
            popNode();
        }
        return true;
    }

    @Override
    public boolean visit(SingleVariableDeclaration d) {
        if (d.isVarargs()) {
            pushNode(d, "");
            pushNode(d.getType(), type("VARARGS_TYPE"), d.getStartPosition(),
                    d.getName().getStartPosition() - 1 - d.getStartPosition());
            d.getType().accept(this);
            popNode();
            d.getName().accept(this);
            popNode();
            return false;
        }
        else
            return true;
    }

    @Override
    public void postVisit(ASTNode n) {
        if (n instanceof TypeDeclaration)
            handlePostVisit((TypeDeclaration) n);
        else if (n instanceof InfixExpression)
            handlePostVisit((InfixExpression) n);
        else if (n instanceof Assignment)
            handlePostVisit((Assignment)  n);
        else if (n instanceof PrefixExpression)
            handlePostVisit((PrefixExpression) n);
        else if (n instanceof PostfixExpression)
            handlePostVisit((PostfixExpression) n);
        else if (n instanceof ArrayCreation)
            handlePostVisit((ArrayCreation) n);
        else if (n instanceof MethodDeclaration)
            handlePostVisit((MethodDeclaration) n);
        else if (n instanceof RecordDeclaration)
            handlePostVisit((RecordDeclaration) n);
        else if (n instanceof EnumDeclaration)
            handlePostVisit((EnumDeclaration) n);
        else if (n instanceof TagElement)
            handlePostVisit((TagElement) n);

        popNode();
    }

    //JDT ends a tag before an inline tag it contains when the inline tag is not closed, i.e., {@link EurekaClient) whenever ... in the description,
    //which ends at the end of the line, so the tag is extended to the end of its last fragment
    private void handlePostVisit(TagElement e) {
        Tree t = this.trees.peek();
        int end = t.getEndPos();
        for (Tree c : t.getChildren())
            end = Math.max(end, c.getEndPos());
        if (end > t.getEndPos())
            t.setLength(end - t.getPos());
    }

    private void handlePostVisit(EnumDeclaration n) {
        if (!n.superInterfaceTypes().isEmpty()) {
            handleImplementsKeywordForDeclarations(n);
        }
    }

    private void handlePostVisit(RecordDeclaration n) {
        if (!n.superInterfaceTypes().isEmpty()) {
            handleImplementsKeywordForDeclarations(n);
        }
    }

    private void handleImplementsKeywordForDeclarations(AbstractTypeDeclaration n) {
        String keyword = "implements";
        Tree keywordSubtree = context.createTree(TYPE_INHERITANCE_KEYWORD, keyword);
        Tree t = this.trees.peek();
        if (t == null || t.getChildren() == null) return;
        PosAndLength keywordPl = searchKeywordPosition(n, keyword);
        keywordSubtree.setPos(keywordPl.pos);
        keywordSubtree.setLength(keywordPl.length);
        int index = 0;
        for (Tree c : t.getChildren()) {
            if (c.getType() != SIMPLE_NAME)
                index++;
            else {
                index += 1;
                break;
            }
        }
        t.insertChild(keywordSubtree, index);
    }

    private void handlePostVisit(MethodDeclaration n) {
        //Add throws keyword in case of having any exceptions
        if (!n.thrownExceptionTypes().isEmpty()) {
            String keyword = "throws";
            Tree t = this.trees.peek();
            if (t == null || t.getChildren() == null) return;
            Tree keywordSubtree = context.createTree(THROWS_KEYWORD, keyword);
            PosAndLength keywordPl = searchKeywordPosition(n, keyword);
            keywordSubtree.setPos(keywordPl.pos);
            keywordSubtree.setLength(keywordPl.length);
            int index = t.getChildren().size() - 1;
            index -= n.thrownExceptionTypes().size();
            t.insertChild(keywordSubtree, index);
        }
    }

    private void handlePostVisit(ArrayCreation c) {
        Tree t = this.trees.peek();
        if (t.getChild(1).getType() == ARRAY_INITIALIZER)
            return;
        for (int i = 1; i < t.getChild(0).getChildren().size(); i++) {
            Tree dim = t.getChild(0).getChild(i);
            if (t.getChildren().size() < 2)
                break;
            Tree expr = t.getChildren().remove(1);
            dim.addChild(expr);
        }
    }

    private void handlePostVisit(PostfixExpression e) {
        Tree t = this.trees.peek();
        String label  = e.getOperator().toString();
        Tree s = context.createTree(POSTFIX_EXPRESSION_OPERATOR, label);
        PosAndLength pl = searchPostfixExpressionPosition(e);
        s.setPos(pl.pos);
        s.setLength(pl.length);
        t.getChildren().add(1, s);
        s.setParent(t);
    }

    private PosAndLength searchPostfixExpressionPosition(PostfixExpression e) {
        Tree t = this.trees.peek();
        scanner.resetTo(t.getChild(0).getEndPos(), t.getEndPos());
        int pos = 0;
        int length = 0;
        try {
            int token = scanner.getNextToken();
            while (token != ITerminalSymbols.TokenNameEOF) {
                pos = scanner.getCurrentTokenStartPosition();
                length = scanner.getCurrentTokenEndPosition() - pos + 1;
                break;
            }
        }
        catch (InvalidInputException ex) {
            throw new SyntaxException(null, null, ex);
        }

        return new PosAndLength(pos, length);
    }

    private void handlePostVisit(PrefixExpression e) {
        Tree t = this.trees.peek();
        String label  = e.getOperator().toString();
        Tree s = context.createTree(PREFIX_EXPRESSION_OPERATOR, label);
        PosAndLength pl = searchPrefixExpressionPosition(e);
        s.setPos(pl.pos);
        s.setLength(pl.length);
        t.getChildren().add(0, s);
        s.setParent(t);
    }

    private PosAndLength searchPrefixExpressionPosition(PrefixExpression e) {
        Tree t = this.trees.peek();
        scanner.resetTo(t.getPos(), t.getChild(0).getPos());
        int pos = 0;
        int length = 0;
        try {
            int token = scanner.getNextToken();
            while (token != ITerminalSymbols.TokenNameEOF) {
                pos = scanner.getCurrentTokenStartPosition();
                length = scanner.getCurrentTokenEndPosition() - pos + 1;
                break;
            }
        }
        catch (InvalidInputException ex) {
            throw new SyntaxException(null, null, ex);
        }

        return new PosAndLength(pos, length);
    }

    private void handlePostVisit(Assignment a) {
        Tree t = this.trees.peek();
        String label  = a.getOperator().toString();
        PosAndLength pl = searchAssignmentOperatorPosition(a);
        //the assignment that JDT recovers from a syntax error has no operator in the code, i.e., a Groovy string "${x}y" as a statement
        if (pl.length == 0)
            return;
        Tree s = context.createTree(ASSIGNMENT_OPERATOR, label);
        s.setPos(pl.pos);
        s.setLength(pl.length);
        t.getChildren().add(1, s);
        s.setParent(t);
    }

    private PosAndLength searchAssignmentOperatorPosition(Assignment a) {
        Tree t = this.trees.peek();
        scanner.resetTo(t.getChild(0).getEndPos(), t.getChild(1).getPos());
        int pos = 0;
        int length = 0;
        try {
            int token = scanner.getNextToken();
            while (token != ITerminalSymbols.TokenNameEOF) {
                pos = scanner.getCurrentTokenStartPosition();
                length = scanner.getCurrentTokenEndPosition() - pos + 1;
                break;
            }
        }
        catch (InvalidInputException e) {
            throw new SyntaxException(null, null, e);
        }

        return new PosAndLength(pos, length);
    }

    private void handlePostVisit(InfixExpression e) {
        Tree t = this.trees.peek();
        String label  = e.getOperator().toString();
        PosAndLength pl = searchInfixOperatorPosition(e);
        //the infix expression that JDT recovers from a syntax error may have no operator in the code
        if (pl.length == 0)
            return;
        Tree s = context.createTree(INFIX_EXPRESSION_OPERATOR, label);
        s.setPos(pl.pos);
        s.setLength(pl.length);
        t.getChildren().add(1, s);
        s.setParent(t);
        //the operator before each extended operand, i.e., the second && in negated && isStartMin() && isEndMax()
        for (int i = 3; i < t.getChildren().size(); i += 2) {
            PosAndLength operator = searchInfixOperatorPosition(t.getChild(i - 1), t.getChild(i));
            if (operator.length == 0)
                break;
            Tree extendedOperator = context.createTree(INFIX_EXPRESSION_OPERATOR, label);
            extendedOperator.setPos(operator.pos);
            extendedOperator.setLength(operator.length);
            t.getChildren().add(i, extendedOperator);
            extendedOperator.setParent(t);
        }
    }

    private PosAndLength searchInfixOperatorPosition(InfixExpression e) {
        Tree t = this.trees.peek();
        return searchInfixOperatorPosition(t.getChild(0), t.getChild(1));
    }

    private PosAndLength searchInfixOperatorPosition(Tree operand1, Tree operand2) {
        scanner.resetTo(operand1.getEndPos(), operand2.getPos());
        int pos = 0;
        int length = 0;
        try {
            int token = scanner.getNextToken();
            while (token != ITerminalSymbols.TokenNameEOF) {
                pos = scanner.getCurrentTokenStartPosition();
                length = scanner.getCurrentTokenEndPosition() - pos + 1;
                break;
            }
        }
        catch (InvalidInputException ex) {
            throw new SyntaxException(null, null, ex);
        }

        return new PosAndLength(pos, length);
    }

    private void handlePostVisit(TypeDeclaration d) {
        String label = "class";
        if (d.isInterface())
            label = "interface";

        Tree s = context.createTree(TYPE_DECLARATION_KIND, label);
        PosAndLength pl = searchTypeDeclarationKindPosition(d);
        s.setPos(pl.pos);
        s.setLength(pl.length);
        int index = 0;
        Tree t = this.trees.peek();
        for (Tree c : t.getChildren()) {
            if (c.getType() != SIMPLE_NAME)
                index++;
            else
                break;
        }
        t.insertChild(s, index);
        index += 2;
        String typeParameter = "TypeParameter";
        while (t.getChildren().size() > index && t.getChild(index).getType().name.equals(typeParameter))
            index += 1; //Type parameters are always after the type declaration kind
        if (d.getSuperclassType() != null)
        {
            String keyword = "extends";
            Tree keywordSubtree = context.createTree(TYPE_INHERITANCE_KEYWORD, keyword);
            PosAndLength keywordPl = searchKeywordPosition(d, keyword);
            keywordSubtree.setPos(keywordPl.pos);
            keywordSubtree.setLength(keywordPl.length);
            t.insertChild(keywordSubtree, index);
            index += 1 + 1; //There is only one superclass always (can be simplified to 2)
        }
        if (!d.superInterfaceTypes().isEmpty()) {
            String keyword = "implements";
            if (d.isInterface())
                keyword = "extends"; //For interfaces, the keyword is 'extends' for super interfaces
            Tree keywordSubtree = context.createTree(TYPE_INHERITANCE_KEYWORD, keyword);
            PosAndLength keywordPl = searchKeywordPosition(d, keyword);
            keywordSubtree.setPos(keywordPl.pos);
            keywordSubtree.setLength(keywordPl.length);
            t.insertChild(keywordSubtree, index);
            //There might be more than one interface
            index += 1 + d.superInterfaceTypes().size();
        }
        if (!d.permittedTypes().isEmpty())
        {
            String keyword = "permits";
            Tree keywordSubtree = context.createTree(PERMITS_KEYWORD, keyword);
            PosAndLength keywordPl = searchKeywordPosition(d, keyword);
            keywordSubtree.setPos(keywordPl.pos);
            keywordSubtree.setLength(keywordPl.length);
            t.insertChild(keywordSubtree, index);
        }
    }

    private PosAndLength searchKeywordPosition(ASTNode d, String keyword) {
        int start = d.getStartPosition();
        int end = start + d.getLength();
        scanner.resetTo(start, end);
        int pos = 0;
        int length = 0;

        try {
            while (true) {
                int token = scanner.getNextToken();
                if (token == ITerminalSymbols.TokenNameEOF)
                    break;
                if ((keyword.equals("implements") && token == ITerminalSymbols.TokenNameimplements)
                    || (keyword.equals("extends") && token == ITerminalSymbols.TokenNameextends)
                    || (keyword.equals("throws") && token == ITerminalSymbols.TokenNamethrows)
                ) {
                    pos = scanner.getCurrentTokenStartPosition();
                    length = scanner.getCurrentTokenEndPosition() - pos + 1;
                    break;
                }
                //permits is an identifier before Java 17 and a restricted keyword token from Java 17, so it is found by its text
                if (keyword.equals("permits")) {
                    char[] tokenChars = scanner.getCurrentTokenSource();
                    if (String.valueOf(tokenChars).equals(keyword)) {
                        pos = scanner.getCurrentTokenStartPosition();
                        length = scanner.getCurrentTokenEndPosition() - pos + 1;
                        break;
                    }
                }
            }
        } catch (InvalidInputException e) {
            throw new SyntaxException(null, null, e);
        }

        return new PosAndLength(pos, length);
    }

    private PosAndLength searchTypeDeclarationKindPosition(TypeDeclaration d) {
        int start = d.getStartPosition();
        int end = start + d.getLength();
        scanner.resetTo(start, end);
        int pos = 0;
        int length = 0;
        try {
            int prevToken = -1;
            while (true) {
                int token = scanner.getNextToken();
                if ((token == ITerminalSymbols.TokenNameclass || token == ITerminalSymbols.TokenNameinterface)
                    && prevToken != ITerminalSymbols.TokenNameDOT) {
                    pos = scanner.getCurrentTokenStartPosition();
                    length = scanner.getCurrentTokenEndPosition() - pos + 1;
                    break;
                }
                prevToken = token;
            }
        }
        catch (InvalidInputException e) {
            throw new SyntaxException(null, null, e);
        }
        return new PosAndLength(pos, length);
    }

    public static class PosAndLength {
        public int pos;

        public int length;

        public PosAndLength(int pos, int length) {
            this.pos = pos;
            this.length = length;
        }
    }

}