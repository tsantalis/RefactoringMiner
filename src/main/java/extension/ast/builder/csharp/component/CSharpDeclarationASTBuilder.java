package extension.ast.builder.csharp.component;

import java.util.ArrayList;
import java.util.List;

import org.antlr.v4.runtime.ParserRuleContext;
import org.antlr.v4.runtime.Token;
import org.antlr.v4.runtime.tree.ParseTree;
import org.antlr.v4.runtime.tree.TerminalNode;

import extension.ast.builder.csharp.CSharpASTBuilder;
import extension.ast.node.LangASTNode;
import extension.ast.node.LangASTNodeFactory;
import extension.ast.node.PositionInfo;
import extension.ast.node.PositionUtils;
import extension.ast.node.declaration.LangDeclaration;
import extension.ast.node.declaration.LangMethodDeclaration;
import extension.ast.node.declaration.LangPropertyDeclaration;
import extension.ast.node.declaration.LangSingleVariableDeclaration;
import extension.ast.node.declaration.LangTypeDeclaration;
import extension.ast.node.expression.LangSimpleName;
import extension.ast.node.metadata.LangAnnotation;
import extension.ast.node.statement.LangBlock;
import extension.ast.node.statement.LangImportStatement;
import extension.ast.node.unit.LangCompilationUnit;
import extension.base.LangSupportedEnum;
import extension.base.lang.csharp.CSharpParser;
import gr.uom.java.xmi.Visibility;

/**
 * Builds the declarations of a C# compilation unit: namespaces, using directives, types and their members.
 * The method bodies are built by the statement and expression builders through the main builder.
 */
public class CSharpDeclarationASTBuilder {

    protected final CSharpASTBuilder mainBuilder;


    public CSharpDeclarationASTBuilder(CSharpASTBuilder mainBuilder) {
        this.mainBuilder = mainBuilder;
    }

    /** Compilation unit and namespaces **/

    public LangCompilationUnit buildCompilationUnit(CSharpParser.Compilation_unitContext ctx) {
        LangCompilationUnit unit = LangASTNodeFactory.createCompilationUnit(ctx);
        unit.setLanguage(LangSupportedEnum.CSHARP);
        addUsings(unit, ctx.using_directives());
        if (ctx.namespace_member_declarations() != null) {
            addNamespaceMembers(unit, ctx.namespace_member_declarations(), "");
        }
        if (ctx.file_scoped_namespace_declaration() != null) {
            CSharpParser.File_scoped_namespace_declarationContext fileScoped = ctx.file_scoped_namespace_declaration();
            addUsings(unit, fileScoped.using_directives());
            if (fileScoped.namespace_member_declarations() != null) {
                addNamespaceMembers(unit, fileScoped.namespace_member_declarations(), fileScoped.qualified_identifier().getText());
            }
        }
        return unit;
    }

    private void addUsings(LangCompilationUnit unit, CSharpParser.Using_directivesContext usings) {
        if (usings == null) {
            return;
        }
        for (CSharpParser.Using_directiveContext using : usings.using_directive()) {
            LangImportStatement importStatement = LangASTNodeFactory.createImportStatement(using);
            if (using instanceof CSharpParser.UsingAliasDirectiveContext alias) {
                //using Json = Newtonsoft.Json;
                List<LangImportStatement.LangImportItem> items = new ArrayList<>();
                items.add(new LangImportStatement.LangImportItem(alias.type_().getText(), alias.identifier().getText(), PositionUtils.getPositionInfo(using)));
                importStatement = new LangImportStatement(PositionUtils.getPositionInfo(using), items);
                importStatement.setModuleName(alias.type_().getText());
            }
            else if (using instanceof CSharpParser.UsingStaticDirectiveContext staticUsing) {
                //using static System.Math;
                importStatement.setModuleName(staticUsing.namespace_or_type_name().getText());
                importStatement.setStatic(true);
                importStatement.setWildcardImport(true);
            }
            else if (using instanceof CSharpParser.UsingNamespaceDirectiveContext namespaceUsing) {
                //using System.Collections.Generic; imports the types of the namespace, like import java.util.*;
                importStatement.setModuleName(namespaceUsing.namespace_or_type_name().getText());
                importStatement.setWildcardImport(true);
            }
            unit.addImport(importStatement);
        }
    }

    private void addNamespaceMembers(LangCompilationUnit unit, CSharpParser.Namespace_member_declarationsContext members, String namespaceName) {
        for (CSharpParser.Namespace_member_declarationContext member : members.namespace_member_declaration()) {
            if (member.namespace_declaration() != null) {
                CSharpParser.Namespace_declarationContext namespace = member.namespace_declaration();
                String name = qualify(namespaceName, namespace.qualified_identifier().getText());
                CSharpParser.Namespace_bodyContext body = namespace.namespace_body();
                addUsings(unit, body.using_directives());
                if (body.namespace_member_declarations() != null) {
                    addNamespaceMembers(unit, body.namespace_member_declarations(), name);
                }
            }
            else if (member.type_declaration() != null) {
                CSharpParser.Type_declarationContext type = member.type_declaration();
                ParserRuleContext definition = (ParserRuleContext) type.getChild(type.getChildCount() - 1);
                LangTypeDeclaration typeDeclaration = buildType(type, definition, type.attributes(), type.all_member_modifiers(), namespaceName, null);
                if (typeDeclaration != null) {
                    unit.addType(typeDeclaration);
                }
            }
        }
    }

    private static String qualify(String outer, String name) {
        return outer.isEmpty() ? name : outer + "." + name;
    }

    /** Types **/

