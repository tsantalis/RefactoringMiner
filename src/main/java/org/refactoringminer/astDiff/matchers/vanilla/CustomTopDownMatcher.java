package org.refactoringminer.astDiff.matchers.vanilla;

import com.github.gumtreediff.matchers.*;
import com.github.gumtreediff.matchers.heuristic.gt.*;
import com.github.gumtreediff.tree.Tree;
import org.refactoringminer.astDiff.utils.Constants;
import org.refactoringminer.astDiff.utils.TreeUtilFunctions;

import java.util.*;

import static org.refactoringminer.astDiff.utils.TreeUtilFunctions.isSeparator;

public class CustomTopDownMatcher extends GreedySubtreeMatcher {
	private final Constants LANG1;
	private final Constants LANG2;
	public CustomTopDownMatcher(int minP, Constants LANG1, Constants LANG2) {
		super();
		this.LANG1 = LANG1;
		this.LANG2 = LANG2;
		setMinPriority(minP);
	}

	protected void retainBestMapping(List<Mapping> mappingList, Set<Tree> srcIgnored, Set<Tree> dstIgnored) {
		List<Mapping> verifiedList = new ArrayList<>();
		for (Mapping mapping : mappingList) {
			if (TreeUtilFunctions.areBothFromThisType(mapping, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME) || TreeUtilFunctions.areBothFromThisType(mapping, LANG1.QUALIFIED_NAME, LANG2.QUALIFIED_NAME)) {
				if (isAcceptableMatch(mapping))
					verifiedList.add(mapping);
			}
			else verifiedList.add(mapping);
		}
		retainMappingsInOrder(verifiedList, srcIgnored, dstIgnored);
	}

	//the retainBestMapping of GumTree 3.0 AbstractSubtreeMatcher, which is removed in GumTree 4.0
	private void retainMappingsInOrder(List<Mapping> mappingList, Set<Tree> srcIgnored, Set<Tree> dstIgnored) {
		while (mappingList.size() > 0) {
			var mapping = mappingList.remove(0);
			if (!(srcIgnored.contains(mapping.first) || dstIgnored.contains(mapping.second))) {
				mappings.addMappingRecursively(mapping.first, mapping.second);
				srcIgnored.add(mapping.first);
				srcIgnored.addAll(mapping.first.getDescendants());
				dstIgnored.add(mapping.second);
				dstIgnored.addAll(mapping.second.getDescendants());
			}
		}
	}

	private boolean isAcceptableMatch(Mapping mapping) {
		Tree first = mapping.first;
		Tree second = mapping.second;
		return isAcceptableMatch(first, second);
	}

	private boolean isAcceptableMatch(Tree first, Tree second) {
		if (isPartOfConditional(first, LANG1) && isPartOfConditional(second, LANG2))
			if (!isSamePositionInConditional(first,second))
				return false;
		if (isPartOfConditional(first, LANG1) && getIndexInConditional(first, LANG1) == 0 && !isPartOfConditional(second, LANG2))
			return false;
		if (isPartOfConditional(second, LANG2) && getIndexInConditional(second, LANG2) == 0 && !isPartOfConditional(first, LANG1))
			return false;
		return (!first.getParent().getType().name.equals(LANG1.METHOD_INVOCATION)
				||
				second.getParent().getType().name.equals(LANG2.METHOD_INVOCATION)) &&
				(!second.getParent().getType().name.equals(LANG2.METHOD_INVOCATION)
						||
						first.getParent().getType().name.equals(LANG1.METHOD_INVOCATION));
	}

	private boolean isOnlyOneMethodInvocation(Tree input1, Tree input2) {
		if (input1 == null || input2 == null) return false;
		if (input1.getParent() == null || input2.getParent() == null) return false;
		if (input1.getParent().getType().name.equals(LANG1.METHOD_INVOCATION) && !(input2.getParent().getType().name.equals(LANG2.METHOD_INVOCATION) || input2.getParent().getType().name.equals(LANG2.EXPRESSION_METHOD_REFERENCE)))
			return true;
		else if (!(input1.getParent().getType().name.equals(LANG1.METHOD_INVOCATION) || input1.getParent().getType().name.equals(LANG1.EXPRESSION_METHOD_REFERENCE)) && input2.getParent().getType().name.equals(LANG2.METHOD_INVOCATION))
			return true;
		return false;

	}

	private static boolean isPartOfConditional(Tree input, Constants LANG) {
		if (input.getType().name.equals(LANG.CONDITIONAL_EXPRESSION))
			return true;
		else {
			Tree parent = input.getParent();
			if (parent == null) return false;
			if (TreeUtilFunctions.isStatement(parent.getType().name, LANG)) return false;
			return isPartOfConditional(parent, LANG);
		}
	}

	private boolean isSamePositionInConditional(Tree input1, Tree input2) {
		int input1Index = getIndexInConditional(input1, LANG1);
		int input2Index = getIndexInConditional(input2, LANG2);
		return input1Index == input2Index;
	}

	private static int getIndexInConditional(Tree input, Constants LANG) {
		int inputIndex = 0;
		while (!input.getParent().getType().name.equals(LANG.CONDITIONAL_EXPRESSION))
			input = input.getParent();
		inputIndex = input.positionInParent();
		return inputIndex;
	}

