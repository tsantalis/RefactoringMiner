package org.refactoringminer.astDiff.utils;

import java.util.regex.Pattern;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TreeContext;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.UMLAnnotation;
import gr.uom.java.xmi.diff.UMLAbstractClassDiff;
import gr.uom.java.xmi.diff.UMLAnnotationDiff;
import gr.uom.java.xmi.diff.UMLAnnotationListDiff;
import gr.uom.java.xmi.diff.UMLModelDiff;
import gr.uom.java.xmi.diff.UMLModuleDiff;
import gr.uom.java.xmi.diff.UMLPackageInfoDiff;

import org.refactoringminer.astDiff.matchers.statement.LeafMatcher;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/* Created by pourya on 2024-05-22*/
public class Helpers {
    //the type parameters paired by the model, whose children are matched by type when one of them has more,
    //i.e., TActor extends CreaturePF2e = CreaturePF2e -> TActor extends CreaturePF2e, without the default type (pf2e 4a785a63)
    public static void matchTypeParameters(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
        if (src.getChildren().size() == dst.getChildren().size() || !src.getType().equals(dst.getType())) {
            mappingStore.addMappingRecursively(src, dst);
            return;
        }
        mappingStore.addMapping(src, dst);
        List<Tree> dstChildren = new ArrayList<>(dst.getChildren());
        for (Tree child1 : src.getChildren()) {
            for (Tree child2 : dstChildren) {
                if (child1.getType().equals(child2.getType())) {
                    mappingStore.addMappingRecursively(child1, child2);
                    dstChildren.remove(child2);
                    break;
                }
            }
        }
    }

    //the type parameters paired by the model with a changed name or bounds, whose children of the same type are matched,
    //recursively when they have the same structure, i.e., T and TDocument of T extends A | B -> TDocument extends A | B
    public static void matchChangedTypeParameters(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
        if (!src.getType().equals(dst.getType()))
            return;
        if (src.isIsoStructuralTo(dst)) {
            mappingStore.addMappingRecursively(src, dst);
            return;
        }
        mappingStore.addMapping(src, dst);
        List<Tree> dstChildren = new ArrayList<>(dst.getChildren());
        for (Tree child1 : src.getChildren()) {
            for (Tree child2 : dstChildren) {
                if (child1.getType().equals(child2.getType())) {
                    if (child1.isIsoStructuralTo(child2))
                        mappingStore.addMappingRecursively(child1, child2);
                    else
                        mappingStore.addMapping(child1, child2);
                    dstChildren.remove(child2);
                    break;
                }
            }
        }
    }

    //the qualifiers of a C++ type are siblings of the type in the AST and part of the type in the model, i.e., const in static const int x and const struct S * s
    public static void matchTypeQualifiers(Tree srcType, Tree dstType, String srcTypeText, String dstTypeText, Constants LANG1, Constants LANG2, ExtendedMultiMappingStore mappingStore) {
        if (srcType.getParent() == null || dstType.getParent() == null)
            return;
        List<Tree> qualifiers2 = TreeUtilFunctions.findChildrenByType(dstType.getParent(), LANG2.TYPE_QUALIFIER);
        for (Tree qualifier1 : TreeUtilFunctions.findChildrenByType(srcType.getParent(), LANG1.TYPE_QUALIFIER)) {
            if (qualifier1.getChildren().size() != 1 || !srcTypeText.contains(qualifier1.getChild(0).getLabel()))
                continue;
            for (Tree qualifier2 : qualifiers2) {
                if (!mappingStore.isDstMapped(qualifier2) && qualifier1.isIsoStructuralTo(qualifier2) && dstTypeText.contains(qualifier2.getChild(0).getLabel())) {
                    mappingStore.addMappingRecursively(qualifier1, qualifier2);
                    break;
                }
            }
        }
        //the only qualifier replaced in the type, which the type of the model has, written as a qualifier or as a macro expanding to nothing,
        //i.e., SQLITE_WIN32_VOLATILE -> volatile in LONG SQLITE_WIN32_VOLATILE sqlite3_os_type = 0; -> LONG volatile sqlite3_os_type = 0; (sqlite c549e28c os_win.c)
        Tree replaced1 = onlyReplacedQualifier(srcType, srcTypeText, dstTypeText, LANG1, mappingStore, true);
        Tree replaced2 = onlyReplacedQualifier(dstType, dstTypeText, srcTypeText, LANG2, mappingStore, false);
        if (replaced1 != null && replaced2 != null)
            mappingStore.addMapping(replaced1, replaced2);
    }