    //the type of a class, struct, interface, enum, record, union or delegate definition; outer is the containing type of a nested type
    private LangTypeDeclaration buildType(ParserRuleContext declaration, ParserRuleContext definition, CSharpParser.AttributesContext attributes,
                                          CSharpParser.All_member_modifiersContext modifiers, String namespaceName, LangTypeDeclaration outer) {
        LangTypeDeclaration type;
        if (definition instanceof CSharpParser.Class_definitionContext classDefinition) {
            type = newType(classDefinition.identifier(), declaration);
            addTypeParameters(type, classDefinition.type_parameter_list());
            addPrimaryConstructor(type, classDefinition.parameter_list(), false);
            addBaseTypes(type, classDefinition.class_base());
            addClassMembers(type, classDefinition.class_body(), namespaceName);
        }
        else if (definition instanceof CSharpParser.Struct_definitionContext structDefinition) {
            type = newType(structDefinition.identifier(), declaration);
            type.setStruct(true);
            addTypeParameters(type, structDefinition.type_parameter_list());
            addPrimaryConstructor(type, structDefinition.parameter_list(), false);
            if (structDefinition.struct_interfaces() != null) {
                addBaseTypes(type, structDefinition.struct_interfaces().interface_type_list().namespace_or_type_name());
            }
            if (structDefinition.struct_body() != null) {
                for (CSharpParser.Struct_member_declarationContext member : structDefinition.struct_body().struct_member_declaration()) {
                    if (member.common_member_declaration() != null) {
                        addMember(type, member.attributes(), member.all_member_modifiers(), member.common_member_declaration(), namespaceName);
                    }
                }
            }
        }
        else if (definition instanceof CSharpParser.Interface_definitionContext interfaceDefinition) {
            type = newType(interfaceDefinition.identifier(), declaration);
            type.setInterface(true);
            addVariantTypeParameters(type, interfaceDefinition.variant_type_parameter_list());
            if (interfaceDefinition.interface_base() != null) {
                addBaseTypes(type, interfaceDefinition.interface_base().interface_type_list().namespace_or_type_name());
            }
            addClassMembers(type, interfaceDefinition.class_body(), namespaceName);
        }
        else if (definition instanceof CSharpParser.Enum_definitionContext enumDefinition) {
            type = newType(enumDefinition.identifier(), declaration);
            type.setEnum(true);
            for (CSharpParser.Enum_member_declarationContext member : enumDefinition.enum_body().enum_member_declaration()) {
                LangASTNode value = code(member.expression());
                LangSingleVariableDeclaration constant = LangASTNodeFactory.createSingleVariableDeclaration(member.identifier().getText(), value, member.identifier(), PositionUtils.getPositionInfo(member));
                constant.setEnumConstant(true);
                constant.setAttribute(true);
                constant.setFinal(true);
                addAttributes(constant, member.attributes());
                type.addField(constant);
            }
        }
        else if (definition instanceof CSharpParser.Record_definitionContext recordDefinition) {
            type = newType(recordDefinition.identifier(), declaration);
            type.setRecord(true);
            type.setStruct(recordDefinition.STRUCT() != null);
            addTypeParameters(type, recordDefinition.type_parameter_list());
            //the parameters of a positional record are also its public properties
            addPrimaryConstructor(type, recordDefinition.parameter_list(), true);
            addBaseTypes(type, recordDefinition.class_base());
            addClassMembers(type, recordDefinition.class_body(), namespaceName);
        }
        else if (definition instanceof CSharpParser.Union_definitionContext unionDefinition) {
            //C# 15: union Pet(Cat, Dog); is a closed set of case types
            type = newType(unionDefinition.identifier(), declaration);
            type.setSealed(true);
            addTypeParameters(type, unionDefinition.type_parameter_list());
            addBaseTypes(type, unionDefinition.class_base());
            addClassMembers(type, unionDefinition.class_body(), namespaceName);
        }
        else if (definition instanceof CSharpParser.Delegate_definitionContext delegateDefinition) {
            //a delegate type is an interface with one abstract method, like a Java functional interface;
            //the method is the whole declaration too, as the tree has one delegate_declaration node for both
            type = newType(delegateDefinition.identifier(), declaration);
            type.setDelegate(true);
            type.setInterface(true);
            addVariantTypeParameters(type, delegateDefinition.variant_type_parameter_list());
            LangMethodDeclaration invoke = LangASTNodeFactory.createMethodDeclaration("Invoke", declaration, parameters(delegateDefinition.formal_parameter_list()), null);
            setReturnType(invoke, delegateDefinition.return_type());
            invoke.setAbstract(true);
            invoke.setVisibility(Visibility.PUBLIC);
            type.addMethod(invoke);
        }
        else {
            //C# 14 extension blocks are not modelled yet
            return null;
        }
        type.setNamespaceName(namespaceName);
        type.setTopLevel(outer == null);
        addAttributes(type, attributes);
        List<LangSimpleName> keywords = modifiers(modifiers);
        keywords.forEach(type::addModifier);
        type.setVisibility(visibility(keywords, outer == null ? Visibility.INTERNAL : (outer.isInterface() ? Visibility.PUBLIC : Visibility.PRIVATE)));
        type.setAbstract(type.hasModifier("abstract") || (type.isInterface() && !type.isDelegate()));
        type.setFinal(type.hasModifier("sealed") || type.isStruct() || type.isEnum());
        type.setStatic(type.hasModifier("static"));
        if (type.hasModifier("closed")) {
            type.setSealed(true);
        }
        int signatureEnd = definition.getStart().getStartIndex();
        for (int i = 0; i < definition.getChildCount(); i++) {
            ParseTree child = definition.getChild(i);
            if (child instanceof CSharpParser.Class_bodyContext || child instanceof CSharpParser.Struct_bodyContext || child instanceof CSharpParser.Enum_bodyContext) {
                break;
            }
            signatureEnd = endIndex(child);
        }
        type.setActualSignature(text(declaration, declaration.getStart().getStartIndex(), signatureEnd).strip());
        return type;
    }

    private static LangTypeDeclaration newType(CSharpParser.IdentifierContext name, ParserRuleContext declaration) {
        return LangASTNodeFactory.createTypeDeclaration(name.getText(), declaration);
    }

    private void addTypeParameters(LangTypeDeclaration type, CSharpParser.Type_parameter_listContext list) {
        if (list == null) {
            return;
        }
        for (CSharpParser.Type_parameterContext parameter : list.type_parameter()) {
            type.addTypeParameter(LangASTNodeFactory.createSingleVariableDeclaration(parameter.identifier().getText(), null, parameter.identifier(), PositionUtils.getPositionInfo(parameter)));
        }
    }

    private void addVariantTypeParameters(LangTypeDeclaration type, CSharpParser.Variant_type_parameter_listContext list) {
        if (list == null) {
            return;
        }
        for (CSharpParser.Variant_type_parameterContext parameter : list.variant_type_parameter()) {
            type.addTypeParameter(LangASTNodeFactory.createSingleVariableDeclaration(parameter.identifier().getText(), null, parameter.identifier(), PositionUtils.getPositionInfo(parameter)));
        }
    }

    private void addBaseTypes(LangTypeDeclaration type, CSharpParser.Class_baseContext classBase) {
        if (classBase == null) {
            return;
        }
        type.getSuperClassNames().add(typeName(classBase.class_type()));
        addBaseTypes(type, classBase.namespace_or_type_name());
    }

    private void addBaseTypes(LangTypeDeclaration type, List<CSharpParser.Namespace_or_type_nameContext> names) {
        for (CSharpParser.Namespace_or_type_nameContext name : names) {
            type.getSuperClassNames().add(typeName(name));
        }
    }

