package gr.uom.java.xmi.diff;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.commons.lang3.tuple.Pair;
import org.refactoringminer.util.PathFileUtils;

import gr.uom.java.xmi.PythonFileProcessor;
import gr.uom.java.xmi.UMLClass;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLCommentGroup;
import gr.uom.java.xmi.ModuleContainer;
import gr.uom.java.xmi.decomposition.AbstractCodeFragment;
import gr.uom.java.xmi.decomposition.AbstractCodeMapping;
import gr.uom.java.xmi.decomposition.CompositeStatementObject;
import gr.uom.java.xmi.decomposition.StatementObject;
import gr.uom.java.xmi.decomposition.UMLOperationBodyMapper;
import gr.uom.java.xmi.decomposition.VariableDeclaration;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLAttribute;
import gr.uom.java.xmi.UMLAbstractClass;
import gr.uom.java.xmi.UMLOperation;

public class UMLCommentListDiff {
	private static final Pattern LEAD_TRAIL_QUOTE = Pattern.compile("^\"|\"$");
	private static final Set<String> TASK_TAGS = Set.of("TODO", "FIXME", "XXX");
	private static final Set<String> DOC_TAGS = Set.of("summary", "param", "typeparam", "name", "returns", "value", "remarks", "exception");
	//the documentation of a parameter, i.e., /// <param name="scene">The loaded scene</param>
	private static final Pattern DOC_PARAMETER = Pattern.compile("^\\W*<param name=\"([^\"]+)\"");
	private List<Pair<UMLComment, UMLComment>> commonComments;
	private List<UMLComment> deletedComments;
	private List<UMLComment> addedComments;
	private boolean manyToManyReformat;
	private boolean manyToManyReformatWithIdenticalText;
	private Set<AbstractCodeMapping> mappings;
	private UMLOperationBodyMapper operationBodyMapper;
	private UMLAbstractClassDiff classDiff;
	//the pairs of an extra identical comment with the counterpart of another comment, i.e., a section separator repeated in the next version
	private List<Pair<UMLComment, UMLComment>> multiMappedDeletedComments = new ArrayList<Pair<UMLComment, UMLComment>>();
	private List<Pair<UMLComment, UMLComment>> multiMappedAddedComments = new ArrayList<Pair<UMLComment, UMLComment>>();

	public UMLCommentListDiff() {
		//empty for use in ModuleContainers
		this.commonComments = new ArrayList<Pair<UMLComment,UMLComment>>();
		this.deletedComments = new ArrayList<UMLComment>();
		this.addedComments = new ArrayList<UMLComment>();
	}

	public void addCommonComment(Pair<UMLComment, UMLComment> pair) {
		this.commonComments.add(pair);
	}

	public List<Pair<UMLComment, UMLComment>> getMultiMappedDeletedComments() {
		return multiMappedDeletedComments;
	}

	public List<Pair<UMLComment, UMLComment>> getMultiMappedAddedComments() {
		return multiMappedAddedComments;
	}

	//a multi-mapped comment matched with its actual counterpart elsewhere
	public void removeMultiMapping(Pair<UMLComment, UMLComment> pair) {
		commonComments.remove(pair);
		multiMappedDeletedComments.remove(pair);
		multiMappedAddedComments.remove(pair);
	}

	public void append(UMLCommentListDiff other) {
		if(this.commonComments != null) {
			this.commonComments.addAll(other.getCommonComments());
		}
		if(this.addedComments != null) {
			this.addedComments.addAll(other.getAddedComments());
		}
		if(this.deletedComments != null) {
			this.deletedComments.addAll(other.getDeletedComments());
		}
	}

	public UMLCommentListDiff(List<UMLComment> commentsBefore, List<UMLComment> commentsAfter, UMLOperationBodyMapper mapper) {
		this.operationBodyMapper = mapper;
		this.mappings = mapper.getMappings();
		List<Pair<UMLComment, UMLComment>> commentedCodePairs = new ArrayList<Pair<UMLComment,UMLComment>>();
		List<UMLComment> remainingCommentsBefore = new ArrayList<UMLComment>(commentsBefore);
		List<UMLComment> remainingCommentsAfter = new ArrayList<UMLComment>(commentsAfter);
		for(Pair<AbstractCodeFragment, UMLComment> pair : mapper.getCommentedCode()) {
			matchEndOfLineCommentOfCommentedCode(pair.getLeft(), pair.getRight(), remainingCommentsBefore, remainingCommentsAfter, commentedCodePairs, true);
		}
		for(Pair<UMLComment, AbstractCodeFragment> pair : mapper.getUnCommentedCode()) {
			matchEndOfLineCommentOfCommentedCode(pair.getRight(), pair.getLeft(), remainingCommentsAfter, remainingCommentsBefore, commentedCodePairs, false);
		}
		List<Pair<UMLComment, UMLComment>> anonymousLambdaPairs = matchedCommentsOfAnonymousReplacedWithLambda(mapper, remainingCommentsBefore, remainingCommentsAfter);
		init(remainingCommentsBefore, remainingCommentsAfter);
		this.commonComments.addAll(commentedCodePairs);
		this.commonComments.addAll(anonymousLambdaPairs);
	}

	//the comments of a lambda belong to its container, while the comments of an anonymous class belong to its operations,
	//thus the comments of an anonymous class replaced with a lambda, or the reverse, belong to one of the two containers only, and are matched by the mapper of the two
	private static List<Pair<UMLComment, UMLComment>> matchedCommentsOfAnonymousReplacedWithLambda(UMLOperationBodyMapper mapper, List<UMLComment> remainingCommentsBefore, List<UMLComment> remainingCommentsAfter) {
		List<Pair<UMLComment, UMLComment>> pairs = new ArrayList<Pair<UMLComment,UMLComment>>();
		for(UMLOperationBodyMapper lambdaMapper : mapper.getLambdaMappers()) {
			if(lambdaMapper.getCommentListDiff() != null) {
				for(Pair<UMLComment, UMLComment> pair : lambdaMapper.getCommentListDiff().getCommonComments()) {
					boolean inContainer1 = mapper.getContainer1().getComments().contains(pair.getLeft());
					boolean inContainer2 = mapper.getContainer2().getComments().contains(pair.getRight());
					if(inContainer1 != inContainer2) {
						boolean removedBefore = remainingCommentsBefore.remove(pair.getLeft());
						boolean removedAfter = remainingCommentsAfter.remove(pair.getRight());
						if(removedBefore || removedAfter) {
							pairs.add(pair);
						}
					}
				}
			}
		}
		return pairs;
	}

	//the end-of-line comment of a statement commented out stays at the end of the commented code, i.e., throw new PathIsExploredException(); // XXX into // throw new PathIsExploredException(); // XXX
	//the same holds for an uncommented statement in the reverse direction
	private static void matchEndOfLineCommentOfCommentedCode(AbstractCodeFragment statement, UMLComment codeComment, List<UMLComment> statementComments, List<UMLComment> codeComments,
			List<Pair<UMLComment, UMLComment>> commentedCodePairs, boolean commented) {
		if(!codeComments.contains(codeComment)) {
			return;
		}
		for(UMLComment statementComment : statementComments) {
			if(endOfLineComment(statementComment, statement.getLocationInfo()) && codeComment.getText().endsWith(statementComment.getFullText())) {
				commentedCodePairs.add(commented ? Pair.of(statementComment, codeComment) : Pair.of(codeComment, statementComment));
				statementComments.remove(statementComment);
				codeComments.remove(codeComment);
				return;
			}
		}
	}

	public UMLCommentListDiff(List<UMLComment> commentsBefore, List<UMLComment> commentsAfter) {
		this.mappings = Collections.emptySet();
		init(commentsBefore, commentsAfter);
	}

	public UMLCommentListDiff(List<UMLComment> commentsBefore, List<UMLComment> commentsAfter, UMLAbstractClassDiff classDiff) {
		this.mappings = Collections.emptySet();
		this.classDiff = classDiff;
		//code commented out in the next version, or uncommented from the previous version, is not matched with comments
		List<UMLComment> commentedCode = commentedCode(commentsAfter, deletedOperations(classDiff));
		List<UMLComment> unCommentedCode = commentedCode(commentsBefore, addedOperations(classDiff));
		List<UMLComment> remainingCommentsBefore = new ArrayList<UMLComment>(commentsBefore);
		remainingCommentsBefore.removeAll(unCommentedCode);
		List<UMLComment> remainingCommentsAfter = new ArrayList<UMLComment>(commentsAfter);
		remainingCommentsAfter.removeAll(commentedCode);
		init(remainingCommentsBefore, remainingCommentsAfter);
		this.deletedComments.addAll(unCommentedCode);
		this.addedComments.addAll(commentedCode);
	}

	private static List<UMLOperation> deletedOperations(UMLAbstractClassDiff classDiff) {
		List<UMLOperation> operations = new ArrayList<UMLOperation>(classDiff.getRemovedOperations());
		if(classDiff.getModelDiff() != null) {
			String filePath = classDiff.getOriginalClass().getLocationInfo().getFilePath();
			for(UMLClass removedClass : classDiff.getModelDiff().getRemovedClasses()) {
				if(removedClass.getLocationInfo().getFilePath().equals(filePath)) {
					operations.addAll(removedClass.getOperations());
				}
			}
		}
		return operations;
	}

