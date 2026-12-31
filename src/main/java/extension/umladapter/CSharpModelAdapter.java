package extension.umladapter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import extension.ast.node.LangASTNode;
import extension.ast.node.LangType;
import extension.ast.node.PositionInfo;
import extension.ast.node.declaration.LangMethodDeclaration;
import extension.ast.node.declaration.LangPropertyDeclaration;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.declaration.LangTypeDeclaration;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.metadata.LangAnnotation;
import extension.ast.node.statement.LangImportStatement;
import extension.ast.node.unit.LangCompilationUnit;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLJavadoc;
import gr.uom.java.xmi.UMLEnumConstant;
import gr.uom.java.xmi.UMLGeneralization;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.UMLModel;
import gr.uom.java.xmi.UMLModifier;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLRealization;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.UMLTypeParameter;
import gr.uom.java.xmi.decomposition.LangOperationBody;
import gr.uom.java.xmi.decomposition.VariableDeclaration;

import static extension.umladapter.UMLModelAdapter.convertToVariableDeclarationMap;
import static extension.umladapter.UMLModelAdapter.distributeAttributeComments;
import static extension.umladapter.UMLModelAdapter.distributeComments;
import static extension.umladapter.processor.UMLAdapterVariableProcessor.processVariableDeclarations;

/**
 * Builds the classes of a C# file from its LangAST, following the Java model: the package of a class is its namespace,
 * fields and enum members are attributes, and a property is an attribute whose accessors with bodies are its custom getter and setter, like a Kotlin property.
 */
public class CSharpModelAdapter {
    //the interfaces of .NET start with I and an upper case letter, i.e., IDisposable, which tells them from the base class in a base list
    private static final Pattern INTERFACE_NAME = Pattern.compile("(?:.*\\.)?I[A-Z]\\w*(?:<.*>)?");

    public static void extractUMLEntities(LangASTNode ast, UMLModel model, String filename, String fileContent) {
        if (!(ast instanceof LangCompilationUnit compilationUnit)) {
            return;
        }
        List<UMLImport> imports = imports(compilationUnit, filename, fileContent);
        List<UMLComment> comments = model.getCommentMap().containsKey(filename) ? model.getCommentMap().get(filename) : new ArrayList<>();
        List<UMLClass> topLevelClasses = new ArrayList<>();
        for (LangTypeDeclaration type : compilationUnit.getTypes()) {
            topLevelClasses.add(addClass(model, type, type.getNamespaceName(), filename, imports, fileContent, comments));
        }
        addFileComments(topLevelClasses, comments);
        if (!topLevelClasses.isEmpty()) {
            addFileDocumentation(topLevelClasses.get(0), filename, fileContent);
        }
    }

    //the comments of the file outside its types, i.e., the license in #region License ... #endregion of Newtonsoft.Json before the using directives,
    //which belong to the next type, and after the last type to that type, like the comments before the package declaration of a Java file
    private static void addFileComments(List<UMLClass> topLevelClasses, List<UMLComment> comments) {
        for (int i = 0; i < topLevelClasses.size(); i++) {
            UMLClass umlClass = topLevelClasses.get(i);
            LocationInfo locationInfo = umlClass.getLocationInfo();
            boolean isLastType = i == topLevelClasses.size() - 1;
            for (UMLComment comment : comments) {
                if (comment.getLocationInfo().before(locationInfo) && !locationInfo.nextLine(comment.getLocationInfo())) {
                    umlClass.getPackageDeclarationComments().add(comment);
                }
                else if (isLastType && locationInfo.getEndLine() < comment.getLocationInfo().getStartLine()) {
                    umlClass.getPackageDeclarationComments().add(comment);
                }
            }
            comments.removeAll(umlClass.getPackageDeclarationComments());
        }
    }

