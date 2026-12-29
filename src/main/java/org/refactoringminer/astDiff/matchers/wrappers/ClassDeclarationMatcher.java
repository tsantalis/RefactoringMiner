package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;

import gr.uom.java.xmi.ListCompositeType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfoProvider;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLForwardDeclaration;
import gr.uom.java.xmi.UMLImplBlock;
import gr.uom.java.xmi.UMLJavadoc;
import gr.uom.java.xmi.UMLNamedExport;
import gr.uom.java.xmi.UMLParameter;
import gr.uom.java.xmi.UMLPreprocessorStatement;
import gr.uom.java.xmi.UMLProblemDeclaration;
import gr.uom.java.xmi.UMLStaticAssertionDeclaration;
import gr.uom.java.xmi.UMLType;
import gr.uom.java.xmi.UMLTypeAlias;
import gr.uom.java.xmi.UMLTypeDeclaration;
import gr.uom.java.xmi.UMLTypeParameter;
import gr.uom.java.xmi.diff.UMLTypeParameterDiff;
import gr.uom.java.xmi.decomposition.AbstractExpression;
import gr.uom.java.xmi.decomposition.LeafExpression;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.UMLAnnotationListDiff;
import gr.uom.java.xmi.diff.UMLAttributeDiff;
import gr.uom.java.xmi.diff.UMLClassBaseDiff;
import gr.uom.java.xmi.diff.UMLClassMoveDiff;
import gr.uom.java.xmi.diff.UMLClassRenameDiff;
import gr.uom.java.xmi.diff.ExtractTypeAliasRefactoring;
import gr.uom.java.xmi.diff.UMLClassTypeAliasDiff;
import gr.uom.java.xmi.diff.UMLCommentListDiff;
import gr.uom.java.xmi.diff.UMLForwardDeclarationListDiff;
import gr.uom.java.xmi.diff.UMLJavadocDiff;
import gr.uom.java.xmi.diff.UMLNamedExportDiff;
import gr.uom.java.xmi.diff.UMLNamedExportListDiff;
import gr.uom.java.xmi.diff.UMLParameterDiff;
import gr.uom.java.xmi.diff.UMLProblemDeclarationListDiff;
import gr.uom.java.xmi.diff.UMLStaticAssertionDeclarationListDiff;
import gr.uom.java.xmi.diff.UMLTypeAliasDiff;
import gr.uom.java.xmi.diff.UMLTypeAliasListDiff;

import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.Helpers;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.matchers.statement.IgnoringCommentsLeafMatcher;
import org.refactoringminer.astDiff.matchers.statement.LeafMatcher;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import org.refactoringminer.util.PathFileUtils;
import org.refactoringminer.util.PrefixSuffixUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.refactoringminer.astDiff.utils.Helpers.findPairOfType;

/* Created by pourya on 2024-05-22*/
public class ClassDeclarationMatcher extends OptimizationAwareMatcher {

    private final UMLClassBaseDiff baseClassDiff;
    private final Constants LANG1;
    private final Constants LANG2;

    public ClassDeclarationMatcher(OptimizationData optimizationData, UMLClassBaseDiff baseClassDiff, Constants LANG1, Constants LANG2) {
        super(optimizationData);
        this.baseClassDiff = baseClassDiff;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }

    @Override
    public void matchAndUpdateOptimizationStore(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        processClassDeclarationMapping(srcTree,dstTree,baseClassDiff,mappingStore);
    }

