package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.kotlin.KtNodeTypes;
import org.jetbrains.kotlin.com.intellij.lang.ASTNode;
import org.jetbrains.kotlin.com.intellij.psi.PsiComment;
import org.jetbrains.kotlin.com.intellij.psi.PsiElement;
import org.jetbrains.kotlin.com.intellij.psi.PsiWhiteSpace;
import org.jetbrains.kotlin.com.intellij.psi.tree.IElementType;
import org.jetbrains.kotlin.lexer.KtTokens;
import org.jetbrains.kotlin.psi.KtDeclaration;

/**
 * Prints a Kotlin PSI element in a canonical form, like ASTFlattener for Java, PyASTFlattener for Python and TypeScriptFlattener for TypeScript,
 * so that the strings of statements and expressions do not depend on how the source was formatted:
 * <ul>
 * <li>the spacing of the Kotlin coding conventions, i.e., {@code foo(a, b)}, {@code x = y}, {@code a + b}, {@code x: Int}, {@code a?.b!!}, {@code 0..n}, {@code Foo::class}</li>
 * <li>a line break inside an expression is a space or nothing, i.e., a call chain or an argument list split over several lines is printed on one line</li>
 * <li>a lambda holding a single statement printed on one line, which is not a declaration, is printed on one line, like a Java lambda with an expression body, i.e., {@code { x -> foo(x) }},
 * and otherwise with one statement per line, like a Java lambda with a block body; the blocks of functions, ifs, loops and trys, the body of an object expression and the entries of a when
 * are always printed one per line, like Java blocks</li>
 * <li>no indentation, so that the text of a node is the same wherever it is printed, i.e., in the extracted method and in the original one</li>
 * <li>comments, trailing commas and the semicolons ending statements are dropped, while string templates keep their source text</li>
 * </ul>
 * The text of a node is printed the same as part of its parent, i.e., the text of a call chain is the text of its receiver, a dot and the text of its selector.
 */
public class KotlinFlattener {
	private final StringBuilder sb = new StringBuilder();
	//the last token printed, or null at the start
	private ASTNode last;
	//whether the source had a white space or a comment after the last token printed
	private boolean space;

	private KotlinFlattener() {}

	public static String flatten(PsiElement element) {
		return flatten(element.getNode());
	}

	private static String flatten(ASTNode node) {
		KotlinFlattener printer = new KotlinFlattener();
		printer.print(node);
		return printer.sb.toString();
	}

	private void print(ASTNode node) {
		IElementType type = node.getElementType();
		if(node.getPsi() instanceof PsiWhiteSpace || node.getPsi() instanceof PsiComment) {
			space = true;
			return;
		}
		if(node.getTextLength() == 0) {
			return;
		}
		if(type == KtNodeTypes.STRING_TEMPLATE) {
			//the source text of a string, including its template entries
			emit(node);
			return;
		}
		if(type == KtNodeTypes.FUNCTION_LITERAL) {
			printLambda(node);
			return;
		}
		if(type == KtNodeTypes.BLOCK && node.findChildByType(KtTokens.LBRACE) != null) {
			printBraces(node, null, statements(node), true);
			return;
		}
		if(type == KtNodeTypes.CLASS_BODY) {
			printBraces(node, null, statements(node), true);
			return;
		}
		if(type == KtNodeTypes.WHEN) {
			//the header of a when, then its entries
			for(ASTNode child = node.getFirstChildNode(); child != null; child = child.getTreeNext()) {
				if(child.getElementType() == KtTokens.LBRACE) {
					break;
				}
				print(child);
			}
			printBraces(node, null, statements(node), true);
			return;
		}
		if(node.getFirstChildNode() == null) {
			if(type == KtTokens.SEMICOLON || isTrailingComma(node)) {
				return;
			}
			emit(node);
			return;
		}
		for(ASTNode child = node.getFirstChildNode(); child != null; child = child.getTreeNext()) {
			print(child);
		}
	}