    private static LangSimpleName typeName(ParserRuleContext type) {
        return new LangSimpleName(type.getText(), PositionUtils.getPositionInfo(type));
    }

    //the primary constructor of a class, struct or record, i.e., class Point(int x, int y); the parameters of a record are also its properties
    private void addPrimaryConstructor(LangTypeDeclaration type, CSharpParser.Parameter_listContext list, boolean record) {
        if (list == null) {
            return;
        }
        List<LangSingleVariableDeclaration> parameters = parameters(list.formal_parameter_list());
        LangMethodDeclaration constructor = LangASTNodeFactory.createMethodDeclaration(type.getName(), list, parameters, null);
        constructor.setConstructor(true);
        constructor.setVisibility(Visibility.PUBLIC);
        //the constructor takes only the comments from its parameters on, as the comments before the type, i.e., its /// <summary>, belong to the type
        constructor.setContainerPositionInfo(PositionUtils.getPositionInfo(list));
        type.addMethod(constructor);
        if (record) {
            for (LangSingleVariableDeclaration parameter : parameters) {
                LangSimpleName name = new LangSimpleName(parameter.getLangSimpleName().getIdentifier(), positionOf(parameter.getLangSimpleName()));
                LangPropertyDeclaration property = new LangPropertyDeclaration(name, parameter.getTypeName(), parameter.getTypePositionInfo(), positionOf(parameter));
                property.setVisibility(Visibility.PUBLIC);
                property.getAccessorKeywords().add("get");
                property.getAccessorKeywords().add(type.isStruct() ? "set" : "init");
                type.addProperty(property);
            }
        }
    }

    private static PositionInfo positionOf(LangASTNode node) {
        return new PositionInfo(node.getStartLine(), node.getEndLine(), node.getStartChar(), node.getEndChar() - 1, node.getStartColumn(), node.getEndColumn());
    }

    /** Members **/

    private void addClassMembers(LangTypeDeclaration type, CSharpParser.Class_bodyContext body, String namespaceName) {
        if (body == null || body.class_member_declarations() == null) {
            return;
        }
        for (CSharpParser.Class_member_declarationContext member : body.class_member_declarations().class_member_declaration()) {
            if (member.common_member_declaration() != null) {
                addMember(type, member.attributes(), member.all_member_modifiers(), member.common_member_declaration(), namespaceName);
            }
            else if (member.destructor_definition() != null) {
                CSharpParser.Destructor_definitionContext destructor = member.destructor_definition();
                LangMethodDeclaration method = LangASTNodeFactory.createMethodDeclaration("~" + destructor.identifier().getText(), member, new ArrayList<>(), body(destructor.body(), false));
                finishMember(method, member.attributes(), member.all_member_modifiers(), type, member);
                type.addMethod(method);
            }
        }
    }

    private void addMember(LangTypeDeclaration type, CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers,
                           CSharpParser.Common_member_declarationContext member, String namespaceName) {
        ParserRuleContext declaration = (ParserRuleContext) member.getParent();
        ParseTree first = member.getChild(0);
        if (first instanceof CSharpParser.Extension_definitionContext extension) {
            extensionBlock(type, extension, namespaceName);
        }
        else if (first instanceof CSharpParser.Class_definitionContext || first instanceof CSharpParser.Struct_definitionContext ||
                first instanceof CSharpParser.Interface_definitionContext || first instanceof CSharpParser.Enum_definitionContext ||
                first instanceof CSharpParser.Record_definitionContext || first instanceof CSharpParser.Union_definitionContext ||
                first instanceof CSharpParser.Delegate_definitionContext || first instanceof CSharpParser.Extension_definitionContext) {
            LangTypeDeclaration nested = buildType(declaration, (ParserRuleContext) first, attributes, modifiers, namespaceName, type);
            if (nested != null) {
                type.addNestedType(nested);
            }
        }
        else if (member.constant_declaration() != null) {
            CSharpParser.Constant_declarationContext constant = member.constant_declaration();
            for (CSharpParser.Constant_declaratorContext declarator : constant.constant_declarators().constant_declarator()) {
                LangSingleVariableDeclaration field = field(declarator.identifier(), declarator.expression(), declarator, constant.type_());
                field.addModifier(new LangSimpleName(constant.CONST().getText(), PositionUtils.getPositionInfo(constant.CONST().getSymbol())));
                finishField(field, attributes, modifiers, type);
                field.setFinal(true);
                type.addField(field);
            }
        }
        else if (member.typed_member_declaration() != null) {
            addTypedMember(type, attributes, modifiers, member.typed_member_declaration(), declaration);
        }
        else if (member.constructor_declaration() != null) {
            CSharpParser.Constructor_declarationContext constructor = member.constructor_declaration();
            LangMethodDeclaration method = LangASTNodeFactory.createMethodDeclaration(constructor.identifier().getText(), declaration,
                    parameters(constructor.formal_parameter_list()), body(constructor.body(), false));
            method.setConstructor(true);
            finishMember(method, attributes, modifiers, type, declaration);
            type.addMethod(method);
        }
        else if (member.method_declaration() != null) {
            //void M()
            CSharpParser.Method_declarationContext methodDeclaration = member.method_declaration();
            LangMethodDeclaration method = method(methodDeclaration, declaration, false);
            method.setReturnTypeAnnotation("void");
            method.setReturnTypePositionInfo(PositionUtils.getPositionInfo(member.VOID().getSymbol()));
            finishMember(method, attributes, modifiers, type, declaration);
            type.addMethod(method);
        }
        else if (member.operator_declaration() != null) {
            //C# 14: void operator +=(T x)
            LangMethodDeclaration method = operator(member.operator_declaration(), declaration);
            method.setReturnTypeAnnotation("void");
            finishMember(method, attributes, modifiers, type, declaration);
            type.addMethod(method);
        }
        else if (member.conversion_operator_declarator() != null) {
            //public static implicit operator string(Name n) => n.Value;
            CSharpParser.Conversion_operator_declaratorContext conversion = member.conversion_operator_declarator();
            String kind = conversion.IMPLICIT() != null ? "implicit" : "explicit";
            List<LangSingleVariableDeclaration> parameters = new ArrayList<>();
            parameters.add(parameter(conversion.fixed_parameter()));
            LangMethodDeclaration method = LangASTNodeFactory.createMethodDeclaration(kind + " operator " + conversion.type_().getText(), declaration, parameters, body(member.body(), true));
            method.setReturnTypeAnnotation(conversion.type_().getText());
            method.setReturnTypePositionInfo(PositionUtils.getPositionInfo(conversion.type_()));
            finishMember(method, attributes, modifiers, type, declaration);
            type.addMethod(method);
        }
        else if (member.event_declaration() != null) {
            event(type, attributes, modifiers, member.event_declaration(), declaration);
        }
    }

