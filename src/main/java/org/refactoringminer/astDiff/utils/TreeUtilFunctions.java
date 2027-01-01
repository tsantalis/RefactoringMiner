package org.refactoringminer.astDiff.utils;

import com.github.gumtreediff.io.TreeIoUtils;
import com.github.gumtreediff.matchers.Mapping;
import com.github.gumtreediff.tree.DefaultTree;
import com.github.gumtreediff.tree.FakeTree;
import com.github.gumtreediff.tree.Tree;
import gr.uom.java.xmi.LocationInfo;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import org.apache.commons.io.FileUtils;

/**
 * @author  Pourya Alikhani Fard pouryafard75@gmail.com
 * @since   2022-12-26 12:04 a.m.
 */
public class TreeUtilFunctions {

	private static FakeTree _instance;

	public static Tree findByLocationInfo(Tree tree, LocationInfo locationInfo, Constants LANG){
		if (locationInfo == null) return null;
		int start_offset = locationInfo.getStartOffset();
		int end_offset = locationInfo.getEndOffset();
		if (tree.getPos() > start_offset || tree.getEndPos() < end_offset)  return (tree.getParent() != null) ? findByLocationInfo(tree.getParent(),locationInfo,LANG) : null;
		return findByLocationInfoNoLookAhead(tree, locationInfo, LANG);
	}

	public static Tree findByLocationInfoNoLookAhead(Tree tree, LocationInfo locationInfo, Constants LANG) {
		int start_offset = locationInfo.getStartOffset();
		int end_offset = locationInfo.getEndOffset();
		Tree treeBetweenPositions = getTreeBetweenPositions(tree, start_offset, end_offset);
		if (treeBetweenPositions == null) return null;
		//a Rust expression that is a statement without a ; has the range of the statement, i.e., if x { ... } and match x { ... }
		if (LANG.isRust() && isFromType(treeBetweenPositions, LANG.EXPRESSION_STATEMENT)) {
			Tree child = childWithSameRange(treeBetweenPositions);
			if (child != null) treeBetweenPositions = child;
		}
		//a wrapper with a single child has the range of the child, so it is located only for a block of the model,
		//i.e., the block of if x: return y, the statements of a Kotlin statement, the arguments of f(x), or the parameters of the Kotlin lambda { x -> ... }
		if (!locationInfo.getCodeElementType().equals(LocationInfo.CodeElementType.BLOCK)) {
			//the only declaration of a file without a newline at its end has the range of the file's root, i.e., void f() { ... },
			//and only the class of the module, which holds the declarations of the file, is the root itself
			if (treeBetweenPositions.isRoot() && !locationInfo.getCodeElementType().equals(LocationInfo.CodeElementType.TYPE_DECLARATION)) {
				Tree child = childWithSameRange(treeBetweenPositions);
				if (child != null) treeBetweenPositions = child;
			}
			while (isFromType(treeBetweenPositions, LANG.CLASS_BLOCK, LANG.STATEMENTS, LANG.METHOD_INVOCATION_ARGUMENTS, LANG.LAMBDA_PARAMETERS)) {
				Tree child = childWithSameRange(treeBetweenPositions);
				if (child == null) break;
				treeBetweenPositions = child;
			}
		}
		//a conditional group spanning the whole file has the range of the file's root, i.e., #if !NO_RUNTIME ... #endif without a newline after #endif
		if (locationInfo.getCodeElementType().equals(LocationInfo.CodeElementType.PREPROCESSOR_DIRECTIVE)) {
			while (!LANG.isPreprocessorDirective(treeBetweenPositions.getType().name)) {
				Tree child = childWithSameRange(treeBetweenPositions);
				if (child == null) break;
				treeBetweenPositions = child;
			}
		}
		return treeBetweenPositions;
	}

	private static Tree childWithSameRange(Tree tree) {
		for (Tree child : tree.getChildren()) {
			if (child.getPos() == tree.getPos() && child.getEndPos() == tree.getEndPos())
				return child;
		}
		return null;
	}

