package gr.uom.java.xmi;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;

import extension.ast.builder.csharp.CSharpASTBuilder;
import extension.ast.node.LangASTNode;
import extension.base.Utf16CharStream;
import extension.base.lang.csharp.CSharpLexer;
import extension.base.lang.csharp.CSharpParser;
import extension.umladapter.CSharpModelAdapter;
import extension.umladapter.UMLAdapterUtil;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLPreprocessorStatement.Directive;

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
		TreeContext treeContext = null;
		if(astDiff) {
			treeContext = CSharpTreeGenerator.generate(fileContent, result.tokens(), result.parseTree());
			this.umlModel.getTreeContextMap().put(filePath, treeContext);
		}
		//the model has the code of every branch of the #if groups that the tree has as code, at the same offsets
		CSharpConditionalCode.AllBranches allBranches = CSharpConditionalCode.allBranches(fileContent, result);
		this.umlModel.getCommentMap().put(filePath, comments(filePath, allBranches.content(), allBranches.result().tokens()));
		LangASTNode ast = new CSharpASTBuilder().build(allBranches.result().parseTree());
		CSharpModelAdapter.extractUMLEntities(ast, umlModel, filePath, allBranches.content());
		CSharpConditionalCode.identifyVariants(umlModel, filePath, fileContent, allBranches.groups());
		//the directives are located as the nodes of the tree, which places them, so that the AST diff finds them by their locations
		if(treeContext == null && DIRECTIVE_LINE.matcher(fileContent).find()) {
			treeContext = CSharpTreeGenerator.generate(fileContent, result.tokens(), result.parseTree());
		}
		addModuleClass(filePath, fileContent, treeContext);
	}

	private static final Pattern DIRECTIVE_LINE = Pattern.compile("^[ \\t]*#", Pattern.MULTILINE);

	//the module class of the file, which holds the directives outside the types, as the module class of a C/C++ file,
	//while the directives in a type belong to the innermost type, i.e., #region Fields ... #endregion in a class
	private void addModuleClass(String filePath, String fileContent, TreeContext treeContext) {
		String sourceFolder = UMLAdapterUtil.extractSourceFolder(filePath);
		String moduleName = moduleName(filePath);
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, 0, fileContent.length(), fileContent.length(), CodeElementType.TYPE_DECLARATION, fileContent);
		UMLClass moduleClass = new UMLClass("", moduleName, locationInfo, true, new ArrayList<>());
		moduleClass.setModule(true);
		moduleClass.setStatic(true);
		moduleClass.setVisibility(Visibility.PUBLIC);
		moduleClass.setActualSignature(moduleName);
		List<UMLClass> classesOfFile = new ArrayList<>();
		for(UMLClass umlClass : umlModel.getClassList()) {
			if(umlClass.getSourceFile().equals(filePath)) {
				classesOfFile.add(umlClass);
			}
		}
		if(treeContext != null) {
			for(UMLPreprocessorStatement statement : preprocessorStatements(sourceFolder, filePath, fileContent, treeContext.getRoot())) {
				UMLAbstractClass owner = moduleClass;
				for(UMLClass umlClass : classesOfFile) {
					if(umlClass.getLocationInfo().subsumes(statement.getLocationInfo()) && (owner == moduleClass || owner.getLocationInfo().subsumes(umlClass.getLocationInfo()))) {
						owner = umlClass;
					}
				}
				//the accessors of a property are functions too, i.e., get_Keys of public ICollection<TKey> Keys { get { ... } }
				List<UMLOperation> functions = new ArrayList<>(owner.getOperations());
				for(UMLAttribute attribute : owner.getAttributes()) {
					attribute.getCustomGetter().ifPresent(functions::add);
					attribute.getCustomSetter().ifPresent(functions::add);
				}
				for(UMLOperation operation : functions) {
					if(operation.getLocationInfo().subsumes(statement.getLocationInfo())) {
						statement.setEnclosingFunction(operation);
						break;
					}
				}
				((UMLClass)owner).addPreprocessorStatement(statement);
			}
		}
		umlModel.addClass(moduleClass);
	}

	private static String moduleName(String filePath) {
		String fileName = filePath.substring(filePath.lastIndexOf('/') + 1);
		int dot = fileName.lastIndexOf('.');
		return dot > 0 ? fileName.substring(0, dot) : fileName;
	}

	//the directives of the tree in the order of the file, each located as its node: a group placed in the tree as the preproc_if node from #if to #endif
	//and its #elif and #else as their nodes, and the directives of a group that does not hold whole nodes as their preproc_call nodes
	private static List<UMLPreprocessorStatement> preprocessorStatements(String sourceFolder, String filePath, String fileContent, Tree root) {
		List<Tree> nodes = new ArrayList<>();
		collectDirectives(root, nodes);
		nodes.sort(Comparator.comparingInt(Tree::getPos));
		List<UMLPreprocessorStatement> statements = new ArrayList<>();
		Deque<UMLPreprocessorStatement> openGroups = new ArrayDeque<>();
		for(Tree node : nodes) {
			String kind = directiveKind(node);
			if(kind == null) {
				continue;
			}
			LocationInfo location = new LocationInfo(sourceFolder, filePath, node, CodeElementType.PREPROCESSOR_DIRECTIVE, fileContent);
			String text = directiveText(fileContent, node.getPos(), kind);
			UMLPreprocessorStatement statement;
			switch(kind) {
				case "if":
					statement = new UMLPreprocessorStatement(location, Directive.IF, text);
					statement.setBlockText(fileContent.substring(location.getStartOffset(), location.getEndOffset()));
					openGroups.push(statement);
					break;
				case "elif":
				case "else":
					statement = kind.equals("elif") ? new UMLPreprocessorStatement(location, Directive.ELIF, text) : new UMLPreprocessorStatement(location, Directive.ELSE);
					statement.setBlockText(fileContent.substring(location.getStartOffset(), location.getEndOffset()));
					if(!openGroups.isEmpty())
						statement.setPreviousStatement(openGroups.peek());
					break;
				case "endif":
					statement = new UMLPreprocessorStatement(location, Directive.ENDIF);
					if(!openGroups.isEmpty())
						statement.setPreviousStatement(openGroups.pop());
					break;
				case "define":
					statement = new UMLPreprocessorStatement(location, Directive.DEFINE, null, text);
					break;
				case "undef":
					statement = new UMLPreprocessorStatement(location, Directive.UNDEF, text);
					break;
				case "region":
					statement = new UMLPreprocessorStatement(location, Directive.REGION, text);
					break;
				case "endregion":
					statement = new UMLPreprocessorStatement(location, Directive.ENDREGION, text);
					break;
				case "pragma":
					statement = new UMLPreprocessorStatement(location, Directive.PRAGMA, text);
					break;
				case "error":
					statement = new UMLPreprocessorStatement(location, Directive.ERROR, text);
					break;
				case "warning":
					statement = new UMLPreprocessorStatement(location, Directive.WARNING, text);
					break;
				case "nullable":
					statement = new UMLPreprocessorStatement(location, Directive.NULLABLE, text);
					break;
				case "line":
					statement = new UMLPreprocessorStatement(location, Directive.LINE, text);
					break;
				default:
					continue;
			}
			statements.add(statement);
		}
		return statements;
	}

	private static void collectDirectives(Tree tree, List<Tree> nodes) {
		if(directiveKind(tree) != null) {
			nodes.add(tree);
		}
		for(Tree child : tree.getChildren()) {
			collectDirectives(child, nodes);
		}
	}

	//the kind of the directive whose node the tree is, i.e., if for preproc_if, endif for the #endif of a preproc_if, region for preproc_region,
	//and the kind of the directive of a preproc_call, or null when the tree is not a directive node
	private static String directiveKind(Tree tree) {
		String type = tree.getType().name;
		switch(type) {
			case "preproc_if":
			case "preproc_if_in_attribute_list":
				return "if";
			case "#endif":
				return tree.getParent() != null && tree.getParent().getType().name.startsWith("preproc_if") ? "endif" : null;
			case "preproc_call":
				for(Tree child : tree.getChildren()) {
					if(child.getType().name.equals("preproc_directive")) {
						return child.getLabel().replace("#", "").trim();
					}
				}
				return null;
			default:
				return type.startsWith("preproc_") && !type.equals("preproc_arg") && !type.equals("preproc_directive") ? type.substring("preproc_".length()) : null;
		}
	}

	private static final Pattern DIRECTIVE_TEXT = Pattern.compile("#[ \\t]*([a-z]+)([^\\r\\n]*)");

	//the text after the keyword of the directive at the offset, without a comment at the end of its line, i.e., !(NET20 || NET35) of #if !(NET20 || NET35) // comment
	private static String directiveText(String fileContent, int offset, String kind) {
		Matcher matcher = DIRECTIVE_TEXT.matcher(fileContent).region(offset, fileContent.length());
		if(!matcher.lookingAt()) {
			return null;
		}
		String text = matcher.group(2);
		int comment = text.indexOf("//");
		if(comment >= 0 && !kind.equals("region") && !kind.equals("endregion")) {
			text = text.substring(0, comment);
		}
		text = text.strip().replaceAll("\\s+", " ");
		return text.isEmpty() ? null : text;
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
