package gr.uom.java.xmi;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.refactoringminer.astDiff.utils.RustTreeGenerator;

import extension.base.lang.rust.RustParser;
import extension.base.lang.rust.RustSyntaxNode;
import extension.base.lang.rust.SyntaxKind;
import extension.base.lang.rust.ast.RustAst;
import extension.base.lang.rust.ast.RustAst.AssocItem;
import extension.base.lang.rust.ast.RustAst.AstNode;
import extension.base.lang.rust.ast.RustAst.Attr;
import extension.base.lang.rust.ast.RustAst.DocComment;
import extension.base.lang.rust.ast.RustAst.ExternItem;
import extension.base.lang.rust.ast.RustAst.GenericParam;
import extension.base.lang.rust.ast.RustAst.HasAttrs;
import extension.base.lang.rust.ast.RustAst.HasGenericParams;
import extension.base.lang.rust.ast.RustAst.HasModuleItem;
import extension.base.lang.rust.ast.RustAst.HasVisibility;
import extension.base.lang.rust.ast.RustAst.Item;
import extension.base.lang.rust.ast.RustAst.Meta;
import extension.base.lang.rust.ast.RustAst.Type;
import extension.umladapter.UMLAdapterUtil;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;
import gr.uom.java.xmi.decomposition.RustMacroArguments;
import gr.uom.java.xmi.decomposition.RustMacroArm;
import gr.uom.java.xmi.decomposition.RustOperationBody;
import gr.uom.java.xmi.decomposition.RustVisitor;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

//the declarations of a Rust file (step 2 of the Rust model spike): the module classes of the file and its inline modules (D4),
//structs, enums, unions and traits, impl blocks folded into their type or a part of it (D1), functions, fields, constants, type aliases and uses
public class RustFileProcessor {
	private final UMLModel umlModel;
	private String filePath;
	private String sourceFolder;
	private String fileContent;
	private List<UMLComment> fileComments;
	private RustModulePath modulePath;
	//the types declared in the file by qualified name, into which the impl blocks of the file are folded, more than one for the #[cfg] variants of a type
	private final Map<String, List<UMLClass>> typesOfFile = new HashMap<>();
	//the parts of the types declared in other files, one per type, holding the impl blocks of the file for the type
	private final Map<String, UMLClass> partsOfFile = new LinkedHashMap<>();
	private final List<PendingImpl> impls = new ArrayList<>();
	//the code of the file compiled under a condition
	private final List<Condition> conditions = new ArrayList<>();
	//the #[cfg] of the statements in the functions of the file
	private final List<UMLPreprocessorStatement> preprocessorStatements = new ArrayList<>();
	//the macro calls that define a function, by the function they define, i.e., rgtest!(r16, |dir: Dir| { … });
	private final Map<RustSyntaxNode, RustAst.MacroCall> macroFunctions = new IdentityHashMap<>();

	//a module of the file: the file itself or an inline module, with its package, module class and imports
	private record Module(String packageName, UMLClass moduleClass, List<UMLImport> imports) {}

	private record PendingImpl(RustAst.Impl impl, Module module) {}

	//the declarations of the file that have comments
	private final List<CommentOwner> commentOwners = new ArrayList<>();

	//the [start, end) of a declaration with the comments and attributes before it, i.e., of /// docs #[inline] fn f() { … }, and the list of its comments
	private record CommentOwner(int start, int end, boolean function, List<UMLComment> comments) {}

	//the [start, end) of the item with an attribute #[cfg(unix)], or of the macro call holding items, i.e., #[cfg_rt!] for cfg_rt! { … }
	private record Condition(int start, int end, String branch) {}

	private static final String MODULE_CLASS_NAME = "__module__";
	private static final String MACRO_RULES = "macro_rules!";

	public RustFileProcessor(UMLModel umlModel) {
		this.umlModel = umlModel;
	}

	//the functions declared in code, i.e., commented-out code, or null when the code is not Rust
	public static List<UMLOperation> parseOperations(String filePath, String code) {
		RustParser.Parse parse = RustParser.parse(code);
		if(!parse.errors.isEmpty()) {
			return null;
		}
		UMLModel model = new UMLModel(Set.of());
		new RustFileProcessor(model).processRustFile(filePath, code, parse, false);
		List<UMLOperation> operations = new ArrayList<>();
		for(UMLClass umlClass : model.getClassList()) {
			operations.addAll(umlClass.getOperations());
		}
		return operations;
	}

	public void processRustFile(String filePath, String fileContent, boolean astDiff) {
		processRustFile(filePath, fileContent, RustParser.parse(fileContent), astDiff);
	}

