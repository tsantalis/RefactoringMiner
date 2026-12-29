package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;
import java.util.regex.Pattern;

import org.eclipse.jdt.core.dom.ASTNode;
import org.refactoringminer.util.PathFileUtils;

import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.AbstractStatement;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.TryStatementObject;
import gr.uom.java.xmi.decomposition.Visitor;

public class UMLComment extends UMLAbstractDocumentation {

	//represents non-attached Javadocs found within method bodies
	private Optional<UMLJavadoc> javaDoc;
	private CompositeStatementObject parent;
	private String keyPath;
	private boolean markdown;
	private List<LocationInfo> previousLineLocations = new ArrayList<>();
	private static final Pattern EMPTY_LINES = Pattern.compile("(^\\s*$\\r?\\n)+", Pattern.MULTILINE);
	//the comment parsed as a statement of the language of its file (Java, Python, TypeScript/JavaScript, Kotlin, C, C++, C# or Rust), which the mappers of the operations containing the comment compare with their unmatched statements
	private Optional<String> codeStatement;
	//the text without the comment markers, computed once, since the comment pairing compares the texts of the comments many times
	private String plainText;
	//the comment follows code on its line, i.e., // TODO: Types in f(): Promise<any> { // TODO: Types, so it is not the comment of the code element in the next line
	private boolean endOfLine;

	public UMLComment(String text, LocationInfo locationInfo) {
		super(text, locationInfo);
		this.javaDoc = Optional.empty();
		if(text.startsWith("///"))
			markdown = true;
	}

	public boolean isEndOfLine() {
		return endOfLine;
	}

	public void setEndOfLine(boolean endOfLine) {
		this.endOfLine = endOfLine;
	}

	public void setJavaDoc(UMLJavadoc doc) {
		this.javaDoc = Optional.of(doc);
	}

	public Optional<UMLJavadoc> getJavaDoc() {
		return javaDoc;
	}

	public CompositeStatementObject getParent() {
		return parent;
	}

	public void setParent(CompositeStatementObject parent) {
		this.parent = parent;
	}

	//the keys of the nested type literal members enclosing the comment within an interface or type literal member (TypeScript)
	public String getKeyPath() {
		return keyPath;
	}

	public void setKeyPath(String keyPath) {
		this.keyPath = keyPath;
	}

	public List<LocationInfo> getPreviousLocations() {
		return previousLineLocations;
	}

	public void addPreviousLocation(LocationInfo info) {
		previousLineLocations.add(info);
	}

	public Optional<String> getCodeStatement() {
		if(codeStatement == null) {
			String filePath = getLocationInfo().getFilePath();
			String text = getText();
			if(PathFileUtils.isPythonFile(filePath)) {
				codeStatement = pythonCodeStatement(filePath, text);
			}
			else if(PathFileUtils.isTypeScriptFile(filePath)) {
				codeStatement = typeScriptCodeStatement(filePath, text);
			}
			else if(PathFileUtils.isKotlinFile(filePath)) {
				codeStatement = kotlinCodeStatement(filePath, text);
			}
			else if(PathFileUtils.isCppFile(filePath) || PathFileUtils.isCFile(filePath)) {
				codeStatement = cppCodeStatement(filePath, text);
			}
			else if(PathFileUtils.isCSharpFile(filePath)) {
				//the /// and /** */ documentation comments are never code, while //// is the StyleCop way to comment out code (SA1005), i.e., //// socket.Close();
				if(this.text.startsWith("////") && text.startsWith("/")) {
					text = text.substring(1);
				}
				codeStatement = isDocumentation() ? Optional.empty() : cSharpCodeStatement(filePath, text);
			}
			else if(PathFileUtils.isRustFile(filePath)) {
				//as in C#, //// is an ordinary comment
				if(this.text.startsWith("////") && text.startsWith("/")) {
					text = text.substring(1);
				}
				codeStatement = isRustDocumentation() ? Optional.empty() : rustCodeStatement(filePath, text);
			}
			else if(PathFileUtils.isJavaFile(filePath)) {
				if(text.startsWith("//")) {
					text = text.substring(2);
				}
				ASTNode node = JavaFileProcessor.processJavaBlock(text.trim());
				codeStatement = node != null ? Optional.of(Visitor.stringify(node)) : Optional.empty();
			}
			else {
				//a file of another language, whose comments are not parsed as code
				codeStatement = Optional.empty();
			}
		}
		return codeStatement;
	}

	//the Python statement commented out, as the model represents it, i.e., # outputs *= query_masks, or empty if the comment is not a single Python statement
	public static Optional<String> pythonCodeStatement(String filePath, String text) {
		String code = text.trim();
		if(code.isEmpty()) {
			return Optional.empty();
		}
		return singleStatement(PythonFileProcessor.parseOperations(filePath, "def __commented_code__():\n    " + code.replace("\n", "\n    ") + "\n"));
	}