    //the /// lines at the start of the file are one Javadoc, like the /// lines before a declaration, i.e., the license
    //from "OSVR-Unity Connection" to "</summary>" before the using directives of DisplayController.cs (OSVR-Unity 67cac9c8)
    private static void addFileDocumentation(UMLClass firstClass, String filename, String fileContent) {
        List<UMLComment> header = new ArrayList<>();
        for (UMLComment comment : firstClass.getPackageDeclarationComments()) {
            if (!header.isEmpty() && !comment.getLocationInfo().nextLine(header.get(header.size() - 1).getLocationInfo())) {
                break;
            }
            header.add(comment);
        }
        List<UMLComment> documentation = new ArrayList<>(header);
        firstClass.setPackageDeclarationJavadoc(javadoc(header, firstClass.getLocationInfo(), UMLAdapterUtil.extractSourceFolder(filename), filename, fileContent));
        documentation.removeAll(header);
        firstClass.getPackageDeclarationComments().removeAll(documentation);
    }

    private static List<UMLImport> imports(LangCompilationUnit compilationUnit, String filename, String fileContent) {
        List<UMLImport> imports = new ArrayList<>();
        String sourceFolder = UMLAdapterUtil.extractSourceFolder(filename);
        for (LangImportStatement statement : compilationUnit.getImports()) {
            LocationInfo locationInfo = new LocationInfo(sourceFolder, filename, statement, CodeElementType.IMPORT_DECLARATION);
            UMLImport umlImport = new UMLImport(statement.getModuleName(), statement.isWildcardImport() && statement.getImports().isEmpty(), statement.isStatic(), locationInfo);
            if (!statement.getImports().isEmpty() && statement.getImports().get(0).getAlias() != null) {
                umlImport.setAlias(statement.getImports().get(0).getAlias());
            }
            imports.add(umlImport);
        }
        return imports;
    }

    //the class and its nested classes, whose package is the qualified name of their containing class, like Java nested classes
    private static UMLClass addClass(UMLModel model, LangTypeDeclaration type, String packageName, String filename, List<UMLImport> imports, String fileContent, List<UMLComment> comments) {
        UMLClass umlClass = createUMLClass(model, type, packageName, filename, imports, fileContent, comments);
        model.addClass(umlClass);
        for (LangTypeDeclaration nested : type.getNestedTypes()) {
            addClass(model, nested, packageName.isEmpty() ? type.getName() : packageName + "." + type.getName(), filename, imports, fileContent, comments);
        }
        //the class takes the comments left in its range after its nested types took theirs, i.e., the /// docs of a nested class and its members
        LocationInfo locationInfo = umlClass.getLocationInfo();
        distributeComments(comments, locationInfo, umlClass.getAnnotations(), umlClass.getComments(), fileContent);
        umlClass.setJavadoc(javadoc(umlClass.getComments(), locationInfo, UMLAdapterUtil.extractSourceFolder(filename), filename, fileContent));
        return umlClass;
    }

