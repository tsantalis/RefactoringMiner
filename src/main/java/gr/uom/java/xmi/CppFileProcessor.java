package gr.uom.java.xmi;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.function.Predicate;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTName;
import org.eclipse.cdt.core.dom.ast.ASTVisitor;
import org.eclipse.cdt.core.dom.ast.IASTAttribute;
import org.eclipse.cdt.core.dom.ast.IASTAttributeList;
import org.eclipse.cdt.core.dom.ast.IASTAttributeOwner;
import org.eclipse.cdt.core.dom.ast.IASTAttributeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTBinaryExpression;
import org.eclipse.cdt.core.dom.ast.IASTExpression;
import org.eclipse.cdt.core.dom.ast.IASTFileLocation;
import org.eclipse.cdt.core.dom.ast.IASTExpressionStatement;
import org.eclipse.cdt.core.dom.ast.IASTIdExpression;
import org.eclipse.cdt.core.dom.ast.IASTNode;
import org.eclipse.cdt.core.dom.ast.IASTNodeSelector;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTConceptDefinition;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTemplateDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTMacroExpansionLocation;
import org.eclipse.cdt.core.dom.ast.IASTNodeLocation;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorFunctionStyleMacroDefinition;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorMacroExpansion;
import org.eclipse.cdt.core.dom.ast.IASTProblem;
import org.eclipse.cdt.core.dom.ast.IASTProblemDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTProblemStatement;
import org.eclipse.cdt.core.dom.ast.IBinding;
import org.eclipse.cdt.core.dom.ast.IProblemBinding;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTLinkageSpecification;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTNameSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPClassType;
import org.eclipse.cdt.internal.core.dom.parser.cpp.ICPPInternalBinding;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTNamespaceDefinition;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTQualifiedName;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTemplateId;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPNamespace;
import org.eclipse.cdt.core.dom.ast.IASTComment;
import org.eclipse.cdt.core.dom.ast.IASTCompositeTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTDeclarationStatement;
import org.eclipse.cdt.core.dom.ast.IASTDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTFieldDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTArrayDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTEnumerationSpecifier.IASTEnumerator;
import org.eclipse.cdt.core.dom.ast.IASTEqualsInitializer;
import org.eclipse.cdt.core.dom.ast.IASTCompoundStatement;
import org.eclipse.cdt.core.dom.ast.IASTDeclSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTFunctionDefinition;
import org.eclipse.cdt.core.dom.ast.IASTFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTName;
import org.eclipse.cdt.core.dom.ast.IASTNamedTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTParameterDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTFieldReference;
import org.eclipse.cdt.core.dom.ast.IVariable;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorElifStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorElseStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorEndifStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorErrorStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorIncludeStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorIfStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorIfdefStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorIfndefStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorMacroDefinition;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorPragmaStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorStatement;
import org.eclipse.cdt.core.dom.ast.IASTPreprocessorUndefStatement;
import org.eclipse.cdt.core.dom.ast.IASTSimpleDeclSpecifier;
import org.eclipse.cdt.core.dom.ast.IASTSimpleDeclaration;
import org.eclipse.cdt.core.dom.ast.IASTStandardFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.IASTStatement;
import org.eclipse.cdt.core.dom.ast.IASTTranslationUnit;
import org.eclipse.cdt.core.dom.ast.IASTTypeId;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTVisibilityLabel;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTCatchHandler;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTCompositeTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTCompositeTypeSpecifier.ICPPASTBaseSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTConstructorChainInitializer;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTConversionName;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTDeclSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTDeclarator;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTElaboratedTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTForStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTIfStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTSwitchStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTWhileStatement;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTEnumerationSpecifier;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTFunctionDefinition;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTFunctionWithTryBlock;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTNamedTypeSpecifier;
import org.eclipse.cdt.core.dom.ast.gnu.c.GCCLanguage;
import org.eclipse.cdt.core.dom.ast.gnu.c.ICASTKnRFunctionDeclarator;
import org.eclipse.cdt.core.dom.ast.gnu.cpp.GPPLanguage;
import org.eclipse.cdt.core.index.IIndexFileLocation;
import org.eclipse.cdt.core.parser.DefaultLogService;
import org.eclipse.cdt.core.parser.ExtendedScannerInfo;
import org.eclipse.cdt.core.parser.FileContent;
import org.eclipse.cdt.core.parser.IncludeFileContentProvider;
import org.eclipse.cdt.core.parser.ScannerInfo;
import org.eclipse.cdt.internal.core.dom.parser.ASTQueries;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTASMDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTAmbiguousSimpleDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTFunctionDefinition;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTProblemDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.c.CASTSimpleDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTASMDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTAliasDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTAmbiguousSimpleDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTExplicitTemplateInstantiation;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTFunctionDefinition;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTInitCapture;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTLinkageSpecification;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTNamespaceAlias;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTNamespaceDefinition;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTProblemDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTSimpleDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTStaticAssertionDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTStructuredBindingDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTTemplateDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTTemplateSpecialization;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTUsingDeclaration;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTUsingDirective;
import org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTVisibilityLabel;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTParameterDeclaration;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTSimpleTypeTemplateParameter;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTemplateParameter;
import org.eclipse.cdt.core.dom.ast.cpp.ICPPASTTemplatedTypeTemplateParameter;
import org.eclipse.cdt.internal.core.index.EmptyCIndex;
import org.eclipse.cdt.internal.core.parser.IMacroDictionary;
import org.eclipse.cdt.internal.core.parser.scanner.InternalFileContent;
import org.eclipse.cdt.internal.core.parser.scanner.InternalFileContentProvider;
import org.eclipse.core.runtime.CoreException;
import org.refactoringminer.astDiff.utils.CppTreeGenerator;
import org.refactoringminer.util.PathFileUtils;

import com.github.gumtreediff.tree.TreeContext;

import extension.umladapter.UMLAdapterUtil;

import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLPreprocessorStatement.Directive;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.CppOperationBody;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

public class CppFileProcessor {
	private String filePath;
	private String fileContent;
	private UMLModel umlModel;
	private CppPreprocessor preprocessor;
	//the start offsets of the macros expanded to nothing in the file by their end offsets, i.e., DUCKDB_API in DUCKDB_API virtual ~A() = default;
	private TreeMap<Integer, IASTPreprocessorMacroExpansion> emptyMacroExpansions = new TreeMap<>();
	private IntUnaryOperator braceMatcher;
	//the function definitions parsed again with the code of the preprocessor branches that are not taken, by their start offsets in the translation unit of the file
	private Map<Integer, IASTFunctionDefinition> conditionalBodies = Map.of();
	private IASTTranslationUnit conditionalBodySource;
	//the declarations of the parameters of the K&R function definitions, by the offsets of the declarators of the definitions
	private Map<Integer, List<IASTSimpleDeclaration>> knrDeclarations = Map.of();

	public CppFileProcessor(UMLModel umlModel) {
		this.umlModel = umlModel;
	}

	public void processCppFile(String filePath, String fileContent, boolean astDiff) {
		this.filePath = filePath;
		this.fileContent = fileContent;
		this.preprocessor = new CppPreprocessor(this);
		try {
			if(PathFileUtils.isCppFile(filePath) || PathFileUtils.isCFile(filePath)) {
				ParsedFile parsed = parseWithPreamble(filePath, fileContent, astDiff);
				IASTTranslationUnit treeAst = parsed.translationUnit();
				if (astDiff) {
					//a single parse for the model and the AST diff tree, unless the model needs the declarations wrapped in macro calls
					TreeContext treeContext = CppTreeGenerator.generate(fileContent, treeAst, parsed.knrDeclarations(), parsed.prototypeMacros(), parsed.untakenDirectives());
					this.umlModel.getTreeContextMap().put(filePath, treeContext);
				}
				this.knrDeclarations = parsed.knrDeclarations();
				IASTTranslationUnit ast = withoutDeclarationMacros(treeAst, filePath, parsed.content(), astDiff);
				this.conditionalBodySource = ast;
				this.conditionalBodies = CppConditionalBodies.parse(ast, filePath, parsed.content(), astDiff, parsed.preamble());
				CppMacroArguments.parse(ast, filePath, parsed.content(), astDiff, parsed.preamble());
				this.emptyMacroExpansions = emptyMacroExpansions(ast);
				String sourceFolder = extractCppSourceFolder();
				List<UMLComment> comments = extractInternalComments(ast.getComments(), sourceFolder, filePath, fileContent);
				this.umlModel.getCommentMap().put(filePath, comments);
				UMLClass moduleClass = createModuleClass(ast, sourceFolder);
				preprocessor.buildConditionalBranches(ast.getAllPreprocessorStatements());
				processPreprocessorStatements(sourceFolder, moduleClass, ast.getAllPreprocessorStatements());
				int classesBefore = this.umlModel.getClassList().size();
				preprocessor.processDeclarations(moduleClass.getName(), sourceFolder, moduleClass,
						ast.getDeclarations(true), comments, new ICPPASTTemplateParameter[0]);
				distributePreprocessorStatements(moduleClass, this.umlModel.getClassList().subList(classesBefore, this.umlModel.getClassList().size()));
				this.umlModel.addClass(moduleClass);
				//add remaining comments to moduleClass
				//TODO consider assigning comments to individual preprocessor statements
				moduleClass.getComments().addAll(comments);
			}
		}
		catch(CoreException e) {
			throw new IllegalStateException(e);
		}
	}

	private List<UMLComment> extractInternalComments(IASTComment[] astComments, String sourceFolder, String sourceFile, String fileContent) {
		List<UMLComment> comments = new ArrayList<UMLComment>();
		for(IASTComment comment : astComments) {
			if(!isPartOfFile(comment)) {
				continue;
			}
			LocationInfo locationInfo = null;
			if(comment.isBlockComment()) {
				locationInfo = new LocationInfo(sourceFolder, sourceFile, comment, CodeElementType.BLOCK_COMMENT, fileContent);
			}
			else {
				locationInfo = new LocationInfo(sourceFolder, sourceFile, comment, CodeElementType.LINE_COMMENT, fileContent);
			}
			if(locationInfo != null) {
				String text = comment.getRawSignature();
				UMLComment umlComment = new UMLComment(text, locationInfo);
				comments.add(umlComment);
			}
		}
		return comments;
	}

	private void distributeComments(List<UMLComment> compilationUnitComments, LocationInfo codeElementLocationInfo, List<UMLComment> codeElementComments) {
		ListIterator<UMLComment> listIterator = compilationUnitComments.listIterator(compilationUnitComments.size());
		while(listIterator.hasPrevious()) {
			UMLComment comment = listIterator.previous();
			LocationInfo commentLocationInfo = comment.getLocationInfo();
			if(codeElementLocationInfo.subsumes(commentLocationInfo) ||
					codeElementLocationInfo.sameLine(commentLocationInfo) ||
					(commentLocationInfo.startsAtTheEndLineOf(codeElementLocationInfo) && !codeElementLocationInfo.getCodeElementType().equals(CodeElementType.ANONYMOUS_CLASS_DECLARATION)) ||
					(codeElementLocationInfo.nextLine(commentLocationInfo) && !codeElementLocationInfo.getCodeElementType().equals(CodeElementType.ANONYMOUS_CLASS_DECLARATION)) ||
					(codeElementComments.size() > 0 && codeElementComments.get(0).getLocationInfo().nextLine(commentLocationInfo))) {
				codeElementComments.add(0, comment);
			}
			if(commentLocationInfo.nextLine(codeElementLocationInfo) || commentLocationInfo.rightAfterNextLine(codeElementLocationInfo)) {
				comment.addPreviousLocation(codeElementLocationInfo);
			}
		}
		compilationUnitComments.removeAll(codeElementComments);
	}