	private static List<UMLOperation> addedOperations(UMLAbstractClassDiff classDiff) {
		List<UMLOperation> operations = new ArrayList<UMLOperation>(classDiff.getAddedOperations());
		if(classDiff.getModelDiff() != null) {
			String filePath = classDiff.getNextClass().getLocationInfo().getFilePath();
			for(UMLClass addedClass : classDiff.getModelDiff().getAddedClasses()) {
				if(addedClass.getLocationInfo().getFilePath().equals(filePath)) {
					operations.addAll(addedClass.getOperations());
				}
			}
		}
		return operations;
	}

	//the groups of consecutive Python line comments that, uncommented, declare one of the given operations with an identical body
	private static List<UMLComment> commentedCode(List<UMLComment> comments, List<UMLOperation> operations) {
		List<UMLComment> commentedCode = new ArrayList<UMLComment>();
		if(operations.isEmpty()) {
			return commentedCode;
		}
		List<UMLComment> lineComments = new ArrayList<UMLComment>();
		for(UMLComment comment : comments) {
			if(comment.getLocationInfo().getCodeElementType().equals(CodeElementType.LINE_COMMENT) && PathFileUtils.isPythonFile(comment.getLocationInfo().getFilePath())) {
				lineComments.add(comment);
			}
		}
		lineComments.sort(Comparator.comparingInt(c -> c.getLocationInfo().getStartLine()));
		List<UMLComment> group = new ArrayList<UMLComment>();
		for(UMLComment comment : lineComments) {
			if(!group.isEmpty() && group.get(group.size()-1).getLocationInfo().getStartLine() + 1 != comment.getLocationInfo().getStartLine()) {
				if(declaresOperation(group, operations)) {
					commentedCode.addAll(group);
				}
				group = new ArrayList<UMLComment>();
			}
			group.add(comment);
		}
		if(declaresOperation(group, operations)) {
			commentedCode.addAll(group);
		}
		return commentedCode;
	}