    //the members of a C# 14 extension block are what the compiler generates, static methods of the enclosing class,
    //which take the receiver as their first parameter, unless they are static, i.e., Twice(list : List<T>, x : int) of
    //extension<T>(List<T> list) { public int Twice(int x) => x * list.Count; }, as a classic extension method static int Twice<T>(this List<T> list, int x);
    //the block's type parameters are the type parameters of each member, and a property is its accessors, as an indexer
    private void extensionBlock(LangTypeDeclaration type, CSharpParser.Extension_definitionContext extension, String namespaceName) {
        LangTypeDeclaration block = new LangTypeDeclaration();
        addClassMembers(block, extension.class_body(), namespaceName);
        List<LangMethodDeclaration> members = new ArrayList<>(block.getMethods());
        for (LangPropertyDeclaration property : block.getProperties()) {
            List<LangMethodDeclaration> accessors = new ArrayList<>();
            if (property.getGetter() != null) {
                accessors.add(property.getGetter());
            }
            if (property.getSetter() != null) {
                accessors.add(property.getSetter());
            }
            accessors.sort(java.util.Comparator.comparingInt(LangMethodDeclaration::getStartChar));
            if (!accessors.isEmpty() && accessors.get(0).getStartChar() > property.getStartChar()) {
                //the first accessor takes the comments before the property, i.e., its /// lines
                accessors.get(0).setMemberPositionInfo(property.getPositionInfo());
            }
            members.addAll(accessors);
        }
        members.sort(java.util.Comparator.comparingInt(LangMethodDeclaration::getStartChar));
        for (LangMethodDeclaration member : members) {
            if (extension.type_parameter_list() != null) {
                List<LangASTNode> typeParameters = new ArrayList<>();
                for (CSharpParser.Type_parameterContext parameter : extension.type_parameter_list().type_parameter()) {
                    typeParameters.add(LangASTNodeFactory.createSingleVariableDeclaration(parameter.identifier().getText(), null, parameter.identifier(), PositionUtils.getPositionInfo(parameter)));
                }
                typeParameters.addAll(member.getTypeParameters());
                member.getTypeParameters().clear();
                member.getTypeParameters().addAll(typeParameters);
            }
            //a static member, or a member of a block whose receiver has no name, i.e., extension(Assert) { public static void Ok() {...} }, has no receiver parameter
            if (!member.isStatic() && extension.identifier() != null) {
                LangSingleVariableDeclaration receiver = LangASTNodeFactory.createSingleVariableDeclaration(extension.identifier().getText(), null, extension.identifier(),
                        PositionUtils.getPositionInfo(extension.type_().start, extension.identifier()));
                receiver.setParameter(true);
                receiver.setTypeName(extension.type_().getText(), PositionUtils.getPositionInfo(extension.type_()));
                if (extension.parameter_modifier() != null) {
                    for (int i = 0; i < extension.parameter_modifier().getChildCount(); i++) {
                        if (extension.parameter_modifier().getChild(i) instanceof TerminalNode terminal) {
                            receiver.addModifier(new LangSimpleName(terminal.getText(), PositionUtils.getPositionInfo(terminal.getSymbol())));
                        }
                    }
                }
                member.getParameters().add(0, receiver);
                member.addChild(receiver);
            }
            member.setStatic(true);
            type.addMethod(member);
        }
    }

    //a field-like event is a field with the event modifier, one per declarator, i.e., public event EventHandler A, B;
    //an event with accessors is an attribute located at its declaration, as a property, and its accessors are the methods the compiler generates,
    //i.e., add_Changed(EventHandler value) and remove_Changed(EventHandler value) of event EventHandler Changed { add {...} remove {...} },
    //which are not linked to the attribute, as they are neither a getter nor a setter
    private void event(LangTypeDeclaration type, CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers,
                       CSharpParser.Event_declarationContext event, ParserRuleContext declaration) {
        LangSimpleName keyword = new LangSimpleName(event.EVENT().getText(), PositionUtils.getPositionInfo(event.EVENT().getSymbol()));
        if (event.variable_declarators() != null) {
            for (CSharpParser.Variable_declaratorContext declarator : event.variable_declarators().variable_declarator()) {
                LangSingleVariableDeclaration field = field(declarator.identifier(), declarator.variable_initializer(), declarator, event.type_());
                finishField(field, attributes, modifiers, type);
                field.addModifier(keyword);
                type.addField(field);
            }
            return;
        }
        String typeText = event.type_().getText();
        CSharpParser.Member_nameContext name = event.member_name();
        LangPropertyDeclaration attribute = new LangPropertyDeclaration(new LangSimpleName(name.getText(), PositionUtils.getPositionInfo(name)), typeText,
                PositionUtils.getPositionInfo(event.type_()), PositionUtils.getPositionInfo(declaration));
        addAttributes(attribute, attributes);
        List<LangSimpleName> keywords = modifiers(modifiers);
        keywords.forEach(attribute::addModifier);
        attribute.addModifier(keyword);
        attribute.setVisibility(visibility(keywords, type.isInterface() ? Visibility.PUBLIC : Visibility.PRIVATE));
        type.addProperty(attribute);
        //an explicit interface implementation keeps its interface, i.e., INotifyPropertyChanged.add_PropertyChanged
        int dot = name.getText().lastIndexOf('.');
        String qualifier = name.getText().substring(0, dot + 1);
        String simpleName = name.getText().substring(dot + 1);
        CSharpParser.Event_accessor_declarationsContext accessors = event.event_accessor_declarations();
        //the first accessor is written in event_accessor_declarations itself, the second one in its own rule
        String firstKeyword = accessors.ADD() != null ? "add" : "remove";
        eventAccessor(type, qualifier + firstKeyword + "_" + simpleName, PositionUtils.getPositionInfo(accessors.start, accessors.event_accessor_body()),
                accessors.event_accessor_body(), event.type_(), modifiers, declaration);
        if (accessors.remove_accessor_declaration() != null) {
            CSharpParser.Remove_accessor_declarationContext remove = accessors.remove_accessor_declaration();
            eventAccessor(type, qualifier + "remove_" + simpleName, PositionUtils.getPositionInfo(remove), remove.event_accessor_body(), event.type_(), modifiers, declaration);
        }
        if (accessors.add_accessor_declaration() != null) {
            CSharpParser.Add_accessor_declarationContext add = accessors.add_accessor_declaration();
            eventAccessor(type, qualifier + "add_" + simpleName, PositionUtils.getPositionInfo(add), add.event_accessor_body(), event.type_(), modifiers, declaration);
        }
    }

