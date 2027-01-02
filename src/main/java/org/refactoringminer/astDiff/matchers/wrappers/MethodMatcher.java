package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.*;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.diff.UMLOperationDiff;
import gr.uom.java.xmi.diff.UMLParameterDiff;
import gr.uom.java.xmi.diff.UMLTypeParameterDiff;
import gr.uom.java.xmi.diff.UMLTypeParameterListDiff;
import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.astDiff.matchers.statement.IgnoringCommentsLeafMatcher;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.matchers.statement.LeafMatcher;
import org.refactoringminer.astDiff.matchers.statement.ObjectTypeMatcher;
import org.refactoringminer.astDiff.utils.Helpers;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import org.refactoringminer.util.PathFileUtils;

import java.util.*;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.LambdaExpressionObject;

/* Created by pourya on 2024-05-22*/
public class MethodMatcher extends BodyMapperMatcher{

    private boolean refactoringProcessor = false;

    public MethodMatcher(UMLOperationBodyMapper bodyMapper, boolean isPartOfExtractMethod, boolean refactoringProcessor, Constants LANG1, Constants LANG2) {
        super(bodyMapper, isPartOfExtractMethod, LANG1, LANG2);
        this.refactoringProcessor = refactoringProcessor;
    }

    public MethodMatcher(UMLOperationBodyMapper bodyMapper, boolean isPartOfExtractMethod, Constants LANG1, Constants LANG2) {
        super(bodyMapper, isPartOfExtractMethod, LANG1, LANG2);
    }

    public MethodMatcher(OptimizationData optimizationData, UMLOperationBodyMapper bodyMapper, Constants LANG1, Constants LANG2) {
        super(optimizationData, bodyMapper, false, LANG1, LANG2);
    }

    @Override
    public void matchAndUpdateOptimizationStore(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        processMethod(srcTree, dstTree, bodyMapper, mappingStore);

    }

    //the C# indexer of two mapped accessors, whose header the accessors share, i.e., public, this, [ ], { } of public string this[string name] { get => Get(name); },
    //as the model has an indexer as its accessors get_Item and set_Item; the first mapped accessors map it
    //and the ; of two accessors, i.e., get => Get(name); and get;; the result says whether only one of the operations is an indexer, whose operations are not mapped
    private boolean matchIndexers(Tree srcOperationNode, Tree dstOperationNode, ExtendedMultiMappingStore mappingStore) {
        Tree srcIndexer = indexerOf(srcOperationNode, LANG1);
        Tree dstIndexer = indexerOf(dstOperationNode, LANG2);
        if (srcIndexer == null || dstIndexer == null)
            return false;
        boolean mixed = (srcIndexer == srcOperationNode) != (dstIndexer == dstOperationNode);
        //the ; ending two accessors, or two expression bodies, i.e., ; of get => Get(name); and of this[int i] => a[i];
        if (!mixed) {
            Tree srcLast = srcOperationNode.getChild(srcOperationNode.getChildren().size() - 1);
            Tree dstLast = dstOperationNode.getChild(dstOperationNode.getChildren().size() - 1);
            if (srcLast.isLeaf() && dstLast.isLeaf() && srcLast.getType().name.equals(LANG1.SEMICOLON) && dstLast.getType().name.equals(LANG2.SEMICOLON))
                mappingStore.addMapping(srcLast, dstLast);
        }
        if (srcIndexer != srcOperationNode && dstIndexer != dstOperationNode) {
            if (mappingStore.isSrcMapped(srcIndexer) || mappingStore.isDstMapped(dstIndexer))
                return false;
        }
        mappingStore.addMapping(srcIndexer, dstIndexer);
        for (Tree srcModifier : srcIndexer.getChildren()) {
            if (!srcModifier.getType().name.equals(LANG1.MODIFIER))
                continue;
            for (Tree dstModifier : dstIndexer.getChildren()) {
                if (dstModifier.getType().name.equals(LANG2.MODIFIER) && !mappingStore.isDstMapped(dstModifier) && srcModifier.isIsomorphicTo(dstModifier)) {
                    mappingStore.addMappingRecursively(srcModifier, dstModifier);
                    break;
                }
            }
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcIndexer, dstIndexer, LANG1.THIS_KEYWORD, LANG2.THIS_KEYWORD);
        if (matched != null)
            mappingStore.addMapping(matched.first, matched.second);
        matchDelimited(Helpers.findPairOfType(srcIndexer, dstIndexer, LANG1.BRACKETED_PARAMETER_LIST, LANG2.BRACKETED_PARAMETER_LIST), mappingStore);
        matchDelimited(Helpers.findPairOfType(srcIndexer, dstIndexer, LANG1.ACCESSOR_LIST, LANG2.ACCESSOR_LIST), mappingStore);
        matchExplicitInterfaces(srcIndexer, dstIndexer, mappingStore);
        //the name of a property of an extension block, before its accessors or expression body, i.e., Size of public int Size { get {...} }
        Tree srcName = nameOfProperty(srcIndexer, LANG1);
        Tree dstName = nameOfProperty(dstIndexer, LANG2);
        if (srcName != null && dstName != null && !mappingStore.isSrcMapped(srcName) && !mappingStore.isDstMapped(dstName))
            mappingStore.addMapping(srcName, dstName);
        return mixed;
    }

    private static Tree nameOfProperty(Tree property, Constants LANG) {
        if (!property.getType().name.equals(LANG.CSHARP_PROPERTY_DECLARATION))
            return null;
        for (int i = 1; i < property.getChildren().size(); i++) {
            String type = property.getChild(i).getType().name;
            if (type.equals(LANG.ACCESSOR_LIST) || type.equals(LANG.ARROW_EXPRESSION_CLAUSE)) {
                Tree name = property.getChild(i - 1);
                return name.getType().name.equals(LANG.SIMPLE_NAME) ? name : null;
            }
        }
        return null;
    }

    //a node of an extension block header, which is mapped to a node of another block header, and not only to the this parameter or the type parameters
    //of classic extension methods, i.e., List<T> list of extension<T>(List<T> list) mapped to List<T> list of another extension<T>(List<T> list)
    private boolean mappedToBlockHeader(Tree srcNode, Tree dstNode, ExtendedMultiMappingStore mappingStore) {
        Set<Tree> dsts = mappingStore.getDsts(srcNode);
        if (dsts != null)
            for (Tree dst : dsts)
                if (inExtensionHeader(dst, LANG2))
                    return true;
        Set<Tree> srcs = mappingStore.getSrcs(dstNode);
        if (srcs != null)
            for (Tree src : srcs)
                if (inExtensionHeader(src, LANG1))
                    return true;
        return false;
    }

    private static boolean inExtensionHeader(Tree node, Constants LANG) {
        for (Tree parent = node.getParent(); parent != null; parent = parent.getParent()) {
            if (parent.getType().name.equals(LANG.EXTENSION_BODY))
                return false;
            if (parent.getType().name.equals(LANG.EXTENSION_DECLARATION))
                return true;
        }
        return false;
    }

    private static boolean isExtensionBlockTypeParameter(Tree typeParameter, Constants LANG) {
        Tree list = typeParameter.getParent();
        return list != null && list.getParent() != null && list.getParent().getType().name.equals(LANG.EXTENSION_DECLARATION);
    }

    //the primary constructor of a C# class, struct or record, located at the parameters after the type's name, i.e., class Step(int count, int seed)
    private static boolean isPrimaryConstructor(Tree node, Constants LANG) {
        return LANG.isCSharp() && node.getType().name.equals(LANG.CSHARP_PARAMETER_LIST) && node.getParent() != null && LANG.isType(node.getParent().getType().name);
    }

    private static boolean isMacroFunction(Tree node, Constants LANG) {
        return LANG.isRust() && node.getType().name.equals(LANG.MACRO_INVOCATION);
    }