    //the only unmapped qualifier sibling of the type, or macro expanding to nothing after the type, whose word is in its type text, but not in the other type text
    private static Tree onlyReplacedQualifier(Tree type, String typeText, String otherTypeText, Constants LANG, ExtendedMultiMappingStore mappingStore, boolean src) {
        Tree replaced = null;
        boolean afterType = false;
        for (Tree sibling : type.getParent().getChildren()) {
            if (sibling == type) {
                afterType = true;
                continue;
            }
            String word = null;
            if (sibling.getType().name.equals(LANG.TYPE_QUALIFIER) && sibling.getChildren().size() == 1)
                word = sibling.getChild(0).getLabel();
            else if (afterType && sibling.isLeaf() && sibling.getType().name.equals(LANG.SIMPLE_NAME))
                word = sibling.getLabel();
            if (word == null || word.isEmpty() || (src ? mappingStore.isSrcMapped(sibling) : mappingStore.isDstMapped(sibling)) ||
                    !containsWord(typeText, word) || containsWord(otherTypeText, word))
                continue;
            if (replaced != null)
                return null;
            replaced = sibling;
        }
        return replaced;
    }

    private static boolean containsWord(String text, String word) {
        return text != null && Pattern.compile("\\b" + Pattern.quote(word) + "\\b").matcher(text).find();
    }
    //the keywords and operators of two Rust nodes, whose type is their text, i.e., pub struct and where, for and in, or => of a match arm
    public static void matchKeywords(Tree src, Tree dst, ExtendedMultiMappingStore mappingStore) {
        List<Tree> keywords2 = new ArrayList<>(dst.getChildren());
        keywords2.removeIf(child -> !isKeyword(child));
        for (Tree keyword1 : src.getChildren()) {
            if (!isKeyword(keyword1))
                continue;
            for (Tree keyword2 : keywords2) {
                if (keyword1.getType().equals(keyword2.getType())) {
                    mappingStore.addMapping(keyword1, keyword2);
                    keywords2.remove(keyword2);
                    break;
                }
            }
        }
    }

    private static boolean isKeyword(Tree node) {
        return node.isLeaf() && node.getType().name.equals(node.getLabel());
    }

    //the attributes of two Rust fields, enum variants or parameters, which are before them in the tree, i.e., #[serde(default)] name: String
    public static void matchRustAttributes(Tree srcTree, Tree dstTree, List<UMLAnnotation> annotations1, List<UMLAnnotation> annotations2, Constants LANG1, Constants LANG2, ExtendedMultiMappingStore mappingStore) {
        if (!LANG1.isRust() || !LANG2.isRust())
            return;
        UMLAnnotationListDiff listDiff = new UMLAnnotationListDiff(annotations1, annotations2);
        List<org.apache.commons.lang3.tuple.Pair<UMLAnnotation, UMLAnnotation>> pairs = new ArrayList<>(listDiff.getCommonAnnotations());
        for (UMLAnnotationDiff diff : listDiff.getAnnotationDiffs())
            pairs.add(org.apache.commons.lang3.tuple.Pair.of(diff.getRemovedAnnotation(), diff.getAddedAnnotation()));
        for (org.apache.commons.lang3.tuple.Pair<UMLAnnotation, UMLAnnotation> pair : pairs) {
            Tree attribute1 = TreeUtilFunctions.findByLocationInfo(srcTree, pair.getLeft().getLocationInfo(), LANG1);
            Tree attribute2 = TreeUtilFunctions.findByLocationInfo(dstTree, pair.getRight().getLocationInfo(), LANG2);
            if (attribute1 != null && attribute2 != null) {
                new LeafMatcher(LANG1, LANG2).match(attribute1, attribute2, mappingStore);
                mappingStore.addMapping(attribute1, attribute2);
                matchAttributeLists(attribute1, attribute2, LANG1, LANG2, mappingStore);
            }
        }
    }

    //the first children of the given types, with their contents, i.e., where T: Debug -> where T: Debug + Clone
    public static void matchChildrenOfTypes(Tree src, Tree dst, Constants LANG1, Constants LANG2, ExtendedMultiMappingStore mappingStore, String... types) {
        for (String type : types) {
            Pair<Tree, Tree> children = findPairOfType(src, dst, type, type);
            if (children != null) {
                mappingStore.addMapping(children.first, children.second);
                new LeafMatcher(LANG1, LANG2).match(children.first, children.second, mappingStore);
            }
        }
    }

    //the C# attribute list holding a mapped attribute, with its brackets, i.e., [ and ] of [Obsolete("old")], when both attributes are in attribute lists
    public static void matchAttributeLists(Tree srcAttribute, Tree dstAttribute, Constants LANG1, Constants LANG2, ExtendedMultiMappingStore mappingStore) {
        //the Rust attribute inside its #[ ], and its arguments, i.e., cfg(unix) of #[cfg(unix)] -> cfg(not(windows)) of #[cfg(not(windows))]
        if (LANG1.isRust() && LANG2.isRust()) {
            Pair<Tree, Tree> attributes = findPairOfType(srcAttribute, dstAttribute, LANG1.RUST_ATTRIBUTE, LANG2.RUST_ATTRIBUTE);
            if (attributes != null) {
                mappingStore.addMapping(attributes.first, attributes.second);
                Pair<Tree, Tree> arguments = findPairOfType(attributes.first, attributes.second, LANG1.TOKEN_TREE, LANG2.TOKEN_TREE);
                if (arguments != null)
                    mappingStore.addMapping(arguments.first, arguments.second);
            }
            return;
        }
        Tree srcList = srcAttribute.getParent();
        Tree dstList = dstAttribute.getParent();
        if (srcList == null || dstList == null || !srcList.getType().name.equals(LANG1.ATTRIBUTE_LIST) || !dstList.getType().name.equals(LANG2.ATTRIBUTE_LIST) ||
                mappingStore.isSrcMapped(srcList) || mappingStore.isDstMapped(dstList))
            return;
        mappingStore.addMapping(srcList, dstList);
        Tree srcOpen = srcList.getChild(0);
        Tree dstOpen = dstList.getChild(0);
        if (srcOpen.isLeaf() && dstOpen.isLeaf() && srcOpen.getType().name.equals(dstOpen.getType().name))
            mappingStore.addMapping(srcOpen, dstOpen);
        Tree srcClose = srcList.getChild(srcList.getChildren().size() - 1);
        Tree dstClose = dstList.getChild(dstList.getChildren().size() - 1);
        if (srcClose.isLeaf() && dstClose.isLeaf() && srcClose.getType().name.equals(dstClose.getType().name))
            mappingStore.addMapping(srcClose, dstClose);
    }

