package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;

import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLEnumConstant;
import gr.uom.java.xmi.diff.UMLCommentListDiff;
import gr.uom.java.xmi.diff.UMLJavadocDiff;
import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.Helpers;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.matchers.statement.LeafMatcher;
import org.refactoringminer.astDiff.matchers.statement.IgnoringTypeLeafMatcher;
import org.refactoringminer.astDiff.matchers.statement.ObjectTypeMatcher;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import org.refactoringminer.util.PathFileUtils;

import java.util.List;
import java.util.Optional;

/* Created by pourya on 2024-05-22*/
public class FieldDeclarationMatcher extends OptimizationAwareMatcher {


    private final UMLAttribute originalAttribute;
    private final UMLAttribute movedAttribute;
    private final Optional<UMLJavadocDiff> umlJavadocDiff;
    private final UMLCommentListDiff umlCommentListDiff;
    private final Constants LANG1;
    private final Constants LANG2;
    private Tree srcFieldDeclaration;
    private Tree dstFieldDeclaration;

    //the initializers are mapped to each other by the initializer mapper of the attribute diff
    private boolean initializerMapped;

    public void setInitializerMapped(boolean initializerMapped) {
        this.initializerMapped = initializerMapped;
    }

    //the declaration of one attribute is an assignment mapped to a statement of the other class, so the field declaration of the other attribute has no counterpart,
    //i.e., this._txnId = event.txn_id || null; mapped to this.txnId = event.txn_id || null; and private txnId: string = null; (matrix-js-sdk 17dc1bda event.js)
    private boolean declarationMappedAsStatement;

    public void setDeclarationMappedAsStatement(boolean declarationMappedAsStatement) {
        this.declarationMappedAsStatement = declarationMappedAsStatement;
    }

    public FieldDeclarationMatcher(UMLAttribute originalAttribute, UMLAttribute movedAttribute, Optional<UMLJavadocDiff> umlJavadocDiff, UMLCommentListDiff umlCommentListDiff, Constants LANG1, Constants LANG2) {
        this.originalAttribute = originalAttribute;
        this.movedAttribute = movedAttribute;
        this.umlJavadocDiff = umlJavadocDiff;
        this.umlCommentListDiff = umlCommentListDiff;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }

    public FieldDeclarationMatcher(OptimizationData optimizationData, UMLAttribute originalAttribute, UMLAttribute movedAttribute, Optional<UMLJavadocDiff> umlJavadocDiff, UMLCommentListDiff umlCommentListDiff, Constants LANG1, Constants LANG2) {
        super(optimizationData);
        this.originalAttribute = originalAttribute;
        this.movedAttribute = movedAttribute;
        this.umlJavadocDiff = umlJavadocDiff;
        this.umlCommentListDiff = umlCommentListDiff;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }

    @Override
    public void matchAndUpdateOptimizationStore(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        if (declarationMappedAsStatement)
            return;
        processFieldDeclaration(srcTree, dstTree, originalAttribute, movedAttribute, mappingStore);
    }

    public Tree getSrcFieldDeclaration() {
        return srcFieldDeclaration;
    }

    public Tree getDstFieldDeclaration() {
        return dstFieldDeclaration;
    }

    private static boolean typedefFunctionDeclarator(Tree attribute, Constants LANG) {
        return attribute.getType().name.equals(LANG.FUNCTION_DECLARATOR) && attribute.getParent() != null && attribute.getParent().getType().name.equals(LANG.TYPE_DEFINITION);
    }

