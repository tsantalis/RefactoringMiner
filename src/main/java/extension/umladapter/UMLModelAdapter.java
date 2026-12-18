package extension.umladapter;

import extension.ast.node.LangASTNode;
import extension.ast.node.PositionInfo;
import extension.ast.node.TypeObjectEnum;
import extension.ast.node.declaration.LangMethodDeclaration;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.declaration.LangTypeDeclaration;
import extension.ast.node.expression.LangAssignment;
import extension.ast.node.expression.LangFieldAccess;
import extension.ast.node.expression.LangMethodInvocation;
import extension.ast.node.literal.LangStringLiteral;
import extension.ast.node.literal.LangTupleLiteral;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.metadata.LangAnnotation;
import extension.ast.node.metadata.comment.LangComment;
import extension.ast.node.statement.LangBlock;
import extension.ast.node.statement.LangExpressionStatement;
import extension.ast.node.unit.LangCompilationUnit;
import extension.base.LangSupportedEnum;
import extension.umladapter.processor.UMLAdapterVariableProcessor;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.LangOperationBody;
import gr.uom.java.xmi.decomposition.OperationBody;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

import java.util.regex.Pattern;
import java.util.*;

import org.refactoringminer.util.PathFileUtils;

import static extension.umladapter.UMLAdapterUtil.extractUMLImports;
import static extension.umladapter.processor.UMLAdapterVariableProcessor.processVariableDeclarations;

public class UMLModelAdapter {

    static void distributeComments(List<UMLComment> compilationUnitComments, LocationInfo codeElementLocationInfo, List<UMLAnnotation> annotations, List<UMLComment> codeElementComments, String fileContent) {
        ListIterator<UMLComment> listIterator = compilationUnitComments.listIterator(compilationUnitComments.size());
        while(listIterator.hasPrevious()) {
            UMLComment comment = listIterator.previous();
            LocationInfo commentLocationInfo = comment.getLocationInfo();
            if(codeElementLocationInfo.subsumes(commentLocationInfo) ||
                    codeElementLocationInfo.sameLine(commentLocationInfo) ||
                    (commentLocationInfo.startsAtTheEndLineOf(codeElementLocationInfo) && !codeElementLocationInfo.getCodeElementType().equals(CodeElementType.ANONYMOUS_CLASS_DECLARATION)) ||
                    ((codeElementLocationInfo.nextLine(commentLocationInfo) || precedesDeclaration(commentLocationInfo, codeElementLocationInfo, annotations, fileContent)) && !codeElementLocationInfo.getCodeElementType().equals(CodeElementType.ANONYMOUS_CLASS_DECLARATION)) ||
                    (codeElementComments.size() > 0 && codeElementComments.get(0).getLocationInfo().nextLine(commentLocationInfo))) {
                codeElementComments.add(0, comment);
            }
            if(commentLocationInfo.nextLine(codeElementLocationInfo) || commentLocationInfo.rightAfterNextLine(codeElementLocationInfo)) {
                comment.addPreviousLocation(codeElementLocationInfo);
            }
        }
        compilationUnitComments.removeAll(codeElementComments);
    }

    //the comments of an attribute, i.e., # GitHub rejects comments longer than 65,536 characters. right before MAX_COMMENT_CHARS: Final = 60_000
    static void distributeAttributeComments(List<UMLComment> compilationUnitComments, UMLClass umlClass, String fileContent) {
        for (UMLAttribute attribute : umlClass.getAttributes()) {
            LocationInfo attributeLocationInfo = attribute.getVariableDeclaration() != null ? attribute.getVariableDeclaration().getLocationInfo() : attribute.getLocationInfo();
            //the comments before its annotations belong to it too, i.e., the /// doc before [FieldOffset(0)] public byte Blue;
            List<UMLAnnotation> annotations = attribute.getVariableDeclaration() != null ? attribute.getAnnotations() : List.of();
            distributeComments(compilationUnitComments, attributeLocationInfo, annotations, attribute.getComments(), fileContent);
        }
    }

    //the comment is right before the declaration or its first decorator, or between its decorators
    private static boolean precedesDeclaration(LocationInfo commentLocationInfo, LocationInfo codeElementLocationInfo, List<UMLAnnotation> annotations, String fileContent) {
        int declarationStartOffset = codeElementLocationInfo.getStartOffset();
        for(UMLAnnotation annotation : annotations) {
            declarationStartOffset = Math.min(declarationStartOffset, annotation.getLocationInfo().getStartOffset());
        }
        if(commentLocationInfo.getStartOffset() >= declarationStartOffset && commentLocationInfo.getEndOffset() <= codeElementLocationInfo.getStartOffset()) {
            return true;
        }
        if(commentLocationInfo.getEndOffset() > declarationStartOffset) {
            return false;
        }
        //the [ of a C# attribute section, and its target, i.e., [ and field: of [field: NonSerialized], belong to the first attribute
        int gapStart = commentLocationInfo.getEndOffset();
        int gapEnd = attributeSectionStart(fileContent, gapStart, declarationStartOffset);
        //scanned backwards, so that a distant comment stops at the first code before the declaration
        int lineBreaks = 0;
        for(int i = gapEnd - 1; i >= gapStart; i--) {
            char c = fileContent.charAt(i);
            if(!Character.isWhitespace(c)) {
                return false;
            }
            if(c == '\n' && ++lineBreaks > 1) {
                return false;
            }
        }
        return true;
    }

