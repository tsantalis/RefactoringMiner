package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.Type;
import gr.uom.java.xmi.UMLImport;
import gr.uom.java.xmi.diff.UMLImportListDiff;
import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.Helpers;
import org.refactoringminer.astDiff.utils.QualifiedNameAlignment;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import org.refactoringminer.astDiff.models.DeferredFlattenings;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.matchers.TreeMatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* Created by pourya on 2024-05-22*/
public class ImportMatcher implements TreeMatcher {

    private final UMLImportListDiff importDiffList;
    private final Constants LANG1;
    private final Constants LANG2;
    private final DeferredFlattenings deferredFlattenings;

    public ImportMatcher(UMLImportListDiff importDiffList, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        this.importDiffList = importDiffList;
        this.deferredFlattenings = deferredFlattenings;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }

    public void match(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        processImports(srcTree, dstTree, importDiffList, mappingStore);
    }

    private void processImports(Tree srcTree, Tree dstTree, UMLImportListDiff importDiffList, ExtendedMultiMappingStore mappingStore) {
        if (importDiffList == null) return;
        Set<Pair<UMLImport, UMLImport>> commonImports = importDiffList.getCommonImports();
        if (!commonImports.isEmpty()) {
            int counter = 0;
            for (org.apache.commons.lang3.tuple.Pair<UMLImport, UMLImport> pair : commonImports) {
                Tree srcImportStatement = TreeUtilFunctions.findByLocationInfo(srcTree, pair.getLeft().getLocationInfo(), LANG1);
                Tree dstImportStatement = TreeUtilFunctions.findByLocationInfo(dstTree, pair.getRight().getLocationInfo(), LANG2);
                boolean isLast = counter == commonImports.size()-1;
                if(isLast && srcImportStatement != null && dstImportStatement != null && !srcImportStatement.getType().name.equals(LANG1.IMPORT_IDENTIFIER) && dstImportStatement.getType().name.equals(LANG2.IMPORT_IDENTIFIER)) {
                    dstImportStatement = dstImportStatement.getParent();
                }
                if (srcImportStatement != null && dstImportStatement != null) {
                    mapImportStatements(mappingStore, srcImportStatement, dstImportStatement);
                    if(Constants.isCrossLanguage(LANG1, LANG2)) {
                        JavaToKotlinMigration.handleImportMapping(mappingStore, srcImportStatement, dstImportStatement, LANG1, LANG2, deferredFlattenings);
                    }
                    handleParent(mappingStore, srcImportStatement, dstImportStatement);
                    //an import inside a namespace, i.e., export import DataModel = AbstractDataModel.DataModel; in declare global { module foundry { module abstract {...} } }
                    ClassDeclarationMatcher.processParentInternalModule(srcImportStatement, dstImportStatement, mappingStore, LANG1, LANG2);
                }
                counter++;
            }
        }
        //Grouped Imports
        for (Map.Entry<Set<UMLImport>, UMLImport> setUMLImportEntry : importDiffList.getGroupedImports().entrySet()) {
            Set<UMLImport> srcImportSet = setUMLImportEntry.getKey();
            UMLImport dstUMLImport = setUMLImportEntry.getValue();
            Tree dstImportStatement = TreeUtilFunctions.findByLocationInfo(dstTree, dstUMLImport.getLocationInfo(), LANG2);
            for (UMLImport srcUMLImport : srcImportSet) {
                Tree srcImportStatement = TreeUtilFunctions.findByLocationInfo(srcTree, srcUMLImport.getLocationInfo(), LANG1);
                if (srcImportStatement != null && dstImportStatement != null)
                    mapImportStatements(mappingStore, srcImportStatement, dstImportStatement);
            }
        }
        //UnGrouped Imports
        for (Map.Entry<UMLImport, Set<UMLImport>> umlImportSetEntry : importDiffList.getUnGroupedImports().entrySet()) {
            UMLImport srcUMLImport = umlImportSetEntry.getKey();
            Set<UMLImport> dstImportSet = umlImportSetEntry.getValue();
            Tree srcImportStatement = TreeUtilFunctions.findByLocationInfo(srcTree, srcUMLImport.getLocationInfo(), LANG1);
            for (UMLImport dstUMLImport : dstImportSet) {
                Tree dstImportStatement = TreeUtilFunctions.findByLocationInfo(dstTree, dstUMLImport.getLocationInfo(), LANG2);
                if (srcImportStatement != null && dstImportStatement != null)
                    mapImportStatements(mappingStore, srcImportStatement, dstImportStatement);
            }
        }
        //Changed Imports
        for(org.apache.commons.lang3.tuple.Pair<UMLImport, UMLImport> pair : importDiffList.getChangedImports()) {
            Tree srcImportStatement = TreeUtilFunctions.findByLocationInfo(srcTree, pair.getLeft().getLocationInfo(), LANG1);
            Tree dstImportStatement = TreeUtilFunctions.findByLocationInfo(dstTree, pair.getRight().getLocationInfo(), LANG2);
            if (srcImportStatement != null && dstImportStatement != null) {
                mapImportStatements(mappingStore, srcImportStatement, dstImportStatement);
                //a name moved to another import statement, i.e., MAX_COMMENT_CHARS from the grouped from app.services.pr_review import (...), already mapped with its other names
                if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                        !mappingStore.isSrcMapped(srcImportStatement.getParent()) && !mappingStore.isDstMapped(dstImportStatement.getParent()))
                    handleParent(mappingStore, srcImportStatement, dstImportStatement);
                //the other names of the import statement, whose parent is mapped with the first name, i.e., the comma after dropDatabase in
                //import { createDatabase, dropDatabase, ... } from '../../modules/databases' -> from '../modules/databases'
                else if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                        mappingStore.getDsts(srcImportStatement.getParent()) != null && mappingStore.getDsts(srcImportStatement.getParent()).contains(dstImportStatement.getParent()))
                    mapFollowingComma(mappingStore, srcImportStatement, dstImportStatement);
            }
        }
    }

    //the comma following the name in its import statement
    private void mapFollowingComma(ExtendedMultiMappingStore mappingStore, Tree srcImportStatement, Tree dstImportStatement) {
        Tree parent1 = srcImportStatement.getParent();
        Tree parent2 = dstImportStatement.getParent();
        int index1 = parent1.getChildPosition(srcImportStatement);
        int index2 = parent2.getChildPosition(dstImportStatement);
        if(parent1.getChildren().size() > index1+1 && parent1.getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                parent2.getChildren().size() > index2+1 && parent2.getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
            mappingStore.addMapping(parent1.getChild(index1+1), parent2.getChild(index2+1));
        }
    }

    private void mapImportStatements(ExtendedMultiMappingStore mappingStore, Tree srcImportStatement, Tree dstImportStatement) {
        mappingStore.addMappingRecursively(srcImportStatement, dstImportStatement);
        mapNamesOfQualifiedNamesWithRemovedOrAddedNames(mappingStore, srcImportStatement);
        mapImportSpecifiersWithMovedTypeKeyword(mappingStore, srcImportStatement, dstImportStatement);
    }

    //the specifiers of a TypeScript import whose type-only marker moved between the statement and the specifier, as the recursive mapping maps only the children of equally many,
    //i.e., import type { Active } from "../lib/planningSession"; -> import { shortId, type Active } from "../lib/planningSession";
    private void mapImportSpecifiersWithMovedTypeKeyword(ExtendedMultiMappingStore mappingStore, Tree srcSpecifier, Tree dstSpecifier) {
        if (!srcSpecifier.getType().name.equals(LANG1.IMPORT_SPECIFIER) || !dstSpecifier.getType().name.equals(LANG2.IMPORT_SPECIFIER) ||
                srcSpecifier.getChildren().size() == dstSpecifier.getChildren().size())
            return;
        Tree srcType = TreeUtilFunctions.findChildByType(srcSpecifier, LANG1.TYPE_KEYWORD);
        Tree dstType = TreeUtilFunctions.findChildByType(dstSpecifier, LANG2.TYPE_KEYWORD);
        List<Tree> srcRest = new ArrayList<>(srcSpecifier.getChildren());
        List<Tree> dstRest = new ArrayList<>(dstSpecifier.getChildren());
        srcRest.remove(srcType);
        dstRest.remove(dstType);
        if (srcRest.size() != dstRest.size())
            return;
        for (int i = 0; i < srcRest.size(); i++) {
            if (srcRest.get(i).getType().name.equals(dstRest.get(i).getType().name) && srcRest.get(i).getLabel().equals(dstRest.get(i).getLabel()))
                mappingStore.addMappingRecursively(srcRest.get(i), dstRest.get(i));
        }
        //the type-only marker of the whole statement became the marker of the specifier, or the other way around
        if (srcType == null)
            srcType = statementTypeKeyword(srcSpecifier, LANG1);
        if (dstType == null)
            dstType = statementTypeKeyword(dstSpecifier, LANG2);
        if (srcType != null && dstType != null && !mappingStore.isSrcMapped(srcType) && !mappingStore.isDstMapped(dstType))
            mappingStore.addMapping(srcType, dstType);
    }

    //the type keyword of the import statement of a specifier, i.e., type in import type { Active } from "..."
    private static Tree statementTypeKeyword(Tree specifier, Constants LANG) {
        Tree statement = specifier.getParent();
        while (statement != null && !statement.getType().name.equals(LANG.IMPORT_DECLARATION))
            statement = statement.getParent();
        return statement == null ? null : TreeUtilFunctions.findChildByType(statement, LANG.TYPE_KEYWORD);
    }

    //the names of a qualified name with a name removed or added are mapped in label order, as the recursive mapping maps only the children of equally many,
    //i.e., shark.internal.Reference.LazyDetails -> shark.Reference.LazyDetails, where internal is deleted, or leakcanary.ReferencePathNode -> leakcanary.internal.ReferencePathNode
    private static void mapNamesOfQualifiedNamesWithRemovedOrAddedNames(ExtendedMultiMappingStore mappingStore, Tree srcImportStatement) {
        for (Tree src : srcImportStatement.preOrder()) {
            if (!consistsOfNames(src))
                continue;
            Set<Tree> dsts = mappingStore.getDsts(src);
            if (dsts == null)
                continue;
            for (Tree dst : dsts) {
                if (dst.getType().equals(src.getType()) && dst.getChildren().size() != src.getChildren().size() && consistsOfNames(dst))
                    QualifiedNameAlignment.mapNamesInLabelOrder(mappingStore, src.getChildren(), dst.getChildren());
            }
        }
    }

    //a qualified name whose children are names of the same type, i.e., the Kotlin identifier of an import with its simple identifiers
    private static boolean consistsOfNames(Tree tree) {
        if (tree.getChildren().size() < 2)
            return false;
        Type type = tree.getChild(0).getType();
        for (Tree child : tree.getChildren()) {
            if (!child.isLeaf() || !child.getType().equals(type))
                return false;
        }
        return true;
    }

    //the lists having a name of a Rust use are matched from the outermost one, as a list can be added around the name, i.e., use std::{ io, path::Path }; -> use std::{ io, path::{ Path, PathBuf } };
    private void handleUseTree(ExtendedMultiMappingStore mappingStore, Tree srcName, Tree dstName) {
        List<Tree> srcLists = useLists(srcName, LANG1);
        List<Tree> dstLists = useLists(dstName, LANG2);
        for (int i = 0; i < Math.min(srcLists.size(), dstLists.size()) && srcLists.get(i).getType().equals(dstLists.get(i).getType()); i++) {
            Tree srcList = srcLists.get(i);
            Tree dstList = dstLists.get(i);
            mappingStore.addMapping(srcList, dstList);
            if (srcList.getType().name.equals(LANG1.SCOPED_USE_LIST))
                mappingStore.addMappingRecursively(srcList.getChild(0), dstList.getChild(0));
        }
        Tree src = TreeUtilFunctions.getParentUntilType(srcName, LANG1.IMPORT_DECLARATION);
        Tree dst = TreeUtilFunctions.getParentUntilType(dstName, LANG2.IMPORT_DECLARATION);
        if (src != null && dst != null) {
            mappingStore.addMapping(src, dst);
            Helpers.matchKeywords(src, dst, mappingStore);
            Helpers.matchChildrenOfTypes(src, dst, LANG1, LANG2, mappingStore, LANG1.MODIFIER);
        }
    }

    //the lists having a name of a Rust use, from the outermost one, i.e., std::{ io, path::{ Path, PathBuf } } and path::{ Path, PathBuf } for PathBuf
    private static List<Tree> useLists(Tree name, Constants LANG) {
        List<Tree> lists = new ArrayList<>();
        for (Tree parent = name.getParent(); parent != null && (parent.getType().name.equals(LANG.USE_LIST) || parent.getType().name.equals(LANG.SCOPED_USE_LIST)); parent = parent.getParent())
            lists.add(0, parent);
        return lists;
    }

    private void handleParent(ExtendedMultiMappingStore mappingStore, Tree srcImportStatement, Tree dstImportStatement) {
        if (LANG1.isRust() && LANG2.isRust()) {
            handleUseTree(mappingStore, srcImportStatement, dstImportStatement);
            return;
        }
        //python handling
        if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                srcImportStatement.getParent().getType().name.equals(LANG1.IMPORT_FROM_STATEMENT) &&
                dstImportStatement.getParent().getType().name.equals(LANG2.IMPORT_FROM_STATEMENT)) {
            mappingStore.addMapping(srcImportStatement.getParent(), dstImportStatement.getParent());
            com.github.gumtreediff.utils.Pair<Tree, Tree> froms = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.FROM_KEYWORD, LANG2.FROM_KEYWORD);
            if (froms != null) {
                mappingStore.addMapping(froms.first,froms.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> imports = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.IMPORT_KEYWORD, LANG2.IMPORT_KEYWORD);
            if (imports != null) {
                mappingStore.addMapping(imports.first,imports.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> relatives = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.RELATIVE_IMPORT, LANG2.RELATIVE_IMPORT);
            if (relatives != null) {
                mappingStore.addMappingRecursively(relatives.first,relatives.second);
            }
            else {
                relatives = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.RELATIVE_IMPORT_DOTTED_NAME, LANG2.RELATIVE_IMPORT_DOTTED_NAME);
                if (relatives != null) {
                    mappingStore.addMappingRecursively(relatives.first,relatives.second);
                }
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> lineContinuations = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.LINE_CONTINUATION, LANG2.LINE_CONTINUATION);
            if (lineContinuations != null) {
                mappingStore.addMappingRecursively(lineContinuations.first,lineContinuations.second);
            }
        }
        else if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                srcImportStatement.getParent().getType().name.equals(LANG1.IMPORT_DECLARATION) &&
                dstImportStatement.getParent().getType().name.equals(LANG2.IMPORT_DECLARATION)) {
            mappingStore.addMapping(srcImportStatement.getParent(), dstImportStatement.getParent());
            com.github.gumtreediff.utils.Pair<Tree, Tree> imports = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.IMPORT_KEYWORD, LANG2.IMPORT_KEYWORD);
            if (imports != null) {
                mappingStore.addMapping(imports.first,imports.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> types = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.TYPE_KEYWORD, LANG2.TYPE_KEYWORD);
            if (types != null) {
                mappingStore.addMapping(types.first,types.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> froms = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.FROM_KEYWORD, LANG2.FROM_KEYWORD);
            if (froms != null) {
                mappingStore.addMapping(froms.first,froms.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> strings = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.STRING, LANG2.STRING);
            if (strings != null) {
                mappingStore.addMappingRecursively(strings.first,strings.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> semicolons = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.SEMICOLON, LANG2.SEMICOLON);
            if (semicolons != null) {
                mappingStore.addMapping(semicolons.first,semicolons.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> import_attributes = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.IMPORT_ATTRIBUTE, LANG2.IMPORT_ATTRIBUTE);
            if (import_attributes != null) {
                mappingStore.addMappingRecursively(import_attributes.first,import_attributes.second);
            }
        }
        else if(srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                srcImportStatement.getParent().getType().name.equals(LANG1.FUTURE_IMPORT_STATEMENT) &&
                dstImportStatement.getParent().getType().name.equals(LANG2.FUTURE_IMPORT_STATEMENT)) {
            mappingStore.addMapping(srcImportStatement.getParent(), dstImportStatement.getParent());
            com.github.gumtreediff.utils.Pair<Tree, Tree> froms = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.FROM_KEYWORD, LANG2.FROM_KEYWORD);
            if (froms != null) {
                mappingStore.addMapping(froms.first,froms.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> imports = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.IMPORT_KEYWORD, LANG2.IMPORT_KEYWORD);
            if (imports != null) {
                mappingStore.addMapping(imports.first,imports.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> relatives = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.FUTURE, LANG2.FUTURE);
            if (relatives != null) {
                mappingStore.addMappingRecursively(relatives.first,relatives.second);
            }
        }
        else if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                srcImportStatement.getParent().getType().name.equals(LANG1.IMPORT_LIST) &&
                dstImportStatement.getParent().getType().name.equals(LANG2.IMPORT_LIST)) {
            mappingStore.addMapping(srcImportStatement.getParent(), dstImportStatement.getParent());
        }
        else if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                srcImportStatement.getParent().getType().name.equals(LANG1.IMPORT_SPECIFIER) &&
                dstImportStatement.getParent().getType().name.equals(LANG2.IMPORT_SPECIFIER)) {
            mappingStore.addMapping(srcImportStatement.getParent(), dstImportStatement.getParent());
            com.github.gumtreediff.utils.Pair<Tree, Tree> types = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.TYPE_KEYWORD, LANG2.TYPE_KEYWORD);
            if (types != null) {
                mappingStore.addMapping(types.first,types.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> as = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.AS_KEYWORD, LANG2.AS_KEYWORD);
            if (as != null) {
                mappingStore.addMapping(as.first,as.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> identifiers = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
            if (identifiers != null) {
                mappingStore.addMapping(identifiers.first,identifiers.second);
            }
            handleParent(mappingStore, srcImportStatement.getParent(),dstImportStatement.getParent());
        }
        else if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                srcImportStatement.getParent().getType().name.equals(LANG1.NAMESPACE_IMPORT) &&
                dstImportStatement.getParent().getType().name.equals(LANG2.NAMESPACE_IMPORT)) {
            mappingStore.addMapping(srcImportStatement.getParent(), dstImportStatement.getParent());
            com.github.gumtreediff.utils.Pair<Tree, Tree> as = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.AS_KEYWORD, LANG2.AS_KEYWORD);
            if (as != null) {
                mappingStore.addMapping(as.first,as.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> star = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.IMPORT_STAR, LANG2.IMPORT_STAR);
            if (star != null) {
                mappingStore.addMapping(star.first,star.second);
            }
            handleGrandParent(mappingStore, srcImportStatement, dstImportStatement);
        }
        else if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                srcImportStatement.getParent().getType().name.equals(LANG1.NAMED_IMPORTS) &&
                dstImportStatement.getParent().getType().name.equals(LANG2.NAMED_IMPORTS)) {
            //handle comma
            int index1 = srcImportStatement.getParent().getChildPosition(srcImportStatement);
            int index2 = dstImportStatement.getParent().getChildPosition(dstImportStatement);
            if(srcImportStatement.getParent().getChildren().size() > index1+1 && srcImportStatement.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                    dstImportStatement.getParent().getChildren().size() > index2+1 && dstImportStatement.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                Tree t1 = srcImportStatement.getParent().getChild(index1+1);
                Tree t2 = dstImportStatement.getParent().getChild(index2+1);
                mappingStore.addMapping(t1,t2);
            }
            mappingStore.addMapping(srcImportStatement.getParent(), dstImportStatement.getParent());
            com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            matched = Helpers.findPairOfType(srcImportStatement.getParent(),dstImportStatement.getParent(), LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            handleGrandParent(mappingStore, srcImportStatement, dstImportStatement);
        }
        else if (srcImportStatement.getParent() != null && dstImportStatement.getParent() != null &&
                srcImportStatement.getParent().getType().name.equals(LANG1.IMPORT_CLAUSE) &&
                dstImportStatement.getParent().getType().name.equals(LANG2.IMPORT_CLAUSE)) {
            //handle comma
            int index1 = srcImportStatement.getParent().getChildPosition(srcImportStatement);
            int index2 = dstImportStatement.getParent().getChildPosition(dstImportStatement);
            if(srcImportStatement.getParent().getChildren().size() > index1+1 && srcImportStatement.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                    dstImportStatement.getParent().getChildren().size() > index2+1 && dstImportStatement.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                Tree t1 = srcImportStatement.getParent().getChild(index1+1);
                Tree t2 = dstImportStatement.getParent().getChild(index2+1);
                mappingStore.addMapping(t1,t2);
            }
        }
    }

    public void handleGrandParent(ExtendedMultiMappingStore mappingStore, Tree srcImportStatement, Tree dstImportStatement) {
        com.github.gumtreediff.utils.Pair<Tree, Tree> matched;
        Tree grandParent1 = srcImportStatement.getParent().getParent();
        Tree grandParent2 = dstImportStatement.getParent().getParent();
        if(grandParent1 != null && grandParent2 != null &&
                grandParent1.getType().name.equals(LANG1.IMPORT_CLAUSE) &&
                grandParent2.getType().name.equals(LANG2.IMPORT_CLAUSE)) {
            mappingStore.addMapping(grandParent1, grandParent2);
            if(grandParent1.getParent().getType().name.equals(LANG1.IMPORT_DECLARATION) && grandParent2.getParent().getType().name.equals(LANG2.IMPORT_DECLARATION)) {
                mappingStore.addMapping(grandParent1.getParent(), grandParent2.getParent());
                matched = Helpers.findPairOfType(grandParent1.getParent(),grandParent2.getParent(), LANG1.IMPORT_KEYWORD, LANG2.IMPORT_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(grandParent1.getParent(),grandParent2.getParent(), LANG1.TYPE_KEYWORD, LANG2.TYPE_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(grandParent1.getParent(),grandParent2.getParent(), LANG1.FROM_KEYWORD, LANG2.FROM_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(grandParent1.getParent(),grandParent2.getParent(), LANG1.STRING, LANG2.STRING);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(grandParent1.getParent(),grandParent2.getParent(), LANG1.SEMICOLON, LANG2.SEMICOLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
            }
        }
    }
}
