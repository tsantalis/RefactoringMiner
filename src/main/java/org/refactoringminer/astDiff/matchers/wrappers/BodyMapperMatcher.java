package org.refactoringminer.astDiff.matchers.wrappers;

import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.utils.Pair;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.decomposition.*;
import gr.uom.java.xmi.decomposition.replacement.CompositeReplacement;
import gr.uom.java.xmi.decomposition.replacement.JsxElementReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.diff.ExtractVariableRefactoring;
import gr.uom.java.xmi.diff.UMLAnonymousClassDiff;
import gr.uom.java.xmi.diff.UMLClassDiff;

import org.refactoringminer.api.Refactoring;
import org.refactoringminer.astDiff.matchers.statement.CompositeMatcher;
import org.refactoringminer.astDiff.matchers.statement.IgnoringCommentsLeafMatcher;
import org.refactoringminer.astDiff.matchers.statement.LeafMatcher;
import org.refactoringminer.astDiff.models.DeferredFlattenings;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.models.OptimizationData;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.Helpers;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;
import org.refactoringminer.util.PathFileUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* Created by pourya on 2024-05-22*/
public class BodyMapperMatcher extends OptimizationAwareMatcher {


    protected final UMLOperationBodyMapper bodyMapper;
    private AnonymousClassMembers anonymousClassMembers;
    protected final boolean isPartOfExtractedMethod;
    protected final Constants LANG1;
    protected final Constants LANG2;

    public BodyMapperMatcher(UMLOperationBodyMapper bodyMapper, boolean isPartOfExtractedMethod, Constants LANG1, Constants LANG2) {
        this.bodyMapper = bodyMapper;
        this.isPartOfExtractedMethod = isPartOfExtractedMethod;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }
    public BodyMapperMatcher(OptimizationData optimizationData, UMLOperationBodyMapper bodyMapper, boolean isPartOfExtractedMethod, Constants LANG1, Constants LANG2) {
        super(optimizationData);
        this.bodyMapper = bodyMapper;
        this.isPartOfExtractedMethod = isPartOfExtractedMethod;
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }

    @Override
    public void matchAndUpdateOptimizationStore(Tree srcTree, Tree dstTree, ExtendedMultiMappingStore mappingStore) {
        processBodyMapper(srcTree,dstTree,bodyMapper,mappingStore,isPartOfExtractedMethod);
    }
    private void processBodyMapper(Tree srcTree, Tree dstTree, UMLOperationBodyMapper bodyMapper, ExtendedMultiMappingStore mappingStore, boolean isPartOfExtractedMethod) {
        //the functions declared in the callbacks of test suites and tests, matched by the model
        for (UMLOperationBodyMapper nestedOperationMapper : bodyMapper.getNestedOperationMappers()) {
            new MethodMatcher(optimizationData, nestedOperationMapper, LANG1, LANG2).match(srcTree, dstTree, mappingStore);
        }
        //the types declared in the callbacks of test suites and tests, matched by the model
        for (UMLClassDiff nestedClassDiff : bodyMapper.getNestedClassDiffs()) {
            new ClassDiffMatcher(optimizationData, nestedClassDiff, true, Collections.emptyList(), LANG1, LANG2).match(srcTree, dstTree, mappingStore);
        }
        //the type aliases declared in the functions and callbacks, paired by the model
        if (bodyMapper.getTypeAliasListDiff().isPresent()) {
            new ClassDeclarationMatcher(optimizationData, null, LANG1, LANG2).processTypeAliasList(srcTree, dstTree, bodyMapper.getTypeAliasListDiff().get(), mappingStore);
        }
        if (bodyMapper.getAnonymousClassDiffs() != null) {
            for (UMLAnonymousClassDiff anonymousClassDiff : bodyMapper.getAnonymousClassDiffs()) {
                new ClassAttrMatcher(optimizationData, anonymousClassDiff, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                for (UMLOperationBodyMapper umlOperationBodyMapper : anonymousClassDiff.getOperationBodyMapperList()) {
                    new MethodMatcher(optimizationData, umlOperationBodyMapper, LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                }
                for (UMLClassDiff nestedClassDiff : anonymousClassDiff.getNestedClassDiffList()) {
                    new ClassDiffMatcher(optimizationData, nestedClassDiff, true, Collections.emptyList(), LANG1, LANG2).match(srcTree, dstTree, mappingStore);
                }
                //the comments inside the anonymous class, which are not inside its operations
                new CommentMatcher(optimizationData, anonymousClassDiff.getCommentListDiff(), LANG1, LANG2).match(srcTree,dstTree,mappingStore);
                if(Constants.isCrossLanguage(LANG1, LANG2)) {
                    Tree anonymousClass1 = TreeUtilFunctions.findByLocationInfo(srcTree, anonymousClassDiff.getOriginalClass().getLocationInfo(), LANG1, LANG1.ANONYMOUS_CLASS_DECLARATION);
                    Tree object2 = TreeUtilFunctions.findByLocationInfo(dstTree, anonymousClassDiff.getNextClass().getLocationInfo(), LANG2, LANG2.OBJECT_LITERAL);
                    JavaToKotlinMigration.handleAnonymousClassToObjectMapping(mappingStore, anonymousClass1, object2, LANG1, LANG2, optimizationData.getDeferredFlattenings());
                }
                //the object literals of JavaScript and TypeScript and the dictionaries of Python, which the anonymous classes of the other languages are not
                if(!hasObjectLiterals(anonymousClassDiff.getOriginalClass().getLocationInfo().getFilePath()) || !hasObjectLiterals(anonymousClassDiff.getNextClass().getLocationInfo().getFilePath())) {
                    continue;
                }
                Tree srcTypeDeclaration = TreeUtilFunctions.findByLocationInfo(srcTree,anonymousClassDiff.getOriginalClass().getLocationInfo(),LANG1,LANG1.OBJECT,LANG1.DICTIONARY);
                Tree dstTypeDeclaration = TreeUtilFunctions.findByLocationInfo(dstTree,anonymousClassDiff.getNextClass().getLocationInfo(),LANG2,LANG2.OBJECT,LANG2.DICTIONARY);
                if(srcTypeDeclaration != null && dstTypeDeclaration != null) {
                    Tree object1 = srcTypeDeclaration;
                    Tree object2 = dstTypeDeclaration;
                    mappingStore.addMapping(object1,object2);
                    com.github.gumtreediff.utils.Pair<Tree,Tree> opening = Helpers.findPairOfType(object1,object2, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                    if (opening != null) {
                        mappingStore.addMapping(opening.first,opening.second);
                    }
                    com.github.gumtreediff.utils.Pair<Tree,Tree> closing = Helpers.findPairOfType(object1,object2, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                    if (closing != null) {
                        mappingStore.addMapping(closing.first,closing.second);
                    }
                    MethodMatcher.processObjectLiteralWithinMethodCall(object1, object2, mappingStore, LANG1, LANG2);
                }
            }
        }
        Set<AbstractCodeMapping> mappingSet = bodyMapper.getMappings();
        ArrayList<AbstractCodeMapping> mappings = new ArrayList<>(mappingSet);
        for (AbstractCodeMapping abstractCodeMapping : mappings) {
            //the statements replaced by a C++ status macro are matched with the macro in the model, but their syntax has nothing in common with the macro call,
            //i.e., if (x.empty()) { return absl::InternalError("..."); } and TF_RET_CHECK(!x.empty()) << "...", so the AST diff does not match their nodes
            if (containsReplacementOfType(abstractCodeMapping, ReplacementType.CONDITIONAL_RETURN_REPLACED_WITH_CHECK_MACRO) ||
                    containsReplacementOfType(abstractCodeMapping, ReplacementType.STATUS_OR_DECLARATION_REPLACED_WITH_ASSIGN_OR_RETURN))
                continue;
            if (abstractCodeMapping instanceof LeafMapping) {
                if (optimizationData.getProcessedLeafMappings().add(abstractCodeMapping)) {
                    processLeafMapping(srcTree,dstTree,abstractCodeMapping,bodyMapper,mappingStore, isPartOfExtractedMethod);
                    //the JSX elements paired by the model are matched as their diff pairs their attributes and children
                    for (Replacement replacement : abstractCodeMapping.getReplacements()) {
                        if (replacement instanceof JsxElementReplacement jsxElementReplacement)
                            new JsxElementDiffMatcher(srcTree, dstTree, mappingStore, LANG1, LANG2).match(jsxElementReplacement.getDiff());
                    }
                    if (containsReplacementOfType(abstractCodeMapping, ReplacementType.ARGUMENT_REPLACED_WITH_RIGHT_HAND_SIDE_OF_ASSIGNMENT_EXPRESSION)) {
                        Tree srcStatementNode = TreeUtilFunctions.findByLocationInfo(srcTree, abstractCodeMapping.getFragment1().getLocationInfo(), LANG1);
                        Tree dstStatementNode = TreeUtilFunctions.findByLocationInfo(dstTree, abstractCodeMapping.getFragment2().getLocationInfo(), LANG2);
                        if (srcStatementNode != null && dstStatementNode != null)
                            alignAssignmentReplacedWithSetterCall(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2);
                    }
                }
            }
            else if (abstractCodeMapping instanceof CompositeStatementObjectMapping)
                processCompositeMapping(srcTree,dstTree,abstractCodeMapping,bodyMapper,mappingStore);
        }
        if (Constants.isCrossLanguage(LANG1, LANG2) && bodyMapper.getOperationInvocation() != null)
            processAnonymousArgumentReplacedWithLambda(srcTree, dstTree, bodyMapper, mappingStore);
        //the model relates the docs only when doc elements moved along with the code, i.e., not two unrelated Python docstrings
        if (isPartOfExtractedMethod && bodyMapper.getJavadocDiff().isPresent())
            new JavaDocMatcher(optimizationData, bodyMapper.getContainer1().getJavadoc(), bodyMapper.getContainer2().getJavadoc(), bodyMapper.getJavadocDiff(), LANG1, LANG2).match(srcTree,dstTree,mappingStore);
        new CommentMatcher(optimizationData, bodyMapper.getCommentListDiff(), LANG1, LANG2).match(srcTree,dstTree,mappingStore);

    }

    private static boolean containsReplacementOfType(AbstractCodeMapping mapping, ReplacementType type) {
        for (Replacement replacement : mapping.getReplacements()) {
            if (replacement.getType().equals(type))
                return true;
        }
        return false;
    }

    //object.name = value replaced with object._set('name', value), where the values are mapped
    protected static void alignAssignmentWithSetterCall(Tree value1, Tree value2, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        Tree assignment1 = value1.getParent();
        Tree arguments2 = value2.getParent();
        Tree call2 = arguments2.getParent();
        //remove the arguments node, so that the values have mapped parents and are not reported as moved
        Set<Tree> srcs = mappingStore.getSrcs(arguments2);
        if(srcs != null) {
            for(Tree src : new ArrayList<>(srcs)) {
                mappingStore.removeMapping(src, arguments2);
            }
        }
        int index = call2.getChildPosition(arguments2);
        call2.getChildren().remove(index);
        for(Tree argumentChild : new ArrayList<>(arguments2.getChildren())) {
            call2.insertChild(argumentChild, index++);
        }
        mappingStore.addMapping(assignment1, call2);
        if(assignment1.getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT) && call2.getParent().getType().name.equals(LANG2.EXPRESSION_STATEMENT)) {
            Tree statement1 = assignment1.getParent();
            Tree statement2 = call2.getParent();
            mappingStore.addMapping(statement1, statement2);
            com.github.gumtreediff.utils.Pair<Tree,Tree> semicolons = Helpers.findPairOfType(statement1, statement2,LANG1.SEMICOLON,LANG2.SEMICOLON);
            if (semicolons != null) {
                mappingStore.addMapping(semicolons.first, semicolons.second);
            }
        }
    }

    //aligns the statements of a leaf mapping where object.name = value; is replaced with object._set('name', value);
    private static void alignAssignmentReplacedWithSetterCall(Tree statement1, Tree statement2, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        if(!statement1.getType().name.equals(LANG1.EXPRESSION_STATEMENT) || !statement2.getType().name.equals(LANG2.EXPRESSION_STATEMENT) ||
                statement1.getChildren().isEmpty() || statement2.getChildren().isEmpty()) {
            return;
        }
        Tree assignment1 = statement1.getChild(0);
        Tree call2 = statement2.getChild(0);
        if(!assignment1.getType().name.equals(LANG1.ASSIGNMENT_EXPRESSION) || !call2.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            return;
        }
        Tree arguments2 = TreeUtilFunctions.findChildByType(call2, LANG2.METHOD_INVOCATION_ARGUMENTS);
        if(arguments2 == null || !propertyNamePassedAsArgument(assignment1, arguments2, LANG1, LANG2)) {
            return;
        }
        Tree value1 = assignment1.getChild(assignment1.getChildren().size()-1);
        for(Tree argument2 : arguments2.getChildren()) {
            if(value1.isIsomorphicTo(argument2)) {
                mappingStore.addMappingRecursively(value1, argument2);
                alignAssignmentWithSetterCall(value1, argument2, mappingStore, LANG1, LANG2);
                return;
            }
        }
    }

    private static boolean stringArgument(Tree arguments, String value, Constants LANG) {
        for(Tree argument : arguments.getChildren()) {
            if(argument.getType().name.equals(LANG.STRING)) {
                for(Tree stringChild : argument.getChildren()) {
                    if(stringChild.getLabel().equals(value)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    //the name of the assigned property is passed as a string argument, i.e., object.name = value replaced with object._set('name', value)
    protected static boolean propertyNamePassedAsArgument(Tree assignment1, Tree arguments2, Constants LANG1, Constants LANG2) {
        Tree leftHandSide1 = assignment1.getChild(0);
        if(!leftHandSide1.getType().name.equals(LANG1.MEMBER_EXPRESSION) || leftHandSide1.getChildren().isEmpty()) {
            return false;
        }
        Tree property1 = leftHandSide1.getChild(leftHandSide1.getChildren().size()-1);
        if(!property1.getType().name.equals(LANG1.PROPERTY_IDENTIFIER)) {
            return false;
        }
        return stringArgument(arguments2, property1.getLabel(), LANG2);
    }

    //post-processing of the call site of the inlined method, whose argument is an anonymous class replaced with a lambda,
    //i.e., pushExecutorExecute(new NamedRunnable("OkHttp %s", connectionName) {...}) inlined as pushExecutor.execute("OkHttp $connectionName") {...}
    private void processAnonymousArgumentReplacedWithLambda(Tree srcTree, Tree dstTree, UMLOperationBodyMapper bodyMapper, ExtendedMultiMappingStore mappingStore) {
        //the extracted method mapper shares container1 with its parent mapper, while the call site is in container2 of the parent mapper
        if (bodyMapper.getParentMapper() != null && bodyMapper.getContainer1().equals(bodyMapper.getParentMapper().getContainer1())) {
            processAnonymousArgumentReplacedWithLambdaInExtractedMethod(srcTree, dstTree, bodyMapper, mappingStore);
            return;
        }
        //the call site in another file than the inlined method, i.e., a method moved to another file and inlined, is not in the tree
        if (!bodyMapper.getOperationInvocation().getLocationInfo().getFilePath().equals(bodyMapper.getContainer1().getLocationInfo().getFilePath()))
            return;
        //the call site is a method call with the anonymous class creation as argument, i.e., not the inlined constructor call new PingRunnable(true, a, b)
        if (bodyMapper.getOperationInvocation() instanceof ObjectCreation)
            return;
        Tree call1 = TreeUtilFunctions.findByLocationInfo(srcTree, bodyMapper.getOperationInvocation().getLocationInfo(), LANG1, LANG1.METHOD_INVOCATION);
        if (call1 == null)
            return;
        for (AbstractCodeMapping mapping : bodyMapper.getMappings()) {
            if (mapping instanceof LeafMapping && mapping.getReplacements().stream().anyMatch(r -> r.getType().equals(Replacement.ReplacementType.VARIABLE_REPLACED_WITH_LAMBDA))) {
                Tree dstStatementNode = TreeUtilFunctions.findByLocationInfo(dstTree, mapping.getFragment2().getLocationInfo(), LANG2);
                if (dstStatementNode != null) {
                    JavaToKotlinMigration.handleAnonymousArgumentReplacedWithLambda(mappingStore, call1, dstStatementNode, LANG1, LANG2, optimizationData.getDeferredFlattenings());
                }
            }
        }
    }

    //post-processing of the call site of the extracted method, whose argument is a lambda replacing an anonymous class passed as argument in the extracted statement,
    //i.e., pushExecutor.execute(new NamedRunnable("OkHttp %s", connectionName) {...}) extracted as pushExecutorExecute("OkHttp $connectionName") {...}
    private void processAnonymousArgumentReplacedWithLambdaInExtractedMethod(Tree srcTree, Tree dstTree, UMLOperationBodyMapper bodyMapper, ExtendedMultiMappingStore mappingStore) {
        //the call site in another file than the extracted method, i.e., a method extracted and moved to another file, is not in the tree
        if (!bodyMapper.getOperationInvocation().getLocationInfo().getFilePath().equals(bodyMapper.getContainer2().getLocationInfo().getFilePath()))
            return;
        Tree callSite2 = TreeUtilFunctions.findByLocationInfo(dstTree, bodyMapper.getOperationInvocation().getLocationInfo(), LANG2, LANG2.METHOD_INVOCATION);
        if (callSite2 == null)
            return;
        for (AbstractCodeMapping mapping : bodyMapper.getMappings()) {
            if (mapping instanceof LeafMapping && mapping.getReplacements().stream().anyMatch(r -> r.getType().equals(Replacement.ReplacementType.ANONYMOUS_CLASS_DECLARATION_REPLACED_WITH_LAMBDA))) {
                AbstractCall invocation1 = mapping.getFragment1().invocationCoveringEntireFragment();
                if (invocation1 == null)
                    continue;
                Tree call1 = TreeUtilFunctions.findByLocationInfo(srcTree, invocation1.getLocationInfo(), LANG1, LANG1.METHOD_INVOCATION);
                Tree dstStatementNode = TreeUtilFunctions.findByLocationInfo(dstTree, mapping.getFragment2().getLocationInfo(), LANG2);
                if (call1 != null && dstStatementNode != null) {
                    JavaToKotlinMigration.handleAnonymousArgumentReplacedWithLambdaInExtractedMethod(mappingStore, call1, dstStatementNode, callSite2, LANG1, LANG2, optimizationData.getDeferredFlattenings());
                }
            }
        }
    }

    private void processCompositeMapping(Tree srcTree, Tree dstTree, AbstractCodeMapping abstractCodeMapping, UMLOperationBodyMapper bodyMapper, ExtendedMultiMappingStore mappingStore) {
        CompositeStatementObjectMapping compositeStatementObjectMapping = (CompositeStatementObjectMapping) abstractCodeMapping;
        LocationInfo srcLocationInfo = compositeStatementObjectMapping.getFragment1().getLocationInfo();
        Tree srcStatementNode = TreeUtilFunctions.findByLocationInfo(srcTree,srcLocationInfo,LANG1);
        LocationInfo dstLocationInfo = compositeStatementObjectMapping.getFragment2().getLocationInfo();
        Tree dstStatementNode = TreeUtilFunctions.findByLocationInfo(dstTree,dstLocationInfo,LANG2);
        //the Kotlin else branch has the same range as the nested if of an else if, i.e., if (a) {...} else if (b) {...}
        //in a cross-language diff, the else branch is flattened by JavaToKotlinMigration.handleElseIfMapping, as Java has no counterpart
        if (!Constants.isCrossLanguage(LANG1, LANG2) && compositeStatementObjectMapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
                srcStatementNode != null && srcStatementNode.getType().name.equals(LANG1.CONTROL_STRUCTURE_BODY) &&
                srcStatementNode.getChildren().size() == 1 && srcStatementNode.getChild(0).getType().name.equals(LANG1.IF_STATEMENT)) {
            srcStatementNode = srcStatementNode.getChild(0);
        }
        if (!Constants.isCrossLanguage(LANG1, LANG2) && compositeStatementObjectMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
                dstStatementNode != null && dstStatementNode.getType().name.equals(LANG2.CONTROL_STRUCTURE_BODY) &&
                dstStatementNode.getChildren().size() == 1 && dstStatementNode.getChild(0).getType().name.equals(LANG2.IF_STATEMENT)) {
            dstStatementNode = dstStatementNode.getChild(0);
        }
        //the statements of a lambda aligned with a Java Block are moved to the lambda_literal including the braces of the block, i.e., synchronized(this) {...}
        if(Constants.isCrossLanguage(LANG1, LANG2) && dstStatementNode != null && dstLocationInfo.getCodeElementType().equals(CodeElementType.BLOCK) &&
                !dstStatementNode.getType().name.equals(LANG2.STATEMENTS) &&
                dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.LAMBDA_LITERAL)) {
            Tree lambdaLiteral2 = dstStatementNode.getParent();
            Tree first2 = lambdaLiteral2.getChild(0);
            Tree last2 = lambdaLiteral2.getChild(lambdaLiteral2.getChildren().size() - 1);
            if(first2.getPos() == dstLocationInfo.getStartOffset() && last2.getEndPos() == dstLocationInfo.getEndOffset()) {
                //the lambda_literal matching the body of an anonymous class method is mapped to the anonymous class, and the method body is deleted
                Set<Tree> lambdaSrcs = mappingStore.getSrcs(lambdaLiteral2);
                if(lambdaSrcs != null && srcStatementNode != null && !lambdaSrcs.contains(srcStatementNode))
                    return;
                dstStatementNode = lambdaLiteral2;
            }
        }
        if(Constants.isCrossLanguage(LANG1, LANG2) && srcStatementNode != null && dstStatementNode != null &&
                srcStatementNode.getType().name.equals(LANG1.IF_STATEMENT) && dstLocationInfo.getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
            //the Kotlin else-if is nested in a control_structure_body with the same range, which is located instead of the if_expression
            dstStatementNode = JavaToKotlinMigration.handleElseIfMapping(mappingStore, dstStatementNode, LANG2, optimizationData.getDeferredFlattenings());
        }
        {
            if (srcStatementNode == null || dstStatementNode == null)
                return;
            if (srcStatementNode.getType().name.equals(dstStatementNode.getType().name)) {
                mappingStore.addMapping(srcStatementNode,dstStatementNode);
                if(LANG1.isRust() && LANG2.isRust()) {
                    Tree srcParent = srcStatementNode.getParent();
                    Tree dstParent = dstStatementNode.getParent();
                    //the ? after two Rust composites, i.e., match x { ... }?
                    while(srcParent.getType().name.equals(LANG1.TRY_EXPRESSION) && dstParent.getType().name.equals(LANG2.TRY_EXPRESSION)) {
                        mappingStore.addMapping(srcParent, dstParent);
                        Helpers.matchKeywords(srcParent, dstParent, mappingStore);
                        srcParent = srcParent.getParent();
                        dstParent = dstParent.getParent();
                    }
                    //the statements of two Rust expressions without a ;, i.e., if x { ... } and match x { ... }
                    if(srcParent.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && dstParent.getType().name.equals(LANG2.EXPRESSION_STATEMENT)) {
                        mappingStore.addMapping(srcParent, dstParent);
                    }
                    Helpers.matchKeywords(srcStatementNode, dstStatementNode, mappingStore);
                    //the arms of a match or of a macro call, i.e., cfg_select! { ... }, and the pattern of an arm with its guard, i.e., Some(x) if x > 0
                    for(String type : new String[] {LANG1.MATCH_BLOCK, LANG1.TOKEN_TREE, LANG1.MATCH_PATTERN}) {
                        Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode, dstStatementNode, type, type);
                        if(matched != null) {
                            mappingStore.addMapping(matched.first, matched.second);
                            Helpers.matchKeywords(matched.first, matched.second, mappingStore);
                        }
                    }
                    //the label of a loop or block, i.e., 'main: loop { ... }
                    Helpers.matchChildrenOfTypes(srcStatementNode, dstStatementNode, LANG1, LANG2, mappingStore, LANG1.LABEL);
                    if(srcStatementNode.getType().name.equals(LANG1.UNSAFE_BLOCK) && dstStatementNode.getType().name.equals(LANG2.UNSAFE_BLOCK)) {
                        Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode, dstStatementNode, LANG1.STATEMENT_BLOCK, LANG2.STATEMENT_BLOCK);
                        if(matched != null)
                            mappingStore.addMapping(matched.first, matched.second);
                    }
                }
                if(isStatementBlock(srcStatementNode, LANG1) && isStatementBlock(dstStatementNode, LANG2)) {
                    matchBraces(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2);
                }
                if(LANG1.isKeywordBlock(srcStatementNode.getType().name) && LANG2.isKeywordBlock(dstStatementNode.getType().name)) {
                    //the keywords of the blocks of the same kind, i.e., checked in checked { ... }, and checked -> unchecked, which is an update
                    mappingStore.addMapping(srcStatementNode.getChild(0), dstStatementNode.getChild(0));
                }
                if(srcStatementNode.getType().name.equals(LANG1.CLASS_BLOCK) && dstStatementNode.getType().name.equals(LANG2.CLASS_BLOCK) &&
                        srcStatementNode.getParent().getType().name.equals(LANG1.ELSE) && dstStatementNode.getParent().getType().name.equals(LANG2.ELSE)) {
                    //the else blocks are mapped by the model, even when they belong to different clauses, i.e., an elif is added before the else
                    Tree else1 = srcStatementNode.getParent();
                    Tree else2 = dstStatementNode.getParent();
                    mappingStore.addMapping(else1, else2);
                    Pair<Tree, Tree> elses = Helpers.findPairOfType(else1, else2, LANG1.ELSE_KEYWORD, LANG2.ELSE_KEYWORD);
                    if (elses != null) {
                        mappingStore.addMapping(elses.first,elses.second);
                    }
                }
                if(srcStatementNode.getType().name.equals(LANG1.COMPOUND_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.COMPOUND_STATEMENT)) {
                    Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                }
                //the composite is the only statement of the statements node, while a block is the statements node itself
                if(srcStatementNode.getType().name.equals(LANG1.STATEMENTS) && dstStatementNode.getType().name.equals(LANG2.STATEMENTS) && !srcLocationInfo.getCodeElementType().equals(CodeElementType.BLOCK)) {
                    Tree srcFirstChild = srcStatementNode.getChild(0);
                    Tree dstFirstChild = dstStatementNode.getChild(0);
                    mappingStore.addMapping(srcFirstChild, dstFirstChild);
                    if (srcFirstChild.getType().name.equals(LANG1.WHEN_EXPRESSION) && dstFirstChild.getType().name.equals(LANG1.WHEN_EXPRESSION)) {
                        Pair<Tree, Tree> matched = Helpers.findPairOfType(srcFirstChild,dstFirstChild, LANG1.WHEN_SUBJECT, LANG2.WHEN_SUBJECT);
                        if (matched != null) {
                            mappingStore.addMapping(matched.first,matched.second);
                        }
                    }
                    if (srcFirstChild.getType().name.equals(LANG1.FOR_STATEMENT) && dstFirstChild.getType().name.equals(LANG2.FOR_STATEMENT)) {
                        Pair<Tree, Tree> matched = Helpers.findPairOfType(srcFirstChild,dstFirstChild, LANG1.COLLECTION_ITERATED, LANG2.COLLECTION_ITERATED);
                        if (matched != null) {
                            mappingStore.addMapping(matched.first,matched.second);
                        }
                    }
                }
                //the async keyword of an asynchronous for or with statement, and the clause holding the with items, i.e., async with timeout(5), connect(url) as connection: ...
                Pair<Tree, Tree> asyncKeywords = Helpers.findPairOfType(srcStatementNode, dstStatementNode, LANG1.ASYNC_KEYWORD, LANG2.ASYNC_KEYWORD);
                if (asyncKeywords != null) {
                    mappingStore.addMapping(asyncKeywords.first, asyncKeywords.second);
                }
                if (srcStatementNode.getType().name.equals(LANG1.WITH_STATEMENT)) {
                    Pair<Tree, Tree> withClauses = Helpers.findPairOfType(srcStatementNode, dstStatementNode, LANG1.WITH_CLAUSE, LANG2.WITH_CLAUSE);
                    if (withClauses != null) {
                        mappingStore.addMapping(withClauses.first, withClauses.second);
                    }
                }
                if(compositeStatementObjectMapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) &&
                        compositeStatementObjectMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT) &&
                        srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION) && dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION) &&
                        srcStatementNode.getChildren().size() > 1 && dstStatementNode.getChildren().size() > 1) {
                    //handle ignoreIoException {} in Kotlin to Kotlin
                    processCallExpressionsModeledAsCompositeStatements(mappingStore, srcStatementNode, dstStatementNode);
                }
                if(compositeStatementObjectMapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
                        compositeStatementObjectMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
                        srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION) && dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION) &&
                        srcStatementNode.getChildren().size() > 1 && dstStatementNode.getChildren().size() > 1 &&
                        JavaToKotlinMigration.isRequireOrCheckCall(srcStatementNode, LANG1) && JavaToKotlinMigration.isRequireOrCheckCall(dstStatementNode, LANG2)) {
                    //handle require/check(condition) {} in Kotlin to Kotlin
                    processCallExpressionsModeledAsCompositeStatements(mappingStore, srcStatementNode, dstStatementNode);
                }
                if(compositeStatementObjectMapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT) &&
                        compositeStatementObjectMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.SYNCHRONIZED_STATEMENT) &&
                        srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION) && dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION) &&
                        srcStatementNode.getChildren().size() > 1 && dstStatementNode.getChildren().size() > 1) {
                    //handle synchronized(lock) {} in Kotlin to Kotlin
                    processCallExpressionsModeledAsCompositeStatements(mappingStore, srcStatementNode, dstStatementNode);
                }
                if(srcStatementNode.getParent().getType().name.equals(LANG1.STATEMENTS) && dstStatementNode.getParent().getType().name.equals(LANG2.STATEMENTS) &&
                        correspondingParents(compositeStatementObjectMapping, bodyMapper)) {
                    Tree parent1 = srcStatementNode.getParent();
                    Tree parent2 = dstStatementNode.getParent();
                    mappingStore.addMapping(parent1, parent2);
                }
            }
            else if(isStatementBlock(srcStatementNode, LANG1) && isStatementBlock(dstStatementNode, LANG2)) {
                //a block whose keyword is added, removed or replaced, i.e., unsafe { ... } -> { ... }, is mapped with its braces
                mappingStore.addMapping(srcStatementNode, dstStatementNode);
                matchBraces(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2);
                return;
            }
            else if(Constants.isCrossLanguage(LANG1, LANG2)) {
                boolean skip = srcStatementNode.getType().name.equals(LANG1.BLOCK) && dstStatementNode.getType().name.equals(LANG2.STATEMENTS) && !dstStatementNode.getParent().getType().name.equals(LANG2.LAMBDA_LITERAL);
                if(!skip) {
                    //the Java finally block has no node for the finally keyword, so it is the counterpart of the statements of the Kotlin finally block,
                    //which are flattened into the try expression like the Java finally block in the try statement
                    Tree finallyStatements2 = srcStatementNode.getType().name.equals(LANG1.BLOCK) && dstStatementNode.getType().name.equals(LANG2.FINALLY_BLOCK) ?
                            TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.STATEMENTS) : null;
                    if(finallyStatements2 != null) {
                        mappingStore.addMapping(srcStatementNode, finallyStatements2);
                        optimizationData.getDeferredFlattenings().flattenKeepingMappings(dstStatementNode.getParent(), dstStatementNode);
                        return;
                    }
                    mappingStore.addMapping(srcStatementNode, dstStatementNode);
                    JavaToKotlinMigration.handleCompositeMapping(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, optimizationData.getDeferredFlattenings());
                    return;
                }
            }
            //a Python elif clause is an if nested in the clause before it, like in the model, where each elif is mapped on its own
            if ((srcStatementNode.getType().name.equals(LANG1.IF_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.IF_STATEMENT)) ||
                    (srcStatementNode.getType().name.equals(LANG1.ELSE_IF) && dstStatementNode.getType().name.equals(LANG2.ELSE_IF))) {
                if(srcStatementNode.getParent().getType().name.equals(LANG1.FIELD_DECLARATION) && dstStatementNode.getParent().getType().name.equals(LANG2.FIELD_DECLARATION)) {
                    //if expression is the initializer of a property declaration
                    mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
                }
                else if(srcStatementNode.getParent().getType().name.equals(LANG1.JUMP_EXPRESSION) && dstStatementNode.getParent().getType().name.equals(LANG2.JUMP_EXPRESSION)) {
                    mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
                    new KeywordMatcher(LANG1, LANG2, LANG1.JUMP_KEYWORD, LANG2.JUMP_KEYWORD, LANG1.RETURN_KEYWORD_LABEL).match(srcStatementNode.getParent(),dstStatementNode.getParent(),mappingStore);
                }
                else if(srcStatementNode.getParent().getType().name.equals(LANG1.STATEMENTS) && dstStatementNode.getParent().getType().name.equals(LANG2.STATEMENTS) &&
                        correspondingParents(abstractCodeMapping, bodyMapper)) {
                    mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
                }
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.ELSE, LANG2.ELSE);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                    Pair<Tree, Tree> elses = Helpers.findPairOfType(matched.first,matched.second, LANG1.ELSE_KEYWORD, LANG2.ELSE_KEYWORD);
                    if (elses != null) {
                        mappingStore.addMapping(elses.first,elses.second);
                    }
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.IF_KEYWORD, LANG2.IF_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                //the else keyword that is a child of the if statement, i.e., if (x) {...} else {...} in C#
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.ELSE_KEYWORD, LANG2.ELSE_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matchStatementParentheses(srcStatementNode, dstStatementNode, mappingStore);
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.ELIF_KEYWORD, LANG2.ELIF_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CONSTEXPR, LANG2.CONSTEXPR);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matchConditionClauses(srcStatementNode, dstStatementNode, mappingStore);
                Pair<Tree, Tree> parenthesized = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.PARENTHESIZED_EXPRESSION, LANG2.PARENTHESIZED_EXPRESSION);
                if (parenthesized != null) {
                    mappingStore.addMapping(parenthesized.first,parenthesized.second);
                    matched = Helpers.findPairOfType(parenthesized.first,parenthesized.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(parenthesized.first,parenthesized.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.WHEN_ENTRY) && dstStatementNode.getType().name.equals(LANG2.WHEN_ENTRY)) {
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.ARROW, LANG2.ARROW);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.WHEN_EXPRESSION) && dstStatementNode.getType().name.equals(LANG2.WHEN_EXPRESSION)) {
                if(srcStatementNode.getParent().getType().name.equals(LANG1.FIELD_DECLARATION) && dstStatementNode.getParent().getType().name.equals(LANG2.FIELD_DECLARATION)) {
                    //when expression is the initializer of a property declaration
                    mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
                }
                else if(srcStatementNode.getParent().getType().name.equals(LANG1.JUMP_EXPRESSION) && dstStatementNode.getParent().getType().name.equals(LANG2.JUMP_EXPRESSION)) {
                    mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
                    new KeywordMatcher(LANG1, LANG2, LANG1.JUMP_KEYWORD, LANG2.JUMP_KEYWORD, LANG1.RETURN_KEYWORD_LABEL).match(srcStatementNode.getParent(),dstStatementNode.getParent(),mappingStore);
                }
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.WHEN_SUBJECT, LANG2.WHEN_SUBJECT);
                if (matched != null) {
                    //when subject can be a property declaration, thus we need to match it recursively
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.FOR_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.FOR_STATEMENT)) {
                if(srcStatementNode.getParent() != null && srcStatementNode.getParent().getType().name.equals(LANG1.LABELED) &&
                        dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.LABELED)) {
                    mappingStore.addMapping(srcStatementNode.getParent(),dstStatementNode.getParent());
                    Pair<Tree, Tree> identifiers = Helpers.findPairOfType(srcStatementNode.getParent(),dstStatementNode.getParent(), LANG1.STATEMENT_IDENTIFIER, LANG2.STATEMENT_IDENTIFIER);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first,identifiers.second);
                    }
                    Pair<Tree, Tree> colons = Helpers.findPairOfType(srcStatementNode.getParent(),dstStatementNode.getParent(), LANG1.COLON, LANG2.COLON);
                    if (colons != null) {
                        mappingStore.addMapping(colons.first,colons.second);
                    }
                }
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.COLLECTION_ITERATED, LANG2.COLLECTION_ITERATED);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.FOR_KEYWORD, LANG2.FOR_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.SUBSCRIPT, LANG2.SUBSCRIPT);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CALL, LANG2.CALL);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.DECLARATION, LANG2.DECLARATION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.VARIABLE_DECLARATION, LANG2.VARIABLE_DECLARATION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.TUPLE_PATTERN, LANG2.TUPLE_PATTERN);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.PATTERN_LIST, LANG2.PATTERN_LIST);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                    //the tuple pattern within the targets, i.e., for i, (name, param) in enumerate(params)
                    Pair<Tree, Tree> tuplePatterns = Helpers.findPairOfType(matched.first,matched.second, LANG1.TUPLE_PATTERN, LANG2.TUPLE_PATTERN);
                    if (tuplePatterns != null) {
                        mappingStore.addMapping(tuplePatterns.first,tuplePatterns.second);
                    }
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.EMPTY_STATEMENT, LANG2.EMPTY_STATEMENT);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.SEMICOLON, LANG2.SEMICOLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.UPDATE_EXPRESSION, LANG2.UPDATE_EXPRESSION);
                if (matched != null) {
                    Tree t1 = matched.first;
                    Tree t2 = matched.second;
                    int index1 = t1.getParent().getChildPosition(t1);
                    int index2 = t2.getParent().getChildPosition(t2);
                    if(index1 > 0 && t1.getParent().getChild(index1-1).getType().name.equals(LANG1.SEMICOLON) &&
                            index2 > 0 && t2.getParent().getChild(index2-1).getType().name.equals(LANG2.SEMICOLON)) {
                        Tree tt1 = t1.getParent().getChild(index1-1);
                        Tree tt2 = t2.getParent().getChild(index2-1);
                        mappingStore.addMapping(tt1,tt2);
                    }
                }
                List<Pair<Tree, Tree>> matchedPairs = Helpers.findPairsOfType(srcStatementNode,dstStatementNode, LANG1.SEMICOLON, LANG2.SEMICOLON);
                for(int i=0; i<matchedPairs.size(); i++) {
                    mappingStore.addMapping(matchedPairs.get(i).first,matchedPairs.get(i).second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.LEXICAL_DECLARATION, LANG2.LEXICAL_DECLARATION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.FOR_RANGE_LOOP) && dstStatementNode.getType().name.equals(LANG2.FOR_RANGE_LOOP)) {
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.FOR_KEYWORD, LANG2.FOR_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.COLON, LANG2.COLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                    int index1 = srcStatementNode.getChildPosition(matched.first);
                    int index2 = dstStatementNode.getChildPosition(matched.second);
                    if(srcStatementNode.getChildren().size() > index1+1 && srcStatementNode.getChild(index1+1).getType().name.equals(LANG1.SIMPLE_NAME) &&
                            dstStatementNode.getChildren().size() > index2+1 && dstStatementNode.getChild(index2+1).getType().name.equals(LANG2.SIMPLE_NAME)) {
                        Tree t1 = srcStatementNode.getChild(index1+1);
                        Tree t2 = dstStatementNode.getChild(index2+1);
                        mappingStore.addMapping(t1,t2);
                    }
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.PLACEHOLDER_TYPE_SPECIFIER, LANG2.PLACEHOLDER_TYPE_SPECIFIER);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.STRUCTURED_BINDING_DECLARATOR, LANG2.STRUCTURED_BINDING_DECLARATOR);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.TEMPLATE_TYPE, LANG2.TEMPLATE_TYPE);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.TYPE_QUALIFIER, LANG2.TYPE_QUALIFIER);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.INITIALIZER_LIST, LANG2.INITIALIZER_LIST);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.TYPE_IDENTIFIER, LANG2.TYPE_IDENTIFIER);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.QUALIFIED_IDENTIFIER, LANG2.QUALIFIED_IDENTIFIER);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.REFERENCE_DECLARATOR, LANG2.REFERENCE_DECLARATOR);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.POINTER_DECLARATOR, LANG2.POINTER_DECLARATOR);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.BINARY_EXPRESSION, LANG2.BINARY_EXPRESSION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.POINTER_EXPRESSION, LANG2.POINTER_EXPRESSION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.SUBSCRIPT_EXPRESSION, LANG2.SUBSCRIPT_EXPRESSION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CONDITIONAL_EXPRESSION, LANG2.CONDITIONAL_EXPRESSION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.METHOD_INVOCATION, LANG2.METHOD_INVOCATION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.FIELD_EXPRESSION, LANG2.FIELD_EXPRESSION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.COMPOUND_LITERAL_EXPRESSION, LANG2.COMPOUND_LITERAL_EXPRESSION);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.PRIMITIVE_TYPE, LANG2.PRIMITIVE_TYPE);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
            }
            else if (srcStatementNode.getType().name.equals(LANG1.FOR_IN_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.FOR_IN_STATEMENT)) {
                if(srcStatementNode.getParent() != null && srcStatementNode.getParent().getType().name.equals(LANG1.LABELED) &&
                        dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.LABELED)) {
                    mappingStore.addMapping(srcStatementNode.getParent(),dstStatementNode.getParent());
                    Pair<Tree, Tree> identifiers = Helpers.findPairOfType(srcStatementNode.getParent(),dstStatementNode.getParent(), LANG1.STATEMENT_IDENTIFIER, LANG2.STATEMENT_IDENTIFIER);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first,identifiers.second);
                    }
                    Pair<Tree, Tree> colons = Helpers.findPairOfType(srcStatementNode.getParent(),dstStatementNode.getParent(), LANG1.COLON, LANG2.COLON);
                    if (colons != null) {
                        mappingStore.addMapping(colons.first,colons.second);
                    }
                }
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.FOR_KEYWORD, LANG2.FOR_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OF_KEYWORD, LANG2.OF_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.IN_KEYWORD, LANG2.IN_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                Pair<Tree, Tree> objectPattern = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OBJECT_PATTERN, LANG2.OBJECT_PATTERN);
                if (objectPattern != null) {
                    mappingStore.addMappingRecursively(objectPattern.first,objectPattern.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CONST_KEYWORD, LANG2.CONST_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.VAR_KEYWORD, LANG2.VAR_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.LET_KEYWORD, LANG2.LET_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.ARRAY_PATTERN, LANG2.ARRAY_PATTERN);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.SWITCH_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.SWITCH_STATEMENT)) {
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.SWITCH_KEYWORD, LANG2.SWITCH_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matchConditionClauses(srcStatementNode, dstStatementNode, mappingStore);
                matchStatementParentheses(srcStatementNode, dstStatementNode, mappingStore);
                Pair<Tree, Tree> parenthesized = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.PARENTHESIZED_EXPRESSION, LANG2.PARENTHESIZED_EXPRESSION);
                if (parenthesized != null) {
                    mappingStore.addMapping(parenthesized.first,parenthesized.second);
                    matched = Helpers.findPairOfType(parenthesized.first,parenthesized.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(parenthesized.first,parenthesized.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                }
                Pair<Tree, Tree> blocks = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.SWITCH_BODY, LANG2.SWITCH_BODY);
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
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.SWITCH_CASE) && dstStatementNode.getType().name.equals(LANG2.SWITCH_CASE)) {
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CASE_KEYWORD, LANG2.CASE_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.COLON, LANG2.COLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.SWITCH_DEFAULT) && dstStatementNode.getType().name.equals(LANG2.SWITCH_DEFAULT)) {
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.DEFAULT_KEYWORD, LANG2.DEFAULT_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.COLON, LANG2.COLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.WHILE_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.WHILE_STATEMENT)) {
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.WHILE_KEYWORD, LANG2.WHILE_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matchConditionClauses(srcStatementNode, dstStatementNode, mappingStore);
                matchStatementParentheses(srcStatementNode, dstStatementNode, mappingStore);
                Pair<Tree, Tree> parenthesized = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.PARENTHESIZED_EXPRESSION, LANG2.PARENTHESIZED_EXPRESSION);
                if (parenthesized != null) {
                    mappingStore.addMapping(parenthesized.first,parenthesized.second);
                    matched = Helpers.findPairOfType(parenthesized.first,parenthesized.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(parenthesized.first,parenthesized.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if (srcStatementNode.getType().name.equals(LANG1.DO_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.DO_STATEMENT)) {
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.WHILE_KEYWORD, LANG2.WHILE_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.DO_KEYWORD, LANG2.DO_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matchStatementParentheses(srcStatementNode, dstStatementNode, mappingStore);
                Pair<Tree, Tree> parenthesized = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.PARENTHESIZED_EXPRESSION, LANG2.PARENTHESIZED_EXPRESSION);
                if (parenthesized != null) {
                    mappingStore.addMapping(parenthesized.first,parenthesized.second);
                    matched = Helpers.findPairOfType(parenthesized.first,parenthesized.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    matched = Helpers.findPairOfType(parenthesized.first,parenthesized.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.SEMICOLON, LANG2.SEMICOLON);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if ((srcStatementNode.getType().name.equals(LANG1.FOREACH_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.FOREACH_STATEMENT)) ||
                    (srcStatementNode.getType().name.equals(LANG1.USING_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.USING_STATEMENT)) ||
                    (srcStatementNode.getType().name.equals(LANG1.LOCK_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.LOCK_STATEMENT))) {
                //the C# foreach, using and lock statements, i.e., foreach (var item in items), using (var stream = Open()), lock (_syncRoot)
                Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.FOREACH_KEYWORD, LANG2.FOREACH_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.AWAIT_KEYWORD, LANG2.AWAIT_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.USING_KEYWORD, LANG2.USING_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.LOCK_KEYWORD, LANG2.LOCK_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                }
                matchStatementParentheses(srcStatementNode, dstStatementNode, mappingStore);
                //the type of the loop variable, i.e., var in foreach (var item in items)
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.IMPLICIT_TYPE, LANG2.IMPLICIT_TYPE);
                if (matched != null) {
                    mappingStore.addMappingRecursively(matched.first,matched.second);
                }
                //the loop variable before the in keyword, i.e., item in foreach (var item in items)
                matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.IN_KEYWORD, LANG2.IN_KEYWORD);
                if (matched != null) {
                    mappingStore.addMapping(matched.first,matched.second);
                    int index1 = srcStatementNode.getChildPosition(matched.first);
                    int index2 = dstStatementNode.getChildPosition(matched.second);
                    //the deconstructed loop variables, whose names are matched as variables, i.e., (orgUserId, userIndex) in foreach (var (orgUserId, userIndex) in ids)
                    if(index1 > 0 && srcStatementNode.getChild(index1-1).getType().name.equals(LANG1.TUPLE_PATTERN) &&
                            index2 > 0 && dstStatementNode.getChild(index2-1).getType().name.equals(LANG2.TUPLE_PATTERN)) {
                        matchTuplePatterns(srcStatementNode.getChild(index1-1), dstStatementNode.getChild(index2-1), mappingStore);
                    }
                    if(index1 > 0 && srcStatementNode.getChild(index1-1).getType().name.equals(LANG1.SIMPLE_NAME) &&
                            index2 > 0 && dstStatementNode.getChild(index2-1).getType().name.equals(LANG2.SIMPLE_NAME)) {
                        Tree t1 = srcStatementNode.getChild(index1-1);
                        Tree t2 = dstStatementNode.getChild(index2-1);
                        if(!mappingStore.isSrcMapped(t1) && !mappingStore.isDstMapped(t2)) {
                            mappingStore.addMapping(t1,t2);
                        }
                        //the explicit type of the loop variable, i.e., MemberInfo in foreach (MemberInfo member in members)
                        if(index1 > 1 && index2 > 1) {
                            Tree type1 = srcStatementNode.getChild(index1-2);
                            Tree type2 = dstStatementNode.getChild(index2-2);
                            if(type1.getType().name.equals(type2.getType().name) && !mappingStore.isSrcMapped(type1) && !mappingStore.isDstMapped(type2)) {
                                if(type1.isIsomorphicTo(type2))
                                    mappingStore.addMappingRecursively(type1,type2);
                                else
                                    mappingStore.addMapping(type1,type2);
                            }
                        }
                    }
                }
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            }
            else if ((srcStatementNode.getType().name.equals(LANG1.TRY_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.TRY_STATEMENT)) ||
                    (srcStatementNode.getType().name.equals(LANG1.CATCH_CLAUSE) && dstStatementNode.getType().name.equals(LANG2.CATCH_CLAUSE))) {
                if(srcStatementNode.getParent().getType().name.equals(LANG1.FIELD_DECLARATION) && dstStatementNode.getParent().getType().name.equals(LANG2.FIELD_DECLARATION)) {
                    //try expression is the initializer of a property declaration
                    mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
                }
                else if(srcStatementNode.getParent().getType().name.equals(LANG1.JUMP_EXPRESSION) && dstStatementNode.getParent().getType().name.equals(LANG2.JUMP_EXPRESSION)) {
                    mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
                    new KeywordMatcher(LANG1, LANG2, LANG1.JUMP_KEYWORD, LANG2.JUMP_KEYWORD, LANG1.RETURN_KEYWORD_LABEL).match(srcStatementNode.getParent(),dstStatementNode.getParent(),mappingStore);
                }
                matchBlocks(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2, firstCatchPairedElsewhere(abstractCodeMapping, bodyMapper));
                //the declaration of the caught exception with its parentheses, i.e., (IOException ex) in catch (IOException ex) in C#
                Pair<Tree, Tree> catchDeclarations = Helpers.findPairOfType(srcStatementNode, dstStatementNode, LANG1.CATCH_DECLARATION, LANG2.CATCH_DECLARATION);
                if (catchDeclarations != null) {
                    mappingStore.addMapping(catchDeclarations.first, catchDeclarations.second);
                    matchStatementParentheses(catchDeclarations.first, catchDeclarations.second, mappingStore);
                }
                //the empty Kotlin try, catch and finally blocks, which have no mapped statements
                matchEmptyStatements(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2);
                Pair<Tree, Tree> finallyBlocks = Helpers.findPairOfType(srcStatementNode, dstStatementNode, LANG1.FINALLY_BLOCK, LANG2.FINALLY_BLOCK);
                if (finallyBlocks != null)
                    matchEmptyStatements(finallyBlocks.first, finallyBlocks.second, mappingStore, LANG1, LANG2);
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode,dstStatementNode,mappingStore);
            } else if (!srcStatementNode.getType().name.equals(LANG1.BLOCK) && !dstStatementNode.getType().name.equals(LANG2.BLOCK)) {
                //the conditions of composites of different kinds, i.e., if (f(x)) -> switch (g(x))
                matchConditionClauses(srcStatementNode, dstStatementNode, mappingStore);
                new CompositeMatcher(abstractCodeMapping, LANG1, LANG2).match(srcStatementNode, dstStatementNode, mappingStore);
            }
            matchChildrenWithMappedContent(srcStatementNode, dstStatementNode, LANG1.CONTROL_STRUCTURE_BODY, LANG2.CONTROL_STRUCTURE_BODY, mappingStore);
            matchChildrenWithMappedContent(srcStatementNode, dstStatementNode, LANG1.WHEN_CONDITION, LANG2.WHEN_CONDITION, mappingStore);
        }
        if (!abstractCodeMapping.getRefactorings().isEmpty()) {
            leafMappingRefactoringAwareness(dstTree, abstractCodeMapping, mappingStore);
        }
    }

    //the parentheses that are children of the statement, i.e., the ( ) of if (x), while (x), switch (x) and foreach (var x in xs) in C#
    //a tuple pattern with its parentheses and commas, and its nested tuple patterns at the same positions, i.e., ((a, b), c) of foreach (var ((a, b), c) in items)
    private void matchTuplePatterns(Tree pattern1, Tree pattern2, ExtendedMultiMappingStore mappingStore) {
        if(mappingStore.isSrcMapped(pattern1) || mappingStore.isDstMapped(pattern2))
            return;
        mappingStore.addMapping(pattern1, pattern2);
        if(pattern1.getChildren().size() != pattern2.getChildren().size())
            return;
        for(int i = 0; i < pattern1.getChildren().size(); i++) {
            Tree child1 = pattern1.getChild(i);
            Tree child2 = pattern2.getChild(i);
            String type1 = child1.getType().name;
            if(!type1.equals(child2.getType().name))
                continue;
            if(type1.equals(LANG1.TUPLE_PATTERN))
                matchTuplePatterns(child1, child2, mappingStore);
            else if((type1.equals(LANG1.OPENING_PARENTHESIS) || type1.equals(LANG1.CLOSING_PARENTHESIS) || type1.equals(LANG1.COMMA)) &&
                    !mappingStore.isSrcMapped(child1) && !mappingStore.isDstMapped(child2))
                mappingStore.addMapping(child1, child2);
        }
    }

    private void matchStatementParentheses(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore) {
        Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
    }

    //the condition clauses of the mapped composites with their parentheses, i.e., (x) in if (x) and switch (x)
    private void matchConditionClauses(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore) {
        Pair<Tree, Tree> conditionClauses = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CONDITION_CLAUSE, LANG2.CONDITION_CLAUSE);
        if (conditionClauses != null) {
            mappingStore.addMapping(conditionClauses.first,conditionClauses.second);
            Pair<Tree, Tree> matched = Helpers.findPairOfType(conditionClauses.first,conditionClauses.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            matched = Helpers.findPairOfType(conditionClauses.first,conditionClauses.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
        }
    }

    //the Kotlin children of the same type of a mapped composite, with mapped content, i.e., the branches of an if, a loop or a when entry, and the conditions of a when entry,
    //i.e., if (x) throw e -> if (x) { throw e } and A.B.X, A.B.Y -> ... -> X, Y -> ...
    //the content distinguishes the corresponding children from the children at the same position of reordered if clauses in an else if chain
    private void matchChildrenWithMappedContent(Tree srcStatementNode, Tree dstStatementNode, String type1, String type2, ExtendedMultiMappingStore mappingStore) {
        Set<Tree> dsts = mappingStore.getDsts(srcStatementNode);
        if (dsts == null || !dsts.contains(dstStatementNode))
            return;
        List<Tree> children1 = TreeUtilFunctions.findChildrenByType(srcStatementNode, type1);
        List<Tree> children2 = TreeUtilFunctions.findChildrenByType(dstStatementNode, type2);
        if (children1.size() != children2.size())
            return;
        for (int i = 0; i < children1.size(); i++) {
            Tree child1 = children1.get(i);
            Tree child2 = children2.get(i);
            if (!mappingStore.isSrcMapped(child1) && !mappingStore.isDstMapped(child2) && contentMappedWithin(child1, child2, mappingStore))
                mappingStore.addMapping(child1, child2);
        }
    }

    //a node within the first tree is mapped to a node within the second tree
    private static boolean contentMappedWithin(Tree tree1, Tree tree2, ExtendedMultiMappingStore mappingStore) {
        for (Tree t1 : tree1.getDescendants()) {
            Set<Tree> dsts = mappingStore.getDsts(t1);
            if (dsts == null)
                continue;
            for (Tree t2 : dsts) {
                for (Tree p = t2.getParent(); p != null; p = p.getParent()) {
                    if (p == tree2)
                        return true;
                }
            }
        }
        return false;
    }

    private void processCallExpressionsModeledAsCompositeStatements(ExtendedMultiMappingStore mappingStore,
            Tree srcStatementNode, Tree dstStatementNode) {
        if(srcStatementNode.getParent().getType().name.equals(LANG1.STATEMENTS) && dstStatementNode.getParent().getType().name.equals(LANG2.STATEMENTS)) {
            mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
        }
        Tree name1 = srcStatementNode.getChild(0);
        Tree name2 = dstStatementNode.getChild(0);
        if(name1.getType().name.equals(LANG1.NAVIGATION_EXPRESSION) && name2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) &&
                name1.getChildren().size() == 2 && name2.getChildren().size() == 2 &&
                name1.getChild(1).getType().name.equals(LANG1.NAVIGATION_SUFFIX) && name2.getChild(1).getType().name.equals(LANG2.NAVIGATION_SUFFIX)) {
            //resource.use {}, the resource receiver is matched by the CompositeMatcher, as it is the expression of the try statement
            mappingStore.addMapping(name1, name2);
            mappingStore.addMappingRecursively(name1.getChild(1), name2.getChild(1));
        }
        else {
            mappingStore.addMappingRecursively(name1, name2);
        }
        Tree suffix1 = srcStatementNode.getChild(1);
        Tree suffix2 = dstStatementNode.getChild(1);
        if(suffix1.getType().name.equals(LANG1.CALL_SUFFIX) && suffix2.getType().name.equals(LANG2.CALL_SUFFIX)) {
            mappingStore.addMapping(suffix1, suffix2);
            if(suffix1.getChildren().size() > 0 && suffix2.getChildren().size() > 0 &&
                    suffix1.getChild(0).getType().name.equals(LANG1.ANNOTATED_LAMBDA) && suffix2.getChild(0).getType().name.equals(LANG2.ANNOTATED_LAMBDA)) {
                mappingStore.addMapping(suffix1.getChild(0), suffix2.getChild(0));
                if(suffix1.getChild(0).getChildren().size() > 0 && suffix2.getChild(0).getChildren().size() > 0 &&
                        suffix1.getChild(0).getChild(0).getType().name.equals(LANG1.LAMBDA_LITERAL) &&
                        suffix2.getChild(0).getChild(0).getType().name.equals(LANG2.LAMBDA_LITERAL)) {
                    Tree lambdaLiteral1 = suffix1.getChild(0).getChild(0);
                    Tree lambdaLiteral2 = suffix2.getChild(0).getChild(0);
                    mappingStore.addMapping(lambdaLiteral1, lambdaLiteral2);
                    //the statements follow the lambda parameters and the arrow, i.e., resource.use { r -> ...}
                    Tree statements1 = TreeUtilFunctions.findChildByType(lambdaLiteral1, LANG1.STATEMENTS);
                    Tree statements2 = TreeUtilFunctions.findChildByType(lambdaLiteral2, LANG2.STATEMENTS);
                    if(statements1 != null && statements2 != null) {
                        mappingStore.addMapping(statements1, statements2);
                    }
                    Tree parameters1 = TreeUtilFunctions.findChildByType(lambdaLiteral1, LANG1.LAMBDA_PARAMETERS);
                    Tree parameters2 = TreeUtilFunctions.findChildByType(lambdaLiteral2, LANG2.LAMBDA_PARAMETERS);
                    if(parameters1 != null && parameters2 != null && parameters1.getChildren().size() == parameters2.getChildren().size()) {
                        mappingStore.addMapping(parameters1, parameters2);
                        for(int i=0; i<parameters1.getChildren().size(); i++) {
                            mappingStore.addMappingRecursively(parameters1.getChild(i), parameters2.getChild(i));
                            //the parameter name, when the type is added or removed, i.e., use { graph -> ...} -> use { graph: HeapGraph -> ...}
                            Tree parameterName1 = TreeUtilFunctions.findChildByType(parameters1.getChild(i), LANG1.SIMPLE_NAME);
                            Tree parameterName2 = TreeUtilFunctions.findChildByType(parameters2.getChild(i), LANG2.SIMPLE_NAME);
                            if(parameterName1 != null && parameterName2 != null) {
                                mappingStore.addMapping(parameterName1, parameterName2);
                            }
                        }
                        Pair<Tree, Tree> arrows = Helpers.findPairOfType(lambdaLiteral1, lambdaLiteral2, LANG1.ARROW, LANG2.ARROW);
                        if(arrows != null) {
                            mappingStore.addMapping(arrows.first, arrows.second);
                        }
                    }
                }
            }
        }
    }

    //an empty block is a statements node spanning its braces, possibly with comments, which is not mapped as the parent of mapped statements
    static void matchEmptyStatements(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        Tree statements1 = findEmptyStatements(srcStatementNode, LANG1);
        Tree statements2 = findEmptyStatements(dstStatementNode, LANG2);
        if (statements1 != null && statements2 != null && !mappingStore.isSrcMapped(statements1) && !mappingStore.isDstMapped(statements2))
            mappingStore.addMapping(statements1, statements2);
    }

    private static Tree findEmptyStatements(Tree tree, Constants LANG) {
        for (Tree child : tree.getChildren()) {
            if (child.getType().name.equals(LANG.STATEMENTS) && child.getChildren().stream().allMatch(c -> c.getType().name.equals(LANG.LINE_COMMENT) || c.getType().name.equals(LANG.BLOCK_COMMENT)))
                return child;
        }
        return null;
    }

    //the first catch clause of the old try statement is paired by RefactoringMiner, in this mapper or a mapper it is nested in, with a catch clause outside the new try statement
    private static boolean firstCatchPairedElsewhere(AbstractCodeMapping mapping, UMLOperationBodyMapper bodyMapper) {
        if (!(mapping.getFragment1() instanceof TryStatementObject try1) || !(mapping.getFragment2() instanceof TryStatementObject try2) || try1.getCatchClauses().isEmpty())
            return false;
        CompositeStatementObject catch1 = try1.getCatchClauses().get(0);
        for (UMLOperationBodyMapper mapper = bodyMapper; mapper != null; mapper = mapper.getParentMapper()) {
            for (AbstractCodeMapping other : mapper.getMappings()) {
                if (other.getFragment1().equals(catch1) && !try2.getCatchClauses().contains(other.getFragment2()))
                    return true;
            }
        }
        return false;
    }

    //a C# block, plain or with a keyword, whose braces are its children, i.e., { ... } and unsafe { ... }
    private static boolean isStatementBlock(Tree node, Constants LANG) {
        return node.getType().name.equals(LANG.STATEMENT_BLOCK) || LANG.isKeywordBlock(node.getType().name);
    }

    private static void matchBraces(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
        matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
        if (matched != null) {
            mappingStore.addMapping(matched.first,matched.second);
        }
    }

    private static void matchBlockWithBraces(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2, String blockType1, String blockType2) {
        Pair<Tree, Tree> blocks = Helpers.findPairOfType(srcStatementNode,dstStatementNode, blockType1, blockType2);
        if (blocks != null) {
            mappingStore.addMapping(blocks.first,blocks.second);
            Pair<Tree, Tree> matched = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.OPENING_CURLY_BRACE, LANG2.OPENING_CURLY_BRACE);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
            matched = Helpers.findPairOfType(blocks.first,blocks.second, LANG1.CLOSING_CURLY_BRACE, LANG2.CLOSING_CURLY_BRACE);
            if (matched != null) {
                mappingStore.addMapping(matched.first,matched.second);
            }
        }
    }

    public static void matchBlocks(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        matchBlocks(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2, false);
    }

    private static void matchBlocks(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2, boolean firstCatchPairedElsewhere) {
        Pair<Tree, Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.BLOCK, LANG2.BLOCK);
        if (matched != null)
            mappingStore.addMapping(matched.first,matched.second);
        if (matched == null) {
            Pair<Tree, Tree> blocks = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CLASS_BLOCK, LANG2.CLASS_BLOCK);
            if (blocks != null) {
                mappingStore.addMapping(blocks.first,blocks.second);
            }
            matchBlockWithBraces(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2, LANG1.COMPOUND_STATEMENT, LANG2.COMPOUND_STATEMENT);
            //the blocks of a C# try statement or catch clause are statement blocks, i.e., try { ... } catch { ... }
            matchBlockWithBraces(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2, LANG1.STATEMENT_BLOCK, LANG2.STATEMENT_BLOCK);
            Pair<Tree, Tree> trys = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.TRY_KEYWORD, LANG2.TRY_KEYWORD);
            if (trys != null) {
                mappingStore.addMapping(trys.first,trys.second);
            }
            Pair<Tree, Tree> catches = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CATCH_CLAUSE, LANG2.CATCH_CLAUSE);
            List<Tree> children1 = new ArrayList<>();
            for(Tree t : srcStatementNode.getChildren()) {
                if(t.getType().name.equals(LANG1.CATCH_CLAUSE))
                    children1.add(t);
            }
            List<Tree> children2 = new ArrayList<>();
            for(Tree t : dstStatementNode.getChildren()) {
                if(t.getType().name.equals(LANG2.CATCH_CLAUSE))
                    children2.add(t);
            }
            //the first catch clause of the old try is paired by RefactoringMiner with a clause of another try, i.e., except RepositoryNotRegisteredError of a try split
            //between two methods, paired with the clause where its body went, not with the first clause of the other part
            if (firstCatchPairedElsewhere) {
                catches = null;
            }
            if (catches != null) {
                Pair<Tree, Tree> exceptions = Helpers.findPairOfType(catches.first,catches.second, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
                boolean differentExceptionType = exceptions != null && !exceptions.first.getLabel().equals(exceptions.second.getLabel()) && (children1.size() > 1 || children2.size() > 1);
                if(!differentExceptionType) {
                    mappingStore.addMapping(catches.first,catches.second);
                    if (exceptions != null) {
                        mappingStore.addMapping(exceptions.first,exceptions.second);
                    }
                }
                Pair<Tree, Tree> attributeExceptions = Helpers.findPairOfType(catches.first,catches.second, LANG1.ATTRIBUTE_EXCEPTION, LANG2.ATTRIBUTE_EXCEPTION);
                if (attributeExceptions != null) {
                    mappingStore.addMappingRecursively(attributeExceptions.first,attributeExceptions.second);
                }
                Pair<Tree, Tree> catch_blocks = Helpers.findPairOfType(catches.first,catches.second, LANG1.CLASS_BLOCK, LANG2.CLASS_BLOCK);
                if (catch_blocks != null) {
                    mappingStore.addMapping(catch_blocks.first,catch_blocks.second);
                }
            }
            Pair<Tree, Tree> finallys = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.FINALLY_CLAUSE, LANG2.FINALLY_CLAUSE);
            if (finallys != null) {
                mappingStore.addMapping(finallys.first,finallys.second);
                Pair<Tree, Tree> finally_keywords = Helpers.findPairOfType(finallys.first,finallys.second, LANG1.FINALLY_KEYWORD, LANG2.FINALLY_KEYWORD);
                if (finally_keywords != null) {
                    mappingStore.addMapping(finally_keywords.first,finally_keywords.second);
                }
                Pair<Tree, Tree> finally_blocks = Helpers.findPairOfType(finallys.first,finallys.second, LANG1.CLASS_BLOCK, LANG2.CLASS_BLOCK);
                if (finally_blocks != null) {
                    mappingStore.addMapping(finally_blocks.first,finally_blocks.second);
                }
            }
            Pair<Tree, Tree> elses = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.ELSE, LANG2.ELSE);
            if (elses != null) {
                mappingStore.addMapping(elses.first,elses.second);
                Pair<Tree, Tree> finally_keywords = Helpers.findPairOfType(elses.first,elses.second, LANG1.ELSE_KEYWORD, LANG2.ELSE_KEYWORD);
                if (finally_keywords != null) {
                    mappingStore.addMapping(finally_keywords.first,finally_keywords.second);
                }
                Pair<Tree, Tree> finally_blocks = Helpers.findPairOfType(elses.first,elses.second, LANG1.CLASS_BLOCK, LANG2.CLASS_BLOCK);
                if (finally_blocks != null) {
                    mappingStore.addMapping(finally_blocks.first,finally_blocks.second);
                }
            }
            if(srcStatementNode.getType().name.equals(LANG1.CATCH_CLAUSE) && dstStatementNode.getType().name.equals(LANG2.CATCH_CLAUSE)) {
                Pair<Tree, Tree> excepts = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.EXCEPT_KEYWORD, LANG2.EXCEPT_KEYWORD);
                if (excepts != null) {
                    mappingStore.addMapping(excepts.first,excepts.second);
                }
                Pair<Tree, Tree> catchKeywords = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CATCH_KEYWORD, LANG2.CATCH_KEYWORD);
                if (catchKeywords != null) {
                    mappingStore.addMapping(catchKeywords.first,catchKeywords.second);
                }
                Pair<Tree, Tree> asPatterns = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.AS_PATTERN, LANG2.AS_PATTERN);
                if (asPatterns != null) {
                    mappingStore.addMappingRecursively(asPatterns.first,asPatterns.second);
                }
                matchExceptionTypes(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2);
                //the tuple of the caught exception types, whose types are matched as expressions, i.e., except (NameError, TypeError):
                Pair<Tree, Tree> tuples = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.TUPLE, LANG2.TUPLE);
                if (tuples != null) {
                    mappingStore.addMapping(tuples.first,tuples.second);
                }
                Pair<Tree, Tree> opening = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                if (opening != null) {
                    mappingStore.addMapping(opening.first,opening.second);
                }
                Pair<Tree, Tree> closing = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                if (closing != null) {
                    mappingStore.addMapping(closing.first,closing.second);
                }
                Pair<Tree, Tree> typeAnnotation = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.TYPE_ANNOTATION, LANG2.TYPE_ANNOTATION);
                if (typeAnnotation != null) {
                    mappingStore.addMappingRecursively(typeAnnotation.first,typeAnnotation.second);
                }
                Pair<Tree,Tree> parameter_lists = Helpers.findPairOfType(srcStatementNode,dstStatementNode,LANG1.PARAMETER_LIST,LANG2.PARAMETER_LIST);
                if (parameter_lists != null) {
                    mappingStore.addMapping(parameter_lists.first,parameter_lists.second);
                    opening = Helpers.findPairOfType(parameter_lists.first,parameter_lists.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                    if (opening != null) {
                        mappingStore.addMapping(opening.first,opening.second);
                    }
                    closing = Helpers.findPairOfType(parameter_lists.first,parameter_lists.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                    if (closing != null) {
                        mappingStore.addMapping(closing.first,closing.second);
                    }
                    Pair<Tree, Tree> ellipsis = Helpers.findPairOfType(parameter_lists.first,parameter_lists.second, LANG1.ELLIPSIS, LANG2.ELLIPSIS);
                    if (ellipsis != null) {
                        mappingStore.addMapping(ellipsis.first,ellipsis.second);
                    }
                    Pair<Tree, Tree> parameterDeclarations = Helpers.findPairOfType(parameter_lists.first,parameter_lists.second, LANG1.PARAMETER_DECLARATION, LANG2.PARAMETER_DECLARATION);
                    if (parameterDeclarations != null) {
                        mappingStore.addMapping(parameterDeclarations.first,parameterDeclarations.second);
                        Pair<Tree, Tree> identifiers = Helpers.findPairOfType(parameterDeclarations.first,parameterDeclarations.second, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME);
                        if (identifiers != null) {
                            mappingStore.addMapping(identifiers.first,identifiers.second);
                        }
                        Pair<Tree, Tree> types = Helpers.findPairOfType(parameterDeclarations.first,parameterDeclarations.second, LANG1.PRIMITIVE_TYPE, LANG2.PRIMITIVE_TYPE);
                        if (types != null) {
                            mappingStore.addMappingRecursively(types.first,types.second);
                        }
                        Pair<Tree, Tree> reference_declarators = Helpers.findPairOfType(parameterDeclarations.first,parameterDeclarations.second, LANG1.REFERENCE_DECLARATOR, LANG2.REFERENCE_DECLARATOR);
                        if (reference_declarators != null) {
                            mappingStore.addMappingRecursively(reference_declarators.first,reference_declarators.second);
                        }
                        reference_declarators = Helpers.findPairOfType(parameterDeclarations.first,parameterDeclarations.second, LANG1.ABSTRACT_REFERENCE_DECLARATOR, LANG2.ABSTRACT_REFERENCE_DECLARATOR);
                        if (reference_declarators != null) {
                            mappingStore.addMappingRecursively(reference_declarators.first,reference_declarators.second);
                        }
                        Pair<Tree, Tree> qualified_identifiers = Helpers.findPairOfType(parameterDeclarations.first,parameterDeclarations.second, LANG1.QUALIFIED_IDENTIFIER, LANG2.QUALIFIED_IDENTIFIER);
                        if (qualified_identifiers != null) {
                            mappingStore.addMappingRecursively(qualified_identifiers.first,qualified_identifiers.second);
                        }
                        Pair<Tree, Tree> type_identifiers = Helpers.findPairOfType(parameterDeclarations.first,parameterDeclarations.second, LANG1.TYPE_IDENTIFIER, LANG2.TYPE_IDENTIFIER);
                        if (type_identifiers != null) {
                            mappingStore.addMappingRecursively(type_identifiers.first,type_identifiers.second);
                        }
                        //the qualifier of the caught type, i.e., const in catch (const std::exception & e)
                        Pair<Tree, Tree> type_qualifiers = Helpers.findPairOfType(parameterDeclarations.first,parameterDeclarations.second, LANG1.TYPE_QUALIFIER, LANG2.TYPE_QUALIFIER);
                        if (type_qualifiers != null && type_qualifiers.first.isIsoStructuralTo(type_qualifiers.second)) {
                            mappingStore.addMappingRecursively(type_qualifiers.first,type_qualifiers.second);
                        }
                    }
                }
            }
        }
    }

    //the exception types of a Python except clause are matched by name, and the rest in order, i.e., except DatabaseError, TimeoutError, ValueError:
    private static void matchExceptionTypes(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        List<Tree> identifiers1 = new ArrayList<>(TreeUtilFunctions.findChildrenByType(srcStatementNode, LANG1.SIMPLE_NAME));
        List<Tree> identifiers2 = new ArrayList<>(TreeUtilFunctions.findChildrenByType(dstStatementNode, LANG2.SIMPLE_NAME));
        for (Tree identifier1 : new ArrayList<>(identifiers1)) {
            for (Tree identifier2 : identifiers2) {
                if (identifier1.getLabel().equals(identifier2.getLabel())) {
                    mappingStore.addMapping(identifier1, identifier2);
                    identifiers1.remove(identifier1);
                    identifiers2.remove(identifier2);
                    break;
                }
            }
        }
        if (identifiers1.size() == identifiers2.size()) {
            for (int i = 0; i < identifiers1.size(); i++) {
                mappingStore.addMapping(identifiers1.get(i), identifiers2.get(i));
            }
        }
    }

    private static boolean hasObjectLiterals(String filePath) {
        return PathFileUtils.isJavaScriptFile(filePath) || PathFileUtils.isTypeScriptFile(filePath) || PathFileUtils.isPythonFile(filePath);
    }

    private static boolean unmapped(Set<Tree> mapped) {
        return mapped == null || mapped.isEmpty();
    }

    //the anonymous classes without operations matched through their attributes within the fragments of the mapping
    //bodyMapper: the mapper holding the mapping, i.e., the mapper of a lambda or of a test suite, whose anonymous class diffs are matched within the mapping
    private List<UMLAnonymousClassDiff> matchedAnonymousClassDiffs(AbstractCodeMapping mapping, UMLOperationBodyMapper bodyMapper, boolean initializer) {
        List<UMLAnonymousClassDiff> diffs = new ArrayList<>();
        if (initializer && (!mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_INITIALIZER) ||
                !mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_INITIALIZER)))
            return diffs;
        //in an initializer, the anonymous classes matched through their operations too, i.e., prompt: { start: message => ..., retry: ... }
        for (UMLAnonymousClassDiff anonymousClassDiff : bodyMapper.getAnonymousClassDiffs()) {
            if ((initializer || bodyMapper.matchedThroughAttributes(anonymousClassDiff)) &&
                    mapping.getFragment1().getLocationInfo().subsumes(anonymousClassDiff.getOriginalClass().getLocationInfo()) &&
                    mapping.getFragment2().getLocationInfo().subsumes(anonymousClassDiff.getNextClass().getLocationInfo()))
                diffs.add(anonymousClassDiff);
        }
        return diffs;
    }

    //the leaves of the anonymous classes matched by the model are mapped through their attributes and operations, so within them
    //the leaves of the statement only complete the unmapped ones, i.e., the commas between the attributes of StyleSheet.create({...}) are not mapped again
    private void matchLeavesAroundAnonymousClasses(Tree srcTree, Tree dstTree, Tree srcStatementNode, Tree dstStatementNode,
            List<UMLAnonymousClassDiff> matchedAnonymousClassDiffs, ExtendedMultiMappingStore mappingStore) {
        ExtendedMultiMappingStore statementMappings = new ExtendedMultiMappingStore(srcTree, dstTree, LANG1, LANG2);
        new IgnoringCommentsLeafMatcher(LANG1, LANG2).match(srcStatementNode,dstStatementNode,statementMappings);
        for (Mapping mapping : statementMappings) {
            if (!withinAnonymousClass(mapping, matchedAnonymousClassDiffs) ||
                    (unmapped(mappingStore.getDsts(mapping.first)) && unmapped(mappingStore.getSrcs(mapping.second)) &&
                    withinSameAnonymousClassDiff(mapping, matchedAnonymousClassDiffs)))
                mappingStore.addMapping(mapping.first, mapping.second);
        }
    }

    private static boolean declaredInAnonymousClass(UMLOperationBodyMapper bodyMapper) {
        return bodyMapper.getContainer1() instanceof UMLAttribute attribute1 && attribute1.isDeclaredInAnonymousClass() &&
                bodyMapper.getContainer2() instanceof UMLAttribute attribute2 && attribute2.isDeclaredInAnonymousClass();
    }

    private void matchUnmappedLeaves(Tree srcTree, Tree dstTree, Tree srcNode, Tree dstNode, ExtendedMultiMappingStore mappingStore) {
        ExtendedMultiMappingStore leafMappings = new ExtendedMultiMappingStore(srcTree, dstTree, LANG1, LANG2);
        new IgnoringCommentsLeafMatcher(LANG1, LANG2).match(srcNode, dstNode, leafMappings);
        AnonymousClassMembers members = anonymousClassMembers();
        for (Mapping mapping : leafMappings) {
            if (unmapped(mappingStore.getDsts(mapping.first)) && unmapped(mappingStore.getSrcs(mapping.second)) &&
                    !members.crossMember(mapping.first, mapping.second))
                mappingStore.addMapping(mapping.first, mapping.second);
        }
    }

    //the statement contains members (operations and attributes) of anonymous classes, which the model pairs through the anonymous class diffs,
    //so its leaves are not mapped across members, i.e., start: message => `${message.author}, ` is not mapped to retry: (message: Message) => `${message.author}, `
    //unless the statement itself is mapped across members, i.e., extracted from run() to writeResponseToConnection() of the same anonymous class (voltdb 669e0722)
    private void matchLeavesWithinCorrespondingMembers(Tree srcTree, Tree dstTree, Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore) {
        AnonymousClassMembers members = anonymousClassMembers();
        if (members.isEmpty() || members.crossMember(srcStatementNode, dstStatementNode)) {
            new IgnoringCommentsLeafMatcher(LANG1, LANG2).match(srcStatementNode, dstStatementNode, mappingStore);
            return;
        }
        ExtendedMultiMappingStore leafMappings = new ExtendedMultiMappingStore(srcTree, dstTree, LANG1, LANG2);
        new IgnoringCommentsLeafMatcher(LANG1, LANG2).match(srcStatementNode, dstStatementNode, leafMappings);
        for (Mapping mapping : leafMappings) {
            if (!members.crossMember(mapping.first, mapping.second))
                mappingStore.addMapping(mapping.first, mapping.second);
        }
    }

    //built once per matcher, because the anonymous class diffs of the mapper do not change after the model diff
    private AnonymousClassMembers anonymousClassMembers() {
        if (anonymousClassMembers == null)
            anonymousClassMembers = new AnonymousClassMembers(bodyMapper);
        return anonymousClassMembers;
    }

    //the members of the anonymous classes of a mapper and the members the anonymous class diffs pair them with, including renamed ones
    private class AnonymousClassMembers {
        private final List<LocationInfo> members1 = new ArrayList<>();
        private final List<LocationInfo> members2 = new ArrayList<>();
        private final Map<LocationInfo, LocationInfo> paired1 = new java.util.HashMap<>();
        private final Map<LocationInfo, LocationInfo> paired2 = new java.util.HashMap<>();
        private final java.util.Set<LocationInfo> removed1 = new java.util.HashSet<>();
        private final java.util.Set<LocationInfo> added2 = new java.util.HashSet<>();

        AnonymousClassMembers(UMLOperationBodyMapper mapper) {
            for (UMLAnonymousClassDiff diff : mapper.getAnonymousClassDiffs()) {
                for (gr.uom.java.xmi.UMLOperation operation : diff.getOriginalClass().getOperations())
                    members1.add(operation.getLocationInfo());
                for (UMLAttribute attribute : diff.getOriginalClass().getAttributes())
                    members1.add(attribute.getLocationInfo());
                for (gr.uom.java.xmi.UMLOperation operation : diff.getNextClass().getOperations())
                    members2.add(operation.getLocationInfo());
                for (UMLAttribute attribute : diff.getNextClass().getAttributes())
                    members2.add(attribute.getLocationInfo());
                for (UMLOperationBodyMapper operationMapper : diff.getOperationBodyMapperList())
                    pair(operationMapper.getContainer1().getLocationInfo(), operationMapper.getContainer2().getLocationInfo());
                for (gr.uom.java.xmi.diff.UMLAttributeDiff attributeDiff : diff.getAttributeDiffList())
                    pair(attributeDiff.getRemovedAttribute().getLocationInfo(), attributeDiff.getAddedAttribute().getLocationInfo());
                for (gr.uom.java.xmi.UMLOperation operation : diff.getRemovedOperations())
                    removed1.add(operation.getLocationInfo());
                for (UMLAttribute attribute : diff.getRemovedAttributes())
                    removed1.add(attribute.getLocationInfo());
                for (gr.uom.java.xmi.UMLOperation operation : diff.getAddedOperations())
                    added2.add(operation.getLocationInfo());
                for (UMLAttribute attribute : diff.getAddedAttributes())
                    added2.add(attribute.getLocationInfo());
            }
        }

        private void pair(LocationInfo location1, LocationInfo location2) {
            paired1.put(location1, location2);
            paired2.put(location2, location1);
        }

        boolean isEmpty() {
            return paired1.isEmpty();
        }

        //the source and destination are in members, at least one of which is paired with another member
        boolean crossMember(Tree src, Tree dst) {
            if (paired1.isEmpty())
                return false;
            LocationInfo member1 = member(members1, src, LANG1);
            LocationInfo member2 = member(members2, dst, LANG2);
            if (member1 == null || member2 == null)
                return false;
            //a member the anonymous class diff removed is not another member it added, i.e., createEvent: function(e, chart) {...} moved out of the
            //object literal of Chart.js 312773ba is not mapped to the added addEventListener: function(chart, type, listener) {...}
            if (removed1.contains(member1) && added2.contains(member2))
                return true;
            LocationInfo pairOf1 = paired1.get(member1);
            if (pairOf1 != null && !pairOf1.equals(member2))
                return true;
            LocationInfo pairOf2 = paired2.get(member2);
            return pairOf2 != null && !pairOf2.equals(member1);
        }

        //the member containing the node, or the member that is the value of the pair the node is or is the key of,
        //i.e., the pair createEvent: function(e, chart) {...} and its key createEvent, as the member starts at function
        private static LocationInfo member(List<LocationInfo> members, Tree node, Constants LANG) {
            LocationInfo innermost = innermost(members, node);
            if (innermost != null)
                return innermost;
            Tree pair = node.getType().name.equals(LANG.PAIR) ? node :
                    node.getParent() != null && node.getParent().getType().name.equals(LANG.PAIR) ? node.getParent() : null;
            if (pair != null) {
                for (Tree child : pair.getChildren()) {
                    for (LocationInfo member : members) {
                        if (member.getStartOffset() == child.getPos() && member.getEndOffset() == child.getEndPos())
                            return member;
                    }
                }
            }
            return null;
        }

        private static LocationInfo innermost(List<LocationInfo> members, Tree node) {
            LocationInfo innermost = null;
            for (LocationInfo member : members) {
                if (member.getStartOffset() <= node.getPos() && node.getEndPos() <= member.getEndOffset() &&
                        (innermost == null || member.getLength() < innermost.getLength()))
                    innermost = member;
            }
            return innermost;
        }
    }

    //the unmapped leaves within an anonymous class matched by the model are completed only with the leaves within the anonymous class it is matched with,
    //i.e., the properties of the rows of it.each([...]) tables are not paired with the properties of other rows
    private static boolean withinSameAnonymousClassDiff(Mapping mapping, List<UMLAnonymousClassDiff> anonymousClassDiffs) {
        for (UMLAnonymousClassDiff anonymousClassDiff : anonymousClassDiffs) {
            LocationInfo location1 = anonymousClassDiff.getOriginalClass().getLocationInfo();
            LocationInfo location2 = anonymousClassDiff.getNextClass().getLocationInfo();
            if (mapping.first.getPos() >= location1.getStartOffset() && mapping.first.getEndPos() <= location1.getEndOffset() &&
                    mapping.second.getPos() >= location2.getStartOffset() && mapping.second.getEndPos() <= location2.getEndOffset())
                return true;
        }
        return false;
    }

    private static boolean withinAnonymousClass(Mapping mapping, List<UMLAnonymousClassDiff> anonymousClassDiffs) {
        for (UMLAnonymousClassDiff anonymousClassDiff : anonymousClassDiffs) {
            LocationInfo location1 = anonymousClassDiff.getOriginalClass().getLocationInfo();
            LocationInfo location2 = anonymousClassDiff.getNextClass().getLocationInfo();
            if ((mapping.first.getPos() >= location1.getStartOffset() && mapping.first.getEndPos() <= location1.getEndOffset()) ||
                    (mapping.second.getPos() >= location2.getStartOffset() && mapping.second.getEndPos() <= location2.getEndOffset()))
                return true;
        }
        return false;
    }
    //the mapper of an inlined method, whose code is in the method of the parent mapper after the inline
    private static boolean inlinedMethodMapper(UMLOperationBodyMapper bodyMapper) {
        UMLOperationBodyMapper parentMapper = bodyMapper.getParentMapper();
        return parentMapper != null && bodyMapper.getContainer2().equals(parentMapper.getContainer2()) && !bodyMapper.getContainer1().equals(parentMapper.getContainer1());
    }

    //the fragment is the returned expression of a method with a single return statement, or within it
    private static boolean withinSingleReturnStatement(AbstractCodeFragment fragment, VariableDeclarationContainer container) {
        if (container instanceof UMLOperation operation) {
            StatementObject returnStatement = operation.singleReturnStatement();
            return returnStatement != null && returnStatement.getLocationInfo().subsumes(fragment.getLocationInfo());
        }
        return false;
    }

    private void processLeafMapping(Tree srcTree, Tree dstTree, AbstractCodeMapping abstractCodeMapping, UMLOperationBodyMapper bodyMapper, ExtendedMultiMappingStore mappingStore, boolean isPartOfExtractedMethod) {
        LeafMapping leafMapping = (LeafMapping) abstractCodeMapping;
        Tree srcStatementNode = TreeUtilFunctions.findByLocationInfo(srcTree,leafMapping.getFragment1().getLocationInfo(),LANG1);
        Tree dstStatementNode = TreeUtilFunctions.findByLocationInfo(dstTree,leafMapping.getFragment2().getLocationInfo(),LANG2);
        if (srcStatementNode == null || dstStatementNode == null) {
            System.err.println("Tree not found for " + abstractCodeMapping);
            return;
        }
        alignLambdaParameters(srcTree, dstTree, abstractCodeMapping, mappingStore);
        //the blocks with a single statement correspond when their statements are mapped, i.e., if x: raise ValueError(...) -> if y: raise ValueError(...)
        if(srcStatementNode.getParent() != null && dstStatementNode.getParent() != null &&
                srcStatementNode.getParent().getType().name.equals(LANG1.CLASS_BLOCK) && dstStatementNode.getParent().getType().name.equals(LANG2.CLASS_BLOCK) &&
                srcStatementNode.getParent().getChildren().size() == 1 && dstStatementNode.getParent().getChildren().size() == 1) {
            mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
        }
        if (srcStatementNode.getType().name.equals(dstStatementNode.getType().name))
            if(srcStatementNode.getType().name.equals(LANG1.ARROW_FUNCTION) && dstStatementNode.getType().name.equals(LANG2.ARROW_FUNCTION)) {
                mappingStore.addMapping(srcStatementNode, dstStatementNode);
                processArrowFunction(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2);
                return;
            }
            else if(matchedThroughLambdaMappers(abstractCodeMapping, srcStatementNode, dstStatementNode)) {
                //the callbacks of test suites and tests are matched by their mappers, and the rest of the statement (call, arguments, lambda, parameters) by its leaves
                mappingStore.addMapping(srcStatementNode, dstStatementNode);
                for(UMLOperationBodyMapper lambdaMapper : abstractCodeMapping.getLambdaMappers()) {
                    processBodyMapper(srcTree, dstTree, lambdaMapper, mappingStore, isPartOfExtractedMethod);
                }
                matchLeavesOutsideLambdas(srcTree, dstTree, srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore);
                matchParentStatements(srcStatementNode, dstStatementNode, abstractCodeMapping, bodyMapper, mappingStore);
                return;
            }
            else if(containsLambdaMapperWithNonMappedLeaves(abstractCodeMapping, srcStatementNode, dstStatementNode)) {
                mappingStore.addMapping(srcStatementNode, dstStatementNode);
                Pair<Tree,Tree> matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode,LANG1.SEMICOLON,LANG2.SEMICOLON);
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                }
                if(srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION) && dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION)) {
                    //the statements are method invocations themselves, i.e., Kotlin calls with trailing lambda
                    matched = new Pair<>(srcStatementNode, dstStatementNode);
                    processCallWithTrailingLambda(srcStatementNode, dstStatementNode, mappingStore);
                }
                else {
                    matched = Helpers.findPairOfType(srcStatementNode,dstStatementNode,LANG1.METHOD_INVOCATION,LANG2.METHOD_INVOCATION);
                }
                if(matched != null) {
                    mappingStore.addMapping(matched.first, matched.second);
                    Pair<Tree,Tree> argument_lists = Helpers.findPairOfType(matched.first, matched.second,LANG1.ARGUMENT_LIST,LANG2.ARGUMENT_LIST);
                    if(argument_lists != null) {
                        mappingStore.addMapping(argument_lists.first, argument_lists.second);
                        Pair<Tree, Tree> opening = Helpers.findPairOfType(argument_lists.first, argument_lists.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
                        if (opening != null) {
                            mappingStore.addMapping(opening.first,opening.second);
                        }
                        Pair<Tree, Tree> closing = Helpers.findPairOfType(argument_lists.first, argument_lists.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
                        if (closing != null) {
                            mappingStore.addMapping(closing.first,closing.second);
                        }
                        Pair<Tree, Tree> lambdas = Helpers.findPairOfType(argument_lists.first, argument_lists.second, LANG1.LAMBDA_EXPRESSION, LANG2.LAMBDA_EXPRESSION);
                        if (lambdas != null) {
                            mappingStore.addMapping(lambdas.first,lambdas.second);
                            Pair<Tree, Tree> lambda_specifiers = Helpers.findPairOfType(lambdas.first,lambdas.second, LANG1.LAMBDA_CAPTURE_SPECIFIER, LANG2.LAMBDA_CAPTURE_SPECIFIER);
                            if(lambda_specifiers != null) {
                                mappingStore.addMappingRecursively(lambda_specifiers.first,lambda_specifiers.second);
                            }
                            Pair<Tree, Tree> function_declarators = Helpers.findPairOfType(lambdas.first,lambdas.second, LANG1.ABSTRACT_FUNCTION_DECLARATOR, LANG2.ABSTRACT_FUNCTION_DECLARATOR);
                            if(function_declarators != null) {
                                mappingStore.addMappingRecursively(function_declarators.first,function_declarators.second);
                            }
                        }
                    }
                    else {
                        processArgumentsWithArrowFunction(matched.first, matched.second, mappingStore);
                    }
                    Pair<Tree,Tree> field_expressions = Helpers.findPairOfType(matched.first, matched.second,LANG1.FIELD_EXPRESSION,LANG2.FIELD_EXPRESSION);
                    if(field_expressions != null) {
                        mappingStore.addMappingRecursively(field_expressions.first, field_expressions.second);
                    }
                }
                for(UMLOperationBodyMapper lambdaMapper : abstractCodeMapping.getLambdaMappers()) {
                    processBodyMapper(srcTree, dstTree, lambdaMapper, mappingStore, isPartOfExtractedMethod);
                }
                //the rest of the statement around the lambdas, i.e., return new ApolloClient({ link: new ApolloLink((operation) => ...) }),
                //without the bodies of all its lambdas, as some of them have no mapper, i.e., the callbacks of .then() and .finally()
                matchLeavesOutsideLambdas(srcTree, dstTree, srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore, true);
                matchParentStatements(srcStatementNode, dstStatementNode, abstractCodeMapping, bodyMapper, mappingStore);
                return;
            }
            else {
                if(!isReceiverOfCallChain(srcStatementNode, dstStatementNode) && !isReceiverOfCallChain(dstStatementNode, srcStatementNode))
                    mappingStore.addMapping(srcStatementNode, dstStatementNode);
                //handle following error node
                int index1 = srcStatementNode.getParent().getChildren().indexOf(srcStatementNode);
                int index2 = dstStatementNode.getParent().getChildren().indexOf(dstStatementNode);
                if(srcStatementNode.getParent().getChildren().size() > index1+1 && srcStatementNode.getParent().getChild(index1+1).getType().name.equals(LANG1.ERROR) &&
                        dstStatementNode.getParent().getChildren().size() > index2+1 && dstStatementNode.getParent().getChild(index2+1).getType().name.equals(LANG2.ERROR)) {
                    Tree t1 = srcStatementNode.getParent().getChild(index1+1);
                    Tree t2 = dstStatementNode.getParent().getChild(index2+1);
                    if(t1.isIsomorphicTo(t2)) {
                        mappingStore.addMappingRecursively(t1, t2);
                    }
                }
                //handle parent labeled statement
                if(srcStatementNode.getParent() != null && srcStatementNode.getParent().getType().name.equals(LANG1.LABELED) &&
                        dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.LABELED)) {
                    mappingStore.addMapping(srcStatementNode.getParent(),dstStatementNode.getParent());
                    Pair<Tree, Tree> identifiers = Helpers.findPairOfType(srcStatementNode.getParent(),dstStatementNode.getParent(), LANG1.STATEMENT_IDENTIFIER, LANG2.STATEMENT_IDENTIFIER);
                    if (identifiers != null) {
                        mappingStore.addMapping(identifiers.first,identifiers.second);
                    }
                    Pair<Tree, Tree> colons = Helpers.findPairOfType(srcStatementNode.getParent(),dstStatementNode.getParent(), LANG1.COLON, LANG2.COLON);
                    if (colons != null) {
                        mappingStore.addMapping(colons.first,colons.second);
                    }
                }
                boolean testFunctionCall = (abstractCodeMapping.getFragment1().getString().startsWith("describe(") && abstractCodeMapping.getFragment2().getString().startsWith("describe(")) ||
                        (abstractCodeMapping.getFragment1().getString().startsWith("it(") && abstractCodeMapping.getFragment2().getString().startsWith("it("));
                if(testFunctionCall &&
                        srcStatementNode.getParent() != null && srcStatementNode.getParent().getType().name.equals(LANG1.STATEMENT_BLOCK) &&
                        dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.STATEMENT_BLOCK) &&
                        srcStatementNode.getParent().getParent() != null && srcStatementNode.getParent().getParent().getType().name.equals(LANG1.FUNCTION_EXPRESSION) &&
                        dstStatementNode.getParent().getParent() != null && dstStatementNode.getParent().getParent().getType().name.equals(LANG2.FUNCTION_EXPRESSION)) {
                    Tree grandParent1 = srcStatementNode.getParent().getParent();
                    Tree grandParent2 = dstStatementNode.getParent().getParent();
                    mappingStore.addMapping(grandParent1, grandParent2);
                    processArrowFunction(grandParent1, grandParent2, mappingStore, LANG1, LANG2);
                    Pair<Tree, Tree> blocks = Helpers.findPairOfType(grandParent1, grandParent2, LANG1.STATEMENT_BLOCK, LANG2.STATEMENT_BLOCK);
                    if(blocks != null) {
                        List<Tree> children1 = blocks.first.getChildren();
                        List<Tree> children2 = blocks.second.getChildren();
                        for(int i=1; i<children1.size(); i++) {
                            Tree child1 = children1.get(i);
                            Tree child2 = children2.get(i);
                            if(child1.isIsomorphicTo(child2)) {
                                mappingStore.addMappingRecursively(child1, child2);
                            }
                            else {
                                break;
                            }
                        }
                    }
                    if(grandParent1.getParent().getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) && grandParent2.getParent().getType().name.equals(LANG2.METHOD_INVOCATION_ARGUMENTS)) {
                        MethodMatcher.processObjectLiteralWithinMethodCall(grandParent1, grandParent2, mappingStore, LANG1, LANG2);
                    }
                }
                //special handling for multiplication expression following return
                if(srcStatementNode.getType().name.equals(LANG1.JUMP_EXPRESSION) && dstStatementNode.getType().name.equals(LANG2.JUMP_EXPRESSION)) {
                    Tree parent1 = srcStatementNode.getParent();
                    Tree parent2 = dstStatementNode.getParent();
                    index1 = parent1.getChildPosition(srcStatementNode);
                    index2 = parent2.getChildPosition(dstStatementNode);
                    if(index1 < parent1.getChildren().size()-1 && index2 < parent2.getChildren().size()-1) {
                        Tree t1 = parent1.getChild(index1+1);
                        Tree t2 = parent2.getChild(index2+1);
                        if(t1.getType().name.equals(LANG1.MULT_EXPRESSION) && t2.getType().name.equals(LANG2.MULT_EXPRESSION) && t1.isIsomorphicTo(t2)) {
                            mappingStore.addMappingRecursively(t1, t2);
                        }
                    }
                }
                if(srcStatementNode.getParent() != null && srcStatementNode.getParent().getType().name.equals(LANG1.EXPORT_STATEMENT) && dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.EXPORT_STATEMENT)) {
                    mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
                    com.github.gumtreediff.utils.Pair<Tree,Tree> matched = Helpers.findPairOfType(srcStatementNode.getParent(),dstStatementNode.getParent(),LANG1.EXPORT_KEYWORD,LANG2.EXPORT_KEYWORD);
                    if(matched != null) {
                        mappingStore.addMapping(matched.first, matched.second);
                    }
                    matched = Helpers.findPairOfType(srcStatementNode.getParent(),dstStatementNode.getParent(), LANG1.DEFAULT_KEYWORD, LANG2.DEFAULT_KEYWORD);
                    if (matched != null) {
                        mappingStore.addMapping(matched.first,matched.second);
                    }
                    ClassDeclarationMatcher.processParentInternalModule(srcStatementNode.getParent(), dstStatementNode.getParent(), mappingStore, LANG1, LANG2);
                }
                ClassDeclarationMatcher.processParentInternalModule(srcStatementNode, dstStatementNode, mappingStore, LANG1, LANG2);
            }
        else if(Constants.isCrossLanguage(LANG1, LANG2)) {
            //an assignment moved to the initializer of the assigned field, i.e., the statement client = builder.client; in the constructor
            boolean assignmentToInitializer = leafMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_INITIALIZER) &&
                    JavaToKotlinMigration.handleAssignmentToInitializerMapping(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, optimizationData.getDeferredFlattenings());
            //the constant of the if condition replaced with the condition of the when entry
            boolean equalityOperandToWhenCondition = !assignmentToInitializer && leafMapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY_CONDITION) &&
                    JavaToKotlinMigration.handleEqualityOperandToWhenCondition(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, optimizationData.getDeferredFlattenings());
            //the name negated in the inverted condition, i.e., if (started) throw ... -> check(!started) {...}
            boolean nameReplacedWithNegatedName = !assignmentToInitializer && !equalityOperandToWhenCondition &&
                    JavaToKotlinMigration.handleNameReplacedWithNegatedName(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2);
            //the throw statement replaced with its message, i.e., if (x) throw new IllegalStateException("message"); -> check(!x) { "message" }
            boolean throwReplacedWithMessage = !assignmentToInitializer && !equalityOperandToWhenCondition && !nameReplacedWithNegatedName &&
                    JavaToKotlinMigration.handleThrowReplacedWithMessage(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, optimizationData.getDeferredFlattenings());
            if(!assignmentToInitializer && !equalityOperandToWhenCondition && !nameReplacedWithNegatedName && !throwReplacedWithMessage) {
                mappingStore.addMapping(srcStatementNode, dstStatementNode);
                JavaToKotlinMigration.handleLeafMapping(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, abstractCodeMapping.getRefactorings(), optimizationData.getDeferredFlattenings());
            }
        }
        matchParentStatements(srcStatementNode, dstStatementNode, abstractCodeMapping, bodyMapper, mappingStore);
        matchEqualOperatorsOfInitializers(srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore);
        //the tail expression of a block is matched like a statement, i.e., return null; -> null of if (...) { null } else { ... }
        boolean _abstractExp = (abstractCodeMapping.getFragment1() instanceof AbstractExpression && !abstractCodeMapping.getFragment1().isBlockTailExpression()) ||
                (abstractCodeMapping.getFragment2() instanceof AbstractExpression && !abstractCodeMapping.getFragment2().isBlockTailExpression());
        boolean _leafExp = abstractCodeMapping.getFragment1() instanceof LeafExpression || abstractCodeMapping.getFragment2() instanceof LeafExpression;
        boolean _abstractExpWithNonCompositeOwner = _abstractExp;
        if (_abstractExp){
            if (abstractCodeMapping.getFragment1() instanceof AbstractExpression)
                if (((AbstractExpression)abstractCodeMapping.getFragment1()).getOwner() != null
                        && ((AbstractExpression)abstractCodeMapping.getFragment1()).getOwner().getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.FOR_STATEMENT))
                    _abstractExpWithNonCompositeOwner = false;
            if (abstractCodeMapping.getFragment2() instanceof AbstractExpression)
                if (((AbstractExpression)abstractCodeMapping.getFragment2()).getOwner() != null
                        && ((AbstractExpression)abstractCodeMapping.getFragment2()).getOwner().getLocationInfo().getCodeElementType().equals(LocationInfo.CodeElementType.FOR_STATEMENT))
                    _abstractExpWithNonCompositeOwner = false;
        }
        if (_abstractExpWithNonCompositeOwner || _leafExp) {
            //the initializers with anonymous classes without operations matched through their attributes are not matched again as leaves in the last step,
            //which overrides the mappings of their attributes, i.e., the object literal of StyleSheet.create({...})
            List<UMLAnonymousClassDiff> matchedAnonymousClassDiffs = matchedAnonymousClassDiffs(abstractCodeMapping, bodyMapper, true);
            //the initializers of the attributes of an anonymous class are within the statement mapped in the parent mapper, so they only complete its unmapped leaves,
            //i.e., body: JSON.stringify({ origin: ... }) -> body: JSON.stringify(this.buildRequestBody(origin, destination)) keeps origin mapped in the extracted method
            if (declaredInAnonymousClass(bodyMapper))
                matchUnmappedLeaves(srcTree, dstTree, srcStatementNode, dstStatementNode, mappingStore);
            //the lambda mappers match the statements within the lambdas of the expression, so only the rest of the expression is matched here
            else if (matchedAnonymousClassDiffs.isEmpty() && !abstractCodeMapping.getLambdaMappers().isEmpty() && !Constants.isCrossLanguage(LANG1, LANG2)) {
                matchLeavesOutsideLambdas(srcTree, dstTree, srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore);
                optimizationData.getLastStepMappings().add(abstractCodeMapping);
                optimizationData.getLambdaMatchedExpressionMappings().add(abstractCodeMapping);
            }
            else if (matchedAnonymousClassDiffs.isEmpty()) {
                optimizationData.getLastStepMappings().add(abstractCodeMapping);
                if (isPartOfExtractedMethod && withinSingleReturnStatement(abstractCodeMapping.getFragment2(), bodyMapper.getContainer2()))
                    optimizationData.getSharedExtractedReturnedExpressionMappings().add(abstractCodeMapping);
                else if (inlinedMethodMapper(bodyMapper) && withinSingleReturnStatement(abstractCodeMapping.getFragment1(), bodyMapper.getContainer1()))
                    optimizationData.getSharedInlinedReturnedExpressionMappings().add(abstractCodeMapping);
            }
            else
                matchLeavesAroundAnonymousClasses(srcTree, dstTree, srcStatementNode, dstStatementNode, matchedAnonymousClassDiffs, mappingStore);
        } else {
            List<UMLAnonymousClassDiff> matchedAnonymousClassDiffs = matchedAnonymousClassDiffs(abstractCodeMapping, bodyMapper, false);
            if (!matchedAnonymousClassDiffs.isEmpty())
                matchLeavesAroundAnonymousClasses(srcTree, dstTree, srcStatementNode, dstStatementNode, matchedAnonymousClassDiffs, mappingStore);
            else if (!matchCallReplacedWithReturnedExpression(srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore))
                matchLeavesWithinCorrespondingMembers(srcTree, dstTree, srcStatementNode, dstStatementNode, mappingStore);
            additionallyMatchedStatements(srcTree, dstTree, srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore);
            removeArgumentToParameterMappings(srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore);
            matchReplacedDeclarationParts(srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore);
            matchConvertedAssertions(srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore);
        }
        matchReplacedStringLiterals(srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore);
        optimizeVariableDeclarations(abstractCodeMapping);
        //like the return statement of an extracted method, the return statement of an inlined method is not the return statement of the call site,
        //i.e., return end == Character.MAX_VALUE; of isEndMax() and return end == Character.MAX_VALUE && start <= range.end + 1; (commons-lang 13e38e1f)
        if (!isPartOfExtractedMethod && !inlinedMethodMapper(bodyMapper) && srcStatementNode.getType().name.equals(LANG1.RETURN_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.RETURN_STATEMENT)) {
            optimizationData.getSubtreeMappings().addMapping(srcStatementNode,dstStatementNode);
        }
        if (!abstractCodeMapping.getRefactorings().isEmpty()) {
            leafMappingRefactoringAwareness(dstTree, abstractCodeMapping, mappingStore);
        }
    }

    //the type and the initializer of the variable declared by the mapped statements, which the leaf matcher does not match when their kinds differ,
    //i.e., bool and true in constexpr bool use_mmap = true; -> llama_load_mode and LLAMA_LOAD_MODE_MMAP in constexpr llama_load_mode load_mode = LLAMA_LOAD_MODE_MMAP; (llama.cpp e6dd0e29),
    //where the initializer is the same value in the changed type, but not the initializer replaced in the same type, i.e., Node varNode = parent; -> Node varNode = null; (Closure 110)
    private void matchReplacedDeclarationParts(Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping mapping, ExtendedMultiMappingStore mappingStore) {
        List<VariableDeclaration> declarations1 = mapping.getFragment1().getVariableDeclarations();
        List<VariableDeclaration> declarations2 = mapping.getFragment2().getVariableDeclarations();
        if (declarations1.size() != 1 || declarations2.size() != 1)
            return;
        VariableDeclaration declaration1 = declarations1.get(0);
        VariableDeclaration declaration2 = declarations2.get(0);
        if (declaration1.getType() != null && declaration2.getType() != null)
            matchUnmappedLeaves(srcStatementNode, dstStatementNode, declaration1.getType().getLocationInfo(), declaration2.getType().getLocationInfo(), mappingStore);
        boolean typeChanged = declaration1.getType() != null && declaration2.getType() != null && !declaration1.getType().equals(declaration2.getType());
        if (typeChanged && declaration1.getInitializer() != null && declaration2.getInitializer() != null)
            matchUnmappedLeaves(srcStatementNode, dstStatementNode, declaration1.getInitializer().getLocationInfo(), declaration2.getInitializer().getLocationInfo(), mappingStore);
    }

    //an assertion is converted to the other assertion and not to the matcher passed to it as argument,
    //i.e., assertTrue(e instanceof T); -> assertThat(e, instanceOf(T.class)); maps assertTrue to assertThat, and not to instanceOf (spring-framework d5ee787e)
    private void matchConvertedAssertions(Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping mapping, ExtendedMultiMappingStore mappingStore) {
        for (Replacement replacement : mapping.getReplacements()) {
            if (!replacement.getType().equals(ReplacementType.ASSERTION_CONVERSION) || !(replacement instanceof MethodInvocationReplacement conversion))
                continue;
            Tree call1 = TreeUtilFunctions.findByLocationInfo(srcStatementNode, conversion.getInvokedOperationBefore().getLocationInfo(), LANG1, LANG1.METHOD_INVOCATION);
            Tree call2 = TreeUtilFunctions.findByLocationInfo(dstStatementNode, conversion.getInvokedOperationAfter().getLocationInfo(), LANG2, LANG2.METHOD_INVOCATION);
            if (call1 == null || call2 == null)
                continue;
            Tree matcher1 = nestedCounterpart(mappingStore.getSrcs(call2), call1);
            Tree matcher2 = nestedCounterpart(mappingStore.getDsts(call1), call2);
            if (matcher1 == null && matcher2 == null)
                continue;
            Tree mapped1 = matcher1 != null ? matcher1 : call1;
            Tree mapped2 = matcher2 != null ? matcher2 : call2;
            replaceMapping(mapped1, mapped2, call1, call2, mappingStore);
            replaceMapping(TreeUtilFunctions.findChildByType(mapped1, LANG1.SIMPLE_NAME), TreeUtilFunctions.findChildByType(mapped2, LANG2.SIMPLE_NAME),
                    TreeUtilFunctions.findChildByType(call1, LANG1.SIMPLE_NAME), TreeUtilFunctions.findChildByType(call2, LANG2.SIMPLE_NAME), mappingStore);
            replaceMapping(TreeUtilFunctions.findChildByType(mapped1, LANG1.METHOD_INVOCATION_ARGUMENTS), TreeUtilFunctions.findChildByType(mapped2, LANG2.METHOD_INVOCATION_ARGUMENTS),
                    TreeUtilFunctions.findChildByType(call1, LANG1.METHOD_INVOCATION_ARGUMENTS), TreeUtilFunctions.findChildByType(call2, LANG2.METHOD_INVOCATION_ARGUMENTS), mappingStore);
        }
    }

    private static Tree nestedCounterpart(Set<Tree> counterparts, Tree call) {
        if (counterparts == null)
            return null;
        for (Tree counterpart : counterparts) {
            if (counterpart.getParents().contains(call))
                return counterpart;
        }
        return null;
    }

    private static void replaceMapping(Tree mapped1, Tree mapped2, Tree tree1, Tree tree2, ExtendedMultiMappingStore mappingStore) {
        if (mapped1 != null && mapped2 != null && mappingStore.getDsts(mapped1) != null && mappingStore.getDsts(mapped1).contains(mapped2))
            mappingStore.removeMapping(mapped1, mapped2);
        if (tree1 != null && tree2 != null)
            mappingStore.addMapping(tree1, tree2);
    }

    private void matchUnmappedLeaves(Tree srcStatementNode, Tree dstStatementNode, LocationInfo location1, LocationInfo location2, ExtendedMultiMappingStore mappingStore) {
        if (location1 == null || location2 == null)
            return;
        Tree tree1 = TreeUtilFunctions.findByLocationInfo(srcStatementNode, location1, LANG1);
        Tree tree2 = TreeUtilFunctions.findByLocationInfo(dstStatementNode, location2, LANG2);
        if (tree1 != null && tree2 != null && tree1.isLeaf() && tree2.isLeaf() && !mappingStore.isSrcMapped(tree1) && !mappingStore.isDstMapped(tree2))
            mappingStore.addMapping(tree1, tree2);
    }

    //the string literals the model replaced within mapped arrays are mapped with each other, instead of the literals the tree matcher pairs by position,
    //i.e., examples: ['prefix', 'prefix *', 'prefix Yukikaze'] -> examples: ['*', 'Yukikaze'] maps 'prefix *' to '*', and 'prefix' is deleted
    private void matchReplacedStringLiterals(Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping mapping, ExtendedMultiMappingStore mappingStore) {
        for (Replacement replacement : mapping.getReplacements()) {
            if (!replacement.getType().equals(ReplacementType.STRING_LITERAL))
                continue;
            List<LeafExpression> expressions1 = mapping.getFragment1().findExpression(replacement.getBefore());
            List<LeafExpression> expressions2 = mapping.getFragment2().findExpression(replacement.getAfter());
            if (expressions1.size() != 1 || expressions2.size() != 1)
                continue;
            Tree tree1 = TreeUtilFunctions.findByLocationInfo(srcStatementNode, expressions1.get(0).getLocationInfo(), LANG1);
            Tree tree2 = TreeUtilFunctions.findByLocationInfo(dstStatementNode, expressions2.get(0).getLocationInfo(), LANG2);
            if (tree1 == null || tree2 == null || !tree1.getType().name.equals(LANG1.STRING_LITERAL) || !tree2.getType().name.equals(LANG2.STRING_LITERAL) ||
                    !tree1.isIsoStructuralTo(tree2))
                continue;
            //only the elements of the mapped arrays, not the value of match: 'rest' and of id: 'reason',
            //nor the operands of a concatenation, i.e., "---- " + "---- [%s UTC]%n" -> Strings.repeat("-", n) + " [%s UTC]%n" (helios da39bfeb)
            Tree parent1 = tree1.getParent();
            Tree parent2 = tree2.getParent();
            if (parent1 == null || parent2 == null || !parent1.getType().name.equals(LANG1.ARRAY) || !parent2.getType().name.equals(LANG2.ARRAY))
                continue;
            Set<Tree> parentDsts = mappingStore.getDsts(parent1);
            if (parentDsts == null || !parentDsts.contains(parent2))
                continue;
            Set<Tree> dsts = mappingStore.getDsts(tree1);
            if (dsts != null && dsts.contains(tree2))
                continue;
            for (Tree t1 : tree1.preOrder()) {
                Set<Tree> mapped = mappingStore.getDsts(t1);
                if (mapped != null)
                    for (Tree t2 : new ArrayList<>(mapped))
                        mappingStore.removeMapping(t1, t2);
            }
            for (Tree t2 : tree2.preOrder()) {
                Set<Tree> mapped = mappingStore.getSrcs(t2);
                if (mapped != null)
                    for (Tree t1 : new ArrayList<>(mapped))
                        mappingStore.removeMapping(t1, t2);
            }
            mappingStore.addMappingRecursively(tree1, tree2);
        }
    }

    //an argument replaced with a parameter of an extracted or inlined method is mapped as a whole to the parameter, i.e., keyPair -> pemKeyPair,
    //or to the argument of the call, but its parts are not mapped to the parameter,
    //i.e., the owner identifier of event.repository.owner.login is not mapped to the parameter owner of find_app_comment(github, owner, repo, ...)
    private void removeArgumentToParameterMappings(Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping mapping, ExtendedMultiMappingStore mappingStore) {
        if (bodyMapper.getOperationInvocation() == null)
            return;
        Map<String, String> extractedParameterToArgument = bodyMapper.getParameterToArgumentMap2().orElse(Map.of());
        Map<String, String> inlinedParameterToArgument = bodyMapper.getParameterToArgumentMap1().orElse(Map.of());
        for (Replacement replacement : mapping.getReplacements()) {
            if (!replacement.getBefore().equals(extractedParameterToArgument.get(replacement.getAfter())) &&
                    !replacement.getAfter().equals(inlinedParameterToArgument.get(replacement.getBefore())))
                continue;
            for (LeafExpression expression1 : mapping.getFragment1().findExpression(replacement.getBefore())) {
                Tree tree1 = TreeUtilFunctions.findByLocationInfo(srcStatementNode, expression1.getLocationInfo(), LANG1);
                for (LeafExpression expression2 : mapping.getFragment2().findExpression(replacement.getAfter())) {
                    Tree tree2 = TreeUtilFunctions.findByLocationInfo(dstStatementNode, expression2.getLocationInfo(), LANG2);
                    if (tree1 == null || tree2 == null)
                        continue;
                    for (Tree t1 : tree1.preOrder()) {
                        if (t1.getPos() == tree1.getPos() && t1.getEndPos() == tree1.getEndPos())
                            continue;
                        Set<Tree> dsts = mappingStore.getDsts(t1);
                        if (dsts == null)
                            continue;
                        for (Tree t2 : new ArrayList<>(dsts)) {
                            if (t2 == tree2 || t2.getParents().contains(tree2))
                                mappingStore.removeMapping(t1, t2);
                        }
                    }
                    matchParentsOfArgumentAndParameter(tree1, tree2, mappingStore);
                }
            }
        }
    }

    //the parents of an argument and the parameter replacing it, whose other children are mapped, i.e., repo=event.repository.name -> repo=repo,
    //where the keyword and = are mapped, while the argument is mapped to the argument of the call
    private static void matchParentsOfArgumentAndParameter(Tree tree1, Tree tree2, ExtendedMultiMappingStore mappingStore) {
        Tree child1 = outermostWithSameRange(tree1);
        Tree child2 = outermostWithSameRange(tree2);
        Tree parent1 = child1.getParent();
        Tree parent2 = child2.getParent();
        if (parent1 == null || parent2 == null || mappingStore.isSrcMapped(parent1) || mappingStore.isDstMapped(parent2) ||
                !parent1.getType().name.equals(parent2.getType().name) || parent1.getChildren().size() != parent2.getChildren().size() ||
                parent1.getChildPosition(child1) != parent2.getChildPosition(child2))
            return;
        for (int i = 0; i < parent1.getChildren().size(); i++) {
            Tree otherChild1 = parent1.getChild(i);
            if (otherChild1 == child1)
                continue;
            Set<Tree> dsts = mappingStore.getDsts(otherChild1);
            if (dsts == null || !dsts.contains(parent2.getChild(i)))
                return;
        }
        mappingStore.addMapping(parent1, parent2);
    }

    private static Tree outermostWithSameRange(Tree tree) {
        Tree outermost = tree;
        while (outermost.getParent() != null && outermost.getParent().getPos() == tree.getPos() && outermost.getParent().getEndPos() == tree.getEndPos())
            outermost = outermost.getParent();
        return outermost;
    }

    //the = before the mapped initializers, i.e., idx_t file_index = DConstants::INVALID_INDEX; -> idx_t scan_chunk_file_index = DConstants::INVALID_INDEX;
    //the call site of an inlined (extracted) method replaced with (from) its returned expression keeps the rest of the statement,
    //i.e., val size = compute(id) -> val size = when (...) {...}, so the parts of the statement are matched in place
    //and only the call is matched with the returned expression, which may contain a declaration of its own, i.e., when (val record = find(id))
    private boolean matchCallReplacedWithReturnedExpression(Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping mapping, ExtendedMultiMappingStore mappingStore) {
        if (mapping.getReplacements().stream().noneMatch(r -> r.getType().equals(ReplacementType.CALL_REPLACED_WITH_RETURNED_EXPRESSION)))
            return false;
        List<Tree> children1 = srcStatementNode.getChildren();
        List<Tree> children2 = dstStatementNode.getChildren();
        if (children1.size() != children2.size())
            return false;
        for (int i = 0; i < children1.size(); i++) {
            Tree child1 = children1.get(i);
            Tree child2 = children2.get(i);
            if (child1.isIsomorphicTo(child2))
                mappingStore.addMappingRecursively(child1, child2);
            else
                new IgnoringCommentsLeafMatcher(LANG1, LANG2).match(child1, child2, mappingStore);
        }
        return true;
    }

    private void matchEqualOperatorsOfInitializers(Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping mapping, ExtendedMultiMappingStore mappingStore) {
        if(!mapping.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_INITIALIZER) ||
                !mapping.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_INITIALIZER))
            return;
        int srcPosition = srcStatementNode.getParent() != null ? srcStatementNode.positionInParent() : 0;
        int dstPosition = dstStatementNode.getParent() != null ? dstStatementNode.positionInParent() : 0;
        if(srcPosition > 0 && dstPosition > 0) {
            Tree srcPrevious = srcStatementNode.getParent().getChild(srcPosition-1);
            Tree dstPrevious = dstStatementNode.getParent().getChild(dstPosition-1);
            if(srcPrevious.getType().name.equals(LANG1.EQUAL_OPERATOR) && dstPrevious.getType().name.equals(LANG2.EQUAL_OPERATOR)) {
                mappingStore.addMapping(srcPrevious, dstPrevious);
            }
        }
    }

    private void matchParentStatements(Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping mapping, UMLOperationBodyMapper bodyMapper, ExtendedMultiMappingStore mappingStore) {
        if(srcStatementNode.getParent() != null && srcStatementNode.getParent().getType().name.equals(LANG1.STATEMENTS) && dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.STATEMENTS) &&
                correspondingParents(mapping, bodyMapper)) {
            mappingStore.addMapping(srcStatementNode.getParent(), dstStatementNode.getParent());
        }
    }

    //the parents of two mapped statements correspond in the mapper of two corresponding functions, while in an extracted, inlined or moved code fragment only if the model maps them,
    //i.e., not the body of skipLong() { skip(LONG_SIZE) } and the body of the scan it is inlined to, which the scan before the commit is mapped to
    private static boolean correspondingParents(AbstractCodeMapping mapping, UMLOperationBodyMapper bodyMapper) {
        CompositeStatementObject parent1 = mapping.getFragment1().getParent();
        CompositeStatementObject parent2 = mapping.getFragment2().getParent();
        if(!bodyMapper.isMoveCode() && bodyMapper.getOperationInvocation() == null)
            return !isTryBlockOfBody(parent1, parent2) && !isTryBlockOfBody(parent2, parent1);
        for(AbstractCodeMapping m : bodyMapper.getMappings()) {
            if(m.getFragment1() == parent1 && m.getFragment2() == parent2)
                return true;
        }
        return false;
    }

    //the body block of a function or lambda corresponds to the body block of the other one, and not to the block of an added or removed try, i.e.,
    //withContext(ioDispatcher) { try { val task = tasksDao.getTaskById(taskId) ... } } -> withContext(ioDispatcher) { return@withContext tasksDao.getTaskById(taskId) }
    private static boolean isTryBlockOfBody(CompositeStatementObject tryBlock, CompositeStatementObject body) {
        return tryBlock != null && body != null && body.getParent() == null &&
                tryBlock.getLocationInfo().getCodeElementType().equals(CodeElementType.TRY_STATEMENT);
    }

    //Kotlin call_expression -> [callee, call_suffix -> [value_arguments?, annotated_lambda -> lambda_literal -> [lambda_parameters?, arrow?, statements]]],
    //match everything except the body of the lambda, which is matched by the lambda mappers, i.e., list.forEachIndexed { index, item -> ... }
    private void processCallWithTrailingLambda(Tree srcStatementNode, Tree dstStatementNode, ExtendedMultiMappingStore mappingStore) {
        Tree suffix1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.CALL_SUFFIX);
        Tree suffix2 = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.CALL_SUFFIX);
        if(suffix1 == null || suffix2 == null)
            return;
        //the callee, i.e., list.forEachIndexed
        Tree callee1 = srcStatementNode.getChild(0);
        Tree callee2 = dstStatementNode.getChild(0);
        if(callee1 != suffix1 && callee2 != suffix2) {
            new LeafMatcher(LANG1, LANG2).match(callee1, callee2, mappingStore);
        }
        mappingStore.addMapping(suffix1, suffix2);
        Pair<Tree,Tree> arguments = Helpers.findPairOfType(suffix1, suffix2, LANG1.METHOD_INVOCATION_ARGUMENTS, LANG2.METHOD_INVOCATION_ARGUMENTS);
        if(arguments != null) {
            new LeafMatcher(LANG1, LANG2).match(arguments.first, arguments.second, mappingStore);
        }
        Pair<Tree,Tree> annotatedLambdas = Helpers.findPairOfType(suffix1, suffix2, LANG1.ANNOTATED_LAMBDA, LANG2.ANNOTATED_LAMBDA);
        if(annotatedLambdas == null)
            return;
        mappingStore.addMapping(annotatedLambdas.first, annotatedLambdas.second);
        Pair<Tree,Tree> lambdaLiterals = Helpers.findPairOfType(annotatedLambdas.first, annotatedLambdas.second, LANG1.LAMBDA_LITERAL, LANG2.LAMBDA_LITERAL);
        if(lambdaLiterals == null)
            return;
        mappingStore.addMapping(lambdaLiterals.first, lambdaLiterals.second);
        Pair<Tree,Tree> parameters = Helpers.findPairOfType(lambdaLiterals.first, lambdaLiterals.second, LANG1.LAMBDA_PARAMETERS, LANG2.LAMBDA_PARAMETERS);
        if(parameters != null) {
            new LeafMatcher(LANG1, LANG2).match(parameters.first, parameters.second, mappingStore);
        }
        Pair<Tree,Tree> arrows = Helpers.findPairOfType(lambdaLiterals.first, lambdaLiterals.second, LANG1.ARROW, LANG2.ARROW);
        if(arrows != null) {
            mappingStore.addMapping(arrows.first, arrows.second);
        }
    }

    //JS/TS calls with arrow function arguments, i.e., useEffect(() => {...}, [dependencies])
    //the arrow function bodies are matched by the lambda mappers, the remaining arguments are matched if isomorphic
    private void processArgumentsWithArrowFunction(Tree call1, Tree call2, ExtendedMultiMappingStore mappingStore) {
        Pair<Tree,Tree> arguments = Helpers.findPairOfType(call1, call2, LANG1.METHOD_INVOCATION_ARGUMENTS, LANG2.METHOD_INVOCATION_ARGUMENTS);
        if(arguments == null || arguments.first.getChildren().size() != arguments.second.getChildren().size() ||
                arguments.first.getChildren().stream().noneMatch(child -> child.getType().name.equals(LANG1.ARROW_FUNCTION))) {
            return;
        }
        Tree callee1 = call1.getChild(0);
        Tree callee2 = call2.getChild(0);
        if(callee1.isIsomorphicTo(callee2)) {
            mappingStore.addMappingRecursively(callee1, callee2);
        }
        mappingStore.addMapping(arguments.first, arguments.second);
        for(int i=0; i<arguments.first.getChildren().size(); i++) {
            Tree argument1 = arguments.first.getChild(i);
            Tree argument2 = arguments.second.getChild(i);
            if(argument1.getType().name.equals(LANG1.ARROW_FUNCTION) && argument2.getType().name.equals(LANG2.ARROW_FUNCTION)) {
                mappingStore.addMapping(argument1, argument2);
                processArrowFunction(argument1, argument2, mappingStore, LANG1, LANG2);
            }
            else if(argument1.isIsomorphicTo(argument2)) {
                mappingStore.addMappingRecursively(argument1, argument2);
            }
        }
    }

    private boolean containsLambdaMapperWithNonMappedLeaves(AbstractCodeMapping abstractCodeMapping, Tree srcStatementNode, Tree dstStatementNode) {
        if(abstractCodeMapping.getLambdaMappers().size() > 0 && !srcStatementNode.isIsoStructuralTo(dstStatementNode)) {
            for(UMLOperationBodyMapper lambdaMapper : abstractCodeMapping.getLambdaMappers()) {
                if(lambdaMapper.getParentMapper() !=  null && lambdaMapper.getParentMapper().getParentMapper() != null)
                    continue;
                int nonMappedT2 = lambdaMapper.getNonMappedLeavesT2().size();
                for(AbstractCodeFragment fragment2 : lambdaMapper.getNonMappedLeavesT2()) {
                    if(lambdaMapper.getParentMapper() != null) {
                        for(UMLOperationBodyMapper childMapper : lambdaMapper.getParentMapper().getChildMappers()) {
                            //only the invocations of extracted methods are in the second file, the invocations of inlined methods are in the first file
                            boolean invocationInSecondFile = childMapper.getContainer1() == lambdaMapper.getParentMapper().getContainer1();
                            if(invocationInSecondFile && fragment2.getLocationInfo().subsumes(childMapper.getOperationInvocation().getLocationInfo())) {
                                nonMappedT2--;
                                break;
                            }
                        }
                        if(fragment2.getLocationInfo().getCodeElementType().equals(CodeElementType.RETURN_STATEMENT)) {
                            nonMappedT2--;
                        }
                    }
                }
                if(lambdaMapper.getNonMappedLeavesT1().size() > 0 && nonMappedT2 > 0) {
                    return true;
                }
            }
        }
        return false;
    }

    //the matched test suites describe('...', () => {...}) and tests it('...', () => {...}) whose callbacks are matched by their mappers in the model
    private static boolean matchedThroughLambdaMappers(AbstractCodeMapping abstractCodeMapping, Tree srcStatementNode, Tree dstStatementNode) {
        if(!srcStatementNode.isIsoStructuralTo(dstStatementNode)) {
            for(UMLOperationBodyMapper lambdaMapper : abstractCodeMapping.getLambdaMappers()) {
                if(lambdaMapper.isTestCallbackMapper())
                    return true;
            }
        }
        return false;
    }

    //the leaves of a statement matched through its lambda mappers that are outside the lambda bodies, i.e., the lambdas, their parameters
    //and the arguments of the call other than the callbacks, while the leaves within the lambda bodies are left to the lambda mappers
    private void matchLeavesOutsideLambdas(Tree srcTree, Tree dstTree, Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping abstractCodeMapping, ExtendedMultiMappingStore mappingStore) {
        matchLeavesOutsideLambdas(srcTree, dstTree, srcStatementNode, dstStatementNode, abstractCodeMapping, mappingStore, false);
    }

    //allLambdaBodies: the bodies of all lambdas of the statements are excluded, not only the ones of the lambda mappers,
    //while otherwise the leaves within the bodies of the lambdas without signature diff are matched, i.e., the story callbacks of storiesOf().add()
    private void matchLeavesOutsideLambdas(Tree srcTree, Tree dstTree, Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping abstractCodeMapping, ExtendedMultiMappingStore mappingStore, boolean allLambdaBodies) {
        List<LocationInfo> lambdas1 = new ArrayList<>();
        List<LocationInfo> lambdas2 = new ArrayList<>();
        if(allLambdaBodies) {
            for(LambdaExpressionObject lambda : abstractCodeMapping.getFragment1().getLambdas()) {
                LocationInfo body = bodyLocation(lambda);
                if(body != null)
                    lambdas1.add(body);
            }
            for(LambdaExpressionObject lambda : abstractCodeMapping.getFragment2().getLambdas()) {
                LocationInfo body = bodyLocation(lambda);
                if(body != null)
                    lambdas2.add(body);
            }
        }
        for(UMLOperationBodyMapper lambdaMapper : abstractCodeMapping.getLambdaMappers()) {
            if(lambdaMapper.getOperationSignatureDiff().isPresent()) {
                LocationInfo body1 = bodyLocation(lambdaMapper.getOperationSignatureDiff().get().getRemovedOperation());
                LocationInfo body2 = bodyLocation(lambdaMapper.getOperationSignatureDiff().get().getAddedOperation());
                if(body1 != null)
                    lambdas1.add(body1);
                if(body2 != null)
                    lambdas2.add(body2);
            }
        }
        //the code outside the lambda bodies is usually unchanged (i.e., the call of a test suite describe('...', () => {...})),
        //so its nodes are paired in order, without matching the whole statement including the lambda bodies
        List<Tree> outside1 = new ArrayList<>();
        List<Tree> outside2 = new ArrayList<>();
        nodesOutside(srcStatementNode, lambdas1, outside1);
        nodesOutside(dstStatementNode, lambdas2, outside2);
        if (identicalNodes(outside1, outside2)) {
            for (int i = 0; i < outside1.size(); i++) {
                if (unmappedBetween(srcStatementNode, dstStatementNode, outside1.get(i), outside2.get(i), mappingStore))
                    mappingStore.addMapping(outside1.get(i), outside2.get(i));
            }
            return;
        }
        ExtendedMultiMappingStore leafMappings = new ExtendedMultiMappingStore(srcTree, dstTree, LANG1, LANG2);
        new IgnoringCommentsLeafMatcher(LANG1, LANG2).match(srcStatementNode, dstStatementNode, leafMappings);
        for (Mapping mapping : leafMappings) {
            if (unmappedBetween(srcStatementNode, dstStatementNode, mapping.first, mapping.second, mappingStore) &&
                    !within(mapping.first, lambdas1) && !within(mapping.second, lambdas2))
                mappingStore.addMapping(mapping.first, mapping.second);
        }
    }

    //the nodes of two mapped statements are not mapped yet, except to the other statements that one of the statements is mapped with, i.e., the tests
    //run_main_script_keeps_cached_parse() and run_main_script_reloads() merged into the parameterized test run_main_script(reparses), whose call Playground::setup(...) is mapped with both calls
    private static boolean unmappedBetween(Tree srcStatementNode, Tree dstStatementNode, Tree node1, Tree node2, ExtendedMultiMappingStore mappingStore) {
        return mappedOnlyWithin(mappingStore.getDsts(node1), mappingStore.getDsts(srcStatementNode), dstStatementNode) &&
                mappedOnlyWithin(mappingStore.getSrcs(node2), mappingStore.getSrcs(dstStatementNode), srcStatementNode);
    }

    private static boolean mappedOnlyWithin(Set<Tree> mapped, Set<Tree> mappedStatements, Tree statement) {
        return unmapped(mapped) || (mappedStatements != null && mapped.stream().allMatch(node ->
                mappedStatements.stream().anyMatch(other -> other != statement && node.getPos() >= other.getPos() && node.getEndPos() <= other.getEndPos())));
    }

    //the nodes of a statement in pre-order, without the nodes strictly within the lambda bodies
    private static void nodesOutside(Tree node, List<LocationInfo> lambdaBodies, List<Tree> nodes) {
        if (within(node, lambdaBodies))
            return;
        nodes.add(node);
        for (Tree child : node.getChildren())
            nodesOutside(child, lambdaBodies, nodes);
    }

    private static boolean identicalNodes(List<Tree> nodes1, List<Tree> nodes2) {
        if (nodes1.size() != nodes2.size())
            return false;
        for (int i = 0; i < nodes1.size(); i++) {
            if (!nodes1.get(i).getType().name.equals(nodes2.get(i).getType().name) || !nodes1.get(i).getLabel().equals(nodes2.get(i).getLabel()))
                return false;
        }
        return true;
    }

    //the body (block or expression) of a lambda, or of the operation of an anonymous class matched with a lambda
    private static LocationInfo bodyLocation(gr.uom.java.xmi.VariableDeclarationContainer container) {
        if(container instanceof LambdaExpressionObject lambda) {
            if(lambda.getBody() != null)
                return lambda.getBody().getCompositeStatement().getLocationInfo();
            if(lambda.getExpression() != null)
                return lambda.getExpression().getLocationInfo();
        }
        else if(container instanceof gr.uom.java.xmi.UMLOperation operation && operation.getBody() != null) {
            return operation.getBody().getCompositeStatement().getLocationInfo();
        }
        return null;
    }

    //strictly within a lambda body, as the nodes spanning the whole body are the lambda itself, i.e., lambda_literal and annotated_lambda in Kotlin
    private static boolean within(Tree node, List<LocationInfo> locations) {
        for (LocationInfo location : locations) {
            if (node.getPos() >= location.getStartOffset() && node.getEndPos() <= location.getEndOffset() &&
                    (node.getPos() != location.getStartOffset() || node.getEndPos() != location.getEndOffset()))
                return true;
        }
        return false;
    }

    //a JavaScript parameter is only a name, while a TypeScript parameter is wrapped in a parameter (holding its name and its type annotation, if any),
    //and the single parameter of an arrow function written without parentheses has no parameter list either,
    //so the names are mapped and the wrappers are flattened, as the name is not moved, where only the parentheses and the type annotations are inserted,
    //i.e., props => (...) -> (props: P) => (...) and (content, message) => {...} -> (content, message) => {...}
    private void alignLambdaParameters(Tree srcTree, Tree dstTree, AbstractCodeMapping mapping, ExtendedMultiMappingStore mappingStore) {
        if(!PathFileUtils.isTypeScriptFile(mapping.getFragment1().getLocationInfo().getFilePath()) ||
                !PathFileUtils.isTypeScriptFile(mapping.getFragment2().getLocationInfo().getFilePath()))
            return;
        List<LambdaExpressionObject> lambdas1 = mapping.getFragment1().getLambdas();
        List<LambdaExpressionObject> lambdas2 = mapping.getFragment2().getLambdas();
        if(lambdas1.size() != lambdas2.size())
            return;
        for(int i=0; i<lambdas1.size(); i++) {
            List<VariableDeclaration> parameters1 = lambdas1.get(i).getParameters();
            List<VariableDeclaration> parameters2 = lambdas2.get(i).getParameters();
            if(parameters1.size() != parameters2.size())
                continue;
            for(int j=0; j<parameters1.size(); j++) {
                if(!parameters1.get(j).getVariableName().equals(parameters2.get(j).getVariableName()))
                    continue;
                Tree node1 = TreeUtilFunctions.findByLocationInfo(srcTree, parameters1.get(j).getLocationInfo(), LANG1);
                Tree node2 = TreeUtilFunctions.findByLocationInfo(dstTree, parameters2.get(j).getLocationInfo(), LANG2);
                if(node1 != null && node2 != null)
                    alignParameter(node1, node2, mappingStore, optimizationData.getDeferredFlattenings(), LANG1, LANG2);
            }
        }
    }

    //maps the names of the paired parameters when only one of them is wrapped, and registers the flattening of the wrappers
    public static boolean alignParameter(Tree node1, Tree node2, ExtendedMultiMappingStore mappingStore, DeferredFlattenings deferredFlattenings, Constants LANG1, Constants LANG2) {
        Tree name1 = bareParameter(node1, LANG1);
        Tree parameter2 = wrappedParameter(node2, LANG2);
        if(name1 != null && parameter2 != null) {
            Tree parameterList2 = parameter2.getParent();
            boolean withoutParentheses = name1.getParent().getType().name.equals(LANG1.ARROW_FUNCTION);
            if(withoutParentheses && !isOnlyArrowFunctionParameter(parameter2, LANG2))
                return false;
            mappingStore.addMapping(name1, parameter2.getChild(0));
            deferredFlattenings.flattenTargetRemovingAllMappings(parameterList2, parameter2);
            if(withoutParentheses)
                deferredFlattenings.flattenTargetRemovingAllMappings(parameterList2.getParent(), parameterList2);
            return true;
        }
        Tree parameter1 = wrappedParameter(node1, LANG1);
        Tree name2 = bareParameter(node2, LANG2);
        if(parameter1 != null && name2 != null) {
            Tree parameterList1 = parameter1.getParent();
            boolean withoutParentheses = name2.getParent().getType().name.equals(LANG2.ARROW_FUNCTION);
            if(withoutParentheses && !isOnlyArrowFunctionParameter(parameter1, LANG1))
                return false;
            mappingStore.addMapping(parameter1.getChild(0), name2);
            deferredFlattenings.flattenRemovingAllMappings(parameterList1, parameter1);
            if(withoutParentheses)
                deferredFlattenings.flattenRemovingAllMappings(parameterList1.getParent(), parameterList1);
            return true;
        }
        return false;
    }

    //a parameter that is only a name, in a JavaScript parameter list or of an arrow function without parentheses, i.e., x in function(x) {...} or x => x + 1
    private static Tree bareParameter(Tree node, Constants LANG) {
        if(node.getType().name.equals(LANG.SIMPLE_NAME) && node.getParent() != null &&
                (node.getParent().getType().name.equals(LANG.ARROW_FUNCTION) || node.getParent().getType().name.equals(LANG.FORMAL_PARAMETERS)))
            return node;
        return null;
    }

    //a TypeScript parameter starting with its name, i.e., x: number in (x: number) => x + 1, or x in (x) => x + 1
    private static Tree wrappedParameter(Tree node, Constants LANG) {
        Tree parameter = node.getType().name.equals(LANG.SIMPLE_NAME) ? node.getParent() : node;
        if(parameter == null || !parameter.getType().name.equals(LANG.REQUIRED_PARAMETER) || parameter.getChildren().isEmpty() ||
                !parameter.getChild(0).getType().name.equals(LANG.SIMPLE_NAME))
            return null;
        Tree parameterList = parameter.getParent();
        if(parameterList == null || !parameterList.getType().name.equals(LANG.FORMAL_PARAMETERS))
            return null;
        return parameter;
    }

    //the only parameter of an arrow function, i.e., x: number in (x: number) => x + 1
    private static boolean isOnlyArrowFunctionParameter(Tree parameter, Constants LANG) {
        Tree parameterList = parameter.getParent();
        if(parameterList.getParent() == null || !parameterList.getParent().getType().name.equals(LANG.ARROW_FUNCTION))
            return false;
        for(Tree child : parameterList.getChildren()) {
            if(child != parameter && !child.getType().name.equals(LANG.OPENING_PARENTHESIS) && !child.getType().name.equals(LANG.CLOSING_PARENTHESIS))
                return false;
        }
        return true;
    }

    private static boolean containsObjectPattern(Tree tree, Constants LANG) {
        for(Tree descendant : tree.getDescendants()) {
            if(descendant.getType().name.equals(LANG.OBJECT_PATTERN)) {
                return true;
            }
        }
        return false;
    }

    public static void processArrowFunction(Tree srcStatementNode, Tree dstStatementNode,
            ExtendedMultiMappingStore mappingStore, Constants LANG1, Constants LANG2) {
        Pair<Tree, Tree> formal_parameters = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.FORMAL_PARAMETERS, LANG2.FORMAL_PARAMETERS);
        //the properties of an object pattern correspond by name, not by position, i.e., { tabs, activeTab, onSelectTab, ..., onTabChange } and
        //{ tabs, activeTab, collectionInfo, onSelectTab, ... }, so they are matched by the parameters of the model, unless identical
        if(formal_parameters != null && formal_parameters.first.isIsoStructuralTo(formal_parameters.second) &&
                (!containsObjectPattern(formal_parameters.first, LANG1) || TreeUtilFunctions.isIsomorphicTo(formal_parameters.first, formal_parameters.second))) {
            mappingStore.addMappingRecursively(formal_parameters.first, formal_parameters.second);
        }
        else if(formal_parameters != null) {
            mappingStore.addMapping(formal_parameters.first, formal_parameters.second);
            Pair<Tree, Tree> open_parenthesis = Helpers.findPairOfType(formal_parameters.first, formal_parameters.second, LANG1.OPENING_PARENTHESIS, LANG2.OPENING_PARENTHESIS);
            if(open_parenthesis != null) {
                mappingStore.addMapping(open_parenthesis.first, open_parenthesis.second);
            }
            Pair<Tree, Tree> close_parenthesis = Helpers.findPairOfType(formal_parameters.first, formal_parameters.second, LANG1.CLOSING_PARENTHESIS, LANG2.CLOSING_PARENTHESIS);
            if(close_parenthesis != null) {
                mappingStore.addMapping(close_parenthesis.first, close_parenthesis.second);
            }
        }
        Pair<Tree, Tree> arrows = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.ARROW_TOKEN, LANG2.ARROW_TOKEN);
        if(arrows != null) {
            mappingStore.addMapping(arrows.first, arrows.second);
        }
        //the identical return types, i.e., async (params: DamageRollParams = {}): Promise<Rolled<DamageRoll> | string | null> => {...} (pf2e 4a785a63)
        Pair<Tree, Tree> returnTypes = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.TYPE_ANNOTATION, LANG2.TYPE_ANNOTATION);
        if(returnTypes != null && returnTypes.first.isIsomorphicTo(returnTypes.second)) {
            mappingStore.addMappingRecursively(returnTypes.first, returnTypes.second);
        }
        Pair<Tree, Tree> functions = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.FUNCTION, LANG2.FUNCTION);
        if(functions != null) {
            mappingStore.addMapping(functions.first, functions.second);
        }
        Pair<Tree, Tree> async = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.ASYNC_KEYWORD, LANG2.ASYNC_KEYWORD);
        if(async != null) {
            mappingStore.addMapping(async.first, async.second);
        }
        Pair<Tree, Tree> blocks = Helpers.findPairOfType(srcStatementNode,dstStatementNode, LANG1.STATEMENT_BLOCK, LANG2.STATEMENT_BLOCK);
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

    private void additionallyMatchedStatements(Tree srcTree, Tree dstTree, Tree srcStatementNode, Tree dstStatementNode, AbstractCodeMapping abstractCodeMapping, ExtendedMultiMappingStore mappingStore) {
        if (abstractCodeMapping != null) {
            for (Replacement replacement : abstractCodeMapping.getReplacements()) {
                if (replacement instanceof CompositeReplacement) {
                    CompositeReplacement compositeReplacement = (CompositeReplacement) replacement;
                    if (!compositeReplacement.getAdditionallyMatchedStatements1().isEmpty()) {
                        for (AbstractCodeFragment abstractCodeFragment : compositeReplacement.getAdditionallyMatchedStatements1()) {
                            Tree srcAdditionalTree = TreeUtilFunctions.findByLocationInfo(srcTree, abstractCodeFragment.getLocationInfo(), LANG1);
                            new LeafMatcher(LANG1, LANG2).match(srcAdditionalTree, dstStatementNode, mappingStore);
                        }
                    } else if (!compositeReplacement.getAdditionallyMatchedStatements2().isEmpty()) {
                        for (AbstractCodeFragment abstractCodeFragment : compositeReplacement.getAdditionallyMatchedStatements2()) {
                            Tree dstAdditionalTree = TreeUtilFunctions.findByLocationInfo(dstTree, abstractCodeFragment.getLocationInfo(), LANG2);
                            new LeafMatcher(LANG1, LANG2).match(srcStatementNode, dstAdditionalTree, mappingStore);
                        }
                    }
                }
            }
        }
    }

    private void leafMappingRefactoringAwareness(Tree dstTree, AbstractCodeMapping abstractCodeMapping, ExtendedMultiMappingStore mappingStore) {
        for (Refactoring refactoring : abstractCodeMapping.getRefactorings()) {
            if (refactoring instanceof ExtractVariableRefactoring)
            {
                ExtractVariableRefactoring extractVariableRefactoring = (ExtractVariableRefactoring) refactoring;
                for (AbstractCodeMapping reference : extractVariableRefactoring.getReferences()) {
                    //the references in other files than the new container
                    if (!reference.getFragment2().getLocationInfo().getFilePath().equals(bodyMapper.getContainer2().getLocationInfo().getFilePath()))
                        continue;
                    for (LeafExpression variable : reference.getFragment2().getVariables()) {
                        if (variable.getString().equals(extractVariableRefactoring.getVariableDeclaration().getVariableName())) {
                            Tree referenceNode = TreeUtilFunctions.findByLocationInfo(dstTree, variable.getLocationInfo(), LANG2);
                            if (referenceNode != null)
                            {
                                if (!referenceNode.getChildren().isEmpty()){
                                    referenceNode = referenceNode.getChild(0);
                                }
                                if (mappingStore.isDstMapped(referenceNode) && !mappingStore.isDstMultiMapped(referenceNode)) {
                                    Tree tempSrc = mappingStore.getSrcs(referenceNode).iterator().next();
                                    mappingStore.removeMapping(tempSrc, referenceNode);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private void optimizeVariableDeclarations(AbstractCodeMapping abstractCodeMapping) {
        List<VariableDeclaration> variableDeclarations1 = abstractCodeMapping.getFragment1().getVariableDeclarations();
        List<VariableDeclaration> variableDeclarations2 = abstractCodeMapping.getFragment2().getVariableDeclarations();
        if (variableDeclarations1.size() == 1 && variableDeclarations2.isEmpty()){
            if (variableDeclarations1.get(0).getInitializer() != null)
                if (abstractCodeMapping.getFragment2().toString().contains(variableDeclarations1.get(0).getInitializer().toString()))
                    optimizationData.getLastStepMappings().add(new LeafMapping(variableDeclarations1.get(0).getInitializer(), abstractCodeMapping.getFragment2(),null,null));
        }
        if (variableDeclarations1.isEmpty() && variableDeclarations2.size() == 1){
            if (variableDeclarations2.get(0).getInitializer() != null)
                if (abstractCodeMapping.getFragment1().toString().contains(variableDeclarations2.get(0).getInitializer().toString()))
                    optimizationData.getLastStepMappings().add(new LeafMapping(abstractCodeMapping.getFragment1(),variableDeclarations2.get(0).getInitializer(),null,null));
        }
    }

    //a Kotlin call with a trailing lambda is removed from (added to) the end of a call chain, so the other call corresponds only to its receiver,
    //i.e., HomeAdapter(homeItemData).apply { animationEnable = true } -> HomeAdapter(homeItemData) (BaseRecyclerViewAdapterHelper 29dc3c5f)
    private boolean isReceiverOfCallChain(Tree chain, Tree call) {
        Tree current = chain;
        while(current.getType().name.equals(LANG1.METHOD_INVOCATION) && current.getChildren().size() == 2 &&
                current.getChild(0).getType().name.equals(LANG1.NAVIGATION_EXPRESSION) && !current.getChild(0).isLeaf() &&
                !current.getChild(1).isLeaf() && current.getChild(1).getChild(0).getType().name.equals(LANG1.ANNOTATED_LAMBDA)) {
            current = current.getChild(0).getChild(0);
            if(current.getType().name.equals(LANG1.METHOD_INVOCATION) && current.isIsomorphicTo(call))
                return true;
        }
        return false;
    }
}
