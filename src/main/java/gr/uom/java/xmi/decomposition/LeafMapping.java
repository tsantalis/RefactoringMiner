package gr.uom.java.xmi.decomposition;

import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.SPLIT_CONDITIONAL_PATTERN_JAVA;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.identicalText;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.SPLIT_CONDITIONAL_PATTERN_PYTHON;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.subConditionIntersection;
import static gr.uom.java.xmi.decomposition.StringBasedHeuristics.hasElseBranch;
import static gr.uom.java.xmi.decomposition.UMLOperationBodyMapper.extractCommentsWithinStatement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.function.BiPredicate;

import org.refactoringminer.api.RefactoringType;

import gr.uom.java.xmi.VariableDeclarationContainer;
import gr.uom.java.xmi.decomposition.replacement.CompositeReplacement;
import gr.uom.java.xmi.decomposition.replacement.MethodInvocationReplacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement;
import gr.uom.java.xmi.decomposition.replacement.Replacement.ReplacementType;
import gr.uom.java.xmi.Constants;
import gr.uom.java.xmi.LeafType;
import gr.uom.java.xmi.InferredType;
import gr.uom.java.xmi.LocationInfo;
import gr.uom.java.xmi.LocationInfo.CodeElementType;
import gr.uom.java.xmi.UMLComment;
import gr.uom.java.xmi.UMLOperation;
import gr.uom.java.xmi.diff.StringDistance;

public class LeafMapping extends AbstractCodeMapping implements Comparable<LeafMapping> {
	private List<Double> levelParentEditDistance;
	private Integer renamedVariablesWithIdenticalInitializers;
	private boolean identicalPreviousStatement;
	private boolean identicalPreviousAndNextStatement;
	private boolean identicalNextStatement;
	private boolean equalNumberOfAssertions;
	private boolean isomorphic;
	private boolean ifParentWithIdenticalElse;
	private boolean ifParentWithIdenticalThen;
	private boolean isKeyword;
	private Map<UMLOperation, Set<AbstractCodeFragment>> extractedStatements;
	private boolean previousCodeExtracted;
	private Set<AbstractCodeMapping> mappings = Collections.emptySet();
	private boolean hasParentMapper;
	private Map<String, String> renamedParameters = Collections.emptyMap();
	private Boolean mutuallyMostSimilarParents;
	private Boolean identicalCompositeChildrenStructure;
	private Double editDistance;
	private boolean distinguishingSurroundingStatements;