    //the offset of the [ ending the text before an attribute, optionally followed by a target, i.e., [ or [field: , otherwise the end of the text
    private static int attributeSectionStart(String fileContent, int start, int end) {
        int i = skipRegexWhitespace(fileContent, start, end);
        if(i > start && fileContent.charAt(i - 1) == ':') {
            i = skipRegexWhitespace(fileContent, start, i - 1);
            int wordEnd = i;
            while(i > start && isRegexWordCharacter(fileContent.charAt(i - 1))) {
                i--;
            }
            if(i == wordEnd) {
                return end;
            }
            i = skipRegexWhitespace(fileContent, start, i);
        }
        return i > start && fileContent.charAt(i - 1) == '[' ? i - 1 : end;
    }

    private static int skipRegexWhitespace(String fileContent, int start, int end) {
        int i = end;
        while(i > start && " \t\n\u000B\f\r".indexOf(fileContent.charAt(i - 1)) >= 0) {
            i--;
        }
        return i;
    }

    private static boolean isRegexWordCharacter(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_';
    }

    public static void extractUMLEntities(LangASTNode ast, UMLModel model, String filename, String fileContent) {
        if (ast instanceof LangCompilationUnit compilationUnit) {
            // Process imports
            List<UMLImport> imports = extractUMLImports(compilationUnit, filename);
            List<UMLComment> comments = model.getCommentMap().containsKey(filename) ? model.getCommentMap().get(filename) : new ArrayList<>();

            for (LangTypeDeclaration typeDecl : compilationUnit.getTypes()) {
                UMLClass umlClass = createUMLClass(typeDecl, filename, imports, fileContent, comments);
                if (!typeDecl.getSuperClassNames().isEmpty()) {
                    String packageName = UMLAdapterUtil.extractPackageName(filename);
                    LangSimpleName primarySuperClassRaw = typeDecl.getSuperClassNames().get(0);
                    String primarySuperClass = UMLAdapterUtil.resolveQualifiedTypeName(primarySuperClassRaw.getIdentifier(), imports, packageName);
                    model.addGeneralization(new UMLGeneralization(umlClass, primarySuperClass));
                    for (int i = 1; i < typeDecl.getSuperClassNames().size(); i++) {
                        LangSimpleName additionalSuperClassRaw = typeDecl.getSuperClassNames().get(i);
                        String additionalSuperClass = UMLAdapterUtil.resolveQualifiedTypeName(additionalSuperClassRaw.getIdentifier(), imports, packageName);
                        // Create additional generalization for multiple inheritance support
                        model.addGeneralization(new UMLGeneralization(umlClass, additionalSuperClass));
                    }
                }
                model.addClass(umlClass);
                if(umlClass.getContainer().isPresent()) {
                    for(UMLClass nestedClass : umlClass.getContainer().get().getNestedClasses()) {
                        model.addClass(nestedClass);
                    }
                }
            }

            // Handle top level methods
            if (compilationUnit.getMethods().size() > 0 || compilationUnit.getComments().size() > 0 || comments.size() > 0 ||
                    compilationUnit.getImports().size() > 0 || compilationUnit.getStatements().size() > 0){
                handleTopLevelMethods(model, filename, compilationUnit, imports, fileContent, comments);
            }
        }
    }

    private static void handleTopLevelMethods(UMLModel model, String filename, LangCompilationUnit compilationUnit, List<UMLImport> imports, String fileContent, List<UMLComment> comments) {
        List<LangMethodDeclaration> topLevelMethods = compilationUnit.getMethods();
        UMLClass moduleClass = createModuleClass(compilationUnit, filename, imports, fileContent);

        moduleClass.setActualSignature(moduleClass.getName());
        moduleClass.setVisibility(Visibility.PUBLIC);
        moduleClass.setAbstract(false);
        moduleClass.setInterface(false);
        moduleClass.setFinal(false);
        moduleClass.setStatic(true);
        moduleClass.setAnnotation(false);
        moduleClass.setEnum(false);
        moduleClass.setRecord(false);

        if (!topLevelMethods.isEmpty()) {
            String sourceFolder = UMLAdapterUtil.extractSourceFolder(filename);
            String filepath = UMLAdapterUtil.extractFilePath(filename);
            for (LangMethodDeclaration method : topLevelMethods) {
                UMLOperation operation = createUMLOperation(method, moduleClass.getName(),
                        sourceFolder, filepath, fileContent, comments, convertToVariableDeclarationMap(moduleClass.getFieldDeclarationMap().values()));
                moduleClass.addOperation(operation);
            }
        }
        distributeAttributeComments(comments, moduleClass, fileContent);
        distributeComments(comments, moduleClass.getLocationInfo(), List.of(), moduleClass.getComments(), fileContent);
        //if there are still comments left, add them to module
        if(comments.size() > 0)
            moduleClass.getComments().addAll(comments);
        model.addClass(moduleClass);
        if(moduleClass.getContainer().isPresent()) {
            for(UMLClass nestedClass : moduleClass.getContainer().get().getNestedClasses()) {
                model.addClass(nestedClass);
            }
        }
    }