    public static String findNameByTree(Map<String, TreeContext> contextMap, Tree t) {
        if (contextMap == null) return null;
        for (Map.Entry<String, TreeContext> stringTreeContextEntry : contextMap.entrySet()) {
            if (stringTreeContextEntry.getValue().getRoot().equals(TreeUtilFunctions.getFinalRoot(t)))
            {
                return stringTreeContextEntry.getKey();
            }
        }
        return null;
    }
    public static Pair<TreeContext, TreeContext> findTreeContexts(UMLModelDiff modelDiff, String srcPath, String dstPath) {
        return new Pair<>(modelDiff.getParentModel().getTreeContextMap().get(srcPath),
                modelDiff.getChildModel().getTreeContextMap().get(dstPath));
    }
    public static Pair<TreeContext, TreeContext> findTreeContexts(UMLModelDiff modelDiff, UMLAbstractClassDiff classDiff) {
        return findTreeContexts(
                modelDiff,
                classDiff.getOriginalClass().getSourceFile(),
                classDiff.getNextClass().getSourceFile()
        );
    }
    public static Pair<TreeContext, TreeContext> findTreeContexts(UMLModelDiff modelDiff, UMLPackageInfoDiff packageInfoDiff) {
        return findTreeContexts(
                modelDiff,
                packageInfoDiff.getOriginalPackageInfo().getLocationInfo().getFilePath(),
                packageInfoDiff.getNextPackageInfo().getLocationInfo().getFilePath()
        );
    }
    public static Pair<TreeContext, TreeContext> findTreeContexts(UMLModelDiff modelDiff, UMLModuleDiff moduleDiff) {
        return findTreeContexts(
                modelDiff,
                moduleDiff.getOriginalModule().getLocationInfo().getFilePath(),
                moduleDiff.getNextModule().getLocationInfo().getFilePath()
        );
    }

    public static Pair<Tree, Tree> findPairOfType(Tree srcOperationNode, Tree dstOperationNode, String searchingType1, String searchingType2) {
        if (srcOperationNode == null || dstOperationNode == null) return null;
        Tree srcModifier = TreeUtilFunctions.findChildByType(srcOperationNode,searchingType1);
        Tree dstModifier = TreeUtilFunctions.findChildByType(dstOperationNode,searchingType2);
        if (srcModifier != null && dstModifier != null)
            return new Pair<>(srcModifier, dstModifier);
        return null;
    }

    public static List<Pair<Tree, Tree>> findPairsOfType(Tree srcOperationNode, Tree dstOperationNode, String searchingType1, String searchingType2) {
        if (srcOperationNode == null || dstOperationNode == null) return Collections.emptyList();
        List<Pair<Tree, Tree>> list = new ArrayList<Pair<Tree,Tree>>();
        List<Tree> srcModifiers = TreeUtilFunctions.findChildrenByType(srcOperationNode,searchingType1);
        List<Tree> dstModifiers = TreeUtilFunctions.findChildrenByType(dstOperationNode,searchingType2);
        if (srcModifiers != null && dstModifiers != null && srcModifiers.size() == dstModifiers.size()) {
            for(int i=0; i<srcModifiers.size(); i++)
                list.add(new Pair<>(srcModifiers.get(i), dstModifiers.get(i)));
        }
        return list;
    }

    public static Collection<ASTDiff> findAppends(Collection<ASTDiff> diffs, String originalSourceFile, String nextSourceFile, boolean both) {
        Collection<ASTDiff> appends = new LinkedHashSet<>();
        for (ASTDiff existing : diffs) {
            if (both) {
                if (existing.getSrcPath().equals(originalSourceFile) && existing.getDstPath().equals(nextSourceFile)) {
                    appends.add(existing);
                    break;
                }
            }
            else {
                if (existing.getSrcPath().equals(originalSourceFile))
                    appends.add(existing);
                else if (existing.getDstPath().equals(nextSourceFile))
                    appends.add(existing);
            }
        }
        return appends;
    }
}