    private static UMLClass createUMLClass(UMLModel model, LangTypeDeclaration type, String packageName, String filename, List<UMLImport> imports, String fileContent, List<UMLComment> comments) {
        String sourceFolder = UMLAdapterUtil.extractSourceFolder(filename);
        LocationInfo locationInfo = new LocationInfo(sourceFolder, filename, type, CodeElementType.TYPE_DECLARATION);
        UMLClass umlClass = new UMLClass(packageName, type.getName(), locationInfo, type.isTopLevel(), imports);
        umlClass.setActualSignature(type.getActualSignature());
        umlClass.setVisibility(type.getVisibility());
        umlClass.setAbstract(type.isAbstract());
        umlClass.setInterface(type.isInterface());
        umlClass.setFinal(type.isFinal());
        umlClass.setStatic(type.isStatic());
        umlClass.setEnum(type.isEnum());
        umlClass.setRecord(type.isRecord());
        umlClass.setStruct(type.isStruct());
        umlClass.setSealed(type.isSealed());
        for (LangSimpleName modifier : type.getModifiers()) {
            umlClass.addModifier(new UMLModifier(type.getRootCompilationUnit(), sourceFolder, filename, modifier.getIdentifier(), modifier));
        }
        for (LangAnnotation annotation : type.getAnnotations()) {
            umlClass.addAnnotation(new UMLAnnotation(type.getRootCompilationUnit(), sourceFolder, filename, annotation, null, fileContent));
        }
        for (LangSingleVariableDeclaration typeParameter : type.getTypeParameters()) {
            umlClass.addTypeParameter(new UMLTypeParameter(typeParameter.getLangSimpleName().getIdentifier(),
                    new LocationInfo(sourceFolder, filename, typeParameter, CodeElementType.TYPE_PARAMETER)));
        }
        addBaseTypes(model, umlClass, type, sourceFolder, filename, fileContent);

        //the fields first, so that the bodies of the operations see them
        //enum members are enum constants, as in Java, so they are not paired with fields
        for (LangSingleVariableDeclaration field : type.getFields()) {
            UMLAttribute attribute = createAttribute(field, umlClass, sourceFolder, filename, fileContent);
            if (attribute instanceof UMLEnumConstant enumConstant) {
                umlClass.addEnumConstant(enumConstant);
            }
            else {
                umlClass.addAttribute(attribute);
            }
        }
        for (LangPropertyDeclaration property : type.getProperties()) {
            umlClass.addAttribute(createProperty(property, umlClass, sourceFolder, filename, fileContent, comments));
        }
        Map<String, Set<VariableDeclaration>> fields = convertToVariableDeclarationMap(umlClass.getFieldDeclarationMap().values());
        for (LangMethodDeclaration method : type.getMethods()) {
            if (method.getContainerPositionInfo() != null) {
                //an accessor of an event takes only the comments in the event, as the comments before it belong to the event's attribute,
                //and a primary constructor only the comments from its parameters on, as the comments before it belong to its type
                int start = method.getContainerPositionInfo().getStartChar();
                List<UMLComment> inner = new ArrayList<>(comments.stream().filter(comment -> comment.getLocationInfo().getStartOffset() >= start).toList());
                List<UMLComment> innerBefore = new ArrayList<>(inner);
                umlClass.addOperation(createUMLOperation(method, umlClass.getName(), sourceFolder, filename, fileContent, inner, fields));
                innerBefore.removeAll(inner);
                comments.removeAll(innerBefore);
            }
            else {
                umlClass.addOperation(createUMLOperation(method, umlClass.getName(), sourceFolder, filename, fileContent, comments, fields));
            }
        }
        distributeAttributeComments(comments, umlClass, fileContent);
        for (UMLAttribute attribute : umlClass.getAttributes()) {
            LocationInfo attributeLocation = attribute.getVariableDeclaration() != null ? attribute.getVariableDeclaration().getLocationInfo() : attribute.getLocationInfo();
            attribute.setJavadoc(javadoc(attribute.getComments(), attributeLocation, sourceFolder, filename, fileContent));
        }
        return umlClass;
    }

    //a class or record takes its first base type as its superclass, unless it is named like an interface; structs and interfaces have only interfaces
    private static void addBaseTypes(UMLModel model, UMLClass umlClass, LangTypeDeclaration type, String sourceFolder, String filename, String fileContent) {
        List<LangType> baseTypes = type.getSuperClassTypes();
        for (int i = 0; i < baseTypes.size(); i++) {
            UMLType umlType = UMLType.extractTypeObject(sourceFolder, filename, fileContent, baseTypes.get(i));
            boolean superclass = i == 0 && !type.isInterface() && !type.isStruct() && !type.isEnum() && !INTERFACE_NAME.matcher(umlType.toQualifiedString()).matches();
            if (superclass) {
                umlClass.setSuperclass(umlType);
                model.addGeneralization(new UMLGeneralization(umlClass, umlType.getClassType()));
            }
            else {
                umlClass.addImplementedInterface(umlType);
                model.addRealization(new UMLRealization(umlClass, umlType.getClassType()));
            }
        }
    }