	public static Tree findByLocationInfo(Tree tree, LocationInfo locationInfo, Constants LANG, String... type){
		if (locationInfo == null) return null;
		int startoffset = locationInfo.getStartOffset();
		int endoffset = locationInfo.getEndOffset();
		if (tree.getPos() > startoffset || tree.getEndPos() < endoffset)  return (tree.getParent() != null) ? findByLocationInfo(tree.getParent(),locationInfo,LANG,type) : null;
		return getTreeBetweenPositions(tree, startoffset, endoffset, LANG, type);
	}

	//the first tree in pre-order with the given range; the range of a tree contains the ranges of its descendants,
	//so only the children containing the range are visited
	public static Tree getTreeBetweenPositions(Tree tree, int position, int endPosition) {
		Deque<Tree> stack = new ArrayDeque<>();
		stack.push(tree);
		while (!stack.isEmpty()) {
			Tree t = stack.pop();
			if (t.getPos() == position && t.getEndPos() == endPosition)
				return t;
			List<Tree> children = t.getChildren();
			for (int i = children.size() - 1; i >= 0; i--) {
				Tree child = children.get(i);
				if (child.getPos() <= position && child.getEndPos() >= endPosition)
					stack.push(child);
			}
		}
		return null;
	}

	//the first tree in pre-order of one of the given types within the range; only the children overlapping the range are visited
	public static Tree getTreeBetweenPositions(Tree tree, int position, int endPosition, Constants LANG, String... type) {
		Deque<Tree> stack = new ArrayDeque<>();
		stack.push(tree);
		while (!stack.isEmpty()) {
			Tree t = stack.pop();
			if (t.getPos() >= position && t.getEndPos() <= endPosition && isFromType(t, type))
				return t;
			List<Tree> children = t.getChildren();
			for (int i = children.size() - 1; i >= 0; i--) {
				Tree child = children.get(i);
				if (child.getPos() <= endPosition && child.getEndPos() >= position)
					stack.push(child);
			}
		}
		return null;
	}
	public static Tree findChildByType(Tree tree, String... type) {
		if (!tree.getChildren().isEmpty())
		{
			for (Tree child: tree.getChildren()) {
				if (isFromType(child, type))
					return child;
			}
		}
		return null;
	}

	public static List<Tree> findChildrenByType(Tree tree, String type) {
		List<Tree> trees = new ArrayList<Tree>();
		if (!tree.getChildren().isEmpty())
		{
			for (Tree child: tree.getChildren()) {
				if (isFromType(child, type))
					trees.add(child);
			}
		}
		return trees;
	}

	public static List<Tree> findChildrenByTypeRecursively(Tree tree, String... type) {
		List<Tree> children = new ArrayList<>();
		if (!tree.getChildren().isEmpty())
		{
			for (Tree child: tree.getChildren()) {
				if (isFromType(child, type))
					children.add(child);
				if(child.getChildren().size() > 0) {
					children.addAll(findChildrenByTypeRecursively(child, type));
				}
			}
		}
		return children;
	}

	//the tag of an opening or closing element, i.e., Draggable in <Draggable ...>, or null for a fragment, i.e., <>
	public static Tree findJsxTag(Tree parent, Constants LANG) {
		for (Tree child : parent.getChildren()) {
			if (!child.isLeaf() || !child.getLabel().equals(child.getType().name))
				return child.getType().name.equals(LANG.JSX_ATTRIBUTE) ? null : child;
		}
		return null;
	}

	public static Tree findChildByTypeAndLabel(Tree tree, String type, String label, Constants LANG) {
		if (!tree.getChildren().isEmpty())
		{
			for (Tree child: tree.getChildren()) {
				if (isFromType(child, type) && child.getLabel().equals(label))
					return child;
				if (child.getType().name.equals(LANG.MODIFIERS)) {
					for (Tree grandChild : child.getChildren()) {
						if (LANG.isModifierOfKind(grandChild.getType().name) && grandChild.getChildren().size() > 0 && grandChild.getChild(0).getLabel().equals(label))
							return grandChild;
					}
				}
				else if (LANG.isModifierOfKind(child.getType().name) && child.getLabel().equals(label)) {
					return child;
				}
				else if(child.getType().name.equals(label) && child.getLabel().equals(label)) {
					return child;
				}
				//a C# modifier wraps its keyword, i.e., public in modifier
				else if(child.getType().name.equals(LANG.MODIFIER) && child.getChildren().size() == 1 && child.getChild(0).getLabel().equals(label)) {
					return child;
				}
				//a C++ specifier wraps its keyword, i.e., static in storage_class_specifier
				else if(LANG.isSpecifier(child.getType().name) && child.getChildren().size() == 1 && child.getChild(0).getLabel().equals(label)) {
					return child;
				}
			}
		}
		return null;
	}