	public LeafMapping(AbstractCodeFragment statement1, AbstractCodeFragment statement2,
			VariableDeclarationContainer operation1, VariableDeclarationContainer operation2) {
		super(statement1, statement2, operation1, operation2);
		CompositeStatementObject parent1 = statement1.getParent();
		CompositeStatementObject parent2 = statement2.getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
			parent1 = parent1.getParent(); 
		}
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
			parent2 = parent2.getParent(); 
		}
		if(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
			if(parent1.getStatements().size() > 0 && parent2.getStatements().size() > 0 &&
					parent1.getStatements().get(0) instanceof CompositeStatementObject &&
					parent2.getStatements().get(0) instanceof CompositeStatementObject) {
				CompositeStatementObject ifBlock1 = (CompositeStatementObject) parent1.getStatements().get(0);
				CompositeStatementObject ifBlock2 = (CompositeStatementObject) parent2.getStatements().get(0);
				if(ifBlock1.stringRepresentation().equals(ifBlock2.stringRepresentation()) && !ifBlock1.isBlockReturningDefault()) {
					ifParentWithIdenticalThen = true;
				}
			}
			if(hasElseBranch(parent1) && hasElseBranch(parent2)) {
				CompositeStatementObject elseBlock1 = (CompositeStatementObject) parent1.getStatements().get(1);
				CompositeStatementObject elseBlock2 = (CompositeStatementObject) parent2.getStatements().get(1);
				if(elseBlock1.stringRepresentation().equals(elseBlock2.stringRepresentation()) && !elseBlock1.isBlockReturningDefault()) {
					ifParentWithIdenticalElse = true;
				}
			}
		}
		if(statement1.isKeyword()) {
			isKeyword = true;
		}
	}

	public boolean hasIdenticalPreviousAndNextStatement() {
		if(onlyStatementWithinIdenticalComposite()) {
			return true;
		}
		return identicalPreviousAndNextStatement;
	}

	public void setEqualNumberOfAssertions(boolean equalNumberOfAssertions) {
		this.equalNumberOfAssertions = equalNumberOfAssertions;
	}

	public void setIsomorphic(boolean isomorphic) {
		this.isomorphic = isomorphic;
	}

	//the mappings of the mapper, which provide the mapped neighbouring statements
	public void setMappings(Set<AbstractCodeMapping> mappings) {
		this.mappings = mappings;
	}

	//the statements are in extracted or inlined code, or in a lambda or suite, which is compared by a nested mapper
	public void setHasParentMapper(boolean hasParentMapper) {
		this.hasParentMapper = hasParentMapper;
	}

	//the parameters renamed with very high confidence according to the signatures, i.e., alphabet -> sample_space
	public void setRenamedParameters(Map<String, String> renamedParameters) {
		this.renamedParameters = renamedParameters;
	}

	//the replacements agreeing with a parameter rename, i.e., alphabet = outcomes -> sample_space = outcomes, not pmf = outcomes;
	//a renamed parameter replaced otherwise gives no evidence, i.e., len(alphabet) -> len(self.alphabet)
	private int parameterRenameAgreements() {
		int agreements = 0;
		for(Replacement r : getReplacements()) {
			if(r.getType().equals(ReplacementType.VARIABLE_NAME) && r.getAfter().equals(renamedParameters.get(r.getBefore()))) {
				agreements++;
			}
		}
		return agreements;
	}

	//the surrounding statements distinguish identical statements, i.e., the statements of reordered test cases:
	//first the previous or next statements mapped to each other (or the then branches of else branches), then the blocks that are each other's most similar block, then the identical previous and next statements
	public int compareSurroundingStatements(LeafMapping o) {
		int result = 0;
		boolean mappedNeighbour1 = this.mappedPreviousOrNextStatement() || this.mappedThenBranch();
		boolean mappedNeighbour2 = o.mappedPreviousOrNextStatement() || o.mappedThenBranch();
		int mutuallyMostSimilarParents;
		if(mappedNeighbour1 != mappedNeighbour2) {
			result = mappedNeighbour1 ? -1 : 1;
		}
		else if((mutuallyMostSimilarParents = compareMutuallyMostSimilarParents(o)) != 0) {
			result = mutuallyMostSimilarParents;
		}
		else {
			boolean identicalNeighbours1 = this.identicalNeighbours();
			boolean identicalNeighbours2 = o.identicalNeighbours();
			if(identicalNeighbours1 != identicalNeighbours2) {
				result = identicalNeighbours1 ? -1 : 1;
			}
		}
		//the mapper keeps the mapping selected by the surrounding statements, as with identical previous and next statements
		if(result < 0) {
			this.distinguishingSurroundingStatements = true;
		}
		else if(result > 0) {
			o.distinguishingSurroundingStatements = true;
		}
		return result;
	}

	public boolean hasDistinguishingSurroundingStatements() {
		return distinguishingSurroundingStatements || hasIdenticalPreviousAndNextStatement();
	}

	//the statement before (offset -1) or after (offset 1) the fragment in its block
	private static AbstractCodeFragment neighbour(AbstractCodeFragment fragment, int offset) {
		CompositeStatementObject parent = fragment.getParent();
		if(parent == null) {
			return null;
		}
		List<AbstractStatement> statements = parent.getStatements();
		int index = position(fragment, statements) + offset;
		return index >= 0 && index < statements.size() ? statements.get(index) : null;
	}

	//the index of the statement in its block, unless the block changed after the statement was added
	private static int position(AbstractCodeFragment fragment, List<AbstractStatement> statements) {
		int position = fragment.getIndex();
		if(position < 0 || position >= statements.size() || statements.get(position) != fragment) {
			position = statements.indexOf(fragment);
		}
		return position;
	}

	//the fragments, or the statements enclosing them, if both fragments are the only statements of their blocks,
	//i.e., the if statements of if(response != null) return response; or the catch clauses of a single throw statement
	private AbstractCodeFragment[] surroundedStatements() {
		AbstractCodeFragment statement1 = getFragment1(), statement2 = getFragment2();
		while(onlyStatement(statement1) && onlyStatement(statement2) && statement1.getParent().getParent() != null && statement2.getParent().getParent() != null) {
			statement1 = statement1.getParent();
			statement2 = statement2.getParent();
		}
		return new AbstractCodeFragment[] {statement1, statement2};
	}

	static boolean onlyStatement(AbstractCodeFragment fragment) {
		return fragment.getParent() != null && neighbour(fragment, -1) == null && neighbour(fragment, 1) == null;
	}

	//the previous and the next statements are looked up in a single pass over the mappings
	private boolean mappedPreviousOrNextStatement() {
		AbstractCodeFragment previous1 = neighbour(getFragment1(), -1), previous2 = neighbour(getFragment2(), -1);
		AbstractCodeFragment next1 = neighbour(getFragment1(), 1), next2 = neighbour(getFragment2(), 1);
		boolean previous = previous1 != null && previous2 != null;
		boolean next = next1 != null && next2 != null;
		if(!previous && !next) {
			return false;
		}
		if(mappings instanceof MappingSet mappingSet) {
			return (previous && mappingSet.containsMapping(previous1, previous2)) || (next && mappingSet.containsMapping(next1, next2));
		}
		for(AbstractCodeMapping mapping : mappings) {
			if((previous && mapping.getFragment1() == previous1 && mapping.getFragment2() == previous2) ||
					(next && mapping.getFragment1() == next1 && mapping.getFragment2() == next2)) {
				return true;
			}
		}
		return false;
	}

	//when the mappings share the block of one fragment and their other blocks are in the same container, at most one of them, the one whose other block has more
	//identical statements with the shared block, can have mutually most similar blocks, so the blocks are searched only for this mapping, and not at all when the
	//identical statements are as many
	private int compareMutuallyMostSimilarParents(LeafMapping o) {
		CompositeStatementObject parent1 = getFragment1().getParent(), otherParent1 = o.getFragment1().getParent();
		CompositeStatementObject parent2 = getFragment2().getParent(), otherParent2 = o.getFragment2().getParent();
		if(parent1 == otherParent1 && parent2 == otherParent2) {
			return 0;
		}
		LeafMapping candidate = null;
		if(parent1 != null && parent1 == otherParent1 && parent2 != null && otherParent2 != null && root(parent2) == root(otherParent2)) {
			int common = commonStatements(parent1, parent2), otherCommon = commonStatements(parent1, otherParent2);
			if(common == otherCommon) {
				return 0;
			}
			candidate = common > otherCommon ? this : o;
		}
		else if(parent2 != null && parent2 == otherParent2 && parent1 != null && otherParent1 != null && root(parent1) == root(otherParent1)) {
			int common = commonStatements(parent1, parent2), otherCommon = commonStatements(otherParent1, parent2);
			if(common == otherCommon) {
				return 0;
			}
			candidate = common > otherCommon ? this : o;
		}
		if(candidate != null) {
			return candidate.mutuallyMostSimilarParents() ? (candidate == this ? -1 : 1) : 0;
		}
		boolean mutuallyMostSimilarParents1 = this.mutuallyMostSimilarParents();
		boolean mutuallyMostSimilarParents2 = o.mutuallyMostSimilarParents();
		if(mutuallyMostSimilarParents1 != mutuallyMostSimilarParents2) {
			return mutuallyMostSimilarParents1 ? -1 : 1;
		}
		return 0;
	}

	//the blocks of the fragments are each other's most similar block in the other container, i.e., the moved block of a reordered test case
	private boolean mutuallyMostSimilarParents() {
		if(mutuallyMostSimilarParents == null) {
			CompositeStatementObject parent1 = getFragment1().getParent();
			CompositeStatementObject parent2 = getFragment2().getParent();
			mutuallyMostSimilarParents = parent1 != null && parent2 != null &&
					mostSimilarBlock(parent1, root(parent2)) == parent2 && mostSimilarBlock(parent2, root(parent1)) == parent1;
		}
		return mutuallyMostSimilarParents;
	}

	private static CompositeStatementObject root(CompositeStatementObject composite) {
		while(composite.getParent() != null) {
			composite = composite.getParent();
		}
		return composite;
	}

	//the block under the root with the most identical statements to the block, or null if there is no such unique block
	private static CompositeStatementObject mostSimilarBlock(CompositeStatementObject block, CompositeStatementObject root) {
		CompositeStatementObject mostSimilar = null;
		int maxCommonStatements = 0;
		boolean unique = false;
		for(CompositeStatementObject candidate : root.getInnerNodes()) {
			//a block with fewer statements than the most identical statements so far cannot reach them
			if(candidate.getStatements().size() < maxCommonStatements) {
				continue;
			}
			int common = commonStatements(block, candidate);
			if(common > maxCommonStatements) {
				mostSimilar = candidate;
				maxCommonStatements = common;
				unique = true;
			}
			else if(common == maxCommonStatements && common > 0) {
				unique = false;
			}
		}
		return unique ? mostSimilar : null;
	}

	//the number of identical statements in the blocks, counting each statement at most once
	private static int commonStatements(CompositeStatementObject block1, CompositeStatementObject block2) {
		List<String> statements2 = new ArrayList<>();
		for(AbstractStatement statement2 : block2.getStatements()) {
			statements2.add(statement2.getString());
		}
		int common = 0;
		for(AbstractStatement statement1 : block1.getStatements()) {
			if(statements2.remove(statement1.getString())) {
				common++;
			}
		}
		return common;
	}

	//identical previous and next statements, where the start or end of both blocks counts as identical,
	//of the enclosing statements for fragments without neighbours, unlike their mapped neighbours, which might be mapped wrongly
	private boolean identicalNeighbours() {
		AbstractCodeFragment[] statements = surroundedStatements();
		AbstractCodeFragment previous1 = neighbour(statements[0], -1), previous2 = neighbour(statements[1], -1);
		AbstractCodeFragment next1 = neighbour(statements[0], 1), next2 = neighbour(statements[1], 1);
		if((previous1 == null && next1 == null) || (previous2 == null && next2 == null)) {
			return false;
		}
		return identicalStatements(previous1, previous2) && identicalStatements(next1, next2);
	}

	private static boolean identicalStatements(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		if(fragment1 == null || fragment2 == null) {
			return fragment1 == null && fragment2 == null;
		}
		return identicalText(fragment1, fragment2) && identicalCaughtExceptionTypes(fragment1, fragment2);
	}

	//the string of a catch clause does not contain the type of its exception, i.e., catch(e) for catch(NoClassDefFoundError e) and catch(ClassFormatError e)
	private static boolean identicalCaughtExceptionTypes(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		if(!fragment1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) ||
				!fragment2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
			return true;
		}
		List<String> types1 = fragment1.getVariableDeclarations().stream().map(d -> String.valueOf(d.getType())).collect(Collectors.toList());
		List<String> types2 = fragment2.getVariableDeclarations().stream().map(d -> String.valueOf(d.getType())).collect(Collectors.toList());
		return types1.equals(types2);
	}

	public void setExtractedStatements(Map<UMLOperation, Set<AbstractCodeFragment>> extractedStatements) {
		this.extractedStatements = extractedStatements;
	}

	//a composite replacement is not better than the mapping of a statement, which it additionally matches, when this statement has the same call and more similar text,
	//i.e., service.list().expect("..."); -> let terminal = service.create_pty(...).expect("..."); additionally matches let terminal = service.create(...).expect("..."); (opencode 9b860751),
	//unlike a part of a split statement, i.e., metaDataExtension = component.getExtension(MetaDataExtension.class).get(); (camel c30deabc)
	private CompositeReplacement compositeReplacementWithoutStatementsOf(LeafMapping o) {
		CompositeReplacement composite = this.containsCompositeReplacement();
		if(composite != null && (composite.getAdditionallyMatchedStatements1().contains(o.getFragment1()) || composite.getAdditionallyMatchedStatements2().contains(o.getFragment2())) &&
				sameCallOrTarget(o.getFragment1(), o.getFragment2()) && o.editDistance() < this.editDistance()) {
			return null;
		}
		return composite;
	}

	private int lambdaExactMatches() {
		int exactMatches = 0;
		for(UMLOperationBodyMapper lambdaMapper : getLambdaMappers()) {
			exactMatches += lambdaMapper.exactMatches();
		}
		return exactMatches;
	}

	//whether the replaced calls of the same C++ function template keep their template arguments (1), i.e., std::make_unique<TieredCache>(x) -> std::make_unique<TieredCache>(y) create the same type,
	//or change them (-1), i.e., std::make_unique<LocalCache>(x) -> std::make_unique<TieredCache>(y) create another type, or neither (0)
	static int templateArgumentAgreement(Set<Replacement> replacements) {
		int agreement = 0;
		for(Replacement r : replacements) {
			if(r instanceof MethodInvocationReplacement replacement) {
				String name1 = replacement.getInvokedOperationBefore().getName();
				String name2 = replacement.getInvokedOperationAfter().getName();
				String template1 = StringBasedHeuristics.withoutTemplateArguments(name1);
				String template2 = StringBasedHeuristics.withoutTemplateArguments(name2);
				if(!template1.equals(name1) && !template2.equals(name2) && template1.equals(template2)) {
					if(!name1.equals(name2))
						return -1;
					agreement = 1;
				}
			}
		}
		return agreement;
	}

	//the statements differ only in string literals, which contain the entire text of the string literal they are replaced with, or the other way around,
	//but not msg = '`events` cannot have zero length if `alphabet` is `None`' -> msg += '`alphabet` is `None`' (dit 4b99425d)
	private boolean extendedStringLiteral() {
		boolean found = false;
		String statement = getFragment1().getString();
		for(Replacement r : getReplacements()) {
			if(r.getType().equals(ReplacementType.STRING_LITERAL)) {
				statement = statement.replace(r.getBefore(), r.getAfter());
				String before = textOfStringLiteral(r.getBefore());
				String after = textOfStringLiteral(r.getAfter());
				if(before.isBlank() || after.isBlank() || (!before.contains(after) && !after.contains(before))) {
					return false;
				}
				found = true;
			}
		}
		return found && statement.equals(getFragment2().getString());
	}

	private static String textOfStringLiteral(String literal) {
		int start = 0, end = literal.length();
		while(start < end && (literal.charAt(start) == '"' || literal.charAt(start) == '\'' || literal.charAt(start) == '`')) {
			start++;
		}
		while(end > start && (literal.charAt(end - 1) == '"' || literal.charAt(end - 1) == '\'' || literal.charAt(end - 1) == '`')) {
			end--;
		}
		return literal.substring(start, end);
	}


	@Override
	public int compareTo(LeafMapping o) {
		if(hasParentMapper) {
			int calls = this.compareCalls(o);
			if(calls != 0) {
				return calls;
			}
			//the already mapped statements surrounding the fragments determine first the copy of extracted or inlined code
			int mappedSurroundingStatements = this.compareMappedSurroundingStatements(o);
			if(mappedSurroundingStatements != 0) {
				return mappedSurroundingStatements;
			}
		}
		CompositeReplacement compositeReplacement1 = this.compositeReplacementWithoutStatementsOf(o);
		CompositeReplacement compositeReplacement2 = o.compositeReplacementWithoutStatementsOf(this);
		if(compositeReplacement1 != null || compositeReplacement2 != null) {
			if(compositeReplacement1 != null && compositeReplacement2 == null) {
				return -1;
			}
			else if(compositeReplacement1 == null && compositeReplacement2 != null) {
				return 1;
			}
			else {
				return -Integer.compare(compositeReplacement1.getTotalAdditionallyMatchedStatements(),
						compositeReplacement2.getTotalAdditionallyMatchedStatements());
			}
		}
		else {
			int parameterRenameAgreements1 = this.parameterRenameAgreements();
			int parameterRenameAgreements2 = o.parameterRenameAgreements();
			if(parameterRenameAgreements1 != parameterRenameAgreements2) {
				return -Integer.compare(parameterRenameAgreements1, parameterRenameAgreements2);
			}
			//the variable replaced with a conditional expression is assigned to the same target, unlike the target of the other mapping,
			//i.e., this.documentRouter = builder.documentRouter; -> this.documentRouter = builder.routingBridge != null ? ... : ...;
			//and not this.documentRouter = builder.documentRouter; -> this.processor = builder.indexingProcessor; (hibernate-search 9a25c9dd)
			boolean conditionalAssignedToIdenticalTarget1 = this.conditionalAssignedToIdenticalTarget();
			boolean conditionalAssignedToIdenticalTarget2 = o.conditionalAssignedToIdenticalTarget();
			if(conditionalAssignedToIdenticalTarget1 && !o.identicalAssignedTarget()) {
				return -1;
			}
			else if(conditionalAssignedToIdenticalTarget2 && !this.identicalAssignedTarget()) {
				return 1;
			}
			//the variable renames backed by declarations with identical initializers distinguish the mappings of statements in loops with identical bodies,
			//i.e., s.remove() -> openClientSocket.remove(), when Iterator<Socket> s=openClientSockets.iterator() -> val openClientSocket = openClientSockets.iterator()
			int renamedVariablesWithIdenticalInitializers1 = this.renamedVariablesWithIdenticalInitializers();
			int renamedVariablesWithIdenticalInitializers2 = o.renamedVariablesWithIdenticalInitializers();
			if(renamedVariablesWithIdenticalInitializers1 >= 0 && renamedVariablesWithIdenticalInitializers2 >= 0 &&
					renamedVariablesWithIdenticalInitializers1 != renamedVariablesWithIdenticalInitializers2) {
				return -Integer.compare(renamedVariablesWithIdenticalInitializers1, renamedVariablesWithIdenticalInitializers2);
			}
			double distance1 = this.editDistance();
			double distance2 = o.editDistance();
			if(distance1 != distance2) {
				if(this.isIdenticalWithExtractedVariable() && !o.isIdenticalWithExtractedVariable()) {
					return -1;
				}
				else if(!this.isIdenticalWithExtractedVariable() && o.isIdenticalWithExtractedVariable()) {
					return 1;
				}
				if(this.isIdenticalWithInlinedVariable() && !o.isIdenticalWithInlinedVariable()) {
					return -1;
				}
				else if(!this.isIdenticalWithInlinedVariable() && o.isIdenticalWithInlinedVariable()) {
					return 1;
				}
				if(this.isFieldAssignmentWithParameter() && o.isFieldAssignmentWithParameter()) {
					if(this.isFieldAssignmentWithParameterHavingSameType() && !o.isFieldAssignmentWithParameterHavingSameType()) {
						return -1;
					}
					else if(!this.isFieldAssignmentWithParameterHavingSameType() && o.isFieldAssignmentWithParameterHavingSameType()) {
						return 1;
					}
				}
				computeIdenticalPreviousAndNextStatements(o);
				if(this.identicalPreviousAndNextStatement && !o.identicalPreviousAndNextStatement) {
					return -1;
				}
				else if(!this.identicalPreviousAndNextStatement && o.identicalPreviousAndNextStatement && !this.isSwappedVariableDeclaration() && !o.isSwappedVariableDeclaration()) {
					return 1;
				}
				if(this.identicalPreviousStatement && !o.identicalPreviousStatement) {
					return -1;
				}
				else if(!this.identicalPreviousStatement && o.identicalPreviousStatement) {
					return 1;
				}
				if(this.identicalNextStatement && !o.identicalNextStatement) {
					return -1;
				}
				else if(!this.identicalNextStatement && o.identicalNextStatement) {
					return 1;
				}
				boolean identicalDepthIndexAndParentType1 = this.identicalDepthIndexAndParentType();
				boolean identicalDepthIndexAndParentType2 = o.identicalDepthIndexAndParentType();
				if(identicalDepthIndexAndParentType1 != identicalDepthIndexAndParentType2) {
					int callsAndText = this.compareCallsAndText(o);
					if(callsAndText != 0) {
						return callsAndText;
					}
					return identicalDepthIndexAndParentType1 ? -1 : 1;
				}
				if(this.referencesMapping(o)) {
					return 1;
				}
				else if(o.referencesMapping(this)) {
					return -1;
				}
				if(this.differOnlyInVal() && !o.differOnlyInVal()) {
					return -1;
				}
				else if(!this.differOnlyInVal() && o.differOnlyInVal()) {
					return 1;
				}
				int templateArgumentAgreement1 = templateArgumentAgreement(this.getReplacements());
				int templateArgumentAgreement2 = templateArgumentAgreement(o.getReplacements());
				if(templateArgumentAgreement1 > 0 && templateArgumentAgreement2 < 0) {
					return -1;
				}
				else if(templateArgumentAgreement1 < 0 && templateArgumentAgreement2 > 0) {
					return 1;
				}
				Set<ReplacementType> thisReplacementTypes = this.getReplacementTypes();
				Set<ReplacementType> otherReplacementTypes = o.getReplacementTypes();
				Set<ReplacementType> intersection = new LinkedHashSet<>(thisReplacementTypes);
				intersection.retainAll(otherReplacementTypes);
				if(intersection.size() > 0 && (intersection.equals(thisReplacementTypes) || intersection.equals(otherReplacementTypes))) {
					Set<ReplacementType> thisReplacementTypesWithoutCommon = new LinkedHashSet<>(thisReplacementTypes);
					thisReplacementTypesWithoutCommon.removeAll(intersection);
					Set<ReplacementType> otherReplacementTypesWithoutCommon = new LinkedHashSet<>(otherReplacementTypes);
					otherReplacementTypesWithoutCommon.removeAll(intersection);
					int sameReplacementCount = 0;
					for(ReplacementType type : intersection) {
						String before = null, after = null;
						for(Replacement r : this.getReplacements()) {
							if(r.getType().equals(type)) {
								before = r.getBefore();
								after = r.getAfter();
								break;
							}
						}
						for(Replacement r : o.getReplacements()) {
							if(r.getType().equals(type)) {
								if(before.equals(r.getBefore()) || after.equals(r.getAfter())) {
									sameReplacementCount++;
									break;
								}
							}
						}
					}
					int identicalNodesCount = 0;
					for(ReplacementType type : thisReplacementTypesWithoutCommon) {
						if(type.equals(ReplacementType.STRING_LITERAL) && o.identicalStringLiterals()) {
							identicalNodesCount++;
						}
						else if(type.equals(ReplacementType.NUMBER_LITERAL) && o.identicalNumberLiterals()) {
							identicalNodesCount++;
						}
					}
					for(ReplacementType type : otherReplacementTypesWithoutCommon) {
						if(type.equals(ReplacementType.STRING_LITERAL) && this.identicalStringLiterals()) {
							identicalNodesCount++;
						}
						else if(type.equals(ReplacementType.NUMBER_LITERAL) && this.identicalNumberLiterals()) {
							identicalNodesCount++;
						}
					}
					boolean identicalNodes = false;
					if(thisReplacementTypesWithoutCommon.size() > 0) {
						identicalNodes = identicalNodesCount == thisReplacementTypesWithoutCommon.size();
					}
					else if(otherReplacementTypesWithoutCommon.size() > 0) {
						identicalNodes = identicalNodesCount == otherReplacementTypesWithoutCommon.size();
					}
					if(sameReplacementCount == intersection.size() && identicalNodes) {
						if(intersection.equals(thisReplacementTypes) && !intersection.equals(otherReplacementTypes)) {
							return -1;
						}
						else if(intersection.equals(otherReplacementTypes) && !intersection.equals(thisReplacementTypes)) {
							return 1;
						}
					}
					if(thisReplacementTypes.equals(otherReplacementTypes) && thisReplacementTypes.size() == 1 && thisReplacementTypes.iterator().next().equals(ReplacementType.TYPE)) {
						int thisCompositeTypeReplacements = 0;
						for(Replacement r : this.getReplacements()) {
							if(r.getBefore().contains(".") && r.getBefore().endsWith("." + r.getAfter())) {
								thisCompositeTypeReplacements++;
							}
							else if(r.getAfter().contains(".") && r.getAfter().endsWith("." + r.getBefore())) {
								thisCompositeTypeReplacements++;
							}
						}
						int otherCompositeTypeReplacements = 0;
						for(Replacement r : o.getReplacements()) {
							if(r.getBefore().contains(".") && r.getBefore().endsWith("." + r.getAfter())) {
								otherCompositeTypeReplacements++;
							}
							else if(r.getAfter().contains(".") && r.getAfter().endsWith("." + r.getBefore())) {
								otherCompositeTypeReplacements++;
							}
						}
						if(thisCompositeTypeReplacements == this.getReplacements().size() && otherCompositeTypeReplacements != o.getReplacements().size()) {
							return -1;
						}
						else if(thisCompositeTypeReplacements != this.getReplacements().size() && otherCompositeTypeReplacements == o.getReplacements().size()) {
							return 1;
						}
					}
					for(ReplacementType type : intersection) {
						boolean identicalStringLiterals1 = false;
						for(Replacement r : this.getReplacements()) {
							if(r.getType().equals(type) && r.getBefore().contains("\"") && r.getAfter().contains("\"")) {
								identicalStringLiterals1 = this.identicalStringLiterals();
								break;
							}
						}
						boolean identicalStringLiterals2 = false;
						for(Replacement r : o.getReplacements()) {
							if(r.getType().equals(type) && r.getBefore().contains("\"") && r.getAfter().contains("\"")) {
								identicalStringLiterals2 = o.identicalStringLiterals();
								break;
							}
						}
						if(identicalStringLiterals1 != identicalStringLiterals2) {
							if(identicalStringLiterals1)
								return -1;
							else if(identicalStringLiterals2)
								return 1;
						}
					}
				}
				//a string literal extended with additional text is preferred over a modified string literal,
				//i.e., "<i>$referenceName</i>" -> "static <i>$referenceName</i>" over "<i>$referenceName</i>" -> "<b>$referenceName</b>" (leakcanary 50b3d175)
				if(intersection.size() == 1 && intersection.contains(ReplacementType.STRING_LITERAL)) {
					boolean extendedStringLiteral1 = this.extendedStringLiteral();
					boolean extendedStringLiteral2 = o.extendedStringLiteral();
					if(extendedStringLiteral1 != extendedStringLiteral2) {
						return extendedStringLiteral1 ? -1 : 1;
					}
				}
				if(intersection.size() == 1 && intersection.contains(ReplacementType.STRING_LITERAL) && this.stringLiteralRatio() > 0.5 && o.stringLiteralRatio() > 0.5) {
					return Double.compare(distance1, distance2);
				}
				List<Double> levelParentEditDistance1 = this.levelParentEditDistance();
				List<Double> levelParentEditDistance2 = o.levelParentEditDistance();
				double nLevelParentEditDistance1 = 0, nLevelParentEditDistance2 = 0;
				int minSize = Math.min(levelParentEditDistance1.size(), levelParentEditDistance2.size());
				int headZeros1 = 0;
				int headZeros2 = 0;
				for(int i=0; i<minSize; i++) {
					double d1 = levelParentEditDistance1.get(i);
					nLevelParentEditDistance1 += d1;
					if(d1 == 0 && nLevelParentEditDistance1 == 0) {
						headZeros1++;
					}
					double d2 = levelParentEditDistance2.get(i);
					nLevelParentEditDistance2 += d2;
					if(d2 == 0 && nLevelParentEditDistance2 == 0) {
						headZeros2++;
					}
				}
				if(levelParentEditDistance1.size() > 2 && levelParentEditDistance2.size() > 2 &&
						((levelParentEditDistance1.contains(0.0) && !levelParentEditDistance2.contains(0.0)) ||
						(levelParentEditDistance2.contains(0.0) && !levelParentEditDistance1.contains(0.0))) &&
						(levelParentEditDistance1.get(0) == nLevelParentEditDistance1 ||
						levelParentEditDistance2.get(0) == nLevelParentEditDistance2)) {
					if(nLevelParentEditDistance1 < nLevelParentEditDistance2 && !levelParentEditDistance2.get(0).equals(0.0)) {
						return -1;
					}
					else if(nLevelParentEditDistance2 < nLevelParentEditDistance1 && !levelParentEditDistance1.get(0).equals(0.0)) {
						return 1;
					}
					if(headZeros1 > headZeros2) {
						return -1;
					}
					else if(headZeros2 > headZeros1) {
						return 1;
					}
				}
				if(equalNumberOfAssertions && this.getFragment1().isAssertCall() && this.getFragment2().isAssertCall() && o.getFragment1().isAssertCall() && o.getFragment2().isAssertCall()) {
					if(distance1 < distance2 && thisReplacementTypes.size() < otherReplacementTypes.size()) {
						return Double.compare(distance1, distance2);
					}
					else if(distance1 > distance2 && thisReplacementTypes.size() > otherReplacementTypes.size()) {
						return Double.compare(distance1, distance2);
					}
					int indexDiff1 = Math.abs(this.getFragment1().getIndex() - this.getFragment2().getIndex());
					int indexDiff2 = Math.abs(o.getFragment1().getIndex() - o.getFragment2().getIndex());
					if(indexDiff1 != indexDiff2) {
						int callsAndText = this.compareCallsAndText(o);
						if(callsAndText != 0) {
							return callsAndText;
						}
						return Integer.valueOf(indexDiff1).compareTo(Integer.valueOf(indexDiff2));
					}
				}
				//the bodies of the lambdas distinguish statements that differ in their lambdas, i.e., logger.debug(() -> {...}) with different messages
				if(this.getLambdaMappers().size() > 0 && o.getLambdaMappers().size() > 0) {
					int lambdaExactMatches1 = this.lambdaExactMatches();
					int lambdaExactMatches2 = o.lambdaExactMatches();
					if(lambdaExactMatches1 != lambdaExactMatches2) {
						return -Integer.compare(lambdaExactMatches1, lambdaExactMatches2);
					}
				}
				if(this.getMatchingArgumentsWithOperationInvocation() != o.getMatchingArgumentsWithOperationInvocation()) {
					return -Integer.valueOf(this.getMatchingArgumentsWithOperationInvocation()).compareTo(Integer.valueOf(o.getMatchingArgumentsWithOperationInvocation()));
				}
				int typeIntersection1 = 0;
				int identicalTypeIntersection1 = 0;
				for(String type1 : this.getFragment1().getTypes()) {
					for(String type2 : this.getFragment2().getTypes()) {
						if(type1.equals(type2) || type1.endsWith(type2) || type2.endsWith(type1) || type2.startsWith(type1) || type2.contains(type1)) {
							typeIntersection1++;
						}
						if(type1.equals(type2)) {
							identicalTypeIntersection1++;
						}
					}
				}
				int typeIntersection2 = 0;
				int identicalTypeIntersection2 = 0;
				for(String type1 : o.getFragment1().getTypes()) {
					for(String type2 : o.getFragment2().getTypes()) {
						if(type1.equals(type2) || type1.endsWith(type2) || type2.endsWith(type1) || type2.startsWith(type1) || type2.contains(type1)) {
							typeIntersection2++;
						}
						if(type1.equals(type2)) {
							identicalTypeIntersection2++;
						}
					}
				}
				if(typeIntersection1 > 0 && typeIntersection2 == 0 && o.getFragment1().getTypes().size() > 0 && o.getFragment2().getTypes().size() > 0 && identicalTypeIntersection1 == 0 && identicalTypeIntersection2 == 0) {
					return -1;
				}
				else if(typeIntersection2 > 0 && typeIntersection1 == 0 && this.getFragment1().getTypes().size() > 0 && this.getFragment2().getTypes().size() > 0 && identicalTypeIntersection1 == 0 && identicalTypeIntersection2 == 0) {
					return 1;
				}
				if(this.getFragment1().getVariableDeclarations().size() == this.getFragment2().getVariableDeclarations().size() && typeIntersection1 > 0 && typeIntersection2 == 0 && o.getFragment1().getTypes().size() > 0 && o.getFragment2().getTypes().size() > 0 && identicalTypeIntersection1 >= 0 && identicalTypeIntersection2 == 0) {
					return -1;
				}
				if(o.getFragment1().getVariableDeclarations().size() == o.getFragment2().getVariableDeclarations().size() && typeIntersection2 > 0 && typeIntersection1 == 0 && this.getFragment1().getTypes().size() > 0 && this.getFragment2().getTypes().size() > 0 && identicalTypeIntersection1 == 0 && identicalTypeIntersection2 >= 0) {
					return 1;
				}
				boolean nestedUnderCatchBlockOfSameType1 = this.nestedUnderCatchBlockOfSameExceptionType();
				boolean nestedUnderCatchBlockOfSameType2 = o.nestedUnderCatchBlockOfSameExceptionType();
				if(nestedUnderCatchBlockOfSameType1 && !nestedUnderCatchBlockOfSameType2) {
					return -1;
				}
				else if(!nestedUnderCatchBlockOfSameType1 && nestedUnderCatchBlockOfSameType2) {
					return 1;
				}
				boolean streamAPIMigration1 = this.streamAPIMigration();
				boolean streamAPIMigration2 = o.streamAPIMigration();
				if(streamAPIMigration1 && !streamAPIMigration2) {
					return -1;
				}
				else if(streamAPIMigration2 && !streamAPIMigration1) {
					return 1;
				}
				if(this.getFragment1().getVariableDeclarations().size() > 0 && this.getFragment2().getVariableDeclarations().size() > 0 &&
						o.getFragment1().getVariableDeclarations().size() > 0 && o.getFragment2().getVariableDeclarations().size() > 0 &&
						Math.abs(distance1 - distance2) < 0.02) {
					int depthDiff1 = Math.abs(this.getFragment1().getDepth() - this.getFragment2().getDepth());
					int depthDiff2 = Math.abs(o.getFragment1().getDepth() - o.getFragment2().getDepth());
					if(depthDiff1 != depthDiff2) {
						return Integer.valueOf(depthDiff1).compareTo(Integer.valueOf(depthDiff2));
					}
					else {
						int indexDiff1 = Math.abs(this.getFragment1().getIndex() - this.getFragment2().getIndex());
						int indexDiff2 = Math.abs(o.getFragment1().getIndex() - o.getFragment2().getIndex());
						if(indexDiff1 != indexDiff2 && Math.abs(indexDiff1 - indexDiff2) > 1) {
							return Integer.valueOf(indexDiff1).compareTo(Integer.valueOf(indexDiff2));
						}
					}
				}
				return Double.compare(distance1, distance2);
			}
			else {
				if(this.isIdenticalWithExtractedVariable() && !o.isIdenticalWithExtractedVariable()) {
					return -1;
				}
				else if(!this.isIdenticalWithExtractedVariable() && o.isIdenticalWithExtractedVariable()) {
					return 1;
				}
				else if(this.isIdenticalWithExtractedVariable() && o.isIdenticalWithExtractedVariable()) {
					boolean thisIdenticalCommentsInParent = this.identicalCommentsInParent();
					boolean otherIdenticalCommentsInParent = o.identicalCommentsInParent();
					if(thisIdenticalCommentsInParent && !otherIdenticalCommentsInParent) {
						return -1;
					}
					else if(!thisIdenticalCommentsInParent && otherIdenticalCommentsInParent) {
						return 1;
					}
				}
				if(this.isIdenticalWithInlinedVariable() && !o.isIdenticalWithInlinedVariable()) {
					return -1;
				}
				else if(!this.isIdenticalWithInlinedVariable() && o.isIdenticalWithInlinedVariable()) {
					return 1;
				}
				//the statements of reordered when entries follow their entries
				boolean identicalWhenEntry1 = this.identicalWhenEntry();
				boolean identicalWhenEntry2 = o.identicalWhenEntry();
				if(identicalWhenEntry1 != identicalWhenEntry2) {
					return identicalWhenEntry1 ? -1 : 1;
				}
				if((this.identicalFragments() && o.identicalFragments()) || this.sameChangeInCopies(o)) {
					int surroundingCode = this.compareSurroundingCode(o);
					if(surroundingCode != 0) {
						return surroundingCode;
					}
				}
				//i.e., the var dragObject = dragObjects[i]; followed by the mapped originalScales[i] = dragObject.localScale; (EditorXR 32ebfdc9),
				//unlike result = _typeCache.get(rawType); moved out of its if statement (Defects4J JacksonDatabind 53)
				else if(this.sameFragments(o) && this.sameTypeOfEnclosingStatement() && o.sameTypeOfEnclosingStatement()) {
					int mappedNeighbours = Integer.compare(mappedNeighbours(o.getFragment1(), o.getFragment2()), mappedNeighbours(getFragment1(), getFragment2()));
					if(mappedNeighbours != 0) {
						return mappedNeighbours;
					}
				}
				List<Double> levelParentEditDistance1 = this.levelParentEditDistance();
				List<Double> levelParentEditDistance2 = o.levelParentEditDistance();
				double nLevelParentEditDistance1 = 0, nLevelParentEditDistance2 = 0;
				int minSize = Math.min(levelParentEditDistance1.size(), levelParentEditDistance2.size());
				int headZeros1 = 0;
				int headZeros2 = 0;
				for(int i=0; i<minSize; i++) {
					double d1 = levelParentEditDistance1.get(i);
					nLevelParentEditDistance1 += d1;
					if(d1 == 0 && nLevelParentEditDistance1 == 0) {
						headZeros1++;
					}
					double d2 = levelParentEditDistance2.get(i);
					nLevelParentEditDistance2 += d2;
					if(d2 == 0 && nLevelParentEditDistance2 == 0) {
						headZeros2++;
					}
				}
				boolean allZerosExceptLast1 = headZeros1 == levelParentEditDistance1.size() - 1 && levelParentEditDistance1.get(levelParentEditDistance1.size() - 1) > 0;
				boolean allZerosExceptLast2 = headZeros2 == levelParentEditDistance2.size() - 1 && levelParentEditDistance2.get(levelParentEditDistance2.size() - 1) > 0;
				boolean identicalCompositeChildren1 = this.identicalCompositeChildrenStructure();
				boolean identicalCompositeChildren2 = o.identicalCompositeChildrenStructure();
				boolean zeroDistanceWithMoreThanTwoParents1 = nLevelParentEditDistance1 == 0 && levelParentEditDistance1.size() > 2;
				boolean zeroDistanceWithMoreThanTwoParents2 = nLevelParentEditDistance2 == 0 && levelParentEditDistance2.size() > 2;
				if(identicalCompositeChildren1 && !identicalCompositeChildren2 && !zeroDistanceWithMoreThanTwoParents2) {
					boolean skip = false;
					if(nLevelParentEditDistance2 == 0 && this.isKeyword)
						skip = true;
					if(!skip)
						return -1;
				}
				else if(!identicalCompositeChildren1 && identicalCompositeChildren2 && !zeroDistanceWithMoreThanTwoParents1) {
					boolean skip = false;
					if(nLevelParentEditDistance1 == 0 && o.isKeyword)
						skip = true;
					if(!skip)
						return 1;
				}
				if(identicalCompositeChildren1 && identicalCompositeChildren2 && levelParentEditDistance1.size() > 2 && levelParentEditDistance2.size() > 2
						&& nLevelParentEditDistance1 > 0 && nLevelParentEditDistance2 > 0) {
					if(allZerosExceptLast1 && !allZerosExceptLast2) {
						return -1;
					}
					else if(!allZerosExceptLast1 && allZerosExceptLast2) {
						return 1;
					}
				}
				if(levelParentEditDistance1.size() == levelParentEditDistance2.size()) {
					if(nLevelParentEditDistance1 == 0 && nLevelParentEditDistance2 > 0) { 
						return -1; 
					} 
					else if(nLevelParentEditDistance2 == 0 && nLevelParentEditDistance1 > 0) { 
						return 1; 
					}
					double commonCommentRatio1 = this.commonCommentRatioInVariableScope();
					double commonCommentRatio2 = o.commonCommentRatioInVariableScope();
					if(headZeros1 > headZeros2) {
						if(commonCommentRatio2 > commonCommentRatio1) {
							return 1;
						}
						return -1;
					}
					else if(headZeros2 > headZeros1) {
						if(commonCommentRatio1 > commonCommentRatio2) {
							return -1;
						}
						return 1;
					}
					if(levelParentEditDistance1.size() == 2 && levelParentEditDistance1.get(1).equals(0.0) &&
							levelParentEditDistance2.size() == 2 && levelParentEditDistance2.get(1).equals(0.0) &&
							!levelParentEditDistance1.get(0).equals(levelParentEditDistance2.get(0))) {
						double difference = Math.abs(levelParentEditDistance1.get(0) - levelParentEditDistance2.get(0));
						double min = Math.min(levelParentEditDistance1.get(0), levelParentEditDistance2.get(0));
						if(difference > min) {
							return Double.compare(levelParentEditDistance1.get(0), levelParentEditDistance2.get(0));
						}
					}
					else if(levelParentEditDistance1.size() == 2 && levelParentEditDistance1.get(1).equals(1.0) &&
							levelParentEditDistance2.size() == 2 && levelParentEditDistance2.get(1).equals(1.0) &&
							!levelParentEditDistance1.get(0).equals(levelParentEditDistance2.get(0))) {
						if(levelParentEditDistance1.get(0) < levelParentEditDistance2.get(0) && this.directParentHaveExpressionOverlap()) {
							return Double.compare(levelParentEditDistance1.get(0), levelParentEditDistance2.get(0));
						}
						else if(levelParentEditDistance1.get(0) > levelParentEditDistance2.get(0) && o.directParentHaveExpressionOverlap()) {
							return Double.compare(levelParentEditDistance1.get(0), levelParentEditDistance2.get(0));
						}
					}
				}
				if((levelParentEditDistance1.size() != levelParentEditDistance2.size() ||
						(levelParentEditDistance1.contains(0.0) && !levelParentEditDistance2.contains(0.0)) ||
						(levelParentEditDistance2.contains(0.0) && !levelParentEditDistance1.contains(0.0))) &&
						!levelParentEditDistance1.get(0).equals(levelParentEditDistance2.get(0))) {
					if(nLevelParentEditDistance1 < nLevelParentEditDistance2 && !levelParentEditDistance2.get(0).equals(0.0) && !o.ifParentWithIdenticalElse) {
						return -1;
					}
					else if(nLevelParentEditDistance2 < nLevelParentEditDistance1 && !levelParentEditDistance1.get(0).equals(0.0) && !this.ifParentWithIdenticalElse) {
						return 1;
					}
					if(headZeros1 > headZeros2) {
						return -1;
					}
					else if(headZeros2 > headZeros1) {
						return 1;
					}
				}
				if(this.ifParentWithIdenticalElse && !o.ifParentWithIdenticalElse) {
					return -1;
				}
				else if(o.ifParentWithIdenticalElse && !this.ifParentWithIdenticalElse) {
					return 1;
				}
				if(this.ifParentWithIdenticalThen && !o.ifParentWithIdenticalThen) {
					return -1;
				}
				else if(o.ifParentWithIdenticalThen && !this.ifParentWithIdenticalThen) {
					return 1;
				}
				int depthDiff1 = Math.abs(this.getFragment1().getDepth() - this.getFragment2().getDepth());
				int depthDiff2 = Math.abs(o.getFragment1().getDepth() - o.getFragment2().getDepth());
				if(depthDiff1 != depthDiff2) {
					return Integer.valueOf(depthDiff1).compareTo(Integer.valueOf(depthDiff2));
				}
				else {
					//identical statements cannot be distinguished by their replacements, but by their surrounding statements
					if(this.getReplacements().isEmpty() && o.getReplacements().isEmpty()) {
						int surroundingStatements = this.compareSurroundingStatements(o);
						if(surroundingStatements != 0) {
							return surroundingStatements;
						}
					}
					int indexDiff1 = Math.abs(this.getFragment1().getIndex() - this.getFragment2().getIndex());
					int indexDiff2 = Math.abs(o.getFragment1().getIndex() - o.getFragment2().getIndex());
					if(indexDiff1 != indexDiff2) {
						computeIdenticalPreviousAndNextStatements(o);
						if(this.identicalPreviousAndNextStatement && !o.identicalPreviousAndNextStatement) {
							return -1;
						}
						else if(!this.identicalPreviousAndNextStatement && o.identicalPreviousAndNextStatement) {
							return 1;
						}
						int enhancedForCollections = this.compareEnhancedForCollectionsInParent(o);
						if(enhancedForCollections != 0) {
							return enhancedForCollections;
						}
						if(this.previousCodeExtracted && !o.previousCodeExtracted) {
							return -1;
						}
						else if(!this.previousCodeExtracted && o.previousCodeExtracted) {
							return 1;
						}
						return Integer.valueOf(indexDiff1).compareTo(Integer.valueOf(indexDiff2));
					}
					else {
						double parentEditDistance1 = levelParentEditDistance1.get(0);
						double parentEditDistance2 = levelParentEditDistance2.get(0);
						boolean sameVariableDeclarationTypeInParent1 = this.sameVariableDeclarationTypeInParent();
						boolean sameVariableDeclarationTypeInParent2 = o.sameVariableDeclarationTypeInParent();
						if(parentEditDistance1 >= 0 && parentEditDistance2 >= 0 && sameVariableDeclarationTypeInParent1 != sameVariableDeclarationTypeInParent2) {
							if(sameVariableDeclarationTypeInParent1 && !sameVariableDeclarationTypeInParent2) {
								return -1;
							}
							if(!sameVariableDeclarationTypeInParent1 && sameVariableDeclarationTypeInParent2) {
								return 1;
							}
						}
						Set<String> set1 = this.parentVariableTokenIntersection();
						Set<String> set2 = o.parentVariableTokenIntersection();
						if(parentEditDistance1 >= 0 && parentEditDistance2 >= 0 && set1.size() != set2.size()) {
							if(set1.size() > set2.size()) {
								return -1;
							}
							else if(set1.size() < set2.size()) {
								return 1;
							}
						}
						//a common condition of the parents, i.e., digit < 0, distinguishes them better than their variables (guava 31fc1920)
						int commonConditionalsInParent1 = this.commonConditionalsInParent();
						int commonConditionalsInParent2 = o.commonConditionalsInParent();
						if(parentEditDistance1 >= 0 && parentEditDistance2 >= 0 && commonConditionalsInParent1 != commonConditionalsInParent2) {
							if(commonConditionalsInParent1 > commonConditionalsInParent2) {
								return -1;
							}
							else if(commonConditionalsInParent1 < commonConditionalsInParent2) {
								return 1;
							}
						}
						boolean directParentsReferenceSameVariables1 = this.directParentsReferenceSameVariables();
						boolean directParentsReferenceSameVariables2 = o.directParentsReferenceSameVariables();
						if(parentEditDistance1 >= 0 && parentEditDistance2 >= 0 && directParentsReferenceSameVariables1 != directParentsReferenceSameVariables2) {
							if(directParentsReferenceSameVariables1 && !directParentsReferenceSameVariables2) {
								return -1;
							}
							if(!directParentsReferenceSameVariables1 && directParentsReferenceSameVariables2) {
								return 1;
							}
						}
						if(this.equalContainer() && o.equalContainer() &&
								levelParentEditDistance1.size() == 2 && levelParentEditDistance1.get(1).equals(0.0) &&
								levelParentEditDistance2.size() == 2 && levelParentEditDistance2.get(1).equals(0.0) &&
								!levelParentEditDistance1.get(0).equals(levelParentEditDistance2.get(0))) {
							int parentIndexDiff1 = this.parentIndexDiff();
							int parentIndexDiff2 = o.parentIndexDiff();
							if(parentIndexDiff1 != parentIndexDiff2) {
								//i.e., the statement of for(typeManager : builder.indexed) follows for(typeManagerBuilder : builder.indexed.values()) (hibernate-search 9a25c9dd)
								int enhancedForCollections = this.compareEnhancedForCollectionsInParent(o);
								if(enhancedForCollections != 0) {
									return enhancedForCollections;
								}
								return Integer.valueOf(parentIndexDiff1).compareTo(Integer.valueOf(parentIndexDiff2));
							}
						}
						boolean streamAPIMigration1 = this.streamAPIMigration();
						boolean streamAPIMigration2 = o.streamAPIMigration();
						if(streamAPIMigration1 && !streamAPIMigration2) {
							return -1;
						}
						else if(streamAPIMigration2 && !streamAPIMigration1) {
							return 1;
						}
						boolean thisIdenticalCommentsInParent = this.identicalCommentsInParent();
						boolean otherIdenticalCommentsInParent = o.identicalCommentsInParent();
						if(thisIdenticalCommentsInParent && !otherIdenticalCommentsInParent) {
							return -1;
						}
						else if(!thisIdenticalCommentsInParent && otherIdenticalCommentsInParent) {
							return 1;
						}
						if(parentEditDistance1 == parentEditDistance2) {
							computeIdenticalPreviousAndNextStatements(o);
							if(this.identicalPreviousAndNextStatement && !o.identicalPreviousAndNextStatement) {
								return -1;
							}
							else if(!this.identicalPreviousAndNextStatement && o.identicalPreviousAndNextStatement) {
								return 1;
							}
							boolean underElse1 = this.underElse();
							boolean underElse2 = o.underElse();
							if(underElse1 && !underElse2) {
								return -1;
							}
							else if(!underElse1 && underElse2) {
								return 1;
							}
							int locationSum1 = this.getFragment1().getLocationInfo().getStartLine() + this.getFragment2().getLocationInfo().getStartLine();
							int locationSum2 = o.getFragment1().getLocationInfo().getStartLine() + o.getFragment2().getLocationInfo().getStartLine();
							return Integer.valueOf(locationSum1).compareTo(Integer.valueOf(locationSum2));
						}
						return Double.compare(parentEditDistance1, parentEditDistance2);
					}
				}
			}
		}
	}

	private boolean identicalStringLiterals() {
		List<LeafExpression> stringLiterals1 = this.getFragment1().getStringLiterals();
		List<LeafExpression> stringLiterals2 = this.getFragment2().getStringLiterals();
		if(stringLiterals1.size() > 0 && stringLiterals1.size() == stringLiterals2.size()) {
			int matches = 0;
			for(int i=0; i<stringLiterals1.size(); i++) {
				LeafExpression expr1 = stringLiterals1.get(i);
				LeafExpression expr2 = stringLiterals2.get(i);
				if(expr1.getString().equals(expr2.getString())) {
					matches++;
				}
			}
			return matches == stringLiterals1.size();
		}
		return false;
	}

	private boolean identicalNumberLiterals() {
		List<LeafExpression> numberLiterals1 = this.getFragment1().getNumberLiterals();
		List<LeafExpression> numberLiterals2 = this.getFragment2().getNumberLiterals();
		if(numberLiterals1.size() > 0 && numberLiterals1.size() == numberLiterals2.size()) {
			int matches = 0;
			for(int i=0; i<numberLiterals1.size(); i++) {
				LeafExpression expr1 = numberLiterals1.get(i);
				LeafExpression expr2 = numberLiterals2.get(i);
				if(expr1.getString().equals(expr2.getString())) {
					matches++;
				}
			}
			return matches == numberLiterals1.size();
		}
		return false;
	}

	public List<UMLOperationBodyMapper> nestedLambdaMappers() {
		List<UMLOperationBodyMapper> nestedLambdaMappers = new ArrayList<UMLOperationBodyMapper>();
		for(UMLOperationBodyMapper lambdaMapper : this.getLambdaMappers()) {
			for(AbstractCodeMapping mapping : lambdaMapper.getMappings()) {
				if(mapping.getLambdaMappers().size() > 0) {
					nestedLambdaMappers.addAll(mapping.getLambdaMappers());
				}
			}
		}
		return nestedLambdaMappers;
	}

	private boolean streamAPIMigration() {
		if(getFragment1() instanceof StatementObject && getFragment2() instanceof AbstractExpression) {
			AbstractExpression expr2 = (AbstractExpression)getFragment2();
			VariableDeclarationContainer lambda = expr2.getLambdaOwner();
			if(lambda != null) {
				AbstractCodeFragment lambdaStatement2 = null;
				while(lambda instanceof LambdaExpressionObject &&
						((LambdaExpressionObject)lambda).getOwner() instanceof LambdaExpressionObject) {
					lambda = ((LambdaExpressionObject)lambda).getOwner();
				}
				if(((LambdaExpressionObject)lambda).getOwner() != null && ((LambdaExpressionObject)lambda).getOwner().getBody() != null) {
					for(AbstractCodeFragment fragment2 : ((LambdaExpressionObject)lambda).getOwner().getBody().getCompositeStatement().getLeaves()) {
						if(fragment2.getLambdas().contains(lambda)) {
							lambdaStatement2 = fragment2;
							break;
						}
					}
				}
				CompositeStatementObject parent1 = getFragment1().getParent();
				while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
					parent1 = parent1.getParent();
				}
				if(parent1 != null && lambdaStatement2 != null) {
					for(AbstractExpression expr1 : parent1.getExpressions()) {
						if(lambdaStatement2.findExpression(expr1.getString()).size() > 0) {
							return true;
						}
						if(expr1.getString().endsWith(".get()")) {
							String prefix = expr1.getString().substring(0, expr1.getString().length()-6);
							if(lambdaStatement2.findExpression(prefix).size() > 0) {
								return true;
							}
						}
						if(expr1.getString().endsWith(".isPresent()")) {
							String prefix = expr1.getString().substring(0, expr1.getString().length()-12);
							if(lambdaStatement2.findExpression(prefix).size() > 0) {
								return true;
							}
						}
					}
				}
			}
		}
		else if(getFragment1() instanceof StatementObject && getFragment2() instanceof StatementObject &&
				getFragment1().getLambdas().size() == 0 && getFragment2().getLambdas().size() > 0 &&
				getFragment1().getMethodInvocations().size() > 0 && getFragment2().getMethodInvocations().size() > 0) {
			AbstractCall call1 = getFragment1().getMethodInvocations().get(getFragment1().getMethodInvocations().size()-1);
			AbstractCall call2 = getFragment2().getMethodInvocations().get(getFragment2().getMethodInvocations().size()-1);
			if(call1.actualString().equals(call2.actualString())) {
				return true;
			}
		}
		return false;
	}

	private boolean underElse() {
		return isUnderElseBranch(getFragment1()) && isUnderElseBranch(getFragment2());
	}
	
	//the fragments are nested in when entries with identical conditions, i.e., STRING_IN_UTF8 -> { ... }
	private boolean identicalWhenEntry() {
		CompositeStatementObject whenEntry1 = enclosingWhenEntry(getFragment1());
		CompositeStatementObject whenEntry2 = enclosingWhenEntry(getFragment2());
		return whenEntry1 != null && whenEntry2 != null && whenEntry1.getString().equals(whenEntry2.getString());
	}

	private static CompositeStatementObject enclosingWhenEntry(AbstractCodeFragment fragment) {
		for(CompositeStatementObject parent = fragment.getParent(); parent != null; parent = parent.getParent()) {
			if(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY)) {
				return parent;
			}
		}
		return null;
	}

	//the statement calling the same method with the same number of arguments is better than a statement calling a different method,
	//i.e., getOrConnect(possibleAddress, true); -> Connection conn = getOrConnect(target, true); and not Connection conn = getConnection(possibleAddress); (hazelcast 204bf49c)
	int compareCalls(LeafMapping o) {
		if(this.sameCall() && o.differentCall()) {
			return -1;
		}
		if(o.sameCall() && this.differentCall()) {
			return 1;
		}
		//i.e., buffer.append(getSpecificObjCType(type)); -> buffer.append(getSpecificObjCType(returnType)); and not buffer.append(getFullLambdaName(binding)); (j2objc d05d92de)
		if(this.sameCall() && o.sameCall()) {
			return Boolean.compare(o.sameArgumentCalls(), this.sameArgumentCalls());
		}
		return 0;
	}

	//the same call or variable in a statement with more similar text is stronger evidence than the same position,
	//i.e., ret = mca_opt_char(c); for return mca_opt_char(c); and not for return (MCA_MORE); (less 8a6b8185)
	private int compareCallsAndText(LeafMapping o) {
		if(this.splitStatementWith(o)) {
			return 0;
		}
		int callsOrTargets = this.compareCallsOrTargets(o);
		return callsOrTargets == Double.compare(this.editDistance(), o.editDistance()) ? callsOrTargets : 0;
	}

	//the same statement is split into two statements, or the reverse, where one of them uses the variable assigned by the other,
	//i.e., best = best(best, best(current, previous, isMinim), isMinim); and return best; (Defects4J Math 23)
	private boolean splitStatementWith(LeafMapping o) {
		if(this.getFragment1().equals(o.getFragment1())) {
			return usesAssignedVariable(this.getFragment2(), o.getFragment2()) || usesAssignedVariable(o.getFragment2(), this.getFragment2());
		}
		if(this.getFragment2().equals(o.getFragment2())) {
			return usesAssignedVariable(this.getFragment1(), o.getFragment1()) || usesAssignedVariable(o.getFragment1(), this.getFragment1());
		}
		return false;
	}

	private static boolean usesAssignedVariable(AbstractCodeFragment statement, AbstractCodeFragment assignment) {
		String variable = assignedVariable(assignment);
		return variable != null && !variable.equals(assignedVariable(statement)) && statement.getVariables().stream().anyMatch(expression -> expression.getString().equals(variable));
	}

	//the statements with the same call or the same assigned variable are better, and then the statements with more identical arguments of the same call,
	//unless the call is the last one in a chain of calls to the same method, i.e., sb.append(Arrays.toString(ints)).append("\n"); (ansj_seg 913704e8)
	private int compareCallsOrTargets(LeafMapping o) {
		boolean sameCallOrTarget1 = sameCallOrTarget(this.getFragment1(), this.getFragment2()) || sameAssignedVariable(this.getFragment1(), this.getFragment2());
		boolean sameCallOrTarget2 = sameCallOrTarget(o.getFragment1(), o.getFragment2()) || sameAssignedVariable(o.getFragment1(), o.getFragment2());
		if(sameCallOrTarget1 != sameCallOrTarget2) {
			return sameCallOrTarget1 ? -1 : 1;
		}
		if(chainOfSameCall(this.getFragment1()) || chainOfSameCall(this.getFragment2()) || chainOfSameCall(o.getFragment1()) || chainOfSameCall(o.getFragment2())) {
			return 0;
		}
		//i.e., assertEquals(mp.getMergePolicy().getMaxMergeAtOnce(), ...); and not assertEquals(mp.getMergePolicy().getMaxMergeAtOnceExplicit(), ...); (elasticsearch f77804da)
		boolean sameCallsInArguments1 = sameCallsInArguments(this.getFragment1(), this.getFragment2());
		boolean sameCallsInArguments2 = sameCallsInArguments(o.getFragment1(), o.getFragment2());
		if(sameCallsInArguments1 != sameCallsInArguments2) {
			return sameCallsInArguments1 ? -1 : 1;
		}
		return Integer.compare(o.identicalReceiverAndArgumentsOfSameCall(), this.identicalReceiverAndArgumentsOfSameCall());
	}

	private static boolean sameCallsInArguments(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		if(mainCall(fragment1) == null || mainCall(fragment2) == null) {
			return false;
		}
		List<String> argumentCalls = argumentCalls(fragment1);
		return !argumentCalls.isEmpty() && argumentCalls.equals(argumentCalls(fragment2));
	}

	//the code surrounding the identical statements determines the better mapping, and then the already mapped statements:
	//starting from the fragments, the first enclosing statements that differ in their mapped neighbours, or in the agreement of the mapped statements
	//in their parents, determine the better mapping
	int compareMappedSurroundingStatements(LeafMapping o) {
		if(!hasParentMapper || this.identicalFragments() != o.identicalFragments() ||
				!copies(this.getFragment1(), o.getFragment1()) || !copies(this.getFragment2(), o.getFragment2())) {
			return 0;
		}
		//the identical arguments of the same call are stronger evidence than the surrounding statements,
		//i.e., bareProjects.add(proj); -> l.add(proj); and not ret.add(p); (jgit 6658f367)
		int identicalArguments = Integer.compare(o.identicalReceiverAndArgumentsOfSameCall(), this.identicalReceiverAndArgumentsOfSameCall());
		if(identicalArguments != 0) {
			return identicalArguments;
		}
		//i.e., listener.result(result); under if(result instanceof OIdentifiable) (orientdb b40adc25)
		int surroundingCode = this.identicalFragments() ? this.compareSurroundingCode(o) : 0;
		if(surroundingCode != 0) {
			return surroundingCode;
		}
		AbstractCodeFragment statement1 = getFragment1(), statement2 = getFragment2();
		AbstractCodeFragment otherStatement1 = o.getFragment1(), otherStatement2 = o.getFragment2();
		while(statement1 != null && statement2 != null && otherStatement1 != null && otherStatement2 != null &&
				!(statement1 == otherStatement1 && statement2 == otherStatement2)) {
			int neighbours = Integer.compare(mappedNeighbours(otherStatement1, otherStatement2), mappedNeighbours(statement1, statement2));
			if(neighbours != 0) {
				return neighbours;
			}
			//the parent block is compared, and not its if statement, whose location includes the else branch
			int agreement = compareMappedStatementAgreement(statement1.getParent(), statement2.getParent(), otherStatement1.getParent(), otherStatement2.getParent());
			if(agreement != 0) {
				return agreement;
			}
			statement1 = enclosingStatement(statement1);
			statement2 = enclosingStatement(statement2);
			otherStatement1 = enclosingStatement(otherStatement1);
			otherStatement2 = enclosingStatement(otherStatement2);
		}
		return 0;
	}

	private int compareMappedStatementAgreement(CompositeStatementObject parent1, CompositeStatementObject parent2,
			CompositeStatementObject otherParent1, CompositeStatementObject otherParent2) {
		if(parent1 == null || parent2 == null || otherParent1 == null || otherParent2 == null || (parent1 == otherParent1 && parent2 == otherParent2)) {
			return 0;
		}
		//the entire body of a method contains all mapped statements, and thus it is comparable only with another entire body
		if((parent1.getParent() == null) != (otherParent1.getParent() == null) || (parent2.getParent() == null) != (otherParent2.getParent() == null)) {
			return 0;
		}
		return Double.compare(mappedStatementAgreement(otherParent1, otherParent2), mappedStatementAgreement(parent1, parent2));
	}

	//the first difference in the code surrounding the identical statements determines the better mapping
	private int compareSurroundingCode(LeafMapping o) {
		//i.e., ::SetFocus(MainHWND()); of case WM_LBUTTONDOWN (notepad-plus-plus e85c3541), and break; of case SettingsFrame.ENABLE_PUSH (jetty 420ec7cc)
		int switchCase = Integer.compare(o.identicalSwitchCases(), this.identicalSwitchCases());
		if(switchCase != 0) {
			return switchCase;
		}
		//i.e., return; in the if with the same condition (javaparser acdac679)
		int enclosingStatement = Boolean.compare(o.identicalEnclosingStatement(), this.identicalEnclosingStatement());
		if(enclosingStatement != 0) {
			return enclosingStatement;
		}
		//i.e., the assertion after the mapped x = s.sample(d), and not the one after its copy (dit eb5df875)
		int mappedNeighbours = Integer.compare(mappedNeighbours(o.getFragment1(), o.getFragment2()), mappedNeighbours(getFragment1(), getFragment2()));
		if(mappedNeighbours != 0) {
			return mappedNeighbours;
		}
		//i.e., return ::DefWindowProc(hWnd, iMessage, wParam, lParam); under if(sciThis == nullptr) (notepad-plus-plus 5c181318)
		return Integer.compare(o.commonEnclosingConditions(), this.commonEnclosingConditions());
	}

	//the statements enclosing the first fragment, whose condition encloses also the second fragment.
	//Nested if statements merged into a single one, or the reverse, keep the number of sub-conditions, and are compared based on them,
	//i.e., if(borderType == BORDER_CONSTANT) { if(!IPPSet(...)) and if(borderType == BORDER_CONSTANT && !IPPSet(...)) (opencv 9e515cae)
	private int commonEnclosingConditions() {
		List<List<String>> conditions1 = enclosingConditions(getFragment1());
		List<List<String>> conditions2 = enclosingConditions(getFragment2());
		boolean equalNumberOfSubConditions = conditions1.stream().mapToInt(List::size).sum() == conditions2.stream().mapToInt(List::size).sum();
		int count = 0;
		for(List<String> condition1 : conditions1) {
			if(equalNumberOfSubConditions ? conditions2.stream().anyMatch(condition2 -> !Collections.disjoint(condition1, condition2)) : conditions2.contains(condition1)) {
				count++;
			}
		}
		return count;
	}

	//the sub-conditions of each statement with an expression enclosing the fragment, where the else branch is different from the if branch
	private static List<List<String>> enclosingConditions(AbstractCodeFragment fragment) {
		List<List<String>> conditions = new ArrayList<>();
		AbstractCodeFragment child = fragment;
		for(CompositeStatementObject parent = fragment.getParent(); parent != null; parent = parent.getParent()) {
			if(parent.getExpressions().size() > 0) {
				boolean elseBranch = parent.getStatements().size() > 1 && parent.getStatements().get(0) != child;
				if(elseBranch) {
					conditions.add(List.of(fragment.getLANG().NOT + parent.getString()));
				}
				else if(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
					List<String> subConditions = new ArrayList<>();
					for(AbstractExpression expression : parent.getExpressions()) {
						subConditions.addAll(Arrays.asList(expression.getString().split(fragment.getLANG().AND)));
					}
					conditions.add(subConditions);
				}
				else {
					conditions.add(List.of(parent.getString()));
				}
			}
			child = parent;
		}
		return conditions;
	}

	//both statements are directly in the body of the method, or in the same branch of the same statement with an expression, i.e., if(condition), unlike try
	private boolean identicalEnclosingStatement() {
		return identicalEnclosingStatement(getFragment1(), getFragment2());
	}

	static boolean identicalEnclosingStatement(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		CompositeStatementObject parent1 = enclosingStatement(fragment1);
		CompositeStatementObject parent2 = enclosingStatement(fragment2);
		if(parent1 == null || parent2 == null) {
			return false;
		}
		if(parent1.getParent() == null || parent2.getParent() == null) {
			return parent1.getParent() == null && parent2.getParent() == null;
		}
		return parent1.getExpressions().size() > 0 &&
				isUnderElseBranch(fragment1) == isUnderElseBranch(fragment2) &&
				parent1.getLocationInfo().getCodeElementType().equals(parent2.getLocationInfo().getCodeElementType()) &&
				parent1.getString().equals(parent2.getString());
	}

	//the mappings make the same change to copies of a statement, i.e., out.insert(column, value); -> out.insert(column.clone(), value) (nushell 60c9ed74)
	//An assignment follows its variable, and not the code surrounding it, i.e., int pos = getCursorPosition(); moved out of its if (jline2 1eb3b624),
	//and dir2 = transform.up.normalized; -> secondDirection = transform.up.normalized; (VRTK d4fb9fcd)
	private boolean sameChangeInCopies(LeafMapping o) {
		return assignedVariable(getFragment1()) == null && sameFragments(o);
	}

	private boolean sameFragments(LeafMapping o) {
		return getFragment1().getString().equals(o.getFragment1().getString()) && getFragment2().getString().equals(o.getFragment2().getString());
	}

	private boolean sameTypeOfEnclosingStatement() {
		CompositeStatementObject enclosing1 = enclosingStatement(getFragment1());
		CompositeStatementObject enclosing2 = enclosingStatement(getFragment2());
		return enclosing1 != null && enclosing2 != null && enclosing1.getLocationInfo().getCodeElementType().equals(enclosing2.getLocationInfo().getCodeElementType());
	}

	boolean identicalFragments() {
		return getReplacements().isEmpty() && getFragment1().getString().equals(getFragment2().getString());
	}

	//the parent of the fragment, or the statement whose body is the parent block, i.e., the same if statement for if(c) continue; and if(c) { continue; }
	private static CompositeStatementObject enclosingStatement(AbstractCodeFragment fragment) {
		CompositeStatementObject parent = fragment.getParent();
		if(parent != null && parent.getParent() != null && parent.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			return parent.getParent();
		}
		return parent;
	}

	//the length of the longest common subsequence of the lists
	private static <T> int longestCommonSubsequence(List<T> list1, List<T> list2, BiPredicate<T, T> match) {
		int[][] length = new int[list1.size() + 1][list2.size() + 1];
		for(int i = 1; i <= list1.size(); i++) {
			for(int j = 1; j <= list2.size(); j++) {
				length[i][j] = match.test(list1.get(i-1), list2.get(j-1)) ? length[i-1][j-1] + 1 : Math.max(length[i-1][j], length[i][j-1]);
			}
		}
		return length[list1.size()][list2.size()];
	}

	//the number of previous and next statements that are mapped to each other, or contain statements mapped to each other
	private int mappedNeighbours(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		int count = 0;
		for(int offset = -1; offset <= 1; offset += 2) {
			AbstractCodeFragment neighbour1 = neighbour(statement1, offset);
			AbstractCodeFragment neighbour2 = neighbour(statement2, offset);
			if(neighbour1 != null && neighbour2 != null && containMappedStatements(neighbour1, neighbour2)) {
				count++;
			}
		}
		return count;
	}

	private boolean containMappedStatements(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		if(mappings instanceof MappingSet mappingSet) {
			return mappingSet.containsMappingWithin(statement1, statement2);
		}
		for(AbstractCodeMapping mapping : mappings) {
			if(statement1.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo()) &&
					statement2.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	//the mappings between statements of the two blocks, divided by the mappings of the statements of either block
	private double mappedStatementAgreement(CompositeStatementObject parent1, CompositeStatementObject parent2) {
		int both = 0, either = 0;
		for(AbstractCodeMapping mapping : mappings) {
			boolean within1 = parent1.getLocationInfo().subsumes(mapping.getFragment1().getLocationInfo());
			boolean within2 = parent2.getLocationInfo().subsumes(mapping.getFragment2().getLocationInfo());
			if(within1 && within2) {
				both++;
			}
			if(within1 || within2) {
				either++;
			}
		}
		return either == 0 ? 0 : (double)both/either;
	}

	//the number of enclosing switch statements, in which the fragments are under cases with a common label, given that the innermost cases have a common label,
	//i.e., case Token.INC: within case Token.NAME: and not within case Token.GETPROP: (Closure 119).
	//A switch added between two other switch statements is skipped, i.e., switch(typeName(parameterType)) (hibernate-orm 3315135d)
	private int identicalSwitchCases() {
		List<List<String>> switchCases1 = enclosingSwitchCases(getFragment1());
		List<List<String>> switchCases2 = enclosingSwitchCases(getFragment2());
		if(switchCases1.isEmpty() || switchCases2.isEmpty() || Collections.disjoint(switchCases1.get(0), switchCases2.get(0))) {
			return 0;
		}
		return longestCommonSubsequence(switchCases1, switchCases2, (cases1, cases2) -> !Collections.disjoint(cases1, cases2));
	}

	//for each enclosing switch, the last case labels before the fragment, including the fragment if it is a case label, or before the statement enclosing it, in the body of the switch,
	//i.e., both labels of case JD_PAGE: case JD_CURSORED_PAGE: (hibernate-orm 15a2d5cb)
	private static List<List<String>> enclosingSwitchCases(AbstractCodeFragment fragment) {
		List<List<String>> enclosingSwitchCases = new ArrayList<>();
		AbstractCodeFragment child = fragment;
		for(CompositeStatementObject parent = fragment.getParent(); parent != null; parent = parent.getParent()) {
			List<String> switchCases = new ArrayList<>();
			List<AbstractStatement> statements = parent.getStatements();
			for(int i = position(child, statements); i >= 0; i--) {
				AbstractStatement statement = statements.get(i);
				if(statement.getLocationInfo().getCodeElementType().equals(CodeElementType.SWITCH_CASE)) {
					switchCases.add(statement.getString());
				}
				else if(!switchCases.isEmpty()) {
					break;
				}
			}
			if(!switchCases.isEmpty()) {
				enclosingSwitchCases.add(switchCases);
			}
			child = parent;
		}
		return enclosingSwitchCases;
	}

	private static boolean isUnderElseBranch(AbstractCodeFragment fragment) {
		return ifWithElseBranch(fragment) != null;
	}

	//the if statement whose else branch, not an else-if branch, contains the fragment
	private static CompositeStatementObject ifWithElseBranch(AbstractCodeFragment fragment) {
		if(fragment.getParent() != null) {
			CompositeStatementObject child = fragment.getParent();
			if(child.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && child.getParent() != null) {
				CompositeStatementObject parent = child.getParent();
				if(parent.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
						parent.getStatements().size() == 2 && parent.getStatements().indexOf(child) == 1) {
					return parent;
				}
			}
			else if(child.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT)) {
				if(child.getStatements().size() == 2 && child.getStatements().indexOf(fragment) == 1) {
					return child;
				}
			}
		}
		return null;
	}

	//the then branches of the if statements, whose else branches contain the fragments, have statements mapped to each other,
	//i.e., the else branches of the if statements of identical cases contain only identical statements
	private boolean mappedThenBranch() {
		CompositeStatementObject if1 = ifWithElseBranch(getFragment1());
		CompositeStatementObject if2 = ifWithElseBranch(getFragment2());
		if(if1 == null || if2 == null) {
			return false;
		}
		LocationInfo then1 = if1.getStatements().get(0).getLocationInfo();
		LocationInfo then2 = if2.getStatements().get(0).getLocationInfo();
		for(AbstractCodeMapping mapping : mappings) {
			if(then1.subsumes(mapping.getFragment1().getLocationInfo()) && then2.subsumes(mapping.getFragment2().getLocationInfo())) {
				return true;
			}
		}
		return false;
	}

	private boolean onlyStatementWithinIdenticalComposite() {
		//handle the case of a single statement within a block
		CompositeStatementObject thisComp1 = this.getFragment1().getParent();
		CompositeStatementObject thisComp2 = this.getFragment2().getParent();
		if(thisComp1 != null && this.getFragment1().getIndex() == 0 && this.getFragment1().getIndex() == thisComp1.getStatements().size()-1 &&
				thisComp2 != null && this.getFragment2().getIndex() == 0 && this.getFragment2().getIndex() == thisComp2.getStatements().size()-1) {
			if(thisComp1.getString().equals(thisComp2.getString())) {
				if(thisComp1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) && thisComp2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
					if(thisComp1.getParent() != null && thisComp2.getParent() != null && thisComp1.getParent().getString().equals(thisComp2.getParent().getString())) {
						return true;
					}
				}
				else {
					return true;
				}
			}
		}
		return false;
	}

	private void computeIdenticalPreviousAndNextStatements(LeafMapping o) {
		CompositeStatementObject thisComp1 = this.getFragment1().getParent();
		CompositeStatementObject thisComp2 = this.getFragment2().getParent();
		CompositeStatementObject oComp1 = o.getFragment1().getParent();
		CompositeStatementObject oComp2 = o.getFragment2().getParent();
		boolean firstStatement1 = thisComp1 != null && this.getFragment1().getIndex() == 0 && oComp1 != null && o.getFragment1().getIndex() == 0;
		boolean firstStatement2 = thisComp2 != null && this.getFragment2().getIndex() == 0 && oComp2 != null && o.getFragment2().getIndex() == 0;
		boolean lastStatement1 = thisComp1 != null && this.getFragment1().getIndex() > 0 && this.getFragment1().getIndex() == thisComp1.getStatements().size()-1 &&
				oComp1 != null && o.getFragment1().getIndex() > 0 && o.getFragment1().getIndex() == oComp1.getStatements().size()-1;
		boolean lastStatement2 = thisComp2 != null && this.getFragment2().getIndex() > 0 && this.getFragment2().getIndex() == thisComp2.getStatements().size()-1 &&
				oComp2 != null && o.getFragment2().getIndex() > 0 && o.getFragment2().getIndex() == oComp2.getStatements().size()-1;
		if(thisComp1 != null && this.getFragment1().getIndex() > 0 && this.getFragment1().getIndex() < thisComp1.getStatements().size()-1 &&
				thisComp2 != null && this.getFragment2().getIndex() > 0 && this.getFragment2().getIndex() < thisComp2.getStatements().size()-1 &&
				oComp1 != null && o.getFragment1().getIndex() > 0 && o.getFragment1().getIndex() < oComp1.getStatements().size()-1 &&
				oComp2 != null && o.getFragment2().getIndex() > 0 && o.getFragment2().getIndex() < oComp2.getStatements().size()-1) {
			AbstractCodeFragment thisPrevious1 = thisComp1.getStatements().get(this.getFragment1().getIndex()-1);
			AbstractCodeFragment thisNext1 = thisComp1.getStatements().get(this.getFragment1().getIndex()+1);
			AbstractCodeFragment thisPrevious2 = thisComp2.getStatements().get(this.getFragment2().getIndex()-1);
			AbstractCodeFragment thisNext2 = thisComp2.getStatements().get(this.getFragment2().getIndex()+1);
			
			AbstractCodeFragment oPrevious1 = oComp1.getStatements().get(o.getFragment1().getIndex()-1);
			AbstractCodeFragment oNext1 = oComp1.getStatements().get(o.getFragment1().getIndex()+1);
			AbstractCodeFragment oPrevious2 = oComp2.getStatements().get(o.getFragment2().getIndex()-1);
			AbstractCodeFragment oNext2 = oComp2.getStatements().get(o.getFragment2().getIndex()+1);
			
			boolean thisEqualPrevious = identicalText(thisPrevious1, thisPrevious2);
			boolean thisEqualNext = identicalText(thisNext1, thisNext2);
			boolean thisEqualPreviousAndNext = thisEqualPrevious && thisEqualNext;
			boolean oEqualPrevious = identicalText(oPrevious1, oPrevious2);
			boolean oEqualNext = identicalText(oNext1, oNext2);
			boolean oEqualPreviousAndNext = oEqualPrevious && oEqualNext;
			boolean thisVariableDeclarationsWithSameName = false;
			if(this.getFragment1().getVariableDeclarations().size() > 0 && this.getFragment2().getVariableDeclarations().size() > 0) {
				if(this.getFragment1().getVariableDeclarations().get(0).getVariableName().equals(this.getFragment2().getVariableDeclarations().get(0).getVariableName())) {
					thisVariableDeclarationsWithSameName = true;
				}
			}
			boolean oVariableDeclarationsWithSameName = false;
			if(o.getFragment1().getVariableDeclarations().size() > 0 && o.getFragment2().getVariableDeclarations().size() > 0) {
				if(o.getFragment1().getVariableDeclarations().get(0).getVariableName().equals(o.getFragment2().getVariableDeclarations().get(0).getVariableName())) {
					oVariableDeclarationsWithSameName = true;
				}
			}
			if(thisEqualPreviousAndNext) {
				this.identicalPreviousAndNextStatement = true;
			}
			else if(thisEqualPrevious && thisNext2 != null && thisNext2.equals(o.getFragment2()) && !oEqualNext && !oVariableDeclarationsWithSameName) {
				this.identicalPreviousStatement = true;
			}
			if(oEqualPreviousAndNext) {
				o.identicalPreviousAndNextStatement = true;
			}
			else if(oEqualPrevious && oNext2 != null && oNext2.equals(this.getFragment2()) && !thisEqualNext && !thisVariableDeclarationsWithSameName) {
				o.identicalPreviousStatement = true;
			}
		}
		// last statement in block
		else if(lastStatement1 && lastStatement2) {
			AbstractCodeFragment thisPrevious1 = thisComp1.getStatements().get(this.getFragment1().getIndex()-1);
			AbstractCodeFragment thisPrevious2 = thisComp2.getStatements().get(this.getFragment2().getIndex()-1);
			
			AbstractCodeFragment oPrevious1 = oComp1.getStatements().get(o.getFragment1().getIndex()-1);
			AbstractCodeFragment oPrevious2 = oComp2.getStatements().get(o.getFragment2().getIndex()-1);
			
			boolean thisEqualPrevious = identicalText(thisPrevious1, thisPrevious2);
			if(thisEqualPrevious) {
				this.identicalPreviousAndNextStatement = true;
			}
			boolean oEqualPrevious = identicalText(oPrevious1, oPrevious2);
			if(oEqualPrevious) {
				o.identicalPreviousAndNextStatement = true;
			}
			if(this.extractedStatements != null) {
				for(UMLOperation key : this.extractedStatements.keySet()) {
					Set<AbstractCodeFragment> set = this.extractedStatements.get(key);
					if(set.contains(thisPrevious1) && thisPrevious2.getString().contains(key.getName())) {
						this.previousCodeExtracted = true;
					}
				}
			}
			if(o.extractedStatements != null) {
				for(UMLOperation key : o.extractedStatements.keySet()) {
					Set<AbstractCodeFragment> set = o.extractedStatements.get(key);
					if(set.contains(oPrevious1) && oPrevious2.getString().contains(key.getName())) {
						o.previousCodeExtracted = true;
					}
				}
			}
		}
		// the second is last statement in block
		else if(lastStatement2 && !lastStatement1 &&
				this.getFragment1().getIndex() > 0 && this.getFragment1().getIndex() < thisComp1.getStatements().size()-1 &&
				o.getFragment1().getIndex() > 0 && o.getFragment1().getIndex() < oComp1.getStatements().size()-1) {
			AbstractCodeFragment thisPrevious1 = thisComp1.getStatements().get(this.getFragment1().getIndex()-1);
			AbstractCodeFragment thisPrevious2 = thisComp2.getStatements().get(this.getFragment2().getIndex()-1);
			
			AbstractCodeFragment oPrevious1 = oComp1.getStatements().get(o.getFragment1().getIndex()-1);
			AbstractCodeFragment oPrevious2 = oComp2.getStatements().get(o.getFragment2().getIndex()-1);
			boolean thisEqualPrevious = identicalText(thisPrevious1, thisPrevious2);
			if(thisEqualPrevious) {
				if(!isFieldAssignment(thisPrevious1, LANG1) && !isFieldAssignment(thisPrevious2, LANG2)) {
					this.identicalPreviousStatement = true;
				}
			}
			else if(sameCall(thisPrevious1, thisPrevious2)) {
				this.identicalPreviousStatement = true;
			}
			boolean oEqualPrevious = identicalText(oPrevious1, oPrevious2);
			if(oEqualPrevious) {
				if(!isFieldAssignment(oPrevious1, LANG1) && !isFieldAssignment(oPrevious2, LANG2)) {
					o.identicalPreviousStatement = true;
				}
			}
			else if(sameCall(oPrevious1, oPrevious2)) {
				o.identicalPreviousStatement = true;
			}
		}
		else if(lastStatement1 && !lastStatement2 && this != o && !this.containsRefactoringOfType(RefactoringType.EXTRACT_VARIABLE) &&
				this.getFragment2().getIndex() > 0 && this.getFragment2().getIndex() < thisComp2.getStatements().size()-1 &&
				o.getFragment2().getIndex() > 0 && o.getFragment2().getIndex() < oComp2.getStatements().size()-1) {
			AbstractCodeFragment thisPrevious1 = thisComp1.getStatements().get(this.getFragment1().getIndex()-1);
			AbstractCodeFragment thisPrevious2 = thisComp2.getStatements().get(this.getFragment2().getIndex()-1);
			
			AbstractCodeFragment oPrevious1 = oComp1.getStatements().get(o.getFragment1().getIndex()-1);
			AbstractCodeFragment oPrevious2 = oComp2.getStatements().get(o.getFragment2().getIndex()-1);
			boolean thisEqualPrevious = identicalText(thisPrevious1, thisPrevious2);
			if(thisEqualPrevious) {
				if(!isFieldAssignment(thisPrevious1, LANG1) && !isFieldAssignment(thisPrevious2, LANG2)) {
					this.identicalPreviousStatement = true;
				}
			}
			else if(sameCall(thisPrevious1, thisPrevious2)) {
				this.identicalPreviousStatement = true;
			}
			boolean oEqualPrevious = identicalText(oPrevious1, oPrevious2);
			if(oEqualPrevious) {
				if(!isFieldAssignment(oPrevious1, LANG1) && !isFieldAssignment(oPrevious2, LANG2)) {
					o.identicalPreviousStatement = true;
				}
			}
			else if(sameCall(oPrevious1, oPrevious2)) {
				o.identicalPreviousStatement = true;
			}
		}
		else if(firstStatement1 && firstStatement2 &&
				this.getFragment1().getIndex() < thisComp1.getStatements().size()-1 &&
				this.getFragment2().getIndex() < thisComp2.getStatements().size()-1 &&
				o.getFragment1().getIndex() < oComp1.getStatements().size()-1 &&
				o.getFragment2().getIndex() < oComp2.getStatements().size()-1) {
			AbstractCodeFragment thisNext1 = thisComp1.getStatements().get(this.getFragment1().getIndex()+1);
			AbstractCodeFragment thisNext2 = thisComp2.getStatements().get(this.getFragment2().getIndex()+1);
			AbstractCodeFragment oNext1 = oComp1.getStatements().get(o.getFragment1().getIndex()+1);
			AbstractCodeFragment oNext2 = oComp2.getStatements().get(o.getFragment2().getIndex()+1);
			
			boolean thisEqualNext = identicalText(thisNext1, thisNext2);
			boolean oEqualNext = identicalText(oNext1, oNext2);
			if(thisEqualNext)
				this.identicalNextStatement = true;
			if(oEqualNext)
				o.identicalNextStatement = true;
		}
	}

	private boolean isFieldAssignment(AbstractCodeFragment fragment, Constants LANG) {
		String statement = fragment.getString();
		if(statement.contains(LANG.ASSIGNMENT)) {
			List<LeafExpression> variables = fragment.getVariables();
			if(variables.size() > 0) {
				String variable = variables.get(0).getString();
				if(statement.startsWith(variable + LANG.ASSIGNMENT) && variable.startsWith(LANG.THIS_DOT)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean sameCall(AbstractCodeFragment previous1, AbstractCodeFragment previous2) {
		AbstractCall call1 = previous1.invocationCoveringEntireFragment();
		AbstractCall call2 = previous2.invocationCoveringEntireFragment();
		if(call1 != null && call2 != null && call1.getCoverage().equals(call2.getCoverage())) {
			boolean equalVariableDeclarations = previous1.getVariableDeclarations().size() > 0 && previous1.getVariableDeclarations().toString().equals(previous2.getVariableDeclarations().toString());
			if(equalVariableDeclarations && call1.identicalName(call2) && call1.identicalExpression(call2) && call1.arguments().size() == call2.arguments().size()) {
				return true;
			}
		}
		return false;
	}

	private double stringLiteralRatio() {
		int length1 = getFragment1().getString().length();
		int stringLiteralLength1 = 0;
		for(LeafExpression s1 : getFragment1().getStringLiterals()) {
			stringLiteralLength1 += s1.getString().length();
		}
		double ratio1 = (double)stringLiteralLength1/(double)length1;
		
		int length2 = getFragment2().getString().length();
		int stringLiteralLength2 = 0;
		for(LeafExpression s2 : getFragment2().getStringLiterals()) {
			stringLiteralLength2 += s2.getString().length();
		}
		double ratio2 = (double)stringLiteralLength2/(double)length2;
		return (ratio1 + ratio2)/2.0;
	}

	//computed once, as compareTo calls it for both mappings in every comparison and it normalizes both statements
	public double editDistance() {
		if(editDistance == null) {
			editDistance = computeEditDistance();
		}
		return editDistance;
	}

	private double computeEditDistance() {
		double distance1;
		if(this.getFragment1().getString().equals(this.getFragment2().getString())) {
			distance1 = 0;
		}
		else {
			//the changed type annotations of the declarations are TYPE replacements, not text differences
			String s1 = removeGenericTypeAfterDot(StringBasedHeuristics.withoutChangedTypeAnnotations(withMigratedConversions(this.getFragment1().getString()), this.getFragment1(), this.getFragment2()).toLowerCase());
			String s2 = removeGenericTypeAfterDot(StringBasedHeuristics.withoutChangedTypeAnnotations(this.getFragment2().getString(), this.getFragment2(), this.getFragment1()).toLowerCase());
			int distance = StringDistance.editDistance(s1, s2);
			distance1 = (double)distance/(double)Math.max(s1.length(), s2.length());
		}
		return distance1;
	}

	private static final Pattern PRIMITIVE_CAST = Pattern.compile("^\\((byte|short|int|long|float|double|char)\\)\\s*(.+)$");

	//the Java primitive casts replaced with their Kotlin conversions are not text differences, i.e., (int)byteCount -> byteCount.toInt()
	private String withMigratedConversions(String s1) {
		if(!LANG1.equals(Constants.JAVA) || !LANG2.equals(Constants.KOTLIN)) {
			return s1;
		}
		for(Replacement r : getReplacements()) {
			Matcher cast = PRIMITIVE_CAST.matcher(r.getBefore());
			if(cast.matches()) {
				String type = cast.group(1);
				String conversion = cast.group(2) + ".to" + Character.toUpperCase(type.charAt(0)) + type.substring(1) + "()";
				if(r.getAfter().equals(conversion)) {
					s1 = s1.replace(r.getBefore(), r.getAfter());
				}
			}
		}
		return s1;
	}

	private boolean referencesMapping(LeafMapping o) {
		if(getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) &&
				getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) &&
				o.getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) &&
				o.getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) &&
				this.getFragment1().equals(o.getFragment1()) &&
				o.getFragment2().getLocationInfo().getEndOffset() < this.getFragment2().getLocationInfo().getStartOffset()) {
			List<VariableDeclaration> variableDeclarations2 = o.getFragment2().getVariableDeclarations();
			List<AbstractCall> creations2 = this.getFragment2().getCreations();
			for(VariableDeclaration declaration2 : variableDeclarations2) {
				for(AbstractCall creation : creations2) {
					if(creation instanceof ObjectCreation && ((ObjectCreation)creation).getAnonymousClassDeclaration() != null) {
						return false;
					}
					List<String> arguments = creation.arguments();
					if(arguments.size() == 1 && arguments.contains(declaration2.getVariableName())) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private boolean differOnlyInVal() {
		String s1 = this.getFragment1().getString();
		String s2 = this.getFragment2().getString();
		if(!s1.equals(s2)) {
			if(s1.equals("val " + s2))
				return true;
			else if(s1.equals("var " + s2))
				return true;
			if(s2.equals("val " + s1))
				return true;
			else if(s2.equals("var " + s1))
				return true;
		}
		return false;
	}

	private static String removeGenericTypeAfterDot(String s) {
		if(s.contains(".<")) {
			int indexOfGenericTypeStart = s.indexOf(".<");
			int indexOfGenericTypeEnd = s.indexOf(">", indexOfGenericTypeStart);
			if(indexOfGenericTypeStart < indexOfGenericTypeEnd) {
				s = s.substring(0, indexOfGenericTypeStart) + "." + s.substring(indexOfGenericTypeEnd + 1, s.length());
			}
		}
		return s;
	}

	//a Java if (or else-if) migrated to a Kotlin when entry
	private boolean ifBranchMigratedToWhenEntry(CompositeStatementObject parent1, CompositeStatementObject parent2) {
		return LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN) &&
				parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.IF_STATEMENT) &&
				parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.WHEN_ENTRY);
	}

	private static boolean sameCondition(CompositeStatementObject composite1, CodeElementType type1, CompositeStatementObject composite2, CodeElementType type2) {
		List<AbstractExpression> conditions1 = composite1.getExpressions().stream().filter(e -> e.getLocationInfo().getCodeElementType().equals(type1)).toList();
		List<AbstractExpression> conditions2 = composite2.getExpressions().stream().filter(e -> e.getLocationInfo().getCodeElementType().equals(type2)).toList();
		if(conditions1.isEmpty() || conditions1.size() != conditions2.size()) {
			return false;
		}
		for(int i=0; i<conditions1.size(); i++) {
			String condition2 = conditions2.get(i).getString();
			//the Java bitwise operators are Kotlin infix functions, i.e., if((b & 0x80) == 0x80) -> b and 0x80 == 0x80 ->
			if(!StringBasedHeuristics.javaBitwiseOperatorsToKotlin(conditions1.get(i).getString(), condition2, conditions1.get(i)).equals(condition2)) {
				return false;
			}
		}
		return true;
	}

	//the Java arguments have no space after the comma, i.e., int index=readInt(b,PREFIX_7_BITS); -> val index = readInt(b, PREFIX_7_BITS)
	private boolean sameInitializer(String initializer1, String initializer2) {
		if(initializer1.equals(initializer2)) {
			return true;
		}
		return LANG1.equals(Constants.JAVA) && LANG2.equals(Constants.KOTLIN) && initializer1.equals(initializer2.replaceAll(",\\s*", ","));
	}

	boolean identicalDepthIndexAndParentType() {
		if(getFragment1().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT) &&
				getFragment2().getLocationInfo().getCodeElementType().equals(CodeElementType.VARIABLE_DECLARATION_STATEMENT)) {
			List<VariableDeclaration> list1 = getFragment1().getVariableDeclarations();
			List<VariableDeclaration> list2 = getFragment2().getVariableDeclarations();
			boolean equalTypeAndInitializer = false;
			if(list1.size() == list2.size() && list1.size() > 0) {
				VariableDeclaration v1 = list1.get(0);
				VariableDeclaration v2 = list2.get(0);
				//the Kotlin variable without declared type has the type of its initializer, i.e., String protocolString=x; -> val protocolString = x
				boolean inferredType = v1.getType() instanceof InferredType || v2.getType() instanceof InferredType;
				if((v1.equalType(v2) || inferredType) && v1.getInitializer() != null && v2.getInitializer() != null &&
						sameInitializer(v1.getInitializer().getString(), v2.getInitializer().getString())) {
					equalTypeAndInitializer = true;
				}
			}
			if(!equalTypeAndInitializer) {
				return false;
			}
		}
		CompositeStatementObject parent1 = getFragment1().getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		CompositeStatementObject parent2 = getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent1 != null && parent2 != null) {
			boolean ifBranchMigratedToWhenEntry = ifBranchMigratedToWhenEntry(parent1, parent2);
			if((parent1.getLocationInfo().getCodeElementType().equals(parent2.getLocationInfo().getCodeElementType()) || ifBranchMigratedToWhenEntry) &&
					!parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
				if(parent1.getString().equals(parent2.getString()) && !parent1.getString().equals(LANG1.TRY)) {
					//the branches of the same if statement are different positions, i.e., sb.append(param); else sb.append(param.getType()); (javaparser 0d909d71)
					return isUnderElseBranch(getFragment1()) == isUnderElseBranch(getFragment2());
				}
				//the Java if/else-if branches become the entries of a Kotlin when, i.e., if (byteCount <= PAYLOAD_BYTE_MAX) -> byteCount <= PAYLOAD_BYTE_MAX ->
				if(ifBranchMigratedToWhenEntry && sameCondition(parent1, CodeElementType.IF_STATEMENT_CONDITION, parent2, CodeElementType.WHEN_ENTRY_CONDITION)) {
					return true;
				}
				boolean multipleVarDeclarations = false;
				if(getFragment1().getAssignments().size() == 1 && getFragment2().getAssignments().size() == 1 && !isomorphic) {
					String assignment1 = getFragment1().getAssignments().get(0).getString();
					String assignedVar1 = assignment1.contains(LANG1.ASSIGNMENT) ? assignment1.substring(0, assignment1.indexOf(LANG1.ASSIGNMENT)) : null;
					String assignment2 = getFragment2().getAssignments().get(0).getString();
					String assignedVar2 = assignment2.contains(LANG2.ASSIGNMENT) ? assignment2.substring(0, assignment2.indexOf(LANG2.ASSIGNMENT)) : null;
					if(assignedVar1 != null && assignedVar2 != null) {
						Map<String, Set<VariableDeclaration>> map1 = this.getOperation1().variableDeclarationMap();
						Map<String, Set<VariableDeclaration>> map2 = this.getOperation2().variableDeclarationMap();
						if(map1.containsKey(assignedVar1) && map2.containsKey(assignedVar2)) {
							if(map1.get(assignedVar1).size() > 1 && map2.get(assignedVar2).size() > 1) {
								multipleVarDeclarations = true;
							}
						}
					}
				}
				if(!multipleVarDeclarations) {
					return getFragment1().getDepth() == getFragment2().getDepth() && getFragment1().getIndex() == getFragment2().getIndex();
				}
			}
		}
		return false;
	}

	public int identicalAssignedValue() {
		return identicalAssignedValue(getFragment1(), getFragment2());
	}

	//-1 when one of the statements is not an assignment, 1 when both assign the same value to different targets, 0 otherwise
	public static int identicalAssignedValue(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		String[] assignment1 = assignment(fragment1);
		String[] assignment2 = assignment(fragment2);
		if(assignment1 == null || assignment2 == null) {
			return -1;
		}
		return assignment1[1].equals(assignment2[1]) && !assignment1[0].equals(assignment2[0]) ? 1 : 0;
	}

	private boolean identicalAssignedTarget() {
		String[] assignment1 = assignment(getFragment1());
		String[] assignment2 = assignment(getFragment2());
		return assignment1 != null && assignment2 != null && assignment1[0].equals(assignment2[0]);
	}

	//0 when one of the statements is not just a call, but declares or assigns a variable
	private int identicalArgumentsOfSameCall() {
		return identicalArgumentsOfSameCall(getFragment1(), getFragment2());
	}

	//an identical receiver counts as an identical argument,
	//i.e., expect(findAllByText(id)).toHaveLength(2); -> expect(findAllByText(id)).toHaveLength(3); and not expect(openButtons).toHaveLength(2); (NikolAI pull/271)
	private int identicalReceiverAndArgumentsOfSameCall() {
		AbstractCall call1 = callStatement(getFragment1());
		AbstractCall call2 = callStatement(getFragment2());
		boolean identicalReceiver = call1 != null && call2 != null && call1.identicalName(call2) && call1.arguments().size() == call2.arguments().size() &&
				call1.getExpression() != null && call1.getExpression().equals(call2.getExpression());
		return identicalArgumentsOfSameCall() + (identicalReceiver ? 1 : 0);
	}

	static int identicalArgumentsOfSameCall(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		AbstractCall call1 = callStatement(fragment1);
		AbstractCall call2 = callStatement(fragment2);
		if(call1 != null && call2 != null && call1.identicalName(call2) && call1.arguments().size() == call2.arguments().size()) {
			return call1.argumentIntersection(call2).size();
		}
		return 0;
	}

	//unlike identicalArgumentsOfSameCall, the call may be the assigned value, i.e., var heldObjects = grabber.GetHeldObjects(origin);
	static boolean sameCallWithIdenticalArgument(AbstractCodeFragment fragment1, AbstractCodeFragment fragment2) {
		AbstractCall call1 = mainCall(fragment1);
		AbstractCall call2 = mainCall(fragment2);
		return call1 != null && call2 != null && call1.identicalName(call2) && call1.argumentIntersection(call2).size() > 0;
	}

	//the statements are copies of the same statement, when they have the same text, call the same method or constructor, or assign the same variable,
	//i.e., diff = (aQuick - bQuick) / 1000000d / 1000d; and diff = (aRadix - bRadix) / 1000000d / 1000d; (java-algorithms-implementation ab98bcac)
	private static boolean copies(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		return statement1 == statement2 || statement1.getString().equals(statement2.getString()) ||
				(sameCallOrTarget(statement1, statement2) && !consecutive(statement1, statement2));
	}

	//the statements in a series of calls to the same method have the same surrounding statements,
	//i.e., sb.append("operations.remote.size="); sb.append("operations.running.size="); (hazelcast 30c4ae09)
	private static boolean consecutive(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		return followedBy(statement1, statement2) || followedBy(statement2, statement1);
	}

	private static boolean followedBy(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		AbstractCodeFragment next = neighbour(statement1, 1);
		while(next != null && next != statement2 && sameCallOrTarget(statement1, next)) {
			next = neighbour(next, 1);
		}
		return next == statement2;
	}

	//the statements have the same text, or at least one variable, field or method name in common,
	//i.e., unlike furthestLeftIndex = i; and furthestLimits.r = hLimits.end; (Chart.js 7e5e29e3)
	static boolean commonNames(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		return statement1.getString().equals(statement2.getString()) || !Collections.disjoint(names(statement1), names(statement2));
	}

	//the assigned variables and everything else is different
	static boolean unrelatedAssignments(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		return assignedVariable(statement1) != null && assignedVariable(statement2) != null && !commonNames(statement1, statement2);
	}

	//i.e., deviceData, previousToolButton and activeTool for deviceData.previousToolButton.activeTool
	private static Set<String> names(AbstractCodeFragment statement) {
		Set<String> names = new LinkedHashSet<>();
		for(LeafExpression variable : statement.getVariables()) {
			names.addAll(Arrays.asList(variable.getString().split("\\.")));
		}
		for(AbstractCall call : statement.getMethodInvocations()) {
			names.add(call.getName());
		}
		for(AbstractCall creation : statement.getCreations()) {
			names.add(creation.getName());
		}
		names.remove(statement.getLANG().THIS);
		return names;
	}

	static boolean sameCallOrTarget(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		AbstractCall call1 = mainCall(statement1);
		AbstractCall call2 = mainCall(statement2);
		if(call1 != null && call2 != null) {
			return call1.getName() != null && call1.getName().equals(call2.getName());
		}
		return sameAssignedVariable(statement1, statement2);
	}

	static boolean sameAssignedVariable(AbstractCodeFragment statement1, AbstractCodeFragment statement2) {
		String variable1 = assignedVariable(statement1);
		return variable1 != null && variable1.equals(assignedVariable(statement2));
	}

	private static String assignedVariable(AbstractCodeFragment statement) {
		List<VariableDeclaration> variableDeclarations = statement.getVariableDeclarations();
		if(variableDeclarations.size() == 1) {
			return variableDeclarations.get(0).getVariableName();
		}
		String[] assignment = assignment(statement);
		return assignment != null ? assignment[0] : null;
	}

	//the statements within a lambda are stronger evidence than the called method, i.e., clearCache() moved from beforeEach(() => {...}) to afterEach(() => {...}) (compass 63036d30)
	private boolean sameCall() {
		AbstractCall call1 = mainCall(getFragment1());
		AbstractCall call2 = mainCall(getFragment2());
		return getFragment1().getLambdas().isEmpty() && call1 != null && call2 != null && call1.getName() != null && call1.getName().equals(call2.getName()) && call1.arguments().size() == call2.arguments().size();
	}

	//all arguments of the main calls are calls to the same methods
	private boolean sameArgumentCalls() {
		List<String> argumentCalls1 = argumentCalls(getFragment1());
		return !argumentCalls1.isEmpty() && argumentCalls1.size() == mainCall(getFragment1()).arguments().size() && argumentCalls1.equals(argumentCalls(getFragment2()));
	}

	private static List<String> argumentCalls(AbstractCodeFragment fragment) {
		List<String> arguments = mainCall(fragment).arguments();
		return fragment.getMethodInvocations().stream().filter(call -> arguments.contains(call.actualString())).map(AbstractCall::getName).collect(Collectors.toList());
	}

	static boolean directlyWithinMethodBody(AbstractCodeFragment statement) {
		return statement.getParent() != null && statement.getParent().getParent() == null;
	}

	//the one statement does not make the call of the other statement, not even in a chain,
	//i.e., unlike req.builder().addHeaderValue(ACCEPT_ENCODING, header).build(); and builder.addHeaderValue(ACCEPT_ENCODING, header); (rest.li 54fa890a)
	private boolean differentCall() {
		AbstractCall call1 = mainCall(getFragment1());
		AbstractCall call2 = mainCall(getFragment2());
		return call1 != null && call2 != null && call1.getName() != null && !call1.getName().equals(call2.getName()) &&
				!chainContainsCall(call1, call2.getName()) && !chainContainsCall(call2, call1.getName());
	}

	private static boolean chainContainsCall(AbstractCall call, String name) {
		return call.getExpression() != null && call.getExpression().contains(name + "(");
	}

	private static boolean chainOfSameCall(AbstractCodeFragment fragment) {
		AbstractCall call = mainCall(fragment);
		return call != null && call.getName() != null && chainContainsCall(call, call.getName());
	}

	private static AbstractCall mainCall(AbstractCodeFragment fragment) {
		AbstractCall call = fragment.invocationCoveringEntireFragment();
		if(call == null) {
			call = fragment.creationCoveringEntireFragment();
		}
		if(call == null) {
			call = fragment.assignmentInvocationCoveringEntireStatement();
		}
		if(call == null) {
			call = fragment.assignmentCreationCoveringEntireStatement();
		}
		//i.e., absl::StatusOr<std::vector<autotuner::AutotuneEntry>> entries = Read(target_key); (tensorflow a2393f49)
		if(call == null && fragment.getVariableDeclarations().size() == 1 && fragment.getVariableDeclarations().get(0).getInitializer() != null) {
			call = fragment.getVariableDeclarations().get(0).getInitializer().invocationCoveringEntireFragment();
		}
		return call;
	}

	private static AbstractCall callStatement(AbstractCodeFragment fragment) {
		return fragment.getVariableDeclarations().isEmpty() && assignment(fragment) == null ? fragment.invocationCoveringEntireFragment() : null;
	}

	private boolean conditionalAssignedToIdenticalTarget() {
		return getReplacementTypes().contains(ReplacementType.VARIABLE_REPLACED_WITH_CONDITIONAL_EXPRESSION) && identicalAssignedTarget();
	}

	//the target and the value of an assignment statement, not of a declaration
	private static String[] assignment(AbstractCodeFragment fragment) {
		if(!(fragment instanceof StatementObject) || !fragment.getVariableDeclarations().isEmpty()) {
			return null;
		}
		String s = fragment.getString();
		String op = fragment.getLANG().ASSIGNMENT;
		String end = fragment.getLANG().STATEMENT_TERMINATION;
		int index = s.indexOf(op);
		if(index <= 0 || !s.endsWith(end)) {
			return null;
		}
		String target = s.substring(0, index);
		String value = s.substring(index + op.length(), s.length() - end.length());
		//not a comparison or a compound assignment, i.e., foo(a == b); or x += y;
		if(value.startsWith("=") || "=!<>+-*/%&|^".indexOf(target.charAt(target.length() - 1)) >= 0) {
			return null;
		}
		if(target.chars().filter(c -> c == '(').count() != target.chars().filter(c -> c == ')').count()) {
			return null;
		}
		return new String[] {target.strip(), value.strip()};
	}

	//-1 when there are no variable renames or a renamed variable has no declaration with initializer, 1 when all renamed variables are declared with identical initializers, 0 otherwise
	//the renamed variables declared by the mapped statements themselves are not considered, as their initializers are part of the mapped statements
	private int renamedVariablesWithIdenticalInitializers() {
		if(this.renamedVariablesWithIdenticalInitializers != null) {
			return this.renamedVariablesWithIdenticalInitializers;
		}
		int renamedVariables = 0;
		int identicalInitializers = 0;
		for(Replacement r : getReplacements()) {
			if(r.getType().equals(ReplacementType.VARIABLE_NAME)) {
				if(getFragment1().getVariableDeclaration(r.getBefore()) != null || getFragment2().getVariableDeclaration(r.getAfter()) != null) {
					this.renamedVariablesWithIdenticalInitializers = -1;
					return this.renamedVariablesWithIdenticalInitializers;
				}
				renamedVariables++;
				VariableDeclaration v1 = getFragment1().searchVariableDeclaration(r.getBefore());
				VariableDeclaration v2 = getFragment2().searchVariableDeclaration(r.getAfter());
				if(v1 == null || v2 == null || v1.getInitializer() == null || v2.getInitializer() == null) {
					//a renamed variable without declaration (i.e., a field) or initializer gives no evidence, so the other criteria decide,
					//i.e., mergeThreads.get(i) -> activeMerges.get(threadIdx), when mergeThreads is a field
					this.renamedVariablesWithIdenticalInitializers = -1;
					return this.renamedVariablesWithIdenticalInitializers;
				}
				if(v1.getInitializer().getString().equals(v2.getInitializer().getString())) {
					identicalInitializers++;
				}
			}
		}
		this.renamedVariablesWithIdenticalInitializers = renamedVariables == 0 ? -1 : (identicalInitializers == renamedVariables ? 1 : 0);
		return this.renamedVariablesWithIdenticalInitializers;
	}

	private int parentIndexDiff() {
		CompositeStatementObject parent1 = getFragment1().getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		CompositeStatementObject parent2 = getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		return Math.abs(parent1.getIndex() - parent2.getIndex());
	}

	private int commonConditionalsInParent() {
		Pattern SPLIT_CONDITIONAL_PATTERN_1 = LANG1.equals(Constants.PYTHON) ? SPLIT_CONDITIONAL_PATTERN_PYTHON : SPLIT_CONDITIONAL_PATTERN_JAVA;
		Pattern SPLIT_CONDITIONAL_PATTERN_2 = LANG2.equals(Constants.PYTHON) ? SPLIT_CONDITIONAL_PATTERN_PYTHON : SPLIT_CONDITIONAL_PATTERN_JAVA;
		CompositeStatementObject parent1 = getFragment1().getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		CompositeStatementObject parent2 = getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent1 != null && parent2 != null && parent1.getExpressions().size() == 1 && parent2.getExpressions().size() == 1) {
			AbstractExpression expr1 = parent1.getExpressions().get(0);
			AbstractExpression expr2 = parent2.getExpressions().get(0);
			String[] subConditions1 = SPLIT_CONDITIONAL_PATTERN_1.split(expr1.getString());
			List<String> subConditionsAsList1 = new ArrayList<String>();
			for(String s : subConditions1) {
				subConditionsAsList1.add(s.trim());
			}
			String[] subConditions2 = SPLIT_CONDITIONAL_PATTERN_2.split(expr2.getString());
			List<String> subConditionsAsList2 = new ArrayList<String>();
			for(String s : subConditions2) {
				subConditionsAsList2.add(s.trim());
			}
			Set<String> intersection = subConditionIntersection(subConditionsAsList1, subConditionsAsList2, null, LANG1, LANG2);
			int increment = 0;
			for(String s1 : subConditions1) {
				if(!intersection.contains(s1) && s1.contains(".")) {
					String suffix1 = s1.substring(s1.indexOf("."));
					for(String s2 : subConditions2) {
						if(s2.contains(".")) {
							String suffix2 = s2.substring(s2.indexOf("."));
							if(suffix1.equals(suffix2)) {
								increment++;
								break;
							}
						}
					}
				}
			}
			return intersection.size() + increment;
		}
		return 0;
	}

	private boolean sameVariableDeclarationTypeInParent() {
		CompositeStatementObject parent1 = getFragment1().getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		CompositeStatementObject parent2 = getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent1 != null && parent2 != null) {
			List<VariableDeclaration> declarations1 = parent1.getVariableDeclarations();
			List<VariableDeclaration> declarations2 = parent2.getVariableDeclarations();
			if(declarations1.size() == declarations2.size()) {
				for(int i=0; i< declarations1.size(); i++) {
					VariableDeclaration declaration1 = declarations1.get(i);
					VariableDeclaration declaration2 = declarations2.get(i);
					if(!declaration1.equalType(declaration2)) {
						return false;
					}
				}
				return true;
			}
		}
		return false;
	}

	private int compareEnhancedForCollectionsInParent(LeafMapping o) {
		return Boolean.compare(o.sameEnhancedForCollectionInParent(), this.sameEnhancedForCollectionInParent());
	}

	private boolean sameEnhancedForCollectionInParent() {
		CompositeStatementObject parent1 = getFragment1().getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		CompositeStatementObject parent2 = getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent1 != null && parent2 != null &&
				parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
				parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.ENHANCED_FOR_STATEMENT) &&
				parent1.getExpressions().size() > 0 && parent2.getExpressions().size() > 0) {
			AbstractExpression expr1 = parent1.getExpressions().get(parent1.getExpressions().size()-1);
			AbstractExpression expr2 = parent2.getExpressions().get(parent2.getExpressions().size()-1);
			if(expr1.getString().contains(expr2.getString()) || expr2.getString().contains(expr1.getString())) {
				return true;
			}
		}
		return false;
	}

	private boolean directParentHaveExpressionOverlap() {
		CompositeStatementObject parent1 = getFragment1().getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		CompositeStatementObject parent2 = getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent1 == null && parent2 == null) {
			//method signature is the parent
			return false;
		}
		else if(parent1 == null && parent2 != null) {
			return false;
		}
		else if(parent1 != null && parent2 == null) {
			return false;
		}
		List<AbstractExpression> expressions1 = parent1.getExpressions();
		List<AbstractExpression> expressions2 = parent2.getExpressions();
		if(expressions1.size() == expressions2.size()) {
			int matches = 0;
			for(int i=0; i<expressions1.size(); i++) {
				AbstractExpression expr1 = expressions1.get(i);
				AbstractExpression expr2 = expressions2.get(i);
				if(expr1.getString().contains(expr2.getString()) || expr2.getString().contains(expr1.getString())) {
					matches++;
				}
			}
			return matches > 0;
		}
		return false;
	}

	private boolean directParentsReferenceSameVariables() {
		CompositeStatementObject parent1 = getFragment1().getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		CompositeStatementObject parent2 = getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent1 == null && parent2 == null) {
			//method signature is the parent
			return false;
		}
		else if(parent1 == null && parent2 != null) {
			return false;
		}
		else if(parent1 != null && parent2 == null) {
			return false;
		}
		List<LeafExpression> variables1 = parent1.getVariables();
		List<LeafExpression> variables2 = parent2.getVariables();
		Set<String> lowerCaseVariables1 = new LinkedHashSet<>();
		for(LeafExpression variable1 : variables1) {
			if(variable1.getString().length() > 0 && Character.isLowerCase(variable1.getString().charAt(0))) {
				lowerCaseVariables1.add(variable1.getString());
			}
		}
		Set<String> lowerCaseVariables2 = new LinkedHashSet<>();
		for(LeafExpression variable2 : variables2) {
			if(variable2.getString().length() > 0 && Character.isLowerCase(variable2.getString().charAt(0))) {
				lowerCaseVariables2.add(variable2.getString());
			}
		}
		if(lowerCaseVariables1.size() > 0 && lowerCaseVariables1.equals(lowerCaseVariables2)) {
			return true;
		}
		return false;
	}

	private Set<String> parentVariableTokenIntersection() {
		CompositeStatementObject parent1 = getFragment1().getParent();
		while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent1 = parent1.getParent();
		}
		CompositeStatementObject parent2 = getFragment2().getParent();
		while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			parent2 = parent2.getParent();
		}
		if(parent1 == null && parent2 == null) {
			//method signature is the parent
			return Collections.emptySet();
		}
		else if(parent1 == null && parent2 != null) {
			return Collections.emptySet();
		}
		else if(parent1 != null && parent2 == null) {
			return Collections.emptySet();
		}
		List<LeafExpression> variables1 = parent1.getVariables();
		List<LeafExpression> variables2 = parent2.getVariables();
		if(variables1.size() == 1 && variables2.size() == 1) {
			Set<String> tokens1 = new LinkedHashSet<>();
			for(LeafExpression variable : variables1) {
				String[] array = LeafType.splitCamelCase(variable.getString());
				for(String s : array) {
					tokens1.add(s.toLowerCase());
				}
			}
			Set<String> tokens2 = new LinkedHashSet<>();
			for(LeafExpression variable : variables2) {
				String[] array = LeafType.splitCamelCase(variable.getString());
				for(String s : array) {
					tokens2.add(s.toLowerCase());
				}
			}
			tokens1.retainAll(tokens2);
			return tokens1;
		}
		return Collections.emptySet();
	}

	public double levelParentEditDistanceSum() {
		return levelParentEditDistance().stream().collect(Collectors.summingDouble(Double::doubleValue));
	}

	private List<Double> levelParentEditDistance() {
		if(this.levelParentEditDistance != null) {
			return this.levelParentEditDistance;
		}
		List<Double> levelParentEditDistance = new ArrayList<>();
		CompositeStatementObject firstLevelParent1 = getFragment1().getParent();
		while(firstLevelParent1 != null && firstLevelParent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			firstLevelParent1 = firstLevelParent1.getParent();
		}
		CompositeStatementObject firstLevelParent2 = getFragment2().getParent();
		while(firstLevelParent2 != null && firstLevelParent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
			firstLevelParent2 = firstLevelParent2.getParent();
		}
		double firstLevel = parentEditDistance(firstLevelParent1, firstLevelParent2);
		levelParentEditDistance.add(firstLevel);
		CompositeStatementObject currentLevel1 = firstLevelParent1;
		CompositeStatementObject currentLevel2 = firstLevelParent2;
		while(currentLevel1 != null && currentLevel2 != null) {
			CompositeStatementObject secondLevelParent1 = currentLevel1.getParent();
			while(secondLevelParent1 != null && secondLevelParent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				secondLevelParent1 = secondLevelParent1.getParent();
			}
			CompositeStatementObject secondLevelParent2 = currentLevel2.getParent();
			while(secondLevelParent2 != null && secondLevelParent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				secondLevelParent2 = secondLevelParent2.getParent();
			}
			double secondLevel = parentEditDistance(secondLevelParent1, secondLevelParent2);
			levelParentEditDistance.add(secondLevel);
			currentLevel1 = secondLevelParent1;
			currentLevel2 = secondLevelParent2;
		}
		this.levelParentEditDistance = levelParentEditDistance;
		return levelParentEditDistance;
	}

	private double parentEditDistance(CompositeStatementObject parent1, CompositeStatementObject parent2) {
		if(parent1 == null && parent2 == null) {
			//method signature is the parent
			return 0;
		}
		else if(parent1 == null && parent2 != null) {
			String s2 = parent2.getString();
			int distance = StringDistance.editDistance(LANG2.OPEN_BLOCK, s2);
			double normalized = (double)distance/(double)Math.max(1, s2.length());
			return normalized;
		}
		else if(parent1 != null && parent2 == null) {
			String s1 = parent1.getString();
			int distance = StringDistance.editDistance(s1, LANG1.OPEN_BLOCK);
			double normalized = (double)distance/(double)Math.max(s1.length(), 1);
			return normalized;
		}
		String s1 = parent1.getString();
		String s2 = parent2.getString();
		if(!s1.equals(getArgumentizedString(parent1)) && s2.equals(getArgumentizedString(parent1))) {
			return 0;
		}
		if(!s2.equals(getArgumentizedString(parent2)) && s1.equals(getArgumentizedString(parent2))) {
			return 0;
		}
		int distance = StringDistance.editDistance(s1, s2);
		double normalized = (double)distance/(double)Math.max(s1.length(), s2.length());
		return normalized;
	}

	//computed once, as compareTo calls it for both mappings in every comparison and it scans the statements of both parents,
	//i.e., the 8,876 statements of a module body in material-ui df07ba51 packages/material-ui-icons/lib/index.js (issue #1269)
	private boolean identicalCompositeChildrenStructure() {
		if(identicalCompositeChildrenStructure == null) {
			identicalCompositeChildrenStructure = computeIdenticalCompositeChildrenStructure();
		}
		return identicalCompositeChildrenStructure;
	}

	private boolean computeIdenticalCompositeChildrenStructure() {
		CompositeStatementObject parent1 = getFragment1().getParent();
		CompositeStatementObject parent2 = getFragment2().getParent();
		if(parent1 != null && parent2 != null) {
			List<CompositeStatementObject> composites1 = parent1.getCompositeStatements();
			List<CompositeStatementObject> composites2 = parent2.getCompositeStatements();
			if(composites1.size() == composites2.size() && composites1.size() == 1) {
				CompositeStatementObject comp1 = composites1.get(0);
				CompositeStatementObject comp2 = composites2.get(0);
				List<CompositeStatementObject> innerNodes1 = comp1.getInnerNodes();
				List<CompositeStatementObject> innerNodes2 = comp2.getInnerNodes();
				int count = 0;
				if(innerNodes1.size() == innerNodes2.size()) {
					for(int i=0; i<innerNodes1.size(); i++) {
						if(innerNodes1.get(i).getString().equals(innerNodes2.get(i).getString())) {
							count++;
						}
						else {
							break;
						}
					}
				}
				if(count == innerNodes1.size() && count > 0) {
					return true;
				}
			}
			else if(composites1.size() == composites2.size() && composites1.size() == 0 &&
					parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK) &&
					parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) {
				while(parent1 != null && parent1.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
					parent1 = parent1.getParent(); 
				}
				while(parent2 != null && parent2.getLocationInfo().getCodeElementType().equals(CodeElementType.BLOCK)) { 
					parent2 = parent2.getParent(); 
				}
				if(parent1 != null && parent2 != null && parent1.getString().equals(parent2.getString())) {
					return true;
				}
			}
		}
		return false;
	}

	public boolean identicalCommentsInParent() {
		if(getFragment1().getParent() != null && getFragment2().getParent() != null) {
			List<String> commentsWithinStatement1 = extractCommentsWithinStatement(getFragment1().getParent(), getOperation1());
			List<String> commentsWithinStatement2 = extractCommentsWithinStatement(getFragment2().getParent(), getOperation2());
			return commentsWithinStatement1.size() > 0 && commentsWithinStatement1.equals(commentsWithinStatement2);
		}
		return false;
	}

	public Set<String> callChainIntersection() {
		AbstractCall invocation1 = this.getFragment1().invocationCoveringEntireFragment();
		AbstractCall invocation2 = this.getFragment2().invocationCoveringEntireFragment();
		return invocation1.callChainIntersection(invocation2);
	}

	private boolean nestedUnderCatchBlockOfSameExceptionType() {
		CompositeStatementObject comp1 = getFragment1().getParent();
		CompositeStatementObject comp2 = getFragment2().getParent();
		if(comp1 != null && comp2 != null &&
				comp1.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE) &&
				comp2.getLocationInfo().getCodeElementType().equals(CodeElementType.CATCH_CLAUSE)) {
			List<VariableDeclaration> exceptionDeclarations1 = comp1.getVariableDeclarations();
			List<VariableDeclaration> exceptionDeclarations2 = comp2.getVariableDeclarations();
			if(exceptionDeclarations1.size() > 0 && exceptionDeclarations2.size() > 0) {
				VariableDeclaration v1 = exceptionDeclarations1.get(0);
				VariableDeclaration v2 = exceptionDeclarations2.get(0);
				if(v1.getType().equals(v2.getType())) {
					return true;
				}
			}
		}
		return false;
	}
	
	private double commonCommentRatioInVariableScope() {
		if(getFragment1().getVariableDeclarations().size() > 0 && getFragment2().getVariableDeclarations().size() > 0) {
			VariableDeclaration v1 = getFragment1().getVariableDeclarations().get(0);
			VariableDeclaration v2 = getFragment2().getVariableDeclarations().get(0);
			List<String> commentsInScope1 = new ArrayList<>();
			for(UMLComment comment : getOperation1().getComments()) {
				if(v1.getScope().subsumes(comment.getLocationInfo())) {
					commentsInScope1.add(comment.getText());
				}
			}
			List<String> commentsInScope2 = new ArrayList<>();
			for(UMLComment comment : getOperation2().getComments()) {
				if(v2.getScope().subsumes(comment.getLocationInfo())) {
					commentsInScope2.add(comment.getText());
				}
			}
			Set<String> union = new LinkedHashSet<>(commentsInScope1);
			union.addAll(commentsInScope2);
			Set<String> intersection = new LinkedHashSet<>(commentsInScope1);
			intersection.retainAll(commentsInScope2);
			if(union.size() > 0)
				return (double)intersection.size()/(double)union.size();
		}
		return 0;
	}

	public boolean sameVariableDeclarationName() {
		if(this.getFragment1().getVariableDeclarations().size() > 0 && this.getFragment2().getVariableDeclarations().size() > 0) {
			return this.getFragment1().getVariableDeclarations().get(0).getVariableName().equals(this.getFragment2().getVariableDeclarations().get(0).getVariableName());
		}
		return false;
	}
}