    //the macro name, the function name and the closure of two functions defined by macro calls, i.e., rgtest!(r16, |dir: Dir| { ... });, whose parameters and
    //statements are matched by the model
    private void matchMacroFunctions(Tree srcCall, Tree dstCall, ExtendedMultiMappingStore mappingStore) {
        if (srcCall.getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT) && dstCall.getParent().getType().name.equals(LANG2.EXPRESSION_STATEMENT))
            mappingStore.addMapping(srcCall.getParent(), dstCall.getParent());
        Tree src = srcCall;
        Tree dst = dstCall;
        for (String type : List.of(LANG1.MACRO_INVOCATION, LANG1.TOKEN_TREE, LANG1.CLOSURE_EXPRESSION, LANG1.CLOSURE_PARAMETERS)) {
            if (!type.equals(LANG1.MACRO_INVOCATION)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(src, dst, type, type);
                if (matched == null)
                    return;
                mappingStore.addMapping(matched.first, matched.second);
                src = matched.first;
                dst = matched.second;
            }
            Helpers.matchKeywords(src, dst, mappingStore);
            for (String child : List.of(LANG1.SIMPLE_NAME, LANG1.STATEMENT_BLOCK)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(src, dst, child, child);
                if (matched != null)
                    mappingStore.addMapping(matched.first, matched.second);
            }
        }
    }

    //a property of a C# 14 extension block, whose accessors are methods of the enclosing class
    private static boolean isExtensionProperty(Tree node, Constants LANG) {
        return node.getType().name.equals(LANG.CSHARP_PROPERTY_DECLARATION) && node.getParent() != null && node.getParent().getType().name.equals(LANG.EXTENSION_BODY);
    }

    //the ; ending two expression-bodied members, i.e., ; of static int GetSize(this Foo foo) => foo.Count; and of int Size => foo.Count;
    private void matchExpressionBodyEnds(Tree srcOperationNode, Tree dstOperationNode, ExtendedMultiMappingStore mappingStore) {
        if (TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.ARROW_EXPRESSION_CLAUSE) == null ||
                TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.ARROW_EXPRESSION_CLAUSE) == null)
            return;
        Tree srcLast = srcOperationNode.getChild(srcOperationNode.getChildren().size() - 1);
        Tree dstLast = dstOperationNode.getChild(dstOperationNode.getChildren().size() - 1);
        if (srcLast.getType().name.equals(LANG1.SEMICOLON) && dstLast.getType().name.equals(LANG2.SEMICOLON) &&
                !mappingStore.isSrcMapped(srcLast) && !mappingStore.isDstMapped(dstLast))
            mappingStore.addMapping(srcLast, dstLast);
    }

    //the extension blocks of two mapped members, i.e., extension<T>(List<T> list) where T : class { ... }, with their headers and braces;
    //a block whose members go to two blocks is mapped to the first one only
    private void matchExtensionBlocks(Tree srcOperationNode, Tree dstOperationNode, ExtendedMultiMappingStore mappingStore) {
        Tree srcBlock = TreeUtilFunctions.getParentUntilType(srcOperationNode, LANG1.EXTENSION_DECLARATION);
        Tree dstBlock = TreeUtilFunctions.getParentUntilType(dstOperationNode, LANG2.EXTENSION_DECLARATION);
        if (srcBlock == null || dstBlock == null || mappingStore.isSrcMapped(srcBlock) || mappingStore.isDstMapped(dstBlock))
            return;
        mappingStore.addMapping(srcBlock, dstBlock);
        for (String type : List.of(LANG1.EXTENSION_KEYWORD, LANG1.TYPE_PARAMETER_LIST, LANG1.OPENING_PARENTHESIS, LANG1.RECEIVER_PARAMETER, LANG1.SIMPLE_NAME,
                LANG1.CLOSING_PARENTHESIS, LANG1.TYPE_PARAMETER_CONSTRAINTS_CLAUSE)) {
            com.github.gumtreediff.utils.Pair<Tree,Tree> pair = Helpers.findPairOfType(srcBlock, dstBlock, type, type);
            if (pair == null || mappedToBlockHeader(pair.first, pair.second, mappingStore))
                continue;
            if (pair.first.isIsomorphicTo(pair.second))
                mappingStore.addMappingRecursively(pair.first, pair.second);
            else if (!pair.first.isLeaf() && !pair.second.isLeaf())
                new LeafMatcher(LANG1, LANG2).match(pair.first, pair.second, mappingStore);
        }
        matchDelimited(Helpers.findPairOfType(srcBlock, dstBlock, LANG1.EXTENSION_BODY, LANG2.EXTENSION_BODY), mappingStore);
    }

    //the interfaces of two explicit interface implementations, i.e., IDisposable. of void IDisposable.Dispose()
    private void matchExplicitInterfaces(Tree srcDeclaration, Tree dstDeclaration, ExtendedMultiMappingStore mappingStore) {
        com.github.gumtreediff.utils.Pair<Tree,Tree> specifiers = Helpers.findPairOfType(srcDeclaration, dstDeclaration, LANG1.EXPLICIT_INTERFACE_SPECIFIER, LANG2.EXPLICIT_INTERFACE_SPECIFIER);
        if (specifiers == null || mappingStore.isSrcMapped(specifiers.first) || mappingStore.isDstMapped(specifiers.second))
            return;
        if (specifiers.first.isIsomorphicTo(specifiers.second))
            mappingStore.addMappingRecursively(specifiers.first, specifiers.second);
        else
            new LeafMatcher(LANG1, LANG2).match(specifiers.first, specifiers.second, mappingStore);
    }

    //the indexer of an accessor in its accessor list, or the indexer itself, whose getter is located at it, i.e., public string this[string name] => Get(name);
    //an indexer, or a property of an extension block, whose accessors are methods, i.e., public int Size { get {...} } in extension(List<T> list) {...}
    private static Tree indexerOf(Tree operationNode, Constants LANG) {
        if (operationNode.getType().name.equals(LANG.INDEXER_DECLARATION) || isExtensionProperty(operationNode, LANG))
            return operationNode;
        Tree list = operationNode.getParent();
        if (operationNode.getType().name.equals(LANG.ACCESSOR_DECLARATION) && list != null && list.getType().name.equals(LANG.ACCESSOR_LIST) &&
                list.getParent() != null && (list.getParent().getType().name.equals(LANG.INDEXER_DECLARATION) || isExtensionProperty(list.getParent(), LANG)))
            return list.getParent();
        return null;
    }

    //a list and its first and last tokens, i.e., [ ] of [string name] and { } of { get => Get(name); }
    private static void matchDelimited(com.github.gumtreediff.utils.Pair<Tree,Tree> lists, ExtendedMultiMappingStore mappingStore) {
        if (lists == null)
            return;
        mappingStore.addMapping(lists.first, lists.second);
        Tree srcOpen = lists.first.getChild(0), dstOpen = lists.second.getChild(0);
        if (srcOpen.isLeaf() && dstOpen.isLeaf() && srcOpen.getLabel().equals(dstOpen.getLabel()))
            mappingStore.addMapping(srcOpen, dstOpen);
        Tree srcClose = lists.first.getChild(lists.first.getChildren().size() - 1), dstClose = lists.second.getChild(lists.second.getChildren().size() - 1);
        if (srcClose.isLeaf() && dstClose.isLeaf() && srcClose.getLabel().equals(dstClose.getLabel()))
            mappingStore.addMapping(srcClose, dstClose);
    }

    private void processMethod(Tree srcTree, Tree dstTree, UMLOperationBodyMapper umlOperationBodyMapper, ExtendedMultiMappingStore mappingStore) {
        Tree srcOperationNode;
        Tree dstOperationNode;
        if (umlOperationBodyMapper.getOperation1() != null & umlOperationBodyMapper.getOperation2() != null) {
            srcOperationNode = TreeUtilFunctions.findByLocationInfo(srcTree, umlOperationBodyMapper.getOperation1().getLocationInfo(), LANG1);
            dstOperationNode = TreeUtilFunctions.findByLocationInfo(dstTree, umlOperationBodyMapper.getOperation2().getLocationInfo(), LANG2);
            if (srcOperationNode != null && dstOperationNode != null) {
            //a declaration of a function, located at its declarator, and a definition of the function, i.e., IsEmptyMatcher IsEmpty(); and inline IsEmptyMatcher IsEmpty() { return {}; },
            //whose declarators are matched
            if (srcOperationNode.getType().name.equals(LANG1.FUNCTION_DECLARATOR) && dstOperationNode.getType().name.equals(LANG2.METHOD_DECLARATION)) {
                Tree declarator = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.FUNCTION_DECLARATOR);
                if (declarator != null)
                    dstOperationNode = declarator;
            }
            else if (srcOperationNode.getType().name.equals(LANG1.METHOD_DECLARATION) && dstOperationNode.getType().name.equals(LANG2.FUNCTION_DECLARATOR)) {
                Tree declarator = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.FUNCTION_DECLARATOR);
                if (declarator != null)
                    srcOperationNode = declarator;
            }
            //the getter of an expression-bodied property of an extension block is located at the property, i.e., public bool IsEmpty => list.Count == 0;
            //a primary constructor is located at its parameters, i.e., (int count, int seed) of class Step(int count, int seed) : IStep
            //a Rust function defined by a macro call is located at the call, i.e., rgtest!(r16, |dir: Dir| { ... })
            if (srcOperationNode == null || !(LANG1.isMethod(srcOperationNode.getType().name) || isMacroFunction(srcOperationNode, LANG1) || isExtensionProperty(srcOperationNode, LANG1) || isPrimaryConstructor(srcOperationNode, LANG1))) return;
            if (dstOperationNode == null || !(LANG2.isMethod(dstOperationNode.getType().name) || isMacroFunction(dstOperationNode, LANG2) || isExtensionProperty(dstOperationNode, LANG2) || isPrimaryConstructor(dstOperationNode, LANG2))) return;
            if (isPrimaryConstructor(srcOperationNode, LANG1) && isPrimaryConstructor(dstOperationNode, LANG2))
                matchDelimited(new com.github.gumtreediff.utils.Pair<>(srcOperationNode, dstOperationNode), mappingStore);
            if (isMacroFunction(srcOperationNode, LANG1) && isMacroFunction(dstOperationNode, LANG2))
                matchMacroFunctions(srcOperationNode, dstOperationNode, mappingStore);
            //a function assigned to a property and a class field initialized with an arrow function, i.e., C.prototype.f = async function(x) {...} -> private f = async (x) => {...} (matrix-js-sdk 17dc1bda),
            //whose functions are matched like the functions of two methods, and whose assignment like the declaration of the field
            if (LANG1.isFunctionExpression(srcOperationNode.getType().name) && LANG2.isFieldDefinition(dstOperationNode.getType().name)) {
                Tree arrowFunction2 = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.ARROW_FUNCTION);
                Tree name1 = assignedPropertyName(srcOperationNode, LANG1);
                if (arrowFunction2 != null && name1 != null) {
                    matchAssignmentAndField(srcOperationNode.getParent(), name1, dstOperationNode, mappingStore);
                    dstOperationNode = arrowFunction2;
                }
            }
            new JavaDocMatcher(optimizationData, umlOperationBodyMapper.getOperation1().getJavadoc(), umlOperationBodyMapper.getOperation2().getJavadoc(), umlOperationBodyMapper.getJavadocDiff(), LANG1, LANG2)
                    .match(srcOperationNode, dstOperationNode, mappingStore);
            //the getter of an expression-bodied indexer and an accessor of an indexer, i.e., this[int i] => a[i]; and this[int i] { get { return a[i]; } },
            //whose indexers are mapped, while the get { } around the accessor is added
            if (!matchIndexers(srcOperationNode, dstOperationNode, mappingStore))
                mappingStore.addMapping(srcOperationNode, dstOperationNode);
            matchExpressionBodyEnds(srcOperationNode, dstOperationNode, mappingStore);
            matchExplicitInterfaces(srcOperationNode, dstOperationNode, mappingStore);
            matchExtensionBlocks(srcOperationNode, dstOperationNode, mappingStore);
            if(srcOperationNode.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT) && dstOperationNode.getParent().getType().name.equals(LANG2.EXPORT_STATEMENT)) {
                mappingStore.addMapping(srcOperationNode.getParent(), dstOperationNode.getParent());
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.EXPORT_KEYWORD,LANG2.EXPORT_KEYWORD);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                matched = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.DEFAULT_KEYWORD,LANG2.DEFAULT_KEYWORD);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                ClassDeclarationMatcher.processParentInternalModule(srcOperationNode.getParent(), dstOperationNode.getParent(), mappingStore, LANG1, LANG2);
            }
            ClassDeclarationMatcher.processParentInternalModule(srcOperationNode, dstOperationNode, mappingStore, LANG1, LANG2);
            if(srcOperationNode.getType().name.equals(LANG1.LEXICAL_DECLARATION) && dstOperationNode.getType().name.equals(LANG2.LEXICAL_DECLARATION)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.VARIABLE_DECLARATOR,LANG2.VARIABLE_DECLARATOR);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(matched.first,matched.second,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first, identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> equals = Helpers.findPairOfType(matched.first,matched.second,LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
                    if (equals != null) {
                        mappingStore.addMapping(equals.first, equals.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> arrowFunctions = Helpers.findPairOfType(matched.first,matched.second,LANG1.ARROW_FUNCTION,LANG2.ARROW_FUNCTION);
                    if(arrowFunctions != null) {
                        mappingStore.addMapping(arrowFunctions.first, arrowFunctions.second);
                        BodyMapperMatcher.processArrowFunction(arrowFunctions.first, arrowFunctions.second, mappingStore, LANG1, LANG2);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> typeAnnotations = Helpers.findPairOfType(matched.first,matched.second,LANG1.TYPE_ANNOTATION,LANG2.TYPE_ANNOTATION);
                    if(typeAnnotations != null) {
                        mappingStore.addMappingRecursively(typeAnnotations.first, typeAnnotations.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> callExpressions = Helpers.findPairOfType(matched.first,matched.second,LANG1.METHOD_INVOCATION,LANG2.METHOD_INVOCATION);
                    if(callExpressions != null) {
                        mappingStore.addMapping(callExpressions.first,callExpressions.second);
                        identifiers = Helpers.findPairOfType(callExpressions.first,callExpressions.second,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
                        if(identifiers != null) {
                        mappingStore.addMapping(identifiers.first,identifiers.second);
                        }
                        //the function of React and its type arguments, i.e., React.useCallback<typeof execute>(...) or forwardRef<InputProps, 'input'>(...)
                        for(com.github.gumtreediff.utils.Pair<Tree,Tree> pair : Arrays.asList(
                                Helpers.findPairOfType(callExpressions.first,callExpressions.second,LANG1.MEMBER_EXPRESSION,LANG2.MEMBER_EXPRESSION),
                                Helpers.findPairOfType(callExpressions.first,callExpressions.second,LANG1.TYPE_ARGUMENTS,LANG2.TYPE_ARGUMENTS))) {
                            if(pair != null) {
                                new LeafMatcher(LANG1, LANG2).match(pair.first, pair.second, mappingStore);
                            }
                        }
                        com.github.gumtreediff.utils.Pair<Tree,Tree> arguments = Helpers.findPairOfType(callExpressions.first,callExpressions.second,LANG1.METHOD_INVOCATION_ARGUMENTS,LANG2.METHOD_INVOCATION_ARGUMENTS);
                        if(arguments != null) {
                            mappingStore.addMapping(arguments.first,arguments.second);
                            com.github.gumtreediff.utils.Pair<Tree, Tree> openingParen = Helpers.findPairOfType(arguments.first,arguments.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                            if (openingParen != null) {
                                mappingStore.addMapping(openingParen.first,openingParen.second);
                            }
                            com.github.gumtreediff.utils.Pair<Tree, Tree> closingParen = Helpers.findPairOfType(arguments.first,arguments.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                            if (closingParen != null) {
                                mappingStore.addMapping(closingParen.first,closingParen.second);
                            }
                            //const RoomItem = React.memo(function RoomItem({ item, prefix }) {...});
                            com.github.gumtreediff.utils.Pair<Tree,Tree> functionExpressions = Helpers.findPairOfType(arguments.first,arguments.second,LANG1.FUNCTION_EXPRESSION,LANG2.FUNCTION_EXPRESSION);
                            if(functionExpressions != null) {
                                mappingStore.addMapping(functionExpressions.first, functionExpressions.second);
                                processMethodSignature(functionExpressions.first, functionExpressions.second, umlOperationBodyMapper, mappingStore);
                            }
                            arrowFunctions = Helpers.findPairOfType(arguments.first,arguments.second,LANG1.ARROW_FUNCTION,LANG2.ARROW_FUNCTION);
                            if(arrowFunctions != null) {
                                mappingStore.addMapping(arrowFunctions.first, arrowFunctions.second);
                                BodyMapperMatcher.processArrowFunction(arrowFunctions.first, arrowFunctions.second, mappingStore, LANG1, LANG2);
                                int index1 = arguments.first.getChildPosition(arrowFunctions.first);
                                int index2 = arguments.second.getChildPosition(arrowFunctions.second);
                                if(arguments.first.getChildren().size() > index1+1 && arguments.first.getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                                        arguments.second.getChildren().size() > index2+1 && arguments.second.getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                                    Tree t1 = arguments.first.getChild(index1+1);
                                    Tree t2 = arguments.second.getChild(index2+1);
                                    mappingStore.addMapping(t1,t2);
                                }
                                if(arguments.first.getChildren().size() > index1+2 && arguments.first.getChild(index1+2).getType().name.equals(LANG1.ARRAY) &&
                                        arguments.second.getChildren().size() > index2+2 && arguments.second.getChild(index2+2).getType().name.equals(LANG2.ARRAY)) {
                                    Tree t1 = arguments.first.getChild(index1+2);
                                    Tree t2 = arguments.second.getChild(index2+2);
                                    matchDependencyArray(t1,t2,mappingStore);
                                }
                                if(arguments.first.getChildren().size() > index1+3 && arguments.first.getChild(index1+3).getType().name.equals(LANG1.COMMA) &&
                                        arguments.second.getChildren().size() > index2+3 && arguments.second.getChild(index2+3).getType().name.equals(LANG2.COMMA)) {
                                    Tree t1 = arguments.first.getChild(index1+3);
                                    Tree t2 = arguments.second.getChild(index2+3);
                                    mappingStore.addMapping(t1,t2);
                                }
                            }
                        }
                    }
                }
                matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.CONST_KEYWORD,LANG2.CONST_KEYWORD);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                //let cryptoStoreFactory = () => new MemoryCryptoStore; (matrix-js-sdk 17dc1bda)
                matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.LET_KEYWORD,LANG2.LET_KEYWORD);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.SEMICOLON,LANG2.SEMICOLON);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
            }
            if(srcOperationNode.getType().name.equals(LANG1.VARIABLE_DECLARATION) && dstOperationNode.getType().name.equals(LANG2.VARIABLE_DECLARATION)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.VARIABLE_DECLARATOR,LANG2.VARIABLE_DECLARATOR);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(matched.first,matched.second,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first, identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> equals = Helpers.findPairOfType(matched.first,matched.second,LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
                    if (equals != null) {
                        mappingStore.addMapping(equals.first, equals.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> arrowFunctions = Helpers.findPairOfType(matched.first,matched.second,LANG1.ARROW_FUNCTION,LANG2.ARROW_FUNCTION);
                    if(arrowFunctions != null) {
                        mappingStore.addMapping(arrowFunctions.first, arrowFunctions.second);
                        BodyMapperMatcher.processArrowFunction(arrowFunctions.first, arrowFunctions.second, mappingStore, LANG1, LANG2);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> functionExpressions = Helpers.findPairOfType(matched.first,matched.second,LANG1.FUNCTION_EXPRESSION,LANG2.FUNCTION_EXPRESSION);
                    if(functionExpressions != null) {
                        mappingStore.addMapping(functionExpressions.first, functionExpressions.second);
                        processMethodSignature(functionExpressions.first, functionExpressions.second, umlOperationBodyMapper, mappingStore);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> typeAnnotations = Helpers.findPairOfType(matched.first,matched.second,LANG1.TYPE_ANNOTATION,LANG2.TYPE_ANNOTATION);
                    if(typeAnnotations != null) {
                        mappingStore.addMappingRecursively(typeAnnotations.first, typeAnnotations.second);
                    }
                }
                matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.VAR_KEYWORD,LANG2.VAR_KEYWORD);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.SEMICOLON,LANG2.SEMICOLON);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
            }
            if(srcOperationNode.getType().name.equals(LANG1.PAIR) && dstOperationNode.getType().name.equals(LANG2.PAIR)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PROPERTY_IDENTIFIER,LANG2.PROPERTY_IDENTIFIER);
                if (identifiers != null) {
                    mappingStore.addMapping(identifiers.first, identifiers.second);
                }
                matchComputedPropertyNames(srcOperationNode, dstOperationNode, mappingStore);
                com.github.gumtreediff.utils.Pair<Tree,Tree> colons = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.COLON,LANG2.COLON);
                if (colons != null) {
                    mappingStore.addMapping(colons.first, colons.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> arrowFunctions = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ARROW_FUNCTION,LANG2.ARROW_FUNCTION);
                if(arrowFunctions != null) {
                    mappingStore.addMapping(arrowFunctions.first, arrowFunctions.second);
                    BodyMapperMatcher.processArrowFunction(arrowFunctions.first, arrowFunctions.second, mappingStore, LANG1, LANG2);
                }
                int index1 = srcOperationNode.getParent().getChildPosition(srcOperationNode);
                int index2 = dstOperationNode.getParent().getChildPosition(dstOperationNode);
                if(srcOperationNode.getParent().getChildren().size() > index1+1 && srcOperationNode.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                        dstOperationNode.getParent().getChildren().size() > index2+1 && dstOperationNode.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                    Tree t1 = srcOperationNode.getParent().getChild(index1+1);
                    Tree t2 = dstOperationNode.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
            if(srcOperationNode.getType().name.equals(LANG1.METHOD_DEFINITION) && dstOperationNode.getType().name.equals(LANG2.METHOD_DEFINITION)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PROPERTY_IDENTIFIER,LANG2.PROPERTY_IDENTIFIER);
                if (identifiers != null) {
                    mappingStore.addMapping(identifiers.first, identifiers.second);
                }
                //get [_computedKey]() {...}
                matchComputedPropertyNames(srcOperationNode, dstOperationNode, mappingStore);
                com.github.gumtreediff.utils.Pair<Tree,Tree> private_identifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PRIVATE_PROPERTY_IDENTIFIER,LANG2.PRIVATE_PROPERTY_IDENTIFIER);
                if (private_identifiers != null) {
                    mappingStore.addMapping(private_identifiers.first, private_identifiers.second);
                }
                //the name of a method becoming private, or the reverse, i.e., private prepareFeats() -> #prepareFeats() (pf2e 4a785a63)
                if (identifiers == null && private_identifiers == null) {
                    com.github.gumtreediff.utils.Pair<Tree,Tree> names = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PROPERTY_IDENTIFIER,LANG2.PRIVATE_PROPERTY_IDENTIFIER);
                    if (names == null)
                        names = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PRIVATE_PROPERTY_IDENTIFIER,LANG2.PROPERTY_IDENTIFIER);
                    if (names != null) {
                        mappingStore.addMapping(names.first, names.second);
                    }
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> modifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ACCESSIBILITY_MODIFIER,LANG2.ACCESSIBILITY_MODIFIER);
                if (modifiers != null) {
                    mappingStore.addMappingRecursively(modifiers.first, modifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> get = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.GET_KEYWORD,LANG2.GET_KEYWORD);
                if (get != null) {
                    mappingStore.addMappingRecursively(get.first, get.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> set = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.SET_KEYWORD,LANG2.SET_KEYWORD);
                if (set != null) {
                    mappingStore.addMappingRecursively(set.first, set.second);
                }
                int index1 = srcOperationNode.getParent().getChildPosition(srcOperationNode);
                int index2 = dstOperationNode.getParent().getChildPosition(dstOperationNode);
                if(srcOperationNode.getParent().getChildren().size() > index1+1 && srcOperationNode.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                        dstOperationNode.getParent().getChildren().size() > index2+1 && dstOperationNode.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                    Tree t1 = srcOperationNode.getParent().getChild(index1+1);
                    Tree t2 = dstOperationNode.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
            if(LANG1.isFieldDefinition(srcOperationNode.getType().name) && LANG2.isFieldDefinition(dstOperationNode.getType().name)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PROPERTY_IDENTIFIER,LANG2.PROPERTY_IDENTIFIER);
                if (identifiers != null) {
                    mappingStore.addMapping(identifiers.first, identifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> private_identifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PRIVATE_PROPERTY_IDENTIFIER,LANG2.PRIVATE_PROPERTY_IDENTIFIER);
                if (private_identifiers != null) {
                    mappingStore.addMapping(private_identifiers.first, private_identifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> modifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ACCESSIBILITY_MODIFIER,LANG2.ACCESSIBILITY_MODIFIER);
                if (modifiers != null) {
                    mappingStore.addMappingRecursively(modifiers.first, modifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> equals = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
                if (equals != null) {
                    mappingStore.addMapping(equals.first, equals.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> arrowFunctions = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ARROW_FUNCTION,LANG2.ARROW_FUNCTION);
                if(arrowFunctions != null) {
                    mappingStore.addMapping(arrowFunctions.first, arrowFunctions.second);
                    BodyMapperMatcher.processArrowFunction(arrowFunctions.first, arrowFunctions.second, mappingStore, LANG1, LANG2);
                }
                int index1 = srcOperationNode.getParent().getChildPosition(srcOperationNode);
                int index2 = dstOperationNode.getParent().getChildPosition(dstOperationNode);
                if(srcOperationNode.getParent().getChildren().size() > index1+1 && srcOperationNode.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                        dstOperationNode.getParent().getChildren().size() > index2+1 && dstOperationNode.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                    Tree t1 = srcOperationNode.getParent().getChild(index1+1);
                    Tree t2 = dstOperationNode.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
            if(LANG1.isFunctionExpression(srcOperationNode.getType().name) && LANG2.isFunctionExpression(dstOperationNode.getType().name)) {
                if(srcOperationNode.getParent().getType().name.equals(LANG1.PAIR) && dstOperationNode.getParent().getType().name.equals(LANG2.PAIR)) {
                    Tree parent1 = srcOperationNode.getParent();
                    Tree parent2 = dstOperationNode.getParent();
                    mappingStore.addMapping(parent1,parent2);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(parent1,parent2,LANG1.PROPERTY_IDENTIFIER,LANG2.PROPERTY_IDENTIFIER);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first, identifiers.second);
                    }
                    matchComputedPropertyNames(parent1, parent2, mappingStore);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> colons = Helpers.findPairOfType(parent1,parent2,LANG1.COLON,LANG2.COLON);
                    if (colons != null) {
                        mappingStore.addMapping(colons.first, colons.second);
                    }
                    int index1 = parent1.getParent().getChildPosition(parent1);
                    int index2 = parent2.getParent().getChildPosition(parent2);
                    if(parent1.getParent().getChildren().size() > index1+1 && parent1.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                            parent2.getParent().getChildren().size() > index2+1 && parent2.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                        Tree t1 = parent1.getParent().getChild(index1+1);
                        Tree t2 = parent2.getParent().getChild(index2+1);
                        mappingStore.addMapping(t1,t2);
                    }
                    if(parent1.getParent().getType().name.equals(LANG1.OBJECT) && parent2.getParent().getType().name.equals(LANG2.OBJECT)) {
                        Tree object1 = parent1.getParent();
                        Tree object2 = parent2.getParent();
                        mappingStore.addMapping(object1,object2);
                        com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(object1,object2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                        if (opening != null) {
                            mappingStore.addMapping(opening.first,opening.second);
                        }
                        com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(object1,object2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                        if (closing != null) {
                            mappingStore.addMapping(closing.first,closing.second);
                        }
                        processObjectLiteralWithinMethodCall(object1, object2, mappingStore, LANG1, LANG2);
                    }
                }
                else if(srcOperationNode.getParent().getType().name.equals(LANG1.ASSIGNMENT_EXPRESSION) && dstOperationNode.getParent().getType().name.equals(LANG2.ASSIGNMENT_EXPRESSION)) {
                    Tree parent1 = srcOperationNode.getParent();
                    Tree parent2 = dstOperationNode.getParent();
                    mappingStore.addMapping(parent1,parent2);
                    //the outer assignments of chained assignments on both sides, whose statement is the statement of the outermost one,
                    //i.e., obj[this.accessors.hasSingle] = obj[this.accessors.hasAll] = function(instances, options) {...} (sequelize d2545644 has-many.js)
                    Tree outer1 = parent1;
                    Tree outer2 = parent2;
                    while(outer1.getParent().getType().name.equals(LANG1.ASSIGNMENT_EXPRESSION) && outer2.getParent().getType().name.equals(LANG2.ASSIGNMENT_EXPRESSION)) {
                        outer1 = outer1.getParent();
                        outer2 = outer2.getParent();
                        mappingStore.addMapping(outer1, outer2);
                        if(outer1.getChild(0).isIsomorphicTo(outer2.getChild(0))) {
                            mappingStore.addMappingRecursively(outer1.getChild(0), outer2.getChild(0));
                        }
                        com.github.gumtreediff.utils.Pair<Tree,Tree> outerEquals = Helpers.findPairOfType(outer1, outer2, LANG1.EQUAL_OPERATOR, LANG2.EQUAL_OPERATOR);
                        if (outerEquals != null) {
                            mappingStore.addMapping(outerEquals.first, outerEquals.second);
                        }
                    }
                    if(outer1.getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT) && outer2.getParent().getType().name.equals(LANG2.EXPRESSION_STATEMENT)) {
                        mappingStore.addMapping(outer1.getParent(),outer2.getParent());
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(parent1, parent2,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first, identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> members = Helpers.findPairOfType(parent1, parent2,LANG1.MEMBER_EXPRESSION,LANG2.MEMBER_EXPRESSION);
                    if (members != null) {
                        mappingStore.addMappingRecursively(members.first, members.second);
                    }
                    //the computed names of functions assigned to subscripts, i.e., t["assert" + type] = function (node, opts) {...}
                    com.github.gumtreediff.utils.Pair<Tree,Tree> subscripts = Helpers.findPairOfType(parent1, parent2,LANG1.SUBSCRIPT_EXPRESSION,LANG2.SUBSCRIPT_EXPRESSION);
                    if (subscripts != null && subscripts.first.isIsomorphicTo(subscripts.second)) {
                        mappingStore.addMappingRecursively(subscripts.first, subscripts.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> equals = Helpers.findPairOfType(parent1, parent2,LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
                    if (equals != null) {
                        mappingStore.addMapping(equals.first, equals.second);
                    }
                    int index1 = outer1.getParent().getChildPosition(outer1);
                    int index2 = outer2.getParent().getChildPosition(outer2);
                    if(outer1.getParent().getChildren().size() > index1+1 && outer1.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                            outer2.getParent().getChildren().size() > index2+1 && outer2.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                        Tree t1 = outer1.getParent().getChild(index1+1);
                        Tree t2 = outer2.getParent().getChild(index2+1);
                        mappingStore.addMapping(t1,t2);
                    }
                }
                else if(srcOperationNode.getParent().getType().name.equals(LANG1.PARENTHESIZED_EXPRESSION) && dstOperationNode.getParent().getType().name.equals(LANG2.PARENTHESIZED_EXPRESSION)) {
                    Tree parent1 = srcOperationNode.getParent();
                    Tree parent2 = dstOperationNode.getParent();
                    mappingStore.addMapping(parent1,parent2);
                    com.github.gumtreediff.utils.Pair<Tree, Tree> openingParen = Helpers.findPairOfType(parent1,parent2, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                    if (openingParen != null) {
                        mappingStore.addMapping(openingParen.first,openingParen.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree, Tree> closingParen = Helpers.findPairOfType(parent1,parent2, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                    if (closingParen != null) {
                        mappingStore.addMapping(closingParen.first,closingParen.second);
                    }
                    if(parent1.getParent().getType().name.equals(LANG1.METHOD_INVOCATION) && parent2.getParent().getType().name.equals(LANG2.METHOD_INVOCATION)) {
                        Tree call1 = parent1.getParent();
                        Tree call2 = parent2.getParent();
                        mappingStore.addMapping(call1,call2);
                        com.github.gumtreediff.utils.Pair<Tree, Tree> arguments = Helpers.findPairOfType(call1, call2, LANG1.METHOD_INVOCATION_ARGUMENTS, LANG2.METHOD_INVOCATION_ARGUMENTS);
                        mappingStore.addMapping(arguments.first,arguments.second);
                        openingParen = Helpers.findPairOfType(arguments.first,arguments.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                        if (openingParen != null) {
                            mappingStore.addMapping(openingParen.first,openingParen.second);
                        }
                        closingParen = Helpers.findPairOfType(arguments.first,arguments.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                        if (closingParen != null) {
                            mappingStore.addMapping(closingParen.first,closingParen.second);
                        }
                        if(call1.getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT) && call2.getParent().getType().name.equals(LANG2.EXPRESSION_STATEMENT)) {
                            mappingStore.addMapping(call1.getParent(), call2.getParent());
                            com.github.gumtreediff.utils.Pair<Tree,Tree> semicolons = Helpers.findPairOfType(call1.getParent(), call2.getParent(),LANG1.SEMICOLON,LANG2.SEMICOLON);
                            if (semicolons != null) {
                                mappingStore.addMapping(semicolons.first, semicolons.second);
                            }
                        }
                    }
                }
            }
            if(LANG1.isMethodSignature(srcOperationNode.getType().name) && LANG2.isMethodSignature(dstOperationNode.getType().name)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> accessibility_modifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ACCESSIBILITY_MODIFIER,LANG2.ACCESSIBILITY_MODIFIER);
                if (accessibility_modifiers != null) {
                    mappingStore.addMappingRecursively(accessibility_modifiers.first, accessibility_modifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> abstractKeywords = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ABSTRACT,LANG2.ABSTRACT);
                if (abstractKeywords != null) {
                    mappingStore.addMapping(abstractKeywords.first, abstractKeywords.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PROPERTY_IDENTIFIER,LANG2.PROPERTY_IDENTIFIER);
                if (identifiers != null) {
                    mappingStore.addMapping(identifiers.first, identifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> optionals = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.OPTIONAL_KEYWORD,LANG2.OPTIONAL_KEYWORD);
                if (optionals != null) {
                    mappingStore.addMapping(optionals.first, optionals.second);
                }
                int index1 = srcOperationNode.getParent().getChildPosition(srcOperationNode);
                int index2 = dstOperationNode.getParent().getChildPosition(dstOperationNode);
                if(srcOperationNode.getParent().getChildren().size() > index1+1 && srcOperationNode.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                        dstOperationNode.getParent().getChildren().size() > index2+1 && dstOperationNode.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                    Tree t1 = srcOperationNode.getParent().getChild(index1+1);
                    Tree t2 = dstOperationNode.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
            if(srcOperationNode.getType().name.equals(LANG1.REFERENCE_DECLARATOR) && dstOperationNode.getType().name.equals(LANG2.REFERENCE_DECLARATOR)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> references = Helpers.findPairOfType(srcOperationNode,dstOperationNode, LANG1.REFERENCE, LANG2.REFERENCE);
                if (references != null) {
                    mappingStore.addMapping(references.first,references.second);
                }
                if(srcOperationNode.getParent().getType().name.equals(LANG1.FIELD_DECLARATION) && dstOperationNode.getParent().getType().name.equals(LANG2.FIELD_DECLARATION)) {
                    mappingStore.addMapping(srcOperationNode.getParent(), dstOperationNode.getParent());
                    com.github.gumtreediff.utils.Pair<Tree,Tree> type_qualifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TYPE_QUALIFIER,LANG2.TYPE_QUALIFIER);
                    if (type_qualifiers != null) {
                        mappingStore.addMappingRecursively(type_qualifiers.first,type_qualifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> qualified_identifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
                    if (qualified_identifiers != null) {
                        mappingStore.addMappingRecursively(qualified_identifiers.first,qualified_identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> type_identifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
                    if (type_identifiers != null) {
                        mappingStore.addMappingRecursively(type_identifiers.first,type_identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> primitive_types = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
                    if (primitive_types != null) {
                        mappingStore.addMappingRecursively(primitive_types.first,primitive_types.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> template_types = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
                    if (template_types != null) {
                        mappingStore.addMappingRecursively(template_types.first,template_types.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree, Tree> equals = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
                    if (equals != null) {
                        mappingStore.addMapping(equals.first,equals.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree, Tree> numberLiterals = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.NUMBER_LITERAL,LANG2.NUMBER_LITERAL);
                    if (numberLiterals != null) {
                        mappingStore.addMapping(numberLiterals.first,numberLiterals.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree, Tree> semicolons = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.SEMICOLON,LANG2.SEMICOLON);
                    if (semicolons != null) {
                        mappingStore.addMapping(semicolons.first,semicolons.second);
                    }
                }
                int index1 = srcOperationNode.getParent().getChildPosition(srcOperationNode);
                int index2 = dstOperationNode.getParent().getChildPosition(dstOperationNode);
                if(srcOperationNode.getParent().getChildren().size() > index1+1 && srcOperationNode.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                        dstOperationNode.getParent().getChildren().size() > index2+1 && dstOperationNode.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                    Tree t1 = srcOperationNode.getParent().getChild(index1+1);
                    Tree t2 = dstOperationNode.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
            if((srcOperationNode.getType().name.equals(LANG1.POINTER_DECLARATOR) && dstOperationNode.getType().name.equals(LANG2.POINTER_DECLARATOR)) ||
                    (srcOperationNode.getType().name.equals(LANG1.INIT_DECLARATOR) && dstOperationNode.getType().name.equals(LANG2.INIT_DECLARATOR))) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> pointers = Helpers.findPairOfType(srcOperationNode,dstOperationNode, LANG1.POINTER, LANG2.POINTER);
                if (pointers != null) {
                    mappingStore.addMapping(pointers.first,pointers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> assignments = Helpers.findPairOfType(srcOperationNode,dstOperationNode, LANG1.EQUAL_OPERATOR, LANG2.EQUAL_OPERATOR);
                if (assignments != null) {
                    mappingStore.addMapping(assignments.first,assignments.second);
                }
                if(srcOperationNode.getParent().getType().name.equals(LANG1.FIELD_DECLARATION) && dstOperationNode.getParent().getType().name.equals(LANG2.FIELD_DECLARATION)) {
                    mappingStore.addMapping(srcOperationNode.getParent(), dstOperationNode.getParent());
                    //the storage class specifiers of a function returning a pointer, i.e., extern in extern void *log_get_tls_data(void);
                    matchStorageClassSpecifiers(srcOperationNode.getParent(), dstOperationNode.getParent(), mappingStore);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> type_qualifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TYPE_QUALIFIER,LANG2.TYPE_QUALIFIER);
                    if (type_qualifiers != null) {
                        mappingStore.addMappingRecursively(type_qualifiers.first,type_qualifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> qualified_identifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
                    if (qualified_identifiers != null) {
                        mappingStore.addMappingRecursively(qualified_identifiers.first,qualified_identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> type_identifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
                    if (type_identifiers != null) {
                        mappingStore.addMappingRecursively(type_identifiers.first,type_identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> primitive_types = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
                    if (primitive_types != null) {
                        mappingStore.addMappingRecursively(primitive_types.first,primitive_types.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> template_types = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
                    if (template_types != null) {
                        mappingStore.addMappingRecursively(template_types.first,template_types.second);
                    }
                    Tree parent1 = srcOperationNode.getParent().getParent();
                    Tree parent2 = dstOperationNode.getParent().getParent();
                    matchTemplateDeclarations(parent1, parent2, mappingStore);
                }
                else if(srcOperationNode.getParent().getType().name.equals(LANG1.DECLARATION) && dstOperationNode.getParent().getType().name.equals(LANG2.DECLARATION)) {
                    mappingStore.addMapping(srcOperationNode.getParent(), dstOperationNode.getParent());
                    //the storage class specifiers of a function returning a pointer, i.e., extern in extern void *log_get_tls_data(void);
                    matchStorageClassSpecifiers(srcOperationNode.getParent(), dstOperationNode.getParent(), mappingStore);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> type_qualifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TYPE_QUALIFIER,LANG2.TYPE_QUALIFIER);
                    if (type_qualifiers != null) {
                        mappingStore.addMappingRecursively(type_qualifiers.first,type_qualifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> qualified_identifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
                    if (qualified_identifiers != null) {
                        mappingStore.addMappingRecursively(qualified_identifiers.first,qualified_identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> type_identifiers = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
                    if (type_identifiers != null) {
                        mappingStore.addMappingRecursively(type_identifiers.first,type_identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> primitive_types = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
                    if (primitive_types != null) {
                        mappingStore.addMappingRecursively(primitive_types.first,primitive_types.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> template_types = Helpers.findPairOfType(srcOperationNode.getParent(),dstOperationNode.getParent(),LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
                    if (template_types != null) {
                        mappingStore.addMappingRecursively(template_types.first,template_types.second);
                    }
                    Tree parent1 = srcOperationNode.getParent().getParent();
                    Tree parent2 = dstOperationNode.getParent().getParent();
                    matchTemplateDeclarations(parent1, parent2, mappingStore);
                }
                int index1 = srcOperationNode.getParent().getChildPosition(srcOperationNode);
                int index2 = dstOperationNode.getParent().getChildPosition(dstOperationNode);
                if(srcOperationNode.getParent().getChildren().size() > index1+1 && srcOperationNode.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                        dstOperationNode.getParent().getChildren().size() > index2+1 && dstOperationNode.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                    Tree t1 = srcOperationNode.getParent().getChild(index1+1);
                    Tree t2 = dstOperationNode.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
            if(srcOperationNode.getType().name.equals(LANG1.METHOD_DECLARATION) && dstOperationNode.getType().name.equals(LANG2.METHOD_DECLARATION)) {
                int index1 = srcOperationNode.getParent().getChildPosition(srcOperationNode);
                int index2 = dstOperationNode.getParent().getChildPosition(dstOperationNode);
                if(srcOperationNode.getParent().getChildren().size() > index1+1 && srcOperationNode.getParent().getChild(index1+1).getType().name.equals(LANG1.SEMICOLON) &&
                        dstOperationNode.getParent().getChildren().size() > index2+1 && dstOperationNode.getParent().getChild(index2+1).getType().name.equals(LANG2.SEMICOLON)) {
                    Tree t1 = srcOperationNode.getParent().getChild(index1+1);
                    Tree t2 = dstOperationNode.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
            }
            if(srcOperationNode.getType().name.equals(LANG1.FUNCTION_SIGNATURE) && dstOperationNode.getType().name.equals(LANG2.FUNCTION_SIGNATURE)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.SEMICOLON,LANG2.SEMICOLON);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
            }
            if(srcOperationNode.getType().name.equals(LANG1.METHOD_DECLARATION) && dstOperationNode.getType().name.equals(LANG2.METHOD_DEFINITION)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.SIMPLE_NAME,LANG2.PROPERTY_IDENTIFIER);
                //the name of the constructor function of an ES5 class is the class name, i.e., function OlmEncryption(params) {...} -> class OlmEncryption { constructor(params) {...} },
                //so it is matched with the class name, and not with the constructor keyword
                if (identifiers != null && !umlOperationBodyMapper.getContainer1().isConstructor()) {
                    mappingStore.addMapping(identifiers.first, identifiers.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> modifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ACCESSIBILITY_MODIFIER,LANG2.ACCESSIBILITY_MODIFIER);
                if (modifiers != null) {
                    mappingStore.addMappingRecursively(modifiers.first, modifiers.second);
                }
            }
            //the name of a function assigned to a property is the property, i.e., isBlocked in DeviceInfo.prototype.isBlocked = function() {...} -> isBlocked() {...} (matrix-js-sdk 17dc1bda)
            if(LANG1.isFunctionExpression(srcOperationNode.getType().name) && dstOperationNode.getType().name.equals(LANG2.METHOD_DEFINITION)) {
                Tree name1 = assignedPropertyName(srcOperationNode, LANG1);
                Tree name2 = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.PROPERTY_IDENTIFIER);
                if (name1 != null && name2 != null) {
                    mappingStore.addMapping(name1, name2);
                }
            }
            //the name of a function declared as a variable is the variable, i.e., paranoidClause in var paranoidClause = function(model, options) {...} -> static _paranoidClause(model, options) {...} (sequelize d2545644)
            if(isVariableDeclaration(srcOperationNode, LANG1) && dstOperationNode.getType().name.equals(LANG2.METHOD_DEFINITION)) {
                Tree declarator1 = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.VARIABLE_DECLARATOR);
                Tree name1 = declarator1 != null ? TreeUtilFunctions.findChildByType(declarator1, LANG1.SIMPLE_NAME) : null;
                Tree name2 = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.PROPERTY_IDENTIFIER);
                if (name1 != null && name2 != null) {
                    mappingStore.addMapping(name1, name2);
                }
            }
            //a method or a function declaration becomes a variable initialized with an arrow function, i.e., handleStop(data, e, move) {...} -> const handleStop = useCallback((data, e, move) => {...}) (sqlectron 6d20036c),
            //function ButtonGroupContainer({...}) {...} -> const ButtonGroupContainer: React.FunctionComponent<...> = ({...}) => {...} (react-containers ae86a2d4)
            boolean methodDefinition1 = srcOperationNode.getType().name.equals(LANG1.METHOD_DEFINITION);
            boolean functionDeclaration1 = srcOperationNode.getType().name.equals(LANG1.METHOD_DECLARATION);
            if((methodDefinition1 || functionDeclaration1) && dstOperationNode.getType().name.equals(LANG2.LEXICAL_DECLARATION)) {
                Tree t1 = TreeUtilFunctions.findChildByType(srcOperationNode, methodDefinition1 ? LANG1.PROPERTY_IDENTIFIER : LANG1.SIMPLE_NAME);
                Tree t2 = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.VARIABLE_DECLARATOR);
                if (t1 != null && t2 != null) {
                    Tree identifier2 = TreeUtilFunctions.findChildByType(t2, LANG2.SIMPLE_NAME);
                    mappingStore.addMapping(t1, identifier2);
                    Tree parameters1 = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.FORMAL_PARAMETERS);
                    Tree block1 = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.STATEMENT_BLOCK);
                    Tree arrowFunction2 = TreeUtilFunctions.findChildByType(t2, LANG2.ARROW_FUNCTION);
                    Tree callExpression2 = TreeUtilFunctions.findChildByType(t2, LANG2.METHOD_INVOCATION);
                    if(parameters1 != null && arrowFunction2 != null) {
                        Tree parameters2 = TreeUtilFunctions.findChildByType(arrowFunction2, LANG2.FORMAL_PARAMETERS);
                        if(parameters2 != null) {
                            mappingStore.addMapping(parameters1, parameters2);
                            com.github.gumtreediff.utils.Pair<Tree, Tree> open_parenthesis = Helpers.findPairOfType(parameters1, parameters2, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                            if(open_parenthesis != null) {
                                mappingStore.addMapping(open_parenthesis.first, open_parenthesis.second);
                            }
                            com.github.gumtreediff.utils.Pair<Tree, Tree> close_parenthesis = Helpers.findPairOfType(parameters1, parameters2, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                            if(close_parenthesis != null) {
                                mappingStore.addMapping(close_parenthesis.first, close_parenthesis.second);
                            }
                        }
                        Tree block2 = TreeUtilFunctions.findChildByType(arrowFunction2, LANG2.STATEMENT_BLOCK);
                        if(block1 != null && block2 != null) {
                            mappingStore.addMapping(block1, block2);
                            com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(block1,block2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                            if (opening != null) {
                                mappingStore.addMapping(opening.first,opening.second);
                            }
                            com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(block1,block2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                            if (closing != null) {
                                mappingStore.addMapping(closing.first,closing.second);
                            }
                        }
                    }
                    else if(parameters1 != null && callExpression2 != null) {
                        Tree arguments2 = TreeUtilFunctions.findChildByType(callExpression2, LANG2.METHOD_INVOCATION_ARGUMENTS);
                        if(arguments2 != null) {
                            arrowFunction2 = TreeUtilFunctions.findChildByType(arguments2, LANG2.ARROW_FUNCTION);
                            if(arrowFunction2 != null) {
                                Tree parameters2 = TreeUtilFunctions.findChildByType(arrowFunction2, LANG2.FORMAL_PARAMETERS);
                                if(parameters2 != null) {
                                    mappingStore.addMapping(parameters1, parameters2);
                                    com.github.gumtreediff.utils.Pair<Tree, Tree> open_parenthesis = Helpers.findPairOfType(parameters1, parameters2, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                                    if(open_parenthesis != null) {
                                        mappingStore.addMapping(open_parenthesis.first, open_parenthesis.second);
                                    }
                                    com.github.gumtreediff.utils.Pair<Tree, Tree> close_parenthesis = Helpers.findPairOfType(parameters1, parameters2, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                                    if(close_parenthesis != null) {
                                        mappingStore.addMapping(close_parenthesis.first, close_parenthesis.second);
                                    }
                                }
                                Tree block2 = TreeUtilFunctions.findChildByType(arrowFunction2, LANG2.STATEMENT_BLOCK);
                                if(block1 != null && block2 != null) {
                                    mappingStore.addMapping(block1, block2);
                                    com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(block1,block2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                                    if (opening != null) {
                                        mappingStore.addMapping(opening.first,opening.second);
                                    }
                                    com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(block1,block2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                                    if (closing != null) {
                                        mappingStore.addMapping(closing.first,closing.second);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if(srcOperationNode.getType().name.equals(LANG1.DECORATED_METHOD) && dstOperationNode.getType().name.equals(LANG2.DECORATED_METHOD)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> function_definitions = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.METHOD_DECLARATION,LANG2.METHOD_DECLARATION);
                if (function_definitions != null) {
                    mappingStore.addMapping(function_definitions.first, function_definitions.second);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(function_definitions.first, function_definitions.second,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first, identifiers.second);
                    }
                    //the async keyword of a decorated coroutine, i.e., @router.post("/webhook") async def receive_github_webhook(...)
                    com.github.gumtreediff.utils.Pair<Tree,Tree> asyncKeywords = Helpers.findPairOfType(function_definitions.first, function_definitions.second,LANG1.ASYNC_KEYWORD,LANG2.ASYNC_KEYWORD);
                    if (asyncKeywords != null) {
                        mappingStore.addMapping(asyncKeywords.first, asyncKeywords.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> parameters = Helpers.findPairOfType(function_definitions.first, function_definitions.second,LANG1.PARAMETERS,LANG2.PARAMETERS);
                    if (parameters != null) {
                        mappingStore.addMapping(parameters.first, parameters.second);
                        matchParameterSeparators(parameters.first, parameters.second, mappingStore);
                        matchSelfParameters(parameters.first, parameters.second, mappingStore);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> arrows = Helpers.findPairOfType(function_definitions.first, function_definitions.second,LANG1.ARROW_PYTHON,LANG2.ARROW_PYTHON);
                    if (arrows != null) {
                        mappingStore.addMapping(arrows.first, arrows.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> types = Helpers.findPairOfType(function_definitions.first, function_definitions.second,LANG1.TYPE,LANG2.TYPE);
                    if (types != null) {
                        mappingStore.addMappingRecursively(types.first, types.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> blocks = Helpers.findPairOfType(function_definitions.first, function_definitions.second,LANG1.CLASS_BLOCK,LANG2.CLASS_BLOCK);
                    if (blocks != null) {
                        mappingStore.addMapping(blocks.first, blocks.second);
                    }
                }
            }
            }
        } else {
            //Static Initializers, and the module containers whose node is the root of the tree
            //(not the static blocks of the JavaScript and TypeScript classes, which are initializers within the program)
            boolean initializers = umlOperationBodyMapper.getContainer1() instanceof UMLInitializer && umlOperationBodyMapper.getContainer2() instanceof UMLInitializer;
            if(!initializers && (srcTree.getType().name.equals(LANG1.MODULE) || srcTree.getType().name.equals(LANG1.PROGRAM)))
                srcOperationNode = srcTree;
            else
                srcOperationNode = TreeUtilFunctions.findByLocationInfo(srcTree, umlOperationBodyMapper.getContainer1().getLocationInfo(), LANG1);
            if(!initializers && (dstTree.getType().name.equals(LANG2.MODULE) || dstTree.getType().name.equals(LANG2.PROGRAM)))
                dstOperationNode = dstTree;
            else
                dstOperationNode = TreeUtilFunctions.findByLocationInfo(dstTree, umlOperationBodyMapper.getContainer2().getLocationInfo(), LANG2);
            if (srcOperationNode != null && dstOperationNode != null) {
                if (srcOperationNode.getType().name.equals(LANG1.INITIALIZER) && dstOperationNode.getType().name.equals(LANG2.INITIALIZER)) {
                    mappingStore.addMapping(srcOperationNode, dstOperationNode);
                    //static keyword
                    if (umlOperationBodyMapper.getContainer1() instanceof UMLInitializer && umlOperationBodyMapper.getContainer2() instanceof UMLInitializer) {
                        UMLInitializer initializer1 = (UMLInitializer)umlOperationBodyMapper.getContainer1();
                        UMLInitializer initializer2 = (UMLInitializer)umlOperationBodyMapper.getContainer2();
                        Tree srcInitKeyword = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.INIT_KEYWORD);
                        Tree dstInitKeyword = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.INIT_KEYWORD);
                        if (srcInitKeyword != null && dstInitKeyword != null) {
                            mappingStore.addMapping(srcInitKeyword, dstInitKeyword);
                        }
                        if (initializer1.isStatic() && initializer2.isStatic()) {
                            Tree srcModifier = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.MODIFIER);
                            Tree dstModifier = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.MODIFIER);
                            if (srcModifier != null && dstModifier != null)
                                mappingStore.addMapping(srcModifier, dstModifier);
                            //the static keyword of the class_static_block of JavaScript and TypeScript
                            Tree srcStatic = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.STATIC);
                            Tree dstStatic = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.STATIC);
                            if (srcStatic != null && dstStatic != null)
                                mappingStore.addMapping(srcStatic, dstStatic);
                        }
                        if (initializer1.getJavadoc() != null && initializer2.getJavadoc() != null) {
                            //Javadoc
                            new JavaDocMatcher(optimizationData, initializer1.getJavadoc(), initializer2.getJavadoc(), umlOperationBodyMapper.getJavadocDiff(), LANG1, LANG2)
                                    .match(srcOperationNode, dstOperationNode, mappingStore);
                        }
                    }
                }
            }
        }
        if (srcOperationNode != null && dstOperationNode != null && !srcOperationNode.getType().name.equals(LANG1.ERROR) && !dstOperationNode.getType().name.equals(LANG2.ERROR)) {
            processMethodSignature(srcOperationNode, dstOperationNode, umlOperationBodyMapper, mappingStore);
            if(umlOperationBodyMapper.getOperation1() != null && umlOperationBodyMapper.getOperation2() != null) {
                Tree srcOperationFunctionBody = srcOperationNode.getChild(srcOperationNode.getChildren().size()-1);
                Tree dstOperationFunctionBody = dstOperationNode.getChild(dstOperationNode.getChildren().size()-1);
                Tree srcAffectationKeyword = TreeUtilFunctions.findChildByType(srcOperationFunctionBody, LANG1.AFFECTATION_OPERATOR);
                Tree dstAffectationKeyword = TreeUtilFunctions.findChildByType(dstOperationFunctionBody, LANG2.AFFECTATION_OPERATOR);
                if(srcAffectationKeyword != null && dstAffectationKeyword != null)
                    mappingStore.addMapping(srcAffectationKeyword, dstAffectationKeyword);
            }
            if(umlOperationBodyMapper.getImportListDiff() != null) {
                new ImportMatcher(umlOperationBodyMapper.getImportListDiff(), LANG1, LANG2, optimizationData.getDeferredFlattenings()).match(srcOperationNode, dstOperationNode, mappingStore);
            }
            new BodyMapperMatcher(optimizationData, umlOperationBodyMapper, isPartOfExtractedMethod, LANG1, LANG2).match(srcOperationNode, dstOperationNode, mappingStore);
            processOperationDiff(srcOperationNode, dstOperationNode, umlOperationBodyMapper, mappingStore);
            processMethodParameters(srcOperationNode, dstOperationNode, umlOperationBodyMapper, mappingStore);
            if (refactoringProcessor){
                new RefactoringMatcher(optimizationData, new ArrayList<>(bodyMapper.getRefactoringsAfterPostProcessing()), bodyMapper).
                        matchAndUpdateOptimizationStore(srcTree, dstTree, mappingStore);
            }
            boolean isMovedMethod = !umlOperationBodyMapper.getContainer1().getClassName().equals(umlOperationBodyMapper.getContainer2().getClassName());
            if(PathFileUtils.isCppFile(umlOperationBodyMapper.getContainer1().getLocationInfo().getFilePath()) && PathFileUtils.isCppFile(umlOperationBodyMapper.getContainer2().getLocationInfo().getFilePath()) &&
                    umlOperationBodyMapper.getContainer1().getLocationInfo().getFilePath().equals(umlOperationBodyMapper.getContainer2().getLocationInfo().getFilePath()) && !isMovedMethod) {
                ClassDeclarationMatcher.handleParentNamespace(srcOperationNode, dstOperationNode, mappingStore, LANG1, LANG2);
            }
        }
    }

    public static void processObjectLiteralWithinMethodCall(Tree object1, Tree object2, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        if(object1.getParent().getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) && object2.getParent().getType().name.equals(LANG2.METHOD_INVOCATION_ARGUMENTS)) {
            Tree arguments1 = object1.getParent();
            Tree arguments2 = object2.getParent();
            mappingStore.addMapping(arguments1,arguments2);
            com.github.gumtreediff.utils.Pair<Tree, Tree> openingParen = Helpers.findPairOfType(arguments1,arguments2, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
            if (openingParen != null) {
                mappingStore.addMapping(openingParen.first,openingParen.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> closingParen = Helpers.findPairOfType(arguments1,arguments2, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
            if (closingParen != null) {
                mappingStore.addMapping(closingParen.first,closingParen.second);
            }
            //match first argument if it is not an object
            //Python argument lists have no parentheses and commas
            int first = openingParen != null ? 1 : 0;
            Tree argument1 = arguments1.getChild(first);
            Tree argument2 = arguments2.getChild(first);
            if(!argument1.getType().name.equals(LANG1.OBJECT) && !argument1.getType().name.equals(LANG1.DICTIONARY) &&
                    !argument2.getType().name.equals(LANG2.OBJECT) && !argument2.getType().name.equals(LANG2.DICTIONARY)) {
                mappingStore.addMappingRecursively(argument1, argument2);
                if(arguments1.getChildren().size() > first+1 && arguments2.getChildren().size() > first+1 &&
                        arguments1.getChild(first+1).getType().name.equals(LANG1.COMMA) && arguments2.getChild(first+1).getType().name.equals(LANG2.COMMA))
                    mappingStore.addMapping(arguments1.getChild(first+1), arguments2.getChild(first+1));
            }
            //match the commas and the identical arguments after the object, i.e., _.extend({...}, options) or _.extend({...}, options || {}) (sequelize d2545644)
            if(arguments1.getChildren().size() == arguments2.getChildren().size() && arguments1.getChildren().indexOf(object1) == arguments2.getChildren().indexOf(object2)) {
                for(int i = arguments1.getChildren().indexOf(object1) + 1; i < arguments1.getChildren().size(); i++) {
                    Tree child1 = arguments1.getChild(i);
                    Tree child2 = arguments2.getChild(i);
                    if(child1.getType().name.equals(LANG1.COMMA) && child2.getType().name.equals(LANG2.COMMA)) {
                        mappingStore.addMapping(child1, child2);
                    }
                    else if(TreeUtilFunctions.isIsomorphicTo(child1, child2) && !mappingStore.isSrcMapped(child1) && !mappingStore.isDstMapped(child2)) {
                        mappingStore.addMappingRecursively(child1, child2);
                    }
                }
            }
            Tree call1 = arguments1.getParent();
            Tree call2 = arguments2.getParent();
            if(call1.getType().name.equals(LANG1.METHOD_INVOCATION) && call2.getType().name.equals(LANG2.METHOD_INVOCATION)) {
                mappingStore.addMapping(call1, call2);
                com.github.gumtreediff.utils.Pair<Tree, Tree> memberExpressions = Helpers.findPairOfType(call1, call2, LANG1.MEMBER_EXPRESSION, LANG2.MEMBER_EXPRESSION);
                if (memberExpressions != null) {
                    mappingStore.addMappingRecursively(memberExpressions.first,memberExpressions.second);
                }
                com.github.gumtreediff.utils.Pair<Tree, Tree> identifiers = Helpers.findPairOfType(call1, call2, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
                if (identifiers != null) {
                    mappingStore.addMappingRecursively(identifiers.first,identifiers.second);
                }
                if(call1.getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT) && call2.getParent().getType().name.equals(LANG2.EXPRESSION_STATEMENT)) {
                    mappingStore.addMapping(call1.getParent(), call2.getParent());
                    com.github.gumtreediff.utils.Pair<Tree,Tree> semicolons = Helpers.findPairOfType(call1.getParent(), call2.getParent(),LANG1.SEMICOLON,LANG2.SEMICOLON);
                    if (semicolons != null) {
                        mappingStore.addMapping(semicolons.first, semicolons.second);
                    }
                }
                else if(call1.getParent().getType().name.equals(LANG1.ASSIGNMENT_EXPRESSION) && call2.getParent().getType().name.equals(LANG2.ASSIGNMENT_EXPRESSION)) {
                    Tree assignment1 = call1.getParent();
                    Tree assignment2 = call2.getParent();
                    mappingStore.addMapping(assignment1, assignment2);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> equals = Helpers.findPairOfType(assignment1, assignment2,LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
                    if (equals != null) {
                        mappingStore.addMapping(equals.first, equals.second);
                    }
                    memberExpressions = Helpers.findPairOfType(assignment1, assignment2, LANG1.MEMBER_EXPRESSION, LANG2.MEMBER_EXPRESSION);
                    if (memberExpressions != null) {
                        mappingStore.addMappingRecursively(memberExpressions.first,memberExpressions.second);
                    }
                    identifiers = Helpers.findPairOfType(assignment1, assignment2, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
                    if (identifiers != null) {
                        mappingStore.addMappingRecursively(identifiers.first,identifiers.second);
                    }
                    if(assignment1.getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT) && assignment2.getParent().getType().name.equals(LANG2.EXPRESSION_STATEMENT)) {
                        mappingStore.addMapping(assignment1.getParent(), assignment2.getParent());
                        com.github.gumtreediff.utils.Pair<Tree,Tree> semicolons = Helpers.findPairOfType(assignment1.getParent(), assignment2.getParent(),LANG1.SEMICOLON,LANG2.SEMICOLON);
                        if (semicolons != null) {
                            mappingStore.addMapping(semicolons.first, semicolons.second);
                        }
                    }
                }
                else if(call1.getParent().getType().name.equals(LANG1.VARIABLE_DECLARATOR) && call2.getParent().getType().name.equals(LANG2.VARIABLE_DECLARATOR)) {
                    Tree declarator1 = call1.getParent();
                    Tree declarator2 = call2.getParent();
                    mappingStore.addMapping(call1.getParent(), call2.getParent());
                    identifiers = Helpers.findPairOfType(call1.getParent(), call2.getParent(),LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first, identifiers.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> equals = Helpers.findPairOfType(call1.getParent(), call2.getParent(),LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
                    if (equals != null) {
                        mappingStore.addMapping(equals.first, equals.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> typeAnnotations = Helpers.findPairOfType(call1.getParent(), call2.getParent(),LANG1.TYPE_ANNOTATION,LANG2.TYPE_ANNOTATION);
                    if(typeAnnotations != null) {
                        mappingStore.addMappingRecursively(typeAnnotations.first, typeAnnotations.second);
                    }
                    //the declaration with its keyword, i.e., var x = f({...}); or const CollectionModel = AmpersandModel.extend(..., {...});
                    if(isVariableDeclaration(declarator1.getParent(), LANG1) && isVariableDeclaration(declarator2.getParent(), LANG2)) {
                        mappingStore.addMapping(declarator1.getParent(), declarator2.getParent());
                        Tree keyword1 = declarator1.getParent().getChild(0);
                        Tree keyword2 = declarator2.getParent().getChild(0);
                        if(isDeclarationKeyword(keyword1, LANG1) && isDeclarationKeyword(keyword2, LANG2)) {
                            mappingStore.addMapping(keyword1, keyword2);
                        }
                        com.github.gumtreediff.utils.Pair<Tree,Tree> semicolons = Helpers.findPairOfType(declarator1.getParent(),declarator2.getParent(),LANG1.SEMICOLON,LANG2.SEMICOLON);
                        if(semicolons != null) {
                            mappingStore.addMapping(semicolons.first, semicolons.second);
                        }
                    }
                }
            }
        }
        else if(object1.getParent().getType().name.equals(LANG1.ASSIGNMENT_EXPRESSION) && object2.getParent().getType().name.equals(LANG2.EXPORT_STATEMENT)) {
            Tree assignment1 = object1.getParent();
            Tree export2 = object2.getParent();
            if(assignment1.getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT)) {
                int index = assignment1.getParent().getChildPosition(assignment1);
                assignment1.getParent().getChildren().remove(index);
                assignment1.getParent().addChild(object1);
                mappingStore.addMapping(assignment1.getParent(), export2);
            }
        }
        else if(object1.getParent().getType().name.equals(LANG1.ASSIGNMENT_EXPRESSION) && object2.getParent().getType().name.equals(LANG2.ASSIGNMENT_EXPRESSION)) {
            Tree assignment1 = object1.getParent();
            Tree assignment2 = object2.getParent();
            mappingStore.addMapping(assignment1, assignment2);
            com.github.gumtreediff.utils.Pair<Tree,Tree> equals = Helpers.findPairOfType(assignment1, assignment2,LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
            if (equals != null) {
                mappingStore.addMapping(equals.first, equals.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> memberExpressions = Helpers.findPairOfType(assignment1, assignment2, LANG1.MEMBER_EXPRESSION, LANG2.MEMBER_EXPRESSION);
            if (memberExpressions != null) {
                mappingStore.addMappingRecursively(memberExpressions.first,memberExpressions.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> identifiers = Helpers.findPairOfType(assignment1, assignment2, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
            if (identifiers != null) {
                mappingStore.addMappingRecursively(identifiers.first,identifiers.second);
            }
            if(assignment1.getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT) && assignment2.getParent().getType().name.equals(LANG2.EXPRESSION_STATEMENT)) {
                mappingStore.addMapping(assignment1.getParent(), assignment2.getParent());
                com.github.gumtreediff.utils.Pair<Tree,Tree> semicolons = Helpers.findPairOfType(assignment1.getParent(), assignment2.getParent(),LANG1.SEMICOLON,LANG2.SEMICOLON);
                if (semicolons != null) {
                    mappingStore.addMapping(semicolons.first, semicolons.second);
                }
            }
        }
        else if(object1.getParent().getType().name.equals(LANG1.ASSIGNMENT_EXPRESSION) && object2.getParent().getType().name.equals(LANG2.METHOD_INVOCATION_ARGUMENTS) &&
                object2.getParent().getParent() != null && object2.getParent().getParent().getType().name.equals(LANG2.METHOD_INVOCATION) &&
                propertyNamePassedAsArgument(object1.getParent(), object2.getParent(), LANG1, LANG2)) {
            alignAssignmentWithSetterCall(object1, object2, mappingStore, LANG1, LANG2);
        }
        else if(object1.getParent().getType().name.equals(LANG1.PAIR) && object2.getParent().getType().name.equals(LANG2.PAIR)) {
            Tree pair1 = object1.getParent();
            Tree pair2 = object2.getParent();
            mappingStore.addMapping(pair1, pair2);
            com.github.gumtreediff.utils.Pair<Tree,Tree> colons = Helpers.findPairOfType(pair1, pair2,LANG1.COLON,LANG2.COLON);
            if (colons != null) {
                mappingStore.addMapping(colons.first, colons.second);
            }
            com.github.gumtreediff.utils.Pair<Tree,Tree> property_identifiers = Helpers.findPairOfType(pair1, pair2,LANG1.PROPERTY_IDENTIFIER,LANG2.PROPERTY_IDENTIFIER);
            if (property_identifiers != null) {
                mappingStore.addMapping(property_identifiers.first, property_identifiers.second);
            }
        }
    }

    //the declaration containing the declarator of a C++ function declaration, or the operation node itself, i.e., the field_declaration of static int f();
    private static Tree declarationOfDeclarator(Tree operationNode, Constants LANG) {
        Tree node = operationNode;
        while (LANG.isDeclarator(node.getType().name) && node.getParent() != null)
            node = node.getParent();
        return node;
    }

    //the dependency array of a React hook, i.e., [setLoaded, refresh] -> [setLoaded, refresh, onWeekSaved], where elements with the same name are mapped,
    //and elements with different names only position by position in arrays of the same length, when neither name occurs elsewhere in the other array
    private void matchDependencyArray(Tree array1, Tree array2, ExtendedMultiMappingStore mappingStore) {
        mappingStore.addMapping(array1, array2);
        List<Tree> elements1 = new ArrayList<>();
        List<Tree> elements2 = new ArrayList<>();
        for (Tree child : array1.getChildren()) {
            String type = child.getType().name;
            if (type.equals(LANG1.OPENING_SQUARE_BRACKET) || type.equals(LANG1.CLOSING_SQUARE_BRACKET)) {
                Tree bracket = TreeUtilFunctions.findChildByType(array2, type);
                if (bracket != null)
                    mappingStore.addMapping(child, bracket);
            }
            else if (!type.equals(LANG1.COMMA))
                elements1.add(child);
        }
        for (Tree child : array2.getChildren()) {
            String type = child.getType().name;
            if (!type.equals(LANG2.OPENING_SQUARE_BRACKET) && !type.equals(LANG2.CLOSING_SQUARE_BRACKET) && !type.equals(LANG2.COMMA))
                elements2.add(child);
        }
        Tree[] partners = new Tree[elements1.size()];
        Set<Tree> matched2 = new HashSet<>();
        for (int i = 0; i < elements1.size(); i++) {
            for (Tree element2 : elements2) {
                if (!matched2.contains(element2) && TreeUtilFunctions.isIsomorphicTo(elements1.get(i), element2)) {
                    partners[i] = element2;
                    matched2.add(element2);
                    break;
                }
            }
        }
        if (elements1.size() == elements2.size()) {
            for (int i = 0; i < elements1.size(); i++) {
                Tree element1 = elements1.get(i);
                Tree element2 = elements2.get(i);
                if (partners[i] == null && !matched2.contains(element2) &&
                        elements2.stream().noneMatch(e -> TreeUtilFunctions.isIsomorphicTo(element1, e)) &&
                        elements1.stream().noneMatch(e -> TreeUtilFunctions.isIsomorphicTo(e, element2))) {
                    partners[i] = element2;
                    matched2.add(element2);
                }
            }
        }
        for (int i = 0; i < elements1.size(); i++) {
            Tree element1 = elements1.get(i);
            Tree element2 = partners[i];
            if (element2 == null)
                continue;
            if (TreeUtilFunctions.hasSameType(element1, element2))
                mappingStore.addMappingRecursively(element1, element2);
            else
                new LeafMatcher(LANG1, LANG2).match(element1, element2, mappingStore);
            //the comma following the element
            int index1 = array1.getChildPosition(element1);
            int index2 = array2.getChildPosition(element2);
            if (index1 + 1 < array1.getChildren().size() && array1.getChild(index1 + 1).getType().name.equals(LANG1.COMMA) &&
                    index2 + 1 < array2.getChildren().size() && array2.getChild(index2 + 1).getType().name.equals(LANG2.COMMA))
                mappingStore.addMapping(array1.getChild(index1 + 1), array2.getChild(index2 + 1));
        }
    }

    //the separators of the Python keyword-only and positional-only parameters are not parameters, i.e., def f(a, /, b, *, c)
    //the self and cls parameters of Python methods, which the model does not keep as parameters, in the signature of decorated methods too,
    //also with a type annotation, i.e., @property def story_check_stale_minutes(self), @classmethod def f(cls), def f(self: Path)
    private void matchSelfParameters(Tree srcParameters, Tree dstParameters, ExtendedMultiMappingStore mappingStore) {
        if(srcParameters.getChildren().size() > 0 && dstParameters.getChildren().size() > 0) {
            Tree firstParam1 = srcParameters.getChild(0);
            Tree firstParam2 = dstParameters.getChild(0);
            String name1 = receiverName(firstParam1, LANG1);
            if(name1 != null && name1.equals(receiverName(firstParam2, LANG2))) {
                if(firstParam1.isIsoStructuralTo(firstParam2))
                    mappingStore.addMappingRecursively(firstParam1,firstParam2);
                else if(firstParam1.getType().name.equals(LANG1.TYPED_PARAMETER) && firstParam2.getType().name.equals(LANG2.TYPED_PARAMETER))
                    new LeafMatcher(LANG1, LANG2).match(firstParam1,firstParam2,mappingStore);
            }
        }
    }

    //the name of a self or cls parameter, bare or with a type annotation
    private static String receiverName(Tree parameter, Constants LANG) {
        Tree name = parameter.getType().name.equals(LANG.TYPED_PARAMETER) && parameter.getChildren().size() > 0 ? parameter.getChild(0) : parameter;
        if(name.getType().name.equals(LANG.SIMPLE_NAME) && (name.getLabel().equals(LANG.SELF) || name.getLabel().equals(LANG.CLS)))
            return name.getLabel();
        return null;
    }

    private void matchParameterSeparators(Tree srcParameters, Tree dstParameters, ExtendedMultiMappingStore mappingStore) {
        com.github.gumtreediff.utils.Pair<Tree,Tree> keywordSeparators = Helpers.findPairOfType(srcParameters, dstParameters, LANG1.KEYWORD_SEPARATOR, LANG2.KEYWORD_SEPARATOR);
        if (keywordSeparators != null) {
            mappingStore.addMappingRecursively(keywordSeparators.first, keywordSeparators.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> positionalSeparators = Helpers.findPairOfType(srcParameters, dstParameters, LANG1.POSITIONAL_SEPARATOR, LANG2.POSITIONAL_SEPARATOR);
        if (positionalSeparators != null) {
            mappingStore.addMappingRecursively(positionalSeparators.first, positionalSeparators.second);
        }
    }

    //the assignment of a function to a property and the field initialized with the function, i.e., C.prototype.f = function() {...}; -> private f = () => {...};
    private void matchAssignmentAndField(Tree assignment1, Tree name1, Tree field2, ExtendedMultiMappingStore mappingStore) {
        mappingStore.addMapping(assignment1, field2);
        Tree name2 = TreeUtilFunctions.findChildByType(field2, LANG2.PROPERTY_IDENTIFIER);
        if (name2 != null) {
            mappingStore.addMapping(name1, name2);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> equals = Helpers.findPairOfType(assignment1, field2, LANG1.EQUAL_OPERATOR, LANG2.EQUAL_OPERATOR);
        if (equals != null) {
            mappingStore.addMapping(equals.first, equals.second);
        }
        //the semicolon ending the assignment statement, and the semicolon following the field
        Tree statement1 = assignment1.getParent();
        int index2 = field2.getParent().getChildPosition(field2);
        if (statement1 != null && statement1.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && field2.getParent().getChildren().size() > index2+1) {
            Tree semicolon1 = TreeUtilFunctions.findChildByType(statement1, LANG1.SEMICOLON);
            Tree next2 = field2.getParent().getChild(index2+1);
            if (semicolon1 != null && next2.getType().name.equals(LANG2.SEMICOLON)) {
                mappingStore.addMapping(semicolon1, next2);
            }
        }
    }

    //the property a function expression is assigned to, i.e., isBlocked in DeviceInfo.prototype.isBlocked = function() {...},
    //or the variable, i.e., validateIncludedElement in validateIncludedElement = function(include, tableNames, options) {...} (sequelize d2545644)
    private static Tree assignedPropertyName(Tree functionExpression, Constants LANG) {
        Tree assignment = functionExpression.getParent();
        //the method of an object literal given to the prototype of an ES5 class, i.e., getId in utils.extend(MatrixEvent.prototype, { getId: function() {...} }) (matrix-js-sdk 17dc1bda)
        if (assignment != null && assignment.getType().name.equals(LANG.PAIR)) {
            Tree key = assignment.getChild(0);
            return key.getType().name.equals(LANG.PROPERTY_IDENTIFIER) ? key : null;
        }
        if (assignment == null || !assignment.getType().name.equals(LANG.ASSIGNMENT_EXPRESSION))
            return null;
        Tree target = assignment.getChild(0);
        if (target.getType().name.equals(LANG.SIMPLE_NAME))
            return target;
        if (!target.getType().name.equals(LANG.MEMBER_EXPRESSION))
            return null;
        Tree property = target.getChild(target.getChildren().size()-1);
        return property.getType().name.equals(LANG.PROPERTY_IDENTIFIER) ? property : null;
    }

    //the identical computed keys of the object literal members, i.e., [Symbol.iterator]: function* () {...}
    private void matchComputedPropertyNames(Tree pair1, Tree pair2, ExtendedMultiMappingStore mappingStore) {
        com.github.gumtreediff.utils.Pair<Tree,Tree> computedNames = Helpers.findPairOfType(pair1,pair2,LANG1.COMPUTED_PROPERTY_NAME,LANG2.COMPUTED_PROPERTY_NAME);
        if (computedNames != null && TreeUtilFunctions.isIsomorphicTo(computedNames.first, computedNames.second)) {
            mappingStore.addMappingRecursively(computedNames.first, computedNames.second);
        }
    }

    //the names of C# methods, which are the identifiers before the parameter lists, as the return type before them can be an identifier too, i.e., Task in public Task RunAsync()
    private com.github.gumtreediff.utils.Pair<Tree,Tree> csharpNames(Tree srcOperationNode, Tree dstOperationNode) {
        Tree name1 = csharpName(srcOperationNode, LANG1);
        Tree name2 = csharpName(dstOperationNode, LANG2);
        return name1 != null && name2 != null ? new com.github.gumtreediff.utils.Pair<>(name1, name2) : null;
    }

    private static Tree csharpName(Tree operationNode, Constants LANG) {
        //the name of a property whose getter is the operation, i.e., Settings of internal SeederSettings Settings => ...; from GetSettings(this SeederContext context) => ...;
        Tree propertyName = nameOfProperty(operationNode, LANG);
        if (propertyName != null)
            return propertyName;
        List<Tree> children = operationNode.getChildren();
        for (int i = 1; i < children.size(); i++) {
            String type = children.get(i).getType().name;
            if ((type.equals(LANG.PARAMETER_LIST) || type.equals(LANG.TYPE_PARAMETER_LIST)) && children.get(i - 1).getType().name.equals(LANG.SIMPLE_NAME)) {
                return children.get(i - 1);
            }
        }
        return null;
    }

    private void processMethodSignature(Tree srcOperationNode, Tree dstOperationNode, UMLOperationBodyMapper umlOperationBodyMapper, ExtendedMultiMappingStore mappingStore) {
        if (srcOperationNode == null || dstOperationNode == null) return;
        com.github.gumtreediff.utils.Pair<Tree,Tree> matched = LANG1.isCSharp() && LANG2.isCSharp() ?
                csharpNames(srcOperationNode, dstOperationNode) :
                Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
        if (matched != null) {
            if(matched.first.getChildren().size() > 0 && matched.second.getChildren().size() > 0) {
                mappingStore.addMappingRecursively(matched.first,matched.second);
            }
            else {
                mappingStore.addMapping(matched.first,matched.second);
            }
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> arrows = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ARROW_PYTHON,LANG2.ARROW_PYTHON);
        if (arrows != null) {
            mappingStore.addMapping(arrows.first, arrows.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> types = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.TYPE,LANG2.TYPE);
        if (types != null) {
            mappingStore.addMappingRecursively(types.first, types.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> typeIdentifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
        if (typeIdentifiers != null) {
            mappingStore.addMappingRecursively(typeIdentifiers.first, typeIdentifiers.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> struct_specifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.STRUCT_SPECIFIER,LANG2.STRUCT_SPECIFIER);
        if (struct_specifiers != null) {
            mappingStore.addMappingRecursively(struct_specifiers.first, struct_specifiers.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
        if (matched != null) {
            mappingStore.addMappingRecursively(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode, LANG1.DEPENDENT_TYPE, LANG2.DEPENDENT_TYPE);
        if (matched != null) {
            mappingStore.addMappingRecursively(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.IMPORT_STAR,LANG2.IMPORT_STAR);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.BLOCK,LANG2.BLOCK);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.OPERATOR_CAST,LANG2.OPERATOR_CAST);
        if (matched != null) {
            mappingStore.addMappingRecursively(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.COMPOUND_STATEMENT,LANG2.COMPOUND_STATEMENT);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(matched.first,matched.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
            if (opening != null) {
                mappingStore.addMapping(opening.first,opening.second);
            }
            com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(matched.first,matched.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
            if (closing != null) {
                mappingStore.addMapping(closing.first,closing.second);
            }
        }
        if(umlOperationBodyMapper.getOperation1() != null && umlOperationBodyMapper.getOperation2() != null && umlOperationBodyMapper.getOperation1().hasDefaultClause() && umlOperationBodyMapper.getOperation2().hasDefaultClause()) {
            matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.DEFAULT_METHOD_CLAUSE,LANG2.DEFAULT_METHOD_CLAUSE);
            if (matched != null) {
                mappingStore.addMappingRecursively(matched.first,matched.second);
            }
        }
        if(umlOperationBodyMapper.getOperation1() != null && umlOperationBodyMapper.getOperation2() != null && umlOperationBodyMapper.getOperation1().hasDeleteClause() && umlOperationBodyMapper.getOperation2().hasDeleteClause()) {
            matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.DELETE_METHOD_CLAUSE,LANG2.DELETE_METHOD_CLAUSE);
            if (matched != null) {
                mappingStore.addMappingRecursively(matched.first,matched.second);
            }
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.POINTER_DECLARATOR,LANG2.POINTER_DECLARATOR);
        //the nested pointer declarators of a return type with several pointers, i.e., struct queue_info ***find(int priority)
        while (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            processTreesContainingFunctionDeclarators(matched.first,matched.second, mappingStore);
            matched = Helpers.findPairOfType(matched.first,matched.second,LANG1.POINTER_DECLARATOR,LANG2.POINTER_DECLARATOR);
        }
        if(srcOperationNode.getType().name.equals(LANG1.REFERENCE_DECLARATOR) && dstOperationNode.getType().name.equals(LANG2.FUNCTION_DECLARATOR)) {
            mappingStore.addMapping(srcOperationNode, dstOperationNode);
            Tree functionDeclarator1 = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.FUNCTION_DECLARATOR);
            if(functionDeclarator1 != null) {
                processFunctionDeclarators(functionDeclarator1, dstOperationNode, mappingStore);
            }
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> placeholder_type_specifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode, LANG1.PLACEHOLDER_TYPE_SPECIFIER, LANG2.PLACEHOLDER_TYPE_SPECIFIER);
        if (placeholder_type_specifiers != null) {
            mappingStore.addMappingRecursively(placeholder_type_specifiers.first,placeholder_type_specifiers.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> qualified_identifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
        if (qualified_identifiers != null) {
            mappingStore.addMappingRecursively(qualified_identifiers.first,qualified_identifiers.second);
        }
        processTreesContainingFunctionDeclarators(srcOperationNode, dstOperationNode, mappingStore);
        if(srcOperationNode.getType().name.equals(LANG1.FUNCTION_DECLARATOR) && dstOperationNode.getType().name.equals(LANG2.FUNCTION_DECLARATOR)) {
            processFunctionDeclarators(srcOperationNode, dstOperationNode, mappingStore);
        }
        if(srcOperationNode.getType().name.equals(LANG1.FRIEND_DECLARATION) && dstOperationNode.getType().name.equals(LANG2.FRIEND_DECLARATION)) {
            com.github.gumtreediff.utils.Pair<Tree,Tree> definitions = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.METHOD_DECLARATION,LANG2.METHOD_DECLARATION);
            if(definitions != null) {
                mappingStore.addMapping(definitions.first, definitions.second);
                processMethodSignature(definitions.first, definitions.second, umlOperationBodyMapper, mappingStore);
            }
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.CLASS_BLOCK,LANG2.CLASS_BLOCK);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.FUNCTION_BODY,LANG2.FUNCTION_BODY);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            //a body having only comments has no statements to map its statements node, i.e., override suspend fun refreshTasks() { // NO-OP } (architecture-samples a3d0c076)
            BodyMapperMatcher.matchEmptyStatements(matched.first, matched.second, mappingStore, LANG1, LANG2);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.STATEMENT_BLOCK,LANG2.STATEMENT_BLOCK);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(matched.first,matched.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
            if (opening != null) {
                mappingStore.addMapping(opening.first,opening.second);
            }
            com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(matched.first,matched.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
            if (closing != null) {
                mappingStore.addMapping(closing.first,closing.second);
            }
        }
        //handle C++ case where the body is try statement
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.TRY_STATEMENT,LANG2.TRY_STATEMENT);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            BodyMapperMatcher.matchBlocks(matched.first, matched.second, mappingStore, LANG1, LANG2);
        }
        if(Constants.isCrossLanguage(LANG1, LANG2)) {
            JavaToKotlinMigration.handleFunctionBodyMapping(mappingStore, srcOperationNode, dstOperationNode, LANG1, LANG2);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.FUNCTION_KEYWORD,LANG2.FUNCTION_KEYWORD);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.VIRTUAL_KEYWORD,LANG2.VIRTUAL_KEYWORD);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.FUNCTION,LANG2.FUNCTION);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.CONSTRUCTOR_KEYWORD,LANG2.CONSTRUCTOR_KEYWORD);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.FUNCTION_PARAMETERS,LANG2.FUNCTION_PARAMETERS);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PARAMETERS,LANG2.PARAMETERS);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            matchParameterSeparators(matched.first, matched.second, mappingStore);
            matchSelfParameters(matched.first, matched.second, mappingStore);
            //the Rust receiver, i.e., &mut self
            Helpers.matchChildrenOfTypes(matched.first, matched.second, LANG1, LANG2, mappingStore, LANG1.SELF_PARAMETER);
        }
        //i.e., async and where F: Future in async fn run<F>(future: F) where F: Future
        if (LANG1.isRust() && LANG2.isRust())
            Helpers.matchChildrenOfTypes(srcOperationNode, dstOperationNode, LANG1, LANG2, mappingStore, LANG1.FUNCTION_MODIFIERS, LANG1.WHERE_CLAUSE);
        //the C# parameter list is a child of the declaration, i.e., (int x) in void F(int x)
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PARAMETER_LIST,LANG2.PARAMETER_LIST);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(matched.first,matched.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
            if (opening != null) {
                mappingStore.addMapping(opening.first,opening.second);
            }
            com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(matched.first,matched.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
            if (closing != null) {
                mappingStore.addMapping(closing.first,closing.second);
            }
        }
        //the C# type parameters, i.e., <T> in void F<T>(T x)
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.TYPE_PARAMETER_LIST,LANG2.TYPE_PARAMETER_LIST);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(matched.first,matched.second, LANG1.OPENING_TAG, LANG2.OPENING_TAG);
            if (opening != null) {
                mappingStore.addMapping(opening.first,opening.second);
            }
            com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(matched.first,matched.second, LANG1.CLOSING_TAG, LANG2.CLOSING_TAG);
            if (closing != null) {
                mappingStore.addMapping(closing.first,closing.second);
            }
        }
        //the C# expression body, i.e., => _name; in string GetName() => _name;
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.ARROW_EXPRESSION_CLAUSE,LANG2.ARROW_EXPRESSION_CLAUSE);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            com.github.gumtreediff.utils.Pair<Tree,Tree> arrowTokens = Helpers.findPairOfType(matched.first,matched.second, LANG1.ARROW_TOKEN, LANG2.ARROW_TOKEN);
            if (arrowTokens != null) {
                mappingStore.addMapping(arrowTokens.first,arrowTokens.second);
            }
        }
        //the semicolon ending a C# declaration without a block, i.e., ; of protected abstract void Restart(); and string GetName() => _name;
        if (srcOperationNode.getType().name.equals(LANG1.METHOD_DECLARATION) && dstOperationNode.getType().name.equals(LANG2.METHOD_DECLARATION)) {
            matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode, LANG1.SEMICOLON, LANG2.SEMICOLON);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.FORMAL_PARAMETERS,LANG2.FORMAL_PARAMETERS);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
            com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(matched.first,matched.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
            if (opening != null) {
                mappingStore.addMapping(opening.first,opening.second);
            }
            com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(matched.first,matched.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
            if (closing != null) {
                mappingStore.addMapping(closing.first,closing.second);
            }
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.MODIFIERS,LANG2.MODIFIERS);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode, LANG1.ASYNC_KEYWORD, LANG2.ASYNC_KEYWORD);
        if(matched != null) {
            mappingStore.addMapping(matched.first, matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode, LANG1.STATIC, LANG2.STATIC);
        if(matched != null) {
            mappingStore.addMapping(matched.first, matched.second);
        }
        List<Tree> trees1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcOperationNode, LANG1.TYPE_QUALIFIER);
        List<Tree> trees2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstOperationNode, LANG2.TYPE_QUALIFIER);
        if(trees1.size() == trees2.size()) {
            for(int i=0; i<trees1.size(); i++) {
                mappingStore.addMappingRecursively(trees1.get(i), trees2.get(i));
            }
        }

        if (umlOperationBodyMapper.getOperation1() != null && umlOperationBodyMapper.getOperation2() != null) {
            //the specifiers of a C++ function declaration are siblings of its declarator, i.e., static in static int f();
            Tree srcModifiersOwner = declarationOfDeclarator(srcOperationNode, LANG1);
            Tree dstModifiersOwner = declarationOfDeclarator(dstOperationNode, LANG2);
            if (srcModifiersOwner != srcOperationNode && dstModifiersOwner != dstOperationNode) {
                List<Tree> qualifiers1 = TreeUtilFunctions.findChildrenByType(srcModifiersOwner, LANG1.TYPE_QUALIFIER);
                List<Tree> qualifiers2 = TreeUtilFunctions.findChildrenByType(dstModifiersOwner, LANG2.TYPE_QUALIFIER);
                if (qualifiers1.size() == qualifiers2.size()) {
                    for (int i = 0; i < qualifiers1.size(); i++)
                        if (qualifiers1.get(i).isIsoStructuralTo(qualifiers2.get(i)))
                            mappingStore.addMappingRecursively(qualifiers1.get(i), qualifiers2.get(i));
                }
            }
            if (umlOperationBodyMapper.getOperation1().isStatic() && umlOperationBodyMapper.getOperation2().isStatic())
                new SameModifierMatcher(LANG1, LANG2, LANG1.STATIC).match(srcModifiersOwner,dstModifiersOwner,mappingStore);
            if (umlOperationBodyMapper.getOperation1().isFinal() && umlOperationBodyMapper.getOperation2().isFinal())
                new SameModifierMatcher(LANG1, LANG2, LANG1.FINAL).match(srcModifiersOwner,dstModifiersOwner,mappingStore);
            if (umlOperationBodyMapper.getOperation1().isAbstract() && umlOperationBodyMapper.getOperation2().isAbstract())
                new SameModifierMatcher(LANG1, LANG2, LANG1.ABSTRACT).match(srcModifiersOwner,dstModifiersOwner,mappingStore);
            if (umlOperationBodyMapper.getOperation1().isSynchronized() && umlOperationBodyMapper.getOperation2().isSynchronized())
                new SameModifierMatcher(LANG1, LANG2, LANG1.SYNCHRONIZED).match(srcModifiersOwner,dstModifiersOwner,mappingStore);
            if (umlOperationBodyMapper.getOperation1().isSynchronized() && Constants.isCrossLanguage(LANG1, LANG2))
                JavaToKotlinMigration.handleSynchronizedMapping(mappingStore, srcOperationNode, dstOperationNode, LANG1, LANG2);
            if (Constants.isCrossLanguage(LANG1, LANG2)) {
                JavaToKotlinMigration.handleOverrideMapping(mappingStore, srcOperationNode, dstOperationNode, LANG1, LANG2);
                JavaToKotlinMigration.handleThrowsMapping(mappingStore, srcOperationNode, dstOperationNode, LANG1, LANG2);
            }
            if (umlOperationBodyMapper.getOperation1().isNative() && umlOperationBodyMapper.getOperation2().isNative())
                new SameModifierMatcher(LANG1, LANG2, LANG1.NATIVE).match(srcModifiersOwner,dstModifiersOwner,mappingStore);
            if (umlOperationBodyMapper.getOperation1().isDefault() && umlOperationBodyMapper.getOperation2().isDefault())
                new SameModifierMatcher(LANG1, LANG2, LANG1.DEFAULT).match(srcModifiersOwner,dstModifiersOwner,mappingStore);
            if (umlOperationBodyMapper.getOperation1().isStrictfp() && umlOperationBodyMapper.getOperation2().isStrictfp())
                new SameModifierMatcher(LANG1, LANG2, LANG1.STRICTFP).match(srcModifiersOwner,dstModifiersOwner,mappingStore);
            if (umlOperationBodyMapper.getOperation1().isInline() && umlOperationBodyMapper.getOperation2().isInline())
                new SameModifierMatcher(LANG1, LANG2, LANG1.INLINE).match(srcModifiersOwner,dstModifiersOwner,mappingStore);
            new SameModifierMatcher(LANG1, LANG2, LANG1.OVERRIDE).match(srcOperationNode,dstOperationNode,mappingStore);
            //the TypeScript override modifiers, i.e., override get itemTypes() (pf2e 9f1447ab)
            com.github.gumtreediff.utils.Pair<Tree,Tree> overrideModifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.OVERRIDE_MODIFIER,LANG2.OVERRIDE_MODIFIER);
            if (overrideModifiers != null) {
                mappingStore.addMappingRecursively(overrideModifiers.first, overrideModifiers.second);
            }
            //the get and set keywords of the TypeScript accessor signatures, i.e., get sheet(): ActorSheetPF2e<this>; in an interface (pf2e 4a785a63)
            for (String keyword : new String[] {LANG1.GET_KEYWORD, LANG1.SET_KEYWORD}) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> keywords = Helpers.findPairOfType(srcOperationNode,dstOperationNode,keyword,keyword);
                if (keywords != null) {
                    mappingStore.addMapping(keywords.first, keywords.second);
                }
            }
            new SameModifierMatcher(LANG1, LANG2, LANG1.SUSPEND).match(srcOperationNode,dstOperationNode,mappingStore);
            new SameModifierMatcher(LANG1, LANG2, LANG1.OPEN).match(srcOperationNode,dstOperationNode,mappingStore);
            new SameModifierMatcher(LANG1, LANG2, LANG1.OPERATOR).match(srcOperationNode,dstOperationNode,mappingStore);
            new SameModifierMatcher(LANG1, LANG2, LANG1.INTERNAL).match(srcOperationNode,dstOperationNode,mappingStore);
            new SameModifierMatcher(LANG1, LANG2, LANG1.INFIX).match(srcOperationNode,dstOperationNode,mappingStore);
            //the C# modifiers, i.e., async and virtual in public async virtual Task F()
            new SameModifierMatcher(LANG1, LANG2, LANG1.ASYNC_KEYWORD).match(srcOperationNode,dstOperationNode,mappingStore);
            new SameModifierMatcher(LANG1, LANG2, LANG1.VIRTUAL_KEYWORD).match(srcOperationNode,dstOperationNode,mappingStore);
            String v1 = umlOperationBodyMapper.getOperation1().getVisibility().toString();
            String v2 = umlOperationBodyMapper.getOperation2().getVisibility().toString();
            Tree tree1 = TreeUtilFunctions.findVisibility(srcOperationNode, v1, LANG1);
            Tree tree2 = TreeUtilFunctions.findVisibility(dstOperationNode, v2, LANG2);
            if (tree1 != null && tree2 != null) {
                if(Constants.isCrossLanguage(LANG1, LANG2)) {
                    JavaToKotlinMigration.handleModifierMapping(mappingStore, tree1, tree2, LANG1, LANG2);
                }
                else {
                    mappingStore.addMappingRecursively(tree1,tree2);
                }
            }
        }
    }

    //the template declarations around the declarations of two operations, with their keywords and parameters, at every level,
    //i.e., template <typename T> and template <typename U> of the member template template <typename T> template <typename U> Matcher<T>::Matcher(U) defined outside its class template
    private void matchTemplateDeclarations(Tree parent1, Tree parent2, ExtendedMultiMappingStore mappingStore) {
        while(parent1 != null && parent1.getType().name.equals(LANG1.TEMPLATE_DECLARATION) &&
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
            //the requires clause after the template parameters, i.e., requires C<T> in template<typename T> requires C<T> int f(T t);
            com.github.gumtreediff.utils.Pair<Tree, Tree> requiresClauses = Helpers.findPairOfType(parent1, parent2,LANG1.REQUIRES_CLAUSE,LANG2.REQUIRES_CLAUSE);
            if (requiresClauses != null) {
                mappingStore.addMappingRecursively(requiresClauses.first,requiresClauses.second);
            }
            parent1 = parent1.getParent();
            parent2 = parent2.getParent();
        }
    }

    private void processTreesContainingFunctionDeclarators(Tree srcOperationNode, Tree dstOperationNode, ExtendedMultiMappingStore mappingStore) {
        Tree parent1 = srcOperationNode.getParent();
        Tree parent2 = dstOperationNode.getParent();
        matchTemplateDeclarations(parent1, parent2, mappingStore);
        List<Tree> trees1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcOperationNode, LANG1.STORAGE_CLASS_SPECIFIER);
        List<Tree> trees2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstOperationNode, LANG2.STORAGE_CLASS_SPECIFIER);
        if(trees1.size() == trees2.size()) {
            for(int i=0; i<trees1.size(); i++) {
                mappingStore.addMappingRecursively(trees1.get(i), trees2.get(i));
            }
        }
        com.github.gumtreediff.utils.Pair<Tree, Tree> matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.FUNCTION_DECLARATOR,LANG2.FUNCTION_DECLARATOR);
        if (matched != null) {
            processFunctionDeclarators(matched.first, matched.second, mappingStore);
        }
        com.github.gumtreediff.utils.Pair<Tree, Tree> referenceDeclarators = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.REFERENCE_DECLARATOR,LANG2.REFERENCE_DECLARATOR);
        if (referenceDeclarators != null) {
            mappingStore.addMapping(referenceDeclarators.first,referenceDeclarators.second);
            matched = Helpers.findPairOfType(referenceDeclarators.first,referenceDeclarators.second,LANG1.REFERENCE,LANG2.REFERENCE);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            matched = Helpers.findPairOfType(referenceDeclarators.first,referenceDeclarators.second,LANG1.FUNCTION_DECLARATOR,LANG2.FUNCTION_DECLARATOR);
            if (matched != null) {
                processFunctionDeclarators(matched.first, matched.second, mappingStore);
            }
        }
        Tree t1 = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.REFERENCE_DECLARATOR);
        Tree t2 = TreeUtilFunctions.findChildByType(dstOperationNode, LANG1.FUNCTION_DECLARATOR);
        if(t1 != null && t2 != null) {
            mappingStore.addMapping(t1, t2);
            Tree functionDeclarator1 = TreeUtilFunctions.findChildByType(t1, LANG1.FUNCTION_DECLARATOR);
            if(functionDeclarator1 != null) {
                processFunctionDeclarators(functionDeclarator1, t2, mappingStore);
            }
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.POINTER,LANG2.POINTER);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.FIELD_INITIALIZER_LIST,LANG2.FIELD_INITIALIZER_LIST);
        if (matched != null) {
            if(matched.first.getChildren().size() == matched.second.getChildren().size()) {
                mappingStore.addMappingRecursively(matched.first,matched.second);
            }
            else {
                mappingStore.addMapping(matched.first,matched.second);
                com.github.gumtreediff.utils.Pair<Tree, Tree> colons = Helpers.findPairOfType(matched.first,matched.second,LANG1.COLON,LANG2.COLON);
                if (colons != null) {
                    mappingStore.addMapping(colons.first,colons.second);
                }
                processFieldInitializers(matched.first, matched.second, mappingStore);
            }
        }
        com.github.gumtreediff.utils.Pair<Tree, Tree> primitives = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
        if (primitives != null) {
            mappingStore.addMapping(primitives.first,primitives.second);
        }
        com.github.gumtreediff.utils.Pair<Tree, Tree> explicitSpecifiers = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.EXPLICIT_FUNCTION_SPECIFIER,LANG2.EXPLICIT_FUNCTION_SPECIFIER);
        if (explicitSpecifiers != null) {
            mappingStore.addMappingRecursively(explicitSpecifiers.first,explicitSpecifiers.second);
        }
    }

    private void processFieldInitializers(Tree initializerList1, Tree initializerList2, ExtendedMultiMappingStore mappingStore) {
        //pair the member initializers by the name of the initialized member or base class
        List<Tree> initializers1 = TreeUtilFunctions.findChildrenByType(initializerList1, LANG1.FIELD_INITIALIZER);
        List<Tree> initializers2 = TreeUtilFunctions.findChildrenByType(initializerList2, LANG2.FIELD_INITIALIZER);
        for(Tree initializer1 : initializers1) {
            Tree initializer2 = uniqueInitializerWithSameName(initializer1, initializers2);
            if(initializer2 != null && uniqueInitializerWithSameName(initializer2, initializers1) == initializer1) {
                if(initializer1.isIsomorphicTo(initializer2)) {
                    mappingStore.addMappingRecursively(initializer1, initializer2);
                }
                else {
                    //the arguments that changed may have been moved elsewhere, so only identical arguments are matched
                    mappingStore.addMapping(initializer1, initializer2);
                    mappingStore.addMappingRecursively(initializer1.getChild(0), initializer2.getChild(0));
                    Tree arguments1 = initializer1.getChildren().size() > 1 ? initializer1.getChild(1) : null;
                    Tree arguments2 = initializer2.getChildren().size() > 1 ? initializer2.getChild(1) : null;
                    if(arguments1 != null && arguments2 != null && arguments1.getType().name.equals(arguments2.getType().name)) {
                        mappingStore.addMapping(arguments1, arguments2);
                        for(int i=0; i<Math.min(arguments1.getChildren().size(), arguments2.getChildren().size()); i++) {
                            Tree argument1 = arguments1.getChild(i);
                            Tree argument2 = arguments2.getChild(i);
                            if(argument1.isIsomorphicTo(argument2)) {
                                mappingStore.addMappingRecursively(argument1, argument2);
                            }
                        }
                        Tree closing1 = arguments1.getChildren().size() > 0 ? arguments1.getChild(arguments1.getChildren().size() - 1) : null;
                        Tree closing2 = arguments2.getChildren().size() > 0 ? arguments2.getChild(arguments2.getChildren().size() - 1) : null;
                        if(closing1 != null && closing2 != null && closing1.isIsomorphicTo(closing2) && !mappingStore.isSrcMapped(closing1) && !mappingStore.isDstMapped(closing2)) {
                            mappingStore.addMapping(closing1, closing2);
                        }
                    }
                }
            }
        }
    }

    private static Tree uniqueInitializerWithSameName(Tree initializer, List<Tree> initializers) {
        Tree match = null;
        for(Tree candidate : initializers) {
            if(candidate.getChildren().size() > 0 && initializer.getChildren().size() > 0 && candidate.getChild(0).isIsomorphicTo(initializer.getChild(0))) {
                if(match != null) {
                    return null;
                }
                match = candidate;
            }
        }
        return match;
    }

    //the storage class specifiers of the declaration of a function, i.e., extern in extern void init_IRQ(void);, whose operation is located at its declarator
    private void matchStorageClassSpecifiers(Tree declaration1, Tree declaration2, ExtendedMultiMappingStore mappingStore) {
        List<Tree> specifiers1 = TreeUtilFunctions.findChildrenByType(declaration1, LANG1.STORAGE_CLASS_SPECIFIER);
        List<Tree> specifiers2 = TreeUtilFunctions.findChildrenByType(declaration2, LANG2.STORAGE_CLASS_SPECIFIER);
        if(specifiers1.size() == specifiers2.size()) {
            for(int i=0; i<specifiers1.size(); i++) {
                mappingStore.addMappingRecursively(specifiers1.get(i), specifiers2.get(i));
            }
        }
    }

    private void processFunctionDeclarators(Tree functionDeclarator1, Tree functionDeclarator2, ExtendedMultiMappingStore mappingStore) {
        mappingStore.addMapping(functionDeclarator1,functionDeclarator2);
        com.github.gumtreediff.utils.Pair<Tree,Tree> identifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.FIELD_IDENTIFIER,LANG2.FIELD_IDENTIFIER);
        if (identifiers != null) {
            mappingStore.addMapping(identifiers.first,identifiers.second);
        }
        identifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.SIMPLE_NAME,LANG2.SIMPLE_NAME);
        if (identifiers != null) {
            mappingStore.addMapping(identifiers.first,identifiers.second);
        }
        identifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.DESTRUCTOR_NAME,LANG2.DESTRUCTOR_NAME);
        if (identifiers != null) {
            mappingStore.addMappingRecursively(identifiers.first,identifiers.second);
        }
        identifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.OPERATOR_NAME,LANG2.OPERATOR_NAME);
        if (identifiers != null) {
            mappingStore.addMappingRecursively(identifiers.first,identifiers.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> template_functions = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.TEMPLATE_FUNCTION,LANG2.TEMPLATE_FUNCTION);
        if (template_functions != null) {
            mappingStore.addMappingRecursively(template_functions.first,template_functions.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> parenthesized_declarators = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.PARENTHESIZED_DECLARATOR,LANG2.PARENTHESIZED_DECLARATOR);
        if (parenthesized_declarators != null) {
            mappingStore.addMappingRecursively(parenthesized_declarators.first,parenthesized_declarators.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> qualified_identifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
        if (qualified_identifiers != null) {
            mappingStore.addMappingRecursively(qualified_identifiers.first,qualified_identifiers.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> type_qualifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.TYPE_QUALIFIER,LANG2.TYPE_QUALIFIER);
        if (type_qualifiers != null) {
            mappingStore.addMappingRecursively(type_qualifiers.first,type_qualifiers.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> virtual_specifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.VIRTUAL_SPECIFIER,LANG2.VIRTUAL_SPECIFIER);
        if (virtual_specifiers != null) {
            mappingStore.addMappingRecursively(virtual_specifiers.first,virtual_specifiers.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> noexcept = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.NOEXCEPT,LANG2.NOEXCEPT);
        if (noexcept != null) {
            mappingStore.addMappingRecursively(noexcept.first,noexcept.second);
        }
        //the trailing requires clause, i.e., requires C<T> in int f(T t) requires C<T>
        com.github.gumtreediff.utils.Pair<Tree,Tree> requiresClauses = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.REQUIRES_CLAUSE,LANG2.REQUIRES_CLAUSE);
        if (requiresClauses != null) {
            mappingStore.addMappingRecursively(requiresClauses.first,requiresClauses.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> parameter_lists = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.PARAMETER_LIST,LANG2.PARAMETER_LIST);
        if (parameter_lists != null) {
            mappingStore.addMapping(parameter_lists.first,parameter_lists.second);
            com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(parameter_lists.first,parameter_lists.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
            if (opening != null) {
                mappingStore.addMapping(opening.first,opening.second);
            }
            com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(parameter_lists.first,parameter_lists.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
            if (closing != null) {
                mappingStore.addMapping(closing.first,closing.second);
            }
            //handle varargs parameter
            com.github.gumtreediff.utils.Pair<Tree,Tree> ellipsis = Helpers.findPairOfType(parameter_lists.first,parameter_lists.second, LANG1.ELLIPSIS, LANG2.ELLIPSIS);
            if (ellipsis != null) {
                mappingStore.addMapping(ellipsis.first,ellipsis.second);
            }
            //handle void parameter
            com.github.gumtreediff.utils.Pair<Tree,Tree> parameter_declarations = Helpers.findPairOfType(parameter_lists.first,parameter_lists.second, LANG1.PARAMETER_DECLARATION, LANG2.PARAMETER_DECLARATION);
            if(parameter_declarations != null) {
                if(parameter_declarations.first.getChildren().size() > 0 && parameter_declarations.second.getChildren().size() > 0 &&
                        parameter_declarations.first.getChild(0).getLabel().equals(LANG1.VOID_LABEL) && parameter_declarations.second.getChild(0).getLabel().equals(LANG2.VOID_LABEL)) {
                    mappingStore.addMappingRecursively(parameter_declarations.first, parameter_declarations.second);
                }
            }
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> trailing_return_types = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.TRAILING_RETURN_TYPE,LANG2.TRAILING_RETURN_TYPE);
        if (trailing_return_types != null) {
            mappingStore.addMappingRecursively(trailing_return_types.first,trailing_return_types.second);
        }
        com.github.gumtreediff.utils.Pair<Tree,Tree> ref_qualifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.REF_QUALIFIER,LANG2.REF_QUALIFIER);
        if (ref_qualifiers != null) {
            mappingStore.addMappingRecursively(ref_qualifiers.first,ref_qualifiers.second);
        }
        Tree parent1 = functionDeclarator1.getParent();
        Tree parent2 = functionDeclarator2.getParent();
        if(parent1.getType().name.equals(LANG1.TEMPLATE_INSTANTIATION) && parent2.getType().name.equals(LANG2.TEMPLATE_INSTANTIATION)) {
            mappingStore.addMapping(parent1,parent2);
            Tree lastChild1 = parent1.getChild(parent1.getChildren().size()-1);
            Tree lastChild2 = parent2.getChild(parent2.getChildren().size()-1);
            if(lastChild1.getType().name.equals(LANG1.SEMICOLON) && lastChild2.getType().name.equals(LANG2.SEMICOLON)) {
                mappingStore.addMapping(lastChild1,lastChild2);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> templates = Helpers.findPairOfType(parent1, parent2,LANG1.TEMPLATE_KEYWORD,LANG2.TEMPLATE_KEYWORD);
            if (templates != null) {
                mappingStore.addMapping(templates.first,templates.second);
            }
        }
        if(parent1.getType().name.equals(LANG1.METHOD_DECLARATION) && parent2.getType().name.equals(LANG2.METHOD_DECLARATION)) {
            com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(parent1,parent2,LANG1.VIRTUAL_KEYWORD,LANG2.VIRTUAL_KEYWORD);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            matched = Helpers.findPairOfType(parent1,parent2,LANG1.PURE_VIRTUAL_CLAUSE,LANG2.PURE_VIRTUAL_CLAUSE);
            if (matched != null) {
                mappingStore.addMappingRecursively(matched.first,matched.second);
            }
        }
        if(parent1.getType().name.equals(LANG1.FIELD_DECLARATION) && parent2.getType().name.equals(LANG2.DECLARATION)) {
            mappingStore.addMapping(parent1,parent2);
            identifiers = Helpers.findPairOfType(functionDeclarator1,functionDeclarator2,LANG1.FIELD_IDENTIFIER,LANG2.SIMPLE_NAME);
            if (identifiers != null) {
                mappingStore.addMapping(identifiers.first,identifiers.second);
            }
            Tree lastChild1 = parent1.getChild(parent1.getChildren().size()-1);
            Tree lastChild2 = parent2.getChild(parent2.getChildren().size()-1);
            if(lastChild1.getType().name.equals(LANG1.SEMICOLON) && lastChild2.getType().name.equals(LANG2.SEMICOLON)) {
                mappingStore.addMapping(lastChild1,lastChild2);
            }
            if(parent1.getParent().getType().name.equals(LANG1.CLASS_BLOCK) && parent2.getParent().getType().name.equals(LANG2.DECLARATION_LIST)) {
                com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(parent1.getParent(),parent2.getParent(), LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(parent1.getParent(),parent2.getParent(), LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> virtuals = Helpers.findPairOfType(parent1,parent2,LANG1.VIRTUAL_KEYWORD,LANG2.VIRTUAL_KEYWORD);
            if (virtuals != null) {
                mappingStore.addMapping(virtuals.first,virtuals.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> primitives = Helpers.findPairOfType(parent1,parent2,LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
            if (primitives != null) {
                mappingStore.addMapping(primitives.first,primitives.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> typeIdentifiers = Helpers.findPairOfType(parent1,parent2,LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
            if (typeIdentifiers != null) {
                mappingStore.addMapping(typeIdentifiers.first,typeIdentifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> qualifiedIdentifiers = Helpers.findPairOfType(parent1,parent2,LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
            if (qualifiedIdentifiers != null) {
                mappingStore.addMappingRecursively(qualifiedIdentifiers.first,qualifiedIdentifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> explicitSpecifiers = Helpers.findPairOfType(parent1,parent2,LANG1.EXPLICIT_FUNCTION_SPECIFIER,LANG2.EXPLICIT_FUNCTION_SPECIFIER);
            if (explicitSpecifiers != null) {
                mappingStore.addMappingRecursively(explicitSpecifiers.first,explicitSpecifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> templateTypes = Helpers.findPairOfType(parent1,parent2,LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
            if (templateTypes != null) {
                mappingStore.addMappingRecursively(templateTypes.first,templateTypes.second);
            }
        }
        if(parent1.getType().name.equals(LANG1.DECLARATION) && parent2.getType().name.equals(LANG2.DECLARATION)) {
            mappingStore.addMapping(parent1,parent2);
            matchStorageClassSpecifiers(parent1, parent2, mappingStore);
            Tree lastChild1 = parent1.getChild(parent1.getChildren().size()-1);
            Tree lastChild2 = parent2.getChild(parent2.getChildren().size()-1);
            if(lastChild1.getType().name.equals(LANG1.SEMICOLON) && lastChild2.getType().name.equals(LANG2.SEMICOLON)) {
                mappingStore.addMapping(lastChild1,lastChild2);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> virtuals = Helpers.findPairOfType(parent1,parent2,LANG1.VIRTUAL_KEYWORD,LANG2.VIRTUAL_KEYWORD);
            if (virtuals != null) {
                mappingStore.addMapping(virtuals.first,virtuals.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> primitives = Helpers.findPairOfType(parent1,parent2,LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
            if (primitives != null) {
                mappingStore.addMapping(primitives.first,primitives.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> typeIdentifiers = Helpers.findPairOfType(parent1,parent2,LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
            if (typeIdentifiers != null) {
                mappingStore.addMapping(typeIdentifiers.first,typeIdentifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> qualifiedIdentifiers = Helpers.findPairOfType(parent1,parent2,LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
            if (qualifiedIdentifiers != null) {
                mappingStore.addMappingRecursively(qualifiedIdentifiers.first,qualifiedIdentifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> explicitSpecifiers = Helpers.findPairOfType(parent1,parent2,LANG1.EXPLICIT_FUNCTION_SPECIFIER,LANG2.EXPLICIT_FUNCTION_SPECIFIER);
            if (explicitSpecifiers != null) {
                mappingStore.addMappingRecursively(explicitSpecifiers.first,explicitSpecifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> templateTypes = Helpers.findPairOfType(parent1,parent2,LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
            if (templateTypes != null) {
                mappingStore.addMappingRecursively(templateTypes.first,templateTypes.second);
            }
            matchTemplateDeclarations(parent1.getParent(), parent2.getParent(), mappingStore);
        }
        else if(parent1.getType().name.equals(LANG1.FIELD_DECLARATION) && parent2.getType().name.equals(LANG2.FIELD_DECLARATION)) {
            mappingStore.addMapping(parent1,parent2);
            matchStorageClassSpecifiers(parent1, parent2, mappingStore);
            Tree lastChild1 = parent1.getChild(parent1.getChildren().size()-1);
            Tree lastChild2 = parent2.getChild(parent2.getChildren().size()-1);
            if(lastChild1.getType().name.equals(LANG1.SEMICOLON) && lastChild2.getType().name.equals(LANG2.SEMICOLON)) {
                mappingStore.addMapping(lastChild1,lastChild2);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> virtuals = Helpers.findPairOfType(parent1,parent2,LANG1.VIRTUAL_KEYWORD,LANG2.VIRTUAL_KEYWORD);
            if (virtuals != null) {
                mappingStore.addMapping(virtuals.first,virtuals.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> primitives = Helpers.findPairOfType(parent1,parent2,LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
            if (primitives != null) {
                mappingStore.addMapping(primitives.first,primitives.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> typeIdentifiers = Helpers.findPairOfType(parent1,parent2,LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
            if (typeIdentifiers != null) {
                mappingStore.addMapping(typeIdentifiers.first,typeIdentifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> qualifiedIdentifiers = Helpers.findPairOfType(parent1,parent2,LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
            if (qualifiedIdentifiers != null) {
                mappingStore.addMappingRecursively(qualifiedIdentifiers.first,qualifiedIdentifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> explicitSpecifiers = Helpers.findPairOfType(parent1,parent2,LANG1.EXPLICIT_FUNCTION_SPECIFIER,LANG2.EXPLICIT_FUNCTION_SPECIFIER);
            if (explicitSpecifiers != null) {
                mappingStore.addMappingRecursively(explicitSpecifiers.first,explicitSpecifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> templateTypes = Helpers.findPairOfType(parent1,parent2,LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
            if (templateTypes != null) {
                mappingStore.addMappingRecursively(templateTypes.first,templateTypes.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> equals = Helpers.findPairOfType(parent1,parent2,LANG1.EQUAL_OPERATOR,LANG2.EQUAL_OPERATOR);
            if (equals != null) {
                mappingStore.addMapping(equals.first,equals.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> numberLiterals = Helpers.findPairOfType(parent1,parent2,LANG1.NUMBER_LITERAL,LANG2.NUMBER_LITERAL);
            if (numberLiterals != null) {
                mappingStore.addMapping(numberLiterals.first,numberLiterals.second);
            }
        }
        else if(parent1.getType().name.equals(LANG1.TYPE_DEFINITION) && parent2.getType().name.equals(LANG2.TYPE_DEFINITION)) {
            mappingStore.addMapping(parent1,parent2);
            Tree lastChild1 = parent1.getChild(parent1.getChildren().size()-1);
            Tree lastChild2 = parent2.getChild(parent2.getChildren().size()-1);
            if(lastChild1.getType().name.equals(LANG1.SEMICOLON) && lastChild2.getType().name.equals(LANG2.SEMICOLON)) {
                mappingStore.addMapping(lastChild1,lastChild2);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> primitives = Helpers.findPairOfType(parent1,parent2,LANG1.PRIMITIVE_TYPE,LANG2.PRIMITIVE_TYPE);
            if (primitives != null) {
                mappingStore.addMapping(primitives.first,primitives.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> typeIdentifiers = Helpers.findPairOfType(parent1,parent2,LANG1.TYPE_IDENTIFIER,LANG2.TYPE_IDENTIFIER);
            if (typeIdentifiers != null) {
                mappingStore.addMapping(typeIdentifiers.first,typeIdentifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> qualifiedIdentifiers = Helpers.findPairOfType(parent1,parent2,LANG1.QUALIFIED_IDENTIFIER,LANG2.QUALIFIED_IDENTIFIER);
            if (qualifiedIdentifiers != null) {
                mappingStore.addMappingRecursively(qualifiedIdentifiers.first,qualifiedIdentifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> dependentTypes = Helpers.findPairOfType(parent1,parent2, LANG1.DEPENDENT_TYPE, LANG2.DEPENDENT_TYPE);
            if (dependentTypes != null) {
                mappingStore.addMappingRecursively(dependentTypes.first,dependentTypes.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> explicitSpecifiers = Helpers.findPairOfType(parent1,parent2,LANG1.EXPLICIT_FUNCTION_SPECIFIER,LANG2.EXPLICIT_FUNCTION_SPECIFIER);
            if (explicitSpecifiers != null) {
                mappingStore.addMappingRecursively(explicitSpecifiers.first,explicitSpecifiers.second);
            }
            com.github.gumtreediff.utils.Pair<Tree, Tree> templateTypes = Helpers.findPairOfType(parent1,parent2,LANG1.TEMPLATE_TYPE,LANG2.TEMPLATE_TYPE);
            if (templateTypes != null) {
                mappingStore.addMappingRecursively(templateTypes.first,templateTypes.second);
            }
        }
    }

    private void processOperationDiff(Tree srcTree, Tree dstTree, UMLOperationBodyMapper umlOperationBodyMapper, ExtendedMultiMappingStore mappingStore) {
        UMLOperationDiff umlOperationDiff = umlOperationBodyMapper.getOperationSignatureDiff().isPresent() ? umlOperationBodyMapper.getOperationSignatureDiff().get() : null;
        if (umlOperationDiff == null) return;
        UMLTypeParameterListDiff umlTypeParameterListDiff = umlOperationDiff.getTypeParameterListDiff();
        List<org.apache.commons.lang3.tuple.Pair<UMLTypeParameter, UMLTypeParameter>> typeParameterPairs = new ArrayList<>(umlTypeParameterListDiff.getCommonTypeParameters());
        //the renamed type parameters and those with changed bounds, i.e., T extends ActorPF2e | ItemPF2e -> TDocument extends ActorPF2e | ItemPF2e (pf2e 4a785a63 doc-helpers.ts)
        int commonTypeParameters = typeParameterPairs.size();
        for (UMLTypeParameterDiff typeParameterDiff : umlTypeParameterListDiff.getTypeParameterDiffs()) {
            typeParameterPairs.add(org.apache.commons.lang3.tuple.Pair.of(typeParameterDiff.getRemovedTypeParameter(), typeParameterDiff.getAddedTypeParameter()));
        }
        for (int i = 0; i < typeParameterPairs.size(); i++) {
            org.apache.commons.lang3.tuple.Pair<UMLTypeParameter, UMLTypeParameter> commonTypeParamSet = typeParameterPairs.get(i);
            Tree srcTypeParam = TreeUtilFunctions.findByLocationInfo(srcTree, commonTypeParamSet.getLeft().getLocationInfo(), LANG1);
            Tree dstTypeParam = TreeUtilFunctions.findByLocationInfo(dstTree, commonTypeParamSet.getRight().getLocationInfo(), LANG2);
            if(srcTypeParam == null || dstTypeParam == null)
                continue;
            //the type parameters of an extension block, which all its members share, are mapped once to those of another block,
            //i.e., T of extension<T>(List<T> list), and to those of every classic extension method that became a member, i.e., T of Twice<T>(this List<T> list, int x)
            boolean srcBlockParameter = isExtensionBlockTypeParameter(srcTypeParam, LANG1);
            boolean dstBlockParameter = isExtensionBlockTypeParameter(dstTypeParam, LANG2);
            if(srcBlockParameter && dstBlockParameter && mappedToBlockHeader(srcTypeParam, dstTypeParam, mappingStore))
                continue;
            //the type parameters with the same name and a changed bound are matched like the common ones, i.e., TDocument extends NoteDocument -> TDocument extends NoteDocument<null> (pf2e 4a785a63 note.d.ts)
            if (i < commonTypeParameters || commonTypeParamSet.getLeft().getName().equals(commonTypeParamSet.getRight().getName()))
                Helpers.matchTypeParameters(srcTypeParam,dstTypeParam,mappingStore);
            else
                Helpers.matchChangedTypeParameters(srcTypeParam,dstTypeParam,mappingStore);
            //the bracketed type parameter list of a Python function, i.e., [T] in async def _in_database[T](...)
            if (srcTypeParam.getParent().getParent() == srcTree && dstTypeParam.getParent().getParent() == dstTree &&
                    srcTypeParam.getParent().getType().name.equals(LANG1.TYPE_PARAMETER) && dstTypeParam.getParent().getType().name.equals(LANG2.TYPE_PARAMETER)) {
                mappingStore.addMapping(srcTypeParam.getParent(), dstTypeParam.getParent());
            }
            //the C# list is a type_parameter_list, i.e., <T, U> of void F<T, U>(T a)
            String srcListType = srcTypeParam.getParent().getType().name;
            String dstListType = dstTypeParam.getParent().getType().name;
            if ((srcListType.equals(LANG1.TYPE_PARAMETERS) || srcListType.equals(LANG1.TYPE_PARAMETER_LIST)) && (dstListType.equals(LANG2.TYPE_PARAMETERS) || dstListType.equals(LANG2.TYPE_PARAMETER_LIST))) {
                mappingStore.addMapping(srcTypeParam.getParent(), dstTypeParam.getParent());
                com.github.gumtreediff.utils.Pair<Tree, Tree> matched = Helpers.findPairOfType(srcTypeParam.getParent(),dstTypeParam.getParent(),LANG1.OPENING_TAG,LANG2.OPENING_TAG);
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
        for (org.apache.commons.lang3.tuple.Pair<UMLAnnotation, UMLAnnotation>  umlAnnotationUMLAnnotationPair : umlOperationDiff.getAnnotationListDiff().getCommonAnnotations()) {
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
            Helpers.matchAttributeLists(srcClassAnnotationTree, dstClassAnnotationTree, LANG1, LANG2, mappingStore);
            if(umlOperationDiff.getAnnotationListDiff().getCommonAnnotations().size() > 1 &&
                    srcClassAnnotationTree.getParent() != null && (srcClassAnnotationTree.getParent().getType().name.equals(LANG1.MODIFIERS) || srcClassAnnotationTree.getParent().getType().name.equals(LANG1.PREFIX_EXPRESSION)) &&
                    dstClassAnnotationTree.getParent() != null && (dstClassAnnotationTree.getParent().getType().name.equals(LANG2.MODIFIERS) || dstClassAnnotationTree.getParent().getType().name.equals(LANG2.PREFIX_EXPRESSION))) {
                mappingStore.addMapping(srcClassAnnotationTree.getParent(), dstClassAnnotationTree.getParent());
            }
        }
        Set<org.apache.commons.lang3.tuple.Pair<UMLType, UMLType>> commonExceptionTypes = umlOperationDiff.getCommonExceptionTypes();
        new KeywordMatcher(LANG1, LANG2, LANG1.THROWS_KEYWORD, LANG2.THROWS_KEYWORD, LANG1.THROWS_KEYWORD_LABEL).match(srcTree, dstTree, mappingStore);
        if (commonExceptionTypes != null) {
            for (org.apache.commons.lang3.tuple.Pair<UMLType, UMLType> matchedException : commonExceptionTypes) {
                Tree srcExceptionNode =TreeUtilFunctions.findByLocationInfo(srcTree, matchedException.getLeft().getLocationInfo(), LANG1);
                Tree dstExceptionNode =TreeUtilFunctions.findByLocationInfo(dstTree, matchedException.getRight().getLocationInfo(), LANG2);
                mappingStore.addMappingRecursively(srcExceptionNode,dstExceptionNode);
            }
        }
        AbstractMap.SimpleEntry<Set<UMLType>, Set<UMLType>> changedExceptionTypes = umlOperationDiff.getChangedExceptionTypes();
        if (changedExceptionTypes != null){
            Iterator<UMLType> keys = changedExceptionTypes.getKey().iterator();
            Iterator<UMLType> values = changedExceptionTypes.getValue().iterator();
            if (keys.hasNext() && values.hasNext())
            {
                Tree srcExceptionNode =TreeUtilFunctions.findByLocationInfo(srcTree, keys.next().getLocationInfo(), LANG1);
                Tree dstExceptionNode =TreeUtilFunctions.findByLocationInfo(dstTree, values.next().getLocationInfo(), LANG2);
                mappingStore.addMappingRecursively(srcExceptionNode,dstExceptionNode);
            }
        }
        VariableDeclarationContainer removedOperation = umlOperationDiff.getRemovedOperation();
        VariableDeclarationContainer addedOperation = umlOperationDiff.getAddedOperation();
        if (removedOperation instanceof UMLOperation && ((UMLOperation)removedOperation).getReturnParameter() != null &&
                addedOperation instanceof UMLOperation && ((UMLOperation)addedOperation).getReturnParameter() != null ) {
            LocationInfo srcLocationInfo = ((UMLOperation)removedOperation).getReturnParameter().getType().getLocationInfo();
            LocationInfo dstLocationInfo = ((UMLOperation)addedOperation).getReturnParameter().getType().getLocationInfo();
            Tree srcNode =TreeUtilFunctions.findByLocationInfo(srcTree, srcLocationInfo, LANG1);
            Tree dstNode =TreeUtilFunctions.findByLocationInfo(dstTree, dstLocationInfo, LANG2);
            if (srcNode == null || dstNode == null) return;
            if (srcNode.isIsoStructuralTo(dstNode))
                mappingStore.addMappingRecursively(srcNode,dstNode);
            else if(Constants.isCrossLanguage(LANG1, LANG2)) {
                JavaToKotlinMigration.handleTypeMapping(mappingStore, srcNode, dstNode, LANG1, LANG2, optimizationData.getDeferredFlattenings());
            }
            else if(!srcNode.getType().name.equals(LANG1.METHOD_DECLARATION) && !dstNode.getType().name.equals(LANG2.METHOD_DECLARATION)) {
                new LeafMatcher(LANG1, LANG2).match(srcNode,dstNode,mappingStore);
            }
            //the return type annotation with its colon, i.e., : T, : x is T, or : asserts x is T
            if(isReturnTypeAnnotation(srcNode.getParent(), LANG1) && isReturnTypeAnnotation(dstNode.getParent(), LANG2)) {
                mappingStore.addMapping(srcNode.getParent(), dstNode.getParent());
                com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcNode.getParent(),dstNode.getParent(),LANG1.COLON,LANG2.COLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
            }
        }
        if (removedOperation instanceof UMLOperation leftOperation && addedOperation instanceof UMLOperation rightOperation &&
                leftOperation.getReceiverTypeReference() != null && rightOperation.getReceiverTypeReference() != null) {
            LocationInfo srcLocationInfo = leftOperation.getReceiverTypeReference().getLocationInfo();
            LocationInfo dstLocationInfo = rightOperation.getReceiverTypeReference().getLocationInfo();
            Tree srcNode =TreeUtilFunctions.findByLocationInfo(srcTree, srcLocationInfo, LANG1);
            Tree dstNode =TreeUtilFunctions.findByLocationInfo(dstTree, dstLocationInfo, LANG2);
            if (srcNode == null || dstNode == null) return;
            if (srcNode.isIsoStructuralTo(dstNode))
                mappingStore.addMappingRecursively(srcNode,dstNode);
            else if(!srcNode.getType().name.equals(LANG1.METHOD_DECLARATION) && !dstNode.getType().name.equals(LANG2.METHOD_DECLARATION)) {
                new LeafMatcher(LANG1, LANG2).match(srcNode,dstNode,mappingStore);
            }
        }
    }

    private static boolean isVariableDeclaration(Tree node, Constants LANG) {
        String type = node.getType().name;
        return type.equals(LANG.VARIABLE_DECLARATION) || type.equals(LANG.LEXICAL_DECLARATION);
    }

    private static boolean isDeclarationKeyword(Tree node, Constants LANG) {
        String type = node.getType().name;
        return type.equals(LANG.VAR_KEYWORD) || type.equals(LANG.CONST_KEYWORD) || type.equals(LANG.LET_KEYWORD);
    }

    private static boolean isReturnTypeAnnotation(Tree node, Constants LANG) {
        String type = node.getType().name;
        return type.equals(LANG.TYPE_ANNOTATION) || type.equals(LANG.TYPE_PREDICATE_ANNOTATION) || type.equals(LANG.ASSERTS_ANNOTATION);
    }

    private void processMethodParameters(Tree srcTree, Tree dstTree, UMLOperationBodyMapper umlOperationBodyMapper, ExtendedMultiMappingStore mappingStore) {
        Set<Pair<VariableDeclaration, VariableDeclaration>> matchedVariables = umlOperationBodyMapper.getMatchedVariables();
        Set<VariableDeclaration> lambdaParameters = lambdaParameters(umlOperationBodyMapper.getContainer1());
        lambdaParameters.addAll(lambdaParameters(umlOperationBodyMapper.getContainer2()));
        for (org.apache.commons.lang3.tuple.Pair<VariableDeclaration, VariableDeclaration> matchedPair: matchedVariables) {
            VariableDeclaration leftVarDecl = matchedPair.getLeft();
            VariableDeclaration rightVarDecl = matchedPair.getRight();
            processParameterPair(srcTree, dstTree, mappingStore, leftVarDecl, rightVarDecl, lambdaParameters);
        }
        if(umlOperationBodyMapper.getOperationSignatureDiff().isPresent()) {
            UMLOperationDiff operationDiff = umlOperationBodyMapper.getOperationSignatureDiff().get();
            //the parameters with changes, which are not matched through their references in the mapped statements, i.e., item: T -> item: Any?
            for(UMLParameterDiff parameterDiff : operationDiff.getParameterDiffList()) {
                VariableDeclaration leftVarDecl = parameterDiff.getRemovedParameter();
                VariableDeclaration rightVarDecl = parameterDiff.getAddedParameter();
                if(!matchedVariables.contains(Pair.of(leftVarDecl, rightVarDecl)))
                    processParameterPair(srcTree, dstTree, mappingStore, leftVarDecl, rightVarDecl, lambdaParameters);
            }
            //the parameters without changes, which are not matched through their references in the mapped statements
            for(Pair<VariableDeclaration, VariableDeclaration> commonParameter : operationDiff.getCommonParameters()) {
                if(!matchedVariables.contains(commonParameter))
                    processParameterPair(srcTree, dstTree, mappingStore, commonParameter.getLeft(), commonParameter.getRight(), lambdaParameters);
            }
        }
    }

    //the name of a Python parameter, which is the parameter itself, or the name in its default_parameter, typed_parameter, typed_default_parameter,
    //list_splat_pattern or dictionary_splat_pattern, i.e., *args: int = ()
    private static Tree parameterName(Tree parameter, Constants LANG) {
        String type = parameter.getType().name;
        if(type.equals(LANG.SIMPLE_NAME)) {
            return parameter;
        }
        if((type.equals(LANG.DEFAULT_PARAMETER) || type.equals(LANG.TYPED_PARAMETER) || type.equals(LANG.TYPED_DEFAULT_PARAMETER)) && parameter.getChildren().size() > 0) {
            return parameterName(parameter.getChild(0), LANG);
        }
        if((type.equals(LANG.LIST_SPLAT_PATTERN) || type.equals(LANG.DICTIONARY_SPLAT_PATTERN)) && parameter.getChildren().size() > 1 &&
                parameter.getChild(1).getType().name.equals(LANG.SIMPLE_NAME)) {
            return parameter.getChild(1);
        }
        return null;
    }

    //the changed type of a pattern parameter, whose object type members are matched by their names, with the separators following them,
    //i.e., { a: A; b: B } -> { a: A; c: C; b: B }, where the separator after c is the added one, and not the one after a
    private void matchChangedTypeAnnotation(Tree typeAnnotation1, Tree typeAnnotation2, ExtendedMultiMappingStore mappingStore) {
        mappingStore.addMapping(typeAnnotation1, typeAnnotation2);
        List<Tree> children1 = typeAnnotation1.getChildren();
        List<Tree> children2 = typeAnnotation2.getChildren();
        if(children1.size() != children2.size()) {
            new LeafMatcher(LANG1, LANG2).match(typeAnnotation1, typeAnnotation2, mappingStore);
            return;
        }
        for(int i=0; i<children1.size(); i++) {
            Tree child1 = children1.get(i);
            Tree child2 = children2.get(i);
            if(child1.getType().name.equals(LANG1.OBJECT_TYPE) && child2.getType().name.equals(LANG2.OBJECT_TYPE)) {
                new ObjectTypeMatcher(LANG1, LANG2).match(child1, child2, mappingStore);
            }
            else if(TreeUtilFunctions.isIsomorphicTo(child1, child2)) {
                mappingStore.addMappingRecursively(child1, child2);
            }
            else {
                new LeafMatcher(LANG1, LANG2).match(child1, child2, mappingStore);
                mappingStore.addMapping(child1, child2);
            }
        }
    }

    private void matchTypeAnnotations(Tree parameter1, Tree parameter2, ExtendedMultiMappingStore mappingStore) {
        com.github.gumtreediff.utils.Pair<Tree,Tree> typeAnnotations = Helpers.findPairOfType(parameter1, parameter2, LANG1.TYPE_ANNOTATION, LANG2.TYPE_ANNOTATION);
        if(typeAnnotations != null) {
            if(TreeUtilFunctions.isIsomorphicTo(typeAnnotations.first, typeAnnotations.second)) {
                mappingStore.addMappingRecursively(typeAnnotations.first, typeAnnotations.second);
            }
            else {
                matchChangedTypeAnnotation(typeAnnotations.first, typeAnnotations.second, mappingStore);
            }
        }
    }

    //the rest element of a destructured parameter, which is declared with the type of the whole parameter, i.e., ...props in { readOnly, ...props }: Props
    private static Tree restElement(Tree tree, Constants LANG) {
        Tree rest = tree.getType().name.equals(LANG.REST_PATTERN) ? tree : tree.getParent();
        return rest != null && rest.getType().name.equals(LANG.REST_PATTERN) ? rest : null;
    }

    //a parameter that is destructured on the other side, and keeps its name in the rest element, i.e., props: Props -> { readOnly, ...props }: Props
    private static boolean destructuredParameter(Tree parameter, Tree restTree, Constants parameterLANG, Constants restLANG) {
        Tree rest = restElement(restTree, restLANG);
        return isParameterWrapper(parameter, parameterLANG) && rest != null && rest.getParent().getType().name.equals(restLANG.OBJECT_PATTERN) &&
                rest.getParent().getParent().getType().name.equals(parameter.getType().name);
    }

    private void matchDestructuredParameter(Tree tree1, Tree tree2, ExtendedMultiMappingStore mappingStore) {
        Tree rest1 = restElement(tree1, LANG1);
        Tree rest2 = restElement(tree2, LANG2);
        Tree parameter1 = rest1 != null ? rest1.getParent().getParent() : tree1;
        Tree parameter2 = rest2 != null ? rest2.getParent().getParent() : tree2;
        mappingStore.addMapping(parameter1, parameter2);
        Tree name1 = childOfType(rest1 != null ? rest1 : parameter1, LANG1.SIMPLE_NAME);
        Tree name2 = childOfType(rest2 != null ? rest2 : parameter2, LANG2.SIMPLE_NAME);
        if(name1 != null && name2 != null) {
            mappingStore.addMapping(name1, name2);
        }
        matchTypeAnnotations(parameter1, parameter2, mappingStore);
        processPatternDefault(parameter1, parameter2, mappingStore);
        mapFollowingComma(parameter1, parameter2, mappingStore);
    }

    private static boolean isParameterWrapper(Tree tree, Constants LANG) {
        String type = tree.getType().name;
        return type.equals(LANG.REQUIRED_PARAMETER) || type.equals(LANG.OPTIONAL_PARAMETER) || type.equals(LANG.ASSIGNMENT_PATTERN);
    }

    //the default value of a pattern parameter, which has no variable declaration in the model, i.e., = {} -> = {} as any
    private void processPatternDefault(Tree parameter1, Tree parameter2, ExtendedMultiMappingStore mappingStore) {
        Tree equal1 = childOfType(parameter1, LANG1.EQUAL_OPERATOR);
        Tree equal2 = childOfType(parameter2, LANG2.EQUAL_OPERATOR);
        if(equal1 == null || equal2 == null) {
            return;
        }
        int index1 = parameter1.getChildPosition(equal1);
        int index2 = parameter2.getChildPosition(equal2);
        if(parameter1.getChildren().size() <= index1+1 || parameter2.getChildren().size() <= index2+1) {
            return;
        }
        mappingStore.addMapping(equal1, equal2);
        Tree value1 = withoutCast(parameter1.getChild(index1+1), LANG1);
        Tree value2 = withoutCast(parameter2.getChild(index2+1), LANG2);
        if(TreeUtilFunctions.isIsomorphicTo(value1, value2)) {
            mappingStore.addMappingRecursively(value1, value2);
        }
        else {
            new LeafMatcher(LANG1, LANG2).match(value1, value2, mappingStore);
            mappingStore.addMapping(value1, value2);
        }
    }

    private static Tree withoutCast(Tree tree, Constants LANG) {
        if(tree.getType().name.equals(LANG.AS_EXPRESSION) && tree.getChildren().size() > 0) {
            return tree.getChild(0);
        }
        return tree;
    }

    private static Tree childOfType(Tree parent, String type) {
        for(Tree child : parent.getChildren()) {
            if(child.getType().name.equals(type)) {
                return child;
            }
        }
        return null;
    }

    private void mapFollowingComma(Tree tree1, Tree tree2, ExtendedMultiMappingStore mappingStore) {
        Tree parent1 = tree1.getParent();
        Tree parent2 = tree2.getParent();
        if(parent1 == null || parent2 == null) {
            return;
        }
        int index1 = parent1.getChildPosition(tree1);
        int index2 = parent2.getChildPosition(tree2);
        if(parent1.getChildren().size() > index1+1 && parent2.getChildren().size() > index2+1) {
            Tree next1 = parent1.getChild(index1+1);
            Tree next2 = parent2.getChild(index2+1);
            if(next1.getType().name.equals(LANG1.COMMA) && next2.getType().name.equals(LANG2.COMMA)) {
                mappingStore.addMapping(next1, next2);
            }
        }
    }

    //the parameters of the lambdas of a container at any depth, which are declarations of their own (not parameters), like in Java
    private static Set<VariableDeclaration> lambdaParameters(VariableDeclarationContainer container) {
        Set<VariableDeclaration> parameters = new HashSet<>();
        if(container instanceof LambdaExpressionObject lambda) {
            parameters.addAll(lambda.getParameters());
        }
        for(LambdaExpressionObject lambda : container.getAllLambdas()) {
            parameters.addAll(lambda.getParameters());
        }
        return parameters;
    }

    private void processParameterPair(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore,
            VariableDeclaration leftVarDecl, VariableDeclaration rightVarDecl, Set<VariableDeclaration> lambdaParameters) {
        Tree leftTree =  TreeUtilFunctions.findByLocationInfo(srcTree,leftVarDecl.getLocationInfo(),LANG1);
        Tree rightTree = TreeUtilFunctions.findByLocationInfo(dstTree,rightVarDecl.getLocationInfo(),LANG2);
        if (leftTree == null || rightTree == null) return;
        //the receiver of an extension block, which all its members share, is mapped once to the receiver of another block,
        //i.e., List<T> list of extension<T>(List<T> list), and to the this parameter of every classic extension method that became a member,
        //i.e., this List<T> list of static int Size<T>(this List<T> list) and of static bool Empty<T>(this List<T> list)
        boolean leftReceiver = leftTree.getType().name.equals(LANG1.RECEIVER_PARAMETER);
        boolean rightReceiver = rightTree.getType().name.equals(LANG2.RECEIVER_PARAMETER);
        if (leftReceiver && rightReceiver && mappedToBlockHeader(leftTree, rightTree, mappingStore))
            return;
        if ((leftVarDecl.isParameter() || lambdaParameters.contains(leftVarDecl)) && (rightVarDecl.isParameter() || lambdaParameters.contains(rightVarDecl))) {
            Helpers.matchRustAttributes(srcTree, dstTree, leftVarDecl.getAnnotations(), rightVarDecl.getAnnotations(), LANG1, LANG2, mappingStore);
            //a JavaScript parameter name paired with a TypeScript parameter
            boolean aligned = PathFileUtils.isTypeScriptFile(leftVarDecl.getLocationInfo().getFilePath()) && PathFileUtils.isTypeScriptFile(rightVarDecl.getLocationInfo().getFilePath()) &&
                    BodyMapperMatcher.alignParameter(leftTree, rightTree, mappingStore, optimizationData.getDeferredFlattenings(), LANG1, LANG2);
            if (aligned) {
                //the commas are matched below
            }
            else if (TreeUtilFunctions.isIsomorphicTo(rightTree, leftTree))
                mappingStore.addMappingRecursively(leftTree, rightTree);
            else if(Constants.isCrossLanguage(LANG1, LANG2)) {
                JavaToKotlinMigration.handleParameterMapping(mappingStore, leftTree, rightTree, LANG1, LANG2, optimizationData.getDeferredFlattenings());
            }
            else if(leftTree.getType().name.equals(LANG1.SIMPLE_NAME) && rightTree.getType().name.equals(LANG2.PARAMETER_DECLARATION) ||
                    leftTree.getType().name.equals(LANG1.PARAMETER_DECLARATION) && rightTree.getType().name.equals(LANG2.SIMPLE_NAME)) {
                //a parameter of a K&R function definition declared by its name alone, which makes it an int, i.e., n in f(n) { ... } -> f(int n),
                //whose name is matched with the name in the declaration of the other parameter
                new LeafMatcher(LANG1, LANG2).match(leftTree,rightTree,mappingStore);
            }
            else if(destructuredParameter(leftTree, rightTree, LANG1, LANG2) || destructuredParameter(rightTree, leftTree, LANG2, LANG1)) {
                matchDestructuredParameter(leftTree, rightTree, mappingStore);
            }
            else {
                new LeafMatcher(LANG1, LANG2).match(leftTree,rightTree,mappingStore);
                Tree name1 = parameterName(leftTree, LANG1);
                Tree name2 = parameterName(rightTree, LANG2);
                if(leftTree.getType().name.equals(rightTree.getType().name) || name1 == null || name2 == null) {
                    mappingStore.addMapping(leftTree,rightTree);
                }
                if(name1 != null && name2 != null) {
                    //the names of the paired parameters, also when only one of them has a default value or a type, i.e., hparams=None -> filename
                    mappingStore.addMapping(name1, name2);
                }
            }
            if(leftTree.getParent() != null && rightTree.getParent() != null) {
                //the commas follow the parameter in the parameter list
                int index1 = leftTree.getParent().getChildPosition(leftTree);
                int index2 = rightTree.getParent().getChildPosition(rightTree);
                if(leftTree.getParent().getChildren().size() > index1+1 && leftTree.getParent().getChild(index1+1).getType().name.equals(LANG1.COMMA) &&
                        rightTree.getParent().getChildren().size() > index2+1 && rightTree.getParent().getChild(index2+1).getType().name.equals(LANG2.COMMA)) {
                    Tree t1 = leftTree.getParent().getChild(index1+1);
                    Tree t2 = rightTree.getParent().getChild(index2+1);
                    mappingStore.addMapping(t1,t2);
                }
                if(leftTree.getParent().getChildren().size() > index1+2 && leftTree.getParent().getChild(index1+2).getType().name.equals(LANG1.COMMA) &&
                        rightTree.getParent().getChildren().size() > index2+2 && rightTree.getParent().getChild(index2+2).getType().name.equals(LANG2.COMMA)) {
                    Tree t1 = leftTree.getParent().getChild(index1+2);
                    Tree t2 = rightTree.getParent().getChild(index2+2);
                    mappingStore.addMapping(t1,t2);
                }
                boolean objectPatterns = leftTree.getParent().getType().name.equals(LANG1.OBJECT_PATTERN) && rightTree.getParent().getType().name.equals(LANG2.OBJECT_PATTERN);
                //the elements of a tuple parameter, i.e., [owner, repo, issueNumber]: [string, string, number]
                boolean arrayPatterns = leftTree.getParent().getType().name.equals(LANG1.ARRAY_PATTERN) && rightTree.getParent().getType().name.equals(LANG2.ARRAY_PATTERN);
                if(objectPatterns || arrayPatterns) {
                    mappingStore.addMapping(leftTree.getParent(),rightTree.getParent());
                    com.github.gumtreediff.utils.Pair<Tree,Tree> matched = objectPatterns ?
                            Helpers.findPairOfType(leftTree.getParent(),rightTree.getParent(), LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE) :
                            Helpers.findPairOfType(leftTree.getParent(),rightTree.getParent(), LANG1.OPENING_SQUARE_BRACKET, LANG2.OPENING_SQUARE_BRACKET);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = objectPatterns ?
                            Helpers.findPairOfType(leftTree.getParent(),rightTree.getParent(), LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE) :
                            Helpers.findPairOfType(leftTree.getParent(),rightTree.getParent(), LANG1.CLOSING_SQUARE_BRACKET, LANG2.CLOSING_SQUARE_BRACKET);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    Tree requiredParameter1 = leftTree.getParent().getParent();
                    Tree requiredParameter2 = rightTree.getParent().getParent();
                    //the whole pattern parameter of the paired entries, i.e., { onClick, ...other } = {} -> { onClick, ...other }: IGetItemPropsOptions<Item> = {} as any
                    if(requiredParameter1 != null && requiredParameter2 != null && isParameterWrapper(requiredParameter1, LANG1) && isParameterWrapper(requiredParameter2, LANG2)) {
                        mappingStore.addMapping(requiredParameter1,requiredParameter2);
                        //the optional pattern parameters, i.e., { minimize, maximize }?: Omit<EvaluateRollParams, "async"> (pf2e 4a785a63 roll.d.ts)
                        com.github.gumtreediff.utils.Pair<Tree,Tree> optionals = Helpers.findPairOfType(requiredParameter1, requiredParameter2, LANG1.OPTIONAL_KEYWORD, LANG2.OPTIONAL_KEYWORD);
                        if(optionals != null) {
                            mappingStore.addMapping(optionals.first, optionals.second);
                        }
                        matchTypeAnnotations(requiredParameter1, requiredParameter2, mappingStore);
                        processPatternDefault(requiredParameter1, requiredParameter2, mappingStore);
                        mapFollowingComma(requiredParameter1, requiredParameter2, mappingStore);
                    }
                }
            }
            if(leftVarDecl.getInitializer() != null && rightVarDecl.getInitializer() != null) {
                Tree leftInitializerTree =  TreeUtilFunctions.findByLocationInfo(srcTree,leftVarDecl.getInitializer().getLocationInfo(),LANG1);
                Tree rightInitializerTree = TreeUtilFunctions.findByLocationInfo(dstTree,rightVarDecl.getInitializer().getLocationInfo(),LANG2);
                if (leftInitializerTree == null || rightInitializerTree == null) return;
                if (TreeUtilFunctions.isIsomorphicTo(leftInitializerTree, rightInitializerTree))
                    mappingStore.addMappingRecursively(leftInitializerTree, rightInitializerTree);
                else {
                    new LeafMatcher(LANG1, LANG2).match(leftInitializerTree, rightInitializerTree,mappingStore);
                    mappingStore.addMapping(leftInitializerTree, rightInitializerTree);
                }
                if(leftInitializerTree.getParent().getType().name.equals(LANG1.DEFAULT_PARAMETER) && rightInitializerTree.getParent().getType().name.equals(LANG2.DEFAULT_PARAMETER)) {
                    mappingStore.addMapping(leftInitializerTree.getParent(), rightInitializerTree.getParent());
                }
                int leftPosition = leftInitializerTree.positionInParent();
                int rightPosition = rightInitializerTree.positionInParent();
                if(leftPosition > 0 && rightPosition > 0) {
                    Tree previousLeft = leftInitializerTree.getParent().getChild(leftPosition-1);
                    Tree previousRight = rightInitializerTree.getParent().getChild(rightPosition-1);
                    if(previousLeft.getType().name.equals(LANG1.AFFECTATION_OPERATOR) && previousRight.getType().name.equals(LANG2.AFFECTATION_OPERATOR)) {
                        mappingStore.addMapping(previousLeft, previousRight);
                    }
                    if(previousLeft.getType().name.equals(LANG1.EQUAL_OPERATOR) && previousRight.getType().name.equals(LANG2.EQUAL_OPERATOR)) {
                        mappingStore.addMapping(previousLeft, previousRight);
                        //the parameter with the default value, i.e., port = 0 as JavaScript assignment_pattern and TypeScript required_parameter
                        Tree parameter1 = leftInitializerTree.getParent();
                        Tree parameter2 = rightInitializerTree.getParent();
                        if(!mappingStore.isSrcMapped(parameter1) && !mappingStore.isDstMapped(parameter2)) {
                            mappingStore.addMapping(parameter1, parameter2);
                        }
                    }
                }
            }
        }
    }
}