    private void processClassDeclarationMapping(Tree srcTree, Tree dstTree, UMLClassBaseDiff classDiff, ExtendedMultiMappingStore mappingStore) {
        String[] AST_types1 = astTypes(classDiff.getOriginalClass(), LANG1);
        String[] AST_types2 = astTypes(classDiff.getNextClass(), LANG2);
        processImplBlocks(srcTree, dstTree, classDiff, mappingStore);
        //a module is the whole file
        Tree srcTypeDeclaration = classDiff.getOriginalClass().isModule() ? module(srcTree, classDiff.getOriginalClass(), LANG1) : TreeUtilFunctions.findByLocationInfo(srcTree,classDiff.getOriginalClass().getLocationInfo(),LANG1,AST_types1);
        Tree dstTypeDeclaration = classDiff.getNextClass().isModule() ? module(dstTree, classDiff.getNextClass(), LANG2) : TreeUtilFunctions.findByLocationInfo(dstTree,classDiff.getNextClass().getLocationInfo(),LANG2,AST_types2);
        if(classDiff.getTypeAliasListDiff().isPresent()) {
            processTypeAliasList(srcTree, dstTree, classDiff.getTypeAliasListDiff().get(), mappingStore);
        }
        processTypeAliasesReplacedWithAttributes(srcTree, dstTree, classDiff.getTypeAliasesReplacedWithAttributes(), mappingStore);
        if(classDiff.getNamedExportListDiff().isPresent()) {
            processNamedExportList(srcTree, dstTree, classDiff.getNamedExportListDiff().get(), mappingStore);
        }
        if (srcTypeDeclaration == null || dstTypeDeclaration == null) return;
        if (processObjectDeclarationAndEnum(srcTypeDeclaration, dstTypeDeclaration, mappingStore)) return;
        if (processEs5ClassDeclaration(srcTypeDeclaration, dstTypeDeclaration, mappingStore)) return;
        if (srcTypeDeclaration.getParent() != null && dstTypeDeclaration.getParent() != null) {
            if (srcTypeDeclaration.getParent().getType().name.equals(LANG1.TYPE_DECLARATION_STATEMENT)
                    && dstTypeDeclaration.getParent().getType().name.equals(LANG2.TYPE_DECLARATION_STATEMENT)) {
                mappingStore.addMapping(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent());
            }
            if(srcTypeDeclaration.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT) && dstTypeDeclaration.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT)) {
                mappingStore.addMapping(srcTypeDeclaration.getParent(), dstTypeDeclaration.getParent());
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(),LANG1.EXPORT_KEYWORD,LANG2.EXPORT_KEYWORD);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(), LANG1.DEFAULT_KEYWORD, LANG2.DEFAULT_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                processParentInternalModule(srcTypeDeclaration.getParent(), dstTypeDeclaration.getParent(), mappingStore, LANG1, LANG2);
            }
            else if(!srcTypeDeclaration.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT) && dstTypeDeclaration.getParent().getType().name.equals(LANG2.EXPORT_STATEMENT) &&
                    dstTypeDeclaration.getParent().getParent() != null) {
                //the exported class has the same parent as the original class, i.e., class X {} -> export default class X {}
                //the export statement is replaced with its children, so that the class contents are not moved
                Tree export2 = dstTypeDeclaration.getParent();
                Tree parent2 = export2.getParent();
                int index = parent2.getChildPosition(export2);
                parent2.getChildren().remove(index);
                for(Tree child : new ArrayList<>(export2.getChildren())) {
                    parent2.insertChild(child, index++);
                }
            }
            processParentInternalModule(srcTypeDeclaration, dstTypeDeclaration, mappingStore, LANG1, LANG2);
            if (srcTypeDeclaration.getParent().getType().name.equals(LANG1.FIELD_DECLARATION)
                    && dstTypeDeclaration.getParent().getType().name.equals(LANG2.FIELD_DECLARATION)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(),LANG1.FIELD_IDENTIFIER,LANG2.FIELD_IDENTIFIER);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> storage_class_specifiers = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(),LANG1.STORAGE_CLASS_SPECIFIER,LANG2.STORAGE_CLASS_SPECIFIER);
                if(storage_class_specifiers != null) {
                    mappingStore.addMappingRecursively(storage_class_specifiers.first, storage_class_specifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> type_qualifiers = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(),LANG1.TYPE_QUALIFIER,LANG2.TYPE_QUALIFIER);
                if(type_qualifiers != null) {
                    mappingStore.addMappingRecursively(type_qualifiers.first, type_qualifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> initializer_lists = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(),LANG1.INITIALIZER_LIST,LANG2.INITIALIZER_LIST);
                if(initializer_lists != null) {
                    mappingStore.addMappingRecursively(initializer_lists.first, initializer_lists.second);
                }
                matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(), LANG1.SEMICOLON, LANG2.SEMICOLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
            }
            if (srcTypeDeclaration.getParent().getType().name.equals(LANG1.DECLARATION)
                    && dstTypeDeclaration.getParent().getType().name.equals(LANG2.DECLARATION)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(),LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                //the initialized variables of the type, which the model does not have apart from the type, i.e., str2vns[] = {...} in struct {...} str2vns[] = {...};
                matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(),LANG1.INIT_DECLARATOR,LANG2.INIT_DECLARATOR);
                if(matched != null && !mappingStore.isSrcMapped(matched.first) && !mappingStore.isDstMapped(matched.second)) {
                    if(TreeUtilFunctions.isIsomorphicTo(matched.first, matched.second)) {
                        mappingStore.addMappingRecursively(matched.first, matched.second);
                    }
                    else {
                        new LeafMatcher(LANG1, LANG2).match(matched.first, matched.second, mappingStore);
                        mappingStore.addMapping(matched.first, matched.second);
                    }
                }
                //a local type with variables, which has no statement in the model, i.e., union {...} uu; in a function body
                Tree srcParent = srcTypeDeclaration.getParent();
                Tree dstParent = dstTypeDeclaration.getParent();
                if (srcParent.getParent() != null && srcParent.getParent().getType().name.equals(LANG1.COMPOUND_STATEMENT) &&
                        dstParent.getParent() != null && dstParent.getParent().getType().name.equals(LANG2.COMPOUND_STATEMENT)) {
                    mappingStore.addMapping(srcParent, dstParent);
                    Tree semicolon1 = srcParent.getChildren().get(srcParent.getChildren().size()-1);
                    Tree semicolon2 = dstParent.getChildren().get(dstParent.getChildren().size()-1);
                    if (semicolon1.getType().name.equals(LANG1.SEMICOLON) && semicolon2.getType().name.equals(LANG2.SEMICOLON)) {
                        mappingStore.addMapping(semicolon1, semicolon2);
                    }
                }
            }
            if (srcTypeDeclaration.getParent().getType().name.equals(LANG1.TYPE_DEFINITION)
                    && dstTypeDeclaration.getParent().getType().name.equals(LANG2.TYPE_DEFINITION)) {
                //the typedef declaring the type, i.e., typedef enum {...} block_state; of zlib deflate.c
                mappingStore.addMapping(srcTypeDeclaration.getParent(), dstTypeDeclaration.getParent());
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(),LANG1.TYPEDEF,LANG2.TYPEDEF);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(), LANG1.TYPE_IDENTIFIER, LANG2.TYPE_IDENTIFIER);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(), LANG1.PRIMITIVE_TYPE, LANG2.PRIMITIVE_TYPE);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(), LANG1.QUALIFIED_IDENTIFIER, LANG2.QUALIFIED_IDENTIFIER);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(), LANG1.DEPENDENT_TYPE, LANG2.DEPENDENT_TYPE);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent(), LANG1.SEMICOLON, LANG2.SEMICOLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                //the declarators of the type names that are not plain names, i.e., *gzFile in typedef struct gzFile_s {...} *gzFile;
                List<Tree> srcDeclarators = typedefDeclarators(srcTypeDeclaration);
                List<Tree> dstDeclarators = typedefDeclarators(dstTypeDeclaration);
                if (srcDeclarators.size() == dstDeclarators.size()) {
                    for (int i = 0; i < srcDeclarators.size(); i++) {
                        Tree srcDeclarator = srcDeclarators.get(i);
                        Tree dstDeclarator = dstDeclarators.get(i);
                        if (srcDeclarator.getType().equals(dstDeclarator.getType()) && !srcDeclarator.isLeaf() && !mappingStore.isSrcMapped(srcDeclarator) && !mappingStore.isDstMapped(dstDeclarator)) {
                            mappingStore.addMappingRecursively(srcDeclarator, dstDeclarator);
                        }
                    }
                }
            }
            if(srcTypeDeclaration.getParent() != null && dstTypeDeclaration.getParent() != null) {
                int index1 = srcTypeDeclaration.getParent().getChildPosition(srcTypeDeclaration);
                int index2 = dstTypeDeclaration.getParent().getChildPosition(dstTypeDeclaration);
                if(srcTypeDeclaration.getParent().getChildren().size() > index1+1 && srcTypeDeclaration.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                        dstTypeDeclaration.getParent().getChildren().size() > index2+1 && dstTypeDeclaration.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                    Tree t1 = srcTypeDeclaration.getParent().getChild(index1+1);
                    Tree t2 = dstTypeDeclaration.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
        }

        mappingStore.addMapping(srcTypeDeclaration,dstTypeDeclaration);
        if(srcTypeDeclaration.getParent() != null && dstTypeDeclaration.getParent() != null &&
                srcTypeDeclaration.getParent().getType().name.equals(LANG1.DECORATED_METHOD) && dstTypeDeclaration.getParent().getType().name.equals(LANG1.DECORATED_METHOD)) {
            mappingStore.addMapping(srcTypeDeclaration.getParent(),dstTypeDeclaration.getParent());
        }

        String v1 = classDiff.getOriginalClass().getVisibility().toString();
        String v2 = classDiff.getNextClass().getVisibility().toString();
        Tree tree1 = TreeUtilFunctions.findVisibility(srcTypeDeclaration, v1, LANG1);
        Tree tree2 = TreeUtilFunctions.findVisibility(dstTypeDeclaration, v2, LANG2);
        if (tree1 != null && tree2 != null)
            mappingStore.addMappingRecursively(tree1,tree2);

        Pair<Tree,Tree> matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
        if (matched != null)
            mappingStore.addMapping(matched.first,matched.second);
        matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
        if (matched != null)
            mappingStore.addMapping(matched.first,matched.second);
        //the JavaScript class name is an identifier, and the TypeScript class name a type_identifier, i.e., class X {} -> export class X {}
        matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.SIMPLE_NAME,LANG2.TYPE_IDENTIFIER);
        if (matched != null && !mappingStore.isSrcMapped(matched.first) && !mappingStore.isDstMapped(matched.second))
            mappingStore.addMapping(matched.first,matched.second);
        matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
        if (matched != null)
            mappingStore.addMappingRecursively(matched.first,matched.second);
        matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.VIRTUAL_SPECIFIER,LANG2.VIRTUAL_SPECIFIER);
        if (matched != null)
            mappingStore.addMappingRecursively(matched.first,matched.second);
        matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.TYPE_DECLARATION_KIND,LANG2.TYPE_DECLARATION_KIND);
        if (matched != null)
            mappingStore.addMapping(matched.first,matched.second);
        matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.STRUCT_KEYWORD,LANG2.STRUCT_KEYWORD);
        if (matched != null)
            mappingStore.addMapping(matched.first,matched.second);
        matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.UNION_KEYWORD,LANG2.UNION_KEYWORD);
        if (matched != null)
            mappingStore.addMapping(matched.first,matched.second);
        //the record keyword of a C# record, and the ; of a positional record without a body, i.e., internal sealed record SeederSettings(string? Password = null);
        if (LANG1.isCSharp() && LANG2.isCSharp() && srcTypeDeclaration.getType().name.equals(LANG1.RECORD_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.RECORD_DECLARATION)) {
            matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.RECORD_KEYWORD,LANG2.RECORD_KEYWORD);
            if (matched != null)
                mappingStore.addMapping(matched.first,matched.second);
            Tree srcLast = srcTypeDeclaration.getChild(srcTypeDeclaration.getChildren().size() - 1);
            Tree dstLast = dstTypeDeclaration.getChild(dstTypeDeclaration.getChildren().size() - 1);
            if (srcLast.getType().name.equals(LANG1.SEMICOLON) && dstLast.getType().name.equals(LANG2.SEMICOLON))
                mappingStore.addMapping(srcLast,dstLast);
        }
        //the delegate and ; of a C# delegate, i.e., public delegate object ActionInvokerFn(object intance, object request);,
        //whose return type and parameters are matched with its Invoke operation, which is located at the whole declaration
        if (srcTypeDeclaration.getType().name.equals(LANG1.DELEGATE_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.DELEGATE_DECLARATION)) {
            matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.DELEGATE,LANG2.DELEGATE);
            if (matched != null)
                mappingStore.addMapping(matched.first,matched.second);
            matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.SEMICOLON,LANG2.SEMICOLON);
            if (matched != null)
                mappingStore.addMapping(matched.first,matched.second);
        }
        matched = findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.MODIFIERS,LANG2.MODIFIERS);
        if (matched != null)
            mappingStore.addMapping(matched.first,matched.second);
        Pair<Tree, Tree> templateTypes = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
        if (templateTypes != null) {
            mappingStore.addMappingRecursively(templateTypes.first,templateTypes.second);
        }

        if (classDiff.getOriginalClass().isStatic() && classDiff.getNextClass().isStatic())
            new SameModifierMatcher(LANG1, LANG2, LANG1.STATIC).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        if (classDiff.getOriginalClass().isFinal() && classDiff.getNextClass().isFinal()) {
            new SameModifierMatcher(LANG1, LANG2, LANG1.FINAL).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
            //a final C# class is sealed, i.e., public sealed class SampleProvider
            new SameModifierMatcher(LANG1, LANG2, LANG1.SEALED).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        }
        if (classDiff.getOriginalClass().isAbstract() && classDiff.getNextClass().isAbstract())
            new SameModifierMatcher(LANG1, LANG2, LANG1.ABSTRACT).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        if (classDiff.getOriginalClass().isSealed() && classDiff.getNextClass().isSealed())
            new SameModifierMatcher(LANG1, LANG2, LANG1.SEALED).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        if (classDiff.getOriginalClass().isStrictfp() && classDiff.getNextClass().isStrictfp())
            new SameModifierMatcher(LANG1, LANG2, LANG1.STRICTFP).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        new SameModifierMatcher(LANG1, LANG2, LANG1.ANNOTATION).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        new SameModifierMatcher(LANG1, LANG2, LANG1.ENUM).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        new SameModifierMatcher(LANG1, LANG2, LANG1.OPEN).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        if (classDiff.getOriginalClass().isPartial() && classDiff.getNextClass().isPartial())
            new SameModifierMatcher(LANG1, LANG2, LANG1.PARTIAL_KEYWORD).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        new SameModifierMatcher(LANG1, LANG2, LANG1.DATA).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        new SameModifierMatcher(LANG1, LANG2, LANG1.COMPANION).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        new SameModifierMatcher(LANG1, LANG2, LANG1.INNER).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        new SameModifierMatcher(LANG1, LANG2, LANG1.VALUE).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);
        if (classDiff.getOriginalClass().isFunctionalInterface() && classDiff.getNextClass().isFunctionalInterface())
            new SameModifierMatcher(LANG1, LANG2, LANG1.FUN).match(srcTypeDeclaration,dstTypeDeclaration,mappingStore);

        Tree parent1 = srcTypeDeclaration.getParent();
        Tree parent2 = dstTypeDeclaration.getParent();
        if(parent1 != null && parent1.getType().name.equals(LANG1.TEMPLATE_DECLARATION) &&
                parent2 != null && parent2.getType().name.equals(LANG2.TEMPLATE_DECLARATION)) {
            mappingStore.addMapping(parent1, parent2);
            com.github.gumtreediff.utils.Pair<Tree, Tree> templates = Helpers.findPairOfType(parent1, parent2,LANG1.TEMPLATE_KEYWORD,LANG2.TEMPLATE_KEYWORD);
            if (templates != null) {
                mappingStore.addMapping(templates.first,templates.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> templateParameterLists = Helpers.findPairOfType(parent1, parent2,LANG1.TEMPLATE_PARAMETER_LIST,LANG2.TEMPLATE_PARAMETER_LIST);
            if (templateParameterLists != null) {
                mappingStore.addMappingRecursively(templateParameterLists.first,templateParameterLists.second);
            }
        }
        List<org.apache.commons.lang3.tuple.Pair<UMLTypeParameter, UMLTypeParameter>> typeParameterPairs = new ArrayList<>();
        int commonTypeParameters = 0;
        if (classDiff.getTypeParameterDiffList() != null) {
            typeParameterPairs.addAll(classDiff.getTypeParameterDiffList().getCommonTypeParameters());
            commonTypeParameters = typeParameterPairs.size();
            //the renamed type parameters and those with changed bounds, i.e., interface DocumentSheetData<T extends foundry.abstract.Document = foundry.abstract.Document>
            //-> interface DocumentSheetData<TDocument extends foundry.abstract.Document = foundry.abstract.Document> (pf2e 4a785a63 document-sheet/base.d.ts)
            for (UMLTypeParameterDiff typeParameterDiff : classDiff.getTypeParameterDiffList().getTypeParameterDiffs()) {
                typeParameterPairs.add(org.apache.commons.lang3.tuple.Pair.of(typeParameterDiff.getRemovedTypeParameter(), typeParameterDiff.getAddedTypeParameter()));
            }
        }
        for (int i = 0; i < typeParameterPairs.size(); i++) {
            org.apache.commons.lang3.tuple.Pair<UMLTypeParameter, UMLTypeParameter> commonTypeParamSet = typeParameterPairs.get(i);
            Tree srcTypeParam = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, commonTypeParamSet.getLeft().getLocationInfo(), LANG1);
            Tree dstTypeParam = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, commonTypeParamSet.getRight().getLocationInfo(), LANG2);
            if(srcTypeParam == null || dstTypeParam == null)
                continue;
            //the type parameters with the same name and a changed bound are matched like the common ones, i.e., TDocument extends NoteDocument -> TDocument extends NoteDocument<null> (pf2e 4a785a63 note.d.ts)
            if (i < commonTypeParameters || commonTypeParamSet.getLeft().getName().equals(commonTypeParamSet.getRight().getName()))
                Helpers.matchTypeParameters(srcTypeParam,dstTypeParam,mappingStore);
            else
                Helpers.matchChangedTypeParameters(srcTypeParam,dstTypeParam,mappingStore);
            //the C# list is a type_parameter_list, i.e., <TKey, TValue> of class DictionaryWrapper<TKey, TValue> (Newtonsoft.Json 44bc7ea2)
            String srcListType = srcTypeParam.getParent().getType().name;
            String dstListType = dstTypeParam.getParent().getType().name;
            if ((srcListType.equals(LANG1.TYPE_PARAMETERS) || srcListType.equals(LANG1.TYPE_PARAMETER_LIST)) && (dstListType.equals(LANG2.TYPE_PARAMETERS) || dstListType.equals(LANG2.TYPE_PARAMETER_LIST))) {
                mappingStore.addMapping(srcTypeParam.getParent(), dstTypeParam.getParent());
                matched = Helpers.findPairOfType(srcTypeParam.getParent(),dstTypeParam.getParent(),LANG1.OPENING_TAG,LANG2.OPENING_TAG);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                matched = Helpers.findPairOfType(srcTypeParam.getParent(),dstTypeParam.getParent(),LANG1.CLOSING_TAG,LANG2.CLOSING_TAG);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                int index1 = srcTypeParam.getParent().getChildPosition(srcTypeParam);
                int index2 = dstTypeParam.getParent().getChildPosition(dstTypeParam);
                if(srcTypeParam.getParent().getChildren().size() > index1+1 && srcTypeParam.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                        dstTypeParam.getParent().getChildren().size() > index2+1 && dstTypeParam.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                    Tree t1 = srcTypeParam.getParent().getChild(index1+1);
                    Tree t2 = dstTypeParam.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
        }

        //an identical type parameter list without type parameters in the model, i.e., interface CardsSource<> {...} (pf2e 4a785a63 cards-data.d.ts -> cards.d.ts)
        if (typeParameterPairs.isEmpty()) {
            Pair<Tree, Tree> typeParameterLists = Helpers.findPairOfType(srcTypeDeclaration, dstTypeDeclaration, LANG1.TYPE_PARAMETERS, LANG2.TYPE_PARAMETERS);
            if (typeParameterLists != null && !mappingStore.isSrcMapped(typeParameterLists.first) && !mappingStore.isDstMapped(typeParameterLists.second) &&
                    typeParameterLists.first.isIsomorphicTo(typeParameterLists.second)) {
                mappingStore.addMappingRecursively(typeParameterLists.first, typeParameterLists.second);
            }
        }

        if (classDiff.getPrimaryConstructorParameterListDiff().isPresent()) {
            Set<org.apache.commons.lang3.tuple.Pair<VariableDeclaration, VariableDeclaration>> pairs = classDiff.getPrimaryConstructorParameterListDiff().get().getCommonParameters();
            for (org.apache.commons.lang3.tuple.Pair<VariableDeclaration, VariableDeclaration> pair : pairs) {
                processPrimaryConstructorParameterPair(srcTypeDeclaration, dstTypeDeclaration, pair.getLeft(), pair.getRight(), mappingStore);
            }
            //the parameters with changes, i.e., a changed type
            for (UMLParameterDiff parameterDiff : classDiff.getPrimaryConstructorParameterListDiff().get().getParameterDiffList()) {
                processPrimaryConstructorParameterPair(srcTypeDeclaration, dstTypeDeclaration, parameterDiff.getRemovedParameter(), parameterDiff.getAddedParameter(), mappingStore);
            }
            Tree srcSubTree = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, classDiff.getOriginalClass().getPrimaryConstructor().get().getLocationInfo(), LANG1);
            Tree dstSubTree = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, classDiff.getNextClass().getPrimaryConstructor().get().getLocationInfo(), LANG2);
            if (srcSubTree != null && dstSubTree != null) {
                mappingStore.addMapping(srcSubTree, dstSubTree);
                new SameModifierMatcher(LANG1, LANG2, LANG1.INTERNAL).match(srcSubTree,dstSubTree,mappingStore);
                new SameModifierMatcher(LANG1, LANG2, LANG1.PRIVATE).match(srcSubTree,dstSubTree,mappingStore);
                matched = findPairOfType(srcSubTree,dstSubTree,LANG1.MODIFIERS,LANG2.MODIFIERS);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                    processPrimaryConstructorAnnotations(matched.first, matched.second, mappingStore);
                }
                matched = findPairOfType(srcSubTree,dstSubTree,LANG1.CONSTRUCTOR_KEYWORD,LANG2.CONSTRUCTOR_KEYWORD);
                if (matched != null)
                    mappingStore.addMapping(matched.first,matched.second);
            }
        }
        if(classDiff.getOriginalClass().getSuperTypeCallEntries().size() > 0 && classDiff.getNextClass().getSuperTypeCallEntries().size() > 0 &&
                classDiff.getOriginalClass().getSuperTypeCallEntries().size() == classDiff.getNextClass().getSuperTypeCallEntries().size() &&
                PathFileUtils.isCppFile(classDiff.getOriginalClass().getSourceFile()) && PathFileUtils.isCppFile(classDiff.getNextClass().getSourceFile())) {
            for(int i=0; i<classDiff.getOriginalClass().getSuperTypeCallEntries().size(); i++) {
                AbstractExpression expr1 = classDiff.getOriginalClass().getSuperTypeCallEntries().get(i);
                AbstractExpression expr2 = classDiff.getNextClass().getSuperTypeCallEntries().get(i);
                Tree srcSuperConstructorCall = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, expr1.getLocationInfo(), LANG1);
                Tree dstSuperConstructorCall = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, expr2.getLocationInfo(), LANG2);
                if(srcSuperConstructorCall == null || dstSuperConstructorCall == null)
                    continue;
                if(srcSuperConstructorCall.getType().name.equals(LANG1.FIELD_INITIALIZER) && dstSuperConstructorCall.getType().name.equals(LANG2.FIELD_INITIALIZER) && !srcSuperConstructorCall.isIsomorphicTo(dstSuperConstructorCall)) {
                    Tree argList1 = TreeUtilFunctions.findChildByType(srcSuperConstructorCall, LANG1.ARGUMENT_LIST);
                    Tree argList2 = TreeUtilFunctions.findChildByType(dstSuperConstructorCall, LANG2.ARGUMENT_LIST);
                    Pair<Tree, Tree> opening = Helpers.findPairOfType(argList1,argList2, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                    if (opening != null) {
                        mappingStore.addMapping(opening.first,opening.second);
                    }
                    Pair<Tree, Tree> closing = Helpers.findPairOfType(argList1,argList2, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                    if (closing != null) {
                        mappingStore.addMapping(closing.first,closing.second);
                    }
                    if(argList2.getChildren().size() < argList1.getChildren().size()) {
                        for(int j=0; j<argList2.getChildren().size(); j++) {
                            Tree child1 = argList1.getChild(j);
                            Tree child2 = argList2.getChild(j);
                            if(child1.isIsomorphicTo(child2)) {
                                mappingStore.addMappingRecursively(child1, child2);
                            }
                            else {
                                break;
                            }
                        }
                    }
                    else {
                        for(int j=0; j<argList1.getChildren().size(); j++) {
                            Tree child1 = argList1.getChild(j);
                            Tree child2 = argList2.getChild(j);
                            if(child1.isIsomorphicTo(child2)) {
                                mappingStore.addMappingRecursively(child1, child2);
                            }
                            else {
                                break;
                            }
                        }
                    }
                }
                else if(srcSuperConstructorCall.getType().name.equals(LANG1.METHOD_INVOCATION) && dstSuperConstructorCall.getType().name.equals(LANG2.METHOD_INVOCATION)) {
                    mappingStore.addMappingRecursively(srcSuperConstructorCall, dstSuperConstructorCall);
                    int index1 = srcSuperConstructorCall.getParent().getChildPosition(srcSuperConstructorCall);
                    int index2 = dstSuperConstructorCall.getParent().getChildPosition(dstSuperConstructorCall);
                    if(srcSuperConstructorCall.getParent().getChildren().size() > index1+1 && srcSuperConstructorCall.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                            dstSuperConstructorCall.getParent().getChildren().size() > index2+1 && dstSuperConstructorCall.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                        Tree t1 = srcSuperConstructorCall.getParent().getChild(index1+1);
                        Tree t2 = dstSuperConstructorCall.getParent().getChild(index2+1);
                        mappingStore.addMapping(t1,t2);
                    }
                }
            }
        }
        if (classDiff.getCommonFunctionType().isPresent()) {
            org.apache.commons.lang3.tuple.Pair<UMLType, UMLType> pair = classDiff.getCommonFunctionType().get();
            processFunctionTypePair(srcTypeDeclaration, dstTypeDeclaration, pair.getLeft(), pair.getRight(), mappingStore);
        }
        if(classDiff.getPreprocessorStatementListDiff().isPresent()) {
            for (org.apache.commons.lang3.tuple.Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> statementPair : classDiff.getPreprocessorStatementListDiff().get().getCommonStatements()) {
                Tree srcStatement = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, statementPair.getLeft().getLocationInfo(), LANG1);
                Tree dstStatement = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, statementPair.getRight().getLocationInfo(), LANG2);
                //make sure the preprocessor statement is matched, because TreeSitter puts nested statements under the preprocessor statement, while Eclipse CDT parser does not do the same;
                //the second child of an #else is the first code of its branch, not a condition, which mapConditionalGroup maps
                if(srcStatement != null && dstStatement != null && srcStatement.getChildren().size() > 1 && dstStatement.getChildren().size() > 1 &&
                        !srcStatement.getType().name.equals(LANG1.PREPROC_ELSE)) {
                    mappingStore.addMappingRecursively(srcStatement.getChild(1), dstStatement.getChild(1));
                }
                if(srcStatement != null && dstStatement != null && srcStatement.getChildren().size() > 0 && dstStatement.getChildren().size() > 0) {
                    mappingStore.addMapping(srcStatement.getChild(0), dstStatement.getChild(0));
                }
                if(srcStatement != null && dstStatement != null && srcStatement.getChildren().size() == 0 && dstStatement.getChildren().size() == 0) {
                    //this is #endif
                    mappingStore.addMapping(srcStatement, dstStatement);
                    if(srcStatement.getParent().getType().name.equals(LANG1.PREPROC_CALL) && dstStatement.getParent().getType().name.equals(LANG2.PREPROC_CALL)) {
                        mappingStore.addMappingRecursively(srcStatement.getParent(), dstStatement.getParent());
                    }
                }
                boolean ifDef = srcStatement != null && dstStatement != null && srcStatement.getType().name.equals(LANG1.PREPROC_IFDEF) && dstStatement.getType().name.equals(LANG2.PREPROC_IFDEF) &&
                        (classDiff.getPreprocessorStatementListDiff().get().getAddedStatements().size() > 0 || classDiff.getPreprocessorStatementListDiff().get().getRemovedStatements().size() > 0);
                if(srcStatement != null && dstStatement != null && !ifDef) {
                    mapConditionalGroup(srcStatement, dstStatement, mappingStore);
                    parent1 = srcStatement.getParent();
                    parent2 = dstStatement.getParent();
                    processParentLinkageSpecification(parent1, parent2, mappingStore);
                }
                else {
                    mappingStore.addMapping(srcStatement, dstStatement);
                    matchConditionalLinkageBraces(srcStatement, dstStatement, mappingStore);
                }
            }
            for (org.apache.commons.lang3.tuple.Pair<UMLPreprocessorStatement, UMLPreprocessorStatement> statementPair : classDiff.getPreprocessorStatementListDiff().get().getChangedStatements()) {
                Tree srcStatement = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, statementPair.getLeft().getLocationInfo(), LANG1);
                Tree dstStatement = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, statementPair.getRight().getLocationInfo(), LANG2);
                //a conditional with a changed condition, whose node contains its block, i.e., #ifndef CONFIG_ARCH_THREAD_INFO_ALLOCATOR ... #endif,
                //maps its directive and condition, and its block is matched by its own declarations
                if(srcStatement != null && dstStatement != null && statementPair.getLeft().isConditional() && statementPair.getRight().isConditional() &&
                        srcStatement.getChildren().size() > 1 && dstStatement.getChildren().size() > 1) {
                    mappingStore.addMapping(srcStatement, dstStatement);
                    mappingStore.addMapping(srcStatement.getChild(0), dstStatement.getChild(0));
                    if(srcStatement.getChild(1).isIsoStructuralTo(dstStatement.getChild(1)))
                        mappingStore.addMappingRecursively(srcStatement.getChild(1), dstStatement.getChild(1));
                    else if(srcStatement.getChild(1).getType().name.equals(dstStatement.getChild(1).getType().name))
                        //a condition with a changed shape, whose operands are matched as leaves, i.e., NETFX_CORE in #if !NETFX_CORE -> #if !(NETFX_CORE || PORTABLE) (Newtonsoft.Json 77bce8f5)
                        new LeafMatcher(LANG1, LANG2).match(srcStatement.getChild(1), dstStatement.getChild(1), mappingStore);
                    else
                        matchRenamedConditionOperand(srcStatement.getChild(1), dstStatement.getChild(1), mappingStore);
                }
                else if(!mappingStore.isSrcMapped(srcStatement) && !mappingStore.isDstMapped(dstStatement)) {
                    if(macroDefinition(srcStatement, LANG1) && macroDefinition(dstStatement, LANG2))
                        matchMacroDefinition(srcStatement, dstStatement, mappingStore);
                    //the changed rules of a Rust macro, i.e., macro_rules! ready { ... }
                    else if(srcStatement != null && dstStatement != null && srcStatement.getType().name.equals(LANG1.MACRO_DEFINITION) && dstStatement.getType().name.equals(LANG2.MACRO_DEFINITION)) {
                        mappingStore.addMapping(srcStatement, dstStatement);
                        new LeafMatcher(LANG1, LANG2).match(srcStatement, dstStatement, mappingStore);
                    }
                    else
                        mappingStore.addMappingRecursively(srcStatement, dstStatement);
                }
            }
        }
        if(classDiff.getForwardDeclarationListDiff().isPresent()) {
            UMLForwardDeclarationListDiff umlForwardDeclarationListDiff = classDiff.getForwardDeclarationListDiff().get();
            for (org.apache.commons.lang3.tuple.Pair<UMLForwardDeclaration, UMLForwardDeclaration> statementPair : umlForwardDeclarationListDiff.getCommonDeclarations()) {
                Tree srcStatement = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, statementPair.getLeft().getLocationInfo(), LANG1);
                Tree dstStatement = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, statementPair.getRight().getLocationInfo(), LANG2);
                if(srcStatement != null && dstStatement != null) {
                    mappingStore.addMappingRecursively(srcStatement, dstStatement);
                    if(srcStatement.getParent() != null && dstStatement.getParent() != null) {
                        mappingStore.addMapping(srcStatement.getParent(), dstStatement.getParent());
                        Helpers.matchTypeQualifiers(srcStatement, dstStatement, statementPair.getLeft().getType(), statementPair.getRight().getType(), LANG1, LANG2, mappingStore);
                        if(srcStatement.getParent().getType().name.equals(LANG1.TEMPLATE_DECLARATION) && dstStatement.getParent().getType().name.equals(LANG2.TEMPLATE_DECLARATION)) {
                            Pair<Tree, Tree> templates = Helpers.findPairOfType(srcStatement.getParent(), dstStatement.getParent(),LANG1.TEMPLATE_KEYWORD,LANG2.TEMPLATE_KEYWORD);
                            if (templates != null) {
                                mappingStore.addMapping(templates.first,templates.second);
                            }
                            Pair<Tree, Tree> templateParameterLists = Helpers.findPairOfType(srcStatement.getParent(), dstStatement.getParent(),LANG1.TEMPLATE_PARAMETER_LIST,LANG2.TEMPLATE_PARAMETER_LIST);
                            if (templateParameterLists != null) {
                                mappingStore.addMappingRecursively(templateParameterLists.first,templateParameterLists.second);
                            }
                        }
                        if(srcStatement.getParent().getType().name.equals(LANG1.DECLARATION_LIST) && dstStatement.getParent().getType().name.equals(LANG2.DECLARATION_LIST) &&
                                srcStatement.getParent().getParent().getType().name.equals(LANG1.NAMESPACE_DEFINITION) && dstStatement.getParent().getParent().getType().name.equals(LANG2.NAMESPACE_DEFINITION)) {
                            mappingStore.addMapping(srcStatement.getParent().getParent(), dstStatement.getParent().getParent());
                            handleParentNamespace(srcStatement, dstStatement, mappingStore, LANG1, LANG1);
                        }
                        int index1 = srcStatement.getParent().getChildPosition(srcStatement);
                        int index2 = dstStatement.getParent().getChildPosition(dstStatement);
                        if(srcStatement.getParent().getChildren().size() > index1+1 && srcStatement.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                                dstStatement.getParent().getChildren().size() > index2+1 && dstStatement.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                            Tree t1 = srcStatement.getParent().getChild(index1+1);
                            Tree t2 = dstStatement.getParent().getChild(index2+1);
                            mappingStore.addMapping(t1,t2);
                        }
                        if(srcStatement.getParent().getChildren().size() > index1+1 && srcStatement.getParent().getChild(index1+1).getType().name.equals(LANG1.FUNCTION_DECLARATOR) &&
                                dstStatement.getParent().getChildren().size() > index2+1 && dstStatement.getParent().getChild(index2+1).getType().name.equals(LANG2.FUNCTION_DECLARATOR)) {
                            Tree t1 = srcStatement.getParent().getChild(index1+1);
                            Tree t2 = dstStatement.getParent().getChild(index2+1);
                            mappingStore.addMappingRecursively(t1,t2);
                        }
                        if(srcStatement.getParent().getChildren().size() > index1+1 && srcStatement.getParent().getChild(index1+1).getType().name.equals(LANG1.POINTER_DECLARATOR) &&
                                dstStatement.getParent().getChildren().size() > index2+1 && dstStatement.getParent().getChild(index2+1).getType().name.equals(LANG2.POINTER_DECLARATOR)) {
                            Tree t1 = srcStatement.getParent().getChild(index1+1);
                            Tree t2 = dstStatement.getParent().getChild(index2+1);
                            mappingStore.addMappingRecursively(t1,t2);
                        }
                        if(srcStatement.getParent().getChildren().size() > index1+1 && srcStatement.getParent().getChild(index1+1).getType().name.equals(LANG1.FIELD_IDENTIFIER) &&
                                dstStatement.getParent().getChildren().size() > index2+1 && dstStatement.getParent().getChild(index2+1).getType().name.equals(LANG2.FIELD_IDENTIFIER)) {
                            Tree t1 = srcStatement.getParent().getChild(index1+1);
                            Tree t2 = dstStatement.getParent().getChild(index2+1);
                            mappingStore.addMappingRecursively(t1,t2);
                        }
                        int second = 2;
                        if(srcStatement.getParent().getChildren().size() > index1+second && srcStatement.getParent().getChild(index1+second).getType().name.equals(LANG1.EQUAL_OPERATOR) &&
                                dstStatement.getParent().getChildren().size() > index2+second && dstStatement.getParent().getChild(index2+second).getType().name.equals(LANG2.EQUAL_OPERATOR)) {
                            Tree t1 = srcStatement.getParent().getChild(index1+second);
                            Tree t2 = dstStatement.getParent().getChild(index2+second);
                            mappingStore.addMappingRecursively(t1,t2);
                        }
                        int third = 3;
                        if(srcStatement.getParent().getChildren().size() > index1+third && srcStatement.getParent().getChild(index1+third).getType().name.equals(LANG1.SIMPLE_NAME) &&
                                dstStatement.getParent().getChildren().size() > index2+third && dstStatement.getParent().getChild(index2+third).getType().name.equals(LANG2.SIMPLE_NAME)) {
                            Tree t1 = srcStatement.getParent().getChild(index1+third);
                            Tree t2 = dstStatement.getParent().getChild(index2+third);
                            mappingStore.addMappingRecursively(t1,t2);
                        }
                        if(srcStatement.getParent().getChildren().size() > index1+second && srcStatement.getParent().getChild(index1+second).getType().name.equals(LANG1.SEMICOLON) &&
                                dstStatement.getParent().getChildren().size() > index2+second && dstStatement.getParent().getChild(index2+second).getType().name.equals(LANG2.SEMICOLON)) {
                            Tree t1 = srcStatement.getParent().getChild(index1+second);
                            Tree t2 = dstStatement.getParent().getChild(index2+second);
                            mappingStore.addMapping(t1,t2);
                        }
                        int fourth = 4;
                        if(srcStatement.getParent().getChildren().size() > index1+fourth && srcStatement.getParent().getChild(index1+fourth).getType().name.equals(LANG1.SEMICOLON) &&
                                dstStatement.getParent().getChildren().size() > index2+fourth && dstStatement.getParent().getChild(index2+fourth).getType().name.equals(LANG2.SEMICOLON)) {
                            Tree t1 = srcStatement.getParent().getChild(index1+fourth);
                            Tree t2 = dstStatement.getParent().getChild(index2+fourth);
                            mappingStore.addMapping(t1,t2);
                        }
                    }
                }
            }
            for(UMLOperationBodyMapper umlOperationBodyMapper : umlForwardDeclarationListDiff.getOperationBodyMapperList()) {
                new MethodMatcher(optimizationData, umlOperationBodyMapper, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
            }
        }
        if(classDiff.getProblemDeclarationListDiff().isPresent()) {
            UMLProblemDeclarationListDiff umlProblemDeclarationListDiff = classDiff.getProblemDeclarationListDiff().get();
            for (org.apache.commons.lang3.tuple.Pair<UMLProblemDeclaration, UMLProblemDeclaration> statementPair : umlProblemDeclarationListDiff.getCommonDeclarations()) {
                processProblemDeclarationPair(statementPair, srcTypeDeclaration, dstTypeDeclaration, srcTree, dstTree, mappingStore);
            }
            for (org.apache.commons.lang3.tuple.Pair<UMLProblemDeclaration, UMLProblemDeclaration> statementPair : umlProblemDeclarationListDiff.getChangedDeclarations()) {
                processProblemDeclarationPair(statementPair, srcTypeDeclaration, dstTypeDeclaration, srcTree, dstTree, mappingStore);
            }
        }
        if(classDiff.getStaticAssertionDeclarationListDiff().isPresent()) {
            UMLStaticAssertionDeclarationListDiff umlAssertionDeclarationListDiff = classDiff.getStaticAssertionDeclarationListDiff().get();
            for (org.apache.commons.lang3.tuple.Pair<UMLStaticAssertionDeclaration, UMLStaticAssertionDeclaration> statementPair : umlAssertionDeclarationListDiff.getCommonDeclarations()) {
                Tree srcStatement = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, statementPair.getLeft().getLocationInfo(), LANG1);
                Tree dstStatement = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, statementPair.getRight().getLocationInfo(), LANG2);
                mappingStore.addMappingRecursively(srcStatement, dstStatement);
            }
        }
        Pair<Tree, Tree> attribute_declarations = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.ATTRIBUTE_DECLARATION, LANG2.ATTRIBUTE_DECLARATION);
        if(attribute_declarations != null) {
            mappingStore.addMappingRecursively(attribute_declarations.first, attribute_declarations.second);
        }
        processSuperClasses(srcTypeDeclaration,dstTypeDeclaration,classDiff,mappingStore);
        processClassImplementedInterfaces(srcTypeDeclaration,dstTypeDeclaration,classDiff,mappingStore);
        processClassPermittedTypes(srcTypeDeclaration,dstTypeDeclaration,classDiff,mappingStore);
        processInterfaceToSuperclassOrOpposite(classDiff, mappingStore, srcTypeDeclaration, dstTypeDeclaration);
        if (Constants.isCrossLanguage(LANG1, LANG2))
            JavaToKotlinMigration.handleSuperTypesMapping(mappingStore, srcTypeDeclaration, dstTypeDeclaration, LANG1, LANG2, optimizationData.getDeferredFlattenings());
        new JavaDocMatcher(optimizationData, classDiff.getOriginalClass().getJavadoc(), classDiff.getNextClass().getJavadoc(), classDiff.getJavadocDiff(), LANG1, LANG2)
                .match(srcTree, dstTree, mappingStore);
        new CommentMatcher(optimizationData, classDiff.getPackageDeclarationCommentListDiff(), LANG1, LANG2).match(srcTree, dstTree, mappingStore);
        if (classDiff.getPackageDeclarationJavadocDiff().isPresent()) {
            new JavaDocMatcher(optimizationData, classDiff.getOriginalClass().getPackageDeclarationJavadoc(), classDiff.getNextClass().getPackageDeclarationJavadoc(), classDiff.getPackageDeclarationJavadocDiff(), LANG1, LANG2)
            .match(srcTree, dstTree, mappingStore);
        }
        processClassAnnotations(srcTypeDeclaration,dstTypeDeclaration,classDiff.getAnnotationListDiff(),mappingStore);
        processClassBlock(srcTypeDeclaration, dstTypeDeclaration, classDiff, mappingStore);
    }

    //the namespaces and modules enclosing a matched declaration, up to the file, like the C++ namespaces (handleParentNamespace),
    //i.e., declare global { module foundry { module utils { function mergeObject(...) } } } (pf2e 4a785a63 helpers.d.ts)
    public static void processParentInternalModule(Tree t1, Tree t2, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        if(t1 == null || t2 == null) return;
        Tree block1 = t1.getParent();
        Tree block2 = t2.getParent();
        if(block1 == null || block2 == null) return;
        //a block already paired with another one, i.e., declare global {...} of data.d.ts kept in data.d.ts, when its type alias RawObject moved to the declare global {...} of document.d.ts
        if(pairedWithOther(block1, block2, mappingStore)) return;
        if(block1.getType().name.equals(LANG1.STATEMENT_BLOCK) && block2.getType().name.equals(LANG2.STATEMENT_BLOCK) &&
                block1.getParent() != null && block2.getParent() != null &&
                isNamespace(block1.getParent(), LANG1) && isNamespace(block2.getParent(), LANG2)) {
            processBlock(block1, block2, mappingStore, LANG1, LANG2);
            processNamespace(block1.getParent(), block2.getParent(), mappingStore, LANG1, LANG2);
        }
        //declare global {...}, whose block is a child of the ambient declaration, without module
        else if(block1.getType().name.equals(LANG1.STATEMENT_BLOCK) && block2.getType().name.equals(LANG2.STATEMENT_BLOCK) &&
                block1.getParent() != null && block2.getParent() != null &&
                block1.getParent().getType().name.equals(LANG1.AMBIENT_DECLARATION) && block2.getParent().getType().name.equals(LANG2.AMBIENT_DECLARATION)) {
            processBlock(block1, block2, mappingStore, LANG1, LANG2);
            Pair<Tree, Tree> matched = Helpers.findPairOfType(block1.getParent(), block2.getParent(), LANG1.GLOBAL_KEYWORD, LANG2.GLOBAL_KEYWORD);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            processAmbientDeclaration(block1.getParent(), block2.getParent(), mappingStore, LANG1, LANG2);
            processParentInternalModule(outermostWrapper(block1.getParent(), LANG1), outermostWrapper(block2.getParent(), LANG2), mappingStore, LANG1, LANG2);
        }
        else if(block1.getType().name.equals(LANG1.AMBIENT_DECLARATION) && block2.getType().name.equals(LANG2.AMBIENT_DECLARATION)) {
            processAmbientDeclaration(block1, block2, mappingStore, LANG1, LANG2);
        }
    }

    private static boolean pairedWithOther(Tree block1, Tree block2, ExtendedMultiMappingStore mappingStore) {
        Set<Tree> dsts = mappingStore.getDsts(block1);
        if(dsts != null && !dsts.isEmpty() && !dsts.contains(block2)) {
            return true;
        }
        Set<Tree> srcs = mappingStore.getSrcs(block2);
        return srcs != null && !srcs.isEmpty() && !srcs.contains(block1);
    }

    //namespace X {...} or module X {...}
    private static boolean isNamespace(Tree t, Constants LANG) {
        return t.getType().name.equals(LANG.INTERNAL_MODULE) || (t.getType().name.equals(LANG.MODULE) && t.getParent() != null);
    }

    private static void processBlock(Tree block1, Tree block2, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        mappingStore.addMapping(block1, block2);
        Pair<Tree, Tree> matched = Helpers.findPairOfType(block1, block2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(block1, block2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
    }

    //the namespace with its keyword and name, the namespaces of a dotted name enclosing it, i.e., a in namespace a.b {...},
    //its declare and export wrappers, and the namespaces enclosing them
    private static void processNamespace(Tree module1, Tree module2, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        mappingStore.addMapping(module1, module2);
        Pair<Tree, Tree> matched = Helpers.findPairOfType(module1, module2, LANG1.NAMESPACE, LANG2.NAMESPACE);
        if (matched == null) {
            matched = Helpers.findPairOfType(module1, module2, LANG1.MODULE, LANG2.MODULE);
        }
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(module1, module2, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        Tree parent1 = module1.getParent();
        Tree parent2 = module2.getParent();
        if(parent1 == null || parent2 == null) return;
        if(parent1.getType().name.equals(LANG1.INTERNAL_MODULE) && parent2.getType().name.equals(LANG2.INTERNAL_MODULE)) {
            processNamespace(parent1, parent2, mappingStore, LANG1, LANG2);
            return;
        }
        if(parent1.getType().name.equals(LANG1.AMBIENT_DECLARATION) && parent2.getType().name.equals(LANG2.AMBIENT_DECLARATION)) {
            processAmbientDeclaration(parent1, parent2, mappingStore, LANG1, LANG2);
        }
        //export namespace X {...}
        else if(parent1.getType().name.equals(LANG1.EXPORT_STATEMENT) && parent2.getType().name.equals(LANG2.EXPORT_STATEMENT)) {
            mappingStore.addMapping(parent1, parent2);
            Pair<Tree, Tree> exports = Helpers.findPairOfType(parent1, parent2, LANG1.EXPORT_KEYWORD, LANG2.EXPORT_KEYWORD);
            if(exports != null) {
                mappingStore.addMapping(exports.first, exports.second);
            }
        }
        processParentInternalModule(outermostWrapper(module1, LANG1), outermostWrapper(module2, LANG2), mappingStore, LANG1, LANG2);
    }

    //the declaration with its declare and export wrappers, i.e., export declare namespace X {...} for namespace X {...}
    private static Tree outermostWrapper(Tree t, Constants LANG) {
        while(t.getParent() != null && (t.getParent().getType().name.equals(LANG.AMBIENT_DECLARATION) || t.getParent().getType().name.equals(LANG.EXPORT_STATEMENT))) {
            t = t.getParent();
        }
        return t;
    }

    //declare namespace X {...}, or export declare namespace X {...}
    private static void processAmbientDeclaration(Tree ambient1, Tree ambient2, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        mappingStore.addMapping(ambient1, ambient2);
        Pair<Tree, Tree> declares = Helpers.findPairOfType(ambient1, ambient2, LANG1.DECLARE_KEYWORD, LANG2.DECLARE_KEYWORD);
        if(declares != null) {
            mappingStore.addMapping(declares.first, declares.second);
        }
        Tree export1 = ambient1.getParent();
        Tree export2 = ambient2.getParent();
        if(export1 != null && export2 != null && export1.getType().name.equals(LANG1.EXPORT_STATEMENT) && export2.getType().name.equals(LANG2.EXPORT_STATEMENT)) {
            mappingStore.addMapping(export1, export2);
            Pair<Tree, Tree> exports = Helpers.findPairOfType(export1, export2, LANG1.EXPORT_KEYWORD, LANG2.EXPORT_KEYWORD);
            if(exports != null) {
                mappingStore.addMapping(exports.first, exports.second);
            }
        }
    }

    private void processProblemDeclarationPair(
            org.apache.commons.lang3.tuple.Pair<UMLProblemDeclaration, UMLProblemDeclaration> statementPair,
            Tree srcTypeDeclaration, Tree dstTypeDeclaration, Tree srcTree, Tree dstTree,
            ExtendedMultiMappingStore mappingStore) {
        Pair<Tree, Tree> matched;
        Tree srcStatement = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, statementPair.getLeft().getLocationInfo(), LANG1);
        Tree dstStatement = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, statementPair.getRight().getLocationInfo(), LANG2);
        if(statementPair.getLeft().isFunctionDefinition() && statementPair.getRight().isFunctionDefinition() && srcStatement != null && dstStatement != null && !srcStatement.getType().name.equals(LANG1.METHOD_DECLARATION) && !dstStatement.getType().name.equals(LANG2.METHOD_DECLARATION)) {
            Tree tmpSrcStatement = TreeUtilFunctions.getParentUntilType(srcStatement, LANG1.METHOD_DECLARATION);
            Tree tmpDstStatement = TreeUtilFunctions.getParentUntilType(dstStatement, LANG2.METHOD_DECLARATION);
            if(tmpSrcStatement != null) srcStatement = tmpSrcStatement;
            if(tmpDstStatement != null) dstStatement = tmpDstStatement;
        }
        if(srcStatement != null && dstStatement != null) {
            Tree parent1 = srcStatement.getParent();
            Tree parent2 = dstStatement.getParent();
            processParentLinkageSpecification(parent1, parent2, mappingStore);
            if(parent1.getType().name.equals(LANG1.PREPROC_IFDEF) && parent2.getType().name.equals(LANG2.PREPROC_IFDEF)) {
                processConditionalGroupChildren(parent1, parent2, mappingStore);
                Tree namespace1 = TreeUtilFunctions.findChildByType(parent1, LANG1.NAMESPACE_DEFINITION);
                Tree namespace2 = TreeUtilFunctions.findChildByType(parent2, LANG2.NAMESPACE_DEFINITION);
                if(namespace1 != null && namespace2 != null) {
                    mappingStore.addMapping(namespace1, namespace2);
                    processNamespaceDefinitions(namespace1, namespace2, mappingStore, LANG1, LANG2);
                    Pair<Tree,Tree> declaration_lists = Helpers.findPairOfType(namespace1, namespace2, LANG1.DECLARATION_LIST, LANG2.DECLARATION_LIST);
                    if (declaration_lists != null) {
                        processIsomorphicChildren(declaration_lists.first, declaration_lists.second, mappingStore);
                    }
                }
            }
            if(srcStatement.isIsomorphicTo(dstStatement)) {
                mappingStore.addMappingRecursively(srcStatement, dstStatement);
            }
            else if(srcStatement.getChildren().size() > 1 && dstStatement.getChildren().size() > 1 && srcStatement.getChildren().get(1).getType().name.equals(LANG1.FUNCTION_DECLARATOR) && dstStatement.getChildren().get(1).getType().name.equals(LANG2.FUNCTION_DECLARATOR)) {
                mappingStore.addMapping(srcStatement, dstStatement);
                mappingStore.addMappingRecursively(srcStatement.getChildren().get(0), dstStatement.getChildren().get(0));
                mappingStore.addMappingRecursively(srcStatement.getChildren().get(1), dstStatement.getChildren().get(1));
                if(srcStatement.getChildren().size() > 2 && dstStatement.getChildren().size() > 2 && srcStatement.getChildren().get(2).getType().name.equals(LANG1.COMPOUND_STATEMENT) && dstStatement.getChildren().get(2).getType().name.equals(LANG2.COMPOUND_STATEMENT)) {
                    Tree srcBlock = srcStatement.getChildren().get(2);
                    Tree dstBlock = dstStatement.getChildren().get(2);
                    mappingStore.addMapping(srcBlock, dstBlock);
                    matched = Helpers.findPairOfType(srcBlock,dstBlock, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(srcBlock,dstBlock, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    processIsomorphicChildren(srcBlock, dstBlock, mappingStore);
                }
            }
        }
        UMLCommentListDiff diff = new UMLCommentListDiff(statementPair.getLeft().getComments(), statementPair.getRight().getComments());
        new CommentMatcher(optimizationData, diff, LANG1, LANG2).match(srcTree, dstTree, mappingStore);
    }

    //the conditional group with its code, whose children are mapped by their positions, except the directives that changed, which are mapped by their own pairs,
    //i.e., #include "limits.h" moved before #include "data_types.h" in an include guard
    private void mapConditionalGroup(Tree srcStatement, Tree dstStatement, ExtendedMultiMappingStore mappingStore) {
        //an #else or #elif branch with its code, whose changed declarations of the model elements are mapped by the pairs of the model,
        //i.e., typedef unsigned long ctx_option_t; is removed and not mapped with typedef uint64_t ctx_option_t; of the paired #else (curl 6163566461)
        if(conditionalBranch(srcStatement, LANG1) && conditionalBranch(dstStatement, LANG2) && !srcStatement.isIsomorphicTo(dstStatement)) {
            mappingStore.addMapping(srcStatement, dstStatement);
            processConditionalGroupChildren(srcStatement, dstStatement, mappingStore);
            return;
        }
        if(srcStatement.isIsomorphicTo(dstStatement)) {
            mappingStore.addMappingRecursively(srcStatement, dstStatement);
            return;
        }
        if(!srcStatement.getType().name.equals(LANG1.PREPROC_IFDEF) || !dstStatement.getType().name.equals(LANG2.PREPROC_IFDEF)
                || srcStatement.getChildren().size() != dstStatement.getChildren().size()) {
            //a group with changed code maps its directives and condition, and its code is mapped by the mappings of the model, not by its positions,
            //i.e., #if !(NET35 || NET20) and #endif around a namespace with changed classes
            mapDirectivesOfGroup(srcStatement, dstStatement, mappingStore);
            return;
        }
        mappingStore.addMapping(srcStatement, dstStatement);
        for(int i = 0; i < srcStatement.getChildren().size(); i++) {
            Tree child1 = srcStatement.getChild(i);
            Tree child2 = dstStatement.getChild(i);
            if(LANG1.isPreprocessorDirective(child1.getType().name) && !child1.isIsomorphicTo(child2)) {
                continue;
            }
            //the functions with changes, whose code is mapped by the mappers of their operations, and not by its positions
            if(child1.getType().name.equals(LANG1.METHOD_DECLARATION) && child2.getType().name.equals(LANG2.METHOD_DECLARATION) && !child1.isIsomorphicTo(child2)) {
                continue;
            }
            mappingStore.addMappingRecursively(child1, child2);
        }
    }

    //the directive, the condition and the #endif of a group, i.e., #if X, X and #endif of #if X ... #endif
    private void mapDirectivesOfGroup(Tree srcStatement, Tree dstStatement, ExtendedMultiMappingStore mappingStore) {
        mappingStore.addMapping(srcStatement, dstStatement);
        if(srcStatement.getChildren().isEmpty() || dstStatement.getChildren().isEmpty())
            return;
        //a Rust macro call with changed items, which are mapped by the pairs of the model, i.e., cfg_rt! { fn current() {...} }
        if(srcStatement.getType().name.equals(LANG1.MACRO_INVOCATION) && dstStatement.getType().name.equals(LANG2.MACRO_INVOCATION)) {
            Helpers.matchKeywords(srcStatement, dstStatement, mappingStore);
            Pair<Tree, Tree> items = Helpers.findPairOfType(srcStatement, dstStatement, LANG1.TOKEN_TREE, LANG2.TOKEN_TREE);
            if(items != null)
                mappingStore.addMapping(items.first, items.second);
        }
        Tree directive1 = srcStatement.getChild(0);
        Tree directive2 = dstStatement.getChild(0);
        if(directive1.isLeaf() && directive2.isLeaf() && directive1.getType().equals(directive2.getType()))
            mappingStore.addMapping(directive1, directive2);
        //the condition after the directive of an #if or #elif, which an #else does not have
        if(!conditionalBranch(srcStatement, LANG1) || srcStatement.getType().name.equals(LANG1.PREPROC_ELIF)) {
            if(srcStatement.getChildren().size() > 1 && dstStatement.getChildren().size() > 1 && srcStatement.getChild(1).isIsomorphicTo(dstStatement.getChild(1)))
                mappingStore.addMappingRecursively(srcStatement.getChild(1), dstStatement.getChild(1));
        }
        Tree last1 = srcStatement.getChild(srcStatement.getChildren().size() - 1);
        Tree last2 = dstStatement.getChild(dstStatement.getChildren().size() - 1);
        if(last1 != directive1 && last1.isLeaf() && last2.isLeaf() && last1.getType().name.equals(LANG1.ENDIF) && last2.getType().name.equals(LANG2.ENDIF))
            mappingStore.addMapping(last1, last2);
    }

    //the opening of extern "C" in its own conditional branch, i.e., extern "C" { in #ifdef __cplusplus extern "C" { #endif, which is not a declaration of the model,
    //when the branch is mapped without its block
    private void matchConditionalLinkageBraces(Tree srcStatement, Tree dstStatement, ExtendedMultiMappingStore mappingStore) {
        if(srcStatement == null || dstStatement == null) {
            return;
        }
        Tree linkage1 = null;
        for(Tree child : srcStatement.getChildren()) {
            if(child.getType().name.equals(LANG1.LINKAGE_SPECIFICATION)) {
                linkage1 = child;
            }
        }
        Tree linkage2 = null;
        for(Tree child : dstStatement.getChildren()) {
            if(child.getType().name.equals(LANG2.LINKAGE_SPECIFICATION)) {
                linkage2 = child;
            }
        }
        if(linkage1 != null && linkage2 != null && linkage1.isIsomorphicTo(linkage2) && !mappingStore.isSrcMapped(linkage1) && !mappingStore.isDstMapped(linkage2)) {
            mappingStore.addMappingRecursively(linkage1, linkage2);
        }
    }

    private void processParentLinkageSpecification(Tree parent1, Tree parent2, ExtendedMultiMappingStore mappingStore) {
        Pair<Tree, Tree> matched;
        if(parent1 != null && parent2 != null && parent1.getType().name.equals(LANG1.DECLARATION_LIST) && parent2.getType().name.equals(LANG2.DECLARATION_LIST)) {
            //the declarations are mapped by position only when the lists are identical, as in a changed namespace body, i.e., a field inserted in generated code,
            //the declarations after the insertion would be mapped to the next ones; the declarations of a changed list are mapped by their own matchers
            if(parent1.isIsomorphicTo(parent2)) {
                mappingStore.addMappingRecursively(parent1, parent2);
            }
            else {
                mappingStore.addMapping(parent1, parent2);
            }
            matched = Helpers.findPairOfType(parent1, parent2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            matched = Helpers.findPairOfType(parent1, parent2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            if(parent1.getParent() != null && parent2.getParent() != null && parent1.getParent().getType().name.equals(LANG1.LINKAGE_SPECIFICATION) && parent2.getParent().getType().name.equals(LANG2.LINKAGE_SPECIFICATION)) {
                mappingStore.addMapping(parent1.getParent(), parent2.getParent());
                Pair<Tree,Tree> extern = findPairOfType(parent1.getParent(), parent2.getParent(),LANG1.EXTERN,LANG2.EXTERN);
                if(extern != null) {
                    mappingStore.addMapping(extern.first, extern.second);
                }
                Pair<Tree,Tree> string_literals = findPairOfType(parent1.getParent(), parent2.getParent(),LANG1.STRING_LITERAL,LANG2.STRING_LITERAL);
                if(string_literals != null) {
                    mappingStore.addMappingRecursively(string_literals.first, string_literals.second);
                }
            }
        }
    }

    //the children of the conditional groups enclosing a pair of problem declarations, by their positions, except the changed declarations of the model elements,
    //which are mapped by the pairs of the model, i.e., typedef uint32_t ctx_option_t paired with typedef uint32_t ctx_option_t of a reordered branch,
    //not with typedef long ctx_option_t at the same position (curl 6163566461)
    private void processConditionalGroupChildren(Tree srcGroup, Tree dstGroup, ExtendedMultiMappingStore mappingStore) {
        if(srcGroup.getChildren().size() == dstGroup.getChildren().size()) {
            for(int i=0; i<srcGroup.getChildren().size(); i++) {
                Tree child1 = srcGroup.getChildren().get(i);
                Tree child2 = dstGroup.getChildren().get(i);
                if(!child1.getType().name.equals(child2.getType().name) || child1.isIsomorphicTo(child2)) {
                    if(child1.getType().name.equals(child2.getType().name)) {
                        mappingStore.addMappingRecursively(child1, child2);
                    }
                }
                else if(LANG1.isPreprocessorDirective(child1.getType().name)) {
                    //a nested conditional group or branch, whose children follow the same rule
                    mappingStore.addMapping(child1, child2);
                    processConditionalGroupChildren(child1, child2, mappingStore);
                }
                else if(!modelElementDeclaration(child1)) {
                    mappingStore.addMappingRecursively(child1, child2);
                }
            }
        }
    }

    private boolean macroDefinition(Tree tree, Constants LANG) {
        return tree != null && (tree.getType().name.equals(LANG.PREPROC_DEF) || tree.getType().name.equals(LANG.PREPROC_FUNCTION_DEF));
    }

    //the parts of a changed macro definition by their types, as the definitions may have different parts, i.e., a comment after the body or added parameters
    private void matchMacroDefinition(Tree srcDefinition, Tree dstDefinition, ExtendedMultiMappingStore mappingStore) {
        if(srcDefinition.getType().equals(dstDefinition.getType()))
            mappingStore.addMapping(srcDefinition, dstDefinition);
        //the #define and the name of the macro
        for(int i = 0; i < 2 && i < srcDefinition.getChildren().size() && i < dstDefinition.getChildren().size(); i++)
            mappingStore.addMapping(srcDefinition.getChild(i), dstDefinition.getChild(i));
        Pair<Tree, Tree> parameters = findPairOfType(srcDefinition, dstDefinition, LANG1.PREPROC_PARAMS, LANG2.PREPROC_PARAMS);
        if(parameters != null) {
            if(parameters.first.isIsoStructuralTo(parameters.second))
                mappingStore.addMappingRecursively(parameters.first, parameters.second);
            else {
                mappingStore.addMapping(parameters.first, parameters.second);
                new LeafMatcher(LANG1, LANG2).match(parameters.first, parameters.second, mappingStore);
            }
        }
        Pair<Tree, Tree> bodies = findPairOfType(srcDefinition, dstDefinition, LANG1.PREPROC_ARG, LANG2.PREPROC_ARG);
        if(bodies != null)
            mappingStore.addMapping(bodies.first, bodies.second);
    }

    private boolean conditionalBranch(Tree tree, Constants LANG) {
        return tree.getType().name.equals(LANG.PREPROC_ELSE) || tree.getType().name.equals(LANG.PREPROC_ELIF);
    }

    private boolean modelElementDeclaration(Tree tree) {
        String type = tree.getType().name;
        return type.equals(LANG1.METHOD_DECLARATION) || type.equals(LANG1.FIELD_DECLARATION) || type.equals(LANG1.TYPE_DEFINITION) || type.equals(LANG1.DECLARATION);
    }


    //a condition reduced to one of its operands with a renamed macro, i.e., defined(USE_MBEDTLS) && defined(PSA_WANT_ALG_SHA_256) && PSA_WANT_ALG_SHA_256
    //-> defined(USE_MBEDTLS_SHA256) (curl ff18b2469c), maps the operand whose macro name the new one extends, when only one does
    private void matchRenamedConditionOperand(Tree srcCondition, Tree dstCondition, ExtendedMultiMappingStore mappingStore) {
        if(!dstCondition.getType().name.equals(LANG2.PREPROC_DEFINED)) {
            return;
        }
        String dstMacro = definedMacro(dstCondition);
        if(dstMacro == null) {
            return;
        }
        Tree operand = null;
        for(Tree descendant : srcCondition.getDescendants()) {
            if(descendant.getType().name.equals(LANG1.PREPROC_DEFINED)) {
                String srcMacro = definedMacro(descendant);
                if(srcMacro != null && dstMacro.startsWith(srcMacro)) {
                    if(operand != null) {
                        return;
                    }
                    operand = descendant;
                }
            }
        }
        if(operand != null) {
            mappingStore.addMappingRecursively(operand, dstCondition);
        }
    }

    private String definedMacro(Tree defined) {
        for(Tree child : defined.getChildren()) {
            if(child.getType().name.equals(LANG1.SIMPLE_NAME)) {
                return child.getLabel();
            }
        }
        return null;
    }

    //the keywords, bounds and body of a Rust struct, enum, union, trait, module or impl block, whose members are matched by their own diffs
    private void processRustDeclaration(Tree declaration1, Tree declaration2, ExtendedMultiMappingStore mappingStore) {
        Helpers.matchKeywords(declaration1, declaration2, mappingStore);
        Helpers.matchChildrenOfTypes(declaration1, declaration2, LANG1, LANG2, mappingStore, LANG1.TRAIT_BOUNDS, LANG1.WHERE_CLAUSE);
        for (String body : LANG1.RUST_DECLARATION_BODIES) {
            Pair<Tree, Tree> bodies = Helpers.findPairOfType(declaration1, declaration2, body, body);
            if (bodies != null)
                mappingStore.addMapping(bodies.first, bodies.second);
        }
    }

    //the impl blocks of a Rust type, whose functions are operations of the type
    private void processImplBlocks(Tree srcTree, Tree dstTree, UMLClassBaseDiff classDiff, ExtendedMultiMappingStore mappingStore) {
        for (org.apache.commons.lang3.tuple.Pair<UMLImplBlock, UMLImplBlock> pair : classDiff.getImplBlockListDiff().getCommonBlocks()) {
            processImplBlockPair(srcTree, dstTree, pair.getLeft(), pair.getRight(), mappingStore);
        }
    }

    void processImplBlockPair(Tree srcTree, Tree dstTree, UMLImplBlock block1, UMLImplBlock block2, ExtendedMultiMappingStore mappingStore) {
        Tree impl1 = TreeUtilFunctions.findByLocationInfo(srcTree, block1.getLocationInfo(), LANG1, LANG1.IMPL_ITEM);
        Tree impl2 = TreeUtilFunctions.findByLocationInfo(dstTree, block2.getLocationInfo(), LANG2, LANG2.IMPL_ITEM);
        if (impl1 == null || impl2 == null) return;
        mappingStore.addMapping(impl1, impl2);
        Helpers.matchChildrenOfTypes(impl1, impl2, LANG1, LANG2, mappingStore, LANG1.TYPE_PARAMETERS);
        if (block1.getTraitType() != null && block2.getTraitType() != null)
            processLocationInfoProvidersRecursively(srcTree, dstTree, mappingStore, block1.getTraitType(), block2.getTraitType());
        processLocationInfoProvidersRecursively(srcTree, dstTree, mappingStore, block1.getSelfType(), block2.getSelfType());
        processClassAnnotations(srcTree, dstTree, new UMLAnnotationListDiff(block1.getAnnotations(), block2.getAnnotations()), mappingStore);
        processRustDeclaration(impl1, impl2, mappingStore);
    }

    private void processIsomorphicChildren(Tree srcBlock, Tree dstBlock, ExtendedMultiMappingStore mappingStore) {
        if(srcBlock.getChildren().size() == dstBlock.getChildren().size()) {
            for(int i=0; i<srcBlock.getChildren().size(); i++) {
                Tree child1 = srcBlock.getChildren().get(i);
                Tree child2 = dstBlock.getChildren().get(i);
                if(child1.getType().name.equals(child2.getType().name)) {
                    mappingStore.addMappingRecursively(child1, child2);
                }
            }
        }
        else if(srcBlock.getChildren().size() < dstBlock.getChildren().size()) {
            for(int i=0; i<srcBlock.getChildren().size(); i++) {
                Tree child1 = srcBlock.getChildren().get(i);
                for(int j=i; j<dstBlock.getChildren().size(); j++) {
                    Tree child2 = dstBlock.getChildren().get(j);
                    if(child1.getType().name.equals(child2.getType().name) && child1.isIsomorphicTo(child2)) {
                        mappingStore.addMappingRecursively(child1, child2);
                        break;
                    }
                }
            }
        }
        else if(srcBlock.getChildren().size() > dstBlock.getChildren().size()) {
            for(int j=0; j<dstBlock.getChildren().size(); j++) {
                Tree child2 = dstBlock.getChildren().get(j);
                for(int i=j; i<srcBlock.getChildren().size(); i++) {
                    Tree child1 = srcBlock.getChildren().get(i);
                    if(child1.getType().name.equals(child2.getType().name) && child1.isIsomorphicTo(child2)) {
                        mappingStore.addMappingRecursively(child1, child2);
                        break;
                    }
                }
            }
        }
    }

    //the aliased types of two type aliases, whose union members are paired by the model, each with the | before it, i.e., | 'username' -> | 'username' of reordered members
    private void processFunctionTypePair(Tree srcScope, Tree dstScope, UMLType functionType1, UMLType functionType2, ExtendedMultiMappingStore mappingStore) {
        Tree srcFunctionType = TreeUtilFunctions.findByLocationInfo(srcScope, functionType1.getLocationInfo(), LANG1);
        Tree dstFunctionType = TreeUtilFunctions.findByLocationInfo(dstScope, functionType2.getLocationInfo(), LANG2);
        if (srcFunctionType != null && dstFunctionType != null) {
            if(!srcFunctionType.isIsomorphicTo(dstFunctionType) && functionType1 instanceof ListCompositeType listType1 && functionType2 instanceof ListCompositeType listType2) {
                List<UMLType> types1 = listType1.getTypes();
                List<UMLType> types2 = listType2.getTypes();
                boolean matchFound = false;
                if(types1.size() <= types2.size()) {
                    for(UMLType type1 : types1) {
                        int index = types2.indexOf(type1);
                        if(index != -1) {
                            matchFound = true;
                            UMLType type2 = types2.get(index);
                            Tree t1 = TreeUtilFunctions.findByLocationInfo(srcFunctionType, type1.getLocationInfo(), LANG1);
                            Tree t2 = TreeUtilFunctions.findByLocationInfo(dstFunctionType, type2.getLocationInfo(), LANG2);
                            mappingStore.addMappingRecursively(t1, t2);
                            int index1 = t1.getParent().getChildPosition(t1);
                            int index2 = t2.getParent().getChildPosition(t2);
                            if(index1 > 0 && t1.getParent().getChild(index1-1).getType().name.equals(LANG1.UNION) &&
                                    index2 > 0 && t2.getParent().getChild(index2-1).getType().name.equals(LANG2.UNION)) {
                                Tree tt1 = t1.getParent().getChild(index1-1);
                                Tree tt2 = t2.getParent().getChild(index2-1);
                                mappingStore.addMapping(tt1,tt2);
                                //parent is a union type
                                mappingStore.addMapping(t1.getParent(),t2.getParent());
                            }
                        }
                    }
                }
                else {
                    for(UMLType type2 : types2) {
                        int index = types1.indexOf(type2);
                        if(index != -1) {
                            matchFound = true;
                            UMLType type1 = types1.get(index);
                            Tree t1 = TreeUtilFunctions.findByLocationInfo(srcFunctionType, type1.getLocationInfo(), LANG1);
                            Tree t2 = TreeUtilFunctions.findByLocationInfo(dstFunctionType, type2.getLocationInfo(), LANG2);
                            mappingStore.addMappingRecursively(t1, t2);
                            int index1 = t1.getParent().getChildPosition(t1);
                            int index2 = t2.getParent().getChildPosition(t2);
                            if(index1 > 0 && t1.getParent().getChild(index1-1).getType().name.equals(LANG1.UNION) &&
                                    index2 > 0 && t2.getParent().getChild(index2-1).getType().name.equals(LANG2.UNION)) {
                                Tree tt1 = t1.getParent().getChild(index1-1);
                                Tree tt2 = t2.getParent().getChild(index2-1);
                                mappingStore.addMapping(tt1,tt2);
                                //parent is a union type
                                mappingStore.addMapping(t1.getParent(),t2.getParent());
                            }
                        }
                    }
                }
                if(matchFound) {
                    mappingStore.addMapping(srcFunctionType, dstFunctionType);
                }
            }
            else if(!srcFunctionType.isIsomorphicTo(dstFunctionType) && processTypeArguments(srcFunctionType, dstFunctionType, functionType1, functionType2, mappingStore)) {
                return;
            }
            else {
                mappingStore.addMappingRecursively(srcFunctionType, dstFunctionType);
            }
        }
    }

    //the generic types with different numbers of type arguments, whose type arguments are paired by the model, first the equal ones and then the ones of the same class,
    //i.e., Config<A, B, ActorDirectoryPF2e<ActorPF2e>, C, UserPF2e<ActorPF2e>> -> Config<A<X>, B, C, UserPF2e> (pf2e src/global.d.ts)
    private boolean processTypeArguments(Tree srcType, Tree dstType, UMLType type1, UMLType type2, ExtendedMultiMappingStore mappingStore) {
        List<UMLType> arguments1 = type1.getTypeArguments();
        List<UMLType> arguments2 = type2.getTypeArguments();
        if (arguments1.isEmpty() || arguments2.isEmpty() || arguments1.size() == arguments2.size()) return false;
        if (!srcType.getType().name.equals(LANG1.GENERIC_TYPE) || !dstType.getType().name.equals(LANG2.GENERIC_TYPE)) return false;
        Pair<Tree, Tree> typeArguments = Helpers.findPairOfType(srcType, dstType, LANG1.TYPE_ARGUMENTS, LANG2.TYPE_ARGUMENTS);
        if (typeArguments == null || srcType.getChildren().isEmpty() || dstType.getChildren().isEmpty()) return false;
        mappingStore.addMapping(srcType, dstType);
        mappingStore.addMappingRecursively(srcType.getChild(0), dstType.getChild(0));
        mappingStore.addMapping(typeArguments.first, typeArguments.second);
        for (String bracket : new String[] {LANG1.OPENING_TAG, LANG1.CLOSING_TAG}) {
            Pair<Tree, Tree> brackets = Helpers.findPairOfType(typeArguments.first, typeArguments.second, bracket, bracket);
            if (brackets != null) {
                mappingStore.addMapping(brackets.first, brackets.second);
            }
        }
        List<UMLType> remaining1 = new ArrayList<>(arguments1);
        List<UMLType> remaining2 = new ArrayList<>(arguments2);
        for (boolean sameClass : new boolean[] {false, true}) {
            for (UMLType argument1 : new ArrayList<>(remaining1)) {
                for (UMLType argument2 : remaining2) {
                    if (sameClass ? argument1.getClassType().equals(argument2.getClassType()) : argument1.equals(argument2)) {
                        Tree t1 = TreeUtilFunctions.findByLocationInfo(typeArguments.first, argument1.getLocationInfo(), LANG1);
                        Tree t2 = TreeUtilFunctions.findByLocationInfo(typeArguments.second, argument2.getLocationInfo(), LANG2);
                        if (t1 != null && t2 != null) {
                            processFunctionTypePair(t1.getParent(), t2.getParent(), argument1, argument2, mappingStore);
                            matchFollowingCommas(typeArguments.first, typeArguments.second, t1, t2, mappingStore);
                        }
                        remaining1.remove(argument1);
                        remaining2.remove(argument2);
                        break;
                    }
                }
            }
        }
        return true;
    }

    //the type aliases have the same aliased object type without attributes, i.e., the same mapped type { [P in keyof T]?: T[P] }, whose members are not paired by the model
    private static boolean sameMemberlessObjectType(UMLClassBaseDiff classDiff) {
        UMLClass originalClass = classDiff.getOriginalClass();
        UMLClass nextClass = classDiff.getNextClass();
        if (!originalClass.getAttributes().isEmpty() || !nextClass.getAttributes().isEmpty())
            return false;
        Optional<UMLType> type1 = originalClass.getFunctionType();
        Optional<UMLType> type2 = nextClass.getFunctionType();
        return type1.isPresent() && type2.isPresent() && !(type1.get() instanceof InferredType) && type1.get().equals(type2.get());
    }

    //the whole file, or an inline module of Rust, i.e., mod tests { ... }
    private static Tree module(Tree tree, UMLClass module, Constants LANG) {
        Tree inlineModule = LANG.isRust() ? TreeUtilFunctions.findByLocationInfo(tree, module.getLocationInfo(), LANG, LANG.NAMESPACE_DEFINITION) : null;
        return inlineModule != null && inlineModule.getPos() == module.getLocationInfo().getStartOffset() && inlineModule.getEndPos() == module.getLocationInfo().getEndOffset() ?
                inlineModule : root(tree);
    }

    private static Tree root(Tree tree) {
        while (tree.getParent() != null)
            tree = tree.getParent();
        return tree;
    }

    //the types of the node of the class, i.e., a Kotlin companion object, a Kotlin object declaration or a TypeScript object literal for an object,
    //and a Java or Kotlin type declaration or a TypeScript interface declaration for an interface
    private String[] astTypes(UMLClass umlClass, Constants LANG) {
        if (umlClass.isEnum())
            return new String[] {LANG.ENUM_DECLARATION};
        if (umlClass.isAnnotation())
            return new String[] {LANG.ANNOTATION_TYPE_DECLARATION};
        if (umlClass.isRecord())
            return new String[] {LANG.RECORD_DECLARATION};
        if (umlClass.isObject())
            return new String[] {LANG.COMPANION_OBJECT, LANG.OBJECT_DECLARATION, LANG.OBJECT};
        if (umlClass.isStruct())
            //the Rust enum variant with named fields, i.e., Rect { width: f64, height: f64 }
            return new String[] {LANG.STRUCT_SPECIFIER, LANG.STRUCT_DECLARATION, LANG.ENUM_VARIANT};
        if (umlClass.isUnion())
            return new String[] {LANG.UNION_SPECIFIER};
        if (umlClass.isTypeAlias())
            return new String[] {LANG.TYPE_DECLARATION, LANG.TYPE_ALIAS_DECLARATION};
        if (umlClass.isInterface())
            return new String[] {LANG.TYPE_DECLARATION, LANG.INTERFACE_DECLARATION, LANG.DELEGATE_DECLARATION};
        //the TypeScript abstract classes have their own node type, and the ES5 classes are located at the declaration of their constructor function,
        //i.e., function OlmEncryption(params) {...}, export const MatrixEvent = function(...) {...} or var BelongsToMany = function(...) {...} (sequelize d2545644)
        return new String[] {LANG.TYPE_DECLARATION, LANG.ABSTRACT_CLASS_DECLARATION, LANG.METHOD_DECLARATION, LANG.LEXICAL_DECLARATION, LANG.VARIABLE_DECLARATION, LANG.UNION_DECLARATION};
    }

    //the declaration of an ES5 class and a class declaration, i.e., export const MatrixEvent = function(...) {...} -> export class MatrixEvent extends EventEmitter {...} (matrix-js-sdk 17dc1bda),
    //whose exports and names are matched, and the variable declaration with the class declaration, since the function expression is the constructor;
    //a function declaration is the constructor itself, i.e., function OlmEncryption(params) {...}, so only its name is matched
    private boolean processEs5ClassDeclaration(Tree declaration1, Tree class2, ExtendedMultiMappingStore mappingStore) {
        boolean variable1 = declaration1.getType().name.equals(LANG1.LEXICAL_DECLARATION) || declaration1.getType().name.equals(LANG1.VARIABLE_DECLARATION);
        if (!(variable1 || declaration1.getType().name.equals(LANG1.METHOD_DECLARATION)) || !class2.getType().name.equals(LANG2.TYPE_DECLARATION))
            return false;
        Tree name1 = null;
        if (variable1) {
            Tree declarator1 = TreeUtilFunctions.findChildByType(declaration1, LANG1.VARIABLE_DECLARATOR);
            if (declarator1 != null)
                name1 = TreeUtilFunctions.findChildByType(declarator1, LANG1.SIMPLE_NAME);
            mappingStore.addMapping(declaration1, class2);
        }
        else {
            name1 = TreeUtilFunctions.findChildByType(declaration1, LANG1.SIMPLE_NAME);
        }
        Tree name2 = TreeUtilFunctions.findChildByType(class2, LANG2.TYPE_IDENTIFIER);
        //the JavaScript class name is an identifier, i.e., var Model = function(...) {...} -> class Model {...} (sequelize d2545644)
        if (name2 == null)
            name2 = TreeUtilFunctions.findChildByType(class2, LANG2.SIMPLE_NAME);
        if (name1 != null && name2 != null)
            mappingStore.addMapping(name1, name2);
        Tree export1 = declaration1.getParent();
        Tree export2 = class2.getParent();
        if (export1 != null && export2 != null && export1.getType().name.equals(LANG1.EXPORT_STATEMENT) && export2.getType().name.equals(LANG2.EXPORT_STATEMENT)) {
            mappingStore.addMapping(export1, export2);
            com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(export1, export2, LANG1.EXPORT_KEYWORD, LANG2.EXPORT_KEYWORD);
            if (matched != null)
                mappingStore.addMapping(matched.first, matched.second);
        }
        return true;
    }

    //an object literal declared as a variable and an enum, i.e., export const EventStatus = { NOT_SENT: "not_sent", } -> export enum EventStatus { NOT_SENT = "not_sent", } (matrix-js-sdk 17dc1bda),
    //whose declarations, names, bodies and members are matched, like the declarations of two enums
    private boolean processObjectDeclarationAndEnum(Tree object1, Tree enum2, ExtendedMultiMappingStore mappingStore) {
        if (!object1.getType().name.equals(LANG1.OBJECT) || !enum2.getType().name.equals(LANG2.ENUM_DECLARATION))
            return false;
        Tree declarator1 = object1.getParent();
        if (declarator1 == null || !declarator1.getType().name.equals(LANG1.VARIABLE_DECLARATOR))
            return false;
        Tree declaration1 = declarator1.getParent();
        if (declaration1 == null || !declaration1.getType().name.equals(LANG1.LEXICAL_DECLARATION))
            return false;
        Tree body2 = TreeUtilFunctions.findChildByType(enum2, LANG2.ENUM_BODY);
        if (body2 == null)
            return false;
        mappingStore.addMapping(declaration1, enum2);
        Tree export1 = declaration1.getParent();
        Tree export2 = enum2.getParent();
        if (export1 != null && export2 != null && export1.getType().name.equals(LANG1.EXPORT_STATEMENT) && export2.getType().name.equals(LANG2.EXPORT_STATEMENT)) {
            mappingStore.addMapping(export1, export2);
            Pair<Tree,Tree> exportKeywords = Helpers.findPairOfType(export1, export2, LANG1.EXPORT_KEYWORD, LANG2.EXPORT_KEYWORD);
            if (exportKeywords != null) {
                mappingStore.addMapping(exportKeywords.first, exportKeywords.second);
            }
        }
        Tree name1 = TreeUtilFunctions.findChildByType(declarator1, LANG1.SIMPLE_NAME);
        Tree name2 = TreeUtilFunctions.findChildByType(enum2, LANG2.SIMPLE_NAME);
        if (name1 != null && name2 != null) {
            mappingStore.addMapping(name1, name2);
        }
        mappingStore.addMapping(object1, body2);
        Pair<Tree,Tree> opening = Helpers.findPairOfType(object1, body2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
        if (opening != null) {
            mappingStore.addMapping(opening.first, opening.second);
        }
        Pair<Tree,Tree> closing = Helpers.findPairOfType(object1, body2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
        if (closing != null) {
            mappingStore.addMapping(closing.first, closing.second);
        }
        //the properties and the members with the same names, with their values and following commas
        for (Tree pair1 : object1.getChildren()) {
            if (!pair1.getType().name.equals(LANG1.PAIR))
                continue;
            Tree key1 = TreeUtilFunctions.findChildByType(pair1, LANG1.PROPERTY_IDENTIFIER);
            if (key1 == null)
                continue;
            for (Tree member2 : body2.getChildren()) {
                if (!member2.getType().name.equals(LANG2.ENUM_ASSIGNMENT))
                    continue;
                Tree key2 = TreeUtilFunctions.findChildByType(member2, LANG2.PROPERTY_IDENTIFIER);
                if (key2 == null || !key1.getLabel().equals(key2.getLabel()) || mappingStore.isDstMapped(member2))
                    continue;
                mappingStore.addMapping(pair1, member2);
                mappingStore.addMapping(key1, key2);
                Tree value1 = pair1.getChild(pair1.getChildren().size()-1);
                Tree value2 = member2.getChild(member2.getChildren().size()-1);
                if (value1 != key1 && value2 != key2 && TreeUtilFunctions.isIsomorphicTo(value1, value2)) {
                    mappingStore.addMappingRecursively(value1, value2);
                }
                matchFollowingCommas(object1, body2, pair1, member2, mappingStore);
                break;
            }
        }
        return true;
    }

    private void processClassBlock(Tree srcTypeDeclaration, Tree dstTypeDeclaration, UMLClassBaseDiff classDiff, ExtendedMultiMappingStore mappingStore) {
        if (LANG1.isRust() && LANG2.isRust()) {
            processRustDeclaration(srcTypeDeclaration, dstTypeDeclaration, mappingStore);
            return;
        }
        Tree srcBlock = TreeUtilFunctions.findFirstByType(srcTypeDeclaration, LANG1.CLASS_BLOCK);
        Tree dstBlock = TreeUtilFunctions.findFirstByType(dstTypeDeclaration, LANG2.CLASS_BLOCK);
        if (srcTypeDeclaration.getType().name.equals(LANG1.TYPE_DECLARATION) && (dstTypeDeclaration.getType().name.equals(LANG2.CLASS_DECLARATION) || dstTypeDeclaration.getType().name.equals(LANG2.OBJECT_DECLARATION)) && dstBlock != null && srcBlock == null) {
            //handle Java to Kotlin migration, i.e., a Java class that becomes a Kotlin class or Kotlin object
            dstTypeDeclaration.getChildren().addAll(dstBlock.getChildren());
            for(Tree t : dstBlock.getChildren())
                t.setParent(dstTypeDeclaration);
            dstTypeDeclaration.getChildren().remove(dstBlock);
            Tree name1 = TreeUtilFunctions.findChildByType(srcTypeDeclaration, LANG1.SIMPLE_NAME);
            Tree name2 = TreeUtilFunctions.findChildByType(dstTypeDeclaration, LANG2.TYPE_IDENTIFIER);
            if(name1 != null && name2 != null) {
                mappingStore.addMapping(name1, name2);
            }
        }
        if (srcTypeDeclaration.getType().name.equals(LANG1.TYPE_ALIAS_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.TYPE_ALIAS_DECLARATION)) {
            processTypeAliasDeclaration(srcTypeDeclaration, dstTypeDeclaration, sameMemberlessObjectType(classDiff), mappingStore);
        }
        //an interface migrated to a type alias of an object type, or the reverse, whose bodies and braces are matched,
        //i.e., interface DateAgoProps extends Omit<TooltipProps, 'children'> { ... } -> type DateAgoProps = Omit<TooltipProps, 'children'> & { ... }
        if (srcTypeDeclaration.getType().name.equals(LANG1.INTERFACE_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.TYPE_ALIAS_DECLARATION) ||
                srcTypeDeclaration.getType().name.equals(LANG1.TYPE_ALIAS_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.INTERFACE_DECLARATION)) {
            Tree body1 = interfaceBodyOrObjectType(srcTypeDeclaration, LANG1);
            Tree body2 = interfaceBodyOrObjectType(dstTypeDeclaration, LANG2);
            if (body1 != null && body2 != null) {
                processObjectTypePair(body1, body2, mappingStore);
            }
            processExtendedAndAliasedTypes(srcTypeDeclaration, dstTypeDeclaration, classDiff.getOriginalClass(), classDiff.getNextClass(), mappingStore);
        }
        if (srcTypeDeclaration.getType().name.equals(LANG1.INTERFACE_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.INTERFACE_DECLARATION)) {
            Pair<Tree, Tree> types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.INTERFACE_KEYWORD, LANG2.INTERFACE_KEYWORD);
            if(types != null) {
                mappingStore.addMapping(types.first, types.second);
            }
            Pair<Tree, Tree> blocks = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.INTERFACE_BODY, LANG2.INTERFACE_BODY);
            if(blocks != null) {
                mappingStore.addMapping(blocks.first, blocks.second);
                Pair<Tree,Tree> opening = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree,Tree> closing = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
        }
        //the TypeScript abstract classes have their own node type, with the same class body
        if ((srcTypeDeclaration.getType().name.equals(LANG1.CLASS_DECLARATION) || srcTypeDeclaration.getType().name.equals(LANG1.ABSTRACT_CLASS_DECLARATION)) &&
                (dstTypeDeclaration.getType().name.equals(LANG2.CLASS_DECLARATION) || dstTypeDeclaration.getType().name.equals(LANG2.ABSTRACT_CLASS_DECLARATION))) {
            Pair<Tree, Tree> types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.CLASS_KEYWORD, LANG2.CLASS_KEYWORD);
            if(types != null) {
                mappingStore.addMapping(types.first, types.second);
            }
            Pair<Tree, Tree> blocks = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.CLASS_BODY, LANG2.CLASS_BODY);
            if(blocks != null) {
                mappingStore.addMapping(blocks.first, blocks.second);
                Pair<Tree,Tree> opening = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree,Tree> closing = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
            //find last delegation specifier, which is followed by the class body
            Tree delegationSpecifier1 = lastChildOfType(srcTypeDeclaration, LANG1.DELEGATION_SPECIFIER);
            Tree delegationSpecifier2 = lastChildOfType(dstTypeDeclaration, LANG2.DELEGATION_SPECIFIER);
            if(delegationSpecifier1 != null && delegationSpecifier2 != null) {
                mappingStore.addMapping(delegationSpecifier1, delegationSpecifier2);
                Pair<Tree,Tree> explicitDelegations = Helpers.findPairOfType(delegationSpecifier1,delegationSpecifier2, LANG1.EXPLICIT_DELEGATION, LANG2.EXPLICIT_DELEGATION);
                if (explicitDelegations != null) {
                    mappingStore.addMapping(explicitDelegations.first,explicitDelegations.second);
                    Pair<Tree, Tree> delegateKeywords = Helpers.findPairOfType(explicitDelegations.first,explicitDelegations.second, LANG1.DELEGATE_KEYWORD, LANG2.DELEGATE_KEYWORD);
                    if (delegateKeywords != null) {
                        mappingStore.addMapping(delegateKeywords.first,delegateKeywords.second);
                    }
                    Pair<Tree, Tree> byIdentifiers = Helpers.findPairOfType(explicitDelegations.first,explicitDelegations.second, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
                    if (byIdentifiers != null) {
                        mappingStore.addMapping(byIdentifiers.first,byIdentifiers.second);
                    }
                    Pair<Tree, Tree> callExpressions = Helpers.findPairOfType(explicitDelegations.first,explicitDelegations.second, LANG1.METHOD_INVOCATION, LANG2.METHOD_INVOCATION);
                    if (callExpressions != null) {
                        processCallExpressionsInDelegationSpecifiers(mappingStore, callExpressions, LANG1, LANG2);
                    }
                    Pair<Tree, Tree> navigationExpressions = Helpers.findPairOfType(explicitDelegations.first,explicitDelegations.second, LANG1.NAVIGATION_EXPRESSION, LANG2.NAVIGATION_EXPRESSION);
                    if (navigationExpressions != null) {
                        mappingStore.addMapping(navigationExpressions.first,navigationExpressions.second);
                        callExpressions = Helpers.findPairOfType(navigationExpressions.first,navigationExpressions.second, LANG1.METHOD_INVOCATION, LANG2.METHOD_INVOCATION);
                        if (callExpressions != null) {
                            processCallExpressionsInDelegationSpecifiers(mappingStore, callExpressions, LANG1, LANG2);
                        }
                    }
                }
            }
        }
        if (srcTypeDeclaration.getType().name.equals(LANG1.ENUM_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.ENUM_DECLARATION)) {
            Pair<Tree, Tree> types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.ENUM_KEYWORD, LANG2.ENUM_KEYWORD);
            if(types != null) {
                mappingStore.addMapping(types.first, types.second);
            }
            //const enum X {...} of TypeScript
            Pair<Tree, Tree> constKeywords = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.CONST_KEYWORD, LANG2.CONST_KEYWORD);
            if(constKeywords != null) {
                mappingStore.addMapping(constKeywords.first, constKeywords.second);
            }
            Pair<Tree, Tree> colons = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.COLON, LANG2.COLON);
            if(colons != null) {
                mappingStore.addMapping(colons.first, colons.second);
            }
            //the body of a C# enum, i.e., { RGB, RGBA } of private enum IMAGETYPE { RGB, RGBA }
            Pair<Tree, Tree> memberLists = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.ENUM_MEMBER_DECLARATION_LIST, LANG2.ENUM_MEMBER_DECLARATION_LIST);
            if(memberLists != null) {
                processObjectTypePair(memberLists.first, memberLists.second, mappingStore);
            }
            Pair<Tree, Tree> enumerator_lists = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.ENUMERATOR_LIST, LANG2.ENUMERATOR_LIST);
            if(enumerator_lists != null) {
                mappingStore.addMapping(enumerator_lists.first, enumerator_lists.second);
                com.github.gumtreediff.utils.Pair<Tree, Tree> opening = Helpers.findPairOfType(enumerator_lists.first, enumerator_lists.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                com.github.gumtreediff.utils.Pair<Tree, Tree> closing = Helpers.findPairOfType(enumerator_lists.first, enumerator_lists.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
            Pair<Tree, Tree> blocks = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.ENUM_BODY, LANG2.ENUM_BODY);
            if(blocks != null) {
                mappingStore.addMapping(blocks.first, blocks.second);
                Pair<Tree,Tree> opening = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree,Tree> closing = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
        }
        if(srcTypeDeclaration.getType().name.equals(LANG1.PAIR) && dstTypeDeclaration.getType().name.equals(LANG1.PAIR)) {
            Pair<Tree, Tree> types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.PROPERTY_IDENTIFIER, LANG2.PROPERTY_IDENTIFIER);
            if(types != null) {
                mappingStore.addMapping(types.first, types.second);
            }
            Pair<Tree, Tree> colons = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.COLON, LANG2.COLON);
            if(colons != null) {
                mappingStore.addMapping(colons.first, colons.second);
            }
            Pair<Tree,Tree> objects = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.OBJECT,LANG2.OBJECT);
            if (objects != null) {
                mappingStore.addMapping(objects.first, objects.second);
                Pair<Tree,Tree> opening = Helpers.findPairOfType(objects.first,objects.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree,Tree> closing = Helpers.findPairOfType(objects.first,objects.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
            int index1 = srcTypeDeclaration.getParent().getChildPosition(srcTypeDeclaration);
            int index2 = dstTypeDeclaration.getParent().getChildPosition(dstTypeDeclaration);
            if(srcTypeDeclaration.getParent().getChildren().size() > index1+1 && srcTypeDeclaration.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                    dstTypeDeclaration.getParent().getChildren().size() > index2+1 && dstTypeDeclaration.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                Tree t1 = srcTypeDeclaration.getParent().getChild(index1+1);
                Tree t2 = dstTypeDeclaration.getParent().getChild(index2+1);
                mappingStore.addMapping(t1,t2);
            }
        }
        if(srcTypeDeclaration.getType().name.equals(LANG1.PAIR) && dstTypeDeclaration.getType().name.equals(LANG1.LEXICAL_DECLARATION)) {
            Tree t1 = TreeUtilFunctions.findFirstByType(srcTypeDeclaration, LANG1.PROPERTY_IDENTIFIER);
            Tree variableDeclarator2 = TreeUtilFunctions.findFirstByType(dstTypeDeclaration, LANG2.VARIABLE_DECLARATOR);
            Tree t2 = TreeUtilFunctions.findFirstByType(variableDeclarator2, LANG2.SIMPLE_NAME);
            if(t1 != null && t2 != null) {
                mappingStore.addMapping(t1, t2);
            }
            Pair<Tree,Tree> objects = Helpers.findPairOfType(srcTypeDeclaration,variableDeclarator2,LANG1.OBJECT,LANG2.OBJECT);
            if (objects != null) {
                mappingStore.addMapping(objects.first, objects.second);
                Pair<Tree,Tree> opening = Helpers.findPairOfType(objects.first,objects.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree,Tree> closing = Helpers.findPairOfType(objects.first,objects.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
        }
        if((srcTypeDeclaration.getType().name.equals(LANG1.LEXICAL_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.LEXICAL_DECLARATION)) ||
                (srcTypeDeclaration.getType().name.equals(LANG1.VARIABLE_DECLARATION) && dstTypeDeclaration.getType().name.equals(LANG2.VARIABLE_DECLARATION))) {
            Pair<Tree,Tree> matched = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration,LANG1.VARIABLE_DECLARATOR,LANG2.VARIABLE_DECLARATOR);
            if(matched != null) {
                processVariableDeclaratorPair(matched.first, matched.second, mappingStore);
            }
        }
        if (srcTypeDeclaration.getType().name.equals(LANG1.MODULE) && dstTypeDeclaration.getType().name.equals(LANG2.MODULE)) {
            Tree ambient1 = srcTypeDeclaration.getParent();
            Tree ambient2 = dstTypeDeclaration.getParent();
            if(ambient1 != null && ambient2 != null && ambient1.getType().name.equals(LANG1.AMBIENT_DECLARATION) && ambient2.getType().name.equals(LANG2.AMBIENT_DECLARATION)) {
                mappingStore.addMapping(ambient1, ambient2);
                Pair<Tree, Tree> declares = Helpers.findPairOfType(ambient1, ambient2, LANG1.DECLARE_KEYWORD, LANG2.DECLARE_KEYWORD);
                if(declares != null) {
                    mappingStore.addMapping(declares.first, declares.second);
                }
                if(ambient1.getParent().getType().name.equals(LANG1.PROGRAM) && ambient2.getParent().getType().name.equals(LANG2.PROGRAM)) {
                    mappingStore.addMapping(ambient1.getParent(), ambient2.getParent());
                }
            }
            Pair<Tree, Tree> types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.MODULE, LANG2.MODULE);
            if(types != null) {
                mappingStore.addMapping(types.first, types.second);
            }
            Pair<Tree, Tree> names = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.STRING, LANG2.STRING);
            if(names != null) {
                mappingStore.addMappingRecursively(names.first, names.second);
            }
            Pair<Tree, Tree> blocks = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.STATEMENT_BLOCK, LANG2.STATEMENT_BLOCK);
            if(blocks != null) {
                mappingStore.addMapping(blocks.first, blocks.second);
                com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
        }
        if(srcTypeDeclaration.getType().name.equals(LANG1.OBJECT) && dstTypeDeclaration.getType().name.equals(LANG2.OBJECT)) {
            if(srcTypeDeclaration.getParent().getType().name.equals(LANG1.VARIABLE_DECLARATOR) && dstTypeDeclaration.getParent().getType().name.equals(LANG2.VARIABLE_DECLARATOR)) {
                processVariableDeclaratorPair(srcTypeDeclaration.getParent(), dstTypeDeclaration.getParent(), mappingStore);
            }
        }
        if (srcBlock == null || dstBlock == null) return;
        mappingStore.addMapping(srcBlock, dstBlock);
        Pair<Tree,Tree> opening = Helpers.findPairOfType(srcBlock,dstBlock, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
        if (opening != null) {
            mappingStore.addMapping(opening.first,opening.second);
        }
        Pair<Tree,Tree> closing = Helpers.findPairOfType(srcBlock,dstBlock, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
        if (closing != null) {
            mappingStore.addMapping(closing.first,closing.second);
        }
        int index1 = srcTypeDeclaration.getParent().getChildPosition(srcTypeDeclaration);
        int index2 = dstTypeDeclaration.getParent().getChildPosition(dstTypeDeclaration);
        if(srcTypeDeclaration.getParent().getChildren().size() > index1+1 && srcTypeDeclaration.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                dstTypeDeclaration.getParent().getChildren().size() > index2+1 && dstTypeDeclaration.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
            Tree t1 = srcTypeDeclaration.getParent().getChild(index1+1);
            Tree t2 = dstTypeDeclaration.getParent().getChild(index2+1);
            mappingStore.addMapping(t1,t2);
        }
        List<Tree> accessSpecifiers1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcBlock, LANG1.ACCESS_SPECIFIER);
        List<Tree> accessSpecifiers2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstBlock, LANG2.ACCESS_SPECIFIER);
        List<Tree> matched1 = new ArrayList<Tree>();
        List<Tree> matched2 = new ArrayList<Tree>();
        if(accessSpecifiers1.size() <= accessSpecifiers2.size()) {
            for(int i=0; i<accessSpecifiers1.size(); i++) {
                Tree accessSpecifier1 = accessSpecifiers1.get(i);
                for(int j=0; j<accessSpecifiers2.size(); j++) {
                    Tree accessSpecifier2 = accessSpecifiers2.get(j);
                    if(accessSpecifier1.getChild(0).getLabel().equals(accessSpecifier2.getChild(0).getLabel()) &&
                            !matched1.contains(accessSpecifier1) && !matched2.contains(accessSpecifier2)) {
                        mappingStore.addMappingRecursively(accessSpecifier1, accessSpecifier2);
                        index1 = accessSpecifier1.getParent().getChildPosition(accessSpecifier1);
                        index2 = accessSpecifier2.getParent().getChildPosition(accessSpecifier2);
                        if(accessSpecifier1.getParent().getChildren().size() > index1+1 && accessSpecifier1.getParent().getChild(index1+1).getType().name.equals(LANG1.COLON) &&
                                accessSpecifier2.getParent().getChildren().size() > index2+1 && accessSpecifier2.getParent().getChild(index2+1).getType().name.equals(LANG2.COLON)) {
                            Tree t1 = accessSpecifier1.getParent().getChild(index1+1);
                            Tree t2 = accessSpecifier2.getParent().getChild(index2+1);
                            mappingStore.addMapping(t1,t2);
                        }
                        matched1.add(accessSpecifier1);
                        matched2.add(accessSpecifier2);
                        break;
                    }
                }
            }
        }
        else {
            for(int j=0; j<accessSpecifiers2.size(); j++) {
                Tree accessSpecifier2 = accessSpecifiers2.get(j);
                for(int i=0; i<accessSpecifiers1.size(); i++) {
                    Tree accessSpecifier1 = accessSpecifiers1.get(i);
                    if(accessSpecifier1.getChild(0).getLabel().equals(accessSpecifier2.getChild(0).getLabel()) &&
                            !matched1.contains(accessSpecifier1) && !matched2.contains(accessSpecifier2)) {
                        mappingStore.addMappingRecursively(accessSpecifier1, accessSpecifier2);
                        index1 = accessSpecifier1.getParent().getChildPosition(accessSpecifier1);
                        index2 = accessSpecifier2.getParent().getChildPosition(accessSpecifier2);
                        if(accessSpecifier1.getParent().getChildren().size() > index1+1 && accessSpecifier1.getParent().getChild(index1+1).getType().name.equals(LANG1.COLON) &&
                                accessSpecifier2.getParent().getChildren().size() > index2+1 && accessSpecifier2.getParent().getChild(index2+1).getType().name.equals(LANG2.COLON)) {
                            Tree t1 = accessSpecifier1.getParent().getChild(index1+1);
                            Tree t2 = accessSpecifier2.getParent().getChild(index2+1);
                            mappingStore.addMapping(t1,t2);
                        }
                        matched1.add(accessSpecifier1);
                        matched2.add(accessSpecifier2);
                        break;
                    }
                }
            }
        }
        int childCount1 = 0;
        if(srcTypeDeclaration.getParent() != null) {
            for(Tree child : srcTypeDeclaration.getParent().getChildren()) {
                //the comments are not contents, i.e., the /// lines of the class, which are a sibling of the class in a tree-sitter tree
                if(child.getType().name.equals(LANG1.OPENING_CURLY_BRACE) || child.getType().name.equals(LANG1.CLOSING_CURLY_BRACE) || child.getType().name.equals(LANG1.SEMICOLON) ||
                        child.getType().name.equals(LANG1.LINE_COMMENT) || child.getType().name.equals(LANG1.BLOCK_COMMENT)) {
                    continue;
                }
                childCount1++;
            }
        }
        int childCount2 = 0;
        if(dstTypeDeclaration.getParent() != null) {
            for(Tree child : dstTypeDeclaration.getParent().getChildren()) {
                //the comments are not contents, i.e., the /// lines of the class, which are a sibling of the class in a tree-sitter tree
                if(child.getType().name.equals(LANG2.OPENING_CURLY_BRACE) || child.getType().name.equals(LANG2.CLOSING_CURLY_BRACE) || child.getType().name.equals(LANG2.SEMICOLON) ||
                        child.getType().name.equals(LANG2.LINE_COMMENT) || child.getType().name.equals(LANG2.BLOCK_COMMENT)) {
                    continue;
                }
                childCount2++;
            }
        }
        boolean parentNamespaceContainsOnlyClass = childCount1 == childCount2 && childCount1 == 1;
        boolean justRenamed = false;
        if(baseClassDiff.getOriginalClass().getSourceFile().contains("/") && baseClassDiff.getNextClass().getSourceFile().contains("/")) {
            String s1 = baseClassDiff.getOriginalClass().getSourceFile().substring(0, baseClassDiff.getOriginalClass().getSourceFile().lastIndexOf("/"));
            String s2 = baseClassDiff.getNextClass().getSourceFile().substring(0, baseClassDiff.getNextClass().getSourceFile().lastIndexOf("/"));
            //a nested class moved to another outer class of the same directory is not just renamed, i.e., LeakSentryListener.None -> InternalLeakSentry.NoLeakCanary
            if(s1.equals(s2) && (baseClassDiff.getOriginalClass().isTopLevel() && baseClassDiff.getNextClass().isTopLevel() ||
                    baseClassDiff.getOriginalClass().getPackageName().equals(baseClassDiff.getNextClass().getPackageName())))
                justRenamed = true;
        }
        boolean movedAndRenamed = baseClassDiff instanceof UMLClassRenameDiff && !justRenamed && !baseClassDiff.getOriginalClass().getSourceFile().equals(baseClassDiff.getNextClass().getSourceFile()) && !parentNamespaceContainsOnlyClass;
        boolean moved = baseClassDiff instanceof UMLClassMoveDiff && !baseClassDiff.getOriginalClass().getSourceFile().equals(baseClassDiff.getNextClass().getSourceFile()) && !parentNamespaceContainsOnlyClass;
        boolean movedToNestedNameSpace = movedToNestedNamespace(baseClassDiff.getOriginalClass().getPackageName(), baseClassDiff.getNextClass().getPackageName());
        if(!moved && !movedAndRenamed && !movedToNestedNameSpace) {
            handleParentNamespace(srcTypeDeclaration, dstTypeDeclaration, mappingStore, LANG1, LANG2);
        }
    }

    private static boolean movedToNestedNamespace(String s1, String s2) {
        if(s1.equals(s2)) {
            return false;
        }
        String commonPrefix = PrefixSuffixUtils.longestCommonPrefix(s1, s2);
        String commonSuffix = PrefixSuffixUtils.longestCommonSuffix(s1, s2);
        if(!commonPrefix.isEmpty()) {
            int beginIndexS1 = s1.indexOf(commonPrefix) + commonPrefix.length();
            int endIndexS1 = s1.lastIndexOf(commonSuffix);
            String diff1 = beginIndexS1 > endIndexS1 ? "" : s1.substring(beginIndexS1, endIndexS1);
            int beginIndexS2 = s2.indexOf(commonPrefix) + commonPrefix.length();
            int endIndexS2 = s2.lastIndexOf(commonSuffix);
            String diff2 = beginIndexS2 > endIndexS2 ? "" : s2.substring(beginIndexS2, endIndexS2);
            if(diff1.isEmpty() && diff2.equals(".")) {
                return true;
            }
            else if(diff1.isEmpty() && diff2.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public static void handleParentNamespace(Tree srcTypeDeclaration, Tree dstTypeDeclaration, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        Tree parent1 = srcTypeDeclaration.getParent();
        Tree parent2 = dstTypeDeclaration.getParent();
        while(parent1 != null && parent2 != null) {
            boolean methodBody1 = srcTypeDeclaration.getParent().getParent() != null && srcTypeDeclaration.getParent().getParent().getType().name.equals(LANG1.METHOD_DECLARATION);
            boolean methodBody2 = dstTypeDeclaration.getParent().getParent() != null && dstTypeDeclaration.getParent().getParent().getType().name.equals(LANG2.METHOD_DECLARATION);
            if(!methodBody1 && !methodBody2 && parent1.getType().equals(parent2.getType())) {
                mappingStore.addMapping(parent1, parent2);
                Pair<Tree, Tree> semicolons = Helpers.findPairOfType(parent1,parent2, LANG1.SEMICOLON, LANG2.SEMICOLON);
                if (semicolons != null) {
                    mappingStore.addMapping(semicolons.first,semicolons.second);
                }
                Pair<Tree, Tree> opening = Helpers.findPairOfType(parent1,parent2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree, Tree> closing = Helpers.findPairOfType(parent1,parent2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
                if(parent1.getType().name.equals(LANG1.ERROR) && parent2.getType().name.equals(LANG2.ERROR)) {
                    mappingStore.addMappingRecursively(parent1, parent2);
                }
                processNamespaceDefinitions(parent1, parent2, mappingStore, LANG1, LANG2);
            }
            else {
                break;
            }
            parent1 = parent1.getParent();
            parent2 = parent2.getParent();
        }
    }

    public static void processNamespaceDefinitions(Tree parent1, Tree parent2, ExtendedMultiMappingStore mappingStore,
            Constants LANG1, Constants LANG2) {
        if(parent1.getType().name.equals(LANG1.NAMESPACE_DEFINITION) && parent2.getType().name.equals(LANG2.NAMESPACE_DEFINITION)) {
            Pair<Tree,Tree> namespaces = Helpers.findPairOfType(parent1,parent2, LANG1.NAMESPACE, LANG2.NAMESPACE);
            if (namespaces != null) {
                mappingStore.addMapping(namespaces.first,namespaces.second);
            }
            //the C# name after the keyword, i.e., A.B in namespace A.B { ... }, mapped whole when it is the same, and part by part when it changed,
            //i.e., namespace MediaBrowser.Providers.Plugins.ComicVine -> namespace MediaBrowser.Providers.Books.ComicVine of a moved class
            if (parent1.getChildren().size() > 1 && parent2.getChildren().size() > 1 && parent1.getChild(0).getType().name.equals(LANG1.NAMESPACE) &&
                    parent2.getChild(0).getType().name.equals(LANG2.NAMESPACE) && !parent1.getChild(1).getType().name.equals(LANG1.DECLARATION_LIST) &&
                    !parent2.getChild(1).getType().name.equals(LANG2.DECLARATION_LIST)) {
                Tree name1 = parent1.getChild(1);
                Tree name2 = parent2.getChild(1);
                if (name1.isIsomorphicTo(name2)) {
                    mappingStore.addMappingRecursively(name1, name2);
                }
                else if (!mappingStore.isSrcMapped(name1) && !mappingStore.isDstMapped(name2)) {
                    new LeafMatcher(LANG1, LANG2).match(name1, name2, mappingStore);
                    mappingStore.addMapping(name1, name2);
                }
            }
            Pair<Tree,Tree> namespace_identifiers = Helpers.findPairOfType(parent1,parent2, LANG1.NAMESPACE_IDENTIFIER, LANG2.NAMESPACE_IDENTIFIER);
            if (namespace_identifiers != null) {
                mappingStore.addMapping(namespace_identifiers.first,namespace_identifiers.second);
            }
            Pair<Tree,Tree> nested_namespace_specifiers = Helpers.findPairOfType(parent1,parent2, LANG1.NESTED_NAMESPACE_SPECIFIER, LANG2.NESTED_NAMESPACE_SPECIFIER);
            if (nested_namespace_specifiers != null) {
                mappingStore.addMappingRecursively(nested_namespace_specifiers.first,nested_namespace_specifiers.second);
            }
            Pair<Tree,Tree> declaration_lists = Helpers.findPairOfType(parent1,parent2, LANG1.DECLARATION_LIST, LANG2.DECLARATION_LIST);
            if (declaration_lists != null) {
                mappingStore.addMapping(declaration_lists.first,declaration_lists.second);
                Pair<Tree, Tree> opening = Helpers.findPairOfType(declaration_lists.first,declaration_lists.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree, Tree> closing = Helpers.findPairOfType(declaration_lists.first,declaration_lists.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
        }
    }

    private static Tree lastChildOfType(Tree tree, String type) {
        for(int i = tree.getChildren().size() - 1; i >= 0; i--) {
            if(tree.getChild(i).getType().name.equals(type))
                return tree.getChild(i);
        }
        return null;
    }

    private static void processCallExpressionsInDelegationSpecifiers(ExtendedMultiMappingStore mappingStore, Pair<Tree, Tree> callExpressions, Constants LANG1, Constants LANG2) {
        mappingStore.addMapping(callExpressions.first,callExpressions.second);
        //the delegate calls, i.e., createDelegate(a, 1) in I by createDelegate(a, 1), are matched like statements
        new LeafMatcher(LANG1, LANG2).match(callExpressions.first, callExpressions.second, mappingStore);
    }

    private void processPrimaryConstructorParameterPair(Tree srcTypeDeclaration, Tree dstTypeDeclaration, VariableDeclaration left, VariableDeclaration right, ExtendedMultiMappingStore mappingStore) {
        Tree srcFieldDeclaration = TreeUtilFunctions.findByLocationInfo(srcTypeDeclaration, left.getLocationInfo(), LANG1);
        Tree dstFieldDeclaration = TreeUtilFunctions.findByLocationInfo(dstTypeDeclaration, right.getLocationInfo(), LANG2);
        if (srcFieldDeclaration == null || dstFieldDeclaration == null)
            return;
        if (srcFieldDeclaration.isIsoStructuralTo(dstFieldDeclaration))
            mappingStore.addMappingRecursively(srcFieldDeclaration,dstFieldDeclaration);
        //the parameter with a changed type, or becoming a property, i.e., viewBinding: T -> val viewBinding: T
        else if (!Constants.isCrossLanguage(LANG1, LANG2) && srcFieldDeclaration.getType().name.equals(dstFieldDeclaration.getType().name)) {
            new LeafMatcher(LANG1, LANG2).match(srcFieldDeclaration,dstFieldDeclaration,mappingStore);
            mappingStore.addMapping(srcFieldDeclaration,dstFieldDeclaration);
        }
        //the KDoc of the parameters, i.e., class A(/** doc */ val x: Int)
        if (left.getJavadoc().isPresent() && right.getJavadoc().isPresent()) {
            UMLJavadoc leftJavadoc = left.getJavadoc().get();
            UMLJavadoc rightJavadoc = right.getJavadoc().get();
            new JavaDocMatcher(optimizationData, leftJavadoc, rightJavadoc, Optional.of(new UMLJavadocDiff(leftJavadoc, rightJavadoc)), LANG1, LANG2)
                    .match(srcTypeDeclaration, dstTypeDeclaration, mappingStore);
        }
    }

    //the primary constructor has no annotations in the model, so its annotations are matched by name, i.e., class TaskDetailViewModel @Inject constructor(...)
    private void processPrimaryConstructorAnnotations(Tree srcModifiers, Tree dstModifiers, ExtendedMultiMappingStore mappingStore) {
        for (Tree srcAnnotation : srcModifiers.getChildren()) {
            String name = annotationName(srcAnnotation, LANG1);
            if (name == null)
                continue;
            for (Tree dstAnnotation : dstModifiers.getChildren()) {
                if (!name.equals(annotationName(dstAnnotation, LANG2)) || mappingStore.isDstMapped(dstAnnotation))
                    continue;
                if (srcAnnotation.isIsoStructuralTo(dstAnnotation))
                    mappingStore.addMappingRecursively(srcAnnotation, dstAnnotation);
                else
                    new IgnoringCommentsLeafMatcher(LANG1, LANG2).match(srcAnnotation, dstAnnotation, mappingStore);
                break;
            }
        }
    }

    //the name of an annotation, i.e., class_modifier -> [at, user_type -> type_identifier], or null for a modifier keyword
    private static String annotationName(Tree modifier, Constants LANG) {
        if (!modifier.getType().name.equals(LANG.CLASS_MODIFIER) || modifier.getChildren().isEmpty() || !modifier.getChild(0).getType().name.equals(LANG.AT))
            return null;
        for (Tree t : modifier.preOrder()) {
            if (t.getType().name.equals(LANG.TYPE_IDENTIFIER))
                return t.getLabel();
        }
        return null;
    }

    private void processVariableDeclaratorPair(Tree tree1, Tree tree2, ExtendedMultiMappingStore mappingStore) {
        mappingStore.addMapping(tree1, tree2);
        Pair<Tree,Tree> identifiers = Helpers.findPairOfType(tree1,tree2,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
        if (identifiers != null) {
            mappingStore.addMapping(identifiers.first, identifiers.second);
        }
        //the object literal assigned to a destructuring pattern, i.e., var [x] = { [Symbol.iterator]: function* () {...} }
        for (String patternType : List.of(LANG1.ARRAY_PATTERN, LANG1.OBJECT_PATTERN)) {
            Pair<Tree,Tree> patterns = Helpers.findPairOfType(tree1,tree2,patternType,patternType);
            if (patterns != null && TreeUtilFunctions.isIsomorphicTo(patterns.first, patterns.second)) {
                mappingStore.addMappingRecursively(patterns.first, patterns.second);
            }
        }
        Pair<Tree,Tree> equals = Helpers.findPairOfType(tree1,tree2,LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
        if (equals != null) {
            mappingStore.addMapping(equals.first, equals.second);
        }
        Pair<Tree,Tree> arrowFunctions = Helpers.findPairOfType(tree1,tree2,LANG1.ARROW_FUNCTION,LANG2.ARROW_FUNCTION);
        if(arrowFunctions != null) {
            mappingStore.addMapping(arrowFunctions.first, arrowFunctions.second);
            BodyMapperMatcher.processArrowFunction(arrowFunctions.first, arrowFunctions.second, mappingStore, LANG1, LANG2);
        }
        Pair<Tree,Tree> typeAnnotations = Helpers.findPairOfType(tree1,tree2,LANG1.TYPE_ANNOTATION,LANG2.TYPE_ANNOTATION);
        if(typeAnnotations != null) {
            mappingStore.addMappingRecursively(typeAnnotations.first, typeAnnotations.second);
        }
        Pair<Tree,Tree> objects = Helpers.findPairOfType(tree1,tree2,LANG1.OBJECT,LANG2.OBJECT);
        if (objects != null) {
            mappingStore.addMapping(objects.first, objects.second);
            Pair<Tree,Tree> opening = Helpers.findPairOfType(objects.first,objects.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
            if (opening != null) {
                mappingStore.addMapping(opening.first,opening.second);
            }
            Pair<Tree,Tree> closing = Helpers.findPairOfType(objects.first,objects.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
            if (closing != null) {
                mappingStore.addMapping(closing.first,closing.second);
            }
        }
        if(tree1.getParent().getType().name.equals(LANG1.LEXICAL_DECLARATION) && tree2.getParent().getType().name.equals(LANG2.LEXICAL_DECLARATION)) {
            mappingStore.addMapping(tree1.getParent(), tree2.getParent());
            Pair<Tree,Tree> const_keywords = Helpers.findPairOfType(tree1.getParent(),tree2.getParent(),LANG1.CONST_KEYWORD,LANG2.CONST_KEYWORD);
            if(const_keywords != null) {
                mappingStore.addMapping(const_keywords.first, const_keywords.second);
            }
            Pair<Tree,Tree> semicolons = Helpers.findPairOfType(tree1.getParent(),tree2.getParent(),LANG1.SEMICOLON,LANG2.SEMICOLON);
            if(semicolons != null) {
                mappingStore.addMapping(semicolons.first, semicolons.second);
            }
            processDeclarationExportStatements(tree1.getParent(), tree2.getParent(), mappingStore);
        }
        if(tree1.getParent().getType().name.equals(LANG1.VARIABLE_DECLARATION) && tree2.getParent().getType().name.equals(LANG2.VARIABLE_DECLARATION)) {
            mappingStore.addMapping(tree1.getParent(), tree2.getParent());
            Pair<Tree,Tree> var_keywords = Helpers.findPairOfType(tree1.getParent(),tree2.getParent(),LANG1.VAR_KEYWORD,LANG2.VAR_KEYWORD);
            if(var_keywords != null) {
                mappingStore.addMapping(var_keywords.first, var_keywords.second);
            }
            Pair<Tree,Tree> semicolons = Helpers.findPairOfType(tree1.getParent(),tree2.getParent(),LANG1.SEMICOLON,LANG2.SEMICOLON);
            if(semicolons != null) {
                mappingStore.addMapping(semicolons.first, semicolons.second);
            }
            processDeclarationExportStatements(tree1.getParent(), tree2.getParent(), mappingStore);
        }
    }

    //the export statements of the object literal declarations exported on both sides, i.e., export const GatsbyCLI = {...} (gatsby a5952f69),
    //without the replacement of a one-sided export statement in processExportStatements, since the declaration may have moved to another file
    private void processDeclarationExportStatements(Tree declaration1, Tree declaration2, ExtendedMultiMappingStore mappingStore) {
        Tree export1 = declaration1.getParent();
        Tree export2 = declaration2.getParent();
        if (export1 != null && export2 != null && export1.getType().name.equals(LANG1.EXPORT_STATEMENT) && export2.getType().name.equals(LANG2.EXPORT_STATEMENT)) {
            mappingStore.addMapping(export1, export2);
            Pair<Tree,Tree> exportKeywords = Helpers.findPairOfType(export1, export2, LANG1.EXPORT_KEYWORD, LANG2.EXPORT_KEYWORD);
            if (exportKeywords != null) {
                mappingStore.addMapping(exportKeywords.first, exportKeywords.second);
            }
        }
    }

    private void processInterfaceToSuperclassOrOpposite(UMLClassBaseDiff classDiff, ExtendedMultiMappingStore mappingStore, Tree srcTypeDeclaration, Tree dstTypeDeclaration) {
        if (classDiff.getImplementedInterfaceBecomesSuperclass().isPresent()) {
            org.apache.commons.lang3.tuple.Pair<UMLType, UMLType> umlTypeUMLTypePair = classDiff.getImplementedInterfaceBecomesSuperclass().get();
            processLocationInfoProvidersRecursively(srcTypeDeclaration, dstTypeDeclaration, mappingStore,umlTypeUMLTypePair.getLeft(),umlTypeUMLTypePair.getRight());
        }
        if (classDiff.getSuperclassBecomesImplementedInterface().isPresent()) {
            org.apache.commons.lang3.tuple.Pair<UMLType, UMLType> umlTypeUMLTypePair = classDiff.getSuperclassBecomesImplementedInterface().get();
            processLocationInfoProvidersRecursively(srcTypeDeclaration, dstTypeDeclaration, mappingStore,umlTypeUMLTypePair.getLeft(),umlTypeUMLTypePair.getRight());
        }
    }

    private void processClassImplementedInterfaces(Tree srcTree, Tree dstTree, UMLClassBaseDiff classDiff, ExtendedMultiMappingStore mappingStore) {
        for (org.apache.commons.lang3.tuple.Pair<UMLType, UMLType> commonInterface : classDiff.getInterfaceListDiff().getCommonTypes())
            processLocationInfoProvidersRecursively(srcTree, dstTree, mappingStore, commonInterface.getLeft(), commonInterface.getRight());
        for (org.apache.commons.lang3.tuple.Pair<UMLType, UMLType> changedInterface : classDiff.getInterfaceListDiff().getChangedTypes())
            processLocationInfoProvidersRecursively(srcTree, dstTree, mappingStore, changedInterface.getLeft(), changedInterface.getRight());
        String keyword = LANG1.IMPLEMENTS_KEYWORD;
        if (classDiff.getOriginalClass().isInterface())
            keyword = LANG1.EXTENDS_KEYWORD;
        new KeywordMatcher(LANG1, LANG2, LANG1.TYPE_INHERITANCE_KEYWORD, LANG2.TYPE_INHERITANCE_KEYWORD, keyword).match(srcTree, dstTree, mappingStore);
        Pair<Tree, Tree> extendTypeClause = Helpers.findPairOfType(srcTree,dstTree, LANG1.EXTENDS_TYPE_CLAUSE, LANG2.EXTENDS_TYPE_CLAUSE);
        if(extendTypeClause != null) {
            mappingStore.addMapping(extendTypeClause.first,extendTypeClause.second);
            Pair<Tree, Tree> extendKeywords = Helpers.findPairOfType(extendTypeClause.first,extendTypeClause.second, LANG1.EXTENDS_KEYWORD, LANG2.EXTENDS_KEYWORD);
            if(extendKeywords != null) {
                mappingStore.addMapping(extendKeywords.first,extendKeywords.second);
            }
        }
    }


    private void processClassPermittedTypes(Tree srcTree, Tree dstTree, UMLClassBaseDiff classDiff, ExtendedMultiMappingStore mappingStore) {
        for (org.apache.commons.lang3.tuple.Pair<UMLType, UMLType> commonInterface : classDiff.getPermittedTypeListDiff().getCommonTypes())
            processLocationInfoProvidersRecursively(srcTree, dstTree, mappingStore, commonInterface.getLeft(), commonInterface.getRight());
        for (org.apache.commons.lang3.tuple.Pair<UMLType, UMLType> changedInterface : classDiff.getPermittedTypeListDiff().getChangedTypes())
            processLocationInfoProvidersRecursively(srcTree, dstTree, mappingStore, changedInterface.getLeft(), changedInterface.getRight());
        new KeywordMatcher(LANG1, LANG2, LANG1.PERMITS_KEYWORD, LANG2.PERMITS_KEYWORD, LANG1.PERMITS_KEYWORD_LABEL).match(srcTree, dstTree, mappingStore);
    }

    private void processLocationInfoProvidersRecursively(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore, LocationInfoProvider left, LocationInfoProvider right) {
        Tree srcSubTree = TreeUtilFunctions.findByLocationInfo(srcTree, left.getLocationInfo(), LANG1);
        Tree dstSubTree = TreeUtilFunctions.findByLocationInfo(dstTree, right.getLocationInfo(), LANG2);
        if (srcSubTree == null || dstSubTree == null) return;
        if (srcSubTree.isIsoStructuralTo(dstSubTree))
            mappingStore.addMappingRecursively(srcSubTree,dstSubTree);
        //the extended generic types with other type arguments, i.e., extends Actor<TokenDocumentPF2e, ItemTypeMap> -> extends Actor<TParent> (pf2e 4a785a63)
        else if (left instanceof UMLType type1 && right instanceof UMLType type2 && type1.getClassType().equals(type2.getClassType()) &&
                !processTypeArguments(srcSubTree, dstSubTree, type1, type2, mappingStore))
            mappingStore.addMappingRecursively(srcSubTree, dstSubTree);
        Tree parent1 = srcSubTree.getParent();
        Tree parent2 = dstSubTree.getParent();
        if(parent1.getType().name.equals(LANG1.BASE_CLASS_CLAUSE) && parent2.getType().name.equals(LANG2.BASE_CLASS_CLAUSE)) {
            if(parent1.isIsoStructuralTo(parent2)) {
                mappingStore.addMappingRecursively(parent1,parent2);
            }
            else {
                mappingStore.addMapping(parent1,parent2);
                Pair<Tree,Tree> colons = Helpers.findPairOfType(parent1, parent2, LANG1.COLON,LANG2.COLON);
                if(colons != null) {
                    mappingStore.addMapping(colons.first, colons.second);
                }
                if(srcSubTree != null && dstSubTree != null) {
                    mappingStore.addMappingRecursively(srcSubTree,dstSubTree);
                    int index1 = parent1.getChildPosition(srcSubTree);
                    int index2 = parent2.getChildPosition(dstSubTree);
                    matchFollowingCommas(parent1, parent2, srcSubTree, dstSubTree, mappingStore);
                    //the identical access specifier and virtual keyword before the base type, i.e., public in public Base and public virtual Base
                    for(String keyword : new String[] {LANG1.ACCESS_SPECIFIER, LANG1.VIRTUAL_KEYWORD}) {
                        Tree t1 = precedingInBaseSpecifier(parent1, index1, keyword, LANG1);
                        Tree t2 = precedingInBaseSpecifier(parent2, index2, keyword, LANG2);
                        if(t1 != null && t2 != null && t1.isIsoStructuralTo(t2))
                            mappingStore.addMappingRecursively(t1,t2);
                    }
                }
            }
        }
        if(parent1.getType().name.equals(LANG1.CONSTRUCTOR_INVOCATION) && parent2.getType().name.equals(LANG2.CONSTRUCTOR_INVOCATION)) {
            mappingStore.addMappingRecursively(parent1,parent2);
            if(parent1.getParent().getType().name.equals(LANG1.DELEGATION_SPECIFIER) && parent2.getParent().getType().name.equals(LANG2.DELEGATION_SPECIFIER)) {
                mappingStore.addMapping(parent1.getParent(), parent2.getParent());
            }
        }
        if (parent1.getType().name.equals(LANG1.GENERIC_TYPE) && parent2.getType().name.equals(LANG2.GENERIC_TYPE)) {
            if (parent1.isIsoStructuralTo(parent2))
                mappingStore.addMappingRecursively(parent1,parent2);
        }
        //the comma after a common type extended by an interface, i.e., interface NPCArmorClass extends StatisticModifier, ArmorClassData (pf2e 4a785a63)
        if (parent1.getType().name.equals(LANG1.EXTENDS_TYPE_CLAUSE) && parent2.getType().name.equals(LANG2.EXTENDS_TYPE_CLAUSE)) {
            matchFollowingCommas(parent1, parent2, srcSubTree, dstSubTree, mappingStore);
        }
        if (parent1.getType().name.equals(LANG1.IMPLEMENTS_CLAUSE) && parent2.getType().name.equals(LANG2.IMPLEMENTS_CLAUSE)) {
            mappingStore.addMapping(parent1, parent2);
            Pair<Tree, Tree> implement = Helpers.findPairOfType(parent1, parent2, LANG1.IMPLEMENTS_KEYWORD, LANG2.IMPLEMENTS_KEYWORD);
            if (implement != null) {
                mappingStore.addMapping(implement.first,implement.second);
            }
            matchFollowingCommas(parent1, parent2, srcSubTree, dstSubTree, mappingStore);
            if(parent1.getParent().getType().name.equals(LANG1.CLASS_HERITAGE) && parent2.getParent().getType().name.equals(LANG2.CLASS_HERITAGE)) {
                mappingStore.addMapping(parent1.getParent(), parent2.getParent());
            }
        }
    }
    //the comma after a common type in a list of types, i.e., the comma after A in implements A, B
    private void matchFollowingCommas(Tree parent1, Tree parent2, Tree child1, Tree child2, ExtendedMultiMappingStore mappingStore) {
        int index1 = parent1.getChildPosition(child1);
        int index2 = parent2.getChildPosition(child2);
        if(index1 >= 0 && index2 >= 0 && parent1.getChildren().size() > index1+1 && parent1.getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                parent2.getChildren().size() > index2+1 && parent2.getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
            mappingStore.addMapping(parent1.getChild(index1+1), parent2.getChild(index2+1));
        }
    }
    //the node of the type before the base type in the same base specifier of the base class clause, i.e., public in public virtual Base
    private static Tree precedingInBaseSpecifier(Tree baseClassClause, int typeIndex, String type, Constants LANG) {
        for(int i = typeIndex-1; i >= 0; i--) {
            Tree child = baseClassClause.getChild(i);
            if(child.getType().name.equals(type))
                return child;
            if(child.isLeaf() && (child.getLabel().equals(LANG.COMMA) || child.getLabel().equals(LANG.COLON)))
                return null;
        }
        return null;
    }

    private void processSuperClasses(Tree srcTree, Tree dstTree, UMLClassBaseDiff classDiff, ExtendedMultiMappingStore mappingStore) {
        UMLType srcParentUML = classDiff.getOldSuperclass();
        UMLType dstParentUML = classDiff.getNewSuperclass();
        if (srcParentUML != null && dstParentUML != null) {
            processLocationInfoProvidersRecursively(srcTree, dstTree, mappingStore, srcParentUML, dstParentUML);
            processArgumentList(srcTree, dstTree, mappingStore, srcParentUML, dstParentUML);

        }
        new KeywordMatcher(LANG1, LANG2, LANG1.TYPE_INHERITANCE_KEYWORD, LANG2.TYPE_INHERITANCE_KEYWORD, LANG1.EXTENDS_KEYWORD).match(srcTree, dstTree, mappingStore);
        //the C# base list, with its colon and commas, i.e., : Base, IDisposable in class C : Base, IDisposable
        Pair<Tree, Tree> baseLists = Helpers.findPairOfType(srcTree,dstTree, LANG1.BASE_LIST, LANG2.BASE_LIST);
        if(baseLists != null) {
            mappingStore.addMapping(baseLists.first,baseLists.second);
            Pair<Tree, Tree> colons = Helpers.findPairOfType(baseLists.first,baseLists.second, LANG1.COLON, LANG2.COLON);
            if(colons != null) {
                mappingStore.addMapping(colons.first,colons.second);
            }
            for(Pair<Tree, Tree> commas : Helpers.findPairsOfType(baseLists.first,baseLists.second, LANG1.COMMA, LANG2.COMMA)) {
                mappingStore.addMapping(commas.first,commas.second);
            }
        }
        Pair<Tree, Tree> classHeritage = Helpers.findPairOfType(srcTree,dstTree, LANG1.CLASS_HERITAGE, LANG2.CLASS_HERITAGE);
        if(classHeritage != null) {
            mappingStore.addMapping(classHeritage.first,classHeritage.second);
            Pair<Tree, Tree> extendClauses = Helpers.findPairOfType(classHeritage.first,classHeritage.second, LANG1.EXTENDS_CLAUSE, LANG2.EXTENDS_CLAUSE);
            if(extendClauses != null) {
                mappingStore.addMapping(extendClauses.first,extendClauses.second);
                Pair<Tree, Tree> extendKeywords = Helpers.findPairOfType(extendClauses.first,extendClauses.second, LANG1.EXTENDS_KEYWORD, LANG2.EXTENDS_KEYWORD);
                if(extendKeywords != null) {
                    mappingStore.addMapping(extendKeywords.first,extendKeywords.second);
                }
                Pair<Tree, Tree> member_expressions = Helpers.findPairOfType(extendClauses.first,extendClauses.second, LANG1.MEMBER_EXPRESSION, LANG2.MEMBER_EXPRESSION);
                if(member_expressions != null) {
                    mappingStore.addMappingRecursively(member_expressions.first, member_expressions.second);
                }
                Pair<Tree, Tree> type_arguments = Helpers.findPairOfType(extendClauses.first,extendClauses.second, LANG1.TYPE_ARGUMENTS, LANG2.TYPE_ARGUMENTS);
                if(type_arguments != null) {
                    mappingStore.addMappingRecursively(type_arguments.first, type_arguments.second);
                }
            }
            else {
                Tree extendClause2 = TreeUtilFunctions.findChildByType(classHeritage.second, LANG2.EXTENDS_CLAUSE);
                if(extendClause2 != null && TreeUtilFunctions.findChildByType(classHeritage.first, LANG1.EXTENDS_CLAUSE) == null) {
                    //the JavaScript class_heritage has no extends_clause, i.e., class X extends Y {} -> class X extends Y {} in TypeScript
                    //the extends_clause is replaced with its children after all diffs are matched, so that the supertype is not moved
                    optimizationData.getDeferredFlattenings().flattenKeepingMappings(classHeritage.second, extendClause2);
                    Pair<Tree, Tree> extendKeywords = Helpers.findPairOfType(classHeritage.first, extendClause2, LANG1.EXTENDS_KEYWORD, LANG2.EXTENDS_KEYWORD);
                    if(extendKeywords != null) {
                        mappingStore.addMapping(extendKeywords.first,extendKeywords.second);
                    }
                }
                else if(extendClause2 == null && TreeUtilFunctions.findChildByType(classHeritage.first, LANG1.EXTENDS_CLAUSE) == null) {
                    //the JavaScript class_heritage has the extends keyword as a child, i.e., class A extends B {} -> class A extends B {}
                    Pair<Tree, Tree> extendKeywords = Helpers.findPairOfType(classHeritage.first, classHeritage.second, LANG1.EXTENDS_KEYWORD, LANG2.EXTENDS_KEYWORD);
                    if(extendKeywords != null) {
                        mappingStore.addMapping(extendKeywords.first,extendKeywords.second);
                    }
                }
            }
        }
    }

    private void processArgumentList(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore, UMLType left, UMLType right) {
        Tree srcSubTree = TreeUtilFunctions.findByLocationInfo(srcTree, left.getLocationInfo(), LANG1);
        Tree dstSubTree = TreeUtilFunctions.findByLocationInfo(dstTree, right.getLocationInfo(), LANG2);
        if (srcSubTree == null || dstSubTree == null) return;
        Tree src_argumentList = srcSubTree.getParent();
        Tree dst_argumentList = dstSubTree.getParent();
        if (src_argumentList != null && dst_argumentList != null &&
                (src_argumentList.getType().name.equals(LANG1.ARGUMENT_LIST) || src_argumentList.getType().name.equals(LANG1.CONSTRUCTOR_INVOCATION)) &&
                (dst_argumentList.getType().name.equals(LANG2.ARGUMENT_LIST) || dst_argumentList.getType().name.equals(LANG2.CONSTRUCTOR_INVOCATION))) {
            if(src_argumentList.isIsomorphicTo(dst_argumentList))
                mappingStore.addMappingRecursively(src_argumentList,dst_argumentList);
            else
                mappingStore.addMapping(src_argumentList,dst_argumentList);
        }
        if (src_argumentList.getParent().getType().name.equals(LANG1.DELEGATION_SPECIFIER) && dst_argumentList.getParent().getType().name.equals(LANG2.DELEGATION_SPECIFIER)) {
            mappingStore.addMapping(src_argumentList.getParent(),dst_argumentList.getParent());
        }
    }

    public void processTypeAliasList(Tree srcTree, Tree dstTree, UMLTypeAliasListDiff typeAliasListDiff, ExtendedMultiMappingStore mappingStore) {
        for (org.apache.commons.lang3.tuple.Pair<UMLTypeAlias, UMLTypeAlias> typeAliasPair : typeAliasListDiff.getCommonTypeAliases()) {
            if (!processTypeAliasPair(srcTree, dstTree, typeAliasPair.getLeft(), typeAliasPair.getRight(), mappingStore)) return;
        }
        for (UMLTypeAliasDiff aliasDiff : typeAliasListDiff.getTypeAliasDiffs()) {
            if (!processTypeAliasPair(srcTree, dstTree, aliasDiff.getRemovedTypeAlias(), aliasDiff.getAddedTypeAlias(), mappingStore)) return;
        }
    }

    //a pair of type aliases, also of different files (a type alias moved to another file); false when a type alias is not found in its tree
    public boolean processTypeAliasPair(Tree srcTree, Tree dstTree, UMLTypeAlias alias1, UMLTypeAlias alias2, ExtendedMultiMappingStore mappingStore) {
        Tree srcSubTree = TreeUtilFunctions.findByLocationInfo(srcTree, alias1.getLocationInfo(), LANG1);
        Tree dstSubTree = TreeUtilFunctions.findByLocationInfo(dstTree, alias2.getLocationInfo(), LANG2);
        if (srcSubTree == null || dstSubTree == null) return false;
        //the comments of the type aliases, i.e., the doc comment of a type alias moved to another file
        new CommentMatcher(optimizationData, new UMLCommentListDiff(alias1.getComments(), alias2.getComments()), LANG1, LANG2).match(srcTree, dstTree, mappingStore);
        if (processPythonTypeAlias(srcSubTree, dstSubTree, mappingStore)) return true;
        if (processTypeScriptTypeAlias(srcSubTree, dstSubTree, alias1, alias2, mappingStore)) return true;
        if (srcSubTree.getType().equals(dstSubTree.getType()) && !childTypes(srcSubTree).equals(childTypes(dstSubTree)))
            processTypeAliasParts(srcSubTree, dstSubTree, alias1, alias2, mappingStore);
        else
            mappingStore.addMappingRecursively(srcSubTree,dstSubTree);
        if(srcSubTree.getParent().getType().name.equals(LANG1.TEMPLATE_DECLARATION) && dstSubTree.getParent().getType().name.equals(LANG2.TEMPLATE_DECLARATION)) {
            mappingStore.addMapping(srcSubTree.getParent(), dstSubTree.getParent());
            Pair<Tree, Tree> templates = Helpers.findPairOfType(srcSubTree.getParent(), dstSubTree.getParent(),LANG1.TEMPLATE_KEYWORD,LANG2.TEMPLATE_KEYWORD);
            if (templates != null) {
                mappingStore.addMapping(templates.first,templates.second);
            }
            Pair<Tree, Tree> templateParameterLists = Helpers.findPairOfType(srcSubTree.getParent(), dstSubTree.getParent(),LANG1.TEMPLATE_PARAMETER_LIST,LANG2.TEMPLATE_PARAMETER_LIST);
            if (templateParameterLists != null) {
                mappingStore.addMappingRecursively(templateParameterLists.first,templateParameterLists.second);
            }
        }
        return true;
    }

    private static List<String> childTypes(Tree tree) {
        return tree.getChildren().stream().map(child -> child.getType().name).toList();
    }

    //the type aliases with different parts, i.e., type ShutdownHandles = (...); -> pub(super) type ShutdownHandles = (...);, whose aliased types are paired by the model,
    //and their other parts by type, i.e., the keyword, the name, the type parameters and the =
    private void processTypeAliasParts(Tree srcSubTree, Tree dstSubTree, UMLTypeAlias alias1, UMLTypeAlias alias2, ExtendedMultiMappingStore mappingStore) {
        mappingStore.addMapping(srcSubTree, dstSubTree);
        Tree aliasedType = TreeUtilFunctions.findByLocationInfo(srcSubTree, alias1.getRightType().getLocationInfo(), LANG1);
        String[] types = srcSubTree.getChildren().stream().filter(child -> child != aliasedType).map(child -> child.getType().name).distinct().toArray(String[]::new);
        Helpers.matchChildrenOfTypes(srcSubTree, dstSubTree, LANG1, LANG2, mappingStore, types);
        processFunctionTypePair(srcSubTree, dstSubTree, alias1.getRightType(), alias2.getRightType(), mappingStore);
    }

    //the parts of the TypeScript type alias declarations, i.e., the type keywords, the equal operators, and the members of their union and intersection types
    private void processTypeAliasDeclaration(Tree srcTypeDeclaration, Tree dstTypeDeclaration, boolean sameMemberlessObjectType, ExtendedMultiMappingStore mappingStore) {
        Pair<Tree, Tree> object_types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.OBJECT_TYPE, LANG2.OBJECT_TYPE);
        if (object_types != null && sameMemberlessObjectType && object_types.first.isIsomorphicTo(object_types.second)) {
            mappingStore.addMappingRecursively(object_types.first, object_types.second);
        }
        else if (object_types != null) {
            mappingStore.addMapping(object_types.first, object_types.second);
            Pair<Tree,Tree> opening = Helpers.findPairOfType(object_types.first,object_types.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
            if (opening != null) {
                mappingStore.addMapping(opening.first,opening.second);
            }
            Pair<Tree,Tree> closing = Helpers.findPairOfType(object_types.first,object_types.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
            if (closing != null) {
                mappingStore.addMapping(closing.first,closing.second);
            }
        }
        else {
            Pair<Tree, Tree> wrappedObjectTypes = objectTypeWrappedInComposite(srcTypeDeclaration, dstTypeDeclaration);
            if(wrappedObjectTypes != null) {
                processObjectTypePair(wrappedObjectTypes.first, wrappedObjectTypes.second, mappingStore);
            }
            Pair<Tree, Tree> intersection_types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.INTERSECTION_TYPE, LANG2.INTERSECTION_TYPE);
            if(intersection_types != null) {
                processTypeAliasMembers(intersection_types.first, intersection_types.second, mappingStore);
            }
            Pair<Tree, Tree> union_types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.UNION_TYPE, LANG2.UNION_TYPE);
            if(union_types != null) {
                processTypeAliasMembers(union_types.first, union_types.second, mappingStore);
            }
            Pair<Tree, Tree> generic_types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.GENERIC_TYPE, LANG2.GENERIC_TYPE);
            if(generic_types != null) {
                if(generic_types.first.isIsoStructuralTo(generic_types.second)) {
                    mappingStore.addMappingRecursively(generic_types.first, generic_types.second);
                }
                else {
                    mappingStore.addMapping(generic_types.first, generic_types.second);
                }
            }
        }
        Pair<Tree, Tree> types = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.TYPE_KEYWORD, LANG2.TYPE_KEYWORD);
        if(types != null) {
            mappingStore.addMapping(types.first, types.second);
        }
        Pair<Tree, Tree> equalOperators = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.EQUAL_OPERATOR, LANG2.EQUAL_OPERATOR);
        if(equalOperators != null) {
            mappingStore.addMapping(equalOperators.first, equalOperators.second);
            //check if the aliased type is just a type_identifier
            int index1 = srcTypeDeclaration.getChildPosition(equalOperators.first);
            int index2 = dstTypeDeclaration.getChildPosition(equalOperators.second);
            if(srcTypeDeclaration.getChildren().size() > index1+1 && srcTypeDeclaration.getChild(index1+1).getType().name.equals(LANG1.TYPE_IDENTIFIER) &&
                    dstTypeDeclaration.getChildren().size() > index2+1 && dstTypeDeclaration.getChild(index2+1).getType().name.equals(LANG2.TYPE_IDENTIFIER)) {
                Tree t1 = srcTypeDeclaration.getChild(index1+1);
                Tree t2 = dstTypeDeclaration.getChild(index2+1);
                mappingStore.addMapping(t1,t2);
            }
        }
        Pair<Tree, Tree> semicolons = Helpers.findPairOfType(srcTypeDeclaration,dstTypeDeclaration, LANG1.SEMICOLON, LANG2.SEMICOLON);
        if(semicolons != null) {
            mappingStore.addMapping(semicolons.first, semicolons.second);
        }
    }

    //the TypeScript type aliases, whose aliased types are matched, and their export statements, i.e., export type Kind = 'a' | 'b' -> export type Kind = 'a' | 'b' | 'c'
    private boolean processTypeScriptTypeAlias(Tree srcSubTree, Tree dstSubTree, UMLTypeAlias alias1, UMLTypeAlias alias2, ExtendedMultiMappingStore mappingStore) {
        if (!srcSubTree.getType().name.equals(LANG1.TYPE_ALIAS_DECLARATION) || !dstSubTree.getType().name.equals(LANG2.TYPE_ALIAS_DECLARATION)) return false;
        if (srcSubTree.isIsomorphicTo(dstSubTree)) {
            mappingStore.addMappingRecursively(srcSubTree, dstSubTree);
        }
        else {
            //the aliased types, whose union members are paired by the model, and then the parts of the declarations, like for the type aliases modeled as classes
            processFunctionTypePair(srcSubTree, dstSubTree, alias1.getRightType(), alias2.getRightType(), mappingStore);
            mappingStore.addMapping(srcSubTree, dstSubTree);
            processNameAndTypeParameters(srcSubTree, dstSubTree, mappingStore);
            processTypeAliasDeclaration(srcSubTree, dstSubTree, false, mappingStore);
        }
        processExportStatements(srcSubTree, dstSubTree, mappingStore);
        return true;
    }

    //a class declared as a type alias with the same name in the same file, or the reverse, i.e., export interface Account extends User {} -> export type Account = User,
    //whose declarations, names, type parameters and export statements are matched; the members of the class are matched by the refactorings moving them
    public void processClassTypeAliasPair(Tree srcTree, Tree dstTree, UMLClassTypeAliasDiff classTypeAliasDiff, ExtendedMultiMappingStore mappingStore) {
        Tree srcSubTree = declarationTree(srcTree, classTypeAliasDiff.getOriginalDeclaration(), LANG1);
        Tree dstSubTree = declarationTree(dstTree, classTypeAliasDiff.getNextDeclaration(), LANG2);
        if (srcSubTree == null || dstSubTree == null) return;
        new CommentMatcher(optimizationData, classTypeAliasDiff.getCommentListDiff(), LANG1, LANG2).match(srcTree, dstTree, mappingStore);
        mappingStore.addMapping(srcSubTree, dstSubTree);
        processNameAndTypeParameters(srcSubTree, dstSubTree, mappingStore);
        //a type alias of an object type, which is a class, i.e., type Options = ReturnType<...> -> type Options = X & { ... }
        if (srcSubTree.getType().name.equals(LANG1.TYPE_ALIAS_DECLARATION) && dstSubTree.getType().name.equals(LANG2.TYPE_ALIAS_DECLARATION)) {
            processTypeAliasDeclaration(srcSubTree, dstSubTree, false, mappingStore);
        }
        processExtendedAndAliasedTypes(srcSubTree, dstSubTree, classTypeAliasDiff.getOriginalDeclaration(), classTypeAliasDiff.getNextDeclaration(), mappingStore);
        processExportStatements(srcSubTree, dstSubTree, mappingStore);
    }

    //the types extended by an interface, matched with the same types aliased by a type alias, as the members of an intersection or as the aliased type, or the reverse,
    //i.e., interface FieldRadiosProps extends FieldProps, FormGroupProps { ... } -> type FieldRadiosProps = FieldProps & FormGroupProps & { ... },
    //and interface Account extends User {} -> type Account = User
    private void processExtendedAndAliasedTypes(Tree srcSubTree, Tree dstSubTree, UMLTypeDeclaration declaration1, UMLTypeDeclaration declaration2, ExtendedMultiMappingStore mappingStore) {
        List<UMLType> types1 = extendedOrAliasedTypes(declaration1, declaration2);
        List<UMLType> types2 = new ArrayList<>(extendedOrAliasedTypes(declaration2, declaration1));
        for (UMLType type1 : types1) {
            for (UMLType type2 : types2) {
                if (type1.equals(type2)) {
                    processLocationInfoProvidersRecursively(srcSubTree, dstSubTree, mappingStore, type1, type2);
                    types2.remove(type2);
                    break;
                }
            }
        }
    }

    //the types extended by an interface paired with a type alias, or the types aliased by a type alias paired with an interface
    private static List<UMLType> extendedOrAliasedTypes(UMLTypeDeclaration declaration, UMLTypeDeclaration other) {
        if (declaration instanceof UMLClass umlClass && umlClass.isInterface() && !(other instanceof UMLClass otherClass && otherClass.isInterface()))
            return umlClass.getImplementedInterfaces();
        if (other instanceof UMLClass otherClass && otherClass.isInterface()) {
            if (declaration instanceof UMLClass umlClass && umlClass.isTypeAlias() && umlClass.getFunctionType().isPresent())
                return intersectionMembers(umlClass.getFunctionType().get());
            if (declaration instanceof UMLTypeAlias typeAlias && typeAlias.getRightType() != null)
                return intersectionMembers(typeAlias.getRightType());
        }
        return List.of();
    }

    private static List<UMLType> intersectionMembers(UMLType type) {
        if (type instanceof ListCompositeType composite && composite.getKind() == ListCompositeType.Kind.INTERSECTION)
            return composite.getTypes();
        return List.of(type);
    }

    //the body of a type declaration whose members are extracted to a type alias, matched with the object type of the type alias, with their braces, i.e.,
    //interface SortProps extends Omit<ButtonProps, 'onChange'> { ... } -> type CustomProps = { ... } (start-ui-web e94236ec Sort/index.tsx L30 -> R30)
    public void processExtractedTypeAlias(Tree srcTree, Tree dstTree, ExtractTypeAliasRefactoring extractTypeAlias, ExtendedMultiMappingStore mappingStore) {
        Tree srcDeclaration = declarationTree(srcTree, extractTypeAlias.getDeclarationBefore(), LANG1);
        Tree dstDeclaration = declarationTree(dstTree, extractTypeAlias.getExtractedTypeAlias(), LANG2);
        if (srcDeclaration == null || dstDeclaration == null) return;
        Tree body1 = interfaceBodyOrObjectType(srcDeclaration, LANG1);
        Tree body2 = interfaceBodyOrObjectType(dstDeclaration, LANG2);
        if (body1 != null && body2 != null && !mappingStore.isSrcMapped(body1) && !mappingStore.isDstMapped(body2)) {
            processObjectTypePair(body1, body2, mappingStore);
        }
    }

    //the names and the type parameters of two type declarations, i.e., FetchMoreFunction<TData, TVariables extends OperationVariables> of two type aliases
    private void processNameAndTypeParameters(Tree srcSubTree, Tree dstSubTree, ExtendedMultiMappingStore mappingStore) {
        Pair<Tree, Tree> names = Helpers.findPairOfType(srcSubTree, dstSubTree, LANG1.TYPE_IDENTIFIER, LANG2.TYPE_IDENTIFIER);
        if (names != null) {
            mappingStore.addMapping(names.first, names.second);
        }
        Pair<Tree, Tree> typeParameters = Helpers.findPairOfType(srcSubTree, dstSubTree, LANG1.TYPE_PARAMETERS, LANG2.TYPE_PARAMETERS);
        if (typeParameters != null) {
            if (typeParameters.first.isIsomorphicTo(typeParameters.second)) {
                mappingStore.addMappingRecursively(typeParameters.first, typeParameters.second);
            }
            else {
                new LeafMatcher(LANG1, LANG2).match(typeParameters.first, typeParameters.second, mappingStore);
                mappingStore.addMapping(typeParameters.first, typeParameters.second);
            }
        }
    }

    private Tree declarationTree(Tree tree, UMLTypeDeclaration declaration, Constants LANG) {
        if (declaration instanceof UMLClass umlClass)
            return TreeUtilFunctions.findByLocationInfo(tree, umlClass.getLocationInfo(), LANG, astTypes(umlClass, LANG));
        return TreeUtilFunctions.findByLocationInfo(tree, declaration.getLocationInfo(), LANG);
    }

    //the export statements and the namespaces declaring the type declarations, like for the classes
    private void processExportStatements(Tree srcSubTree, Tree dstSubTree, ExtendedMultiMappingStore mappingStore) {
        Tree export1 = srcSubTree.getParent();
        Tree export2 = dstSubTree.getParent();
        if (export1 != null && export2 != null && export1.getType().name.equals(LANG1.EXPORT_STATEMENT) && export2.getType().name.equals(LANG2.EXPORT_STATEMENT)) {
            mappingStore.addMapping(export1, export2);
            Pair<Tree,Tree> exportKeywords = Helpers.findPairOfType(export1, export2, LANG1.EXPORT_KEYWORD, LANG2.EXPORT_KEYWORD);
            if (exportKeywords != null) {
                mappingStore.addMapping(exportKeywords.first, exportKeywords.second);
            }
            processParentInternalModule(export1, export2, mappingStore, LANG1, LANG2);
        }
        else if (export1 != null && export2 != null && !export1.getType().name.equals(LANG1.EXPORT_STATEMENT) && export2.getType().name.equals(LANG2.EXPORT_STATEMENT) &&
                export2.getParent() != null) {
            //the exported type alias has the same parent as the original type alias, i.e., type X = ... -> export type X = ...
            //the export statement is replaced with its children, so that the type alias is not moved
            Tree parent2 = export2.getParent();
            int index = parent2.getChildPosition(export2);
            parent2.getChildren().remove(index);
            for (Tree child : new ArrayList<>(export2.getChildren())) {
                parent2.insertChild(child, index++);
            }
        }
        processParentInternalModule(srcSubTree, dstSubTree, mappingStore, LANG1, LANG2);
    }

    //the Python type aliases, a PEP 695 type statement or a PEP 613 annotated assignment, also replacing one another,
    //i.e., Vector: TypeAlias = list[float] -> type Vector = list[float], whose statements, names, assignment operators and values are matched
    private boolean processPythonTypeAlias(Tree srcSubTree, Tree dstSubTree, ExtendedMultiMappingStore mappingStore) {
        Tree[] alias1 = pythonTypeAlias(srcSubTree, LANG1);
        Tree[] alias2 = pythonTypeAlias(dstSubTree, LANG2);
        if (alias1 == null || alias2 == null) return false;
        if (srcSubTree.getType().name.equals(dstSubTree.getType().name)) {
            new LeafMatcher(LANG1, LANG2).match(srcSubTree, dstSubTree, mappingStore);
            return true;
        }
        mappingStore.addMapping(srcSubTree, dstSubTree);
        mappingStore.addMapping(alias1[0], alias2[0]);
        mappingStore.addMapping(alias1[1], alias2[1]);
        if (alias1[2].isIsomorphicTo(alias2[2])) {
            mappingStore.addMappingRecursively(alias1[2], alias2[2]);
        }
        else {
            new LeafMatcher(LANG1, LANG2).match(alias1[2], alias2[2], mappingStore);
        }
        //the type wrappers of the values of a type alias statement and of an explicit type alias
        if (alias1[2].getParent().getType().name.equals(LANG1.TYPE) && alias2[2].getParent().getType().name.equals(LANG2.TYPE) &&
                !mappingStore.isSrcMapped(alias1[2].getParent()) && !mappingStore.isDstMapped(alias2[2].getParent())) {
            mappingStore.addMapping(alias1[2].getParent(), alias2[2].getParent());
        }
        //the type parameters of the same name, i.e., T in type_params=(T,) and in type CodecT[T] = Codec[T]
        List<Tree> typeParameters2 = pythonTypeParameters(dstSubTree, LANG2);
        for (Tree typeParameter1 : pythonTypeParameters(srcSubTree, LANG1)) {
            for (Tree typeParameter2 : typeParameters2) {
                if (typeParameter1.getLabel().equals(typeParameter2.getLabel()) && !mappingStore.isSrcMapped(typeParameter1) && !mappingStore.isDstMapped(typeParameter2)) {
                    mappingStore.addMapping(typeParameter1, typeParameter2);
                    break;
                }
            }
        }
        return true;
    }

    //the names of the type parameters of a Python type alias statement, i.e., T in type Pair[T] = tuple[T, T], and in Pair = TypeAliasType("Pair", tuple[T, T], type_params=(T,))
    private static List<Tree> pythonTypeParameters(Tree statement, Constants LANG) {
        List<Tree> typeParameters = new ArrayList<>();
        if (statement.getType().name.equals(LANG.TYPE_ALIAS_STATEMENT) && statement.getChildren().size() == 4) {
            for (Tree descendant : statement.getChild(1).preOrder()) {
                if (descendant.getType().name.equals(LANG.SIMPLE_NAME) && descendant.getParent().getType().name.equals(LANG.TYPE) &&
                        descendant.getParent().getParent() != null && descendant.getParent().getParent().getType().name.equals(LANG.TYPE_PARAMETER)) {
                    typeParameters.add(descendant);
                }
            }
        }
        else {
            for (Tree descendant : statement.preOrder()) {
                if (descendant.getType().name.equals(LANG.KEYWORD_ARGUMENT) && descendant.getChildren().size() == 3 &&
                        descendant.getChild(0).getLabel().equals("type_params")) {
                    for (Tree element : descendant.getChild(2).getChildren()) {
                        if (element.getType().name.equals(LANG.SIMPLE_NAME)) {
                            typeParameters.add(element);
                        }
                    }
                }
            }
        }
        return typeParameters;
    }

    //the name, the assignment operator and the value of a Python type alias statement, or null,
    //i.e., type_alias_statement: type, type (identifier, or generic_type with identifier and type_parameter), =, type (value)
    //and expression_statement: assignment (identifier, type (TypeAlias), =, value)
    //the value of a type alias without its type wrapper, so that it matches the value of a TypeAliasType call or of an attribute, i.e., Literal["a", "b"] in X: TypeAlias = Literal["a", "b"]
    private static Tree typeValue(Tree value, Constants LANG) {
        return value.getType().name.equals(LANG.TYPE) && value.getChildren().size() == 1 ? value.getChild(0) : value;
    }

    private static Tree[] pythonTypeAlias(Tree statement, Constants LANG) {
        if (statement.getType().name.equals(LANG.TYPE_ALIAS_STATEMENT) && statement.getChildren().size() == 4) {
            Tree name = statement.getChild(1);
            while (!name.getType().name.equals(LANG.SIMPLE_NAME) && !name.getChildren().isEmpty()) {
                name = name.getChild(0);
            }
            return name.getType().name.equals(LANG.SIMPLE_NAME) ? new Tree[] {name, statement.getChild(2), typeValue(statement.getChild(3), LANG)} : null;
        }
        if (statement.getType().name.equals(LANG.EXPRESSION_STATEMENT) && statement.getChildren().size() == 1) {
            Tree assignment = statement.getChild(0);
            if (assignment.getType().name.equals(LANG.ASSIGNMENT) && assignment.getChildren().size() == 4 &&
                    assignment.getChild(0).getType().name.equals(LANG.SIMPLE_NAME) && assignment.getChild(1).getType().name.equals(LANG.TYPE)) {
                return new Tree[] {assignment.getChild(0), assignment.getChild(2), typeValue(assignment.getChild(3), LANG)};
            }
            //the assignment of an attribute replacing a type alias, i.e., ForwardRef = typing.ForwardRef
            if (assignment.getType().name.equals(LANG.ASSIGNMENT) && assignment.getChildren().size() == 3 &&
                    assignment.getChild(0).getType().name.equals(LANG.SIMPLE_NAME)) {
                return new Tree[] {assignment.getChild(0), assignment.getChild(1), typeAliasTypeValue(assignment.getChild(2), LANG)};
            }
        }
        return null;
    }

    //the statements of the Python type aliases replaced with attributes of the same name, and the reverse, whose names, assignment operators and values are matched,
    //i.e., ForwardRef: typing.TypeAlias = typing.ForwardRef -> ForwardRef = typing.ForwardRef
    private void processTypeAliasesReplacedWithAttributes(Tree srcTree, Tree dstTree, List<org.apache.commons.lang3.tuple.Pair<LocationInfoProvider, LocationInfoProvider>> pairs, ExtendedMultiMappingStore mappingStore) {
        for (org.apache.commons.lang3.tuple.Pair<LocationInfoProvider, LocationInfoProvider> pair : pairs) {
            Tree srcStatement = statementOf(TreeUtilFunctions.findByLocationInfo(srcTree, pair.getLeft().getLocationInfo(), LANG1), LANG1);
            Tree dstStatement = statementOf(TreeUtilFunctions.findByLocationInfo(dstTree, pair.getRight().getLocationInfo(), LANG2), LANG2);
            if (srcStatement == null || dstStatement == null) continue;
            Tree[] declaration1 = pythonTypeAlias(srcStatement, LANG1);
            Tree[] declaration2 = pythonTypeAlias(dstStatement, LANG2);
            if (declaration1 == null || declaration2 == null) continue;
            mappingStore.addMapping(srcStatement, dstStatement);
            if (srcStatement.getType().name.equals(dstStatement.getType().name)) {
                mappingStore.addMapping(srcStatement.getChild(0), dstStatement.getChild(0));
            }
            mappingStore.addMapping(declaration1[0], declaration2[0]);
            mappingStore.addMapping(declaration1[1], declaration2[1]);
            if (declaration1[2].isIsomorphicTo(declaration2[2])) {
                mappingStore.addMappingRecursively(declaration1[2], declaration2[2]);
            }
            else {
                new LeafMatcher(LANG1, LANG2).match(declaration1[2], declaration2[2], mappingStore);
            }
        }
    }

    //the value of a type alias created at runtime is the second argument of TypeAliasType, i.e., Codec in CodecT = compat.TypeAliasType("CodecT", Codec, type_params=(T,))
    private static Tree typeAliasTypeValue(Tree value, Constants LANG) {
        if (value.getType().name.equals(LANG.METHOD_INVOCATION) && value.getChildren().size() == 2 &&
                value.getChild(1).getType().name.equals(LANG.METHOD_INVOCATION_ARGUMENTS) && value.getChild(1).getChildren().size() >= 2) {
            Tree callee = value.getChild(0);
            Tree name = callee.getChildren().isEmpty() ? callee : callee.getChild(callee.getChildren().size() - 1);
            if (name.getType().name.equals(LANG.SIMPLE_NAME) && name.getLabel().equals("TypeAliasType")) {
                return value.getChild(1).getChild(1);
            }
        }
        return value;
    }

    //the statement of a Python type alias, or of the name of an attribute, i.e., the expression_statement of ForwardRef in ForwardRef = typing.ForwardRef
    private static Tree statementOf(Tree tree, Constants LANG) {
        Tree current = tree;
        while (current != null && !current.getType().name.equals(LANG.TYPE_ALIAS_STATEMENT) && !current.getType().name.equals(LANG.EXPRESSION_STATEMENT)) {
            current = current.getParent();
        }
        return current;
    }

    private void processNamedExportList(Tree srcTree, Tree dstTree, UMLNamedExportListDiff namedExportListDiff, ExtendedMultiMappingStore mappingStore) {
        for (org.apache.commons.lang3.tuple.Pair<UMLNamedExport, UMLNamedExport> namedExportPair : namedExportListDiff.getCommonExports()) {
            Tree srcSubTree = TreeUtilFunctions.findByLocationInfo(srcTree, namedExportPair.getLeft().getLocationInfo(), LANG1);
            Tree dstSubTree = TreeUtilFunctions.findByLocationInfo(dstTree, namedExportPair.getRight().getLocationInfo(), LANG2);
            if (srcSubTree == null || dstSubTree == null) continue;
            mappingStore.addMappingRecursively(srcSubTree,dstSubTree);
        }
        for (UMLNamedExportDiff diff : namedExportListDiff.getChangedExports()) {
            Tree srcSubTree = TreeUtilFunctions.findByLocationInfo(srcTree, diff.getOriginalNamedExport().getLocationInfo(), LANG1);
            Tree dstSubTree = TreeUtilFunctions.findByLocationInfo(dstTree, diff.getNextNamedExport().getLocationInfo(), LANG2);
            if (srcSubTree == null || dstSubTree == null) continue;
            mappingStore.addMapping(srcSubTree,dstSubTree);
            Pair<Tree, Tree> exports = Helpers.findPairOfType(srcSubTree,dstSubTree, LANG1.EXPORT_KEYWORD, LANG2.EXPORT_KEYWORD);
            if(exports != null) {
                mappingStore.addMapping(exports.first, exports.second);
            }
            //export type { ... } from "..."
            Pair<Tree, Tree> types = Helpers.findPairOfType(srcSubTree,dstSubTree, LANG1.TYPE_KEYWORD, LANG2.TYPE_KEYWORD);
            if(types != null) {
                mappingStore.addMapping(types.first, types.second);
            }
            Pair<Tree, Tree> export_clauses = Helpers.findPairOfType(srcSubTree,dstSubTree, LANG1.EXPORT_CLAUSE, LANG2.EXPORT_CLAUSE);
            if(export_clauses != null) {
                mappingStore.addMapping(export_clauses.first, export_clauses.second);
                Pair<Tree,Tree> opening = Helpers.findPairOfType(export_clauses.first,export_clauses.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree,Tree> closing = Helpers.findPairOfType(export_clauses.first,export_clauses.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
            Pair<Tree, Tree> froms = Helpers.findPairOfType(srcSubTree,dstSubTree, LANG1.FROM_KEYWORD, LANG2.FROM_KEYWORD);
            if(froms != null) {
                mappingStore.addMapping(froms.first, froms.second);
            }
            Pair<Tree, Tree> strings = Helpers.findPairOfType(srcSubTree,dstSubTree, LANG1.STRING, LANG2.STRING);
            if(strings != null) {
                mappingStore.addMappingRecursively(strings.first, strings.second);
            }
            Pair<Tree, Tree> semicolons = Helpers.findPairOfType(srcSubTree,dstSubTree, LANG1.SEMICOLON, LANG2.SEMICOLON);
            if(semicolons != null) {
                mappingStore.addMapping(semicolons.first, semicolons.second);
            }
            for(org.apache.commons.lang3.tuple.Pair<LeafExpression, LeafExpression> pair : diff.getCommonSpecifiers()) {
                Tree srcSpecifier = TreeUtilFunctions.findByLocationInfo(srcSubTree, pair.getLeft().getLocationInfo(), LANG1);
                Tree dstSpecifier = TreeUtilFunctions.findByLocationInfo(dstSubTree, pair.getRight().getLocationInfo(), LANG2);
                if (srcSpecifier != null && dstSpecifier != null) {
                    mappingStore.addMappingRecursively(srcSpecifier,dstSpecifier);
                    Tree srcParent = srcSpecifier.getParent();
                    Tree dstParent = dstSpecifier.getParent();
                    if(srcParent.getType().name.equals(LANG1.EXPORT_SPECIFIER) && dstParent.getType().name.equals(LANG2.EXPORT_SPECIFIER)) {
                        mappingStore.addMappingRecursively(srcParent, dstParent);
                        int index1 = srcParent.getParent().getChildPosition(srcParent);
                        int index2 = dstParent.getParent().getChildPosition(dstParent);
                        if(srcParent.getParent().getChildren().size() > index1+1 && srcParent.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                                dstParent.getParent().getChildren().size() > index2+1 && dstParent.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                            Tree t1 = srcParent.getParent().getChild(index1+1);
                            Tree t2 = dstParent.getParent().getChild(index2+1);
                            mappingStore.addMapping(t1,t2);
                        }
                    }
                    else if(srcSpecifier.getType().name.equals(LANG1.EXPORT_SPECIFIER) && dstSpecifier.getType().name.equals(LANG2.EXPORT_SPECIFIER)) {
                        int index1 = srcSpecifier.getParent().getChildPosition(srcSpecifier);
                        int index2 = dstSpecifier.getParent().getChildPosition(dstSpecifier);
                        if(srcSpecifier.getParent().getChildren().size() > index1+1 && srcSpecifier.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                                dstSpecifier.getParent().getChildren().size() > index2+1 && dstSpecifier.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                            Tree t1 = srcSpecifier.getParent().getChild(index1+1);
                            Tree t2 = dstSpecifier.getParent().getChild(index2+1);
                            mappingStore.addMapping(t1,t2);
                        }
                    }
                }
            }
        }
    }

    private void processClassAnnotations(Tree srcTree, Tree dstTree, UMLAnnotationListDiff annotationListDiff, ExtendedMultiMappingStore mappingStore) {
        for (org.apache.commons.lang3.tuple.Pair<UMLAnnotation, UMLAnnotation> umlAnnotationUMLAnnotationPair : annotationListDiff.getCommonAnnotations()) {
            Tree srcClassAnnotationTree = TreeUtilFunctions.findByLocationInfo(srcTree , umlAnnotationUMLAnnotationPair.getLeft().getLocationInfo(), LANG1);
            Tree dstClassAnnotationTree = TreeUtilFunctions.findByLocationInfo(dstTree, umlAnnotationUMLAnnotationPair.getRight().getLocationInfo(), LANG2);
            if (srcClassAnnotationTree == null || dstClassAnnotationTree == null) continue;
            if (srcClassAnnotationTree.isIsoStructuralTo(dstClassAnnotationTree))
                mappingStore.addMappingRecursively(srcClassAnnotationTree, dstClassAnnotationTree);
            else if(Constants.isCrossLanguage(LANG1, LANG2)) {
                JavaToKotlinMigration.handleAnnotationMapping(mappingStore, srcClassAnnotationTree, dstClassAnnotationTree, LANG1, LANG2);
            }
            else {
                new IgnoringCommentsLeafMatcher(LANG1, LANG2).match(srcClassAnnotationTree, dstClassAnnotationTree, mappingStore);
            }
            //processLocationInfoProvidersRecursively(srcTree, dstTree, mappingStore, umlAnnotationUMLAnnotationPair.getLeft(), umlAnnotationUMLAnnotationPair.getRight());
            Helpers.matchAttributeLists(srcClassAnnotationTree, dstClassAnnotationTree, LANG1, LANG2, mappingStore);
            if(annotationListDiff.getCommonAnnotations().size() > 1 &&
                    srcClassAnnotationTree.getParent() != null && srcClassAnnotationTree.getParent().getType().name.equals(LANG1.MODIFIERS) &&
                    dstClassAnnotationTree.getParent() != null && dstClassAnnotationTree.getParent().getType().name.equals(LANG2.MODIFIERS)) {
                mappingStore.addMapping(srcClassAnnotationTree.getParent(), dstClassAnnotationTree.getParent());
            }
        }
    }

    //the intersection or union of a type alias, whose members are paired by position when both have the same number of them,
    //i.e., { namespace: string } & Partial<{ sourceName: string; ... }>, or else only the first object types are paired
    private void processTypeAliasMembers(Tree composite1, Tree composite2, ExtendedMultiMappingStore mappingStore) {
        if(composite1.isIsoStructuralTo(composite2)) {
            mappingStore.addMappingRecursively(composite1, composite2);
            return;
        }
        mappingStore.addMapping(composite1, composite2);
        if(!pairableMembers(composite1, composite2)) {
            if(processObjectTypeMembersByAttributes(composite1, composite2, mappingStore)) {
                return;
            }
            Pair<Tree, Tree> objectTypes = Helpers.findPairOfType(composite1, composite2, LANG1.OBJECT_TYPE, LANG2.OBJECT_TYPE);
            if(objectTypes != null) {
                processObjectTypePair(objectTypes.first, objectTypes.second, mappingStore);
            }
            return;
        }
        for(int i = 0; i < composite1.getChildren().size(); i++) {
            Tree member1 = withoutLeadingSeparator(composite1.getChild(i), LANG1);
            Tree member2 = withoutLeadingSeparator(composite2.getChild(i), LANG2);
            if(!member1.getType().name.equals(member2.getType().name)) {
                Pair<Tree, Tree> names = typeAndItsGenericType(member1, member2);
                if(names != null) {
                    mappingStore.addMapping(names.first, names.second);
                }
                continue;
            }
            if(member1.isIsoStructuralTo(member2)) {
                mappingStore.addMappingRecursively(member1, member2);
            }
            else if(member1.getType().name.equals(LANG1.OBJECT_TYPE)) {
                processObjectTypePair(member1, member2, mappingStore);
            }
            else if(nestedComposite(composite1, member1) && nestedComposite(composite2, member2)) {
                processTypeAliasMembers(member1, member2, mappingStore);
            }
            else if(member1.getType().name.equals(LANG1.GENERIC_TYPE)) {
                //a utility type of a type literal, i.e., Partial<{ ... }>
                Tree name1 = TreeUtilFunctions.findChildByType(member1, LANG1.TYPE_IDENTIFIER);
                Tree name2 = TreeUtilFunctions.findChildByType(member2, LANG2.TYPE_IDENTIFIER);
                Tree arguments1 = TreeUtilFunctions.findChildByType(member1, LANG1.TYPE_ARGUMENTS);
                Tree arguments2 = TreeUtilFunctions.findChildByType(member2, LANG2.TYPE_ARGUMENTS);
                if(name1 == null || name2 == null || !name1.getLabel().equals(name2.getLabel()) || arguments1 == null || arguments2 == null ||
                        arguments1.getChildren().size() != arguments2.getChildren().size()) {
                    continue;
                }
                mappingStore.addMapping(member1, member2);
                mappingStore.addMapping(name1, name2);
                mappingStore.addMapping(arguments1, arguments2);
                for(int j = 0; j < arguments1.getChildren().size(); j++) {
                    Tree argument1 = arguments1.getChild(j);
                    Tree argument2 = arguments2.getChild(j);
                    if(argument1.isIsoStructuralTo(argument2)) {
                        mappingStore.addMappingRecursively(argument1, argument2);
                    }
                    else if(argument1.getType().name.equals(LANG1.OBJECT_TYPE) && argument2.getType().name.equals(LANG2.OBJECT_TYPE)) {
                        processObjectTypePair(argument1, argument2, mappingStore);
                    }
                    //a union or intersection argument, i.e., Actor | Item of Exclude<EnfolderableDocument, Actor | Item> and Actor<null> | Item<null>
                    else if(compositeType(argument1, LANG1) && argument1.getType().name.equals(argument2.getType().name) && pairableMembers(argument1, argument2)) {
                        processTypeAliasMembers(argument1, argument2, mappingStore);
                    }
                }
            }
        }
    }

    private static boolean compositeType(Tree t, Constants lang) {
        return t.getType().name.equals(lang.UNION_TYPE) || t.getType().name.equals(lang.INTERSECTION_TYPE);
    }

    //the member after the leading separator of a union or an intersection, i.e., A of the | A in type T = | A | B, a composite with the separator and the member
    private static Tree withoutLeadingSeparator(Tree member, Constants lang) {
        if(compositeType(member, lang) && member.getChildren().size() == 2 && member.getChild(0).isLeaf() &&
                (member.getChild(0).getLabel().equals(lang.UNION) || member.getChild(0).getLabel().equals(lang.INTERSECTION))) {
            return member.getChild(1);
        }
        return member;
    }

    //the names of a type and of a generic type of it, i.e., ActorPF2e and ActorPF2e of ActorPF2e<null>, in either order
    private Pair<Tree, Tree> typeAndItsGenericType(Tree member1, Tree member2) {
        Tree name1 = member1.getType().name.equals(LANG1.TYPE_IDENTIFIER) ? member1 :
                member1.getType().name.equals(LANG1.GENERIC_TYPE) ? TreeUtilFunctions.findChildByType(member1, LANG1.TYPE_IDENTIFIER) : null;
        Tree name2 = member2.getType().name.equals(LANG2.TYPE_IDENTIFIER) ? member2 :
                member2.getType().name.equals(LANG2.GENERIC_TYPE) ? TreeUtilFunctions.findChildByType(member2, LANG2.TYPE_IDENTIFIER) : null;
        if(name1 == null || name2 == null || name1 == member1 && name2 == member2 || !name1.getLabel().equals(name2.getLabel())) {
            return null;
        }
        return new Pair<>(name1, name2);
    }

    //a type literal that became, or stopped being, a member of an intersection or union, i.e., { id: string; ... } and { id: string; ... } & Omit<...>
    private Pair<Tree, Tree> objectTypeWrappedInComposite(Tree typeAlias1, Tree typeAlias2) {
        Tree objectType1 = TreeUtilFunctions.findChildByType(typeAlias1, LANG1.OBJECT_TYPE);
        Tree objectType2 = TreeUtilFunctions.findChildByType(typeAlias2, LANG2.OBJECT_TYPE);
        if(objectType1 != null && objectType2 == null) {
            objectType2 = compositeObjectType(typeAlias2, LANG2);
        }
        else if(objectType1 == null && objectType2 != null) {
            objectType1 = compositeObjectType(typeAlias1, LANG1);
        }
        else {
            return null;
        }
        return objectType1 != null && objectType2 != null ? new Pair<>(objectType1, objectType2) : null;
    }

    //the body of an interface, or the object type of a type alias, also as a member of an intersection or a union, i.e., A & { ... }
    private static Tree interfaceBodyOrObjectType(Tree typeDeclaration, Constants lang) {
        if (typeDeclaration.getType().name.equals(lang.INTERFACE_DECLARATION))
            return TreeUtilFunctions.findChildByType(typeDeclaration, lang.INTERFACE_BODY);
        Tree objectType = TreeUtilFunctions.findChildByType(typeDeclaration, lang.OBJECT_TYPE);
        return objectType != null ? objectType : compositeObjectType(typeDeclaration, lang);
    }

    private static Tree compositeObjectType(Tree typeAlias, Constants lang) {
        Tree composite = TreeUtilFunctions.findChildByType(typeAlias, lang.INTERSECTION_TYPE);
        if(composite == null) {
            composite = TreeUtilFunctions.findChildByType(typeAlias, lang.UNION_TYPE);
        }
        return composite != null ? TreeUtilFunctions.findChildByType(composite, lang.OBJECT_TYPE) : null;
    }

    //the object type members of nested intersections or unions are paired by the attributes the model matched in them, with their braces and the preceding | or &,
    //i.e., { type: 'connected'; ... } | { type: 'disconnected' } | { type: 'update-namespace'; ... } and { type: 'connected'; ... } | { type: 'disconnected' },
    //which are the binary trees ((| A) | B) | C and (| A) | B
    private boolean processObjectTypeMembersByAttributes(Tree composite1, Tree composite2, ExtendedMultiMappingStore mappingStore) {
        //the type aliases moved to another file have no class diff, and declare no object types
        if(baseClassDiff == null) return false;
        List<Tree> objectTypes1 = new ArrayList<>();
        List<Tree> objectTypes2 = new ArrayList<>();
        collectObjectTypeMembers(composite1, composite1.getType().name, LANG1, objectTypes1);
        collectObjectTypeMembers(composite2, composite2.getType().name, LANG2, objectTypes2);
        List<org.apache.commons.lang3.tuple.Pair<UMLAttribute, UMLAttribute>> attributePairs = new ArrayList<>(baseClassDiff.getCommonAtrributes());
        for(UMLAttributeDiff attributeDiff : baseClassDiff.getAttributeDiffList()) {
            attributePairs.add(org.apache.commons.lang3.tuple.Pair.of(attributeDiff.getRemovedAttribute(), attributeDiff.getAddedAttribute()));
        }
        int[][] votes = new int[objectTypes1.size()][objectTypes2.size()];
        for(org.apache.commons.lang3.tuple.Pair<UMLAttribute, UMLAttribute> attributePair : attributePairs) {
            int index1 = indexOfEnclosing(objectTypes1, attributePair.getLeft().getLocationInfo());
            int index2 = indexOfEnclosing(objectTypes2, attributePair.getRight().getLocationInfo());
            if(index1 != -1 && index2 != -1) {
                votes[index1][index2]++;
            }
        }
        boolean paired = false;
        Set<Integer> paired2 = new HashSet<>();
        List<Tree> pairedObjectTypes1 = new ArrayList<>();
        List<Tree> pairedObjectTypes2 = new ArrayList<>();
        for(int i = 0; i < objectTypes1.size(); i++) {
            int best = -1;
            for(int j = 0; j < objectTypes2.size(); j++) {
                if(!paired2.contains(j) && votes[i][j] > 0 && (best == -1 || votes[i][j] > votes[i][best])) {
                    best = j;
                }
            }
            if(best != -1) {
                paired2.add(best);
                paired = true;
                Tree objectType1 = objectTypes1.get(i);
                Tree objectType2 = objectTypes2.get(best);
                pairedObjectTypes1.add(objectType1);
                pairedObjectTypes2.add(objectType2);
                processObjectTypePair(objectType1, objectType2, mappingStore);
                Tree parent1 = objectType1.getParent();
                Tree parent2 = objectType2.getParent();
                int position1 = parent1.getChildPosition(objectType1);
                int position2 = parent2.getChildPosition(objectType2);
                if(position1 > 0 && position2 > 0) {
                    Tree operator1 = parent1.getChild(position1 - 1);
                    Tree operator2 = parent2.getChild(position2 - 1);
                    if(operator1.getType().name.equals(operator2.getType().name) && operator1.getLabel().equals(operator2.getLabel())) {
                        mappingStore.addMapping(operator1, operator2);
                        //the union of a leading |, i.e., | { type: 'connected'; ... }
                        if(position1 == 1 && position2 == 1 && parent1.getChildren().size() == 2 && parent2.getChildren().size() == 2 && parent1 != composite1 && parent2 != composite2) {
                            mappingStore.addMapping(parent1, parent2);
                        }
                    }
                }
            }
        }
        //the nested composites holding the paired members correspond, so that the composite of a removed or added member is deleted or inserted,
        //i.e., (| A) | B of the old ((| A) | B) | C corresponds to the new (| A) | B
        if(pairedObjectTypes1.size() > 1) {
            Tree holder1 = commonComposite(pairedObjectTypes1, composite1);
            Tree holder2 = commonComposite(pairedObjectTypes2, composite2);
            if(holder1 != composite1 || holder2 != composite2) {
                mappingStore.removeMapping(composite1, composite2);
                mappingStore.addMapping(holder1, holder2);
            }
        }
        return paired;
    }

    //the innermost composite under the given one holding all the members
    private static Tree commonComposite(List<Tree> members, Tree composite) {
        Tree holder = members.get(0).getParent();
        while(holder != composite && !holder.getDescendants().containsAll(members)) {
            holder = holder.getParent();
        }
        return holder;
    }

    private static void collectObjectTypeMembers(Tree composite, String compositeType, Constants lang, List<Tree> objectTypes) {
        for(Tree child : composite.getChildren()) {
            if(child.getType().name.equals(compositeType)) {
                collectObjectTypeMembers(child, compositeType, lang, objectTypes);
            }
            else if(child.getType().name.equals(lang.OBJECT_TYPE)) {
                objectTypes.add(child);
            }
        }
    }

    private static int indexOfEnclosing(List<Tree> trees, LocationInfo locationInfo) {
        for(int i = 0; i < trees.size(); i++) {
            Tree tree = trees.get(i);
            if(tree.getPos() <= locationInfo.getStartOffset() && locationInfo.getEndOffset() <= tree.getEndPos()) {
                return i;
            }
        }
        return -1;
    }

    //the members correspond by position only when each pair is identical, or two object types, or the same generic type, since nested intersections and unions
    //are binary trees, i.e., Tone | "info" and ("success" | ... | "info") | "neutral" have the same number of members, but "info" is not "neutral"
    private boolean pairableMembers(Tree composite1, Tree composite2) {
        if(composite1.getChildren().size() != composite2.getChildren().size()) {
            return false;
        }
        for(int i = 0; i < composite1.getChildren().size(); i++) {
            Tree member1 = withoutLeadingSeparator(composite1.getChild(i), LANG1);
            Tree member2 = withoutLeadingSeparator(composite2.getChild(i), LANG2);
            boolean objectTypes = member1.getType().name.equals(LANG1.OBJECT_TYPE) && member2.getType().name.equals(LANG2.OBJECT_TYPE);
            boolean genericTypes = member1.getType().name.equals(LANG1.GENERIC_TYPE) && member2.getType().name.equals(LANG2.GENERIC_TYPE);
            //the nested intersection or union of the binary tree, whose members are pairable the same way, i.e., ({ ... } & { ... }) & { ... } of (A & B) & C
            boolean nestedComposites = nestedComposite(composite1, member1) && nestedComposite(composite2, member2) && pairableMembers(member1, member2);
            if(!member1.isIsoStructuralTo(member2) && !objectTypes && !genericTypes && !nestedComposites && typeAndItsGenericType(member1, member2) == null) {
                return false;
            }
        }
        return true;
    }

    //a member of an intersection or union that is an intersection or union of the same kind, i.e., A & B of (A & B) & C
    private static boolean nestedComposite(Tree composite, Tree member) {
        return member.getType().name.equals(composite.getType().name);
    }

    private void processObjectTypePair(Tree objectType1, Tree objectType2, ExtendedMultiMappingStore mappingStore) {
        mappingStore.addMapping(objectType1, objectType2);
        Pair<Tree,Tree> opening = Helpers.findPairOfType(objectType1, objectType2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
        if (opening != null) {
            mappingStore.addMapping(opening.first, opening.second);
        }
        Pair<Tree,Tree> closing = Helpers.findPairOfType(objectType1, objectType2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
        if (closing != null) {
            mappingStore.addMapping(closing.first, closing.second);
        }
    }

    //the children of a typedef after the declared type, without the commas and the semicolon
    private List<Tree> typedefDeclarators(Tree typeDeclaration) {
        Tree typedef = typeDeclaration.getParent();
        List<Tree> children = typedef.getChildren();
        List<Tree> declarators = new ArrayList<>();
        for (int i = children.indexOf(typeDeclaration) + 1; i < children.size(); i++) {
            Tree child = children.get(i);
            if (!child.isLeaf() || !child.getType().name.equals(LANG1.SEMICOLON) && !child.getLabel().equals(LANG1.COMMA)) {
                declarators.add(child);
            }
        }
        return declarators;
    }
}