	private void processRustFile(String filePath, String fileContent, RustParser.Parse parse, boolean astDiff) {
		this.filePath = filePath;
		this.fileContent = fileContent;
		this.sourceFolder = UMLAdapterUtil.extractSourceFolder(filePath);
		this.modulePath = RustModulePath.of(filePath);
		if(astDiff) {
			umlModel.getTreeContextMap().put(filePath, RustTreeGenerator.generate(fileContent, parse));
		}
		this.fileComments = comments(parse.root);
		int classesBefore = umlModel.getClassList().size();
		umlModel.getCommentMap().put(filePath, fileComments);
		RustAst.SourceFile sourceFile = RustAst.cast(parse.root, RustAst.SourceFile.class);
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, 0, fileContent.length(), fileContent.length(), CodeElementType.TYPE_DECLARATION, fileContent);
		processModule(sourceFile, null, modulePath.getPackageName(), locationInfo);
		//the body of a function of an impl can declare other impls, which are added to the list
		for(int i = 0; i < impls.size(); i++) {
			processImpl(impls.get(i).impl(), impls.get(i).module());
		}
		for(UMLClass part : partsOfFile.values()) {
			umlModel.addClass(part);
		}
		distributeComments();
		List<UMLClass> classes = umlModel.getClassList().subList(classesBefore, umlModel.getClassList().size());
		if(!conditions.isEmpty()) {
			identifyVariants(classes);
		}
		distributePreprocessorStatements(classes);
	}

	private void addCommentOwner(RustSyntaxNode declaration, List<UMLComment> comments) {
		CommentOwner owner = new CommentOwner(declaration.start(), declaration.end(), declaration.kind() == SyntaxKind.FN, comments);
		commentOwners.add(owner);
		//a function takes all the comments of its body, also those of the functions declared in it, before its body is processed, whose statements become the parents of the comments
		if(owner.function()) {
			fileComments.stream().filter(comment -> isIn(comment, owner)).forEach(comments::add);
		}
	}

	//a comment belongs to the smallest declaration having it, before it, in it or after it on the same line, i.e., // bytes of size: usize, // bytes;
	private void distributeComments() {
		for(UMLComment comment : fileComments) {
			CommentOwner smallest = null;
			for(CommentOwner owner : commentOwners) {
				if(isIn(comment, owner) && (smallest == null || owner.end() - owner.start() < smallest.end() - smallest.start())) {
					smallest = owner;
				}
			}
			if(smallest != null && !smallest.function()) {
				smallest.comments().add(comment);
			}
		}
	}

	private boolean isIn(UMLComment comment, CommentOwner owner) {
		int start = comment.getLocationInfo().getStartOffset();
		int codeEnd = endOfCodeBefore(start);
		boolean endsLine = codeEnd <= owner.end() && owner.end() <= start;
		return owner.start() <= start && (comment.getLocationInfo().getEndOffset() <= owner.end() || endsLine);
	}

	//where the code before a comment on the same line ends, without the comma after it, i.e., after usize in size: usize, // bytes
	private int endOfCodeBefore(int commentStart) {
		int end = commentStart;
		while(end > 0 && (fileContent.charAt(end - 1) == ' ' || fileContent.charAt(end - 1) == '\t')) {
			end--;
		}
		return end > 0 && fileContent.charAt(end - 1) == ',' ? end - 1 : end;
	}

	//the attribute of a statement belongs to the class of the function having it in its body, and the directives outside the functions to their module
	private void distributePreprocessorStatements(List<UMLClass> classes) {
		preprocessorStatements.sort(Comparator.comparingInt(statement -> statement.getLocationInfo().getStartOffset()));
		for(UMLPreprocessorStatement statement : preprocessorStatements) {
			UMLClass module = null;
			for(UMLClass umlClass : classes) {
				for(UMLOperation operation : umlClass.getOperations()) {
					if(operation.getLocationInfo().subsumes(statement.getLocationInfo())) {
						statement.setEnclosingFunction(operation);
						umlClass.addPreprocessorStatement(statement);
					}
				}
				if(umlClass.isModule() && umlClass.getLocationInfo().subsumes(statement.getLocationInfo()) &&
						(module == null || module.getLocationInfo().subsumes(umlClass.getLocationInfo()))) {
					module = umlClass;
				}
			}
			if(statement.getEnclosingOperation() == null && module != null) {
				module.addPreprocessorStatement(statement);
			}
		}
	}

	//the attributes in the body of a function, i.e., #[cfg(unix)] of a let, block, match arm or argument, and the macros defined in it;
	//the attributes of the items declared in it are annotations
	private void addPreprocessorStatements(RustSyntaxNode node) {
		for(RustSyntaxNode child : node.children()) {
			if(child.isToken()) {
				continue;
			}
			AstNode ast = RustAst.cast(child);
			if(ast instanceof Attr attr) {
				UMLPreprocessorStatement statement = directive(attr, node);
				if(statement != null) {
					preprocessorStatements.add(statement);
				}
			}
			else if(ast instanceof RustAst.MacroRules macroRules) {
				UMLPreprocessorStatement statement = macroDefinition(macroRules);
				if(statement != null) {
					preprocessorStatements.add(statement);
				}
			}
			else if(!(ast instanceof Item) || ast instanceof RustAst.MacroCall || ast instanceof RustAst.Use || ast instanceof RustAst.Const || ast instanceof RustAst.Static) {
				addPreprocessorStatements(child);
			}
		}
		if(node.kind() == SyntaxKind.MACRO_CALL) {
			RustMacroArguments arguments = RustMacroArguments.of(node, fileContent);
			if(arguments != null) {
				arguments.arguments().forEach(this::addPreprocessorStatements);
			}
			RustMacroArm.of(node, fileContent).forEach(arm -> addPreprocessorStatements(arm.body()));
		}
	}

	//the types, functions, constants and fields declared under more than one condition, i.e., fn open() {…} with #[cfg(unix)] and with #[cfg(windows)],
	//identified by their conditions, as the C/C++ and C# variants in the branches of an #if (D9)
	private void identifyVariants(List<UMLClass> classes) {
		identifyVariants(classes, UMLClass::getName, UMLClass::setPreprocessorBranch);
		for(UMLClass umlClass : classes) {
			identifyVariantOperations(umlClass.getOperations());
			identifyVariants(umlClass.getAttributes(), UMLAttribute::getName, UMLAttribute::setPreprocessorBranch);
			identifyVariants(umlClass.getEnumConstants(), UMLAttribute::getName, UMLAttribute::setPreprocessorBranch);
			//the members under a condition, variants or not, whose conditions pair the variants of the other version
			umlClass.getAttributes().forEach(attribute -> attribute.setEnclosingPreprocessorBranch(branch(attribute)));
			umlClass.getEnumConstants().forEach(attribute -> attribute.setEnclosingPreprocessorBranch(branch(attribute)));
		}
	}

	//the functions of a type or module, and those nested in their bodies
	private void identifyVariantOperations(List<UMLOperation> operations) {
		identifyVariants(operations, operation -> List.of(operation.getName(), operation.getTypeParameters().size(), operation.getParameterTypeList()),
				UMLOperation::setPreprocessorBranch);
		for(UMLOperation operation : operations) {
			operation.setEnclosingPreprocessorBranch(branch(operation));
			identifyVariantOperations(operation.getNestedOperations());
		}
	}

	private <T extends LocationInfoProvider> void identifyVariants(List<T> elements, Function<T, Object> identity, BiConsumer<T, String> setBranch) {
		Map<Object, List<T>> elementsByIdentity = new LinkedHashMap<>();
		for(T element : elements) {
			elementsByIdentity.computeIfAbsent(identity.apply(element), k -> new ArrayList<>()).add(element);
		}
		for(List<T> sameIdentity : elementsByIdentity.values()) {
			if(sameIdentity.stream().map(this::branch).distinct().count() > 1) {
				sameIdentity.forEach(element -> setBranch.accept(element, branch(element)));
			}
		}
	}

	private String branch(LocationInfoProvider element) {
		return branch(element.getLocationInfo().getStartOffset());
	}

	//the conditions of the code at the offset, from the outermost one, i.e., #[cfg(unix)] > #[cfg(feature = "x")], or null
	private String branch(int offset) {
		String branch = conditions.stream().filter(condition -> condition.start() <= offset && offset < condition.end())
				.sorted(Comparator.comparingInt(Condition::start).thenComparing(Condition::end, Comparator.reverseOrder()))
				.map(Condition::branch).collect(Collectors.joining(" > "));
		return branch.isEmpty() ? null : branch;
	}

	private void addConditions(HasAttrs item) {
		for(Attr attr : item.attrs()) {
			addCondition(item, attr);
		}
	}

	private void addCondition(HasAttrs item, Attr attr) {
		if(attr.meta() instanceof RustAst.CfgMeta cfg) {
			addCondition(((AstNode)item).syntax(), canonicalText(cfg.syntax()));
		}
	}

	//the attributes of a macro call holding items, and the call itself, since a macro can add a condition to them, i.e., cfg_rt! { fn current() {…} }
	private void addConditions(RustAst.MacroCall macroCall, boolean hasItems) {
		if(hasItems && macroCall.path() != null) {
			addConditions(macroCall);
			String condition = canonicalText(macroCall.path().syntax()) + "!";
			addCondition(macroCall.syntax(), condition);
			//a function defined by a macro call is the function of the call
			if(!macroFunctions.containsValue(macroCall)) {
				UMLPreprocessorStatement statement = new UMLPreprocessorStatement(location(macroCall, CodeElementType.PREPROCESSOR_DIRECTIVE), UMLPreprocessorStatement.Directive.CFG, condition);
				statement.setBlockText(text(macroCall.syntax()));
				preprocessorStatements.add(statement);
			}
		}
	}

	private void addCondition(RustSyntaxNode node, String condition) {
		conditions.add(new Condition(node.start(), node.end(), PreprocessorBranch.ATTRIBUTE_START + condition + "]"));
	}

	//the module class of a module, with the items of the module, and the modules nested in it; it is named __module__ in the package of the module,
	//as a Python module class, i.e., crate.a.__module__ for crate.a, since a class named crate.a would be the outer class of the types crate.a.S of the module,
	//whose moves a rename of the module would then imply
	//the attributes and doc comments of an inline module are its outer ones, i.e., #[cfg(test)] of mod tests, and its inner ones
	private void processModule(HasModuleItem owner, RustAst.Module inlineModule, String packageName, LocationInfo locationInfo) {
		List<UMLImport> imports = new ArrayList<>();
		String moduleName = MODULE_CLASS_NAME;
		UMLClass moduleClass = new UMLClass(packageName, moduleName, locationInfo, true, imports);
		moduleClass.setModule(true);
		moduleClass.setStatic(true);
		moduleClass.setVisibility(Visibility.PUBLIC);
		moduleClass.setActualSignature(moduleName);
		Module module = new Module(packageName, moduleClass, imports);
		addCommentOwner(inlineModule != null ? inlineModule.syntax() : ((RustAst.Node)owner).syntax(), moduleClass.getComments());
		//the inner attributes and doc comments of the module, i.e., #![allow(dead_code)] and //! docs at the top of a file
		HasAttrs attrs = (HasAttrs)owner;
		if(inlineModule != null) {
			for(UMLAnnotation annotation : annotations(inlineModule, false)) {
				moduleClass.addAnnotation(annotation);
			}
		}
		for(UMLAnnotation annotation : annotations(attrs, true)) {
			moduleClass.addAnnotation(annotation);
		}
		UMLJavadoc javadoc = inlineModule != null ? javadoc(inlineModule, false) : null;
		if(javadoc == null) {
			javadoc = javadoc(attrs, true);
		}
		if(javadoc != null) {
			moduleClass.setJavadoc(javadoc);
		}
		List<Item> items = items(owner.items());
		for(Item item : items) {
			if(item instanceof RustAst.Use use) {
				processUse(use, module);
			}
			else if(item instanceof RustAst.ExternCrate externCrate && externCrate.nameRef() != null) {
				UMLImport umlImport = new UMLImport(text(externCrate.nameRef().syntax()), false, false, location(externCrate, CodeElementType.IMPORT_DECLARATION));
				if(externCrate.rename() != null) {
					umlImport.setAlias(renameText(externCrate.rename()));
				}
				imports.add(umlImport);
			}
		}
		for(Item item : items) {
			processItem(item, module);
			processDirectives(item, module);
		}
		processMacroCalls(items, module, location(((AstNode)owner).syntax(), CodeElementType.BLOCK));
		umlModel.addClass(moduleClass);
	}

	//the items, with those written in a macro call in place of the call, i.e., the module async_fd of cfg_net_unix! { mod async_fd; }, since a macro is not expanded (D7)
	private List<Item> items(List<Item> items) {
		List<Item> result = new ArrayList<>();
		for(Item item : items) {
			if(item instanceof RustAst.MacroCall macroCall) {
				List<Item> itemsOfCall = items(RustMacroArguments.items(macroCall, fileContent));
				if(itemsOfCall.isEmpty()) {
					result.add(macroCall);
				}
				else if(RustMacroArguments.itemNodes(macroCall, fileContent).isEmpty()) {
					macroFunctions.put(((AstNode)itemsOfCall.get(0)).syntax(), macroCall);
				}
				addConditions(macroCall, !itemsOfCall.isEmpty());
				result.addAll(itemsOfCall);
			}
			else {
				result.add(item);
			}
		}
		return result;
	}

	private List<AssocItem> assocItems(List<AssocItem> items) {
		List<AssocItem> result = new ArrayList<>();
		for(AssocItem item : items) {
			if(item instanceof RustAst.MacroCall macroCall) {
				List<AssocItem> itemsOfCall = assocItems(RustMacroArguments.assocItems(macroCall, fileContent));
				addConditions(macroCall, !itemsOfCall.isEmpty());
				result.addAll(itemsOfCall);
			}
			else {
				result.add(item);
			}
		}
		return result;
	}

	//the macro calls that do not hold items, i.e., assert_value!(Foo: Send); or static_commands!(no_op, "Do nothing"), are the statements of the module, as for Python
	private void processMacroCalls(List<Item> items, Module module, LocationInfo locationInfo) {
		List<RustSyntaxNode> macroCalls = items.stream().filter(RustAst.MacroCall.class::isInstance).map(item -> ((RustAst.MacroCall)item).syntax()).toList();
		if(!macroCalls.isEmpty()) {
			UMLClass moduleClass = module.moduleClass();
			ModuleContainer container = new ModuleContainer(moduleClass.getLocationInfo(), moduleClass.getName());
			container.addStatements(new RustOperationBody(sourceFolder, filePath, macroCalls, container, locationInfo, fileContent).getCompositeStatement().getStatements());
			moduleClass.setContainer(container);
		}
	}

	//the items that are not declarations, as the preprocessor statements of C/C++: the module of another file, i.e., mod walk;, is an include,
	//and macro_rules! ready { … } a definition, with their #[cfg(unix)], and that of a use, an extern crate and a macro call
	private void processDirectives(Item item, Module module) {
		UMLPreprocessorStatement statement = null;
		if(item instanceof RustAst.Module fileModule && fileModule.itemList() == null && fileModule.name() != null) {
			String name = name(fileModule.name());
			statement = new UMLPreprocessorStatement(location(fileModule, CodeElementType.PREPROCESSOR_DIRECTIVE), UMLPreprocessorStatement.Directive.INCLUDE, null,
					module.packageName().isEmpty() ? name : module.packageName() + "." + name);
		}
		else if(item instanceof RustAst.MacroRules macroRules) {
			statement = macroDefinition(macroRules);
		}
		if(statement != null || item instanceof RustAst.Use || item instanceof RustAst.ExternCrate || item instanceof RustAst.MacroCall) {
			for(Attr attr : ((HasAttrs)item).attrs()) {
				UMLPreprocessorStatement directive = directive(attr, item.syntax());
				if(directive != null) {
					preprocessorStatements.add(directive);
				}
			}
		}
		if(statement != null) {
			preprocessorStatements.add(statement);
		}
	}

	//null for a definition without a name or rules, i.e., an incomplete one
	private UMLPreprocessorStatement macroDefinition(RustAst.MacroRules macroRules) {
		return macroRules.name() == null || macroRules.tokenTree() == null ? null :
			new UMLPreprocessorStatement(location(macroRules, CodeElementType.PREPROCESSOR_DIRECTIVE), UMLPreprocessorStatement.Directive.DEFINE,
					canonicalText(macroRules.tokenTree().syntax()), name(macroRules.name()));
	}

	//the attribute of the node, with the text of the node as the code it controls: #[cfg(unix)] is a condition, and another attribute, i.e., #[allow(deprecated)],
	//#[path = "a.rs"] and #[macro_use], is an instruction to the compiler, as a #pragma; null for an incomplete attribute
	private UMLPreprocessorStatement directive(Attr attr, RustSyntaxNode node) {
		if(attr.meta() == null) {
			return null;
		}
		RustSyntaxNode predicate = attr.meta() instanceof RustAst.CfgMeta cfg && cfg.cfgPredicate() != null ? cfg.cfgPredicate().syntax() : null;
		UMLPreprocessorStatement statement = new UMLPreprocessorStatement(location(attr, CodeElementType.PREPROCESSOR_DIRECTIVE),
				predicate != null ? UMLPreprocessorStatement.Directive.CFG : UMLPreprocessorStatement.Directive.PRAGMA,
				canonicalText(predicate != null ? predicate : ((AstNode)attr.meta()).syntax()));
		statement.setBlockText(fileContent.substring(attr.syntax().start(), node.end()));
		return statement;
	}

	private void processItem(Item item, Module module) {
		UMLClass moduleClass = module.moduleClass();
		if(item instanceof RustAst.Fn fn) {
			moduleClass.addOperation(processFunction(fn, moduleClass.getName(), null, visibility(fn), true, module));
		}
		else if(item instanceof RustAst.Struct || item instanceof RustAst.Union || item instanceof RustAst.Enum || item instanceof RustAst.Trait) {
			processType(item, module, true, this::addTopLevelType);
		}
		else if(item instanceof RustAst.Impl impl) {
			impls.add(new PendingImpl(impl, module));
		}
		else if(item instanceof RustAst.Const constant) {
			moduleClass.addAttribute(processConstant(constant, constant.ty(), moduleClass, visibility(constant), true));
		}
		else if(item instanceof RustAst.Static staticItem) {
			moduleClass.addAttribute(processConstant(staticItem, staticItem.ty(), moduleClass, visibility(staticItem), staticItem.mutToken() == null));
		}
		else if(item instanceof RustAst.TypeAlias typeAlias) {
			moduleClass.addTypeAlias(processTypeAlias(typeAlias, module.packageName(), visibility(typeAlias)));
		}
		else if(item instanceof RustAst.Module inlineModule && inlineModule.itemList() != null && inlineModule.name() != null) {
			String name = name(inlineModule.name());
			String packageName = module.packageName().isEmpty() ? name : module.packageName() + "." + name;
			processModule(inlineModule.itemList(), inlineModule, packageName, location(inlineModule, CodeElementType.TYPE_DECLARATION));
		}
		else if(item instanceof RustAst.ExternBlock externBlock && externBlock.externItemList() != null) {
			addConditions(externBlock);
			for(ExternItem externItem : externBlock.externItemList().externItems()) {
				if(externItem instanceof RustAst.Fn fn) {
					moduleClass.addOperation(processFunction(fn, moduleClass.getName(), null, visibility(fn), true, module));
				}
				else if(externItem instanceof RustAst.Static staticItem) {
					moduleClass.addAttribute(processConstant(staticItem, staticItem.ty(), moduleClass, visibility(staticItem), staticItem.mutToken() == null));
				}
			}
		}
		//uses and extern crates are the imports of the module
	}

	//a struct, union, enum or trait, registered as a type of the file, or as a nested class of the function declaring it
	private UMLClass processType(Item item, Module module, boolean topLevel, Consumer<UMLClass> register) {
		if(item instanceof RustAst.Struct struct) {
			return processStruct(struct, module, topLevel, register);
		}
		else if(item instanceof RustAst.Union union) {
			UMLClass umlClass = createType(union, module, CodeElementType.TYPE_DECLARATION, topLevel, register);
			umlClass.setUnion(true);
			if(union.recordFieldList() != null) {
				processRecordFields(union.recordFieldList(), umlClass);
			}
			return umlClass;
		}
		else if(item instanceof RustAst.Enum enumItem) {
			return processEnum(enumItem, module, topLevel, register);
		}
		else if(item instanceof RustAst.Trait trait) {
			return processTrait(trait, module, topLevel, register);
		}
		return null;
	}

	private void addTopLevelType(UMLClass umlClass) {
		typesOfFile.computeIfAbsent(umlClass.getName(), k -> new ArrayList<>()).add(umlClass);
		umlModel.addClass(umlClass);
	}

	private UMLClass createType(RustAst.Node item, Module module, CodeElementType codeElementType, boolean topLevel, Consumer<UMLClass> register) {
		HasAttrs attrs = (HasAttrs)item;
		String name = name(((RustAst.HasName)item).name());
		UMLClass umlClass = new UMLClass(module.packageName(), name, location(item, codeElementType), topLevel, module.imports());
		umlClass.setVisibility(visibility((HasVisibility)item));
		addCommentOwner(item.syntax(), umlClass.getComments());
		umlClass.setActualSignature(name);
		for(UMLAnnotation annotation : annotations(attrs, false)) {
			umlClass.addAnnotation(annotation);
		}
		UMLJavadoc javadoc = javadoc(attrs, false);
		if(javadoc != null) {
			umlClass.setJavadoc(javadoc);
		}
		if(item instanceof HasGenericParams generic) {
			for(UMLTypeParameter typeParameter : typeParameters(generic)) {
				umlClass.addTypeParameter(typeParameter);
			}
		}
		register.accept(umlClass);
		return umlClass;
	}

	//a struct with named fields, a tuple struct, whose fields are named 0, 1, ..., or a unit struct
	private UMLClass processStruct(RustAst.Struct struct, Module module, boolean topLevel, Consumer<UMLClass> register) {
		if(struct.name() == null) {
			return null;
		}
		UMLClass umlClass = createType(struct, module, CodeElementType.TYPE_DECLARATION, topLevel, register);
		umlClass.setStruct(true);
		if(struct.fieldList() instanceof RustAst.RecordFieldList recordFields) {
			processRecordFields(recordFields, umlClass);
		}
		else if(struct.fieldList() instanceof RustAst.TupleFieldList tupleFields) {
			processTupleFields(tupleFields, umlClass);
		}
		return umlClass;
	}

	private void processRecordFields(RustAst.RecordFieldList fields, UMLClass umlClass) {
		for(RustAst.RecordField field : fields.fields()) {
			if(field.name() != null) {
				umlClass.addAttribute(processField(field, name(field.name()), field.ty(), umlClass, visibility(field)));
			}
		}
	}

	private void processTupleFields(RustAst.TupleFieldList fields, UMLClass umlClass) {
		int index = 0;
		for(RustAst.TupleField field : fields.fields()) {
			umlClass.addAttribute(processField(field, String.valueOf(index++), field.ty(), umlClass, visibility(field)));
		}
	}

	private UMLAttribute processField(RustAst.Node field, String name, Type type, UMLClass umlClass, Visibility visibility) {
		LocationInfo locationInfo = location(field, CodeElementType.FIELD_DECLARATION);
		UMLType umlType = type(type);
		UMLAttribute attribute = new UMLAttribute(name, umlType, locationInfo, umlClass.getName());
		attribute.setVisibility(visibility);
		addCommentOwner(field.syntax(), attribute.getComments());
		List<UMLAnnotation> annotations = annotations((HasAttrs)field, false);
		UMLJavadoc javadoc = javadoc((HasAttrs)field, false);
		if(javadoc != null) {
			attribute.setJavadoc(javadoc);
		}
		VariableDeclaration declaration = new VariableDeclaration(filePath, name, umlType, locationInfo, umlClass.getLocationInfo().getEndOffset(), false, annotations, new ArrayList<>());
		declaration.setAttribute(true);
		attribute.setVariableDeclaration(declaration);
		return attribute;
	}

	//a const or static, a static attribute, final unless static mut
	private UMLAttribute processConstant(RustAst.Node item, Type type, UMLClass umlClass, Visibility visibility, boolean isFinal) {
		return processConstant(item, name(((RustAst.HasName)item).name()), type, umlClass, visibility, isFinal);
	}

	private UMLAttribute processConstant(RustAst.Node item, String name, Type type, UMLClass umlClass, Visibility visibility, boolean isFinal) {
		LocationInfo locationInfo = location(item, CodeElementType.FIELD_DECLARATION);
		UMLType umlType = type(type);
		UMLAttribute attribute = new UMLAttribute(name, umlType, locationInfo, umlClass.getName());
		attribute.setVisibility(visibility);
		addCommentOwner(item.syntax(), attribute.getComments());
		attribute.setStatic(true);
		attribute.setFinal(isFinal);
		UMLJavadoc javadoc = javadoc((HasAttrs)item, false);
		if(javadoc != null) {
			attribute.setJavadoc(javadoc);
		}
		VariableDeclaration declaration = new VariableDeclaration(filePath, name, umlType, locationInfo, umlClass.getLocationInfo().getEndOffset(), isFinal, annotations((HasAttrs)item, false), new ArrayList<>());
		declaration.setAttribute(true);
		attribute.setVariableDeclaration(declaration);
		RustAst.Expr initializer = item instanceof RustAst.Const constItem ? constItem.body() : item instanceof RustAst.Static staticItem ? staticItem.body() : null;
		if(initializer != null) {
			declaration.setInitializer(RustVisitor.expression(sourceFolder, filePath, initializer.syntax(), CodeElementType.VARIABLE_DECLARATION_INITIALIZER,
					attribute, new HashMap<>(), fileContent, null));
		}
		return attribute;
	}

	//an enum, whose unit and tuple variants are enum constants, with the types of a tuple variant and the value of a discriminant as arguments,
	//and whose record variants are nested classes E.B (decision D3)
	private UMLClass processEnum(RustAst.Enum enumItem, Module module, boolean topLevel, Consumer<UMLClass> register) {
		if(enumItem.name() == null) {
			return null;
		}
		UMLClass umlClass = createType(enumItem, module, CodeElementType.ENUM_DECLARATION, topLevel, register);
		umlClass.setEnum(true);
		if(enumItem.variantList() == null) {
			return umlClass;
		}
		for(RustAst.Variant variant : enumItem.variantList().variants()) {
			if(variant.name() == null) {
				continue;
			}
			String name = name(variant.name());
			if(variant.fieldList() instanceof RustAst.RecordFieldList recordFields) {
				UMLClass variantClass = new UMLClass(module.packageName(), umlClass.getNonQualifiedName() + "." + name, location(variant, CodeElementType.TYPE_DECLARATION), false, module.imports());
				variantClass.setStruct(true);
				variantClass.setVisibility(umlClass.getVisibility());
				addCommentOwner(variant.syntax(), variantClass.getComments());
				variantClass.setActualSignature(name);
				for(UMLAnnotation annotation : annotations(variant, false)) {
					variantClass.addAnnotation(annotation);
				}
				UMLJavadoc javadoc = javadoc(variant, false);
				if(javadoc != null) {
					variantClass.setJavadoc(javadoc);
				}
				processRecordFields(recordFields, variantClass);
				if(topLevel) {
					umlModel.addClass(variantClass);
				}
				else {
					register.accept(variantClass);
				}
				continue;
			}
			LocationInfo locationInfo = location(variant, CodeElementType.ENUM_CONSTANT_DECLARATION);
			UMLType enumType = UMLType.syntheticType(umlClass.getNonQualifiedName(), Constants.RUST);
			UMLEnumConstant constant = new UMLEnumConstant(name, enumType, locationInfo, umlClass.getName());
			constant.setVisibility(Visibility.PUBLIC);
			addCommentOwner(variant.syntax(), constant.getComments());
			constant.setStatic(true);
			constant.setFinal(true);
			if(variant.fieldList() instanceof RustAst.TupleFieldList tupleFields) {
				for(RustAst.TupleField field : tupleFields.fields()) {
					constant.addArgument(typeText(field.ty()));
				}
			}
			if(variant.constArg() != null) {
				constant.addArgument(canonicalText(variant.constArg().syntax()));
			}
			UMLJavadoc javadoc = javadoc(variant, false);
			if(javadoc != null) {
				constant.setJavadoc(javadoc);
			}
			VariableDeclaration declaration = new VariableDeclaration(filePath, name, enumType, locationInfo, umlClass.getLocationInfo().getEndOffset(), true, annotations(variant, false), new ArrayList<>());
			declaration.setEnumConstant(true);
			constant.setVariableDeclaration(declaration);
			umlClass.addEnumConstant(constant);
		}
		return umlClass;
	}

	//a trait, an interface whose supertraits are implemented interfaces, i.e., Display in trait Error: Debug + Display
	private UMLClass processTrait(RustAst.Trait trait, Module module, boolean topLevel, Consumer<UMLClass> register) {
		if(trait.name() == null) {
			return null;
		}
		UMLClass umlClass = createType(trait, module, CodeElementType.TYPE_DECLARATION, topLevel, register);
		umlClass.setInterface(true);
		if(trait.typeBoundList() != null) {
			for(RustAst.TypeBound bound : trait.typeBoundList().bounds()) {
				if(bound.ty() != null && bound.questionMarkToken() == null) {
					umlClass.addImplementedInterface(type(bound.ty()));
				}
			}
		}
		if(trait.assocItemList() != null) {
			processAssocItems(trait.assocItemList(), umlClass, null, Visibility.PUBLIC, umlClass.getName(), module);
		}
		return umlClass;
	}

	//an impl block, folded into its type when the type is declared in the file, or else into the part of the type in the file (decision D1);
	//the methods of a trait impl are named after the trait, i.e., Display::fmt, and the type implements the trait;
	//the methods of an impl for a type parameter or another type that is not a named type go to the module class,
	//named as Rust qualifies them, i.e., <T as Display>::fmt for impl<T: Debug> Display for T
	private void processImpl(RustAst.Impl impl, Module module) {
		Type selfType = impl.selfTy();
		Type traitType = impl.trait_();
		if(selfType == null || impl.assocItemList() == null) {
			return;
		}
		UMLImplBlock implBlock = implBlock(impl);
		Set<String> implTypeParameters = new HashSet<>();
		if(impl.genericParamList() != null) {
			for(GenericParam parameter : impl.genericParamList().genericParams()) {
				if(parameter instanceof RustAst.TypeParam typeParam && typeParam.name() != null) {
					implTypeParameters.add(name(typeParam.name()));
				}
			}
		}
		UMLClass owner = null;
		if(selfType instanceof RustAst.PathType pathType && pathType.path() != null) {
			List<String> segments = segments(pathType.path());
			if(!(segments.size() == 1 && implTypeParameters.contains(segments.get(0))) && !segments.isEmpty()) {
				String qualifiedName = resolve(segments, module);
				List<UMLClass> types = typesOfFile.get(qualifiedName);
				if(types != null) {
					owner = PreprocessorBranch.closestVariants(types, branch(impl.syntax().start()), this::branch).get(0);
				}
				else {
					owner = partsOfFile.computeIfAbsent(qualifiedName, k -> createPart(k, impl, module));
				}
			}
		}
		(owner != null ? owner : module.moduleClass()).addImplBlock(implBlock);
		Visibility defaultVisibility = traitType != null ? Visibility.PUBLIC : null;
		if(owner != null) {
			if(traitType != null) {
				owner.addImplementedInterface(type(traitType));
			}
			String qualifier = traitType != null ? lastSegmentText(traitType) : null;
			addCommentOwner(impl.syntax(), owner.getComments());
			processAssocItems(impl.assocItemList(), owner, qualifier, defaultVisibility, owner.getName(), module);
		}
		else {
			String qualifier = "<" + typeText(selfType) + (traitType != null ? " as " + typeText(traitType) : "") + ">";
			UMLClass moduleClass = module.moduleClass();
			processAssocItems(impl.assocItemList(), moduleClass, qualifier, defaultVisibility, moduleClass.getName(), module);
		}
	}

	//the block with its attributes, whose #[cfg] are conditions of its functions
	private UMLImplBlock implBlock(RustAst.Impl impl) {
		return new UMLImplBlock(location(impl, CodeElementType.TYPE_DECLARATION), type(impl.selfTy()), impl.trait_() != null ? type(impl.trait_()) : null, annotations(impl, false));
	}

	//the part of a type declared in another file, holding the impl blocks of this file for the type, located at its first impl block
	private UMLClass createPart(String qualifiedName, RustAst.Impl impl, Module module) {
		int dot = qualifiedName.lastIndexOf('.');
		String packageName = dot > 0 ? qualifiedName.substring(0, dot) : "";
		String name = qualifiedName.substring(dot + 1);
		UMLClass part = new UMLClass(packageName, name, location(impl, CodeElementType.TYPE_DECLARATION), true, module.imports());
		part.setVisibility(Visibility.PUBLIC);
		part.setActualSignature(name);
		return part;
	}

	//the functions, constants and associated types of a trait or impl block; the functions of a trait impl are named after the trait (qualifier),
	//and the constants and associated types of an impl in the module class too, i.e., <T as Area>::SIDES, apart from the items of the module
	private void processAssocItems(RustAst.AssocItemList items, UMLClass owner, String qualifier, Visibility defaultVisibility, String className, Module module) {
		boolean inTrait = owner.isInterface() && qualifier == null && defaultVisibility == Visibility.PUBLIC;
		String memberQualifier = owner.isModule() ? qualifier + "::" : "";
		for(AssocItem item : assocItems(items.assocItems())) {
			if(item instanceof RustAst.Fn fn && fn.name() != null) {
				Visibility visibility = defaultVisibility != null ? defaultVisibility : visibility(fn);
				UMLOperation operation = processFunction(fn, className, qualifier, visibility, false, module);
				if(inTrait) {
					if(fn.body() == null) {
						operation.setAbstract(true);
					}
					else {
						operation.setDefault(true);
					}
				}
				owner.addOperation(operation);
			}
			else if(item instanceof RustAst.Const constant && constant.name() != null) {
				owner.addAttribute(processConstant(constant, memberQualifier + name(constant.name()), constant.ty(), owner, defaultVisibility != null ? defaultVisibility : visibility(constant), true));
			}
			else if(item instanceof RustAst.TypeAlias typeAlias && typeAlias.name() != null) {
				owner.addTypeAlias(processTypeAlias(typeAlias, memberQualifier + name(typeAlias.name()), owner.getName(), defaultVisibility != null ? defaultVisibility : visibility(typeAlias)));
			}
		}
	}

	//a function or method: its self parameter, if any, is a modifier (&self, &mut self, self, mut self or self: Box<Self>), and without one it is static (D2)
	private UMLOperation processFunction(RustAst.Fn fn, String className, String qualifier, Visibility visibility, boolean free, Module module) {
		String name = name(fn.name());
		if(qualifier != null) {
			name = qualifier + "::" + name;
		}
		LocationInfo locationInfo = location(fn, CodeElementType.METHOD_DECLARATION);
		RustAst.MacroCall macroCall = macroFunctions.get(fn.syntax());
		if(macroCall != null) {
			//the function r16 defined by rgtest!(r16, |dir: Dir| { … }); has the location of the call
			locationInfo = location(macroCall, CodeElementType.METHOD_DECLARATION).withEndOffset(macroCall.tokenTree().syntax().end(), fileContent);
		}
		UMLOperation operation = new UMLOperation(name, locationInfo, className);
		operation.setVisibility(visibility);
		operation.setActualSignature(name);
		for(UMLAnnotation annotation : annotations(fn, false)) {
			operation.addAnnotation(annotation);
		}
		UMLJavadoc javadoc = javadoc(fn, false);
		if(javadoc != null) {
			operation.setJavadoc(javadoc);
		}
		for(RustSyntaxNode token : Arrays.asList(fn.defaultToken(), fn.constToken(), fn.asyncToken(), fn.genToken(), fn.unsafeToken(), fn.safeToken())) {
			if(token != null) {
				operation.addModifier(new UMLModifier(text(token), location(token, CodeElementType.MODIFIER)));
			}
		}
		if(fn.abi() != null) {
			operation.addModifier(new UMLModifier(canonicalText(fn.abi().syntax()), location(fn.abi(), CodeElementType.MODIFIER)));
		}
		for(UMLTypeParameter typeParameter : typeParameters(fn)) {
			operation.addTypeParameter(typeParameter);
		}
		int scopeEnd = locationInfo.getEndOffset();
		RustAst.ParamList parameters = fn.paramList();
		boolean hasSelf = false;
		if(parameters != null) {
			RustAst.SelfParam selfParam = parameters.selfParam();
			if(selfParam != null) {
				hasSelf = true;
				operation.addModifier(new UMLModifier(canonicalText(selfParam.syntax()), location(selfParam, CodeElementType.MODIFIER)));
			}
			for(RustAst.Param param : parameters.params()) {
				String parameterName = param.pat() instanceof RustAst.IdentPat identPat && identPat.name() != null ? name(identPat.name()) :
					(param.pat() != null ? canonicalText(param.pat().syntax()) : "...");
				boolean varargs = param.dotdotdotToken() != null;
				UMLType type = param.ty() != null ? type(param.ty()) : UMLType.syntheticType("...", Constants.RUST);
				UMLParameter parameter = new UMLParameter(parameterName, type, "in", varargs);
				boolean mutable = param.pat() instanceof RustAst.IdentPat identPat && identPat.mutToken() != null;
				VariableDeclaration declaration = new VariableDeclaration(filePath, parameterName, type, location(param, CodeElementType.SINGLE_VARIABLE_DECLARATION),
						scopeEnd, !mutable, annotations(param, false), new ArrayList<>());
				declaration.setParameter(true);
				parameter.setVariableDeclaration(declaration);
				operation.addParameter(parameter);
			}
		}
		if(fn.retType() != null && fn.retType().ty() != null) {
			operation.addParameter(new UMLParameter("return", type(fn.retType().ty()), "return", false));
		}
		operation.setStatic(!hasSelf);
		addCommentOwner(fn.syntax(), operation.getComments());
		if(fn.body() != null) {
			//most bodies have no attributes and macro definitions
			String bodyText = text(fn.body().syntax());
			if(bodyText.contains(PreprocessorBranch.ATTRIBUTE_START) || bodyText.contains(MACRO_RULES)) {
				addPreprocessorStatements(fn.body().syntax());
			}
			RustAst.Expr expression = bodyExpression(fn.body());
			if(expression != null) {
				Map<String, Set<VariableDeclaration>> activeParameters = new HashMap<>();
				for(VariableDeclaration parameter : operation.getParameterDeclarationList()) {
					activeParameters.computeIfAbsent(parameter.getVariableName(), k -> new HashSet<>()).add(parameter);
				}
				operation.setDefaultExpression(RustVisitor.expression(sourceFolder, filePath, expression.syntax(), CodeElementType.FUNCTION_INITIALIZER_EXPRESSION,
						operation, activeParameters, fileContent, (items, container) -> processNestedItems(items, container, module)));
			}
			else {
				RustOperationBody body = new RustOperationBody(sourceFolder, filePath, fn.body().syntax(), operation, new HashMap<>(), fileContent,
						(items, container) -> processNestedItems(items, container, module), CodeElementType.FUNCTION_INITIALIZER_EXPRESSION);
				operation.setBody(body);
				operation.setDefaultExpression(body.getTailExpression());
			}
		}
		return operation;
	}

	//the items declared in a function or closure body: functions are its nested operations, structs, unions, enums and traits its nested classes,
	//named as the types of the module, and the impls of these types are folded into them, type aliases its aliases and uses its nested imports;
	//an impl of another type is an impl of the module, as it holds outside the body too; the other items are not modelled yet
	private void processNestedItems(List<RustSyntaxNode> items, VariableDeclarationContainer container, Module enclosingModule) {
		Module module = processNestedUses(items, container, enclosingModule);
		Map<String, UMLClass> nestedTypes = new HashMap<>();
		Consumer<UMLClass> register = nestedClass -> addNestedClass(container, nestedClass);
		for(RustSyntaxNode node : items) {
			AstNode item = RustAst.cast(node);
			if(item instanceof RustAst.Fn fn && fn.name() != null) {
				addNestedOperation(container, processFunction(fn, nestedClassName(container), null, visibility(fn), true, module));
			}
			else if(item instanceof RustAst.Struct || item instanceof RustAst.Union || item instanceof RustAst.Enum || item instanceof RustAst.Trait) {
				UMLClass nestedClass = processType((Item)item, module, false, register);
				if(nestedClass != null) {
					nestedTypes.put(nestedClass.getNonQualifiedName(), nestedClass);
				}
			}
			else if(item instanceof RustAst.TypeAlias typeAlias && typeAlias.name() != null && function(container) instanceof UMLOperation operation) {
				operation.addTypeAlias(processTypeAlias(typeAlias, module.packageName(), visibility(typeAlias)));
			}
		}
		for(RustSyntaxNode node : items) {
			if(RustAst.cast(node) instanceof RustAst.Impl impl && impl.assocItemList() != null) {
				List<String> segments = impl.selfTy() instanceof RustAst.PathType pathType && pathType.path() != null ? segments(pathType.path()) : List.of();
				UMLClass owner = segments.size() == 1 ? nestedTypes.get(segments.get(0)) : null;
				if(owner != null) {
					owner.addImplBlock(implBlock(impl));
					Type traitType = impl.trait_();
					if(traitType != null) {
						owner.addImplementedInterface(type(traitType));
					}
					processAssocItems(impl.assocItemList(), owner, traitType != null ? lastSegmentText(traitType) : null, traitType != null ? Visibility.PUBLIC : null, owner.getName(), module);
				}
				else {
					impls.add(new PendingImpl(impl, module));
				}
			}
		}
	}

	//the uses of a body are the nested imports of its function, as for Python, and the imports of the items declared in the same block, before those of the module, which they shadow
	private Module processNestedUses(List<RustSyntaxNode> items, VariableDeclarationContainer container, Module module) {
		List<UMLImport> imports = new ArrayList<>(module.imports());
		Module block = new Module(module.packageName(), module.moduleClass(), imports);
		for(RustSyntaxNode node : items) {
			if(RustAst.cast(node) instanceof RustAst.Use use) {
				processUse(use, block);
			}
		}
		List<UMLImport> nestedImports = new ArrayList<>(imports.subList(module.imports().size(), imports.size()));
		if(nestedImports.isEmpty()) {
			return module;
		}
		if(function(container) instanceof UMLOperation operation) {
			nestedImports.forEach(operation::addNestedImport);
		}
		Collections.rotate(imports, nestedImports.size());
		return block;
	}

	//the function owning a closure, or the function itself
	private static VariableDeclarationContainer function(VariableDeclarationContainer container) {
		return container instanceof LambdaExpressionObject lambda && lambda.getOwner() != null ? lambda.getOwner() : container;
	}

	//the class of a nested function is its function, as for Python, i.e., geo.shapes.__module__.summarize for fn double in fn summarize,
	//and the function owning a closure for a function nested in the closure
	private static String nestedClassName(VariableDeclarationContainer container) {
		VariableDeclarationContainer function = function(container);
		return function.getClassName() + "." + function.getName();
	}

	private static void addNestedOperation(VariableDeclarationContainer container, UMLOperation nested) {
		if(container instanceof UMLOperation operation) {
			operation.addNestedOperation(nested);
		}
		else if(container instanceof LambdaExpressionObject lambda) {
			lambda.addNestedOperation(nested);
			if(lambda.getOwner() instanceof UMLOperation owner) {
				owner.addNestedOperation(nested);
			}
		}
	}

	private static void addNestedClass(VariableDeclarationContainer container, UMLClass nested) {
		if(container instanceof UMLOperation operation) {
			operation.addNestedClass(nested);
		}
		else if(container instanceof LambdaExpressionObject lambda) {
			lambda.addNestedClass(nested);
			if(lambda.getOwner() instanceof UMLOperation owner) {
				owner.addNestedClass(nested);
			}
		}
	}

	//the expression of a body that is only a tail expression, i.e., t.trim().to_string() of fn clean(t: &str) -> String { t.trim().to_string() }, which is the function's
	//expression, as for a Kotlin function fun clean(t: String) = t.trim(); a body that is only an if, match, block or loop is a body holding its composite, as for Kotlin's = when,
	//and the tail expression of a body with statements is the function's default expression with its body
	private RustAst.Expr bodyExpression(RustAst.BlockExpr body) {
		return body.statements().isEmpty() ? RustOperationBody.expressionTail(body, fileContent) : null;
	}

	private UMLTypeAlias processTypeAlias(RustAst.TypeAlias typeAlias, String packageName, Visibility visibility) {
		return processTypeAlias(typeAlias, name(typeAlias.name()), packageName, visibility);
	}

	private UMLTypeAlias processTypeAlias(RustAst.TypeAlias typeAlias, String name, String packageName, Visibility visibility) {
		UMLType rightType = typeAlias.ty() != null ? type(typeAlias.ty()) :
			typeAlias.typeBoundList() != null ? UMLType.extractTypeObject(sourceFolder, filePath, fileContent, typeAlias.typeBoundList()) : UMLType.syntheticType("", Constants.RUST);
		UMLTypeAlias umlTypeAlias = new UMLTypeAlias(name, rightType, location(typeAlias, CodeElementType.TYPE_ALIAS));
		umlTypeAlias.setPackageName(packageName);
		addCommentOwner(typeAlias.syntax(), umlTypeAlias.getComments());
		umlTypeAlias.setVisibility(visibility);
		for(UMLTypeParameter typeParameter : typeParameters(typeAlias)) {
			umlTypeAlias.addTypeParameter(typeParameter);
		}
		return umlTypeAlias;
	}

	//one import per leaf of the use tree, by its absolute path (crate, self and super resolved), i.e., crate.a.b and crate.a.c for use crate::a::{b, c};
	//a group's self imports the group's path, i.e., a for use a::{self}; * is an on-demand import; the location of an import is its leaf, i.e., b and c, as for TypeScript and Python
	private void processUse(RustAst.Use use, Module module) {
		if(use.useTree() != null) {
			processUseTree(use.useTree(), new ArrayList<>(), module);
		}
	}

	private void processUseTree(RustAst.UseTree tree, List<String> prefix, Module module) {
		List<String> segments = new ArrayList<>(prefix);
		if(tree.path() != null) {
			segments.addAll(segments(tree.path()));
		}
		if(tree.useTreeList() != null) {
			for(RustAst.UseTree child : tree.useTreeList().useTrees()) {
				processUseTree(child, segments, module);
			}
			return;
		}
		boolean onDemand = tree.starToken() != null;
		if(!onDemand && !segments.isEmpty() && segments.get(segments.size() - 1).equals("self") && segments.size() > 1) {
			segments.remove(segments.size() - 1);
		}
		if(segments.isEmpty()) {
			return;
		}
		UMLImport umlImport = new UMLImport(resolve(segments, module), onDemand, false, location(tree, CodeElementType.IMPORT_DECLARATION));
		if(tree.rename() != null) {
			umlImport.setAlias(renameText(tree.rename()));
		}
		module.imports().add(umlImport);
	}

	//the absolute dotted path of a path of a module: crate is the crate, self the module, super its parent, and the first segment of a path
	//is resolved by the imports of the module, i.e., crate.a.S for S of use crate::a::S; otherwise it is an item of the module or an external crate
	private String resolve(List<String> segments, Module module) {
		List<String> resolved = new ArrayList<>();
		int start = 0;
		String first = segments.get(0);
		if(first.equals("crate") || first.equals("$crate")) {
			addSegments(resolved, modulePath.getCrateName());
			start = 1;
		}
		else if(first.equals("self") || first.equals("super")) {
			List<String> current = new ArrayList<>();
			addSegments(current, module.packageName());
			while(start < segments.size() && (segments.get(start).equals("self") || segments.get(start).equals("super"))) {
				if(segments.get(start).equals("super") && !current.isEmpty()) {
					current.remove(current.size() - 1);
				}
				start++;
			}
			resolved.addAll(current);
		}
		else {
			UMLImport imported = null;
			for(UMLImport umlImport : module.imports()) {
				String importedName = umlImport.getAlias().orElse(umlImport.getName().substring(umlImport.getName().lastIndexOf('.') + 1));
				if(!umlImport.isOnDemand() && importedName.equals(first)) {
					imported = umlImport;
					break;
				}
			}
			if(imported != null) {
				addSegments(resolved, imported.getName());
				start = 1;
			}
			else if(segments.size() == 1) {
				//a name not imported is an item of the module, or of a glob import, which is not resolved
				addSegments(resolved, module.packageName());
			}
		}
		for(int i = start; i < segments.size(); i++) {
			resolved.add(segments.get(i));
		}
		return String.join(".", resolved);
	}

	private static void addSegments(List<String> segments, String dotted) {
		if(!dotted.isEmpty()) {
			for(String segment : dotted.split("\\.")) {
				segments.add(segment);
			}
		}
	}

	//the names of the segments of a path, without their generic arguments, i.e., a, b and C for a::b::C<T>
	private List<String> segments(RustAst.Path path) {
		List<String> segments = new ArrayList<>();
		for(RustAst.Path current = path; current != null; current = current.qualifier()) {
			RustAst.PathSegment segment = current.segment();
			if(segment == null) {
				break;
			}
			segments.add(0, segment.nameRef() != null ? text(segment.nameRef().syntax()) : canonicalText(segment.syntax()));
		}
		return segments;
	}

	//the last segment of the path of a trait, with its generic arguments, i.e., From<io.Error> for std::convert::From<io::Error>
	private String lastSegmentText(Type type) {
		if(type instanceof RustAst.PathType pathType && pathType.path() != null && pathType.path().segment() != null) {
			return canonicalText(pathType.path().segment().syntax()).replace("::", ".");
		}
		return typeText(type);
	}

	private List<UMLTypeParameter> typeParameters(HasGenericParams generic) {
		List<UMLTypeParameter> typeParameters = new ArrayList<>();
		Map<String, UMLTypeParameter> byName = new HashMap<>();
		if(generic.genericParamList() != null) {
			for(GenericParam parameter : generic.genericParamList().genericParams()) {
				UMLTypeParameter typeParameter = null;
				if(parameter instanceof RustAst.TypeParam typeParam && typeParam.name() != null) {
					typeParameter = new UMLTypeParameter(name(typeParam.name()), location(typeParam, CodeElementType.TYPE_PARAMETER));
					addBounds(typeParameter, typeParam.typeBoundList());
				}
				else if(parameter instanceof RustAst.LifetimeParam lifetimeParam && lifetimeParam.lifetime() != null) {
					typeParameter = new UMLTypeParameter(text(lifetimeParam.lifetime().syntax()), location(lifetimeParam, CodeElementType.TYPE_PARAMETER));
					addBounds(typeParameter, lifetimeParam.typeBoundList());
				}
				else if(parameter instanceof RustAst.ConstParam constParam && constParam.name() != null) {
					typeParameter = new UMLTypeParameter(name(constParam.name()), location(constParam, CodeElementType.TYPE_PARAMETER));
					if(constParam.ty() != null) {
						typeParameter.addTypeBound(type(constParam.ty()));
					}
				}
				if(typeParameter != null) {
					typeParameters.add(typeParameter);
					byName.put(typeParameter.getName(), typeParameter);
				}
			}
		}
		//the bounds of a where clause on a type parameter are bounds of the parameter, i.e., T: Clone in fn f<T>() where T: Clone
		if(generic.whereClause() != null) {
			for(RustAst.WherePred predicate : generic.whereClause().predicates()) {
				String bounded = predicate.ty() != null ? typeText(predicate.ty()) : (predicate.lifetime() != null ? text(predicate.lifetime().syntax()) : null);
				UMLTypeParameter typeParameter = bounded != null ? byName.get(bounded) : null;
				if(typeParameter != null) {
					addBounds(typeParameter, predicate.typeBoundList());
				}
			}
		}
		return typeParameters;
	}

	private void addBounds(UMLTypeParameter typeParameter, RustAst.TypeBoundList bounds) {
		if(bounds == null) {
			return;
		}
		for(RustAst.TypeBound bound : bounds.bounds()) {
			if(bound.ty() != null || bound.lifetime() != null) {
				typeParameter.addTypeBound(UMLType.extractTypeObject(sourceFolder, filePath, fileContent, bound));
			}
		}
	}

	//the attributes of an item as annotations named by their path, i.e., derive, cfg, test and tokio::test; inner attributes (#![...]) belong to the module
	private List<UMLAnnotation> annotations(HasAttrs item, boolean inner) {
		List<UMLAnnotation> annotations = new ArrayList<>();
		for(Attr attr : item.attrs()) {
			if((attr.exclToken() != null) != inner) {
				continue;
			}
			addCondition(item, attr);
			String name = attributeName(attr.meta());
			if(name != null) {
				annotations.add(annotation(name, attr));
			}
		}
		return annotations;
	}

	private UMLAnnotation annotation(String name, Attr attr) {
		LocationInfo locationInfo = location(attr, CodeElementType.ANNOTATION);
		Meta meta = attr.meta();
		while(meta instanceof RustAst.UnsafeMeta unsafeMeta) {
			meta = unsafeMeta.meta();
		}
		List<RustSyntaxNode> arguments = attributeArguments(meta);
		Map<String, AbstractExpression> memberValuePairs = new LinkedHashMap<>();
		for(RustSyntaxNode argument : arguments) {
			if(RustAst.cast(argument) instanceof RustAst.BinExpr pair && pair.opToken() != null && pair.opToken().kind() == SyntaxKind.EQ && pair.lhs() != null && pair.rhs() != null) {
				memberValuePairs.put(canonicalText(pair.lhs().syntax()), annotationValue(pair.rhs().syntax(), CodeElementType.NORMAL_ANNOTATION_MEMBER_VALUE_PAIR));
			}
		}
		if(!arguments.isEmpty() && memberValuePairs.size() == arguments.size()) {
			return new UMLAnnotation(name, locationInfo, memberValuePairs, List.of());
		}
		return new UMLAnnotation(name, locationInfo, Map.of(), arguments.stream().map(argument -> annotationValue(argument, CodeElementType.SINGLE_MEMBER_ANNOTATION_VALUE)).toList());
	}

	private AbstractExpression annotationValue(RustSyntaxNode node, CodeElementType codeElementType) {
		return RustVisitor.expression(sourceFolder, filePath, node, codeElementType, null, new HashMap<>(), fileContent, null);
	}

	//the value of #[doc = "a"], the condition of #[cfg(unix)], the condition and attributes of #[cfg_attr(unix, derive(A))], and the arguments of #[derive(Debug, Clone)],
	//or all of them as one when they are not expressions, i.e., #[serde(type = "a")]
	private List<RustSyntaxNode> attributeArguments(Meta meta) {
		if(meta instanceof RustAst.KeyValueMeta keyValueMeta && keyValueMeta.expr() != null) {
			return List.of(keyValueMeta.expr().syntax());
		}
		else if(meta instanceof RustAst.CfgMeta cfg && cfg.cfgPredicate() != null) {
			return List.of(cfg.cfgPredicate().syntax());
		}
		else if(meta instanceof RustAst.CfgAttrMeta cfgAttr && cfgAttr.cfgPredicate() != null) {
			List<RustSyntaxNode> arguments = new ArrayList<>(List.of(cfgAttr.cfgPredicate().syntax()));
			cfgAttr.metas().forEach(conditional -> arguments.add(conditional.syntax()));
			return arguments;
		}
		else if(meta instanceof RustAst.TokenTreeMeta tokenTreeMeta && tokenTreeMeta.tokenTree() != null) {
			RustMacroArguments arguments = RustMacroArguments.of(tokenTreeMeta.syntax(), fileContent);
			return arguments != null && arguments.open() != null && arguments.repeat() == null && arguments.guard() == null ? arguments.arguments() : List.of(tokenTreeMeta.tokenTree().syntax());
		}
		return List.of();
	}

	private String attributeName(Meta meta) {
		if(meta instanceof RustAst.PathMeta pathMeta && pathMeta.path() != null) {
			return canonicalText(pathMeta.path().syntax());
		}
		else if(meta instanceof RustAst.TokenTreeMeta tokenTreeMeta && tokenTreeMeta.path() != null) {
			return canonicalText(tokenTreeMeta.path().syntax());
		}
		else if(meta instanceof RustAst.KeyValueMeta keyValueMeta && keyValueMeta.path() != null) {
			return canonicalText(keyValueMeta.path().syntax());
		}
		else if(meta instanceof RustAst.CfgMeta) {
			return "cfg";
		}
		else if(meta instanceof RustAst.CfgAttrMeta) {
			return "cfg_attr";
		}
		else if(meta instanceof RustAst.UnsafeMeta unsafeMeta) {
			return attributeName(unsafeMeta.meta());
		}
		return null;
	}

	//the doc comments of an item, outer (///, /** */) or inner (//!, /*! */), from the first to the last
	private UMLJavadoc javadoc(HasAttrs item, boolean inner) {
		RustSyntaxNode first = null;
		RustSyntaxNode last = null;
		for(DocComment docComment : item.docComments()) {
			if((docComment.innerDocCommentToken() != null) != inner) {
				continue;
			}
			if(first == null) {
				first = docComment.syntax();
			}
			last = docComment.syntax();
		}
		if(first == null) {
			return null;
		}
		int start = first.start();
		int end = last.end();
		LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, start, end - start, end, CodeElementType.JAVADOC, fileContent);
		return new UMLJavadoc(fileContent.substring(start, end), locationInfo);
	}

	//the comments of the file: // and /* */ comments, and the ///, //!, /** */ and /*! */ doc comments
	private List<UMLComment> comments(RustSyntaxNode root) {
		List<UMLComment> comments = new ArrayList<>();
		for(RustSyntaxNode token = root.firstToken(); token != null; token = token.nextToken()) {
			SyntaxKind kind = token.kind();
			if(kind == SyntaxKind.COMMENT || kind == SyntaxKind.OUTER_DOC_COMMENT || kind == SyntaxKind.INNER_DOC_COMMENT) {
				String text = text(token);
				CodeElementType type = text.startsWith("//") ? CodeElementType.LINE_COMMENT : CodeElementType.BLOCK_COMMENT;
				LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, token.start(), token.end() - token.start(), token.end(), type, fileContent);
				comments.add(new UMLComment(text, locationInfo));
			}
		}
		return comments;
	}

	private static Visibility visibility(HasVisibility item) {
		RustAst.Visibility visibility = item.visibility();
		if(visibility == null) {
			return Visibility.PRIVATE;
		}
		RustAst.VisibilityInner inner = visibility.visibilityInner();
		if(inner == null || inner.path() == null) {
			return Visibility.PUBLIC;
		}
		if(inner.inToken() == null) {
			RustAst.PathSegment segment = inner.path().segment();
			RustAst.NameRef nameRef = segment != null && inner.path().qualifier() == null ? segment.nameRef() : null;
			if(nameRef != null && nameRef.crateToken() != null) {
				return Visibility.INTERNAL;
			}
			if(nameRef != null && nameRef.selfToken() != null) {
				return Visibility.PRIVATE;
			}
		}
		return Visibility.PACKAGE;
	}

	private UMLType type(Type type) {
		if(type == null) {
			return UMLType.syntheticType("_", Constants.RUST);
		}
		return UMLType.extractTypeObject(sourceFolder, filePath, fileContent, type);
	}

	//the canonical text of a type, with . for ::, i.e., std.collections.HashMap<K, V>
	private String typeText(Type type) {
		return canonicalText(type.syntax()).replace("::", ".");
	}

	private String renameText(RustAst.Rename rename) {
		return rename.name() != null ? name(rename.name()) : "_";
	}

	private String name(RustAst.Name name) {
		return name == null ? "" : text(name.syntax());
	}

	private String text(RustSyntaxNode node) {
		return fileContent.substring(node.start(), node.end());
	}

	//the text of a node from its tokens, without comments, with a space only between words, after , ; and :, and around +, = and ->,
	//so that a formatting change does not change it, i.e., &'a mut Vec<(u8, u8)> and impl Fn(u8) -> u8
	private String canonicalText(RustSyntaxNode node) {
		StringBuilder sb = new StringBuilder();
		String previous = null;
		RustSyntaxNode last = node.lastToken();
		for(RustSyntaxNode token = node.isToken() ? node : node.firstToken(); token != null; token = token.nextToken()) {
			SyntaxKind kind = token.kind();
			if(!kind.isTrivia() && kind != SyntaxKind.OUTER_DOC_COMMENT && kind != SyntaxKind.INNER_DOC_COMMENT) {
				String text = text(token);
				if(previous != null && (word(previous.charAt(previous.length() - 1)) && word(text.charAt(0)) || previous.equals(",") || previous.equals(";") || previous.equals(":") ||
						SPACED.contains(previous) || SPACED.contains(text))) {
					sb.append(' ');
				}
				sb.append(text);
				previous = text;
			}
			if(token == last || node.isToken()) {
				break;
			}
		}
		return sb.toString();
	}

	private static final Set<String> SPACED = Set.of("+", "=", "->", "=>");

	private static boolean word(char c) {
		return Character.isLetterOrDigit(c) || c == '_' || c == '\'' || c == '"';
	}

	private LocationInfo location(AstNode node, CodeElementType codeElementType) {
		return location(node.syntax(), codeElementType);
	}

	private LocationInfo location(RustSyntaxNode node, CodeElementType codeElementType) {
		return new LocationInfo(sourceFolder, filePath, node, codeElementType, fileContent);
	}
}