	private static boolean declaresOperation(List<UMLComment> group, List<UMLOperation> operations) {
		if(group.isEmpty()) {
			return false;
		}
		List<String> lines = new ArrayList<String>();
		int indentation = Integer.MAX_VALUE;
		for(UMLComment comment : group) {
			String line = comment.getFullText().substring(1);
			lines.add(line);
			if(!line.isBlank()) {
				indentation = Math.min(indentation, line.length() - line.stripLeading().length());
			}
		}
		StringBuilder code = new StringBuilder();
		for(String line : lines) {
			code.append(line.isBlank() ? "" : line.substring(indentation)).append("\n");
		}
		List<UMLOperation> declaredOperations = PythonFileProcessor.parseOperations(group.get(0).getLocationInfo().getFilePath(), code.toString());
		if(declaredOperations != null) {
			for(UMLOperation declaredOperation : declaredOperations) {
				for(UMLOperation operation : operations) {
					if(declaredOperation.getName().equals(operation.getName()) && declaredOperation.getBody() != null && operation.getBody() != null &&
							declaredOperation.getBody().getBodyHashCode() == operation.getBody().getBodyHashCode()) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private void init(List<UMLComment> commentsBefore, List<UMLComment> commentsAfter) {
		this.commonComments = new ArrayList<Pair<UMLComment,UMLComment>>();
		this.deletedComments = new ArrayList<UMLComment>();
		this.addedComments = new ArrayList<UMLComment>();
		List<UMLComment> deletedComments = new ArrayList<UMLComment>(commentsBefore);
		List<UMLComment> addedComments = new ArrayList<UMLComment>(commentsAfter);
		//check if there exist comment groups, consecutive line comments
		List<UMLCommentGroup> groupsBefore = createCommentGroups(commentsBefore, true);
		List<UMLCommentGroup> groupsAfter = createCommentGroups(commentsAfter, false);
		List<UMLCommentGroup> allGroupsBefore = new ArrayList<UMLCommentGroup>(groupsBefore);
		List<UMLCommentGroup> allGroupsAfter = new ArrayList<UMLCommentGroup>(groupsAfter);
		int groupsBeforeSize = groupsBefore.size();
		int groupsAfterSize = groupsAfter.size();
		List<UMLCommentGroup> groupsBeforeToBeRemoved = new ArrayList<UMLCommentGroup>();
		List<UMLCommentGroup> groupsAfterToBeRemoved = new ArrayList<UMLCommentGroup>();
		//the groups within the statements of a mapping are matched first, then the remaining groups in order
		if(!mappings.isEmpty()) {
			matchGroupsWithSameText(groupsBefore, groupsAfter, groupsBeforeToBeRemoved, groupsAfterToBeRemoved, deletedComments, addedComments, true);
		}
		matchGroupsWithSameText(groupsBefore, groupsAfter, groupsBeforeToBeRemoved, groupsAfterToBeRemoved, deletedComments, addedComments, false);
		groupsBefore.removeAll(groupsBeforeToBeRemoved);
		groupsAfter.removeAll(groupsAfterToBeRemoved);
		for(UMLCommentGroup groupBefore : groupsBefore) {
			for(UMLCommentGroup groupAfter : groupsAfter) {
				if(groupBefore.subGroupSameText(groupAfter) && !groupsAfterToBeRemoved.contains(groupAfter)) {
					for(int i=0; i<groupBefore.getGroup().size(); i++) {
						for(int j=0; j<groupAfter.getGroup().size(); j++) {
							UMLComment commentBefore = groupBefore.getGroup().get(i);
							UMLComment commentAfter = groupAfter.getGroup().get(j);
							if(commentBefore.getText().equals(commentAfter.getText()) && !alreadyMatchedComment(commentBefore, commentAfter) && 
									(groupBefore.isUniqueInGroup(commentBefore) || (i==groupBefore.getGroup().size()-1 && j==groupAfter.getGroup().size()-1))) {
								Pair<UMLComment, UMLComment> pair = Pair.of(commentBefore, commentAfter);
								commonComments.add(pair);
								deletedComments.remove(commentBefore);
								addedComments.remove(commentAfter);
								break;
							}
						}
					}
					groupsBeforeToBeRemoved.add(groupBefore);
					groupsAfterToBeRemoved.add(groupAfter);
					break;
				}
			}
		}
		groupsBefore.removeAll(groupsBeforeToBeRemoved);
		groupsAfter.removeAll(groupsAfterToBeRemoved);
		for(UMLCommentGroup groupBefore : groupsBefore) {
			for(UMLCommentGroup groupAfter : groupsAfter) {
				if(!groupsAfterToBeRemoved.contains(groupAfter)) {
					UMLCommentListDiff diff = groupBefore.modifiedMatchingText(groupAfter);
					if(diff != null) {
						for(Pair<UMLComment, UMLComment> pair : diff.getCommonComments()) {
							commonComments.add(pair);
							deletedComments.remove(pair.getLeft());
							addedComments.remove(pair.getRight());
						}
						groupsBeforeToBeRemoved.add(groupBefore);
						groupsAfterToBeRemoved.add(groupAfter);
						break;
					}
				}
			}
		}
		groupsBefore.removeAll(groupsBeforeToBeRemoved);
		groupsAfter.removeAll(groupsAfterToBeRemoved);
		boolean allRemainingCommentsBelongToGroups = allRemainingCommentsBelongToGroups(deletedComments, groupsBefore) && allRemainingCommentsBelongToGroups(addedComments, groupsAfter);
		if(!allRemainingCommentsBelongToGroups ||
				(groupsBeforeSize <= 1 && groupsAfterSize <= 1)) {
			processRemainingComments(deletedComments, addedComments);
		}
		else if(allRemainingCommentsBelongToGroups && groupsBeforeSize != groupsAfterSize && (groupsBeforeSize <= 1 || groupsAfterSize <= 1)) {
			processRemainingComments(deletedComments, addedComments);
		}
		else {
			//the groups whose identical lines are the most with each other, and with no other group, are modified versions of each other,
			//i.e., // Use as: ... // const backend = createElectronFileInputBackend(electronRemote, 'save', { ... }); ... of compass 63036d30
			for(UMLCommentGroup groupBefore : groupsBefore) {
				UMLCommentGroup groupAfter = uniqueGroupWithMostIdenticalLines(groupBefore, groupsAfter, groupsAfterToBeRemoved);
				if(groupAfter != null && uniqueGroupWithMostIdenticalLines(groupAfter, groupsBefore, groupsBeforeToBeRemoved) == groupBefore) {
					UMLCommentListDiff diff = new UMLCommentListDiff(groupBefore, groupAfter);
					for(Pair<UMLComment, UMLComment> pair : diff.getCommonComments()) {
						commonComments.add(pair);
						deletedComments.remove(pair.getLeft());
						addedComments.remove(pair.getRight());
					}
					groupsBeforeToBeRemoved.add(groupBefore);
					groupsAfterToBeRemoved.add(groupAfter);
				}
			}
			this.deletedComments.addAll(deletedComments);
			this.addedComments.addAll(addedComments);
		}
		removeEmptyLinesOfUnmatchedGroups(allGroupsBefore, allGroupsAfter);
	}

	//an empty line follows the comment it belongs to, i.e., the /// between the paragraphs of a documentation is not matched with the /// of another documentation,
	//when no other line of the two is matched (helix b7a9801b, L874 -> R940)
	void removeEmptyLinesOfUnmatchedGroups(List<UMLCommentGroup> groupsBefore, List<UMLCommentGroup> groupsAfter) {
		List<Pair<UMLComment, UMLComment>> pairsToBeRemoved = new ArrayList<Pair<UMLComment, UMLComment>>();
		for(Pair<UMLComment, UMLComment> pair : commonComments) {
			if(pair.getLeft().getText().isEmpty() && pair.getRight().getText().isEmpty()) {
				UMLCommentGroup groupBefore = groupWithText(pair.getLeft(), groupsBefore);
				UMLCommentGroup groupAfter = groupWithText(pair.getRight(), groupsAfter);
				if((groupBefore != null || groupAfter != null) && !matchedText(groupBefore, groupAfter)) {
					pairsToBeRemoved.add(pair);
				}
			}
		}
		if(pairsToBeRemoved.isEmpty()) {
			return;
		}
		for(Pair<UMLComment, UMLComment> pair : pairsToBeRemoved) {
			removeMultiMapping(pair);
		}
		for(Pair<UMLComment, UMLComment> pair : pairsToBeRemoved) {
			if(commonComments.stream().noneMatch(p -> p.getLeft() == pair.getLeft()) && !deletedComments.contains(pair.getLeft())) {
				deletedComments.add(pair.getLeft());
			}
			if(commonComments.stream().noneMatch(p -> p.getRight() == pair.getRight()) && !addedComments.contains(pair.getRight())) {
				addedComments.add(pair.getRight());
			}
		}
		//the lines of a comment are consecutive again
		deletedComments.sort(Comparator.comparingInt(c -> c.getLocationInfo().getStartOffset()));
		addedComments.sort(Comparator.comparingInt(c -> c.getLocationInfo().getStartOffset()));
	}

	//the group of the comment, or null when all lines of the group are empty
	private static UMLCommentGroup groupWithText(UMLComment comment, List<UMLCommentGroup> groups) {
		for(UMLCommentGroup group : groups) {
			if(group.getGroup().contains(comment)) {
				return group.getGroup().stream().allMatch(c -> c.getText().isEmpty()) ? null : group;
			}
		}
		return null;
	}

	private boolean matchedText(UMLCommentGroup groupBefore, UMLCommentGroup groupAfter) {
		if(groupBefore == null || groupAfter == null) {
			return false;
		}
		for(Pair<UMLComment, UMLComment> pair : commonComments) {
			if(!pair.getLeft().getText().isEmpty() && groupBefore.getGroup().contains(pair.getLeft()) && groupAfter.getGroup().contains(pair.getRight())) {
				return true;
			}
		}
		return false;
	}

	//the group sharing the most identical non-blank lines with the group, or null when none or several groups share the most
	private static UMLCommentGroup uniqueGroupWithMostIdenticalLines(UMLCommentGroup group, List<UMLCommentGroup> candidates, List<UMLCommentGroup> excluded) {
		UMLCommentGroup best = null;
		int bestCount = 0;
		boolean tie = false;
		for(UMLCommentGroup candidate : candidates) {
			if(excluded.contains(candidate)) {
				continue;
			}
			int count = identicalLines(group, candidate);
			if(count > bestCount) {
				best = candidate;
				bestCount = count;
				tie = false;
			}
			else if(count == bestCount && count > 0) {
				tie = true;
			}
		}
		return tie ? null : best;
	}

	private static int identicalLines(UMLCommentGroup group1, UMLCommentGroup group2) {
		int count = 0;
		for(UMLComment comment1 : group1.getGroup()) {
			if(comment1.getText().isBlank()) {
				continue;
			}
			for(UMLComment comment2 : group2.getGroup()) {
				if(comment1.getText().equals(comment2.getText())) {
					count++;
					break;
				}
			}
		}
		return count;
	}

	private void matchGroupsWithSameText(List<UMLCommentGroup> groupsBefore, List<UMLCommentGroup> groupsAfter,
			List<UMLCommentGroup> groupsBeforeToBeRemoved, List<UMLCommentGroup> groupsAfterToBeRemoved,
			List<UMLComment> deletedComments, List<UMLComment> addedComments, boolean withinMappedStatements) {
		for(UMLCommentGroup groupBefore : groupsBefore) {
			if(groupsBeforeToBeRemoved.contains(groupBefore)) {
				continue;
			}
			for(UMLCommentGroup groupAfter : groupsAfter) {
				if(groupBefore.sameText(groupAfter) && !groupsAfterToBeRemoved.contains(groupAfter) &&
						(!withinMappedStatements || withinMappedStatements(groupBefore.getGroup(), groupAfter.getGroup()))) {
					for(int i=0; i<groupBefore.getGroup().size(); i++) {
						UMLComment commentBefore = groupBefore.getGroup().get(i);
						UMLComment commentAfter = groupAfter.getGroup().get(i);
						Pair<UMLComment, UMLComment> pair = Pair.of(commentBefore, commentAfter);
						commonComments.add(pair);
						deletedComments.remove(commentBefore);
						addedComments.remove(commentAfter);
					}
					groupsBeforeToBeRemoved.add(groupBefore);
					groupsAfterToBeRemoved.add(groupAfter);
					break;
				}
			}
		}
	}

	private boolean withinMappedStatements(List<UMLComment> commentsBefore, List<UMLComment> commentsAfter) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1() instanceof StatementObject && mapping.getFragment2() instanceof StatementObject &&
					withinLines(commentsBefore, mapping.getFragment1().getLocationInfo()) && withinLines(commentsAfter, mapping.getFragment2().getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	//an end-of-line comment follows the end of the statement on its last line
	private static boolean withinLines(List<UMLComment> comments, LocationInfo location) {
		for(UMLComment comment : comments) {
			if(comment.getLocationInfo().getStartLine() < location.getStartLine() || comment.getLocationInfo().getEndLine() > location.getEndLine()) {
				return false;
			}
		}
		return true;
	}

	//an end-of-line comment belongs to the whole statement, whereas a comment within a statement may belong to a sub-expression moved elsewhere
	private boolean endOfLineCommentsOfMappedStatements(UMLComment left, UMLComment right) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1() instanceof StatementObject && mapping.getFragment2() instanceof StatementObject &&
					endOfLineComment(left, mapping.getFragment1().getLocationInfo()) && endOfLineComment(right, mapping.getFragment2().getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	//identical comments without a parent or a previous statement, i.e., the /**/ if (value == "none") of the C++ lambdas passed to mapped statements,
	//are matched within the mapped blocks that enclose them, i.e., the bodies of the lambdas
	private boolean withinMappedBlock(UMLComment left, UMLComment right) {
		AbstractCodeMapping innermost = null;
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1() instanceof CompositeStatementObject composite1 && mapping.getFragment2() instanceof CompositeStatementObject &&
					composite1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
					composite1.getLocationInfo().subsumes(left.getLocationInfo())) {
				if(innermost == null || innermost.getFragment1().getLocationInfo().subsumes(composite1.getLocationInfo())) {
					innermost = mapping;
				}
			}
		}
		return innermost != null && innermost.getFragment2().getLocationInfo().subsumes(right.getLocationInfo());
	}

	private static boolean endOfLineComment(UMLComment comment, LocationInfo location) {
		return comment.getLocationInfo().getStartLine() == location.getEndLine() && comment.getLocationInfo().getStartOffset() >= location.getEndOffset();
	}

	private boolean allRemainingCommentsBelongToGroups(List<UMLComment> comments, List<UMLCommentGroup> groups) {
		int matches = 0;
		for(UMLComment comment : comments) {
			for(UMLCommentGroup group : groups) {
				if(group.getGroup().contains(comment) && group.getGroup().size() > 1) {
					matches++;
					break;
				}
			}
		}
		return matches == comments.size();
	}

	public UMLCommentListDiff(UMLCommentGroup groupBefore, UMLCommentGroup groupAfter) {
		this.commonComments = new ArrayList<Pair<UMLComment,UMLComment>>();
		this.deletedComments = new ArrayList<UMLComment>();
		this.addedComments = new ArrayList<UMLComment>();
		this.mappings = Collections.emptySet();
		processRemainingComments(groupBefore.getGroup(), groupAfter.getGroup());
	}

	private boolean mappedPreviousStatement(UMLComment left, UMLComment right) {
		if(left.getPreviousLocations().size() > 0 && right.getPreviousLocations().size() > 0 &&
				left.getPreviousLocations().size() == right.getPreviousLocations().size()) {
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment1().getLocationInfo().equals(left.getPreviousLocations().get(0)) &&
						mapping.getFragment2().getLocationInfo().equals(right.getPreviousLocations().get(0))) {
					return true;
				}
			}
			if(operationBodyMapper != null && operationBodyMapper.getParentMapper() != null) {
				for(AbstractCodeMapping mapping : operationBodyMapper.getParentMapper().getMappings()) {
					if(mapping.getFragment1().getLocationInfo().equals(left.getPreviousLocations().get(0)) &&
							mapping.getFragment2().getLocationInfo().equals(right.getPreviousLocations().get(0))) {
						return true;
					}
				}
			}
			if(classDiff != null) {
				for(Pair<UMLAttribute, UMLAttribute> pair : classDiff.getCommonAtrributes()) {
					if(pair.getLeft().getLocationInfo().equals(left.getPreviousLocations().get(0)) &&
							pair.getRight().getLocationInfo().equals(right.getPreviousLocations().get(0))) {
						return true;
					}
				}
				for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
					if(mapper.getContainer1().getLocationInfo().equals(left.getPreviousLocations().get(0)) &&
							mapper.getContainer2().getLocationInfo().equals(right.getPreviousLocations().get(0))) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean isDeletedCommentWithPreviousDeletedStatement(UMLComment comment) {
		if(comment.getPreviousLocations().size() > 0) {
			boolean mappingFound = false;
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment1().getLocationInfo().equals(comment.getPreviousLocations().get(0))) {
					mappingFound = true;
				}
			}
			if(operationBodyMapper != null && operationBodyMapper.getParentMapper() != null) {
				for(AbstractCodeMapping mapping : operationBodyMapper.getParentMapper().getMappings()) {
					if(mapping.getFragment1().getLocationInfo().equals(comment.getPreviousLocations().get(0))) {
						mappingFound = true;
					}
				}
			}
			if(classDiff != null) {
				for(Pair<UMLAttribute, UMLAttribute> pair : classDiff.getCommonAtrributes()) {
					if(pair.getLeft().getLocationInfo().equals(comment.getPreviousLocations().get(0))) {
						mappingFound = true;
					}
				}
				for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
					if(mapper.getContainer1().getLocationInfo().equals(comment.getPreviousLocations().get(0))) {
						mappingFound = true;
					}
				}
			}
			if(!mappingFound) {
				return true;
			}
		}
		return false;
	}

	private boolean isAddedCommentWithPreviousAddedStatement(UMLComment comment) {
		if(comment.getPreviousLocations().size() > 0) {
			boolean mappingFound = false;
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment2().getLocationInfo().equals(comment.getPreviousLocations().get(0))) {
					mappingFound = true;
				}
			}
			if(operationBodyMapper != null && operationBodyMapper.getParentMapper() != null) {
				for(AbstractCodeMapping mapping : operationBodyMapper.getParentMapper().getMappings()) {
					if(mapping.getFragment2().getLocationInfo().equals(comment.getPreviousLocations().get(0))) {
						mappingFound = true;
					}
				}
			}
			if(classDiff != null) {
				for(Pair<UMLAttribute, UMLAttribute> pair : classDiff.getCommonAtrributes()) {
					if(pair.getRight().getLocationInfo().equals(comment.getPreviousLocations().get(0))) {
						mappingFound = true;
					}
				}
				for(UMLOperationBodyMapper mapper : classDiff.getOperationBodyMapperList()) {
					if(mapper.getContainer2().getLocationInfo().equals(comment.getPreviousLocations().get(0))) {
						mappingFound = true;
					}
				}
			}
			if(!mappingFound) {
				return true;
			}
		}
		return false;
	}