	//the TypeScript/JavaScript statement commented out, as the model represents it, i.e., // this.status = 400; or empty if the comment is not a single statement
	//the async wrapper function accepts commented await expressions
	public static Optional<String> typeScriptCodeStatement(String filePath, String text) {
		String code = text.trim();
		if(code.isEmpty()) {
			return Optional.empty();
		}
		return singleStatement(TypeScriptFileProcessor.parseOperations(filePath, "async function __commented_code__() {\n" + code + "\n}\n"));
	}

	//the Kotlin statement commented out, as the model represents it, i.e., // socket.close(), or empty if the comment is not a single statement
	public static Optional<String> kotlinCodeStatement(String filePath, String text) {
		String code = text.trim();
		if(code.isEmpty()) {
			return Optional.empty();
		}
		return singleStatement(KotlinFileProcessor.parseOperations(filePath, "fun __commented_code__() {\n" + code + "\n}\n"));
	}

	//the C/C++ statement commented out, as the model represents it, i.e., // socket_.Close();, or empty if the comment is not a single statement
	public static Optional<String> cppCodeStatement(String filePath, String text) {
		String code = text.trim();
		if(code.isEmpty()) {
			return Optional.empty();
		}
		//a statement ends with ; or }, unlike the text of most comments, which is not parsed
		if(!code.endsWith(";") && !code.endsWith("}")) {
			return Optional.empty();
		}
		return singleStatement(CppFileProcessor.parseOperations(filePath, "void __commented_code__() {\n" + code + "\n}\n"));
	}

	//the C# statement commented out, as the model represents it, i.e., // socket.Close(); or empty if the comment is not a single statement;
	//the method is in a class, as the model has no methods outside classes, and async accepts commented await expressions
	public static Optional<String> cSharpCodeStatement(String filePath, String text) {
		String code = text.trim();
		if(code.isEmpty()) {
			return Optional.empty();
		}
		return singleStatement(CSharpFileProcessor.parseOperations(filePath, "class __CommentedCode__ {\nasync void __commented_code__() {\n" + code + "\n}\n}\n"));
	}

	//the Rust statement commented out, as the model represents it, i.e., // self.flush()?; or empty if the comment is not a single statement
	public static Optional<String> rustCodeStatement(String filePath, String text) {
		String code = text.trim();
		if(code.isEmpty()) {
			return Optional.empty();
		}
		return singleStatement(RustFileProcessor.parseOperations(filePath, "fn __commented_code__() {\n" + code + "\n}\n"));
	}

	//a Rust outer (/// or /** */) or inner (//! or /*! */) documentation comment, whose code examples are not commented-out code, while //// and /*** */ are ordinary comments
	private boolean isRustDocumentation() {
		return text.startsWith("//!") || text.startsWith("/*!") || isDocumentation() && !text.startsWith("/***");
	}

	//a C# /// or /** */ documentation comment
	private boolean isDocumentation() {
		return text.startsWith("///") && !text.startsWith("////") || text.startsWith("/**") && !text.startsWith("/**/");
	}

	//the operations declared in commented code, as the model represents them, or none when the commented code of the language is not parsed,
	//i.e., /*public void close() { ... }*/ in Java, #def build(self): ... in Python, // getLoss(): number { ... } in TypeScript or // fun close() { ... } in Kotlin, where a commented method is parsed in a class,
	//or // void Close() { ... } in C/C++, or // public void Close() { ... } in C#, where a commented method is parsed in a class, or // fn close(&self) { ... } in Rust;
	//a language is supported by adding its parser here
	public static List<UMLOperation> commentedOperations(String filePath, String code) {
		List<UMLOperation> operations = null;
		if(PathFileUtils.isJavaFile(filePath)) {
			operations = JavaFileProcessor.parseOperations(filePath, code);
		}
		else if(PathFileUtils.isPythonFile(filePath)) {
			operations = PythonFileProcessor.parseOperations(filePath, code);
		}
		else if(PathFileUtils.isTypeScriptFile(filePath)) {
			operations = TypeScriptFileProcessor.parseOperations(filePath, code);
			if(operations == null || operations.isEmpty()) {
				operations = TypeScriptFileProcessor.parseOperations(filePath, "class __CommentedCode__ {\n" + code + "\n}\n");
			}
		}
		else if(PathFileUtils.isKotlinFile(filePath)) {
			operations = KotlinFileProcessor.parseOperations(filePath, code);
			if(operations == null || operations.isEmpty()) {
				operations = KotlinFileProcessor.parseOperations(filePath, "class __CommentedCode__ {\n" + code + "\n}\n");
			}
		}
		else if(PathFileUtils.isCppFile(filePath) || PathFileUtils.isCFile(filePath)) {
			operations = CppFileProcessor.parseOperations(filePath, code);
		}
		else if(PathFileUtils.isCSharpFile(filePath)) {
			operations = CSharpFileProcessor.parseOperations(filePath, code);
			if(operations == null || operations.isEmpty()) {
				operations = CSharpFileProcessor.parseOperations(filePath, "class __CommentedCode__ {\n" + code + "\n}\n");
			}
		}
		else if(PathFileUtils.isRustFile(filePath)) {
			operations = RustFileProcessor.parseOperations(filePath, code);
		}
		return operations != null ? operations : Collections.emptyList();
	}