    private static UMLAttribute createAttribute(LangSingleVariableDeclaration field, UMLClass umlClass, String sourceFolder, String filename, String fileContent) {
        //the type of an enum member is its enum
        UMLType type = field.isEnumConstant() ? UMLType.syntheticType(umlClass.getNonQualifiedName(), Constants.CSHARP) : declaredType(field, sourceFolder, filename, fileContent);
        LocationInfo locationInfo = new LocationInfo(field.getRootCompilationUnit(), sourceFolder, filename, field,
                field.isEnumConstant() ? CodeElementType.ENUM_CONSTANT_DECLARATION : CodeElementType.FIELD_DECLARATION);
        UMLAttribute attribute = field.isEnumConstant() ?
                new UMLEnumConstant(field.getLangSimpleName().getIdentifier(), type, locationInfo, umlClass.getName()) :
                new UMLAttribute(field.getLangSimpleName().getIdentifier(), type, locationInfo, umlClass.getName());
        //the attribute is the container of its initializer, like a Java field
        VariableDeclaration variableDeclaration = new VariableDeclaration(field.getRootCompilationUnit(), sourceFolder, filename, field, attribute, new LinkedHashMap<>(), fileContent);
        variableDeclaration.setAttribute(true);
        attribute.setVariableDeclaration(variableDeclaration);
        attribute.setVisibility(field.isEnumConstant() ? gr.uom.java.xmi.Visibility.PUBLIC : visibility(field.getModifiers(), umlClass));
        attribute.setFinal(field.isFinal());
        attribute.setStatic(field.hasModifier("static") || field.hasModifier("const") || field.isEnumConstant());
        attribute.setVolatile(field.hasModifier("volatile"));
        return attribute;
    }

    //the written type of a field, property or parameter, i.e., List<T>
    private static UMLType declaredType(LangSingleVariableDeclaration declaration, String sourceFolder, String filename, String fileContent) {
        return UMLType.extractTypeObject(sourceFolder, filename, fileContent, declaration.getType());
    }

    //a property is an attribute, and its accessors with bodies are its custom getter and setter, i.e., public int Count => items.Count;
    private static UMLAttribute createProperty(LangPropertyDeclaration property, UMLClass umlClass, String sourceFolder, String filename, String fileContent, List<UMLComment> comments) {
        PositionInfo position = positionOf(property);
        LangSingleVariableDeclaration declaration = new LangSingleVariableDeclaration(property.getLangSimpleName(), property.getInitializer(), position);
        declaration.setParent(property);
        declaration.setType(property.getType(), property.getTypeName());
        declaration.setAttribute(true);
        property.getModifiers().forEach(declaration::addModifier);
        LocationInfo locationInfo = new LocationInfo(property.getRootCompilationUnit(), sourceFolder, filename, declaration, CodeElementType.FIELD_DECLARATION);
        UMLAttribute attribute = new UMLAttribute(property.getName(), declaredType(declaration, sourceFolder, filename, fileContent), locationInfo, umlClass.getName());
        VariableDeclaration variableDeclaration = new VariableDeclaration(property.getRootCompilationUnit(), sourceFolder, filename, declaration, attribute, new LinkedHashMap<>(), fileContent);
        variableDeclaration.setAttribute(true);
        attribute.setVariableDeclaration(variableDeclaration);
        attribute.setProperty(true);
        attribute.setVisibility(property.getVisibility());
        attribute.setStatic(property.hasModifier("static"));
        //a property with only a getter can be assigned only in a constructor, like a final field
        //an event with accessors is not
        attribute.setFinal(!property.getAccessorKeywords().contains("set") && !property.hasModifier("event"));
        Map<String, Set<VariableDeclaration>> fields = convertToVariableDeclarationMap(umlClass.getFieldDeclarationMap().values());
        //the accessors take only the comments in the property, as the comments before it belong to the property,
        //i.e., the /// lines before string Key => "sample"; whose getter is on the line of the property
        List<UMLComment> inner = new ArrayList<>();
        for (UMLComment comment : comments) {
            if (comment.getLocationInfo().getStartOffset() >= property.getStartChar()) {
                inner.add(comment);
            }
        }
        List<UMLComment> innerBefore = new ArrayList<>(inner);
        accessors(property, umlClass, attribute, sourceFolder, filename, fileContent, inner, fields);
        innerBefore.removeAll(inner);
        comments.removeAll(innerBefore);
        return attribute;
    }