    //the accessor takes the implicit value parameter, i.e., the handler added or removed; the attributes of the event stay with its attribute
    private void eventAccessor(LangTypeDeclaration type, String name, PositionInfo position, CSharpParser.Event_accessor_bodyContext body, CSharpParser.Type_Context eventType,
                               CSharpParser.All_member_modifiersContext modifiers, ParserRuleContext declaration) {
        LangMethodDeclaration method = new LangMethodDeclaration(position);
        method.setName(name);
        LangSingleVariableDeclaration value = LangASTNodeFactory.createSingleVariableDeclaration("value", null, position);
        value.setParameter(true);
        value.setTypeName(eventType.getText(), PositionUtils.getPositionInfo(eventType));
        method.addParameter(value);
        method.setBody(body.block() != null ? block(body.block()) : expressionBody(body.throwable_expression(), body, false));
        method.setReturnTypeAnnotation("void");
        method.setContainerPositionInfo(PositionUtils.getPositionInfo(declaration));
        finishMember(method, null, modifiers, type, declaration);
        type.addMethod(method);
    }

    private void addTypedMember(LangTypeDeclaration type, CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers,
                                CSharpParser.Typed_member_declarationContext member, ParserRuleContext declaration) {
        CSharpParser.Type_Context memberType = member.type_();
        String typeText = (member.REF() != null ? "ref " + (member.READONLY() != null ? "readonly " : "") : "") + memberType.getText();
        if (member.field_declaration() != null) {
            for (CSharpParser.Variable_declaratorContext declarator : member.field_declaration().variable_declarators().variable_declarator()) {
                LangSingleVariableDeclaration field = field(declarator.identifier(), declarator.variable_initializer(), declarator, memberType);
                finishField(field, attributes, modifiers, type);
                type.addField(field);
            }
        }
        else if (member.method_declaration() != null) {
            LangMethodDeclaration method = method(member.method_declaration(), declaration, true);
            method.setReturnTypeAnnotation(typeText);
            method.setReturnTypePositionInfo(PositionUtils.getPositionInfo(memberType));
            finishMember(method, attributes, modifiers, type, declaration);
            type.addMethod(method);
        }
        else if (member.property_declaration() != null) {
            type.addProperty(property(member.property_declaration(), typeText, memberType, attributes, modifiers, type, declaration));
        }
        else if (member.indexer_declaration() != null) {
            //an explicit interface implementation keeps its interface, i.e., IList<T>.get_Item
            String qualifier = member.namespace_or_type_name() != null ? member.namespace_or_type_name().getText() + "." : "";
            indexer(member.indexer_declaration(), qualifier, typeText, memberType, attributes, modifiers, type, declaration);
        }
        else if (member.operator_declaration() != null) {
            LangMethodDeclaration method = operator(member.operator_declaration(), declaration);
            method.setReturnTypeAnnotation(typeText);
            method.setReturnTypePositionInfo(PositionUtils.getPositionInfo(memberType));
            finishMember(method, attributes, modifiers, type, declaration);
            type.addMethod(method);
        }
    }

    //an indexer is its accessors, the methods the compiler generates, i.e., get_Item(int i) and set_Item(int i, T value) of public T this[int i] { get; set; },
    //as indexing is an operator[] method in C++, operator fun get in Kotlin and __getitem__ in Python;
    //each accessor is located at its accessor, and the getter of an expression-bodied indexer (this[int i] => a[i];) at the whole declaration
    private void indexer(CSharpParser.Indexer_declarationContext indexer, String qualifier, String typeText, CSharpParser.Type_Context memberType,
                         CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers,
                         LangTypeDeclaration type, ParserRuleContext declaration) {
        if (indexer.throwable_expression() != null) {
            LangBlock body = expressionBody(indexer.throwable_expression(), indexer, true);
            addIndexerAccessor(type, qualifier + "get_Item", PositionUtils.getPositionInfo(declaration), indexer, null, body, typeText, memberType, attributes, modifiers, declaration);
            return;
        }
        CSharpParser.Accessor_declarationsContext accessors = indexer.accessor_declarations();
        //the first accessor is written in accessor_declarations itself, the second one in its own rule
        String firstKeyword = accessors.GET() != null ? "get" : (accessors.SET() != null ? "set" : "init");
        LangMethodDeclaration first = indexerAccessor(type, qualifier, firstKeyword, PositionUtils.getPositionInfo(accessors.start, accessors.accessor_body()), accessors.accessor_body(), accessors.accessor_modifier(),
                indexer, typeText, memberType, attributes, modifiers, declaration);
        //the first accessor takes the comments before the indexer, i.e., its /// lines, as a property takes them
        first.setMemberPositionInfo(PositionUtils.getPositionInfo(declaration));
        if (accessors.set_accessor_declaration() != null) {
            CSharpParser.Set_accessor_declarationContext set = accessors.set_accessor_declaration();
            indexerAccessor(type, qualifier, set.SET() != null ? "set" : "init", PositionUtils.getPositionInfo(set), set.accessor_body(), set.accessor_modifier(),
                    indexer, typeText, memberType, attributes, modifiers, declaration);
        }
        if (accessors.get_accessor_declaration() != null) {
            CSharpParser.Get_accessor_declarationContext get = accessors.get_accessor_declaration();
            indexerAccessor(type, qualifier, "get", PositionUtils.getPositionInfo(get), get.accessor_body(), get.accessor_modifier(),
                    indexer, typeText, memberType, attributes, modifiers, declaration);
        }
    }

    //an accessor without a body (get; of an interface or abstract indexer) is a method without a body
    private LangMethodDeclaration indexerAccessor(LangTypeDeclaration type, String qualifier, String keyword, PositionInfo position, CSharpParser.Accessor_bodyContext body,
                                 CSharpParser.Accessor_modifierContext modifier, CSharpParser.Indexer_declarationContext indexer, String typeText,
                                 CSharpParser.Type_Context memberType, CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers,
                                 ParserRuleContext declaration) {
        boolean getter = keyword.equals("get");
        LangBlock block = body.block() != null ? block(body.block()) : (body.throwable_expression() != null ? expressionBody(body.throwable_expression(), body, getter) : null);
        LangMethodDeclaration method = addIndexerAccessor(type, qualifier + (getter ? "get" : "set") + "_Item", position, indexer, getter ? null : typeText, block,
                typeText, memberType, attributes, modifiers, declaration);
        if (modifier != null) {
            List<LangSimpleName> keywords = new ArrayList<>();
            for (int i = 0; i < modifier.getChildCount(); i++) {
                if (modifier.getChild(i) instanceof TerminalNode terminal) {
                    keywords.add(new LangSimpleName(terminal.getText(), PositionUtils.getPositionInfo(terminal.getSymbol())));
                }
            }
            keywords.forEach(method::addModifier);
            method.setVisibility(visibility(keywords, method.getVisibility()));
        }
        return method;
    }

