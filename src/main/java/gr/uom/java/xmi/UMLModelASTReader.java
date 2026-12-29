package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.antlr.v4.runtime.Token;
import org.eclipse.jdt.core.dom.AST;
import org.eclipse.jdt.core.dom.ASTParser;
import org.jetbrains.kotlin.cli.CompilerConfigurationCreationKt;
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles;
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment;
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer;
import org.jetbrains.kotlin.com.intellij.psi.PsiFileFactory;
import org.jetbrains.kotlin.com.intellij.psi.impl.PsiFileFactoryImpl;
import org.jetbrains.kotlin.config.CompilerConfiguration;

import org.refactoringminer.util.PathFileUtils;

import com.caoccao.javet.swc4j.Swc4j;

import extension.base.Utf16CharStream;
import extension.base.lang.python.PythonLexer;

public class UMLModelASTReader {
	private static final Pattern FIXTURE_MARKUP = Pattern.compile(
			"</?(?:warning|weak_warning|error|info|caret|selection|fold|ref|symbolName|lineMarker|TYPO|inject)(?:\\s+[^<>]*)?>");
	private UMLModel umlModel;

	public UMLModelASTReader(Map<String, String> fileContents, Set<String> repositoryDirectories, boolean astDiff) {
		this.umlModel = new UMLModel(repositoryDirectories);
		processFileContents(fileContents, astDiff);
	}

	public UMLModel getUmlModel() {
		return this.umlModel;
	}

	//the byte order mark at the start of a file is replaced with a space, which keeps the offsets, as the parsers of these languages do not skip it
	//before a directive or declaration that must start its line: #if of C# (EditorXR f72cd0bb TransformTool.cs) and #include or #ifdef of C/C++,
	//whose code is dropped, and package of Kotlin, whose classes lose their package; the parser of TypeScript skips it without counting it in its positions,
	//while the parsers of Java and Python skip it and count it
	private static String byteOrderMarkAsSpace(String fileContent) {
		return fileContent != null && fileContent.startsWith("\uFEFF") ? " " + fileContent.substring(1) : fileContent;
	}

	private void processFileContents(Map<String, String> fileContents, boolean astDiff) {
		// create a single ASTParser instance for all Java files (performance)
		boolean hasJavaFiles = fileContents.keySet().stream()
				.anyMatch(PathFileUtils::isJavaFile);
		ASTParser parser = hasJavaFiles ? ASTParser.newParser(AST.getJLSLatest()) : null;
		// create a single environment instance for all Kotlin files (performance)
		boolean hasKotlinFiles = fileContents.keySet().stream()
				.anyMatch(PathFileUtils::isKotlinFile);
		PsiFileFactoryImpl factory = null;
		if(hasKotlinFiles) {
			KotlinCoreEnvironment environment = KotlinCoreEnvironment.createForProduction(
					Disposer.newDisposable(),
					CompilerConfigurationCreationKt.create(CompilerConfiguration.Companion),
					EnvironmentConfigFiles.JVM_CONFIG_FILES
					);
			factory = (PsiFileFactoryImpl) PsiFileFactory.getInstance(environment.getProject());
		}
		// create a single instance, as it calls Swc4jLibLoader().load()
		boolean hasTSFiles = fileContents.keySet().stream()
				.anyMatch(PathFileUtils::isTypeScriptFile);
		Swc4j swc4j = hasTSFiles ? new Swc4j() : null;
		for(String filePath : fileContents.keySet()) {
			//a separate model, so that a skipped file leaves no part of it in the model of the commit
			UMLModel fileModel = new UMLModel(Set.of());
			try {
				processFile(fileModel, filePath, fileContents.get(filePath), astDiff, parser, factory, swc4j);
			}
			catch(Exception e) {
				//the other files of the commit are still processed (Issue #1281)
				System.err.println("Skipped " + filePath + " because of an error while processing it: " + errorSummary(e));
				continue;
			}
			umlModel.addFileModel(fileModel);
		}
		resolveIncludedModules();
	}

	//the error in one line with the place in our code, i.e., java.lang.NullPointerException: Cannot invoke "String.lines()" because "fileContent" is null (CSharpFileProcessor.java:49)
	private static String errorSummary(Exception e) {
		String error = e.toString().lines().map(String::strip).collect(Collectors.joining(" "));
		return Arrays.stream(e.getStackTrace())
				.filter(frame -> frame.getClassName().startsWith("gr.uom.java.xmi.") || frame.getClassName().startsWith("extension."))
				.findFirst()
				.map(frame -> error + " (" + frame.getFileName() + ":" + frame.getLineNumber() + ")")
				.orElse(error);
	}

