package org.refactoringminer.astDiff.matchers.statement;

import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.matchers.TreeMatcher;
import org.refactoringminer.astDiff.models.ExtendedMultiMappingStore;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

//two object types, whose members are matched by their names, with the separators following them,
//i.e., { a: A; b: B } -> { a: A; c: C; b: B }, where the separator after c is the added one, and not the one after a
public class ObjectTypeMatcher implements TreeMatcher {
    private final Constants LANG1;
    private final Constants LANG2;

    public ObjectTypeMatcher(Constants LANG1, Constants LANG2) {
        this.LANG1 = LANG1;
        this.LANG2 = LANG2;
    }

    @Override
    public void match(Tree objectType1, Tree objectType2, ExtendedMultiMappingStore mappingStore) {
        if(TreeUtilFunctions.isIsomorphicTo(objectType1, objectType2)) {
            mappingStore.addMappingRecursively(objectType1, objectType2);
            return;
        }
        mappingStore.addMapping(objectType1, objectType2);
        List<Tree> children1 = objectType1.getChildren();
        List<Tree> children2 = objectType2.getChildren();
        //the braces
        if(children1.size() > 0 && children2.size() > 0) {
            Tree first1 = children1.get(0), first2 = children2.get(0);
            if(first1.isLeaf() && TreeUtilFunctions.isIsomorphicTo(first1, first2)) {
                mappingStore.addMapping(first1, first2);
            }
            Tree last1 = children1.get(children1.size()-1), last2 = children2.get(children2.size()-1);
            if(last1.isLeaf() && TreeUtilFunctions.isIsomorphicTo(last1, last2)) {
                mappingStore.addMapping(last1, last2);
            }
        }
        //the members with the same name, then the remaining members in their order when as many remain on both sides
        Set<Tree> used = new HashSet<>();
        List<Tree> remaining1 = new ArrayList<>();
        for(Tree member1 : children1) {
            if(member1.isLeaf()) {
                continue;
            }
            String name1 = memberName(member1, LANG1);
            Tree member2 = null;
            for(Tree candidate : children2) {
                if(!candidate.isLeaf() && !used.contains(candidate) && candidate.getType().name.equals(member1.getType().name) &&
                        name1 != null && name1.equals(memberName(candidate, LANG2))) {
                    member2 = candidate;
                    break;
                }
            }
            if(member2 != null) {
                used.add(member2);
                matchMembers(member1, member2, mappingStore);
            }
            else {
                remaining1.add(member1);
            }
        }
        List<Tree> remaining2 = new ArrayList<>();
        for(Tree member2 : children2) {
            if(!member2.isLeaf() && !used.contains(member2)) {
                remaining2.add(member2);
            }
        }
        if(remaining1.size() == remaining2.size()) {
            for(int i=0; i<remaining1.size(); i++) {
                if(remaining1.get(i).getType().name.equals(remaining2.get(i).getType().name)) {
                    matchMembers(remaining1.get(i), remaining2.get(i), mappingStore);
                }
            }
        }
    }

    private void matchMembers(Tree member1, Tree member2, ExtendedMultiMappingStore mappingStore) {
        matchMemberParts(member1, member2, mappingStore);
        //the separator following the member, i.e., ; or ,
        Tree next1 = nextSibling(member1);
        Tree next2 = nextSibling(member2);
        if(next1 != null && next2 != null && next1.isLeaf() && next2.isLeaf() && next1.getType().name.equals(next2.getType().name) &&
                !next1.getType().name.equals(LANG1.CLOSING_CURLY_BRACE)) {
            mappingStore.addMapping(next1, next2);
        }
    }

    //the parts of the paired members, identical ones as a whole, the ones with the same shape by their positions, and a changed one with its identical copy
    //in the other, i.e., ReactNode in actions?: ReactNode -> actions?: ReactNode | null, or else as a replacement, i.e., PullInsights["refactorings"] -> PullRefactorings
    private void matchMemberParts(Tree tree1, Tree tree2, ExtendedMultiMappingStore mappingStore) {
        if(TreeUtilFunctions.isIsomorphicTo(tree1, tree2)) {
            mappingStore.addMappingRecursively(tree1, tree2);
            return;
        }
        //a changed object type nested in a member, whose members are matched by their names too,
        //i.e., PlanningSessionView: { ...; round: ...; ... } -> PlanningSessionView: { ...; round: ...; rounds: ...; ... }, where the ; after round is not the one after the added rounds
        //(NikolAI pull request 271 frontend/packages/api-client/src/schema.d.ts L1586 -> R1673)
        if(tree1.getType().name.equals(LANG1.OBJECT_TYPE) && tree2.getType().name.equals(LANG2.OBJECT_TYPE)) {
            match(tree1, tree2, mappingStore);
            return;
        }
        if(tree1.getType().name.equals(tree2.getType().name) && tree1.getChildren().size() == tree2.getChildren().size() && !tree1.isLeaf()) {
            mappingStore.addMapping(tree1, tree2);
            for(int i=0; i<tree1.getChildren().size(); i++) {
                matchMemberParts(tree1.getChild(i), tree2.getChild(i), mappingStore);
            }
            return;
        }
        for(Tree descendant : tree2.getDescendants()) {
            if(TreeUtilFunctions.isIsomorphicTo(tree1, descendant)) {
                mappingStore.addMappingRecursively(tree1, descendant);
                return;
            }
        }
        for(Tree descendant : tree1.getDescendants()) {
            if(TreeUtilFunctions.isIsomorphicTo(descendant, tree2)) {
                mappingStore.addMappingRecursively(descendant, tree2);
                return;
            }
        }
        new LeafMatcher(LANG1, LANG2).match(tree1, tree2, mappingStore);
        mappingStore.addMapping(tree1, tree2);
    }

    private static Tree nextSibling(Tree tree) {
        Tree parent = tree.getParent();
        if(parent == null) {
            return null;
        }
        int index = parent.getChildPosition(tree);
        return index + 1 < parent.getChildren().size() ? parent.getChild(index + 1) : null;
    }

    //the name of the member, an identifier, a number or a string, i.e., 200 and "application/json" in responses: { 200: { content: { "application/json": unknown } } }
    //(NikolAI pull request 168 frontend/packages/api-client/src/schema.d.ts L1925 -> R1927, besides the added 422)
    private static String memberName(Tree member, Constants LANG) {
        Tree name = childOfType(member, LANG.PROPERTY_IDENTIFIER);
        if(name != null) {
            return name.getLabel();
        }
        if(member.getChildren().size() > 0) {
            Tree first = member.getChild(0);
            if(first.getType().name.equals(LANG.STRING)) {
                StringBuilder sb = new StringBuilder();
                for(Tree leaf : first.preOrder()) {
                    if(leaf.isLeaf()) {
                        sb.append(leaf.getLabel());
                    }
                }
                return sb.toString();
            }
            if(first.isLeaf() && !first.getLabel().isEmpty() && Character.isDigit(first.getLabel().charAt(0))) {
                return first.getLabel();
            }
        }
        return null;
    }
    private static Tree childOfType(Tree parent, String type) {
        for(Tree child : parent.getChildren()) {
            if(child.getType().name.equals(type)) {
                return child;
            }
        }
        return null;
    }
}