    //the index parameters, and the implicit value parameter of a setter
    private LangMethodDeclaration addIndexerAccessor(LangTypeDeclaration type, String name, PositionInfo position, CSharpParser.Indexer_declarationContext indexer,
                                                     String valueType, LangBlock body, String typeText, CSharpParser.Type_Context memberType,
                                                     CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers,
                                                     ParserRuleContext declaration) {
        LangMethodDeclaration method = new LangMethodDeclaration(position);
        method.setName(name);
        parameters(indexer.formal_parameter_list()).forEach(method::addParameter);
        if (valueType != null) {
            LangSingleVariableDeclaration value = LangASTNodeFactory.createSingleVariableDeclaration("value", null, position);
            value.setParameter(true);
            value.setTypeName(valueType, PositionUtils.getPositionInfo(memberType));
            method.addParameter(value);
        }
        if (body != null) {
            method.setBody(body);
        }
        method.setReturnTypeAnnotation(valueType == null ? typeText : "void");
        if (valueType == null) {
            method.setReturnTypePositionInfo(PositionUtils.getPositionInfo(memberType));
        }
        finishMember(method, attributes, modifiers, type, declaration);
        type.addMethod(method);
        return method;
    }

    private LangMethodDeclaration method(CSharpParser.Method_declarationContext method, ParserRuleContext declaration, boolean returnsValue) {
        LangBlock body;
        if (method.method_body() != null) {
            body = method.method_body().block() != null ? block(method.method_body().block()) : null;
        }
        else {
            body = expressionBody(method.throwable_expression(), method, returnsValue);
        }
        //an explicit interface implementation keeps its interface, i.e., IDisposable.Dispose
        LangMethodDeclaration declarationNode = LangASTNodeFactory.createMethodDeclaration(method.method_member_name().getText(), declaration, parameters(method.formal_parameter_list()), body);
        if (method.type_parameter_list() != null) {
            for (CSharpParser.Type_parameterContext parameter : method.type_parameter_list().type_parameter()) {
                declarationNode.getTypeParameters().add(LangASTNodeFactory.createSingleVariableDeclaration(parameter.identifier().getText(), null, parameter.identifier(), PositionUtils.getPositionInfo(parameter)));
            }
        }
        return declarationNode;
    }

    private LangMethodDeclaration operator(CSharpParser.Operator_declarationContext operator, ParserRuleContext declaration) {
        List<LangSingleVariableDeclaration> parameters = new ArrayList<>();
        for (CSharpParser.Fixed_parameterContext parameter : operator.fixed_parameter()) {
            parameters.add(parameter(parameter));
        }
        String name = "operator " + (operator.CHECKED() != null ? "checked " : "") + operator.overloadable_operator().getText();
        return LangASTNodeFactory.createMethodDeclaration(name, declaration, parameters, body(operator.body(), true));
    }

    private LangPropertyDeclaration property(CSharpParser.Property_declarationContext property, String typeText, CSharpParser.Type_Context memberType,
                                             CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers,
                                             LangTypeDeclaration type, ParserRuleContext declaration) {
        CSharpParser.Member_nameContext name = property.member_name();
        LangSimpleName nameNode = new LangSimpleName(name.getText(), PositionUtils.getPositionInfo(name));
        LangPropertyDeclaration propertyNode = new LangPropertyDeclaration(nameNode, typeText, PositionUtils.getPositionInfo(memberType), PositionUtils.getPositionInfo(declaration));
        addAttributes(propertyNode, attributes);
        List<LangSimpleName> keywords = modifiers(modifiers);
        keywords.forEach(propertyNode::addModifier);
        propertyNode.setVisibility(visibility(keywords, type.isInterface() ? Visibility.PUBLIC : Visibility.PRIVATE));
        if (property.throwable_expression() != null) {
            //public int Count => items.Count; is a property with a getter
            //located at the whole declaration, as the getter of an expression-bodied indexer
            LangMethodDeclaration getter = LangASTNodeFactory.createMethodDeclaration("get_" + name.getText(), declaration, new ArrayList<>(), expressionBody(property.throwable_expression(), property, true));
            getter.setReturnTypeAnnotation(typeText);
            getter.setReturnTypePositionInfo(propertyNode.getTypePositionInfo());
            getter.setVisibility(propertyNode.getVisibility());
            propertyNode.getAccessorKeywords().add("get");
            propertyNode.setGetter(getter);
        }
        else {
            CSharpParser.Accessor_declarationsContext accessors = property.accessor_declarations();
            //the first accessor is written in accessor_declarations itself, the second one in its own rule
            String firstKeyword = accessors.GET() != null ? "get" : (accessors.SET() != null ? "set" : "init");
            //located from its keyword to the end of its body, as the first accessor of an indexer
            accessor(propertyNode, firstKeyword, accessors.accessor_body(), accessors.accessor_modifier(), PositionUtils.getPositionInfo(accessors.start, accessors.accessor_body()), typeText);
            if (accessors.set_accessor_declaration() != null) {
                CSharpParser.Set_accessor_declarationContext set = accessors.set_accessor_declaration();
                accessor(propertyNode, set.SET() != null ? "set" : "init", set.accessor_body(), set.accessor_modifier(), PositionUtils.getPositionInfo(set), typeText);
            }
            if (accessors.get_accessor_declaration() != null) {
                CSharpParser.Get_accessor_declarationContext get = accessors.get_accessor_declaration();
                accessor(propertyNode, "get", get.accessor_body(), get.accessor_modifier(), PositionUtils.getPositionInfo(get), typeText);
            }
            if (property.variable_initializer() != null) {
                propertyNode.setInitializer(code(property.variable_initializer()));
            }
        }
        return propertyNode;
    }