	private static Optional<String> singleStatement(List<UMLOperation> operations) {
		if(operations != null && operations.size() == 1 && operations.get(0).getBody() != null) {
			List<AbstractStatement> statements = operations.get(0).getBody().getCompositeStatement().getStatements();
			if(statements.size() == 1 && statements.get(0) instanceof StatementObject statement) {
				return Optional.of(statement.getString());
			}
		}
		return Optional.empty();
	}

	public boolean isMarkdown() {
		return markdown;
	}

	@Override
	public String getText() {
		if(plainText == null) {
			plainText = computeText();
		}
		return plainText;
	}

	private String computeText() {
		if(locationInfo.getCodeElementType().equals(CodeElementType.LINE_COMMENT)) {
			String text = new String(this.text);
			if(text.startsWith("///")) {
				text = text.substring(3);
			}
			else if(text.startsWith("//")) {
				text = text.substring(2);
			}
			else if(text.startsWith("#")) {
				text = text.substring(1);
			}
			text = text.trim();
			return text;
		}
		else {
			StringBuilder sb = new StringBuilder();
			Scanner scanner = new Scanner(this.text);
			while (scanner.hasNextLine()) {
				String line = scanner.nextLine();
				line = line.trim();
				if(line.startsWith("/*")) {
					line = line.substring(2);
				}
				if(line.endsWith("*/")) {
					line = line.substring(0, line.length()-2);
				}
				if(line.startsWith("///")) {
					line = line.substring(3);
				}
				if(line.startsWith("//")) {
					line = line.substring(2);
				}
				if(line.startsWith("*")) {
					line = line.substring(1);
				}
				line = line.trim();
				sb.append(line).append("\n");
			}
			scanner.close();
			return sb.toString();
		}
	}

	public String toString() {
		StringBuilder sb = new StringBuilder();
		if(locationInfo.getCodeElementType().equals(CodeElementType.LINE_COMMENT)) {
			sb.append(locationInfo.getStartLine());
		}
		if(locationInfo.getCodeElementType().equals(CodeElementType.BLOCK_COMMENT)) {
			sb.append(locationInfo.getStartLine()).append("-").append(locationInfo.getEndLine());
		}
		sb.append(": ");
		sb.append(text);
		return sb.toString();
	}

	public boolean equalTextIgnoringEmptyLines(UMLComment other) {
		if(this.locationInfo.getCodeElementType().equals(CodeElementType.BLOCK_COMMENT) && other.locationInfo.getCodeElementType().equals(CodeElementType.BLOCK_COMMENT)) {
			String text1 = EMPTY_LINES.matcher(this.getText()).replaceAll("");
			String text2 = EMPTY_LINES.matcher(other.getText()).replaceAll("");
			if(text1.equals(text2)) {
				return true;
			}
			else if(text1.endsWith("\n") && text2.endsWith("\n")) {
				text1 = text1.substring(0, text1.length()-1);
				text2 = text2.substring(0, text2.length()-1);
				return text1.equals(text2 + "*") || text2.equals(text1 + "*");
			}
		}
		return false;
	}

	public boolean isCommentedCode() {
		Constants LANG = PathFileUtils.getLang(locationInfo.getFilePath());
		if(locationInfo.getCodeElementType().equals(CodeElementType.LINE_COMMENT)) {
			String text = getText();
			if(text.equals(LANG.OPEN_BLOCK) || text.equals(LANG.CLOSE_BLOCK) || text.equals(LANG.BREAK_STATEMENT) ||
					text.equals(LANG.CONTINUE_STATEMENT) || text.equals(LANG.RETURN_STATEMENT) ||
					text.equals(LANG.RETURN_TRUE) || text.equals(LANG.RETURN_FALSE) || text.equals(LANG.RETURN_NULL))
				return true;
		}
		return false;
	}

	public boolean nestedInCatchBlock() {
		if(parent != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT)) {
			TryStatementObject tryParent = (TryStatementObject)parent;
			for(CompositeStatementObject catchClause : tryParent.getCatchClauses()) {
				if(catchClause.getLocationInfo().subsumes(this.getLocationInfo()))
					return true;
			}
			if(tryParent.getFinallyClause() != null) {
				if(tryParent.getFinallyClause().getLocationInfo().subsumes(this.getLocationInfo()))
					return true;
			}
		}
		return false;
	}
}
