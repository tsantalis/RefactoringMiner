package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.antlr.v4.runtime.BailErrorStrategy;
import org.antlr.v4.runtime.BaseErrorListener;
import org.antlr.v4.runtime.CommonTokenStream;
import org.antlr.v4.runtime.DefaultErrorStrategy;
import org.antlr.v4.runtime.RecognitionException;
import org.antlr.v4.runtime.Recognizer;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.atn.PredictionMode;
import org.antlr.v4.runtime.misc.ParseCancellationException;
import org.refactoringminer.astDiff.utils.CSharpTreeGenerator;

import com.github.gumtreediff.tree.TreeContext;

import extension.ast.builder.csharp.CSharpASTBuilder;
import extension.ast.node.LangASTNode;
import extension.base.Utf16CharStream;
import extension.base.lang.csharp.CSharpLexer;
import extension.base.lang.csharp.CSharpParser;
import extension.umladapter.CSharpModelAdapter;
import extension.umladapter.UMLAdapterUtil;
import gr.uom.java.xmi.LocationInfo.CodeElementType;

public class CSharpFileProcessor {
	private final UMLModel umlModel;

	public CSharpFileProcessor(UMLModel umlModel) {
		this.umlModel = umlModel;
	}

	//a single parse for the model and the AST diff tree
	public void processCSharpFile(String filePath, String fileContent, boolean astDiff) {
		ParseResult result = parse(fileContent);
		for(String error : result.errors()) {
			System.err.println(error + " in " + filePath);
		}
		if(astDiff) {
			TreeContext treeContext = CSharpTreeGenerator.generate(fileContent, result.tokens(), result.parseTree());
			this.umlModel.getTreeContextMap().put(filePath, treeContext);
		}
		//the model has the code of every branch of the #if groups that the tree has as code, at the same offsets
		CSharpConditionalCode.AllBranches allBranches = CSharpConditionalCode.allBranches(fileContent, result);
		this.umlModel.getCommentMap().put(filePath, comments(filePath, allBranches.content(), allBranches.result().tokens()));
		LangASTNode ast = new CSharpASTBuilder().build(allBranches.result().parseTree());
		CSharpModelAdapter.extractUMLEntities(ast, umlModel, filePath, allBranches.content());
		CSharpConditionalCode.identifyVariants(umlModel, filePath, fileContent, allBranches.groups());
	}

	//the operations of the classes declared in code, i.e., commented-out code, or null when the code is not C#
	public static List<UMLOperation> parseOperations(String filePath, String code) {
		ParseResult result = parse(code);
		if(!result.errors().isEmpty()) {
			return null;
		}
		UMLModel model = new UMLModel(Set.of());
		model.getCommentMap().put(filePath, comments(filePath, code, result.tokens()));
		LangASTNode ast = new CSharpASTBuilder().build(result.parseTree());
		CSharpModelAdapter.extractUMLEntities(ast, model, filePath, code);
		List<UMLOperation> operations = new ArrayList<UMLOperation>();
		for(UMLClass umlClass : model.getClassList()) {
			operations.addAll(umlClass.getOperations());
		}
		return operations;
	}

	record ParseResult(CommonTokenStream tokens, CSharpParser.Compilation_unitContext parseTree, List<String> errors) {}

	//SLL prediction first, and LL only when SLL fails, which gives the same tree several times faster
	static ParseResult parse(String content) {
		List<String> errors = new ArrayList<String>();
		BaseErrorListener listener = new BaseErrorListener() {
			@Override
			public void syntaxError(Recognizer<?, ?> recognizer, Object offendingSymbol, int line, int charPositionInLine, String msg, RecognitionException e) {
				errors.add("line " + line + ":" + charPositionInLine + " " + msg);
			}
		};
		CSharpLexer lexer = new CSharpLexer(new Utf16CharStream(content));
		lexer.removeErrorListeners();
		lexer.addErrorListener(listener);
		CommonTokenStream tokens = new CommonTokenStream(lexer);
		CSharpParser parser = new CSharpParser(tokens);
		parser.removeErrorListeners();
		parser.getInterpreter().setPredictionMode(PredictionMode.SLL);
		parser.setErrorHandler(new BailErrorStrategy());
		CSharpParser.Compilation_unitContext parseTree;
		try {
			parseTree = parser.compilation_unit();
		}
		catch(ParseCancellationException e) {
			tokens.seek(0);
			parser.reset();
			parser.addErrorListener(listener);
			parser.setErrorHandler(new DefaultErrorStrategy());
			parser.getInterpreter().setPredictionMode(PredictionMode.LL);
			parseTree = parser.compilation_unit();
		}
		return new ParseResult(tokens, parseTree, errors);
	}

	//the comments of the token stream: // and /* */ comments, and the /// and /** */ documentation comments
	private static List<UMLComment> comments(String filePath, String fileContent, CommonTokenStream tokens) {
		List<UMLComment> comments = new ArrayList<UMLComment>();
		String sourceFolder = UMLAdapterUtil.extractSourceFolder(filePath);
		tokens.fill();
		for(Token token : tokens.getTokens()) {
			if(token.getChannel() == CSharpLexer.COMMENTS_CHANNEL) {
				int start = token.getStartIndex();
				int end = token.getStopIndex() + 1;
				boolean line = token.getType() == CSharpLexer.SINGLE_LINE_COMMENT || token.getType() == CSharpLexer.SINGLE_LINE_DOC_COMMENT;
				CodeElementType type = line ? CodeElementType.LINE_COMMENT : CodeElementType.BLOCK_COMMENT;
				LocationInfo location = new LocationInfo(sourceFolder, filePath, start, end - start, end, type, fileContent);
				comments.add(new UMLComment(fileContent.substring(start, end), location));
			}
		}
		return comments;
	}
}
