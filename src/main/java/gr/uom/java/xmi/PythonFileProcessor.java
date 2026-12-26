package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;
import org.refactoringminer.astDiff.utils.PythonTreeGenerator;

import com.github.gumtreediff.tree.TreeContext;

import extension.ast.builder.python.PyASTBuilder;
import extension.ast.node.LangASTNode;
import extension.base.Utf16CharStream;
import extension.base.lang.python.PythonLexer;
import extension.base.lang.python.PythonParser;
import extension.base.lang.python.PythonParsing;
import extension.umladapter.UMLAdapterUtil;
import extension.umladapter.UMLModelAdapter;
import gr.uom.java.xmi.LocationInfo.CodeElementType;

public class PythonFileProcessor {
	private UMLModel umlModel;

	public PythonFileProcessor(UMLModel umlModel) {
		this.umlModel = umlModel;
	}

	//a file whose parse tree is incomplete after a syntax error, i.e., for i in :, is skipped with a logged error,
	//so that the other files of the commit are still processed (Issue #1281)
	public void processPythonFile(String filePath, String fileContent, boolean astDiff) {
		//a separate model, so that a skipped file leaves no part of it in the model of the commit
		UMLModel fileModel = new UMLModel(Set.of());
		try {
			processPythonFile(fileModel, filePath, fileContent, astDiff);
		}
		catch(RuntimeException e) {
			System.err.println("Skipped " + filePath + " because of an error while processing it");
			e.printStackTrace();
			return;
		}
		this.umlModel.getCommentMap().putAll(fileModel.getCommentMap());
		this.umlModel.getTreeContextMap().putAll(fileModel.getTreeContextMap());
		fileModel.getClassList().forEach(this.umlModel::addClass);
		fileModel.getGeneralizationList().forEach(this.umlModel::addGeneralization);
	}

	private static void processPythonFile(UMLModel fileModel, String filePath, String fileContent, boolean astDiff) {
		//a single parse for the model and the AST diff tree
		ParseResult result = parse(fileContent);
		if(!result.errors.isEmpty()) {
			result = repairMissingCommas(filePath, fileContent, result);
		}
		CommonTokenStream tokens = result.tokens;
		PythonParser.File_inputContext parseTree = result.parseTree;
		LangASTNode ast = new PyASTBuilder().build(parseTree);
		fileModel.getCommentMap().put(filePath, comments(filePath, fileContent, result.content, tokens));
		if (astDiff) {
			TreeContext treeContext = PythonTreeGenerator.generate(result.content, tokens, parseTree);
			fileModel.getTreeContextMap().put(filePath, treeContext);
		}
		UMLModelAdapter.extractUMLEntities(ast, fileModel, filePath, fileContent);
	}

	//the comments and type comments of the token stream, so that the refactoring detection has them without the AST diff tree
	private static List<UMLComment> comments(String filePath, String fileContent, String content, CommonTokenStream tokens) {
		List<UMLComment> comments = new ArrayList<UMLComment>();
		String sourceFolder = UMLAdapterUtil.extractSourceFolder(filePath);
		tokens.fill();
		for(Token token : tokens.getTokens()) {
			if(token.getType() == PythonLexer.COMMENT || token.getType() == PythonLexer.TYPE_COMMENT) {
				int start = token.getStartIndex();
				int end = token.getStopIndex() + 1;
				LocationInfo location = new LocationInfo(sourceFolder, filePath, start, end - start, end, CodeElementType.LINE_COMMENT, fileContent);
				comments.add(new UMLComment(content.substring(start, end), location));
			}
		}
		return comments;
	}

	private record ParseResult(String content, CommonTokenStream tokens, PythonParser.File_inputContext parseTree, List<Token> errors) {}