	//comments embedded in a statement, such as argument labels, or ending its line have no previous statement, but belong to their enclosing statement
	//the non-mapped statements of a mapper moving code between operations (extract, inline, merge, move), or of the body it shares with its parent mapper,
	//may be mapped by another such mapper
	private boolean isCommentNestedInNonMappedStatement(UMLComment comment, boolean before) {
		if(operationBodyMapper != null && !operationBodyMapper.isMoveCode() && !sharesBodyWithParentMapper(before)) {
			List<AbstractCodeFragment> nonMappedLeaves = new ArrayList<>(before ? operationBodyMapper.getNonMappedLeavesT1() : operationBodyMapper.getNonMappedLeavesT2());
			//the comments of the test callbacks are matched by the comment diff of the module, while their statements are matched by the callback mappers
			if(operationBodyMapper.getContainer1() instanceof ModuleContainer && operationBodyMapper.getContainer2() instanceof ModuleContainer) {
				collectNonMappedLeavesOfLambdaMappers(operationBodyMapper, before, nonMappedLeaves, Collections.newSetFromMap(new IdentityHashMap<>()));
			}
			for(AbstractCodeFragment leaf : nonMappedLeaves) {
				if(withinLines(List.of(comment), leaf.getLocationInfo())) {
					return true;
				}
			}
		}
		return false;
	}

	private static void collectNonMappedLeavesOfLambdaMappers(UMLOperationBodyMapper mapper, boolean before, List<AbstractCodeFragment> nonMappedLeaves, Set<UMLOperationBodyMapper> visited) {
		List<UMLOperationBodyMapper> lambdaMappers = new ArrayList<>(mapper.getLambdaMappers());
		for(AbstractCodeMapping mapping : mapper.getMappings()) {
			lambdaMappers.addAll(mapping.getLambdaMappers());
		}
		for(UMLOperationBodyMapper lambdaMapper : lambdaMappers) {
			if(visited.add(lambdaMapper)) {
				nonMappedLeaves.addAll(before ? lambdaMapper.getNonMappedLeavesT1() : lambdaMapper.getNonMappedLeavesT2());
				collectNonMappedLeavesOfLambdaMappers(lambdaMapper, before, nonMappedLeaves, visited);
			}
		}
	}

	private boolean sharesBodyWithParentMapper(boolean before) {
		UMLOperationBodyMapper parentMapper = operationBodyMapper.getParentMapper();
		if(parentMapper != null) {
			return before ? parentMapper.getContainer1().equals(operationBodyMapper.getContainer1()) : parentMapper.getContainer2().equals(operationBodyMapper.getContainer2());
		}
		return false;
	}

	private static boolean sameKeyPath(UMLComment left, UMLComment right) {
		return left.getKeyPath() != null && left.getKeyPath().equals(right.getKeyPath());
	}

	private boolean mappedParent(UMLComment left, UMLComment right) {
		if(left.getParent() != null && right.getParent() != null) {
			if(left.getParent().getParent() == null && right.getParent().getParent() == null) {
				return true;
			}
			for(AbstractCodeMapping mapping : mappings) {
				if(mapping.getFragment1().equals(left.getParent()) &&
						mapping.getFragment2().equals(right.getParent())) {
					return true;
				}
			}
		}
		return false;
	}