	@Override
	public MappingStore match(Tree src, Tree dst, MappingStore mappings) {
		this.src = src;
		this.dst = dst;
		this.mappings = mappings;

		var multiMappings = new MultiMappingStore();
		PriorityTreeQueue srcTrees = new DefaultPriorityTreeQueue(src, this.minPriority, this.priorityCalculator);
		PriorityTreeQueue dstTrees = new DefaultPriorityTreeQueue(dst, this.minPriority, this.priorityCalculator);

		while (!(srcTrees.isEmpty() || dstTrees.isEmpty())) {
			PriorityTreeQueue.synchronize(srcTrees, dstTrees);
			if (srcTrees.isEmpty() || dstTrees.isEmpty())
				break;

			var currentPrioritySrcTrees = srcTrees.pop();
			var currentPriorityDstTrees = dstTrees.pop();

			for (var currentSrc : currentPrioritySrcTrees)
				for (var currentDst : currentPriorityDstTrees)
					if (currentSrc.getMetrics().hash == currentDst.getMetrics().hash) {
						if (TreeUtilFunctions.isIsomorphicTo(currentSrc,currentDst)) {
							if (!isOnlyOneMethodInvocation(currentSrc, currentDst))
								multiMappings.addMapping(currentSrc, currentDst);
						}
					}
					else {
						if (currentSrc.getLabel().equals(currentDst.getLabel()))
						{
//							//TODO: Its definitely better to avoid this
//							if (currentSrc.getType().name.contains("_EXPRESSION_OPERATOR")
//									&&
//									currentDst.getType().name.contains("_EXPRESSION_OPERATOR"))
//								multiMappings.addMapping(currentSrc, currentDst);
						}
					}



			for (var t : currentPrioritySrcTrees)
				if (!multiMappings.hasSrc(t))
					srcTrees.open(t);
			for (var t : currentPriorityDstTrees)
				if (!multiMappings.hasDst(t))
					dstTrees.open(t);
		}

		filterMappings(multiMappings);
		return this.mappings;
	}

	//the syntax tokens, i.e., . ; = ( ), have no identity of their own, so a syntax-only subtree within a statement nested in the matched trees,
	//i.e., a statement of the function passed to beforeEach(function () {...}), is a candidate only for a syntax-only subtree of a nested statement
	//sharing an identifier, a literal or a type with its statement, so that the statements of the nested functions are not linked only by their syntax tokens,
	//i.e., connectionsManager = new ConnectionsManager({...}); is not linked to store = result.plugin.store; by their dots, equal signs and semicolons
	//(compass 00209272 export-store.spec.tsx)
	public void filterMappings(MultiMappingStore multiMappings) {
		Map<Tree, Tree> srcStatements = new HashMap<>();
		Map<Tree, Tree> dstStatements = new HashMap<>();
		//the pairs of nested statements sharing an identifier, a literal or a type
		Map<Tree, Set<Tree>> linkedStatements = new HashMap<>();
		List<Mapping> syntaxOnlyCandidates = new ArrayList<>();
		//the JSX elements, their attributes and the arguments of the calls are the units within a statement, whose syntax tokens are not linked either, when they share nothing,
		//i.e., <Card title={<h3>Burndown</h3>}> with <BurndownSection client={client}/> by their < = { } (NikolAI pull request 282 PlanningPage.tsx),
		//or the array [SupportedLanguages.Go, SupportedLanguages.Ruby] with Object.values(providers).map(p => p.id) by their dots (GitNexus 7999b6ba pipeline.ts)
		Map<Tree, Set<Tree>> linkedUnits = new HashMap<>();
		for (Mapping mapping : multiMappings) {
			if (!onlySyntaxTokens(mapping.first) || TreeUtilFunctions.isFromType(mapping.first, LANG1.THIS_EXPRESSION, LANG1.THIS_KEYWORD))
				linkEnclosing(mapping, linkedUnits);
		}
		for (Mapping mapping : multiMappings) {
			Tree srcStatement = nestedStatement(mapping.first, src, LANG1, srcStatements);
			Tree dstStatement = nestedStatement(mapping.second, dst, LANG2, dstStatements);
			if (srcStatement == null || dstStatement == null)
				continue;
			if (!onlySyntaxTokens(mapping.first)) {
				//the statements enclosing the nested statements are linked level by level too, i.e., (class { static { [a, b] = f(this); } }); with its counterpart,
				//whose identifiers are all in the statement of the inner static block (babel 0f68471e expressions-static-blocks/output.js),
				//but not a statement with a statement nested at another level, i.e., expect(x.find((info) => { return (...); })) with the return of the other side
				for (Tree srcEnclosing = srcStatement, dstEnclosing = dstStatement; srcEnclosing != null && dstEnclosing != null;
						srcEnclosing = nestedStatement(srcEnclosing.getParent(), src, LANG1, srcStatements), dstEnclosing = nestedStatement(dstEnclosing.getParent(), dst, LANG2, dstStatements))
					linkedStatements.computeIfAbsent(srcEnclosing, k -> new HashSet<>()).add(dstEnclosing);
			}
			else if (srcStatement != mapping.first && dstStatement != mapping.second)
				syntaxOnlyCandidates.add(mapping);
		}
		//the candidates stay in their groups, so that the groups and the scores of the other candidates do not change, and are only not retained
		unlinkedSyntaxOnlyCandidates.clear();
		for (Mapping mapping : syntaxOnlyCandidates)
			if (!linkedStatements.getOrDefault(srcStatements.get(mapping.first), Set.of()).contains(dstStatements.get(mapping.second)))
				unlinkedSyntaxOnlyCandidates.computeIfAbsent(mapping.first, k -> new HashSet<>()).add(mapping.second);
		for (Mapping mapping : multiMappings) {
			Tree srcUnit = enclosingUnit(mapping.first, src, LANG1);
			Tree dstUnit = enclosingUnit(mapping.second, dst, LANG2);
			if (srcUnit != null && dstUnit != null && isUnitOfToken(mapping.first, srcUnit, dstUnit) && !linkedUnits.getOrDefault(srcUnit, Set.of()).contains(dstUnit) && onlySyntaxTokens(mapping.first))
				unlinkedSyntaxOnlyCandidates.computeIfAbsent(mapping.first, k -> new HashSet<>()).add(mapping.second);
		}
		selectMappings(multiMappings);
	}

	//the enclosing units of a linked pair of units are all linked, so the climbing stops there
	private void linkEnclosing(Mapping mapping, Map<Tree, Set<Tree>> linked) {
		Tree dstInnermost = enclosingUnit(mapping.second, dst, LANG2);
		if (dstInnermost == null)
			return;
		for (Tree srcUnit = enclosingUnit(mapping.first, src, LANG1); srcUnit != null; srcUnit = enclosingUnit(srcUnit.getParent(), src, LANG1)) {
			Set<Tree> dstUnits = linked.computeIfAbsent(srcUnit, k -> new HashSet<>());
			if (!dstUnits.add(dstInnermost))
				return;
			for (Tree dstUnit = enclosingUnit(dstInnermost.getParent(), dst, LANG2); dstUnit != null && dstUnits.add(dstUnit);)
				dstUnit = enclosingUnit(dstUnit.getParent(), dst, LANG2);
		}
	}