	//the visibility of a declaration; the scope of a Rust one is not in the model, i.e., pub(crate) is internal, and a declaration has a single one
	public static Tree findVisibility(Tree tree, String visibility, Constants LANG) {
		return LANG.isRust() ? findChildByType(tree, LANG.MODIFIER) : findChildByTypeAndLabel(tree, LANG.MODIFIER, visibility, LANG);
	}

	public static Tree deepCopyWithMapPruning(Tree tree, Map<Tree,Tree> cpyMap, Constants LANG) {
		if (isFromType(tree, LANG.BLOCK))
			if (tree.getChildren().size() != 0) return null;
		Tree copy = makeDefaultTree(tree);
		cpyMap.put(copy,tree);
		if (isFromType(tree, LANG.ANONYMOUS_CLASS_DECLARATION)) return copy;
		//the leading comments of a declaration are matched by the JavaDocMatcher and CommentMatcher, and the accessors of a Kotlin property as operations
		boolean leadingComment = LANG.isDeclaration(tree.getType().name);
		for (Tree child : tree.getChildren()) {
			leadingComment = leadingComment && isFromType(child, LANG.LINE_COMMENT, LANG.BLOCK_COMMENT);
			if (leadingComment || isFromType(child, LANG.GETTER, LANG.SETTER))
				continue;
			Tree childCopy = deepCopyWithMapPruning(child,cpyMap,LANG);
			if (childCopy != null)
				copy.addChild(childCopy);
		}
		if (copy.getChildren().size() == 0) copy.setParent(tree.getParent());
		return copy;
	}

	public static DefaultTree makeDefaultTree (Tree other) {
		DefaultTree defaultTree = new DefaultTree(null);
		defaultTree.setType(other.getType());
		defaultTree.setLabel(other.getLabel());
		defaultTree.setPos(other.getPos());
		defaultTree.setLength(other.getLength());
		defaultTree.setChildren(new ArrayList<>());
		defaultTree.setMetrics(other.getMetrics());
		return defaultTree;
	}

	public static Tree deepCopyWithMap(Tree tree,Map<Tree,Tree> cpyMap) {
		Tree copy = makeDefaultTree(tree);
		cpyMap.put(copy,tree);
		for (Tree child : tree.getChildren())
			copy.addChild(deepCopyWithMap(child,cpyMap));
		return copy;
	}

	public static org.apache.commons.lang3.tuple.Pair<Tree, Tree> populateLeftAndRightBasedOnTheFirstChildOfType(Tree srcTree, Tree dstTree, List<org.apache.commons.lang3.tuple.Pair<String, String>> types)
	{
		Tree srcRes = null;
		Tree dstRes = null;
		for (org.apache.commons.lang3.tuple.Pair<String, String> pair : types) {
			srcRes = TreeUtilFunctions.findFirstByType(srcTree, pair.getLeft());
			dstRes = TreeUtilFunctions.findFirstByType(dstTree, pair.getRight());
			if (srcRes != null && dstRes != null)
				break;
			else {
				//In case, only one of them is null. We want to avoid this scenario (unless we get more examples)
				srcRes = null;
				dstRes = null;
			}
		}
		return org.apache.commons.lang3.tuple.Pair.of(srcRes,dstRes);
	}
	public static FakeTree getFakeTreeInstance()
	{
		if (_instance == null)
			_instance = new FakeTree();
		return _instance;
	}

	//the nodes of the tree level by level, the list is also the queue of the nodes whose children are not added yet,
	//while TreeUtils.breadthFirst() of GumTree removes the first element of a list for each node, which is quadratic in the size of the tree
	public static List<Tree> breadthFirst(Tree tree) {
		List<Tree> trees = new ArrayList<>();
		trees.add(tree);
		for (int i = 0; i < trees.size(); i++)
			trees.addAll(trees.get(i).getChildren());
		return trees;
	}