    //an accessor with a body or an expression body is a custom getter or setter, i.e., get => field; set { field = value; }
    private void accessor(LangPropertyDeclaration property, String keyword, CSharpParser.Accessor_bodyContext body, CSharpParser.Accessor_modifierContext modifier,
                          PositionInfo position, String typeText) {
        property.getAccessorKeywords().add(keyword);
        if (body.block() == null && body.throwable_expression() == null) {
            return;
        }
        boolean getter = keyword.equals("get");
        LangBlock block = body.block() != null ? block(body.block()) : expressionBody(body.throwable_expression(), body, getter);
        List<LangSingleVariableDeclaration> parameters = new ArrayList<>();
        if (!getter) {
            //the implicit value parameter of a setter
            LangSingleVariableDeclaration value = LangASTNodeFactory.createSingleVariableDeclaration("value", null, position);
            value.setParameter(true);
            value.setTypeName(typeText, property.getTypePositionInfo());
            parameters.add(value);
        }
        LangMethodDeclaration method = new LangMethodDeclaration(position);
        method.setName(keyword + "_" + property.getName());
        parameters.forEach(method::addParameter);
        method.setBody(block);
        method.setReturnTypeAnnotation(getter ? typeText : "void");
        if (getter) {
            //the type of the property is the return type of its getter, as for an indexer
            method.setReturnTypePositionInfo(property.getTypePositionInfo());
        }
        Visibility visibility = property.getVisibility();
        if (modifier != null) {
            List<LangSimpleName> keywords = new ArrayList<>();
            for (int i = 0; i < modifier.getChildCount(); i++) {
                if (modifier.getChild(i) instanceof TerminalNode terminal) {
                    keywords.add(new LangSimpleName(terminal.getText(), PositionUtils.getPositionInfo(terminal.getSymbol())));
                }
            }
            keywords.forEach(method::addModifier);
            visibility = visibility(keywords, visibility);
        }
        method.setVisibility(visibility);
        method.setStatic(property.hasModifier("static"));
        if (getter) {
            property.setGetter(method);
        }
        else {
            property.setSetter(method);
        }
    }

    private LangSingleVariableDeclaration field(CSharpParser.IdentifierContext name, ParserRuleContext initializer, ParserRuleContext declarator, CSharpParser.Type_Context type) {
        LangASTNode value = code(initializer);
        LangSingleVariableDeclaration field = LangASTNodeFactory.createSingleVariableDeclaration(name.getText(), value, name, PositionUtils.getPositionInfo(declarator));
        field.setTypeName(type.getText(), PositionUtils.getPositionInfo(type));
        field.setAttribute(true);
        return field;
    }

    private void finishField(LangSingleVariableDeclaration field, CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers, LangTypeDeclaration type) {
        addAttributes(field, attributes);
        for (LangSimpleName keyword : modifiers(modifiers)) {
            field.addModifier(keyword);
        }
        field.setFinal(field.hasModifier("readonly") || field.hasModifier("const"));
    }

    //the attributes, modifiers and flags of a method, constructor, destructor or operator
    private void finishMember(LangMethodDeclaration method, CSharpParser.AttributesContext attributes, CSharpParser.All_member_modifiersContext modifiers,
                              LangTypeDeclaration type, ParserRuleContext declaration) {
        List<LangAnnotation> annotations = annotations(attributes);
        if (!annotations.isEmpty()) {
            //which also adds them as children of the method
            method.setLangAnnotations(annotations);
        }
        List<LangSimpleName> keywords = modifiers(modifiers);
        keywords.forEach(method::addModifier);
        boolean interfaceMember = type.isInterface();
        method.setVisibility(visibility(keywords, interfaceMember ? Visibility.PUBLIC : Visibility.PRIVATE));
        method.setStatic(method.hasModifier("static"));
        method.setFinal(method.hasModifier("sealed"));
        method.setAsync(method.hasModifier("async"));
        method.setNative(method.hasModifier("extern"));
        method.setAbstract(method.hasModifier("abstract") || (interfaceMember && method.getBody() == null && !method.hasModifier("static")));
    }

    //a function declared in a body, i.e., static int Square(int x) => x * x;
    public LangMethodDeclaration localFunction(CSharpParser.Local_function_declarationContext ctx) {
        CSharpParser.Local_function_headerContext header = ctx.local_function_header();
        CSharpParser.Local_function_bodyContext bodyContext = ctx.local_function_body();
        boolean returnsValue = header.return_type().getText().equals("void") == false;
        LangBlock body = null;
        if (bodyContext.block() != null) {
            body = block(bodyContext.block());
        }
        else if (bodyContext.throwable_expression() != null) {
            body = expressionBody(bodyContext.throwable_expression(), bodyContext, returnsValue);
        }
        LangMethodDeclaration method = LangASTNodeFactory.createMethodDeclaration(header.identifier().getText(), ctx, parameters(header.formal_parameter_list()), body);
        setReturnType(method, header.return_type());
        if (header.type_parameter_list() != null) {
            for (CSharpParser.Type_parameterContext parameter : header.type_parameter_list().type_parameter()) {
                method.getTypeParameters().add(LangASTNodeFactory.createSingleVariableDeclaration(parameter.identifier().getText(), null, parameter.identifier(), PositionUtils.getPositionInfo(parameter)));
            }
        }
        List<LangAnnotation> annotations = annotations(header.attributes());
        if (!annotations.isEmpty()) {
            //which also adds them as children of the method
            method.setLangAnnotations(annotations);
        }
        if (header.local_function_modifiers() != null) {
            for (int i = 0; i < header.local_function_modifiers().getChildCount(); i++) {
                if (header.local_function_modifiers().getChild(i) instanceof TerminalNode terminal) {
                    method.addModifier(new LangSimpleName(terminal.getText(), PositionUtils.getPositionInfo(terminal.getSymbol())));
                }
            }
        }
        method.setVisibility(Visibility.PRIVATE);
        method.setStatic(method.hasModifier("static"));
        method.setAsync(method.hasModifier("async"));
        return method;
    }

    /** Parameters **/

    private List<LangSingleVariableDeclaration> parameters(CSharpParser.Formal_parameter_listContext list) {
        List<LangSingleVariableDeclaration> parameters = new ArrayList<>();
        if (list == null) {
            return parameters;
        }
        if (list.fixed_parameters() != null) {
            for (CSharpParser.Fixed_parameterContext parameter : list.fixed_parameters().fixed_parameter()) {
                LangSingleVariableDeclaration declaration = parameter(parameter);
                if (declaration != null) {
                    parameters.add(declaration);
                }
            }
        }
        if (list.parameter_array() != null) {
            //params int[] values
            CSharpParser.Parameter_arrayContext array = list.parameter_array();
            LangSingleVariableDeclaration declaration = LangASTNodeFactory.createSingleVariableDeclaration(array.identifier().getText(), null, array.identifier(), PositionUtils.getPositionInfo(array));
            declaration.setParameter(true);
            declaration.setVarArgs(true);
            declaration.setTypeName(array.type_().getText(), PositionUtils.getPositionInfo(array.type_()));
            addAttributes(declaration, array.attributes());
            declaration.addModifier(new LangSimpleName(array.PARAMS().getText(), PositionUtils.getPositionInfo(array.PARAMS().getSymbol())));
            parameters.add(declaration);
        }
        return parameters;
    }

