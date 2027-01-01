package gr.uom.java.xmi.decomposition;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.apache.commons.lang3.tuple.Pair;

import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.VariableDeclarationContainer;

//the statements of a container, which are commented out in its other version
class CommentedOutStatements {
	private static final Pattern WHITESPACE = Pattern.compile("\\s+");
	private final VariableDeclarationContainer container;
	//the lines of the comments existing only in the other version
	private final List<Pair<String, UMLComment>> commentLines = new ArrayList<>();
	private final Map<AbstractCodeFragment, Optional<UMLComment>> commentOfLeaf = new IdentityHashMap<>();
	private final Map<AbstractCodeFragment, Optional<UMLComment>> commentWithStatement = new IdentityHashMap<>();
	private final Map<CompositeStatementObject, Boolean> compositesWithCommentedOutLeaf = new IdentityHashMap<>();
	private final Map<AbstractCodeFragment, String> codeWithoutWhitespace = new IdentityHashMap<>();

	CommentedOutStatements(VariableDeclarationContainer container, List<UMLComment> commentsOnlyInOther) {
		this.container = container;
		for(UMLComment comment : commentsOnlyInOther) {
			comment.getText().lines().map(line -> WHITESPACE.matcher(line).replaceAll("")).filter(line -> !line.isEmpty()).forEach(line -> commentLines.add(Pair.of(line, comment)));
		}
	}

	//the composite is commented out within the body of the other composite, thus it is not the counterpart of the other composite, i.e., if(comingFromRemoved) in
	//if(nodeTextEl.isWhiteSpaceOrComment()) { //if (comingFromRemoved) { ... } (javaparser 88279006), unlike //if (a) { commented out before if(a && b) {
	boolean commentedOutWithin(CompositeStatementObject composite, CompositeStatementObject other) {
		return IntStream.range(0, commentLines.size()).anyMatch(i -> other.getLocationInfo().subsumes(commentLines.get(i).getRight().getLocationInfo()) && containsStatement(i, composite));
	}

	//the leaf is commented out, thus it is not the counterpart of a different statement, i.e., sb.append(pkgName); in /* was: ... sb.append(pkgName); ... */ and
	//sb.append("[]"); (jackson-databind JsonMappingException.java), unless the different statement replaces the commented-out one, or is a modified copy of it
	boolean commentedOutInsteadOf(AbstractCodeFragment leaf, AbstractCodeFragment other) {
		if(commentLines.isEmpty() || leaf.getString().equals(other.getString())) {
			return false;
		}
		Optional<UMLComment> comment = commentOfLeaf.computeIfAbsent(leaf, this::commentOf);
		return comment.isPresent() && !replaces(other, leaf, comment.get()) && (!modifiedCopy(leaf, other) || replacesAnotherLeaf(other, leaf));
	}

	private Optional<UMLComment> commentOf(AbstractCodeFragment leaf) {
		Optional<UMLComment> comment = commentWith(leaf);
		//the comment may have the leaf with renamed variables, when it has the enclosing composite and another statement of its body,
		//i.e., // otherRay.previewObjects = null; for otherRay.dragObjects = null; (EditorXR 32ebfdc9)
		for(CompositeStatementObject parent = leaf.getParent(); comment.isEmpty() && parent != null && parent.getParent() != null; parent = parent.getParent()) {
			if(hasCommentedOutLeaf(parent)) {
				comment = commentWith(parent);
			}
		}
		return comment;
	}

	private boolean hasCommentedOutLeaf(CompositeStatementObject composite) {
		return compositesWithCommentedOutLeaf.computeIfAbsent(composite, key -> key.getLeaves().stream().anyMatch(leaf -> commentWith(leaf).isPresent()));
	}

	//each statement is searched in the comments only once
	private Optional<UMLComment> commentWith(AbstractCodeFragment statement) {
		return commentWithStatement.computeIfAbsent(statement, this::findCommentWith);
	}

	//a repeated statement is told apart by the statement next to it,
	//i.e., only one var dragObject = dragObjects[i]; is followed by if (dragObject.CompareTag(k_VRPlayerTag)), as in the comment (EditorXR 32ebfdc9)
	private Optional<UMLComment> findCommentWith(AbstractCodeFragment statement) {
		for(int i=0; i<commentLines.size(); i++) {
			if(containsStatement(i, statement) && (!repeated(statement) || containsNeighbour(i, statement))) {
				return Optional.of(commentLines.get(i).getRight());
			}
		}
		return Optional.empty();
	}