	//a directive ends after the line break of its line, including the comments and continuation lines, like its AST node, i.e., #include <a.h> // b
	//a conditional directive spans the block it controls, like its AST node, i.e., #if X ... #endif
	private LocationInfo directiveLocation(String sourceFolder, IASTPreprocessorStatement statement, Map<IASTPreprocessorStatement, Integer> conditionalBlockEnds) {
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, statement, CodeElementType.PREPROCESSOR_DIRECTIVE, fileContent);
		int start = locationInfo.getStartOffset();
		if(conditionalBlockEnds.containsKey(statement)) {
			int end = conditionalBlockEnds.get(statement);
			return new LocationInfo(sourceFolder, filePath, start, end - start, end, CodeElementType.PREPROCESSOR_DIRECTIVE, fileContent);
		}
		if(isConditional(statement) || statement instanceof IASTPreprocessorEndifStatement) {
			return locationInfo;
		}
		int end = directiveLineEnd(locationInfo.getEndOffset());
		return new LocationInfo(sourceFolder, filePath, start, end - start, end, CodeElementType.PREPROCESSOR_DIRECTIVE, fileContent);
	}

	//the end of a directive after the line break of its line, including the comments and continuation lines
	private int directiveLineEnd(int end) {
		while(end < fileContent.length() && fileContent.charAt(end) != '\n') {
			if(fileContent.startsWith("/*", end)) {
				int close = fileContent.indexOf("*/", end + 2);
				end = close < 0 ? fileContent.length() : close + 2;
			}
			else if(fileContent.startsWith("\\\n", end)) {
				end += 2;
			}
			else if(fileContent.startsWith("\\\r\n", end)) {
				end += 3;
			}
			else {
				end++;
			}
		}
		if(end < fileContent.length()) {
			end++;
		}
		return end;
	}

	private static boolean isConditional(IASTPreprocessorStatement statement) {
		return statement instanceof IASTPreprocessorIfStatement || statement instanceof IASTPreprocessorIfdefStatement || statement instanceof IASTPreprocessorIfndefStatement ||
				statement instanceof IASTPreprocessorElifStatement || statement instanceof IASTPreprocessorElseStatement;
	}

	//the end of the block of each conditional directive, like its AST node: the end of the #endif of an #if,
	//and the end of the last content before the #endif of an #elif or #else, which contains the next alternatives
	private Map<IASTPreprocessorStatement, Integer> conditionalBlockEnds(IASTPreprocessorStatement[] statements) {
		Map<IASTPreprocessorStatement, Integer> ends = new IdentityHashMap<>();
		Deque<List<IASTPreprocessorStatement>> open = new ArrayDeque<>();
		for(IASTPreprocessorStatement statement : statements) {
			if(!isPartOfFile(statement)) {
				continue;
			}
			if(statement instanceof IASTPreprocessorIfStatement || statement instanceof IASTPreprocessorIfdefStatement || statement instanceof IASTPreprocessorIfndefStatement) {
				List<IASTPreprocessorStatement> conditional = new ArrayList<>();
				conditional.add(statement);
				open.push(conditional);
			}
			else if((statement instanceof IASTPreprocessorElifStatement || statement instanceof IASTPreprocessorElseStatement) && !open.isEmpty()) {
				open.peek().add(statement);
			}
			else if(statement instanceof IASTPreprocessorEndifStatement && !open.isEmpty()) {
				List<IASTPreprocessorStatement> conditional = open.pop();
				if(!sameEnclosingNode(conditional, statement)) {
					//the directives in different nodes, like the AST nodes, i.e., !\n#if X\nf\n#else\ng\n#endif\n(a), are not grouped
					for(IASTPreprocessorStatement directive : conditional) {
						int directiveStart = directive.getFileLocation().getNodeOffset();
						if(directive instanceof IASTPreprocessorIfStatement || directive instanceof IASTPreprocessorElifStatement) {
							ends.put(directive, afterLineBreak(directiveStart));
						}
						else if(directive instanceof IASTPreprocessorElseStatement) {
							ends.put(directive, directiveNameEnd(directiveStart));
						}
					}
					continue;
				}
				int endifStart = statement.getFileLocation().getNodeOffset();
				int contentEnd = withoutTrailingComments(endifStart);
				//the last content is a directive line ending after its line break, unless it is the #endif of a nested conditional, i.e., #include <a.h>
				int lineStart = logicalLineStart(fileContent.lastIndexOf('\n', Math.max(0, contentEnd - 1)) + 1);
				if(fileContent.substring(lineStart, contentEnd).trim().startsWith("#")) {
					int hash = fileContent.indexOf('#', lineStart);
					if(!fileContent.substring(hash + 1, directiveNameEnd(hash)).trim().equals("endif")) {
						contentEnd = directiveLineEnd(lineStart);
					}
				}
				ends.put(conditional.get(0), directiveNameEnd(endifStart));
				for(int i = 1; i < conditional.size(); i++) {
					IASTPreprocessorStatement alternative = conditional.get(i);
					int alternativeStart = alternative.getFileLocation().getNodeOffset();
					int ownEnd = alternative instanceof IASTPreprocessorElseStatement ? directiveNameEnd(alternativeStart) : afterLineBreak(alternativeStart);
					ends.put(alternative, Math.max(ownEnd, contentEnd));
				}
			}
		}
		return ends;
	}

	//the end of the content before the offset without the whitespace and the comments after it, like the AST nodes, whose comments are separate,
	//i.e., the end of {32, 258, 258, 4096, deflate_slow}}; before /* max compression */ in the #else of #ifdef FASTEST of zlib deflate.c
	private int withoutTrailingComments(int offset) {
		int end = offset;
		boolean comment = true;
		while(comment) {
			comment = false;
			while(end > 0 && Character.isWhitespace(fileContent.charAt(end - 1))) {
				end--;
			}
			if(end >= 2 && fileContent.startsWith("*/", end - 2)) {
				int open = fileContent.lastIndexOf("/*", end - 2);
				if(open >= 0) {
					end = open;
					comment = true;
				}
			}
			else {
				int lineStart = fileContent.lastIndexOf('\n', Math.max(0, end - 1)) + 1;
				int lineComment = fileContent.indexOf("//", lineStart);
				if(lineComment >= 0 && lineComment < end && fileContent.substring(lineStart, lineComment).indexOf('"') < 0 && fileContent.substring(lineStart, lineComment).indexOf('\'') < 0) {
					end = lineComment;
					comment = true;
				}
			}
		}
		return end;
	}

	//whether the directives of the conditional are in the same innermost node of the file
	private static boolean sameEnclosingNode(List<IASTPreprocessorStatement> conditional, IASTPreprocessorStatement endif) {
		IASTNodeSelector selector = endif.getTranslationUnit().getNodeSelector(null);
		IASTNode enclosing = enclosingNode(selector, endif);
		for(IASTPreprocessorStatement directive : conditional) {
			if(enclosingNode(selector, directive) != enclosing) {
				return false;
			}
		}
		return true;
	}

	//the innermost node containing the directive with the characters around it, which is not the directive itself
	private static IASTNode enclosingNode(IASTNodeSelector selector, IASTPreprocessorStatement directive) {
		IASTFileLocation location = directive.getFileLocation();
		int start = Math.max(0, location.getNodeOffset() - 1);
		IASTNode enclosing = selector.findEnclosingNode(start, location.getNodeOffset() + location.getNodeLength() + 1 - start);
		//the braces of extern "C" in their own conditional branches, i.e., #ifdef __cplusplus extern "C" { #endif, do not enclose the code, like in the tree
		while(enclosing instanceof ICPPASTLinkageSpecification linkage && CppTreeGenerator.conditionalLinkageBraces(linkage.getRawSignature())) {
			enclosing = linkage.getParent();
		}
		//a directive at the start or at the end of the file
		return enclosing != null ? enclosing : directive.getTranslationUnit();
	}

	//the end of the name of the directive starting at the offset, i.e., the end of #endif in #endif // X
	private int directiveNameEnd(int offset) {
		int end = offset + 1;
		while(end < fileContent.length() && (fileContent.charAt(end) == ' ' || fileContent.charAt(end) == '\t')) {
			end++;
		}
		while(end < fileContent.length() && Character.isLetter(fileContent.charAt(end))) {
			end++;
		}
		return end;
	}

	//the start of the line continuing on the line starting at the offset, i.e., the line of #define setup_thread_stack(p, org) \ for its last line task_thread_info(p)->task = (p);
	private int logicalLineStart(int lineStart) {
		while(lineStart > 0) {
			int previousLineEnd = lineStart - 1;
			if(previousLineEnd > 0 && fileContent.charAt(previousLineEnd - 1) == '\r') {
				previousLineEnd--;
			}
			if(previousLineEnd == 0 || fileContent.charAt(previousLineEnd - 1) != '\\') {
				break;
			}
			lineStart = fileContent.lastIndexOf('\n', previousLineEnd - 1) + 1;
		}
		return lineStart;
	}

	//the offset after the line break of the line starting at the offset
	private int afterLineBreak(int offset) {
		int lineBreak = fileContent.indexOf('\n', offset);
		return lineBreak < 0 ? fileContent.length() : lineBreak + 1;
	}

	private void processPreprocessorStatements(String sourceFolder, UMLClass moduleClass, IASTPreprocessorStatement[] allPreprocessorStatements) {
		Map<IASTPreprocessorStatement, Integer> conditionalBlockEnds = conditionalBlockEnds(allPreprocessorStatements);
		//the opening directives of the conditional groups that are still open, the innermost first
		Deque<UMLPreprocessorStatement> openGroups = new ArrayDeque<>();
		for(IASTPreprocessorStatement statement : allPreprocessorStatements) {
			if(!isPartOfFile(statement)) {
				continue;
			}
			LocationInfo locationInfo = directiveLocation(sourceFolder, statement, conditionalBlockEnds);
			IASTName nameNode;
			String name;
			String value;
			UMLPreprocessorStatement preprocessorStatement = null;
			
			if(statement instanceof IASTPreprocessorMacroDefinition macroDefinition) {
				nameNode = macroDefinition.getName();
				name = nameNode.toString();
				value = macroDefinition.getExpansion();
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.DEFINE,value,name);
			}
			else if(statement instanceof IASTPreprocessorIncludeStatement includeStatement) {
				nameNode = includeStatement.getName();
				name = nameNode.toString();
				value = includeStatement.getPath();
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.INCLUDE,value,name);
			}
			else if(statement instanceof IASTPreprocessorUndefStatement undefStatement) {
				nameNode = undefStatement.getMacroName();
				name = nameNode.toString();
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.UNDEF,name);
			}
			else if(statement instanceof IASTPreprocessorIfStatement ifStatement) {
				//convert char[] to string
				value = new String(ifStatement.getCondition());
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.IF,value);
				openGroups.push(preprocessorStatement);
			}
			else if(statement instanceof IASTPreprocessorIfdefStatement ifdefStatement) {
				//convert char[] to string
				value = new String(ifdefStatement.getCondition());
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.IFDEF,value);
				openGroups.push(preprocessorStatement);
			}
			else if(statement instanceof IASTPreprocessorIfndefStatement ifndefStatement) {
				//convert char[] to string
				value = new String(ifndefStatement.getCondition());
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.IFNDEF,value);
				openGroups.push(preprocessorStatement);
			}
			else if(statement instanceof IASTPreprocessorElifStatement elifStatement) {
				//convert char[] to string
				value = new String(elifStatement.getCondition());
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.ELIF,value);
				if(!openGroups.isEmpty())
					preprocessorStatement.setPreviousStatement(openGroups.peek());
			}
			else if(statement instanceof IASTPreprocessorElseStatement elseStatement) {
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.ELSE);
				if(!openGroups.isEmpty())
					preprocessorStatement.setPreviousStatement(openGroups.peek());
			}
			else if(statement instanceof IASTPreprocessorEndifStatement endifStatement) {
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.ENDIF);
				if(!openGroups.isEmpty())
					preprocessorStatement.setPreviousStatement(openGroups.pop());
			}
			else if(statement instanceof IASTPreprocessorPragmaStatement pragmaStatement) {
				//convert char[] to string
				value = new String(pragmaStatement.getMessage());
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.PRAGMA,value);
			}
			else if(statement instanceof IASTPreprocessorErrorStatement errorStatement) {
				//convert char[] to string
				value = new String(errorStatement.getMessage());
				preprocessorStatement = new UMLPreprocessorStatement(locationInfo,Directive.ERROR,value);
			}
			if(preprocessorStatement != null) {
				if(preprocessorStatement.isConditional()) {
					preprocessorStatement.setBlockText(fileContent.substring(locationInfo.getStartOffset(), locationInfo.getEndOffset()));
				}
				moduleClass.addPreprocessorStatement(preprocessorStatement);
			}
		}
		List<UMLPreprocessorStatement> inactiveDirectives = inactiveDirectives(sourceFolder, allPreprocessorStatements);
		if(!inactiveDirectives.isEmpty()) {
			moduleClass.getPreprocessorStatements().addAll(inactiveDirectives);
			moduleClass.getPreprocessorStatements().sort(Comparator.comparingInt(statement -> statement.getLocationInfo().getStartOffset()));
		}
	}

	//CDT gives only the conditional directives of some branches that are not taken, i.e., #ifdef __GNUC__ #pragma GCC diagnostic push #endif without __GNUC__,
	//so the other directives in these branches are found in the source text, except those that CDT gives
	private List<UMLPreprocessorStatement> inactiveDirectives(String sourceFolder, IASTPreprocessorStatement[] statements) {
		List<int[]> spans = new ArrayList<>();
		Deque<int[]> open = new ArrayDeque<>();
		for(IASTPreprocessorStatement statement : statements) {
			if(!isPartOfFile(statement) || statement.getFileLocation() == null) {
				continue;
			}
			int start = statement.getFileLocation().getNodeOffset();
			int lineEnd = directiveLineEnd(start + statement.getFileLocation().getNodeLength());
			if(statement instanceof IASTPreprocessorIfStatement || statement instanceof IASTPreprocessorIfdefStatement || statement instanceof IASTPreprocessorIfndefStatement) {
				open.push(new int[] {taken(statement) ? -1 : lineEnd});
			}
			else if((statement instanceof IASTPreprocessorElifStatement || statement instanceof IASTPreprocessorElseStatement) && !open.isEmpty()) {
				int[] branch = open.peek();
				if(branch[0] >= 0) {
					spans.add(new int[] {branch[0], start});
				}
				branch[0] = taken(statement) ? -1 : lineEnd;
			}
			else if(statement instanceof IASTPreprocessorEndifStatement && !open.isEmpty()) {
				int[] branch = open.pop();
				if(branch[0] >= 0) {
					spans.add(new int[] {branch[0], start});
				}
			}
		}
		List<UMLPreprocessorStatement> directives = new ArrayList<>();
		Set<Integer> found = new HashSet<>();
		for(IASTPreprocessorStatement statement : statements) {
			if(isPartOfFile(statement) && statement.getFileLocation() != null) {
				found.add(statement.getFileLocation().getNodeOffset());
			}
		}
		for(int[] span : spans) {
			boolean inBlockComment = false;
			int lineStart = span[0];
			while(lineStart < span[1]) {
				int lineEnd = fileContent.indexOf('\n', lineStart);
				if(lineEnd < 0 || lineEnd > span[1]) {
					lineEnd = span[1];
				}
				String line = fileContent.substring(lineStart, lineEnd);
				String trimmed = line.strip();
				if(!inBlockComment && trimmed.startsWith("#") && found.add(lineStart + line.indexOf('#'))) {
					UMLPreprocessorStatement directive = inactiveDirective(sourceFolder, lineStart + line.indexOf('#'));
					if(directive != null) {
						directives.add(directive);
						lineEnd = Math.max(lineEnd, directive.getLocationInfo().getEndOffset() - 1);
					}
				}
				int commentOpen = line.lastIndexOf("/*");
				int commentClose = line.lastIndexOf("*/");
				if(commentOpen >= 0 && commentOpen > commentClose) {
					inBlockComment = true;
				}
				else if(commentClose >= 0) {
					inBlockComment = false;
				}
				lineStart = lineEnd + 1;
			}
		}
		return directives;
	}

	private static boolean taken(IASTPreprocessorStatement statement) {
		if(statement instanceof IASTPreprocessorIfStatement ifStatement)
			return ifStatement.taken();
		if(statement instanceof IASTPreprocessorIfdefStatement ifdefStatement)
			return ifdefStatement.taken();
		if(statement instanceof IASTPreprocessorIfndefStatement ifndefStatement)
			return ifndefStatement.taken();
		if(statement instanceof IASTPreprocessorElifStatement elifStatement)
			return elifStatement.taken();
		if(statement instanceof IASTPreprocessorElseStatement elseStatement)
			return elseStatement.taken();
		return true;
	}

	//a #pragma, #define, #undef, #include or #error of a branch that is not taken, with the values CDT gives for an active one
	private UMLPreprocessorStatement inactiveDirective(String sourceFolder, int start) {
		int end = directiveLineEnd(start);
		//the lines of a directive continued with a backslash are joined, i.e., the body of a macro
		String text = fileContent.substring(start + 1, end).replaceAll("\\s*\\\\\\r?\\n\\s*", " ").strip();
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, start, end - start, end, CodeElementType.PREPROCESSOR_DIRECTIVE, fileContent);
		String keyword = text.split("[\\s(<\"]", 2)[0];
		String rest = text.substring(keyword.length()).strip();
		switch(keyword) {
			case "pragma":
				return new UMLPreprocessorStatement(locationInfo, Directive.PRAGMA, rest);
			case "error":
				return new UMLPreprocessorStatement(locationInfo, Directive.ERROR, rest);
			case "undef":
				return new UMLPreprocessorStatement(locationInfo, Directive.UNDEF, rest);
			case "include":
				String header = rest.replaceAll("^[<\"]|[>\"].*$", "");
				return new UMLPreprocessorStatement(locationInfo, Directive.INCLUDE, header, header);
			case "define":
				String name = rest.split("[\\s(]", 2)[0];
				String expansion = rest.substring(name.length());
				if(expansion.startsWith("(") && expansion.contains(")")) {
					expansion = expansion.substring(expansion.indexOf(')') + 1);
				}
				return new UMLPreprocessorStatement(locationInfo, Directive.DEFINE, expansion.strip(), name);
			default:
				return null;
		}
	}

	//the directives within the body of a class belong to the innermost such class, i.e., the #if LANG_CXX11 around the move constructor of each message class,
	//so that they are compared with the directives of the same class only
	private static void distributePreprocessorStatements(UMLClass moduleClass, List<UMLClass> classesOfFile) {
		for(UMLPreprocessorStatement statement : new ArrayList<>(moduleClass.getPreprocessorStatements())) {
			setEnclosingFunction(statement, moduleClass, classesOfFile);
			UMLClass innermost = null;
			for(UMLClass umlClass : classesOfFile) {
				if(umlClass != moduleClass && umlClass.getLocationInfo().subsumes(statement.getLocationInfo()) &&
						(innermost == null || innermost.getLocationInfo().subsumes(umlClass.getLocationInfo()))) {
					innermost = umlClass;
				}
			}
			if(innermost != null) {
				//by identity, as the directives with the same condition are equal
				moduleClass.getPreprocessorStatements().removeIf(s -> s == statement);
				innermost.addPreprocessorStatement(statement);
			}
		}
	}

	private static void setEnclosingFunction(UMLPreprocessorStatement statement, UMLClass moduleClass, List<UMLClass> classesOfFile) {
		List<UMLClass> classes = new ArrayList<>(classesOfFile);
		classes.add(moduleClass);
		for(UMLClass umlClass : classes) {
			for(UMLOperation operation : umlClass.getOperations()) {
				if(operation.getLocationInfo().subsumes(statement.getLocationInfo())) {
					statement.setEnclosingFunction(operation);
					return;
				}
			}
		}
	}

	//the macro expansions to nothing by their end offsets
	private TreeMap<Integer, IASTPreprocessorMacroExpansion> emptyMacroExpansions(IASTTranslationUnit translationUnit) {
		TreeMap<Integer, IASTPreprocessorMacroExpansion> expansions = new TreeMap<>();
		for(IASTPreprocessorMacroExpansion expansion : translationUnit.getMacroExpansions()) {
			IASTFileLocation location = expansion.getFileLocation();
			if(location != null && isPartOfFile(expansion) && expansion.getMacroDefinition().getExpansion().isBlank()) {
				expansions.put(location.getNodeOffset() + location.getNodeLength(), expansion);
			}
		}
		return expansions;
	}

	//the macros expanded to nothing right before the offset, which CDT excludes from the location of the declaration starting at the offset
	private List<IASTPreprocessorMacroExpansion> emptyMacrosBefore(int start) {
		List<IASTPreprocessorMacroExpansion> macros = new ArrayList<>();
		Map.Entry<Integer, IASTPreprocessorMacroExpansion> expansion = emptyMacroExpansions.floorEntry(start);
		while(expansion != null && fileContent.substring(expansion.getKey(), start).isBlank() && !inDirective(expansion.getValue().getFileLocation().getNodeOffset())) {
			start = expansion.getValue().getFileLocation().getNodeOffset();
			macros.add(0, expansion.getValue());
			expansion = emptyMacroExpansions.floorEntry(start);
		}
		return macros;
	}

	//the location starting at the macros expanded to nothing right before it, which CDT excludes from the location, like the AST diff tree
	private LocationInfo withEmptyMacros(LocationInfo locationInfo) {
		List<IASTPreprocessorMacroExpansion> macros = emptyMacrosBefore(locationInfo.getStartOffset());
		if(macros.isEmpty()) {
			return locationInfo;
		}
		return locationInfo.withStartOffset(macros.get(0).getFileLocation().getNodeOffset(), fileContent);
	}

	//the annotations of a declaration, which are its attributes, i.e., nodiscard in [[nodiscard]] T f();, and the macros expanded to nothing right before it,
	//i.e., LLAMA_API in LLAMA_API T f();, which expand to attributes in the configurations where they are not empty, i.e., __declspec(dllexport)
	private List<UMLAnnotation> annotations(IASTNode declaration, IASTDeclSpecifier declSpecifier, String sourceFolder) {
		List<UMLAnnotation> annotations = new ArrayList<>();
		IASTFileLocation location = declaration.getFileLocation();
		if(location == null) {
			return annotations;
		}
		int start = location.getNodeOffset();
		List<IASTAttributeSpecifier> specifiers = new ArrayList<>();
		for(IASTNode owner : new IASTNode[] {declaration, declSpecifier}) {
			if(owner instanceof IASTAttributeOwner attributeOwner) {
				for(IASTAttributeSpecifier specifier : attributeOwner.getAttributeSpecifiers()) {
					if(specifier.getFileLocation() != null && isPartOfFile(specifier) && !specifiers.contains(specifier)) {
						specifiers.add(specifier);
						start = Math.min(start, specifier.getFileLocation().getNodeOffset());
					}
				}
			}
		}
		for(IASTPreprocessorMacroExpansion macro : emptyMacrosBefore(start)) {
			annotations.add(new UMLAnnotation(macro.getMacroReference().toString(), new LocationInfo(sourceFolder, filePath, macro, CodeElementType.ANNOTATION, fileContent)));
		}
		specifiers.sort(Comparator.comparingInt(specifier -> specifier.getFileLocation().getNodeOffset()));
		for(IASTAttributeSpecifier specifier : specifiers) {
			List<String> names = new ArrayList<>();
			if(specifier instanceof IASTAttributeList list) {
				for(IASTAttribute attribute : list.getAttributes()) {
					names.add(String.valueOf(attribute.getName()));
				}
			}
			String typeName = names.isEmpty() ? specifier.getRawSignature() : String.join(", ", names);
			annotations.add(new UMLAnnotation(typeName, new LocationInfo(sourceFolder, filePath, specifier, CodeElementType.ANNOTATION, fileContent)));
		}
		return annotations;
	}

	//whether the offset is in a preprocessor directive, i.e., X in #if X
	private boolean inDirective(int offset) {
		int lineStart = fileContent.lastIndexOf('\n', offset - 1) + 1;
		return fileContent.substring(lineStart, offset).strip().startsWith("#");
	}

	//the functions declared in the code of a comment, as the model represents them, or null when the code has syntax problems,
	//i.e., // void Close() { socket_.Close(); }
	public static List<UMLOperation> parseOperations(String filePath, String code) {
		try {
			if(problems(parse(filePath, code, false)) > 0) {
				return null;
			}
		}
		catch(CoreException e) {
			return null;
		}
		UMLModel model = new UMLModel(Set.of());
		new CppFileProcessor(model).processCppFile(filePath, code, false);
		List<UMLOperation> operations = new ArrayList<UMLOperation>();
		for(UMLClass umlClass : model.getClassList()) {
			operations.addAll(umlClass.getOperations());
		}
		return operations;
	}

	public static IASTTranslationUnit parse(String filePath, String fileContent, boolean astDiff) throws CoreException {
		return parseWithPreamble(filePath, fileContent, astDiff).translationUnit();
	}

	//the translation unit and the declarations included before the file, which are reused when parts of the file are parsed again
	//with the content that was parsed, in which the declaration lists of the K&R function definitions are blanked, and the declarations of these lists
	//and the names of the prototype macros whose calls are blanked in the content, i.e., OF of int f OF((int x));
	//and the offsets of the directives whose branches the parser took, but whose text is not code, which are blanked as branches not taken
	record ParsedFile(IASTTranslationUnit translationUnit, String preamble, String content, Map<Integer, List<IASTSimpleDeclaration>> knrDeclarations, Set<String> prototypeMacros, Set<Integer> untakenDirectives) {}

	static ParsedFile parseWithPreamble(String filePath, String fileContent, boolean astDiff) throws CoreException {
		IASTTranslationUnit translationUnit = parse(filePath, fileContent, astDiff, "");
		//a file whose code is all in a branch of a macro defined in another file, i.e., #if CV_HAL_RVV_1P0_ENABLED of opencv 547cef4e, has no active code,
		//and the parser does not expand the macros defined and called in that branch, so the functions they define are missing from the model,
		//while the same code without the condition in the parent commit has them, so the file is parsed again with the macro defined in the included file
		String enabledConditions = enabledFileConditions(translationUnit, fileContent);
		if(!enabledConditions.isEmpty()) {
			IASTTranslationUnit reparsed = parse(filePath, fileContent, astDiff, enabledConditions);
			if(problems(reparsed) <= problems(translationUnit, true)) {
				translationUnit = reparsed;
			}
			else {
				enabledConditions = "";
			}
		}
		//C code uses as names the keywords of C++, i.e., new in attribute *new or class in int class of openpbs before its migration to C++,
		//which CDT parses as problems, so the file is parsed again with these keywords defined as names in the included file
		String keywords = keywordNames(filePath) ? keywordNames(translationUnit, fileContent, Set.of()) : "";
		if(!keywords.isEmpty()) {
			String extendedPreamble = enabledConditions.isEmpty() ? keywords : enabledConditions + "\n" + keywords;
			IASTTranslationUnit reparsed = parse(filePath, fileContent, astDiff, extendedPreamble);
			if(problems(reparsed) < problems(translationUnit)) {
				translationUnit = reparsed;
				keywords = extendedPreamble;
			}
			else {
				keywords = enabledConditions;
			}
		}
		else {
			keywords = enabledConditions;
		}
		//CDT parses the string literals concatenated with the string macros defined in the headers it does not have, i.e., PARSE_A " and " PARSE_B,
		//as several statements with problems, so the file is parsed again with these macros defined as empty strings in the included file
		String strings = stringMacros(translationUnit, fileContent);
		if(!strings.isEmpty()) {
			String extendedPreamble = keywords.isEmpty() ? strings : keywords + "\n" + strings;
			IASTTranslationUnit reparsed = parse(filePath, fileContent, astDiff, extendedPreamble);
			if(problems(reparsed) < problems(translationUnit)) {
				translationUnit = reparsed;
				keywords = extendedPreamble;
			}
		}
		//CDT parses the declarations starting with the macros defined in the headers it does not have, i.e., DUCKDB_API virtual void f();,
		//as problems or as declarations of variables whose type is the macro, so the file is parsed again with these macros defined as empty
		//in an included file, which does not change the offsets of the file
		//the calls of the prototype macros are blanked instead of being expanded, i.e., OF( and ) in int f OF((int x));,
		//since CDT locates the parameters of an expanded call at the whole call
		Set<String> prototypeMacros = new LinkedHashSet<>();
		String parsedContent = fileContent;
		String macros = unknownDeclarationMacros(translationUnit, fileContent);
		if(!macros.isEmpty()) {
			Set<String> definitions = new LinkedHashSet<>(Arrays.asList(macros.split("\n")));
			String content = withoutPrototypeMacroCalls(fileContent, definitions, prototypeMacros);
			macros = String.join("\n", definitions);
			String extendedPreamble = keywords.isEmpty() ? macros : keywords + "\n" + macros;
			IASTTranslationUnit reparsed = parse(filePath, content, astDiff, extendedPreamble);
			//the declarations parsed with the macros can reveal other unknown macros, which were inside the declarations that CDT did not parse,
			//i.e., FAR in struct inflate_state FAR *state; in the body of local int f(z_streamp strm) {...} of zlib inflate.c, which is parsed once local is defined
			for(String more = unknownDeclarationMacros(reparsed, content); !more.isEmpty() && definitions.addAll(Arrays.asList(more.split("\n"))); more = unknownDeclarationMacros(reparsed, content)) {
				content = withoutPrototypeMacroCalls(content, definitions, prototypeMacros);
				macros = String.join("\n", definitions);
				extendedPreamble = keywords.isEmpty() ? macros : keywords + "\n" + macros;
				reparsed = parse(filePath, content, astDiff, extendedPreamble);
			}
			if(problems(reparsed) <= problems(translationUnit)) {
				translationUnit = reparsed;
				macros = extendedPreamble;
				parsedContent = content;
			}
			else {
				macros = keywords;
				prototypeMacros.clear();
			}
		}
		else {
			macros = keywords;
		}
		//the unknown macros used only in the branches that the parser does not take, i.e., CV_OVERRIDE in the classes of #ifdef HAVE_IPP_IW,
		//whose problems end the classes early and leave their other members in the file, which a file with the code in a taken branch would not do,
		//so they are defined when they remove problems of these branches without adding problems to the taken ones
		if(problems(translationUnit, true) > problems(translationUnit)) {
			String inactiveMacros = unknownDeclarationMacros(translationUnit, parsedContent, true);
			Set<String> definitions = new LinkedHashSet<>(macros.isEmpty() ? List.of() : Arrays.asList(macros.split("\n")));
			Set<String> inactivePrototypeMacros = new LinkedHashSet<>(prototypeMacros);
			if(!inactiveMacros.isEmpty() && definitions.addAll(Arrays.asList(inactiveMacros.split("\n")))) {
				String content = withoutPrototypeMacroCalls(parsedContent, definitions, inactivePrototypeMacros);
				String extendedPreamble = String.join("\n", definitions);
				IASTTranslationUnit reparsed = parse(filePath, content, astDiff, extendedPreamble);
				if(problems(reparsed) <= problems(translationUnit) && problems(reparsed, true) < problems(translationUnit, true)) {
					translationUnit = reparsed;
					macros = extendedPreamble;
					parsedContent = content;
					prototypeMacros.addAll(inactivePrototypeMacros);
				}
			}
		}
		//CDT parses the calls of the function templates it does not know as comparisons, i.e., std::make_unique<T>(x) as (std::make_unique < T) > (x),
		//so the file is parsed again with the declarations of these function templates in the included file
		String preamble = macros;
		String templates = misparsedFunctionTemplates(translationUnit, parsedContent, preamble);
		if(!templates.isEmpty()) {
			String extendedPreamble = preamble.isEmpty() ? templates : preamble + "\n" + templates;
			IASTTranslationUnit reparsed = parse(filePath, parsedContent, astDiff, extendedPreamble);
			//the declared classes can reveal the classes of other variables, i.e., Mat of bits in the body of Mat Dictionary::f(const Mat &bits),
			//whose names CDT looks up once the class Dictionary is declared
			Set<String> declared = new LinkedHashSet<>(Arrays.asList(templates.split("\n")));
			while(true) {
				List<String> more = new ArrayList<>(Arrays.asList(misparsedFunctionTemplates(reparsed, parsedContent, extendedPreamble).split("\n")));
				more.removeIf(declaration -> declaration.isEmpty() || declared.contains(declaration));
				if(more.isEmpty()) {
					break;
				}
				declared.addAll(more);
				extendedPreamble = extendedPreamble + "\n" + String.join("\n", more);
				reparsed = parse(filePath, parsedContent, astDiff, extendedPreamble);
			}
			if(problems(reparsed) <= problems(translationUnit)) {
				translationUnit = reparsed;
				preamble = extendedPreamble;
			}
		}
		//CDT parses the declarations of the variables whose type is a class template it does not know as comparisons,
		//i.e., std::vector<T> x = e; as (std::vector < T) > x = e, so the file is parsed again with the declarations of these types in the included file
		String types = misparsedTemplateTypes(translationUnit, parsedContent, preamble);
		if(!types.isEmpty()) {
			String extendedPreamble = preamble.isEmpty() ? types : preamble + "\n" + types;
			IASTTranslationUnit reparsed = parse(filePath, parsedContent, astDiff, extendedPreamble);
			if(problems(reparsed) <= problems(translationUnit)) {
				translationUnit = reparsed;
				preamble = extendedPreamble;
			}
		}
		//CDT parses the conditions starting with a name it does not know as declarations of variables whose type is the name,
		//i.e., if (m_isX11 && m_xwaylandSurface) as the declaration of the reference m_xwaylandSurface of type m_isX11,
		//which a condition cannot declare without an initializer, so the file is parsed again with these names declared as variables in the included file
		String variables = misparsedConditions(translationUnit, parsedContent);
		if(!variables.isEmpty()) {
			String extendedPreamble = preamble.isEmpty() ? variables : preamble + "\n" + variables;
			IASTTranslationUnit reparsed = parse(filePath, parsedContent, astDiff, extendedPreamble);
			if(problems(reparsed) <= problems(translationUnit)) {
				translationUnit = reparsed;
				preamble = extendedPreamble;
			}
		}
		//CDT parses the statements calling the result of the call of a function it does not know as declarations of variables whose type is the function,
		//i.e., f(a)(b); as the declaration of a with type f, so the file is parsed again with these names declared as functions in the included file
		String functions = misparsedCalls(translationUnit, parsedContent, preamble);
		if(!functions.isEmpty()) {
			String extendedPreamble = preamble.isEmpty() ? functions : preamble + "\n" + functions;
			IASTTranslationUnit reparsed = parse(filePath, parsedContent, astDiff, extendedPreamble);
			//the declared functions can make CDT parse other calls as declarations, i.e., docOpenInNewInstance(TransferClone); of Notepad++ NppCommands.cpp,
			//which it parses as a call without them, so the calls are declared until no other misparsed call is found
			Set<String> declared = new LinkedHashSet<>(Arrays.asList(functions.split("\n")));
			while(true) {
				List<String> more = new ArrayList<>(Arrays.asList(misparsedCalls(reparsed, parsedContent, extendedPreamble).split("\n")));
				more.removeIf(declaration -> declaration.isEmpty() || declared.contains(declaration));
				if(more.isEmpty()) {
					break;
				}
				declared.addAll(more);
				extendedPreamble = extendedPreamble + "\n" + String.join("\n", more);
				reparsed = parse(filePath, parsedContent, astDiff, extendedPreamble);
			}
			if(problems(reparsed) <= problems(translationUnit)) {
				translationUnit = reparsed;
				preamble = extendedPreamble;
			}
		}
		//the C++ parser cannot parse the K&R function definitions of C code, i.e., int f(a, b) int a; char *b; { ... }, so their declaration lists,
		//found by the C parser of CDT, are blanked for the C++ parser, which then parses the definitions with the names of the parameters as their types,
		//and the declarations of the parameters are parsed on their own at their offsets
		String content = parsedContent;
		Map<Integer, List<IASTSimpleDeclaration>> knrDeclarations = Map.of();
		//the problems include those of the branches that are not taken, which can hold the only K&R function definitions of the file
		if(keywordNames(filePath) && problems(translationUnit, true) > 0) {
			Map<Integer, List<int[]>> declarationLists = knrDeclarationLists(filePath, parsedContent, preamble);
			if(!declarationLists.isEmpty()) {
				String blanked = blank(parsedContent, declarationLists, true);
				IASTTranslationUnit reparsed = parse(filePath, blanked, astDiff, preamble);
				//the bodies of the K&R function definitions, which the parser did not parse before, can use unknown macros,
				//i.e., FAR in struct inflate_state FAR *state; of zlib inffast.c, which are defined like the others
				String knrPreamble = preamble;
				Set<String> definitions = new LinkedHashSet<>(preamble.isEmpty() ? List.of() : Arrays.asList(preamble.split("\n")));
				for(String more = unknownDeclarationMacros(reparsed, blanked); !more.isEmpty() && definitions.addAll(Arrays.asList(more.split("\n"))); more = unknownDeclarationMacros(reparsed, blanked)) {
					knrPreamble = String.join("\n", definitions);
					reparsed = parse(filePath, blanked, astDiff, knrPreamble);
				}
				if(problems(reparsed, true) < problems(translationUnit, true)) {
					translationUnit = reparsed;
					content = blanked;
					preamble = knrPreamble;
					knrDeclarations = knrDeclarations(filePath, blank(parsedContent, declarationLists, false), declarationLists, astDiff, preamble);
				}
			}
		}
		//a branch that the parser took, because a macro of its condition is defined in a header it does not have, but whose text is not code,
		//i.e., Call UPDATE_HASH() MIN_MATCH-3 more times in #if MIN_MATCH != 3 of zlib deflate.c, where MIN_MATCH is 3, is blanked like a branch not taken,
		//since its problem continues past the #endif, i.e., into while (s->insert) {...}
		Set<Integer> untakenDirectives = new LinkedHashSet<>();
		Map<Integer, int[]> unparsedBranches = unparsedTakenBranches(translationUnit, content);
		if(!unparsedBranches.isEmpty()) {
			StringBuilder blanked = new StringBuilder(content);
			for(int[] range : unparsedBranches.values()) {
				for(int i = range[0]; i < range[1]; i++) {
					if(blanked.charAt(i) != '\n' && blanked.charAt(i) != '\r') {
						blanked.setCharAt(i, ' ');
					}
				}
			}
			IASTTranslationUnit reparsed = parse(filePath, blanked.toString(), astDiff, preamble);
			if(problems(reparsed) < problems(translationUnit)) {
				translationUnit = reparsed;
				content = blanked.toString();
				untakenDirectives.addAll(unparsedBranches.keySet());
			}
		}
		return new ParsedFile(translationUnit, preamble, content, knrDeclarations, prototypeMacros, untakenDirectives);
	}

	//the code of the branches taken by the parser without nested directives with a problem that continues past the end of the branch or is the code of the branch, by the offsets of their directives,
	//i.e., Call UPDATE_HASH() MIN_MATCH-3 more times after #if MIN_MATCH != 3, whose problem continues into the while statement after the #endif
	private static Map<Integer, int[]> unparsedTakenBranches(IASTTranslationUnit translationUnit, String content) {
		List<int[]> problems = new ArrayList<>();
		translationUnit.accept(new ASTVisitor(true) {
			@Override
			public int visit(IASTProblem problem) {
				if(problem.getFileLocation() != null && problem.isPartOfTranslationUnitFile()) {
					IASTFileLocation location = problem.getFileLocation();
					problems.add(new int[] {location.getNodeOffset(), location.getNodeOffset() + location.getNodeLength()});
				}
				return PROCESS_CONTINUE;
			}
		});
		Map<Integer, int[]> branches = new LinkedHashMap<>();
		if(problems.isEmpty()) {
			return branches;
		}
		List<IASTPreprocessorStatement> statements = new ArrayList<>();
		for(IASTPreprocessorStatement statement : translationUnit.getAllPreprocessorStatements()) {
			if(isPartOfFile(statement) && statement.getFileLocation() != null) {
				statements.add(statement);
			}
		}
		for(int i = 0; i + 1 < statements.size(); i++) {
			IASTPreprocessorStatement statement = statements.get(i);
			IASTPreprocessorStatement next = statements.get(i + 1);
			boolean alternativeOrEnd = next instanceof IASTPreprocessorElifStatement || next instanceof IASTPreprocessorElseStatement || next instanceof IASTPreprocessorEndifStatement;
			if(!isConditional(statement) || !taken(statement) || !alternativeOrEnd) {
				continue;
			}
			int start = statement.getFileLocation().getNodeOffset() + statement.getFileLocation().getNodeLength();
			int end = next.getFileLocation().getNodeOffset();
			int endifEnd = next.getFileLocation().getNodeOffset() + next.getFileLocation().getNodeLength();
			//or the code of the branch is one problem, i.e., the same text in the #if MIN_MATCH != 3 of deflate_fast, which only a comment and the end of the block follow
			int codeStart = start;
			while(codeStart < end && Character.isWhitespace(content.charAt(codeStart))) {
				codeStart++;
			}
			int codeEnd = end;
			while(codeEnd > codeStart && Character.isWhitespace(content.charAt(codeEnd - 1))) {
				codeEnd--;
			}
			int branchStart = codeStart, branchEnd = codeEnd;
			if(problems.stream().anyMatch(problem -> problem[0] >= start && problem[0] < end && problem[1] > endifEnd
					|| branchStart < branchEnd && problem[0] == branchStart && problem[1] >= branchEnd)) {
				branches.put(statement.getFileLocation().getNodeOffset(), new int[] {start, end});
			}
		}
		return branches;
	}

	//the content with the calls of the prototype macros blanked, i.e., int f   (int x) ; for int f OF((int x));, keeping the offsets,
	//whose definitions are removed from the definitions and their names added to the prototype macros
	private static String withoutPrototypeMacroCalls(String content, Set<String> definitions, Set<String> prototypeMacros) {
		for(Iterator<String> iterator = definitions.iterator(); iterator.hasNext();) {
			Matcher definition = PROTOTYPE_DEFINITION.matcher(iterator.next());
			if(definition.matches()) {
				prototypeMacros.add(definition.group(1));
				iterator.remove();
			}
		}
		if(prototypeMacros.isEmpty()) {
			return content;
		}
		StringBuilder blanked = new StringBuilder(content);
		Matcher call = Pattern.compile("\\b(" + String.join("|", prototypeMacros) + ")\\s*\\(").matcher(content);
		while(call.find()) {
			int open = call.end() - 1;
			int depth = 0;
			int close = -1;
			for(int i = open; i < content.length(); i++) {
				char c = content.charAt(i);
				if(c == '(') {
					depth++;
				}
				else if(c == ')' && --depth == 0) {
					close = i;
					break;
				}
			}
			if(close < 0) {
				continue;
			}
			for(int i = call.start(); i <= open; i++) {
				blanked.setCharAt(i, ' ');
			}
			blanked.setCharAt(close, ' ');
		}
		return blanked.toString();
	}

	//the definition of a prototype macro, i.e., #define OF(args) args
	private static final Pattern PROTOTYPE_DEFINITION = Pattern.compile("#define ([A-Za-z_][A-Za-z0-9_]*)\\(args\\) args");

	//the spans of the declarations of the parameters of the K&R function definitions, i.e., int a; and char *b; in int f(a, b) int a; char *b; { ... },
	//by the offsets of the declarators of the definitions, i.e., f(a, b), with the definitions of the preamble included, i.e., #define local for local int f(a) int a; { ... },
	//without which the C parser does not parse the definitions in the preprocessor branches that are not taken
	private static Map<Integer, List<int[]>> knrDeclarationLists(String filePath, String fileContent, String preamble) throws CoreException {
		ScannerInfo scanInfo = new ExtendedScannerInfo(new HashMap<>(), new String[0], new String[0], preamble.isEmpty() ? new String[0] : new String[] {TEMPLATES_FILE});
		IncludeFileContentProvider includeProvider = new InternalFileContentProvider() {
			@Override
			public InternalFileContent getContentForInclusion(String path, IMacroDictionary macroDictionary) {
				return path.equals(TEMPLATES_FILE) ? (InternalFileContent) FileContent.create(TEMPLATES_FILE, preamble.toCharArray()) : null;
			}

			@Override
			public InternalFileContent getContentForInclusion(IIndexFileLocation location, String astPath) {
				return null;
			}
		};
		IASTTranslationUnit translationUnit = GCCLanguage.getDefault().getASTTranslationUnit(FileContent.create(filePath, fileContent.toCharArray()), scanInfo,
				includeProvider, EmptyCIndex.INSTANCE, GCCLanguage.OPTION_IS_SOURCE_UNIT | GCCLanguage.OPTION_PARSE_INACTIVE_CODE, new DefaultLogService());
		Map<Integer, List<int[]>> declarationLists = new TreeMap<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitDeclarations = true;
				includeInactiveNodes = true;
			}

			@Override
			public int visit(IASTDeclaration declaration) {
				if(declaration instanceof IASTFunctionDefinition function && function.getDeclarator() instanceof ICASTKnRFunctionDeclarator declarator && declarator.getFileLocation() != null) {
					List<int[]> spans = new ArrayList<>();
					for(IASTDeclaration parameterDeclaration : declarator.getParameterDeclarations()) {
						IASTFileLocation location = parameterDeclaration.getFileLocation();
						if(location == null || !parameterDeclaration.isPartOfTranslationUnitFile()) {
							return PROCESS_SKIP;
						}
						spans.add(new int[] {location.getNodeOffset(), location.getNodeOffset() + location.getNodeLength()});
					}
					if(!spans.isEmpty()) {
						declarationLists.put(declarator.getFileLocation().getNodeOffset(), spans);
					}
					return PROCESS_SKIP;
				}
				return PROCESS_CONTINUE;
			}
		});
		return declarationLists;
	}

	//the content with the declarations of the lists blanked, or with everything else blanked, keeping the line breaks and thus the offsets
	private static String blank(String fileContent, Map<Integer, List<int[]>> declarationLists, boolean declarations) {
		char[] content = fileContent.toCharArray();
		boolean[] inDeclaration = new boolean[content.length];
		for(List<int[]> spans : declarationLists.values()) {
			for(int[] span : spans) {
				Arrays.fill(inDeclaration, span[0], Math.min(span[1], content.length), true);
			}
		}
		for(int i = 0; i < content.length; i++) {
			if(inDeclaration[i] == declarations && content[i] != '\n' && content[i] != '\r') {
				content[i] = ' ';
			}
		}
		return new String(content);
	}

	//the declarations of the parameters of the K&R function definitions parsed by the C++ parser in the content keeping only them,
	//by the offsets of the declarators of the definitions
	private static Map<Integer, List<IASTSimpleDeclaration>> knrDeclarations(String filePath, String declarationsOnly, Map<Integer, List<int[]>> declarationLists,
			boolean astDiff, String preamble) throws CoreException {
		IASTTranslationUnit translationUnit = parse(filePath, declarationsOnly, astDiff, preamble);
		Map<Integer, List<IASTSimpleDeclaration>> declarations = new HashMap<>();
		for(IASTDeclaration declaration : translationUnit.getDeclarations(true)) {
			IASTFileLocation location = declaration.getFileLocation();
			if(declaration instanceof IASTSimpleDeclaration simpleDeclaration && location != null && isPartOfFile(declaration)) {
				for(Map.Entry<Integer, List<int[]>> entry : declarationLists.entrySet()) {
					List<int[]> spans = entry.getValue();
					if(location.getNodeOffset() >= spans.get(0)[0] && location.getNodeOffset() < spans.get(spans.size() - 1)[1]) {
						declarations.computeIfAbsent(entry.getKey(), k -> new ArrayList<>()).add(simpleDeclaration);
					}
				}
			}
		}
		return declarations;
	}

	//the start of a declaration of a variable whose type is a class template, i.e., ns::T<A> x = e;
	private static final Pattern TEMPLATE_TYPE_DECLARATION = Pattern.compile("[A-Za-z_][\\w:]*\\s*<[^;{}()]*>\\s*[*&]*\\s*[A-Za-z_]\\w*\\s*(=|;|\\{|\\()");

	//the declarations of the unknown class templates and of the unknown types in their template arguments in the declarations of variables
	//that CDT parsed as comparisons, in their namespaces or in the unknown classes containing them
	private static String misparsedTemplateTypes(IASTTranslationUnit translationUnit, String fileContent, String preamble) {
		List<int[]> ranges = new ArrayList<>();
		Map<String, IASTName> names = new HashMap<>();
		Set<String> owners = new LinkedHashSet<>();
		Map<String, Boolean> types = new HashMap<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitStatements = true;
				shouldVisitDeclarations = true;
			}

			//the constructor with a parameter whose type is a class template CDT does not know is parsed as a member without type named after the parameter type,
			//i.e., the member SP<CLayerShellResource> for CLayerSurface(SP<CLayerShellResource>); in the class CLayerSurface
			@Override
			public int visit(IASTDeclaration declaration) {
				if(declaration instanceof IASTSimpleDeclaration simpleDeclaration && simpleDeclaration.getParent() instanceof ICPPASTCompositeTypeSpecifier &&
						simpleDeclaration.getDeclSpecifier() instanceof IASTSimpleDeclSpecifier declSpecifier && declSpecifier.getType() == IASTSimpleDeclSpecifier.t_unspecified &&
						declSpecifier.getRawSignature().isEmpty() && isPartOfFile(declaration)) {
					for(IASTDeclarator declarator : simpleDeclaration.getDeclarators()) {
						IASTDeclarator nestedDeclarator = declarator.getNestedDeclarator();
						if(declarator.getName().toString().isEmpty() && nestedDeclarator != null && nestedDeclarator.getName() instanceof ICPPASTTemplateId templateId &&
								templateId.getFileLocation() != null) {
							int start = templateId.getFileLocation().getNodeOffset();
							ranges.add(new int[] {start, start + templateId.getFileLocation().getNodeLength()});
							names.putIfAbsent(templateId.getTemplateName().toString().replaceAll("\\s+", ""), templateId.getTemplateName());
							for(IASTNode argument : templateId.getTemplateArguments()) {
								argument.accept(new ASTVisitor() {
									{
										shouldVisitNames = true;
									}

									@Override
									public int visit(IASTName name) {
										names.putIfAbsent(name.toString().replaceAll("\\s+", ""), name);
										return PROCESS_SKIP;
									}
								});
							}
						}
					}
				}
				return PROCESS_CONTINUE;
			}

			@Override
			public int visit(IASTStatement statement) {
				IASTFileLocation location = statement.getFileLocation();
				if(statement instanceof IASTExpressionStatement expressionStatement && expressionStatement.getExpression() instanceof IASTBinaryExpression
						&& location != null && isPartOfFile(statement)) {
					int start = location.getNodeOffset();
					int end = start + location.getNodeLength();
					Matcher matcher = TEMPLATE_TYPE_DECLARATION.matcher(fileContent);
					matcher.region(start, Math.min(end, fileContent.length()));
					if(matcher.lookingAt()) {
						//the type of the declaration, without the initializer, i.e., ns::T<A> in ns::T<A> x = f<B>(y);
						ranges.add(new int[] {start, matcher.end()});
						statement.accept(new ASTVisitor() {
							{
								shouldVisitNames = true;
							}

							@Override
							public int visit(IASTName name) {
								names.putIfAbsent(name.toString().replaceAll("\\s+", ""), name);
								return PROCESS_SKIP;
							}
						});
						String owner = ownerClassDeclaration(expressionStatement.getExpression(), fileContent, types);
						if(owner != null && !preamble.contains(owner)) {
							owners.add(owner);
						}
					}
				}
				return PROCESS_CONTINUE;
			}
		});
		if(ranges.isEmpty()) {
			return "";
		}
		Scope root = new Scope(true);
		for(Map.Entry<String, Boolean> entry : CppTreeGenerator.templateTypes(fileContent, ranges).entrySet()) {
			IASTName name = names.get(entry.getKey());
			if(name == null || name instanceof ICPPASTTemplateId || !(name.getLastName().resolveBinding() instanceof IProblemBinding)
					|| preamble.contains(" " + name.getLastName() + "(...);")) {
				continue;
			}
			Scope scope = root;
			if(name instanceof ICPPASTQualifiedName qualifiedName) {
				for(ICPPASTNameSpecifier qualifier : qualifiedName.getQualifier()) {
					if(!(qualifier instanceof IASTName qualifierName) || qualifierName instanceof ICPPASTTemplateId) {
						scope = null;
						break;
					}
					//a namespace, or a class that CDT does not know
					boolean namespace = isNamespace(qualifierName, fileContent, types);
					if(!namespace && !(qualifierName.resolveBinding() instanceof IProblemBinding)) {
						scope = null;
						break;
					}
					scope = scope.child(qualifierName.toString(), namespace);
					if(scope == null) {
						break;
					}
				}
			}
			if(scope != null) {
				scope.declarations.add(entry.getValue() ? "template<class... __rm_t__> struct " + name.getLastName() + ";" : "struct " + name.getLastName() + ";");
			}
		}
		StringBuilder code = new StringBuilder();
		root.append(code);
		for(String owner : owners) {
			code.append(owner).append('\n');
		}
		return code.toString().strip();
	}

	//a namespace or a class with the declarations of the types it contains
	private static class Scope {
		private final boolean namespace;
		private final Set<String> declarations = new LinkedHashSet<>();
		private final Map<String, Scope> children = new LinkedHashMap<>();

		private Scope(boolean namespace) {
			this.namespace = namespace;
		}

		//the scope with the name, or null when the name is both a namespace and a class
		private Scope child(String name, boolean namespace) {
			Scope child = children.computeIfAbsent(name, key -> new Scope(namespace));
			return child.namespace == namespace ? child : null;
		}

		private void append(StringBuilder code) {
			for(String declaration : declarations) {
				code.append(declaration).append('\n');
			}
			for(Map.Entry<String, Scope> entry : children.entrySet()) {
				code.append(entry.getValue().namespace ? "namespace " + entry.getKey() + " {\n" : "struct " + entry.getKey() + " {\n");
				entry.getValue().append(code);
				code.append(entry.getValue().namespace ? "}\n" : "};\n");
			}
		}
	}

	//the included file with the definitions of the macros and the declarations of the function templates that CDT does not know
	private static final String TEMPLATES_FILE = "/__rm_templates__.h";
	//the included file with the declarations of the standard library and Abseil and the definitions of googletest and googlemock, whose headers are not available
	private static final String STUBS_FILE = "/__rm_stubs__.h";
	private static final String STANDARD_LIBRARY_STUB = stub("/cpp-stubs/std.h");
	private static final String GOOGLE_TEST_STUB = stub("/cpp-stubs/gtest.h");
	private static final String ABSEIL_STUB = stub("/cpp-stubs/absl.h");
	private static final String PROTOCOL_BUFFERS_STUB = stub("/cpp-stubs/protobuf.h");
	private static final String LINUX_KERNEL_STUB = stub("/cpp-stubs/linux.h");
	private static final String THREAD_SAFETY_STUB = stub("/cpp-stubs/threadsafety.h");
	private static final String QT_STUB = stub("/cpp-stubs/qt.h");
	private static final String CATCH2_STUB = stub("/cpp-stubs/catch2.h");
	private static final String WINDOWS_STUB = stub("/cpp-stubs/windows.h");
	private static final String OPENCV_STUB = stub("/cpp-stubs/opencv.h");
	//the include of windows.h, in any case, i.e., #include <windows.h> or #include <Windows.h>
	private static final Pattern WINDOWS_INCLUDE = Pattern.compile("#include\\s*[<\"](?i:windows\\.h)[>\"]");
	//the test cases of Catch2 at the start of a line, with their names, i.e., TEST_CASE("Insert", "[document]") or SCENARIO("Insert")
	private static final Pattern CATCH2_TEST_CASE = Pattern.compile("^[ \\t]*(TEST_CASE|SCENARIO)\\s*\\(\\s*\"((?:[^\"\\\\\\n]|\\\\.)*)\"", Pattern.MULTILINE);
	//the name of the functions of the test cases of Catch2 in its stub
	private static final String CATCH2_TEST_CASE_FUNCTION = "__rm_catch2_test_case__";
	//the tests of googletest at the start of a line, i.e., TEST(Suite, Name) or TEST_P(Fixture, Name)
	private static final Pattern GOOGLE_TEST_MACRO = Pattern.compile("^[ \\t]*(?:TEST|TEST_F|TEST_P|TYPED_TEST|TYPED_TEST_P|GTEST_TEST)\\s*\\(\\s*[A-Za-z_][A-Za-z0-9_]*\\s*,", Pattern.MULTILINE);
	//the Qt class macros and the includes of the headers of Qt
	//a statement emitting a signal, i.e., emit owner->modify_attempt(); or emit this->changed();
	private static final Pattern QT_EMIT = Pattern.compile("^[ \\t]*emit\\s+[A-Za-z_][A-Za-z0-9_]*\\s*(?:->|\\.)", Pattern.MULTILINE);
	private static final Pattern QT_CLASS_MACRO = Pattern.compile("\\bQ_(?:OBJECT|GADGET|NAMESPACE)\\b");
	private static final Pattern QT_INCLUDE = Pattern.compile("#include\\s*[<\"](?:Qt[A-Za-z]*/)?Q[A-Z][A-Za-z]*[>\"]");
	//the thread safety annotations of Clang without a library prefix, i.e., EXCLUSIVE_LOCKS_REQUIRED(cs_main) but not ABSL_EXCLUSIVE_LOCKS_REQUIRED(mu)
	private static final Pattern THREAD_SAFETY_ANNOTATION = Pattern.compile("\\b(EXCLUSIVE_LOCKS_REQUIRED|SHARED_LOCKS_REQUIRED|LOCKS_EXCLUDED|GUARDED_BY|PT_GUARDED_BY|LOCK_RETURNED"
			+ "|ACQUIRED_AFTER|ACQUIRED_BEFORE|EXCLUSIVE_LOCK_FUNCTION|SHARED_LOCK_FUNCTION|EXCLUSIVE_TRYLOCK_FUNCTION|SHARED_TRYLOCK_FUNCTION|UNLOCK_FUNCTION|ASSERT_EXCLUSIVE_LOCK)\\s*\\(");

	//the stub without the lines of its documentation, since CDT gives the comments of the included files with their offsets in these files
	private static String stub(String resource) {
		try(InputStream input = CppFileProcessor.class.getResourceAsStream(resource)) {
			String content = new String(input.readAllBytes(), StandardCharsets.UTF_8);
			return content.lines().filter(line -> !line.startsWith("//")).collect(Collectors.joining("\n"));
		}
		catch(IOException | NullPointerException e) {
			throw new IllegalStateException("Missing stub " + resource, e);
		}
	}

	//a stub with the condition of the code that needs it
	record Stub(String content, Predicate<String> needed) {}

	//the parts of the stub of a file after the standard library, in their order in the stub: the parts of googletest and googlemock when the file includes their headers or defines tests,
	//the parts of Catch2 when the file defines tests, and the parts of Abseil, Protocol Buffers and Qt when the file uses them
	private static final List<Stub> STUBS = List.of(
			//also the tests that include gtest through another header, i.e., #include "test_precomp.hpp" of OpenCV, found at their TEST(
			new Stub(GOOGLE_TEST_STUB, fileContent -> fileContent.contains("#include \"gtest/") || fileContent.contains("#include \"gmock/") ||
					fileContent.contains("#include <gtest/") || fileContent.contains("#include <gmock/") ||
					(fileContent.contains("TEST") && GOOGLE_TEST_MACRO.matcher(fileContent).find())),
			new Stub(ABSEIL_STUB, fileContent -> fileContent.contains("absl") || fileContent.contains("ABSL_")),
			//the code generated by protoc and the code using the Protocol Buffers library
			new Stub(PROTOCOL_BUFFERS_STUB, fileContent -> fileContent.contains("google/protobuf/") || fileContent.contains("GOOGLE_PROTOBUF") || fileContent.contains("PROTOBUF_")),
			//the code of the Linux kernel, which includes its own headers
			new Stub(LINUX_KERNEL_STUB, fileContent -> fileContent.contains("#include <linux/") || fileContent.contains("#include <asm/")),
			//also the files using WITH_LOCK of Bitcoin Core without an annotation, i.e., its tests
			new Stub(THREAD_SAFETY_STUB, fileContent -> fileContent.contains("WITH_LOCK(") || (threadSafetyAnnotationName(fileContent) && THREAD_SAFETY_ANNOTATION.matcher(fileContent).find())),
			//the tests of Catch2, found at their TEST_CASE( or SCENARIO(, since the files include Catch2 through different headers, i.e., catch.hpp or catch2/catch_test_macros.hpp
			new Stub(CATCH2_STUB, fileContent -> (fileContent.contains("TEST_CASE") || fileContent.contains("SCENARIO")) && CATCH2_TEST_CASE.matcher(fileContent).find()),
			//the code of Windows, found at the include of windows.h, at the COM method macros and the calling convention of the Windows API, at the calling conventions of MSVC
			//or at LPARAM, the parameter type of the window procedures, since the files of a project include windows.h through their own headers
			new Stub(WINDOWS_STUB, fileContent -> fileContent.contains("STDMETHOD") || fileContent.contains("WINAPI") || fileContent.contains("__cdecl") || fileContent.contains("__stdcall") ||
					fileContent.contains("LPARAM") || (fileContent.contains("indows.h") && WINDOWS_INCLUDE.matcher(fileContent).find())),
			//the dispatch of OpenCV to the optimizations of the running CPU, i.e., CV_CPU_DISPATCH(fn, (args), CV_CPU_DISPATCH_MODES_ALL);
			new Stub(OPENCV_STUB, fileContent -> fileContent.contains("CV_CPU_DISPATCH(")),
			//only for the files using Qt, since signals, slots and emit are ordinary names elsewhere
			new Stub(QT_STUB, fileContent -> usesQt(fileContent)));

	//the stubs among the candidates that the code needs, i.e., among the stubs that the whole file needs for the file with the code of some of its preprocessor branches blanked,
	//since the conditions find only the text that is not blanked, which is in the whole file too
	static List<Stub> neededStubs(String fileContent, List<Stub> candidates) {
		List<Stub> needed = new ArrayList<>();
		for(Stub stub : candidates) {
			if(stub.needed().test(fileContent)) {
				needed.add(stub);
			}
		}
		return needed;
	}

	static List<Stub> neededStubs(String fileContent) {
		return neededStubs(fileContent, STUBS);
	}

	//the stub of the file, with the standard library and the parts the file needs
	private static String stubs(List<Stub> needed) {
		StringBuilder stubs = new StringBuilder(STANDARD_LIBRARY_STUB);
		for(Stub stub : needed) {
			stubs.append("\n").append(stub.content());
		}
		return stubs.toString();
	}

	//the files containing a part of the name of every thread safety annotation, which are found much faster than the pattern, run on every parse of the file,
	//and not in the other names with LOCK of the Linux kernel, i.e., DEBUG_LOCKS_WARN_ON or raw_spin_rq_lock_nested
	private static boolean threadSafetyAnnotationName(String fileContent) {
		return fileContent.contains("LOCKS_REQUIRED") || fileContent.contains("LOCKS_EXCLUDED") || fileContent.contains("GUARDED_BY") || fileContent.contains("LOCK_RETURNED") ||
				fileContent.contains("ACQUIRED_") || fileContent.contains("LOCK_FUNCTION") || fileContent.contains("ASSERT_EXCLUSIVE_LOCK");
	}

	//the files using Qt, i.e., the classes with Q_OBJECT or Q_GADGET, the statements emitting signals and the files including the headers of Qt, such as <QObject> or <QtCore/QString>,
	//where the includes are matched at their #include, which is much faster than finding the pattern in the whole file
	private static boolean usesQt(String fileContent) {
		//the names of the macros are found much faster than the pattern, and not in the other names with Q_ of the Linux kernel, i.e., TASK_ON_RQ_QUEUED
		if((fileContent.contains("Q_OBJECT") || fileContent.contains("Q_GADGET") || fileContent.contains("Q_NAMESPACE")) && QT_CLASS_MACRO.matcher(fileContent).find()) {
			return true;
		}
		//the signals emitted in the files that include Qt through their own headers, i.e., emit owner->modify_attempt();, which is not C++ without Qt
		if(fileContent.contains("emit") && QT_EMIT.matcher(fileContent).find()) {
			return true;
		}
		Matcher include = QT_INCLUDE.matcher(fileContent);
		for(int i = fileContent.indexOf("#include"); i >= 0; i = fileContent.indexOf("#include", i + 1)) {
			if(include.region(i, fileContent.length()).lookingAt()) {
				return true;
			}
		}
		return false;
	}

	//the declaration specifiers that cannot follow the type of a declaration, i.e., virtual in DUCKDB_API virtual void f();
	private static final Pattern DECLARATION_MACRO = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s+(virtual|static|inline|explicit|friend|extern|constexpr|consteval|typedef|mutable|void|bool|char|int|float|double|short|long|signed|unsigned|auto|class|struct|enum|union|template|typename)\\b");

	//a call of a macro, i.e., ABSL_GUARDED_BY(mu)
	private static final Pattern TRAILING_MACRO = Pattern.compile("\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*\\(");

	//a single name, i.e., local
	private static final Pattern LONE_NAME = Pattern.compile("\\s*[A-Za-z_][A-Za-z0-9_]*\\s*");

	//the start of a name
	private static final Pattern NEXT_NAME = Pattern.compile("\\s*[A-Za-z_]");

	private static final Set<String> KEYWORDS = Set.of("alignas", "alignof", "asm", "auto", "bool", "break", "case", "catch", "char", "char8_t", "char16_t", "char32_t",
			"class", "concept", "const", "consteval", "constexpr", "constinit", "const_cast", "continue", "co_await", "co_return", "co_yield", "decltype", "default",
			"delete", "do", "double", "dynamic_cast", "else", "enum", "explicit", "export", "extern", "false", "float", "for", "friend", "goto", "if", "inline", "int",
			"long", "mutable", "namespace", "new", "noexcept", "nullptr", "operator", "private", "protected", "public", "register", "reinterpret_cast", "requires",
			"return", "short", "signed", "sizeof", "static", "static_assert", "static_cast", "struct", "switch", "template", "this", "thread_local", "throw", "true",
			"try", "typedef", "typeid", "typename", "union", "unsigned", "using", "virtual", "void", "volatile", "wchar_t", "while");

	//the declarations of the unknown names that CDT parsed as the types of condition declarations without an initializer, i.e., extern int m_isX11;,
	//and of the unknown classes of the member functions containing them, whose scope CDT cannot look the names up in, i.e., struct A {}; for void A::f() {...}
	private static String misparsedConditions(IASTTranslationUnit translationUnit, String fileContent) {
		Set<String> declarations = new LinkedHashSet<>();
		//the names used as types in the file, which are computed once per name
		Map<String, Boolean> types = new HashMap<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitStatements = true;
			}

			@Override
			public int visit(IASTStatement statement) {
				IASTDeclaration condition = statement instanceof ICPPASTIfStatement ifStatement ? ifStatement.getConditionDeclaration() :
					statement instanceof ICPPASTWhileStatement whileStatement ? whileStatement.getConditionDeclaration() :
					statement instanceof ICPPASTSwitchStatement switchStatement ? switchStatement.getControllerDeclaration() :
					statement instanceof ICPPASTForStatement forStatement ? forStatement.getConditionDeclaration() : null;
				if(condition instanceof IASTSimpleDeclaration simple && isPartOfFile(condition) && simple.getDeclarators().length == 1
						&& simple.getDeclarators()[0].getInitializer() == null && simple.getDeclSpecifier() instanceof IASTNamedTypeSpecifier named
						&& named.getName().getLastName() == named.getName() && named.getName().resolveBinding() instanceof IProblemBinding) {
					declarations.add("extern int " + named.getName() + ";");
					String owner = ownerClassDeclaration(statement, fileContent, types);
					if(owner != null) {
						declarations.add(owner);
					}
				}
				return PROCESS_CONTINUE;
			}
		});
		return String.join("\n", declarations);
	}

	//the declarations of the unknown names that CDT parsed as the types of declaration statements with a parenthesized declarator followed by parameters,
	//i.e., int f(...); for f(a)(b);, when the names are not used as types in other declarations of the file,
	//in the namespaces of their qualifiers, i.e., namespace Printer { int Print(...); } for Printer::Print(ToString());,
	//and the declarations of the unknown classes of the member functions containing them, whose scope CDT cannot look the names up in,
	//i.e., struct CVerifyDB {}; for AssertLockHeld(cs_main); in CVerifyDB::VerifyDB, or struct A { struct B {}; }; for a call in A::B::f
	private static String misparsedCalls(IASTTranslationUnit translationUnit, String fileContent, String preamble) {
		//the declaration of each misparsed call and the class of the member function containing it, by the name of the call
		Map<String, Set<String>> declarations = new LinkedHashMap<>();
		Map<String, Set<OwnerPath>> owners = new HashMap<>();
		//the unknown classes qualifying the misparsed calls of their static member functions, by the names of the calls
		Map<String, Set<OwnerPath>> memberOwners = new HashMap<>();
		Set<String> types = new HashSet<>();
		Map<String, Boolean> usedAsTypes = new HashMap<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitDeclSpecifiers = true;
			}

			@Override
			public int visit(IASTDeclSpecifier declSpecifier) {
				if(declSpecifier instanceof IASTNamedTypeSpecifier named && isPartOfFile(named)) {
					String name = named.getName().getLastName().toString();
					boolean misparsedCall = misparsedCall(named, fileContent);
					String declaration = misparsedCall ? functionDeclaration(named.getName(), fileContent, usedAsTypes) : null;
					OwnerPath memberOwner = misparsedCall && declaration == null ? memberOwnerPath(named.getName(), fileContent, usedAsTypes) : null;
					if(memberOwner != null) {
						memberOwners.computeIfAbsent(name, key -> new LinkedHashSet<>()).add(memberOwner);
					}
					else if(declaration != null) {
						declarations.computeIfAbsent(name, key -> new LinkedHashSet<>()).add(declaration);
						OwnerPath owner = ownerPath(named, fileContent, usedAsTypes, true);
						if(owner != null) {
							owners.computeIfAbsent(name, key -> new LinkedHashSet<>()).add(owner);
						}
					}
					else {
						types.add(name);
					}
				}
				return PROCESS_CONTINUE;
			}
		});
		declarations.keySet().removeAll(types);
		memberOwners.keySet().removeAll(types);
		Set<String> code = new LinkedHashSet<>();
		Set<OwnerPath> paths = new LinkedHashSet<>();
		for(String name : declarations.keySet()) {
			code.addAll(declarations.get(name));
			paths.addAll(owners.getOrDefault(name, Set.of()));
		}
		Map<OwnerPath, Set<String>> members = new LinkedHashMap<>();
		for(String name : memberOwners.keySet()) {
			for(OwnerPath owner : memberOwners.get(name)) {
				paths.add(owner);
				members.computeIfAbsent(owner, key -> new LinkedHashSet<>()).add("static int " + name + "(...);");
			}
		}
		String classes = ownerClassDeclarations(paths, members, preamble);
		if(!classes.isEmpty()) {
			code.add(classes);
		}
		return String.join("\n", code);
	}

	//the declaration of the function named after the type of a misparsed call, in the namespaces of its qualifiers, i.e., namespace tsl { int BlockUntilReady(...); },
	//or nothing when a qualifier is not a namespace, i.e., the class LayoutUtil used as a type in the file
	//also of a fully qualified name, in the global namespace, i.e., int MessageBeep(...); for ::MessageBeep(MB_OK);
	private static String functionDeclaration(IASTName name, String fileContent, Map<String, Boolean> types) {
		if(!(name instanceof ICPPASTQualifiedName qualifiedName)) {
			return "int " + name + "(...);";
		}
		List<String> namespaces = new ArrayList<>();
		for(ICPPASTNameSpecifier specifier : qualifiedName.getQualifier()) {
			if(!(specifier instanceof IASTName qualifier) || qualifier instanceof ICPPASTTemplateId || !isNamespace(qualifier, fileContent, types)) {
				return null;
			}
			namespaces.add(qualifier.toString());
		}
		return inNamespaces(namespaces, "int " + qualifiedName.getLastName() + "(...);");
	}

	//the namespaces and the unknown classes qualifying a misparsed call of a static member function, i.e., [] and [AutoCompletion] for AutoCompletion::drawAutocomplete(_pEditView);,
	//where the first qualifiers that are namespaces are the namespaces, or nothing when a qualifier is a template or a known class
	private static OwnerPath memberOwnerPath(IASTName name, String fileContent, Map<String, Boolean> types) {
		if(!(name instanceof ICPPASTQualifiedName qualifiedName)) {
			return null;
		}
		List<String> namespaces = new ArrayList<>();
		List<String> classes = new ArrayList<>();
		for(ICPPASTNameSpecifier specifier : qualifiedName.getQualifier()) {
			if(!(specifier instanceof IASTName qualifier) || qualifier instanceof ICPPASTTemplateId) {
				return null;
			}
			if(classes.isEmpty() && isNamespace(qualifier, fileContent, types)) {
				namespaces.add(qualifier.toString());
			}
			else if(qualifier.resolveBinding() instanceof IProblemBinding) {
				classes.add(qualifier.toString());
			}
			else {
				return null;
			}
		}
		return classes.isEmpty() ? null : new OwnerPath(namespaces, classes);
	}

	//the namespaces and the classes enclosing the unknown class of a member function, i.e., [xla] and [CommonPjRtBuffer, ScopedHold] for xla::CommonPjRtBuffer::ScopedHold::f
	private record OwnerPath(List<String> namespaces, List<String> classes) {}

	//the declarations of the classes of the paths, with the nested classes in the declarations of their enclosing classes and the declarations of their members,
	//i.e., struct AutoCompletion { static int drawAutocomplete(...); };, without the classes the preamble defines
	private static String ownerClassDeclarations(Set<OwnerPath> paths, Map<OwnerPath, Set<String>> members, String preamble) {
		Map<List<String>, Map<String, Object>> classesByNamespaces = new LinkedHashMap<>();
		for(OwnerPath path : paths) {
			if(preamble.contains("struct " + path.classes().get(0) + " {")) {
				continue;
			}
			Map<String, Object> level = classesByNamespaces.computeIfAbsent(path.namespaces(), key -> new LinkedHashMap<>());
			for(String name : path.classes()) {
				@SuppressWarnings("unchecked")
				Map<String, Object> next = (Map<String, Object>)level.computeIfAbsent(name, key -> new LinkedHashMap<String, Object>());
				level = next;
			}
			//the members are the entries without nested classes
			for(String member : members.getOrDefault(path, Set.of())) {
				level.put(member, null);
			}
		}
		List<String> code = new ArrayList<>();
		for(var entry : classesByNamespaces.entrySet()) {
			code.add(inNamespaces(entry.getKey(), structs(entry.getValue())));
		}
		return String.join("\n", code);
	}

	@SuppressWarnings("unchecked")
	private static String structs(Map<String, Object> classes) {
		StringBuilder code = new StringBuilder();
		for(var entry : classes.entrySet()) {
			if(entry.getValue() == null) {
				code.append(entry.getKey()).append(" ");
				continue;
			}
			Map<String, Object> nested = (Map<String, Object>)entry.getValue();
			code.append("struct ").append(entry.getKey()).append(" {").append(nested.isEmpty() ? "" : " " + structs(nested) + " ").append("};");
		}
		return code.toString();
	}

	private static boolean misparsedCall(IASTNamedTypeSpecifier named, String fileContent) {
		if(!(named.getParent() instanceof IASTSimpleDeclaration declaration) || !(declaration.getParent() instanceof IASTDeclarationStatement)
				|| declaration.getDeclarators().length != 1 || named.getStorageClass() != IASTDeclSpecifier.sc_unspecified || named.isConst()) {
			return false;
		}
		IASTDeclarator declarator = declaration.getDeclarators()[0];
		IASTName name = named.getName();
		IASTFileLocation location = name.getFileLocation();
		if(declarator.getNestedDeclarator() == null || declarator.getPointerOperators().length > 0 || name.getLastName() instanceof ICPPASTTemplateId
				|| name instanceof ICPPASTTemplateId || location == null || !(name.resolveBinding() instanceof IProblemBinding)) {
			return false;
		}
		int end = location.getNodeOffset() + location.getNodeLength();
		return end <= fileContent.length() && fileContent.substring(location.getNodeOffset(), end).equals(name.toString()) && nextNonWhitespace(fileContent, end) == '(';
	}

	//an unknown macro between if or while and the condition, i.e., UNLIKELY in if UNLIKELY (x) or in if UNLIKELY /* comment */ (x)
	private static final Pattern CONDITION_MACRO = Pattern.compile("(?:if|while)(?:\\s|/\\*.*?\\*/)+([A-Za-z_][A-Za-z0-9_]*)(?:\\s|/\\*.*?\\*/)*\\(", Pattern.DOTALL);

	//a class head with two names, one of them a macro, i.e., class Builder FLATBUFFERS_FINAL_CLASS { or class DUCKDB_API Catalog : public Base {
	private static final Pattern CLASS_HEAD_MACRO = Pattern.compile("(?:class|struct|union)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*[{:]");

	//a name written in capitals, digits and underscores, with at least one capital, i.e., FLATBUFFERS_FINAL_CLASS
	private static boolean isMacroName(String name) {
		return name.chars().anyMatch(Character::isUpperCase) && name.chars().allMatch(c -> Character.isUpperCase(c) || Character.isDigit(c) || c == '_') && name.length() > 1;
	}

	//the definitions of the unknown macros at the start of declarations, which are followed by a declaration specifier that cannot follow a type,
	//of the unknown macros in the heads of classes, and of the unknown macros between if or while and the condition, which CDT parses as problems
	private static String unknownDeclarationMacros(IASTTranslationUnit translationUnit, String fileContent) {
		return unknownDeclarationMacros(translationUnit, fileContent, false);
	}

	//the definitions of the unknown macros, also in the branches that the parser does not take when inactive is true
	private static String unknownDeclarationMacros(IASTTranslationUnit translationUnit, String fileContent, boolean inactive) {
		Set<String> expanded = new HashSet<>();
		for(IASTPreprocessorMacroExpansion expansion : translationUnit.getMacroExpansions()) {
			expanded.add(expansion.getMacroReference().toString());
		}
		Set<String> types = initializedVariableTypes(translationUnit);
		Set<String> declaredTypes = declaredTypes(translationUnit);
		//the definitions of the macros called at the start of a declaration, by the offsets of the calls, i.e., YUV444_FUNC in YUV444_FUNC(WebPYuv444ToRgba_C, VP8YuvToRgba, 4)
		Map<Integer, String> calledDefinitions = new HashMap<>();
		for(IASTPreprocessorMacroExpansion expansion : translationUnit.getMacroExpansions()) {
			if(expansion.getFileLocation() != null && isPartOfFile(expansion)) {
				calledDefinitions.put(expansion.getFileLocation().getNodeOffset(), expansion.getMacroDefinition().getExpansion());
			}
		}
		Set<String> definitions = new LinkedHashSet<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitDeclarations = true;
				shouldVisitStatements = true;
				includeInactiveNodes = inactive;
			}

			@Override
			public int visit(IASTStatement statement) {
				IASTFileLocation location = statement.getFileLocation();
				if(statement instanceof IASTProblemStatement && location != null && isPartOfFile(statement)) {
					Matcher matcher = CONDITION_MACRO.matcher(fileContent);
					matcher.region(location.getNodeOffset(), fileContent.length());
					if(matcher.lookingAt()) {
						String name = matcher.group(1);
						if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
							definitions.add("#define " + name);
						}
					}
					//a macro called as a statement without a semicolon, which its definition ends, i.e., IOTRACE in IOTRACE(("UNLOCK %p\n", pPager)) of SQLite,
					//where CDT reports the missing semicolon at the parenthesis closing the call, so the macro is defined as its call ending the statement
					String statementMacro = statementMacroWithoutSemicolon(fileContent, location.getNodeOffset(), location.getNodeLength());
					if(statementMacro != null && !expanded.contains(statementMacro)) {
						definitions.add("#define " + statementMacro + "(...) " + statementMacro + "(__VA_ARGS__);");
					}
					//an attribute macro between the type and the name of a declaration, i.e., CV_DECL_ALIGNED in float CV_DECL_ALIGNED(16) buf[n];
					String declaratorMacro = declaratorMacro(fileContent, location.getNodeOffset(), location.getNodeLength());
					if(declaratorMacro != null && !expanded.contains(declaratorMacro)) {
						definitions.add("#define " + declaratorMacro + "(...)");
					}
					//a macro whose argument is a part of the statement, which the configuration with the macro keeps, i.e., TESTONLY in TESTONLY( rc = ) f(x);
					//or VVA_ONLY in VVA_ONLY( a = b; ), or TESTONLY( int rc2 );
					String partMacro = statementPartMacro(fileContent, location.getNodeOffset());
					if(partMacro != null && !expanded.contains(partMacro)) {
						definitions.add("#define " + partMacro + "(...) __VA_ARGS__");
					}
					//a macro between a type and a pointer in the line of the problem, i.e., FAR in struct inflate_state FAR *state; or in (unsigned char FAR *)buf
					int lineStart = fileContent.lastIndexOf('\n', location.getNodeOffset() - 1) + 1;
					int lineEnd = fileContent.indexOf('\n', location.getNodeOffset() + location.getNodeLength());
					Matcher pointer = POINTER_MACRO.matcher(fileContent);
					pointer.region(lineStart, lineEnd < 0 ? fileContent.length() : lineEnd);
					while(pointer.find()) {
						String name = pointer.group(1);
						if(isMacroName(name) && !expanded.contains(name) && !KEYWORDS.contains(name)) {
							definitions.add("#define " + name);
						}
					}
					//a macro at the start of a declaration in the line of the problem, i.e., z_const in z_const unsigned char FAR *in; of zlib inffast.c
					int codeStart = lineStart;
					while(codeStart < fileContent.length() && (fileContent.charAt(codeStart) == ' ' || fileContent.charAt(codeStart) == '\t')) {
						codeStart++;
					}
					Matcher declarationMacro = DECLARATION_MACRO.matcher(fileContent);
					declarationMacro.region(codeStart, lineEnd < 0 ? fileContent.length() : lineEnd);
					if(declarationMacro.lookingAt()) {
						String name = declarationMacro.group(1);
						if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
							definitions.add("#define " + name);
						}
					}
				}
				return PROCESS_CONTINUE;
			}

			@Override
			public int visit(IASTDeclaration declaration) {
				IASTFileLocation location = declaration.getFileLocation();
				//a declaration that CDT did not parse, or parsed without its end, i.e., DUCKDB_API virtual T without f(); in DUCKDB_API virtual T f();
				if(location != null && isPartOfFile(declaration) && (declaration instanceof IASTProblemDeclaration || !endsDeclaration(fileContent, location))) {
					Matcher matcher = DECLARATION_MACRO.matcher(fileContent);
					matcher.region(location.getNodeOffset(), fileContent.length());
					int end = location.getNodeOffset() + location.getNodeLength();
					Matcher trailing = TRAILING_MACRO.matcher(fileContent);
					trailing.region(end, fileContent.length());
					Matcher classHead = CLASS_HEAD_MACRO.matcher(fileContent);
					classHead.region(location.getNodeOffset(), fileContent.length());
					//a macro before or after the name of a class that CDT did not parse, i.e., FLATBUFFERS_FINAL_CLASS in class Builder FLATBUFFERS_FINAL_CLASS {
					//or DUCKDB_API in class DUCKDB_API Catalog {, which is the name written in capitals
					if(declaration instanceof IASTProblemDeclaration && classHead.lookingAt() && (isMacroName(classHead.group(1)) != isMacroName(classHead.group(2)))) {
						String name = isMacroName(classHead.group(1)) ? classHead.group(1) : classHead.group(2);
						if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
							definitions.add("#define " + name);
						}
					}
					else if(matcher.lookingAt()) {
						String name = matcher.group(1);
						if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
							definitions.add("#define " + name);
						}
					}
					//a macro after the name of a declaration that CDT did not parse, i.e., ABSL_GUARDED_BY(mu) in T x ABSL_GUARDED_BY(mu) = e;
					else if(declaration instanceof IASTProblemDeclaration && startsName(fileContent, location.getNodeOffset()) && end > 0 && Character.isJavaIdentifierPart(fileContent.charAt(end - 1))
							&& trailing.lookingAt()) {
						String name = trailing.group(1);
						if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
							definitions.add("#define " + name + "(...)");
						}
					}
					//an unknown macro before the type of a declaration, which CDT parsed as the type of the declaration of a variable named after the type,
					//followed by the name of the declaration, i.e., ABSL_ATTRIBUTE_WEAK in ABSL_ATTRIBUTE_WEAK absl::StatusOr<T> f() {...}
					else if(declaration instanceof IASTSimpleDeclaration simple && simple.getDeclSpecifier() instanceof IASTNamedTypeSpecifier named
							&& named.getName().getLastName() == named.getName() && named.getName().resolveBinding() instanceof IProblemBinding
							&& named.getFileLocation() != null && named.getFileLocation().getNodeOffset() == location.getNodeOffset()
							&& simple.getDeclarators().length == 1 && isVariableName(simple.getDeclarators()[0])
							&& NEXT_NAME.matcher(fileContent).region(end, fileContent.length()).lookingAt()) {
						String name = named.getName().toString();
						if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
							definitions.add("#define " + name);
						}
					}
					//a single name that CDT did not parse before a declaration it parsed, i.e., local in local uLong f(uLong x) {...} of zlib adler32.c,
					//which CDT splits into the problem local and the definition of f, unless the next name is the macro, i.e., ZEXPORT in uLong ZEXPORT f(uLong x) {...},
					//or the single name is the type of a declaration that CDT parsed, i.e., u64 in u64 __weak f(void) {...} with static u64 g(int x) {...} of Linux kernel/sched/clock.c,
					//where the next name is the macro
					Matcher nextWord = WORD.matcher(fileContent).region(end, fileContent.length());
					if(declaration instanceof IASTProblemDeclaration && LONE_NAME.matcher(fileContent).region(location.getNodeOffset(), end).matches()
							&& NEXT_NAME.matcher(fileContent).region(end, fileContent.length()).lookingAt() && nextWord.find() && !isMacroName(nextWord.group())) {
						String name = fileContent.substring(location.getNodeOffset(), end).strip();
						if(declaredTypes.contains(name)) {
							name = nextWord.group();
						}
						if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
							definitions.add("#define " + name);
						}
					}
					//the unknown macros between the return type and the name of a function that CDT did not parse, i.e., ZEXPORT in int ZEXPORT f(int x) {...}
					//or FAR and ZEXPORT in const z_crc_t FAR * ZEXPORT f(void) {...}, or between the type and the name of a variable, i.e., constant in extern void constant *x;
					if(declaration instanceof IASTProblemDeclaration) {
						for(String name : functionHeadMacros(fileContent, location.getNodeOffset(), types)) {
							if(!expanded.contains(name)) {
								definitions.add("#define " + name);
							}
						}
						for(String name : parameterMacros(fileContent, location.getNodeOffset(), types)) {
							if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
								definitions.add("#define " + name);
							}
						}
						//the unknown macros in the function defined by a known macro called at the start of the declaration,
						//i.e., WEBP_RESTRICT in #define YUV444_FUNC(FUNC_NAME, FUNC, XSTEP) extern void FUNC_NAME(const uint8_t* WEBP_RESTRICT y, ...
						String calledDefinition = calledDefinitions.get(location.getNodeOffset());
						if(calledDefinition != null) {
							List<String> names = new ArrayList<>(functionHeadMacros(calledDefinition, 0, types));
							names.addAll(parameterMacros(calledDefinition, 0, types));
							for(String name : names) {
								if(!expanded.contains(name) && !KEYWORDS.contains(name)) {
									definitions.add("#define " + name);
								}
							}
						}
						//a macro after the parameters of a function, where CDT ended the declaration before it, i.e., CV_OVERRIDE in void f() const CV_OVERRIDE {...}
						//also when CDT starts the problem in the last word of the declaration, i.e., at t of const in void operator()(const Range& range) const CV_OVERRIDE;
						int specifierStart = location.getNodeOffset();
						if(specifierStart > 0 && Character.isJavaIdentifierPart(fileContent.charAt(specifierStart - 1))) {
							while(specifierStart < fileContent.length() && Character.isJavaIdentifierPart(fileContent.charAt(specifierStart))) {
								specifierStart++;
							}
							while(specifierStart < fileContent.length() && Character.isWhitespace(fileContent.charAt(specifierStart))) {
								specifierStart++;
							}
						}
						Matcher specifier = TRAILING_SPECIFIER.matcher(fileContent).region(specifierStart, fileContent.length());
						if(specifier.lookingAt() && isMacroName(specifier.group(1)) && !expanded.contains(specifier.group(1)) && followsParameters(fileContent, specifierStart)) {
							definitions.add("#define " + specifier.group(1));
						}
						//the annotations between the parameters of a function and its body, which are names or macro calls in any case,
						//i.e., __context_unsafe() or __no_context_analysis in void f(struct rq *rq) __context_unsafe() {...} of the Linux kernel
						//where CDT ends the declaration of the function before them, without its body
						if(followsBodilessFunction(declaration, fileContent, specifierStart)) {
							for(String annotation : bodyAnnotationMacros(fileContent, specifierStart)) {
								String name = annotation.split("\\(")[0];
								if(!expanded.contains(name)) {
									definitions.add("#define " + annotation);
								}
							}
						}
						//a macro name on its own line that is the whole declaration, i.e., CV__DNN_INLINE_NS_BEGIN, which opens a namespace, or SQLITE_EXTENSION_INIT1,
						//which declares a variable, but not a type before a name in its line, i.e., LRESULT in LRESULT PASCAL f(
						String lone = fileContent.substring(location.getNodeOffset(), end).strip();
						int loneStart = fileContent.indexOf(lone, location.getNodeOffset());
						if(isMacroName(lone) && !expanded.contains(lone) && !types.contains(lone) && ownLine(fileContent, loneStart, loneStart + lone.length())) {
							definitions.add("#define " + lone);
						}
						//a macro before the pointer of a type of pointers to functions, which is a calling convention, i.e., CV_STDCALL in typedef IppStatus (CV_STDCALL *ippiSetFunc)(...);
						if(TYPE_ALIAS_START.matcher(fileContent).region(location.getNodeOffset(), end).lookingAt()) {
							Matcher callingConvention = CALLING_CONVENTION.matcher(fileContent).region(location.getNodeOffset(), end);
							while(callingConvention.find()) {
								String name = callingConvention.group(1);
								if(isMacroName(name) && !expanded.contains(name) && !types.contains(name)) {
									definitions.add("#define " + name);
								}
							}
						}
						//a macro defining the head of a function named by its argument, followed by the body of the function,
						//i.e., WEBP_DSP_INIT_FUNC(VP8DspInit) {...}, which is the function VP8DspInit
						Matcher functionMacro = FUNCTION_DEFINING_MACRO.matcher(fileContent).region(location.getNodeOffset(), fileContent.length());
						if(functionMacro.lookingAt() && isMacroName(functionMacro.group(1)) && !expanded.contains(functionMacro.group(1))) {
							definitions.add("#define " + functionMacro.group(1) + "(name) void name(void)");
						}
						//the calls of macros on their own lines, without semicolons, at the start of the declaration, i.e., WEBP_DSP_INIT_STUB(VP8DspInitMIPS32)
						//or the lines GENERATE_PREDICTOR_ADD(VP8LPredictor2_C, PredictorAdd2_C) before a function, which define code the model does not have,
						//but not a call followed by a body, i.e., SYSCALL_DEFINE1(unshare, unsigned long, unshare_flags) {...}, which defines a function
						Matcher declarationCall = DECLARATION_MACRO_CALL.matcher(fileContent).region(location.getNodeOffset(), end);
						//and the calls of macros before the rest of the declaration in their line, i.e., CV_WRAP_AS(forwardAndRetrieve) in CV_WRAP_AS(forwardAndRetrieve) void forward(
						while(declarationCall.lookingAt() && isMacroName(declarationCall.group(1)) && !expanded.contains(declarationCall.group(1))
								&& (declarationCall.end() == end || fileContent.charAt(declarationCall.end()) != '{'
								&& (fileContent.substring(declarationCall.end(2), declarationCall.end()).contains("\n") || Character.isJavaIdentifierStart(fileContent.charAt(declarationCall.end()))))) {
							definitions.add("#define " + declarationCall.group(1) + "(...)");
							declarationCall.region(declarationCall.end(), end);
						}
						//also with calls in the arguments, on several lines, i.e., FORMAT_PARSE(FORMAT_FLAG('x', formatAddressOnly) ..., PHLWINDOW) of Hyprland before a member function
						String nestedCall = nestedDeclarationMacroCall(fileContent, location.getNodeOffset(), end);
						if(nestedCall != null && !expanded.contains(nestedCall)) {
							definitions.add("#define " + nestedCall + "(...)");
						}
						//the macros between a type and a pointer in the head of the declaration, i.e., FAR in void f(struct inflate_state FAR *state) {
						int headEnd = end;
						for(int i = location.getNodeOffset(); i < end; i++) {
							if(fileContent.charAt(i) == '{' || fileContent.charAt(i) == ';') {
								headEnd = i;
								break;
							}
						}
						Matcher pointer = POINTER_MACRO.matcher(fileContent);
						pointer.region(location.getNodeOffset(), headEnd);
						while(pointer.find()) {
							String name = pointer.group(1);
							if(isMacroName(name) && !expanded.contains(name) && !KEYWORDS.contains(name)) {
								definitions.add("#define " + name);
							}
						}
						//the macros of the prototypes of the compilers without them, i.e., OF in int f OF((int x)); or typedef void (*g) OF((int x));
						Matcher prototype = PROTOTYPE_MACRO.matcher(fileContent);
						prototype.region(location.getNodeOffset(), end);
						while(prototype.find()) {
							String name = prototype.group(1);
							if(isMacroName(name) && !expanded.contains(name) && !KEYWORDS.contains(name)) {
								definitions.add("#define " + name + "(args) args");
							}
						}
					}
				}
				return PROCESS_CONTINUE;
			}
		});
		//the types of the variables of the file are not macros, i.e., HRESULT in HRESULT hr = S_OK;
		definitions.removeIf(definition -> types.contains(definition.substring("#define ".length()).split("\\(")[0]));
		return String.join("\n", definitions);
	}

	//the names of the types of the variables declared with an initializer in the file, which are not macros, i.e., HRESULT in HRESULT hr = S_OK;,
	//but not of the declarators in parentheses, which is how CDT reads a macro call with an initializer, i.e., DUCKDB_GUARDED_BY(lock) = e
	//in ExternalInputEventState state DUCKDB_GUARDED_BY(lock) = e;
	//the names of the types of the functions and variables that CDT parsed in the file, i.e., u64 of static u64 f(int x) {...},
	//but not of the constructors, which CDT reads as functions of the macro before them, i.e., CV_WRAP in CV_WRAP Dictionary(); of class Dictionary
	//in opencv aruco_dictionary.hpp
	private static Set<String> declaredTypes(IASTTranslationUnit translationUnit) {
		Set<String> types = new HashSet<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitDeclarations = true;
			}

			@Override
			public int visit(IASTDeclaration declaration) {
				IASTDeclSpecifier specifier = declaration instanceof IASTFunctionDefinition definition ? definition.getDeclSpecifier() :
					declaration instanceof IASTSimpleDeclaration simple && simple.getDeclarators().length > 0 ? simple.getDeclSpecifier() : null;
				IASTDeclarator declarator = declaration instanceof IASTFunctionDefinition definition ? definition.getDeclarator() :
					declaration instanceof IASTSimpleDeclaration simple && simple.getDeclarators().length > 0 ? simple.getDeclarators()[0] : null;
				if(specifier instanceof IASTNamedTypeSpecifier named && isPartOfFile(declaration) && !isConstructor(declarator, declaration)) {
					types.add(named.getName().getLastName().toString());
				}
				return PROCESS_CONTINUE;
			}
		});
		return types;
	}

	//a function declarator named as its class, inside the class (Dictionary() of class Dictionary) or qualified by it (Dictionary::Dictionary())
	private static boolean isConstructor(IASTDeclarator declarator, IASTDeclaration declaration) {
		if(!(declarator instanceof IASTFunctionDeclarator)) {
			return false;
		}
		IASTName name = declarator.getName();
		String functionName = name.getLastName().toString();
		if(name instanceof ICPPASTQualifiedName qualified) {
			ICPPASTNameSpecifier[] qualifier = qualified.getQualifier();
			return qualifier.length > 0 && functionName.equals(qualifier[qualifier.length - 1].toString());
		}
		return declaration.getParent() instanceof IASTCompositeTypeSpecifier composite && functionName.equals(composite.getName().getLastName().toString());
	}

	private static Set<String> initializedVariableTypes(IASTTranslationUnit translationUnit) {
		Set<String> types = new HashSet<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitDeclarations = true;
			}

			@Override
			public int visit(IASTDeclaration declaration) {
				if(declaration instanceof IASTSimpleDeclaration simple && simple.getDeclSpecifier() instanceof IASTNamedTypeSpecifier named && isPartOfFile(declaration)
						&& Arrays.stream(simple.getDeclarators()).anyMatch(declarator -> declarator.getInitializer() instanceof IASTEqualsInitializer && declarator.getNestedDeclarator() == null)) {
					types.add(named.getName().getLastName().toString());
				}
				return PROCESS_CONTINUE;
			}
		});
		return types;
	}

	//the head of a function up to the parenthesis after its name, with the words and the pointers before the name, i.e., const z_crc_t FAR * ZEXPORT f(
	//also with a qualified name, i.e., bool SCI_METHOD Document::SetStyleFor(
	private static final Pattern FUNCTION_HEAD = Pattern.compile("((?:[A-Za-z_][A-Za-z0-9_]*[\\s*]+)+)(?:[A-Za-z_][A-Za-z0-9_]*\\s*::\\s*)*~?[A-Za-z_][A-Za-z0-9_]*\\s*\\(");
	//a name before the body or the end of a declaration, i.e., CV_OVERRIDE in CV_OVERRIDE {
	private static final Pattern TRAILING_SPECIFIER = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*[{;]");
	//the start of a typedef or of an alias declaration
	private static final Pattern TYPE_ALIAS_START = Pattern.compile("\\s*(?:typedef|using)\\b");
	//a name before the pointer of a pointer to a function, i.e., CV_STDCALL in (CV_STDCALL *ippiSetFunc)( or in (CV_STDCALL *)(
	private static final Pattern CALLING_CONVENTION = Pattern.compile("\\(\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*\\*\\s*(?:[A-Za-z_][A-Za-z0-9_]*\\s*)?\\)\\s*\\(");
	//a call of a macro with a name followed by a body, i.e., WEBP_DSP_INIT_FUNC(VP8DspInit) {
	private static final Pattern FUNCTION_DEFINING_MACRO = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*\\(\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*\\)\\s*\\{");
	//a call of a macro without nested parentheses and without a semicolon, with the whitespace after it, i.e., WEBP_DSP_INIT_STUB(VP8DspInitMIPS32)
	private static final Pattern DECLARATION_MACRO_CALL = Pattern.compile("\\s*([A-Za-z_][A-Za-z0-9_]*)\\s*\\([^();{}]*(\\))\\s*");
	//the keywords that can follow the parameters of a function
	private static final Set<String> FUNCTION_QUALIFIERS = Set.of("const", "volatile", "noexcept", "override", "final");
	//the start of a call of a macro, i.e., TESTONLY(
	private static final Pattern MACRO_CALL_START = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*)\\s*\\(");
	//an assignment operator at the end, i.e., = in rc =, or |= in rc2 |=
	private static final Pattern ASSIGNMENT_END = Pattern.compile("(?<![=!<>])(?:[-+*/%&|^]|<<|>>)?=$");
	//the template arguments without nested template arguments, i.e., <Mat> in std::vector<std::vector<Mat> >
	private static final Pattern TEMPLATE_ARGUMENTS = Pattern.compile("<[^<>]*>");
	//the separator of the qualifiers of a name, i.e., :: in std::vector
	private static final Pattern QUALIFIER_SEPARATOR = Pattern.compile("\\s*::\\s*");
	//the comments
	private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/|//[^\\n]*", Pattern.DOTALL);
	//the head of a function whose parameters are the argument of a prototype macro, i.e., ZEXTERN int ZEXPORT f OF((int x));
	private static final Pattern PROTOTYPE_HEAD = Pattern.compile("((?:[A-Za-z_][A-Za-z0-9_]*[\\s*]+)+)[A-Za-z_][A-Za-z0-9_]*\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\(\\(");
	//the head of a variable up to the end of its name, i.e., extern void constant *x;
	private static final Pattern VARIABLE_HEAD = Pattern.compile("((?:[A-Za-z_][A-Za-z0-9_]*[\\s*]+)+)[A-Za-z_][A-Za-z0-9_]*\\s*[;=\\[,]");
	//a macro between a struct, a union, an enum or a type keyword and a pointer, i.e., FAR in struct inflate_state FAR * or in unsigned char FAR *
	private static final Pattern POINTER_MACRO = Pattern.compile("\\b(?:(?:struct|union|enum)\\s+[A-Za-z_][A-Za-z0-9_]*|void|char|short|int|long|float|double|signed|unsigned)\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\*");
	//a macro after the name of a function or of a pointer to a function, whose argument is the parenthesized parameters, i.e., OF in int f OF((int x)); or (*g) OF((int x))
	private static final Pattern PROTOTYPE_MACRO = Pattern.compile("(?<=[A-Za-z0-9_)])\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*\\(\\(");
	private static final Pattern WORD = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
	//the keywords that are types on their own
	private static final Set<String> TYPE_KEYWORDS = Set.of("void", "bool", "char", "char8_t", "char16_t", "char32_t", "wchar_t", "short", "int", "long", "signed", "unsigned",
			"float", "double", "auto", "_Bool");

	//the macro names between the return type and the name of a function, i.e., FAR and ZEXPORT in const z_crc_t FAR * ZEXPORT f(, where the return type is
	//the first word that is not a keyword, unless the keywords are the return type, i.e., ZEXPORT in unsigned long ZEXPORT f(, also when the parameters
	//are the argument of a prototype macro, i.e., ZEXPORT in int ZEXPORT f OF((int x));, and between the type and the name of a variable,
	//where any name after a type made of keywords is a macro, since a type of keywords cannot be followed by another type, i.e., constant in extern void constant *x;
	private static List<String> functionHeadMacros(String fileContent, int offset, Set<String> types) {
		Matcher head = PROTOTYPE_HEAD.matcher(fileContent);
		head.region(offset, fileContent.length());
		if(!head.lookingAt() || !isMacroName(head.group(2))) {
			head = FUNCTION_HEAD.matcher(fileContent);
			head.region(offset, fileContent.length());
			if(!head.lookingAt()) {
				head = VARIABLE_HEAD.matcher(fileContent);
				head.region(offset, fileContent.length());
				if(!head.lookingAt()) {
					return List.of();
				}
			}
		}
		return macrosBeforeName(head.group(1), types);
	}

	//the macro names in the words before the name of a declaration, i.e., FAR and ZEXPORT in const z_crc_t FAR * ZEXPORT, or nothing when a name is not a macro
	private static List<String> macrosBeforeName(String head, Set<String> types) {
		List<String> macros = new ArrayList<>();
		boolean type = false;
		boolean tag = false;
		boolean keywordType = false;
		//the name taken as the type, which is a macro when a name that is not a macro follows it, i.e., ZEXTERN in ZEXTERN gzFile ZEXPORT f OF((...));
		String typeName = null;
		Matcher word = WORD.matcher(head);
		while(word.find()) {
			String name = word.group();
			if(KEYWORDS.contains(name)) {
				//a type keyword after the name taken as the type, which is then a macro, i.e., SQLITE_NOINLINE in static SQLITE_NOINLINE int f( or CV_OUT in CV_OUT int &idx
				if(TYPE_KEYWORDS.contains(name) && typeName != null && !keywordType) {
					macros.add(typeName);
					typeName = null;
				}
				type |= TYPE_KEYWORDS.contains(name);
				keywordType |= TYPE_KEYWORDS.contains(name);
				//the name of a struct, enum or union is a type, i.e., struct node in struct node *f(
				tag = name.equals("struct") || name.equals("enum") || name.equals("union");
			}
			else if(!type || tag) {
				type = true;
				tag = false;
				typeName = name;
			}
			//a reserved name or a name that is not a type taken as the type before a type, which is then a macro, i.e., __inout in __inout POINT *pPoint
			//or COM_DECLSPEC_NOTHROW in COM_DECLSPEC_NOTHROW HRESULT STDMETHODCALLTYPE f(, where HRESULT is the type of the variables of the file
			else if(typeName != null && (typeName.startsWith("__") || types.contains(name) && !types.contains(typeName)) && !keywordType && macros.isEmpty()) {
				macros.add(typeName);
				typeName = name;
			}
			else if(isMacroName(name) || keywordType) {
				macros.add(name);
			}
			else if(typeName != null && isMacroName(typeName) && macros.isEmpty()) {
				macros.add(typeName);
				typeName = name;
			}
			else {
				return List.of();
			}
		}
		return macros;
	}

	//the macro names in the parameters of a function, i.e., CV_OUT in bool f(CV_OUT int &idx), WEBP_RESTRICT in int f(T* WEBP_RESTRICT const it)
	//or __inout in void f(__inout POINT *pPoint), and after its parameters, i.e., CV_OVERRIDE in void f() const CV_OVERRIDE {...}
	private static List<String> parameterMacros(String fileContent, int offset, Set<String> types) {
		int open = parametersStart(fileContent, offset);
		if(open < 0) {
			return List.of();
		}
		List<String> macros = new ArrayList<>();
		int depth = 0;
		int start = open + 1;
		for(int i = start; i < fileContent.length(); i++) {
			char c = fileContent.charAt(i);
			if(c == '(' || c == '[' || c == '{' || c == '<') {
				depth++;
			}
			else if((c == ']' || c == '}' || c == '>') && depth > 0 || c == ')' && depth > 0) {
				depth--;
			}
			else if(c == ',' || c == ')') {
				String parameter = COMMENT.matcher(fileContent.substring(start, i)).replaceAll(" ");
				int initializer = parameter.indexOf('=');
				if(initializer >= 0) {
					parameter = parameter.substring(0, initializer);
				}
				//the template arguments and the qualifiers of the types are parts of their names, i.e., std::vector<Mat> in CV_OUT std::vector<Mat> &outputs
				for(String previous = null; !parameter.equals(previous); ) {
					previous = parameter;
					parameter = TEMPLATE_ARGUMENTS.matcher(parameter).replaceAll("");
				}
				parameter = QUALIFIER_SEPARATOR.matcher(parameter).replaceAll("__");
				//the parameters of the simple types, without the name of the parameter, i.e., CV_OUT int & in CV_OUT int &idx
				if(parameter.chars().allMatch(ch -> Character.isJavaIdentifierPart(ch) || Character.isWhitespace(ch) || ch == '*' || ch == '&')) {
					Matcher word = WORD.matcher(parameter);
					int words = 0;
					int lastWord = 0;
					while(word.find()) {
						words++;
						lastWord = word.start();
					}
					String parameterTypes = words > 1 && parameter.substring(lastWord).strip().chars().allMatch(Character::isJavaIdentifierPart) ? parameter.substring(0, lastWord) : parameter;
					macros.addAll(macrosBeforeName(parameterTypes, types));
				}
				start = i + 1;
				if(c == ')') {
					//the macro names between the parameters and the body or the end of the declaration, i.e., CV_OVERRIDE in const CV_OVERRIDE {
					int end = i + 1;
					while(end < fileContent.length() && (Character.isJavaIdentifierPart(fileContent.charAt(end)) || Character.isWhitespace(fileContent.charAt(end)))) {
						end++;
					}
					if(end < fileContent.length() && (fileContent.charAt(end) == '{' || fileContent.charAt(end) == ';')) {
						List<String> trailing = new ArrayList<>();
						Matcher word = WORD.matcher(fileContent).region(i + 1, end);
						while(word.find()) {
							if(isMacroName(word.group())) {
								trailing.add(word.group());
							}
							else if(!FUNCTION_QUALIFIERS.contains(word.group())) {
								trailing.clear();
								break;
							}
						}
						macros.addAll(trailing);
					}
					break;
				}
			}
		}
		return macros;
	}

	//the offset of the parenthesis starting the parameters of the function whose declaration starts at the offset, i.e., the parenthesis after f in
	//inline it<const T*> f(const T& x), or -1 when the declaration ends before a parenthesis after a name, i.e., in int x = f(y); or in void (*f)(int x);
	//where the parameters of operator() follow its name, i.e., void operator()(const Range& range)
	private static int parametersStart(String fileContent, int offset) {
		int angles = 0;
		for(int i = offset; i < fileContent.length(); i++) {
			char c = fileContent.charAt(i);
			if(c == '<') {
				angles++;
			}
			else if(c == '>' && angles > 0) {
				angles--;
			}
			else if(c == ';' || c == '{' || c == '=' || c == ')') {
				return -1;
			}
			else if(c == '(' && angles == 0) {
				int nameEnd = i;
				while(nameEnd > offset && Character.isWhitespace(fileContent.charAt(nameEnd - 1))) {
					nameEnd--;
				}
				int nameStart = nameEnd;
				while(nameStart > offset && Character.isJavaIdentifierPart(fileContent.charAt(nameStart - 1))) {
					nameStart--;
				}
				if(nameStart == nameEnd) {
					return -1;
				}
				int next = i + 1;
				while(next < fileContent.length() && Character.isWhitespace(fileContent.charAt(next))) {
					next++;
				}
				if(fileContent.substring(nameStart, nameEnd).equals("operator") && next < fileContent.length() && fileContent.charAt(next) == ')') {
					i = next;
					continue;
				}
				return i;
			}
		}
		return -1;
	}

	private static final Pattern ELSE_START = Pattern.compile("\\s*else\\b");

	//the name of the macro whose call at the start of a statement ends with the parenthesis at the offset, without a semicolon after it,
	//i.e., IOTRACE in IOTRACE(("LOCK %p\n", pPager)) followed by the next statement, unless a call of the file with a semicolon is followed by else,
	//which the empty statement after the definition's semicolon would separate from its if statement
	private static String statementMacroWithoutSemicolon(String fileContent, int offset, int length) {
		if(length != 1 || fileContent.charAt(offset) != ')' || nextNonWhitespace(fileContent, offset + 1) == ';') {
			return null;
		}
		int nameStart = macroCallStart(fileContent, offset);
		if(nameStart < 0 || !atStatementStart(fileContent, nameStart)) {
			return null;
		}
		String name = fileContent.substring(nameStart, fileContent.indexOf('(', nameStart)).strip();
		Matcher call = Pattern.compile("\\b" + name + "\\s*\\(").matcher(fileContent);
		while(call.find()) {
			int close = closingParenthesis(fileContent, call.end() - 1);
			if(close >= 0 && nextNonWhitespace(fileContent, close + 1) == ';') {
				int semicolon = fileContent.indexOf(';', close);
				if(ELSE_START.matcher(fileContent).region(semicolon + 1, fileContent.length()).lookingAt()) {
					return null;
				}
			}
		}
		return name;
	}

	//the start of the name of the macro whose call ends with the parenthesis at the offset, or -1 when the name is not a macro name
	private static int macroCallStart(String fileContent, int offset) {
		int depth = 0;
		int open = -1;
		for(int i = offset; i >= 0; i--) {
			char c = fileContent.charAt(i);
			if(c == ')') {
				depth++;
			}
			else if(c == '(' && --depth == 0) {
				open = i;
				break;
			}
		}
		int nameEnd = open;
		while(nameEnd > 0 && Character.isWhitespace(fileContent.charAt(nameEnd - 1))) {
			nameEnd--;
		}
		int nameStart = nameEnd;
		while(nameStart > 0 && Character.isJavaIdentifierPart(fileContent.charAt(nameStart - 1))) {
			nameStart--;
		}
		return open >= 0 && nameStart < nameEnd && isMacroName(fileContent.substring(nameStart, nameEnd)) ? nameStart : -1;
	}

	//the name of the macro whose call between the type and the name of a declaration statement ends with the parenthesis at the offset,
	//i.e., CV_DECL_ALIGNED in float CV_DECL_ALIGNED(16) buf[3*BLOCK_SIZE];, where CDT reports the missing semicolon at the parenthesis
	private static String declaratorMacro(String fileContent, int offset, int length) {
		if(length != 1 || fileContent.charAt(offset) != ')' || !Character.isJavaIdentifierStart(nextNonWhitespace(fileContent, offset + 1))) {
			return null;
		}
		int nameStart = macroCallStart(fileContent, offset);
		if(nameStart < 0 || atStatementStart(fileContent, nameStart)) {
			return null;
		}
		int typeEnd = nameStart;
		while(typeEnd > 0 && (fileContent.charAt(typeEnd - 1) == ' ' || fileContent.charAt(typeEnd - 1) == '\t')) {
			typeEnd--;
		}
		int typeStart = typeEnd;
		while(typeStart > 0 && Character.isJavaIdentifierPart(fileContent.charAt(typeStart - 1))) {
			typeStart--;
		}
		//the type, a single name at the start of the statement, i.e., float, or the last name of a qualified type, i.e., uint32_t
		String type = fileContent.substring(typeStart, typeEnd);
		if(typeStart == typeEnd || typeEnd == nameStart || KEYWORDS.contains(type) && !TYPE_KEYWORDS.contains(type)
				|| !atStatementStart(fileContent, typeStart) && fileContent.charAt(typeStart - 1) != ':') {
			return null;
		}
		return fileContent.substring(nameStart, fileContent.indexOf('(', nameStart)).strip();
	}

	//whether the offset starts a statement, after a semicolon or a brace, or at the start of a line
	private static boolean atStatementStart(String fileContent, int offset) {
		int i = offset - 1;
		while(i >= 0 && (fileContent.charAt(i) == ' ' || fileContent.charAt(i) == '\t')) {
			i--;
		}
		return i < 0 || fileContent.charAt(i) == '\n' || fileContent.charAt(i) == ';' || fileContent.charAt(i) == '{' || fileContent.charAt(i) == '}';
	}

	//the offset of the parenthesis closing the one at the offset, or -1
	private static int closingParenthesis(String fileContent, int open) {
		int depth = 0;
		for(int i = open; i < fileContent.length(); i++) {
			char c = fileContent.charAt(i);
			if(c == '(') {
				depth++;
			}
			else if(c == ')' && --depth == 0) {
				return i;
			}
		}
		return -1;
	}

	//the name of the macro called at the start of the declaration, with calls in its arguments, whose call ends its line without a semicolon or a body after it
	private static String nestedDeclarationMacroCall(String fileContent, int offset, int end) {
		Matcher call = MACRO_CALL_START.matcher(fileContent).region(offset, end);
		if(!call.lookingAt() || !isMacroName(call.group(1))) {
			return null;
		}
		int depth = 0;
		for(int i = call.end() - 1; i < end; i++) {
			char c = fileContent.charAt(i);
			if(c == ';' || c == '{' || c == '}') {
				return null;
			}
			if(c == '(') {
				depth++;
			}
			else if(c == ')' && --depth == 0) {
				return ownLine(fileContent, offset, i + 1) && nextNonWhitespace(fileContent, i + 1) != '{' ? call.group(1) : null;
			}
		}
		return null;
	}

	//the name of the macro called at the offset whose argument is not an expression but a part of a statement, i.e., TESTONLY in TESTONLY( rc = ) f(x);,
	//where code follows the call, in VVA_ONLY( a = b; ), whose argument has statements, or in TESTONLY( int rc2 );, whose argument is a declaration,
	//but not a block, i.e., ASSERT_NO_THROW({ f(); }), nor several arguments without statements, i.e., ASSIGN_OR_RETURN(auto x, f(y)), or nothing
	private static String statementPartMacro(String fileContent, int offset) {
		Matcher call = MACRO_CALL_START.matcher(fileContent).region(offset, fileContent.length());
		if(!call.lookingAt() || !isMacroName(call.group(1))) {
			return null;
		}
		int depth = 0;
		int close = -1;
		for(int i = call.end() - 1; i < fileContent.length(); i++) {
			char c = fileContent.charAt(i);
			if(c == '(') {
				depth++;
			}
			else if(c == ')' && --depth == 0) {
				close = i;
				break;
			}
		}
		if(close < 0) {
			return null;
		}
		String argument = COMMENT.matcher(fileContent.substring(call.end(), close)).replaceAll(" ").strip();
		int next = close + 1;
		while(next < fileContent.length() && Character.isWhitespace(fileContent.charAt(next))) {
			next++;
		}
		Matcher firstWord = WORD.matcher(argument);
		boolean declaration = firstWord.lookingAt() && (TYPE_KEYWORDS.contains(firstWord.group()) || firstWord.group().equals("const") || firstWord.group().equals("static"));
		boolean statements = hasTopLevel(argument, ';');
		boolean partOfStatement = next < fileContent.length() && Character.isJavaIdentifierStart(fileContent.charAt(next)) || statements
				|| ASSIGNMENT_END.matcher(argument).find() || declaration;
		return !argument.startsWith("{") && partOfStatement && (statements || !hasTopLevel(argument, ',')) ? call.group(1) : null;
	}

	//whether the text has the character outside parentheses, brackets and braces, i.e., the comma separating the arguments of a macro
	//in auto x, f(a, b) of the status macro ASSIGN_OR_RETURN(auto x, f(a, b)), but not the semicolons of a lambda in an argument
	private static boolean hasTopLevel(String text, char character) {
		int depth = 0;
		for(int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if(c == '(' || c == '[' || c == '{') {
				depth++;
			}
			else if(c == ')' || c == ']' || c == '}') {
				depth--;
			}
			else if(c == character && depth == 0) {
				return true;
			}
		}
		return false;
	}

	//whether the text between the offsets is the only code of its lines, without the comments after it, i.e., CV__DNN_INLINE_NS_END // namespace
	private static boolean ownLine(String fileContent, int start, int end) {
		int lineStart = fileContent.lastIndexOf('\n', start - 1) + 1;
		int lineEnd = fileContent.indexOf('\n', end);
		String after = fileContent.substring(end, lineEnd < 0 ? fileContent.length() : lineEnd).strip();
		return fileContent.substring(lineStart, start).isBlank() && (after.isEmpty() || after.startsWith("//") || after.startsWith("/*"));
	}

	//whether the offset follows the parameters of a function and the keywords after them, i.e., CV_OVERRIDE after void f() const
	//the definitions of the names and macro calls from the offset to the brace opening a body, i.e., __context_unsafe(...) and __acquires(x)
	//in void f(struct rq *rq) __context_unsafe(...) __acquires(&rq->lock) {...}, which are empty, or none when anything else comes before the brace
	private static List<String> bodyAnnotationMacros(String fileContent, int offset) {
		List<String> annotations = new ArrayList<>();
		int i = skipWhitespaceAndComments(fileContent, offset);
		while(i < fileContent.length() && Character.isJavaIdentifierStart(fileContent.charAt(i))) {
			int nameEnd = i;
			while(nameEnd < fileContent.length() && Character.isJavaIdentifierPart(fileContent.charAt(nameEnd))) {
				nameEnd++;
			}
			String name = fileContent.substring(i, nameEnd);
			//a keyword starts a declaration, i.e., void in CV_IMPL void f(int x) {, which is not an annotation
			if(KEYWORDS.contains(name)) {
				return List.of();
			}
			i = skipWhitespaceAndComments(fileContent, nameEnd);
			if(i < fileContent.length() && fileContent.charAt(i) == '(') {
				int depth = 0;
				int j = i;
				for(; j < fileContent.length(); j++) {
					char c = fileContent.charAt(j);
					if(c == '(') {
						depth++;
					}
					else if(c == ')' && --depth == 0) {
						break;
					}
					else if(c == '{' || c == '}' || c == ';') {
						return List.of();
					}
				}
				if(j == fileContent.length()) {
					return List.of();
				}
				annotations.add(name + "(...)");
				i = skipWhitespaceAndComments(fileContent, j + 1);
			}
			else {
				annotations.add(name);
			}
		}
		return i < fileContent.length() && fileContent.charAt(i) == '{' ? annotations : List.of();
	}

	//whether the declaration before the problem is the declaration of a function that CDT ended without its body and without a semicolon,
	//followed only by the closing parenthesis of its parameters, i.e., void f(struct rq *rq) before __context_unsafe() {...}
	private static boolean followsBodilessFunction(IASTDeclaration problem, String fileContent, int start) {
		IASTNode parent = problem.getParent();
		if(parent == null) {
			return false;
		}
		IASTDeclaration previous = null;
		for(IASTNode child : parent.getChildren()) {
			if(child == problem) {
				break;
			}
			if(child instanceof IASTDeclaration sibling && sibling.getFileLocation() != null && isPartOfFile(sibling)) {
				IASTFileLocation location = sibling.getFileLocation();
				boolean parenthesis = sibling instanceof IASTProblemDeclaration && fileContent.substring(location.getNodeOffset(), Math.min(fileContent.length(), location.getNodeOffset() + location.getNodeLength())).strip().equals(")");
				if(!parenthesis) {
					previous = sibling;
				}
			}
		}
		if(!(previous instanceof IASTSimpleDeclaration simple) || simple.getDeclarators().length != 1 || !(simple.getDeclarators()[0] instanceof IASTFunctionDeclarator)
				|| endsDeclaration(fileContent, previous.getFileLocation())) {
			return false;
		}
		int i = previous.getFileLocation().getNodeOffset() + previous.getFileLocation().getNodeLength();
		while(i < start) {
			i = skipWhitespaceAndComments(fileContent, i);
			if(i < start && fileContent.charAt(i) == ')') {
				i++;
			}
			else {
				break;
			}
		}
		return i >= start;
	}

	private static int skipWhitespaceAndComments(String fileContent, int offset) {
		int i = offset;
		while(i < fileContent.length()) {
			if(Character.isWhitespace(fileContent.charAt(i))) {
				i++;
			}
			else if(fileContent.startsWith("/*", i)) {
				int end = fileContent.indexOf("*/", i + 2);
				i = end < 0 ? fileContent.length() : end + 2;
			}
			else if(fileContent.startsWith("//", i)) {
				int end = fileContent.indexOf('\n', i);
				i = end < 0 ? fileContent.length() : end + 1;
			}
			else {
				break;
			}
		}
		return i;
	}

	private static boolean followsParameters(String fileContent, int offset) {
		int i = offset - 1;
		while(i >= 0) {
			while(i >= 0 && Character.isWhitespace(fileContent.charAt(i))) {
				i--;
			}
			if(i < 0 || fileContent.charAt(i) == ')') {
				return i >= 0;
			}
			int end = i + 1;
			while(i >= 0 && Character.isJavaIdentifierPart(fileContent.charAt(i))) {
				i--;
			}
			if(!FUNCTION_QUALIFIERS.contains(fileContent.substring(i + 1, end))) {
				return false;
			}
		}
		return false;
	}

	//whether a name starts at the offset, and not in the middle of a name, i.e., the problem of CDT at e of T in DUCKDB_API virtual T f();
	private static boolean startsName(String fileContent, int offset) {
		return offset < fileContent.length() && Character.isJavaIdentifierStart(fileContent.charAt(offset))
				&& (offset == 0 || !Character.isJavaIdentifierPart(fileContent.charAt(offset - 1)));
	}

	//a declarator that is only a name, i.e., absl::StatusOr<T> in ABSL_ATTRIBUTE_WEAK absl::StatusOr<T>
	private static boolean isVariableName(IASTDeclarator declarator) {
		return !(declarator instanceof IASTFunctionDeclarator) && !(declarator instanceof IASTArrayDeclarator) && !(declarator instanceof IASTFieldDeclarator)
				&& declarator.getPointerOperators().length == 0 && declarator.getInitializer() == null
				&& declarator.getNestedDeclarator() == null;
	}

	private static boolean endsDeclaration(String fileContent, IASTFileLocation location) {
		int end = location.getNodeOffset() + location.getNodeLength();
		if(end <= 0 || end > fileContent.length()) {
			return true;
		}
		char last = fileContent.charAt(end - 1);
		return last == ';' || last == '}';
	}

	//the start of an assembler block of MSVC, i.e., __asm { mov eax, 1 }
	private static final Pattern ASSEMBLER_BLOCK = Pattern.compile("\\b_{1,2}asm\\s*\\{");

	//the code with _asm or __asm followed by {, found much faster than the pattern, and not at the includes of the Linux kernel, i.e., #include <asm/io.h>
	private static boolean containsAssemblerBlock(String code) {
		for(int i = code.indexOf("_asm"); i >= 0; i = code.indexOf("_asm", i + 1)) {
			int k = i + "_asm".length();
			while(k < code.length() && isPatternWhitespace(code.charAt(k))) {
				k++;
			}
			if(k < code.length() && code.charAt(k) == '{') {
				return true;
			}
		}
		return false;
	}

	//the whitespace of \s in a pattern
	private static boolean isPatternWhitespace(char c) {
		return c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\f' || c == '\r';
	}

	//the code with the keyword and the instructions of the assembler blocks of MSVC as spaces, i.e., __asm { mov eax, 1 cpuid } as {    } with its lines and comments,
	//which CDT parses as an empty block, so that the block does not end the function before the code after it, and the offsets of the code do not change
	public static String withoutAssemblerBlocks(String code) {
		if(!containsAssemblerBlock(code)) {
			return code;
		}
		Matcher matcher = ASSEMBLER_BLOCK.matcher(code);
		StringBuilder masked = null;
		int from = 0;
		while(matcher.find(from)) {
			int open = matcher.end() - 1;
			int close = -1;
			int k = open + 1;
			while(k < code.length()) {
				char c = code.charAt(k);
				if(c == '/' && k + 1 < code.length() && code.charAt(k + 1) == '/') {
					int lineEnd = code.indexOf('\n', k);
					k = lineEnd < 0 ? code.length() : lineEnd;
				}
				else if(c == '/' && k + 1 < code.length() && code.charAt(k + 1) == '*') {
					int commentEnd = code.indexOf("*/", k + 2);
					k = commentEnd < 0 ? code.length() : commentEnd + 2;
				}
				else if(c == '{') {
					break;
				}
				else if(c == '}') {
					close = k;
					break;
				}
				else {
					k++;
				}
			}
			if(close < 0) {
				from = matcher.end();
				continue;
			}
			if(masked == null) {
				masked = new StringBuilder(code);
			}
			for(int i = matcher.start(); i < open; i++) {
				if(!Character.isWhitespace(code.charAt(i))) {
					masked.setCharAt(i, ' ');
				}
			}
			k = open + 1;
			while(k < close) {
				char c = code.charAt(k);
				if(c == '/' && code.charAt(k + 1) == '/') {
					int lineEnd = code.indexOf('\n', k);
					k = lineEnd < 0 || lineEnd > close ? close : lineEnd;
				}
				else if(c == '/' && code.charAt(k + 1) == '*') {
					k = code.indexOf("*/", k + 2) + 2;
				}
				else {
					if(c != '\n' && c != '\r') {
						masked.setCharAt(k, ' ');
					}
					k++;
				}
			}
			from = close + 1;
		}
		return masked == null ? code : masked.toString();
	}

	//a lambda without parameters and with a return type of C++23, i.e., [this] -> PHLWINDOW { ... } of Hyprland, which CDT does not parse
	private static final Pattern LAMBDA_WITHOUT_PARAMETERS = Pattern.compile("([=(,{]\\s*\\[[^\\[\\]\\n;]*\\]) -> (?=[A-Za-z_:][A-Za-z0-9_:<>, *&]*\\s*\\{)");

	static IASTTranslationUnit parse(String filePath, String fileContent, boolean astDiff, String templates) throws CoreException {
		return parse(filePath, fileContent, astDiff, templates, STUBS);
	}

	//the file parsed with the stubs it needs among the candidate stubs
	static IASTTranslationUnit parse(String filePath, String fileContent, boolean astDiff, String templates, List<Stub> candidateStubs) throws CoreException {
		//is parsed with empty parentheses in place of the spaces around its arrow, [this]()->PHLWINDOW, so that the offsets of the code do not change
		String parsedContent = fileContent.contains("] -> ") ? LAMBDA_WITHOUT_PARAMETERS.matcher(fileContent).replaceAll("$1()->") : fileContent;
		parsedContent = withoutAssemblerBlocks(parsedContent);
		FileContent content = FileContent.create(filePath, parsedContent.toCharArray());
		Map<String, String> predefinedMacros = new HashMap<>();
		String[] includeFiles = templates.isEmpty() ? new String[] {STUBS_FILE} : new String[] {STUBS_FILE, TEMPLATES_FILE};
		//the headers of the analyzed files are not available, so the include paths are empty and only the stubs and the declarations found in the file are included
		ScannerInfo scanInfo = new ExtendedScannerInfo(predefinedMacros, new String[0], new String[0], includeFiles);
		//IncludeFileContentProvider includeProvider = IncludeFileContentProvider.getSavedFilesProvider();
		IncludeFileContentProvider includeProvider = new InternalFileContentProvider() {
			@Override
			public InternalFileContent getContentForInclusion(String path, IMacroDictionary macroDictionary) {
				if (path.equals(TEMPLATES_FILE)) {
					return (InternalFileContent) FileContent.create(TEMPLATES_FILE, templates.toCharArray());
				}
				if (path.equals(STUBS_FILE)) {
					return (InternalFileContent) FileContent.create(STUBS_FILE, stubs(neededStubs(fileContent, candidateStubs)).toCharArray());
				}
				//the headers next to a file parsed from its location on the disk, i.e., #include "a.h" of /project/b.cpp, while the files of commits are not on the disk
				if (Paths.get(filePath).isAbsolute() && Files.isRegularFile(Paths.get(path))) {
					return (InternalFileContent) FileContent.createForExternalFileLocation(path);
				}
				return null;
			}

			@Override
			public InternalFileContent getContentForInclusion(IIndexFileLocation location, String astPath) {
				return null;
			}
		};
		int options = GPPLanguage.OPTION_IS_SOURCE_UNIT | GPPLanguage.OPTION_PARSE_INACTIVE_CODE;
		if(!astDiff) {
			options |= GPPLanguage.OPTION_NO_IMAGE_LOCATIONS;
		}
		IASTTranslationUnit translationUnit = CppLanguage.getDefault().getASTTranslationUnit(
				content,
				scanInfo,
				includeProvider,
				EmptyCIndex.INSTANCE,
				options,
				new DefaultLogService()
				);
		if(templates.contains(KEYWORD_NAME_SUFFIX)) {
			restoreKeywordNames(translationUnit);
		}
		return translationUnit;
	}

	//the keywords of C++ that are not keywords of C, and can be the names of the variables, the parameters, the fields, the functions and the types of C code
	private static final Set<String> CPP_ONLY_KEYWORDS = Set.of("bool", "catch", "class", "delete", "explicit", "false", "friend", "mutable", "namespace", "new",
			"operator", "private", "protected", "public", "template", "this", "throw", "true", "try", "typename", "using", "virtual");
	private static final Set<String> ACCESS_KEYWORDS = Set.of("public", "private", "protected");
	//the suffix of the names that the keywords used as names are defined as, i.e., #define new new__rm_keyword_name
	private static final String KEYWORD_NAME_SUFFIX = "__rm_keyword_name";
	private static final Field CPP_NAME_CHARS = nameField();

	private static Field nameField() {
		try {
			Field field = CPPASTName.class.getDeclaredField("name");
			field.setAccessible(true);
			return field;
		}
		catch(ReflectiveOperationException | RuntimeException e) {
			return null;
		}
	}

	//the definitions of the keywords of C++ that the file uses only as names, i.e., new in attribute *new, which are all in problems of CDT,
	//while a keyword used as a keyword outside the problems, i.e., new in p = new A();, is kept
	public static String keywordNames(IASTTranslationUnit translationUnit, String fileContent, Set<String> keywords) {
		Set<String> inProblems = new TreeSet<>();
		keywordOccurrences(translationUnit, fileContent, inProblems, new HashSet<>());
		inProblems.removeAll(keywords);
		StringBuilder definitions = new StringBuilder();
		for(String keyword : inProblems) {
			if(definitions.length() > 0) {
				definitions.append("\n");
			}
			//an access keyword before the declarations is a macro of C code defined as empty, i.e., public in public int f() {...} with #define public in a header
			if(ACCESS_KEYWORDS.contains(keyword) && Pattern.compile("(?m)^[ \\t]*" + keyword + "\\s+[A-Za-z_]").matcher(fileContent).find()) {
				definitions.append("#define ").append(keyword);
			}
			else {
				definitions.append("#define ").append(keyword).append(" ").append(keyword).append(KEYWORD_NAME_SUFFIX);
			}
		}
		return definitions.toString();
	}

	//the keywords that can precede a string literal, i.e., return "x"; or extern "C"
	private static final Set<String> KEYWORDS_BEFORE_STRINGS = Set.of("return", "case", "extern", "operator", "else", "do", "goto", "throw", "co_return", "co_yield", "sizeof");
	//the prefixes of the string literals, i.e., L"x" or u8R"(x)"
	private static final Pattern STRING_PREFIX = Pattern.compile("(L|u8|u|U)?R?");

	//the definitions as empty strings of the names that the file concatenates with string literals and that are not macros CDT knows,
	//i.e., #define PARSE_A "" for PARSE_A " and " PARSE_B, which are string macros defined in headers CDT does not have
	private static String stringMacros(IASTTranslationUnit translationUnit, String fileContent) {
		Set<String> known = new HashSet<>();
		for(IASTPreprocessorMacroDefinition definition : translationUnit.getMacroDefinitions()) {
			known.add(definition.getName().toString());
		}
		for(IASTPreprocessorMacroDefinition definition : translationUnit.getBuiltinMacroDefinitions()) {
			known.add(definition.getName().toString());
		}
		Set<String> names = new TreeSet<>();
		int length = fileContent.length();
		int k = 0;
		boolean lineStart = true;
		//the identifier before the current token and whether the token before the current one is a string literal
		String previousName = null;
		boolean previousString = false;
		while(k < length) {
			char c = fileContent.charAt(k);
			if(c == '\n') {
				lineStart = true;
				k++;
			}
			else if(Character.isWhitespace(c)) {
				k++;
			}
			else if(c == '#' && lineStart) {
				//the directives, with their continuation lines
				while(k < length && fileContent.charAt(k) != '\n') {
					k += fileContent.charAt(k) == '\\' ? 2 : 1;
				}
				previousName = null;
				previousString = false;
			}
			else if(c == '/' && k + 1 < length && fileContent.charAt(k + 1) == '/') {
				int end = fileContent.indexOf('\n', k);
				k = end < 0 ? length : end;
			}
			else if(c == '/' && k + 1 < length && fileContent.charAt(k + 1) == '*') {
				int end = fileContent.indexOf("*/", k + 2);
				k = end < 0 ? length : end + 2;
				lineStart = false;
			}
			else if(c == '"' || c == '\'') {
				if(c == '"' && previousName != null) {
					names.add(previousName);
				}
				for(k++; k < length && fileContent.charAt(k) != c && fileContent.charAt(k) != '\n'; k++) {
					if(fileContent.charAt(k) == '\\') {
						k++;
					}
				}
				k++;
				lineStart = false;
				previousName = null;
				previousString = c == '"';
			}
			else if(Character.isJavaIdentifierStart(c)) {
				int start = k;
				while(k < length && Character.isJavaIdentifierPart(fileContent.charAt(k))) {
					k++;
				}
				String word = fileContent.substring(start, k);
				boolean candidate = !KEYWORDS_BEFORE_STRINGS.contains(word) && !STRING_PREFIX.matcher(word).matches() && !known.contains(word);
				if(previousString && candidate) {
					names.add(word);
				}
				previousName = candidate ? word : null;
				previousString = false;
				lineStart = false;
			}
			else {
				k++;
				lineStart = false;
				previousName = null;
				previousString = false;
			}
		}
		StringBuilder definitions = new StringBuilder();
		for(String name : names) {
			if(definitions.length() > 0) {
				definitions.append("\n");
			}
			definitions.append("#define ").append(name).append(" \"\"");
		}
		return definitions.toString();
	}

	//the files of C code or of headers, which can be C code, while the other files are C++ code, i.e., a.cpp or a.hpp
	public static boolean keywordNames(String filePath) {
		return filePath.endsWith(".c") || filePath.endsWith(".h");
	}

	//the keywords of C++ that the parsed code of the file uses as keywords, i.e., new in p = new A();, which are not names in the code of the file
	public static Set<String> keywords(IASTTranslationUnit translationUnit, String fileContent) {
		Set<String> outsideProblems = new HashSet<>();
		keywordOccurrences(translationUnit, fileContent, new HashSet<>(), outsideProblems);
		//the keywords defined as names for the file, i.e., new in attribute *new, which are names in the parsed code
		for(IASTPreprocessorMacroDefinition definition : translationUnit.getMacroDefinitions()) {
			if(definition.getExpansion().endsWith(KEYWORD_NAME_SUFFIX)) {
				outsideProblems.remove(definition.getName().toString());
			}
		}
		return outsideProblems;
	}

	private static void keywordOccurrences(IASTTranslationUnit translationUnit, String fileContent, Set<String> inProblems, Set<String> outsideProblems) {
		List<int[]> problems = new ArrayList<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitProblems = true;
			}

			@Override
			public int visit(IASTProblem problem) {
				IASTFileLocation location = problem.getFileLocation();
				if(location != null && isPartOfFile(problem)) {
					problems.add(new int[] {location.getNodeOffset(), location.getNodeOffset() + location.getNodeLength()});
				}
				return PROCESS_CONTINUE;
			}
		});
		IASTNodeSelector selector = translationUnit.getNodeSelector(null);
		int length = fileContent.length();
		int k = 0;
		boolean lineStart = true;
		while(k < length) {
			char c = fileContent.charAt(k);
			if(c == '\n') {
				lineStart = true;
				k++;
			}
			else if(Character.isWhitespace(c)) {
				k++;
			}
			else if(c == '#' && lineStart) {
				//the directives, with their continuation lines
				while(k < length && fileContent.charAt(k) != '\n') {
					k += fileContent.charAt(k) == '\\' ? 2 : 1;
				}
			}
			else if(c == '/' && k + 1 < length && fileContent.charAt(k + 1) == '/') {
				int end = fileContent.indexOf('\n', k);
				k = end < 0 ? length : end;
			}
			else if(c == '/' && k + 1 < length && fileContent.charAt(k + 1) == '*') {
				int end = fileContent.indexOf("*/", k + 2);
				k = end < 0 ? length : end + 2;
				lineStart = false;
			}
			else if(c == '"' || c == '\'') {
				for(k++; k < length && fileContent.charAt(k) != c && fileContent.charAt(k) != '\n'; k++) {
					if(fileContent.charAt(k) == '\\') {
						k++;
					}
				}
				k++;
				lineStart = false;
			}
			else if(Character.isJavaIdentifierStart(c)) {
				int start = k;
				while(k < length && Character.isJavaIdentifierPart(fileContent.charAt(k))) {
					k++;
				}
				String word = fileContent.substring(start, k);
				if(CPP_ONLY_KEYWORDS.contains(word)) {
					if(inProblem(problems, start)) {
						inProblems.add(word);
					}
					//a keyword in the parsed code, while the code of the branches that are not taken is not parsed, and is only contained in the blocks, the classes,
					//the namespaces and the file, i.e., new in new->x = 0; in #ifdef NAS ... #endif of a function body
					else if(parsedKeyword(selector.findEnclosingNode(start, word.length()), start)) {
						outsideProblems.add(word);
					}
				}
				lineStart = false;
			}
			else {
				k++;
				lineStart = false;
			}
		}
		inProblems.removeAll(outsideProblems);
	}

	//the expansion of a keyword of C++ defined as a name, i.e., new in attribute *new of C code
	public static boolean isKeywordName(IASTPreprocessorMacroExpansion expansion) {
		IASTPreprocessorMacroDefinition definition = expansion.getMacroDefinition();
		return definition != null && definition.getExpansion().endsWith(KEYWORD_NAME_SUFFIX) && CPP_ONLY_KEYWORDS.contains(definition.getName().toString());
	}

	private static boolean parsedKeyword(IASTNode node, int offset) {
		if(node == null) {
			return false;
		}
		boolean container = node instanceof IASTTranslationUnit || node instanceof IASTCompoundStatement || node instanceof ICPPASTNamespaceDefinition
				|| node instanceof ICPPASTLinkageSpecification || node instanceof IASTCompositeTypeSpecifier;
		return !container || node.getFileLocation() == null || node.getFileLocation().getNodeOffset() == offset;
	}

	private static boolean inProblem(List<int[]> problems, int offset) {
		for(int[] problem : problems) {
			if(offset >= problem[0] && offset < problem[1]) {
				return true;
			}
		}
		return false;
	}

	//the names expanded from the definitions of the keywords used as names get back the keywords, i.e., new__rm_keyword_name is new,
	//since the model takes the names from CDT, while the AST diff tree takes them from the file
	private static void restoreKeywordNames(IASTTranslationUnit translationUnit) {
		if(CPP_NAME_CHARS == null) {
			return;
		}
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitNames = true;
			}

			@Override
			public int visit(IASTName name) {
				if(name instanceof CPPASTName cppName) {
					char[] chars = cppName.toCharArray();
					String text = new String(chars);
					if(text.endsWith(KEYWORD_NAME_SUFFIX) && CPP_ONLY_KEYWORDS.contains(text.substring(0, text.length() - KEYWORD_NAME_SUFFIX.length()))) {
						try {
							CPP_NAME_CHARS.set(cppName, text.substring(0, text.length() - KEYWORD_NAME_SUFFIX.length()).toCharArray());
						}
						catch(IllegalAccessException e) {
						}
					}
				}
				return PROCESS_CONTINUE;
			}
		});
	}

	//the declarations of the unknown functions called with template arguments, which CDT parsed as comparisons, i.e., name < T > (arguments)
	//and the declarations of the unknown classes of the variables whose member functions are called with template arguments,
	//i.e., struct Mat { template<class... __rm_t__> int at(...); }; for bits.at<uchar>(row, col) with Mat bits
	private static String misparsedFunctionTemplates(IASTTranslationUnit translationUnit, String fileContent, String preamble) {
		Set<String> declarations = new LinkedHashSet<>();
		Set<OwnerPath> classes = new LinkedHashSet<>();
		Map<OwnerPath, Set<String>> members = new LinkedHashMap<>();
		//the names used as types in the file, which are computed once per name
		Map<String, Boolean> types = new HashMap<>();
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitExpressions = true;
			}

			@Override
			public int visit(IASTExpression expression) {
				if(expression instanceof IASTBinaryExpression binary && binary.getOperator() == IASTBinaryExpression.op_lessThan
						&& binary.getOperand1() instanceof IASTIdExpression id && id.isPartOfTranslationUnitFile()) {
					String declaration = functionTemplateDeclaration(id, fileContent, types);
					if(declaration != null) {
						declarations.add(declaration);
						//the names are not looked up in the bodies of the member functions of the classes that CDT does not know, i.e., void A::f() {...}
						OwnerPath owner = ownerPath(expression, fileContent, types, false);
						if(owner != null) {
							classes.add(owner);
						}
					}
				}
				else if(expression instanceof IASTBinaryExpression binary && binary.getOperator() == IASTBinaryExpression.op_lessThan
						&& binary.getOperand1() instanceof IASTFieldReference field && field.isPartOfTranslationUnitFile() && isMemberTemplateCall(field, fileContent)) {
					//the variables are not looked up in the bodies of the member functions of the classes that CDT does not know either
					OwnerPath memberFunctionOwner = ownerPath(expression, fileContent, types, false);
					if(memberFunctionOwner != null) {
						classes.add(memberFunctionOwner);
					}
					OwnerPath owner = unknownVariableClass(field, fileContent, types);
					if(owner != null) {
						classes.add(owner);
						members.computeIfAbsent(owner, key -> new LinkedHashSet<>()).add("template<class... __rm_t__> int " + field.getFieldName() + "(...);");
					}
				}
				return PROCESS_CONTINUE;
			}
		});
		String classDeclarations = ownerClassDeclarations(classes, members, preamble);
		if(!classDeclarations.isEmpty()) {
			declarations.add(classDeclarations);
		}
		return String.join("\n", declarations);
	}

	//whether the field reference is an unknown member function followed by template arguments and the arguments of a call, i.e., bits.at in bits.at<uchar>(row, col),
	//and not the expansion of a macro
	private static boolean isMemberTemplateCall(IASTFieldReference field, String fileContent) {
		IASTName fieldName = field.getFieldName();
		IASTFileLocation location = fieldName.getFileLocation();
		if(location == null || fieldName instanceof ICPPASTTemplateId || !(fieldName.resolveBinding() instanceof IProblemBinding)) {
			return false;
		}
		int end = location.getNodeOffset() + location.getNodeLength();
		if(end > fileContent.length() || !fileContent.substring(location.getNodeOffset(), end).equals(fieldName.toString())) {
			return false;
		}
		int close = closingAngleBracket(fileContent, end);
		return close >= 0 && nextNonWhitespace(fileContent, close + 1) == '(';
	}

	//the unknown class of the variable whose member function is called with template arguments, which CDT parsed as a comparison,
	//i.e., Mat for bits.at < uchar > (row, col) with const Mat& bits, in the namespaces qualifying the class, or nothing when the class is known
	private static OwnerPath unknownVariableClass(IASTFieldReference field, String fileContent, Map<String, Boolean> types) {
		if(!(field.getFieldOwner() instanceof IASTIdExpression owner) || !(owner.getName().resolveBinding() instanceof IVariable variable)) {
			return null;
		}
		IASTName[] definitions = field.getTranslationUnit().getDeclarationsInAST(variable);
		if(definitions.length == 0) {
			return null;
		}
		IASTNode declarator = definitions[0].getParent();
		while(declarator != null && declarator.getParent() instanceof IASTDeclarator) {
			declarator = declarator.getParent();
		}
		IASTDeclSpecifier specifier = declarator == null ? null : declarator.getParent() instanceof IASTSimpleDeclaration simple ? simple.getDeclSpecifier()
				: declarator.getParent() instanceof IASTParameterDeclaration parameter ? parameter.getDeclSpecifier() : null;
		if(!(specifier instanceof IASTNamedTypeSpecifier named) || !(named.getName().getLastName().resolveBinding() instanceof IProblemBinding)
				|| named.getName().getLastName() instanceof ICPPASTTemplateId) {
			return null;
		}
		List<String> namespaces = new ArrayList<>();
		if(named.getName() instanceof ICPPASTQualifiedName qualifiedName) {
			for(ICPPASTNameSpecifier qualifier : qualifiedName.getQualifier()) {
				if(!(qualifier instanceof IASTName qualifierName) || qualifierName instanceof ICPPASTTemplateId || !isNamespace(qualifierName, fileContent, types)) {
					return null;
				}
				namespaces.add(qualifierName.toString());
			}
		}
		return new OwnerPath(namespaces, List.of(named.getName().getLastName().toString()));
	}

	//the declaration of the function template, when the name is unknown and followed by template arguments and the arguments of a call in the file
	private static String functionTemplateDeclaration(IASTIdExpression id, String fileContent, Map<String, Boolean> types) {
		IASTFileLocation location = id.getFileLocation();
		if(location == null) {
			return null;
		}
		int start = location.getNodeOffset();
		int end = start + location.getNodeLength();
		IASTName name = id.getName();
		//not the expansion of a macro
		if(end > fileContent.length() || !fileContent.substring(start, end).replaceAll("\\s+", "").equals(name.toString())) {
			return null;
		}
		IASTName lastName = name.getLastName();
		if(lastName instanceof ICPPASTTemplateId || !(lastName.resolveBinding() instanceof IProblemBinding)) {
			return null;
		}
		List<String> namespaces = new ArrayList<>();
		if(name instanceof ICPPASTQualifiedName qualifiedName) {
			for(ICPPASTNameSpecifier qualifier : qualifiedName.getQualifier()) {
				//the qualifiers are namespaces that are unknown or known as namespaces
				if(!(qualifier instanceof IASTName qualifierName) || qualifierName instanceof ICPPASTTemplateId) {
					return null;
				}
				if(!isNamespace(qualifierName, fileContent, types)) {
					return null;
				}
				namespaces.add(qualifierName.toString());
			}
		}
		int close = closingAngleBracket(fileContent, end);
		if(close < 0 || nextNonWhitespace(fileContent, close + 1) != '(') {
			return null;
		}
		//a name also used as a type is a class template, and its template arguments followed by arguments are a functional cast,
		//i.e., internal::StringType<T>(str) with internal::StringType<T> ToString(T str), which a function template would turn into a call in the type
		if(types.computeIfAbsent("<>" + lastName, key -> usedAsTemplateType(lastName.toString(), fileContent))) {
			return inNamespaces(namespaces, "template<class... __rm_t__> struct " + lastName + ";");
		}
		return inNamespaces(namespaces, "template<class... __rm_t__> int " + lastName + "(...);");
	}

	//the definition of the unknown class of the member function that contains the node, i.e., A in void A::f() {...}, in the namespaces of the member function
	private static String ownerClassDeclaration(IASTNode node, String fileContent, Map<String, Boolean> types) {
		OwnerPath path = ownerPath(node, fileContent, types, false);
		return path != null ? inNamespaces(path.namespaces(), "struct " + path.classes().get(0) + " {};") : null;
	}

	//the path of the unknown class of the member function containing the node, i.e., A in A::f in namespace n, where the qualifiers before the class are namespaces,
	//or with nested, unknown classes too, i.e., B in A::B::f
	private static OwnerPath ownerPath(IASTNode node, String fileContent, Map<String, Boolean> types, boolean nested) {
		IASTNode parent = node.getParent();
		while(parent != null && !(parent instanceof IASTFunctionDefinition)) {
			parent = parent.getParent();
		}
		if(!(parent instanceof IASTFunctionDefinition functionDefinition) || !(functionDefinition.getDeclarator().getName() instanceof ICPPASTQualifiedName qualifiedName)
				|| qualifiedName.isFullyQualified()) {
			return null;
		}
		ICPPASTNameSpecifier[] qualifiers = qualifiedName.getQualifier();
		//with nested, a class that is only declared, i.e., struct Matcher; of the preamble, whose scope CDT cannot look the names up in either
		if(qualifiers.length == 0 || !(qualifiers[qualifiers.length - 1] instanceof IASTName owner) || owner instanceof ICPPASTTemplateId
				|| !(owner.resolveBinding() instanceof IProblemBinding || nested && owner.resolveBinding() instanceof ICPPInternalBinding binding
				&& owner.resolveBinding() instanceof ICPPClassType && binding.getDefinition() == null)) {
			return null;
		}
		List<String> namespaces = new ArrayList<>();
		for(IASTNode ancestor = functionDefinition.getParent(); ancestor != null; ancestor = ancestor.getParent()) {
			if(ancestor instanceof ICPPASTNamespaceDefinition namespaceDefinition) {
				namespaces.add(0, namespaceDefinition.getName().toString());
			}
			else if(!(ancestor instanceof IASTTranslationUnit) && !(ancestor instanceof ICPPASTLinkageSpecification)) {
				return null;
			}
		}
		List<String> classes = new ArrayList<>();
		for(int i = 0; i < qualifiers.length - 1; i++) {
			if(!(qualifiers[i] instanceof IASTName qualifier) || qualifier instanceof ICPPASTTemplateId) {
				return null;
			}
			if(classes.isEmpty() && isNamespace(qualifier, fileContent, types)) {
				namespaces.add(qualifier.toString());
			}
			else if(nested && qualifier.resolveBinding() instanceof IProblemBinding) {
				classes.add(qualifier.toString());
			}
			else {
				return null;
			}
		}
		classes.add(owner.toString());
		return new OwnerPath(namespaces, classes);
	}

	private static String inNamespaces(List<String> namespaces, String declaration) {
		StringBuilder code = new StringBuilder();
		for(String namespace : namespaces) {
			code.append("namespace ").append(namespace).append(" { ");
		}
		code.append(declaration);
		code.append(" }".repeat(namespaces.size()));
		return code.toString();
	}

	//whether the qualifier is a known namespace, or an unknown name that is not used as a type in the file, i.e., std in std::make_unique, but not Literal in Literal::f<T>(x),
	//when the file contains Literal x, Literal*, <Literal> or new Literal
	private static boolean isNamespace(IASTName qualifier, String fileContent, Map<String, Boolean> types) {
		IBinding binding = qualifier.resolveBinding();
		if(binding instanceof ICPPNamespace) {
			return true;
		}
		return binding instanceof IProblemBinding && !types.computeIfAbsent(qualifier.toString(), key -> usedAsType(qualifier, fileContent));
	}

	//whether the name is used as a type in the file, outside the comments
	private static boolean usedAsType(IASTName qualifier, String fileContent) {
		String name = Pattern.quote(qualifier.toString());
		Matcher matcher = Pattern.compile("(?<![\\w:.>])" + name + "(?=\\s*[*&>,)]|\\s+[A-Za-z_])|\\bnew\\s+" + name + "\\b").matcher(fileContent);
		IASTComment[] comments = qualifier.getTranslationUnit().getComments();
		while(matcher.find()) {
			if(!inComment(matcher.start(), comments)) {
				return true;
			}
		}
		return false;
	}

	private static boolean inComment(int offset, IASTComment[] comments) {
		for(IASTComment comment : comments) {
			IASTFileLocation location = comment.getFileLocation();
			if(location != null && isPartOfFile(comment) && offset >= location.getNodeOffset() && offset < location.getNodeOffset() + location.getNodeLength()) {
				return true;
			}
		}
		return false;
	}

	//whether the name is followed by template arguments that are not followed by the arguments of a call in the file, i.e., SP in std::vector<SP<T>>,
	//so it is a class template, which is called like a function in SP<T>(x)
	private static boolean usedAsTemplateType(String name, String fileContent) {
		for(int i = fileContent.indexOf(name); i >= 0; i = fileContent.indexOf(name, i + 1)) {
			int end = i + name.length();
			if(i > 0 && Character.isJavaIdentifierPart(fileContent.charAt(i - 1)) || end < fileContent.length() && Character.isJavaIdentifierPart(fileContent.charAt(end))) {
				continue;
			}
			int close = closingAngleBracket(fileContent, end);
			if(close >= 0 && nextNonWhitespace(fileContent, close + 1) != '(') {
				return true;
			}
		}
		return false;
	}

	//the offset of the angle bracket that closes the angle bracket after the offset, or -1
	private static int closingAngleBracket(String fileContent, int offset) {
		int i = offset;
		while(i < fileContent.length() && Character.isWhitespace(fileContent.charAt(i))) {
			i++;
		}
		if(i >= fileContent.length() || fileContent.charAt(i) != '<') {
			return -1;
		}
		int depth = 0;
		int nesting = 0;
		for(; i < fileContent.length(); i++) {
			char c = fileContent.charAt(i);
			switch(c) {
				case '<' -> {
					if(nesting == 0) {
						depth++;
					}
				}
				case '>' -> {
					if(nesting == 0 && --depth == 0) {
						return i;
					}
				}
				case '(', '[' -> nesting++;
				case ')', ']' -> {
					if(--nesting < 0) {
						return -1;
					}
				}
				case ';', '{', '}' -> {
					return -1;
				}
				default -> {
				}
			}
		}
		return -1;
	}

	private static char nextNonWhitespace(String fileContent, int offset) {
		for(int i = offset; i < fileContent.length(); i++) {
			if(!Character.isWhitespace(fileContent.charAt(i))) {
				return fileContent.charAt(i);
			}
		}
		return 0;
	}

	//the number of syntax problems in the file
	//the definitions of the macros of the outermost branches not taken, when the file has no active code outside them but namespaces,
	//and the file does not define the macro, i.e., #define CV_HAL_RVV_1P0_ENABLED 1 for namespace cv { #if CV_HAL_RVV_1P0_ENABLED ... #endif }
	private static String enabledFileConditions(IASTTranslationUnit translationUnit, String fileContent) {
		if(hasActiveCode(translationUnit.getDeclarations(), translationUnit.getFilePath())) {
			return "";
		}
		Set<String> definitions = new LinkedHashSet<>();
		Deque<Boolean> taken = new ArrayDeque<>();
		for(IASTPreprocessorStatement statement : translationUnit.getAllPreprocessorStatements()) {
			if(!inFile(statement, translationUnit.getFilePath())) {
				continue;
			}
			if(statement instanceof IASTPreprocessorIfStatement ifStatement) {
				String condition = String.valueOf(ifStatement.getCondition()).strip();
				if(!ifStatement.taken() && !taken.contains(false) && condition.matches("[A-Za-z_]\\w*") &&
						!Pattern.compile("#\\s*define\\s+" + condition + "\\b").matcher(fileContent).find()) {
					definitions.add("#define " + condition + " 1");
				}
				taken.push(ifStatement.taken());
			}
			else if(statement instanceof IASTPreprocessorIfdefStatement ifdefStatement) {
				taken.push(ifdefStatement.taken());
			}
			else if(statement instanceof IASTPreprocessorIfndefStatement ifndefStatement) {
				taken.push(ifndefStatement.taken());
			}
			else if(statement instanceof IASTPreprocessorEndifStatement && !taken.isEmpty()) {
				taken.pop();
			}
		}
		return String.join("\n", definitions);
	}

	//whether the declarations of the file have code other than namespaces and linkage specifications without code
	private static boolean hasActiveCode(IASTDeclaration[] declarations, String filePath) {
		for(IASTDeclaration declaration : declarations) {
			if(!inFile(declaration, filePath)) {
				continue;
			}
			if(declaration instanceof ICPPASTNamespaceDefinition namespace) {
				if(hasActiveCode(namespace.getDeclarations(), filePath)) {
					return true;
				}
			}
			else if(declaration instanceof ICPPASTLinkageSpecification linkage) {
				if(hasActiveCode(linkage.getDeclarations(), filePath)) {
					return true;
				}
			}
			else {
				return true;
			}
		}
		return false;
	}

	//whether the node is in the file itself, not in the stubs or the declarations included before it
	private static boolean inFile(IASTNode node, String filePath) {
		return node.getFileLocation() != null && node.getFileLocation().getFileName().equals(filePath);
	}

	public static int problems(IASTTranslationUnit translationUnit) {
		return problems(translationUnit, false);
	}

	private static int problems(IASTTranslationUnit translationUnit, boolean inactive) {
		int[] problems = {0};
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitProblems = true;
				includeInactiveNodes = inactive;
			}

			@Override
			public int visit(IASTProblem problem) {
				if(isPartOfFile(problem)) {
					problems[0]++;
				}
				return PROCESS_CONTINUE;
			}
		});
		return problems[0];
	}

	//CDT locates the declarations expanded from a function-like macro at the whole macro call, i.e., DEPRECATED(LLAMA_API void f(int x), "use g instead");,
	//so the file is parsed again for the model with the macro calls wrapping declarations blanked, which keeps the declarations of the macro arguments
	//at their offsets, while the AST diff tree keeps the macro calls
	private static IASTTranslationUnit withoutDeclarationMacros(IASTTranslationUnit translationUnit, String filePath, String fileContent, boolean astDiff) throws CoreException {
		Map<Integer, Integer> expansionEnds = new HashMap<>();
		for(IASTPreprocessorMacroExpansion expansion : translationUnit.getMacroExpansions()) {
			IASTFileLocation location = expansion.getFileLocation();
			if(location != null && expansion.isPartOfTranslationUnitFile() && expansion.getMacroDefinition() instanceof IASTPreprocessorFunctionStyleMacroDefinition) {
				expansionEnds.put(location.getNodeOffset(), location.getNodeOffset() + location.getNodeLength());
			}
		}
		if(expansionEnds.isEmpty()) {
			return translationUnit;
		}
		char[] content = fileContent.toCharArray();
		boolean[] blanked = {false};
		translationUnit.accept(new ASTVisitor() {
			{
				shouldVisitDeclarations = true;
			}

			@Override
			public int visit(IASTDeclaration declaration) {
				IASTFileLocation location = declaration.getFileLocation();
				if(declaration instanceof IASTSimpleDeclaration simpleDeclaration && simpleDeclaration.getDeclarators().length == 1 && location != null
						&& isPartOfFile(declaration) && expansionEnds.containsKey(location.getNodeOffset())) {
					int start = location.getNodeOffset();
					int close = expansionEnds.get(start) - 1;
					int open = fileContent.indexOf('(', start);
					//the declared name is located at the whole macro call too, so it is found in the text of the arguments
					String name = ASTQueries.findInnermostDeclarator(simpleDeclaration.getDeclarators()[0]).getName().toString();
					if(open < 0 || open >= close || fileContent.charAt(close) != ')' || name.isEmpty()) {
						return PROCESS_SKIP;
					}
					Pattern declaredName = Pattern.compile("(?<![\\w:])" + Pattern.quote(name) + "\\s*\\(");
					//the argument of the macro call with the declared name, i.e., LLAMA_API void f(int x)
					for(int[] argument : macroArguments(fileContent, open, close)) {
						if(declaredName.matcher(fileContent).region(argument[0], argument[1]).find()) {
							blank(content, start, argument[0]);
							blank(content, argument[1], close + 1);
							blanked[0] = true;
							break;
						}
					}
					return PROCESS_SKIP;
				}
				return PROCESS_CONTINUE;
			}
		});
		if(!blanked[0]) {
			return translationUnit;
		}
		IASTTranslationUnit reparsed = parse(filePath, new String(content), astDiff);
		return problems(reparsed) <= problems(translationUnit) ? reparsed : translationUnit;
	}

	//the start and end offsets of the arguments of the macro call between the parentheses, separated by the commas outside nested parentheses, brackets, braces and literals
	private static List<int[]> macroArguments(String fileContent, int open, int close) {
		List<int[]> arguments = new ArrayList<>();
		int depth = 0;
		int argumentStart = open + 1;
		for(int i = open + 1; i < close; i++) {
			char c = fileContent.charAt(i);
			if(c == '"' || c == '\'') {
				//the literal up to its closing quote
				for(i++; i < close && fileContent.charAt(i) != c; i++) {
					if(fileContent.charAt(i) == '\\') {
						i++;
					}
				}
			}
			else if(c == '(' || c == '[' || c == '{') {
				depth++;
			}
			else if(c == ')' || c == ']' || c == '}') {
				depth--;
			}
			else if(c == ',' && depth == 0) {
				arguments.add(new int[] {argumentStart, i});
				argumentStart = i + 1;
			}
		}
		arguments.add(new int[] {argumentStart, close});
		return arguments;
	}

	//the characters between the offsets replaced with spaces, keeping the line breaks and thus the offsets and the lines
	private static void blank(char[] content, int start, int end) {
		for(int i = start; i < end; i++) {
			if(content[i] != '\n' && content[i] != '\r') {
				content[i] = ' ';
			}
		}
	}

	public Visibility processDeclaration(String packageName, String sourceFolder, UMLAbstractClass parentContainer,
			List<UMLComment> comments, Visibility currentVisibility, IASTDeclaration declaration, ICPPASTTemplateParameter[] templateParameters,
			List<IASTDeclaration> inactiveContainerAlternatives) {
		if(!shouldProcessDeclaration(declaration)) {
			return currentVisibility;
		}
		if(declaration instanceof CPPASTStructuredBindingDeclaration cppStructuredBindingDeclaration) {
			//A structured binding declaration is a feature introduced in C++17 that allows you to unpack or decompose a target object into individual named variables.
			//Similar to destructuring or unpacking in languages like JavaScript and Python, it directly binds specified identifiers to the sub-objects, members, or elements of an initializer.
			for(IASTDeclarator declarator : cppStructuredBindingDeclaration.getDeclarators()) {
				processAttribute(packageName, sourceFolder, parentContainer, currentVisibility, comments, cppStructuredBindingDeclaration.getDeclSpecifier(), declarator, templateParameters);
			}
			UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, cppStructuredBindingDeclaration.getDeclSpecifier(), null, 0);
			for(IASTName name : cppStructuredBindingDeclaration.getNames()) {
				LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, name, CodeElementType.FIELD_DECLARATION, fileContent);
				UMLAttribute umlAttribute = new UMLAttribute(name.toString(), type, locationInfo, packageName);
				umlAttribute.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
				VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, name, cppStructuredBindingDeclaration.getDeclSpecifier(), umlAttribute, new LinkedHashMap<>(), fileContent);
				variableDeclaration.setAttribute(true);
				umlAttribute.setVariableDeclaration(variableDeclaration);
				addTemplateParameters(umlAttribute, templateParameters, sourceFolder);
				preprocessor.addAttribute(parentContainer, umlAttribute, name);
				distributeComments(comments, locationInfo, umlAttribute.getComments());
			}
		}
		else if(declaration instanceof CPPASTSimpleDeclaration cppSimpleDeclaration) {
			processSimpleDeclaration(cppSimpleDeclaration, packageName, sourceFolder, parentContainer, currentVisibility, comments,
					templateParameters, inactiveContainerAlternatives);
		}
		else if(declaration instanceof CASTSimpleDeclaration cSimpleDeclaration) {
			processSimpleDeclaration(cSimpleDeclaration, packageName, sourceFolder, parentContainer, currentVisibility, comments,
					templateParameters, Collections.emptyList());
		}
		else if(declaration instanceof CPPASTAmbiguousSimpleDeclaration cppAmbiguousSimpleDeclaration) {
			
		}
		else if(declaration instanceof CASTAmbiguousSimpleDeclaration cAmbiguousSimpleDeclaration) {
			
		}
		else if(declaration instanceof CASTFunctionDefinition cFunctionDefinition) {
			UMLOperation operation = processFunctionDefinition(cFunctionDefinition, packageName, sourceFolder, parentContainer, currentVisibility, comments, templateParameters);
			preprocessor.addOperation(parentContainer, operation, cFunctionDefinition, templateParameters);
		}
		else if(declaration instanceof CPPASTFunctionDefinition cppFunctionDefinition) {
			//org.eclipse.cdt.internal.core.dom.parser.cpp.CPPASTFunctionWithTryBlock is a subclass
			//Function-Try-Block should be handled similar to Kotlin, which allows functions to have a try-expression as a body
			UMLOperation operation = processFunctionDefinition(cppFunctionDefinition, packageName, sourceFolder, parentContainer, currentVisibility, comments, templateParameters);
			preprocessor.addOperation(parentContainer, operation, cppFunctionDefinition, templateParameters);
		}
		else if(declaration instanceof ICPPASTConceptDefinition conceptDefinition) {
			//A C++20 concept names a constraint on template arguments, i.e., template<typename T> concept C = requires(T t) { t.x; };, which is a variable template of type concept initialized with its constraint.
			processConceptDefinition(conceptDefinition, packageName, sourceFolder, parentContainer, currentVisibility, comments, templateParameters);
		}
		else if(declaration instanceof CPPASTAliasDeclaration cppAliasDeclaration) {
			//A C++ alias declaration (introduced in C++11) uses the using keyword to create a readable, interchangeable synonym for an existing type or template. It is the modern, preferred alternative to typedef.
			processCppAliasDeclaration(cppAliasDeclaration, sourceFolder, parentContainer, currentVisibility, templateParameters);
		}
		else if(declaration instanceof CASTASMDeclaration cASMDeclaration) {
			//An asm statement (or asm declaration) in C and C++ allows developers to embed raw assembly language source code directly into a high-level program.
		}
		else if(declaration instanceof CPPASTASMDeclaration cppASMDeclaration) {
			//An asm statement (or asm declaration) in C and C++ allows developers to embed raw assembly language source code directly into a high-level program.
		}
		else if(declaration instanceof CASTProblemDeclaration cProblemDeclaration) {
			
		}
		else if(declaration instanceof CPPASTProblemDeclaration cppProblemDeclaration) {
			//The CPPASTProblemDeclaration is an internal class in Eclipse CDT that represents a syntax error or unresolved code construct within the C/C++ Abstract Syntax Tree (AST).
			//When the CDT parser encounters unrecognized code, it captures the issue inside this declaration so parsing can continue.
			LocationInfo location = new LocationInfo(sourceFolder, filePath, cppProblemDeclaration, CodeElementType.PROBLEM_DECLARATION, fileContent);
			String raw = cppProblemDeclaration.getRawSignature();
			int truncatedDeclarationEnd = truncatedProblemDeclarationEnd(cppProblemDeclaration);
			//the problem ends with its code, without the line break that CDT includes, i.e., TEST(A, B) {\n in an inactive branch
			if(raw.length() > raw.stripTrailing().length() && location.getEndOffset() - location.getStartOffset() == raw.length()) {
				int end = location.getStartOffset() + raw.stripTrailing().length();
				location = new LocationInfo(sourceFolder, filePath, location.getStartOffset(), end - location.getStartOffset(), end, CodeElementType.PROBLEM_DECLARATION, fileContent);
			}
			boolean isFunctionDeclarator = false;
			boolean isClassDeclaration = false;
			boolean isFunctionDefinition = raw.contains("{") && !raw.contains("{.") && !raw.contains("{}");
			String signature = isFunctionDefinition ? raw.substring(0, raw.indexOf("{")) : raw.lines().findFirst().orElse(raw);
			if(signature.equals(")")) {
				String targetLine = fileContent.lines().skip(location.getStartLine()-1).findFirst().orElse(")");
				signature = targetLine.strip();
				isFunctionDeclarator = true;
			}
			else if(signature.contains("class ")) {
				isClassDeclaration = true;
				//the class definition ends with its body, like the class specifier of the tree, while the semicolon belongs to the declaration,
				//i.e., class Builder FLATBUFFERS_FINAL_CLASS {...};
				int close = location.getStartOffset() + raw.stripTrailing().length() - 1;
				if(raw.stripTrailing().endsWith("};")) {
					close = fileContent.lastIndexOf('}', close);
					location = new LocationInfo(sourceFolder, filePath, location.getStartOffset(), close + 1 - location.getStartOffset(), close + 1, CodeElementType.PROBLEM_DECLARATION, fileContent);
				}
			}
			if(truncatedDeclarationEnd > 0) {
				//the declaration ends where the tree ends it, and the separate declarations of the rest of its code are skipped
				location = new LocationInfo(sourceFolder, filePath, location.getStartOffset(), truncatedDeclarationEnd - location.getStartOffset(), truncatedDeclarationEnd, CodeElementType.PROBLEM_DECLARATION, fileContent);
			}
			UMLProblemDeclaration problemDeclaration = new UMLProblemDeclaration(packageName, sourceFolder, location, signature, raw, isFunctionDefinition, isFunctionDeclarator, isClassDeclaration);
			distributeComments(comments, location, problemDeclaration.getComments());
			if(parentContainer instanceof UMLClass)
				((UMLClass)parentContainer).addProblemDeclaration(problemDeclaration);
		}
		else if(declaration instanceof CPPASTExplicitTemplateInstantiation cppTemplateInstantiation) {
			//templates are typically defined in separate header files (.hpp) and are instantiated as a 'template class'
			//Explicit template instantiation forces the C++ compiler to generate code for a template with specific arguments. This allows you to split template definitions into separate .h and .cpp files.
			IASTDeclaration nestedDeclaration = cppTemplateInstantiation.getDeclaration();
			processDeclaration(packageName, sourceFolder, parentContainer, comments, currentVisibility, nestedDeclaration,
					new ICPPASTTemplateParameter[0], Collections.emptyList());
		}
		else if(declaration instanceof CPPASTTemplateDeclaration cppTemplateDeclaration) {
			IASTDeclaration nestedDeclaration = cppTemplateDeclaration.getDeclaration();
			processDeclaration(packageName, sourceFolder, parentContainer, comments, currentVisibility, nestedDeclaration,
					cppTemplateDeclaration.getTemplateParameters(), preprocessor.unwrapAlternatives(inactiveContainerAlternatives));
		}
		else if(declaration instanceof CPPASTTemplateSpecialization cppTemplateSpecialization) {
			//Template specialization allows you to override the generic behavior of a C++ template and define a custom implementation for specific data types or conditions.
			//While primary templates provide a blueprint for all types, specialization handles unique edge cases—such as treating const char* or bool differently for performance or behavioral optimizations.
			//C++ supports two types of template specialization: Explicit (Full) Specialization and Partial Specialization.
			IASTDeclaration nestedDeclaration = cppTemplateSpecialization.getDeclaration();
			processDeclaration(packageName, sourceFolder, parentContainer, comments, currentVisibility, nestedDeclaration,
					cppTemplateSpecialization.getTemplateParameters(), preprocessor.unwrapAlternatives(inactiveContainerAlternatives));
		}
		else if(declaration instanceof CPPASTInitCapture cppInitCapture) {
			//Init capture (also called generalized lambda capture) was introduced in C++14 to let you declare and initialize new variables directly inside a lambda's capture brackets [...]
		}
		else if(declaration instanceof CPPASTLinkageSpecification cppLinkageSpecification) {
			//C++ linkage specifications (extern "C") direct the compiler to use specific linkage and calling conventions for different programming languages. By preventing C++ name mangling, it allows seamless calls between C++ and C code.
			//C++ supports features like function overloading, which requires the compiler to "mangle" (decorate) function names with argument types so the linker can tell them apart.
			//A C compiler doesn't do this, meaning C++ object code cannot normally find a C library's function. A linkage specification disables C++ mangling for that block of code, ensuring the exact function name is emitted for the linker.
			preprocessor.processDeclarationGroups(packageName, sourceFolder, parentContainer, declaration, comments,
					templateParameters, inactiveContainerAlternatives);
		}
		else if(declaration instanceof CPPASTNamespaceAlias cppNamespaceAlias) {
			//In C++, a namespace alias allows you to create a shorter or alternative name for a long or deeply nested namespace. You define it using the syntax namespace alias_name = existing_namespace;
			processCppImport(cppNamespaceAlias.getMappingName(), cppNamespaceAlias, sourceFolder, parentContainer, false);
		}
		else if(declaration instanceof CPPASTNamespaceDefinition cppNamespaceDefinition) {
			//In C++, a namespace is a declarative region that provides a distinct scope to identifiers (such as names of types, functions, variables, and classes) to prevent naming collisions and organize code into logical groups.
			IASTName name = cppNamespaceDefinition.getName();
			String namespace = name.getRawSignature();
			String qualifiedNamespace = packageName + "." + namespace;
			if(parentContainer instanceof UMLClass umlClass) {
				LocationInfo namespaceLocation = new LocationInfo(sourceFolder, filePath, cppNamespaceDefinition, CodeElementType.PACKAGE_DECLARATION, fileContent);
				for(UMLPreprocessorStatement statement : umlClass.getPreprocessorStatements()) {
					if(namespaceLocation.subsumes(statement.getLocationInfo())) {
						statement.addNamespace(namespace);
					}
				}
			}
			preprocessor.processDeclarationGroups(qualifiedNamespace, sourceFolder, parentContainer, declaration, comments,
					templateParameters, inactiveContainerAlternatives);
		}
		else if(declaration instanceof CPPASTStaticAssertionDeclaration cppStaticAssertionDeclaration) {
			//In C++, a static_assert declaration tests a software condition at compile time. If the condition evaluates to false, the compiler stops and issues a compilation error.
			//Because it is evaluated entirely during compilation, it incurs zero runtime performance or size cost
			LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, cppStaticAssertionDeclaration, CodeElementType.STATIC_ASSERTION_DECLARATION, fileContent);
			UMLStaticAssertionDeclaration assertionDeclaration = new UMLStaticAssertionDeclaration(locationInfo, cppStaticAssertionDeclaration.getRawSignature());
			if(parentContainer instanceof UMLClass)
				preprocessor.addStaticAssertionDeclaration((UMLClass)parentContainer, assertionDeclaration, cppStaticAssertionDeclaration);
		}
		else if(declaration instanceof CPPASTUsingDeclaration cppUsingDeclaration) {
			//A using-declaration in C++ introduces a specific member from another namespace or a base class into the current scope. It allows you to use that specific name without explicitly typing its fully qualified path or prefix every time.
			if(parentContainer instanceof UMLClass) {
				processCppImport(cppUsingDeclaration.getName(), cppUsingDeclaration, sourceFolder, parentContainer, false);
			}
		}
		else if(declaration instanceof CPPASTUsingDirective cppUsingDirective) {
			//In C++, a using directive allows all identifiers within a specific namespace to be used without explicit qualification. It uses the syntax using namespace namespace_name;
			processCppImport(cppUsingDirective.getQualifiedName(), cppUsingDirective, sourceFolder, parentContainer, true);
		}
		else if(declaration instanceof CPPASTVisibilityLabel cppVisibilityLabel) {
			//In C++, visibility labels (more commonly referred to as access specifiers) are keywords used inside a class or struct to control the accessibility of its data members and functions from external code.
			//There are exactly three visibility labels in C++: public, private, and protected
			//All data members/functions that follow should have this access modifier
			int visibility = cppVisibilityLabel.getVisibility();
			if(visibility == ICPPASTVisibilityLabel.v_private) {
				currentVisibility = Visibility.PRIVATE;
			}
			else if(visibility == ICPPASTVisibilityLabel.v_public) {
				currentVisibility = Visibility.PUBLIC;
			}
			else if(visibility == ICPPASTVisibilityLabel.v_protected) {
				currentVisibility = Visibility.PROTECTED;
			}
		}
		return currentVisibility;
	}

	//the end of a declaration that CDT parsed as a problem ending inside its braces, while the rest follows as separate declarations; -1 for other declarations;
	//a function definition ends with its body, i.e., SYSCALL_DEFINE0(fork) { #ifdef CONFIG_MMU ... #endif }, like the function_definition of the tree,
	//and a declaration with an initializer ends with its semicolon, i.e., static const struct ctl_table t[] = { {...}, #ifdef X {...}, #endif };, like the declaration of the tree
	int truncatedProblemDeclarationEnd(IASTDeclaration declaration) {
		IASTFileLocation location = declaration.getFileLocation();
		if(!(declaration instanceof IASTProblemDeclaration) || location == null || !isPartOfFile(declaration)) {
			return -1;
		}
		int start = location.getNodeOffset();
		int end = start + location.getNodeLength();
		if(end > fileContent.length()) {
			return -1;
		}
		String code = fileContent.substring(start, end).stripTrailing();
		int brace = code.indexOf('{');
		if(brace < 0) {
			return -1;
		}
		if(braceMatcher == null) {
			braceMatcher = CppTreeGenerator.braceMatcher(fileContent);
		}
		int close = braceMatcher.applyAsInt(start + brace);
		//the closing brace in the branch of the opening one, and not after an alternative opening in a sibling branch, i.e., #if X TEST(A, B) { #else TEST(A, C) { #endif ... }
		if(close + 1 > start + code.length() && close < fileContent.length() && fileContent.charAt(close) == '}' && preprocessor.inSameConditionalBranches(start + brace, close)) {
			if(code.substring(0, brace).stripTrailing().endsWith("=")) {
				int semicolon = close + 1;
				while(semicolon < fileContent.length() && Character.isWhitespace(fileContent.charAt(semicolon))) {
					semicolon++;
				}
				if(semicolon < fileContent.length() && fileContent.charAt(semicolon) == ';') {
					return semicolon + 1;
				}
			}
			return close + 1;
		}
		return -1;
	}

	boolean shouldProcessDeclaration(IASTDeclaration declaration) {
		return isPartOfFile(declaration) || declaration instanceof ICPPASTVisibilityLabel;
	}

	//whether the binding is declared only in the included files with the declarations that CDT does not know, the stubs and the declarations found in the file
	public static boolean declaredOnlyBeforeFile(IASTTranslationUnit translationUnit, IBinding binding) {
		if(translationUnit == null || binding == null) {
			return false;
		}
		IASTName[] declarations = translationUnit.getDeclarationsInAST(binding);
		if(declarations.length == 0) {
			return false;
		}
		for(IASTName declaration : declarations) {
			if(!TEMPLATES_FILE.equals(declaration.getContainingFilename()) && !STUBS_FILE.equals(declaration.getContainingFilename())) {
				return false;
			}
		}
		return true;
	}

	//whether the declaration is a class or a namespace generated by a macro of the stubs, i.e., the class of the test of TEST(A, B) {...},
	//which is not code of the file, while the function of the test is
	public static boolean generatedByStub(IASTDeclaration declaration) {
		IASTDeclaration inner = declaration instanceof ICPPASTTemplateDeclaration template ? template.getDeclaration() : declaration;
		if(!(inner instanceof IASTSimpleDeclaration simple && simple.getDeclSpecifier() instanceof IASTCompositeTypeSpecifier) && !(inner instanceof ICPPASTNamespaceDefinition)) {
			return false;
		}
		IASTNodeLocation[] locations = declaration.getNodeLocations();
		return locations.length > 0 && locations[0] instanceof IASTMacroExpansionLocation expansion &&
				STUBS_FILE.equals(expansion.getExpansion().getMacroDefinition().getContainingFilename());
	}

	//whether the node is in the parsed file, and not in the included files with the stubs and the declarations of the function templates, which CDT considers part of the file
	public static boolean isPartOfFile(IASTNode node) {
		if(node instanceof IASTPreprocessorIncludeStatement include && (TEMPLATES_FILE.equals(include.getPath()) || STUBS_FILE.equals(include.getPath()))) {
			//the inclusion of the stubs or the declarations of the function templates, which CDT gives as an include directive of the file
			return false;
		}
		return node.isPartOfTranslationUnitFile() && !TEMPLATES_FILE.equals(node.getContainingFilename()) && !STUBS_FILE.equals(node.getContainingFilename());
	}

	private UMLClass createModuleClass(IASTTranslationUnit ast, String sourceFolder) {
		String moduleName = moduleName(filePath);
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, ast, CodeElementType.TYPE_DECLARATION, fileContent);
		UMLClass umlClass = new UMLClass("", moduleName, locationInfo, true, new ArrayList<>());
		umlClass.setModule(true);
		umlClass.setStatic(true);
		umlClass.setVisibility(Visibility.PUBLIC);
		umlClass.setActualSignature(moduleName);
		return umlClass;
	}

	private void processSimpleDeclaration(IASTSimpleDeclaration simpleDeclaration, String packageName, String sourceFolder,
			UMLAbstractClass parentContainer, Visibility currentVisibility, List<UMLComment> comments,
			ICPPASTTemplateParameter[] templateParameters, List<IASTDeclaration> inactiveContainerAlternatives) {
		IASTDeclSpecifier declSpecifier = simpleDeclaration.getDeclSpecifier();
		if(declSpecifier instanceof IASTCompositeTypeSpecifier compositeTypeSpecifier) {
			if(compositeTypeSpecifier.getName() == null) {
				return;
			}
			String className = compositeTypeSpecifier.getName().toString();
			//handle unnamed struct and unnamed union, also with qualifiers, i.e., static const struct {...} sig_sicodes[] = {...}; whose specifier is const struct
			boolean structOrUnion = compositeTypeSpecifier.getKey() == IASTCompositeTypeSpecifier.k_struct || compositeTypeSpecifier.getKey() == IASTCompositeTypeSpecifier.k_union;
			if(className.isBlank() && !structOrUnion) {
				return;
			}
			else if(className.isBlank()) {
				IASTDeclarator[] declarators = simpleDeclaration.getDeclarators();
				if(declarators.length == 1) {
					className = declarators[0].getName().toString();
				}
			}
			//the class is located without the specifiers of the declaration, like its AST node, i.e., struct S {...} in static constexpr struct S {...} s;
			LocationInfo locationInfo = UMLType.cppTypeLocation(sourceFolder, filePath, compositeTypeSpecifier, CodeElementType.TYPE_DECLARATION, fileContent);
			UMLClass umlClass = new UMLClass(packageName, className, locationInfo, true, new ArrayList<>());
			umlClass.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
			if(compositeTypeSpecifier instanceof ICPPASTCompositeTypeSpecifier cppCompositeTypeSpecifier) {
				umlClass.setFinal(cppCompositeTypeSpecifier.isFinal());
				if(cppCompositeTypeSpecifier.getKey() == IASTCompositeTypeSpecifier.k_struct) {
					umlClass.setStruct(true);
				}
				if(cppCompositeTypeSpecifier.getKey() == IASTCompositeTypeSpecifier.k_union) {
					umlClass.setUnion(true);
				}
				ICPPASTBaseSpecifier[] baseSpecifiers = cppCompositeTypeSpecifier.getBaseSpecifiers();
				int index = 0;
				for(ICPPASTBaseSpecifier base : baseSpecifiers) {
					UMLType umlType = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, base);
					if(index == 0) {
						UMLGeneralization umlGeneralization = new UMLGeneralization(umlClass, umlType.getClassType());
						umlClass.setSuperclass(umlType);
						if(umlModel != null)
							umlModel.addGeneralization(umlGeneralization);
					}
					else {
						UMLRealization umlRealization = new UMLRealization(umlClass, umlType.getClassType());
						umlClass.addImplementedInterface(umlType);
						if(umlModel != null)
							umlModel.addRealization(umlRealization);
					}
					index++;
				}
			}
			addTemplateParameters(umlClass, templateParameters, sourceFolder);
			String rawSignature = simpleDeclaration.getRawSignature();
			if(rawSignature.contains("{"))
				rawSignature = rawSignature.substring(0, rawSignature.indexOf("{") + 1);
			umlClass.setActualSignature(rawSignature);
			preprocessor.processDeclarationGroups(packageName + "." + className, sourceFolder, umlClass, simpleDeclaration, comments,
					templateParameters, inactiveContainerAlternatives);
			preprocessor.addClass(this.umlModel, umlClass, simpleDeclaration);
			distributeComments(comments, locationInfo, umlClass.getComments());
			processDefinitionDeclarators(simpleDeclaration, packageName, sourceFolder, parentContainer, currentVisibility, comments, templateParameters);
		}
		else if(declSpecifier instanceof ICPPASTElaboratedTypeSpecifier elaboratedTypeSpecifier && !elaboratedTypeSpecifier.isFriend() && declaresVariables(simpleDeclaration)) {
			//the variables of an elaborated type, i.e., static struct kmem_cache *cachep; or static const struct ctl_table table[] = {...};, like the variables of other types
			for(IASTDeclarator declarator : simpleDeclaration.getDeclarators()) {
				processAttribute(packageName, sourceFolder, parentContainer, currentVisibility, comments, declSpecifier, declarator, templateParameters);
			}
		}
		else if(declSpecifier instanceof ICPPASTElaboratedTypeSpecifier elaboratedTypeSpecifier) {
			//forward declaration: class, struct, union, enum
			// struct SReadableWaiter;
			// class CWLSurfaceResource;
			//friend class F;
			UMLOperation operation = null;
			IASTName name = elaboratedTypeSpecifier.getName();
			String fullName = name.toString();
			//a friend declaration is located with its semicolon, like its AST node, i.e., friend class F;
			//otherwise, the elaborated type is located without the specifiers and qualifiers around it, i.e., struct S in typedef struct S * T;
			LocationInfo locationInfo = elaboratedTypeSpecifier.isFriend() ?
					new LocationInfo(sourceFolder, filePath, simpleDeclaration, CodeElementType.FORWARD_DECLARATION, fileContent) :
					UMLType.cppTypeLocation(sourceFolder, filePath, elaboratedTypeSpecifier, CodeElementType.FORWARD_DECLARATION, fileContent);
			String[] tokens = elaboratedTypeSpecifier.toString().split("\s");
			if(simpleDeclaration.getDeclarators().length > 0 && simpleDeclaration.getDeclarators()[0] instanceof IASTFunctionDeclarator functionDeclarator && declaresFunction(simpleDeclaration, functionDeclarator)) {
				fullName = fullName + "." + functionDeclarator.getName().toString();
				operation = processFunctionDeclSpecifier(elaboratedTypeSpecifier, functionDeclarator, packageName, sourceFolder, parentContainer, currentVisibility, comments, templateParameters);
			}
			else if(simpleDeclaration.getDeclarators().length > 0 && simpleDeclaration.getDeclarators()[0] instanceof ICPPASTDeclarator declarator && declarator.getName() != null && !declarator.getName().toString().isBlank()) {
				fullName = fullName + "." + declarator.getName().toString();
			}
			String type = tokens.length > 1 ? tokens[0] : "";
			if(tokens[0].equals("const"))
				type = type + " " + tokens[1];
			UMLForwardDeclaration decl = new UMLForwardDeclaration(locationInfo, type, fullName, elaboratedTypeSpecifier.isFriend());
			if(operation != null) {
				decl.setFunction(operation);
			}
			if(parentContainer instanceof UMLClass)
				preprocessor.addForwardDeclaration((UMLClass)parentContainer, decl, elaboratedTypeSpecifier);
		}
		else if(declSpecifier instanceof ICPPASTEnumerationSpecifier enumSpecifier) {
			if(enumSpecifier.getName() == null) {
				return;
			}
			String className = enumSpecifier.getName().toString();
			//an unnamed enum is named after its only declarator, like the unnamed structs, i.e., T in typedef enum {A, B} T;,
			//or else after its first constant, which is unique in its scope, i.e., UNKNOWN1 in enum {UNKNOWN1=3, READPKT=8};
			if(className.isBlank() && simpleDeclaration.getDeclarators().length == 1 && !simpleDeclaration.getDeclarators()[0].getName().toString().isBlank()) {
				className = simpleDeclaration.getDeclarators()[0].getName().toString();
			}
			else if(className.isBlank() && enumSpecifier.getEnumerators().length > 0) {
				className = enumSpecifier.getEnumerators()[0].getName().toString();
			}
			if(className.isBlank()) {
				return;
			}
			LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, enumSpecifier, CodeElementType.ENUM_DECLARATION, fileContent);
			UMLClass umlClass = new UMLClass(packageName, className, locationInfo, true, new ArrayList<>());
			umlClass.setEnum(true);
			umlClass.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
			if(enumSpecifier.getBaseType() != null) {
				UMLType umlType = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, enumSpecifier.getBaseType(), null, 0);
				umlClass.setSuperclass(umlType);
			}
			addTemplateParameters(umlClass, templateParameters, sourceFolder);
			String rawSignature = simpleDeclaration.getRawSignature();
			if(rawSignature.contains("{"))
				rawSignature = rawSignature.substring(0, rawSignature.indexOf("{") + 1);
			umlClass.setActualSignature(rawSignature);
			preprocessor.processDeclarationGroups(packageName + "." + className, sourceFolder, umlClass, simpleDeclaration, comments,
					templateParameters, inactiveContainerAlternatives);
			IASTEnumerator[] enumerators = enumSpecifier.getEnumerators();
			//no LocationInfo is attached on purpose, since this type is shared by all enum constants and does not correspond to a single program element
			UMLType type = UMLType.syntheticType(className, PathFileUtils.getLang(filePath));
			for(IASTEnumerator enumerator : enumerators) {
				IASTName name = enumerator.getName();
				LocationInfo enumConstantLocation = new LocationInfo(sourceFolder, filePath, enumerator, CodeElementType.ENUM_CONSTANT_DECLARATION, fileContent);
				UMLEnumConstant umlAttribute = new UMLEnumConstant(name.toString(), type, enumConstantLocation, packageName);
				umlAttribute.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
				VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, enumerator, enumSpecifier, umlAttribute, new LinkedHashMap<>(), fileContent);
				if(enumerator.getValue() != null) {
					AbstractExpression expr = new AbstractExpression(sourceFolder, filePath, enumerator.getValue(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, umlAttribute, new LinkedHashMap<>(), fileContent);
					variableDeclaration.setInitializer(expr);
				}
				umlAttribute.setVariableDeclaration(variableDeclaration);
				addTemplateParameters(umlAttribute, templateParameters, sourceFolder);
				preprocessor.addEnumConstant(umlClass, umlAttribute, name);
				distributeComments(comments, locationInfo, umlAttribute.getComments());
			}
			preprocessor.addClass(this.umlModel, umlClass, simpleDeclaration);
			distributeComments(comments, locationInfo, umlClass.getComments());
			processDefinitionDeclarators(simpleDeclaration, packageName, sourceFolder, parentContainer, currentVisibility, comments, templateParameters);
		}
		else if(declSpecifier instanceof IASTSimpleDeclSpecifier simpleDeclSpecifier) {
			for(IASTDeclarator declarator : simpleDeclaration.getDeclarators()) {
				if(!(declarator instanceof IASTFunctionDeclarator functionDeclarator) || !declaresFunction(simpleDeclaration, functionDeclarator)) {
					processAttribute(packageName, sourceFolder, parentContainer, currentVisibility, comments, declSpecifier, declarator, templateParameters);
				}
				else {
					UMLOperation operation = processFunctionDeclSpecifier(simpleDeclSpecifier, functionDeclarator, packageName, sourceFolder, parentContainer, currentVisibility, comments, templateParameters);
					preprocessor.addOperation(parentContainer, operation, functionDeclarator, templateParameters);
				}
			}
		}
		else if(declSpecifier instanceof ICPPASTNamedTypeSpecifier namedTypeSpecifier) {
			for(IASTDeclarator declarator : simpleDeclaration.getDeclarators()) {
				if(!(declarator instanceof IASTFunctionDeclarator functionDeclarator) || !declaresFunction(simpleDeclaration, functionDeclarator)) {
					processAttribute(packageName, sourceFolder, parentContainer, currentVisibility, comments, declSpecifier, declarator, templateParameters);
				}
				else {
					UMLOperation operation = processFunctionDeclSpecifier(namedTypeSpecifier, functionDeclarator, packageName, sourceFolder, parentContainer, currentVisibility, comments, templateParameters);
					preprocessor.addOperation(parentContainer, operation, functionDeclarator, templateParameters);
				}
			}
		}
	}

	//whether the function declarator declares a function, and not a variable or a type, which are attributes like the other variables and types:
	//the declarators of a typedef declare types of functions or of pointers to functions, i.e., typedef int (*fp)(int); or typedef void handler_t(int);,
	//and the other declarators declare a function only if the parameters are the first derivation of the declared name, read from the name outward,
	//i.e., f in void f(int); or int (*f(int))(int); or max in int (max)(int, int);, while cb in int (*cb)(int);, tbl in void (*tbl[4])(int);,
	//r in void (&r)(int) = f; and pm in void (C::*pm)(int); are variables of pointers, arrays and references, whose type is a function
	private static boolean declaresFunction(IASTSimpleDeclaration simpleDeclaration, IASTFunctionDeclarator functionDeclarator) {
		if(simpleDeclaration.getDeclSpecifier().getStorageClass() == IASTDeclSpecifier.sc_typedef) {
			return false;
		}
		IASTDeclarator declarator = ASTQueries.findInnermostDeclarator(functionDeclarator);
		while(declarator != null) {
			if(declarator instanceof IASTFunctionDeclarator) {
				return true;
			}
			if(declarator instanceof IASTArrayDeclarator || declarator.getPointerOperators().length > 0) {
				return false;
			}
			declarator = declarator.getParent() instanceof IASTDeclarator parent ? parent : null;
		}
		return true;
	}

	//the variables declared with the definition of their type are attributes, i.e., nic_packet in static struct nic_pkt_s {...} *nic_packet = 0; or v in enum {A, B} v;,
	//while the names declared by a typedef are types, i.e., T in typedef enum {A, B} T;, and the variables of a function body are its statements
	private void processDefinitionDeclarators(IASTSimpleDeclaration simpleDeclaration, String packageName, String sourceFolder, UMLAbstractClass parentContainer,
			Visibility currentVisibility, List<UMLComment> comments, ICPPASTTemplateParameter[] templateParameters) {
		IASTDeclSpecifier declSpecifier = simpleDeclaration.getDeclSpecifier();
		if(declSpecifier.getStorageClass() == IASTDeclSpecifier.sc_typedef || simpleDeclaration.getParent() instanceof IASTDeclarationStatement) {
			return;
		}
		for(IASTDeclarator declarator : simpleDeclaration.getDeclarators()) {
			if(!(declarator instanceof IASTFunctionDeclarator functionDeclarator) || !declaresFunction(simpleDeclaration, functionDeclarator)) {
				processAttribute(packageName, sourceFolder, parentContainer, currentVisibility, comments, declSpecifier, declarator, templateParameters);
			}
		}
	}

	//whether the declarators of the declaration are named variables, and not functions
	private static boolean declaresVariables(IASTSimpleDeclaration simpleDeclaration) {
		IASTDeclarator[] declarators = simpleDeclaration.getDeclarators();
		if(declarators.length == 0) {
			return false;
		}
		for(IASTDeclarator declarator : declarators) {
			if(declarator instanceof IASTFunctionDeclarator functionDeclarator ? declaresFunction(simpleDeclaration, functionDeclarator) :
					declarator.getName() == null || declarator.getName().toString().isBlank()) {
				return false;
			}
		}
		return true;
	}

	private void processAttribute(String packageName, String sourceFolder, UMLAbstractClass parentContainer,
			Visibility currentVisibility, List<UMLComment> comments, IASTDeclSpecifier declSpecifier, IASTDeclarator declarator, ICPPASTTemplateParameter[] templateParameters) {
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, declarator, CodeElementType.FIELD_DECLARATION, fileContent, VariableDeclaration.initializerOutsideDeclarator(declarator));
		String fieldName = declarator.getName().toString();
		//a variable or a type of pointers to functions is named after its innermost declarator, i.e., cb in int (*cb)(int); or fp in typedef int (*fp)(int);
		if(fieldName.isEmpty() && declarator instanceof IASTFunctionDeclarator && declarator.getNestedDeclarator() != null)
			fieldName = ASTQueries.findInnermostDeclarator(declarator).getName().toString();
		if(fieldName.isEmpty() && declarator.getNestedDeclarator() != null)
			fieldName = declarator.getNestedDeclarator().getRawSignature();
		//an unnamed bit-field is an attribute without name, i.e., unsigned :0; forcing the alignment to the next boundary
		boolean unnamedBitField = fieldName.isEmpty() && declarator instanceof IASTFieldDeclarator fieldDeclarator && fieldDeclarator.getBitFieldSize() != null;
		if(!fieldName.isEmpty() || unnamedBitField) {
			UMLType type = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, declSpecifier, declarator, 0);
			boolean allUpperCase = type != null ? type.toString().equals(type.toString().toUpperCase()) : false;
			//avoid creating an attribute when type seems like a preprocessor function call, e.g., ABSL_EXCLUSIVE_LOCKS_REQUIRED
			//but not when the attribute with the name is in a sibling branch, as it is a variant,
			//i.e., static LONG SQLITE_WIN32_VOLATILE sqlite3_os_type = 0; in the #else of #ifdef SQLITE_TEST (sqlite c549e28c)
			boolean skip = false;
			if(allUpperCase) {
				for(UMLAttribute attribute : parentContainer.getAttributes()) {
					if(attribute.getName().equals(fieldName) && !preprocessor.inSiblingBranch(attribute, declarator)) {
						skip = true;
						break;
					}
				}
			}
			if(!skip) {
				UMLAttribute umlAttribute = new UMLAttribute(fieldName, type, locationInfo, packageName);
				umlAttribute.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
				umlAttribute.setStatic(declSpecifier.getStorageClass() == IASTDeclSpecifier.sc_static);
				umlAttribute.setInline(declSpecifier.isInline());
				if(declSpecifier instanceof ICPPASTDeclSpecifier cppDeclSpecifier)
					umlAttribute.setConstexpr(cppDeclSpecifier.isConstexpr());
				VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, declarator, declSpecifier, umlAttribute, new LinkedHashMap<>(), fileContent);
				variableDeclaration.setAttribute(true);
				umlAttribute.setVariableDeclaration(variableDeclaration);
				addTemplateParameters(umlAttribute, templateParameters, sourceFolder);
				preprocessor.addAttribute(parentContainer, umlAttribute, declarator);
				distributeComments(comments, locationInfo, umlAttribute.getComments());
			}
		}
	}

	private UMLOperation processFunctionDeclSpecifier(IASTDeclSpecifier declSpecifier, IASTFunctionDeclarator declarator, String className, String sourceFolder, UMLAbstractClass parentContainer, Visibility currentVisibility, List<UMLComment> comments, ICPPASTTemplateParameter[] templateParameters) {
		IASTName declaratorName = declarator.getName();
		//a pure virtual function is located without its pure specifier, like its AST node, i.e., f() in virtual void f() = 0;
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, declarator, CodeElementType.METHOD_DECLARATION, fileContent, true);
		String functionName = declaratorName.toString();
		if(functionName.isEmpty()) {
			IASTDeclarator nested = declarator.getNestedDeclarator();
			functionName = nested.getName().toString();
		}
		UMLOperation operation = new UMLOperation(functionName, locationInfo, className);
		if(declSpecifier.getParent() != null) {
			for(UMLAnnotation annotation : annotations(declSpecifier.getParent(), declSpecifier, sourceFolder)) {
				operation.addAnnotation(annotation);
			}
		}
		operation.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
		operation.setStatic(declSpecifier.getStorageClass() == IASTDeclSpecifier.sc_static);
		operation.setInline(declSpecifier.isInline());
		distributeComments(comments, locationInfo, operation.getComments());
		if(declarator instanceof ICPPASTFunctionDeclarator cppFunctionDeclarator) {
			operation.setConst(cppFunctionDeclarator.isConst());
			operation.setPureVirtual(cppFunctionDeclarator.isPureVirtual());
		}

		UMLType returnType = UMLType.extractReturnTypeObject(sourceFolder, filePath, fileContent, declSpecifier, declarator);
		if(returnType != null) {
			operation.addParameter(new UMLParameter("return", returnType, "return", false));
		}
		else {
			operation.setConstructor(true);
		}

		if(declarator instanceof IASTStandardFunctionDeclarator standardDeclarator) {
			int index = 0;
			for(IASTParameterDeclaration parameter : standardDeclarator.getParameters()) {
				String parameterDeclaratorName = VariableDeclaration.declaratorName(parameter.getDeclarator()).toString();
				if(parameterDeclaratorName.isBlank() && voidParameter(parameter) && standardDeclarator.getParameters().length == 1) {
					continue;
				}
				String parameterName = extractParameterName(parameter, index);
				UMLType parameterType = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, parameter.getDeclSpecifier(), parameter.getDeclarator(), 0);
				UMLParameter umlParameter = new UMLParameter(parameterName, parameterType, "in", false);
				VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, parameter, parameter.getDeclSpecifier(), operation, new LinkedHashMap<>(), fileContent);
				variableDeclaration.setParameter(true);
				umlParameter.setVariableDeclaration(variableDeclaration);
				operation.addParameter(umlParameter);
				index++;
			}
			/*if(standardDeclarator.takesVarArgs()) {
				UMLType varargsType = UMLType.extractTypeObject("Object");
				varargsType.setVarargs();
				operation.addParameter(new UMLParameter("varargs", varargsType, "in", true));
			}*/
		}
		addTemplateParameters(operation, templateParameters, sourceFolder);
		if(declarator instanceof ICPPASTFunctionDeclarator cppFunctionDeclarator) {
			IASTTypeId trailingReturnType = cppFunctionDeclarator.getTrailingReturnType();
			if(trailingReturnType != null) {
				Map<String, Set<VariableDeclaration>> activeVariableDeclarations = new HashMap<String, Set<VariableDeclaration>>();;
				for(VariableDeclaration v : operation.getParameterDeclarationList()) {
					if(activeVariableDeclarations.containsKey(v.getVariableName())) {
						activeVariableDeclarations.get(v.getVariableName()).add(v);
					}
					else {
						Set<VariableDeclaration> set = new HashSet<VariableDeclaration>();
						set.add(v);
						activeVariableDeclarations.put(v.getVariableName(), set);
					}
				}
				AbstractExpression expression = new AbstractExpression(sourceFolder, filePath, trailingReturnType, CodeElementType.TRAILING_RETURN_TYPE, operation, activeVariableDeclarations, fileContent);
				operation.setTrailingReturnType(expression);
			}
		}

		//int start = declSpecifier.getFileLocation().getNodeOffset();
		//int end = declarator.getFileLocation().getNodeOffset() + declarator.getFileLocation().getNodeLength();
		operation.setActualSignature(declarator.getRawSignature());
		return operation;
	}

	private UMLOperation processFunctionDefinition(IASTFunctionDefinition functionDefinition, String className, String sourceFolder, UMLAbstractClass parentContainer, Visibility currentVisibility, List<UMLComment> comments, ICPPASTTemplateParameter[] templateParameters) {
		IASTFunctionDeclarator declarator = functionDefinition.getDeclarator();
		IASTName functionName = declarator.getName();
		String operationName = functionName.toString();
		if(functionName instanceof ICPPASTConversionName conversionName) {
			IASTTypeId typeId = conversionName.getTypeId();
			if(typeId != null) {
				IASTDeclSpecifier specifier = typeId.getDeclSpecifier();
				operationName = specifier.toString();
			}
		}
		LocationInfo locationInfo = withEmptyMacros(new LocationInfo(sourceFolder, filePath, functionDefinition, CodeElementType.METHOD_DECLARATION, fileContent));
		//a test case of Catch2 is named after the name of its test case, which identifies it in Catch2, i.e., Insert in TEST_CASE("Insert", "[document]") {...},
		//and SCENARIO("Insert") is the test case named Scenario: Insert
		if(operationName.equals(CATCH2_TEST_CASE_FUNCTION)) {
			Matcher testCase = CATCH2_TEST_CASE.matcher(fileContent);
			testCase.region(fileContent.lastIndexOf('\n', locationInfo.getStartOffset()) + 1, fileContent.length());
			if(testCase.lookingAt()) {
				operationName = testCase.group(1).equals("SCENARIO") ? "Scenario: " + testCase.group(2) : testCase.group(2);
			}
		}
		UMLOperation operation = new UMLOperation(operationName, locationInfo, className);
		for(UMLAnnotation annotation : annotations(functionDefinition, functionDefinition.getDeclSpecifier(), sourceFolder)) {
			operation.addAnnotation(annotation);
		}
		operation.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
		operation.setStatic(functionDefinition.getDeclSpecifier().getStorageClass() == IASTDeclSpecifier.sc_static);
		operation.setInline(functionDefinition.getDeclSpecifier().isInline());
		if(functionDefinition.getDeclSpecifier() instanceof ICPPASTDeclSpecifier cppDeclSpecifier) {
			operation.setExplicit(cppDeclSpecifier.isExplicit());
		}
		distributeComments(comments, locationInfo, operation.getComments());
		if(declarator instanceof ICPPASTFunctionDeclarator cppFunctionDeclarator) {
			operation.setConst(cppFunctionDeclarator.isConst());
			operation.setPureVirtual(cppFunctionDeclarator.isPureVirtual());
		}

		UMLType returnType = UMLType.extractReturnTypeObject(sourceFolder, filePath, fileContent, functionDefinition.getDeclSpecifier(), declarator);
		if(returnType != null) {
			operation.addParameter(new UMLParameter("return", returnType, "return", false));
		}
		else {
			operation.setConstructor(true);
		}

		if(declarator instanceof IASTStandardFunctionDeclarator standardDeclarator && knrDefinition(filePath, standardDeclarator)) {
			addKnrParameters(standardDeclarator, sourceFolder, operation);
		}
		else if(declarator instanceof IASTStandardFunctionDeclarator standardDeclarator) {
			int index = 0;
			for(IASTParameterDeclaration parameter : standardDeclarator.getParameters()) {
				String parameterDeclaratorName = VariableDeclaration.declaratorName(parameter.getDeclarator()).toString();
				if(parameterDeclaratorName.isBlank() && voidParameter(parameter) && standardDeclarator.getParameters().length == 1) {
					continue;
				}
				String parameterName = extractParameterName(parameter, index);
				UMLType parameterType = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, parameter.getDeclSpecifier(), parameter.getDeclarator(), 0);
				UMLParameter umlParameter = new UMLParameter(parameterName, parameterType, "in", false);
				VariableDeclaration variableDeclaration = new VariableDeclaration(sourceFolder, filePath, parameter, parameter.getDeclSpecifier(), operation, new LinkedHashMap<>(), fileContent);
				variableDeclaration.setParameter(true);
				umlParameter.setVariableDeclaration(variableDeclaration);
				operation.addParameter(umlParameter);
				index++;
			}
			/*if(standardDeclarator.takesVarArgs()) {
				UMLType varargsType = UMLType.extractTypeObject("Object");
				varargsType.setVarargs();
				operation.addParameter(new UMLParameter("varargs", varargsType, "in", true));
			}*/
		}
		addTemplateParameters(operation, templateParameters, sourceFolder);

		String actualSignature = functionDefinition.getRawSignature().contains("{") ? functionDefinition.getRawSignature().substring(0, functionDefinition.getRawSignature().indexOf("{") + 1) : functionDefinition.getRawSignature();
		operation.setActualSignature(actualSignature);
		//the body with the statements of the branches that are not taken, i.e., of a function definition in #ifdef CONFIG_X without CONFIG_X
		IASTFunctionDefinition bodyDefinition = functionDefinition;
		if(functionDefinition.getTranslationUnit() == conditionalBodySource && functionDefinition.getFileLocation() != null) {
			bodyDefinition = conditionalBodies.getOrDefault(functionDefinition.getFileLocation().getNodeOffset(), functionDefinition);
		}
		IASTStatement body = bodyDefinition.getBody();
		if(body instanceof IASTCompoundStatement compoundStatement) {
			CppOperationBody operationBody = new CppOperationBody(sourceFolder, filePath, compoundStatement, operation, parentContainer.getAttributes(), fileContent);
			operation.setBody(operationBody);
			if(bodyDefinition instanceof ICPPASTFunctionWithTryBlock withTryBlock) {
				ICPPASTCatchHandler[] catchHandlers = withTryBlock.getCatchHandlers();
				for(ICPPASTCatchHandler catchHandler : catchHandlers) {
					operationBody.addCatchHandlerToFunction(sourceFolder, filePath, catchHandler, fileContent);
				}
			}
			for(IASTSimpleDeclaration simpleDeclaration : operationBody.getNestedSimpleDeclarations()) {
				processSimpleDeclaration(simpleDeclaration, className + "." + functionName.toString(), sourceFolder, parentContainer, currentVisibility, comments, templateParameters, Collections.emptyList());
			}
			//clear after processing to avoid keeping AST nodes in memory
			operationBody.getNestedSimpleDeclarations().clear();
			if(declarator instanceof ICPPASTFunctionDeclarator cppFunctionDeclarator) {
				IASTTypeId trailingReturnType = cppFunctionDeclarator.getTrailingReturnType();
				if(trailingReturnType != null) {
					AbstractExpression expression = new AbstractExpression(sourceFolder, filePath, trailingReturnType, CodeElementType.TRAILING_RETURN_TYPE, operation, operationBody.getActiveVariableDeclarations(), fileContent);
					operation.setTrailingReturnType(expression);
				}
			}
		}
		if(functionDefinition instanceof ICPPASTFunctionDefinition cppFunctionDefinition) {
			if(cppFunctionDefinition.isDeleted()) {
				operation.setDeleteClause(true);
			}
			if(cppFunctionDefinition.isDefaulted()) {
				operation.setDefaultClause(true);
			}
			ICPPASTConstructorChainInitializer[] initializers = cppFunctionDefinition.getMemberInitializers();
			for (ICPPASTConstructorChainInitializer initializer : initializers) {
				// The name of the member or base class being initialized
				IASTName memberName = initializer.getMemberInitializerId();
				boolean found = false;
				for(UMLParameter parameter : operation.getParameters()) {
					if(parameter.getName().equals(memberName.toString())) {
						AbstractExpression expression = new AbstractExpression(sourceFolder, filePath, initializer, CodeElementType.VARIABLE_DECLARATION_INITIALIZER, operation, operation.getBody().getActiveVariableDeclarations(), fileContent);
						parameter.getVariableDeclaration().setInitializer(expression);
						found = true;
						break;
					}
				}
				if(!found) {
					UMLAttribute attr = parentContainer.attributeWithName(memberName.toString());
					if(attr != null) {
						AbstractExpression expression = new AbstractExpression(sourceFolder, filePath, initializer, CodeElementType.VARIABLE_DECLARATION_INITIALIZER, operation, operation.getBody().getActiveVariableDeclarations(), fileContent);
						Set<VariableDeclaration> candidates = new LinkedHashSet<>();
						for(UMLParameter parameter : operation.getParameters()) {
							if(expression.getAllVariables().contains(parameter.getName())) {
								candidates.add(parameter.getVariableDeclaration());
							}
						}
						if(candidates.size() == 1) {
							candidates.iterator().next().setInitializer(expression);
						}
					}
					else {
						//this is a super constructor call
						AbstractExpression callEntry = new AbstractExpression(sourceFolder, filePath, initializer, CodeElementType.SUPER_TYPE_CALL_ENTRY, operation, operation.getBody().getActiveVariableDeclarations(), fileContent);
						if(parentContainer instanceof UMLClass)
							((UMLClass)parentContainer).addSuperTypeCallEntry(callEntry);
					}
				}
			}
		}
		if(operation.getBody() instanceof CppOperationBody operationBody) {
			//the variables in scope are needed only while building the body, the trailing return type and the constructor initializers
			operationBody.releaseActiveVariableDeclarations();
		}
		return operation;
	}

	private void processCppImport(IASTName name, IASTDeclaration declaration, String sourceFolder, UMLAbstractClass parentContainer, boolean onDemand) {
		if(name == null || name.toString().isBlank()) {
			return;
		}
		String importName = name.toString().replace("::", ".");
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, declaration, CodeElementType.IMPORT_DECLARATION, fileContent);
		preprocessor.addImport(parentContainer, new UMLImport(importName, onDemand, false, locationInfo), declaration);
	}

	//a concept is located from its concept keyword, which CDT leaves out of the concept, i.e., concept C = true; in template<typename T> concept C = true;
	private void processConceptDefinition(ICPPASTConceptDefinition conceptDefinition, String packageName, String sourceFolder, UMLAbstractClass parentContainer,
			Visibility currentVisibility, List<UMLComment> comments, ICPPASTTemplateParameter[] templateParameters) {
		IASTName name = conceptDefinition.getName();
		IASTFileLocation fileLocation = conceptDefinition.getFileLocation();
		if(name == null || name.toString().isBlank() || fileLocation == null || !conceptDefinition.isPartOfTranslationUnitFile()) {
			return;
		}
		int end = fileLocation.getNodeOffset() + fileLocation.getNodeLength();
		int start = fileContent.lastIndexOf("concept", fileLocation.getNodeOffset());
		if(start < 0) {
			start = fileLocation.getNodeOffset();
		}
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, start, end - start, end, CodeElementType.FIELD_DECLARATION, fileContent);
		UMLType type = UMLType.syntheticType("concept", PathFileUtils.getLang(filePath));
		UMLAttribute umlAttribute = new UMLAttribute(name.toString(), type, locationInfo, packageName);
		umlAttribute.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
		VariableDeclaration variableDeclaration = new VariableDeclaration(filePath, name, type, locationInfo);
		if(conceptDefinition.getExpression() != null) {
			variableDeclaration.setInitializer(new AbstractExpression(sourceFolder, filePath, conceptDefinition.getExpression(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER, umlAttribute, new LinkedHashMap<>(), fileContent));
		}
		variableDeclaration.setAttribute(true);
		umlAttribute.setVariableDeclaration(variableDeclaration);
		addTemplateParameters(umlAttribute, templateParameters, sourceFolder);
		preprocessor.addAttribute(parentContainer, umlAttribute, conceptDefinition);
		distributeComments(comments, locationInfo, umlAttribute.getComments());
	}

	private void processCppAliasDeclaration(CPPASTAliasDeclaration aliasDeclaration, String sourceFolder, UMLAbstractClass parentContainer, Visibility currentVisibility, ICPPASTTemplateParameter[] templateParameters) {
		if(!(parentContainer instanceof UMLClass umlClass)) {
			return;
		}
		UMLTypeAlias umlTypeAlias = createCppTypeAlias(aliasDeclaration, sourceFolder);
		if(umlTypeAlias == null) {
			return;
		}
		umlTypeAlias.setVisibility(currentVisibility != null ? currentVisibility : Visibility.PUBLIC);
		addTemplateParameters(umlTypeAlias, templateParameters, sourceFolder);
		preprocessor.addTypeAlias(umlClass, umlTypeAlias, aliasDeclaration);
	}

	private UMLTypeAlias createCppTypeAlias(CPPASTAliasDeclaration aliasDeclaration, String sourceFolder) {
		IASTName alias = aliasDeclaration.getAlias();
		IASTTypeId mappingTypeId = aliasDeclaration.getMappingTypeId();
		if(alias == null || alias.toString().isBlank() || mappingTypeId == null) {
			return null;
		}
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, aliasDeclaration, CodeElementType.TYPE_ALIAS, fileContent);
		UMLType rightType = null;
		if(mappingTypeId.getDeclSpecifier() != null) {
			rightType = UMLType.extractTypeObject(sourceFolder, filePath, fileContent, mappingTypeId);
		}
		//if structured extraction can’t model that perfectly, the fallback stores something based on the raw text
		if(rightType == null) {
			LocationInfo typeLocationInfo = new LocationInfo(sourceFolder, filePath, mappingTypeId, CodeElementType.TYPE, fileContent);
			rightType = UMLType.namedType(UMLType.cleanTypeText(mappingTypeId.getRawSignature()), typeLocationInfo, PathFileUtils.getLang(filePath));
		}
		return new UMLTypeAlias(alias.toString(), rightType, locationInfo);
	}

	private void addTemplateParameters(TypeParameterProvider provider, ICPPASTTemplateParameter[] templateParameters, String sourceFolder) {
		if(templateParameters == null || templateParameters.length == 0) {
			return;
		}
		for(ICPPASTTemplateParameter parameter : templateParameters) {
			UMLTypeParameter umlTypeParameter = createTemplateParameter(parameter, sourceFolder);
			if(umlTypeParameter != null) {
				provider.addTypeParameter(umlTypeParameter);
			}
		}
	}

	// Skip unnamed template parameters, such as template <int> class Buffer {};
	private UMLTypeParameter createTemplateParameter(ICPPASTTemplateParameter parameter, String sourceFolder) {
		String name = null;
		// A normal type parameter: typename/class T
		if(parameter instanceof ICPPASTSimpleTypeTemplateParameter typeParameter && typeParameter.getName() != null) {
			name = typeParameter.getName().toString();
		}
		// A non-type template parameter: int N
		else if(parameter instanceof ICPPASTParameterDeclaration nonTypeParameter && nonTypeParameter.getDeclarator() != null && nonTypeParameter.getDeclarator().getName() != null) {
			name = nonTypeParameter.getDeclarator().getName().toString();
		}
		// A template-template parameter: template <typename> class Container
		else if(parameter instanceof ICPPASTTemplatedTypeTemplateParameter templateTemplateParameter && templateTemplateParameter.getName() != null) {
			name = templateTemplateParameter.getName().toString();
		}
		// Unnamed parameters have no UMLTypeParameter name to store.
		if(name == null || name.isBlank()) {
			return null;
		}
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, parameter, CodeElementType.TYPE_PARAMETER, fileContent);
		return new UMLTypeParameter(name, locationInfo);
	}

	//a function definition of C code whose parameters are only names, i.e., f(a, b) in int f(a, b) int a; char *b; { ... } or f(c) in f(c) { ... },
	//which the C++ parser parses as unnamed parameters whose types are the names
	public static boolean knrDefinition(String filePath, IASTStandardFunctionDeclarator declarator) {
		if(!keywordNames(filePath) || !(declarator.getParent() instanceof IASTFunctionDefinition) || declarator.getParameters().length == 0) {
			return false;
		}
		List<String> names = new ArrayList<>();
		for(IASTParameterDeclaration parameter : declarator.getParameters()) {
			IASTName name = knrParameterName(parameter);
			if(name == null) {
				return false;
			}
			names.add(name.toString());
		}
		//the parameters written as names, and not the types of parameters whose names are macros defined as empty, i.e., (voidpf opaque) with #define voidpf
		return declarator.getRawSignature().replaceAll("\\s+", "").endsWith("(" + String.join(",", names) + ")");
	}

	public static IASTName knrParameterName(IASTParameterDeclaration parameter) {
		IASTDeclarator declarator = parameter.getDeclarator();
		if(parameter.getDeclSpecifier() instanceof IASTNamedTypeSpecifier named && named.getStorageClass() == IASTDeclSpecifier.sc_unspecified && !named.isConst() && !named.isVolatile()
				&& !(named.getName() instanceof ICPPASTQualifiedName) && !(named.getName() instanceof ICPPASTTemplateId)
				&& declarator != null && !(declarator instanceof IASTArrayDeclarator) && !(declarator instanceof IASTFunctionDeclarator) && !(declarator instanceof IASTFieldDeclarator) && declarator.getPointerOperators().length == 0
				&& declarator.getNestedDeclarator() == null && declarator.getInitializer() == null && declarator.getName().toString().isEmpty()) {
			return named.getName();
		}
		return null;
	}

	//the parameters of a K&R function definition, with the types of their declarations after the names, or int when the declarations do not declare them
	private void addKnrParameters(IASTStandardFunctionDeclarator declarator, String sourceFolder, UMLOperation operation) {
		List<IASTSimpleDeclaration> declarations = knrDeclarations.getOrDefault(declarator.getFileLocation().getNodeOffset(), List.of());
		for(IASTParameterDeclaration parameter : declarator.getParameters()) {
			IASTName name = knrParameterName(parameter);
			IASTSimpleDeclaration declaration = null;
			IASTDeclarator parameterDeclarator = null;
			for(IASTSimpleDeclaration simpleDeclaration : declarations) {
				for(IASTDeclarator candidate : simpleDeclaration.getDeclarators()) {
					IASTDeclarator innermost = candidate;
					while(innermost.getNestedDeclarator() != null) {
						innermost = innermost.getNestedDeclarator();
					}
					if(parameterDeclarator == null && innermost.getName().toString().equals(name.toString())) {
						declaration = simpleDeclaration;
						parameterDeclarator = candidate;
					}
				}
			}
			VariableDeclaration variableDeclaration = parameterDeclarator != null ?
					new VariableDeclaration(sourceFolder, filePath, declaration.getDeclarators().length == 1 ? declaration : parameterDeclarator, name.toString(),
							declaration.getDeclSpecifier(), parameterDeclarator, operation, fileContent) :
					new VariableDeclaration(sourceFolder, filePath, name, name.toString(), null, null, operation, fileContent);
			variableDeclaration.setParameter(true);
			UMLParameter umlParameter = new UMLParameter(name.toString(), variableDeclaration.getType(), "in", false);
			umlParameter.setVariableDeclaration(variableDeclaration);
			operation.addParameter(umlParameter);
		}
	}

	//the void of an empty parameter list, i.e., (void), also when the parameters are the argument of a prototype macro, i.e., f OF((void)),
	//whose raw text is the text of the macro call
	private static boolean voidParameter(IASTParameterDeclaration parameter) {
		if(parameter.getDeclSpecifier() instanceof IASTSimpleDeclSpecifier simple && simple.getType() == IASTSimpleDeclSpecifier.t_void) {
			IASTDeclarator declarator = parameter.getDeclarator();
			return declarator.getPointerOperators().length == 0 && !(declarator instanceof IASTArrayDeclarator) && declarator.getNestedDeclarator() == null;
		}
		return UMLType.cleanTypeText(parameter.getDeclSpecifier().getRawSignature()).equals("void");
	}

	public static String extractParameterName(IASTParameterDeclaration parameter, int index) {
		IASTDeclarator declarator = parameter.getDeclarator();
		if(declarator != null && declarator.getName() != null) {
			String name = VariableDeclaration.declaratorName(declarator).toString();
			if(!name.isBlank()) {
				return name;
			}
		}
		return "arg" + index;
	}

	private String moduleName(String path) {
		String fileName = Paths.get(path).getFileName().toString();
		int dot = fileName.lastIndexOf('.');
		if(dot > 0) {
			fileName = fileName.substring(0, dot);
		}
		return fileName;
	}

	private String extractCppSourceFolder() {
		return UMLAdapterUtil.extractFileFolder(filePath);
	}
}