	//the innermost JSX element, JSX attribute or argument nested in the root containing the node, or null
	private static Tree enclosingUnit(Tree node, Tree root, Constants LANG) {
		for (Tree current = node; current != null && current != root; current = current.getParent())
			if (TreeUtilFunctions.isFromType(current, LANG.JSX_ELEMENT, LANG.JSX_SELF_CLOSING_ELEMENT, LANG.JSX_ATTRIBUTE) || isArgument(current, LANG))
				return current;
		return null;
	}

	private static boolean isArgument(Tree tree, Constants LANG) {
		return !tree.isLeaf() && tree.getParent() != null && TreeUtilFunctions.isFromType(tree.getParent(), LANG.METHOD_INVOCATION_ARGUMENTS);
	}

	//two arguments are only compared for the dots of their member accesses, when an argument is replaced with another kind of expression,
	//as the other tokens belong to the arguments themselves, i.e., the parentheses of function () {} and () => {}
	private boolean isUnitOfToken(Tree token, Tree srcUnit, Tree dstUnit) {
		return !isArgument(srcUnit, LANG1) || !isArgument(dstUnit, LANG2) ||
				(TreeUtilFunctions.isFromType(token, LANG1.DOT) && !srcUnit.getType().name.equals(dstUnit.getType().name));
	}

	//the syntax-only candidates linking nested statements sharing no identifier, literal or type
	private final Map<Tree, Set<Tree>> unlinkedSyntaxOnlyCandidates = new HashMap<>();

	private boolean isUnlinkedSyntaxOnlyCandidate(Tree first, Tree second) {
		Set<Tree> seconds = unlinkedSyntaxOnlyCandidates.get(first);
		return seconds != null && seconds.contains(second);
	}

	//the innermost statement of a block nested in the root containing the node, or null when the node is not within a nested block
	private static Tree nestedStatement(Tree node, Tree root, Constants LANG, Map<Tree, Tree> cache) {
		if (cache.containsKey(node))
			return cache.get(node);
		Tree statement = null;
		for (Tree current = node; current != null && current != root && current.getParent() != null; current = current.getParent()) {
			Tree parent = current.getParent();
			if (parent != root && (parent.getType().name.equals(LANG.STATEMENT_BLOCK) || parent.getType().name.equals(LANG.BLOCK))) {
				statement = current;
				break;
			}
			if (parent == root)
				break;
		}
		cache.put(node, statement);
		return statement;
	}

	//a punctuation or operator token, i.e., . ; = (, or a keyword, i.e., the return of return x;, whose label is its type
	private static boolean isSyntaxToken(Tree leaf) {
		String label = leaf.getLabel();
		if (label == null || label.isEmpty())
			return true;
		for (int i = 0; i < label.length(); i++)
			if (Character.isLetterOrDigit(label.charAt(i)) || label.charAt(i) == '_' || label.charAt(i) == '$')
				return label.equals(leaf.getType().name);
		return true;
	}

	private static boolean onlySyntaxTokens(Tree tree) {
		for (Tree node : tree.preOrder())
			if (node.isLeaf() && !isSyntaxToken(node))
				return false;
		return true;
	}

	private void selectMappings(MultiMappingStore multiMappings) {
		// Select unique mappings first and extract ambiguous mappings.
		List<AmbiguousGroup> ambiguousGroups = new ArrayList<>();
		long ambiguousMappingCount = 0;
		Set<Tree> ignored = new HashSet<>();
		for (var src : multiMappings.allMappedSrcs()) {
			var isMappingUnique = false;
			if (multiMappings.isSrcUnique(src)) {
				var dst = multiMappings.getDsts(src).stream().findAny().get();
				if (multiMappings.isDstUnique(dst)) {
					if (!isUnlinkedSyntaxOnlyCandidate(src, dst))
						mappings.addMappingRecursively(src, dst);
					isMappingUnique = true;
				}
			}

			if (!(ignored.contains(src) || isMappingUnique)) {
				var adsts = multiMappings.getDsts(src);
				var asrcs = multiMappings.getSrcs(multiMappings.getDsts(src).iterator().next());
				ambiguousGroups.add(new AmbiguousGroup(asrcs, adsts));
				ambiguousMappingCount += (long) asrcs.size() * adsts.size();
				ignored.addAll(asrcs);
			}
		}

		// Rank the mappings by score.
		ScoredMappingFactory scoredMappingFactory = new ScoredMappingFactory(mappings);
		scoredMappingFactory.prepare(ambiguousGroups);
		List<ScoredMapping> ambiguousList = new ArrayList<>(initialCapacity(ambiguousMappingCount));
		long order = 0;
		for (AmbiguousGroup ambiguousGroup : ambiguousGroups) {
			Map<Tree, Integer> srcRanks = ranks(ambiguousGroup.srcs);
			Map<Tree, Integer> dstRanks = ranks(ambiguousGroup.dsts);
			boolean sameNumber = srcRanks.size() == dstRanks.size();
			for (Tree asrc : ambiguousGroup.srcs)
				for (Tree adst : ambiguousGroup.dsts)
					ambiguousList.add(scoredMappingFactory.score(asrc, adst, sameNumber && srcRanks.get(asrc).equals(dstRanks.get(adst)), order++));
		}
		Set<Tree> srcIgnored = new HashSet<>();
		Set<Tree> dstIgnored = new HashSet<>();
		Collections.sort(ambiguousList);
		if (ambiguousList.size() > 1)
			ambiguousLeafModification(ambiguousList,srcIgnored,dstIgnored);
		// Select the best ambiguous mappings
		retainBestScoredMapping(ambiguousList, srcIgnored, dstIgnored);
	}

	//the order of the identical subtrees in the source code
	private static Map<Tree, Integer> ranks(Set<Tree> identicalTrees) {
		List<Tree> trees = new ArrayList<>(identicalTrees);
		trees.sort(Comparator.comparingInt(Tree::getPos));
		Map<Tree, Integer> ranks = new HashMap<>();
		for (Tree tree : trees)
			ranks.put(tree, ranks.size());
		return ranks;
	}