	private boolean containsNeighbour(int lineIndex, AbstractCodeFragment statement) {
		List<AbstractStatement> siblings = statement.getParent().getStatements();
		int index = siblings.indexOf(statement);
		int offset = index < siblings.size() - 1 ? 1 : -1;
		return index != -1 && index + offset >= 0 && lineIndex + offset >= 0 && lineIndex + offset < commentLines.size() &&
				containsStatement(lineIndex + offset, siblings.get(index + offset));
	}

	private boolean repeated(AbstractCodeFragment statement) {
		return statementsOfSameKind(statement).stream().filter(other -> other.getString().equals(statement.getString())).count() > 1;
	}

	private List<? extends AbstractCodeFragment> statementsOfSameKind(AbstractCodeFragment statement) {
		if(container.getBody() == null) {
			return List.of();
		}
		CompositeStatementObject body = container.getBody().getCompositeStatement();
		return statement instanceof CompositeStatementObject ? body.getInnerNodes() : body.getLeaves();
	}

	private boolean containsStatement(int lineIndex, AbstractCodeFragment statement) {
		String commentLine = commentLines.get(lineIndex).getLeft();
		String code = codeWithoutWhitespace.computeIfAbsent(statement, key -> WHITESPACE.matcher(key.getString()).replaceAll(""));
		if(statement instanceof CompositeStatementObject composite) {
			if(composite.getExpressions().isEmpty() || !code.endsWith(")")) {
				return false;
			}
			//the header without parentheses, i.e., if x: in Python or if x { in Rust
			int openingParenthesis = code.indexOf('(');
			String headerWithoutParentheses = code.substring(0, openingParenthesis) + code.substring(openingParenthesis + 1, code.length() - 1);
			return commentLine.contains(code) || commentLine.substring(0, commentLine.length() - 1).endsWith(headerWithoutParentheses);
		}
		//a statement may have more than one line, i.e., //var position = originalRayOrigin.position //  + rotation * ...; (EditorXR 32ebfdc9)
		for(int i=lineIndex+1; i<commentLines.size() && commentLine.length() < code.length() && code.startsWith(commentLine); i++) {
			commentLine += commentLines.get(i).getLeft();
		}
		//the ; is optional in some languages
		return commentLine.equals(code) || code.equals(commentLine + ";");
	}

	//i.e., doEval(valueIndex, firstOutputIndex); -> doEval(valueIndexLocal, outputIndex); (drill b2bbd994), unless the call or assigned variable is one of many,
	//i.e., sb.append(pkgName); and sb.append("[]");
	private boolean modifiedCopy(AbstractCodeFragment leaf, AbstractCodeFragment other) {
		return LeafMapping.sameCallWithIdenticalArgument(leaf, other) || (LeafMapping.sameCallOrTarget(leaf, other) &&
				statementsOfSameKind(leaf).stream().filter(statement -> LeafMapping.sameCallOrTarget(leaf, statement)).count() == 1);
	}

	//i.e., MathUtilsExt.SetTransformOffset(...); after //MathUtilsExt.LerpTransform(...); is not a copy of the MathUtilsExt.SetTransformOffset(...); commented out elsewhere (EditorXR 32ebfdc9)
	private boolean replacesAnotherLeaf(AbstractCodeFragment statement, AbstractCodeFragment leaf) {
		return statementsOfSameKind(leaf).stream().filter(other -> other != leaf)
				.anyMatch(other -> commentOfLeaf.computeIfAbsent(other, this::commentOf).filter(comment -> replaces(statement, other, comment)).isPresent());
	}

	//the statement follows the commented-out code, or is within the statement following it, i.e., //in.close(); if(in != null) { in.closeQuietly(); }
	//It may also precede a comment having only the commented-out leaf, i.e., when(cursor(id)).thenReturn(...); /* when(getLabels(id)).then(...); */ (neo4j 021d17c8)
	private boolean replaces(AbstractCodeFragment statement, AbstractCodeFragment leaf, UMLComment comment) {
		AbstractCodeFragment child = statement;
		CompositeStatementObject parent = statement.getParent();
		while(parent != null && parent != comment.getParent()) {
			child = parent;
			parent = parent.getParent();
		}
		if(parent == null) {
			return false;
		}
		List<AbstractStatement> siblings = parent.getStatements();
		int next = (int)siblings.stream().takeWhile(sibling -> sibling.getLocationInfo().getStartOffset() < comment.getLocationInfo().getStartOffset()).count();
		return (next < siblings.size() && siblings.get(next) == child) || (next > 0 && siblings.get(next - 1) == child && hasOnly(leaf, comment));
	}

	private boolean hasOnly(AbstractCodeFragment leaf, UMLComment comment) {
		String text = commentLines.stream().filter(line -> line.getRight() == comment).map(Pair::getLeft).collect(Collectors.joining());
		return text.equals(WHITESPACE.matcher(leaf.getString()).replaceAll(""));
	}
}