	private static ParseResult parse(String content) {
		List<Token> errors = new ArrayList<Token>();
		BaseErrorListener listener = new BaseErrorListener() {
			@Override
			public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
				if(offendingSymbol instanceof Token token) {
					errors.add(token);
				}
			}
		};
		PythonLexer lexer = new PythonLexer(new Utf16CharStream(content));
		lexer.removeErrorListeners();
		CommonTokenStream tokens = new CommonTokenStream(lexer);
		PythonParser parser = new PythonParser(tokens);
		parser.removeErrorListeners();
		parser.addErrorListener(listener);
		PythonParser.File_inputContext parseTree = PythonParsing.fileInput(parser, tokens);
		return new ParseResult(content, tokens, parseTree, errors);
	}

	//a missing comma between two items in brackets, i.e., w_ppl=1. w_d=1 in a parameter list, or "name": "tsf" followed by "rho": ... in a dictionary,
	//is inserted in place of the whitespace before the second item, so that the offsets, lines and columns of the file do not change,
	//as long as each insertion reduces the syntax errors
	//otherwise, the argument or element in brackets that holds the first syntax error is blanked with spaces, i.e., the
	//dictionary entry missing its braces in sess.run([input_tensors], tx.global_mode(): EVAL), so that the call stays the value
	//of its statement instead of the parser breaking the statement into fragments
	private static ParseResult repairMissingCommas(String filePath, String fileContent, ParseResult result) {
		for(int i=0; i<20 && !result.errors.isEmpty(); i++) {
			int position = missingCommaPosition(result);
			String content;
			String repair;
			if(position != -1) {
				content = result.content.substring(0, position) + "," + result.content.substring(position + 1);
				repair = "a missing comma";
			}
			else {
				int[] argument = enclosingArgument(result);
				if(argument == null) {
					break;
				}
				position = argument[0];
				content = blank(result.content, argument[0], argument[1]);
				repair = "an argument with a syntax error";
			}
			ParseResult repaired = parse(content);
			if(repaired.errors.size() >= result.errors.size()) {
				break;
			}
			int line = (int)result.content.substring(0, position).chars().filter(c -> c == '\n').count() + 1;
			System.err.println("Repaired " + repair + " at line " + line + " of " + filePath);
			result = repaired;
		}
		for(Token error : result.errors) {
			System.err.println("line " + error.getLine() + ":" + error.getCharPositionInLine() + " syntax error at '" + error.getText() + "' in " + filePath);
		}
		return result;
	}

	private static int missingCommaPosition(ParseResult result) {
		List<Token> tokens = new ArrayList<Token>();
		for(Token token : result.tokens.getTokens()) {
			if(token.getChannel() == Token.DEFAULT_CHANNEL && token.getType() != Token.EOF) {
				tokens.add(token);
			}
		}
		int[] depth = new int[tokens.size()];
		int current = 0;
		for(int i=0; i<tokens.size(); i++) {
			depth[i] = current;
			int type = tokens.get(i).getType();
			if(type == PythonLexer.LPAR || type == PythonLexer.LSQB || type == PythonLexer.LBRACE) {
				current++;
			}
			else if((type == PythonLexer.RPAR || type == PythonLexer.RSQB || type == PythonLexer.RBRACE) && current > 0) {
				current--;
			}
		}
		Token error = result.errors.get(0);
		int errorIndex = -1;
		for(int i=0; i<tokens.size(); i++) {
			if(tokens.get(i).getTokenIndex() <= error.getTokenIndex()) {
				errorIndex = i;
			}
		}
		//the nearest pair of items before the first syntax error
		for(int i=errorIndex; i>0; i--) {
			Token previous = tokens.get(i-1);
			Token next = tokens.get(i);
			//adjacent strings are concatenated, unless the concatenation causes the error, i.e., "name": "tsf" followed by "rho": 1.
			if(depth[i] > 0 && itemEnd(previous) && itemStart(next) && next.getStartIndex() > previous.getStopIndex() + 1) {
				char before = result.content.charAt(next.getStartIndex() - 1);
				if(before == ' ' || before == '\t') {
					return next.getStartIndex() - 1;
				}
			}
		}
		return -1;
	}

	//the start and end offsets of the argument or element in brackets that holds the first syntax error, between the
	//opening bracket or the preceding comma and the following comma or the closing bracket, or null outside brackets
	private static int[] enclosingArgument(ParseResult result) {
		List<Token> tokens = new ArrayList<Token>();
		for(Token token : result.tokens.getTokens()) {
			if(token.getChannel() == Token.DEFAULT_CHANNEL && token.getType() != Token.EOF) {
				tokens.add(token);
			}
		}
		Token error = result.errors.get(0);
		int errorIndex = -1;
		for(int i=0; i<tokens.size(); i++) {
			if(tokens.get(i).getTokenIndex() <= error.getTokenIndex()) {
				errorIndex = i;
			}
		}
		if(errorIndex == -1) {
			return null;
		}
		Token start = null;
		//a comma is the start of an argument only within brackets, unlike the comma of for start, end in edges: before a Python 2 print statement (Issue #1281)
		boolean insideBrackets = false;
		int depth = 0;
		for(int i=errorIndex-1; i>=0 && !insideBrackets; i--) {
			int type = tokens.get(i).getType();
			if(type == PythonLexer.RPAR || type == PythonLexer.RSQB || type == PythonLexer.RBRACE) {
				depth++;
			}
			else if(type == PythonLexer.LPAR || type == PythonLexer.LSQB || type == PythonLexer.LBRACE) {
				if(depth == 0) {
					insideBrackets = true;
					if(start == null) {
						start = tokens.get(i);
					}
				}
				else {
					depth--;
				}
			}
			else if(type == PythonLexer.COMMA && depth == 0 && start == null) {
				start = tokens.get(i);
			}
		}
		if(!insideBrackets) {
			return null;
		}
		Token end = null;
		depth = 0;
		for(int i=errorIndex; i<tokens.size() && end == null; i++) {
			int type = tokens.get(i).getType();
			if(type == PythonLexer.LPAR || type == PythonLexer.LSQB || type == PythonLexer.LBRACE) {
				depth++;
			}
			else if(type == PythonLexer.RPAR || type == PythonLexer.RSQB || type == PythonLexer.RBRACE) {
				if(depth == 0) {
					end = tokens.get(i);
				}
				else {
					depth--;
				}
			}
			else if(type == PythonLexer.COMMA && depth == 0) {
				end = tokens.get(i);
			}
		}
		if(end == null || start.getStopIndex() + 1 >= end.getStartIndex()) {
			return null;
		}
		return new int[] {start.getStopIndex() + 1, end.getStartIndex()};
	}

	//the text between two offsets replaced by spaces, except line breaks, so that the offsets, lines and columns do not change
	private static String blank(String content, int start, int end) {
		StringBuilder blanked = new StringBuilder(content);
		for(int i=start; i<end; i++) {
			if(blanked.charAt(i) != '\n' && blanked.charAt(i) != '\r') {
				blanked.setCharAt(i, ' ');
			}
		}
		return blanked.toString();
	}

	private static boolean itemEnd(Token token) {
		int type = token.getType();
		return type == PythonLexer.NAME || type == PythonLexer.NAME_OR_LAZY || type == PythonLexer.NUMBER || type == PythonLexer.STRING || type == PythonLexer.FSTRING_END ||
				type == PythonLexer.TRUE || type == PythonLexer.FALSE || type == PythonLexer.NONE ||
				type == PythonLexer.RPAR || type == PythonLexer.RSQB || type == PythonLexer.RBRACE;
	}

	private static boolean itemStart(Token token) {
		int type = token.getType();
		return type == PythonLexer.NAME || type == PythonLexer.NAME_OR_LAZY || type == PythonLexer.NUMBER || type == PythonLexer.STRING || type == PythonLexer.FSTRING_START ||
				type == PythonLexer.TRUE || type == PythonLexer.FALSE || type == PythonLexer.NONE ||
				type == PythonLexer.LSQB || type == PythonLexer.LBRACE;
	}

	//the operations declared in a code snippet, or null if the snippet is not valid Python code
	public static List<UMLOperation> parseOperations(String filePath, String code) {
		PythonLexer lexer = new PythonLexer(new Utf16CharStream(code));
		lexer.removeErrorListeners();
		CommonTokenStream tokens = new CommonTokenStream(lexer);
		PythonParser parser = new PythonParser(tokens);
		parser.removeErrorListeners();
		PythonParser.File_inputContext parseTree = PythonParsing.fileInput(parser, tokens);
		if(parser.getNumberOfSyntaxErrors() > 0) {
			return null;
		}
		UMLModel model = new UMLModel(Set.of());
		UMLModelAdapter.extractUMLEntities(new PyASTBuilder().build(parseTree), model, filePath, code);
		List<UMLOperation> operations = new ArrayList<UMLOperation>();
		for(UMLClass umlClass : model.getClassList()) {
			operations.addAll(umlClass.getOperations());
		}
		return operations;
	}
}