	//the statements, declarations or when entries between the braces of a node
	private static List<ASTNode> statements(ASTNode node) {
		List<ASTNode> statements = new ArrayList<>();
		boolean inside = false;
		for(ASTNode child = node.getFirstChildNode(); child != null; child = child.getTreeNext()) {
			IElementType type = child.getElementType();
			if(type == KtTokens.LBRACE) {
				inside = true;
			}
			else if(type == KtTokens.RBRACE) {
				break;
			}
			else if(inside && !(child.getPsi() instanceof PsiWhiteSpace) && !(child.getPsi() instanceof PsiComment) && type != KtTokens.SEMICOLON && child.getTextLength() > 0) {
				statements.add(child);
			}
		}
		return statements;
	}

	private void printLambda(ASTNode functionLiteral) {
		//the parameters and the arrow, i.e., x, y -> in { x, y -> x + y }
		StringBuilder header = new StringBuilder();
		List<ASTNode> statements = new ArrayList<>();
		KotlinFlattener headerPrinter = new KotlinFlattener();
		for(ASTNode child = functionLiteral.getFirstChildNode(); child != null; child = child.getTreeNext()) {
			IElementType type = child.getElementType();
			if(type == KtNodeTypes.VALUE_PARAMETER_LIST || type == KtTokens.ARROW) {
				headerPrinter.print(child);
			}
			else if(type == KtNodeTypes.BLOCK) {
				for(ASTNode statement = child.getFirstChildNode(); statement != null; statement = statement.getTreeNext()) {
					if(!(statement.getPsi() instanceof PsiWhiteSpace) && !(statement.getPsi() instanceof PsiComment) && statement.getElementType() != KtTokens.SEMICOLON && statement.getTextLength() > 0) {
						statements.add(statement);
					}
				}
			}
		}
		header.append(headerPrinter.sb);
		//a lambda holding a declaration is printed like a Java lambda with a block body, i.e., { val x = f()\n }
		boolean declaration = statements.size() == 1 && statements.get(0).getPsi() instanceof KtDeclaration;
		printBraces(functionLiteral, header.length() > 0 ? header.toString() : null, statements, declaration);
	}

	//braces holding statements: on one line when there is a single statement printed on one line and the braces are not always multi-line, otherwise one statement per line, like a Java block
	private void printBraces(ASTNode owner, String header, List<ASTNode> statements, boolean multiLine) {
		ASTNode lbrace = owner.findChildByType(KtTokens.LBRACE);
		emit(lbrace);
		List<String> texts = new ArrayList<>();
		for(ASTNode statement : statements) {
			texts.add(flatten(statement));
		}
		if(!multiLine) {
			multiLine = texts.size() > 1 || (texts.size() == 1 && texts.get(0).contains("\n"));
		}
		if(header != null) {
			sb.append(" ").append(header);
		}
		if(texts.isEmpty()) {
			if(header != null) {
				sb.append(" ");
			}
		}
		else if(multiLine) {
			sb.append("\n");
			for(String text : texts) {
				sb.append(text).append("\n");
			}
		}
		else {
			sb.append(" ").append(texts.get(0)).append(" ");
		}
		sb.append("}");
		ASTNode rbrace = owner.findChildByType(KtTokens.RBRACE);
		last = rbrace != null ? rbrace : lbrace;
		space = false;
	}

	//a comma followed only by a closing bracket or an arrow, i.e., foo(a, b,) or 1, 2, -> x
	private static boolean isTrailingComma(ASTNode node) {
		if(node.getElementType() != KtTokens.COMMA) {
			return false;
		}
		ASTNode next = node.getTreeNext();
		while(next != null && (next.getPsi() instanceof PsiWhiteSpace || next.getPsi() instanceof PsiComment)) {
			next = next.getTreeNext();
		}
		if(next == null) {
			return true;
		}
		IElementType type = next.getElementType();
		return type == KtTokens.RPAR || type == KtTokens.RBRACKET || type == KtTokens.GT || type == KtTokens.ARROW || type == KtTokens.RBRACE;
	}

	private void emit(ASTNode token) {
		if(last != null) {
			sb.append(separator(last, token, space));
		}
		sb.append(token.getText());
		last = token;
		space = false;
	}