	private void processRemainingComments(List<UMLComment> commentsBefore, List<UMLComment> commentsAfter) {
		List<UMLComment> deletedComments = new ArrayList<UMLComment>(commentsBefore);
		List<UMLComment> addedComments = new ArrayList<UMLComment>(commentsAfter);
		if(commentsBefore.size() <= commentsAfter.size()) {
			for(UMLComment comment : commentsBefore) {
				List<Integer> matchingIndices = findAllMatchingIndices(commentsAfter, comment);
				List<Boolean> sameKeyPath = new ArrayList<Boolean>();
				List<Boolean> mappedParent = new ArrayList<Boolean>();
				List<Boolean> mappedPreviousStatement = new ArrayList<Boolean>();
				List<Boolean> endOfLineCommentsOfMappedStatements = new ArrayList<Boolean>();
				List<Boolean> withinMappedBlock = new ArrayList<Boolean>();
				List<Boolean> identicalNextComment = new ArrayList<Boolean>();
				if(matchingIndices.size() > 1) {
					for(Integer index : matchingIndices) {
						sameKeyPath.add(sameKeyPath(comment, commentsAfter.get(index)));
						mappedParent.add(mappedParent(comment, commentsAfter.get(index)));
						mappedPreviousStatement.add(mappedPreviousStatement(comment, commentsAfter.get(index)));
						endOfLineCommentsOfMappedStatements.add(endOfLineCommentsOfMappedStatements(comment, commentsAfter.get(index)));
						withinMappedBlock.add(withinMappedBlock(comment, commentsAfter.get(index)));
						if(commentsBefore.indexOf(comment) < commentsBefore.size() - 1 && index < commentsAfter.size() - 1) {
							UMLComment commentAfterLeft = commentsBefore.get(commentsBefore.indexOf(comment)+1);
							UMLComment commentAfterRight = commentsAfter.get(index + 1);
							identicalNextComment.add(commentAfterLeft.getFullText().equals(commentAfterRight.getFullText()));
						}
						else {
							identicalNextComment.add(false);
						}
					}
				}
				int i = -1;
				for(Integer index : matchingIndices) {
					i++;
					if(!alreadyMatchedComment(comment, commentsAfter.get(index))) {
						if(sameKeyPath.contains(true) && sameKeyPath.get(i) == false) {
							continue;
						}
						if(mappedParent.contains(true) && mappedParent.get(i) == false) {
							continue;
						}
						if(mappedPreviousStatement.contains(true) && mappedPreviousStatement.get(i) == false) {
							continue;
						}
						if(endOfLineCommentsOfMappedStatements.contains(true) && endOfLineCommentsOfMappedStatements.get(i) == false) {
							continue;
						}
						if(withinMappedBlock.contains(true) && withinMappedBlock.get(i) == false) {
							continue;
						}
						if(identicalNextComment.contains(true) && identicalNextComment.indexOf(true) == identicalNextComment.lastIndexOf(true)  && identicalNextComment.get(i) == false) {
							continue;
						}
						Pair<UMLComment, UMLComment> pair = Pair.of(comment, commentsAfter.get(index));
						commonComments.add(pair);
						deletedComments.remove(comment);
						addedComments.remove(commentsAfter.get(index));
						break;
					}
				}
			}
		}
		else {
			for(UMLComment comment : commentsAfter) {
				List<Integer> matchingIndices = findAllMatchingIndices(commentsBefore, comment);
				List<Boolean> sameKeyPath = new ArrayList<Boolean>();
				List<Boolean> mappedParent = new ArrayList<Boolean>();
				List<Boolean> mappedPreviousStatement = new ArrayList<Boolean>();
				List<Boolean> endOfLineCommentsOfMappedStatements = new ArrayList<Boolean>();
				List<Boolean> withinMappedBlock = new ArrayList<Boolean>();
				List<Boolean> identicalNextComment = new ArrayList<Boolean>();
				if(matchingIndices.size() > 1) {
					for(Integer index : matchingIndices) {
						sameKeyPath.add(sameKeyPath(commentsBefore.get(index), comment));
						mappedParent.add(mappedParent(commentsBefore.get(index), comment));
						mappedPreviousStatement.add(mappedPreviousStatement(commentsBefore.get(index), comment));
						endOfLineCommentsOfMappedStatements.add(endOfLineCommentsOfMappedStatements(commentsBefore.get(index), comment));
						withinMappedBlock.add(withinMappedBlock(commentsBefore.get(index), comment));
						if(commentsAfter.indexOf(comment) < commentsAfter.size() - 1 && index < commentsBefore.size() - 1) {
							UMLComment commentAfterLeft = commentsBefore.get(index + 1);
							UMLComment commentAfterRight = commentsAfter.get(commentsAfter.indexOf(comment)+1);
							identicalNextComment.add(commentAfterLeft.getFullText().equals(commentAfterRight.getFullText()));
						}
						else {
							identicalNextComment.add(false);
						}
					}
				}
				int i = -1;
				for(Integer index : matchingIndices) {
					i++;
					if(!alreadyMatchedComment(commentsBefore.get(index), comment)) {
						if(sameKeyPath.contains(true) && sameKeyPath.get(i) == false) {
							continue;
						}
						if(mappedParent.contains(true) && mappedParent.get(i) == false) {
							continue;
						}
						if(mappedPreviousStatement.contains(true) && mappedPreviousStatement.get(i) == false) {
							continue;
						}
						if(endOfLineCommentsOfMappedStatements.contains(true) && endOfLineCommentsOfMappedStatements.get(i) == false) {
							continue;
						}
						if(withinMappedBlock.contains(true) && withinMappedBlock.get(i) == false) {
							continue;
						}
						if(identicalNextComment.contains(true) && identicalNextComment.indexOf(true) == identicalNextComment.lastIndexOf(true) && identicalNextComment.get(i) == false) {
							continue;
						}
						Pair<UMLComment, UMLComment> pair = Pair.of(commentsBefore.get(index), comment);
						commonComments.add(pair);
						deletedComments.remove(commentsBefore.get(index));
						addedComments.remove(comment);
						break;
					}
				}
			}
		}
		if(addedComments.isEmpty()) {
			//check potential multi-mappings
			for(UMLComment deletedComment : new ArrayList<>(deletedComments)) {
				for(Pair<UMLComment, UMLComment> pair : commonComments) {
					if(pair.getLeft().getText().equals(deletedComment.getText()) &&
							pair.getRight().getText().equals(deletedComment.getText()) &&
							Objects.equals(pair.getRight().getKeyPath(), deletedComment.getKeyPath()) &&
							!deletedComment.isCommentedCode() && !deletedComment.nestedInCatchBlock() &&
							!isDeletedCommentWithPreviousDeletedStatement(deletedComment) && !isCommentNestedInNonMappedStatement(deletedComment, true)) {
						Pair<UMLComment, UMLComment> newPair = Pair.of(deletedComment, pair.getRight());
						commonComments.add(newPair);
						multiMappedDeletedComments.add(newPair);
						deletedComments.remove(deletedComment);
						break;
					}
				}
			}
		}
		if(deletedComments.isEmpty()) {
			//check potential multi-mappings
			for(UMLComment addedComment : new ArrayList<>(addedComments)) {
				for(Pair<UMLComment, UMLComment> pair : commonComments) {
					if(pair.getLeft().getText().equals(addedComment.getText()) &&
							pair.getRight().getText().equals(addedComment.getText()) &&
							Objects.equals(pair.getLeft().getKeyPath(), addedComment.getKeyPath()) &&
							!addedComment.isCommentedCode() && !addedComment.nestedInCatchBlock() &&
							!isAddedCommentWithPreviousAddedStatement(addedComment) && !isCommentNestedInNonMappedStatement(addedComment, false)) {
						Pair<UMLComment, UMLComment> newPair = Pair.of(pair.getLeft(), addedComment);
						commonComments.add(newPair);
						multiMappedAddedComments.add(newPair);
						addedComments.remove(addedComment);
						break;
					}
				}
			}
		}
		processModifiedComments(deletedComments, addedComments);
	}

	private List<UMLCommentGroup> createCommentGroups(List<UMLComment> commentsBefore, boolean left) {
		List<UMLCommentGroup> groups = new ArrayList<UMLCommentGroup>();
		UMLCommentGroup currentGroup = new UMLCommentGroup();
		StatementObject previousFragment = null;
		for(int i=0; i<commentsBefore.size(); i++) {
			UMLComment current = commentsBefore.get(i);
			if(current.getLocationInfo().getCodeElementType().equals(CodeElementType.LINE_COMMENT)) {
				StatementObject currentFragment = null;
				for(AbstractCodeMapping m : mappings) {
					if(m.getFragment1() instanceof CompositeStatementObject && m.getFragment2() instanceof CompositeStatementObject) {
						break;
					}
					if(m.getFragment1() instanceof StatementObject && m.getFragment2() instanceof StatementObject) {
						if(left && m.getFragment1().getLocationInfo().subsumes(current.getLocationInfo())) {
							currentFragment = (StatementObject) m.getFragment1();
							break;
						}
						else if(m.getFragment1().getLocationInfo().subsumes(current.getLocationInfo())) {
							currentFragment = (StatementObject) m.getFragment2();
							break;
						}
					}
				}
				if(i-1 >= 0) {
					UMLComment previous = commentsBefore.get(i-1);
					if(previous.getLocationInfo().getCodeElementType().equals(CodeElementType.LINE_COMMENT)) {
						if(previous.getLocationInfo().getStartLine() + 1 == current.getLocationInfo().getStartLine()) {
							//consecutive line comments
							currentGroup.addComment(current);
						}
						else if(commentInSameStatementWithLeadingComma(previousFragment, currentFragment, current)) {
							//line comment belongs to the same statement as previous line comment
							currentGroup.addComment(current);
						}
						else {
							//make new group
							if (currentGroup.getGroup().size() > 0) {
								groups.add(new UMLCommentGroup(currentGroup.getGroup()));
							}
							currentGroup = new UMLCommentGroup();
							currentGroup.addComment(current);
						}
					}
					else {
						//make new group
						if (currentGroup.getGroup().size() > 0) {
							groups.add(new UMLCommentGroup(currentGroup.getGroup()));
						}
						currentGroup = new UMLCommentGroup();
						currentGroup.addComment(current);
					}
				}
				else {
					//this is the first line comment
					currentGroup.addComment(current);
				}
				previousFragment = currentFragment;
			}
			else if (currentGroup.getGroup().size() > 0) {
				//there is a comment of different type
				groups.add(new UMLCommentGroup(currentGroup.getGroup()));
				currentGroup = new UMLCommentGroup();
			}
		}
		if(!currentGroup.getGroup().isEmpty())
			groups.add(currentGroup);
		Collections.sort(groups);
		return groups;
	}

	private boolean commentInSameStatementWithLeadingComma(StatementObject previousFragment, StatementObject currentFragment, UMLComment current) {
		if(previousFragment != null && currentFragment != null && previousFragment.equals(currentFragment)) {
			String actualSignature = currentFragment.getActualSignature();
			int indexOfComment = actualSignature.indexOf(current.getFullText());
			if(indexOfComment != -1) {
				int currentIndex = indexOfComment -1;
				while(currentIndex > 0) {
					char c = actualSignature.charAt(currentIndex);
					if(c == ',') {
						return true;
					}
					if(!Character.isWhitespace(c) || c == '\n') {
						return false;
					}
					currentIndex--;
				}
			}
		}
		return false;
	}

	public static List<Integer> findAllMatchingIndices(List<UMLComment> fragments, UMLComment comment) {
		List<Integer> matchingIndices = new ArrayList<>();
		for(int i=0; i<fragments.size(); i++) {
			UMLComment element = fragments.get(i);
			if(comment.getText().equals(element.getText())) {
				matchingIndices.add(i);
			}
			else if(comment.equalTextIgnoringEmptyLines(element)) {
				matchingIndices.add(i);
			}
		}
		return matchingIndices;
	}

	private void processModifiedComments(List<UMLComment> deletedComments, List<UMLComment> addedComments) {
		processModifiedCommentsInMappedStatements(deletedComments, addedComments);
		matchModifiedComments(deletedComments, addedComments);
	}