	//the markup is in the code of the file, i.e., yield <warning descr="Expected yield type 'str'">42</warning>, and not in a string, i.e., "<info>--tree</info>" (poetry af8f92a3)
	private static boolean isTestFixture(String fileContent) {
		Matcher matcher = FIXTURE_MARKUP.matcher(fileContent);
		if(matcher.find()) {
			PythonLexer lexer = new PythonLexer(new Utf16CharStream(fileContent));
			lexer.removeErrorListeners();
			for(Token token : lexer.getAllTokens()) {
				if(token.getType() == PythonLexer.LESS && matcher.region(token.getStartIndex(), fileContent.length()).lookingAt()) {
					return true;
				}
			}
		}
		return false;
	}

	private static void processFile(UMLModel fileModel, String filePath, String fileContent, boolean astDiff, ASTParser parser, PsiFileFactoryImpl factory, Swc4j swc4j) throws Exception {
		if(PathFileUtils.isJavaFile(filePath)) {
			if(JavaFileProcessor.isGenerated(fileContent)) {
				return;
			}
			JavaFileProcessor processor = new JavaFileProcessor(fileModel);
			processor.processJavaFile(filePath, fileContent, astDiff, parser);
		}
		else if(PathFileUtils.isPythonFile(filePath)) {
			if(isTestFixture(fileContent)) {
				return;
			}
			PythonFileProcessor processor = new PythonFileProcessor(fileModel);
			processor.processPythonFile(filePath, fileContent, astDiff);
		}
		else if(PathFileUtils.isKotlinFile(filePath)) {
			KotlinFileProcessor processor = new KotlinFileProcessor(fileModel);
			processor.processKotlinFile(filePath, byteOrderMarkAsSpace(fileContent), astDiff, factory);
		}
		else if(PathFileUtils.isTypeScriptFile(filePath)) {
			//skip minified, generated and vendored JavaScript files
			if(TypeScriptFileProcessor.isGeneratedOrVendored(filePath, fileContent)) {
				return;
			}
			TypeScriptFileProcessor processor = new TypeScriptFileProcessor(fileModel);
			processor.processTypeScriptFile(filePath, byteOrderMarkAsSpace(fileContent), astDiff, swc4j);
		}
		else if(PathFileUtils.isCppFile(filePath) || PathFileUtils.isCFile(filePath)) {
			CppFileProcessor processor = new CppFileProcessor(fileModel);
			processor.processCppFile(filePath, byteOrderMarkAsSpace(fileContent), astDiff);
		}
		else if(PathFileUtils.isCSharpFile(filePath)) {
			String content = byteOrderMarkAsSpace(fileContent);
			if(CSharpFileProcessor.isGenerated(content)) {
				return;
			}
			CSharpFileProcessor processor = new CSharpFileProcessor(fileModel);
			processor.processCSharpFile(filePath, content, astDiff);
		}
		else if(PathFileUtils.isRustFile(filePath)) {
			RustFileProcessor processor = new RustFileProcessor(fileModel);
			processor.processRustFile(filePath, byteOrderMarkAsSpace(fileContent), astDiff);
		}
	}

	//the C/C++ files of the model included by each C/C++ file, i.e., hal_rvv_1p0/sincos.hpp included by hal/riscv-rvv/hal_rvv_1p0/polar_to_cart.hpp
	private void resolveIncludedModules() {
		Map<String, List<UMLClass>> modulesByFileName = new HashMap<>();
		for(UMLClass umlClass : umlModel.getClassList()) {
			String sourceFile = umlClass.getSourceFile();
			if(umlClass.isModule() && (PathFileUtils.isCppFile(sourceFile) || PathFileUtils.isCFile(sourceFile))) {
				modulesByFileName.computeIfAbsent(sourceFile.substring(sourceFile.lastIndexOf("/") + 1), k -> new ArrayList<>()).add(umlClass);
			}
		}
		for(List<UMLClass> modules : modulesByFileName.values()) {
			for(UMLClass module : modules) {
				for(UMLPreprocessorStatement statement : module.getPreprocessorStatements()) {
					if(statement.getType() == UMLPreprocessorStatement.Directive.INCLUDE && statement.getName().isPresent()) {
						String includedPath = statement.getName().get();
						List<UMLClass> included = new ArrayList<>();
						for(UMLClass candidate : modulesByFileName.getOrDefault(includedPath.substring(includedPath.lastIndexOf("/") + 1), List.of())) {
							if(candidate != module && (candidate.getSourceFile().equals(includedPath) || candidate.getSourceFile().endsWith("/" + includedPath))) {
								included.add(candidate);
							}
						}
						//an include matching several files of the model is ambiguous without the include paths
						if(included.size() == 1) {
							module.addIncludedModule(included.get(0));
						}
					}
				}
			}
		}
	}

}