    private static void accessors(LangPropertyDeclaration property, UMLClass umlClass, UMLAttribute attribute, String sourceFolder, String filename, String fileContent,
                                  List<UMLComment> comments, Map<String, Set<VariableDeclaration>> fields) {
        if (property.getGetter() != null) {
            UMLOperation getter = createUMLOperation(property.getGetter(), umlClass.getName(), sourceFolder, filename, fileContent, comments, fields);
            getter.setProperyAccessor(attribute);
            attribute.setCustomGetter(getter);
        }
        if (property.getSetter() != null) {
            UMLOperation setter = createUMLOperation(property.getSetter(), umlClass.getName(), sourceFolder, filename, fileContent, comments, fields);
            setter.setProperyAccessor(attribute);
            attribute.setCustomSetter(setter);
        }
    }

    private static UMLOperation createUMLOperation(LangMethodDeclaration method, String className, String sourceFolder, String filename, String fileContent,
                                                   List<UMLComment> comments, Map<String, Set<VariableDeclaration>> fields) {
        LocationInfo locationInfo = new LocationInfo(sourceFolder, filename, method, CodeElementType.METHOD_DECLARATION);
        UMLOperation operation = new UMLOperation(method.getName(), locationInfo, className);
        for (LangAnnotation annotation : method.getAnnotations()) {
            operation.addAnnotation(new UMLAnnotation(method.getRootCompilationUnit(), sourceFolder, filename, annotation, operation, fileContent));
        }
        for (LangSimpleName modifier : method.getModifiers()) {
            operation.addModifier(new UMLModifier(method.getRootCompilationUnit(), sourceFolder, filename, modifier.getIdentifier(), modifier));
        }
        for (LangASTNode typeParameter : method.getTypeParameters()) {
            if (typeParameter instanceof LangSingleVariableDeclaration declaration) {
                operation.addTypeParameter(new UMLTypeParameter(declaration.getLangSimpleName().getIdentifier(),
                        new LocationInfo(sourceFolder, filename, declaration, CodeElementType.TYPE_PARAMETER)));
            }
        }
        for (LangSingleVariableDeclaration parameter : method.getParameters()) {
            UMLType type = declaredType(parameter, sourceFolder, filename, fileContent);
            UMLParameter umlParameter = new UMLParameter(parameter.getLangSimpleName().getIdentifier(), type, parameterKind(parameter), parameter.isVarArgs());
            processVariableDeclarations(parameter, umlParameter, type, sourceFolder, filename, operation, fileContent);
            operation.addParameter(umlParameter);
        }
        LangType returnType = method.getReturnType();
        //a void method has a void return parameter and a constructor none, like in Java
        if (returnType != null && !method.isConstructor()) {
            operation.addParameter(new UMLParameter("", UMLType.extractTypeObject(sourceFolder, filename, fileContent, returnType), "return", false));
        }
        operation.setVisibility(method.getVisibility());
        operation.setStatic(method.isStatic());
        operation.setFinal(method.isFinal());
        operation.setAbstract(method.isAbstract());
        operation.setNative(method.isNative());
        operation.setConstructor(method.isConstructor());
        UMLModelAdapter.processComments(method, sourceFolder, filename, operation);
        //before the body, whose statements become the parents of the comments
        //the first accessor of an indexer takes the comments before the indexer, from its start
        LocationInfo commentLocation = locationInfo;
        if (method.getMemberPositionInfo() != null) {
            int start = method.getMemberPositionInfo().getStartChar();
            commentLocation = new LocationInfo(sourceFolder, filename, start, locationInfo.getEndOffset() - start, locationInfo.getEndOffset(), CodeElementType.METHOD_DECLARATION, fileContent);
        }
        distributeComments(comments, commentLocation, operation.getAnnotations(), operation.getComments(), fileContent);
        UMLJavadoc javadoc = javadoc(operation.getComments(), commentLocation, sourceFolder, filename, fileContent);
        if (javadoc != null) {
            operation.setJavadoc(javadoc);
        }
        if (method.getBody() != null) {
            operation.setBody(new LangOperationBody(method.getRootCompilationUnit(), sourceFolder, filename, method.getBody(), operation, fields, fileContent));
        }
        operation.setActualSignature(signature(method, fileContent));
        return operation;
    }