	private static String separator(ASTNode previous, ASTNode next, boolean space) {
		IElementType p = previous.getElementType();
		IElementType n = next.getElementType();
		//no space before the closing brackets, the separators and the member accesses
		if(n == KtTokens.RPAR || n == KtTokens.RBRACKET || n == KtTokens.COMMA || n == KtTokens.SEMICOLON || n == KtTokens.DOT || n == KtTokens.SAFE_ACCESS || n == KtTokens.EXCLEXCL) {
			return "";
		}
		//no space after the opening brackets and the member accesses
		if(p == KtTokens.LPAR || p == KtTokens.LBRACKET || p == KtTokens.DOT || p == KtTokens.SAFE_ACCESS || p == KtTokens.COLONCOLON) {
			return "";
		}
		if(p == KtTokens.COMMA) {
			return " ";
		}
		//a callable reference, i.e., Foo::class, ::foo
		if(n == KtTokens.COLONCOLON) {
			return isWord(previous) || p == KtTokens.RPAR || p == KtTokens.RBRACKET || p == KtTokens.GT || p == KtTokens.QUEST || p == KtTokens.EXCLEXCL ? "" : " ";
		}
		//ranges, i.e., 0..n, 0..<n
		if(isOperator(previous, KtTokens.RANGE, KtTokens.RANGE_UNTIL) || isOperator(next, KtTokens.RANGE, KtTokens.RANGE_UNTIL)) {
			return "";
		}
		//type arguments and parameters, i.e., listOf<Int>(), Map<String, Int>
		if(isTypeBracket(next, KtTokens.LT) || isTypeBracket(next, KtTokens.GT) || isTypeBracket(previous, KtTokens.LT)) {
			return "";
		}
		//nullable types, i.e., String?
		if(n == KtTokens.QUEST && parentType(next) == KtNodeTypes.NULLABLE_TYPE) {
			return "";
		}
		//labels, i.e., return@forEach, this@Outer, super@Outer
		if(next.getText().startsWith("@") && (parentType(next) == KtNodeTypes.LABEL || isUnderLabelQualifier(next))) {
			return "";
		}
		//annotations, i.e., @Suppress("x")
		if(p == KtTokens.AT || (previous.getText().startsWith("@") && parentType(previous) == KtNodeTypes.ANNOTATION_ENTRY && n == KtTokens.LPAR)) {
			return "";
		}
		//prefix and postfix operators, i.e., -x, !b, ++i, i++, the spread operator *args
		if(isUnaryOperator(previous, KtNodeTypes.PREFIX_EXPRESSION) || (p == KtTokens.MUL && parentType(previous) == KtNodeTypes.VALUE_ARGUMENT)) {
			return "";
		}
		if(isUnaryOperator(next, KtNodeTypes.POSTFIX_EXPRESSION)) {
			return "";
		}
		//arguments and indices, i.e., foo(x), list[0]
		if(n == KtTokens.LPAR && parentType(next) == KtNodeTypes.VALUE_ARGUMENT_LIST) {
			return "";
		}
		if(n == KtTokens.LBRACKET && parentType(next) == KtNodeTypes.INDICES) {
			return "";
		}
		//parameters, i.e., fun foo(x: Int), fun(x: Int), constructor(x: Int), while catch (e: Exception) and suspend () -> Unit have a space
		if(n == KtTokens.LPAR && parentType(next) == KtNodeTypes.VALUE_PARAMETER_LIST) {
			if(p == KtTokens.IDENTIFIER || p == KtTokens.FUN_KEYWORD || p == KtTokens.CONSTRUCTOR_KEYWORD || p == KtTokens.GT) {
				return "";
			}
			return " ";
		}
		//the binary operators, the assignments, the arrows and the elvis operator, i.e., a + b, x = y, x as T, x is T, a ?: b, x -> y
		if(isBinaryOperator(previous) || isBinaryOperator(next)) {
			return " ";
		}
		//declarations with a type, i.e., x: Int, fun foo(): Int, while the supertypes of a class or an object have a space, i.e., object : Runnable
		if(n == KtTokens.COLON) {
			IElementType parent = parentType(next);
			return parent == KtNodeTypes.CLASS || parent == KtNodeTypes.OBJECT_DECLARATION || parent == KtNodeTypes.SECONDARY_CONSTRUCTOR ? " " : "";
		}
		if(p == KtTokens.COLON) {
			return " ";
		}
		//braces, i.e., foo { x }, if (c) { x } else { y }
		if(n == KtTokens.LBRACE || p == KtTokens.RBRACE) {
			return " ";
		}
		//keywords and names, i.e., val x, return x, is Foo, if (c) x else y
		if(isWord(previous) && isWord(next)) {
			return " ";
		}
		if((p == KtTokens.RPAR || p == KtTokens.RBRACKET) && isWord(next)) {
			return " ";
		}
		if(isWord(previous) && n == KtTokens.LPAR) {
			return KtTokens.KEYWORDS.contains(p) || KtTokens.SOFT_KEYWORDS.contains(p) ? " " : (space ? " " : "");
		}
		return space ? " " : "";
	}