	public static Tree getFinalRoot(Tree tree)
	{
		if (tree.isRoot())
			return tree;
		if (tree.getParent() instanceof FakeTree)
			return tree;
		return getFinalRoot(tree.getParent());
	}

	public static Tree getParentUntilType(Tree tree, String matchingType) {
		if (isFromType(tree, matchingType))
			return tree;
		if (tree.getParent() != null)
			return getParentUntilType(tree.getParent(),matchingType);
		else
			return null;
	}

	public static Tree loadTree(String name) {
		try {
			InputStream resourceAsStream = FileUtils.openInputStream(new File(name));
			return TreeIoUtils.fromXml().generateFrom().stream(resourceAsStream).getRoot();
		} catch (IOException e) {
			throw new RuntimeException(String.format("Unable to load test resource: %s", name), e);
		}
	}

	public static boolean isPartOf(Tree srcSubTree, String type) {
		if (srcSubTree.getType().name.equals(type))
			return true;
		if (srcSubTree.getParent() == null) return false;
		return isPartOf(srcSubTree.getParent(), type);
	}

	public static boolean isStatement(String type, Constants LANG){
		final Constants constants = LANG;
		if (
			type.equals(constants.ASSERT_STATEMENT) || //Leaf
			type.equals(constants.BLOCK) || // Composite
			type.equals(constants.BREAK_STATEMENT) || //Leaf
			type.equals(constants.CONSTRUCTOR_INVOCATION) || //leaf
			type.equals(constants.CONTINUE_STATEMENT) || //leaf
			type.equals(constants.DO_STATEMENT) || //composite
			type.equals(constants.EMPTY_STATEMENT) || //leaf
			type.equals(constants.ENHANCED_FOR_STATEMENT) || //composite
			type.equals(constants.EXPRESSION_STATEMENT) || //leaf
			type.equals(constants.FOR_STATEMENT) || //composite
			type.equals(constants.IF_STATEMENT) || //composite
			type.equals(constants.LABELED_STATEMENT) || //composite
			type.equals(constants.RETURN_STATEMENT) || //leaf
			type.equals(constants.SUPER_CONSTRUCTOR_INVOCATION) || //leaf
			type.equals(constants.SWITCH_CASE) || //leaf
			type.equals(constants.SWITCH_STATEMENT) || //composite
			type.equals(constants.SYNCHRONIZED_STATEMENT) || //composite
			type.equals(constants.THROW_STATEMENT) ||//leaf
			type.equals(constants.TRY_STATEMENT) || //composite
			type.equals(constants.TYPE_DECLARATION_STATEMENT) || //composite!!!!!!
			type.equals(constants.VARIABLE_DECLARATION_STATEMENT) || //leaf
			type.equals(constants.DECLARATION_STATEMENT) || //leaf
			type.equals(constants.WHILE_STATEMENT) //composite
			)
			return true;
		else
			return false;
	}

	public static List<Tree> findVariable(Tree inputTree, String variableName, Constants LANG) {
		if (inputTree == null) return null;
		//boolean _seen = false;
		List<Tree> refs = new ArrayList<>();
		for (Tree tree : inputTree.preOrder()) {
			if (isFromType(tree, LANG.SIMPLE_NAME) && tree.getLabel().equals(variableName))
			{
				refs.add(tree);
				//_seen = true;
			}
		}
		return refs;
	}
	public static boolean hasSameTypeAndLabel(Tree t1, Tree t2) {
		return hasSameType(t1,t2) && t1.getLabel().equals(t2.getLabel());
	}
	public static boolean hasSameType(Tree t1, Tree t2){
		return isFromType(t1, t2.getType().name);
	}
	public static boolean isIsomorphicTo(Tree t1, Tree t2) {
		if (!hasSameTypeAndLabel(t1,t2))
			return false;

		if (t1.getChildren().size() != t2.getChildren().size())
			return false;

		for (int i = 0; i < t1.getChildren().size(); i++)  {
			boolean isChildrenIsomophic = isIsomorphicTo(t1.getChild(i),(t2.getChild(i)));
			if (!isChildrenIsomophic)
				return false;
		}

		return true;
	}