    //the documentation comments before a declaration are its Javadoc, i.e., the /// <summary> lines, which are one Javadoc from the first line to the last, as in Java
    //the /// lines are also comments of the declaration, as in Rust, so that the AST diff matches them line by line
    private static UMLJavadoc javadoc(List<UMLComment> comments, LocationInfo declaration, String sourceFolder, String filename, String fileContent) {
        List<UMLComment> documentation = new ArrayList<>();
        for (UMLComment comment : comments) {
            LocationInfo location = comment.getLocationInfo();
            String text = fileContent.substring(location.getStartOffset(), location.getEndOffset());
            boolean doc = text.startsWith("///") && !text.startsWith("////") || text.startsWith("/**") && !text.equals("/**/");
            if (doc && location.getEndOffset() <= declaration.getStartOffset()) {
                documentation.add(comment);
            }
        }
        if (documentation.isEmpty()) {
            return null;
        }
        comments.removeAll(documentation.stream().filter(comment -> !comment.getLocationInfo().getCodeElementType().equals(CodeElementType.LINE_COMMENT)).toList());
        int start = documentation.get(0).getLocationInfo().getStartOffset();
        int end = documentation.get(documentation.size() - 1).getLocationInfo().getEndOffset();
        LocationInfo location = new LocationInfo(sourceFolder, filename, start, end - start, end, CodeElementType.JAVADOC, fileContent);
        return new UMLJavadoc(fileContent.substring(start, end), location);
    }

    //a function declared in a body, which is an operation nested in the operation of the body, like a Python nested function
    public static UMLOperation createLocalFunction(LangMethodDeclaration method, String className, String sourceFolder, String filename, String fileContent,
                                                   List<UMLComment> comments, Map<String, Set<VariableDeclaration>> activeVariableDeclarations) {
        return createUMLOperation(method, className, sourceFolder, filename, fileContent, comments, activeVariableDeclarations);
    }

    //ref and out parameters pass their variables, which the model records as inout and out parameters
    private static String parameterKind(LangSingleVariableDeclaration parameter) {
        if (parameter.hasModifier("out")) {
            return "out";
        }
        if (parameter.hasModifier("ref")) {
            return "inout";
        }
        return "in";
    }

    //the text up to the body: the { of a block, or the expression of an expression body
    private static String signature(LangMethodDeclaration method, String fileContent) {
        int start = method.getStartChar();
        int end = method.getEndChar();
        if (method.getBody() != null && method.getBody().getStartChar() >= start) {
            end = method.getBody().getStartChar() + (fileContent.charAt(method.getBody().getStartChar()) == '{' ? 1 : 0);
        }
        return fileContent.substring(start, Math.min(end, fileContent.length())).strip();
    }

    private static gr.uom.java.xmi.Visibility visibility(List<LangSimpleName> modifiers, UMLClass umlClass) {
        for (LangSimpleName modifier : modifiers) {
            switch (modifier.getIdentifier()) {
                case "public": return gr.uom.java.xmi.Visibility.PUBLIC;
                case "protected": return gr.uom.java.xmi.Visibility.PROTECTED;
                case "private": return gr.uom.java.xmi.Visibility.PRIVATE;
                default: break;
            }
        }
        for (LangSimpleName modifier : modifiers) {
            if (modifier.getIdentifier().equals("internal")) {
                return gr.uom.java.xmi.Visibility.INTERNAL;
            }
        }
        return umlClass.isInterface() ? gr.uom.java.xmi.Visibility.PUBLIC : gr.uom.java.xmi.Visibility.PRIVATE;
    }

    private static PositionInfo positionOf(LangASTNode node) {
        return new PositionInfo(node.getStartLine(), node.getEndLine(), node.getStartChar(), node.getEndChar() - 1, node.getStartColumn(), node.getEndColumn());
    }
}