    //a parameter with its modifiers ref, out, in, this, scoped and readonly, and its default value
    private LangSingleVariableDeclaration parameter(CSharpParser.Fixed_parameterContext parameter) {
        CSharpParser.Arg_declarationContext argument = parameter.arg_declaration();
        if (argument == null) {
            //__arglist
            return null;
        }
        LangASTNode defaultValue = code(argument.expression());
        LangSingleVariableDeclaration declaration = LangASTNodeFactory.createSingleVariableDeclaration(argument.identifier().getText(), defaultValue, argument.identifier(), PositionUtils.getPositionInfo(parameter));
        declaration.setParameter(true);
        declaration.setTypeName(argument.type_().getText(), PositionUtils.getPositionInfo(argument.type_()));
        addAttributes(declaration, parameter.attributes());
        if (parameter.parameter_modifier() != null) {
            for (int i = 0; i < parameter.parameter_modifier().getChildCount(); i++) {
                if (parameter.parameter_modifier().getChild(i) instanceof TerminalNode terminal) {
                    declaration.addModifier(new LangSimpleName(terminal.getText(), PositionUtils.getPositionInfo(terminal.getSymbol())));
                }
            }
        }
        return declaration;
    }

    private void setReturnType(LangMethodDeclaration method, CSharpParser.Return_typeContext returnType) {
        method.setReturnTypeAnnotation(returnType.getText());
        method.setReturnTypePositionInfo(PositionUtils.getPositionInfo(returnType));
    }

    /** Bodies **/

    private LangASTNode code(ParserRuleContext context) {
        return context != null ? mainBuilder.expression(context) : null;
    }

    private LangBlock block(CSharpParser.BlockContext block) {
        return mainBuilder.block(block);
    }

    private LangBlock body(CSharpParser.BodyContext body, boolean returnsValue) {
        if (body == null) {
            return null;
        }
        if (body.block() != null) {
            return block(body.block());
        }
        if (body.throwable_expression() != null) {
            return expressionBody(body.throwable_expression(), body, returnsValue);
        }
        return null;
    }

    //an expression body => e is a block with the statement return e; or e;
    private LangBlock expressionBody(CSharpParser.Throwable_expressionContext expression, ParserRuleContext context, boolean returnsValue) {
        LangASTNode value = code(expression);
        List<LangASTNode> statements = new ArrayList<>();
        if (value != null) {
            statements.add(returnsValue ? LangASTNodeFactory.createReturnStatement(value, expression) : LangASTNodeFactory.createExpressionStatement(value, expression));
        }
        return LangASTNodeFactory.createBlock(expression, statements);
    }

    /** Attributes and modifiers **/

    //each attribute is a child of the declaration once, i.e., [Theory] [TestCase(1)] gives two annotations
    private void addAttributes(LangDeclaration declaration, CSharpParser.AttributesContext attributes) {
        List<LangAnnotation> annotations = annotations(attributes);
        if (declaration instanceof LangTypeDeclaration type) {
            if (!annotations.isEmpty()) {
                //which also adds them as children of the type
                type.setLangAnnotations(annotations);
            }
        }
        else {
            for (LangAnnotation annotation : annotations) {
                declaration.addChild(annotation);
            }
        }
    }

    private List<LangAnnotation> annotations(CSharpParser.AttributesContext attributes) {
        List<LangAnnotation> result = new ArrayList<>();
        if (attributes == null) {
            return result;
        }
        for (CSharpParser.Attribute_sectionContext section : attributes.attribute_section()) {
            for (CSharpParser.AttributeContext attribute : section.attribute_list().attribute()) {
                LangSimpleName name = LangASTNodeFactory.createSimpleName(attribute.namespace_or_type_name().getText(), attribute.namespace_or_type_name());
                LangAnnotation annotation = LangASTNodeFactory.createAnnotation(attribute, name);
                for (CSharpParser.Attribute_argumentContext argument : attribute.attribute_argument()) {
                    LangASTNode value = code(argument.expression());
                    if (value == null) {
                        continue;
                    }
                    if (argument.identifier() != null) {
                        annotation.addMemberValuePair(argument.identifier().getText(), value);
                    }
                    else {
                        annotation.addArgument(value);
                    }
                }
                result.add(annotation);
            }
        }
        return result;
    }

    private static List<LangSimpleName> modifiers(CSharpParser.All_member_modifiersContext modifiers) {
        List<LangSimpleName> keywords = new ArrayList<>();
        if (modifiers == null) {
            return keywords;
        }
        for (CSharpParser.All_member_modifierContext modifier : modifiers.all_member_modifier()) {
            Token token = modifier.getStart();
            keywords.add(new LangSimpleName(token.getText(), PositionUtils.getPositionInfo(token)));
        }
        return keywords;
    }

    //protected internal and private protected are both PROTECTED, as the model has no combined visibilities
    private static Visibility visibility(List<LangSimpleName> keywords, Visibility defaultVisibility) {
        boolean isPublic = false, isProtected = false, isPrivate = false, isInternal = false;
        for (LangSimpleName keyword : keywords) {
            switch (keyword.getIdentifier()) {
                case "public" -> isPublic = true;
                case "protected" -> isProtected = true;
                case "private" -> isPrivate = true;
                case "internal" -> isInternal = true;
                default -> { }
            }
        }
        if (isPublic) {
            return Visibility.PUBLIC;
        }
        if (isProtected) {
            return Visibility.PROTECTED;
        }
        if (isPrivate) {
            return Visibility.PRIVATE;
        }
        if (isInternal) {
            return Visibility.INTERNAL;
        }
        return defaultVisibility;
    }

    /** Text **/

    private static int endIndex(ParseTree tree) {
        if (tree instanceof TerminalNode terminal) {
            return terminal.getSymbol().getStopIndex() + 1;
        }
        return ((ParserRuleContext) tree).getStop().getStopIndex() + 1;
    }

    private static String text(ParserRuleContext context, int start, int end) {
        if (end <= start) {
            return "";
        }
        return context.getStart().getInputStream().getText(new org.antlr.v4.runtime.misc.Interval(start, end - 1));
    }
}