    private static UMLClass createModuleClass(LangCompilationUnit compilationUnit, String filename, List<UMLImport> imports, String fileContent) {
        String moduleName = UMLAdapterUtil.extractModuleName(filename);
        String sourceFolder = UMLAdapterUtil.extractSourceFolder(filename);
        String filePath = UMLAdapterUtil.extractFilePath(filename);

        LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, compilationUnit,
                LocationInfo.CodeElementType.TYPE_DECLARATION);

        UMLClass moduleClass = new UMLClass(moduleName, "__module__", locationInfo, true, imports);
        moduleClass.setModule(true);
        moduleClass.setStatic(true);
        // Handle module-scope assignments as attributes
        for (LangAssignment moduleLevelAssignment: compilationUnit.getModuleLevelAssignments()){
            processClassLevelAssignmentForAttribute(moduleClass, moduleLevelAssignment, sourceFolder, filePath, fileContent);
        }
        //the module always has a container, like a TypeScript module, even without statements, i.e., only app = create_app() after the module statements are extracted
        {
            ModuleContainer moduleContainer = new ModuleContainer(locationInfo, moduleClass.getName());
            OperationBody opBody = new LangOperationBody(
                    compilationUnit,
                    sourceFolder,
                    filePath,
                    compilationUnit.getStatements(),
                    moduleContainer,
                    convertToVariableDeclarationMap(moduleClass.getFieldDeclarationMap().values()),
                    fileContent
            );
            moduleContainer.addStatements(opBody.getCompositeStatement().getStatements());
            moduleClass.setContainer(moduleContainer);
            moduleClass.getOperations().addAll(moduleContainer.getNestedOperations());
            moduleClass.getAttributes().addAll(moduleContainer.getNestedAttributes());
        }
        // add compilation unit comments to moduleClass
        for (LangComment compilationUnitLevelComment : compilationUnit.getComments()) {
            if(compilationUnitLevelComment.isDocComment()) {
                LocationInfo docLocationInfo = new LocationInfo(sourceFolder, filePath, compilationUnitLevelComment, CodeElementType.JAVADOC);
                UMLJavadoc doc = new UMLJavadoc(compilationUnitLevelComment.getContent(), docLocationInfo);
                moduleClass.setJavadoc(doc);
            }
            else {
                UMLComment comment = createUMLComment(compilationUnitLevelComment, compilationUnit, sourceFolder, filePath);
                if (comment != null)
                    moduleClass.getComments().add(comment);
            }
        }