	//a token that would be joined with an adjacent word, i.e., a name, a keyword, a number, a string or a character
	private static boolean isWord(ASTNode token) {
		String text = token.getText();
		if(text.isEmpty()) {
			return false;
		}
		char first = text.charAt(0);
		char lastChar = text.charAt(text.length() - 1);
		return Character.isJavaIdentifierPart(first) || first == '"' || first == '\'' || first == '`' ||
				Character.isJavaIdentifierPart(lastChar) || lastChar == '"' || lastChar == '\'' || lastChar == '`';
	}

	private static IElementType parentType(ASTNode node) {
		ASTNode parent = node.getTreeParent();
		return parent != null ? parent.getElementType() : null;
	}

	private static boolean isUnderLabelQualifier(ASTNode node) {
		ASTNode parent = node.getTreeParent();
		while(parent != null) {
			IElementType type = parent.getElementType();
			if(type == KtNodeTypes.LABEL_QUALIFIER) {
				return true;
			}
			if(type != KtNodeTypes.LABEL && parent.getFirstChildNode() != node) {
				return false;
			}
			node = parent;
			parent = parent.getTreeParent();
		}
		return false;
	}

	//the token of an operator of the given expression type, i.e., the minus of -x in a prefix expression
	private static boolean isUnaryOperator(ASTNode token, IElementType expressionType) {
		ASTNode parent = token.getTreeParent();
		return parent != null && parent.getElementType() == KtNodeTypes.OPERATION_REFERENCE && parent.getTreeParent() != null && parent.getTreeParent().getElementType() == expressionType;
	}

	private static boolean isOperator(ASTNode token, IElementType... operators) {
		IElementType type = token.getElementType();
		for(IElementType operator : operators) {
			if(type == operator && parentType(token) == KtNodeTypes.OPERATION_REFERENCE) {
				return true;
			}
		}
		return false;
	}

	private static boolean isTypeBracket(ASTNode token, IElementType bracket) {
		IElementType parent = parentType(token);
		return token.getElementType() == bracket && (parent == KtNodeTypes.TYPE_ARGUMENT_LIST || parent == KtNodeTypes.TYPE_PARAMETER_LIST);
	}

	//an operator with an operand on each side, an assignment of a declaration or a named argument, or an arrow
	private static boolean isBinaryOperator(ASTNode token) {
		IElementType type = token.getElementType();
		if(type == KtTokens.ARROW || type == KtTokens.EQ) {
			return true;
		}
		ASTNode parent = token.getTreeParent();
		if(parent != null && parent.getElementType() == KtNodeTypes.OPERATION_REFERENCE && parent.getTreeParent() != null) {
			IElementType expression = parent.getTreeParent().getElementType();
			return expression == KtNodeTypes.BINARY_EXPRESSION || expression == KtNodeTypes.BINARY_WITH_TYPE || expression == KtNodeTypes.IS_EXPRESSION;
		}
		return false;
	}
}