	private void matchModifiedComments(List<UMLComment> deletedComments, List<UMLComment> addedComments) {
		if(deletedComments.isEmpty() || addedComments.isEmpty()) {
			this.deletedComments.addAll(deletedComments);
			this.addedComments.addAll(addedComments);
			return;
		}
		List<UMLCommentGroup> groupsBefore = createCommentGroups(deletedComments, true);
		List<UMLCommentGroup> groupsAfter = createCommentGroups(addedComments, false);
		List<UMLCommentGroup> groupsBeforeToBeRemoved = new ArrayList<UMLCommentGroup>();
		List<UMLCommentGroup> groupsAfterToBeRemoved = new ArrayList<UMLCommentGroup>();
		if(groupsBefore.size() <= groupsAfter.size()) {
			for(UMLCommentGroup groupBefore : groupsBefore) {
				List<UMLComment> deletedGroupComments = new ArrayList<>(groupBefore.getGroup());
				for(UMLCommentGroup groupAfter : groupsAfter) {
					List<UMLComment> addedGroupComments = new ArrayList<>(groupAfter.getGroup());
					processModifiedComments(groupBefore, groupAfter);
					if(groupBefore.getGroup().isEmpty()) {
						groupsBeforeToBeRemoved.add(groupBefore);
						deletedComments.removeAll(deletedGroupComments);
					}
					if(groupAfter.getGroup().isEmpty()) {
						groupsAfterToBeRemoved.add(groupAfter);
						addedComments.removeAll(addedGroupComments);
					}
				}
			}
		}
		else {
			for(UMLCommentGroup groupAfter : groupsAfter) {
				List<UMLComment> addedGroupComments = new ArrayList<>(groupAfter.getGroup());
				for(UMLCommentGroup groupBefore : groupsBefore) {
					List<UMLComment> deletedGroupComments = new ArrayList<>(groupBefore.getGroup());
					processModifiedComments(groupBefore, groupAfter);
					if(groupBefore.getGroup().isEmpty()) {
						groupsBeforeToBeRemoved.add(groupBefore);
						deletedComments.removeAll(deletedGroupComments);
					}
					if(groupAfter.getGroup().isEmpty()) {
						groupsAfterToBeRemoved.add(groupAfter);
						addedComments.removeAll(addedGroupComments);
					}
				}
			}
		}
		groupsBefore.removeAll(groupsBeforeToBeRemoved);
		groupsAfter.removeAll(groupsAfterToBeRemoved);
		if(groupsBefore.isEmpty() && groupsAfter.isEmpty()) {
			if(deletedComments.size() == addedComments.size() && allBlockComments(deletedComments) && allBlockComments(addedComments)) {
				for(int i=0; i<deletedComments.size(); i++) {
					UMLCommentGroup groupBefore = new UMLCommentGroup();
					UMLCommentGroup groupAfter = new UMLCommentGroup();
					groupBefore.addComment(deletedComments.get(i));
					groupAfter.addComment(addedComments.get(i));
					processModifiedComments(groupBefore, groupAfter);
					this.deletedComments.addAll(groupBefore.getGroup());
					this.addedComments.addAll(groupAfter.getGroup());
				}
			}
			else {
				UMLCommentGroup groupBefore = new UMLCommentGroup();
				for(UMLComment comment : deletedComments)
					groupBefore.addComment(comment);
				UMLCommentGroup groupAfter = new UMLCommentGroup();
				for(UMLComment comment : addedComments)
					groupAfter.addComment(comment);
				processModifiedComments(groupBefore, groupAfter);
				this.deletedComments.addAll(groupBefore.getGroup());
				this.addedComments.addAll(groupAfter.getGroup());
			}
		}
		else {
			//the block comments are not in the groups of line comments, so they are reported here, unless they were matched with the comments above
			for(UMLCommentGroup group : groupsBefore) {
				this.deletedComments.addAll(group.getGroup());
			}
			for(UMLCommentGroup group : groupsAfter) {
				this.addedComments.addAll(group.getGroup());
			}
			for(UMLComment deletedComment : deletedComments) {
				if(deletedComment.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK_COMMENT)) {
					this.deletedComments.add(deletedComment);
				}
			}
			for(UMLComment addedComment : addedComments) {
				if(addedComment.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK_COMMENT)) {
					this.addedComments.add(addedComment);
				}
			}
		}
	}

	//the modified comments that are the only deleted and the only added comment in the statements of a mapping, i.e., /*disable_x=*/true -> /*enable_x=*/false in the arguments of a mapped call
	//several modified comments in the statements of a mapping are matched only with each other, by their text without whitespace,
	//i.e., the re-padded /* .model        = */ m, labels of the arguments of a mapped initializer list
	private void processModifiedCommentsInMappedStatements(List<UMLComment> deletedComments, List<UMLComment> addedComments) {
		for(AbstractCodeMapping mapping : mappings) {
			if(mapping.getFragment1() instanceof StatementObject && mapping.getFragment2() instanceof StatementObject) {
				List<UMLComment> before = commentsIn(deletedComments, mapping.getFragment1().getLocationInfo());
				List<UMLComment> after = commentsIn(addedComments, mapping.getFragment2().getLocationInfo());
				if(before.size() == 1 && after.size() == 1) {
					if(!identicalCommentInOtherVersion(before.get(0), true) && !identicalCommentInOtherVersion(after.get(0), false)) {
						commonComments.add(Pair.of(before.get(0), after.get(0)));
						deletedComments.remove(before.get(0));
						addedComments.remove(after.get(0));
					}
				}
				else if(before.size() > 0 && after.size() > 0) {
					List<UMLComment> remainingAfter = new ArrayList<UMLComment>(after);
					for(UMLComment comment1 : before) {
						String text1 = comment1.getText().replaceAll("\\s", "");
						for(UMLComment comment2 : remainingAfter) {
							if(text1.equals(comment2.getText().replaceAll("\\s", ""))) {
								commonComments.add(Pair.of(comment1, comment2));
								deletedComments.remove(comment1);
								addedComments.remove(comment2);
								remainingAfter.remove(comment2);
								break;
							}
						}
					}
					//the comments left in the statements are matched only with each other
					List<UMLComment> remainingBefore = new ArrayList<UMLComment>(before);
					remainingBefore.retainAll(deletedComments);
					deletedComments.removeAll(remainingBefore);
					addedComments.removeAll(remainingAfter);
					matchModifiedComments(remainingBefore, remainingAfter);
				}
			}
		}
	}

	//whether the other version of the class has a comment with the same text, which is not modified, i.e., the comment of the code duplicated in two methods
	//and extracted in one method, which matches the identical comment of the other method
	private boolean identicalCommentInOtherVersion(UMLComment comment, boolean deleted) {
		UMLAbstractClassDiff diff = operationBodyMapper != null && operationBodyMapper.getClassDiff() != null ? operationBodyMapper.getClassDiff() : classDiff;
		if(diff == null) {
			return false;
		}
		UMLAbstractClass otherVersion = deleted ? diff.getNextClass() : diff.getOriginalClass();
		for(UMLOperation operation : otherVersion.getOperations()) {
			for(UMLComment other : operation.getComments()) {
				if(other.getText().equals(comment.getText())) {
					return true;
				}
			}
		}
		return false;
	}

	private static List<UMLComment> commentsIn(List<UMLComment> comments, LocationInfo location) {
		List<UMLComment> in = new ArrayList<UMLComment>();
		for(UMLComment comment : comments) {
			if(location.subsumes(comment.getLocationInfo())) {
				in.add(comment);
			}
		}
		return in;
	}

	private boolean allBlockComments(List<UMLComment> comments) {
		int count = 0;
		for(UMLComment comment : comments) {
			if(comment.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK_COMMENT)) {
				count++;
			}
		}
		return count == comments.size() && count > 0;
	}

	private void processModifiedComments(UMLCommentGroup groupBefore, UMLCommentGroup groupAfter) {
		List<UMLComment> deletedComments = groupBefore.getGroup();
		List<UMLComment> addedComments = groupAfter.getGroup();
		matchDocumentationOfRenamedParameters(deletedComments, addedComments);
		//match comments differing only in opening/closing quotes
		if(deletedComments.size() <= addedComments.size()) {
			for(UMLComment deletedComment : new ArrayList<>(deletedComments)) {
				String trimmed1 = LEAD_TRAIL_QUOTE.matcher(deletedComment.getText()).replaceAll("");
				for(UMLComment addedComment : new ArrayList<>(addedComments)) {
					String trimmed2 = LEAD_TRAIL_QUOTE.matcher(addedComment.getText()).replaceAll("");
					if(trimmed1.equals(trimmed2)) {
						Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, addedComment);
						commonComments.add(pair);
						deletedComments.remove(deletedComment);
						addedComments.remove(addedComment);
					}
				}
			}
		}
		else {
			for(UMLComment addedComment : new ArrayList<>(addedComments)) {
				String trimmed2 = LEAD_TRAIL_QUOTE.matcher(addedComment.getText()).replaceAll("");
				for(UMLComment deletedComment : new ArrayList<>(deletedComments)) {
					String trimmed1 = LEAD_TRAIL_QUOTE.matcher(deletedComment.getText()).replaceAll("");
					if(trimmed1.equals(trimmed2)) {
						Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, addedComment);
						commonComments.add(pair);
						deletedComments.remove(deletedComment);
						addedComments.remove(addedComment);
					}
				}
			}
		}
		List<UMLComment> deletedToBeDeleted = new ArrayList<UMLComment>();
		List<UMLComment> addedToBeDeleted = new ArrayList<UMLComment>();
		if(deletedComments.size() == addedComments.size()) {
			for(int i=0; i<deletedComments.size(); i++) {
				UMLComment deletedComment = deletedComments.get(i);
				UMLComment addedComment = addedComments.get(i);
				if(deletedComment.getText().replaceAll("\\s", "").equals(addedComment.getText().replaceAll("\\s", ""))) {
					Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, addedComment);
					commonComments.add(pair);
					deletedToBeDeleted.add(deletedComment);
					addedToBeDeleted.add(addedComment);
				}
			}
			deletedComments.removeAll(deletedToBeDeleted);
			addedComments.removeAll(addedToBeDeleted);
		}
		//check if all deleted comments match all added comments
		StringBuilder deletedSB = new StringBuilder();
		List<String> deletedTokenSequence = new ArrayList<String>();
		Map<UMLComment, List<String>> deletedTokenSequenceMap = new LinkedHashMap<>();
		for(UMLComment deletedComment : deletedComments) {
			String text = deletedComment.getText();
			deletedSB.append(text);
			List<String> splitToWords = splitToWords(text);
			deletedTokenSequence.addAll(splitToWords);
			deletedTokenSequenceMap.put(deletedComment, splitToWords);
		}
		StringBuilder addedSB = new StringBuilder();
		List<String> addedTokenSequence = new ArrayList<String>();
		Map<UMLComment, List<String>> addedTokenSequenceMap = new LinkedHashMap<>();
		for(UMLComment addedComment : addedComments) {
			String text = addedComment.getText();
			addedSB.append(text);
			List<String> splitToWords = splitToWords(text);
			addedTokenSequence.addAll(splitToWords);
			addedTokenSequenceMap.put(addedComment, splitToWords);
		}
		if(deletedSB.toString().replaceAll("\\s", "").equals(addedSB.toString().replaceAll("\\s", ""))) {
			//make all pair combinations
			for(UMLComment deletedComment : deletedComments) {
				for(UMLComment addedComment : addedComments) {
					Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, addedComment);
					commonComments.add(pair);
					deletedToBeDeleted.add(deletedComment);
					addedToBeDeleted.add(addedComment);
				}
			}
			if(deletedComments.size() >= 1 && addedComments.size() >= 1) {
				manyToManyReformat = true;
				manyToManyReformatWithIdenticalText = true;
			}
			deletedComments.removeAll(deletedToBeDeleted);
			addedComments.removeAll(addedToBeDeleted);
		}
		else {
			//match comments that one contains a subsequence of the other
			if(deletedTokenSequence.size() <= addedTokenSequence.size()) {
				List<String> longestSubSequence = longestSubSequence(deletedTokenSequence, addedTokenSequence);
				if(longestSubSequence != null && nonPunctuationWords(longestSubSequence) > 1) {
					//make all pair combinations
					boolean entireSubSequenceMatched = false;
					for(UMLComment deletedComment : deletedComments) {
						List<String> containsAnySubSequenceInDeleted = containsAnySubSequence(deletedTokenSequenceMap.get(deletedComment), longestSubSequence);
						if(containsAnySubSequenceInDeleted != null) {
							for(UMLComment addedComment : addedComments) {
								List<String> containsAnySubSequenceInAdded = containsAnySubSequence(addedTokenSequenceMap.get(addedComment), longestSubSequence);
								if(containsAnySubSequenceInAdded != null) {
									if(!alreadyMatchedComment(deletedComment, addedComment)) {
										if(entireSubSequenceMatched && (!containsAnySubSequenceInDeleted.equals(longestSubSequence) || !containsAnySubSequenceInAdded.equals(longestSubSequence))) {
											continue;
										}
										Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, addedComment);
										commonComments.add(pair);
										deletedToBeDeleted.add(deletedComment);
										addedToBeDeleted.add(addedComment);
										if(containsAnySubSequenceInAdded.equals(longestSubSequence) && containsAnySubSequenceInDeleted.equals(longestSubSequence)) {
											entireSubSequenceMatched = true;
										}
									}
								}
							}
						}
					}
					if(deletedComments.size() >= 1 && addedComments.size() >= 1) {
						manyToManyReformat = true;
					}
					deletedComments.removeAll(deletedToBeDeleted);
					addedComments.removeAll(addedToBeDeleted);
				}
			}
			else {
				List<String> longestSubSequence = longestSubSequence(addedTokenSequence, deletedTokenSequence);
				if(longestSubSequence != null && nonPunctuationWords(longestSubSequence) > 1) {
					//make all pair combinations
					boolean entireSubSequenceMatched = false;
					for(UMLComment deletedComment : deletedComments) {
						List<String> containsAnySubSequenceInDeleted = containsAnySubSequence(deletedTokenSequenceMap.get(deletedComment), longestSubSequence);
						if(containsAnySubSequenceInDeleted != null) {
							for(UMLComment addedComment : addedComments) {
								List<String> containsAnySubSequenceInAdded = containsAnySubSequence(addedTokenSequenceMap.get(addedComment), longestSubSequence);
								if(containsAnySubSequenceInAdded != null) {
									if(!alreadyMatchedComment(deletedComment, addedComment) ||
											(longestSubSequence.containsAll(deletedTokenSequenceMap.get(deletedComment)) &&
											deletedTokenSequenceMap.get(deletedComment).size() > 1)) {
										if(entireSubSequenceMatched && (!containsAnySubSequenceInDeleted.equals(longestSubSequence) || !containsAnySubSequenceInAdded.equals(longestSubSequence))) {
											continue;
										}
										Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, addedComment);
										commonComments.add(pair);
										deletedToBeDeleted.add(deletedComment);
										addedToBeDeleted.add(addedComment);
										if(containsAnySubSequenceInAdded.equals(longestSubSequence) && containsAnySubSequenceInDeleted.equals(longestSubSequence)) {
											entireSubSequenceMatched = true;
										}
									}
								}
							}
						}
					}
					if(deletedComments.size() >= 1 && addedComments.size() >= 1) {
						manyToManyReformat = true;
					}
					deletedComments.removeAll(deletedToBeDeleted);
					addedComments.removeAll(addedToBeDeleted);
				}
			}
		}
		if(deletedComments.size() > addedComments.size()) {
			for(UMLComment addedComment : addedComments) {
				String text = addedComment.getText();
				for(int i=0; i<deletedComments.size()-1; i++) {
					List<UMLComment> matches = findConcatenatedMatch(deletedComments, text, i);
					if(matches.size() > 0) {
						for(UMLComment match : matches) {
							Pair<UMLComment, UMLComment> pair = Pair.of(match, addedComment);
							commonComments.add(pair);
							deletedToBeDeleted.add(match);
						}
						addedToBeDeleted.add(addedComment);
						break;
					}
				}
			}
		}
		else {
			for(UMLComment deletedComment : deletedComments) {
				String text = deletedComment.getText();
				for(int i=0; i<addedComments.size()-1; i++) {
					List<UMLComment> matches = findConcatenatedMatch(addedComments, text, i);
					if(matches.size() > 0) {
						for(UMLComment match : matches) {
							Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, match);
							commonComments.add(pair);
							addedToBeDeleted.add(match);
						}
						deletedToBeDeleted.add(deletedComment);
						break;
					}
				}
			}
		}
		deletedComments.removeAll(deletedToBeDeleted);
		addedComments.removeAll(addedToBeDeleted);
		//match comments that one contains the other
		if(deletedComments.size() <= addedComments.size()) {
			for(UMLComment deletedComment : new ArrayList<>(deletedComments)) {
				if(deletedComment.getText().length() > 2) {
					for(UMLComment addedComment : new ArrayList<>(addedComments)) {
						if(addedComment.getText().length() > 2) {
							if(deletedComment.getText().contains(addedComment.getText()) || addedComment.getText().contains(deletedComment.getText())) {
								Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, addedComment);
								commonComments.add(pair);
								deletedComments.remove(deletedComment);
								addedComments.remove(addedComment);
							}
						}
					}
				}
			}
		}
		else {
			for(UMLComment addedComment : new ArrayList<>(addedComments)) {
				if(addedComment.getText().length() > 2) {
					for(UMLComment deletedComment : new ArrayList<>(deletedComments)) {
						if(deletedComment.getText().length() > 2) {
							if(deletedComment.getText().contains(addedComment.getText()) || addedComment.getText().contains(deletedComment.getText())) {
								Pair<UMLComment, UMLComment> pair = Pair.of(deletedComment, addedComment);
								commonComments.add(pair);
								deletedComments.remove(deletedComment);
								addedComments.remove(addedComment);
							}
						}
					}
				}
			}
		}
	}

	//i.e., /// <param name="scene"></param> -> /// <param name="loadingScene"></param> when the parameter scene is renamed to loadingScene
	private void matchDocumentationOfRenamedParameters(List<UMLComment> deletedComments, List<UMLComment> addedComments) {
		if(operationBodyMapper == null || operationBodyMapper.getOperationSignatureDiff().isEmpty()) {
			return;
		}
		for(UMLParameterDiff parameterDiff : operationBodyMapper.getOperationSignatureDiff().get().getParameterDiffList()) {
			UMLComment deletedComment = documentationOfParameter(deletedComments, parameterDiff.getRemovedParameter());
			UMLComment addedComment = documentationOfParameter(addedComments, parameterDiff.getAddedParameter());
			if(deletedComment != null && addedComment != null) {
				commonComments.add(Pair.of(deletedComment, addedComment));
				deletedComments.remove(deletedComment);
				addedComments.remove(addedComment);
			}
		}
	}

	private static UMLComment documentationOfParameter(List<UMLComment> comments, VariableDeclaration parameter) {
		for(UMLComment comment : comments) {
			Matcher matcher = DOC_PARAMETER.matcher(comment.getText());
			if(matcher.find() && matcher.group(1).equals(parameter.getVariableName())) {
				return comment;
			}
		}
		return null;
	}

	private boolean subListInQuotes(List<String> tokenSequence, List<String> subList) {
		int indexOfSubList = Collections.indexOfSubList(tokenSequence, subList);
		if(indexOfSubList != -1 && indexOfSubList > 0 && indexOfSubList + subList.size() < tokenSequence.size()) {
			String previous = tokenSequence.get(indexOfSubList - 1);
			String next = tokenSequence.get(indexOfSubList + subList.size());
			if(previous.equals("\"") && next.equals("\"")) {
				return true;
			}
		}
		return false;
	}

	//a task tag and its author are not content, i.e., TODO(zhiting) shared by #TODO(zhiting): update the docs and #TODO(zhiting)
	private int nonPunctuationWords(List<String> longestSubSequence) {
		int count = 0;
		for(int i=0; i<longestSubSequence.size(); i++) {
			String str = longestSubSequence.get(i);
			if(TASK_TAGS.contains(str)) {
				if(i+1 < longestSubSequence.size() && longestSubSequence.get(i+1).equals("(")) {
					int closing = longestSubSequence.subList(i+1, longestSubSequence.size()).indexOf(")");
					if(closing != -1) {
						i += 1 + closing;
					}
				}
			}
			else if(!Pattern.matches("\\p{Punct}", str) && !str.equals("─")) {
				count++;
			}
		}
		return count;
	}

	//the tags are the same in all documentation comments, i.e., <param name=" shared by <param name="node">The node ...</param> and <param name="objects">The objects ...</param>,
	//while the quoted name of a parameter is content
	private static boolean onlyDocTags(List<String> tokens) {
		for(int i=0; i<tokens.size(); i++) {
			boolean docTag = DOC_TAGS.contains(tokens.get(i)) && (i == 0 || !tokens.get(i-1).equals("\""));
			if(!docTag && !onlyPunctuation(List.of(tokens.get(i)))) {
				return false;
			}
		}
		return true;
	}

	private boolean alreadyMatchedComment(UMLComment deletedComment, UMLComment addedComment) {
		for(Pair<UMLComment, UMLComment> pair : commonComments) {
			if(pair.getLeft() == deletedComment) {
				if(pair.getLeft().getText().contains(pair.getRight().getText()) || pair.getRight().getText().contains(pair.getLeft().getText()))
					return true;
			}
			if(pair.getRight() == addedComment) {
				if(pair.getLeft().getText().contains(pair.getRight().getText()) || pair.getRight().getText().contains(pair.getLeft().getText()))
					return true;
			}
		}
		return false;
	}

	private List<UMLComment> findConcatenatedMatch(List<UMLComment> comments, String text, int startIndex) {
		String target = text.replaceAll("\\s", "");
		StringBuilder concatText = new StringBuilder();
		for(int i=startIndex; i<comments.size(); i++) {
			concatText.append(comments.get(i).getText().replaceAll("\\s", ""));
			if(concatText.length() == target.length() && concatText.toString().equals(target)) {
				return new ArrayList<>(comments.subList(startIndex, i+1));
			}
			//the concatenation only grows, so it cannot match once it is not a prefix of the text
			if(!target.startsWith(concatText.toString())) {
				break;
			}
		}
		return Collections.emptyList();
	}

	//the longest subsequence of tokens of the source found in the target, with more than two tokens or two tokens in quotes,
	//which replaces a found subsequence only when it contains it
	//the subsequences from the same start found in the target are the prefixes of the longest one, and each prefix contains the shorter ones,
	//so the longest one replaces the found subsequence whenever any of its prefixes would
	private List<String> longestSubSequence(List<String> source, List<String> target) {
		int[] matchLengths = longestMatchLengths(source, target);
		List<String> longestSubSequence = null;
		Set<String> longestSubSequenceTokens = null;
		for(int i=0; i<source.size(); i++) {
			int length = matchLengths[i];
			if(length > 2 || (length == 2 && subListInQuotes(target, source.subList(i, i+2)))) {
				List<String> subList = source.subList(i, i+length);
				if(onlyDocTags(subList)) {
					continue;
				}
				if(longestSubSequence == null) {
					longestSubSequence = subList;
					longestSubSequenceTokens = new HashSet<String>(subList);
				}
				else if(subList.size() > longestSubSequence.size()) {
					Set<String> subListTokens = new HashSet<String>(subList);
					if(subListTokens.containsAll(longestSubSequenceTokens)) {
						longestSubSequence = subList;
						longestSubSequenceTokens = subListTokens;
					}
				}
			}
			if(longestSubSequence != null && longestSubSequence.size() == source.size()) {
				break;
			}
		}
		return longestSubSequence;
	}

	//the length of the longest sequence of tokens starting at each position of the source that is found in the target
	private static int[] longestMatchLengths(List<String> source, List<String> target) {
		Map<String, Integer> ids = new HashMap<String, Integer>();
		int[] sourceIds = new int[source.size()];
		for(int i=0; i<source.size(); i++) {
			sourceIds[i] = ids.computeIfAbsent(source.get(i), k -> ids.size());
		}
		int[] targetIds = new int[target.size()];
		for(int j=0; j<target.size(); j++) {
			Integer id = ids.get(target.get(j));
			targetIds[j] = id != null ? id : -1;
		}
		int[] matchLengths = new int[source.size()];
		//common prefix lengths of the source and target suffixes starting at i+1 (next) and i (current)
		int[] next = new int[target.size() + 1];
		int[] current = new int[target.size() + 1];
		for(int i=source.size()-1; i>=0; i--) {
			int max = 0;
			for(int j=target.size()-1; j>=0; j--) {
				current[j] = sourceIds[i] == targetIds[j] ? next[j+1] + 1 : 0;
				if(current[j] > max) {
					max = current[j];
				}
			}
			matchLengths[i] = max;
			int[] swap = next;
			next = current;
			current = swap;
		}
		return matchLengths;
	}

	private static boolean onlyPunctuation(List<String> tokens) {
		for(String token : tokens) {
			for(int i=0; i<token.length(); i++) {
				if(Character.isLetterOrDigit(token.charAt(i))) {
					return false;
				}
			}
		}
		return true;
	}

	private List<String> containsAnySubSequence(List<String> list, List<String> longestSubSequence) {
		if(list.size() > 1 && Collections.indexOfSubList(longestSubSequence, list) != -1)
			return longestSubSequence;
		if(Collections.indexOfSubList(list, longestSubSequence) != -1) {
			return longestSubSequence;
		}
		//a piece of the subsequence continued in the next or previous comment, i.e., a prefix of the subsequence ending the comment or a suffix of the subsequence starting it,
		//while a piece found in the middle of the comment is unrelated to the subsequence, i.e., planning session of PlanningSessionView @description A planning session in Abandon Planning Session @description Abandon a planning session
		//(NikolAI pull request 271 frontend/packages/api-client/src/schema.d.ts L1572 -> R530, besides R1659)
		for(int i=longestSubSequence.size()-1; i>1; i--) {
			List<String> subList = longestSubSequence.subList(0,i);
			int index = Collections.lastIndexOfSubList(list, subList);
			if(index != -1 && onlyPunctuation(list.subList(index + i, list.size()))) {
				return subList;
			}
		}
		for(int i=1; i<longestSubSequence.size()-1; i++) {
			List<String> subList = longestSubSequence.subList(i,longestSubSequence.size());
			int index = Collections.indexOfSubList(list, subList);
			if(index != -1 && onlyPunctuation(list.subList(0, index))) {
				return subList;
			}
		}
		return null;
	}

	private List<String> splitToWords(String sentence) {
		ArrayList<String> words = new ArrayList<String>();
		BreakIterator boundary = BreakIterator.getWordInstance();
		boundary.setText(sentence);
		int start = boundary.first();
		for (int end = boundary.next();
				end != BreakIterator.DONE;
				start = end, end = boundary.next()) {
			String word = sentence.substring(start,end);
			if(!word.isBlank())
				words.add(word);
		}
		return words;
	}

	public List<Pair<UMLComment, UMLComment>> getCommonComments() {
		return commonComments;
	}

	public List<UMLComment> getDeletedComments() {
		return deletedComments;
	}

	public List<UMLComment> getAddedComments() {
		return addedComments;
	}

	public boolean isManyToManyReformat() {
		return manyToManyReformat;
	}

	public boolean isManyToManyReformatWithIdenticalText() {
		return manyToManyReformatWithIdenticalText;
	}
}