	private int initialCapacity(long mappingCount) {
		return mappingCount > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) mappingCount;
	}

	private void ambiguousLeafModification(List<ScoredMapping> ambiguousList, Set<Tree> srcIgnored, Set<Tree> dstIgnored) {
		for (ScoredMapping scoredMapping : ambiguousList) {
			Tree asrc = scoredMapping.first;
			Tree adst = scoredMapping.second;

			if (!isAmbiguousLeafCandidate(asrc, adst)) {
				break;
			}

			if (asrc.getParent() == null || adst.getParent() == null) {
				continue;
			}

			int i = asrc.positionInParent();
			int j = adst.positionInParent();
			if (i == j && asrc.getParent().getType().name.equals(adst.getParent().getType().name)) {
				ignoreMapping(asrc, adst, srcIgnored, dstIgnored);
			}
			else if (i > 0 && j > 0) {
				Tree srcYoungerSibling = asrc.getParent().getChild(i - 1);
				Tree dstYoungerSibling = adst.getParent().getChild(j - 1);
				Tree mappedSrcYoungerSibling = mappings.getSrcForDst(dstYoungerSibling);
				if (srcYoungerSibling.equals(mappedSrcYoungerSibling)) {
					ignoreMapping(asrc, adst, srcIgnored, dstIgnored);
				}
			}
		}
	}

	private boolean isAmbiguousLeafCandidate(Tree asrc, Tree adst) {
		return (asrc.getType().name.equals(LANG1.STRING_LITERAL) && adst.getType().name.equals(LANG2.STRING_LITERAL))
				|| (asrc.getType().name.equals(LANG1.NUMBER_LITERAL) && adst.getType().name.equals(LANG2.NUMBER_LITERAL))
				|| (asrc.getType().name.equals(LANG1.PREFIX_EXPRESSION) && adst.getType().name.equals(LANG2.PREFIX_EXPRESSION))
				|| (asrc.getType().name.equals(LANG1.BOOLEAN_LITERAL) && adst.getType().name.equals(LANG2.BOOLEAN_LITERAL));
	}

	private void ignoreMapping(Tree asrc, Tree adst, Set<Tree> srcIgnored, Set<Tree> dstIgnored) {
		srcIgnored.add(asrc);
		dstIgnored.add(adst);
	}

	//the separators of a list, i.e., the commas and the semicolons between members, have no identity of their own and follow the elements before them,
	//so the elements are retained first, then each comma after a mapped element is mapped to the comma after its counterpart,
	//i.e., the comma after the ~0u of a list of offsets, where an inserted element shifts the identical commas by one,
	//and the remaining commas, i.e., after elements not mapped yet, are left to the bottom-up matching of their lists,
	//which maps them after the elements of the lists
	private void retainBestScoredMapping(List<ScoredMapping> mappingList, Set<Tree> srcIgnored, Set<Tree> dstIgnored) {
		List<ScoredMapping> separators = new ArrayList<>();
		for (ScoredMapping scoredMapping : mappingList) {
			if (isSeparator(scoredMapping.first, LANG1) && isSeparator(scoredMapping.second, LANG2))
				separators.add(scoredMapping);
			else
				retain(scoredMapping.first, scoredMapping.second, srcIgnored, dstIgnored);
		}
		for (ScoredMapping scoredMapping : separators) {
			Tree first = scoredMapping.first;
			if (srcIgnored.contains(first) || first.getParent() == null || first.positionInParent() == 0)
				continue;
			Tree element2 = mappings.getDstForSrc(first.getParent().getChild(first.positionInParent() - 1));
			if (element2 == null || element2.getParent() == null || element2.positionInParent() + 1 >= element2.getParent().getChildren().size())
				continue;
			Tree second = element2.getParent().getChild(element2.positionInParent() + 1);
			if (isSeparator(second, LANG2) && second.getLabel().equals(first.getLabel()) && !mappings.isDstMapped(second))
				retain(first, second, srcIgnored, dstIgnored);
		}
	}

	private void retain(Tree first, Tree second, Set<Tree> srcIgnored, Set<Tree> dstIgnored) {
		if (isVerifiedMapping(first, second) && !isUnlinkedSyntaxOnlyCandidate(first, second) && !(srcIgnored.contains(first) || dstIgnored.contains(second))) {
			mappings.addMappingRecursively(first, second);
			srcIgnored.add(first);
			srcIgnored.addAll(first.getDescendants());
			dstIgnored.add(second);
			dstIgnored.addAll(second.getDescendants());
		}
	}

	private boolean isVerifiedMapping(Tree first, Tree second) {
		if (TreeUtilFunctions.areBothFromThisType(first, second, LANG1.SIMPLE_NAME, LANG2.SIMPLE_NAME) || TreeUtilFunctions.areBothFromThisType(first, second, LANG1.QUALIFIED_NAME, LANG2.QUALIFIED_NAME)) {
			return isAcceptableMatch(first, second);
		}
		return true;
	}

	private static class AmbiguousGroup {
		private final Set<Tree> srcs;
		private final Set<Tree> dsts;

		private AmbiguousGroup(Set<Tree> srcs, Set<Tree> dsts) {
			this.srcs = srcs;
			this.dsts = dsts;
		}
	}

	private static class ScoredMapping implements Comparable<ScoredMapping> {
		private final Tree first;
		private final Tree second;
		private final double siblingsSimilarity;
		private final double parentsSimilarity;
		private final double parentPositionDistance;
		private final int absolutePositionDistance;
		private final int neighborAnchorScore;
		private final int distantAnchorScore;
		private final ScoredMappingFactory factory;
		private boolean wrappedSiblingsSimilarityComputed;
		private double wrappedSiblingsSimilarity;
		private final boolean sameOrder;
		private final int srcPosition;
		private final int dstPosition;
		private final long order;

		private ScoredMapping(Tree first, Tree second, double siblingsSimilarity, double parentsSimilarity,
							  double parentPositionDistance, int absolutePositionDistance, int neighborAnchorScore, int distantAnchorScore,
							  ScoredMappingFactory factory, boolean sameOrder, long order) {
			this.first = first;
			this.second = second;
			this.siblingsSimilarity = siblingsSimilarity;
			this.parentsSimilarity = parentsSimilarity;
			this.parentPositionDistance = parentPositionDistance;
			this.absolutePositionDistance = absolutePositionDistance;
			this.neighborAnchorScore = neighborAnchorScore;
			this.distantAnchorScore = distantAnchorScore;
			this.factory = factory;
			this.sameOrder = sameOrder;
			this.srcPosition = first.getPos();
			this.dstPosition = second.getPos();
			this.order = order;
		}

		@Override
		public int compareTo(ScoredMapping other) {
			//when a candidate's immediate sibling is already (uniquely) mapped, whether the candidate
			//sits next to that established mapping's counterpart is the most direct evidence of which
			//of several structurally-identical siblings (e.g. commas in a list) truly corresponds;
			//this is checked before the coarser, list-wide similarity metrics below
			int result = Double.compare(other.siblingsSimilarity, siblingsSimilarity);
			if (result != 0) return result;
			result = Double.compare(other.parentsSimilarity, parentsSimilarity);
			if (result != 0) return result;
			//once siblings/parents similarity is tied (typically because every candidate shares the exact
			//same parent, e.g. commas in one list), whether a candidate sits next to an already
			//uniquely-matched immediate neighbor sibling is more reliable than the position-based
			//metrics below, which are normalized by sibling count and can favor a shifted candidate
			//over the untouched one whenever siblings are inserted/removed elsewhere in the same parent
			result = Integer.compare(other.neighborAnchorScore, neighborAnchorScore);
			if (result != 0) return result;
			//the nearest mapped siblings beyond the immediate ones break the remaining ties, i.e., the identical ~0u entries of a list of offsets,
			//whose immediate siblings are identical commas
			result = Integer.compare(other.distantAnchorScore, distantAnchorScore);
			if (result != 0) return result;
			//when one of the candidates is wrapped in a node the other is not, the siblings of the wrapper are compared with the siblings of the other candidate,
			//i.e., e.rotationRate in e.rotationRate.alpha -> e.rotationRate in e.rotationRate!.alpha, where alpha is mapped next to the non-null expression
			result = Double.compare(other.wrappedSiblingsSimilarity(), wrappedSiblingsSimilarity());
			if (result != 0) return result;
			//when the parents of the candidates contain no mapped node, the siblings similarity is compared at the nearest ancestors containing one,
			//i.e., the dots of context.GetMangler() in both branches of c ? context.GetMangler().Mangle(e) : context.GetMangler().Mangle(d),
			//whose branches are told apart by the arguments (e) and (d) mapped with their counterparts (bitwarden server 26057c62)
			result = Double.compare(other.mappedAncestorsSimilarity(), mappedAncestorsSimilarity());
			if (result != 0) return result;
			//when both sides have the same number of identical subtrees, the k-th one on the left side corresponds to the k-th one on the right side,
			//i.e., the two base_url_1.clone() of url: SafeUrl::from_url(base_url_1.clone()), root_url: SafeUrl::from_url(base_url_1.clone()),
			//whose positions in their parents change when the calls around them are removed (uv a43f5fd5 middleware.rs)
			if (sameOrder != other.sameOrder)
				return sameOrder ? -1 : 1;
			result = Double.compare(parentPositionDistance, other.parentPositionDistance);
			if (result != 0) return result;
			result = Integer.compare(absolutePositionDistance, other.absolutePositionDistance);
			if (result != 0) return result;
			result = Integer.compare(srcPosition, other.srcPosition);
			if (result != 0) return result;
			result = Integer.compare(dstPosition, other.dstPosition);
			if (result != 0) return result;
			return Long.compare(order, other.order);
		}

		//computed only when all the stronger signals tie, since it collects the descendants of the parent of a wrapper;
		//the ambiguous mappings are sorted before any of them is added, so the mappings it reads are the same as at scoring time
		private boolean mappedAncestorsSimilarityComputed;
		private double mappedAncestorsSimilarity;

		private double mappedAncestorsSimilarity() {
			if (!mappedAncestorsSimilarityComputed) {
				mappedAncestorsSimilarity = factory.mappedAncestorsSimilarity(first, second);
				mappedAncestorsSimilarityComputed = true;
			}
			return mappedAncestorsSimilarity;
		}

		private double wrappedSiblingsSimilarity() {
			if (!wrappedSiblingsSimilarityComputed) {
				wrappedSiblingsSimilarity = factory.wrappedSiblingsSimilarity(first.getParent(), second.getParent());
				wrappedSiblingsSimilarityComputed = true;
			}
			return wrappedSiblingsSimilarity;
		}
	}

	private static class ScoredMappingFactory {
		private final MappingStore mappings;
		private final Map<Tree, Set<Tree>> srcDescendants = new HashMap<>();
		private final Map<Tree, Set<Tree>> dstDescendants = new HashMap<>();
		private final Map<Tree, double[]> positionVectors = new HashMap<>();
		private final Map<Tree, Map<Tree, Double>> siblingsSimilarities = new HashMap<>();
		private final Map<Tree, Map<Tree, Double>> parentsSimilarities = new HashMap<>();
		private final Map<Tree, Map<Tree, Integer>> commonParents = new HashMap<>();
		private final Map<Tree, Integer> parentDepths = new HashMap<>();

		private ScoredMappingFactory(MappingStore mappings) {
			this.mappings = mappings;
		}

		private void prepare(List<AmbiguousGroup> ambiguousGroups) {
			Map<Tree, Set<Tree>> candidateDstParentsBySrcParent = new HashMap<>();
			Set<Tree> relevantDstParents = new HashSet<>();
			for (AmbiguousGroup ambiguousGroup : ambiguousGroups) {
				for (Tree asrc : ambiguousGroup.srcs) {
					Tree srcParent = asrc.getParent();
					Set<Tree> dstParents = candidateDstParentsBySrcParent.computeIfAbsent(srcParent, ignored -> new HashSet<>());
					for (Tree adst : ambiguousGroup.dsts) {
						Tree dstParent = adst.getParent();
						dstParents.add(dstParent);
						relevantDstParents.add(dstParent);
					}
				}
			}
			Map<Tree, Map<Tree, Integer>> commonDescendants = new HashMap<>();
			for (Mapping mapping : mappings) {
				List<Tree> srcParents = relevantParents(mapping.first, candidateDstParentsBySrcParent.keySet());
				if (srcParents.isEmpty()) {
					continue;
				}
				List<Tree> dstParents = relevantParents(mapping.second, relevantDstParents);
				if (dstParents.isEmpty()) {
					continue;
				}
				for (Tree srcParent : srcParents) {
					Set<Tree> candidateDstParents = candidateDstParentsBySrcParent.get(srcParent);
					Map<Tree, Integer> countsByDstParent = commonDescendants.computeIfAbsent(srcParent, ignored -> new HashMap<>());
					for (Tree dstParent : dstParents) {
						if (candidateDstParents.contains(dstParent)) {
							countsByDstParent.merge(dstParent, 1, Integer::sum);
						}
					}
				}
			}
			for (Map.Entry<Tree, Set<Tree>> entry : candidateDstParentsBySrcParent.entrySet()) {
				Tree srcParent = entry.getKey();
				Map<Tree, Integer> countsByDstParent = commonDescendants.getOrDefault(srcParent, Collections.emptyMap());
				Map<Tree, Double> similaritiesByDstParent = siblingsSimilarities.computeIfAbsent(srcParent, ignored -> new HashMap<>());
				int srcDescendants = descendantSize(srcParent);
				for (Tree dstParent : entry.getValue()) {
					int common = countsByDstParent.getOrDefault(dstParent, 0);
					int dstDescendants = descendantSize(dstParent);
					similaritiesByDstParent.put(dstParent, SimilarityMetrics.diceCoefficient(common, srcDescendants, dstDescendants));
				}
			}
		}

		private List<Tree> relevantParents(Tree tree, Set<Tree> relevantParents) {
			List<Tree> parents = new ArrayList<>();
			Tree parent = tree.getParent();
			while (parent != null) {
				if (relevantParents.contains(parent)) {
					parents.add(parent);
				}
				parent = parent.getParent();
			}
			return parents;
		}

		private int descendantSize(Tree tree) {
			if (tree == null) {
				return 0;
			}
			return tree.getMetrics().size - 1;
		}

		private ScoredMapping score(Tree src, Tree dst, boolean sameOrder, long order) {
			return new ScoredMapping(src, dst,
					siblingsSimilarity(src.getParent(), dst.getParent()),
					parentsSimilarity(src, dst),
					parentPositionDistance(src, dst),
					Math.abs(src.getMetrics().position - dst.getMetrics().position),
					neighborAnchorScore(src, dst),
					distantAnchorScore(src, dst),
					this,
					sameOrder,
					order);
		}

		//+1/-1 per immediate sibling (previous and next) whose own mapping is already established:
		//+1 if that neighbor's counterpart sits at the matching position on the other side, -1 if it
		//sits somewhere else. 0 when neither neighbor offers any (dis)confirming evidence yet.
		private int neighborAnchorScore(Tree src, Tree dst) {
			Tree srcParent = src.getParent();
			Tree dstParent = dst.getParent();
			if (srcParent == null || dstParent == null) {
				return 0;
			}
			int srcIndex = srcParent.getChildPosition(src);
			int dstIndex = dstParent.getChildPosition(dst);
			int score = 0;
			if (srcIndex > 0) {
				Tree dstForSrcPrev = mappings.getDstForSrc(srcParent.getChild(srcIndex - 1));
				if (dstForSrcPrev != null && dstForSrcPrev.getParent() == dstParent) {
					score += (dstIndex > 0 && dstParent.getChild(dstIndex - 1) == dstForSrcPrev) ? 1 : -1;
				}
			}
			int srcChildCount = srcParent.getChildren().size();
			int dstChildCount = dstParent.getChildren().size();
			if (srcIndex < srcChildCount - 1) {
				Tree dstForSrcNext = mappings.getDstForSrc(srcParent.getChild(srcIndex + 1));
				if (dstForSrcNext != null && dstForSrcNext.getParent() == dstParent) {
					score += (dstIndex < dstChildCount - 1 && dstParent.getChild(dstIndex + 1) == dstForSrcNext) ? 1 : -1;
				}
			}
			return score;
		}

		private int distantAnchorScore(Tree src, Tree dst) {
			Tree srcParent = src.getParent();
			Tree dstParent = dst.getParent();
			if (srcParent == null || dstParent == null) {
				return 0;
			}
			int srcIndex = srcParent.getChildPosition(src);
			int dstIndex = dstParent.getChildPosition(dst);
			return anchorScore(srcParent, dstParent, srcIndex, dstIndex, -1) + anchorScore(srcParent, dstParent, srcIndex, dstIndex, 1);
		}

		//the nearest mapped sibling beyond the immediate one in the direction anchors the candidate, when its counterpart is at the same distance
		//and the siblings in between are unchanged, i.e., the second ~0u after the unique GOOGLE_PROTOBUF_GENERATED_MESSAGE_FIELD_OFFSET(T, _internal_metadata_)
		//in a list of offsets, whose immediate siblings, the commas, are identical to many others; an inserted or removed sibling in between shifts the distance
		private int anchorScore(Tree srcParent, Tree dstParent, int srcIndex, int dstIndex, int direction) {
			for (int i = srcIndex + direction; i >= 0 && i < srcParent.getChildren().size(); i += direction) {
				Tree dstForSrcSibling = mappings.getDstForSrc(srcParent.getChild(i));
				if (dstForSrcSibling != null) {
					int distance = i - srcIndex;
					if (dstForSrcSibling.getParent() != dstParent || Math.abs(distance) == 1) {
						return 0;
					}
					int dstSiblingIndex = dstIndex + distance;
					boolean sameDistance = dstSiblingIndex >= 0 && dstSiblingIndex < dstParent.getChildren().size() && dstParent.getChild(dstSiblingIndex) == dstForSrcSibling;
					return sameDistance && unchangedBetween(srcParent, dstParent, srcIndex, dstIndex, distance) ? 1 : 0;
				}
			}
			return 0;
		}

		//the siblings between the candidate and the anchor are isomorphic to their counterparts at the same distance
		private boolean unchangedBetween(Tree srcParent, Tree dstParent, int srcIndex, int dstIndex, int distance) {
			int step = Integer.signum(distance);
			for (int k = step; k != distance; k += step) {
				if (!srcParent.getChild(srcIndex + k).isIsomorphicTo(dstParent.getChild(dstIndex + k))) {
					return false;
				}
			}
			return true;
		}

		private double siblingsSimilarity(Tree srcParent, Tree dstParent) {
			Map<Tree, Double> similaritiesByDstParent = siblingsSimilarities.computeIfAbsent(srcParent, ignored -> new HashMap<>());
			return similaritiesByDstParent.computeIfAbsent(dstParent, ignored -> {
				Set<Tree> srcDescendants = srcDescendants(srcParent);
				Set<Tree> dstDescendants = dstDescendants(dstParent);
				int commonDescendants = 0;
				for (Tree srcDescendant : srcDescendants) {
					Tree dstDescendant = mappings.getDstForSrc(srcDescendant);
					if (dstDescendant != null && dstDescendants.contains(dstDescendant)) {
						commonDescendants++;
					}
				}
				return SimilarityMetrics.diceCoefficient(commonDescendants, srcDescendants.size(), dstDescendants.size());
			});
		}

		private final Map<Tree, Boolean> srcMappedDescendants = new HashMap<>();
		private final Map<Tree, Boolean> dstMappedDescendants = new HashMap<>();

		//the similarity of the nearest ancestors of the candidates containing a mapped node, or 0 when both parents contain one,
		//as the siblings similarity of the parents already compared them: the mappings between the ancestors over the mapped nodes of the ancestor
		//with more of them, so that a small ancestor, i.e., the assignment of a statement, does not match the whole body of the other side,
		//whose mapped nodes come mostly from elsewhere (architecture-samples a3d0c076 DefaultTasksRepositoryTest.kt)
		private double mappedAncestorsSimilarity(Tree src, Tree dst) {
			Tree srcAncestor = src.getParent();
			while (srcAncestor != null && !hasMappedDescendant(srcAncestor, srcMappedDescendants, true))
				srcAncestor = srcAncestor.getParent();
			Tree dstAncestor = dst.getParent();
			while (dstAncestor != null && !hasMappedDescendant(dstAncestor, dstMappedDescendants, false))
				dstAncestor = dstAncestor.getParent();
			if (srcAncestor == null || dstAncestor == null || (srcAncestor == src.getParent() && dstAncestor == dst.getParent()))
				return 0;
			int srcMapped = 0, common = 0;
			Set<Tree> dstAncestorDescendants = dstDescendants(dstAncestor);
			for (Tree descendant : srcDescendants(srcAncestor)) {
				Tree counterpart = mappings.getDstForSrc(descendant);
				if (counterpart != null) {
					srcMapped++;
					if (dstAncestorDescendants.contains(counterpart))
						common++;
				}
			}
			int dstMapped = 0;
			for (Tree descendant : dstAncestorDescendants)
				if (mappings.isDstMapped(descendant))
					dstMapped++;
			return (double) common / Math.max(srcMapped, dstMapped);
		}

		private boolean hasMappedDescendant(Tree tree, Map<Tree, Boolean> cache, boolean src) {
			Boolean cached = cache.get(tree);
			if (cached == null) {
				cached = false;
				for (Tree descendant : tree.getDescendants())
					if (src ? mappings.isSrcMapped(descendant) : mappings.isDstMapped(descendant)) {
						cached = true;
						break;
					}
				cache.put(tree, cached);
			}
			return cached;
		}

		private double wrappedSiblingsSimilarity(Tree srcParent, Tree dstParent) {
			if (srcParent == null || dstParent == null)
				return 0;
			double srcWrapped = isWrapped(srcParent, dstParent) ? siblingsSimilarity(srcParent.getParent(), dstParent) : 0;
			double dstWrapped = isWrapped(dstParent, srcParent) ? siblingsSimilarity(srcParent, dstParent.getParent()) : 0;
			return Math.max(srcWrapped, dstWrapped);
		}

		//the parent is a wrapper, i.e., the non-null expression e.rotationRate!, when its own parent has the type of the other parent,
		//i.e., the member expressions e.rotationRate!.alpha and e.rotationRate.alpha
		private static boolean isWrapped(Tree parent, Tree otherParent) {
			return parent.getParent() != null && parent.getParent().getType().name.equals(otherParent.getType().name) &&
					!parent.getType().name.equals(otherParent.getType().name);
		}

		private Set<Tree> srcDescendants(Tree tree) {
			if (tree == null) {
				return Collections.emptySet();
			}
			return srcDescendants.computeIfAbsent(tree, ignored -> new HashSet<>(tree.getDescendants()));
		}

		private Set<Tree> dstDescendants(Tree tree) {
			if (tree == null) {
				return Collections.emptySet();
			}
			return dstDescendants.computeIfAbsent(tree, ignored -> new HashSet<>(tree.getDescendants()));
		}

		private double parentsSimilarity(Tree src, Tree dst) {
			Tree srcParent = src.getParent();
			Tree dstParent = dst.getParent();
			Map<Tree, Double> similaritiesByDstParent = parentsSimilarities.computeIfAbsent(srcParent, ignored -> new HashMap<>());
			return similaritiesByDstParent.computeIfAbsent(dstParent, ignored -> {
				int commonParents = commonParents(srcParent, dstParent);
				return SimilarityMetrics.diceCoefficient(commonParents, parentDepth(srcParent), parentDepth(dstParent));
			});
		}

		private int commonParents(Tree srcParent, Tree dstParent) {
			if (srcParent == null || dstParent == null) {
				return 0;
			}
			Integer common = cachedCommonParents(srcParent, dstParent);
			if (common == null) {
				List<Tree> srcParents = parentChain(srcParent);
				List<Tree> dstParents = parentChain(dstParent);
				for (int i = srcParents.size() - 1; i >= 0; i--) {
					Tree currentSrcParent = srcParents.get(i);
					for (int j = dstParents.size() - 1; j >= 0; j--) {
						Tree currentDstParent = dstParents.get(j);
						if (cachedCommonParents(currentSrcParent, currentDstParent) != null) {
							continue;
						}
						int currentCommon;
						if (currentSrcParent.hasSameTypeAndLabel(currentDstParent)) {
							currentCommon = 1 + commonParentsValue(currentSrcParent.getParent(), currentDstParent.getParent());
						}
						else {
							currentCommon = Math.max(
									commonParentsValue(currentSrcParent.getParent(), currentDstParent),
									commonParentsValue(currentSrcParent, currentDstParent.getParent()));
						}
						cacheCommonParents(currentSrcParent, currentDstParent, currentCommon);
					}
				}
				common = cachedCommonParents(srcParent, dstParent);
			}
			return common;
		}

		private List<Tree> parentChain(Tree tree) {
			List<Tree> parents = new ArrayList<>();
			Tree current = tree;
			while (current != null) {
				parents.add(current);
				current = current.getParent();
			}
			return parents;
		}

		private Integer cachedCommonParents(Tree srcParent, Tree dstParent) {
			Map<Tree, Integer> byDstParent = commonParents.get(srcParent);
			return byDstParent != null ? byDstParent.get(dstParent) : null;
		}

		private int commonParentsValue(Tree srcParent, Tree dstParent) {
			if (srcParent == null || dstParent == null) {
				return 0;
			}
			Integer common = cachedCommonParents(srcParent, dstParent);
			if (common == null) {
				throw new IllegalStateException("Parent LCS state was not initialized");
			}
			return common;
		}

		private void cacheCommonParents(Tree srcParent, Tree dstParent, int common) {
			commonParents.computeIfAbsent(srcParent, ignored -> new HashMap<>()).put(dstParent, common);
		}

		private int parentDepth(Tree tree) {
			if (tree == null) {
				return 0;
			}
			Integer depth = parentDepths.get(tree);
			if (depth == null) {
				List<Tree> parentChain = parentChain(tree);
				depth = 0;
				for (int i = parentChain.size() - 1; i >= 0; i--) {
					depth++;
					parentDepths.put(parentChain.get(i), depth);
				}
			}
			return depth;
		}

		private double parentPositionDistance(Tree src, Tree dst) {
			double[] srcVector = positionVector(src);
			double[] dstVector = positionVector(dst);
			double distance = 0;
			for (int i = 0; i < Math.min(srcVector.length, dstVector.length); i++) {
				double difference = srcVector[i] - dstVector[i];
				distance += difference * difference;
			}
			return Math.sqrt(distance);
		}

		private double[] positionVector(Tree tree) {
			return positionVectors.computeIfAbsent(tree, ignored -> {
				List<Double> positions = new ArrayList<>();
				Tree current = tree;
				while (current != null && current.getParent() != null) {
					Tree parent = current.getParent();
					positions.add(parent.getChildPosition(current) / (double) parent.getChildren().size());
					current = parent;
				}
				double[] vector = new double[positions.size()];
				for (int i = 0; i < positions.size(); i++) {
					vector[i] = positions.get(i);
				}
				return vector;
			});
		}
	}

	//ranks the mappings with the criteria of the GumTree FullMappingComparator, adding the order of the identical subtrees
	//before the positions in the parents, because GumTree 4.0 compares the unnormalized positions in the parents,
	//which crosses identical subtrees when statements are inserted before them, i.e., the same argument of two consecutive calls
	public static class ExtendedFullMappingComparator implements Comparator<Mapping> {
		private final MappingComparators.SiblingsSimilarityMappingComparator siblingsComparator;
		private final MappingComparators.ParentsSimilarityMappingComparator parentsComparator = new MappingComparators.ParentsSimilarityMappingComparator();
		private final MappingComparators.PositionInParentsSimilarityMappingComparator positionInParentsComparator = new MappingComparators.PositionInParentsSimilarityMappingComparator();
		private final MappingComparators.TextualPositionDistanceMappingComparator textualPositionComparator = new MappingComparators.TextualPositionDistanceMappingComparator();
		private final MappingComparators.AbsolutePositionDistanceMappingComparator absolutePositionComparator = new MappingComparators.AbsolutePositionDistanceMappingComparator();
		//the rank of each identical subtree among the identical subtrees of its group in textual order, or empty if unknown
		private final Map<Tree, Integer> srcRanks;
		private final Map<Tree, Integer> dstRanks;

		public ExtendedFullMappingComparator(MappingStore ms) {
			this(ms, Collections.emptyMap(), Collections.emptyMap());
		}

		public ExtendedFullMappingComparator(MappingStore ms, Map<Tree, Integer> srcRanks, Map<Tree, Integer> dstRanks) {
			siblingsComparator = new MappingComparators.SiblingsSimilarityMappingComparator(ms);
			this.srcRanks = srcRanks;
			this.dstRanks = dstRanks;
		}

		@Override
		public int compare(Mapping m1, Mapping m2) {
			int result = siblingsComparator.compare(m1,m2);
			if (result != 0)
				return result;
			result = parentsComparator.compare(m1, m2);
			if (result != 0)
				return result;
			result = Integer.compare(rankDistance(m1), rankDistance(m2));
			if (result != 0)
				return result;
			result = positionInParentsComparator.compare(m1, m2);
			if (result != 0)
				return result;
			result = textualPositionComparator.compare(m1, m2);
			if (result != 0)
				return result;
			result = absolutePositionComparator.compare(m1, m2);
			if (result != 0)
				return result;
			return new AbsoluteOffsetComparator().compare(m1,m2);
		}

		//the k-th identical subtree in the src preferably corresponds to the k-th identical subtree in the dst
		private int rankDistance(Mapping m) {
			Integer srcRank = srcRanks.get(m.first);
			Integer dstRank = dstRanks.get(m.second);
			if (srcRank == null || dstRank == null)
				return 0;
			return Math.abs(srcRank - dstRank);
		}
	}

	public static class AbsoluteOffsetComparator implements Comparator<Mapping> {
		@Override
		public int compare(Mapping m1, Mapping m2) {
			int result =  Integer.compare(m1.first.getPos(), m2.first.getPos());
			if (result != 0) return result;
			result =  Integer.compare(m1.second.getPos(), m2.second.getPos());
			return result;
		}
	}
}