    //the template declarations around two concepts, with their keywords and parameters, i.e., template<typename T> in template<typename T> concept C = true;
    private void matchTemplateDeclarations(Tree parent1, Tree parent2, ExtendedMultiMappingStore mappingStore) {
        if (parent1 != null && parent1.getType().name.equals(LANG1.TEMPLATE_DECLARATION) &&
                parent2 != null && parent2.getType().name.equals(LANG2.TEMPLATE_DECLARATION)) {
            mappingStore.addMapping(parent1, parent2);
            com.github.gumtreediff.utils.Pair<Tree, Tree> templates = Helpers.findPairOfType(parent1, parent2, LANG1.TEMPLATE_KEYWORD, LANG2.TEMPLATE_KEYWORD);
            if (templates != null) {
                mappingStore.addMapping(templates.first, templates.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> templateParameterLists = Helpers.findPairOfType(parent1, parent2, LANG1.TEMPLATE_PARAMETER_LIST, LANG2.TEMPLATE_PARAMETER_LIST);
            if (templateParameterLists != null) {
                mappingStore.addMappingRecursively(templateParameterLists.first, templateParameterLists.second);
            }
        }
    }

    private void processFieldDeclaration(Tree srcTree, Tree dstTree, UMLAttribute srcUMLAttribute,UMLAttribute dstUMLAttribute, ExtendedMultiMappingStore mappingStore) {

        Tree srcAttr = TreeUtilFunctions.findByLocationInfo(srcTree, srcUMLAttribute.getLocationInfo(), LANG1);
        Tree dstAttr = TreeUtilFunctions.findByLocationInfo(dstTree, dstUMLAttribute.getLocationInfo(), LANG2);
        if (srcAttr == null || dstAttr == null) return;
        //a C++ enumerator, a Kotlin enum entry or class parameter is its own declaration, and not the field declaring its enum in a class, i.e., A = 1 in enum E { A = 1 };
        Tree srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.ENUMERATOR);
        Tree dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.ENUMERATOR);
        if (srcFieldDeclaration == null && (srcAttr.getType().name.equals(LANG1.ENUM_ENTRY) || srcAttr.getType().name.equals(LANG1.CLASS_PARAMETER))) {
            srcFieldDeclaration = srcAttr;
        }
        if (dstFieldDeclaration == null && (dstAttr.getType().name.equals(LANG2.ENUM_ENTRY) || dstAttr.getType().name.equals(LANG2.CLASS_PARAMETER))) {
            dstFieldDeclaration = dstAttr;
        }
        if (srcFieldDeclaration == null) {
            srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.FIELD_DECLARATION);
        }
        if (dstFieldDeclaration == null) {
            dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.FIELD_DECLARATION);
        }
        //a C# field-like event, i.e., public event EventHandler Changed;
        if (srcFieldDeclaration == null) {
            srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.EVENT_FIELD_DECLARATION);
        }
        if (dstFieldDeclaration == null) {
            dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.EVENT_FIELD_DECLARATION);
        }
        //a C# property or event with accessors is its own declaration, i.e., public int Count { get; set; } of public int Count;
        if (srcFieldDeclaration == null && LANG1.isPropertyOrEventDeclaration(srcAttr.getType().name)) {
            srcFieldDeclaration = srcAttr;
        }
        if (dstFieldDeclaration == null && LANG2.isPropertyOrEventDeclaration(dstAttr.getType().name)) {
            dstFieldDeclaration = dstAttr;
        }
        if (srcFieldDeclaration == null) {
            srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.DECLARATION);
        }
        if (dstFieldDeclaration == null) {
            dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.DECLARATION);
        }
        if (srcFieldDeclaration == null) {
            srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.ENUM_CONSTANT_DECLARATION);
        }
        if (dstFieldDeclaration == null) {
            dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.ENUM_CONSTANT_DECLARATION);
        }
        //handle fields expanded with macro, located at the call or at its statement, i.e., DEFINE_PROP(bool, decorate, true, EFFECT) without a semicolon
        if (srcFieldDeclaration == null && (srcAttr.getType().name.equals(LANG1.METHOD_INVOCATION) || srcAttr.getType().name.equals(LANG1.EXPRESSION_STATEMENT))) {
            srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.EXPRESSION_STATEMENT);
        }
        if (dstFieldDeclaration == null && (dstAttr.getType().name.equals(LANG2.METHOD_INVOCATION) || dstAttr.getType().name.equals(LANG2.EXPRESSION_STATEMENT))) {
            dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.EXPRESSION_STATEMENT);
        }
        //handle Record Components (SingleVariableDeclaration)
        if (srcFieldDeclaration == null) {
            srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.RECORD_COMPONENT);
        }
        if (dstFieldDeclaration == null) {
            dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.RECORD_COMPONENT);
        }
        //handle lexical declarations in TypeScript
        if (srcFieldDeclaration == null && srcAttr.getType().name.equals(LANG1.VARIABLE_DECLARATOR)) {
            srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.LEXICAL_DECLARATION);
        }
        if (dstFieldDeclaration == null && dstAttr.getType().name.equals(LANG2.VARIABLE_DECLARATOR)) {
            dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.LEXICAL_DECLARATION);
        }
        //and the var declarations, i.e., var game: Game<...>; in namespace globalThis {...} (pf2e 9f1447ab)
        if (srcFieldDeclaration == null && srcAttr.getType().name.equals(LANG1.VARIABLE_DECLARATOR) && srcAttr.getParent() != null && srcAttr.getParent().getType().name.equals(LANG1.VARIABLE_DECLARATION)) {
            srcFieldDeclaration = srcAttr.getParent();
        }
        if (dstFieldDeclaration == null && dstAttr.getType().name.equals(LANG2.VARIABLE_DECLARATOR) && dstAttr.getParent() != null && dstAttr.getParent().getType().name.equals(LANG2.VARIABLE_DECLARATION)) {
            dstFieldDeclaration = dstAttr.getParent();
        }
        //a C++ concept is its own declaration in its template declaration, i.e., concept C = true; in template<typename T> concept C = true;
        if (srcFieldDeclaration == null && srcAttr.getType().name.equals(LANG1.CONCEPT_DEFINITION) && dstAttr.getType().name.equals(LANG2.CONCEPT_DEFINITION)) {
            srcFieldDeclaration = srcAttr;
            dstFieldDeclaration = dstAttr;
            matchTemplateDeclarations(srcAttr.getParent(), dstAttr.getParent(), mappingStore);
        }
        //the C++ type definitions are their own declarations, i.e., typedef int T;
        if (srcFieldDeclaration == null) {
            srcFieldDeclaration = TreeUtilFunctions.getParentUntilType(srcAttr, LANG1.TYPE_DEFINITION);
        }
        if (dstFieldDeclaration == null) {
            dstFieldDeclaration = TreeUtilFunctions.getParentUntilType(dstAttr, LANG2.TYPE_DEFINITION);
        }
        this.srcFieldDeclaration = srcFieldDeclaration;
        this.dstFieldDeclaration = dstFieldDeclaration;
        new CommentMatcher(optimizationData, umlCommentListDiff, LANG1, LANG2).match(srcTree, dstTree, mappingStore);
        Helpers.matchRustAttributes(srcTree, dstTree, srcUMLAttribute.getAnnotations(), dstUMLAttribute.getAnnotations(), LANG1, LANG2, mappingStore);
        if (srcFieldDeclaration != null && dstFieldDeclaration != null && srcFieldDeclaration.getMetrics().hash == dstFieldDeclaration.getMetrics().hash) {
            //IsoStructural can't be a good idea here, i.e. anonymous class
            mappingStore.addMappingRecursively(srcFieldDeclaration, dstFieldDeclaration);
            //the documentation before the declaration, which is not one of its children, i.e., the /// lines of a C# field
            if (srcUMLAttribute.getJavadoc() != null && dstUMLAttribute.getJavadoc() != null &&
                    srcUMLAttribute.getJavadoc().getLocationInfo().getStartOffset() < srcFieldDeclaration.getPos() &&
                    dstUMLAttribute.getJavadoc().getLocationInfo().getStartOffset() < dstFieldDeclaration.getPos()) {
                new JavaDocMatcher(optimizationData, srcUMLAttribute.getJavadoc(), dstUMLAttribute.getJavadoc(), umlJavadocDiff, LANG1, LANG2)
                        .match(srcTree, dstTree, mappingStore);
            }
            if(srcFieldDeclaration != null && dstFieldDeclaration != null && srcFieldDeclaration.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT) && dstFieldDeclaration.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT)) {
                mappingStore.addMapping(srcFieldDeclaration.getParent(), dstFieldDeclaration.getParent());
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcFieldDeclaration.getParent(),dstFieldDeclaration.getParent(),LANG1.EXPORT_KEYWORD,LANG2.EXPORT_KEYWORD);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                matched = Helpers.findPairOfType(srcFieldDeclaration.getParent(),dstFieldDeclaration.getParent(),LANG1.DEFAULT_KEYWORD,LANG2.DEFAULT_KEYWORD);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                ClassDeclarationMatcher.processParentInternalModule(srcFieldDeclaration.getParent(), dstFieldDeclaration.getParent(), mappingStore, LANG1, LANG2);
            }
            ClassDeclarationMatcher.processParentInternalModule(srcFieldDeclaration, dstFieldDeclaration, mappingStore, LANG1, LANG2);
            boolean isMovedAttribute = !srcUMLAttribute.getClassName().equals(dstUMLAttribute.getClassName());
            if(PathFileUtils.isCppFile(srcUMLAttribute.getLocationInfo().getFilePath()) && PathFileUtils.isCppFile(dstUMLAttribute.getLocationInfo().getFilePath()) &&
                    srcUMLAttribute.getLocationInfo().getFilePath().equals(dstUMLAttribute.getLocationInfo().getFilePath()) && !isMovedAttribute) {
                ClassDeclarationMatcher.handleParentNamespace(srcAttr, dstAttr, mappingStore, LANG1, LANG2);
            }
            return;
        }
        if (srcAttr.getMetrics().hash == dstAttr.getMetrics().hash) {
            mappingStore.addMappingRecursively(srcAttr,dstAttr);
        }

        if(srcFieldDeclaration != null && dstFieldDeclaration != null && PathFileUtils.isKotlinFile(srcUMLAttribute.getLocationInfo().getFilePath())) {
            //the leading comments are matched by the CommentMatcher and JavaDocMatcher, i.e., /** doc */ val x = 1 and val x = 1,
            //while the enum entries are not paired by position, as their bodies may differ in structure
            if(srcFieldDeclaration.getType().equals(dstFieldDeclaration.getType()) && !srcFieldDeclaration.getType().name.equals(LANG1.ENUM_ENTRY)) {
                mappingStore.addMapping(srcFieldDeclaration,dstFieldDeclaration);
                List<Tree> srcChildren = childrenAfterComments(srcFieldDeclaration, LANG1);
                List<Tree> dstChildren = childrenAfterComments(dstFieldDeclaration, LANG2);
                if(srcChildren.size() == dstChildren.size()) {
                    for(int i = 0; i < srcChildren.size(); i++) {
                        matchByPosition(srcChildren.get(i), dstChildren.get(i), mappingStore);
                    }
                }
            }
        }
        else if(Constants.isCrossLanguage(LANG1, LANG2)) {
            JavaToKotlinMigration.handleFieldDeclarationMapping(mappingStore, srcAttr, dstAttr, srcFieldDeclaration, dstFieldDeclaration, LANG1, LANG2, optimizationData.getDeferredFlattenings());
        }
        if(srcFieldDeclaration != null && dstFieldDeclaration != null && srcFieldDeclaration.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT) && dstFieldDeclaration.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT)) {
            mappingStore.addMapping(srcFieldDeclaration.getParent(), dstFieldDeclaration.getParent());
            com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcFieldDeclaration.getParent(),dstFieldDeclaration.getParent(),LANG1.EXPORT_KEYWORD,LANG2.EXPORT_KEYWORD);
            if(matched != null) {
                mappingStore.addMapping(matched.first, matched.second);
            }
            matched = Helpers.findPairOfType(srcFieldDeclaration.getParent(),dstFieldDeclaration.getParent(),LANG1.DEFAULT_KEYWORD,LANG2.DEFAULT_KEYWORD);
            if(matched != null) {
                mappingStore.addMapping(matched.first, matched.second);
            }
            ClassDeclarationMatcher.processParentInternalModule(srcFieldDeclaration.getParent(), dstFieldDeclaration.getParent(), mappingStore, LANG1, LANG2);
        }
        ClassDeclarationMatcher.processParentInternalModule(srcFieldDeclaration, dstFieldDeclaration, mappingStore, LANG1, LANG2);
        if((srcAttr.getType().name.equals(LANG1.PROPERTY_SIGNATURE) && dstAttr.getType().name.equals(LANG2.PROPERTY_SIGNATURE)) ||
                (LANG1.isFieldDefinition(srcAttr.getType().name) && LANG2.isFieldDefinition(dstAttr.getType().name)) ||
                (srcAttr.getType().name.equals(LANG1.SHORTHAND_PROPERTY_IDENTIFIER) && dstAttr.getType().name.equals(LANG2.SHORTHAND_PROPERTY_IDENTIFIER)) ||
                (srcAttr.getType().name.equals(LANG1.PAIR) && dstAttr.getType().name.equals(LANG2.PAIR)) ||
                (srcAttr.getType().name.equals(LANG1.ENUM_ASSIGNMENT) && dstAttr.getType().name.equals(LANG2.ENUM_ASSIGNMENT)) ||
                //the TypeScript enum members without initializers, i.e., LEADING in enum COMMENT_TYPE { LEADING, INNER, TRAILING }
                (enumMemberName(srcAttr, LANG1) && enumMemberName(dstAttr, LANG2)) ||
                (srcAttr.getType().name.equals(LANG1.SPREAD_ELEMENT) && dstAttr.getType().name.equals(LANG2.SPREAD_ELEMENT)) ||
                (srcAttr.getType().name.equals(LANG1.INIT_DECLARATOR) && dstAttr.getType().name.equals(LANG2.INIT_DECLARATOR)) ||
                (srcAttr.getType().name.equals(LANG1.ARRAY_DECLARATOR) && dstAttr.getType().name.equals(LANG2.ARRAY_DECLARATOR)) ||
                (srcAttr.getType().name.equals(LANG1.FIELD_IDENTIFIER) && dstAttr.getType().name.equals(LANG2.FIELD_IDENTIFIER)) ||
                (srcAttr.getType().name.equals(LANG1.TYPE_IDENTIFIER) && dstAttr.getType().name.equals(LANG2.TYPE_IDENTIFIER)) ||
                //the C++ types of functions declared by a typedef, i.e., (*fp)(int x) in typedef int (*fp)(int x);
                (typedefFunctionDeclarator(srcAttr, LANG1) && typedefFunctionDeclarator(dstAttr, LANG2)) ||
                (srcAttr.getType().name.equals(LANG1.ENUMERATOR) && dstAttr.getType().name.equals(LANG2.ENUMERATOR)) ||
                //the C# enum members, i.e., RGB in private enum IMAGETYPE { RGB, RGBA }
                (srcAttr.getType().name.equals(LANG1.ENUM_MEMBER_DECLARATION) && dstAttr.getType().name.equals(LANG2.ENUM_MEMBER_DECLARATION)) ||
                (srcAttr.getType().name.equals(LANG1.INDEX_SIGNATURE) && dstAttr.getType().name.equals(LANG2.INDEX_SIGNATURE))) {
            if(srcAttr.getParent() != null && dstAttr.getParent() != null) {
                int index1 = srcAttr.getParent().getChildPosition(srcAttr);
                int index2 = dstAttr.getParent().getChildPosition(dstAttr);
                if(srcAttr.getParent().getChildren().size() > index1+1 && srcAttr.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                        dstAttr.getParent().getChildren().size() > index2+1 && dstAttr.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                    Tree t1 = srcAttr.getParent().getChild(index1+1);
                    Tree t2 = dstAttr.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
                else if(srcAttr.getParent().getChildren().size() > index1+1 && srcAttr.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                        dstAttr.getParent().getChildren().size() > index2+1 && dstAttr.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                    Tree t1 = srcAttr.getParent().getChild(index1+1);
                    Tree t2 = dstAttr.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
                if(srcAttr.getParent().getType().name.equals(LANG1.TYPE_DEFINITION) && dstAttr.getParent().getType().name.equals(LANG2.TYPE_DEFINITION)) {
                    mappingStore.addMapping(srcAttr.getParent(), dstAttr.getParent());
                    //the semicolons ending the type definitions, also after the end of a prototype macro, i.e., ) ; of typedef int (*f) OF((int x));
                    Tree lastChild1 = srcAttr.getParent().getChild(srcAttr.getParent().getChildren().size()-1);
                    Tree lastChild2 = dstAttr.getParent().getChild(dstAttr.getParent().getChildren().size()-1);
                    if(lastChild1.getType().name.equals(LANG1.SEMICOLON) && lastChild2.getType().name.equals(LANG2.SEMICOLON)) {
                        mappingStore.addMapping(lastChild1,lastChild2);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcAttr.getParent(),dstAttr.getParent(),LANG1.TYPEDEF,LANG2.TYPEDEF);
                    if(matched != null) {
                        mappingStore.addMapping(matched.first, matched.second);
                    }
                    matched = Helpers.findPairOfType(srcAttr.getParent(),dstAttr.getParent(), LANG1.TYPE_IDENTIFIER, LANG2.TYPE_IDENTIFIER);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(srcAttr.getParent(),dstAttr.getParent(), LANG1.PRIMITIVE_TYPE, LANG2.PRIMITIVE_TYPE);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(srcAttr.getParent(),dstAttr.getParent(), LANG1.QUALIFIED_IDENTIFIER, LANG2.QUALIFIED_IDENTIFIER);
                    if (matched != null) {
                        mappingStore.addMappingRecursively(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(srcAttr.getParent(),dstAttr.getParent(), LANG1.DEPENDENT_TYPE, LANG2.DEPENDENT_TYPE);
                    if (matched != null) {
                        mappingStore.addMappingRecursively(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(srcAttr.getParent(),dstAttr.getParent(), LANG1.SEMICOLON, LANG2.SEMICOLON);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                }
            }
            mappingStore.addMapping(srcAttr, dstAttr);
            com.github.gumtreediff.utils.Pair<Tree, Tree> optionals = Helpers.findPairOfType(srcAttr,dstAttr, LANG1.OPTIONAL_KEYWORD, LANG2.OPTIONAL_KEYWORD);
            if(optionals != null) {
                mappingStore.addMapping(optionals.first,optionals.second);
            }
            //the readonly modifiers of the modified properties, i.e., readonly items: EmbeddedCollection<ItemPF2e> -> readonly items: EmbeddedCollection<ItemPF2e<this>> (pf2e 4a785a63)
            com.github.gumtreediff.utils.Pair<Tree, Tree> readonlyKeywords = Helpers.findPairOfType(srcAttr,dstAttr, LANG1.READONLY_KEYWORD, LANG2.READONLY_KEYWORD);
            if(readonlyKeywords != null) {
                mappingStore.addMapping(readonlyKeywords.first,readonlyKeywords.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> type_annotations = Helpers.findPairOfType(srcAttr,dstAttr, LANG1.TYPE_ANNOTATION, LANG2.TYPE_ANNOTATION);
            if(type_annotations != null) {
                mappingStore.addMapping(type_annotations.first,type_annotations.second);
                com.github.gumtreediff.utils.Pair<Tree, Tree> colons = Helpers.findPairOfType(type_annotations.first,type_annotations.second, LANG1.COLON, LANG2.COLON);
                if(colons != null) {
                    mappingStore.addMapping(colons.first, colons.second);
                }
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> colons = Helpers.findPairOfType(srcAttr,dstAttr, LANG1.COLON, LANG2.COLON);
            if(colons != null) {
                mappingStore.addMapping(colons.first, colons.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> member_expressions = Helpers.findPairOfType(srcAttr,dstAttr, LANG1.MEMBER_EXPRESSION, LANG2.MEMBER_EXPRESSION);
            if(member_expressions != null) {
                mappingStore.addMappingRecursively(member_expressions.first, member_expressions.second);
            }
        }
        mappingStore.addMapping(srcFieldDeclaration,dstFieldDeclaration);
        if(srcFieldDeclaration != null && srcFieldDeclaration.getType().name.equals(LANG1.LEXICAL_DECLARATION) && dstFieldDeclaration != null && dstFieldDeclaration.getType().name.equals(LANG2.LEXICAL_DECLARATION)) {
            com.github.gumtreediff.utils.Pair<Tree, Tree> constKeywords = Helpers.findPairOfType(srcFieldDeclaration,dstFieldDeclaration, LANG1.CONST_KEYWORD, LANG2.CONST_KEYWORD);
            if(constKeywords != null) {
                mappingStore.addMapping(constKeywords.first, constKeywords.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> semicolons = Helpers.findPairOfType(srcFieldDeclaration,dstFieldDeclaration, LANG1.SEMICOLON, LANG2.SEMICOLON);
            if(semicolons != null) {
                mappingStore.addMapping(semicolons.first, semicolons.second);
            }
        }
        //the declaration and semicolon of a C# field, i.e., CultureInfo UsCulture = new CultureInfo("en-US") and ; of private static readonly CultureInfo UsCulture = new CultureInfo("en-US");
        //the event keyword of two C# events, field-like or with accessors, i.e., public event EventHandler Changed;
        if(srcFieldDeclaration != null && dstFieldDeclaration != null) {
            com.github.gumtreediff.utils.Pair<Tree, Tree> events = Helpers.findPairOfType(srcFieldDeclaration,dstFieldDeclaration, LANG1.EVENT_KEYWORD, LANG2.EVENT_KEYWORD);
            if(events != null) {
                mappingStore.addMapping(events.first, events.second);
            }
        }
        if(srcFieldDeclaration != null && dstFieldDeclaration != null && (srcFieldDeclaration.getType().name.equals(LANG1.FIELD_DECLARATION) || srcFieldDeclaration.getType().name.equals(LANG1.EVENT_FIELD_DECLARATION)) &&
                (dstFieldDeclaration.getType().name.equals(LANG2.FIELD_DECLARATION) || dstFieldDeclaration.getType().name.equals(LANG2.EVENT_FIELD_DECLARATION))) {
            com.github.gumtreediff.utils.Pair<Tree, Tree> declarations = Helpers.findPairOfType(srcFieldDeclaration,dstFieldDeclaration, LANG1.VARIABLE_DECLARATION, LANG2.VARIABLE_DECLARATION);
            if(declarations != null) {
                mappingStore.addMapping(declarations.first, declarations.second);
                com.github.gumtreediff.utils.Pair<Tree, Tree> semicolons = Helpers.findPairOfType(srcFieldDeclaration,dstFieldDeclaration, LANG1.SEMICOLON, LANG2.SEMICOLON);
                if(semicolons != null) {
                    mappingStore.addMapping(semicolons.first, semicolons.second);
                }
            }
        }
        //the modified var declarations, i.e., var game: Game<...>; with other type arguments in namespace globalThis {...} (pf2e)
        if(srcFieldDeclaration != null && srcFieldDeclaration.getType().name.equals(LANG1.VARIABLE_DECLARATION) && dstFieldDeclaration != null && dstFieldDeclaration.getType().name.equals(LANG2.VARIABLE_DECLARATION)) {
            com.github.gumtreediff.utils.Pair<Tree, Tree> varKeywords = Helpers.findPairOfType(srcFieldDeclaration,dstFieldDeclaration, LANG1.VAR_KEYWORD, LANG2.VAR_KEYWORD);
            if(varKeywords != null) {
                mappingStore.addMapping(varKeywords.first, varKeywords.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> semicolons = Helpers.findPairOfType(srcFieldDeclaration,dstFieldDeclaration, LANG1.SEMICOLON, LANG2.SEMICOLON);
            if(semicolons != null) {
                mappingStore.addMapping(semicolons.first, semicolons.second);
            }
        }
        matchFieldAllModifiers(srcFieldDeclaration,dstFieldDeclaration,srcUMLAttribute,dstUMLAttribute,mappingStore);
        matchFieldAnnotations(srcFieldDeclaration, dstFieldDeclaration, mappingStore);
        if (srcUMLAttribute.getType().getLocationInfo() == null || dstUMLAttribute.getType().getLocationInfo() == null) {
            if (srcUMLAttribute instanceof UMLEnumConstant && dstUMLAttribute instanceof UMLEnumConstant) {
                //JavaDocs are mapped as well.
                new LeafMatcher(LANG1, LANG2).match(srcAttr,dstAttr,mappingStore);
                new JavaDocMatcher(optimizationData, srcUMLAttribute.getJavadoc(), dstUMLAttribute.getJavadoc(), umlJavadocDiff, LANG1, LANG2)
                .match(srcTree, dstTree, mappingStore);
                return;
            }
        }
        if(!Constants.isCrossLanguage(LANG1, LANG2)) {
            Tree srcType = TreeUtilFunctions.findByLocationInfo(srcTree,srcUMLAttribute.getType().getLocationInfo(),LANG1);
            Tree dstType = TreeUtilFunctions.findByLocationInfo(dstTree,dstUMLAttribute.getType().getLocationInfo(),LANG2);

            boolean membersMatchedByName = false;
            if (srcType != null && dstType != null && srcType.isIsoStructuralTo(dstType)) {
                mappingStore.addMappingRecursively(srcType,dstType);
            }
            else if (srcType != null && dstType != null && srcType.getType().name.equals(LANG1.OBJECT_TYPE) && dstType.getType().name.equals(LANG2.OBJECT_TYPE)) {
                //the members of a changed object type are matched by their names, and their comments are left to the comment matching,
                //i.e., schemas: { ...; FillInView: {...} } -> schemas: { BoardEstimates: {...}; ...; FillInView: {...} }, where the comment of FillInView is not the comment of the added BoardEstimates
                new ObjectTypeMatcher(LANG1, LANG2).match(srcType,dstType,mappingStore);
                membersMatchedByName = true;
            }
            else {
                new LeafMatcher(LANG1, LANG2).match(srcType,dstType,mappingStore);
            }
            if (srcType != null && dstType != null)
                Helpers.matchTypeQualifiers(srcType, dstType, srcUMLAttribute.getType().toQualifiedString(), dstUMLAttribute.getType().toQualifiedString(), LANG1, LANG2, mappingStore);
            Tree srcVarDeclaration = TreeUtilFunctions.findByLocationInfo(srcTree,srcUMLAttribute.getVariableDeclaration().getLocationInfo(),LANG1);
            Tree dstVarDeclaration = TreeUtilFunctions.findByLocationInfo(dstTree,dstUMLAttribute.getVariableDeclaration().getLocationInfo(),LANG2);
            //a C# property or event that is its own declaration is mapped to the declaration of a field, and not to its declarator,
            //i.e., public ISessionManager SessionManager { get; private set; } -> private readonly ISessionManager _sessionManager; (jellyfin 9fff4b060e)
            boolean srcOwnDeclaration = srcVarDeclaration != null && LANG1.isPropertyOrEventDeclaration(srcVarDeclaration.getType().name);
            boolean dstOwnDeclaration = dstVarDeclaration != null && LANG2.isPropertyOrEventDeclaration(dstVarDeclaration.getType().name);
            if (srcOwnDeclaration == dstOwnDeclaration)
                mappingStore.addMapping(srcVarDeclaration,dstVarDeclaration);
            if (matchAssignmentWithField(srcVarDeclaration, dstVarDeclaration, mappingStore)) {
                //the receiver of the assigned attribute is left unmapped
            }
            else if (initializerMapped && srcVarDeclaration != null && dstVarDeclaration != null && !srcVarDeclaration.getChildren().isEmpty() && !dstVarDeclaration.getChildren().isEmpty()) {
                //the leaves of the initializers are matched through the initializer mapper, i.e., the object literals of StyleSheet.create({...}) through their attributes
                new LeafMatcher(LANG1, LANG2).match(firstChildAfterComments(srcVarDeclaration, LANG1),firstChildAfterComments(dstVarDeclaration, LANG2),mappingStore);
                com.github.gumtreediff.utils.Pair<Tree, Tree> equalOperators = Helpers.findPairOfType(srcVarDeclaration,dstVarDeclaration, LANG1.EQUAL_OPERATOR, LANG2.EQUAL_OPERATOR);
                if (equalOperators != null)
                    mappingStore.addMapping(equalOperators.first,equalOperators.second);
                //the name of a class field follows its modifiers, i.e., propTypes in static propTypes = {...} (compass 5f1e7cdb create-index-modal.jsx)
                com.github.gumtreediff.utils.Pair<Tree, Tree> propertyNames = Helpers.findPairOfType(srcVarDeclaration,dstVarDeclaration, LANG1.PROPERTY_IDENTIFIER, LANG2.PROPERTY_IDENTIFIER);
                if (propertyNames != null)
                    mappingStore.addMapping(propertyNames.first,propertyNames.second);
            }
            else if (PathFileUtils.isKotlinFile(srcUMLAttribute.getLocationInfo().getFilePath()))
                matchLeavesAtSameLambdaDepth(srcVarDeclaration, dstVarDeclaration, mappingStore);
            else if (membersMatchedByName)
                new IgnoringTypeLeafMatcher(LANG1, LANG2, srcType, dstType).match(srcVarDeclaration,dstVarDeclaration,mappingStore);
            else
                new LeafMatcher(LANG1, LANG2).match(srcVarDeclaration,dstVarDeclaration,mappingStore);
            //the name of a class field becoming private with a # name, or the reverse, i.e., private translations -> #translations (pf2e 4a785a63)
            com.github.gumtreediff.utils.Pair<Tree, Tree> privateNames = Helpers.findPairOfType(srcVarDeclaration,dstVarDeclaration, LANG1.PROPERTY_IDENTIFIER, LANG2.PRIVATE_PROPERTY_IDENTIFIER);
            if (privateNames == null)
                privateNames = Helpers.findPairOfType(srcVarDeclaration,dstVarDeclaration, LANG1.PRIVATE_PROPERTY_IDENTIFIER, LANG2.PROPERTY_IDENTIFIER);
            if (privateNames != null && !mappingStore.isSrcMapped(privateNames.first) && !mappingStore.isDstMapped(privateNames.second))
                mappingStore.addMapping(privateNames.first,privateNames.second);
            new JavaDocMatcher(optimizationData, srcUMLAttribute.getJavadoc(), dstUMLAttribute.getJavadoc(), umlJavadocDiff, LANG1, LANG2)
                    .match(srcTree, dstTree, mappingStore);
            if (srcVarDeclaration != null && dstVarDeclaration != null) {
                Tree srcFirstChild = firstChildAfterComments(srcVarDeclaration, LANG1);
                Tree dstFirstChild = firstChildAfterComments(dstVarDeclaration, LANG2);
                if (srcFirstChild != null && dstFirstChild != null && srcFirstChild.getType().name.equals(dstFirstChild.getType().name))
                    mappingStore.addMapping(srcFirstChild,dstFirstChild);
            }
        }
        else {
            new JavaDocMatcher(optimizationData, srcUMLAttribute.getJavadoc(), dstUMLAttribute.getJavadoc(), umlJavadocDiff, LANG1, LANG2)
                    .match(srcTree, dstTree, mappingStore);
        }
        boolean isMovedAttribute = !srcUMLAttribute.getClassName().equals(dstUMLAttribute.getClassName());
        if(PathFileUtils.isCppFile(srcUMLAttribute.getLocationInfo().getFilePath()) && PathFileUtils.isCppFile(dstUMLAttribute.getLocationInfo().getFilePath()) &&
                srcUMLAttribute.getLocationInfo().getFilePath().equals(dstUMLAttribute.getLocationInfo().getFilePath()) && !isMovedAttribute) {
            ClassDeclarationMatcher.handleParentNamespace(srcAttr, dstAttr, mappingStore, LANG1, LANG2);
        }
    }

    //the assignment of an attribute to its object, i.e., C.X = value; for the static attribute X of the ES5 class C, or this.x = value; in a constructor
    private static Tree attributeAssignment(Tree declaration, Constants LANG) {
        if (declaration == null || !declaration.getType().name.equals(LANG.EXPRESSION_STATEMENT)) return null;
        Tree assignment = firstChildAfterComments(declaration, LANG);
        if (assignment != null && assignment.getType().name.equals(LANG.ASSIGNMENT_EXPRESSION) && assignment.getChildren().size() == 3 &&
                assignment.getChild(0).getType().name.equals(LANG.MEMBER_EXPRESSION) && assignment.getChild(0).getChildren().size() == 3) {
            String receiver = assignment.getChild(0).getChild(0).getType().name;
            if (receiver.equals(LANG.SIMPLE_NAME) || receiver.equals(LANG.THIS_KEYWORD))
                return assignment;
        }
        return null;
    }

    //the assigned attribute and the class field are matched by their names, and by their = and values when the field has a value,
    //while the object the attribute is assigned to and the type annotation of the field have no counterpart,
    //i.e., DeviceInfo.DeviceVerification = {...}; -> public static DeviceVerification = {...}; (matrix-js-sdk 17dc1bda deviceinfo.js)
    //and this._quaternion = null; -> private _quaternion: Quaternion | null; (egjs-view360 9faaf8f2 TiltMotionInput.js)
    private boolean matchAssignmentWithField(Tree srcDeclaration, Tree dstDeclaration, ExtendedMultiMappingStore mappingStore) {
        if (srcDeclaration == null || dstDeclaration == null) return false;
        Tree srcAssignment = attributeAssignment(srcDeclaration, LANG1);
        Tree dstAssignment = attributeAssignment(dstDeclaration, LANG2);
        Tree[] src, dst;
        if (srcAssignment != null && dstAssignment == null && LANG2.isFieldDefinition(dstDeclaration.getType().name)) {
            src = assignmentParts(srcAssignment);
            dst = fieldParts(dstDeclaration, LANG2);
        }
        else if (srcAssignment == null && dstAssignment != null && LANG1.isFieldDefinition(srcDeclaration.getType().name)) {
            src = fieldParts(srcDeclaration, LANG1);
            dst = assignmentParts(dstAssignment);
        }
        else {
            return false;
        }
        if (src[0] == null || dst[0] == null) return false;
        if (!mappingStore.isSrcMapped(src[0]) && !mappingStore.isDstMapped(dst[0]))
            mappingStore.addMapping(src[0], dst[0]);
        if (src[1] != null && dst[1] != null && !mappingStore.isSrcMapped(src[1]) && !mappingStore.isDstMapped(dst[1]))
            mappingStore.addMapping(src[1], dst[1]);
        if (src[2] != null && dst[2] != null) {
            //the values of the same kind, i.e., the object literals { 'b': null, 'f': null } and { [Direction.Backward]: null, ... }
            if (src[2].getType().name.equals(dst[2].getType().name) && !mappingStore.isSrcMapped(src[2]) && !mappingStore.isDstMapped(dst[2]))
                mappingStore.addMapping(src[2], dst[2]);
            new LeafMatcher(LANG1, LANG2).match(src[2], dst[2], mappingStore);
        }
        return true;
    }

    //the name, the = and the value of the assignment
    private static Tree[] assignmentParts(Tree assignment) {
        Tree target = assignment.getChild(0);
        return new Tree[] {target.getChild(target.getChildren().size()-1), assignment.getChild(1), assignment.getChild(2)};
    }

    //the name, the = and the value of the field, i.e., DeviceVerification, = and {...} in public static DeviceVerification = {...};,
    //where the name precedes the type annotation, i.e., x in x: number = 1, and a field without a value has no = and value
    private static Tree[] fieldParts(Tree field, Constants LANG) {
        Tree name = null, equal = null, value = null;
        List<Tree> children = field.getChildren();
        for (int i = 0; i < children.size(); i++) {
            String type = children.get(i).getType().name;
            if (equal == null && name == null && (type.equals(LANG.PROPERTY_IDENTIFIER) || type.equals(LANG.PRIVATE_PROPERTY_IDENTIFIER)))
                name = children.get(i);
            else if (equal == null && type.equals(LANG.EQUAL_OPERATOR)) {
                equal = children.get(i);
                value = i+1 < children.size() ? children.get(i+1) : null;
            }
        }
        return new Tree[] {name, equal, value};
    }

    private void matchFieldAllModifiers(Tree srcFieldDeclaration, Tree dstFieldDeclaration, UMLAttribute srcUMLAttribute, UMLAttribute dstUMLAttribute, ExtendedMultiMappingStore mappingStore) {
        if (srcFieldDeclaration == null || dstFieldDeclaration == null) return;
        matchModifiersForField(srcFieldDeclaration,dstFieldDeclaration,srcUMLAttribute.getVisibility().toString(),dstUMLAttribute.getVisibility().toString(),mappingStore);
        if (srcUMLAttribute.isFinal() && dstUMLAttribute.isFinal()) {
            matchModifierForField(srcFieldDeclaration,dstFieldDeclaration,LANG1.FINAL,mappingStore);
            //the final fields of C#, i.e., readonly in private readonly ILogger _logger;
            matchModifierForField(srcFieldDeclaration,dstFieldDeclaration,LANG1.READONLY_KEYWORD,mappingStore);
            //and its constants, i.e., const in public const string SDK_VERSION = "0.24.2";
            matchModifierForField(srcFieldDeclaration,dstFieldDeclaration,LANG1.CONST_KEYWORD,mappingStore);
        }
        if (srcUMLAttribute.isVolatile() && dstUMLAttribute.isVolatile())
            matchModifierForField(srcFieldDeclaration,dstFieldDeclaration,LANG1.VOLATILE,mappingStore);
        if (srcUMLAttribute.isVolatile() && Constants.isCrossLanguage(LANG1, LANG2))
            JavaToKotlinMigration.handleVolatileMapping(mappingStore, srcFieldDeclaration, dstFieldDeclaration, LANG1, LANG2);
        if (srcUMLAttribute.isStatic() && dstUMLAttribute.isStatic())
            matchModifierForField(srcFieldDeclaration,dstFieldDeclaration,LANG1.STATIC,mappingStore);
        if (srcUMLAttribute.isTransient() && dstUMLAttribute.isTransient())
            matchModifierForField(srcFieldDeclaration,dstFieldDeclaration,LANG1.TRANSIENT,mappingStore);
        if (srcUMLAttribute.isInline() && dstUMLAttribute.isInline())
            matchModifierForField(srcFieldDeclaration,dstFieldDeclaration,LANG1.INLINE,mappingStore);
        if (srcUMLAttribute.isConstexpr() && dstUMLAttribute.isConstexpr())
            matchModifierForField(srcFieldDeclaration,dstFieldDeclaration,LANG1.CONSTEXPR,mappingStore);
    }

    private void matchFieldAnnotations(Tree srcFieldDeclaration, Tree dstFieldDeclaration, ExtendedMultiMappingStore mappingStore) {
        //TODO: add test for all the annotations
        Pair<Tree, Tree> srcAndDst = TreeUtilFunctions.populateLeftAndRightBasedOnTheFirstChildOfType(
                srcFieldDeclaration, dstFieldDeclaration,
                List.of(
                        Pair.of(LANG1.MARKER_ANNOTATION, LANG2.MARKER_ANNOTATION),
                        Pair.of(LANG1.SINGLE_MEMBER_ANNOTATION, LANG2.SINGLE_MEMBER_ANNOTATION),
                        Pair.of(LANG1.NORMAL_ANNOTATION, LANG2.NORMAL_ANNOTATION)
                )
        );
        new LeafMatcher(LANG1, LANG2).match(srcAndDst.getLeft(), srcAndDst.getRight(), mappingStore);
    }

    private void matchModifiersForField(Tree srcFieldDeclaration, Tree dstFieldDeclaration, String srcModifier, String dstModifier, ExtendedMultiMappingStore mappingStore) {
        Tree srcModifierTree = findAttributeModifierByLabel(srcFieldDeclaration, srcModifier, LANG1);
        if(srcModifierTree == null) {
            srcModifierTree = TreeUtilFunctions.findVisibility(srcFieldDeclaration, srcModifier, LANG1);
        }
        Tree dstModifierTree = findAttributeModifierByLabel(dstFieldDeclaration, dstModifier, LANG2);
        if(dstModifierTree == null) {
            dstModifierTree = TreeUtilFunctions.findVisibility(dstFieldDeclaration, dstModifier, LANG2);
        }
        if (srcModifierTree != null && dstModifierTree != null) {
            if(Constants.isCrossLanguage(LANG1, LANG2)) {
                JavaToKotlinMigration.handleModifierMapping(mappingStore, srcModifierTree, dstModifierTree, LANG1, LANG2);
            }
            else if (srcModifierTree.getType().name.equals(LANG1.MODIFIER) && dstModifierTree.getType().name.equals(LANG2.MODIFIER) && srcModifierTree.isIsomorphicTo(dstModifierTree)) {
                //a C# modifier wraps its keyword, i.e., private in modifier
                mappingStore.addMappingRecursively(srcModifierTree,dstModifierTree);
            }
            else {
                mappingStore.addMapping(srcModifierTree,dstModifierTree);
            }
        }
    }

    private void matchModifierForField(Tree srcFieldDeclaration, Tree dstFieldDeclaration, String modifier, ExtendedMultiMappingStore mappingStore) {
        Tree srcModifierTree = findAttributeModifierByLabel(srcFieldDeclaration, modifier, LANG1);
        Tree dstModifierTree = findAttributeModifierByLabel(dstFieldDeclaration, modifier, LANG2);
        if (srcModifierTree != null && dstModifierTree != null)
            mappingStore.addMappingRecursively(srcModifierTree,dstModifierTree);
    }

    private Tree findAttributeModifierByLabel(Tree anyFieldDeclaration,String label, Constants LANG) {
        if (!anyFieldDeclaration.getChildren().isEmpty()) {
            for (Tree child : anyFieldDeclaration.getChildren()) {
                if (child.getLabel().equals(label))
                    return child;
                //a C++ specifier or qualifier wraps its keyword, i.e., static in storage_class_specifier and constexpr in type_qualifier
                if ((LANG.isSpecifier(child.getType().name) || child.getType().name.equals(LANG.TYPE_QUALIFIER)) && child.getChildren().size() == 1 && child.getChild(0).getLabel().equals(label))
                    return child;
                //a C# modifier wraps its keyword, i.e., static in modifier
                if (child.getType().name.equals(LANG.MODIFIER) && child.getChildren().size() == 1 && child.getChild(0).getLabel().equals(label))
                    return child;
                if (child.getType().name.equals(LANG.VARIABLE_DECLARATION_FRAGMENT))
                    break;
            }
        }
        return null;
    }

    //the leading comments of the Kotlin property declarations, i.e., /** doc */ of /** doc */ private val x = 1
    private static List<Tree> leadingComments(Tree tree, Constants LANG) {
        List<Tree> children = tree.getChildren();
        int first = 0;
        while (first < children.size() && (children.get(first).getType().name.equals(LANG.LINE_COMMENT) || children.get(first).getType().name.equals(LANG.BLOCK_COMMENT)))
            first++;
        return children.subList(0, first);
    }

    //the children after the leading comments and before the accessors, i.e., the modifiers, val, x, =, 1 of /** doc */ private val x = 1 get() = field
    //the accessors are matched as operations
    private static List<Tree> childrenAfterComments(Tree tree, Constants LANG) {
        List<Tree> children = tree.getChildren();
        int end = 0;
        while (end < children.size() && !children.get(end).getType().name.equals(LANG.GETTER) && !children.get(end).getType().name.equals(LANG.SETTER))
            end++;
        return children.subList(Math.min(leadingComments(tree, LANG).size(), end), end);
    }

    private static Tree firstChildAfterComments(Tree tree, Constants LANG) {
        List<Tree> children = childrenAfterComments(tree, LANG);
        return children.isEmpty() ? null : children.get(0);
    }

    private static boolean enumMemberName(Tree attribute, Constants LANG) {
        return attribute.getType().name.equals(LANG.PROPERTY_IDENTIFIER) && attribute.getParent() != null && attribute.getParent().getType().name.equals(LANG.ENUM_BODY);
    }


    //pairs the nodes by position, except for the type arguments with a different structure, which are matched by the LeafMatcher,
    //as pairing them by position shifts them, i.e., Async<Result<List<Task>>> -> Async<List<Task>> pairs Result with List (architecture-samples a3d0c076)
    private void matchByPosition(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
        if(!src.getType().equals(dst.getType()) || src.isIsoStructuralTo(dst)) {
            mappingStore.addMappingRecursively(src, dst);
            return;
        }
        if(src.getType().name.equals(LANG1.TYPE_ARGUMENTS))
            return;
        //call chains of different length ending in a different call are not paired by position, as this shifts their calls,
        //i.e., HomeAdapter(homeItemData).apply {...} -> HomeAdapter(homeItemData) (BaseRecyclerViewAdapterHelper 29dc3c5f),
        //and values().map {...} -> values().map {...}.toMap() pairs map with toMap (leakcanary 84d97ed9)
        if(src.getType().name.equals(LANG1.METHOD_INVOCATION) && callChainLength(src) != callChainLength(dst) &&
                !calledName(src).equals(calledName(dst)))
            return;
        mappingStore.addMapping(src, dst);
        if(src.getChildren().size() == dst.getChildren().size()) {
            for(int i = 0; i < src.getChildren().size(); i++) {
                matchByPosition(src.getChild(i), dst.getChild(i), mappingStore);
            }
        }
    }

    //a node within a lambda is not matched with a node outside it that has already been matched, i.e., Success(it.values.toList()) within
    //savedTasks.map {...} with the call savedTasks.map {...} itself, which makes the call and its lambda look moved (architecture-samples a3d0c076)
    private void matchLeavesAtSameLambdaDepth(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
        ExtendedMultiMappingStore leafMappings = new ExtendedMultiMappingStore(src, dst, LANG1, LANG2);
        new LeafMatcher(LANG1, LANG2).match(src, dst, leafMappings);
        for (com.github.gumtreediff.matchers.Mapping mapping : leafMappings) {
            boolean mapped = mappingStore.isSrcMapped(mapping.first) || mappingStore.isDstMapped(mapping.second);
            if (!mapped || enclosingLambdas(mapping.first, src) == enclosingLambdas(mapping.second, dst))
                mappingStore.addMapping(mapping.first, mapping.second);
        }
    }

    private int enclosingLambdas(Tree node, Tree root) {
        int lambdas = 0;
        for (Tree current = node; current != null && current != root; current = current.getParent())
            if (current.getType().name.equals(LANG1.LAMBDA_LITERAL))
                lambdas++;
        return lambdas;
    }

    //i.e., apply for HomeAdapter(homeItemData).apply {...}
    private String calledName(Tree call) {
        Tree name = call;
        while(!name.isLeaf())
            name = name.getChild(name == call ? 0 : name.getChildren().size() - 1);
        return name.getLabel();
    }

    //the number of calls in a chain, i.e., 2 for HomeAdapter(homeItemData).apply {...}
    private int callChainLength(Tree call) {
        int length = 1;
        while(!call.isLeaf() && call.getChild(0).getType().name.equals(LANG1.NAVIGATION_EXPRESSION) &&
                !call.getChild(0).isLeaf() && call.getChild(0).getChild(0).getType().name.equals(LANG1.METHOD_INVOCATION)) {
            call = call.getChild(0).getChild(0);
            length++;
        }
        return length;
    }
}