    public static boolean areBothFromThisType(Mapping mapping, String type1, String type2) {
        return areBothFromThisType(mapping.first,mapping.second, type1, type2);
    }
	public static boolean areBothFromThisType(Tree t1, Tree t2, String type1, String type2) {
		return isFromType(t1, type1)
				&& isFromType(t2, type2);
	}

	public static boolean isFromType(Tree t1, String... type) {
        if (t1 == null) return false;
        for (String t: type)
		    if (t1.getType().name.equals(t))
                return true;
        return false;
	}

	public static Tree findFirstByType(Tree inputTree, String typeName) {
		if (inputTree == null) return null;
		Tree fieldAnnotation = null;
		for (Tree child : inputTree.getChildren()) {
			if (isFromType(child, typeName)) {
				fieldAnnotation = child;
				break;
			}
		}
		return fieldAnnotation;
	}

	//the commas between the elements of a list, and the semicolons between the members of a type, i.e., { reload: () => void; addCourse: () => void; },
	//but not the semicolon ending a statement, which is a part of the statement
	public static boolean isSeparator(Tree tree, Constants LANG) {
		return tree.isLeaf() && (isFromType(tree, LANG.COMMA) || (isFromType(tree, LANG.SEMICOLON) &&
				tree.getParent() != null && isFromType(tree.getParent(), LANG.OBJECT_TYPE, LANG.INTERFACE_BODY, LANG.CLASS_BODY)));
	}

	public static LineRange getLineRange(Tree tree, String fileContent) {
		int[] lineEnds = LINE_ENDS.get(fileContent, TreeUtilFunctions::lineEnds);

		int pos = tree.getPos();
		int endPos = tree.getEndPos();

		// A position on a line break lies on both lines around it: the start takes the later one unless the range
		// ends on the earlier one, and the end takes the earlier one unless the start lies on no line
		int firstStartLine = firstLine(lineEnds, pos);
		int firstEndLine = firstLine(lineEnds, endPos);
		int startLine = firstStartLine == firstEndLine ? firstStartLine : lastLine(lineEnds, pos, firstStartLine);
		int endLine = startLine != -1 ? firstEndLine : lastLine(lineEnds, endPos, firstEndLine);

		int startLineOffset = startLine == -1 ? -1 : pos - lineStart(lineEnds, startLine);
		int endLineOffset = endLine == -1 ? -1 : endPos - lineStart(lineEnds, endLine);
		return new LineRange(startLine, startLineOffset, endLine, endLineOffset);
	}

	// For each file content, the offset just past every line and its line break
	private static final IdentityWeakCache<String, int[]> LINE_ENDS = new IdentityWeakCache<>();

	private static int[] lineEnds(String fileContent) {
		List<Integer> ends = new ArrayList<>();
		for (int i = 0; i < fileContent.length(); i++) {
			if (fileContent.charAt(i) == '\n') {
				ends.add(i + 1);
			}
		}
		ends.add(fileContent.length() + 1);
		return ends.stream().mapToInt(Integer::intValue).toArray();
	}

	private static int lineStart(int[] lineEnds, int line) {
		return line == 1 ? 0 : lineEnds[line - 2];
	}

	private static int firstLine(int[] lineEnds, int position) {
		if (position < 0 || position > lineEnds[lineEnds.length - 1]) {
			return -1;
		}

		int low = 0, high = lineEnds.length - 1;
		while (low < high) {
			int middle = (low + high) >>> 1;
			if (lineEnds[middle] >= position) {
				high = middle;
			} else {
				low = middle + 1;
			}
		}
		return low + 1;
	}

	private static int lastLine(int[] lineEnds, int position, int firstLine) {
		if (firstLine == -1 || firstLine == lineEnds.length || position != lineEnds[firstLine - 1]) {
			return firstLine;
		}
		return firstLine + 1;
	}

	public record LineRange(int startLine, int startLineOffset, int endLine, int endLineOffset) {}
}
