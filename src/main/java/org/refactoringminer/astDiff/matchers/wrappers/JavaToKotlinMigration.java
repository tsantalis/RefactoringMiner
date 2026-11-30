package org.refactoringminer.astDiff.matchers.wrappers;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.refactoringminer.api.Refactoring;
import org.refactoringminer.astDiff.models.ASTDiff;
import org.refactoringminer.astDiff.models.DeferredFlattenings;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.QualifiedNameAlignment;
import org.refactoringminer.astDiff.utils.Helpers;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

import com.github.gumtreediff.tree.DefaultTree;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.decomposition.AbstractCall;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.diff.ExtractVariableRefactoring;
import com.github.gumtreediff.tree.Tree;
import com.github.gumtreediff.tree.TypeSet;
import com.github.gumtreediff.utils.Pair;

public class JavaToKotlinMigration {

    //deferredFlattenings: the flattenings of the Java tree are deferred until all diffs are matched, so that the Java tree has the same structure
    //for all the Kotlin trees it is matched with (i.e., a statement of a method inlined to multiple call sites)
    public static void handleCompositeMapping(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(srcStatementNode.getType().name.equals(LANG1.CATCH_CLAUSE) && dstStatementNode.getType().name.equals(LANG2.CATCH_CLAUSE)) {
            Tree singleVariableDeclaration1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.SINGLE_VARIABLE_DECLARATION);
            Tree parameter2 = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.PARAMETER);
            if(singleVariableDeclaration1 != null && parameter2 != null) {
                handleParameterMapping(mappingStore, singleVariableDeclaration1, parameter2, LANG1, LANG2, deferredFlattenings);
            }
            Tree block1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.BLOCK);
            Tree block2 = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.STATEMENTS);
            if(block1 != null && block2 != null) {
                mappingStore.addMapping(block1, block2);
            }
        }
        else if(srcStatementNode.getType().name.equals(LANG1.LABELED_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.LABELED)) {
            //the labels of the labeled statements, i.e., outer: for (...) -> outer@ for (...)
            Tree label1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.SIMPLE_NAME);
            Tree label2 = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.LABEL);
            if(label1 != null && label2 != null) {
                mappingStore.addMapping(label1, label2);
            }
        }
        else if(srcStatementNode.getType().name.equals(LANG1.TRY_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.TRY_STATEMENT)) {
            Tree block1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.BLOCK);
            Tree block2 = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.STATEMENTS);
            if(block1 != null && block2 != null) {
                mappingStore.addMapping(block1, block2);
            }
        }
        else if(srcStatementNode.getType().name.equals(LANG1.TRY_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            handleTryToLambdaCallMapping(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, deferredFlattenings);
        }
        else if(srcStatementNode.getType().name.equals(LANG1.IF_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.IF_STATEMENT) &&
                srcStatementNode.getChildren().size() > 0 && dstStatementNode.getChildren().size() > 0) {
            Tree expression1 = srcStatementNode.getChild(0);
            Tree expression2 = dstStatementNode.getChild(0);
            handleLeafMapping(mappingStore, expression1, expression2, LANG1, LANG2, deferredFlattenings);
        }
        else if(srcStatementNode.getType().name.equals(LANG1.SWITCH_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.WHEN_EXPRESSION) &&
                srcStatementNode.getChildren().size() > 0) {
            //align Kotlin when_expression -> when_subject -> expression with Java SwitchStatement -> expression, as the Java switch expression has no wrapper,
            //i.e., switch (response.code()) {...} -> when (response.code()) {...}
            Tree subject2 = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.WHEN_SUBJECT);
            if(subject2 != null && subject2.getChildren().size() == 1) {
                Tree expression1 = srcStatementNode.getChild(0);
                Tree expression2 = subject2.getChild(0);
                flattenDstChildKeepingMappings(deferredFlattenings, dstStatementNode, subject2);
                mappingStore.addMapping(expression1, expression2);
                handleLeafMapping(mappingStore, expression1, expression2, LANG1, LANG2, deferredFlattenings);
            }
        }
        else if(srcStatementNode.getType().name.equals(LANG1.WHILE_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.WHILE_STATEMENT) &&
                srcStatementNode.getChildren().size() > 0 && dstStatementNode.getChildren().size() > 0) {
            Tree expression1 = srcStatementNode.getChild(0);
            Tree expression2 = dstStatementNode.getChild(0);
            if(!handleWhileConditionMovedToBody(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, deferredFlattenings)) {
                handleLeafMapping(mappingStore, expression1, expression2, LANG1, LANG2, deferredFlattenings);
            }
        }
        else if((srcStatementNode.getType().name.equals(LANG1.SYNCHRONIZED_STATEMENT) || (srcStatementNode.getType().name.equals(LANG1.IF_STATEMENT) && isRequireOrCheckCall(dstStatementNode, LANG2))) &&
                dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION) && dstStatementNode.getChildren().size() > 1) {
            //the if statement throwing an exception is replaced with a call to require or check, aligned as the synchronized statement,
            //i.e., if (x != null) throw new IllegalStateException("message"); -> check(x == null) { "message" }
            //the exception message and the lambda statement are found before the Kotlin tree is restructured
            Tree message1 = srcStatementNode.getType().name.equals(LANG1.IF_STATEMENT) ? exceptionMessage(srcStatementNode, LANG1) : null;
            Tree message2 = message1 != null ? singleLambdaStatement(dstStatementNode, LANG2) : null;
            //the Kotlin nodes flattened into the call, to compute its children when the flattenings are deferred
            Set<Tree> flattenedSynchronized2 = Collections.newSetFromMap(new IdentityHashMap<>());
            Tree suffix2 = dstStatementNode.getChild(1);
            if(suffix2.getType().name.equals(LANG2.CALL_SUFFIX) && suffix2.getChildren().size() > 0 && suffix2.getChild(0).getType().name.equals(LANG2.ANNOTATED_LAMBDA) &&
                    suffix2.getChild(0).getChildren().size() > 0 && suffix2.getChild(0).getChild(0).getType().name.equals(LANG2.LAMBDA_LITERAL)) {
                Tree annotatedLambda2 = suffix2.getChild(0);
                Tree lambdaLiteral2 = annotatedLambda2.getChild(0);
                Tree statements2 = TreeUtilFunctions.findChildByType(lambdaLiteral2, LANG2.STATEMENTS);
                Tree block1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.BLOCK);
                if(block1 != null && statements2 != null) {
                    //align call_expression -> call_suffix -> annotated_lambda -> lambda_literal with Java SynchronizedStatement -> Block
                    flattenDstChild(mappingStore, deferredFlattenings, dstStatementNode, suffix2);
                    flattenDstChild(mappingStore, deferredFlattenings, dstStatementNode, annotatedLambda2);
                    flattenedSynchronized2.add(suffix2);
                    flattenedSynchronized2.add(annotatedLambda2);
                    //align lambda_literal -> statements -> stmt* with Java Block -> stmt*, as in function_body and control_structure_body including the braces of the block
                    flattenDstChild(mappingStore, deferredFlattenings, lambdaLiteral2, statements2);
                    removeDstMappingsOfCounterpart(mappingStore, deferredFlattenings, lambdaLiteral2, srcStatementNode);
                    mappingStore.addMapping(block1, lambdaLiteral2);
                }
                else if(block1 == null && statements2 != null && srcStatementNode.getType().name.equals(LANG1.IF_STATEMENT)) {
                    //align call_expression -> call_suffix -> annotated_lambda -> lambda_literal -> statements -> stmt with Java IfStatement -> stmt, when the if statement has no block
                    flattenDstChild(mappingStore, deferredFlattenings, dstStatementNode, suffix2);
                    flattenDstChild(mappingStore, deferredFlattenings, dstStatementNode, annotatedLambda2);
                    flattenDstChild(mappingStore, deferredFlattenings, dstStatementNode, lambdaLiteral2);
                    flattenDstChild(mappingStore, deferredFlattenings, dstStatementNode, statements2);
                    flattenedSynchronized2.addAll(List.of(suffix2, annotatedLambda2, lambdaLiteral2, statements2));
                }
                //align call_expression -> call_expression -> call_suffix -> value_arguments -> value_argument -> expression with Java SynchronizedStatement -> expression
                Tree call2 = dstStatementNode.getChild(0);
                if(call2.getType().name.equals(LANG2.METHOD_INVOCATION) && call2.getChildren().size() > 1) {
                    Tree callSuffix2 = call2.getChild(1);
                    Tree valueArguments2 = TreeUtilFunctions.findChildByType(callSuffix2, LANG2.METHOD_INVOCATION_ARGUMENTS);
                    if(callSuffix2.getType().name.equals(LANG2.CALL_SUFFIX) && callSuffix2.getChildren().size() == 1 &&
                            valueArguments2 != null && valueArguments2.getChildren().size() == 1 && valueArguments2.getChild(0).getChildren().size() == 1) {
                        Tree valueArgument2 = valueArguments2.getChild(0);
                        Tree expression2 = valueArgument2.getChild(0);
                        Tree keyword2 = call2.getChild(0);
                        flattenDstChildKeepingMappings(deferredFlattenings, dstStatementNode, call2);
                        flattenDstChildKeepingMappings(deferredFlattenings, dstStatementNode, callSuffix2);
                        flattenDstChildKeepingMappings(deferredFlattenings, dstStatementNode, valueArguments2);
                        flattenDstChildKeepingMappings(deferredFlattenings, dstStatementNode, valueArgument2);
                        flattenedSynchronized2.addAll(List.of(call2, callSuffix2, valueArguments2, valueArgument2));
                        //align Kotlin call_expression -> [synchronized, expression, statements] with Java SynchronizedStatement -> [expression, Block], as Java SynchronizedStatement includes the synchronized keyword
                        if(keyword2.getType().name.equals(LANG2.SIMPLE_NAME) && keyword2.getLabel().equals("synchronized") &&
                                sizeAfterFlattening(dstStatementNode, flattenedSynchronized2) == srcStatementNode.getChildren().size() + 1) {
                            removeDstChild(mappingStore, deferredFlattenings, dstStatementNode, keyword2);
                        }
                        if(srcStatementNode.getChildren().size() > 0) {
                            Tree expression1 = srcStatementNode.getChild(0);
                            if(srcStatementNode.getType().name.equals(LANG1.IF_STATEMENT)) {
                                alignInvertedCondition(mappingStore, expression1, expression2, LANG1, LANG2);
                            }
                            else {
                                mappingStore.addMapping(expression1, expression2);
                            }
                            handleLeafMapping(mappingStore, expression1, expression2, LANG1, LANG2, deferredFlattenings);
                        }
                    }
                }
            }
            if(message1 != null && message2 != null) {
                //the containers of the messages are aligned, so that the string literals and the interpolations are matched as in statements
                handleLeafMapping(mappingStore, message1.getParent(), message2.getParent(), LANG1, LANG2, deferredFlattenings);
            }
        }
    }

    //the condition of the if statement throwing an exception is the negation of the require or check condition,
    //i.e., executor != null -> executor == null, started -> !started, a && b > 0 -> !a || b == 0
    private static void alignInvertedCondition(ExtendedMultiMappingStore mappingStore, Tree expression1, Tree expression2, Constants LANG1, Constants LANG2) {
        Tree operand1 = negatedOperand(expression1, LANG1);
        Tree operand2 = negatedOperand(expression2, LANG2);
        if(operand1 == null && operand2 != null) {
            alignInvertedCondition(mappingStore, expression1, operand2, LANG1, LANG2);
            return;
        }
        if(operand1 != null && operand2 == null) {
            alignInvertedCondition(mappingStore, operand1, expression2, LANG1, LANG2);
            return;
        }
        mappingStore.addMapping(expression1, expression2);
        //binary expressions with the inverted operator, i.e., != -> ==, && -> ||
        if(expression1.getType().name.equals(LANG1.INFIX_EXPRESSION) && expression1.getChildren().size() == 3 && expression2.getChildren().size() == 3 &&
                expression1.getChild(1).isLeaf() && expression2.getChild(1).isLeaf()) {
            mappingStore.addMapping(expression1.getChild(1), expression2.getChild(1));
            Tree left2 = expression2.getChild(0);
            Tree right2 = expression2.getChild(2);
            //the operands of the logical operator may be reordered, i.e., !c.contains(a) && !c.contains(b) -> b in c || a in c
            String operator1 = expression1.getChild(1).getLabel();
            if((operator1.equals("&&") || operator1.equals("||")) &&
                    commonIdentifiers(expression1.getChild(0), right2, LANG1, LANG2) + commonIdentifiers(expression1.getChild(2), left2, LANG1, LANG2) >
                    commonIdentifiers(expression1.getChild(0), left2, LANG1, LANG2) + commonIdentifiers(expression1.getChild(2), right2, LANG1, LANG2)) {
                left2 = expression2.getChild(2);
                right2 = expression2.getChild(0);
            }
            alignInvertedCondition(mappingStore, expression1.getChild(0), left2, LANG1, LANG2);
            alignInvertedCondition(mappingStore, expression1.getChild(2), right2, LANG1, LANG2);
        }
    }

    private static int commonIdentifiers(Tree t1, Tree t2, Constants LANG1, Constants LANG2) {
        Set<String> labels = identifierLabels(t1, LANG1, LANG2);
        labels.retainAll(identifierLabels(t2, LANG1, LANG2));
        return labels.size();
    }

    //the operand of the negation, i.e., x in !x
    private static Tree negatedOperand(Tree expression, Constants LANG) {
        if(expression.getType().name.equals(LANG.PREFIX_EXPRESSION) && expression.getChildren().size() == 2 && expression.getChild(0).getLabel().equals("!")) {
            return expression.getChild(1);
        }
        return null;
    }

    //the Kotlin require or check call with a trailing lambda, i.e., check(x == null) { "message" }
    static boolean isRequireOrCheckCall(Tree call2, Constants LANG2) {
        if(call2.getChildren().isEmpty() || !call2.getChild(0).getType().name.equals(LANG2.METHOD_INVOCATION) || call2.getChild(0).getChildren().isEmpty())
            return false;
        Tree name2 = call2.getChild(0).getChild(0);
        return name2.getType().name.equals(LANG2.SIMPLE_NAME) && (name2.getLabel().equals("require") || name2.getLabel().equals("check") ||
                name2.getLabel().equals("requireNotNull") || name2.getLabel().equals("checkNotNull"));
    }

    //the message of the exception thrown in the body of the if statement, i.e., "message" in if (x != null) throw new IllegalStateException("message");
    //the else branch of the if statement becomes a separate require or check call, i.e., if (a) throw ...; else if (b) throw ...; -> require(!a) {...} require(!b) {...}
    private static Tree exceptionMessage(Tree if1, Constants LANG1) {
        if(if1.getChildren().size() < 2)
            return null;
        Tree body1 = if1.getChild(1);
        if(body1.getType().name.equals(LANG1.BLOCK)) {
            //the comments of the block are ignored, i.e., { // comment throw new X("message"); }
            List<Tree> statements1 = body1.getChildren().stream().filter(t -> !t.getType().name.equals(LANG1.LINE_COMMENT) && !t.getType().name.equals(LANG1.BLOCK_COMMENT)).collect(Collectors.toList());
            if(statements1.size() == 1)
                body1 = statements1.get(0);
        }
        return thrownMessage(body1, LANG1);
    }

    //the Kotlin string literal gets the label of the Java string literal, and its string content is removed, i.e., "a: " -> "a: $b" with the children [a: , $b]
    //applied once, as handleLeafMapping runs again on the aligned trees (see ASTDiffMappingOptimizer), so that the interpolations are not removed
    private static void copyStringLiteralLabel(Tree stringLiteral1, Tree stringLiteral2, Constants LANG2) {
        if(stringLiteral2.getLabel().equals(stringLiteral1.getLabel()))
            return;
        stringLiteral2.setLabel(stringLiteral1.getLabel());
        for(Tree child2 : stringLiteral2.getChildren()) {
            if(child2.getType().name.equals(LANG2.STRING_CONTENT)) {
                stringLiteral2.getChildren().remove(child2);
                break;
            }
        }
    }

    //the message of the thrown exception, i.e., "message" in throw new IllegalStateException("message");
    private static Tree thrownMessage(Tree throw1, Constants LANG1) {
        if(!throw1.getType().name.equals(LANG1.THROW_STATEMENT))
            return null;
        Tree creation1 = TreeUtilFunctions.findChildByType(throw1, LANG1.CLASS_INSTANCE_CREATION);
        if(creation1 == null || creation1.getChildren().size() != 2)
            return null;
        return creation1.getChild(1);
    }

    //the Java thrown exception replaced with its message in the lambda of the Kotlin require or check call, i.e., throw new IllegalStateException("message"); -> check(x) { "message" }
    //the messages are matched as in the require or check call (see exceptionMessage), while the throw statement is deleted
    public static boolean handleThrowReplacedWithMessage(ExtendedMultiMappingStore mappingStore, Tree throw1, Tree message2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(!message2.getType().name.equals(LANG2.STRING_LITERAL) || message2.getParent() == null)
            return false;
        Tree message1 = thrownMessage(throw1, LANG1);
        if(message1 == null)
            return false;
        handleLeafMapping(mappingStore, message1.getParent(), message2.getParent(), LANG1, LANG2, deferredFlattenings);
        return true;
    }

    //the single statement of the trailing lambda of the call, i.e., "message" in check(x == null) { "message" }
    private static Tree singleLambdaStatement(Tree call2, Constants LANG2) {
        Tree suffix2 = call2.getChild(1);
        if(!suffix2.getType().name.equals(LANG2.CALL_SUFFIX) || suffix2.getChildren().isEmpty() || !suffix2.getChild(0).getType().name.equals(LANG2.ANNOTATED_LAMBDA) ||
                suffix2.getChild(0).getChildren().isEmpty())
            return null;
        Tree statements2 = TreeUtilFunctions.findChildByType(suffix2.getChild(0).getChild(0), LANG2.STATEMENTS);
        if(statements2 == null || statements2.getChildren().size() != 1)
            return null;
        return statements2.getChild(0);
    }

    public static void handleLeafMapping(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        handleLeafMapping(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, Collections.emptySet(), deferredFlattenings);
    }

    //refactorings: the refactorings of the statement mapping, i.e., the extracted variables replacing Java expressions
    //deferredFlattenings: the flattenings of the Java tree are deferred until all diffs are matched, so that the Java tree has the same structure
    //for all the Kotlin trees it is matched with (i.e., a statement of a method inlined to multiple call sites)
    public static void handleLeafMapping(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2, Set<Refactoring> refactorings, DeferredFlattenings deferredFlattenings) {
        /*
        Map<Tree, Tree> cpyToSrc = new HashMap<>();
        Tree srcFakeTree = TreeUtilFunctions.deepCopyWithMap(srcStatementNode, cpyToSrc);
        Map<Tree, Tree> cpyToDst = new HashMap<>();
        Tree dstFakeTree = TreeUtilFunctions.deepCopyWithMapAndTypeTranslation(dstStatementNode, cpyToDst, LANG1, LANG2);
        ExtendedMultiMappingStore tempMapping = new ExtendedMultiMappingStore(null,null,LANG1,LANG2);
        //both trees are now in LANG1
        new LeafMatcher(LANG1, LANG1).match(srcFakeTree, dstFakeTree, tempMapping);
        */
        if(dstStatementNode.getType().name.equals(LANG2.JUMP_EXPRESSION) && dstStatementNode.getChildren().size() == 1 && dstStatementNode.getChild(0).getType().name.equals(LANG2.JUMP_KEYWORD)) {
            if(dstStatementNode.getChild(0).getLabel().equals("break") || dstStatementNode.getChild(0).getLabel().equals("continue")) {
                dstStatementNode.getChildren().clear();
            }
        }
        if(srcStatementNode.getType().name.equals(LANG1.SIMPLE_NAME) && dstStatementNode.getType().name.equals(LANG2.SIMPLE_NAME)) {
            mappingStore.addMapping(srcStatementNode, dstStatementNode);
            return;
        }
        if(srcStatementNode.getType().name.equals(LANG1.RETURN_STATEMENT) && dstStatementNode.isLeaf() &&
                dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.FUNCTION_BODY) &&
                TreeUtilFunctions.findChildByType(dstStatementNode.getParent(), LANG2.AFFECTATION_OPERATOR) != null) {
            if(srcStatementNode.getChildren().size() == 1 && srcStatementNode.getChild(0).isLeaf()) {
                //align Java ReturnStatement -> SimpleName with Kotlin function_body -> [=, simple_identifier], as Kotlin expression body has no return statement wrapper
                //the same holds for any returned leaf, i.e., return Timeout.NONE; -> = Timeout.NONE
                //the ReturnStatement takes the place of the SimpleName, as the ReturnStatement takes the place of a returned non-leaf expression (see below)
                mappingStore.addMapping(srcStatementNode, dstStatementNode);
                absorbSrcLeafChild(mappingStore, deferredFlattenings, srcStatementNode, srcStatementNode.getChild(0));
                return;
            }
            if(srcStatementNode.isLeaf()) {
                //the SimpleName is already absorbed by a previous mapping of the same statement
                mappingStore.addMapping(srcStatementNode, dstStatementNode);
                return;
            }
        }
        if(srcStatementNode.getType().name.equals(LANG1.EXPRESSION_STATEMENT) || srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION)) {
            flattenTrailingLambdaCall(mappingStore, dstStatementNode, LANG2);
        }
        List<Tree> children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.SIMPLE_NAME);
        Tree firstChild1 = children1.size() > 0 ? children1.get(0) : null;
        //the type of the first name, which may be a part of a qualified type, i.e., Response.Builder in Response.Builder builder = ...
        Tree firstType1 = firstChild1 != null ? firstChild1.getParent() : null;
        while(firstType1 != null && firstType1.getType().name.equals(LANG1.QUALIFIED_NAME))
            firstType1 = firstType1.getParent();
        boolean firstChildIsType1 = firstType1 != null && firstType1.getType().name.equals(LANG1.SIMPLE_TYPE) &&
                !firstType1.getParent().getType().name.equals(LANG1.CLASS_INSTANCE_CREATION) &&
                !firstType1.getParent().getType().name.equals(LANG1.CAST_EXPRESSION);
        List<Tree> mathSimpleNames1 = children1.stream().filter(t -> t.getLabel().equals("Math")).collect(Collectors.toList());
        List<Tree> children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.SIMPLE_NAME);
        List<Tree> mathSimpleNames2 = children2.stream().filter(t -> t.getLabel().equals("Math")).collect(Collectors.toList());
        List<Tree> thisExpressionsWithSimpleName1 = children1.stream().filter(t -> t.getParent().getType().name.equals(LANG1.THIS_EXPRESSION)).collect(Collectors.toList());
        children1.removeAll(thisExpressionsWithSimpleName1);
        if(mathSimpleNames1.size() > 0 && mathSimpleNames2.isEmpty()) {
            children1.removeAll(mathSimpleNames1);
        }
        //the Java parseLong call is replaced with the Kotlin toLong call on its argument, i.e., Long.parseLong(header.trim()) -> header.trim().toLong()
        List<Tree> parseLongInvocations1 = findParseLongInvocationsOnlyInJava(srcStatementNode, children2, LANG1);
        for(Tree parseLongInvocation1 : parseLongInvocations1) {
            children1.remove(TreeUtilFunctions.findChildByType(parseLongInvocation1, LANG1.SIMPLE_NAME));
            Tree receiver1 = TreeUtilFunctions.findChildByType(parseLongInvocation1, LANG1.METHOD_INVOCATION_RECEIVER);
            if(receiver1 != null) {
                children1.removeAll(TreeUtilFunctions.findChildrenByTypeRecursively(receiver1, LANG1.SIMPLE_NAME));
            }
        }
        //the Java equalsIgnoreCase call is replaced with the Kotlin equals call with the ignoreCase named argument, i.e., s.equalsIgnoreCase(x) -> s.equals(x, ignoreCase = true)
        //the named argument has no Java counterpart, so that equalsIgnoreCase is matched with equals by position (see nameCompliance)
        //the Kotlin equals names with the ignoreCase named argument are not counterparts of the Java equals names (see equalsMismatch below)
        List<Tree> equalsIgnoreCaseNames2 = new ArrayList<>();
        if(children1.stream().anyMatch(t -> t.getLabel().equals("equalsIgnoreCase"))) {
            children2.removeIf(t -> t.getLabel().equals("ignoreCase") && t.getParent() != null && t.getParent().getType().name.equals(LANG2.VALUE_ARGUMENT));
            for(Tree child2 : children2) {
                if(child2.getLabel().equals("equals") && hasIgnoreCaseArgument(child2, LANG2)) {
                    equalsIgnoreCaseNames2.add(child2);
                }
            }
        }
        //the Java get call is replaced with the Kotlin indexing expression, i.e., response.getHeaders().get("Transfer-Encoding") -> response.getHeaders()["Transfer-Encoding"]
        //the get name is not matched, as the Kotlin [] has no name
        Map<Tree, Tree> getInvocations = findGetInvocationsReplacedWithIndexing(srcStatementNode, dstStatementNode, LANG1, LANG2);
        for(Tree getInvocation1 : getInvocations.keySet()) {
            children1.remove(getInvocation1.getChild(1));
        }
        //the Java static call is replaced with the Kotlin extension call on its argument, i.e., Okio.buffer(stream.getSink()) -> stream.getSink().buffer()
        //the type has no Kotlin counterpart, and the names are matched explicitly, as they are in different positions (see alignStaticCallWithExtensionCall)
        Map<Tree, Tree> staticCalls = findStaticCallsReplacedWithExtensionCalls(srcStatementNode, dstStatementNode, children2, LANG1, LANG2);
        for(Map.Entry<Tree, Tree> entry : staticCalls.entrySet()) {
            children1.remove(staticCallTypeName1(entry.getKey(), LANG1));
            children1.remove(entry.getKey().getChild(1));
            children2.remove(callWithoutArgumentsName2(entry.getValue(), LANG2));
        }
        //the Java length/size comparison with zero is replaced with the Kotlin isEmpty/isNotEmpty call, i.e., request.length() == 0 -> request.isEmpty()
        //the length and isEmpty names are not matched, as with parseLong above
        Map<Tree, Tree> lengthComparisons = findLengthComparisonsReplacedWithIsEmpty(srcStatementNode, dstStatementNode, LANG1, LANG2);
        for(Map.Entry<Tree, Tree> entry : lengthComparisons.entrySet()) {
            children1.remove(lengthComparisonName1(entry.getKey(), LANG1));
            children2.remove(isEmptyCallName2(entry.getValue(), LANG2));
        }
        //the Java contains call is replaced with the Kotlin in/!in operator, i.e., !c.contains(x) -> x !in c
        //the receiver and argument names are not matched by position, as their order is swapped (see alignContainsWithInOperator)
        Map<Tree, Tree> containsChecks = findContainsReplacedWithInOperator(srcStatementNode, dstStatementNode, LANG1, LANG2);
        for(Map.Entry<Tree, Tree> entry : containsChecks.entrySet()) {
            List<Tree> names1 = TreeUtilFunctions.findChildrenByTypeRecursively(entry.getKey(), LANG1.SIMPLE_NAME);
            Set<String> labels1 = names1.stream().map(Tree::getLabel).collect(Collectors.toSet());
            children1.removeAll(names1);
            //the Kotlin names of the qualified name segments remain, i.e., ConnectionSpec.CLEARTEXT -> ConnectionSpec.CLEARTEXT
            children2.removeAll(TreeUtilFunctions.findChildrenByTypeRecursively(entry.getValue(), LANG2.SIMPLE_NAME).stream()
                    .filter(t -> labels1.contains(t.getLabel())).collect(Collectors.toList()));
        }
        //the Java type literal is replaced with the Kotlin class literal, i.e., MockWebServer.class.getName() -> MockWebServer::class.java.name
        //the type name is a Kotlin type_identifier, and the java name has no Java counterpart, so that they are excluded from matching by position
        Map<Tree, Tree> classLiterals = findTypeLiteralsReplacedWithClassLiterals(srcStatementNode, dstStatementNode, LANG1, LANG2);
        for(Map.Entry<Tree, Tree> entry : classLiterals.entrySet()) {
            children1.removeAll(TreeUtilFunctions.findChildrenByTypeRecursively(entry.getKey(), LANG1.SIMPLE_NAME));
            children2.removeAll(TreeUtilFunctions.findChildrenByTypeRecursively(entry.getValue(), LANG2.SIMPLE_NAME));
            Tree javaName2 = classLiteralJavaName2(entry.getValue(), LANG2);
            if(javaName2 != null) {
                children2.remove(javaName2);
            }
            alignTypeLiteralWithClassLiteral(mappingStore, entry.getKey(), entry.getValue(), LANG1, LANG2, deferredFlattenings);
        }
        List<Tree> interpolatedIdentifiers2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.INTERPOLATED_IDENTIFIER);
        List<Tree> interpolatedExpressions2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.INTERPOLATED_EXPRESSION);
        if(children2.size() > 0 && children2.get(children2.size()-1).getLabel().equals("code") && children1.stream().noneMatch(t -> t.getLabel().equals("code"))) {
            //remove .code on character literals to convert to int, unless Java has the same name, i.e., response.code()
            children2.remove(children2.size()-1);
        }
        Iterator<Tree> iter2 = children2.iterator();
        boolean letFound = false;
        while(iter2.hasNext()) {
            Tree t2 = iter2.next();
            String name = t2.getLabel();
            //remove let
            if(name.equals("let")) {
                iter2.remove();
                letFound = true;
            }
        }
        Tree assignment1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.ASSIGNMENT);
        if(assignment1 != null && kotlinAssignment(dstStatementNode, LANG2) == null) {
            children1.remove(0);
        }
        //the Java receiver is the implicit receiver of the Kotlin lambda, i.e., peerSettings.set(...); -> val peerSettings = Settings().apply { set(...) }
        Tree implicitReceiver1 = findImplicitReceiver(srcStatementNode, dstStatementNode, LANG1, LANG2);
        if(implicitReceiver1 != null) {
            children1.remove(implicitReceiver1);
        }
        //the Java variable is the implicit receiver of the Kotlin lambda in a field assignment, i.e., call.transmitter = new Transmitter(client, call); -> RealCall(...).apply { transmitter = Transmitter(client, this) }
        String implicitReceiverName1 = alignImplicitReceiverFieldAssignment(mappingStore, srcStatementNode, dstStatementNode, children1, children2, LANG1, LANG2, deferredFlattenings);
        if(implicitReceiverName1 != null) {
            List<Tree> receiverNames1 = children1.stream().filter(t -> t.getLabel().equals(implicitReceiverName1)).collect(Collectors.toList());
            List<Tree> thisExpressions2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.THIS_EXPRESSION).stream()
                    .filter(t -> t.getChildren().isEmpty() ? t.getLabel().equals("this") : t.getChildren().size() == 1 && t.getChild(0).getLabel().equals("this"))
                    .collect(Collectors.toList());
            if(receiverNames1.size() == thisExpressions2.size()) {
                //the Java variable becomes this inside the Kotlin lambda
                for(int i=0; i<receiverNames1.size(); i++) {
                    Tree this2 = thisExpressions2.get(i);
                    if(this2.getChildren().size() == 1) {
                        this2.setLabel(this2.getChild(0).getLabel());
                        this2.getChildren().clear();
                    }
                    mappingStore.addMapping(receiverNames1.get(i), this2);
                }
                children1.removeAll(receiverNames1);
            }
        }
        List<Tree> anonymous1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.ANONYMOUS_CLASS_DECLARATION);
        List<Tree> lambdas1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.LAMBDA_EXPRESSION);
        //remove the simpleName children of anonymous/lambdas from the parent children, before matching them with interpolated identifiers
        removeFromParent(children1, anonymous1, LANG1.SIMPLE_NAME);
        removeFromParent(children1, lambdas1, LANG1.SIMPLE_NAME);
        //the Java builder chains replaced with Kotlin constructor calls with named arguments, i.e., new X.Builder().a(1).build() -> X(a = 1)
        List<Tree> builderNodes1 = new ArrayList<>();
        List<Tree> builderNodes2 = new ArrayList<>();
        alignBuilderWithNamedArguments(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, builderNodes1, builderNodes2);
        children1.removeAll(builderNodes1);
        children2.removeAll(builderNodes2);
        //remove from children1 simple names corresponding to interpolated identifiers
        if(interpolatedIdentifiers2.size() > 0 || interpolatedExpressions2.size() > 0) {
            //the names of the receivers of the Java calls matched with interpolated property accesses
            List<Tree> interpolatedReceiverNames1 = new ArrayList<>();
            Iterator<Tree> iter1 = children1.iterator();
            while(iter1.hasNext()) {
                Tree t1 = iter1.next();
                String name = t1.getLabel();
                boolean identifierFound = false;
                for(Tree t2 : interpolatedIdentifiers2) {
                    if(name.equals(nameLabel(t2))) {
                        addNameMapping(mappingStore, t1, t2, deferredFlattenings);
                        iter1.remove();
                        identifierFound = true;
                        break;
                    }
                }
                if(identifierFound)
                    continue;
                for(Tree t2 : interpolatedExpressions2) {
                    List<Tree> simpleNames2 = TreeUtilFunctions.findChildrenByTypeRecursively(t2, LANG2.SIMPLE_NAME);
                    boolean found = false;
                    for(Tree simpleName2 : simpleNames2) {
                        if(name.equals(simpleName2.getLabel())) {
                            mappingStore.addMapping(t1, simpleName2);
                            iter1.remove();
                            found = true;
                            break;
                        }
                        else if(name.equalsIgnoreCase("get" + simpleName2.getLabel())) {
                            //the Java getter is replaced with the Kotlin property access, i.e., e.getMessage() -> ${e.message}
                            mappingStore.addMapping(t1, simpleName2);
                            interpolatedReceiverNames1.addAll(alignInterpolatedReceiver(mappingStore, t1, simpleName2, LANG1, LANG2, deferredFlattenings));
                            iter1.remove();
                            found = true;
                            break;
                        }
                    }
                    if(found)
                        break;
                }
            }
            children1.removeAll(interpolatedReceiverNames1);
            //the single concatenated variable is renamed in the single interpolated identifier, i.e., "a: " + protocols -> "a: $protocolsCopy"
            List<Tree> concatenatedNames1 = children1.stream().filter(t1 -> t1.getType().name.equals(LANG1.SIMPLE_NAME) && t1.getParent() != null &&
                    t1.getParent().getType().name.equals(LANG1.INFIX_EXPRESSION) && TreeUtilFunctions.findChildByType(t1.getParent(), LANG1.STRING_LITERAL) != null).collect(Collectors.toList());
            List<Tree> unmatchedIdentifiers2 = interpolatedIdentifiers2.stream().filter(t2 -> !mappingStore.isDstMapped(t2) && (t2.getChildren().isEmpty() || !mappingStore.isDstMapped(t2.getChild(0)))).collect(Collectors.toList());
            if(concatenatedNames1.size() == 1 && unmatchedIdentifiers2.size() == 1) {
                addNameMapping(mappingStore, concatenatedNames1.get(0), unmatchedIdentifiers2.get(0), deferredFlattenings);
                children1.remove(concatenatedNames1.get(0));
            }
        }
        removeFromParent(children2, interpolatedExpressions2, LANG2.SIMPLE_NAME);
        if((interpolatedIdentifiers2.size() > 0 || interpolatedExpressions2.size() > 0) && children2.stream().noneMatch(t2 -> t2.getLabel().equals("toString"))) {
            //the string template calls toString() implicitly, i.e., "a" + b.toString() -> "a$b"
            children1.removeIf(t1 -> t1.getLabel().equals("toString") && t1.getParent() != null && t1.getParent().getType().name.equals(LANG1.METHOD_INVOCATION) &&
                    TreeUtilFunctions.findChildByType(t1.getParent(), LANG1.METHOD_INVOCATION_ARGUMENTS) == null);
        }
        //the Java expressions replaced with a Kotlin extracted variable are matched with the variable initializer, i.e., a.split(" ")[1] -> parts[1], when val parts = a.split(" ")
        removeExpressionsReplacedWithExtractedVariables(srcStatementNode, children1, children2, refactorings, LANG1);
        List<Tree> castExpressions1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.CAST_EXPRESSION);
        List<Tree> anonymous2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.OBJECT_LITERAL);
        List<Tree> lambdas2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.ANNOTATED_LAMBDA);
        //remove the simpleName children of anonymous/lambdas from the parent children
        removeFromParent(children2, anonymous2, LANG2.SIMPLE_NAME);
        boolean letWithLambda = letFound && lambdas2.size() > lambdas1.size();
        if(!letWithLambda) {
            removeFromParent(children2, lambdas2, LANG2.SIMPLE_NAME);
        }
        //the last argument of the Java call is replaced with the trailing lambda of the Kotlin call, i.e., pushExecutor.execute(namedRunnable) -> pushExecutor.execute(...) {...}
        if(children1.size() == children2.size() + 1 && hasTrailingLambda(dstStatementNode, LANG2)) {
            Tree call1 = srcStatementNode.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && srcStatementNode.getChildren().size() == 1 ? srcStatementNode.getChild(0) : srcStatementNode;
            Tree arguments1 = call1.getType().name.equals(LANG1.METHOD_INVOCATION) ? TreeUtilFunctions.findChildByType(call1, LANG1.METHOD_INVOCATION_ARGUMENTS) : null;
            if(arguments1 != null && arguments1.getChildren().size() > 0) {
                Tree lastArgument1 = arguments1.getChild(arguments1.getChildren().size() - 1);
                if(lastArgument1.getType().name.equals(LANG1.SIMPLE_NAME) && children1.get(children1.size() - 1) == lastArgument1) {
                    children1.remove(children1.size() - 1);
                }
            }
        }
        if(castExpressions1.size() > 0 && children1.size() != children2.size()) {
            //remove from children1
            List<Tree> toBeRemoved1 = new ArrayList<>();
            if(castExpressions1.get(0).getChildren().size() > 0) {
                Tree simpleType = castExpressions1.get(0).getChild(0);
                for(Tree child1 : children1) {
                    if(simpleType.getChildren().contains(child1)) {
                        toBeRemoved1.add(child1);
                    }
                }
            }
            children1.removeAll(toBeRemoved1);
        }
        List<Tree> inv1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.METHOD_INVOCATION, LANG1.CLASS_INSTANCE_CREATION);
        if(srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION) || srcStatementNode.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION)) {
            inv1.add(0, srcStatementNode);
        }
        List<Tree> inv2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.METHOD_INVOCATION);
        if(dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION) && !isFlattenedExpressionBody(srcStatementNode, dstStatementNode, LANG1, LANG2) &&
                !isAssertCall(srcStatementNode, dstStatementNode, LANG1, LANG2)) {
            inv2.add(0, dstStatementNode);
        }
        inv1.removeAll(builderNodes1);
        inv2.removeAll(builderNodes2);
        inv1.removeAll(parseLongInvocations1);
        inv1.removeAll(containsChecks.keySet());
        inv1.removeAll(getInvocations.keySet());
        inv1.removeAll(staticCalls.keySet());
        inv2.removeAll(staticCalls.values());
        for(Map.Entry<Tree, Tree> entry : lengthComparisons.entrySet()) {
            inv1.remove(entry.getKey().getChild(0));
            inv2.remove(entry.getValue());
        }
        //the Java variable initializer is the receiver of the Kotlin apply call, i.e., RealCall call = new RealCall(x); -> return RealCall(x).apply {...}
        Tree applyCall2 = findApplyCallWithInitializerReceiver(srcStatementNode, dstStatementNode, LANG1, LANG2);
        if(applyCall2 != null) {
            inv2.remove(applyCall2);
        }
        removeFromParent(inv1, anonymous1, LANG1.METHOD_INVOCATION);
        removeFromParent(inv1, anonymous1, LANG1.CLASS_INSTANCE_CREATION);
        removeFromParent(inv2, anonymous2, LANG2.METHOD_INVOCATION);
        removeFromParent(inv1, lambdas1, LANG1.METHOD_INVOCATION);
        removeFromParent(inv1, lambdas1, LANG1.CLASS_INSTANCE_CREATION);
        if(!letWithLambda) {
            removeFromParent(inv2, lambdas2, LANG2.METHOD_INVOCATION);
        }
        //the Java instance creation replaced with a Kotlin lambda argument has no Kotlin call counterpart, and neither have the calls inside the lambda,
        //i.e., writerExecutor.scheduleAtFixedRate(new PingRunnable(false, 0, 0), ...) -> writerExecutor.scheduleAtFixedRate({ threadName(...) {...} }, ...)
        List<Tree> argumentLambdas2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.LAMBDA_LITERAL).stream()
                .filter(t2 -> t2.getParent() != null && t2.getParent().getType().name.equals(LANG2.VALUE_ARGUMENT)).collect(Collectors.toList());
        if(argumentLambdas2.size() > 0) {
            removeFromParent(inv2, argumentLambdas2, LANG2.METHOD_INVOCATION);
            Set<String> names2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.SIMPLE_NAME, LANG2.TYPE_IDENTIFIER).stream().map(Tree::getLabel).collect(Collectors.toSet());
            inv1.removeIf(t1 -> t1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION) && t1.getParent() != null && t1.getParent().getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) &&
                    TreeUtilFunctions.findChildByType(t1, LANG1.ANONYMOUS_CLASS_DECLARATION) == null && t1.getChildren().size() > 0 &&
                    t1.getChild(0).getType().name.equals(LANG1.SIMPLE_TYPE) && t1.getChild(0).getChildren().size() == 1 && !names2.contains(t1.getChild(0).getChild(0).getLabel()));
        }
        //check if class instance creation has an anonymous class and remove it
        if(anonymous1.size() > anonymous2.size()) {
            List<Tree> invocationToBeRemoved = new ArrayList<Tree>();
            for(Tree inv : inv1) {
                if(inv.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION)) {
                    Tree anonymous = TreeUtilFunctions.findChildByType(inv, LANG1.ANONYMOUS_CLASS_DECLARATION);
                    if(anonymous != null && anonymous1.contains(anonymous)) {
                        Tree simpleType = inv.getChild(0);
                        if(simpleType.getChildren().size() > 0 && children1.contains(simpleType.getChild(0))) {
                            children1.remove(simpleType.getChild(0));
                        }
                        invocationToBeRemoved.add(inv);
                    }
                }
            }
            inv1.removeAll(invocationToBeRemoved);
        }
        //check if toArray() is replaced with toTypedArray() and remove nested simpleNames and invocations from the toArray() argument
        boolean containsToArray1 = children1.stream().anyMatch(t -> t.getLabel().equals("toArray"));
        boolean containsToArray2 = children2.stream().anyMatch(t -> t.getLabel().equals("toArray"));
        boolean containsToTypedArray2 = children2.stream().anyMatch(t -> t.getLabel().equals("toTypedArray"));
        if(containsToArray1 && !containsToArray2 && containsToTypedArray2) {
            Tree arguments = null;
            for(Tree inv : inv1) {
                Tree name = TreeUtilFunctions.findChildByType(inv, LANG1.SIMPLE_NAME);
                if(name != null && name.getLabel().equals("toArray")) {
                    arguments = TreeUtilFunctions.findChildByType(inv, LANG1.METHOD_INVOCATION_ARGUMENTS);
                    break;
                }
            }
            if(arguments != null) {
                List<Tree> list = List.of(arguments);
                removeFromParent(inv1, list, LANG1.METHOD_INVOCATION);
                removeFromParent(inv1, list, LANG1.CLASS_INSTANCE_CREATION);
                removeFromParent(children1, list, LANG1.SIMPLE_NAME);
            }
        }
        if(applyCall2 != null) {
            //the Java variable type and name are replaced with the Kotlin apply call
            Tree fragment1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.VARIABLE_DECLARATION_FRAGMENT);
            if(fragment1 != null && fragment1.getChildren().size() > 0) {
                children1.remove(fragment1.getChild(0));
            }
            if(srcStatementNode.getChildren().size() > 0 && srcStatementNode.getChild(0) != fragment1) {
                children1.removeAll(TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode.getChild(0), LANG1.SIMPLE_NAME));
            }
            Tree applyName2 = findApplyName(applyCall2, LANG2);
            if(applyName2 != null) {
                children2.remove(applyName2);
            }
            firstChildIsType1 = false;
        }
        if(children1.size() > children2.size()) {
            //remove from children1 the simple names of the Java receivers dropped in Kotlin, i.e., RealCall.newRealCall(client) -> newRealCall(client)
            for(Tree receiver1 : droppedReceivers(inv1, inv2, LANG1, LANG2)) {
                children1.removeAll(TreeUtilFunctions.findChildrenByTypeRecursively(receiver1, LANG1.SIMPLE_NAME));
            }
        }
        boolean equalsMismatch = children1.stream().anyMatch(node -> node.getLabel().equals("equals")) &&
                !children2.stream().anyMatch(node -> node.getLabel().equals("equals") && !equalsIgnoreCaseNames2.contains(node));
        if(children1.size() != children2.size() || equalsMismatch) {
            List<Tree> toBeRemoved1 = new ArrayList<>();
            for(Tree child1 : children1) {
                if(child1.getLabel().equals("get") || child1.getLabel().equals("put") || child1.getLabel().equals("equals")) {
                    toBeRemoved1.add(child1);
                }
            }
            List<Tree> toBeRemoved2 = new ArrayList<>();
            for(Tree child2 : children2) {
                String label2 = nameLabel(child2);
                if((label2.equals("get") || label2.equals("put") || label2.equals("equals")) && !equalsIgnoreCaseNames2.contains(child2)) {
                    toBeRemoved2.add(child2);
                }
            }
            if(toBeRemoved1.size() > 0 && toBeRemoved2.size() == 0) {
                children1.removeAll(toBeRemoved1);
            }
        }
        if(children1.size() == children2.size() && (!firstChildIsType1 || children1.size() == 1)) {
            Map<Tree, Tree> labelMatches = matchIdenticalLabels(children1, children2);
            if(labelMatches.size() > identicalLabelsByPosition(children1, children2)) {
                //the equal number of names is accidental, as a Java qualifier and a Kotlin call are not counterparts,
                //i.e., windowSize - Settings.DEFAULT_INITIAL_WINDOW_SIZE -> (windowSize - DEFAULT_INITIAL_WINDOW_SIZE).toLong()
                for(Map.Entry<Tree, Tree> entry : labelMatches.entrySet()) {
                    mappingStore.addMapping(entry.getKey(), entry.getValue());
                }
            }
            else {
                for(int i=0; i<children1.size(); i++) {
                    addNameMapping(mappingStore, children1.get(i), children2.get(i), deferredFlattenings);
                }
            }
        }
        if(children1.size() == children2.size() && firstChildIsType1) {
            //this happens when Java side has a type, but Kotlin side has var/val
            Tree t2 = children2.get(0);
            int start1 = -1;
            for(int i=0; i<children1.size(); i++) {
                if(children1.get(i).getLabel().equals(t2.getLabel())) {
                    start1 = i;
                    break;
                }
            }
            if(start1 >= 1) {
                for(int i=start1; i<children1.size() && i-1<children2.size(); i++) {
                    if(children1.get(i).getLabel().equals(children2.get(i-1).getLabel())) {
                        mappingStore.addMapping(children1.get(i), children2.get(i-1));
                    }
                }
                //handle last child
                Tree lastChild1 = children1.get(children1.size()-1);
                Tree lastChild2 = children2.get(children2.size()-1);
                if(lastChild1.getLabel().equals(lastChild2.getLabel())) {
                    mappingStore.addMapping(lastChild1, lastChild2);
                }
            }
        }
        else if(children1.size() > children2.size() && children2.size() > 0 && firstChildIsType1) {
            //this happens when Java side has a type, but Kotlin side has var/val
            Tree t2 = children2.get(0);
            int start1 = -1;
            for(int i=0; i<children1.size(); i++) {
                if(children1.get(i).getLabel().equals(t2.getLabel())) {
                    start1 = i;
                    break;
                }
            }
            //confirm simple name correspondence
            if(start1 == -1) {
                int matchingNames = 0;
                for(int i=1; i<children1.size() && i-1<children2.size(); i++) {
                    if(children1.get(i).getLabel().equals(children2.get(i-1).getLabel())) {
                        matchingNames++;
                    }
                }
                if(matchingNames > 0) {
                    start1 = 1;
                }
            }
            Tree fragment1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.VARIABLE_DECLARATION_FRAGMENT);
            if(start1 == -1 && fragment1 != null) {
                //the Java type has multiple simple names and the variable is renamed, so the type names are the simple names outside the fragment,
                //i.e., Iterator<Socket> s = openClientSockets.iterator() -> val openClientSocket = openClientSockets.iterator()
                List<Tree> fragmentNames1 = TreeUtilFunctions.findChildrenByTypeRecursively(fragment1, LANG1.SIMPLE_NAME);
                int typeNames1 = (int)children1.stream().filter(child1 -> !fragmentNames1.contains(child1)).count();
                if(typeNames1 > 0 && children1.size() - typeNames1 == children2.size()) {
                    start1 = typeNames1;
                }
            }
            if(children2.size() == children1.size() - start1) {
                for(int i=0; i<children2.size(); i++) {
                    addNameMapping(mappingStore, children1.get(i+start1), children2.get(i), deferredFlattenings);
                }
            }
            else if(start1 >= 0) {
                //the Kotlin names without some Java qualifiers are matched with the identical labels on a first match basis,
                //i.e., HttpURLConnection.HTTP_PROXY_AUTH -> HTTP_PROXY_AUTH, when the field is imported
                List<Tree> rest1 = children1.subList(start1, children1.size());
                Set<Tree> matched1 = Collections.newSetFromMap(new IdentityHashMap<>());
                for(Tree child2 : children2) {
                    for(Tree child1 : rest1) {
                        if(!matched1.contains(child1) && child2.getLabel().equals(child1.getLabel())) {
                            mappingStore.addMapping(child1, child2);
                            matched1.add(child1);
                            break;
                        }
                    }
                }
            }
        }
        else if(children2.size() > children1.size() || (children1.size() > children2.size() && !firstChildIsType1)) {
            //match only the children with identical labels on a first match basis, each child of children1 is matched at most once,
            //i.e., the second lowercaseHeader in lowercaseHeader.startsWith("expect:") && lowercaseHeader.substring(7)...
            //or the Java type name of instanceof, which is a Kotlin type identifier, i.e., args[0] instanceof List -> callArgs[0] is List<*>
            Set<Tree> matched1 = Collections.newSetFromMap(new IdentityHashMap<>());
            for(int i=0; i<children2.size(); i++) {
                for(int j=0; j<children1.size(); j++) {
                    if(!matched1.contains(children1.get(j)) && children2.get(i).getLabel().equals(children1.get(j).getLabel())) {
                        mappingStore.addMapping(children1.get(j), children2.get(i));
                        matched1.add(children1.get(j));
                        break;
                    }
                }
            }
        }
        //the qualified names of the mapped names are mapped before the expressions using them, i.e., name.equals(Header.TARGET_METHOD_UTF8) -> name == Header.TARGET_METHOD_UTF8
        Map<Tree, Tree> qualifiedNameToNavigationExpression = alignQualifiedNames(mappingStore, srcStatementNode, LANG1, LANG2, deferredFlattenings);
        if(equalsMismatch) {
            //the Java equals calls replaced with Kotlin == have no Kotlin call counterpart, so they are removed before matching the invocations by position,
            //i.e., name.equals("expect") && value.equalsIgnoreCase("100-continue") -> name == "expect" && value.equals("100-continue", ignoreCase = true)
            //the receiver and arguments of the equals call may be already flattened by a previous mapping of the same statement (see alignEqualsWithEqualityExpressions)
            inv1.removeIf(t1 -> t1.getChildren().stream().anyMatch(child1 -> child1.getType().name.equals(LANG1.SIMPLE_NAME) && child1.getLabel().equals("equals")));
        }
        List<Tree> invocationsToBeRemoved = new ArrayList<>();
        //the Kotlin calls of the Java qualified names used as values are not counterparts of Java calls, i.e., address.sslSocketFactory -> address.sslSocketFactory(),
        //unlike the qualified types of the Java instance creations, i.e., new Response.Builder() -> Response.Builder()
        Set<Tree> valueNavigations2 = qualifiedNameToNavigationExpression.entrySet().stream()
                .filter(entry -> entry.getKey().getParent() == null || !entry.getKey().getParent().getType().name.equals(LANG1.SIMPLE_TYPE))
                .map(Map.Entry::getValue).collect(Collectors.toCollection(() -> Collections.newSetFromMap(new IdentityHashMap<>())));
        inv2.removeIf(call2 -> !call2.getChildren().isEmpty() && valueNavigations2.contains(call2.getChild(0)));
        if(nameCompliance(inv1, inv2, LANG1, LANG2)) {
            if(inv1.size() <= inv2.size()) {
                for(int i=0; i<inv1.size(); i++) {
                    Tree child1 = inv1.get(i);
                    Tree child2 = inv2.get(i);
                    processPair(mappingStore, child1, child2, LANG1, LANG2, invocationsToBeRemoved, deferredFlattenings);
                }
            }
            else if(inv2.size() < inv1.size()) {
                for(int i=0; i<inv2.size(); i++) {
                    Tree child1 = inv1.get(i);
                    Tree child2 = inv2.get(i);
                    processPair(mappingStore, child1, child2, LANG1, LANG2, invocationsToBeRemoved, deferredFlattenings);
                }
            }
        }
        inv1.removeAll(invocationsToBeRemoved);
        for(Map.Entry<Tree, Tree> entry : lengthComparisons.entrySet()) {
            alignLengthComparisonWithIsEmpty(mappingStore, entry.getKey(), entry.getValue(), LANG1, LANG2, deferredFlattenings);
        }
        for(Map.Entry<Tree, Tree> entry : containsChecks.entrySet()) {
            alignContainsWithInOperator(mappingStore, entry.getKey(), entry.getValue(), LANG1, LANG2, deferredFlattenings);
        }
        for(Map.Entry<Tree, Tree> entry : staticCalls.entrySet()) {
            alignStaticCallWithExtensionCall(mappingStore, entry.getKey(), entry.getValue(), LANG1, LANG2, deferredFlattenings);
        }
        for(Map.Entry<Tree, Tree> entry : getInvocations.entrySet()) {
            Tree propertyAccessReceiver1 = alignGetInvocationWithIndexing(mappingStore, entry.getKey(), entry.getValue(), LANG1, LANG2, deferredFlattenings);
            if(propertyAccessReceiver1 != null) {
                inv1.remove(propertyAccessReceiver1);
            }
        }
        List<Tree> casts1 = new ArrayList<>(castExpressions1);
        if(srcStatementNode.getType().name.equals(LANG1.CAST_EXPRESSION)) {
            casts1.add(0, srcStatementNode);
        }
        List<Tree> asExpressions2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.AS_EXPRESSION);
        if(dstStatementNode.getType().name.equals(LANG2.AS_EXPRESSION)) {
            asExpressions2.add(0, dstStatementNode);
        }
        if(casts1.size() > 0 && casts1.size() == asExpressions2.size()) {
            //align Kotlin [parenthesized_expression ->] as_expression -> [expression, as, type] with Java [ParenthesizedExpression ->] CastExpression -> [type, expression]
            for(int i=0; i<casts1.size(); i++) {
                Tree cast1 = casts1.get(i);
                Tree as2 = asExpressions2.get(i);
                mappingStore.addMapping(cast1, as2);
                if(cast1.getChildren().size() > 0) {
                    handleTypeMapping(mappingStore, cast1.getChild(0), as2, LANG1, LANG2, deferredFlattenings);
                }
                Tree parent1 = cast1.getParent();
                Tree parent2 = as2.getParent();
                if(parent1 != null && parent2 != null && parent1.getType().name.equals(LANG1.PARENTHESIZED_EXPRESSION) && parent2.getType().name.equals(LANG2.PARENTHESIZED_EXPRESSION)) {
                    mappingStore.addMapping(parent1, parent2);
                }
            }
        }
        else if(castExpressions1.size() > 0) {
            Tree simpleType = castExpressions1.get(0).getChild(0);
            Tree as2 = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.AS_EXPRESSION);
            if(as2 != null) {
                Tree userType2 = TreeUtilFunctions.findChildByType(as2, LANG2.USER_TYPE);
                if(userType2 != null) {
                    handleTypeMapping(mappingStore, simpleType, userType2, LANG1, LANG2, deferredFlattenings);
                }
            }
        }
        if(lambdas1.size() == lambdas2.size()) {
            for(int i=0; i<lambdas1.size(); i++) {
                Tree lambda1 = lambdas1.get(i);
                Tree lambda2 = lambdas2.get(i);
                List<Tree> block1 = TreeUtilFunctions.findChildrenByTypeRecursively(lambda1, LANG1.BLOCK);
                List<Tree> block2 = TreeUtilFunctions.findChildrenByTypeRecursively(lambda2, LANG2.STATEMENTS);
                if(block1.size() > 0 && block2.size() > 0) {
                    mappingStore.addMapping(block1.get(0), block2.get(0));
                    mappingStore.addMapping(block1.get(0).getParent(), block2.get(0).getParent());
                }
                Tree fragment1 = TreeUtilFunctions.findChildByType(lambda1, LANG1.VARIABLE_DECLARATION_FRAGMENT);
                List<Tree> lambdaParameters2 = TreeUtilFunctions.findChildrenByTypeRecursively(lambda2, LANG2.LAMBDA_PARAMETERS);
                if(fragment1 != null && lambdaParameters2.size() > 0) {
                    Tree lambdaParameters = lambdaParameters2.get(0);
                    List<Tree> variableDeclarations = TreeUtilFunctions.findChildrenByTypeRecursively(lambdaParameters, LANG2.VARIABLE_DECLARATION);
                    if(variableDeclarations.size() > 0) {
                        Tree simpleName1 = TreeUtilFunctions.findChildByType(fragment1, LANG1.SIMPLE_NAME);
                        Tree simpleName2 = TreeUtilFunctions.findChildByType(variableDeclarations.get(0), LANG2.SIMPLE_NAME);
                        if(simpleName1 != null && simpleName2 != null) {
                            mappingStore.addMapping(simpleName1, simpleName2);
                        }
                    }
                }
            }
        }
        children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.THIS_EXPRESSION);
        children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.THIS_EXPRESSION);
        //the statement itself is a this expression
        if(srcStatementNode.getType().name.equals(LANG1.THIS_EXPRESSION)) {
            children1.add(0, srcStatementNode);
        }
        if(dstStatementNode.getType().name.equals(LANG2.THIS_EXPRESSION)) {
            children2.add(0, dstStatementNode);
        }
        if(children1.size() == children2.size()) {
            for(int i=0; i<children1.size(); i++) {
                if(children2.get(i).getChildren().size() > 0) {
                    children2.get(i).setLabel(children1.get(i).getLabel());
                    children2.get(i).getChildren().remove(0);
                    mappingStore.addMapping(children1.get(i), children2.get(i));
                    //align Java ThisExpression -> SimpleName with Kotlin this_expression -> [this@, type_identifier]
                    if(children1.get(i).getChildren().size() == 1 && children2.get(i).getChildren().size() == 1) {
                        Tree qualifier1 = children1.get(i).getChild(0);
                        Tree qualifier2 = children2.get(i).getChild(0);
                        if(qualifier1.getType().name.equals(LANG1.SIMPLE_NAME) && qualifier2.getType().name.equals(LANG2.TYPE_IDENTIFIER) &&
                                qualifier1.getLabel().equals(qualifier2.getLabel())) {
                            mappingStore.addMapping(qualifier1, qualifier2);
                        }
                    }
                }
                //align Java X.this.wait() with Kotlin (this@X as Object).wait(), by flattening the Kotlin parenthesized cast into the receiver
                Tree this1 = children1.get(i);
                Tree this2 = children2.get(i);
                if(this1.getParent() != null && this1.getParent().getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER)) {
                    Tree as2 = this2.getParent();
                    if(as2 != null && as2.getType().name.equals(LANG2.AS_EXPRESSION) && as2.getChild(0) == this2) {
                        Tree parenthesized2 = as2.getParent();
                        if(parenthesized2 != null && parenthesized2.getType().name.equals(LANG2.PARENTHESIZED_EXPRESSION) && parenthesized2.getChildren().size() == 1 &&
                                parenthesized2.getParent() != null && parenthesized2.getParent().getType().name.equals(LANG2.NAVIGATION_EXPRESSION)) {
                            Tree navigation2 = parenthesized2.getParent();
                            flattenDstChildKeepingMappings(deferredFlattenings, navigation2, parenthesized2);
                            flattenDstChildKeepingMappings(deferredFlattenings, navigation2, as2);
                        }
                    }
                }
                else {
                    mappingStore.addMapping(children1.get(i), children2.get(i));
                }
            }
        }
        children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.CHARACTER_LITERAL);
        children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.CHARACTER_LITERAL);
        if(children1.size() == children2.size()) {
            for(int i=0; i<children1.size(); i++) {
                if(children2.get(i).getChildren().size() > 0) {
                    children2.get(i).setLabel(children1.get(i).getLabel());
                    children2.get(i).getChildren().clear();
                    mappingStore.addMapping(children1.get(i), children2.get(i));
                }
            }
        }
        children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.STRING_LITERAL);
        children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.STRING_LITERAL);
        //the statement itself is a string literal with the same content, i.e., a field initializer
        if(srcStatementNode.getType().name.equals(LANG1.STRING_LITERAL) && dstStatementNode.getType().name.equals(LANG2.STRING_LITERAL) &&
                dstStatementNode.getChildren().size() == 1 && dstStatementNode.getChild(0).getType().name.equals(LANG2.STRING_CONTENT) &&
                srcStatementNode.getLabel().equals("\"" + dstStatementNode.getChild(0).getLabel() + "\"")) {
            children1.add(0, srcStatementNode);
            children2.add(0, dstStatementNode);
        }
        if(children1.size() == children2.size()) {
            for(int i=0; i<children1.size(); i++) {
                if(children2.get(i).getChildren().size() > 0) {
                    copyStringLiteralLabel(children1.get(i), children2.get(i), LANG2);
                    mappingStore.addMapping(children1.get(i), children2.get(i));
                }
                else {
                    mappingStore.addMapping(children1.get(i), children2.get(i));
                }
            }
        }
        else if(children1.size() > children2.size() && (interpolatedExpressions2.size() > 0 || interpolatedIdentifiers2.size() > 0)) {
            List<Tree> stringLiteralsInInterpolatedExpression = new ArrayList<>();
            for(Tree interpolated : interpolatedExpressions2) {
                stringLiteralsInInterpolatedExpression.addAll(TreeUtilFunctions.findChildrenByTypeRecursively(interpolated, LANG2.STRING_LITERAL));
            }
            List<Tree> children1ToBeRemoved = new ArrayList<>();
            List<Tree> children2ToBeRemoved = new ArrayList<>();
            for(int j=0; j<stringLiteralsInInterpolatedExpression.size(); j++) {
                Tree child2 = stringLiteralsInInterpolatedExpression.get(j);
                for(int i=0; i<children1.size(); i++) {
                    Tree child1 = children1.get(i);
                    if(child2.getChildren().size() > 0 && child1.getLabel().equals("\"" + child2.getChild(0).getLabel() + "\"")) {
                        copyStringLiteralLabel(child1, child2, LANG2);
                        mappingStore.addMapping(child1, child2);
                        children1ToBeRemoved.add(child1);
                        children2ToBeRemoved.add(child2);
                        break;
                    }
                }
            }
            children1.removeAll(children1ToBeRemoved);
            children2.removeAll(children2ToBeRemoved);
            for(int j=0; j<children2.size(); j++) {
                Tree child2 = children2.get(j);
                List<Tree> stringContents = TreeUtilFunctions.findChildrenByTypeRecursively(child2,LANG2.STRING_CONTENT);
                for(int i=0; i<children1.size(); i++) {
                    Tree child1 = children1.get(i);
                    for(Tree stringContent : stringContents) {
                        if(child1.getLabel().equals("\"" + stringContent.getLabel() + "\"")) {
                            stringContent.setLabel(child1.getLabel());
                            mappingStore.addMapping(child1, stringContent);
                            break;
                        }
                    }
                }
            }
            //the whitespace moved to the adjacent string template, i.e., "a" + b + " c" -> "a$b " + "c"
            for(Tree child2 : children2) {
                for(Tree stringContent : TreeUtilFunctions.findChildrenByTypeRecursively(child2, LANG2.STRING_CONTENT)) {
                    if(stringContent.getLabel().isBlank() || mappingStore.isDstMapped(stringContent)) {
                        continue;
                    }
                    for(Tree child1 : children1) {
                        if(!mappingStore.isSrcMapped(child1) && child1.getLabel().length() > 1 &&
                                child1.getLabel().substring(1, child1.getLabel().length() - 1).trim().equals(stringContent.getLabel().trim())) {
                            stringContent.setLabel(child1.getLabel());
                            mappingStore.addMapping(child1, stringContent);
                            break;
                        }
                    }
                }
            }
        }
        children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.NUMBER_LITERAL);
        for(Tree lengthComparison1 : lengthComparisons.keySet()) {
            children1.remove(lengthComparison1.getChild(lengthComparison1.getChildren().size() - 1));
        }
        children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.INTEGER_LITERAL, LANG2.FLOAT_LITERAL, LANG2.HEX_LITERAL);
        //the statement itself is a number literal, i.e., a field initializer 0 -> 0L
        if(srcStatementNode.getType().name.equals(LANG1.NUMBER_LITERAL)) {
            children1.add(0, srcStatementNode);
        }
        if(dstStatementNode.getType().name.equals(LANG2.INTEGER_LITERAL) || dstStatementNode.getType().name.equals(LANG2.FLOAT_LITERAL) || dstStatementNode.getType().name.equals(LANG2.HEX_LITERAL)) {
            children2.add(0, dstStatementNode);
        }
        if(children1.size() == children2.size()) {
            for(int i=0; i<children1.size(); i++) {
                //handle -literal
                Tree parent1 = children1.get(i).getParent();
                Tree parent2 = children2.get(i).getParent();
                if(!parent2.getType().name.equals(LANG2.LONG_LITERAL)) {
                    mappingStore.addMapping(children1.get(i), children2.get(i));
                }
                if(parent1.getType().name.equals(LANG1.PREFIX_EXPRESSION) && parent2.getType().name.equals(LANG2.PREFIX_EXPRESSION)) {
                    if(parent2.getChild(0).getType().name.equals(LANG2.ARITHMETIC_OPERATOR)) {
                        Tree t1 = TreeUtilFunctions.findChildByType(parent1, LANG1.PREFIX_EXPRESSION_OPERATOR);
                        Tree t2 = TreeUtilFunctions.findChildByType(parent2, LANG1.ARITHMETIC_OPERATOR);
                        mappingStore.addMapping(t1, t2);
                        mappingStore.addMapping(parent1, parent2);
                    }
                }
                //handle long literal
                if(parent2.getType().name.equals(LANG2.LONG_LITERAL)) {
                    parent2.setLabel(children1.get(i).getLabel());
                    parent2.getChildren().clear();
                    mappingStore.addMapping(children1.get(i), parent2);
                }
            }
        }
        children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.BOOLEAN_LITERAL);
        children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.BOOLEAN_LITERAL);
        //the statement itself is a boolean literal, i.e., a field initializer
        if(srcStatementNode.getType().name.equals(LANG1.BOOLEAN_LITERAL)) {
            children1.add(0, srcStatementNode);
        }
        if(dstStatementNode.getType().name.equals(LANG2.BOOLEAN_LITERAL)) {
            children2.add(0, dstStatementNode);
        }
        if(children1.size() == children2.size()) {
            for(int i=0; i<children1.size(); i++) {
                //Java BooleanLiteral is a leaf, while Kotlin boolean_literal has a true/false leaf child
                Tree literal2 = children2.get(i);
                if(literal2.getChildren().size() == 1 && literal2.getChild(0).isLeaf()) {
                    Tree value2 = literal2.getChild(0);
                    if(mappingStore.isDstMapped(value2)) {
                        for(Tree src : new ArrayList<>(mappingStore.getSrcs(value2))) {
                            mappingStore.removeMapping(src, value2);
                        }
                    }
                    literal2.setLabel(value2.getLabel());
                    literal2.getChildren().clear();
                }
                mappingStore.addMapping(children1.get(i), literal2);
            }
        }
        children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.NULL_LITERAL);
        children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.NULL_LITERAL);
        if(children1.size() == children2.size()) {
            for(int i=0; i<children1.size(); i++) {
                children1.get(i).setLabel("null");
                mappingStore.addMapping(children1.get(i), children2.get(i));
            }
        }
        children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.PREFIX_EXPRESSION_OPERATOR);
        children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.NOT_PREFIX_OPERATOR);
        if(children1.size() == children2.size()) {
            for(int i=0; i<children1.size(); i++) {
                mappingStore.addMapping(children1.get(i), children2.get(i));
                //align Kotlin prefix_expression -> ! with Java PrefixExpression -> PREFIX_EXPRESSION_OPERATOR
                Tree parent1 = children1.get(i).getParent();
                Tree parent2 = children2.get(i).getParent();
                if(parent1 != null && parent2 != null && parent1.getType().name.equals(LANG1.PREFIX_EXPRESSION) && parent2.getType().name.equals(LANG2.PREFIX_EXPRESSION)) {
                    mappingStore.addMapping(parent1, parent2);
                }
            }
        }
        nestExtendedOperands(srcStatementNode, LANG1);
        List<Tree> nestedInfix1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.INFIX_EXPRESSION);
        if(srcStatementNode.getType().name.equals(LANG1.INFIX_EXPRESSION)) {
            nestedInfix1.add(0, srcStatementNode);
        }
        nestedInfix1.removeAll(lengthComparisons.keySet());
        List<Tree> nestedInfix2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.DISJUNCTION_EXPRESSION, LANG2.CONJUNCTION_EXPRESSION, LANG2.EQUALITY_EXPRESSION, LANG2.ADDITIVE_EXPRESSION, LANG2.COMPARISON_EXPRESSION, LANG2.MULTIPLICATIVE_EXPRESSION);
        if(dstStatementNode.getType().name.equals(LANG2.DISJUNCTION_EXPRESSION) ||
                dstStatementNode.getType().name.equals(LANG2.CONJUNCTION_EXPRESSION) ||
                dstStatementNode.getType().name.equals(LANG2.EQUALITY_EXPRESSION) ||
                dstStatementNode.getType().name.equals(LANG2.ADDITIVE_EXPRESSION) ||
                dstStatementNode.getType().name.equals(LANG2.COMPARISON_EXPRESSION) ||
                dstStatementNode.getType().name.equals(LANG2.MULTIPLICATIVE_EXPRESSION)) {
            nestedInfix2.add(0, dstStatementNode);
        }
        //the Java bitwise operators are Kotlin infix functions, i.e., (b & 0x80) == 0x80 -> b and 0x80 == 0x80
        List<Tree> bitwiseInfix2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.INFIX_FUNCTION_EXPRESSION);
        if(dstStatementNode.getType().name.equals(LANG2.INFIX_FUNCTION_EXPRESSION)) {
            bitwiseInfix2.add(0, dstStatementNode);
        }
        for(Tree infix2 : bitwiseInfix2) {
            if(bitwiseInfixFunction(infix2, LANG2) != null) {
                nestedInfix2.add(infix2);
            }
        }
        if(equalsMismatch) {
            //the Kotlin equality expressions replacing Java equals calls have no Java infix expression counterpart
            nestedInfix2.removeAll(alignEqualsWithEqualityExpressions(mappingStore, srcStatementNode, nestedInfix2, LANG1, LANG2, deferredFlattenings));
        }
        alignAndMatchInfixExpressions(nestedInfix1, nestedInfix2, LANG1, LANG2, mappingStore);
        Tree variableDeclarationFragment = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.VARIABLE_DECLARATION_FRAGMENT);
        Tree variableDeclaration = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.VARIABLE_DECLARATION);
        Tree affectationOperator = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.AFFECTATION_OPERATOR);
        if(variableDeclarationFragment != null && variableDeclaration != null && affectationOperator != null) {
            variableDeclarationFragment.setLabel("=");
            mappingStore.addMapping(variableDeclarationFragment, affectationOperator);
        }
        Tree assignment = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.ASSIGNMENT);
        Tree assignableExpression = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.DIRECTLY_ASSIGNABLE_EXPRESSION);
        if(assignment != null && assignableExpression != null && affectationOperator != null) {
            Tree assignmentOperator = TreeUtilFunctions.findChildByType(assignment, LANG1.ASSIGNMENT_OPERATOR);
            mappingStore.addMapping(assignmentOperator, affectationOperator);
            mappingStore.addMapping(assignment, assignableExpression);
        }
        //the navigation expressions of the qualified names are not counterparts of Java invocations, including the qualified names whose names are mapped meanwhile
        qualifiedNameToNavigationExpression.putAll(alignQualifiedNames(mappingStore, srcStatementNode, LANG1, LANG2, deferredFlattenings));
        //handle case of method invocation converted to navigation expression
        //children1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.METHOD_INVOCATION);
        children2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.NAVIGATION_EXPRESSION);
        if(children2.size() > 0) {
            Tree lastChild = children2.get(children2.size()-1);
            if(lastChild.getChildren().size() > 0) {
                Tree lastGrandChild = lastChild.getChildren().get(lastChild.getChildren().size()-1);
                if(lastGrandChild.getType().name.equals(LANG2.NAVIGATION_SUFFIX) && lastGrandChild.getChildren().size() > 0 &&
                        lastGrandChild.getChildren().get(0).getLabel().equals("code")) {
                    //remove .code on character literals to convert to int
                    children2.remove(children2.size()-1);
                }
            }
        }
        if(dstStatementNode.getType().name.equals(LANG2.NAVIGATION_EXPRESSION)) {
            children2.add(0, dstStatementNode);
        }
        Iterator<Tree> iterator2 = children2.iterator();
        while(iterator2.hasNext()) {
            Tree t2 = iterator2.next();
            //skip the navigation expressions being the callee of a call, but not the call arguments, i.e., connection.inputStream in InputStreamReader(connection.inputStream, UTF_8)
            boolean callee = t2.getParent().getType().name.equals(LANG2.METHOD_INVOCATION) && t2.getParent().getChild(0) == t2;
            if(callee || qualifiedNameToNavigationExpression.containsValue(t2)) {
                iterator2.remove();
            }
        }
        //the Java setter invocation is the extra invocation, when its value has property accesses,
        //i.e., serverSocket.setReuseAddress(inetSocketAddress.getPort() != 0); -> serverSocket!!.reuseAddress = inetSocketAddress.port != 0
        boolean setterWithPropertyAccesses1 = assignableExpression != null && children2.size() > 0 && inv1.size() == children2.size() + 1;
        List<Tree> propertyAccesses1 = setterWithPropertyAccesses1 ? inv1.subList(1, inv1.size()) : inv1;
        if(propertyAccesses1.size() != children2.size()) {
            //the Java invocations without receiver and arguments have no Kotlin navigation expression counterpart, as they are converted to properties of the same class,
            //i.e., new InetSocketAddress(inetSocketAddress.getAddress().getCanonicalHostName(), getPort()) -> InetSocketAddress(inetSocketAddress!!.address.canonicalHostName, port)
            List<Tree> withReceiver1 = propertyAccesses1.stream().filter(t -> !(t.getType().name.equals(LANG1.METHOD_INVOCATION) &&
                    t.getChildren().size() == 1 && t.getChild(0).getType().name.equals(LANG1.SIMPLE_NAME))).collect(Collectors.toList());
            if(withReceiver1.size() == children2.size()) {
                propertyAccesses1 = withReceiver1;
            }
        }
        if(propertyAccesses1.size() == children2.size()) {
            for(int i=0; i<propertyAccesses1.size(); i++) {
                if(alignMethodInvocationWithPropertyAccess(mappingStore, propertyAccesses1.get(i), children2.get(i), LANG1, LANG2, deferredFlattenings))
                    continue;
                Tree navigationSuffix = TreeUtilFunctions.findChildByType(children2.get(i), LANG2.NAVIGATION_SUFFIX);
                if(navigationSuffix != null)
                    mappingStore.addMapping(propertyAccesses1.get(i), navigationSuffix);
                boolean skip = propertyAccesses1.get(i).getParent().getType().name.equals(LANG1.EXPRESSION_STATEMENT) && children2.get(i).getParent().getType().name.equals(LANG2.VALUE_ARGUMENT);
                if(!skip)
                    mappingStore.addMapping(propertyAccesses1.get(i), children2.get(i));
            }
        }
        if((inv1.size() == 1 || setterWithPropertyAccesses1) && assignableExpression != null) {
            Tree navigationSuffix = TreeUtilFunctions.findChildByType(assignableExpression, LANG2.NAVIGATION_SUFFIX);
            if(navigationSuffix != null)
                mappingStore.addMapping(inv1.get(0), navigationSuffix);
        }
        boolean returnStatement1 = srcStatementNode.getType().name.equals(LANG1.RETURN_STATEMENT);
        boolean throwStatement1 = srcStatementNode.getType().name.equals(LANG1.THROW_STATEMENT);
        if((returnStatement1 || throwStatement1) && dstStatementNode.getType().name.equals(LANG2.CONTROL_STRUCTURE_BODY) &&
                dstStatementNode.getChildren().size() > 0 && dstStatementNode.getChild(0).getType().name.equals(LANG2.JUMP_EXPRESSION)) {
            Tree jumpExpression = dstStatementNode.getChild(0);
            Tree firstChild = jumpExpression.getChild(0);
            if(firstChild.getLabel().equals("return@")) {
                firstChild.setLabel("return");
            }
            if(dstStatementNode.getChildren().size() == 1 && isJumpKeywordWithAlignedChildren(srcStatementNode, jumpExpression, LANG1, LANG2)) {
                //align Kotlin control_structure_body -> jump_expression -> [return|throw, expression?] with Java ReturnStatement|ThrowStatement -> expression?
                flattenDstChild(mappingStore, deferredFlattenings, dstStatementNode, jumpExpression);
                removeDstChild(mappingStore, deferredFlattenings, dstStatementNode, firstChild);
            }
            else if(returnStatement1) {
                mappingStore.addMapping(srcStatementNode, firstChild);
            }
        }
        if((returnStatement1 || throwStatement1) && dstStatementNode.getType().name.equals(LANG2.JUMP_EXPRESSION) &&
                dstStatementNode.getChildren().size() > 0 && dstStatementNode.getChild(0).getType().name.equals(LANG2.JUMP_KEYWORD)) {
            Tree jumpKeyword = dstStatementNode.getChild(0);
            if(isJumpKeywordWithAlignedChildren(srcStatementNode, dstStatementNode, LANG1, LANG2)) {
                //align Kotlin jump_expression -> [return|throw, expression?] with Java ReturnStatement|ThrowStatement -> expression?, as the Java statement includes the keyword
                removeDstChild(mappingStore, deferredFlattenings, dstStatementNode, jumpKeyword);
            }
            else if(returnStatement1) {
                mappingStore.addMapping(srcStatementNode, jumpKeyword);
            }
        }
        if(srcStatementNode.getType().name.equals(LANG1.RETURN_STATEMENT) && srcStatementNode.getChildren().size() == 1 && !srcStatementNode.getChild(0).isLeaf() &&
                dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.FUNCTION_BODY) &&
                TreeUtilFunctions.findChildByType(dstStatementNode.getParent(), LANG2.AFFECTATION_OPERATOR) != null) {
            //align Java ReturnStatement -> expression with Kotlin function_body -> [=, expression], as Kotlin expression body has no return statement wrapper
            Tree expression1 = srcStatementNode.getChild(0);
            flattenSrcChild(mappingStore, deferredFlattenings, srcStatementNode, expression1);
        }
        if(isAssertCall(srcStatementNode, dstStatementNode, LANG1, LANG2)) {
            alignAssertStatement(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, deferredFlattenings);
        }
        if(srcStatementNode.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && srcStatementNode.getChildren().size() == 1 &&
                srcStatementNode.getChild(0).getType().name.equals(LANG1.METHOD_INVOCATION) && dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            //align Java ExpressionStatement -> MethodInvocation with Kotlin call_expression, as Kotlin has no expression statement wrapper
            Tree invocation1 = srcStatementNode.getChild(0);
            flattenSrcChild(mappingStore, deferredFlattenings, srcStatementNode, invocation1);
        }
        if(srcStatementNode.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && srcStatementNode.getChildren().size() == 1 &&
                srcStatementNode.getChild(0).getType().name.equals(LANG1.POSTFIX_EXPRESSION) && dstStatementNode.getType().name.equals(LANG2.KOTLIN_POSTFIX_EXPRESSION) &&
                srcStatementNode.getChild(0).getChildren().size() == 2 && dstStatementNode.getChildren().size() == 2) {
            //align Java ExpressionStatement -> PostfixExpression -> [operand, ++] with Kotlin postfix_expression -> [operand, ++], as Kotlin has no expression statement wrapper
            Tree postfix1 = srcStatementNode.getChild(0);
            alignPostfixOperator(mappingStore, postfix1, dstStatementNode, LANG1, LANG2);
            flattenSrcChild(mappingStore, deferredFlattenings, srcStatementNode, postfix1);
        }
        if(srcStatementNode.getType().name.equals(LANG1.POSTFIX_EXPRESSION)) {
            //the updater of the Java for loop becomes a statement in the body of the Kotlin while loop, i.e., for (i = 0; i < 1024; i++) {...} -> while (i < 1024) {... i++ }
            alignPostfixOperator(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2);
        }
        Tree assignment2 = kotlinAssignment(dstStatementNode, LANG2);
        if(srcStatementNode.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && srcStatementNode.getChildren().size() == 1 &&
                srcStatementNode.getChild(0).getType().name.equals(LANG1.ASSIGNMENT) && assignment2 != null) {
            //align Java ExpressionStatement -> Assignment -> [target, operator, value] with Kotlin assignment -> [target, operator, value]
            Tree statementAssignment1 = srcStatementNode.getChild(0);
            //the node with the [target, operator, value] children: the Assignment, whose flattening is deferred
            Tree assignmentParent1 = statementAssignment1;
            flattenSrcChild(mappingStore, deferredFlattenings, srcStatementNode, statementAssignment1);
            Tree target1 = assignmentParent1.getChild(0);
            Tree assignableExpression2 = TreeUtilFunctions.findChildByType(assignment2, LANG2.DIRECTLY_ASSIGNABLE_EXPRESSION);
            if(assignableExpression2 != null) {
                if(assignableExpression2.getChildren().size() == 1) {
                    //align directly_assignable_expression -> name with Java name
                    flattenDstChildKeepingMappings(deferredFlattenings, assignment2, assignableExpression2);
                }
                else if(assignableExpression2.getChildren().size() > 1) {
                    alignFieldAccess(mappingStore, target1, assignableExpression2, LANG1, LANG2, deferredFlattenings);
                }
            }
            Tree value1 = assignmentParent1.getChild(assignmentParent1.getChildren().size() - 1);
            Tree value2 = assignment2.getChild(assignment2.getChildren().size() - 1);
            if(!mappingStore.isDstMapped(value2) && value2.getChildren().size() == 1 && mappingStore.getSrcs(value2.getChild(0)) != null &&
                    mappingStore.getSrcs(value2.getChild(0)).contains(value1)) {
                //align Kotlin value wrapper (e.g., boolean_literal -> true) with Java value
                flattenDstChildKeepingMappings(deferredFlattenings, assignment2, value2);
            }
            else if(!mappingStore.isDstMapped(value2) && value2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) && value1.getChildren().size() == 2 &&
                    value2.getChildren().size() == 2 && value2.getChild(1).getType().name.equals(LANG2.NAVIGATION_SUFFIX) &&
                    value2.getChild(1).getChildren().size() == 1 && mappingStore.getSrcs(value2.getChild(1).getChild(0)) != null &&
                    mappingStore.getSrcs(value2.getChild(1).getChild(0)).contains(value1.getChild(1))) {
                alignFieldAccess(mappingStore, value1, value2, LANG1, LANG2, deferredFlattenings);
            }
            if(assignment2 != dstStatementNode) {
                //align Kotlin control_structure_body -> assignment with Java ExpressionStatement, as the Java statement is matched with the brace-less body,
                //while the Java Block has no Kotlin counterpart, i.e., else { socket = raw; } -> else -> socket = raw
                Tree operator1 = TreeUtilFunctions.findChildByType(assignmentParent1, LANG1.ASSIGNMENT_OPERATOR);
                Tree operator2 = TreeUtilFunctions.findChildByType(assignment2, LANG2.AFFECTATION_OPERATOR);
                if(operator1 != null && operator2 != null && !mappingStore.isSrcMapped(operator1) && !mappingStore.isDstMapped(operator2))
                    mappingStore.addMapping(operator1, operator2);
                //registered after the flattenings of the assignment children, which are applied in order
                flattenDstChildKeepingMappings(deferredFlattenings, dstStatementNode, assignment2);
            }
        }
        if(srcStatementNode.getType().name.equals(LANG1.VARIABLE_DECLARATION_STATEMENT) && dstStatementNode.getType().name.equals(LANG2.FIELD_DECLARATION)) {
            alignVariableDeclaration(mappingStore, srcStatementNode, dstStatementNode, false, LANG1, LANG2, deferredFlattenings);
            //the variable type is explicit in Kotlin, i.e., var errorException: IOException? = null
            alignTypes(mappingStore, findJavaType(srcStatementNode, LANG1), findKotlinType(dstStatementNode, LANG2), LANG1, LANG2, deferredFlattenings);
        }
        alignConditionalWithIfExpression(mappingStore, srcStatementNode, dstStatementNode, LANG1, LANG2, deferredFlattenings);
    }

    //align Java ConditionalExpression -> [condition, then, else] with Kotlin if_expression -> [condition, control_structure_body -> then, control_structure_body -> else],
    //when the ternary operator is replaced with the if expression, i.e., x != null ? a : b -> if (x != null) a else b
    //the if expression is the one with the condition mapped to the condition of the ternary operator
    private static void alignConditionalWithIfExpression(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        for(Tree conditional1 : TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.CONDITIONAL_EXPRESSION)) {
            Set<Tree> conditions2 = conditional1.getChildren().size() == 3 ? mappingStore.getDsts(conditional1.getChild(0)) : null;
            if(conditions2 == null || mappingStore.isSrcMapped(conditional1))
                continue;
            for(Tree condition2 : conditions2) {
                Tree if2 = condition2.getParent();
                if(if2 != null && if2.getType().name.equals(LANG2.IF_STATEMENT) && if2.getChildren().size() == 3 && if2.getChild(0) == condition2 &&
                        isDescendantOf(if2, dstStatementNode)) {
                    mappingStore.addMapping(conditional1, if2);
                    for(Tree body2 : new ArrayList<>(if2.getChildren().subList(1, 3))) {
                        if(body2.getType().name.equals(LANG2.CONTROL_STRUCTURE_BODY) && body2.getChildren().size() == 1) {
                            flattenDstChildKeepingMappings(deferredFlattenings, if2, body2);
                        }
                    }
                    break;
                }
            }
        }
    }

    //restructures the Java and Kotlin field declarations, so that the name, = and initializer have the same parent (see alignVariableDeclaration)
    //must be executed after matching the attribute initializers, because they are located through the VariableDeclarationFragment, which becomes a leaf
    public static void alignFieldDeclaration(ExtendedMultiMappingStore mappingStore, Tree srcFieldDeclaration, Tree dstFieldDeclaration, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(srcFieldDeclaration == null || dstFieldDeclaration == null)
            return;
        if(!srcFieldDeclaration.getType().name.equals(LANG1.FIELD_DECLARATION))
            return;
        Set<Tree> dsts = mappingStore.getDsts(srcFieldDeclaration);
        if(dsts == null || !dsts.contains(dstFieldDeclaration))
            return;
        if(dstFieldDeclaration.getType().name.equals(LANG2.FIELD_DECLARATION)) {
            alignVariableDeclaration(mappingStore, srcFieldDeclaration, dstFieldDeclaration, true, LANG1, LANG2, deferredFlattenings);
        }
        else if(dstFieldDeclaration.getType().name.equals(LANG2.CLASS_PARAMETER)) {
            //align Kotlin class_parameter -> [name, type] with Java FieldDeclaration -> [type, VariableDeclarationFragment -> name]
            List<Tree> fragments1 = TreeUtilFunctions.findChildrenByType(srcFieldDeclaration, LANG1.VARIABLE_DECLARATION_FRAGMENT);
            if(fragments1.size() == 1 && fragments1.get(0).getChildren().size() == 1) {
                Tree fragment1 = fragments1.get(0);
                flattenSrcChild(mappingStore, deferredFlattenings, srcFieldDeclaration, fragment1);
            }
        }
    }

    //align Kotlin property_declaration -> [variable_declaration -> [name, type], =, initializer] with Java declaration -> [type, VariableDeclarationFragment -> [name, initializer]]
    private static void alignVariableDeclaration(ExtendedMultiMappingStore mappingStore, Tree srcDeclaration, Tree dstDeclaration, boolean mapFragmentToAffectationOperator, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        List<Tree> fragments1 = TreeUtilFunctions.findChildrenByType(srcDeclaration, LANG1.VARIABLE_DECLARATION_FRAGMENT);
        Tree variableDeclaration2 = TreeUtilFunctions.findChildByType(dstDeclaration, LANG2.VARIABLE_DECLARATION);
        if(fragments1.size() == 1 && variableDeclaration2 != null) {
            flattenDstChildKeepingMappings(deferredFlattenings, dstDeclaration, variableDeclaration2);
            Tree fragment1 = fragments1.get(0);
            Tree affectationOperator2 = TreeUtilFunctions.findChildByType(dstDeclaration, LANG2.AFFECTATION_OPERATOR);
            if(mapFragmentToAffectationOperator && affectationOperator2 != null && fragment1.getChildren().size() > 1) {
                fragment1.setLabel(affectationOperator2.getLabel());
                mappingStore.addMapping(fragment1, affectationOperator2);
            }
            //the fragment is kept as the leaf matching the = operator, or flattened, after all diffs are matched
            deferredFlattenings.alignVariableDeclarationFragment(srcDeclaration, fragment1, LANG2.AFFECTATION_OPERATOR);
        }
    }

    //align Kotlin navigation_expression -> [receiver, navigation_suffix -> name] with Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> receiver, name]
    //for method invocations without arguments converted to property accesses, i.e., debugData.size() -> debugData.size
    private static boolean alignMethodInvocationWithPropertyAccess(ExtendedMultiMappingStore mappingStore, Tree invocation1, Tree navigation2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(!invocation1.getType().name.equals(LANG1.METHOD_INVOCATION) || invocation1.getChildren().size() != 2)
            return false;
        Tree receiver1 = invocation1.getChild(0);
        Tree name1 = invocation1.getChild(1);
        if(!receiver1.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER) || receiver1.getChildren().size() != 1 || !name1.getType().name.equals(LANG1.SIMPLE_NAME))
            return false;
        if(!navigation2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) || navigation2.getChildren().size() != 2)
            return false;
        Tree suffix2 = navigation2.getChild(1);
        if(!suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) || suffix2.getChildren().size() != 1 || !suffix2.getChild(0).isLeaf())
            return false;
        Tree name2 = suffix2.getChild(0);
        flattenDstChild(mappingStore, deferredFlattenings, navigation2, suffix2);
        flattenSrcChild(mappingStore, deferredFlattenings, invocation1, receiver1);
        mappingStore.addMapping(invocation1, navigation2);
        mappingStore.addMapping(name1, name2);
        //align Kotlin navigation_expression -> [postfix_expression -> [receiver, !!], name] as navigation_expression -> [receiver, !!, name], i.e., requestUrl.scheme() -> requestUrl!!.scheme
        Tree receiverPostfix2 = navigation2.getChild(0);
        if(isNonNullAssertion(receiverPostfix2, LANG2)) {
            Tree receiver2 = receiverPostfix2.getChild(0);
            Tree assertion2 = receiverPostfix2.getChild(1);
            removeDstMappings(mappingStore, receiverPostfix2);
            navigation2.getChildren().set(0, receiver2);
            receiver2.setParent(navigation2);
            navigation2.insertChild(assertion2, 1);
            assertion2.setParent(navigation2);
        }
        //the receiver expression, whether or not the METHOD_INVOCATION_RECEIVER is already flattened
        Tree receiverExpression1 = receiver1.getChild(0);
        Tree receiverExpression2 = navigation2.getChild(0);
        if(receiverExpression1.isLeaf() && receiverExpression2.isLeaf()) {
            mappingStore.addMapping(receiverExpression1, receiverExpression2);
        }
        //align Kotlin postfix_expression -> [navigation_expression -> [receiver, name], !!] as navigation_expression -> [receiver, name, !!], i.e., response.getBody() -> response.body!!
        Tree postfix2 = navigation2.getParent();
        if(postfix2 != null && isNonNullAssertion(postfix2, LANG2) && postfix2.getChild(0) == navigation2 && postfix2.getParent() != null) {
            Tree assertion2 = postfix2.getChild(1);
            removeDstMappings(mappingStore, postfix2);
            Tree parent2 = postfix2.getParent();
            parent2.getChildren().set(parent2.getChildPosition(postfix2), navigation2);
            navigation2.setParent(parent2);
            navigation2.addChild(assertion2);
            assertion2.setParent(navigation2);
            updateRangeToChildren(navigation2);
        }
        //align Kotlin navigation_expression statement with Java ExpressionStatement -> MethodInvocation, i.e., conn.getResponseCode(); -> conn.responseCode
        Tree statement1 = invocation1.getParent();
        Set<Tree> statementDsts = statement1 != null ? mappingStore.getDsts(statement1) : null;
        if(statement1 != null && statement1.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && statement1.getChildren().size() == 1 &&
                statementDsts != null && statementDsts.contains(navigation2)) {
            deferredFlattenings.flattenRemovingMappingTo(statement1, invocation1, navigation2);
        }
        return true;
    }

    //align Kotlin call_expression -> [call_expression -> [receiver, name, value_arguments], call_suffix -> annotated_lambda] with Java invocation -> [receiver, name, arguments],
    //as the call with a trailing lambda is nested in another call_expression, i.e., writerExecutor.tryExecute("OkHttp $connectionName") {...}
    private static void flattenTrailingLambdaCall(ExtendedMultiMappingStore mappingStore, Tree call2, Constants LANG2) {
        if(!call2.getType().name.equals(LANG2.METHOD_INVOCATION) || call2.getChildren().size() != 2)
            return;
        Tree innerCall2 = call2.getChild(0);
        Tree suffix2 = call2.getChild(1);
        if(!innerCall2.getType().name.equals(LANG2.METHOD_INVOCATION) || !suffix2.getType().name.equals(LANG2.CALL_SUFFIX) ||
                suffix2.getChildren().size() != 1 || !suffix2.getChild(0).getType().name.equals(LANG2.ANNOTATED_LAMBDA))
            return;
        removeDstMappings(mappingStore, innerCall2);
        removeDstMappings(mappingStore, suffix2);
        flattenChild(call2, innerCall2);
        flattenChild(call2, suffix2);
    }

    //returns the Kotlin call_expression -> [receiver, name, value_arguments, annotated_lambda -> lambda_literal], or the same with the value_arguments nested in a call_expression
    //and the annotated_lambda nested in a call_suffix, if the Java ClassInstanceCreation is the only argument of the call mapped to the value_arguments
    private static Tree findTrailingLambdaOfMappedCall(ExtendedMultiMappingStore mappingStore, Tree classInstanceCreation1, Constants LANG1, Constants LANG2) {
        if(classInstanceCreation1 == null || !classInstanceCreation1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION))
            return null;
        Tree arguments1 = classInstanceCreation1.getParent();
        if(arguments1 == null || !arguments1.getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) || arguments1.getChildren().size() != 1 || !mappingStore.isSrcMapped(arguments1))
            return null;
        for(Tree arguments2 : mappingStore.getDsts(arguments1)) {
            Tree call2 = arguments2.getParent();
            //the value_arguments are nested in the call_suffix, if its flattening is deferred (see alignCallSuffix)
            Tree callSuffix2 = null;
            if(call2 != null && call2.getType().name.equals(LANG2.CALL_SUFFIX)) {
                callSuffix2 = call2;
                call2 = call2.getParent();
            }
            if(!arguments2.getType().name.equals(LANG2.METHOD_INVOCATION_ARGUMENTS) || call2 == null || !call2.getType().name.equals(LANG2.METHOD_INVOCATION))
                continue;
            //the trailing lambda is a child of the call, or of the call_suffix of the enclosing call, if the calls are not flattened yet
            Tree annotatedLambda2 = TreeUtilFunctions.findChildByType(call2, LANG2.ANNOTATED_LAMBDA);
            if(annotatedLambda2 == null && callSuffix2 != null)
                annotatedLambda2 = TreeUtilFunctions.findChildByType(callSuffix2, LANG2.ANNOTATED_LAMBDA);
            Tree outerCall2 = call2.getParent();
            if(annotatedLambda2 == null && outerCall2 != null && outerCall2.getType().name.equals(LANG2.METHOD_INVOCATION) && outerCall2.getChild(0) == call2) {
                Tree suffix2 = TreeUtilFunctions.findChildByType(outerCall2, LANG2.CALL_SUFFIX);
                annotatedLambda2 = suffix2 != null ? TreeUtilFunctions.findChildByType(suffix2, LANG2.ANNOTATED_LAMBDA) : null;
            }
            Tree lambdaLiteral2 = annotatedLambda2 != null ? TreeUtilFunctions.findChildByType(annotatedLambda2, LANG2.LAMBDA_LITERAL) : null;
            if(lambdaLiteral2 != null)
                return lambdaLiteral2;
        }
        return null;
    }

    //Kotlin postfix_expression -> [expression, !!]
    private static boolean isNonNullAssertion(Tree t, Constants LANG2) {
        return t.getType().name.equals(LANG2.KOTLIN_POSTFIX_EXPRESSION) && t.getChildren().size() == 2 &&
                t.getChild(1).getType().name.equals(LANG2.NON_NULL_ASSERTION_OPERATOR);
    }

    private static void alignFieldAccess(ExtendedMultiMappingStore mappingStore, Tree fieldAccess1, Tree navigation2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        //align [receiver, navigation_suffix -> name] with Java FieldAccess -> [receiver, name]
        Tree suffix2 = navigation2.getChild(navigation2.getChildren().size() - 1);
        if(suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX)) {
            flattenDstChildKeepingMappings(deferredFlattenings, navigation2, suffix2);
        }
        mappingStore.addMapping(fieldAccess1, navigation2);
        if(fieldAccess1.getChildren().size() > 0 && fieldAccess1.getChild(0).getType().name.equals(LANG1.THIS_EXPRESSION) &&
                !mappingStore.isSrcMapped(fieldAccess1.getChild(0)) && !mappingStore.isDstMapped(navigation2.getChild(0))) {
            mappingStore.addMapping(fieldAccess1.getChild(0), navigation2.getChild(0));
        }
    }

    //align Kotlin left-nested binary expressions, i.e., multiplicative_expression -> [multiplicative_expression -> [16, *, 1024], *, 1024],
    //with Java InfixExpression -> [16, *, 1024, 1024], where the extended operands share the operator of the first two operands
    private static void nestExtendedOperands(Tree srcStatementNode, Constants LANG1) {
        List<Tree> infixExpressions1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.INFIX_EXPRESSION);
        if(srcStatementNode.getType().name.equals(LANG1.INFIX_EXPRESSION)) {
            infixExpressions1.add(0, srcStatementNode);
        }
        for(Tree infix1 : infixExpressions1) {
            List<Tree> children1 = new ArrayList<>(infix1.getChildren());
            if(children1.size() <= 3 || !children1.get(1).getType().name.equals(LANG1.INFIX_EXPRESSION_OPERATOR))
                continue;
            Tree operator1 = children1.get(1);
            //the extended operators are not in the tree, so they are placed at the same distance from their left operand as the first operator
            int distance = operator1.getPos() - children1.get(0).getEndPos();
            Tree left = createInfixExpression(infix1.getType(), children1.get(0), operator1, children1.get(2));
            for(int i=3; i<children1.size(); i++) {
                Tree operand = children1.get(i);
                DefaultTree operator = new DefaultTree(operator1.getType(), operator1.getLabel());
                int pos = left.getEndPos() + distance;
                if(pos < left.getEndPos() || pos + operator1.getLength() > operand.getPos())
                    pos = Math.max(left.getEndPos(), operand.getPos() - operator1.getLength());
                operator.setPos(pos);
                operator.setLength(operator1.getLength());
                if(i < children1.size() - 1) {
                    left = createInfixExpression(infix1.getType(), left, operator, operand);
                }
                else {
                    //the original node remains the outermost expression, keeping its mappings
                    infix1.setChildren(new ArrayList<>(List.of(left, operator, operand)));
                    for(Tree child : infix1.getChildren())
                        child.setParent(infix1);
                }
            }
        }
    }

    private static Tree createInfixExpression(com.github.gumtreediff.tree.Type type, Tree left, Tree operator, Tree right) {
        DefaultTree infix = new DefaultTree(type, "");
        infix.setChildren(new ArrayList<>(List.of(left, operator, right)));
        for(Tree child : infix.getChildren())
            child.setParent(infix);
        infix.setPos(left.getPos());
        infix.setLength(right.getEndPos() - left.getPos());
        return infix;
    }

    private static void alignAndMatchInfixExpressions(List<Tree> children1, List<Tree> children2, Constants LANG1, Constants LANG2, ExtendedMultiMappingStore mappingStore) {
        if(children1.size() == children2.size()) {
            List<Tree> matched2 = new ArrayList<>();
            for(Tree child1 : children1) {
                Tree operator1 = TreeUtilFunctions.findChildByType(child1, LANG1.INFIX_EXPRESSION_OPERATOR);
                for(Tree child2 : children2) {
                    Tree bitwiseOperator2 = bitwiseInfixFunction(child2, LANG2);
                    Tree operator2 = bitwiseOperator2 != null ? bitwiseOperator2 : TreeUtilFunctions.findChildByType(child2, LANG2.LOGICAL_OPERATOR, LANG2.COMPARISON_OPERATOR, LANG2.ARITHMETIC_OPERATOR, "<=", ">=", "%");
                    String label2 = bitwiseOperator2 != null ? KOTLIN_TO_JAVA_BITWISE_OPERATORS.get(bitwiseOperator2.getLabel()) : javaEquivalentOperator(operator2.getLabel());
                    boolean invertOperator = children1.size() == 1 &&
                            ((operator1.getLabel().equals("==") && label2.equals("!=")) ||
                             (operator1.getLabel().equals("!=") && label2.equals("==")));
                    if(!matched2.contains(child2) && (operator1.getLabel().equals(label2) || invertOperator)) {
                        mappingStore.addMapping(child1, child2);
                        mappingStore.addMapping(operator1, operator2);
                        matched2.add(child2);
                        break;
                    }
                }
            }
        }
    }

    private static final Map<String, String> KOTLIN_TO_JAVA_BITWISE_OPERATORS = Map.of("and", "&", "or", "|", "xor", "^", "shl", "<<", "shr", ">>", "ushr", ">>>");

    //the operator of a Kotlin infix function call being a Java bitwise operator, i.e., and in b and 0x80
    private static Tree bitwiseInfixFunction(Tree infix2, Constants LANG2) {
        if(infix2.getType().name.equals(LANG2.INFIX_FUNCTION_EXPRESSION) && infix2.getChildren().size() == 3) {
            Tree operator2 = infix2.getChild(1);
            if(operator2.getType().name.equals(LANG2.SIMPLE_NAME) && KOTLIN_TO_JAVA_BITWISE_OPERATORS.containsKey(operator2.getLabel())) {
                return operator2;
            }
        }
        return null;
    }

    //the Kotlin referential equality operators === and !== are the counterparts of the Java == and != operators, i.e., socketPolicy == EXPECT_CONTINUE -> socketPolicy === EXPECT_CONTINUE
    //the operators are matched as an update, as their labels differ
    private static String javaEquivalentOperator(String operator2) {
        if(operator2.equals("==="))
            return "==";
        if(operator2.equals("!=="))
            return "!=";
        return operator2;
    }

    //align Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> x, equals, METHOD_INVOCATION_ARGUMENTS -> y] with Kotlin equality_expression -> [x, ==, y],
    //i.e., lowercaseHeader.substring(18).trim().equals("chunked") -> lowercaseHeader.substring(18).trim() == "chunked", based on the already mapped operands
    //the receiver and arguments are flattened, as they have no Kotlin counterpart (or the flattening is deferred)
    //returns the mapped Kotlin equality expressions
    private static List<Tree> alignEqualsWithEqualityExpressions(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, List<Tree> nestedInfix2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        List<Tree> invocations1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.METHOD_INVOCATION);
        if(srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION)) {
            invocations1.add(0, srcStatementNode);
        }
        List<Tree> matched2 = new ArrayList<>();
        for(Tree invocation1 : invocations1) {
            if(invocation1.getChildren().size() != 3)
                continue;
            Tree receiver1 = invocation1.getChild(0);
            Tree name1 = invocation1.getChild(1);
            Tree arguments1 = invocation1.getChild(2);
            if(!name1.getType().name.equals(LANG1.SIMPLE_NAME) || !name1.getLabel().equals("equals"))
                continue;
            boolean wrapped1 = receiver1.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER) && receiver1.getChildren().size() == 1 &&
                    arguments1.getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) && arguments1.getChildren().size() == 1;
            //the receiver and arguments are already flattened by a previous mapping of the same statement
            boolean flattened1 = !receiver1.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER) && !arguments1.getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS);
            if(!wrapped1 && !flattened1)
                continue;
            Tree operand1 = wrapped1 ? receiver1.getChild(0) : receiver1;
            Tree argument1 = wrapped1 ? arguments1.getChild(0) : arguments1;
            for(Tree infix2 : nestedInfix2) {
                if(matched2.contains(infix2) || !infix2.getType().name.equals(LANG2.EQUALITY_EXPRESSION) || infix2.getChildren().size() != 3 ||
                        !infix2.getChild(1).getLabel().equals("=="))
                    continue;
                Tree left2 = infix2.getChild(0);
                Tree right2 = infix2.getChild(2);
                if((isMappedTo(mappingStore, operand1, left2) && isMappedTo(mappingStore, argument1, right2)) ||
                        (isMappedTo(mappingStore, operand1, right2) && isMappedTo(mappingStore, argument1, left2))) {
                    mappingStore.addMapping(invocation1, infix2);
                    matched2.add(infix2);
                    if(wrapped1) {
                        flattenSrcChild(mappingStore, deferredFlattenings, invocation1, receiver1);
                        flattenSrcChild(mappingStore, deferredFlattenings, invocation1, arguments1);
                    }
                    break;
                }
            }
        }
        return matched2;
    }

    //Kotlin does not allow assignments in expressions, so the Java while condition assignment becomes a variable declaration followed by an if-break in the Kotlin while(true) body
    //(see StringBasedHeuristics.whileConditionAssignmentMovedToBody), i.e., while((header = source.readUtf8LineStrict()).length() != 0) {...} ->
    //while(true) { val header = source.readUtf8LineStrict(); if(header.isEmpty()) { break } ...}
    //aligns the Java Assignment with the Kotlin property_declaration, and the Java length comparison with the Kotlin isEmpty condition of the if-break
    private static boolean handleWhileConditionMovedToBody(ExtendedMultiMappingStore mappingStore, Tree while1, Tree while2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree condition1 = while1.getChild(0);
        Tree condition2 = while2.getChild(0);
        boolean trueCondition2 = condition2.getType().name.equals(LANG2.BOOLEAN_LITERAL) &&
                (condition2.getLabel().equals("true") || (condition2.getChildren().size() == 1 && condition2.getChild(0).getLabel().equals("true")));
        Tree body2 = TreeUtilFunctions.findChildByType(while2, LANG2.CONTROL_STRUCTURE_BODY);
        if(!trueCondition2 || body2 == null)
            return false;
        Tree statements2 = TreeUtilFunctions.findChildByType(body2, LANG2.STATEMENTS);
        if(statements2 != null) {
            body2 = statements2;
        }
        if(body2.getChildren().size() < 2)
            return false;
        Tree declaration2 = body2.getChild(0);
        Tree if2 = body2.getChild(1);
        if(!declaration2.getType().name.equals(LANG2.FIELD_DECLARATION) || !if2.getType().name.equals(LANG2.IF_STATEMENT) || if2.getChildren().size() < 2 ||
                TreeUtilFunctions.findChildrenByTypeRecursively(if2.getChild(1), LANG2.JUMP_KEYWORD).stream().noneMatch(t -> t.getLabel().equals("break")))
            return false;
        //the variable_declaration is already flattened by a previous mapping of the same statement
        Tree variableDeclaration2 = TreeUtilFunctions.findChildByType(declaration2, LANG2.VARIABLE_DECLARATION);
        Tree name2 = variableDeclaration2 != null ? TreeUtilFunctions.findChildByType(variableDeclaration2, LANG2.SIMPLE_NAME) : TreeUtilFunctions.findChildByType(declaration2, LANG2.SIMPLE_NAME);
        Tree affectationOperator2 = TreeUtilFunctions.findChildByType(declaration2, LANG2.AFFECTATION_OPERATOR);
        if(name2 == null || affectationOperator2 == null || declaration2.getChildPosition(affectationOperator2) == declaration2.getChildren().size() - 1)
            return false;
        Tree initializer2 = declaration2.getChild(declaration2.getChildPosition(affectationOperator2) + 1);
        Tree assignment1 = null;
        for(Tree candidate1 : TreeUtilFunctions.findChildrenByTypeRecursively(condition1, LANG1.ASSIGNMENT)) {
            if(candidate1.getChildren().size() == 3 && candidate1.getChild(0).getLabel().equals(name2.getLabel())) {
                assignment1 = candidate1;
                break;
            }
        }
        if(assignment1 == null)
            return false;
        //the loop continues while the length is not zero, so the if-break condition is the inverse
        String operator1 = lengthComparisonName1(condition1, LANG1) != null ? condition1.getChild(condition1.getChildren().size() - 2).getLabel() : null;
        Tree isEmptyName2 = isEmptyCallName2(if2.getChild(0), LANG2);
        boolean invertedLengthComparison = operator1 != null && isEmptyName2 != null &&
                ((operator1.equals("!=") && isEmptyName2.getLabel().equals("isEmpty")) || (operator1.equals("==") && isEmptyName2.getLabel().equals("isNotEmpty")));
        //align Java Assignment -> [name, =, value] with Kotlin property_declaration -> [val, variable_declaration -> name, =, value]
        mappingStore.addMapping(assignment1, declaration2);
        mappingStore.addMapping(assignment1.getChild(0), name2);
        mappingStore.addMapping(assignment1.getChild(1), affectationOperator2);
        if(variableDeclaration2 != null) {
            flattenDstChildKeepingMappings(deferredFlattenings, declaration2, variableDeclaration2);
        }
        handleLeafMapping(mappingStore, assignment1.getChild(2), initializer2, LANG1, LANG2, deferredFlattenings);
        if(invertedLengthComparison) {
            alignLengthComparisonWithIsEmpty(mappingStore, condition1, if2.getChild(0), LANG1, LANG2, deferredFlattenings);
        }
        return true;
    }

    private static void removeExpressionsReplacedWithExtractedVariables(Tree srcStatementNode, List<Tree> children1, List<Tree> children2, Set<Refactoring> refactorings, Constants LANG1) {
        for(Refactoring refactoring : refactorings) {
            if(refactoring instanceof ExtractVariableRefactoring extractVariable) {
                String variableName = extractVariable.getVariableDeclaration().getVariableName();
                boolean expressionRemoved = false;
                for(AbstractCodeMapping reference : extractVariable.getReferences()) {
                    for(Replacement replacement : reference.getReplacements()) {
                        if(replacement.getAfter().equals(variableName)) {
                            for(AbstractCall call : reference.getFragment1().getMethodInvocations()) {
                                LocationInfo location = call.getLocationInfo();
                                if(call.actualString().equals(replacement.getBefore()) &&
                                        srcStatementNode.getPos() <= location.getStartOffset() && location.getEndOffset() <= srcStatementNode.getEndPos()) {
                                    Tree expression1 = TreeUtilFunctions.findByLocationInfo(srcStatementNode, location, LANG1);
                                    if(expression1 != null) {
                                        expressionRemoved |= children1.removeAll(TreeUtilFunctions.findChildrenByTypeRecursively(expression1, LANG1.SIMPLE_NAME));
                                    }
                                }
                            }
                        }
                    }
                }
                if(expressionRemoved) {
                    children2.removeIf(t2 -> t2.getLabel().equals(variableName));
                }
            }
        }
    }

    //the Java get invocations paired with the Kotlin indexing expressions in order, i.e., response.getHeaders().get("Transfer-Encoding") -> response.getHeaders()["Transfer-Encoding"]
    private static Map<Tree, Tree> findGetInvocationsReplacedWithIndexing(Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2) {
        List<Tree> invocations1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.METHOD_INVOCATION);
        if(srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION)) {
            invocations1.add(0, srcStatementNode);
        }
        invocations1.removeIf(invocation1 -> !isGetInvocationWithOneArgument(invocation1, LANG1));
        List<Tree> indexing2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.INDEXING_EXPRESSION);
        if(dstStatementNode.getType().name.equals(LANG2.INDEXING_EXPRESSION)) {
            indexing2.add(0, dstStatementNode);
        }
        indexing2.removeIf(indexingExpression2 -> indexingArgument2(indexingExpression2, LANG2) == null);
        Map<Tree, Tree> pairs = new LinkedHashMap<>();
        if(invocations1.size() == indexing2.size()) {
            for(int i=0; i<invocations1.size(); i++) {
                pairs.put(invocations1.get(i), indexing2.get(i));
            }
        }
        return pairs;
    }

    //Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> receiver, get, METHOD_INVOCATION_ARGUMENTS -> argument],
    //or MethodInvocation -> [receiver, get, METHOD_INVOCATION_ARGUMENTS -> argument] if the receiver is already flattened by a previous mapping of the same statement
    private static boolean isGetInvocationWithOneArgument(Tree invocation1, Constants LANG1) {
        if(invocation1.getChildren().size() != 3)
            return false;
        Tree name1 = invocation1.getChild(1);
        Tree arguments1 = invocation1.getChild(2);
        return name1.getType().name.equals(LANG1.SIMPLE_NAME) && name1.getLabel().equals("get") &&
                arguments1.getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) && arguments1.getChildren().size() == 1;
    }

    //the argument of Kotlin indexing_expression -> [receiver, indexing_suffix -> [[, argument, ]]]
    private static Tree indexingArgument2(Tree indexingExpression2, Constants LANG2) {
        if(indexingExpression2.getChildren().size() != 2 || !indexingExpression2.getChild(1).getType().name.equals(LANG2.INDEXING_SUFFIX))
            return null;
        Tree suffix2 = indexingExpression2.getChild(1);
        if(suffix2.getChildren().size() != 3 || !suffix2.getChild(0).getLabel().equals("[") || !suffix2.getChild(2).getLabel().equals("]"))
            return null;
        return suffix2.getChild(1);
    }

    //align Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> receiver, get, METHOD_INVOCATION_ARGUMENTS -> argument]
    //with Kotlin indexing_expression -> [receiver, indexing_suffix -> [[, argument, ]]], by flattening the Java receiver, which has no Kotlin counterpart (or deferring the flattening)
    //returns the Java receiver invocation, if it is aligned with a Kotlin property access, i.e., request.getHeaders().get("Accept-Language") -> request.headers["Accept-Language"]
    private static Tree alignGetInvocationWithIndexing(ExtendedMultiMappingStore mappingStore, Tree invocation1, Tree indexingExpression2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        mappingStore.addMapping(invocation1, indexingExpression2);
        mappingStore.addMapping(invocation1.getChild(2), indexingExpression2.getChild(1));
        Tree receiver1 = invocation1.getChild(0);
        //the receiver expression, whether or not the METHOD_INVOCATION_RECEIVER is already flattened
        boolean wrapped1 = receiver1.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER);
        Tree receiverExpression1 = wrapped1 && receiver1.getChildren().size() == 1 ? receiver1.getChild(0) : receiver1;
        Tree receiverExpression2 = indexingExpression2.getChild(0);
        Tree propertyAccessReceiver1 = null;
        if(receiverExpression1.isLeaf() && receiverExpression2.isLeaf()) {
            mappingStore.addMapping(receiverExpression1, receiverExpression2);
        }
        else if(!mappingStore.isSrcMapped(receiverExpression1) &&
                alignMethodInvocationWithPropertyAccess(mappingStore, receiverExpression1, receiverExpression2, LANG1, LANG2, deferredFlattenings)) {
            propertyAccessReceiver1 = receiverExpression1;
        }
        if(wrapped1) {
            flattenSrcChild(mappingStore, deferredFlattenings, invocation1, receiver1);
        }
        return propertyAccessReceiver1;
    }

    //the Java contains calls paired with the Kotlin in/!in checks, i.e., !c.contains(x) -> x !in c, c.contains(x) -> x in c,
    //when the names of the Java receiver and argument are found in the Kotlin right and left operand, respectively,
    //as the Kotlin collection may be cast to accept null elements, i.e., c.contains(null) -> null !in (c as List<T?>)
    private static Map<Tree, Tree> findContainsReplacedWithInOperator(Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2) {
        List<Tree> calls1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.METHOD_INVOCATION);
        if(srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION)) {
            calls1.add(0, srcStatementNode);
        }
        calls1.removeIf(call1 -> containsCallParts1(call1, LANG1) == null);
        List<Tree> checks2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.CHECK_EXPRESSION);
        if(dstStatementNode.getType().name.equals(LANG2.CHECK_EXPRESSION)) {
            checks2.add(0, dstStatementNode);
        }
        checks2.removeIf(check2 -> inOperator2(check2, LANG2) == null);
        Map<Tree, Tree> pairs = new LinkedHashMap<>();
        for(Tree call1 : calls1) {
            Tree[] parts1 = containsCallParts1(call1, LANG1);
            for(Tree check2 : checks2) {
                if(!pairs.containsValue(check2) &&
                        identifierLabels(check2.getChild(check2.getChildren().size() - 1), LANG1, LANG2).containsAll(identifierLabels(parts1[0], LANG1, LANG2)) &&
                        identifierLabels(check2.getChild(0), LANG1, LANG2).containsAll(identifierLabels(parts1[2], LANG1, LANG2))) {
                    pairs.put(call1, check2);
                    break;
                }
            }
        }
        //the Kotlin collection is a renamed variable, i.e., protocols.contains(x) -> x in protocolsCopy, when a single check has the same left operand
        for(Tree call1 : calls1) {
            if(pairs.containsKey(call1))
                continue;
            Tree[] parts1 = containsCallParts1(call1, LANG1);
            List<Tree> candidates2 = checks2.stream().filter(check2 -> !pairs.containsValue(check2) &&
                    identifierLabels(check2.getChild(0), LANG1, LANG2).equals(identifierLabels(parts1[2], LANG1, LANG2))).collect(Collectors.toList());
            if(candidates2.size() == 1) {
                pairs.put(call1, candidates2.get(0));
            }
        }
        return pairs;
    }

    //the receiver, name and arguments of Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> c, contains, METHOD_INVOCATION_ARGUMENTS -> x]
    private static Tree[] containsCallParts1(Tree call1, Constants LANG1) {
        if(call1.getChildren().size() != 3)
            return null;
        Tree receiver1 = call1.getChild(0);
        Tree name1 = call1.getChild(1);
        Tree arguments1 = call1.getChild(2);
        if(!receiver1.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER) || !name1.getType().name.equals(LANG1.SIMPLE_NAME) || !name1.getLabel().equals("contains") ||
                !arguments1.getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) || arguments1.getChildren().size() != 1)
            return null;
        return new Tree[] {receiver1, name1, arguments1};
    }

    //the operator of Kotlin check_expression -> [x, in|!in, c],
    //or check_expression -> [x, !, in, c] if the !in operator is already split by a previous mapping of the same statement (see alignContainsWithInOperator)
    private static Tree inOperator2(Tree check2, Constants LANG2) {
        int size = check2.getChildren().size();
        if(size == 4 && !splitNotOperator2(check2, LANG2))
            return null;
        if(size != 3 && size != 4)
            return null;
        Tree operator2 = check2.getChild(size - 2);
        if(operator2.getType().name.equals(LANG2.COLLECTION_CONTAINS) || operator2.getType().name.equals(LANG2.COLLECTION_NOT_CONTAINS))
            return operator2;
        return null;
    }

    private static boolean splitNotOperator2(Tree check2, Constants LANG2) {
        return check2.getChildren().size() == 4 && check2.getChild(1).getType().name.equals(LANG2.NOT_PREFIX_OPERATOR);
    }

    //the labels of the simple names in the subtree, including the names of the qualified names, i.e., [ConnectionSpec, CLEARTEXT] for ConnectionSpec.CLEARTEXT
    private static Set<String> identifierLabels(Tree t, Constants LANG1, Constants LANG2) {
        Set<String> labels = new LinkedHashSet<>();
        for(Tree node : t.preOrder()) {
            String type = node.getType().name;
            if(type.equals(LANG1.SIMPLE_NAME) || type.equals(LANG2.SIMPLE_NAME)) {
                labels.add(node.getLabel());
            }
        }
        return labels;
    }

    //align Java [PrefixExpression -> [!,] MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> c, contains, METHOD_INVOCATION_ARGUMENTS -> x]] with Kotlin check_expression -> [x, in|!in, c]
    //the negated invocation is matched with !in, and the contains name is matched with the operator, while the receiver/arguments wrappers have no Kotlin counterpart
    //the simple names of the receiver and argument, not matched by position as their order is swapped, are matched with the same names of the operands
    private static void alignContainsWithInOperator(ExtendedMultiMappingStore mappingStore, Tree call1, Tree check2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree[] parts1 = containsCallParts1(call1, LANG1);
        Tree operator2 = inOperator2(check2, LANG2);
        if(parts1 == null || operator2 == null)
            return;
        Tree prefix1 = call1.getParent();
        boolean negated1 = prefix1 != null && prefix1.getType().name.equals(LANG1.PREFIX_EXPRESSION) && prefix1.getChildren().size() == 2 &&
                prefix1.getChild(0).getLabel().equals(LANG1.NOT_PREFIX_OPERATOR);
        boolean notIn2 = operator2.getType().name.equals(LANG2.COLLECTION_NOT_CONTAINS) || splitNotOperator2(check2, LANG2);
        Tree outer1 = negated1 && notIn2 ? prefix1 : call1;
        //the invocation may be already matched as the statement, i.e., with the when_condition wrapping the in/!in check
        if(!mappingStore.isSrcMapped(outer1) && !mappingStore.isDstMapped(check2)) {
            mappingStore.addMapping(outer1, check2);
        }
        if(outer1 == prefix1 && !splitNotOperator2(check2, LANG2)) {
            //split the Kotlin !in operator into the ! and in operators, so that the ! is matched with the Java ! prefix operator, and in with the contains name
            Tree not2 = new DefaultTree(TypeSet.type(LANG2.NOT_PREFIX_OPERATOR), LANG2.NOT_PREFIX_OPERATOR);
            not2.setPos(operator2.getPos());
            not2.setLength(LANG2.NOT_PREFIX_OPERATOR.length());
            check2.insertChild(not2, check2.getChildPosition(operator2));
            not2.setParent(check2);
            operator2.setType(TypeSet.type(LANG2.COLLECTION_CONTAINS));
            operator2.setLabel(operator2.getLabel().substring(LANG2.NOT_PREFIX_OPERATOR.length()));
            operator2.setPos(operator2.getPos() + LANG2.NOT_PREFIX_OPERATOR.length());
            operator2.setLength(operator2.getLength() - LANG2.NOT_PREFIX_OPERATOR.length());
        }
        if(outer1 == prefix1 && !mappingStore.isSrcMapped(prefix1.getChild(0)) && !mappingStore.isDstMapped(check2.getChild(1))) {
            mappingStore.addMapping(prefix1.getChild(0), check2.getChild(1));
        }
        if(!mappingStore.isSrcMapped(parts1[1]) && !mappingStore.isDstMapped(operator2)) {
            mappingStore.addMapping(parts1[1], operator2);
        }
        alignOperandNames(mappingStore, parts1[0], check2.getChild(check2.getChildren().size() - 1), LANG1, LANG2);
        alignOperandNames(mappingStore, parts1[2], check2.getChild(0), LANG1, LANG2);
        flattenSrcChild(mappingStore, deferredFlattenings, call1, parts1[0]);
        flattenSrcChild(mappingStore, deferredFlattenings, call1, parts1[2]);
        if(outer1 == prefix1) {
            flattenSrcChild(mappingStore, deferredFlattenings, prefix1, call1);
        }
    }

    //the unmatched Java simple names matched with the unmatched Kotlin simple names having the same label
    private static void alignOperandNames(ExtendedMultiMappingStore mappingStore, Tree operand1, Tree operand2, Constants LANG1, Constants LANG2) {
        List<Tree> names2 = TreeUtilFunctions.findChildrenByTypeRecursively(operand2, LANG2.SIMPLE_NAME);
        if(operand2.getType().name.equals(LANG2.SIMPLE_NAME)) {
            names2.add(0, operand2);
        }
        List<Tree> names1 = TreeUtilFunctions.findChildrenByTypeRecursively(operand1, LANG1.SIMPLE_NAME);
        for(Tree name1 : names1) {
            if(mappingStore.isSrcMapped(name1))
                continue;
            for(Tree name2 : names2) {
                if(!mappingStore.isDstMapped(name2) && name2.getLabel().equals(name1.getLabel())) {
                    mappingStore.addMapping(name1, name2);
                    break;
                }
            }
        }
        //the single unmatched name on each side is a renamed variable, i.e., protocols.contains(x) -> x in protocolsCopy
        List<Tree> unmatchedNames1 = names1.stream().filter(t -> !mappingStore.isSrcMapped(t)).collect(Collectors.toList());
        List<Tree> unmatchedNames2 = names2.stream().filter(t -> !mappingStore.isDstMapped(t) && !isTypeName2(t, operand2, LANG2)).collect(Collectors.toList());
        if(unmatchedNames1.size() == 1 && unmatchedNames2.size() == 1) {
            mappingStore.addMapping(unmatchedNames1.get(0), unmatchedNames2.get(0));
        }
    }

    //the name is part of the type of a Kotlin cast, i.e., List and Interceptor in (interceptors as List<Interceptor?>)
    private static boolean isTypeName2(Tree name2, Tree operand2, Constants LANG2) {
        for(Tree parent = name2.getParent(); parent != null && parent != operand2.getParent(); parent = parent.getParent()) {
            if(parent.getType().name.equals(LANG2.AS_EXPRESSION) && parent.getChildren().size() > 0 && !parent.getChild(0).equals(name2) &&
                    !TreeUtilFunctions.findChildrenByTypeRecursively(parent.getChild(0), LANG2.SIMPLE_NAME).contains(name2))
                return true;
        }
        return false;
    }

    //the Java type literals paired with the Kotlin class literals of the same type, i.e., MockWebServer.class -> MockWebServer::class, byte[].class -> ByteArray::class,
    //X509Certificate[].class -> Array<X509Certificate>::class
    private static Map<Tree, Tree> findTypeLiteralsReplacedWithClassLiterals(Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2) {
        List<Tree> typeLiterals1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.TYPE_LITERAL);
        List<Tree> classLiterals2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.CALLABLE_REFERENCE);
        for(Tree navigation2 : TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.NAVIGATION_EXPRESSION)) {
            if(classLiteralName2(navigation2, LANG2) != null) {
                classLiterals2.add(navigation2);
            }
        }
        Map<Tree, Tree> pairs = new LinkedHashMap<>();
        for(Tree typeLiteral1 : typeLiterals1) {
            Tree name1 = typeLiteralName1(typeLiteral1, LANG1);
            if(name1 == null)
                continue;
            for(Tree classLiteral2 : classLiterals2) {
                Tree name2 = classLiteralName2(classLiteral2, LANG2);
                if(name2 != null && classLiteralTypeName2(name2, LANG2).equals(kotlinTypeName(name1, LANG1)) && !pairs.containsValue(classLiteral2)) {
                    pairs.put(typeLiteral1, classLiteral2);
                    break;
                }
            }
        }
        return pairs;
    }

    //the type of Java TypeLiteral -> SimpleType -> SimpleName, TypeLiteral -> PrimitiveType, or TypeLiteral -> ArrayType -> [PrimitiveType|SimpleType -> SimpleName, Dimension],
    //or TypeLiteral -> SimpleName if the SimpleType is already flattened by a previous mapping of the same statement
    private static Tree typeLiteralName1(Tree typeLiteral1, Constants LANG1) {
        if(typeLiteral1.getChildren().size() != 1)
            return null;
        Tree child1 = typeLiteral1.getChild(0);
        if(child1.getType().name.equals(LANG1.SIMPLE_TYPE) && child1.getChildren().size() == 1)
            child1 = child1.getChild(0);
        if(child1.getType().name.equals(LANG1.ARRAY_TYPE))
            return child1.getChildren().size() == 2 && (child1.getChild(0).getType().name.equals(LANG1.PRIMITIVE_TYPE) || isSimpleTypeWithName1(child1.getChild(0), LANG1)) ? child1 : null;
        return child1.getType().name.equals(LANG1.SIMPLE_NAME) || child1.getType().name.equals(LANG1.PRIMITIVE_TYPE) ? child1 : null;
    }

    private static boolean isSimpleTypeWithName1(Tree type1, Constants LANG1) {
        return type1.getType().name.equals(LANG1.SIMPLE_TYPE) && type1.getChildren().size() == 1 && type1.getChild(0).getType().name.equals(LANG1.SIMPLE_NAME);
    }

    //the Kotlin name of a Java type, i.e., Object -> Any, boolean -> Boolean, byte[] -> ByteArray, X509Certificate[] -> Array<X509Certificate>
    private static String kotlinTypeName(Tree type1, Constants LANG1) {
        if(type1.getType().name.equals(LANG1.ARRAY_TYPE)) {
            Tree elementType1 = type1.getChild(0);
            if(isSimpleTypeWithName1(elementType1, LANG1))
                return "Array<" + kotlinTypeName(elementType1.getChild(0), LANG1) + ">";
            return kotlinTypeName(elementType1, LANG1) + "Array";
        }
        String name1 = type1.getLabel();
        if(type1.getType().name.equals(LANG1.PRIMITIVE_TYPE))
            return Character.toUpperCase(name1.charAt(0)) + name1.substring(1);
        return name1.equals("Object") ? "Any" : name1;
    }

    //the type name of Kotlin callable_reference -> [type_identifier, ::, class],
    //or the array type of navigation_expression -> [call_expression -> [Array, call_suffix -> type_arguments -> type_projection -> user_type -> type_identifier], navigation_suffix -> [::, class]]
    private static Tree classLiteralName2(Tree classLiteral2, Constants LANG2) {
        if(classLiteral2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION)) {
            if(classLiteral2.getChildren().size() != 2 || !classLiteral2.getChild(1).getType().name.equals(LANG2.NAVIGATION_SUFFIX))
                return null;
            Tree keyword2 = TreeUtilFunctions.findChildByType(classLiteral2.getChild(1), LANG2.TYPE_DECLARATION_KIND);
            if(keyword2 == null || !keyword2.getLabel().equals("class"))
                return null;
            Tree array2 = classLiteral2.getChild(0);
            return arrayElementType2(array2, LANG2) != null ? array2 : null;
        }
        Tree keyword2 = TreeUtilFunctions.findChildByType(classLiteral2, LANG2.TYPE_DECLARATION_KIND);
        if(keyword2 == null || !keyword2.getLabel().equals("class"))
            return null;
        return TreeUtilFunctions.findChildByType(classLiteral2, LANG2.TYPE_IDENTIFIER);
    }

    //the element type of Kotlin call_expression -> [Array, call_suffix -> type_arguments -> type_projection -> user_type -> type_identifier],
    //or call_expression -> [Array, user_type -> type_identifier] if the wrappers are already flattened by a previous mapping of the same statement
    private static Tree arrayElementType2(Tree array2, Constants LANG2) {
        if(!array2.getType().name.equals(LANG2.METHOD_INVOCATION) || array2.getChildren().size() != 2 || !array2.getChild(0).getLabel().equals("Array"))
            return null;
        Tree node2 = array2.getChild(1);
        for(String type : List.of(LANG2.CALL_SUFFIX, LANG2.TYPE_ARGUMENTS, LANG2.TYPE_PROJECTION)) {
            if(node2.getType().name.equals(type) && node2.getChildren().size() == 1)
                node2 = node2.getChild(0);
        }
        return node2.getType().name.equals(LANG2.USER_TYPE) && node2.getChildren().size() == 1 && node2.getChild(0).getType().name.equals(LANG2.TYPE_IDENTIFIER) ? node2 : null;
    }

    //the Kotlin name of the type of a class literal, i.e., X509Certificate, Array<X509Certificate>
    private static String classLiteralTypeName2(Tree name2, Constants LANG2) {
        Tree elementType2 = arrayElementType2(name2, LANG2);
        if(elementType2 != null)
            return "Array<" + elementType2.getChild(0).getLabel() + ">";
        return name2.getLabel();
    }

    //the java name of Kotlin navigation_expression -> [callable_reference, navigation_suffix -> java|javaPrimitiveType]
    private static Tree classLiteralJavaName2(Tree classLiteral2, Constants LANG2) {
        Tree parent2 = classLiteral2.getParent();
        if(parent2 == null || !parent2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) || parent2.getChildren().size() != 2 || parent2.getChild(0) != classLiteral2)
            return null;
        Tree suffix2 = parent2.getChild(1);
        if(!suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) || suffix2.getChildren().size() != 1 || !(suffix2.getChild(0).getLabel().equals("java") || suffix2.getChild(0).getLabel().equals("javaPrimitiveType")))
            return null;
        return suffix2.getChild(0);
    }

    //align Kotlin callable_reference -> type_identifier with Java TypeLiteral -> SimpleType -> SimpleName, as Kotlin has no SimpleType wrapper
    //Java X.class corresponds to Kotlin X::class.java (or X::class.javaPrimitiveType for primitive types),
    //so that a Java invocation receiver X.class is aligned with the Kotlin navigation_expression X::class.java
    private static void alignTypeLiteralWithClassLiteral(ExtendedMultiMappingStore mappingStore, Tree typeLiteral1, Tree classLiteral2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree name1 = typeLiteralName1(typeLiteral1, LANG1);
        Tree name2 = classLiteralName2(classLiteral2, LANG2);
        mappingStore.addMapping(typeLiteral1, classLiteral2);
        mappingStore.addMapping(name1, name2);
        Tree elementType2 = arrayElementType2(name2, LANG2);
        if(elementType2 != null) {
            //align Kotlin Array<X> -> [Array, user_type -> type_identifier] with Java ArrayType -> [SimpleType -> SimpleName, Dimension], as Kotlin has the type arguments wrappers
            Tree elementType1 = name1.getChild(0);
            mappingStore.addMapping(elementType1, elementType2);
            mappingStore.addMapping(elementType1.getChild(0), elementType2.getChild(0));
            mappingStore.addMapping(name1.getChild(1), name2.getChild(0));
            //flatten type_projection, type_arguments and call_suffix, innermost first, so that each is still a child of its parent
            Tree wrapper2 = elementType2;
            while(wrapper2.getParent() != name2) {
                Tree parent2 = wrapper2.getParent();
                if(wrapper2 != elementType2)
                    flattenDstChildKeepingMappings(deferredFlattenings, parent2, wrapper2);
                wrapper2 = parent2;
            }
            if(wrapper2 != elementType2)
                flattenDstChildKeepingMappings(deferredFlattenings, name2, wrapper2);
        }
        Tree type1 = typeLiteral1.getChild(0);
        if(type1.getType().name.equals(LANG1.SIMPLE_TYPE)) {
            flattenSrcChildKeepingMappings(deferredFlattenings, typeLiteral1, type1);
        }
        Tree receiver1 = typeLiteral1.getParent();
        if(classLiteralJavaName2(classLiteral2, LANG2) != null && receiver1 != null && receiver1.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER)) {
            Tree receiver2 = classLiteral2.getParent();
            mappingStore.addMapping(receiver1, receiver2);
            //the Java getter call is replaced with the Kotlin property access, i.e., MockWebServer.class.getName() -> MockWebServer::class.java.name
            Tree invocation1 = receiver1.getParent();
            Tree property2 = receiver2.getParent();
            if(invocation1 != null && invocation1.getType().name.equals(LANG1.METHOD_INVOCATION) &&
                    property2 != null && property2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) && property2.getChild(0) == receiver2 &&
                    (property2.getParent() == null || !property2.getParent().getType().name.equals(LANG2.METHOD_INVOCATION))) {
                mappingStore.addMapping(invocation1, property2);
                //align [receiver, navigation_suffix -> name] with Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER, name], as in alignFieldAccess
                Tree suffix2 = property2.getChild(property2.getChildren().size() - 1);
                if(suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX)) {
                    flattenDstChildKeepingMappings(deferredFlattenings, property2, suffix2);
                }
            }
        }
    }

    //the Java length/size comparisons with zero paired with the Kotlin isEmpty/isNotEmpty calls, i.e., request.length() == 0 -> request.isEmpty()
    private static Map<Tree, Tree> findLengthComparisonsReplacedWithIsEmpty(Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2) {
        List<Tree> infix1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.INFIX_EXPRESSION);
        if(srcStatementNode.getType().name.equals(LANG1.INFIX_EXPRESSION)) {
            infix1.add(0, srcStatementNode);
        }
        List<Tree> calls2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.METHOD_INVOCATION);
        if(dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            calls2.add(0, dstStatementNode);
        }
        Map<Tree, Tree> pairs = new LinkedHashMap<>();
        for(Tree comparison1 : infix1) {
            if(lengthComparisonName1(comparison1, LANG1) == null)
                continue;
            String operator1 = comparison1.getChild(comparison1.getChildren().size() - 2).getLabel();
            for(Tree call2 : calls2) {
                Tree name2 = isEmptyCallName2(call2, LANG2);
                if(name2 != null && !pairs.containsValue(call2) &&
                        ((operator1.equals("==") && name2.getLabel().equals("isEmpty")) || ((operator1.equals("!=") || operator1.equals(">")) && name2.getLabel().equals("isNotEmpty")))) {
                    pairs.put(comparison1, call2);
                    break;
                }
            }
        }
        return pairs;
    }

    //the length/size name of Java InfixExpression -> [MethodInvocation -> [METHOD_INVOCATION_RECEIVER, length], ==|!=|>, 0],
    //or InfixExpression -> [METHOD_INVOCATION_RECEIVER, length, ==|!=|>, 0] if the invocation is already flattened by a previous mapping of the same statement
    private static Tree lengthComparisonName1(Tree comparison1, Constants LANG1) {
        if(!comparison1.getType().name.equals(LANG1.INFIX_EXPRESSION))
            return null;
        List<Tree> children1 = comparison1.getChildren();
        Tree zero1 = children1.get(children1.size() - 1);
        Tree operator1 = children1.size() > 1 ? children1.get(children1.size() - 2) : null;
        if(!zero1.getType().name.equals(LANG1.NUMBER_LITERAL) || !zero1.getLabel().equals("0") || operator1 == null ||
                !operator1.getType().name.equals(LANG1.INFIX_EXPRESSION_OPERATOR))
            return null;
        List<Tree> invocationChildren1 = null;
        if(children1.size() == 3 && children1.get(0).getType().name.equals(LANG1.METHOD_INVOCATION)) {
            invocationChildren1 = children1.get(0).getChildren();
        }
        else if(children1.size() == 4) {
            invocationChildren1 = children1.subList(0, 2);
        }
        if(invocationChildren1 == null || invocationChildren1.size() != 2 || !invocationChildren1.get(0).getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER))
            return null;
        Tree name1 = invocationChildren1.get(1);
        if(name1.getType().name.equals(LANG1.SIMPLE_NAME) && (name1.getLabel().equals("length") || name1.getLabel().equals("size")))
            return name1;
        return null;
    }

    //the isEmpty/isNotEmpty name of Kotlin call_expression -> [navigation_expression -> [receiver, navigation_suffix -> name], call_suffix -> value_arguments],
    //or call_expression -> [navigation_expression -> receiver, name] if the call is already aligned by a previous mapping of the same statement
    private static Tree isEmptyCallName2(Tree call2, Constants LANG2) {
        Tree name2 = callWithoutArgumentsName2(call2, LANG2);
        if(name2 == null || !(name2.getLabel().equals("isEmpty") || name2.getLabel().equals("isNotEmpty")))
            return null;
        return name2;
    }

    //the name of Kotlin call_expression -> [navigation_expression -> [receiver, navigation_suffix -> name], call_suffix -> value_arguments] without arguments,
    //or call_expression -> [navigation_expression -> receiver, name] if the call is already aligned by a previous mapping of the same statement
    private static Tree callWithoutArgumentsName2(Tree call2, Constants LANG2) {
        if(!call2.getType().name.equals(LANG2.METHOD_INVOCATION) || call2.getChildren().isEmpty() || !call2.getChild(0).getType().name.equals(LANG2.NAVIGATION_EXPRESSION))
            return null;
        Tree name2 = null;
        Tree navigation2 = call2.getChild(0);
        Tree suffix2 = navigation2.getChild(navigation2.getChildren().size() - 1);
        if(navigation2.getChildren().size() == 2 && suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) && suffix2.getChildren().size() == 1) {
            name2 = suffix2.getChild(0);
        }
        else if(navigation2.getChildren().size() == 1 && call2.getChildren().size() > 1) {
            name2 = call2.getChild(1);
        }
        if(name2 == null || !name2.getType().name.equals(LANG2.SIMPLE_NAME))
            return null;
        Tree callSuffix2 = TreeUtilFunctions.findChildByType(call2, LANG2.CALL_SUFFIX);
        if(callSuffix2 != null) {
            Tree valueArguments2 = TreeUtilFunctions.findChildByType(callSuffix2, LANG2.METHOD_INVOCATION_ARGUMENTS);
            if(callSuffix2.getChildren().size() != 1 || valueArguments2 == null || !valueArguments2.getChildren().isEmpty())
                return null;
        }
        return name2;
    }

    //the Java static calls paired with the Kotlin extension calls having the Java argument as receiver, i.e., Okio.buffer(stream.getSink()) -> stream.getSink().buffer()
    private static Map<Tree, Tree> findStaticCallsReplacedWithExtensionCalls(Tree srcStatementNode, Tree dstStatementNode, List<Tree> simpleNames2, Constants LANG1, Constants LANG2) {
        List<Tree> invocations1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.METHOD_INVOCATION);
        if(srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION)) {
            invocations1.add(0, srcStatementNode);
        }
        List<Tree> calls2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.METHOD_INVOCATION);
        if(dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            calls2.add(0, dstStatementNode);
        }
        Map<Tree, Tree> pairs = new LinkedHashMap<>();
        for(Tree invocation1 : invocations1) {
            Tree type1 = staticCallTypeName1(invocation1, LANG1);
            //the Kotlin statement has no reference to the type of the static call
            if(type1 == null || simpleNames2.stream().anyMatch(t -> t.getLabel().equals(type1.getLabel())))
                continue;
            String name1 = invocation1.getChild(1).getLabel();
            for(Tree call2 : calls2) {
                Tree name2 = callWithoutArgumentsName2(call2, LANG2);
                if(name2 != null && name2.getLabel().equals(name1) && !pairs.containsValue(call2)) {
                    pairs.put(invocation1, call2);
                    break;
                }
            }
        }
        return pairs;
    }

    //the type name of Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> Type, name, METHOD_INVOCATION_ARGUMENTS -> argument], i.e., Okio in Okio.buffer(x)
    private static Tree staticCallTypeName1(Tree invocation1, Constants LANG1) {
        if(!invocation1.getType().name.equals(LANG1.METHOD_INVOCATION) || invocation1.getChildren().size() != 3)
            return null;
        Tree receiver1 = invocation1.getChild(0);
        Tree name1 = invocation1.getChild(1);
        Tree arguments1 = invocation1.getChild(2);
        if(!receiver1.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER) || receiver1.getChildren().size() != 1 || !name1.getType().name.equals(LANG1.SIMPLE_NAME) ||
                !arguments1.getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) || arguments1.getChildren().size() != 1)
            return null;
        Tree type1 = receiver1.getChild(0);
        if(!type1.getType().name.equals(LANG1.SIMPLE_NAME) || type1.getLabel().isEmpty() || !Character.isUpperCase(type1.getLabel().charAt(0)))
            return null;
        return type1;
    }

    //align Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> Type, name, METHOD_INVOCATION_ARGUMENTS -> x] with Kotlin call_expression -> [navigation_expression -> x, name],
    //by moving the Kotlin name out of the navigation_suffix and removing the empty value_arguments (or deferring the removal), i.e., Okio.buffer(stream.getSink()) -> stream.getSink().buffer()
    //the Java arguments wrap the Kotlin receiver, while the Java type has no Kotlin counterpart
    private static void alignStaticCallWithExtensionCall(ExtendedMultiMappingStore mappingStore, Tree invocation1, Tree call2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree name2 = callWithoutArgumentsName2(call2, LANG2);
        Tree navigation2 = call2.getChild(0);
        if(navigation2.getChildren().size() == 2) {
            Tree suffix2 = navigation2.getChild(1);
            navigation2.getChildren().remove(suffix2);
            call2.getChildren().addAll(1, suffix2.getChildren());
            for(Tree t : suffix2.getChildren())
                t.setParent(call2);
        }
        alignCallSuffix(mappingStore, invocation1, call2, false, LANG2, deferredFlattenings);
        mappingStore.addMapping(invocation1, call2);
        mappingStore.addMapping(invocation1.getChild(1), name2);
        mappingStore.addMapping(invocation1.getChild(2), navigation2);
    }

    //align Java InfixExpression -> [MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> x, length], ==, 0] with Kotlin call_expression -> [navigation_expression -> x, isEmpty],
    //by flattening the Java invocation, which has no Kotlin counterpart (or deferring the flattening)
    private static void alignLengthComparisonWithIsEmpty(ExtendedMultiMappingStore mappingStore, Tree comparison1, Tree call2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        mappingStore.addMapping(comparison1, call2);
        Tree invocation1 = comparison1.getChild(0);
        if(invocation1.getType().name.equals(LANG1.METHOD_INVOCATION)) {
            alignMethodInvocation(mappingStore, invocation1, call2, LANG1, LANG2, deferredFlattenings);
            flattenSrcChild(mappingStore, deferredFlattenings, comparison1, invocation1);
        }
        else {
            //the invocation is already flattened by a previous mapping of the same statement
            mappingStore.addMapping(invocation1, call2.getChild(0));
        }
    }

    private static boolean isMappedTo(ExtendedMultiMappingStore mappingStore, Tree src, Tree dst) {
        return mappingStore.getDsts(src) != null && mappingStore.getDsts(src).contains(dst);
    }

    //the Kotlin name of a call_expression -> [navigation_expression -> [receiver, navigation_suffix -> name], call_suffix -> value_arguments -> value_argument -> [ignoreCase, =, value]]
    private static boolean hasIgnoreCaseArgument(Tree name2, Constants LANG2) {
        Tree call2 = name2.getParent();
        while(call2 != null && !call2.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            call2 = call2.getParent();
        }
        if(call2 == null)
            return false;
        Tree callSuffix2 = TreeUtilFunctions.findChildByType(call2, LANG2.CALL_SUFFIX);
        Tree valueArguments2 = TreeUtilFunctions.findChildByType(callSuffix2 != null ? callSuffix2 : call2, LANG2.METHOD_INVOCATION_ARGUMENTS);
        if(valueArguments2 == null)
            return false;
        for(Tree valueArgument2 : valueArguments2.getChildren()) {
            if(valueArgument2.getType().name.equals(LANG2.VALUE_ARGUMENT) && valueArgument2.getChildren().size() > 1 && valueArgument2.getChild(0).getLabel().equals("ignoreCase"))
                return true;
        }
        return false;
    }

    //the number of arguments of the Kotlin call_expression -> [..., call_suffix -> value_arguments], or call_expression -> [..., value_arguments] if the call_suffix is already flattened
    private static int argumentCount2(Tree call2, Constants LANG2) {
        Tree callSuffix2 = TreeUtilFunctions.findChildByType(call2, LANG2.CALL_SUFFIX);
        Tree valueArguments2 = TreeUtilFunctions.findChildByType(callSuffix2 != null ? callSuffix2 : call2, LANG2.METHOD_INVOCATION_ARGUMENTS);
        return valueArguments2 != null ? valueArguments2.getChildren().size() : 0;
    }

    //the index of the first occurrence of the name not used yet, which becomes used
    private static int nextUnusedIndexOf(List<String> names, String name, Set<Integer> used) {
        for(int i=0; i<names.size(); i++) {
            if(!used.contains(i) && names.get(i).equals(name)) {
                used.add(i);
                return i;
            }
        }
        return -1;
    }

    private static boolean nameCompliance(List<Tree> children1, List<Tree> children2, Constants LANG1, Constants LANG2) {
        List<String> callNames1 = new ArrayList<>();
        for(Tree child1 : children1) {
            if(child1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION)) {
                Tree type = child1.getChildren().size() > 0 ? child1.getChild(0) : null;
                if(type != null && type.getType().name.equals(LANG1.PARAMETERIZED_TYPE) && type.getChildren().size() > 0) {
                    type = type.getChild(0);
                }
                if(type != null && type.getType().name.equals(LANG1.SIMPLE_TYPE) && type.getChildren().size() > 0) {
                    //the last name of a qualified type, as the name of the Kotlin navigation suffix, i.e., Builder in new Response.Builder() -> Response.Builder()
                    List<Tree> typeNames1 = qualifiedNameParts(type.getChild(0), LANG1);
                    callNames1.add(typeNames1.get(typeNames1.size() - 1).getLabel());
                }
            }
            else {
                Tree simpleName = TreeUtilFunctions.findChildByType(child1, LANG1.SIMPLE_NAME);
                if(simpleName != null) {
                    callNames1.add(simpleName.getLabel());
                }
            }
        }
        List<String> callNames2 = new ArrayList<>();
        //the Kotlin calls of callNames2, at the same positions
        List<Tree> namedCalls2 = new ArrayList<>();
        List<Tree> toBeRemoved2 = new ArrayList<>();
        for(Tree child2 : children2) {
            Tree receiver2 = TreeUtilFunctions.findChildByType(child2, LANG2.NAVIGATION_EXPRESSION);
            if(receiver2 != null) {
                Tree navigationSuffix2 = TreeUtilFunctions.findChildByType(receiver2, LANG2.NAVIGATION_SUFFIX);
                if(navigationSuffix2 != null) {
                    Tree simpleName = TreeUtilFunctions.findChildByType(navigationSuffix2, LANG2.SIMPLE_NAME);
                    if(simpleName.getChildren().size() > 0)
                        callNames2.add(simpleName.getChild(0).getLabel());
                    else
                        callNames2.add(simpleName.getLabel());
                    namedCalls2.add(child2);
                }
                else if(receiver2.getLabel() != null){
                    callNames2.add(receiver2.getLabel());
                    namedCalls2.add(child2);
                }
            }
            else {
                Tree simpleName = TreeUtilFunctions.findChildByType(child2, LANG2.SIMPLE_NAME);
                if(simpleName != null) {
                    callNames2.add(simpleName.getLabel());
                    namedCalls2.add(child2);
                }
                else {
                    toBeRemoved2.add(child2);
                }
            }
        }
        //import okhttp3.internal.tryExecute
        //tryExecute in an internal okhttp Kotlin function
        Map<String, String> synonyms = Map.of("url", "toUrl", "getBytes", "toByteArray", "asList", "listOf", "get", "toHttpUrl", "min", "minOf", "execute", "tryExecute", "toArray", "toTypedArray");
        if(callNames1.size() <= callNames2.size()) {
            int matches = 0;
            for(int i=0; i<callNames1.size(); i++) {
                String s1 = callNames1.get(i);
                String s2 = callNames2.get(i);
                if(s1.equals(s2) || s1.contains("." + s2)) {
                    matches++;
                }
                else if(s1.equals("isEmpty") && s2.equals("isNotEmpty")) {
                    matches++;
                }
                else if(synonyms.containsKey(s1) && synonyms.get(s1).equals(s2)) {
                    matches++;
                }
                else if(s1.equals("equalsIgnoreCase") && s2.equals("equals")) {
                    //i.e., s.equalsIgnoreCase(x) -> s.equals(x, ignoreCase = true)
                    if(argumentCount2(namedCalls2.get(i), LANG2) == 2)
                        matches++;
                }
                else if(s1.startsWith(s2) || s2.startsWith(s1)) {
                    matches++;
                }
            }
            if(matches == callNames1.size()) {
                children2.removeAll(toBeRemoved2);
                return true;
            }
        }
        else if(callNames2.size() < callNames1.size()) {
            int matches = 0;
            for(int i=0; i<callNames2.size(); i++) {
                String s1 = callNames1.get(i);
                String s2 = callNames2.get(i);
                if(s1.equals(s2) || s1.contains("." + s2)) {
                    matches++;
                }
                else if(s1.equals("isEmpty") && s2.equals("isNotEmpty")) {
                    matches++;
                }
                else if(synonyms.containsKey(s1) && synonyms.get(s1).equals(s2)) {
                    matches++;
                }
                else if(s1.equals("equalsIgnoreCase") && s2.equals("equals")) {
                    //i.e., s.equalsIgnoreCase(x) -> s.equals(x, ignoreCase = true)
                    if(argumentCount2(namedCalls2.get(i), LANG2) == 2)
                        matches++;
                }
                else if(s1.startsWith(s2) || s2.startsWith(s1)) {
                    matches++;
                }
            }
            if(matches == callNames2.size()) {
                return true;
            }
        }
        List<String> callNamesReplacedWithSynonyms2 = new ArrayList<>();
        for(String callName2 : callNames2) {
            if(synonyms.containsValue(callName2)) {
                Optional<String> key = synonyms.entrySet().stream()
                        .filter(entry -> callName2.equals(entry.getValue()))
                        .map(Map.Entry::getKey)
                        .findFirst();
                if(key.isPresent()) {
                    callNamesReplacedWithSynonyms2.add(key.get());
                }
            }
            else {
                callNamesReplacedWithSynonyms2.add(callName2);
            }
        }
        if(callNames1.size() > callNames2.size() && callNames1.containsAll(callNamesReplacedWithSynonyms2)) {
            //sort callNames1 based on callNames2, each child of children1 is used at most once, i.e., the second exhausted in !source.getBuffer().exhausted() || !sink.buffer().exhausted()
            List<Tree> newChildren1 = new ArrayList<>();
            Set<Integer> used1 = new LinkedHashSet<>();
            for(String s : callNamesReplacedWithSynonyms2) {
                int index = nextUnusedIndexOf(callNames1, s, used1);
                if(index != -1) {
                    newChildren1.add(children1.get(index));
                }
            }
            for(int i=0; i<children1.size(); i++) {
                if(!used1.contains(i)) {
                    newChildren1.add(children1.get(i));
                }
            }
            children1.clear();
            children1.addAll(newChildren1);
            return true;
        }
        else if(callNames2.size() > callNames1.size() && (callNames2.containsAll(callNames1) || callNamesReplacedWithSynonyms2.containsAll(callNames1))) {
            //sort callNames2 based on callNames1, each child of children2 is used at most once
            List<Tree> newChildren2 = new ArrayList<>();
            Set<Integer> used2 = new LinkedHashSet<>();
            for(String s : callNames1) {
                int index = nextUnusedIndexOf(callNames2, s, used2);
                if(index == -1)
                    index = nextUnusedIndexOf(callNamesReplacedWithSynonyms2, s, used2);
                if(index != -1) {
                    newChildren2.add(children2.get(index));
                }
            }
            for(int i=0; i<children2.size(); i++) {
                if(!used2.contains(i)) {
                    newChildren2.add(children2.get(i));
                }
            }
            children2.clear();
            children2.addAll(newChildren2);
            return true;
        }
        return false;
    }

    //align Java builder chain MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> MethodInvocation -> [... -> ClassInstanceCreation -> SimpleType -> QualifiedName X.Builder], a, METHOD_INVOCATION_ARGUMENTS -> arg], build]
    //with Kotlin constructor call call_expression -> [X, call_suffix -> value_arguments -> value_argument -> [a, =, arg]], i.e., new X.Builder().a(1).build() -> X(a = 1)
    //the mapped Java and Kotlin nodes are added to builderNodes1 and builderNodes2, so that they are excluded from the matching of simple names and invocations by position
    private static void alignBuilderWithNamedArguments(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2,
            List<Tree> builderNodes1, List<Tree> builderNodes2) {
        for(Tree build1 : srcStatementNode.preOrder()) {
            if(!build1.getType().name.equals(LANG1.METHOD_INVOCATION) || builderNodes1.contains(build1))
                continue;
            Tree buildName1 = TreeUtilFunctions.findChildByType(build1, LANG1.SIMPLE_NAME);
            if(buildName1 == null || !buildName1.getLabel().equals("build") || TreeUtilFunctions.findChildByType(build1, LANG1.METHOD_INVOCATION_ARGUMENTS) != null)
                continue;
            //the chained calls between the builder creation and build()
            List<Tree> chain1 = new ArrayList<>();
            Tree creation1 = null;
            Tree current1 = build1;
            while(true) {
                Tree receiver1 = TreeUtilFunctions.findChildByType(current1, LANG1.METHOD_INVOCATION_RECEIVER);
                if(receiver1 == null || receiver1.getChildren().size() != 1)
                    break;
                Tree inner1 = receiver1.getChild(0);
                if(inner1.getType().name.equals(LANG1.METHOD_INVOCATION)) {
                    chain1.add(inner1);
                    current1 = inner1;
                }
                else {
                    if(inner1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION))
                        creation1 = inner1;
                    break;
                }
            }
            if(creation1 == null || chain1.isEmpty() || creation1.getChildren().isEmpty())
                continue;
            Tree type1 = creation1.getChild(0);
            if(!type1.getType().name.equals(LANG1.SIMPLE_TYPE) || type1.getChildren().size() != 1 || !type1.getChild(0).getType().name.equals(LANG1.QUALIFIED_NAME))
                continue;
            List<Tree> typeParts1 = qualifiedNameParts(type1.getChild(0), LANG1);
            String qualifiedType = typeParts1.stream().map(Tree::getLabel).collect(Collectors.joining("."));
            if(!qualifiedType.endsWith(".Builder"))
                continue;
            //the name of the built class, i.e., X in X.Builder
            Tree className1 = typeParts1.get(typeParts1.size() - 2);
            String builtType = qualifiedType.substring(0, qualifiedType.length() - ".Builder".length());
            String className = builtType.substring(builtType.lastIndexOf('.') + 1);
            Map<String, Tree> chainByName1 = new LinkedHashMap<>();
            for(Tree call1 : chain1) {
                Tree name1 = TreeUtilFunctions.findChildByType(call1, LANG1.SIMPLE_NAME);
                Tree arguments1 = TreeUtilFunctions.findChildByType(call1, LANG1.METHOD_INVOCATION_ARGUMENTS);
                if(name1 != null && arguments1 != null && arguments1.getChildren().size() == 1)
                    chainByName1.putIfAbsent(name1.getLabel(), call1);
            }
            for(Tree call2 : dstStatementNode.preOrder()) {
                if(!call2.getType().name.equals(LANG2.METHOD_INVOCATION) || call2.getChildren().isEmpty() || builderNodes2.contains(call2))
                    continue;
                Tree name2 = call2.getChild(0);
                if(!name2.getType().name.equals(LANG2.SIMPLE_NAME) || !name2.getLabel().equals(className))
                    continue;
                Tree callSuffix2 = TreeUtilFunctions.findChildByType(call2, LANG2.CALL_SUFFIX);
                Tree valueArguments2 = TreeUtilFunctions.findChildByType(callSuffix2 != null ? callSuffix2 : call2, LANG2.METHOD_INVOCATION_ARGUMENTS);
                if(valueArguments2 == null || valueArguments2.getChildren().isEmpty())
                    continue;
                //all arguments are named, and each name corresponds to a call of the builder chain
                boolean allNamed = true;
                for(Tree valueArgument2 : valueArguments2.getChildren()) {
                    if(!isNamedArgument(valueArgument2, LANG2) || !chainByName1.containsKey(valueArgument2.getChild(0).getLabel())) {
                        allNamed = false;
                        break;
                    }
                }
                if(!allNamed)
                    continue;
                mappingStore.addMapping(build1, call2);
                mappingStore.addMapping(className1, name2);
                for(Tree valueArgument2 : valueArguments2.getChildren()) {
                    Tree call1 = chainByName1.get(valueArgument2.getChild(0).getLabel());
                    Tree argument1 = TreeUtilFunctions.findChildByType(call1, LANG1.METHOD_INVOCATION_ARGUMENTS).getChild(0);
                    Tree argument2 = valueArgument2.getChild(2);
                    mappingStore.addMapping(call1, valueArgument2);
                    mappingStore.addMapping(TreeUtilFunctions.findChildByType(call1, LANG1.SIMPLE_NAME), valueArgument2.getChild(0));
                    mappingStore.addMapping(argument1, argument2);
                    //the simple names of the argument with identical labels
                    List<Tree> argumentNames2 = TreeUtilFunctions.findChildrenByTypeRecursively(argument2, LANG2.SIMPLE_NAME);
                    for(Tree argumentName1 : TreeUtilFunctions.findChildrenByTypeRecursively(argument1, LANG1.SIMPLE_NAME)) {
                        for(Tree argumentName2 : argumentNames2) {
                            if(argumentName1.getLabel().equals(argumentName2.getLabel()) && !mappingStore.isDstMapped(argumentName2)) {
                                mappingStore.addMapping(argumentName1, argumentName2);
                                break;
                            }
                        }
                    }
                }
                builderNodes1.add(build1);
                builderNodes1.addAll(chain1);
                builderNodes1.add(creation1);
                builderNodes1.addAll(TreeUtilFunctions.findChildrenByTypeRecursively(build1, LANG1.SIMPLE_NAME, LANG1.METHOD_INVOCATION, LANG1.CLASS_INSTANCE_CREATION));
                builderNodes2.add(call2);
                builderNodes2.addAll(TreeUtilFunctions.findChildrenByTypeRecursively(call2, LANG2.SIMPLE_NAME, LANG2.METHOD_INVOCATION));
                break;
            }
        }
    }

    //Kotlin value_argument -> [simple_identifier, =, expression]
    private static boolean isNamedArgument(Tree valueArgument2, Constants LANG2) {
        return valueArgument2.getType().name.equals(LANG2.VALUE_ARGUMENT) && valueArgument2.getChildren().size() == 3 &&
                valueArgument2.getChild(0).getType().name.equals(LANG2.SIMPLE_NAME) &&
                valueArgument2.getChild(1).getType().name.equals(LANG2.AFFECTATION_OPERATOR);
    }

    private static void removeFromParent(List<Tree> children, List<Tree> anonymousList, String astType) {
        for(Tree anonymous : anonymousList) {
            List<Tree> anonymousChildren = TreeUtilFunctions.findChildrenByTypeRecursively(anonymous, astType);
            children.removeAll(anonymousChildren);
        }
    }

    //the Java ReturnStatement|ExpressionStatement -> expression is already flattened, when aligned with the Kotlin function_body -> [=, expression] of a previous mapping,
    //so the statement corresponds to the Kotlin expression, i.e., return originalRequest.url().host(); -> = originalRequest.url().host()
    //or ((QueueDispatcher) dispatcher).enqueueResponse(response.clone()); -> = (dispatcher as QueueDispatcher).enqueueResponse(response.clone())
    private static boolean isFlattenedExpressionBody(Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2) {
        boolean statement1 = srcStatementNode.getType().name.equals(LANG1.RETURN_STATEMENT) || srcStatementNode.getType().name.equals(LANG1.EXPRESSION_STATEMENT);
        if(!statement1 || srcStatementNode.getChildren().isEmpty())
            return false;
        if(dstStatementNode.getParent() == null || !dstStatementNode.getParent().getType().name.equals(LANG2.FUNCTION_BODY) ||
                TreeUtilFunctions.findChildByType(dstStatementNode.getParent(), LANG2.AFFECTATION_OPERATOR) == null)
            return false;
        Tree expression1 = srcStatementNode.getChild(0);
        boolean invocation1 = expression1.getType().name.equals(LANG1.METHOD_INVOCATION) || expression1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION);
        return srcStatementNode.getChildren().size() > 1 || !invocation1;
    }

    //the receivers of the Java invocations, which are called without receiver in Kotlin, i.e., the class name of a static method moved to a companion object
    //the Java parseLong invocations, i.e., Long.parseLong(x), when the Kotlin statement has no parseLong call
    private static List<Tree> findParseLongInvocationsOnlyInJava(Tree srcStatementNode, List<Tree> simpleNames2, Constants LANG1) {
        if(simpleNames2.stream().anyMatch(t -> t.getLabel().equals("parseLong")))
            return Collections.emptyList();
        List<Tree> invocations1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.METHOD_INVOCATION);
        if(srcStatementNode.getType().name.equals(LANG1.METHOD_INVOCATION)) {
            invocations1.add(0, srcStatementNode);
        }
        List<Tree> parseLongInvocations1 = new ArrayList<>();
        for(Tree invocation1 : invocations1) {
            Tree name1 = TreeUtilFunctions.findChildByType(invocation1, LANG1.SIMPLE_NAME);
            if(name1 != null && name1.getLabel().equals("parseLong")) {
                parseLongInvocations1.add(invocation1);
            }
        }
        return parseLongInvocations1;
    }

    private static List<Tree> droppedReceivers(List<Tree> inv1, List<Tree> inv2, Constants LANG1, Constants LANG2) {
        List<Tree> receivers1 = new ArrayList<>();
        for(Tree invocation1 : inv1) {
            Tree receiver1 = TreeUtilFunctions.findChildByType(invocation1, LANG1.METHOD_INVOCATION_RECEIVER);
            Tree name1 = TreeUtilFunctions.findChildByType(invocation1, LANG1.SIMPLE_NAME);
            if(receiver1 == null || name1 == null)
                continue;
            boolean callWithoutReceiver2 = false;
            boolean callWithReceiver2 = false;
            for(Tree invocation2 : inv2) {
                Tree name2 = TreeUtilFunctions.findChildByType(invocation2, LANG2.SIMPLE_NAME);
                Tree navigation2 = TreeUtilFunctions.findChildByType(invocation2, LANG2.NAVIGATION_EXPRESSION);
                if(navigation2 == null && name2 != null && name2.getLabel().equals(name1.getLabel())) {
                    callWithoutReceiver2 = true;
                }
                else if(navigation2 != null && navigation2.getChildren().size() > 0) {
                    Tree last2 = navigation2.getChild(navigation2.getChildren().size() - 1);
                    if(last2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) && last2.getChildren().size() > 0 && last2.getChild(0).getLabel().equals(name1.getLabel())) {
                        callWithReceiver2 = true;
                    }
                }
            }
            //skip if the Kotlin statement has also a call with receiver to the same method
            if(callWithoutReceiver2 && !callWithReceiver2) {
                receivers1.add(receiver1);
            }
        }
        return receivers1;
    }

    //align Kotlin if_expression -> [condition, body, control_structure_body -> if_expression] with Java IfStatement -> [condition, Block, IfStatement] of an else-if
    //returns the nested if_expression, after flattening the control_structure_body, which has no Java counterpart (or deferring the flattening)
    public static Tree handleElseIfMapping(ExtendedMultiMappingStore mappingStore, Tree dstStatementNode, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(dstStatementNode.getType().name.equals(LANG2.CONTROL_STRUCTURE_BODY) && dstStatementNode.getChildren().size() == 1 &&
                dstStatementNode.getChild(0).getType().name.equals(LANG2.IF_STATEMENT) &&
                dstStatementNode.getParent() != null && dstStatementNode.getParent().getType().name.equals(LANG2.IF_STATEMENT)) {
            Tree elseIf2 = dstStatementNode.getChild(0);
            flattenDstChild(mappingStore, deferredFlattenings, dstStatementNode.getParent(), dstStatementNode);
            return elseIf2;
        }
        return dstStatementNode;
    }

    //the Java assert statement is replaced with a call to the Kotlin assert function, i.e., assert (x); -> assert(x)
    private static boolean isAssertCall(Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2) {
        if(!srcStatementNode.getType().name.equals(LANG1.ASSERT_STATEMENT) || !dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION))
            return false;
        Tree name2 = TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.SIMPLE_NAME);
        if(name2 != null)
            return name2.getLabel().equals("assert");
        //the assert name is already removed by a previous mapping of the same statement, so the call has no callee
        return TreeUtilFunctions.findChildByType(dstStatementNode, LANG2.NAVIGATION_EXPRESSION) == null;
    }

    //align Kotlin call_expression -> [assert, call_suffix -> value_arguments -> value_argument -> expression] with Java AssertStatement -> [ParenthesizedExpression ->] expression
    private static void alignAssertStatement(ExtendedMultiMappingStore mappingStore, Tree assert1, Tree call2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree name2 = TreeUtilFunctions.findChildByType(call2, LANG2.SIMPLE_NAME);
        if(name2 != null && name2.getLabel().equals("assert")) {
            //the Java statement includes the assert keyword
            removeDstChild(mappingStore, deferredFlattenings, call2, name2);
        }
        Tree valueArguments2 = alignCallSuffix(mappingStore, assert1, call2, true, LANG2, deferredFlattenings);
        if(valueArguments2 == null) {
            //the call_suffix is already flattened by a previous mapping of the same statement
            valueArguments2 = TreeUtilFunctions.findChildByType(call2, LANG2.METHOD_INVOCATION_ARGUMENTS);
        }
        if(valueArguments2 == null || assert1.getChildren().isEmpty())
            return;
        Tree expression1 = assert1.getChild(0);
        if(expression1.getType().name.equals(LANG1.PARENTHESIZED_EXPRESSION)) {
            //the Java parentheses correspond to the Kotlin argument list parentheses
            mappingStore.addMapping(expression1, valueArguments2);
        }
        else {
            //Java side has no node for the argument list
            flattenDstChildKeepingMappings(deferredFlattenings, call2, valueArguments2);
        }
    }

    private static void processPair(ExtendedMultiMappingStore mappingStore, Tree child1, Tree child2, Constants LANG1, Constants LANG2, List<Tree> invocationsToBeRemoved, DeferredFlattenings deferredFlattenings) {
        mappingStore.addMapping(child1, child2);
        boolean isFirstChildType = child1.getChildren().size() > 0 && child1.getChild(0).getType().name.equals(LANG1.SIMPLE_TYPE);
        Tree name1 = TreeUtilFunctions.findChildByType(child1, LANG1.SIMPLE_NAME);
        Tree name2 = TreeUtilFunctions.findChildByType(child2, LANG2.SIMPLE_NAME);
        //soft keywords, like set, are wrapped in the simple_identifier, as in the matching of simple names by position
        if(name2 != null && name2.getLabel().isEmpty() && name2.getChildren().size() == 1 && name2.getChild(0).isLeaf()) {
            name2 = name2.getChild(0);
        }
        if(!isFirstChildType && name1 != null && name2 != null) {
            mappingStore.addMapping(name1, name2);
        }
        Tree args1 = TreeUtilFunctions.findChildByType(child1, LANG1.METHOD_INVOCATION_ARGUMENTS);
        if(args1 != null) {
            Tree args2 = TreeUtilFunctions.findChildByType(child2, LANG2.CALL_SUFFIX);
            if(args2 != null) {
                args2 = TreeUtilFunctions.findChildByType(args2, LANG2.METHOD_INVOCATION_ARGUMENTS);
                mappingStore.addMapping(args1, args2);
                invocationsToBeRemoved.add(child1);
            }
        }
        else {
            //Java side has a method invocation without arguments
            Tree args2 = TreeUtilFunctions.findChildByType(child2, LANG2.CALL_SUFFIX);
            if(args2 != null && args2.getChildren().size() > 0) {
                Tree valueArguments = TreeUtilFunctions.findChildByType(args2, LANG2.METHOD_INVOCATION_ARGUMENTS);
                if(valueArguments != null) {
                    mappingStore.addMapping(child1, valueArguments);
                    invocationsToBeRemoved.add(child1);
                }
            }
        }
        Tree receiver1 = TreeUtilFunctions.findChildByType(child1, LANG1.METHOD_INVOCATION_RECEIVER);
        if(receiver1 != null) {
            Tree receiver2 = TreeUtilFunctions.findChildByType(child2, LANG2.NAVIGATION_EXPRESSION);
            if(receiver2 != null) {
                receiver2 = TreeUtilFunctions.findChildByType(receiver2, LANG2.NAVIGATION_SUFFIX);
                mappingStore.addMapping(receiver1, receiver2);
                invocationsToBeRemoved.add(child1);
            }
        }
        if(child1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION)) {
            Tree type = TreeUtilFunctions.findChildByType(child1, LANG1.SIMPLE_TYPE);
            if(type != null && type.getChildren().size() > 0) {
                if(type.getChild(0).getType().name.equals(LANG1.QUALIFIED_NAME)) {
                    //align Kotlin call_expression -> navigation_expression -> [Response, navigation_suffix -> Builder] with Java ClassInstanceCreation -> SimpleType -> QualifiedName -> [Response, Builder]
                    Tree qualified1 = type.getChild(0);
                    Tree navigation2 = TreeUtilFunctions.findChildByType(child2, LANG2.NAVIGATION_EXPRESSION);
                    if(navigation2 != null) {
                        if(!mappingStore.isSrcMapped(qualified1) && !mappingStore.isDstMapped(navigation2)) {
                            mapQualifiedNameToNavigation(mappingStore, qualified1, navigation2, LANG2, deferredFlattenings);
                        }
                        invocationsToBeRemoved.add(child1);
                    }
                }
                else if(type.getChild(0).getType().name.equals(LANG1.SIMPLE_NAME)) {
                    Tree receiver2 = TreeUtilFunctions.findChildByType(child2, LANG2.NAVIGATION_EXPRESSION);
                    if(receiver2 != null) {
                        receiver2 = TreeUtilFunctions.findChildByType(receiver2, LANG2.NAVIGATION_SUFFIX);
                        mappingStore.addMapping(type.getChild(0), receiver2);
                        invocationsToBeRemoved.add(child1);
                    }
                }
            }
        }
        if(child1.getType().name.equals(LANG1.METHOD_INVOCATION) && child2.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            alignMethodInvocation(mappingStore, child1, child2, LANG1, LANG2, deferredFlattenings);
        }
        else if(child1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION) && child2.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            alignClassInstanceCreation(mappingStore, child1, child2, LANG1, LANG2, deferredFlattenings);
        }
    }

    private static void alignMethodInvocation(ExtendedMultiMappingStore mappingStore, Tree invocation1, Tree invocation2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree args1 = TreeUtilFunctions.findChildByType(invocation1, LANG1.METHOD_INVOCATION_ARGUMENTS);
        //align call_expression -> call_suffix -> value_arguments -> value_argument -> expression with Java MethodInvocation -> METHOD_INVOCATION_ARGUMENTS -> expression
        alignCallSuffix(mappingStore, invocation1, invocation2, args1 != null, LANG2, deferredFlattenings);
        //align call_expression -> navigation_expression -> [receiver, navigation_suffix -> name] with Java MethodInvocation -> [METHOD_INVOCATION_RECEIVER -> receiver, name]
        Tree receiver1 = TreeUtilFunctions.findChildByType(invocation1, LANG1.METHOD_INVOCATION_RECEIVER);
        Tree navigation2 = invocation2.getChildren().size() > 0 ? invocation2.getChild(0) : null;
        if(receiver1 != null && navigation2 != null && navigation2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) && navigation2.getChildren().size() > 1) {
            Tree suffix2 = navigation2.getChild(navigation2.getChildren().size() - 1);
            if(suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX)) {
                if(isMappedTo(mappingStore, receiver1, suffix2)) {
                    mappingStore.removeMapping(receiver1, suffix2);
                }
                navigation2.getChildren().remove(suffix2);
                invocation2.getChildren().addAll(1, suffix2.getChildren());
                for(Tree t : suffix2.getChildren())
                    t.setParent(invocation2);
                mappingStore.addMapping(receiver1, navigation2);
            }
        }
        //the navigation_suffix is already moved to call_expression by another Java statement mapped to the same Kotlin statement
        else if(receiver1 != null && navigation2 != null && navigation2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) && navigation2.getChildren().size() == 1) {
            mappingStore.addMapping(receiver1, navigation2);
        }
        //names that are Kotlin soft keywords (e.g., set, data) are nested in an empty simple_identifier
        for(Tree child2 : new ArrayList<>(invocation2.getChildren())) {
            if(child2.getType().name.equals(LANG2.SIMPLE_NAME) && child2.getLabel().isEmpty() && child2.getChildren().size() == 1 && child2.getChild(0).isLeaf() &&
                    !mappingStore.isDstMapped(child2)) {
                flattenChild(invocation2, child2);
            }
        }
    }

    private static void alignClassInstanceCreation(ExtendedMultiMappingStore mappingStore, Tree creation1, Tree creation2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(TreeUtilFunctions.findChildByType(creation1, LANG1.ANONYMOUS_CLASS_DECLARATION) != null)
            return;
        Tree type1 = creation1.getChildren().size() > 0 ? creation1.getChild(0) : null;
        boolean arguments1 = creation1.getChildren().size() > 1;
        //align call_expression -> call_suffix -> value_arguments -> value_argument -> expression with Java ClassInstanceCreation -> expression
        Tree valueArguments2 = alignCallSuffix(mappingStore, creation1, creation2, arguments1, LANG2, deferredFlattenings);
        if(valueArguments2 != null) {
            //Java side has no node for the argument list
            mappingStore.removeMapping(creation1, valueArguments2);
            flattenDstChildKeepingMappings(deferredFlattenings, creation2, valueArguments2);
        }
        //align call_expression -> name with Java ClassInstanceCreation -> [ParameterizedType ->] SimpleType -> SimpleName
        Tree parameterizedType1 = null;
        if(type1 != null && type1.getType().name.equals(LANG1.PARAMETERIZED_TYPE) && type1.getChildren().size() > 0) {
            parameterizedType1 = type1;
            type1 = type1.getChild(0);
        }
        if(type1 != null && type1.getType().name.equals(LANG1.SIMPLE_TYPE) && type1.getChildren().size() == 1) {
            Tree name1 = type1.getChild(0);
            Tree name2 = creation2.getChildren().size() > 0 ? creation2.getChild(0) : null;
            Set<Tree> nameDsts = mappingStore.getDsts(name1);
            if(name2 != null && nameDsts != null && nameDsts.contains(name2) && !mappingStore.isSrcMapped(type1) &&
                    (parameterizedType1 == null || !mappingStore.isSrcMapped(parameterizedType1))) {
                if(parameterizedType1 != null) {
                    flattenSrcChildKeepingMappings(deferredFlattenings, creation1, parameterizedType1);
                }
                flattenSrcChildKeepingMappings(deferredFlattenings, creation1, type1);
            }
        }
    }

    private static Tree alignCallSuffix(ExtendedMultiMappingStore mappingStore, Tree call1, Tree call2, boolean arguments1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        //returns the value_arguments of call2, after flattening call_suffix and value_argument nodes (or deferring their flattening)
        Tree callSuffix2 = TreeUtilFunctions.findChildByType(call2, LANG2.CALL_SUFFIX);
        if(callSuffix2 == null)
            return null;
        Tree valueArguments2 = TreeUtilFunctions.findChildByType(callSuffix2, LANG2.METHOD_INVOCATION_ARGUMENTS);
        if(valueArguments2 != null) {
            if(!arguments1 && valueArguments2.getChildren().isEmpty()) {
                //Java side has no node for an empty argument list
                if(isMappedTo(mappingStore, call1, valueArguments2)) {
                    mappingStore.removeMapping(call1, valueArguments2);
                }
                removeDstChild(mappingStore, deferredFlattenings, callSuffix2, valueArguments2);
                valueArguments2 = null;
            }
            else {
                for(Tree valueArgument2 : new ArrayList<>(valueArguments2.getChildren())) {
                    //named arguments have more than one child
                    if(valueArgument2.getType().name.equals(LANG2.VALUE_ARGUMENT) && valueArgument2.getChildren().size() == 1) {
                        flattenDstChildKeepingMappings(deferredFlattenings, valueArguments2, valueArgument2);
                    }
                }
            }
        }
        flattenDstChildKeepingMappings(deferredFlattenings, call2, callSuffix2);
        return valueArguments2;
    }

    //maps the name, type and annotations of the Java and Kotlin field declarations, without restructuring the trees (see alignFieldDeclaration)
    public static void handleFieldDeclarationMapping(ExtendedMultiMappingStore mappingStore,
            Tree srcAttr, Tree dstAttr, Tree srcFieldDeclaration, Tree dstFieldDeclaration, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree variableDeclaration2 = TreeUtilFunctions.findChildByType(dstAttr, LANG2.VARIABLE_DECLARATION);
        if(variableDeclaration2 == null && dstFieldDeclaration != null)
            variableDeclaration2 = TreeUtilFunctions.findChildByType(dstFieldDeclaration, LANG2.VARIABLE_DECLARATION);
        if(variableDeclaration2 != null) {
            Tree name1 = TreeUtilFunctions.findChildByType(srcAttr, LANG1.SIMPLE_NAME);
            Tree name2 = TreeUtilFunctions.findChildByType(variableDeclaration2, LANG2.SIMPLE_NAME);
            if(name1 != null && name2 != null) {
                mappingStore.addMapping(name1, name2);
            }
            alignTypes(mappingStore, findJavaType(srcFieldDeclaration, LANG1), findKotlinType(variableDeclaration2, LANG2), LANG1, LANG2, deferredFlattenings);
            Tree annotation1 = TreeUtilFunctions.findChildByType(srcFieldDeclaration, LANG1.MARKER_ANNOTATION);
            Tree modifiers2 = TreeUtilFunctions.findChildByType(dstFieldDeclaration, LANG2.MODIFIERS);
            handleAnnotationMapping(mappingStore, annotation1, modifiers2, LANG1, LANG2);
        }
        //the location of a documented class parameter starts at its KDoc, so the class parameter is found only as the field declaration
        Tree classParameter2 = dstAttr.getType().name.equals(LANG2.CLASS_PARAMETER) ? dstAttr :
                dstFieldDeclaration != null && dstFieldDeclaration.getType().name.equals(LANG2.CLASS_PARAMETER) ? dstFieldDeclaration : null;
        if(classParameter2 != null) {
            Set<Tree> fieldDeclarationDsts = mappingStore.getDsts(srcFieldDeclaration);
            if(fieldDeclarationDsts == null || !fieldDeclarationDsts.contains(classParameter2))
                mappingStore.addMapping(srcAttr, classParameter2);
            Tree name1 = TreeUtilFunctions.findChildByType(srcAttr, LANG1.SIMPLE_NAME);
            Tree name2 = TreeUtilFunctions.findChildByType(classParameter2, LANG2.SIMPLE_NAME);
            if(name1 != null && name2 != null) {
                mappingStore.addMapping(name1, name2);
            }
            alignTypes(mappingStore, findJavaType(srcFieldDeclaration, LANG1), findKotlinType(classParameter2, LANG2), LANG1, LANG2, deferredFlattenings);
            Tree annotation1 = TreeUtilFunctions.findChildByType(srcFieldDeclaration, LANG1.MARKER_ANNOTATION);
            Tree modifiers2 = TreeUtilFunctions.findChildByType(dstFieldDeclaration, LANG2.MODIFIERS);
            handleAnnotationMapping(mappingStore, annotation1, modifiers2, LANG1, LANG2);
        }
    }

    public static void handleAnnotationMapping(ExtendedMultiMappingStore mappingStore, Tree srcClassAnnotationTree, Tree dstClassAnnotationTree, Constants LANG1, Constants LANG2) {
        if(srcClassAnnotationTree != null && dstClassAnnotationTree != null) {
            Tree typeName1 = TreeUtilFunctions.findChildByType(srcClassAnnotationTree, LANG1.SIMPLE_NAME);
            Tree classModifiers2 = findKotlinAnnotation(dstClassAnnotationTree, typeName1, LANG2);
            if(classModifiers2 == null) {
                if(!dstClassAnnotationTree.getType().name.equals(LANG2.MODIFIERS))
                    mappingStore.addMapping(srcClassAnnotationTree, dstClassAnnotationTree);
                return;
            }
            //map the Java annotation only to the Kotlin annotation node to avoid multi-mappings reported as moves
            mappingStore.addMapping(srcClassAnnotationTree, classModifiers2);
            List<Tree> stringLiteral1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcClassAnnotationTree, LANG1.STRING_LITERAL);
            List<Tree> numberLiteral1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcClassAnnotationTree, LANG1.NUMBER_LITERAL);
            List<Tree> stringLiteral2 = null;
            List<Tree> numberLiteral2 = null;
            Tree userType2 = TreeUtilFunctions.findChildByType(classModifiers2, LANG2.USER_TYPE);
            Tree typeIdentifier2 = TreeUtilFunctions.findChildByType(classModifiers2, LANG2.TYPE_IDENTIFIER);
            Tree at = TreeUtilFunctions.findChildByType(classModifiers2, LANG2.AT);
            //align Kotlin class_modifier -> at, user_type -> type_identifier with Java MarkerAnnotation -> SimpleName
            if(at != null) {
                removeDstMappings(mappingStore, at);
                classModifiers2.getChildren().remove(at);
            }
            if(userType2 == null && typeIdentifier2 == null) {
                Tree constuctorInvocation2 = TreeUtilFunctions.findChildByType(classModifiers2, LANG2.CONSTRUCTOR_INVOCATION);
                if(constuctorInvocation2 != null) {
                    stringLiteral2 = TreeUtilFunctions.findChildrenByTypeRecursively(constuctorInvocation2, LANG2.STRING_LITERAL);
                    numberLiteral2 = TreeUtilFunctions.findChildrenByTypeRecursively(constuctorInvocation2, LANG2.INTEGER_LITERAL);
                    userType2 = TreeUtilFunctions.findChildByType(constuctorInvocation2, LANG2.USER_TYPE);
                    Tree valueArguments2 = TreeUtilFunctions.findChildByType(constuctorInvocation2, LANG2.METHOD_INVOCATION_ARGUMENTS);
                    //align Kotlin class_modifier -> constructor_invocation -> user_type, value_arguments -> value_argument -> expression
                    //with Java SingleMemberAnnotation -> SimpleName, Expression
                    if(srcClassAnnotationTree.getType().name.equals(LANG1.SINGLE_MEMBER_ANNOTATION) && userType2 != null && valueArguments2 != null &&
                            constuctorInvocation2.getChildren().size() == 2 && valueArguments2.getChildren().size() == 1) {
                        Tree valueArgument2 = valueArguments2.getChild(0);
                        if(valueArgument2.getType().name.equals(LANG2.VALUE_ARGUMENT) && valueArgument2.getChildren().size() == 1) {
                            Tree expression2 = valueArgument2.getChild(0);
                            removeDstMappings(mappingStore, constuctorInvocation2);
                            removeDstMappings(mappingStore, valueArguments2);
                            removeDstMappings(mappingStore, valueArgument2);
                            int index = classModifiers2.getChildPosition(constuctorInvocation2);
                            classModifiers2.getChildren().set(index, userType2);
                            userType2.setParent(classModifiers2);
                            classModifiers2.insertChild(expression2, index + 1);
                        }
                    }
                }
            }
            if(userType2 != null && userType2.getParent() == classModifiers2 && userType2.getChildren().size() == 1 && userType2.getChild(0).isLeaf()) {
                typeIdentifier2 = userType2.getChild(0);
                removeDstMappings(mappingStore, userType2);
                int index = classModifiers2.getChildPosition(userType2);
                classModifiers2.getChildren().set(index, typeIdentifier2);
                typeIdentifier2.setParent(classModifiers2);
            }
            else if(userType2 != null && userType2.getChildren().size() > 0) {
                typeIdentifier2 = userType2.getChild(0);
            }
            if(typeName1 != null && typeIdentifier2 != null) {
                mappingStore.addMapping(typeName1, typeIdentifier2);
            }
            if(stringLiteral2 != null && stringLiteral1.size() == stringLiteral2.size()) {
                for(int i=0; i<stringLiteral1.size(); i++) {
                    if(stringLiteral2.get(i).getChildren().size() > 0) {
                        copyStringLiteralLabel(stringLiteral1.get(i), stringLiteral2.get(i), LANG2);
                        mappingStore.addMapping(stringLiteral1.get(i), stringLiteral2.get(i));
                    }
                    else {
                        mappingStore.addMapping(stringLiteral1.get(i), stringLiteral2.get(i));
                    }
                }
            }
            if(numberLiteral2 != null && numberLiteral1.size() == numberLiteral2.size()) {
                for(int i=0; i<numberLiteral1.size(); i++) {
                    mappingStore.addMapping(numberLiteral1.get(i), numberLiteral2.get(i));
                }
            }
            //align Kotlin declaration -> modifiers -> class_modifier with Java declaration -> Annotation
            Tree modifiers2 = classModifiers2.getParent();
            Tree parent1 = srcClassAnnotationTree.getParent();
            if(modifiers2 != null && modifiers2.getType().name.equals(LANG2.MODIFIERS) && modifiers2.getParent() != null &&
                    parent1 != null && !parent1.getType().name.equals(LANG1.MODIFIERS)) {
                Tree declaration2 = modifiers2.getParent();
                modifiers2.getChildren().remove(classModifiers2);
                if(modifiers2.getChildren().isEmpty()) {
                    removeDstMappings(mappingStore, modifiers2);
                    declaration2.getChildren().remove(modifiers2);
                }
                else {
                    updateRangeToChildren(modifiers2);
                }
                //keep the source code order of the annotations and modifiers
                int insertionIndex = 0;
                while(insertionIndex < declaration2.getChildren().size() && declaration2.getChild(insertionIndex).getPos() < classModifiers2.getPos())
                    insertionIndex++;
                declaration2.insertChild(classModifiers2, insertionIndex);
                classModifiers2.setParent(declaration2);
            }
        }
    }

    private static Tree findKotlinAnnotation(Tree dstClassAnnotationTree, Tree typeName1, Constants LANG2) {
        if(dstClassAnnotationTree.getType().name.equals(LANG2.CLASS_MODIFIER))
            return dstClassAnnotationTree;
        if(dstClassAnnotationTree.getType().name.equals(LANG2.MODIFIERS)) {
            List<Tree> candidates = new ArrayList<>(TreeUtilFunctions.findChildrenByType(dstClassAnnotationTree, LANG2.CLASS_MODIFIER));
            //the annotation might have been already moved from the modifiers to the declaration
            if(dstClassAnnotationTree.getParent() != null)
                candidates.addAll(TreeUtilFunctions.findChildrenByType(dstClassAnnotationTree.getParent(), LANG2.CLASS_MODIFIER));
            for(Tree candidate : candidates) {
                List<Tree> typeIdentifiers = TreeUtilFunctions.findChildrenByTypeRecursively(candidate, LANG2.TYPE_IDENTIFIER);
                if(typeName1 != null && typeIdentifiers.size() > 0 && typeIdentifiers.get(0).getLabel().equals(typeName1.getLabel()))
                    return candidate;
            }
            if(candidates.size() > 0 && TreeUtilFunctions.findChildByType(candidates.get(0), LANG2.AT) != null)
                return candidates.get(0);
        }
        return null;
    }

    //align Kotlin object_literal -> [delegation_specifier -> [constructor_invocation ->] user_type, type_body] with Java ClassInstanceCreation -> [type, AnonymousClassDeclaration],
    //i.e., new Listener() {...} -> object : Listener() {...}
    public static void handleAnonymousClassToObjectMapping(ExtendedMultiMappingStore mappingStore, Tree anonymousClass1, Tree object2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(anonymousClass1 == null || object2 == null || anonymousClass1.getParent() == null)
            return;
        Tree creation1 = anonymousClass1.getParent();
        if(!creation1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION) || !object2.getType().name.equals(LANG2.OBJECT_LITERAL))
            return;
        Tree body2 = TreeUtilFunctions.findChildByType(object2, LANG2.CLASS_BLOCK);
        if(body2 != null)
            mappingStore.addMapping(anonymousClass1, body2);
        Tree delegation2 = TreeUtilFunctions.findChildByType(object2, LANG2.DELEGATION_SPECIFIER);
        if(delegation2 == null)
            return;
        //a superclass has a constructor invocation, while an interface has only the type, i.e., object : Runnable {...}
        Tree invocation2 = TreeUtilFunctions.findChildByType(delegation2, LANG2.CONSTRUCTOR_INVOCATION);
        Tree type2 = TreeUtilFunctions.findChildByType(invocation2 != null ? invocation2 : delegation2, LANG2.USER_TYPE);
        if(creation1.getChildren().size() > 0)
            alignTypes(mappingStore, creation1.getChild(0), type2, LANG1, LANG2, deferredFlattenings);
    }

    //align Java Javadoc -> TagElement -> TextElement with Kotlin multiline_comment by mirroring the Java structure inside the textually identical Kotlin comment
    public static boolean handleJavadocMapping(ExtendedMultiMappingStore mappingStore, Tree srcJavadoc, Tree dstComment, Constants LANG1, Constants LANG2) {
        if(!srcJavadoc.getType().name.equals(LANG1.JAVA_DOC) || !dstComment.getType().name.equals(LANG2.BLOCK_COMMENT))
            return false;
        List<Pair<Tree, Tree>> pairs = new ArrayList<>();
        boolean mirrored = dstComment.isLeaf();
        if(dstComment.isLeaf()) {
            //the label is the source code of the comment, so the offsets are computed from the start of the comment
            String text = dstComment.getLabel();
            int offset = dstComment.getPos();
            if(!text.startsWith("/*") || !text.endsWith("*/"))
                return false;
            int[] cursor = {text.startsWith("/**") ? 3 : 2};
            List<Tree> children = new ArrayList<>();
            for(Tree srcChild : srcJavadoc.getChildren()) {
                int[] position = {cursor[0]};
                Tree dstChild = mirrorJavadocElement(srcChild, text, offset, position, false, LANG1);
                if(dstChild == null) {
                    //the Kotlin comment might contain added documentation before the element, so the element is searched in the following lines
                    int lineStart = findJavadocElementLineStart(srcChild, text, offset, cursor[0], LANG1);
                    if(lineStart < 0)
                        return false;
                    Tree added = createAddedJavadocElement(text, offset, cursor[0], lineStart, LANG1);
                    if(added != null)
                        children.add(added);
                    position[0] = lineStart;
                    dstChild = mirrorJavadocElement(srcChild, text, offset, position, false, LANG1);
                }
                cursor[0] = position[0];
                pairs.add(new Pair<>(srcChild, dstChild));
                children.add(dstChild);
            }
            //the Kotlin comment might contain added documentation after the last element
            if(!isJavadocFormatting(text, cursor[0], text.length() - 2, false)) {
                Tree added = createAddedJavadocElement(text, offset, cursor[0], text.length() - 2, LANG1);
                if(added == null)
                    return false;
                children.add(added);
            }
            dstComment.setLabel(srcJavadoc.getLabel());
            for(Tree child : children)
                dstComment.addChild(child);
        }
        else if(mappingStore.getDsts(srcJavadoc) != null && mappingStore.getDsts(srcJavadoc).contains(dstComment)) {
            return true;
        }
        else {
            //the cached tree metrics of the Kotlin comment are outdated, so isIsoStructuralTo() cannot be used
            int j = 0;
            for(Tree srcChild : srcJavadoc.getChildren()) {
                while(j < dstComment.getChildren().size() && !haveSameStructure(srcChild, dstComment.getChild(j)))
                    j++;
                if(j == dstComment.getChildren().size())
                    return false;
                pairs.add(new Pair<>(srcChild, dstComment.getChild(j++)));
            }
        }
        if(!srcJavadoc.getLabel().equals(dstComment.getLabel()))
            return false;
        mappingStore.addMapping(srcJavadoc, dstComment);
        if(mirrored) {
            //the mirrored elements might skip Java elements that changed, so each one is mapped to the Java element it mirrors
            for(Tree dst : dstComment.preOrder()) {
                Object src = dst.getMetadata(MIRRORED_FROM);
                if(src instanceof Tree srcElement) {
                    mappingStore.addMapping(srcElement, dst);
                    dst.setMetadata(MIRRORED_FROM, null);
                }
            }
        }
        else {
            for(Pair<Tree, Tree> pair : pairs)
                mapSameStructure(mappingStore, pair.first, pair.second);
        }
        return true;
    }

    //returns the start of the line after the start position, from which the Java element can be mirrored in the Kotlin comment
    private static int findJavadocElementLineStart(Tree srcElement, String text, int offset, int start, Constants LANG1) {
        Tree firstLeaf = null;
        for(Tree t : srcElement.preOrder()) {
            if(t.isLeaf() && !t.getLabel().isBlank()) {
                firstLeaf = t;
                break;
            }
        }
        if(firstLeaf == null)
            return -1;
        Pattern pattern = firstLeaf.getType().name.equals(LANG1.TEXT_ELEMENT) ? javadocTextPattern(firstLeaf.getLabel()) : Pattern.compile(Pattern.quote(firstLeaf.getLabel()));
        Matcher matcher = pattern.matcher(text);
        int from = start;
        while(from < text.length() && matcher.find(from)) {
            int lineStart = text.lastIndexOf('\n', matcher.start()) + 1;
            if(lineStart > start) {
                int[] position = {lineStart};
                if(mirrorJavadocElement(srcElement, text, offset, position, false, LANG1) != null)
                    return lineStart;
            }
            from = matcher.start() + 1;
        }
        return -1;
    }

    //creates a TagElement with a TextElement for each line of the documentation added in the Kotlin comment between start and end
    private static Tree createAddedJavadocElement(String text, int offset, int start, int end, Constants LANG1) {
        DefaultTree tagElement = new DefaultTree(TypeSet.type(LANG1.TAG_ELEMENT), "");
        int lineStart = start;
        while(lineStart < end) {
            int lineEnd = text.indexOf('\n', lineStart);
            if(lineEnd < 0 || lineEnd > end)
                lineEnd = end;
            int textStart = lineStart;
            while(textStart < lineEnd && isJavadocFormatting(text, textStart, textStart + 1, false))
                textStart++;
            int textEnd = lineEnd;
            while(textEnd > textStart && Character.isWhitespace(text.charAt(textEnd - 1)))
                textEnd--;
            if(textStart < textEnd) {
                DefaultTree textElement = new DefaultTree(TypeSet.type(LANG1.TEXT_ELEMENT), text.substring(textStart, textEnd));
                textElement.setPos(offset + textStart);
                textElement.setLength(textEnd - textStart);
                tagElement.addChild(textElement);
            }
            lineStart = lineEnd + 1;
        }
        if(tagElement.getChildren().isEmpty())
            return null;
        setRangeToChildren(tagElement);
        return tagElement;
    }

    private static boolean haveSameStructure(Tree tree1, Tree tree2) {
        //labels are not compared, because Java texts with HTML markup are replaced with Kotlin texts with Markdown
        if(!tree1.getType().name.equals(tree2.getType().name) || tree1.getChildren().size() != tree2.getChildren().size())
            return false;
        for(int i=0; i<tree1.getChildren().size(); i++) {
            if(!haveSameStructure(tree1.getChild(i), tree2.getChild(i)))
                return false;
        }
        return true;
    }

    private static void mapSameStructure(ExtendedMultiMappingStore mappingStore, Tree tree1, Tree tree2) {
        mappingStore.addMapping(tree1, tree2);
        for(int i=0; i<tree1.getChildren().size(); i++) {
            mapSameStructure(mappingStore, tree1.getChild(i), tree2.getChild(i));
        }
    }

    //the metadata key of the Java element that a Kotlin comment element mirrors
    private static final String MIRRORED_FROM = "javadoc.mirrored.from";

    private static Tree mirrorJavadocElement(Tree srcElement, String text, int offset, int[] cursor, boolean reference, Constants LANG1) {
        DefaultTree dstElement = new DefaultTree(srcElement.getType(), srcElement.getLabel());
        dstElement.setMetadata(MIRRORED_FROM, srcElement);
        String type = srcElement.getType().name;
        if(srcElement.isLeaf()) {
            String label = srcElement.getLabel();
            int start = cursor[0];
            int end = cursor[0];
            if(!label.isBlank()) {
                //the text might differ in whitespace, line breaks, and HTML markup, i.e., "<p>Writes are" and "Writes are"
                Matcher matcher = javadocTextPattern(label).matcher(text);
                if(!matcher.find(cursor[0]))
                    return null;
                start = matcher.start();
                end = matcher.end();
            }
            if(!isJavadocFormatting(text, cursor[0], start, reference))
                return null;
            cursor[0] = end;
            dstElement.setPos(offset + start);
            dstElement.setLength(end - start);
            String kotlinText = normalizeJavadocText(text.substring(start, end));
            if(!kotlinText.equals(normalizeJavadocText(label)))
                dstElement.setLabel(kotlinText);
        }
        else if(type.equals(LANG1.TAG_ELEMENT) && srcElement.getParent() != null && srcElement.getParent().getType().name.equals(LANG1.TAG_ELEMENT) &&
                srcElement.getChild(0).getType().name.equals(LANG1.TAG_NAME)) {
            return mirrorJavadocInlineTag(srcElement, text, offset, cursor, LANG1);
        }
        else if(type.equals(LANG1.TAG_ELEMENT)) {
            //the text and inline tags of a block tag, which the Kotlin comment might rewrite, i.e., Java code converted to Kotlin code in a code block
            List<Tree> skipped = new ArrayList<>();
            for(Tree srcChild : srcElement.getChildren()) {
                int[] position = {cursor[0]};
                Tree dstChild = mirrorJavadocElement(srcChild, text, offset, position, false, LANG1);
                //the block tag starts with its first element, i.e., @param, and the added documentation before it is found by the caller
                if(dstChild == null && dstElement.getChildren().isEmpty() && skipped.isEmpty())
                    return null;
                if(dstChild == null) {
                    int start = findJavadocElementStart(srcChild, text, offset, cursor[0], LANG1);
                    if(start < 0) {
                        skipped.add(srcChild);
                        continue;
                    }
                    //the Kotlin text before the element is added documentation, or the rewritten text of a single skipped Java text
                    Tree added = createAddedJavadocElement(text, offset, cursor[0], start, LANG1);
                    if(added != null) {
                        List<Tree> addedTexts = new ArrayList<>(added.getChildren());
                        if(skipped.size() == 1 && addedTexts.size() == 1 && skipped.get(0).getType().name.equals(LANG1.TEXT_ELEMENT))
                            addedTexts.get(0).setMetadata(MIRRORED_FROM, skipped.get(0));
                        for(Tree addedText : addedTexts)
                            dstElement.addChild(addedText);
                    }
                    position[0] = start;
                    dstChild = mirrorJavadocElement(srcChild, text, offset, position, false, LANG1);
                }
                skipped.clear();
                cursor[0] = position[0];
                dstElement.addChild(dstChild);
            }
            if(dstElement.getChildren().isEmpty())
                return null;
            setRangeToChildren(dstElement);
        }
        else {
            boolean isReference = reference || type.equals(LANG1.METHOD_REF) || type.equals(LANG1.MEMBER_REF) || type.equals(LANG1.QUALIFIED_NAME);
            for(Tree srcChild : srcElement.getChildren()) {
                int[] position = {cursor[0]};
                Tree dstChild = mirrorJavadocElement(srcChild, text, offset, position, isReference, LANG1);
                if(dstChild == null) {
                    //the Kotlin references omit the parameters of the methods, i.e., [A.m] for {@link A#m(String)}
                    if(srcChild.getType().name.equals(LANG1.METHOD_REF_PARAMETER))
                        continue;
                    return null;
                }
                cursor[0] = position[0];
                dstElement.addChild(dstChild);
            }
            setRangeToChildren(dstElement);
        }
        return dstElement;
    }

    //returns the position after the start position, from which the Java element of a block tag can be mirrored in the Kotlin comment, or -1
    private static int findJavadocElementStart(Tree srcElement, String text, int offset, int start, Constants LANG1) {
        List<Integer> candidates = new ArrayList<>();
        if(srcElement.isLeaf()) {
            if(srcElement.getLabel().isBlank())
                return -1;
            Matcher matcher = javadocTextPattern(srcElement.getLabel()).matcher(text);
            int from = start;
            while(from < text.length() && matcher.find(from)) {
                candidates.add(matcher.start());
                from = matcher.start() + 1;
            }
        }
        else {
            //an inline tag starts with {, ` or [
            for(int i=start; i<text.length(); i++) {
                char c = text.charAt(i);
                if(c == '{' || c == '`' || c == '[')
                    candidates.add(i);
            }
        }
        for(int candidate : candidates) {
            int[] position = {candidate};
            if(mirrorJavadocElement(srcElement, text, offset, position, false, LANG1) != null)
                return candidate;
        }
        return -1;
    }

    //align Java inline tags {@code text}, {@link ref}, {@link ref label} with Kotlin markup `text`, [ref], [label][ref], or the unchanged Java inline tag
    private static Tree mirrorJavadocInlineTag(Tree srcElement, String text, int offset, int[] cursor, Constants LANG1) {
        int start = cursor[0];
        while(start < text.length() && isJavadocFormatting(text, start, start + 1, false))
            start++;
        if(start >= text.length())
            return null;
        char opening = text.charAt(start);
        if(opening != '{' && opening != '`' && opening != '[')
            return null;
        DefaultTree dstElement = new DefaultTree(srcElement.getType(), srcElement.getLabel());
        dstElement.setMetadata(MIRRORED_FROM, srcElement);
        List<Tree> srcChildren = srcElement.getChildren();
        List<Tree> dstChildren = new ArrayList<>();
        int[] position = {start + 1};
        if(opening == '{') {
            for(Tree srcChild : srcChildren) {
                Tree dstChild = mirrorJavadocElement(srcChild, text, offset, position, false, LANG1);
                if(dstChild == null)
                    return null;
                dstChildren.add(dstChild);
            }
            if(!consume(text, position, "}"))
                return null;
        }
        else {
            //the markup replaces the Java tag name, so it gets the same label to avoid an update, i.e., @code for `
            Tree srcTagName = srcChildren.get(0);
            DefaultTree dstTagName = new DefaultTree(srcTagName.getType(), srcTagName.getLabel());
            dstTagName.setMetadata(MIRRORED_FROM, srcTagName);
            dstTagName.setPos(offset + start);
            dstTagName.setLength(1);
            dstChildren.add(dstTagName);
            List<Tree> references = new ArrayList<>();
            List<Tree> labels = new ArrayList<>();
            for(Tree srcChild : srcChildren.subList(1, srcChildren.size())) {
                if(labels.isEmpty() && !srcChild.getType().name.equals(LANG1.TEXT_ELEMENT))
                    references.add(srcChild);
                else
                    labels.add(srcChild);
            }
            List<Tree> mirrored = null;
            if(opening == '[' && !references.isEmpty() && !labels.isEmpty()) {
                //[label][ref]
                int[] labelPosition = {position[0]};
                List<Tree> dstLabels = mirrorJavadocElements(labels, text, offset, labelPosition, false, LANG1);
                if(dstLabels != null && consume(text, labelPosition, "][")) {
                    List<Tree> dstReferences = mirrorJavadocElements(references, text, offset, labelPosition, true, LANG1);
                    if(dstReferences != null && consume(text, labelPosition, "]")) {
                        //keep the order of the Java tree
                        mirrored = new ArrayList<>(dstReferences);
                        mirrored.addAll(dstLabels);
                        position[0] = labelPosition[0];
                    }
                }
            }
            if(mirrored == null) {
                //`text` or [ref]
                mirrored = mirrorJavadocElements(srcChildren.subList(1, srcChildren.size()), text, offset, position, true, LANG1);
                if(mirrored == null || !consume(text, position, opening == '`' ? "`" : "]"))
                    return null;
            }
            dstChildren.addAll(mirrored);
        }
        for(Tree dstChild : dstChildren)
            dstElement.addChild(dstChild);
        cursor[0] = position[0];
        dstElement.setPos(offset + start);
        dstElement.setLength(position[0] - start);
        return dstElement;
    }

    private static List<Tree> mirrorJavadocElements(List<Tree> srcElements, String text, int offset, int[] cursor, boolean reference, Constants LANG1) {
        List<Tree> dstElements = new ArrayList<>();
        for(Tree srcElement : srcElements) {
            Tree dstElement = mirrorJavadocElement(srcElement, text, offset, cursor, reference, LANG1);
            if(dstElement == null)
                return null;
            dstElements.add(dstElement);
        }
        return dstElements;
    }

    //consumes the expected text after optional whitespace
    private static boolean consume(String text, int[] cursor, String expected) {
        int index = cursor[0];
        while(index < text.length() && Character.isWhitespace(text.charAt(index)))
            index++;
        if(!text.startsWith(expected, index))
            return false;
        cursor[0] = index + expected.length();
        return true;
    }

    //matches the words of a Javadoc text separated by any whitespace, including line breaks followed by a leading *,
    //allowing HTML markup to be converted to Markdown, i.e., <pre> to ```kotlin and &lt; to <, Markdown emphasis to be added, i.e., **text**,
    //words to be converted to links, i.e., IOException to [IOException], and the stray punctuation of the Java text to be removed, i.e., } in {@link A} }
    //the start of the text of an HTML link, i.e., href="url">text of <a href="url">text</a>
    private static final Pattern HTML_LINK_TEXT_START = Pattern.compile("(?i)href=\"[^\"]*\">(.*)");
    private static final Pattern HTML_LINK_TEXT_END = Pattern.compile("(?i)(.*)</a>([.,;:)!?]*)");

    private static Pattern javadocTextPattern(String label) {
        String separator = "(?:\\s*\\n\\s*\\*(?!/))?\\s+";
        StringBuilder regex = new StringBuilder();
        boolean started = false;
        for(String word : label.trim().split("\\s+")) {
            String part = javadocWordPattern(word);
            if(part == null)
                continue;
            if(word.matches("[{}()\\[\\];,]+")) {
                regex.append(started ? "(?:" + separator + part + ")?" : "(?:" + part + separator + ")?");
            }
            else {
                if(started)
                    regex.append(separator);
                regex.append(part);
                started = true;
            }
        }
        if(!started)
            return Pattern.compile(Pattern.quote(label.trim()));
        return Pattern.compile(regex.toString());
    }

    private static String javadocWordPattern(String word) {
        if(word.equalsIgnoreCase("<pre>"))
            return "(?:```[\\w+-]*|" + Pattern.quote(word) + ")";
        if(word.equalsIgnoreCase("</pre>"))
            return "(?:```|" + Pattern.quote(word) + ")";
        //the HTML links become Markdown links, i.e., <a href="url">text</a> and [text](url) or [text][ref], whose words might be on different lines
        if(word.equalsIgnoreCase("<a"))
            return null;
        String linkStart = "";
        String linkEnd = "";
        Matcher href = HTML_LINK_TEXT_START.matcher(word);
        if(href.matches()) {
            word = href.group(1);
            linkStart = "\\[?";
        }
        //the end of the text of an HTML link, followed by punctuation, i.e., text</a>.
        Matcher end = HTML_LINK_TEXT_END.matcher(word);
        if(end.matches()) {
            word = end.group(1);
            //an inline link [text](url) or a reference link [text][ref]
            linkEnd = "(?:\\]\\([^)\\s]*\\)|\\]\\[[^\\]\\s]*\\])?" + Pattern.quote(end.group(2));
        }
        if(word.isEmpty())
            return null;
        String pattern = javadocWordPatternWithoutLinks(word);
        return pattern == null ? null : linkStart + pattern + linkEnd;
    }

    private static String javadocWordPatternWithoutLinks(String word) {
        String markdown = word.replaceAll("</?p>", "").replaceAll("</?(strong|b)>", "**").replaceAll("</?(em|i)>", "*").replaceAll("</?code>", "`");
        if(markdown.isEmpty())
            return null;
        String decoded = markdown.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&");
        StringBuilder alternatives = new StringBuilder();
        for(String alternative : decoded.equals(markdown) ? List.of(markdown) : List.of(markdown, decoded)) {
            String quoted = Pattern.quote(alternative);
            if(alternatives.length() > 0)
                alternatives.append("|");
            alternatives.append("\\[").append(quoted).append("\\]|").append(quoted);
        }
        //the * of the end of the comment is not emphasis, i.e., connection.*/
        return "(?:\\*{1,2}|_{1,2})?(?:" + alternatives + ")(?:\\*{1,2}(?!/)|_{1,2})?";
    }

    private static String normalizeJavadocText(String text) {
        return text.replaceAll("\\s*\\n\\s*\\*", " ").replaceAll("\\s+", " ").trim();
    }

    //checks if the text between start and end contains only Javadoc formatting characters, or reference separators, i.e., Http2Stream#isOpen() and Http2Stream.isOpen
    private static boolean isJavadocFormatting(String text, int start, int end, boolean reference) {
        for(int i=start; i<end; i++) {
            char c = text.charAt(i);
            if(!Character.isWhitespace(c) && c != '*' && !(reference && (c == '.' || c == '#' || c == '(' || c == ')')))
                return false;
        }
        return true;
    }

    private static void setRangeToChildren(Tree tree) {
        if(!tree.getChildren().isEmpty()) {
            int start = tree.getChild(0).getPos();
            int end = tree.getChild(0).getEndPos();
            for(Tree child : tree.getChildren()) {
                start = Math.min(start, child.getPos());
                end = Math.max(end, child.getEndPos());
            }
            tree.setPos(start);
            tree.setLength(end - start);
        }
    }

    //align Kotlin import_header -> import_identifier -> [java, util, List] with Java ImportDeclaration -> QualifiedName -> [QualifiedName -> [java, util], List]
    public static void handleImportMapping(ExtendedMultiMappingStore mappingStore, Tree srcImportStatement, Tree dstImportStatement, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        mappingStore.addMapping(srcImportStatement, dstImportStatement);
        Tree qualifiedName = TreeUtilFunctions.findChildByType(srcImportStatement, LANG1.QUALIFIED_NAME);
        Tree identifier = TreeUtilFunctions.findChildByType(dstImportStatement, LANG1.IMPORT_IDENTIFIER);
        if(qualifiedName != null && identifier != null) {
            mappingStore.addMapping(qualifiedName, identifier);
            mapQualifiedNameParts(mappingStore, qualifiedName, identifier.getChildren(), LANG1);
            flattenNestedQualifiedNames(deferredFlattenings, qualifiedName, LANG1);
        }
        alignImportList(mappingStore, dstImportStatement, LANG2);
    }

    //align Kotlin source_file -> [package_header, import_list -> import_header*, declaration*] with Java CompilationUnit -> [PackageDeclaration, ImportDeclaration*, declaration*]
    private static void alignImportList(ExtendedMultiMappingStore mappingStore, Tree dstImportStatement, Constants LANG2) {
        Tree importList2 = dstImportStatement.getParent();
        if(importList2 == null || !importList2.getType().name.equals(LANG2.IMPORT_LIST) || importList2.getParent() == null)
            return;
        removeDstMappings(mappingStore, importList2);
        flattenChild(importList2.getParent(), importList2);
    }

    //align Kotlin package_header -> import_identifier -> [okhttp3, mockwebserver] with Java PackageDeclaration -> QualifiedName -> [okhttp3, mockwebserver]
    public static void handlePackageDeclarationMapping(ExtendedMultiMappingStore mappingStore, Tree srcPackageDeclaration, Tree dstPackageDeclaration, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        mappingStore.addMapping(srcPackageDeclaration, dstPackageDeclaration);
        Tree packageName = TreeUtilFunctions.findChildByType(srcPackageDeclaration, LANG1.QUALIFIED_NAME);
        if(packageName == null)
            packageName = TreeUtilFunctions.findChildByType(srcPackageDeclaration, LANG1.SIMPLE_NAME);
        Tree identifier = TreeUtilFunctions.findChildByType(dstPackageDeclaration, LANG2.IMPORT_IDENTIFIER);
        if(packageName != null && identifier != null) {
            if(packageName.getType().name.equals(LANG1.QUALIFIED_NAME)) {
                mappingStore.addMapping(packageName, identifier);
                mapQualifiedNameParts(mappingStore, packageName, identifier.getChildren(), LANG1);
                flattenNestedQualifiedNames(deferredFlattenings, packageName, LANG1);
            }
            else if(identifier.getChildren().size() == 1) {
                //the Kotlin package_header -> import_identifier -> simple_identifier of a single name
                mappingStore.addMapping(packageName, identifier.getChild(0));
                flattenDstChildKeepingMappings(deferredFlattenings, dstPackageDeclaration, identifier);
            }
            Tree packageKeyword = TreeUtilFunctions.findChildByType(dstPackageDeclaration, LANG2.PACKAGE);
            dstPackageDeclaration.getChildren().remove(packageKeyword);
        }
    }

    public static void handleParameterMapping(ExtendedMultiMappingStore mappingStore, Tree leftTree, Tree rightTree, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(leftTree.getType().name.equals(LANG1.SINGLE_VARIABLE_DECLARATION) && rightTree.getType().name.equals(LANG2.PARAMETER))
            mappingStore.addMapping(leftTree, rightTree);
        alignTypes(mappingStore, findJavaType(leftTree, LANG1), findKotlinType(rightTree, LANG2), LANG1, LANG2, deferredFlattenings);
        Tree name1 = TreeUtilFunctions.findChildByType(leftTree, LANG1.SIMPLE_NAME);
        Tree name2 = TreeUtilFunctions.findChildByType(rightTree, LANG2.SIMPLE_NAME);
        if(name1 != null && name2 != null) {
            mappingStore.addMapping(name1, name2);
        }
    }

    public static void handleTypeMapping(ExtendedMultiMappingStore mappingStore, Tree srcNode, Tree dstNode, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree type2 = dstNode.getType().name.equals(LANG2.USER_TYPE) || dstNode.getType().name.equals(LANG2.NULLABLE_TYPE) ? dstNode : TreeUtilFunctions.findChildByType(dstNode, LANG2.USER_TYPE);
        alignTypes(mappingStore, srcNode, type2, LANG1, LANG2, deferredFlattenings);
    }

    private static Tree findJavaType(Tree declaration1, Constants LANG1) {
        Tree type1 = TreeUtilFunctions.findChildByType(declaration1, LANG1.SIMPLE_TYPE);
        if(type1 == null)
            type1 = TreeUtilFunctions.findChildByType(declaration1, LANG1.PRIMITIVE_TYPE);
        if(type1 == null)
            type1 = TreeUtilFunctions.findChildByType(declaration1, LANG1.PARAMETERIZED_TYPE);
        if(type1 == null)
            type1 = TreeUtilFunctions.findChildByType(declaration1, LANG1.ARRAY_TYPE);
        return type1;
    }

    private static Tree findKotlinType(Tree declaration2, Constants LANG2) {
        Tree type2 = TreeUtilFunctions.findChildByType(declaration2, LANG2.USER_TYPE);
        if(type2 == null)
            type2 = TreeUtilFunctions.findChildByType(declaration2, LANG2.NULLABLE_TYPE);
        //the type is nested in the variable_declaration, if its flattening is deferred (see alignVariableDeclaration)
        Tree variableDeclaration2 = TreeUtilFunctions.findChildByType(declaration2, LANG2.VARIABLE_DECLARATION);
        if(type2 == null && variableDeclaration2 != null && declaration2.getType().name.equals(LANG2.FIELD_DECLARATION))
            type2 = findKotlinType(variableDeclaration2, LANG2);
        return type2;
    }

    //align Kotlin user_type with Java SimpleType, PrimitiveType, ParameterizedType, and ArrayType, i.e., int -> Int, Integer -> Int, List<Header> -> List<Header>,
    //Http2Stream[] -> Array<Http2Stream>, byte[] -> ByteArray
    private static void alignTypes(ExtendedMultiMappingStore mappingStore, Tree type1, Tree type2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(type1 == null || type2 == null)
            return;
        //the nullability of the Kotlin type is an addition, i.e., Http2Stream -> Http2Stream?
        if(type2.getType().name.equals(LANG2.NULLABLE_TYPE)) {
            type2 = TreeUtilFunctions.findChildByType(type2, LANG2.USER_TYPE);
            if(type2 == null)
                return;
        }
        if(!type2.getType().name.equals(LANG2.USER_TYPE))
            return;
        if(type1.getType().name.equals(LANG1.PRIMITIVE_TYPE)) {
            if(type2.getChildren().size() == 1 && type2.getChild(0).isLeaf() && type2.getParent() != null) {
                //align Kotlin user_type -> type_identifier 'Int' with Java PrimitiveType 'int'
                Tree typeIdentifier2 = type2.getChild(0);
                removeDstMappings(mappingStore, type2);
                Tree parent2 = type2.getParent();
                parent2.getChildren().set(parent2.getChildPosition(type2), typeIdentifier2);
                typeIdentifier2.setParent(parent2);
                mappingStore.addMapping(type1, typeIdentifier2);
            }
        }
        else if(type1.getType().name.equals(LANG1.SIMPLE_TYPE)) {
            mappingStore.addMapping(type1, type2);
            if(type1.getChildren().size() > 0 && type2.getChildren().size() > 0) {
                Tree name1 = type1.getChild(0);
                if(name1.getType().name.equals(LANG1.QUALIFIED_NAME)) {
                    //align Kotlin user_type -> [type_identifier 'MockResponse', type_identifier 'Builder'] with Java SimpleType -> QualifiedName -> [MockResponse, Builder]
                    mapQualifiedNameParts(mappingStore, name1, leadingTypeIdentifiers(type2, LANG2), LANG1);
                    flattenNestedQualifiedNames(deferredFlattenings, name1, LANG1);
                    flattenSrcChildKeepingMappings(deferredFlattenings, type1, name1);
                }
                else {
                    mappingStore.addMapping(name1, type2.getChild(0));
                }
            }
        }
        else if(type1.getType().name.equals(LANG1.PARAMETERIZED_TYPE) && type1.getChildren().size() > 0 && type2.getChildren().size() > 0) {
            mappingStore.addMapping(type1, type2);
            //align Kotlin user_type -> [type_identifier, type_arguments -> type_projection* -> type] with Java ParameterizedType -> [SimpleType -> SimpleName, type*]
            Tree baseType1 = type1.getChild(0);
            //the leaf with the name of the Java type, whether or not the SimpleType is already flattened
            Tree baseName1 = baseType1;
            if(baseType1.getType().name.equals(LANG1.SIMPLE_TYPE) && baseType1.getChildren().size() == 1 && baseType1.getChild(0).isLeaf()) {
                baseName1 = baseType1.getChild(0);
                flattenSrcChildKeepingMappings(deferredFlattenings, type1, baseType1);
            }
            Tree typeArguments2 = TreeUtilFunctions.findChildByType(type2, LANG2.TYPE_ARGUMENTS);
            if(typeArguments2 != null) {
                flattenChild(type2, typeArguments2);
                for(Tree typeProjection2 : TreeUtilFunctions.findChildrenByType(type2, LANG2.TYPE_PROJECTION)) {
                    if(typeProjection2.getChildren().size() == 1) {
                        flattenChild(type2, typeProjection2);
                    }
                }
            }
            if(baseName1.isLeaf() && type2.getChild(0).isLeaf()) {
                mappingStore.addMapping(baseName1, type2.getChild(0));
            }
            if(type1.getChildren().size() == type2.getChildren().size()) {
                for(int i=1; i<type1.getChildren().size(); i++) {
                    alignTypes(mappingStore, type1.getChild(i), type2.getChild(i), LANG1, LANG2, deferredFlattenings);
                }
            }
        }
        else if(type1.getType().name.equals(LANG1.ARRAY_TYPE) && type1.getChildren().size() == 2 && type2.getChildren().size() > 0 && type2.getChild(0).isLeaf()) {
            Tree elementType1 = type1.getChild(0);
            Tree name2 = type2.getChild(0);
            Tree typeArguments2 = TreeUtilFunctions.findChildByType(type2, LANG2.TYPE_ARGUMENTS);
            if(name2.getLabel().equals("Array") && typeArguments2 != null && typeArguments2.getChildren().size() == 1) {
                //align Kotlin user_type -> [type_identifier 'Array', type_arguments -> type_projection -> type] with Java ArrayType -> [type, Dimension]
                Tree typeProjection2 = typeArguments2.getChild(0);
                if(!typeProjection2.getType().name.equals(LANG2.TYPE_PROJECTION) || typeProjection2.getChildren().size() != 1)
                    return;
                mappingStore.addMapping(type1, type2);
                mappingStore.addMapping(type1.getChild(1), name2);
                alignTypes(mappingStore, elementType1, typeProjection2.getChild(0), LANG1, LANG2, deferredFlattenings);
                //flatten type_projection and type_arguments, innermost first, so that each is still a child of its parent
                flattenDstChildKeepingMappings(deferredFlattenings, typeArguments2, typeProjection2);
                flattenDstChildKeepingMappings(deferredFlattenings, type2, typeArguments2);
            }
            else if(type2.getChildren().size() == 1 && elementType1.getType().name.equals(LANG1.PRIMITIVE_TYPE) && name2.getLabel().equals(kotlinTypeName(type1, LANG1))) {
                //align Kotlin user_type -> type_identifier 'ByteArray' with Java ArrayType -> [PrimitiveType 'byte', Dimension]
                mappingStore.addMapping(type1, type2);
                mappingStore.addMapping(elementType1, name2);
            }
        }
    }

    //the type identifiers of the Kotlin user_type before its type arguments, i.e., MockResponse.Builder -> user_type -> [type_identifier 'MockResponse', type_identifier 'Builder']
    private static List<Tree> leadingTypeIdentifiers(Tree type2, Constants LANG2) {
        List<Tree> typeIdentifiers2 = new ArrayList<>();
        for(Tree child2 : type2.getChildren()) {
            if(!child2.getType().name.equals(LANG2.TYPE_IDENTIFIER) || !child2.isLeaf())
                break;
            typeIdentifiers2.add(child2);
        }
        return typeIdentifiers2;
    }

    public static void handleModifierMapping(ExtendedMultiMappingStore mappingStore, Tree srcModifierTree, Tree dstModifierTree, Constants LANG1, Constants LANG2) {
        if(dstModifierTree.isLeaf()) {
            mappingStore.addMapping(srcModifierTree, dstModifierTree);
            return;
        }
        Tree modifier2 = TreeUtilFunctions.findChildByType(dstModifierTree, LANG2.MODIFIER);
        //other Kotlin modifiers are wrapped in the same way, e.g., inheritance_modifier -> inherit_modifier 'abstract'
        if(modifier2 == null && dstModifierTree.getChildren().size() == 1 && dstModifierTree.getChild(0).isLeaf()) {
            modifier2 = dstModifierTree.getChild(0);
        }
        if(modifier2 != null) {
            mappingStore.addMapping(srcModifierTree, modifier2);
            //align Kotlin declaration -> modifiers -> visibility_modifier -> visibility_modifier 'private' with Java declaration -> Modifier 'private'
            Tree modifiers2 = dstModifierTree.getParent();
            if(modifier2.isLeaf() && dstModifierTree.getChildren().size() == 1 && srcModifierTree.getParent() != null &&
                    modifiers2 != null && modifiers2.getType().name.equals(LANG2.MODIFIERS) && modifiers2.getParent() != null) {
                Tree declaration2 = modifiers2.getParent();
                boolean first = modifiers2.getChildPosition(dstModifierTree) == 0;
                removeDstMappings(mappingStore, dstModifierTree);
                modifiers2.getChildren().remove(dstModifierTree);
                int index = declaration2.getChildPosition(modifiers2);
                if(modifiers2.getChildren().isEmpty()) {
                    removeDstMappings(mappingStore, modifiers2);
                    declaration2.getChildren().set(index, modifier2);
                    modifier2.setParent(declaration2);
                }
                else {
                    updateRangeToChildren(modifiers2);
                    //keep the source code order of the modifiers
                    declaration2.insertChild(modifier2, first ? index : index + 1);
                }
            }
        }
    }

    //align Kotlin function_declaration -> modifiers -> class_modifier -> [@, user_type -> Synchronized] with Java MethodDeclaration -> Modifier 'synchronized'
    public static void handleSynchronizedMapping(ExtendedMultiMappingStore mappingStore, Tree srcOperationNode, Tree dstOperationNode, Constants LANG1, Constants LANG2) {
        handleModifierAnnotationMapping(mappingStore, srcOperationNode, dstOperationNode, LANG1.SYNCHRONIZED, "Synchronized", LANG1, LANG2);
    }

    //align Kotlin property_declaration -> modifiers -> class_modifier -> [@, user_type -> Volatile] with Java FieldDeclaration -> Modifier 'volatile'
    public static void handleVolatileMapping(ExtendedMultiMappingStore mappingStore, Tree srcFieldDeclaration, Tree dstFieldDeclaration, Constants LANG1, Constants LANG2) {
        handleModifierAnnotationMapping(mappingStore, srcFieldDeclaration, dstFieldDeclaration, LANG1.VOLATILE, "Volatile", LANG1, LANG2);
    }

    //the Kotlin annotation is the equivalent of the Java modifier, so it is labeled as the Java modifier
    private static void handleModifierAnnotationMapping(ExtendedMultiMappingStore mappingStore, Tree srcDeclaration, Tree dstDeclaration, String modifier, String annotationName, Constants LANG1, Constants LANG2) {
        Tree modifier1 = TreeUtilFunctions.findChildByTypeAndLabel(srcDeclaration, LANG1.MODIFIER, modifier, LANG1);
        Tree modifiers2 = TreeUtilFunctions.findChildByType(dstDeclaration, LANG2.MODIFIERS);
        if(modifier1 == null || modifiers2 == null)
            return;
        Tree annotation2 = null;
        for(Tree classModifier2 : TreeUtilFunctions.findChildrenByType(modifiers2, LANG2.CLASS_MODIFIER)) {
            Tree userType2 = TreeUtilFunctions.findChildByType(classModifier2, LANG2.USER_TYPE);
            if(TreeUtilFunctions.findChildByType(classModifier2, LANG2.AT) != null && userType2 != null && userType2.getChildren().size() == 1 &&
                    userType2.getChild(0).getLabel().equals(annotationName)) {
                annotation2 = classModifier2;
                break;
            }
        }
        if(annotation2 == null)
            return;
        for(Tree t : annotation2.getDescendants()) {
            removeDstMappings(mappingStore, t);
        }
        annotation2.getChildren().clear();
        annotation2.setLabel(modifier1.getLabel());
        liftFromModifiers(mappingStore, modifiers2, annotation2);
        mappingStore.addMapping(modifier1, annotation2);
    }

    //align Kotlin function_declaration -> modifiers -> member_modifier -> member_modifier 'override' with Java MethodDeclaration -> MarkerAnnotation -> SimpleName 'Override'
    public static void handleOverrideMapping(ExtendedMultiMappingStore mappingStore, Tree srcOperationNode, Tree dstOperationNode, Constants LANG1, Constants LANG2) {
        Tree annotation1 = null;
        for(Tree child1 : TreeUtilFunctions.findChildrenByType(srcOperationNode, LANG1.MARKER_ANNOTATION)) {
            if(child1.getChildren().size() == 1 && child1.getChild(0).getType().name.equals(LANG1.SIMPLE_NAME) && child1.getChild(0).getLabel().equals("Override")) {
                annotation1 = child1;
                break;
            }
        }
        Tree modifiers2 = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.MODIFIERS);
        if(annotation1 == null || modifiers2 == null)
            return;
        Tree override2 = null;
        for(Tree child2 : modifiers2.getChildren()) {
            if(child2.getChildren().size() == 1 && child2.getChild(0).isLeaf() && child2.getChild(0).getLabel().equals(LANG2.OVERRIDE)) {
                override2 = child2;
                break;
            }
        }
        if(override2 == null)
            return;
        //the override modifier is the Kotlin equivalent of the @Override annotation, so it is labeled as the Java annotation name
        Tree keyword2 = override2.getChild(0);
        removeDstMappings(mappingStore, override2);
        removeDstMappings(mappingStore, keyword2);
        keyword2.setLabel(annotation1.getChild(0).getLabel());
        liftFromModifiers(mappingStore, modifiers2, override2);
        mappingStore.addMapping(annotation1, override2);
        mappingStore.addMapping(annotation1.getChild(0), keyword2);
    }

    //align Java MethodDeclaration -> THROWS_KEYWORD 'throws' and the thrown types with Kotlin function_declaration -> modifiers -> annotation @Throws(X::class, ...),
    //the Kotlin annotation declaring the exceptions of a function for its Java callers, i.e., throws IOException -> @Throws(IOException::class)
    public static void handleThrowsMapping(ExtendedMultiMappingStore mappingStore, Tree srcOperationNode, Tree dstOperationNode, Constants LANG1, Constants LANG2) {
        Tree keyword1 = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.THROWS_KEYWORD);
        Tree modifiers2 = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.MODIFIERS);
        if(keyword1 == null || modifiers2 == null)
            return;
        Tree name2 = null;
        List<Tree> classLiterals2 = Collections.emptyList();
        for(Tree annotation2 : modifiers2.getChildren()) {
            Tree invocation2 = TreeUtilFunctions.findChildByType(annotation2, LANG2.CONSTRUCTOR_INVOCATION);
            Tree userType2 = invocation2 != null ? TreeUtilFunctions.findChildByType(invocation2, LANG2.USER_TYPE) : null;
            Tree lastName2 = userType2 != null && !userType2.getChildren().isEmpty() ? userType2.getChild(userType2.getChildren().size() - 1) : null;
            if(lastName2 != null && lastName2.getType().name.equals(LANG2.TYPE_IDENTIFIER) && lastName2.getLabel().equals("Throws")) {
                name2 = lastName2;
                Tree arguments2 = TreeUtilFunctions.findChildByType(invocation2, LANG2.METHOD_INVOCATION_ARGUMENTS);
                if(arguments2 != null)
                    classLiterals2 = TreeUtilFunctions.findChildrenByTypeRecursively(arguments2, LANG2.CALLABLE_REFERENCE);
                break;
            }
        }
        if(name2 == null)
            return;
        //the name of the annotation is the Kotlin equivalent of the throws keyword, so it is labeled as the Java keyword, like the override modifier
        removeDstMappings(mappingStore, name2);
        name2.setLabel(keyword1.getLabel());
        mappingStore.addMapping(keyword1, name2);
        //the thrown types follow the throws keyword, and each one is mapped to the class literal of the type with the same name
        List<Tree> children1 = srcOperationNode.getChildren();
        for(int i = children1.indexOf(keyword1) + 1; i < children1.size() && !children1.get(i).getType().name.equals(LANG1.BLOCK); i++) {
            Tree type1 = children1.get(i);
            List<Tree> names1 = leaves(type1);
            for(Tree classLiteral2 : classLiterals2) {
                if(classLiteral2.getChildren().isEmpty())
                    continue;
                List<Tree> names2 = leaves(classLiteral2.getChild(0));
                if(names1.isEmpty() || names2.isEmpty() || !names1.get(names1.size() - 1).getLabel().equals(names2.get(names2.size() - 1).getLabel()) || mappingStore.isDstMapped(classLiteral2))
                    continue;
                mappingStore.addMapping(type1, classLiteral2);
                for(int k = 1; k <= Math.min(names1.size(), names2.size()) && names1.get(names1.size() - k).getLabel().equals(names2.get(names2.size() - k).getLabel()); k++) {
                    removeDstMappings(mappingStore, names2.get(names2.size() - k));
                    mappingStore.addMapping(names1.get(names1.size() - k), names2.get(names2.size() - k));
                }
                break;
            }
        }
    }

    //align the Java super-types, which follow extends or implements, with the Kotlin super-types, which all follow the colon,
    //i.e., class A extends B implements C -> class A : B(), C, pairing the types by name, and then the remaining ones in source code order,
    //i.e., the changed superclass NamedRunnable -> Runnable; the extends and implements keywords have no Kotlin counterpart
    public static void handleSuperTypesMapping(ExtendedMultiMappingStore mappingStore, Tree srcTypeDeclaration, Tree dstTypeDeclaration,
            Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        List<Tree> types1 = new ArrayList<>();
        boolean inheritance = false;
        for(Tree child1 : srcTypeDeclaration.getChildren()) {
            if(child1.getType().name.equals(LANG1.TYPE_INHERITANCE_KEYWORD))
                inheritance = true;
            else if(inheritance && child1.getType().name.endsWith("Type"))
                types1.add(child1);
            else if(inheritance)
                break;
        }
        List<Tree> types2 = new ArrayList<>();
        for(Tree child2 : dstTypeDeclaration.getChildren()) {
            if(child2.getType().name.equals(LANG2.DELEGATION_SPECIFIER)) {
                Tree type2 = superType(child2, LANG2);
                if(type2 != null)
                    types2.add(type2);
            }
        }
        if(types1.isEmpty() || types2.isEmpty())
            return;
        List<Pair<Tree, Tree>> pairs = new ArrayList<>();
        for(Tree type1 : new ArrayList<>(types1)) {
            String name1 = superTypeName(type1, LANG1);
            for(Tree type2 : types2) {
                if(name1 != null && name1.equals(superTypeName(type2, LANG2))) {
                    pairs.add(new Pair<>(type1, type2));
                    types1.remove(type1);
                    types2.remove(type2);
                    break;
                }
            }
        }
        for(int i = 0; i < Math.min(types1.size(), types2.size()); i++)
            pairs.add(new Pair<>(types1.get(i), types2.get(i)));
        for(Pair<Tree, Tree> pair : pairs) {
            if(!mappingStore.isSrcMapped(pair.first) && !mappingStore.isDstMapped(pair.second))
                handleTypeMapping(mappingStore, pair.first, pair.second, LANG1, LANG2, deferredFlattenings);
        }
    }

    //the type of the Kotlin super-type entry, which is a constructor call for a superclass with a constructor, i.e., B in B() and C in C
    private static Tree superType(Tree delegationSpecifier2, Constants LANG2) {
        Tree type2 = TreeUtilFunctions.findChildByType(delegationSpecifier2, LANG2.USER_TYPE);
        if(type2 == null) {
            Tree invocation2 = TreeUtilFunctions.findChildByType(delegationSpecifier2, LANG2.CONSTRUCTOR_INVOCATION);
            if(invocation2 != null)
                type2 = TreeUtilFunctions.findChildByType(invocation2, LANG2.USER_TYPE);
        }
        return type2;
    }

    //the simple name of the super-type without its type arguments, i.e., Handler in Http2Reader.Handler and List in List<String>
    private static String superTypeName(Tree type, Constants LANG) {
        Tree base = type.getType().name.equals(LANG.PARAMETERIZED_TYPE) && !type.getChildren().isEmpty() ? type.getChild(0) : type;
        if(base.getType().name.equals(LANG.USER_TYPE)) {
            String name = null;
            for(Tree child : base.getChildren())
                if(child.getType().name.equals(LANG.TYPE_IDENTIFIER))
                    name = child.getLabel();
            return name;
        }
        List<Tree> names = leaves(base);
        return names.isEmpty() ? null : names.get(names.size() - 1).getLabel();
    }

    //the leaves of the tree in source code order
    private static List<Tree> leaves(Tree tree) {
        List<Tree> leaves = new ArrayList<>();
        for(Tree t : tree.preOrder())
            if(t.isLeaf())
                leaves.add(t);
        return leaves;
    }

    //moves the modifier from the Kotlin modifiers to the declaration, keeping the source code order of the annotations and modifiers
    private static void liftFromModifiers(ExtendedMultiMappingStore mappingStore, Tree modifiers2, Tree modifier2) {
        Tree declaration2 = modifiers2.getParent();
        boolean first = modifiers2.getChildPosition(modifier2) == 0;
        modifiers2.getChildren().remove(modifier2);
        int index = declaration2.getChildPosition(modifiers2);
        if(modifiers2.getChildren().isEmpty()) {
            removeDstMappings(mappingStore, modifiers2);
            declaration2.getChildren().set(index, modifier2);
        }
        else {
            updateRangeToChildren(modifiers2);
            declaration2.insertChild(modifier2, first ? index : index + 1);
        }
        modifier2.setParent(declaration2);
    }

    //align Kotlin property_declaration -> [name, =, initializer] with Java ExpressionStatement -> Assignment -> [name, =, expression],
    //when the assignment is moved to the initializer of the assigned property, i.e., client = builder.client; -> val client: Boolean = builder.client
    public static boolean handleAssignmentToInitializerMapping(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, Tree dstInitializer, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(!srcStatementNode.getType().name.equals(LANG1.EXPRESSION_STATEMENT) || srcStatementNode.getChildren().size() != 1)
            return false;
        Tree assignment1 = srcStatementNode.getChild(0);
        if(!assignment1.getType().name.equals(LANG1.ASSIGNMENT) || assignment1.getChildren().size() != 3 ||
                !assignment1.getChild(1).getType().name.equals(LANG1.ASSIGNMENT_OPERATOR))
            return false;
        Tree declaration2 = dstInitializer.getParent();
        if(declaration2 == null || !declaration2.getType().name.equals(LANG2.FIELD_DECLARATION))
            return false;
        int index2 = declaration2.getChildPosition(dstInitializer);
        if(index2 < 1 || !declaration2.getChild(index2 - 1).getType().name.equals(LANG2.AFFECTATION_OPERATOR))
            return false;
        Tree operator1 = assignment1.getChild(1);
        Tree operator2 = declaration2.getChild(index2 - 1);
        if(!mappingStore.isDstMapped(operator2))
            mappingStore.addMapping(operator1, operator2);
        Tree expression1 = assignment1.getChild(2);
        mappingStore.addMapping(expression1, dstInitializer);
        handleLeafMapping(mappingStore, expression1, dstInitializer, LANG1, LANG2, deferredFlattenings);
        return true;
    }

    //align Kotlin call_expression -> [simple_identifier, call_suffix -> annotated_lambda -> lambda_literal -> statements -> stmt*] with Java TryStatement -> [try, Block -> stmt*, CatchClause*],
    //when the try statement is replaced with a call to a function taking the try block as lambda, i.e., try {...} catch (IOException ignored) {} -> ignoreIoExceptions {...}
    //also aligns Kotlin call_expression -> [navigation_expression -> [receiver, navigation_suffix -> use], call_suffix -> annotated_lambda -> lambda_literal -> [lambda_parameters, ->, statements]]
    //with Java TryStatement -> [try, VariableDeclarationExpression*, Block], i.e., try (BufferedSink sink = Okio.buffer(stream.getSink())) {...} -> stream.getSink().buffer().use { sink -> ...}
    private static void handleTryToLambdaCallMapping(ExtendedMultiMappingStore mappingStore, Tree try1, Tree call2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(call2.getChildren().size() != 2)
            return;
        Tree name2 = call2.getChild(0);
        Tree suffix2 = call2.getChild(1);
        boolean useCall2 = useCallName2(call2, LANG2) != null;
        if(useCall2) {
            name2 = useCallName2(call2, LANG2);
        }
        if(!name2.getType().name.equals(LANG2.SIMPLE_NAME) || !suffix2.getType().name.equals(LANG2.CALL_SUFFIX) || suffix2.getChildren().size() != 1)
            return;
        Tree annotatedLambda2 = suffix2.getChild(0);
        if(!annotatedLambda2.getType().name.equals(LANG2.ANNOTATED_LAMBDA) || annotatedLambda2.getChildren().size() != 1 ||
                !annotatedLambda2.getChild(0).getType().name.equals(LANG2.LAMBDA_LITERAL))
            return;
        Tree lambdaLiteral2 = annotatedLambda2.getChild(0);
        Tree statements2 = TreeUtilFunctions.findChildByType(lambdaLiteral2, LANG2.STATEMENTS);
        Tree block1 = TreeUtilFunctions.findChildByType(try1, LANG1.BLOCK);
        if(block1 == null || statements2 == null)
            return;
        //align call_expression -> call_suffix -> annotated_lambda -> lambda_literal with Java TryStatement -> Block
        flattenDstChild(mappingStore, deferredFlattenings, call2, suffix2);
        flattenDstChild(mappingStore, deferredFlattenings, call2, annotatedLambda2);
        //align lambda_literal -> statements -> stmt* with Java Block -> stmt*, as in function_body and control_structure_body including the braces of the block
        flattenDstChild(mappingStore, deferredFlattenings, lambdaLiteral2, statements2);
        removeDstMappingsOfCounterpart(mappingStore, deferredFlattenings, lambdaLiteral2, try1);
        mappingStore.addMapping(block1, lambdaLiteral2);
        //the try keyword is not in the Java tree, so a leaf is added for it, which is updated to the name of the Kotlin function
        Tree keyword1 = TreeUtilFunctions.findChildByType(try1, LANG1.TRY_KEYWORD);
        if(keyword1 == null) {
            keyword1 = new DefaultTree(TypeSet.type(LANG1.TRY_KEYWORD), LANG1.TRY_KEYWORD);
            keyword1.setPos(try1.getPos());
            keyword1.setLength(LANG1.TRY_KEYWORD.length());
            try1.insertChild(keyword1, 0);
            keyword1.setParent(try1);
        }
        if(!mappingStore.isDstMapped(name2)) {
            mappingStore.addMapping(keyword1, name2);
        }
        if(useCall2) {
            alignTryResourcesWithUseCalls(mappingStore, try1, call2, LANG1, LANG2, deferredFlattenings);
        }
    }

    //the use name of Kotlin call_expression -> [navigation_expression -> [receiver, navigation_suffix -> use], call_suffix -> annotated_lambda]
    private static Tree useCallName2(Tree call2, Constants LANG2) {
        if(!call2.getType().name.equals(LANG2.METHOD_INVOCATION) || call2.getChildren().size() != 2)
            return null;
        Tree navigation2 = call2.getChild(0);
        if(!navigation2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) || navigation2.getChildren().size() != 2)
            return null;
        Tree suffix2 = navigation2.getChild(1);
        if(!suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) || suffix2.getChildren().size() != 1 || !suffix2.getChild(0).getLabel().equals("use"))
            return null;
        return suffix2.getChild(0);
    }

    //the lambda parameter name of Kotlin call_expression -> [..., call_suffix -> annotated_lambda -> lambda_literal -> lambda_parameters -> variable_declaration -> name],
    //or call_expression -> [..., lambda_literal -> ...] if the call_suffix and annotated_lambda are already flattened (see handleTryToLambdaCallMapping)
    private static Tree lambdaParameterName2(Tree call2, Constants LANG2) {
        Tree lambdaLiteral2 = call2.getChild(1);
        if(lambdaLiteral2.getType().name.equals(LANG2.CALL_SUFFIX) && lambdaLiteral2.getChildren().size() == 1) {
            lambdaLiteral2 = lambdaLiteral2.getChild(0);
        }
        if(lambdaLiteral2.getType().name.equals(LANG2.ANNOTATED_LAMBDA) && lambdaLiteral2.getChildren().size() == 1) {
            lambdaLiteral2 = lambdaLiteral2.getChild(0);
        }
        if(!lambdaLiteral2.getType().name.equals(LANG2.LAMBDA_LITERAL))
            return null;
        Tree parameters2 = TreeUtilFunctions.findChildByType(lambdaLiteral2, LANG2.LAMBDA_PARAMETERS);
        if(parameters2 == null || parameters2.getChildren().size() != 1)
            return null;
        Tree declaration2 = parameters2.getChild(0);
        Tree name2 = declaration2.getType().name.equals(LANG2.VARIABLE_DECLARATION) ? TreeUtilFunctions.findChildByType(declaration2, LANG2.SIMPLE_NAME) : null;
        return name2;
    }

    //align each Java try resource VariableDeclarationExpression -> [type, VariableDeclarationFragment -> [name, initializer]] with the Kotlin use call having
    //the resource as receiver and lambda parameter, which is either the use call mapped to the try statement, or an enclosing/nested use call for multiple resources,
    //i.e., try (BufferedSink sink = Okio.buffer(stream.getSink()); BufferedSource source = Okio.buffer(stream.getSource())) {...} ->
    //stream.getSink().buffer().use { sink -> stream.getSource().buffer().use { source -> ...} }
    private static void alignTryResourcesWithUseCalls(ExtendedMultiMappingStore mappingStore, Tree try1, Tree call2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        List<Tree> useCalls2 = new ArrayList<>();
        for(Tree t2 = call2; t2 != null; t2 = t2.getParent()) {
            if(useCallName2(t2, LANG2) != null) {
                useCalls2.add(t2);
            }
        }
        for(Tree t2 : TreeUtilFunctions.findChildrenByTypeRecursively(call2, LANG2.METHOD_INVOCATION)) {
            if(t2 != call2 && useCallName2(t2, LANG2) != null) {
                useCalls2.add(t2);
            }
        }
        for(Tree resource1 : try1.getChildren()) {
            if(!resource1.getType().name.equals(LANG1.VARIABLE_DECLARATION_EXPRESSION))
                continue;
            Tree fragment1 = TreeUtilFunctions.findChildByType(resource1, LANG1.VARIABLE_DECLARATION_FRAGMENT);
            if(fragment1 == null || fragment1.getChildren().size() != 2)
                continue;
            Tree name1 = fragment1.getChild(0);
            Tree initializer1 = fragment1.getChild(1);
            for(Tree useCall2 : useCalls2) {
                Tree parameterName2 = lambdaParameterName2(useCall2, LANG2);
                if(parameterName2 != null && parameterName2.getLabel().equals(name1.getLabel())) {
                    mappingStore.addMapping(name1, parameterName2);
                    //the use receiver is the resource initializer
                    handleLeafMapping(mappingStore, initializer1, useCall2.getChild(0).getChild(0), LANG1, LANG2, deferredFlattenings);
                    break;
                }
            }
        }
    }

    //align Kotlin annotated_lambda -> lambda_literal -> statements -> stmt* with
    //Java ClassInstanceCreation -> AnonymousClassDeclaration -> MethodDeclaration -> Block -> stmt*, when the anonymous class is replaced with a lambda,
    //i.e., new NamedRunnable("OkHttp %s", connectionName) { public void execute() {...} } -> tryExecute("OkHttp $connectionName") {...}
    //the body of the anonymous class becomes the lambda, while the method, including the braces of its body, is deleted
    //if the anonymous class declares more methods, which are moved to the container class, the body of the method replaced with the lambda becomes the lambda,
    //i.e., new NamedRunnable("MockWebServer %s", port) { protected void execute() {...} private void acceptConnections() {...} } -> execute("MockWebServer $port") {...}
    public static void handleAnonymousToLambdaMapping(ExtendedMultiMappingStore mappingStore, Tree anonymousClass1, Tree anonymousMethod1, Tree lambda2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(anonymousClass1 == null || !anonymousClass1.getType().name.equals(LANG1.ANONYMOUS_CLASS_DECLARATION) || lambda2 == null)
            return;
        //the method replaced with the lambda, i.e., execute() of NamedRunnable
        if(anonymousMethod1 == null || anonymousMethod1.getParent() != anonymousClass1 || !anonymousMethod1.getType().name.equals(LANG1.METHOD_DECLARATION))
            return;
        boolean singleMethod = TreeUtilFunctions.findChildrenByType(anonymousClass1, LANG1.METHOD_DECLARATION).size() == 1;
        Tree lambdaLiteral2 = lambda2;
        if(lambdaLiteral2.getType().name.equals(LANG2.ANNOTATED_LAMBDA))
            lambdaLiteral2 = TreeUtilFunctions.findChildByType(lambdaLiteral2, LANG2.LAMBDA_LITERAL);
        else if(lambdaLiteral2.getType().name.equals(LANG2.STATEMENTS))
            lambdaLiteral2 = lambdaLiteral2.getParent();
        if(lambdaLiteral2 == null || !lambdaLiteral2.getType().name.equals(LANG2.LAMBDA_LITERAL))
            return;
        Tree block1 = TreeUtilFunctions.findChildByType(anonymousMethod1, LANG1.BLOCK);
        Tree trailingLambdaLiteral2 = findTrailingLambdaOfMappedCall(mappingStore, anonymousClass1.getParent(), LANG1, LANG2);
        if(trailingLambdaLiteral2 != null) {
            //the lambda passed to the call having the anonymous class as argument, i.e., pushExecutorExecute(new NamedRunnable(...) {...}) -> pushExecutor.execute(...) {...}
            lambdaLiteral2 = trailingLambdaLiteral2;
        }
        else if(block1 != null && mappingStore.isSrcMapped(block1)) {
            //the lambda, whose body is mapped to the body of the method, replaces the anonymous class
            Tree mappedLambdaLiteral2 = null;
            for(Tree dst : mappingStore.getDsts(block1)) {
                if(dst.getType().name.equals(LANG2.STATEMENTS) && dst.getParent() != null && dst.getParent().getType().name.equals(LANG2.LAMBDA_LITERAL)) {
                    mappedLambdaLiteral2 = dst.getParent();
                    break;
                }
            }
            if(mappedLambdaLiteral2 == null)
                return;
            lambdaLiteral2 = mappedLambdaLiteral2;
        }
        //the method, including its body, has no counterpart in the lambda
        removeSrcMappings(mappingStore, anonymousMethod1);
        if(block1 != null)
            removeSrcMappings(mappingStore, block1);
        //align lambda_literal -> statements -> stmt* with the statements of the method body
        Tree statements2 = TreeUtilFunctions.findChildByType(lambdaLiteral2, LANG2.STATEMENTS);
        if(statements2 != null) {
            removeDstMappings(mappingStore, statements2);
            flattenChild(lambdaLiteral2, statements2);
        }
        removeDstMappings(mappingStore, lambdaLiteral2);
        if(singleMethod)
            mappingStore.addMapping(anonymousClass1, lambdaLiteral2);
        else if(block1 != null)
            mappingStore.addMapping(block1, lambdaLiteral2);
        Tree classInstanceCreation1 = anonymousClass1.getParent();
        Tree annotatedLambda2 = lambdaLiteral2.getParent();
        if(classInstanceCreation1 != null && annotatedLambda2 != null && classInstanceCreation1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION) &&
                annotatedLambda2.getType().name.equals(LANG2.ANNOTATED_LAMBDA)) {
            mappingStore.addMapping(classInstanceCreation1, annotatedLambda2);
            //match the arguments of the anonymous class creation with the arguments of the call having the trailing lambda,
            //which are not matched by handleLeafMapping, if the other methods of the anonymous class contain string literals
            Tree arguments1 = classInstanceCreation1.getParent();
            Tree call2 = annotatedLambda2.getParent();
            while(call2 != null && !call2.getType().name.equals(LANG2.METHOD_INVOCATION))
                call2 = call2.getParent();
            if(arguments1 != null && arguments1.getType().name.equals(LANG1.METHOD_INVOCATION_ARGUMENTS) && call2 != null)
                handleAnonymousArgumentReplacedWithLambda(mappingStore, arguments1.getParent(), call2, LANG1, LANG2, deferredFlattenings);
        }
    }

    //the Java name negated in the Kotlin inverted condition, i.e., if (started) throw ... -> check(!started) {...}
    //the Java name is matched with the same Kotlin name inside the negation, instead of the negation, i.e., the value_argument -> prefix_expression -> [!, started]
    public static boolean handleNameReplacedWithNegatedName(ExtendedMultiMappingStore mappingStore, Tree name1, Tree negation2, Constants LANG1, Constants LANG2) {
        if(!name1.getType().name.equals(LANG1.SIMPLE_NAME))
            return false;
        Tree prefix2 = negation2;
        if(prefix2.getType().name.equals(LANG2.VALUE_ARGUMENT) && prefix2.getChildren().size() == 1)
            prefix2 = prefix2.getChild(0);
        if(!prefix2.getType().name.equals(LANG2.PREFIX_EXPRESSION) || prefix2.getChildren().size() != 2 || !prefix2.getChild(0).getLabel().equals(LANG2.NOT_PREFIX_OPERATOR))
            return false;
        Tree name2 = prefix2.getChild(1);
        if(!name2.getType().name.equals(LANG2.SIMPLE_NAME) || !name2.getLabel().equals(name1.getLabel()))
            return false;
        if(!mappingStore.isSrcMapped(name1) && !mappingStore.isDstMapped(name2))
            mappingStore.addMapping(name1, name2);
        return true;
    }

    //align the Java InfixExpression -> [operand, ==, constant] with the Kotlin when_condition -> constant, when the if-else-if chain is replaced with the when with subject,
    //i.e., if (response.getSocketPolicy() == DISCONNECT_AT_END) {...} else if (...) -> when (response.getSocketPolicy()) { DISCONNECT_AT_END -> {...} ... }
    //the other operand of each if condition becomes the when subject, i.e., a multi-mapping of response.getSocketPolicy() to the when subject
    public static boolean handleEqualityOperandToWhenCondition(ExtendedMultiMappingStore mappingStore, Tree constant1, Tree condition2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(!condition2.getType().name.equals(LANG2.WHEN_CONDITION) || condition2.getChildren().size() != 1)
            return false;
        Tree constant2 = condition2.getChild(0);
        Tree infix1 = constant1.getParent();
        if(infix1 == null || !infix1.getType().name.equals(LANG1.INFIX_EXPRESSION) || infix1.getChildren().size() != 3 ||
                !constant1.isLeaf() || !constant2.isLeaf() || !constant1.getLabel().equals(constant2.getLabel()))
            return false;
        mappingStore.addMapping(infix1, condition2);
        mappingStore.addMapping(constant1, constant2);
        Tree entry2 = condition2.getParent();
        Tree when2 = entry2 != null ? entry2.getParent() : null;
        Tree subject2 = when2 != null ? TreeUtilFunctions.findChildByType(when2, LANG2.WHEN_SUBJECT) : null;
        if(subject2 != null && subject2.getChildren().size() == 1) {
            Tree operand1 = infix1.getChild(0) == constant1 ? infix1.getChild(2) : infix1.getChild(0);
            mappingStore.addMapping(operand1, subject2.getChild(0));
            handleLeafMapping(mappingStore, operand1, subject2.getChild(0), LANG1, LANG2, deferredFlattenings);
        }
        return true;
    }

    //Java PostfixExpression -> [operand, ++] and Kotlin postfix_expression -> [operand, ++]
    private static void alignPostfixOperator(ExtendedMultiMappingStore mappingStore, Tree postfix1, Tree postfix2, Constants LANG1, Constants LANG2) {
        if(!postfix2.getType().name.equals(LANG2.KOTLIN_POSTFIX_EXPRESSION) || postfix1.getChildren().size() != 2 || postfix2.getChildren().size() != 2)
            return;
        Tree operator1 = postfix1.getChild(1);
        Tree operator2 = postfix2.getChild(1);
        if(operator1.getType().name.equals(LANG1.POSTFIX_EXPRESSION_OPERATOR) && operator1.getLabel().equals(operator2.getLabel())) {
            mappingStore.addMapping(operator1, operator2);
        }
    }

    //the Kotlin name may be a wrapper of a soft keyword, i.e., simple_identifier -> value in val value = streamHeaders.value(i)
    //the soft keyword takes the place of the wrapper, so that the mapped name is not moved inside the wrapper
    private static void addNameMapping(ExtendedMultiMappingStore mappingStore, Tree name1, Tree name2, DeferredFlattenings deferredFlattenings) {
        if(name2.getChildren().size() > 0) {
            mappingStore.addMapping(name1, name2.getChild(0));
            if(name2.getParent() != null)
                flattenDstChildKeepingMappings(deferredFlattenings, name2.getParent(), name2);
        }
        else
            mappingStore.addMapping(name1, name2);
    }

    private static String nameLabel(Tree name2) {
        return name2.getChildren().size() > 0 ? name2.getChild(0).getLabel() : name2.getLabel();
    }

    public static void handleFunctionBodyMapping(ExtendedMultiMappingStore mappingStore, Tree srcOperationNode, Tree dstOperationNode, Constants LANG1, Constants LANG2) {
        Pair<Tree,Tree> matched = Helpers.findPairOfType(srcOperationNode,dstOperationNode,LANG1.BLOCK,LANG2.FUNCTION_BODY);
        if (matched != null) {
            Tree functionBody = matched.second;
            //align function_body -> statements -> stmt* with Java Block -> stmt*
            flattenChild(functionBody, TreeUtilFunctions.findChildByType(functionBody, LANG2.STATEMENTS));
            //align control_structure_body -> statements -> stmt* with Java Block -> stmt*
            for (Tree controlStructureBody : TreeUtilFunctions.findChildrenByTypeRecursively(functionBody, LANG2.CONTROL_STRUCTURE_BODY)) {
                flattenChild(controlStructureBody, TreeUtilFunctions.findChildByType(controlStructureBody, LANG2.STATEMENTS));
            }
            mappingStore.addMapping(matched.first, functionBody);
        }
        //align function_declaration -> function_value_parameters -> parameter* with Java MethodDeclaration -> SingleVariableDeclaration*
        flattenChild(dstOperationNode, TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.FUNCTION_PARAMETERS));
        //align function names that are soft keywords, i.e., simple_identifier -> class_modifier 'data', with Java SimpleName 'data'
        Tree name1 = TreeUtilFunctions.findChildByType(srcOperationNode, LANG1.SIMPLE_NAME);
        Tree name2 = TreeUtilFunctions.findChildByType(dstOperationNode, LANG2.SIMPLE_NAME);
        if(name1 != null && name2 != null && name2.getLabel().isEmpty() && name2.getChildren().size() == 1 && name2.getChild(0).isLeaf() &&
                name2.getChild(0).getLabel().equals(name1.getLabel())) {
            removeDstMappings(mappingStore, name2.getChild(0));
            name2.setLabel(name2.getChild(0).getLabel());
            name2.getChildren().clear();
            mappingStore.addMapping(name1, name2);
        }
    }

    //the Kotlin assignment, or the only assignment in a brace-less control_structure_body, i.e., else -> socket = raw
    private static Tree kotlinAssignment(Tree dstStatementNode, Constants LANG2) {
        if(dstStatementNode.getType().name.equals(LANG2.ASSIGNMENT))
            return dstStatementNode;
        if(dstStatementNode.getType().name.equals(LANG2.CONTROL_STRUCTURE_BODY) && dstStatementNode.getChildren().size() == 1 &&
                dstStatementNode.getChild(0).getType().name.equals(LANG2.ASSIGNMENT))
            return dstStatementNode.getChild(0);
        return null;
    }

    private static boolean isJumpKeywordWithAlignedChildren(Tree statement1, Tree jumpExpression2, Constants LANG1, Constants LANG2) {
        String keyword = statement1.getType().name.equals(LANG1.THROW_STATEMENT) ? "throw" : "return";
        return statement1.getChildren().size() <= 1 && jumpExpression2.getChildren().size() == statement1.getChildren().size() + 1 &&
                jumpExpression2.getChild(0).getType().name.equals(LANG2.JUMP_KEYWORD) && jumpExpression2.getChild(0).getLabel().equals(keyword);
    }

    //shrinks the source code range of a node to cover only its remaining children
    private static void updateRangeToChildren(Tree tree) {
        if(!tree.getChildren().isEmpty()) {
            int start = tree.getChild(0).getPos();
            int end = tree.getChild(tree.getChildren().size() - 1).getEndPos();
            tree.setPos(start);
            tree.setLength(end - start);
        }
    }

    private static void removeSrcMappings(ExtendedMultiMappingStore mappingStore, Tree src) {
        Set<Tree> dsts = mappingStore.getDsts(src);
        if(dsts != null) {
            for(Tree dst : new ArrayList<>(dsts)) {
                mappingStore.removeMapping(src, dst);
            }
        }
    }

    private static void removeDstMappings(ExtendedMultiMappingStore mappingStore, Tree dst) {
        Set<Tree> srcs = mappingStore.getSrcs(dst);
        if(srcs != null) {
            for(Tree src : new ArrayList<>(srcs)) {
                mappingStore.removeMapping(src, dst);
            }
        }
    }

    //returns the receiver of Java [ExpressionStatement|MethodInvocation] -> [METHOD_INVOCATION_RECEIVER -> SimpleName, SimpleName, ...],
    //if the matching Kotlin call_expression -> [simple_identifier, ...] has no receiver and is inside a lambda, i.e., the lambda of a scope function like apply
    private static Tree findImplicitReceiver(Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2) {
        Tree invocation1 = srcStatementNode;
        if(invocation1.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && invocation1.getChildren().size() == 1 &&
                invocation1.getChild(0).getType().name.equals(LANG1.METHOD_INVOCATION)) {
            invocation1 = invocation1.getChild(0);
        }
        if(!invocation1.getType().name.equals(LANG1.EXPRESSION_STATEMENT) && !invocation1.getType().name.equals(LANG1.METHOD_INVOCATION))
            return null;
        if(invocation1.getChildren().size() < 2 || !dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION) || dstStatementNode.getChildren().isEmpty())
            return null;
        Tree receiver1 = invocation1.getChild(0);
        Tree name1 = invocation1.getChild(1);
        if(!receiver1.getType().name.equals(LANG1.METHOD_INVOCATION_RECEIVER) || receiver1.getChildren().size() != 1 ||
                !receiver1.getChild(0).getType().name.equals(LANG1.SIMPLE_NAME) || !name1.getType().name.equals(LANG1.SIMPLE_NAME))
            return null;
        Tree name2 = dstStatementNode.getChild(0);
        if(!name2.getType().name.equals(LANG2.SIMPLE_NAME))
            return null;
        //soft keywords, like set, are wrapped in the simple_identifier
        String label2 = name2.getLabel().isEmpty() && name2.getChildren().size() == 1 ? name2.getChild(0).getLabel() : name2.getLabel();
        if(!name1.getLabel().equals(label2) || TreeUtilFunctions.getParentUntilType(dstStatementNode, LANG2.LAMBDA_LITERAL) == null)
            return null;
        return receiver1.getChild(0);
    }

    //the Kotlin call apply, whose receiver corresponds to the initializer of the Java variable declaration, i.e., RealCall call = new RealCall(x); -> return RealCall(x).apply {...}
    private static Tree findApplyCallWithInitializerReceiver(Tree srcStatementNode, Tree dstStatementNode, Constants LANG1, Constants LANG2) {
        if(!srcStatementNode.getType().name.equals(LANG1.VARIABLE_DECLARATION_STATEMENT))
            return null;
        Tree fragment1 = TreeUtilFunctions.findChildByType(srcStatementNode, LANG1.VARIABLE_DECLARATION_FRAGMENT);
        if(fragment1 == null || fragment1.getChildren().size() < 2)
            return null;
        Tree initializer1 = fragment1.getChild(fragment1.getChildren().size() - 1);
        if(!initializer1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION) && !initializer1.getType().name.equals(LANG1.METHOD_INVOCATION))
            return null;
        List<Tree> calls2 = TreeUtilFunctions.findChildrenByTypeRecursively(dstStatementNode, LANG2.METHOD_INVOCATION);
        if(dstStatementNode.getType().name.equals(LANG2.METHOD_INVOCATION)) {
            calls2.add(0, dstStatementNode);
        }
        for(Tree call2 : calls2) {
            Tree navigation2 = call2.getChildren().size() > 0 ? call2.getChild(0) : null;
            if(navigation2 != null && navigation2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) && navigation2.getChildren().size() > 0 &&
                    navigation2.getChild(0).getType().name.equals(LANG2.METHOD_INVOCATION) && findApplyName(call2, LANG2) != null) {
                return call2;
            }
        }
        return null;
    }

    //the apply name in call_expression -> [navigation_expression -> [receiver, navigation_suffix -> apply], call_suffix],
    //or call_expression -> [navigation_expression -> receiver, apply, call_suffix], if the navigation_suffix is already moved by a previous mapping of the same statement
    private static Tree findApplyName(Tree call2, Constants LANG2) {
        Tree navigation2 = call2.getChild(0);
        Tree last2 = navigation2.getChild(navigation2.getChildren().size() - 1);
        if(last2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) && last2.getChildren().size() == 1 && last2.getChild(0).getLabel().equals("apply")) {
            return last2.getChild(0);
        }
        if(call2.getChildren().size() > 1 && call2.getChild(1).getType().name.equals(LANG2.SIMPLE_NAME) && call2.getChild(1).getLabel().equals("apply")) {
            return call2.getChild(1);
        }
        return null;
    }

    //maps the Java assigned field qualified with a variable to the Kotlin assigned field inside a lambda, whose receiver is implicit, i.e., call.transmitter -> transmitter
    //returns the name of the variable, after removing the Java receiver and field names from children1, and the Kotlin field name from children2
    private static String alignImplicitReceiverFieldAssignment(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, Tree dstStatementNode, List<Tree> children1, List<Tree> children2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(!srcStatementNode.getType().name.equals(LANG1.EXPRESSION_STATEMENT) || !dstStatementNode.getType().name.equals(LANG2.ASSIGNMENT) ||
                srcStatementNode.getChildren().isEmpty() || dstStatementNode.getChildren().isEmpty() ||
                TreeUtilFunctions.getParentUntilType(dstStatementNode, LANG2.LAMBDA_LITERAL) == null)
            return null;
        //the Assignment, or the statement if the Assignment is already flattened by a previous mapping of the same statement
        Tree assignment1 = srcStatementNode.getChild(0).getType().name.equals(LANG1.ASSIGNMENT) ? srcStatementNode.getChild(0) : srcStatementNode;
        Tree target1 = assignment1.getChild(0);
        if(!target1.getType().name.equals(LANG1.QUALIFIED_NAME) || target1.getChildren().size() != 2 || !target1.getChild(0).getType().name.equals(LANG1.SIMPLE_NAME) ||
                assignment1.getChildren().size() < 2 || !assignment1.getChild(1).getType().name.equals(LANG1.ASSIGNMENT_OPERATOR))
            return null;
        Tree receiverName1 = target1.getChild(0);
        Tree fieldName1 = target1.getChild(1);
        Tree target2 = dstStatementNode.getChild(0);
        if(target2.getType().name.equals(LANG2.DIRECTLY_ASSIGNABLE_EXPRESSION) && target2.getChildren().size() == 1) {
            target2 = target2.getChild(0);
        }
        if(!target2.getType().name.equals(LANG2.SIMPLE_NAME) || !target2.getLabel().equals(fieldName1.getLabel()))
            return null;
        //the receiver has no Kotlin counterpart, so the qualified name is flattened, and the field name is matched (or the flattening is deferred)
        mappingStore.addMapping(fieldName1, target2);
        flattenSrcChildKeepingMappings(deferredFlattenings, assignment1, target1);
        children1.remove(receiverName1);
        children1.remove(fieldName1);
        children2.remove(target2);
        return receiverName1.getLabel();
    }

    private static boolean isInsideNavigationExpression(Tree t, Tree statement, Constants LANG2) {
        for(Tree parent = t.getParent(); parent != null && parent != statement.getParent(); parent = parent.getParent()) {
            if(parent.getType().name.equals(LANG2.NAVIGATION_EXPRESSION))
                return true;
        }
        return false;
    }

    //checks if name2 is the name of a called function, i.e., call_expression -> [navigation_expression -> [receiver, navigation_suffix -> name2], value_arguments]
    private static boolean isCallName2(Tree name2, Constants LANG2) {
        Tree suffix2 = name2.getParent();
        if(suffix2 == null || !suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX))
            return false;
        Tree navigation2 = suffix2.getParent();
        Tree call2 = navigation2 != null ? navigation2.getParent() : null;
        return call2 != null && call2.getType().name.equals(LANG2.METHOD_INVOCATION) && call2.getChild(0) == navigation2;
    }

    //checks if name is one of the dot-separated segments of qualifiedName, i.e., e is not a segment of ErrorCode.PROTOCOL_ERROR
    //maps the receiver of the Java getter with the receiver of the interpolated Kotlin property access, and returns the Java names of the receiver,
    //i.e., matcher.myEntry.getUrl() -> ${entry.url}, where the last name of a qualified receiver is the counterpart of the Kotlin receiver
    private static List<Tree> alignInterpolatedReceiver(ExtendedMultiMappingStore mappingStore, Tree getterName1, Tree propertyName2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree call1 = getterName1.getParent();
        Tree suffix2 = propertyName2.getParent();
        if(call1 == null || !call1.getType().name.equals(LANG1.METHOD_INVOCATION) || suffix2 == null || !suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) ||
                suffix2.getParent() == null || !suffix2.getParent().getType().name.equals(LANG2.NAVIGATION_EXPRESSION))
            return Collections.emptyList();
        Tree receiver1 = TreeUtilFunctions.findChildByType(call1, LANG1.METHOD_INVOCATION_RECEIVER);
        Tree receiver2 = suffix2.getParent().getChild(0);
        if(receiver1 == null || receiver1.getChildren().size() != 1 || !receiver2.getType().name.equals(LANG2.SIMPLE_NAME))
            return Collections.emptyList();
        Tree expression1 = receiver1.getChild(0);
        List<Tree> names1 = TreeUtilFunctions.findChildrenByTypeRecursively(expression1, LANG1.SIMPLE_NAME);
        if(expression1.getType().name.equals(LANG1.SIMPLE_NAME)) {
            names1.add(expression1);
            if(!mappingStore.isDstMapped(receiver2))
                mappingStore.addMapping(expression1, receiver2);
        }
        else if(expression1.getType().name.equals(LANG1.QUALIFIED_NAME) && !mappingStore.isDstMapped(receiver2)) {
            List<Tree> parts1 = qualifiedNameParts(expression1, LANG1);
            mappingStore.addMapping(parts1.get(parts1.size() - 1), receiver2);
            flattenNestedQualifiedNames(deferredFlattenings, expression1, LANG1);
            flattenSrcChildKeepingMappings(deferredFlattenings, receiver1, expression1);
        }
        return names1;
    }

    //maps the Java qualified names, whose names are mapped, to the Kotlin navigation expressions of the same names, innermost first,
    //i.e., QualifiedName -> [Settings, INITIAL_WINDOW_SIZE] with navigation_expression -> [Settings, navigation_suffix -> INITIAL_WINDOW_SIZE],
    //and flattens the navigation suffixes, which have no Java counterpart, after all diffs are matched
    private static Map<Tree, Tree> alignQualifiedNames(ExtendedMultiMappingStore mappingStore, Tree srcStatementNode, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Map<Tree, Tree> qualifiedNameToNavigationExpression = new LinkedHashMap<>();
        List<Tree> qualifiedNames1 = TreeUtilFunctions.findChildrenByTypeRecursively(srcStatementNode, LANG1.QUALIFIED_NAME);
        if(srcStatementNode.getType().name.equals(LANG1.QUALIFIED_NAME)) {
            qualifiedNames1.add(0, srcStatementNode);
        }
        //the nested qualified names follow their parent in preorder
        Collections.reverse(qualifiedNames1);
        for(Tree qualified1 : qualifiedNames1) {
            //the navigation expressions holding the counterparts of all the mapped names of the qualified name at the same positions,
            //which may be more than one, when the Java statement is mapped with more than one Kotlin statement
            Set<Tree> navigations2 = null;
            for(int i=0; i<qualified1.getChildren().size(); i++) {
                Set<Tree> dsts = mappingStore.getDsts(qualified1.getChild(i));
                if(dsts == null || dsts.isEmpty())
                    continue;
                Set<Tree> candidates2 = Collections.newSetFromMap(new IdentityHashMap<>());
                for(Tree dst : dsts) {
                    Tree child2 = navigationChild(dst, LANG2);
                    Tree navigation2 = child2.getParent();
                    if(navigation2 != null && navigation2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) &&
                            navigation2.getChildren().size() == qualified1.getChildren().size() && navigation2.getChildPosition(child2) == i) {
                        candidates2.add(navigation2);
                    }
                }
                if(navigations2 == null)
                    navigations2 = candidates2;
                else
                    navigations2.retainAll(candidates2);
            }
            if(navigations2 == null)
                continue;
            for(Tree navigation2 : navigations2) {
                if(isMappedTo(mappingStore, qualified1, navigation2))
                    continue;
                if(mappingStore.isDstMapped(navigation2)) {
                    //the navigation expression is mapped with the Java statement returning the qualified name, i.e., return builder.systemDns; -> = builder.systemDns
                    Tree parent1 = qualified1.getParent();
                    if(parent1 != null && parent1.getType().name.equals(LANG1.RETURN_STATEMENT) && isMappedTo(mappingStore, parent1, navigation2) && parent1.getChildren().size() == 1) {
                        flattenSrcChildKeepingMappings(deferredFlattenings, parent1, qualified1);
                        mapQualifiedNameToNavigation(mappingStore, null, navigation2, LANG2, deferredFlattenings);
                    }
                    continue;
                }
                mapQualifiedNameStructure(mappingStore, qualified1, navigation2, LANG1, LANG2, deferredFlattenings);
                qualifiedNameToNavigationExpression.put(qualified1, navigation2);
            }
        }
        return qualifiedNameToNavigationExpression;
    }

    //maps the Java qualified name with the Kotlin navigation expression of the same shape, and their unmapped names and nested qualified names in the same positions,
    //i.e., Integer.MAX_VALUE -> Int.MAX_VALUE, or MessengerThreadParams.Origin in MessengerThreadParams.Origin.UNKNOWN
    private static void mapQualifiedNameStructure(ExtendedMultiMappingStore mappingStore, Tree qualified1, Tree navigation2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        for(int i=0; i<qualified1.getChildren().size(); i++) {
            Tree child1 = qualified1.getChild(i);
            Tree child2 = navigation2.getChild(i);
            //the Kotlin non-null assertions of the receivers, which have no Java counterpart, i.e., transmitter.connection!!.routeFailureCount
            if(isNonNullAssertion(child2, LANG2)) {
                flattenDstChildKeepingMappings(deferredFlattenings, navigation2, child2);
                child2 = child2.getChild(0);
            }
            else if(child2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) && child2.getChildren().size() == 1) {
                child2 = child2.getChild(0);
            }
            if(mappingStore.isSrcMapped(child1) || mappingStore.isDstMapped(child2))
                continue;
            if(child1.getType().name.equals(LANG1.SIMPLE_NAME) && child2.getType().name.equals(LANG2.SIMPLE_NAME)) {
                mappingStore.addMapping(child1, child2);
            }
            else if(child1.getType().name.equals(LANG1.QUALIFIED_NAME) && child2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION) &&
                    child1.getChildren().size() == child2.getChildren().size()) {
                mapQualifiedNameStructure(mappingStore, child1, child2, LANG1, LANG2, deferredFlattenings);
            }
        }
        mapQualifiedNameToNavigation(mappingStore, qualified1, navigation2, LANG2, deferredFlattenings);
    }

    //the child of the Kotlin navigation expression holding the counterpart of a Java name, which may be wrapped in a navigation suffix or a non-null assertion
    private static Tree navigationChild(Tree counterpart2, Constants LANG2) {
        Tree parent2 = counterpart2.getParent();
        if(parent2 != null && (parent2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) || isNonNullAssertion(parent2, LANG2)))
            return parent2;
        return counterpart2;
    }

    //maps the Java qualified names with the Kotlin navigation expressions of their mapped names in the whole file, after all statements are matched,
    //including the statements that are not matched leaf by leaf, i.e., require(millis <= Integer.MAX_VALUE)
    public static void alignQualifiedNames(ASTDiff diff, DeferredFlattenings deferredFlattenings) {
        alignQualifiedNames(diff.getAllMappings(), diff.src.getRoot(), diff.LANG1, diff.LANG2, deferredFlattenings);
    }

    //maps the Java qualified name (if any) with the Kotlin navigation expression and flattens the navigation suffixes, which have no Java counterpart, after all diffs are matched
    private static void mapQualifiedNameToNavigation(ExtendedMultiMappingStore mappingStore, Tree qualified1, Tree navigation2, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        if(qualified1 != null)
            mappingStore.addMapping(qualified1, navigation2);
        for(Tree suffix2 : navigation2.getChildren()) {
            if(suffix2.getType().name.equals(LANG2.NAVIGATION_SUFFIX) && suffix2.getChildren().size() == 1) {
                flattenDstChildKeepingMappings(deferredFlattenings, navigation2, suffix2);
            }
        }
    }

    //the names with identical labels matched on a first match basis, each name matched at most once
    private static Map<Tree, Tree> matchIdenticalLabels(List<Tree> children1, List<Tree> children2) {
        Map<Tree, Tree> matches = new LinkedHashMap<>();
        Set<Tree> matched1 = Collections.newSetFromMap(new IdentityHashMap<>());
        for(Tree child2 : children2) {
            for(Tree child1 : children1) {
                if(!matched1.contains(child1) && child2.getLabel().equals(child1.getLabel())) {
                    matches.put(child1, child2);
                    matched1.add(child1);
                    break;
                }
            }
        }
        return matches;
    }

    //the number of names with identical labels in the same position
    private static int identicalLabelsByPosition(List<Tree> children1, List<Tree> children2) {
        int identical = 0;
        for(int i=0; i<children1.size() && i<children2.size(); i++) {
            if(children1.get(i).getLabel().equals(children2.get(i).getLabel()))
                identical++;
        }
        return identical;
    }

    //the names of the Java qualified name in order, i.e., QualifiedName -> [QualifiedName -> [a, b], c] gives [a, b, c]
    private static List<Tree> qualifiedNameParts(Tree name1, Constants LANG1) {
        List<Tree> parts = new ArrayList<>();
        if(name1.getType().name.equals(LANG1.QUALIFIED_NAME)) {
            for(Tree child1 : name1.getChildren())
                parts.addAll(qualifiedNameParts(child1, LANG1));
        }
        else {
            parts.add(name1);
        }
        return parts;
    }

    //maps the names of the Java qualified name with the Kotlin names in label order, as for Java qualified names (see QualifiedNameAlignment),
    //i.e., java.util.List -> import_identifier -> [java, util, List], or okhttp3.mockwebserver.MockResponse -> mockwebserver3.MockResponse
    private static void mapQualifiedNameParts(ExtendedMultiMappingStore mappingStore, Tree name1, List<Tree> names2, Constants LANG1) {
        QualifiedNameAlignment.mapNamesInLabelOrder(mappingStore, qualifiedNameParts(name1, LANG1), names2);
    }

    //flattens the nested Java qualified names innermost first, after all diffs are matched, as the Kotlin names are siblings,
    //i.e., QualifiedName -> [QualifiedName -> [a, b], c] becomes QualifiedName -> [a, b, c]
    private static void flattenNestedQualifiedNames(DeferredFlattenings deferredFlattenings, Tree name1, Constants LANG1) {
        for(Tree child1 : new ArrayList<>(name1.getChildren())) {
            if(child1.getType().name.equals(LANG1.QUALIFIED_NAME)) {
                flattenNestedQualifiedNames(deferredFlattenings, child1, LANG1);
                flattenSrcChildKeepingMappings(deferredFlattenings, name1, child1);
            }
        }
    }

    //post-processing of the Java anonymous class creation passed as argument at the call site of an inlined method, replaced with the lambda of the Kotlin call,
    //i.e., call(new NamedRunnable("OkHttp %s", connectionName) {...}) -> call("OkHttp $connectionName") {...}, match the string literal and variables with the interpolated string
    public static void handleAnonymousArgumentReplacedWithLambda(ExtendedMultiMappingStore mappingStore, Tree call1, Tree dstStatementNode, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree arguments1 = TreeUtilFunctions.findChildByType(call1, LANG1.METHOD_INVOCATION_ARGUMENTS);
        if(arguments1 == null)
            return;
        Tree creation1 = null;
        for(Tree argument1 : arguments1.getChildren()) {
            if(argument1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION) && TreeUtilFunctions.findChildByType(argument1, LANG1.ANONYMOUS_CLASS_DECLARATION) != null) {
                creation1 = argument1;
                break;
            }
        }
        if(creation1 == null)
            return;
        //the string literals and interpolated identifiers of the Kotlin call outside the lambda
        List<Tree> stringLiterals2 = new ArrayList<>();
        List<Tree> interpolatedIdentifiers2 = new ArrayList<>();
        List<Tree> navigations2 = new ArrayList<>();
        for(Tree t2 : dstStatementNode.preOrder()) {
            if(isWithinLambda(t2, dstStatementNode, LANG2))
                continue;
            if(t2.getType().name.equals(LANG2.STRING_LITERAL))
                stringLiterals2.add(t2);
            else if(t2.getType().name.equals(LANG2.INTERPOLATED_IDENTIFIER))
                interpolatedIdentifiers2.add(t2);
            else if(t2.getType().name.equals(LANG2.NAVIGATION_EXPRESSION))
                navigations2.add(t2);
        }
        //the arguments of the anonymous class creation, excluding the body of the anonymous class
        List<Tree> stringLiterals1 = TreeUtilFunctions.findChildrenByType(creation1, LANG1.STRING_LITERAL);
        if(stringLiterals1.size() == 1 && stringLiterals2.size() == 1) {
            Tree stringLiteral1 = stringLiterals1.get(0);
            Tree stringLiteral2 = stringLiterals2.get(0);
            //the Kotlin string literal gets the label of the Java string literal, as in the other string literal mappings (see handleLeafMapping)
            if(stringLiteral2.getChildren().size() > 0) {
                copyStringLiteralLabel(stringLiteral1, stringLiteral2, LANG2);
            }
            mappingStore.addMapping(stringLiteral1, stringLiteral2);
        }
        for(Tree simpleName1 : TreeUtilFunctions.findChildrenByType(creation1, LANG1.SIMPLE_NAME)) {
            for(Tree interpolatedIdentifier2 : interpolatedIdentifiers2) {
                if(simpleName1.getLabel().equals(interpolatedIdentifier2.getLabel()) && !mappingStore.isDstMapped(interpolatedIdentifier2)) {
                    mappingStore.addMapping(simpleName1, interpolatedIdentifier2);
                    break;
                }
            }
        }
        //the getters of the anonymous class creation replaced with property accesses, i.e., raw.getRemoteSocketAddress() -> ${raw.remoteSocketAddress}
        for(Tree invocation1 : TreeUtilFunctions.findChildrenByType(creation1, LANG1.METHOD_INVOCATION)) {
            Tree name1 = invocation1.getChildren().size() == 2 ? invocation1.getChild(1) : null;
            if(name1 == null)
                continue;
            for(Tree navigation2 : navigations2) {
                Tree suffix2 = navigation2.getChildren().size() == 2 ? navigation2.getChild(1) : null;
                if(suffix2 != null && suffix2.getChildren().size() == 1 && name1.getLabel().equalsIgnoreCase("get" + suffix2.getChild(0).getLabel()) &&
                        alignMethodInvocationWithPropertyAccess(mappingStore, invocation1, navigation2, LANG1, LANG2, deferredFlattenings)) {
                    navigations2.remove(navigation2);
                    break;
                }
            }
        }
    }

    //post-processing of the Java anonymous class creation passed as argument in the statement of an extracted method, whose parameter is passed as argument to the call,
    //i.e., call(new NamedRunnable("OkHttp %s", connectionName) {...}) -> extracted("OkHttp $connectionName") {...}, where extracted(name, block) calls call(name, block),
    //match the string literal and variables with the interpolated string at the call site of the extracted method, instead of the parameters of the extracted method
    public static void handleAnonymousArgumentReplacedWithLambdaInExtractedMethod(ExtendedMultiMappingStore mappingStore, Tree call1, Tree dstStatementNode, Tree callSite2, Constants LANG1, Constants LANG2, DeferredFlattenings deferredFlattenings) {
        Tree arguments1 = TreeUtilFunctions.findChildByType(call1, LANG1.METHOD_INVOCATION_ARGUMENTS);
        if(arguments1 == null)
            return;
        for(Tree argument1 : arguments1.getChildren()) {
            if(argument1.getType().name.equals(LANG1.CLASS_INSTANCE_CREATION) && TreeUtilFunctions.findChildByType(argument1, LANG1.ANONYMOUS_CLASS_DECLARATION) != null) {
                for(Tree child1 : argument1.getChildren()) {
                    if(child1.getType().name.equals(LANG1.ANONYMOUS_CLASS_DECLARATION))
                        continue;
                    for(Tree t1 : child1.preOrder()) {
                        Set<Tree> dsts = mappingStore.getDsts(t1);
                        if(dsts == null)
                            continue;
                        for(Tree dst : new ArrayList<>(dsts)) {
                            if(isDescendantOf(dst, dstStatementNode))
                                mappingStore.removeMapping(t1, dst);
                        }
                    }
                }
            }
        }
        handleAnonymousArgumentReplacedWithLambda(mappingStore, call1, callSite2, LANG1, LANG2, deferredFlattenings);
    }

    private static boolean isDescendantOf(Tree t, Tree ancestor) {
        for(Tree parent = t; parent != null; parent = parent.getParent()) {
            if(parent == ancestor)
                return true;
        }
        return false;
    }

    //the node is within a lambda of the statement
    private static boolean isWithinLambda(Tree t, Tree statement, Constants LANG) {
        for(Tree parent = t; parent != null && parent != statement; parent = parent.getParent()) {
            if(parent.getType().name.equals(LANG.ANNOTATED_LAMBDA) || parent.getType().name.equals(LANG.LAMBDA_LITERAL))
                return true;
        }
        return false;
    }

    //Kotlin call_expression -> [..., annotated_lambda] or call_expression -> [..., call_suffix -> [..., annotated_lambda]]
    private static boolean hasTrailingLambda(Tree call2, Constants LANG2) {
        if(!call2.getType().name.equals(LANG2.METHOD_INVOCATION))
            return false;
        if(TreeUtilFunctions.findChildByType(call2, LANG2.ANNOTATED_LAMBDA) != null)
            return true;
        Tree suffix2 = TreeUtilFunctions.findChildByType(call2, LANG2.CALL_SUFFIX);
        return suffix2 != null && TreeUtilFunctions.findChildByType(suffix2, LANG2.ANNOTATED_LAMBDA) != null;
    }

    //flattens the child of the Kotlin tree removing all mappings to it, after all diffs are matched
    private static void flattenDstChild(ExtendedMultiMappingStore mappingStore, DeferredFlattenings deferredFlattenings, Tree parent2, Tree child2) {
        deferredFlattenings.flattenTargetRemovingAllMappings(parent2, child2);
    }

    //flattens the child of the Kotlin tree keeping the mappings to it, after all diffs are matched
    private static void flattenDstChildKeepingMappings(DeferredFlattenings deferredFlattenings, Tree parent2, Tree child2) {
        deferredFlattenings.flattenKeepingMappings(parent2, child2);
    }

    //removes the child of the Kotlin tree and all mappings to it, after all diffs are matched
    private static void removeDstChild(ExtendedMultiMappingStore mappingStore, DeferredFlattenings deferredFlattenings, Tree parent2, Tree child2) {
        deferredFlattenings.removeTargetChild(parent2, child2);
    }

    //removes the mappings to the Kotlin node, before mapping it to the Java node, keeping the mappings from other Java trees,
    //i.e., multiple Java statements mapped to the same Kotlin statement
    private static void removeDstMappingsOfCounterpart(ExtendedMultiMappingStore mappingStore, DeferredFlattenings deferredFlattenings, Tree dst, Tree src1) {
        Set<Tree> srcs = mappingStore.getSrcs(dst);
        if(srcs != null) {
            for(Tree src : new ArrayList<>(srcs)) {
                for(Tree parent = src; parent != null; parent = parent.getParent()) {
                    if(parent == src1) {
                        mappingStore.removeMapping(src, dst);
                        break;
                    }
                }
            }
        }
    }

    //the number of children of the node after flattening the given children
    private static int sizeAfterFlattening(Tree node, Set<Tree> flattened) {
        int size = 0;
        for(Tree child : node.getChildren())
            size += flattened.contains(child) ? sizeAfterFlattening(child, flattened) : 1;
        return size;
    }

    //flattens the child of the Java tree keeping its mappings, after all diffs are matched
    private static void flattenSrcChildKeepingMappings(DeferredFlattenings deferredFlattenings, Tree parent1, Tree child1) {
        deferredFlattenings.flattenKeepingMappings(parent1, child1);
    }

    //flattens the child of the Java tree removing all its mappings, after all diffs are matched
    private static void flattenSrcChild(ExtendedMultiMappingStore mappingStore, DeferredFlattenings deferredFlattenings, Tree parent1, Tree child1) {
        deferredFlattenings.flattenRemovingAllMappings(parent1, child1);
    }

    //removes the leaf child of the Java tree with all its mappings, so that the parent gets its label, after all diffs are matched
    private static void absorbSrcLeafChild(ExtendedMultiMappingStore mappingStore, DeferredFlattenings deferredFlattenings, Tree parent1, Tree child1) {
        deferredFlattenings.absorbLeafChild(parent1, child1);
    }

    private static void flattenChild(Tree parent, Tree child) {
        if (child == null)
            return;
        int index = parent.getChildPosition(child);
        parent.getChildren().remove(index);
        parent.getChildren().addAll(index, child.getChildren());
        for (Tree t : child.getChildren())
            t.setParent(parent);
    }
}