        return moduleClass;
    }

    public static UMLClass createUMLClass(LangTypeDeclaration typeDecl, String filename, List<UMLImport> imports, String fileContent, List<UMLComment> comments) {
        String className = typeDecl.getName();
        String moduleName = UMLAdapterUtil.extractModuleName(filename);
        String sourceFolder = UMLAdapterUtil.extractSourceFolder(filename);
        String filePath = UMLAdapterUtil.extractFilePath(filename);

        LocationInfo locationInfo = new LocationInfo(sourceFolder,
                filePath,
                typeDecl,
                LocationInfo.CodeElementType.TYPE_DECLARATION);

        //handle nested type declarations
        LangASTNode current = typeDecl;
        List<String> parentClassNames = new ArrayList<>();
        while(current.getParent() instanceof LangTypeDeclaration parentTypeDecl) {
            parentClassNames.add(0, parentTypeDecl.getName());
            current = current.getParent();
        }
        for(String s : parentClassNames) {
            moduleName = moduleName + "." + s;
        }
        UMLClass umlClass = new UMLClass(moduleName, className, locationInfo, typeDecl.isTopLevel(), imports);

        //the container of the class-level code also holds the decorator arguments, i.e., a dictionary argument of a class decorator
        ModuleContainer moduleContainer = new ModuleContainer(locationInfo, typeDecl.getName());
        for (LangAnnotation langAnnotation : typeDecl.getAnnotations()) {
            umlClass.addAnnotation(new UMLAnnotation(
                    typeDecl.getRootCompilationUnit(),
                    sourceFolder,
                    filePath,
                    langAnnotation,
                    moduleContainer,
                    fileContent));
        }

        if (!typeDecl.getSuperClassNames().isEmpty()) {
            // Qualify and set the first superclass as the main superclass
            LangSimpleName primarySuperClassRaw = typeDecl.getSuperClassNames().get(0);
            LocationInfo superTypeLocationInfo = new LocationInfo(sourceFolder, filePath, primarySuperClassRaw, LocationInfo.CodeElementType.TYPE);
            UMLType superClassType = UMLType.extractTypeObject(primarySuperClassRaw.getIdentifier(), "[", "]", superTypeLocationInfo, PathFileUtils.getLang(filePath));
            umlClass.setSuperclass(superClassType);

            // For additional base classes, also add as generalizations (Python multiple inheritance)
            for (int i = 1; i < typeDecl.getSuperClassNames().size(); i++) {
                LangSimpleName additionalSuperClassRaw = typeDecl.getSuperClassNames().get(i);
                LocationInfo additionalSuperTypeLocationInfo = new LocationInfo(sourceFolder, filePath, additionalSuperClassRaw, LocationInfo.CodeElementType.TYPE);
                UMLType additionalSuperClassType = UMLType.extractTypeObject(additionalSuperClassRaw.getIdentifier(), "[", "]", additionalSuperTypeLocationInfo, PathFileUtils.getLang(filePath));
                umlClass.addImplementedInterface(additionalSuperClassType);
            }
        }

      //  storeClassHierarchyInfo(umlClass, typeDecl, model, packageName, imports);

        // Handle class-scope assignments as attributes
        for (LangAssignment classLevelAssignment: typeDecl.getClassLevelAssignments()){
            processClassLevelAssignmentForAttribute(umlClass, classLevelAssignment, sourceFolder, filePath, fileContent);
        }
        for (LangComment classLevelComment: typeDecl.getComments()) {
            if(classLevelComment.isDocComment()) {
                LocationInfo docLocationInfo = new LocationInfo(sourceFolder, filePath, classLevelComment, CodeElementType.JAVADOC);
                UMLJavadoc doc = new UMLJavadoc(classLevelComment.getContent(), docLocationInfo);
                umlClass.setJavadoc(doc);
            }
            else {
                UMLComment comment = createUMLComment(classLevelComment, typeDecl.getRootCompilationUnit(), sourceFolder, filePath);
                if (comment != null)
                    umlClass.getComments().add(comment);
            }
        }

        // Setters
        umlClass.setActualSignature(typeDecl.getActualSignature());
        umlClass.setVisibility(typeDecl.getVisibility());
        umlClass.setAbstract(typeDecl.isAbstract());
        umlClass.setInterface(typeDecl.isInterface());
        umlClass.setFinal(typeDecl.isFinal());
        umlClass.setStatic(typeDecl.isStatic());
        umlClass.setAnnotation(typeDecl.isAnnotation());
        umlClass.setEnum(typeDecl.isEnum());
        umlClass.setRecord(typeDecl.isRecord());

        for (LangMethodDeclaration methodDecl : typeDecl.getMethods()) {
            UMLOperation umlOperation = createUMLOperation(methodDecl, umlClass.getName(), sourceFolder, filePath, fileContent, comments, convertToVariableDeclarationMap(umlClass.getFieldDeclarationMap().values()));
            umlClass.addOperation(umlOperation);
            if ("__init__".equals(methodDecl.getName()) || "_build".equals(methodDecl.getName())) {
                List<UMLAttribute> attributes = getAttributes(methodDecl, umlClass.getName(), sourceFolder, filePath, umlOperation, fileContent);
                for (UMLAttribute attribute : attributes) {
                    // avoid adding the attribute again, if it has been already created by processing a class-level assignment
                    if(!umlClass.getAttributes().contains(attribute)) {
                        umlClass.addAttribute(attribute);
                    }
                }
            }
        }
        if (typeDecl.getStatements().size() > 0) {
            OperationBody opBody = new LangOperationBody(
                    typeDecl.getRootCompilationUnit(),
                    sourceFolder,
                    filePath,
                    typeDecl.getStatements(),
                    moduleContainer,
                    convertToVariableDeclarationMap(umlClass.getFieldDeclarationMap().values()),
                    fileContent
            );
            moduleContainer.addStatements(opBody.getCompositeStatement().getStatements());
            umlClass.setContainer(moduleContainer);
            umlClass.getOperations().addAll(moduleContainer.getNestedOperations());
            umlClass.getAttributes().addAll(moduleContainer.getNestedAttributes());
        }
        distributeAttributeComments(comments, umlClass, fileContent);
        distributeComments(comments, locationInfo, umlClass.getAnnotations(), umlClass.getComments(), fileContent);
        return umlClass;
    }

    public static UMLOperation createUMLOperation(LangMethodDeclaration methodDecl, String className, String sourceFolder, String filePath, String fileContent, List<UMLComment> comments, Map<String, Set<VariableDeclaration>> activeVariableDeclarations) {
        int startSignatureOffset = methodDecl.getStartChar();
        LocationInfo locationInfo = new LocationInfo(sourceFolder, filePath, methodDecl, LocationInfo.CodeElementType.METHOD_DECLARATION);
        //a decorated method starts at its first decorator, like the decorated definition of the tree, i.e., @staticmethod def f(): ...
        int decoratedStart = startSignatureOffset;
        for (LangAnnotation annotation : methodDecl.getAnnotations()) {
            decoratedStart = Math.min(decoratedStart, annotation.getStartChar());
        }
        if (decoratedStart < startSignatureOffset) {
            locationInfo = new LocationInfo(sourceFolder, filePath, decoratedStart, methodDecl.getEndChar() - decoratedStart, methodDecl.getEndChar(), LocationInfo.CodeElementType.METHOD_DECLARATION, fileContent);
        }
        LangSupportedEnum language = LangSupportedEnum.fromFileName(filePath);
        String operationName = methodDecl.getName();
        UMLOperation umlOperation = new UMLOperation(operationName, locationInfo, className);

        // Convert to UMLAnnotations
        for (LangAnnotation langAnnotation : methodDecl.getAnnotations()) {
            umlOperation.addAnnotation(new UMLAnnotation(
                    methodDecl.getRootCompilationUnit(),
                    sourceFolder,
                    filePath,
                    langAnnotation,
                    umlOperation,
                    fileContent));
        }

        List<LangSingleVariableDeclaration> params = methodDecl.getParameters();
        List<String> parameterNames = new ArrayList<>();

        int paramOffset = UMLAdapterUtil.getParamOffset(methodDecl, params, language);

        for (int i = paramOffset; i < params.size(); i++) {
            LangSingleVariableDeclaration param = params.get(i);
            UMLType typeObject = UMLType.extractTypeObject("Object", PathFileUtils.getLang(filePath));
            LocationInfo paramLocationInfo = new LocationInfo(sourceFolder, filePath, param, LocationInfo.CodeElementType.TYPE);
            if (LangSupportedEnum.PYTHON.equals(language)) {
                if (param.getTypeAnnotation() != null) {
                    typeObject = UMLType.extractTypeObject(param.getTypeAnnotation().getName(), "[", "]", paramLocationInfo, PathFileUtils.getLang(filePath));
                }
            } else {
                if (param.getTypeAnnotation() != null) {
                    String typeName = param.getTypeAnnotation().getName();
                    if (typeName != null && !typeName.isEmpty()) {
                        typeObject = UMLType.extractTypeObject(typeName, "[", "]", paramLocationInfo, PathFileUtils.getLang(filePath));
                    }
                }
            }

            UMLParameter umlParam = new UMLParameter(param.getLangSimpleName().getIdentifier(), typeObject, "in", param.isVarArgs());
            processVariableDeclarations(param, umlParam, typeObject, sourceFolder, filePath, umlOperation, fileContent);
            umlOperation.addParameter(umlParam);
            parameterNames.add(param.getLangSimpleName().getIdentifier());
        }

        for (LangASTNode typeParameter : methodDecl.getTypeParameters()) {
            if (typeParameter instanceof LangSingleVariableDeclaration declaration) {
                LocationInfo typeParameterLocationInfo = new LocationInfo(sourceFolder, filePath, declaration, CodeElementType.TYPE_PARAMETER);
                umlOperation.addTypeParameter(new UMLTypeParameter(declaration.getLangSimpleName().getIdentifier(), typeParameterLocationInfo));
            }
        }
        umlOperation.setFinal(methodDecl.isFinal());
        umlOperation.setStatic(methodDecl.isStatic());
        umlOperation.setConstructor(methodDecl.isConstructor());
        umlOperation.setVisibility(methodDecl.getVisibility());
        umlOperation.setAbstract(methodDecl.isAbstract());
        umlOperation.setNative(methodDecl.isNative());
        umlOperation.setSynchronized(methodDecl.isSynchronized());

        processComments(methodDecl, sourceFolder, filePath, umlOperation);

        UMLType returnType;
        LocationInfo returnTypeLocationInfo = new LocationInfo(sourceFolder, filePath, methodDecl, LocationInfo.CodeElementType.TYPE);
        if (LangSupportedEnum.PYTHON.equals(language)){
            //the location of the written annotation, so that the AST diff finds its tree, i.e., -> tuple[list[str], bool]
            PositionInfo returnTypePosition = methodDecl.getReturnTypePositionInfo();
            if (returnTypePosition != null) {
                int endOffset = returnTypePosition.getEndChar() + 1;
                returnTypeLocationInfo = new LocationInfo(sourceFolder, filePath, returnTypePosition.getStartChar(), endOffset - returnTypePosition.getStartChar(), endOffset, LocationInfo.CodeElementType.TYPE, fileContent);
            }
            returnType = UMLType.extractTypeObject(methodDecl.getReturnTypeAnnotation(), "[", "]", returnTypeLocationInfo, PathFileUtils.getLang(filePath));
        } else {
            String resolvedReturnType = methodDecl.getReturnTypeAnnotation();
            if (resolvedReturnType == null || resolvedReturnType.isEmpty()) {
                resolvedReturnType = TypeObjectEnum.VOID.name();
            }
            returnType = UMLType.extractTypeObject(resolvedReturnType, "[", "]", returnTypeLocationInfo, PathFileUtils.getLang(filePath));
            if (methodDecl.getReturnTypeAnnotation() == null) {
                methodDecl.setReturnTypeAnnotation(resolvedReturnType);
            }
        }
        String returnTypeString = methodDecl.getReturnTypeAnnotation() != null ? methodDecl.getReturnTypeAnnotation() : "void";
        if (!(TypeObjectEnum.VOID.name().equals(returnTypeString))) {
            UMLParameter returnParam = new UMLParameter("", returnType, "return", false);
            umlOperation.addParameter(returnParam);
        }


        OperationBody opBody = new LangOperationBody(
                methodDecl.getRootCompilationUnit(),
                sourceFolder,
                filePath,
                methodDecl.getBody(),
                umlOperation,
                activeVariableDeclarations,
                fileContent
        );

        umlOperation.setBody(opBody);
        //logUMLOperation(umlOperation, methodDecl);
        int endSignatureOffset = methodDecl.getBody() != null ?
                methodDecl.getBody().getStartChar() + 1 :
                methodDecl.getStartChar() + methodDecl.getLength();
        String text = fileContent.substring(startSignatureOffset, endSignatureOffset);
        umlOperation.setActualSignature(text);
        distributeComments(comments, locationInfo, umlOperation.getAnnotations(), umlOperation.getComments(), fileContent);
        return umlOperation;
    }

    static Map<String, Set<VariableDeclaration>> convertToVariableDeclarationMap(Collection<VariableDeclaration> allVariableDeclarations) {
        Map<String, Set<VariableDeclaration>> variableDeclarationMap = new LinkedHashMap<String, Set<VariableDeclaration>>();
        for(VariableDeclaration declaration : allVariableDeclarations) {
            if(variableDeclarationMap.containsKey(declaration.getVariableName())) {
                variableDeclarationMap.get(declaration.getVariableName()).add(declaration);
            }
            else {
                Set<VariableDeclaration> variableDeclarations = new LinkedHashSet<VariableDeclaration>();
                variableDeclarations.add(declaration);
                variableDeclarationMap.put(declaration.getVariableName(), variableDeclarations);
            }
        }
        return variableDeclarationMap;
    }

    private static List<UMLAttribute> getAttributes(LangMethodDeclaration methodDecl, String className, String sourceFolder, String filePath, UMLOperation umlOperation, String fileContent) {
        List<UMLAttribute> attributes = new ArrayList<>();

        // Only process __init__ method for attribute extraction
        if (!"__init__".equals(methodDecl.getName()) && !"_build".equals(methodDecl.getName())) {
            return attributes;
        }

        LangBlock methodBody = methodDecl.getBody();
        if (methodBody == null) {
            return attributes;
        }

        if (methodBody.getStatements() != null) {
            for (LangASTNode statement : methodBody.getStatements()) {
                // Handle direct assignments
                if (statement instanceof LangAssignment assignment) {
                    processAssignmentForAttribute(methodDecl, assignment, className, attributes, sourceFolder, filePath, umlOperation, fileContent);
                }
                // Handle expression statements that contain assignments
                else if (statement instanceof LangExpressionStatement exprStmt) {
                    if (exprStmt.getExpression() instanceof LangAssignment assignment) {
                        processAssignmentForAttribute(methodDecl, assignment, className, attributes, sourceFolder, filePath, umlOperation, fileContent);
                    }
                }
            }
        }

        return attributes;
    }

    private static void processAssignmentForAttribute(LangMethodDeclaration methodDeclaration, LangAssignment assignment, String className, List<UMLAttribute> attributes,
                                               String sourceFolder, String filePath, UMLOperation umlOperation, String fileContent) {
        if (assignment.isAugmented()) {
            return;
        }
        LangASTNode leftSide = assignment.getLeftSide();

        if (leftSide instanceof LangFieldAccess langFieldAccess) {
            LangASTNode expression = langFieldAccess.getExpression();

            // Check if it's self.attribute
            if (expression instanceof LangSimpleName simpleName) {
                if ("self".equals(simpleName.getIdentifier())) {
                    String attributeName = langFieldAccess.getName().getIdentifier();

                    // Create VariableDeclaration for the attribute using the new constructor
                    VariableDeclaration variableDeclaration = UMLAdapterVariableProcessor.processAttributeAssignment(
                            assignment,
                            sourceFolder,
                            filePath,
                            attributeName,
                            umlOperation,
                            fileContent
                    );


                    // Create UMLAttribute
                    LocationInfo attributeLocationInfo = new LocationInfo(
                            assignment.getRootCompilationUnit(),
                            sourceFolder,
                            filePath,
                            langFieldAccess,
                            LocationInfo.CodeElementType.FIELD_DECLARATION
                    );
                    UMLAttribute attribute = new UMLAttribute(
                            attributeName,
                            variableDeclaration.getType(),
                            attributeLocationInfo,
                            className
                    );

                    // Set the variable declaration on the attribute
                    attribute.setVariableDeclaration(variableDeclaration);
                    attribute.setVisibility(Visibility.PUBLIC);
                    attribute.setFinal(false);
                    attribute.setStatic(false);

                    attributes.add(attribute);

//                    LOGGER.info("Created attribute: " + attributeName + " with initializer: " +
//                            (variableDeclaration.getInitializer() != null ? "yes" : "no"));
                }
            }
        }
    }

    //the annotation of a PEP 613 type alias, also qualified, i.e., TypeAlias, typing.TypeAlias and t.TypeAlias
    private static final Pattern TYPE_ALIAS_ANNOTATION = Pattern.compile("(?:[A-Za-z_]\\w*\\.)*TypeAlias");

    //a PEP 695 type statement, a PEP 613 annotated assignment of a type alias, or the assignment of a type alias created at runtime with TypeAliasType,
    //i.e., type Vector = list[float], Vector: TypeAlias = list[float] and Vector = TypeAliasType("Vector", list[float])
    private static boolean isTypeAlias(LangAssignment assignment) {
        return assignment.getRightSide() != null && (assignment.isTypeAliasStatement() ||
                (assignment.getTypeAnnotation() != null && TYPE_ALIAS_ANNOTATION.matcher(assignment.getTypeAnnotation().strip()).matches()) ||
                typeAliasTypeCall(assignment) != null);
    }

    //the call of the PEP 695 runtime constructor of a type alias, named as the variable it is assigned to, i.e., typing.TypeAliasType and typing_extensions.TypeAliasType,
    //whose arguments are the name, the value and the type_params tuple, i.e., CodecT = compat.TypeAliasType("CodecT", Codec, type_params=(T,))
    private static LangMethodInvocation typeAliasTypeCall(LangAssignment assignment) {
        if (assignment.getRightSide() instanceof LangMethodInvocation call && "TypeAliasType".equals(call.getName()) &&
                assignment.getLeftSide() instanceof LangSimpleName name && assignment.getTypeAnnotation() == null &&
                call.getArguments().size() >= 2 && call.getArguments().size() <= 3 &&
                call.getArguments().get(0) instanceof LangStringLiteral aliasName && name.getIdentifier().equals(aliasName.getValue())) {
            return call;
        }
        return null;
    }

    private static final Pattern STRING_LITERAL = Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"|'((?:\\\\.|[^'\\\\])*)'");

    //the contents of a value made only of adjacent string literals, possibly parenthesized, or null, i.e., int | list[int] for ("int | " "list[int]")
    private static String forwardReference(String value) {
        String strings = value.strip();
        while (strings.startsWith("(") && strings.endsWith(")")) {
            strings = strings.substring(1, strings.length() - 1).strip();
        }
        java.util.regex.Matcher matcher = STRING_LITERAL.matcher(strings);
        StringBuilder contents = new StringBuilder();
        int end = 0;
        while (matcher.find()) {
            if (!strings.substring(end, matcher.start()).isBlank()) {
                return null;
            }
            contents.append(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
            end = matcher.end();
        }
        return end > 0 && strings.substring(end).isBlank() ? contents.toString() : null;
    }

    private static UMLTypeAlias createTypeAlias(LangAssignment assignment, LangSimpleName aliasName, String sourceFolder, String filePath, String fileContent) {
        LocationInfo locationInfo = new LocationInfo(assignment.getRootCompilationUnit(), sourceFolder, filePath, assignment, CodeElementType.TYPE_ALIAS);
        LangMethodInvocation typeAliasTypeCall = typeAliasTypeCall(assignment);
        LangASTNode valueNode = typeAliasTypeCall != null ? typeAliasTypeCall.getArguments().get(1) : assignment.getRightSide();
        LocationInfo valueLocationInfo = new LocationInfo(assignment.getRootCompilationUnit(), sourceFolder, filePath, valueNode, CodeElementType.TYPE);
        String value = fileContent.substring(valueLocationInfo.getStartOffset(), valueLocationInfo.getEndOffset());
        //the value of a PEP 613 type alias may be a string, as a forward reference, also written as adjacent strings,
        //i.e., ContextT: TypeAlias = "ctx.TypeContext[AbstractMarshaller]" and ValueT: TypeAlias = ("int | " "list[ValueT]")
        String forwardReference = forwardReference(value);
        if (forwardReference != null) {
            value = forwardReference;
        }
        //the layout of the value is not part of its type, which is written without spaces like the annotations of the operations,
        //i.e., dict[\n    str,\n    int,\n] is dict[str,int], so that the return type -> dict[str, int] equals the type alias it is extracted to
        value = value.strip().replaceAll("\\s+", " ").replaceAll("([\\[(])\\s+", "$1").replaceAll("\\s+([\\]),])", "$1").replaceAll(",\\s+", ",").replaceAll(",([\\])])", "$1");
        UMLType rightType = UMLType.extractPythonTypeObject(value, null, PathFileUtils.getLang(filePath));
        UMLTypeAlias typeAlias = new UMLTypeAlias(aliasName.getIdentifier(), rightType, locationInfo);
        for (LangASTNode typeParameter : assignment.getTypeParameters()) {
            if (typeParameter instanceof LangSingleVariableDeclaration declaration) {
                LocationInfo typeParameterLocationInfo = new LocationInfo(assignment.getRootCompilationUnit(), sourceFolder, filePath, declaration, CodeElementType.TYPE_PARAMETER);
                typeAlias.addTypeParameter(new UMLTypeParameter(declaration.getLangSimpleName().getIdentifier(), typeParameterLocationInfo));
            }
        }
        //the type parameters of the runtime constructor are a tuple of type variables, i.e., T in type_params=(T,)
        if (typeAliasTypeCall != null && typeAliasTypeCall.getArguments().size() == 3 &&
                typeAliasTypeCall.getArguments().get(2) instanceof LangTupleLiteral typeParameters) {
            for (LangASTNode typeParameter : typeParameters.getElements()) {
                if (typeParameter instanceof LangSimpleName typeVariable) {
                    LocationInfo typeParameterLocationInfo = new LocationInfo(assignment.getRootCompilationUnit(), sourceFolder, filePath, typeVariable, CodeElementType.TYPE_PARAMETER);
                    typeAlias.addTypeParameter(new UMLTypeParameter(typeVariable.getIdentifier(), typeParameterLocationInfo));
                }
            }
        }
        return typeAlias;
    }

    private static void processClassLevelAssignmentForAttribute(UMLClass typeDeclaration, LangAssignment assignment,
                                               String sourceFolder, String filePath, String fileContent) {
        if (assignment.isAugmented()) {
            return;
        }
        LangASTNode leftSide = assignment.getLeftSide();

        if (leftSide instanceof LangSimpleName aliasName && isTypeAlias(assignment)) {
            typeDeclaration.addTypeAlias(createTypeAlias(assignment, aliasName, sourceFolder, filePath, fileContent));
            return;
        }
        if (leftSide instanceof LangSimpleName simpleName) {
            String attributeName = simpleName.getIdentifier();

            // Create UMLAttribute
            LocationInfo attributeLocationInfo = new LocationInfo(
                    assignment.getRootCompilationUnit(),
                    sourceFolder,
                    filePath,
                    simpleName,
                    LocationInfo.CodeElementType.FIELD_DECLARATION
            );
            UMLAttribute attribute = new UMLAttribute(
                    attributeName,
                    assignment.getDeclaredType() != null ? UMLType.extractTypeObject(assignment.getDeclaredType(), "[", "]", null, PathFileUtils.getLang(filePath)) : UMLType.extractTypeObject("Object", PathFileUtils.getLang(filePath)),
                    attributeLocationInfo,
                    typeDeclaration.getName()
            );
            // Create VariableDeclaration for the attribute using the new constructor
            VariableDeclaration variableDeclaration = UMLAdapterVariableProcessor.processAttributeAssignment(
                    assignment,
                    sourceFolder,
                    filePath,
                    attributeName,
                    attribute,
                    fileContent
            );

            // Set the variable declaration on the attribute
            attribute.setVariableDeclaration(variableDeclaration);
            attribute.setVisibility(Visibility.PUBLIC);
            attribute.setFinal(false);
            attribute.setStatic(false);

            typeDeclaration.addAttribute(attribute);
        }
    }

    static void processComments(LangMethodDeclaration methodDecl, String sourceFolder, String filePath, UMLOperation umlOperation){
        List<UMLComment> comments = new ArrayList<>();
        for (LangComment langComment: methodDecl.getComments()) {
            if(langComment.isDocComment()) {
                LocationInfo docLocationInfo = new LocationInfo(sourceFolder, filePath, langComment, CodeElementType.JAVADOC);
                UMLJavadoc doc = new UMLJavadoc(langComment.getContent(), docLocationInfo);
                umlOperation.setJavadoc(doc);
            }
            else {
                UMLComment comment = createUMLComment(langComment, methodDecl.getRootCompilationUnit(), sourceFolder, filePath);
                if (comment != null)
                    comments.add(comment);
            }
        }
        umlOperation.getComments().addAll(comments);
    }

    private static UMLComment createUMLComment(LangComment langComment, LangCompilationUnit cu, String sourceFolder, String filePath) {
        if (langComment.isBlockComment() || langComment.isDocComment()){
            return new UMLComment(langComment.getContent(), new LocationInfo(
                    cu,
                    sourceFolder,
                    filePath,
                    langComment,
                    LocationInfo.CodeElementType.BLOCK_COMMENT
            ));
        }
        else if (langComment.isLineComment()) {
            return new UMLComment(langComment.getContent(), new LocationInfo(
                    cu,
                    sourceFolder,
                    filePath,
                    langComment,
                    LocationInfo.CodeElementType.LINE_COMMENT
            ));
        }
        return null;
    }
}
